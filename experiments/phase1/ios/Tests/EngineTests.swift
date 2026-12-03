import XCTest
import Foundation

final class EngineTests:XCTestCase {
    func testSharedCAbiAndCuratedLexicalLookup() {
        let engine=EmbeddedLookup()
        XCTAssertTrue(engine.ready)
        let found=engine.lookup("Solitude")
        XCTAssertNotNil(found)
        XCTAssertFalse(found?.definitions.isEmpty ?? true)
        XCTAssertNil(engine.lookup("not_in_starter_123456789"))
        XCTAssertEqual(engine.curatedBengali("solitude"),"নির্জনতা")
        XCTAssertNil(engine.curatedBengali("this is a complete sentence"))
    }
    func testActualCatalogueWhenPackaged() throws {
        let bundle=Bundle(for:Self.self)
        guard let db=bundle.url(forResource:"lexicon",withExtension:"sqlite",subdirectory:"phase1_catalog"),
              let cases=bundle.url(forResource:"cases",withExtension:"json",subdirectory:"phase1_catalog") else {
            if ProcessInfo.processInfo.environment["LEXORA_REQUIRE_CATALOG"]=="1" {
                XCTFail("Real catalogue resources required but absent")
            } else { throw XCTSkip("CI corpus not supplied") }
            return
        }
        let handle=try XCTUnwrap(lexicon_engine_create())
        defer { lexicon_engine_close(handle) }
        let start=DispatchTime.now().uptimeNanoseconds
        XCTAssertEqual(lexicon_engine_load(handle,db.deletingLastPathComponent().path),0)
        let load=Double(DispatchTime.now().uptimeNanoseconds-start)/1_000_000
        let rows=try XCTUnwrap(JSONSerialization.jsonObject(with:Data(contentsOf:cases)) as? [[String:Any]])
        var languages=Set<String>()
        var samples:[Double]=[]
        var timings:[[String:Any]]=[]
        for row in rows {
            let id=try XCTUnwrap(row["id"] as? String)
            let word=try XCTUnwrap(row["word"] as? String)
            let nfd=try XCTUnwrap(row["nfd"] as? String)
            let definitions=try XCTUnwrap(row["definitions"] as? [String])
            languages.insert(try XCTUnwrap(row["language"] as? String))
            let t=DispatchTime.now().uptimeNanoseconds
            let entry=try XCTUnwrap(lexicon_engine_get_word_by_id(handle,id))
            let elapsed=Double(DispatchTime.now().uptimeNanoseconds-t)/1_000_000
            samples.append(elapsed)
            timings.append(["id":id,"language":row["language"] as? String ?? "", "ms":elapsed])
            defer { lexicon_engine_free_entry(entry) }
            XCTAssertEqual(String(cString:entry.pointee.word),word)
            XCTAssertEqual(Int(entry.pointee.definition_count),definitions.count)
            for i in definitions.indices {
                XCTAssertEqual(String(cString:entry.pointee.definitions[i]!),definitions[i])
            }
            for query in [word,nfd] {
                let got=try XCTUnwrap(lexicon_engine_lookup(handle,query))
                XCTAssertEqual(String(cString:got.pointee.id),id)
                lexicon_engine_free_entry(got)
            }
            let prefix=try XCTUnwrap(row["prefix"] as? String)
            let matches=try XCTUnwrap(lexicon_engine_fuzzy_search(handle,prefix,0,20))
            XCTAssertGreaterThan(matches.pointee.count,0)
            lexicon_engine_free_results(matches)
        }
        XCTAssertEqual(languages,Set(["ar","bn","en","th","zh"]))
        XCTAssertGreaterThanOrEqual(rows.count,100)
        func report(_ label:String,_ values:[Double]) {
            let sorted=values.sorted()
            func p(_ q:Double)->Double{sorted[Int(ceil(Double(sorted.count)*q))-1]}
            print("PHASE1_IOS_CATALOG \(label) n=\(values.count) first_ms=\(values[0]) p50_ms=\(p(0.5)) p95_ms=\(p(0.95)) p99_ms=\(p(0.99)) max_ms=\(sorted.last!) engine_bytes=\(lexicon_engine_get_memory_usage(handle).total_bytes)")
        }
        report("first_pass",samples)
        let slow=timings.sorted{($0["ms"] as! Double)>($1["ms"] as! Double)}.prefix(5)
        print("PHASE1_IOS_SLOW_ROWS \(Array(slow))")
        var warm:[Double]=[]
        for _ in 0..<20 {
            for row in rows {
                let id=try XCTUnwrap(row["id"] as? String)
                let t=DispatchTime.now().uptimeNanoseconds
                let e=try XCTUnwrap(lexicon_engine_get_word_by_id(handle,id))
                XCTAssertEqual(String(cString:e.pointee.id),id)
                lexicon_engine_free_entry(e)
                warm.append(Double(DispatchTime.now().uptimeNanoseconds-t)/1_000_000)
            }
        }
        report("warm_repeated_including_free",warm)
        print("PHASE1_IOS_CATALOG PASS n=\(rows.count) load_ms=\(load)")
        // No filesystem cache flushing or physical-device claim; report both
        // first-pass and steady-state distributions, never discard outliers.
    }
    func testRepeatedLookupTiming() {
        let start=DispatchTime.now().uptimeNanoseconds
        let engine=EmbeddedLookup()
        let load=Double(DispatchTime.now().uptimeNanoseconds-start)/1_000_000
        XCTAssertTrue(engine.ready)
        var samples:[Double]=[]
        for _ in 0..<500 {
            let begin=DispatchTime.now().uptimeNanoseconds
            XCTAssertNotNil(engine.lookup("Solitude"))
            samples.append(Double(DispatchTime.now().uptimeNanoseconds-begin)/1_000_000)
        }
        samples.sort()
        func percentile(_ p:Double)->Double {
            samples[max(0,Int(ceil(Double(samples.count)*p))-1)]
        }
        print("PHASE1_IOS_SIM_ENGINE load_ms=\(load) lookup_p50_ms=\(percentile(0.50)) lookup_p95_ms=\(percentile(0.95)) lookup_p99_ms=\(percentile(0.99)) reported_engine_bytes=\(engine.reportedEngineBytes)")
        // Not extension process RSS, physical device timing, or a production corpus benchmark.
    }
}
