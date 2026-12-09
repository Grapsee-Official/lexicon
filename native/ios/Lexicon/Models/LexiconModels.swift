//
//  LexiconModels.swift
//  Lexicon
//

import Foundation

enum PartOfSpeech: String, Codable, CaseIterable {
    case noun, verb, adjective, adverb
    case pronoun, preposition, conjunction, interjection, other

    var displayValue: String { rawValue }
}

struct WordTranslation: Codable, Identifiable, Hashable {
    var id: String { [code, sourceLanguage ?? "", translated, transliteration, sense ?? ""].joined(separator: "\u{001f}") }
    let language: String
    let code: String
    let translated: String
    var transliteration: String = ""
    var sense: String? = nil
    var sourceLanguage: String? = nil
}

struct WordEntry: Codable, Identifiable, Hashable {
    let id: String
    let word: String
    let phonetic: String
    let partOfSpeech: PartOfSpeech
    let definitions: [String]
    let etymology: String
    let synonyms: [String]
    let antonyms: [String]
    let examples: [String]
    let language: String
    var illustration: String? = nil
    var originPeriod: String = ""
    var frequency: String = ""
    var level: String = ""
    var relatedWords: [String] = []
    var didYouKnow: String = ""
    var sourcePartOfSpeech: String? = nil
    var partOfSpeechLabel: String { partOfSpeech == .other ? (sourcePartOfSpeech.flatMap { $0.isEmpty ? nil : $0 } ?? "Other") : partOfSpeech.displayValue }
}

struct LexiconCategory: Codable, Identifiable, Hashable {
    let id: String
    let title: String
    let subtitle: String
    let illustration: String
}

struct ExploreTopic: Codable, Identifiable, Hashable {
    let id: String
    let title: String
    let subtitle: String
    let illustration: String
}

struct Article: Codable, Identifiable, Hashable {
    let id: String
    let title: String
    let excerpt: String
    let readMinutes: Int
    let thumbnail: String
    var bookmarked: Bool = false
}

struct TrendingTag: Codable, Identifiable, Hashable {
    var id: String { wordId }
    let label: String
    let wordId: String
}

enum LexiconTab: String, CaseIterable, Codable {
    case home, dictionary, search, collections, explore
    case more // legacy alias retained for persisted values; maps to Explore
}

enum NoteCategory: String, Codable, CaseIterable {
    case personal = "Personal"
    case wordNote = "Word Note"
    case study = "Study"
    case idea = "Idea"
}

/// An extracted reading-text attachment; the original file is never modified or retained.
struct NoteAttachment: Codable, Identifiable, Hashable {
    let id: String
    let name: String
    let text: String
    let sourceDescription: String
    var valid: Bool {
        (1...100).contains(id.utf8.count) && id.utf8.allSatisfy {
            (65...90).contains($0) || (97...122).contains($0) || (48...57).contains($0) || $0 == 45
        } && !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && name.utf16.count <= 240 &&
        !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && text.utf16.count <= 16384 &&
        sourceDescription.utf16.count <= 300 && !text.contains("\u{0}")
    }
}
struct NoteItem: Codable, Identifiable, Hashable {
    let id: String
    var category: NoteCategory
    var title: String
    var body: String
    var dateLabel: String
    var bookmarked: Bool = false
    var illustration: String? = nil
    var linkedWordIds: [String]? = nil
    var updatedAt: Date? = nil
    var attachments: [NoteAttachment]? = nil
}

/// Cross-platform note-only backup, independent of local database identifiers.
struct PortableNoteRecord: Codable, Hashable {
    let category: NoteCategory
    let title: String
    let body: String
    var linkedWordIds: [String]? = nil
    var bookmarked: Bool? = nil
    var attachments: [NoteAttachment]? = nil

    func normalized() -> Self {
        Self(category: category, title: title.trimmingCharacters(in: .whitespacesAndNewlines), body: body,
             linkedWordIds: Array(Set(linkedWordIds ?? [])).sorted(), bookmarked: bookmarked ?? false, attachments: attachments ?? [])
    }

    init(category: NoteCategory, title: String, body: String, linkedWordIds: [String]? = nil, bookmarked: Bool? = nil, attachments: [NoteAttachment]? = nil) {
        self.category = category
        self.title = title
        self.body = body
        self.linkedWordIds = linkedWordIds
        self.bookmarked = bookmarked
        self.attachments = attachments
    }

    init(_ note: NoteItem) {
        self.init(category: note.category, title: note.title, body: note.body,
                  linkedWordIds: note.linkedWordIds, bookmarked: note.bookmarked, attachments: note.attachments)
    }
}

struct StudyListItem: Codable, Identifiable, Hashable {
    let id: String
    var title: String
    var totalWords: Int
    var completedWords: Int
    var thumbnail: String
    var wordIds: [String]

    var percentComplete: Int {
        guard totalWords > 0 else { return 0 }
        return min(100, max(0, Int((Double(completedWords) * 100.0) / Double(totalWords))))
    }
}

enum TemplateCategory: String, Codable, CaseIterable {
    case learning = "Learning"
    case writing = "Writing"
    case exam = "Exam"
    case dailyLife = "Daily Life"
}

struct VocabTemplate: Codable, Identifiable, Hashable {
    let id: String
    var title: String
    var subtitle: String
    var category: TemplateCategory
    var illustration: String
    var starred: Bool = true
    var sampleWords: [String] = []
}

/// Portable vocabulary references. Order is significant in a study list.
struct PortableStudyList: Codable, Hashable {
    let title: String
    let wordIds: [String]
}
struct PortableTemplate: Codable, Hashable {
    let title: String
    let subtitle: String
    let category: TemplateCategory
    let starred: Bool
    let sampleWords: [String]
}
struct PortableVocabulary: Codable {
    let savedWordIds: [String]
    let favoriteWordIds: [String]
    let studyLists: [PortableStudyList]
    let templates: [PortableTemplate]

    var isEmpty: Bool { savedWordIds.isEmpty && favoriteWordIds.isEmpty && studyLists.isEmpty && templates.isEmpty }
}
struct VocabularyRestoreResult {
    let saved: Int
    let favorites: Int
    let lists: Int
    let templates: Int
}

struct IdiomPhrase: Codable, Identifiable, Hashable {
    let id: String
    let phrase: String
    let meaning: String
    let example: String
    let kind: String
}

struct MorphemeRoot: Codable, Identifiable, Hashable {
    var id: String { root }
    let root: String
    let meaning: String
    let origin: String
    let derivatives: [String]
}

enum ScreenRoute: String, CaseIterable, Codable {
    case home                = "home"
    case dictionaryHome      = "dictionary_home"      // Page 1
    case wordOfTheDay        = "word_of_the_day"      // Page 2
    case wordDetail          = "word_detail"          // Page 3
    case collections         = "collections"          // Page 4
    case myNotes             = "my_notes"             // Page 5
    case studyLists          = "study_lists"          // Page 6
    case quickTemplates      = "quick_templates"      // Page 7
    case searchDiscovery     = "search_discovery"     // Page 8
    case searchResults       = "search_results"       // Page 9
    case expandedExploration = "expanded_exploration" // Page 10
    case categoryDirectory   = "category_directory"
    case categoryDetail      = "category_detail"
    case explore             = "explore"
    case more                = "more" // legacy alias; routes to Explore
}


enum ChildKind: String, Codable, Hashable {
    case wordSection, wordPassage, note, noteEditor, studyList, practice, template, templateDraft, history, translationStudio, conversation, settings, onboarding, readingLibrary, writingStudio, draftEditor, translation, languages, language, collection, idiom, idiomPassage, newNote, newStudyList, newTemplate, wordActions, addToStudy, editStudyList, editTemplate, sources, profile
}
struct ChildPage: Hashable {
    let kind: ChildKind
    var key: String = ""
    var index: Int = 0
    var sourceCode: String? = nil
    var inputTruncated = false
    var shareKind: String? = nil
    var targetCode: String? = nil
    var manuscriptId: String? = nil
    var manuscriptLeaf: Int? = nil
    var conversationSpeaker: Int? = nil
    var conversationCount: Int? = nil
    var attachmentId: String? = nil
}
extension WordEntry {
    func sectionItems(_ section: String) -> [String] {
        let values: [String]
        switch section {
        case "Meanings": values = definitions
        case "Synonyms": values = synonyms
        case "Antonyms": values = antonyms
        case "Etymology": values = [etymology]
        case "Usage Examples": values = examples
        case "Related Words": values = relatedWords
        default: values = []
        }
        return values.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }
}
extension TemplateCategory {
    var noteCategory: NoteCategory {
        switch self {
        case .learning, .exam: return .study
        case .writing: return .wordNote
        case .dailyLife: return .personal
        }
    }
}

struct BrowseState: Equatable {
    var collectionQuery: String = ""
    var collectionShowAll: Bool = false
    var notesQuery: String = ""
    var notesCategory: String = "All"
    var notesShowAll: Bool = false
    var studyQuery: String = ""
    var studyFilter: String = "All lists"
    var studyShowAll: Bool = false
    var templateQuery: String = ""
    var templateFilter: String = "All"
    var templateShowAll: Bool = false
    var dictionaryDraft: String = ""
}

extension StudyListItem {
    // Preserve the learned prefix and ignore duplicate or empty IDs.
    func appendingWord(_ id: String) -> StudyListItem {
        guard !id.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty, !wordIds.contains(id) else { return self }
        var next = self
        next.wordIds.append(id)
        next.totalWords = next.wordIds.count
        next.completedWords = min(max(0, completedWords), wordIds.count)
        return next
    }
}

extension StudyListItem {
    func removingWord(_ id: String) -> StudyListItem {
        guard wordIds.contains(id) else { return self }
        let learned = min(max(0, completedWords), wordIds.count)
        let removedLearned = wordIds.prefix(learned).filter { $0 == id }.count
        var next = self
        next.wordIds.removeAll { $0 == id }
        next.totalWords = next.wordIds.count
        next.completedWords = min(max(0, learned - removedLearned), next.totalWords)
        return next
    }
}


// Translation Studio keeps exact dictionary identities and never invents sentence translations.
struct StudioLanguage: Hashable, Identifiable {
    var id: String { code }
    let code: String
    let name: String
}
struct StudioPair: Hashable {
    let source: String
    let target: String
    var encoded: String { source + "|" + target }
    static func decode(_ value: String) -> StudioPair? {
        let parts = value.components(separatedBy: "|")
        guard parts.count == 2, parts[0] != parts[1],
              parts.allSatisfy({ $0.range(of: "^[a-z]{2,8}(-[a-z0-9]{2,8})*$", options: .regularExpression) == $0.startIndex..<$0.endIndex }) else { return nil }
        return StudioPair(source: parts[0], target: parts[1])
    }
}
struct StudioMatch: Hashable {
    let entry: WordEntry
    let translation: WordTranslation
}
struct StudioLookup {
    let sources: [String]
    let matches: [StudioMatch]
}
struct StudioSession: Equatable {
    var draft: String
    var source = ""
    var target = ""
    var submitted = ""
}
func studioLanguageName(_ value: String) -> String {
    (value.components(separatedBy: " (").first ?? value).trimmingCharacters(in: .whitespacesAndNewlines)
}
func studioLanguageCode(_ value: String, languages: [StudioLanguage]) -> String? {
    let name = studioLanguageName(value)
    return languages.first { $0.name.caseInsensitiveCompare(name) == .orderedSame || $0.code.caseInsensitiveCompare(name) == .orderedSame }?.code
}
func studioLookup(_ entries: [WordEntry], source: String, target: String, languages: [StudioLanguage],
                  translations: (WordEntry) -> [WordTranslation]) -> StudioLookup {
    let selected = entries.filter { source.isEmpty || studioLanguageCode($0.language, languages: languages) == source }
    let sources = Array(Set(selected.map { studioLanguageName($0.language) })).sorted()
    var seen = Set<StudioMatch>()
    var matches: [StudioMatch] = []
    for entry in selected {
        let sourceCode = studioLanguageCode(entry.language, languages: languages)
        for match in translations(entry) {
            // Legacy ETL sourceLanguage stores the original target variant.
            // The source is established by the parent dictionary entry.
            guard !match.translated.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                  match.code != sourceCode, target.isEmpty || match.code == target else { continue }
            let candidate = StudioMatch(entry: entry, translation: match)
            if seen.insert(candidate).inserted { matches.append(candidate) }
        }
    }
    return StudioLookup(sources: sources, matches: matches)
}
func rememberStudioPair(_ recent: [StudioPair], pair: StudioPair) -> [StudioPair] {
    Array(([pair] + recent.filter { $0 != pair }).prefix(6))
}


func bilingualNoteBody(_ entry: WordEntry, _ translation: WordTranslation) -> String {
    var lines = [studioLanguageName(entry.language) + ": " + entry.word,
                 translation.language + ": " + translation.translated]
    if !translation.transliteration.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
        lines.append("Transliteration: " + translation.transliteration)
    }
    if let sense = translation.sense, !sense.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
        lines.append("Recorded sense: " + sense)
    }
    return lines.joined(separator: "\n")
}

func translationAlternatives(_ current: WordTranslation, records: [WordTranslation]) -> [WordTranslation] {
    var seen = Set<String>()
    return records.filter {
        $0.code == current.code && $0.id != current.id &&
        !$0.translated.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && seen.insert($0.id).inserted
    }
}


struct TranslationSenseGroup: Hashable, Identifiable {
    var id: String { sense }
    let sense: String
    var records: [WordTranslation]
}

func translationSenseGroups(_ current: WordTranslation, records: [WordTranslation]) -> [TranslationSenseGroup] {
    var groups: [TranslationSenseGroup] = []
    for row in [current] + translationAlternatives(current, records: records) {
        guard !row.translated.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { continue }
        let sense = (row.sense ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        if let index = groups.firstIndex(where: { $0.sense == sense }) { groups[index].records.append(row) }
        else { groups.append(TranslationSenseGroup(sense: sense, records: [row])) }
    }
    return groups
}

func translationMatchesQuery(_ record: WordTranslation, query: String) -> Bool {
    let needle = query.trimmingCharacters(in: .whitespacesAndNewlines)
    return needle.isEmpty || [record.translated, record.transliteration, record.sense ?? "", record.sourceLanguage ?? ""]
        .contains { $0.localizedCaseInsensitiveContains(needle) }
}


struct ConversationTurn: Hashable, Codable {
    let speaker: Int
    let sourceLanguage: String
    let original: String
    let targetLanguage: String
    let translated: String
    let sense: String
    let wordId: String
    let translationId: String
    var machineTranslated = false
}
struct ConversationSession: Equatable, Codable {
    var first = "en"
    var second = "fr"
    var speaker = 0
    var draft = ""
    var autoAdvance = true
    var autoLookup = false
    var turns: [ConversationTurn] = []
    var source: String { speaker == 0 ? first : second }
    var target: String { speaker == 0 ? second : first }
}
let conversationTurnLimit = 100

func acceptConversationTurn(_ session: ConversationSession, candidate: StudioMatch,
                            languages: [StudioLanguage]) -> ConversationSession? {
    let input = session.draft.trimmingCharacters(in: .whitespacesAndNewlines)
    guard session.first != session.second, (0...1).contains(session.speaker), !input.isEmpty,
          session.turns.count < conversationTurnLimit,
          !candidate.translation.translated.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
          studioLanguageCode(candidate.entry.language, languages: languages) == session.source,
          candidate.translation.code == session.target else { return nil }
    var next = session
    next.turns.append(ConversationTurn(speaker: session.speaker, sourceLanguage: studioLanguageName(candidate.entry.language),
        original: input, targetLanguage: candidate.translation.language, translated: candidate.translation.translated,
        sense: candidate.translation.sense ?? "", wordId: candidate.entry.id, translationId: candidate.translation.id))
    next.draft = ""
    if next.autoAdvance { next.speaker = 1 - next.speaker }
    return next
}
func acceptDeviceConversationTurn(_ session: ConversationSession,source: String,target: String,original: String,
                                  translated: String,speaker: Int,count: Int,languages: [StudioLanguage]) -> ConversationSession? {
    guard session.speaker == speaker, session.turns.count == count, count < conversationTurnLimit,
          session.source == source,session.target == target,source != target,
          session.draft.trimmingCharacters(in:.whitespacesAndNewlines) == original,
          !original.isEmpty,original.utf16.count <= 4096,!translated.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty,
          translated.utf16.count <= 16384,
          let from = languages.first(where:{$0.code == source})?.name,
          let to = languages.first(where:{$0.code == target})?.name else { return nil }
    var next = session
    next.turns.append(ConversationTurn(speaker:speaker,sourceLanguage:from,original:original,targetLanguage:to,
        translated:translated,sense:"",wordId:"",translationId:"",machineTranslated:true))
    next.draft = ""
    if next.autoAdvance { next.speaker = 1 - next.speaker }
    return next
}
func conversationNote(_ turns: [ConversationTurn]) -> String {
    var letters: [String] = []
    for turn in turns {
        var lines = ["Correspondent " + String(turn.speaker + 1)]
        lines.append(turn.sourceLanguage + ": " + turn.original)
        lines.append(turn.targetLanguage + ": " + turn.translated)
        if !turn.sense.isEmpty { lines.append("Recorded sense: " + turn.sense) }
        if turn.machineTranslated { lines.append("Machine translation · review before use") }
        letters.append(lines.joined(separator: "\n"))
    }
    return letters.joined(separator: "\n\n")
}


struct ScanLine: Hashable {
    let text: String
    let confidence: Float?
}
struct ScanDraft: Hashable {
    let id: String
    let source: String
    let lines: [ScanLine]
    let truncated: Bool
    var text: String { lines.map(\.text).joined(separator: "\n") }
}
let scanTextLimit = 8192
let scanLineLimit = 150
func prepareScanDraft(id: String, source: String, lines: [ScanLine]) -> ScanDraft {
    var remaining = scanTextLimit
    var truncated = false
    var output: [ScanLine] = []
    for line in lines {
        if line.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { continue }
        let budget = remaining - (output.isEmpty ? 0 : 1)
        if output.count >= scanLineLimit || budget <= 0 { truncated = true; break }
        var cut = ""
        var consumed = 0
        for character in line.text {
            let size = String(character).utf16.count
            if consumed + size > budget { truncated = true; break }
            cut.append(character)
            consumed += size
        }
        if cut.isEmpty { break }
        let confidence = line.confidence.flatMap { $0.isFinite && (0...1).contains($0) ? $0 : nil }
        output.append(ScanLine(text: cut, confidence: confidence))
        remaining = budget - consumed
        if truncated { break }
    }
    return ScanDraft(id: id, source: source, lines: output, truncated: truncated)
}


struct ScanReviewEdit: Equatable {
    var text: String
    var source: String
    var selection = NSRange(location: 0, length: 0)
}
func boundedScanText(_ value: String) -> String {
    if value.utf16.count <= scanTextLimit { return value }
    var output = ""
    var consumed = 0
    for character in value {
        let size = String(character).utf16.count
        if consumed + size > scanTextLimit { break }
        output.append(character)
        consumed += size
    }
    return output
}
func scanReviewLabel(_ confidence: Float?) -> String {
    guard let confidence else { return "Confidence unavailable" }
    return confidence < 0.65 ? "Review suggested" : "Recognized line"
}


let manuscriptByteLimit = 262144
/// Reading sections preserve every paragraph and whitespace; they are not physical page counts.
func manuscriptSections(_ input: String) -> [String] {
    guard !input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return [] }
    var parts: [String] = []
    var start = input.startIndex
    while start < input.endIndex {
        var end = input.index(start, offsetBy: 1800, limitedBy: input.endIndex) ?? input.endIndex
        if end < input.endIndex {
            let threshold = input.index(start, offsetBy: 900)
            if let newline = input[threshold..<end].lastIndex(where: { $0.isNewline }) {
                end = input.index(after: newline)
            } else if let space = input[threshold..<end].lastIndex(of: " ") {
                end = input.index(after: space)
            }
        }
        parts.append(String(input[start..<end]))
        start = end
    }
    return parts
}

struct TranslationManuscript: Identifiable, Equatable, Codable {
    let id: String
    let name: String
    let byteCount: Int
    let sections: [String]
    var source = ""
    var target = ""
    var position = 0
    var bookmarks: Set<Int> = []
    var notes: [Int: String] = [:]
    var translatedSections: [Int: String] = [:]
    var largeType = false
    var spacious = true
    var displayMode = "Original"
    var sourceDescription: String? = nil
    var machineTranslatedLeaves: Set<Int>? = nil
    var text: String { sections.joined() }
}


struct CompanionSession: Equatable {
    var text: String
    var source: String
    var context = ""
    var mode = ""
    var selection = NSRange(location: 0, length: 0)
    var truncated = false
}


/// Explicit private manuscript snapshots. Do not include these in device/cloud backups.
enum ManuscriptShelf {
    private static let maxBytes = 8 * 1024 * 1024
    private struct Archive: Codable { let version: Int; let manuscript: TranslationManuscript }
    // Portable wire format is identical to Android; local iOS snapshots retain their existing schema.
    private struct Portable: Codable {
        let version:Int
        let id:String
        let name:String
        let byteCount:Int
        let sections:[String]
        let source:String
        let target:String
        let position:Int
        let bookmarks:[Int]
        let notes:[String:String]
        let translatedSections:[String:String]
        let largeType:Bool
        let spacious:Bool
        let displayMode:String
        let sourceDescription:String?
        let machineTranslatedLeaves:[Int]?
        init(_ item:TranslationManuscript) {
            version=1;id=item.id;name=item.name;byteCount=item.byteCount;sections=item.sections
            source=item.source;target=item.target;position=item.position;bookmarks=item.bookmarks.sorted()
            notes=Dictionary(uniqueKeysWithValues:item.notes.map{(String($0.key),$0.value)})
            translatedSections=Dictionary(uniqueKeysWithValues:item.translatedSections.map{(String($0.key),$0.value)})
            largeType=item.largeType;spacious=item.spacious;displayMode=item.displayMode
            sourceDescription=item.sourceDescription ?? "";machineTranslatedLeaves=(item.machineTranslatedLeaves ?? []).sorted()
        }
        func manuscript() throws -> TranslationManuscript {
            guard version==1,ManuscriptShelf.safe(id),bookmarks.count<=1024,
                  (machineTranslatedLeaves ?? []).count<=1024 else{throw CocoaError(.fileReadCorruptFile)}
            func indexed(_ values:[String:String]) throws ->[Int:String] {
                guard values.count<=1024 else{throw CocoaError(.fileReadCorruptFile)}
                var result:[Int:String]=[:]
                for (key,value) in values {
                    guard let index=Int(key),String(index)==key else{throw CocoaError(.fileReadCorruptFile)}
                    result[index]=value
                }
                return result
            }
            return try TranslationManuscript(id:id,name:name,byteCount:byteCount,sections:sections,source:source,target:target,
                position:position,bookmarks:Set(bookmarks),notes:indexed(notes),translatedSections:indexed(translatedSections),
                largeType:largeType,spacious:spacious,displayMode:displayMode,sourceDescription:sourceDescription,
                machineTranslatedLeaves:Set(machineTranslatedLeaves ?? []))
        }
    }
    static func exportCopy(_ item:TranslationManuscript)throws->Data {
        guard valid(item) else{throw CocoaError(.fileWriteUnknown)}
        let bytes=try JSONEncoder().encode(Portable(item))
        guard bytes.count<=maxBytes else{throw CocoaError(.fileWriteUnknown)}
        return bytes
    }
    static func readCopy(_ data:Data)throws->TranslationManuscript {
        guard (1...maxBytes).contains(data.count) else{throw CocoaError(.fileReadTooLarge)}
        let item=try JSONDecoder().decode(Portable.self,from:data).manuscript()
        guard valid(item) else{throw CocoaError(.fileReadCorruptFile)}
        return TranslationManuscript(id:UUID().uuidString,name:item.name,byteCount:item.byteCount,sections:item.sections,
            source:item.source,target:item.target,position:item.position,bookmarks:item.bookmarks,notes:item.notes,
            translatedSections:item.translatedSections,largeType:item.largeType,spacious:item.spacious,
            displayMode:item.displayMode,sourceDescription:item.sourceDescription,machineTranslatedLeaves:item.machineTranslatedLeaves)
    }
    private static func directory(create: Bool) throws -> URL {
        guard let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else {
            throw CocoaError(.fileNoSuchFile)
        }
        var url = base.appendingPathComponent("ManuscriptShelf", isDirectory: true)
        if create {
            try FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try url.setResourceValues(values)
        }
        return url
    }
    private static func safe(_ id: String) -> Bool {
        (1...100).contains(id.utf8.count) && id.utf8.allSatisfy {
            (65...90).contains($0) || (97...122).contains($0) || (48...57).contains($0) || $0 == 45
        }
    }
    private static func valid(_ item: TranslationManuscript) -> Bool {
        safe(item.id) && !item.name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
        item.name.utf16.count <= 1024 && (1...manuscriptByteLimit).contains(item.byteCount) &&
        (1...1024).contains(item.sections.count) && item.sections.allSatisfy { !$0.isEmpty } &&
        !item.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
        item.text.utf8.count <= manuscriptByteLimit && !item.text.contains("\u{0}") &&
        item.sections.indices.contains(item.position) && item.bookmarks.allSatisfy { item.sections.indices.contains($0) } &&
        item.notes.allSatisfy { item.sections.indices.contains($0.key) && $0.value.utf16.count <= 32768 } &&
        item.translatedSections.allSatisfy { item.sections.indices.contains($0.key) && $0.value.utf16.count <= 65536 } &&
        item.source.utf16.count <= 40 && item.target.utf16.count <= 40 &&
        (item.sourceDescription?.utf16.count ?? 0) <= 300 &&
        (item.machineTranslatedLeaves ?? []).allSatisfy { item.translatedSections[$0] != nil } &&
        ["Original", "Translation", "Facing leaves"].contains(item.displayMode)
    }
    static func load() -> (items: [TranslationManuscript], hasUnreadable: Bool) {
        do {
            let folder = try directory(create: false)
            guard FileManager.default.fileExists(atPath: folder.path) else { return ([],false) }
            let files = try FileManager.default.contentsOfDirectory(at: folder, includingPropertiesForKeys: [.fileSizeKey,.isRegularFileKey], options: [.skipsHiddenFiles])
                .filter { $0.pathExtension == "json" }.sorted { $0.lastPathComponent < $1.lastPathComponent }
            let items = files.prefix(8).compactMap { url -> TranslationManuscript? in
                guard let info = try? url.resourceValues(forKeys: [.fileSizeKey,.isRegularFileKey]),
                    info.isRegularFile == true, let size = info.fileSize, (1...maxBytes).contains(size),
                    let data = try? Data(contentsOf: url), data.count <= maxBytes,
                    let archive = try? JSONDecoder().decode(Archive.self, from: data), archive.version == 1,
                    archive.manuscript.id == url.deletingPathExtension().lastPathComponent,
                    valid(archive.manuscript) else { return nil }
                return archive.manuscript
            }
            return (items,items.count != files.count)
        } catch { return ([],true) }
    }
    static func save(_ item: TranslationManuscript) -> Bool {
        do {
            guard valid(item) else { return false }
            let data = try JSONEncoder().encode(Archive(version: 1, manuscript: item))
            guard data.count <= maxBytes else { return false }
            let folder = try directory(create: true)
            let url = folder.appendingPathComponent(item.id + ".json")
            let names = try FileManager.default.contentsOfDirectory(atPath: folder.path).filter { $0.hasSuffix(".json") }
            guard names.contains(url.lastPathComponent) || names.count < 8 else { return false }
            try data.write(to: url, options: [.atomic,.completeFileProtectionUntilFirstUserAuthentication])
            return true
        } catch { return false }
    }
    static func remove(_ id: String) -> Bool {
        guard safe(id) else { return false }
        do {
            let url = try directory(create: false).appendingPathComponent(id + ".json")
            if FileManager.default.fileExists(atPath: url.path) { try FileManager.default.removeItem(at: url) }
            return true
        } catch { return false }
    }
    static func clear() -> Bool {
        do {
            let folder = try directory(create: false)
            if FileManager.default.fileExists(atPath: folder.path) { try FileManager.default.removeItem(at: folder) }
            return true
        } catch { return false }
    }
}
