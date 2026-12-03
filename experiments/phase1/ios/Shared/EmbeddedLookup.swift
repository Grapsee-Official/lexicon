import Foundation

// Intentionally small extension-safe C-ABI adapter. No app singleton, UI, shared
// writable state, network, history, or permissions. Seed lexicon only.
struct LookupValue {
    let word: String
    let definitions: [String]
    let synonyms: [String]
}
final class EmbeddedLookup {
    private var handle: OpaquePointer?
    init() {
        if let newHandle = lexicon_engine_create() {
            if lexicon_engine_load(newHandle, ":embedded:") == 0 {
                handle = newHandle
            } else {
                lexicon_engine_close(newHandle)
            }
        }
    }
    deinit {
        if let handle { lexicon_engine_close(handle) }
    }
    var ready: Bool { handle != nil }
    var reportedEngineBytes: UInt64 {
        guard let handle else { return 0 }
        return lexicon_engine_get_memory_usage(handle).total_bytes
    }
    func lookup(_ input: String) -> LookupValue? {
        guard let handle else { return nil }
        let word = input.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !word.isEmpty, word.utf8.count <= 256,
              let entry = lexicon_engine_lookup(handle, word) else { return nil }
        defer { lexicon_engine_free_entry(entry) }
        let value = entry.pointee
        guard let spelling = value.word else { return nil }
        var definitions: [String] = []
        var synonyms: [String] = []
        if let values = value.definitions {
            for i in 0..<Int(value.definition_count) {
                if let s = values[i] { definitions.append(String(cString:s)) }
            }
        }
        if let values = value.synonyms {
            for i in 0..<Int(value.synonym_count) {
                if let s = values[i] { synonyms.append(String(cString:s)) }
            }
        }
        return LookupValue(word:String(cString:spelling),definitions:definitions,synonyms:synonyms)
    }
    // Copied from existing LexiconData.curatedSolitude/curatedSerendipity (bn).
    // Lexical equivalents only; not a sentence translation engine.
    func curatedBengali(_ input: String) -> String? {
        switch input.trimmingCharacters(in:.whitespacesAndNewlines).lowercased() {
        case "solitude": return "নির্জনতা"
        case "serendipity": return "শুভ কাকতালীয় প্রাপ্তি"
        default: return nil
        }
    }
}
