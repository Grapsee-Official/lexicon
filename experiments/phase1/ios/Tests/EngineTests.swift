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
