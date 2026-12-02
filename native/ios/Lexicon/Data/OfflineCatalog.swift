import Foundation
import SQLite3
#if canImport(CryptoKit)
import CryptoKit
#endif

struct CatalogLanguage: Hashable, Identifiable {
    var id: String { code }
    let code: String
    let name: String
    let wordCount: Int
    let translationCount: Int
}
struct CatalogInfo: Hashable {
    let wordCount: Int
    let translationCount: Int
    let complete: Bool
    let developmentOnly: Bool
    let languages: [CatalogLanguage]
    var fileSizeBytes: Int64 = 0
    var schemaVersion: Int = 0
    var sha256: String = ""
}

struct CatalogManifest: Decodable {
    let catalogVersion: Int
    let schemaVersion: Int
    let file: String
    let sha256: String
    let fileSizeBytes: Int64
    let wordCount: Int
    let translationCount: Int
    let coverageGatePassed: Bool
    let developmentOnly: Bool
    let languageCodes: [String]
    enum CodingKeys: String, CodingKey {
        case catalogVersion = "catalog_version", schemaVersion = "schema_version"
        case file, sha256, fileSizeBytes = "file_size_bytes"
        case wordCount = "word_count", translationCount = "translation_count"
        case coverageGatePassed = "coverage_gate_passed", developmentOnly = "development_only"
        case languageCodes = "language_codes"
    }
}

/// A verified, immutable, offline catalog. SQLite's FULLMUTEX protects
/// the handle; the VM publishes the opened catalog on the main actor.
final class OfflineCatalog: @unchecked Sendable {
    private let db: OpaquePointer
    let info: CatalogInfo
    private static let columns = "w.id,w.word,w.phonetic,w.part_of_speech,w.definitions,w.etymology,w.synonyms,w.antonyms,w.examples,w.language"
    private static let joins = " JOIN catalog_word_languages c ON c.id=w.id JOIN catalog_languages lang ON lang.code=c.code "
    private static let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

    private init(db: OpaquePointer, info: CatalogInfo) { self.db = db; self.info = info }
    deinit { sqlite3_close(db) }

    static func openBundled(allowDevelopment: Bool) -> OfflineCatalog? {
        guard let folder = Bundle.main.resourceURL?.appendingPathComponent("OfflineCatalog", isDirectory: true) else { return nil }
        let report = folder.appendingPathComponent("catalog.json")
        let file = folder.appendingPathComponent("lexicon.sqlite")
        guard let data = try? Data(contentsOf: report),
              let manifest = try? JSONDecoder().decode(CatalogManifest.self, from: data),
              manifest.file == "lexicon.sqlite" else { return nil }
        #if canImport(CryptoKit)
        guard let actual = digest(file), actual == manifest.sha256 else { return nil }
        return openVerified(file: file, manifest: manifest, allowDevelopment: allowDevelopment)
        #else
        return nil
        #endif
    }

    #if canImport(CryptoKit)
    private static func digest(_ url: URL) -> String? {
        guard let handle = try? FileHandle(forReadingFrom: url) else { return nil }
        defer { try? handle.close() }
        var hash = SHA256()
        do {
            while let data = try handle.read(upToCount: 128 * 1024), !data.isEmpty { hash.update(data: data) }
            return hash.finalize().map { String(format: "%02x", $0) }.joined()
        } catch { return nil }
    }
    #endif

    /// File bytes must have been verified by the caller. Exposed internally
    /// so the real SQL reader can be exercised on a host SQLite fixture.
    static func openVerified(file: URL, manifest: CatalogManifest, allowDevelopment: Bool) -> OfflineCatalog? {
        guard manifest.catalogVersion == 2, manifest.schemaVersion == 2,
              manifest.file == "lexicon.sqlite",
              manifest.fileSizeBytes > 0,
              allowDevelopment || (!manifest.developmentOnly && manifest.coverageGatePassed),
              let attributes = try? FileManager.default.attributesOfItem(atPath: file.path),
              (attributes[.size] as? NSNumber)?.int64Value == manifest.fileSizeBytes else { return nil }
        var pointer: OpaquePointer?
        guard sqlite3_open_v2(file.path, &pointer, SQLITE_OPEN_READONLY | SQLITE_OPEN_FULLMUTEX, nil) == SQLITE_OK,
              let db = pointer else {
            if let pointer { sqlite3_close(pointer) }
            return nil
        }
        let metadataRows = query(db, "SELECT key,value FROM catalog_metadata", []) { (text($0, 0), text($0, 1)) }
        let metadata = Dictionary(uniqueKeysWithValues: metadataRows)
        let languages = query(db, "SELECT code,name,word_count,translation_count FROM catalog_languages ORDER BY name,code", []) {
            CatalogLanguage(code: text($0, 0), name: text($0, 1), wordCount: Int(sqlite3_column_int64($0, 2)), translationCount: Int(sqlite3_column_int64($0, 3)))
        }
        guard metadata["catalog_version"] == "2", metadata["schema_version"] == "2",
              manifest.wordCount > 0, metadata["word_count"] == String(manifest.wordCount),
              metadata["translation_count"] == String(manifest.translationCount),
              metadata["coverage_gate_passed"] == String(manifest.coverageGatePassed),
              metadata["development_only"] == String(manifest.developmentOnly),
              languages.reduce(0, { $0 + $1.wordCount }) == manifest.wordCount,
              languages.reduce(0, { $0 + $1.translationCount }) == manifest.translationCount,
              Set(languages.map(\.code)) == Set(manifest.languageCodes) else {
            sqlite3_close(db)
            return nil
        }
        return OfflineCatalog(db: db, info: CatalogInfo(wordCount: manifest.wordCount,
            translationCount: manifest.translationCount, complete: manifest.coverageGatePassed,
            developmentOnly: manifest.developmentOnly, languages: languages, fileSizeBytes: manifest.fileSizeBytes,
            schemaVersion: manifest.schemaVersion, sha256: manifest.sha256))
    }

    private static func text(_ statement: OpaquePointer, _ index: Int32) -> String {
        guard let value = sqlite3_column_text(statement, index) else { return "" }
        return String(cString: value)
    }

    private static func query<T>(_ db: OpaquePointer, _ sql: String, _ args: [String], _ map: (OpaquePointer) -> T) -> [T] {
        var stmt: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &stmt, nil) == SQLITE_OK, let statement = stmt else {
            if let stmt { sqlite3_finalize(stmt) }
            return []
        }
        defer { sqlite3_finalize(statement) }
        for (index, arg) in args.enumerated() {
            guard sqlite3_bind_text(statement, Int32(index + 1), arg, -1, transient) == SQLITE_OK else { return [] }
        }
        var result: [T] = []
        while true {
            let status = sqlite3_step(statement)
            if status == SQLITE_DONE { return result }
            if status != SQLITE_ROW { return [] }
            result.append(map(statement))
        }
    }

    private static func fold(_ value: String) -> String {
        value.trimmingCharacters(in: .whitespacesAndNewlines)
            .precomposedStringWithCanonicalMapping
            .folding(options: .caseInsensitive, locale: Locale(identifier: "en_US_POSIX"))
            .precomposedStringWithCanonicalMapping
    }

    private static func upper(_ prefix: String) -> String? {
        var scalars = prefix.unicodeScalars.map(\.value)
        for index in scalars.indices.reversed() {
            if scalars[index] == 0x10ffff { continue }
            scalars[index] += 1
            if (0xd800...0xdfff).contains(scalars[index]) { scalars[index] = 0xe000 }
            return String(String.UnicodeScalarView(scalars.prefix(index + 1).compactMap(UnicodeScalar.init)))
        }
        return nil
    }

    private static func pos(_ value: String) -> PartOfSpeech {
        let aliases = ["adj":"adjective", "adv":"adverb", "prep":"preposition", "conj":"conjunction", "intj":"interjection"]
        let raw = value.lowercased()
        return PartOfSpeech(rawValue: aliases[raw] ?? raw) ?? .other
    }

    private static func array(_ raw: String) -> [String] {
        (try? JSONDecoder().decode([String].self, from: Data(raw.utf8))) ?? []
    }

    private static func entry(_ stmt: OpaquePointer) -> WordEntry {
        let rawPos = text(stmt, 3)
        return WordEntry(id: text(stmt, 0), word: text(stmt, 1), phonetic: text(stmt, 2),
            partOfSpeech: pos(rawPos), definitions: array(text(stmt, 4)), etymology: text(stmt, 5),
            synonyms: array(text(stmt, 6)), antonyms: array(text(stmt, 7)), examples: array(text(stmt, 8)),
            language: text(stmt, 9), originPeriod: "", frequency: "", level: "", sourcePartOfSpeech: rawPos)
    }

    private func words(_ sql: String, _ args: [String]) -> [WordEntry] { Self.query(db, sql, args, Self.entry) }

    func byId(_ id: String) -> WordEntry? {
        words("SELECT \(Self.columns) FROM words w WHERE w.id=?", [id]).first
    }

    func exact(_ spelling: String, preferredLanguage: String? = nil) -> [WordEntry] {
        let key = Self.fold(spelling)
        guard !key.isEmpty else { return [] }
        let constraint = preferredLanguage == nil ? "" : " AND lang.name=?"
        return words("SELECT \(Self.columns) FROM word_lookup l JOIN words w ON w.id=l.id \(Self.joins) WHERE l.folded=?\(constraint) ORDER BY (c.code='en') DESC,c.code,w.id LIMIT 64", [key] + [preferredLanguage].compactMap { $0 })
    }

    func search(_ query: String, scope: String, language: String, limit: Int, partOfSpeech: String = "All Types", languageCode: String? = nil) -> [WordEntry] {
        let clean = String(query.trimmingCharacters(in: .whitespacesAndNewlines).prefix(256))
        let key = Self.fold(clean)
        guard !key.isEmpty, scope != "Idioms", limit > 0 else { return [] }
        let count = min(1000, limit)
        let langConstraint = languageCode != nil ? " AND c.code=?" : language == "All Languages" ? "" : " AND lang.name=?"
        let pos = partOfSpeech.lowercased()
        let aliases = ["adj":"adjective", "adv":"adverb", "prep":"preposition", "conj":"conjunction", "intj":"interjection"]
        let values = [pos] + aliases.filter { $0.value == pos }.keys.sorted()
        let posConstraint: String
        if partOfSpeech == "All Types" { posConstraint = "" }
        else if pos == "other" {
            posConstraint = " AND lower(coalesce(w.part_of_speech,'')) NOT IN ('noun','verb','adjective','adj','adverb','adv','pronoun','preposition','prep','conjunction','conj','interjection','intj')"
        } else { posConstraint = " AND lower(w.part_of_speech) IN (" + values.map { _ in "?" }.joined(separator: ",") + ")" }
        let constraints = langConstraint + posConstraint
        let langArgs = (languageCode.map { [$0] } ?? (language == "All Languages" ? [] : [language])) + (partOfSpeech == "All Types" || pos == "other" ? [] : values)
        var result: [WordEntry] = []
        var seen = Set<String>()
        if scope == "All" || scope == "Words" {
            let high = Self.upper(key)
            let range = high == nil ? "l.folded>=?" : "l.folded>=? AND l.folded<?"
            let args = [key] + [high].compactMap { $0 } + langArgs + [key, String(count)]
            let sql = "SELECT \(Self.columns) FROM word_lookup l JOIN words w ON w.id=l.id \(Self.joins) WHERE \(range)\(constraints) ORDER BY (l.folded=?) DESC,(c.code='en') DESC,l.folded,c.code,w.id LIMIT ?"
            for word in words(sql, args) where seen.insert(word.id).inserted { result.append(word) }
        }
        if scope != "Words" && result.count < count {
            let column = scope == "Meanings" ? "words_fts.definitions" : scope == "Examples" ? "words_fts.examples" : "words_fts"
            let phrase = "\"" + clean.replacingOccurrences(of: "\"", with: "\"\"") + "\""
            let sql = "SELECT \(Self.columns) FROM words_fts JOIN words w ON w.rowid=words_fts.docid \(Self.joins) WHERE \(column) MATCH ?\(constraints) ORDER BY (c.code='en') DESC,w.word,w.id LIMIT ?"
            for word in words(sql, [phrase] + langArgs + [String(count)]) where seen.insert(word.id).inserted { result.append(word) }
        }
        return Array(result.prefix(count))
    }

    func browse(_ code: String, offset: Int, limit: Int) -> [WordEntry] {
        words("SELECT \(Self.columns) FROM catalog_word_languages c JOIN words w ON w.id=c.id WHERE c.code=? ORDER BY c.sort_key,c.id LIMIT ? OFFSET ?",
            [code, String(min(200, max(1, limit))), String(max(0, offset))])
    }

    func translations(_ wordId: String) -> [WordTranslation] {
        Self.query(db, """
            SELECT coalesce(reg.name,t.target_language),t.target_language,t.translated,t.transliteration,t.sense,t.source_language
            FROM translations t LEFT JOIN catalog_language_registry reg ON reg.code=t.target_language
            WHERE t.word_id=? ORDER BY reg.name,t.target_language,t.sense,t.translated,t.transliteration,t.source_language
            """, [wordId]) {
            WordTranslation(language: Self.text($0, 0), code: Self.text($0, 1), translated: Self.text($0, 2),
                transliteration: Self.text($0, 3), sense: Self.text($0, 4), sourceLanguage: Self.text($0, 5))
        }
    }

    func sources(_ wordId: String) -> [String] {
        Self.query(db, "SELECT DISTINCT page_url FROM word_sources WHERE word_id=? ORDER BY page_url", [wordId]) { Self.text($0, 0) }
    }
}
