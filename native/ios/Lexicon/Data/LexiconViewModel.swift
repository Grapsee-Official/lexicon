//
//  LexiconViewModel.swift
//  Lexicon
//

import Foundation
import SwiftUI
import AVFoundation

struct ChildReadingFilters: Equatable {
    var languageQuery = ""
    var languageEntryQuery = ""
    var languageEntryScope = "Words"
    var languageEntryLimit = 50
    var atlasFilter = "All languages"
    var offlineAvailabilityFilter = "All languages"
    var familyFilter = "All families"
    var relationshipQuery = ""
    var relationshipFilter = "All relationships"
    var usageQuery = ""
    var shelfQuery = ""
    var shelfLanguage = "All languages"
    var shelfSort = "Recently saved"
    var shelfLimit = 50
}

@MainActor
final class LexiconViewModel: ObservableObject {

    private let nativeSpeech = AVSpeechSynthesizer()

    @Published var activeTab: LexiconTab = .home
    @Published var route: ScreenRoute = .home
    @Published var routeHistory: [ScreenRoute] = []
    private struct ReadingContext {
        let word: WordEntry
        let query: String
        let categoryId: String
        let collectionFilter: String
        let expanded: Bool
        let scope: String
        let language: String
        let partOfSpeech: String
        let difficulty: String
        let sort: String
        let childPage: ChildPage?
        let tab: LexiconTab
        let draft: String
        let browse: BrowseState
        let pageId: UUID
    }
    private var readingHistory: [ReadingContext] = []
    @Published var childPage: ChildPage? = nil
    @Published private(set) var pageId = UUID()
    private var childFilters: [UUID: ChildReadingFilters] = [:]
    private var readingAnchors: [UUID: String] = [:]
    private var studioSessions: [UUID: StudioSession] = [:]
    private var companionSessions: [UUID: CompanionSession] = [:]
    private var writingDraftSessions: [UUID: WritingDraftSession] = [:]
    private var editorialSessions: [UUID: EditorialSession] = [:]
    private var familyNavigationSessions: [UUID: FamilyNavigationSession] = [:]
    func familyNavigationSession(for id:UUID)->FamilyNavigationSession? {familyNavigationSessions[id]}
    func rememberFamilyNavigationSession(_ session:FamilyNavigationSession,for id:UUID){
        guard id == pageId || readingHistory.contains(where:{$0.pageId==id}) else{return}
        familyNavigationSessions[id]=session
    }
    private var vocabularyRevisionSessions: [UUID: VocabularyRevisionSession] = [:]
    func vocabularyRevisionSession(for id: UUID) -> VocabularyRevisionSession? { vocabularyRevisionSessions[id] }
    func rememberVocabularyRevisionSession(_ session: VocabularyRevisionSession,for id:UUID) {
        guard id == pageId || readingHistory.contains(where:{$0.pageId==id}) else{return}
        vocabularyRevisionSessions[id]=session
    }
    private var guidedWritingSessions: [UUID: GuidedWritingSession] = [:]
    private var parallelReadingSessions: [UUID: ParallelReadingSession] = [:]
    func parallelReadingSession(for id: UUID) -> ParallelReadingSession? { parallelReadingSessions[id] }
    func rememberParallelReadingSession(_ session: ParallelReadingSession,for id: UUID) {
        guard id == pageId || readingHistory.contains(where: { $0.pageId == id }) else { return }
        parallelReadingSessions[id] = session
    }
    func guidedWritingSession(for id: UUID) -> GuidedWritingSession? { guidedWritingSessions[id] }
    func rememberGuidedWritingSession(_ session: GuidedWritingSession,for id: UUID) {
        guard id == pageId || readingHistory.contains(where: { $0.pageId == id }) else { return }
        guidedWritingSessions[id] = session
    }
    func editorialSession(for id: UUID) -> EditorialSession? { editorialSessions[id] }
    func rememberEditorialSession(_ session: EditorialSession,for id: UUID) {
        guard id == pageId || readingHistory.contains(where: { $0.pageId == id }) else { return }
        editorialSessions[id] = session
    }
    func writingDraftSession(for id: UUID) -> WritingDraftSession? { writingDraftSessions[id] }
    func rememberWritingDraftSession(_ session: WritingDraftSession,for id: UUID) {
        guard id == pageId || readingHistory.contains(where: { $0.pageId == id }) else { return }
        writingDraftSessions[id] = session
    }
    func companionSession(for id: UUID) -> CompanionSession? { companionSessions[id] }
    func rememberCompanionSession(_ session: CompanionSession, for id: UUID) {
        guard id == pageId || readingHistory.contains(where: { $0.pageId == id }) else { return }
        companionSessions[id] = session
    }
    @Published var browse = BrowseState()
    @Published var conversation = ConversationSession()
    @Published private(set) var manuscripts: [TranslationManuscript] = []
    @Published private(set) var keptManuscriptIds: Set<String> = []
    @Published private(set) var dirtyManuscriptIds: Set<String> = []
    @Published private(set) var manuscriptStorageWarning = false
    @discardableResult
    func importManuscript(_ document: TranslationManuscript) -> Bool {
        if manuscripts.contains(where: { $0.id == document.id }) { return true }
        guard manuscripts.count < 8 else { return false }
        manuscripts.append(document)
        return true
    }
    func restoreManuscriptCopy(_ document:TranslationManuscript)->Bool {
        guard manuscripts.count<8,!manuscripts.contains(where:{$0.id==document.id}),ManuscriptShelf.save(document) else{return false}
        manuscripts.append(document);keptManuscriptIds.insert(document.id)
        return true
    }
    func editManuscript(_ id: String, update: (inout TranslationManuscript) -> Void) {
        guard let index = manuscripts.firstIndex(where: { $0.id == id }) else { return }
        var edited = manuscripts[index]
        update(&edited)
        guard edited != manuscripts[index] else { return }
        manuscripts[index] = edited
        dirtyManuscriptIds.insert(id)
    }
    func keepManuscript(_ id: String) -> Bool {
        guard let item = manuscripts.first(where: { $0.id == id }),
              ManuscriptShelf.save(item) else { return false }
        keptManuscriptIds.insert(id)
        dirtyManuscriptIds.remove(id)
        return true
    }
    @discardableResult
    func removeManuscript(_ id: String) -> Bool {
        if keptManuscriptIds.contains(id) && !ManuscriptShelf.remove(id) { return false }
        manuscripts.removeAll { $0.id == id }
        keptManuscriptIds.remove(id); dirtyManuscriptIds.remove(id)
        return true
    }
    func clearManuscriptShelf() -> Bool {
        guard ManuscriptShelf.clear() else { return false }
        manuscripts = []; keptManuscriptIds = []; dirtyManuscriptIds = []; manuscriptStorageWarning = false
        return true
    }
    @Published private(set) var scanDrafts: [ScanDraft] = []
    private var scanReviewEdits: [String: ScanReviewEdit] = [:]

    func scanReviewEdit(for draft: ScanDraft) -> ScanReviewEdit {
        scanReviewEdits[draft.id] ?? ScanReviewEdit(text: draft.text, source: draft.source)
    }
    func rememberScanReview(_ edit: ScanReviewEdit, id: String) {
        guard scanDrafts.contains(where: { $0.id == id }) else { return }
        scanReviewEdits[id] = edit
    }

    func openScanReview(_ draft: ScanDraft) {
        scanDrafts = Array((scanDrafts.filter { $0.id != draft.id } + [draft]).suffix(8))
        let live = Set(scanDrafts.map(\.id))
        scanReviewEdits = scanReviewEdits.filter { live.contains($0.key) }
        openChild(ChildPage(kind: .translationStudio, key: draft.id, index: 2))
    }

    @Published var selectedWord: WordEntry? = nil
    @Published var detailWord: WordEntry = LexiconData.serendipityEntry
    @Published var detailExpanded36: Bool = false

    @Published var searchOpen: Bool = false
    @Published var menuOpen: Bool = false

    // Native library navigation: independent of SwiftUI sheet presentation
    // timing, so users and cold-launch screenshot tests see the same routes.
    @Published var libraryOpen: Bool = false
    @Published var libraryArticleId: String? = nil

    @Published var searchQuery: String = "serendipity"
    @Published var discoveryDraft: String = ""
    @Published var collectionFilter: String = "All"
    @Published var selectedCategoryId: String = "vocabulary"
    @Published var searchScopeTab: String = "All"
    @Published var filterLanguage: String = "All Languages"
    @Published var filterPos: String = "All Types"
    @Published var filterDifficulty: String = "Any Level"
    @Published var filterSort: String = "Relevance"

    @Published var savedWordIds: [String] = ["serendipity", "ethereal", "tranquility"]
    @Published var favoriteWordIds: [String] = ["serendipity", "solitude", "wanderlust", "eloquence"]
    @Published var recentSearches: [String] = []
    @Published private(set) var recentSearchDates: [String: Date] = [:]
    @Published private(set) var recordsSearchHistory = true
    @Published private(set) var recordsViewedHistory = true
    @Published var popularSearches: [String] = ["serendipity", "eloquence", "nostalgia", "tranquility", "wanderlust"]
    @Published var bookmarkedArticleIds: Set<String> =
        Set(UserDefaults.standard.stringArray(forKey: "lexicon.articleBookmarks") ?? [])
    @Published var recentlyViewedIds: [String] = []
    @Published private(set) var recentlyViewedDates: [String: Date] = [:]

    @Published var notes: [NoteItem] = LexiconData.defaultNotes
    @Published var studyLists: [StudyListItem] = LexiconData.defaultStudyLists
    @Published var templates: [VocabTemplate] = LexiconData.defaultTemplates
    @Published var todayStudiedWords: Int = 0
    @Published var todayGoalWords: Int = 10
    @Published var dayStreak: Int = 0
    @Published var wordBuilderOpen: Bool = false
    @Published var isOfflinePackReady: Bool = true
    @Published private(set) var catalogInfo: CatalogInfo? = nil
    @Published private(set) var catalogLoading = true
    @Published private(set) var importedCatalogPresent = false
    @Published private(set) var catalogAcquisitionStatus = ""
    private var catalog: OfflineCatalog?
    @Published var isLoading: Bool = false
    @Published var errorBanner: String? = nil

    @Published var snapshotOutPath: String? = nil
    @Published var snapshotSyncDir: String? = nil

    lazy var engine: LexiconEngine = {
        let eng = LexiconEngine()
        _ = eng.loadDatabase(dbDir: ":embedded:")
        return eng
    }()

    private let savedKey = "lexicon.savedWordIds"
    private let recentKey = "lexicon.recentSearches"
    private let favoriteKey = "lexicon.favoriteWordIds"
    private let viewedKey = "lexicon.recentlyViewedIds"
    private let notesKey = "lexicon.notes"
    private let studyKey = "lexicon.studyLists"
    private let templatesKey = "lexicon.templates"
    private let todayKey = "lexicon.todayStudy"
    private let studyDateKey = "lexicon.studyDate"
    private let lastPracticeDateKey = "lexicon.lastPracticeDate"
    private let streakKey = "lexicon.dayStreak"
    private var loadedStudyDate: String? = nil

    private var todayDate: String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.string(from: Date())
    }

    init() {
        let defaults = UserDefaults.standard
        let existingKeys = [savedKey,recentKey,favoriteKey,viewedKey,notesKey,studyKey,templatesKey,"lexora.profile.name","lexora.profile.language"]
        let firstLaunch = defaults.object(forKey:"lexora.profile.setupSeen") == nil && !existingKeys.contains { defaults.object(forKey:$0) != nil } && !ProcessInfo.processInfo.arguments.contains("-lexoraTab")
        loadPersisted()
        let retained = ManuscriptShelf.load()
        manuscripts = retained.items
        keptManuscriptIds = Set(retained.items.map(\.id))
        manuscriptStorageWarning = retained.hasUnreadable
        todayGoalWords = min(50,max(1,UserDefaults.standard.object(forKey:"lexora.learning.daily-goal") as? Int ?? 10))
        loadedStudyDate = todayDate
        applyLaunchArguments()
        if firstLaunch && route == .home && childPage == nil {
            defaults.set(true,forKey:"lexora.profile.setupSeen")
            openChild(ChildPage(kind:.onboarding))
        }
        loadBundledCatalog()
    }

    func recheckBundledCatalog() {
        guard !catalogLoading else { return }
        catalogLoading = true
        loadBundledCatalog()
    }

    private func loadBundledCatalog() {
        #if DEBUG
        let allowDevelopment = true
        #else
        let allowDevelopment = false
        #endif
        Task { [weak self] in
            let opened = await Task.detached(priority: .utility) {
                OfflineCatalog.openPreferred(allowDevelopment: allowDevelopment)
            }.value
            guard let self else { return }
            self.catalog = opened
            self.catalogInfo = opened?.info
            self.importedCatalogPresent = OfflineCatalog.hasImported()
            self.catalogAcquisitionStatus = self.importedCatalogPresent && opened?.info.imported != true
                ? "The imported catalogue could not be verified. Bundled or starter resources are active; the imported files are retained." : ""
            self.catalogLoading = false
        }
    }

    func installLocalCatalog(folder: URL) {
        guard !catalogLoading else { return }
        catalogLoading = true
        catalogAcquisitionStatus = "Copying and verifying the selected catalogue…"
        #if DEBUG
        let allowDevelopment = true
        #else
        let allowDevelopment = false
        #endif
        Task {
            let opened = await Task.detached(priority:.utility) {
                try? OfflineCatalog.installLocal(folder:folder,allowDevelopment:allowDevelopment)
            }.value
            if let opened {
                catalog = opened
                catalogInfo = opened.info
                importedCatalogPresent = true
                catalogAcquisitionStatus = "Local catalogue installed. Cleaning former copies…"
                await Task.detached(priority:.utility) { OfflineCatalog.pruneImported() }.value
                catalogAcquisitionStatus = "Local catalogue installed."
                catalogLoading = false
            } else {
                catalogLoading = false
                catalogAcquisitionStatus = "Installation failed. Check the staged files, coverage, checksum and free storage. Your existing dictionary is unchanged."
            }
        }
    }
    func restoreBundledCatalog() {
        guard !catalogLoading else { return }
        catalogLoading = true
        catalogAcquisitionStatus = "Restoring bundled resources…"
        #if DEBUG
        let allowDevelopment = true
        #else
        let allowDevelopment = false
        #endif
        Task {
            let result = await Task.detached(priority:.utility) { () -> (Bool,OfflineCatalog?) in
                let bundled = OfflineCatalog.openBundled(allowDevelopment:allowDevelopment)
                do { try OfflineCatalog.forgetImported();return (true,bundled) }
                catch { return (false,nil) }
            }.value
            if result.0 {
                catalog = result.1
                catalogInfo = result.1?.info
                importedCatalogPresent = false
                catalogAcquisitionStatus = "Removing former copies…"
                await Task.detached(priority:.utility) { OfflineCatalog.pruneImported() }.value
                catalogAcquisitionStatus = result.1 == nil ? "Imported catalogue removed. Starter resources remain." : "Bundled catalogue restored."
                catalogLoading = false
            } else {
                catalogLoading = false
                catalogAcquisitionStatus = "Unable to restore bundled resources."
            }
        }
    }

    private func applyLaunchArguments() {
        let args = ProcessInfo.processInfo.arguments
        if let idx = args.firstIndex(of: "-lexoraTab"), idx + 1 < args.count {
            let tabArg = args[idx + 1].lowercased()
            switch tabArg {
            case "home": setActiveTab(.home)
            case "dictionary": setActiveTab(.dictionary)
            case "search": setActiveTab(.search)
            case "collections": setActiveTab(.collections)
            case "more", "explore": setActiveTab(.explore)
            default: break
            }
        }
        if let idx = args.firstIndex(of: "-lexiconScreen"), idx + 1 < args.count {
            let scr = args[idx + 1].lowercased()
            applyScreenName(scr)
        }
        if let idx = args.firstIndex(of: "-lexoraWord"), idx + 1 < args.count {
            let wordArg = args[idx + 1]
            if let match = searchWords(wordArg, limit: 1).first {
                detailWord = match
                navigate(to: .wordDetail, word: match)
            }
        }
        if let idx = args.firstIndex(of: "-lexoraSnapshotOut"), idx + 1 < args.count {
            snapshotOutPath = args[idx + 1]
        }
        if let idx = args.firstIndex(of: "-lexiconSnapshotSyncDir"), idx + 1 < args.count {
            snapshotSyncDir = args[idx + 1]
        }
    }

    func applyScreenName(_ scr: String) {
        // QA snapshot-sync drives screens sequentially in one process: reset
        // library state first so child pages are not masked by an earlier
        // library_article capture (library/library_article cases re-open it).
        closeLibrary()
        switch scr {
        case "1", "dictionary_home", "dict_home":
            navigate(to: .dictionaryHome)
        case "2", "wotd", "word_of_the_day":
            navigate(to: .wordOfTheDay, word: LexiconData.serendipityEntry)
        case "3", "word_detail", "detail":
            navigate(to: .wordDetail, word: LexiconData.serendipityEntry)
        case "4", "collections":
            navigate(to: .collections)
        case "5", "notes", "my_notes":
            navigate(to: .myNotes)
        case "6", "study_lists", "study":
            navigate(to: .studyLists)
        case "7", "templates", "quick_templates":
            navigate(to: .quickTemplates)
        case "8", "search", "search_discovery":
            navigate(to: .searchDiscovery)
        case "9", "results", "search_results":
            searchQuery = "serendipity"
            navigate(to: .searchResults, word: LexiconData.serendipityEntry)
        case "10", "expanded", "expanded_exploration":
            navigate(to: .expandedExploration, word: LexiconData.serendipityEntry, expand36: false)
        case "10_expanded", "translations":
            navigate(to: .expandedExploration, word: LexiconData.serendipityEntry, expand36: true)
        case "home":
            setActiveTab(.home)
        case "library":
            openLibrary()
        case "library_article":
            openLibrary(articleId: LexiconData.articles.first?.id)
        case "translation_studio":
            openChild(ChildPage(kind: .translationStudio, key: "serendipity", index: 0))
        case "conversation":
            openChild(ChildPage(kind: .conversation, key: "", index: 0))
        case "voice_interpreter":
            openChild(ChildPage(kind: .conversation, key: "", index: 1))
        case "camera_translator":
            openChild(ChildPage(kind: .translationStudio, key: "", index: 1))
        case "scan_review":
            openChild(ChildPage(kind: .translationStudio, key: "serendipity", index: 2))
        case "document_translation":
            openChild(ChildPage(kind: .translationStudio, key: "", index: 3))
        case "selected_text":
            openChild(ChildPage(kind: .translationStudio, key: "serendipity", index: 5))
        case "draft_editor":
            openChild(ChildPage(kind: .draftEditor, key: "", index: 0))
        case "more", "explore":
            setActiveTab(.explore)
        case "profile":
            openProfile()
        case "sidebar":
            setSidebarOpen(true)
        default:
            break
        }
    }

    func openLibrary(articleId: String? = nil) {
        let validArticle = articleId.flatMap { id in
            LexiconData.articles.first(where: { $0.id == id })?.id
        }
        searchOpen = false
        menuOpen = false
        libraryArticleId = validArticle
        childPage = nil
        routeHistory = []
        readingHistory = []
        readingAnchors.removeAll()
        childFilters.removeAll()
        studioSessions.removeAll()
        companionSessions.removeAll()
        writingDraftSessions.removeAll()
        editorialSessions.removeAll()
        vocabularyRevisionSessions.removeAll()
        familyNavigationSessions.removeAll()
        guidedWritingSessions.removeAll()
        parallelReadingSessions.removeAll()
        pageId = UUID()
        libraryOpen = true
        activeTab = .home
        route = .home
    }

    func openLibraryArticle(_ id: String) {
        openLibrary(articleId: id)
    }

    func closeLibrary() {
        libraryOpen = false
        libraryArticleId = nil
    }

    private func readingContext() -> ReadingContext {
        ReadingContext(word: detailWord, query: searchQuery,
                       categoryId: selectedCategoryId, collectionFilter: collectionFilter,
                       expanded: detailExpanded36, scope: searchScopeTab,
                       language: filterLanguage, partOfSpeech: filterPos,
                       difficulty: filterDifficulty, sort: filterSort,
                       childPage: childPage, tab: activeTab, draft: discoveryDraft, browse: browse, pageId: pageId)
    }

    func openChild(_ page: ChildPage, word: WordEntry? = nil) {
        guard childPage != page || (word != nil && word?.id != detailWord.id) else { return }
        routeHistory.append(route)
        readingHistory.append(readingContext())
        if let word { detailWord = word }
        menuOpen = false
        childPage = page
        pageId = UUID()
        selectedWord = nil
        searchOpen = false
    }

    func navigate(to target: ScreenRoute, word: WordEntry? = nil, expand36: Bool = false,
                  query: String? = nil, categoryId: String? = nil, collection: String? = nil) {
        closeLibrary()
        let nextTab: LexiconTab
        switch target {
        case .home:
            nextTab = .home
        case .dictionaryHome, .categoryDirectory, .categoryDetail, .wordOfTheDay, .wordDetail, .searchResults, .expandedExploration:
            nextTab = .dictionary
        case .searchDiscovery:
            nextTab = .search
        case .collections, .myNotes, .studyLists, .quickTemplates:
            nextTab = .collections
        case .more, .explore:
            nextTab = .explore
        }
        routeHistory.append(route)
        let reading = readingContext()
        readingHistory.append(reading)
        childPage = nil
        pageId = UUID()
        if let query { searchQuery = query }
        if let categoryId { selectedCategoryId = categoryId }
        if let collection { collectionFilter = collection }
        if let w = word ?? (target == .wordOfTheDay ? LexiconData.featuredWord() : nil) {
            detailWord = w
            if recordsViewedHistory {
                recentlyViewedIds = Array(([w.id] + recentlyViewedIds.filter { $0 != w.id }).prefix(8))
                recentlyViewedDates[w.id] = Date()
                recentlyViewedDates = recentlyViewedDates.filter { recentlyViewedIds.contains($0.key) }
                persistViewed()
            }
        }
        detailExpanded36 = expand36
        activeTab = nextTab
        route = target
        menuOpen = false
        searchOpen = false
        selectedWord = nil
    }

    func navigateBack() {
        if libraryOpen {
            if libraryArticleId != nil {
                libraryArticleId = nil
            } else {
                closeLibrary()
            }
            return
        }
        let prev = routeHistory.last ?? .home
        if !routeHistory.isEmpty { routeHistory.removeLast() }
        let reading = readingHistory.popLast()
        readingAnchors.removeValue(forKey: pageId)
        childFilters.removeValue(forKey: pageId)
        studioSessions.removeValue(forKey: pageId)
        companionSessions.removeValue(forKey: pageId)
        writingDraftSessions.removeValue(forKey: pageId)
        editorialSessions.removeValue(forKey: pageId)
        vocabularyRevisionSessions.removeValue(forKey: pageId)
        familyNavigationSessions.removeValue(forKey: pageId)
        guidedWritingSessions.removeValue(forKey: pageId)
        parallelReadingSessions.removeValue(forKey: pageId)
        pageId = reading?.pageId ?? UUID()
        switch prev {
        case .home: activeTab = .home
        case .dictionaryHome, .categoryDirectory, .categoryDetail, .wordOfTheDay, .wordDetail, .searchResults, .expandedExploration:
            activeTab = .dictionary
        case .searchDiscovery: activeTab = .search
        case .collections, .myNotes, .studyLists, .quickTemplates: activeTab = .collections
        case .more, .explore: activeTab = .explore
        }
        searchOpen = false
        selectedWord = nil
        childPage = reading?.childPage
        if let reading {
            activeTab = reading.tab
            discoveryDraft = reading.draft
            browse = reading.browse
            detailWord = reading.word
            searchQuery = reading.query
            selectedCategoryId = reading.categoryId
            collectionFilter = reading.collectionFilter
            searchScopeTab = reading.scope
            filterLanguage = reading.language
            filterPos = reading.partOfSpeech
            filterDifficulty = reading.difficulty
            filterSort = reading.sort
        }
        detailExpanded36 = reading?.expanded ?? (prev == .expandedExploration)
        route = prev
    }

    func setActiveTab(_ tab: LexiconTab) {
        closeLibrary()
        activeTab = tab
        routeHistory = []
        readingHistory = []
        readingAnchors.removeAll()
        childFilters.removeAll()
        studioSessions.removeAll()
        companionSessions.removeAll()
        writingDraftSessions.removeAll()
        editorialSessions.removeAll()
        vocabularyRevisionSessions.removeAll()
        familyNavigationSessions.removeAll()
        guidedWritingSessions.removeAll()
        parallelReadingSessions.removeAll()
        pageId = UUID()
        childPage = nil
        menuOpen = false
        searchOpen = false
        switch tab {
        case .home: route = .home
        case .dictionary: route = .dictionaryHome
        case .search: route = .searchDiscovery
        case .collections: route = .collections
        case .more, .explore: route = .explore
        }
    }

    /// Sidebar (application management) overlay; orthogonal to route/history.
    func setSidebarOpen(_ open: Bool) { menuOpen = open }

    /// Avatar entry point: local (offline) profile, never a sign-in wall.
    func openProfile() {
        menuOpen = false
        openChild(ChildPage(kind: .profile))
    }

    func openSettingsPage(_ index: Int) {
        menuOpen = false
        openChild(ChildPage(kind: .settings, index: index))
    }

    func studioSession(for id: UUID) -> StudioSession? { studioSessions[id] }

    func rememberStudioSession(_ session: StudioSession, for id: UUID) {
        guard id == pageId || readingHistory.contains(where: { $0.pageId == id }) else { return }
        studioSessions[id] = session
    }

    func childReadingFilters(for id: UUID) -> ChildReadingFilters { childFilters[id] ?? ChildReadingFilters() }

    func rememberChildReadingFilters(_ filters: ChildReadingFilters, for id: UUID) {
        childFilters[id] = filters
    }

    func readingAnchor(for id: UUID) -> String? { readingAnchors[id] }

    func rememberReadingAnchor(_ anchor: String, for id: UUID) {
        guard id == pageId || readingHistory.contains(where: { $0.pageId == id }) else { return }
        readingAnchors[id] = anchor
    }

    func openCategory(_ id: String) {
        guard LexiconData.categories.contains(where: { $0.id == id }) else { return }
        navigate(to: .categoryDetail, categoryId: id)
    }

    func resolveWord(_ id: String) -> WordEntry? {
        LexiconData.dictionary.first { $0.id == id } ?? catalog?.byId(id)
            ?? engine.getWordById(id: id).flatMap { $0.id == id ? $0 : nil }
    }

    func translationEntries(_ word: String, sourceName: String? = nil) -> [WordEntry] {
        let clean = word.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return [] }
        let bundled = LexiconData.dictionary.filter {
            $0.word.compare(clean, options: .caseInsensitive) == .orderedSame &&
            (sourceName == nil || studioLanguageName($0.language).caseInsensitiveCompare(sourceName ?? "") == .orderedSame)
        }
        let installed = catalog?.exact(clean, preferredLanguage: sourceName) ?? []
        var seen = Set<String>()
        return (installed + bundled).filter { seen.insert($0.id).inserted }
    }

    func translationsFor(_ word: WordEntry) -> [WordTranslation] {
        guard let catalog else { return LexiconData.translationsFor(word) }
        // Spelling and grammatical class alone cannot prove sense identity.
        if catalog.byId(word.id) != nil { return catalog.translations(word.id) }
        return LexiconData.translationsFor(word)
    }

    func catalogWords(_ code: String, offset: Int, limit: Int = 100) -> [WordEntry] {
        catalog?.browse(code, offset: offset, limit: limit) ?? []
    }

    func searchCatalogLanguage(_ code:String,query:String,scope:String,limit:Int) -> [WordEntry] {
        guard let catalog,let language = catalog.info.languages.first(where: { $0.code == code }),
            !query.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty,["Words","Meanings","Examples"].contains(scope) else { return [] }
        return catalog.search(query,scope:scope,language:language.name,limit:min(1000,max(1,limit)),languageCode:code)
    }

    func wordSources(_ word: WordEntry) -> [String] { catalog?.sources(word.id) ?? [] }

    func lookupCategoryTerm(_ term: String) {
        submitSearch(term, dictionaryLookup: true)
    }

    /// A selected word must never resolve silently to an unrelated fuzzy match.
    func lookupSelectedText(_ text: String) {
        let term = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !term.isEmpty else { return }
        let catalogMatches = catalog?.exact(term) ?? []
        if catalogMatches.count > 1 { lookupCategoryTerm(term); return }
        let exact = catalogMatches.first ?? LexiconData.dictionary.first { $0.word.caseInsensitiveCompare(term) == .orderedSame }
            ?? engine.lookup(word: term).flatMap { $0.word.caseInsensitiveCompare(term) == .orderedSame ? $0 : nil }
        if let exact {
            addRecentSearch(term)
            openWord(exact)
        } else {
            lookupCategoryTerm(term)
        }
    }

    func openCollectionFilter(_ filter: String) {
        navigate(to: .collections, collection: ["All", "Favorites", "Bookmarks"].contains(filter) ? filter : "All")
    }

    private func pronunciationTag(_ language:String) -> String? {
        let base = String(language.split(separator:"(").first ?? "").trimmingCharacters(in:.whitespaces)
        if base.caseInsensitiveCompare("English") == .orderedSame { return "en-GB" }
        return LexiconData.thirtySixLanguages.first { $0.0.caseInsensitiveCompare(base) == .orderedSame }.map {
            $0.1 == "no" ? "nb-NO" : $0.1 == "zh" ? "zh-CN" : $0.1
        }
    }

    private func pronunciationVoices(_ language:String) -> [AVSpeechSynthesisVoice] {
        guard let tag = pronunciationTag(language),let prefix = tag.split(separator:"-").first else { return [] }
        let accepted:Set<String> = prefix == "nb" ? ["nb","no","nn"] : [String(prefix)]
        return AVSpeechSynthesisVoice.speechVoices().filter {
            accepted.contains(String($0.language.split(separator:"-").first ?? ""))
        }.sorted { lhs,rhs in
            let l = lhs.language.caseInsensitiveCompare(tag) == .orderedSame
            let r = rhs.language.caseInsensitiveCompare(tag) == .orderedSame
            if l != r { return l }
            if lhs.language != rhs.language { return lhs.language < rhs.language }
            return lhs.identifier < rhs.identifier
        }
    }

    func pronunciationVoiceLabels(_ language:String) -> [(id:String,label:String)] {
        pronunciationVoices(language).map {
            ($0.identifier,$0.name + " · " + (Locale.current.localizedString(forIdentifier:$0.language) ?? $0.language))
        }
    }

    func pronounce(_ word:String,language:String = "English") {
        pronounce(word,language:language,slow:false)
    }

    func pronounce(_ word:String,language:String,slow:Bool,repetitions:Int = 1,voiceId:String? = nil) {
        let clean = word.trimmingCharacters(in:.whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        let available = pronunciationVoices(language)
        guard let voice = voiceId.map({ id in available.first { $0.identifier == id } }) ?? available.first else {
            errorBanner = "No installed pronunciation voice for this language."
            return
        }
        nativeSpeech.stopSpeaking(at:.immediate)
        for _ in 0..<min(3,max(1,repetitions)) {
            let utterance = AVSpeechUtterance(string:clean)
            utterance.voice = voice
            utterance.rate = slow ? AVSpeechUtteranceDefaultSpeechRate * 0.72 : AVSpeechUtteranceDefaultSpeechRate
            utterance.postUtteranceDelay = 0.35
            nativeSpeech.speak(utterance)
        }
    }

    func stopPronunciation() { nativeSpeech.stopSpeaking(at:.immediate) }

    func toggleArticleBookmark(_ id: String) {
        guard LexiconData.articles.contains(where: { $0.id == id }) else { return }
        if bookmarkedArticleIds.contains(id) {
            bookmarkedArticleIds.remove(id)
        } else {
            bookmarkedArticleIds.insert(id)
        }
        UserDefaults.standard.set(bookmarkedArticleIds.sorted(),
                                  forKey: "lexicon.articleBookmarks")
    }

    func openWord(_ word: WordEntry) {
        navigate(to: .wordDetail, word: word, expand36: false)
    }

    func openWordExpanded(_ word: WordEntry) {
        navigate(to: .expandedExploration, word: word, expand36: true)
    }

    func closeWord() {
        selectedWord = nil
    }

    func openSearch() {
        navigate(to: .searchDiscovery)
    }

    func closeSearch() {
        searchOpen = false
    }

    func submitSearch(_ query: String, dictionaryLookup: Bool = false) {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let previous = readingContext()
        if dictionaryLookup {
            searchScopeTab = "All"
            filterLanguage = "All Languages"
            filterPos = "All Types"
            filterDifficulty = "Any Level"
            filterSort = "Relevance"
        }
        addRecentSearch(trimmed)
        let top = searchWords(trimmed, limit: 1).first
        selectedWord = nil
        if !dictionaryLookup && childPage == nil && route == .searchResults && previous.query == trimmed {
            searchQuery = trimmed
            if let top { detailWord = top }
            detailExpanded36 = false
            searchOpen = false
            return
        }
        navigate(to: .searchResults, word: top, query: trimmed)
        if !readingHistory.isEmpty { readingHistory[readingHistory.count - 1] = previous }
    }

    func searchFilterOptions(_ which: String) -> [String] {
        switch which {
        case "language":
            return ["All Languages"] + Array(Set(LexiconData.dictionary.map {
                String($0.language.split(separator: "(").first ?? "").trimmingCharacters(in: .whitespaces)
            } + (catalogInfo?.languages.map { $0.name } ?? []))).sorted()
        case "pos": return ["All Types"] + Array(Set(catalog == nil
            ? LexiconData.dictionary.map { $0.partOfSpeech.displayValue } : PartOfSpeech.allCases.map { $0.displayValue })).sorted()
        case "difficulty": return ["Any Level"] + Array(Set(LexiconData.dictionary.map { $0.level })).sorted()
        case "sort": return ["Relevance", "Alphabetical"]
        default: return []
        }
    }

    func selectSearchFilter(_ which: String, value: String) {
        guard searchFilterOptions(which).contains(value) else { return }
        switch which {
        case "language": filterLanguage = value
        case "pos": filterPos = value
        case "difficulty": filterDifficulty = value
        case "sort": filterSort = value
        default: break
        }
    }

    func cycleSearchFilter(_ which: String) {
        switch which {
        case "language":
            let opts = searchFilterOptions("language")
            let idx = (opts.firstIndex(of: filterLanguage) ?? 0) + 1
            filterLanguage = opts[idx % opts.count]
        case "pos":
            let opts = searchFilterOptions("pos")
            let idx = (opts.firstIndex(of: filterPos) ?? 0) + 1
            filterPos = opts[idx % opts.count]
        case "difficulty":
            let opts = ["Any Level"] + Array(Set(LexiconData.dictionary.map { $0.level })).sorted()
            let idx = (opts.firstIndex(of: filterDifficulty) ?? 0) + 1
            filterDifficulty = opts[idx % opts.count]
        default:
            let opts = ["Relevance", "Alphabetical"]
            let idx = (opts.firstIndex(of: filterSort) ?? 0) + 1
            filterSort = opts[idx % opts.count]
        }
    }

    func discoverRandomWord() {
        let current = detailWord.id
        let next = LexiconData.dictionary.filter { $0.id != current }.randomElement() ?? LexiconData.serendipityEntry
        navigate(to: .wordDetail, word: next)
    }

    func portableVocabulary() -> PortableVocabulary {
        PortableVocabulary(savedWordIds: savedWordIds, favoriteWordIds: favoriteWordIds,
            studyLists: studyLists.filter { $0.id.hasPrefix("sl_custom_") }
                .map { PortableStudyList(title: $0.title, wordIds: $0.wordIds) },
            templates: templates.filter { $0.id.hasPrefix("tpl_") }
                .map { PortableTemplate(title: $0.title, subtitle: $0.subtitle, category: $0.category,
                                        starred: $0.starred, sampleWords: $0.sampleWords) })
    }

    /// Merge only missing content, preserving local records, progress and stable word references.
    func restorePortableVocabulary(_ backup: PortableVocabulary) -> VocabularyRestoreResult {
        var knownSaved = Set(savedWordIds), knownFavorites = Set(favoriteWordIds)
        let saved = backup.savedWordIds.filter { knownSaved.insert($0).inserted }
        let favorites = backup.favoriteWordIds.filter { knownFavorites.insert($0).inserted }
        var knownLists = Set(studyLists.map { PortableStudyList(title: $0.title, wordIds: $0.wordIds) })
        let newLists = backup.studyLists.filter { knownLists.insert($0).inserted }.map {
            StudyListItem(id: "sl_custom_\(UUID().uuidString)", title: $0.title,
                          totalWords: $0.wordIds.count, completedWords: 0,
                          thumbnail: "ill-thumb-books", wordIds: $0.wordIds)
        }
        var knownTemplates = Set(templates.map {
            PortableTemplate(title: $0.title, subtitle: $0.subtitle, category: $0.category,
                             starred: $0.starred, sampleWords: $0.sampleWords)
        })
        let newTemplates = backup.templates.filter { knownTemplates.insert($0).inserted }.map { template -> VocabTemplate in
            let art: String
            switch template.category {
            case .learning: art = "ill-tpl-daily"
            case .exam: art = "ill-tpl-exam"
            case .dailyLife: art = "ill-tpl-travel"
            case .writing: art = "ill-tpl-write"
            }
            return VocabTemplate(id: "tpl_\(UUID().uuidString)", title: template.title,
                                 subtitle: template.subtitle, category: template.category,
                                 illustration: art, starred: template.starred, sampleWords: template.sampleWords)
        }
        if !saved.isEmpty || !favorites.isEmpty || !newLists.isEmpty || !newTemplates.isEmpty {
            savedWordIds.append(contentsOf: saved)
            favoriteWordIds.append(contentsOf: favorites)
            studyLists.append(contentsOf: newLists)
            templates.insert(contentsOf: newTemplates, at: 0)
            persistSaved()
            persistLibrary()
        }
        return VocabularyRestoreResult(saved: saved.count, favorites: favorites.count,
                                       lists: newLists.count, templates: newTemplates.count)
    }

    func toggleSave(_ id: String) {
        if let idx = savedWordIds.firstIndex(of: id) {
            savedWordIds.remove(at: idx)
        } else {
            savedWordIds.insert(id, at: 0)
        }
        persistSaved()
    }

    func toggleFavorite(_ id: String) {
        if let idx = favoriteWordIds.firstIndex(of: id) {
            favoriteWordIds.remove(at: idx)
        } else {
            favoriteWordIds.insert(id, at: 0)
        }
        persistLibrary()
    }

    func isSaved(_ id: String) -> Bool { savedWordIds.contains(id) }
    func isFavorite(_ id: String) -> Bool { favoriteWordIds.contains(id) }

    @discardableResult
    func addNote(category: NoteCategory, title: String, body: String, linkedWordIds: [String] = []) -> NoteItem {
        let cleanTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanBody = body.trimmingCharacters(in: .whitespacesAndNewlines)
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "MMM d, yyyy"
        let art: String
        switch category {
        case .wordNote: art = "ill-note-flowers"
        case .study: art = "ill-col-bookmarks"
        case .personal: art = "ill-col-notes"
        case .idea: art = "ill-note-lantern"
        }
        var seenWordIds = Set<String>()
        let links = linkedWordIds.filter { !$0.isEmpty && seenWordIds.insert($0).inserted }
        let item = NoteItem(
            id: "note_\(UUID().uuidString)",
            category: category,
            title: cleanTitle.isEmpty ? "Untitled Note" : cleanTitle,
            body: cleanBody,
            dateLabel: df.string(from: Date()),
            bookmarked: false,
            illustration: art,
            linkedWordIds: links
        )
        notes.insert(item, at: 0)
        persistLibrary()
        return item
    }

    /// Restore without replacing existing notes; persist the batch once.
    func restorePortableNotes(_ records: [PortableNoteRecord], legacy: Bool) -> Int {
        var existing = Set(notes.map { PortableNoteRecord($0).normalized() })
        var legacyKeys = Set(notes.map { PortableNoteRecord(category: $0.category,
            title: $0.title.trimmingCharacters(in: .whitespacesAndNewlines),
            body: $0.body.trimmingCharacters(in: .whitespacesAndNewlines)).normalized() })
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "MMM d, yyyy"
        let date = formatter.string(from: Date())
        var additions: [NoteItem] = []
        for raw in records {
            let record = raw.normalized()
            guard !record.title.isEmpty else { continue }
            if legacy {
                let key = PortableNoteRecord(category: record.category, title: record.title,
                    body: record.body.trimmingCharacters(in: .whitespacesAndNewlines)).normalized()
                guard legacyKeys.insert(key).inserted else { continue }
            } else {
                guard existing.insert(record).inserted else { continue }
            }
            let artwork: String
            switch record.category {
            case .wordNote: artwork = "ill-note-flowers"
            case .study: artwork = "ill-col-bookmarks"
            case .personal: artwork = "ill-col-notes"
            case .idea: artwork = "ill-note-lantern"
            }
            additions.append(NoteItem(id: "note_\(UUID().uuidString)", category: record.category,
                title: record.title, body: record.body, dateLabel: date,
                bookmarked: record.bookmarked ?? false, illustration: artwork,
                linkedWordIds: record.linkedWordIds ?? [], attachments: record.attachments ?? []))
        }
        if !additions.isEmpty {
            notes.insert(contentsOf: additions, at: 0)
            persistLibrary()
        }
        return additions.count
    }

    func toggleNoteBookmark(_ noteId: String) {
        if let i = notes.firstIndex(where: { $0.id == noteId }) {
            notes[i].bookmarked.toggle()
        }
        persistLibrary()
    }

    func updateNote(_ noteId: String, title: String, body: String) {
        if let i = notes.firstIndex(where: { $0.id == noteId }) {
            notes[i].title = title.trimmingCharacters(in: .whitespacesAndNewlines)
            notes[i].body = body.trimmingCharacters(in: .whitespacesAndNewlines)
        }
        persistLibrary()
    }

    func updateNotebook(_ noteId:String,title:String,body:String,linkedWordIds:[String]) {
        guard let index = notes.firstIndex(where:{ $0.id == noteId }) else { return }
        let clean = title.trimmingCharacters(in:.whitespacesAndNewlines)
        let nextTitle = clean.isEmpty ? notes[index].title : clean
        var seen = Set<String>()
        let links = linkedWordIds.filter { seen.insert($0).inserted }
        guard notes[index].title != nextTitle || notes[index].body != body || (notes[index].linkedWordIds ?? []) != links else { return }
        notes[index].title = nextTitle; notes[index].body = body
        notes[index].linkedWordIds = links; notes[index].updatedAt = Date()
        persistLibrary()
    }

    func addNoteAttachment(_ noteId: String, name: String, text: String, description: String) -> Bool {
        guard let index = notes.firstIndex(where: { $0.id == noteId }) else { return false }
        let attachment = NoteAttachment(id: UUID().uuidString,name: name,text: text,sourceDescription: description)
        let previous = notes[index].attachments ?? []
        guard attachment.valid, previous.count < 5,
              !previous.contains(where: { $0.name == name && $0.text == text && $0.sourceDescription == description }) else { return false }
        notes[index].attachments = previous + [attachment]
        notes[index].updatedAt = Date()
        persistLibrary()
        return true
    }

    func removeNoteAttachment(_ noteId: String, attachmentId: String) -> Bool {
        guard let index = notes.firstIndex(where: { $0.id == noteId }),
              let previous = notes[index].attachments,
              previous.contains(where: { $0.id == attachmentId }) else { return false }
        notes[index].attachments = previous.filter { $0.id != attachmentId }
        notes[index].updatedAt = Date()
        persistLibrary()
        return true
    }

    func deleteNote(_ noteId: String) {
        notes.removeAll { $0.id == noteId }
        persistLibrary()
    }

    /// Keep a chosen word's exact identity; refuse ambiguous or unresolved typed words.
    @discardableResult
    func createStudyList(title: String, words: String, initialWordId: String? = nil) -> Bool {
        createStudyListRecord(title: title, words: words, initialWordId: initialWordId) != nil
    }

    func createStudyListRecord(title: String, words: String, initialWordId: String? = nil) -> StudyListItem? {
        let name = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !name.isEmpty else { return nil }
        var ids: [String] = []
        var seen = Set<String>()
        if let initialWordId {
            guard resolveWord(initialWordId) != nil else { return nil }
            seen.insert(initialWordId)
            ids.append(initialWordId)
        }
        if words.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && initialWordId == nil {
            for id in savedWordIds {
                guard resolveWord(id) != nil else { return nil }
                if seen.insert(id).inserted { ids.append(id) }
            }
        } else {
            let terms = words.components(separatedBy: CharacterSet(charactersIn: ",;\n"))
                .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
            for term in terms {
                let matches = catalog?.exact(term) ?? []
                guard matches.count <= 1 else { return nil }
                let curated = LexiconData.dictionary.filter { $0.word.caseInsensitiveCompare(term) == .orderedSame }
                if matches.isEmpty && curated.count > 1 { return nil }
                guard let entry = matches.first ?? (curated.count == 1 ? curated.first : nil)
                    ?? engine.lookup(word: term).flatMap({ $0.word.caseInsensitiveCompare(term) == .orderedSame ? $0 : nil })
                    else { return nil }
                if seen.insert(entry.id).inserted { ids.append(entry.id) }
            }
        }
        return createStudyListFromIds(title:name,wordIds:ids)
    }

    func createStudyListFromIds(title:String,wordIds:[String]) -> StudyListItem? {
        let name = title.trimmingCharacters(in:.whitespacesAndNewlines)
        var seen = Set<String>()
        let ids = wordIds.filter { seen.insert($0).inserted }
        guard !name.isEmpty,name.utf16.count <= 160,!ids.isEmpty,ids.count <= 5000,
              ids.allSatisfy({ resolveWord($0) != nil }),studyLists.count < 200 else { return nil }
        let list = StudyListItem(
            id: "sl_custom_\(UUID().uuidString)", title: name,
            totalWords: ids.count, completedWords: 0,
            thumbnail: "ill-thumb-books", wordIds: ids
        )
        studyLists.append(list)
        persistLibrary()
        return list
    }

    @discardableResult
    func addWordToStudyList(_ listId: String, wordId: String) -> Bool {
        guard resolveWord(wordId) != nil,
              let index = studyLists.firstIndex(where: { $0.id == listId }),
              !studyLists[index].wordIds.contains(wordId) else { return false }
        studyLists[index] = studyLists[index].appendingWord(wordId)
        persistLibrary()
        return true
    }

    func renameStudyList(_ id: String, title: String) {
        let name = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !name.isEmpty, let index = studyLists.firstIndex(where: { $0.id == id }) else { return }
        studyLists[index].title = name
        persistLibrary()
    }

    func removeWordFromStudyList(_ listId: String, wordId: String) {
        guard let index = studyLists.firstIndex(where: { $0.id == listId }) else { return }
        studyLists[index] = studyLists[index].removingWord(wordId)
        persistLibrary()
    }

    func resetStudyList(_ id: String) {
        guard let index = studyLists.firstIndex(where: { $0.id == id }) else { return }
        studyLists[index].completedWords = 0
        persistLibrary()
    }

    func deleteStudyList(_ id: String) {
        guard id.hasPrefix("sl_custom_") else { return }
        studyLists.removeAll { $0.id == id }
        persistLibrary()
    }

    /// Refresh local-calendar progress even when the process survives midnight.
    func setDailyStudyGoal(_ value:Int) {
        todayGoalWords = min(50,max(1,value))
        UserDefaults.standard.set(todayGoalWords,forKey:"lexora.learning.daily-goal")
    }

    func refreshStudyDay() {
        let current = todayDate
        guard loadedStudyDate != current else { return }
        let defaults = UserDefaults.standard
        todayStudiedWords = defaults.string(forKey: studyDateKey) == current
            ? defaults.integer(forKey: todayKey) : 0
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        let yesterday = formatter.string(from: Calendar.current.date(byAdding: .day, value: -1, to: Date()) ?? Date())
        let last = defaults.string(forKey: lastPracticeDateKey)
        dayStreak = last == current || last == yesterday ? defaults.integer(forKey: streakKey) : 0
        loadedStudyDate = current
    }

    func advanceStudyList(_ listId: String) {
        refreshStudyDay()
        guard let i = studyLists.firstIndex(where: { $0.id == listId }),
              studyLists[i].completedWords < studyLists[i].wordIds.count else { return }
        studyLists[i].completedWords = min(studyLists[i].wordIds.count, studyLists[i].completedWords + 1)
        todayStudiedWords = min(999999, max(0, todayStudiedWords)) + 1
        let defaults = UserDefaults.standard
        let last = defaults.string(forKey: lastPracticeDateKey)
        let fmt = DateFormatter()
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyy-MM-dd"
        let yesterday = fmt.string(from: Calendar.current.date(byAdding: .day, value: -1, to: Date()) ?? Date())
        if last != todayDate {
            dayStreak = last == yesterday ? dayStreak + 1 : 1
            defaults.set(todayDate, forKey: lastPracticeDateKey)
        }
        persistLibrary()
    }

    @discardableResult
    func createCustomTemplate(title: String, subtitle: String, category: TemplateCategory) -> VocabTemplate {
        let tpl = VocabTemplate(
            id: "tpl_\(UUID().uuidString)",
            title: title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "Countryside Journal" : title,
            subtitle: subtitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? "Custom literary word study." : subtitle,
            category: category,
            illustration: "ill-tpl-write",
            starred: true
        )
        templates.insert(tpl, at: 0)
        persistLibrary()
        return tpl
    }

    func updateCustomTemplate(_ id: String, title: String, subtitle: String, category: TemplateCategory, sampleText: String) {
        let name = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard id.hasPrefix("tpl_"), !name.isEmpty, let index = templates.firstIndex(where: { $0.id == id }) else { return }
        var seen = Set<String>()
        let words = sampleText.components(separatedBy: CharacterSet(charactersIn: ",;\n"))
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty && seen.insert($0.lowercased()).inserted }
        templates[index].title = name
        templates[index].subtitle = subtitle.trimmingCharacters(in: .whitespacesAndNewlines)
        templates[index].category = category
        templates[index].sampleWords = words
        persistLibrary()
    }

    func deleteCustomTemplate(_ id: String) {
        guard id.hasPrefix("tpl_") else { return }
        templates.removeAll { $0.id == id }
        persistLibrary()
    }

    func toggleTemplateStar(_ id: String) {
        if let i = templates.firstIndex(where: { $0.id == id }) {
            templates[i].starred.toggle()
        }
        persistLibrary()
    }

    func addRecentSearch(_ q: String) {
        let trimmed = q.trimmingCharacters(in: .whitespacesAndNewlines)
        guard recordsSearchHistory,!trimmed.isEmpty else { return }
        let lower = trimmed.lowercased()
        let filtered = recentSearches.filter { $0.lowercased() != lower }
        recentSearches = Array(([trimmed] + filtered).prefix(8))
        recentSearchDates[trimmed] = Date()
        recentSearchDates = recentSearchDates.filter { recentSearches.contains($0.key) }
        persistRecent()
    }

    func forgetSearch(_ term:String) {
        recentSearches.removeAll { $0 == term }; recentSearchDates.removeValue(forKey: term); persistRecent()
    }
    func forgetViewedWord(_ id:String) {
        recentlyViewedIds.removeAll { $0 == id }
        recentlyViewedDates.removeValue(forKey: id)
        persistViewed()
    }

    func setHistoryRecording(searches:Bool,viewed:Bool) {
        recordsSearchHistory = searches; recordsViewedHistory = viewed
        UserDefaults.standard.set(searches,forKey:"lexora.record-search-history")
        UserDefaults.standard.set(viewed,forKey:"lexora.record-viewed-history")
    }

    func clearViewedHistory() {
        recentlyViewedIds = []
        recentlyViewedDates = [:]
        persistViewed()
    }

    func clearRecentSearches() {
        recentSearches = []
        recentSearchDates = [:]
        persistRecent()
    }

    func clearPopularSearches() {
        popularSearches = []
    }

    func restorePopularSearches() {
        popularSearches = ["serendipity", "eloquence", "nostalgia", "tranquility", "wanderlust"]
    }

    func searchWords(_ query: String, limit: Int = 12) -> [WordEntry] {
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty, limit > 0 else { return [] }

        let catalogResults = filterDifficulty == "Any Level"
            ? (catalog?.search(q, scope: searchScopeTab, language: filterLanguage, limit: limit, partOfSpeech: filterPos) ?? []) : []
        var seen = Set<String>()
        var results: [WordEntry] = []

        if let exact = engine.lookup(word: q) {
            let resolved = LexiconData.getWordById(exact.id) ?? exact
            seen.insert(resolved.id)
            results.append(resolved)
        }

        for sr in engine.fuzzySearch(query: q, maxDistance: 2, limit: limit) {
            let resolved = LexiconData.getWordById(sr.entry.id) ?? sr.entry
            if !seen.contains(resolved.id) {
                seen.insert(resolved.id)
                results.append(resolved)
            }
        }

        for entry in LexiconData.searchWords(q, limit: LexiconData.dictionary.count) {
            if !seen.contains(entry.id) {
                seen.insert(entry.id)
                results.append(entry)
            }
        }
        if searchScopeTab == "Examples" {
            for entry in LexiconData.dictionary
                where entry.examples.contains(where: { $0.localizedCaseInsensitiveContains(q) }) {
                if !seen.contains(entry.id) {
                    seen.insert(entry.id)
                    results.append(entry)
                }
            }
        }
        switch searchScopeTab {
        case "Words":
            results = results.filter { $0.word.localizedCaseInsensitiveContains(q) }
        case "Meanings":
            results = results.filter { $0.definitions.contains(where: { $0.localizedCaseInsensitiveContains(q) }) }
        case "Examples":
            results = results.filter { $0.examples.contains(where: { $0.localizedCaseInsensitiveContains(q) }) }
        case "Idioms":
            results = []
        default:
            break
        }

        if filterLanguage != "All Languages" {
            results = results.filter { $0.language.localizedCaseInsensitiveContains(filterLanguage) }
        }
        if filterPos != "All Types" {
            results = results.filter { $0.partOfSpeech.displayValue.caseInsensitiveCompare(filterPos) == .orderedSame }
        }
        if filterDifficulty != "Any Level" {
            results = results.filter { $0.level.caseInsensitiveCompare(filterDifficulty) == .orderedSame }
        }
        func identity(_ word: WordEntry) -> String {
            [word.word.lowercased(), String(word.language.split(separator: "(").first ?? "").trimmingCharacters(in: .whitespaces).lowercased(),
             word.partOfSpeechLabel.lowercased()].joined(separator: "\u{001f}")
        }
        let catalogIdentities = Set(catalogResults.map(identity))
        var combinedIds = Set<String>()
        results = (catalogResults + results.filter { !catalogIdentities.contains(identity($0)) }).filter { combinedIds.insert($0.id).inserted }
        if filterSort == "Alphabetical" {
            results.sort { $0.word.localizedCaseInsensitiveCompare($1.word) == .orderedAscending }
        }

        return Array(results.prefix(limit))
    }

    private func loadPersisted() {
        let defaults = UserDefaults.standard
        recordsSearchHistory = defaults.object(forKey:"lexora.record-search-history") as? Bool ?? true
        recordsViewedHistory = defaults.object(forKey:"lexora.record-viewed-history") as? Bool ?? true
        if let saved = defaults.array(forKey: savedKey) as? [String] {
            savedWordIds = saved
        }
        if let recent = defaults.array(forKey: recentKey) as? [String] {
            recentSearches = recent
        }
        if let favorites = defaults.array(forKey: favoriteKey) as? [String] {
            favoriteWordIds = favorites
        }
        if let viewed = defaults.array(forKey: viewedKey) as? [String] {
            recentlyViewedIds = viewed
        }
        if let data = defaults.data(forKey: "lexicon.recentSearchDates"), let dates = try? JSONDecoder().decode([String:Date].self,from:data) {
            recentSearchDates = dates.filter { recentSearches.contains($0.key) }
        }
        if let data = defaults.data(forKey: "lexicon.recentlyViewedDates"), let dates = try? JSONDecoder().decode([String:Date].self,from:data) {
            recentlyViewedDates = dates.filter { recentlyViewedIds.contains($0.key) }
        }
        if let data = defaults.data(forKey: notesKey),
           let stored = try? JSONDecoder().decode([NoteItem].self, from: data) {
            notes = stored
        }
        if let data = defaults.data(forKey: studyKey),
           let stored = try? JSONDecoder().decode([StudyListItem].self, from: data) {
            studyLists = stored.map { list in
                var fixed = list
                fixed.totalWords = list.wordIds.count
                fixed.completedWords = list.totalWords == fixed.totalWords
                    ? min(list.completedWords, fixed.totalWords) : 0
                return fixed
            }
        }
        if let data = defaults.data(forKey: templatesKey),
           let stored = try? JSONDecoder().decode([VocabTemplate].self, from: data) {
            templates = stored
        }
        todayStudiedWords = defaults.string(forKey: studyDateKey) == todayDate
            ? defaults.integer(forKey: todayKey) : 0
        let fmt = DateFormatter()
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyy-MM-dd"
        let yesterday = fmt.string(from: Calendar.current.date(byAdding: .day, value: -1, to: Date()) ?? Date())
        let last = defaults.string(forKey: lastPracticeDateKey)
        dayStreak = last == todayDate || last == yesterday ? defaults.integer(forKey: streakKey) : 0
    }

    private func persistLibrary() {
        refreshStudyDay()
        let defaults = UserDefaults.standard
        defaults.set(favoriteWordIds, forKey: favoriteKey)
        if let data = try? JSONEncoder().encode(notes) { defaults.set(data, forKey: notesKey) }
        if let data = try? JSONEncoder().encode(studyLists) { defaults.set(data, forKey: studyKey) }
        if let data = try? JSONEncoder().encode(templates) { defaults.set(data, forKey: templatesKey) }
        defaults.set(todayStudiedWords, forKey: todayKey)
        defaults.set(todayDate, forKey: studyDateKey)
        defaults.set(dayStreak, forKey: streakKey)
    }

    private func persistSaved() {
        UserDefaults.standard.set(savedWordIds, forKey: savedKey)
    }

    private func persistRecent() {
        UserDefaults.standard.set(recentSearches, forKey: recentKey)
        if let data = try? JSONEncoder().encode(recentSearchDates) {
            UserDefaults.standard.set(data,forKey:"lexicon.recentSearchDates")
        }
    }

    private func persistViewed() {
        UserDefaults.standard.set(recentlyViewedIds,forKey:viewedKey)
        if let data = try? JSONEncoder().encode(recentlyViewedDates) {
            UserDefaults.standard.set(data,forKey:"lexicon.recentlyViewedDates")
        }
    }
}
