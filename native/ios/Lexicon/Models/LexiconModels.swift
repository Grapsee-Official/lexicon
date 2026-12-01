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
    var originPeriod: String = "Late 18th c."
    var frequency: String = "High"
    var level: String = "Intermediate"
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
    case home, dictionary, search, collections, more
}

enum NoteCategory: String, Codable, CaseIterable {
    case personal = "Personal"
    case wordNote = "Word Note"
    case study = "Study"
    case idea = "Idea"
}

struct NoteItem: Codable, Identifiable, Hashable {
    let id: String
    var category: NoteCategory
    var title: String
    var body: String
    var dateLabel: String
    var bookmarked: Bool = false
    var illustration: String? = nil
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
    case more                = "more"
}


enum ChildKind: String, Codable, Hashable {
    case wordSection, wordPassage, note, noteEditor, studyList, practice, template, templateDraft, history, translationStudio, conversation, settings, onboarding, readingLibrary, writingStudio, draftEditor, translation, languages, language, collection, idiom, idiomPassage, newNote, newStudyList, newTemplate, wordActions, addToStudy, editStudyList, editTemplate, sources
}
struct ChildPage: Hashable {
    let kind: ChildKind
    var key: String = ""
    var index: Int = 0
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
