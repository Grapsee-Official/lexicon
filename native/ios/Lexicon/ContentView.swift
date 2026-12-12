//
//  ContentView.swift
//  Lexicon
//

import SwiftUI
import UIKit
import UniformTypeIdentifiers

struct ContentView: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.quietArtwork) private var quietArtwork

    @State private var toastMessage: String? = nil
    @State private var homeMasthead: CGRect = .zero
    @State private var homeHeaderHeight: CGFloat = 0
    @State private var homeHeroHeight: CGFloat = 0

    private var isHome: Bool { vm.route == .home && !vm.libraryOpen && vm.childPage == nil }

    // Focused external-app handoffs are tasks, not browsing: hide the dock there.
    private var hidesBottomNav: Bool {
        guard let c = vm.childPage else { return false }
        return (c.kind == .translationStudio && [5, 6, 9].contains(c.index))
            || (c.kind == .translation && c.index == 2)
    }

    private var selectedWordBinding: Binding<WordEntry?> {
        Binding(
            get: { vm.selectedWord },
            set: { vm.selectedWord = $0 }
        )
    }

    var body: some View {
        ZStack {
            if scheme == .dark && isHome {
                HomeNightBackdrop()

                // The sky belongs to the entire page, not to a clipped hero.
                // Translate it with the scroll content, leaving the header fixed.
                if !homeMasthead.isEmpty && !referenceHeroStacks(width: homeMasthead.width, textSize: dynamicTypeSize) && homeHeaderHeight > 0 &&
                    homeMasthead.maxY > homeHeaderHeight {
                    HomeNightScene(extendsBehindTags: true, headerInset: homeHeaderHeight,
                                   measuredHeroHeight: homeHeroHeight)
                        .frame(width: homeMasthead.width, height: homeMasthead.height + homeHeaderHeight)
                        .position(x: homeMasthead.midX,
                                  y: homeMasthead.midY - homeHeaderHeight / 2)
                        .accessibilityHidden(true)
                        .allowsHitTesting(false)
                }
            } else {
                (scheme == .dark || isHome ? lexiconPalette(scheme).background : Color(hex: "F3EBDD")).ignoresSafeArea()
                if !isHome && !quietArtwork {
                    if scheme != .dark {
                        Image("paper-texture").resizable().opacity(0.20).ignoresSafeArea()
                            .allowsHitTesting(false).accessibilityHidden(true)
                    }
                    CountrysideMaterialOverlay(isDark: scheme == .dark).ignoresSafeArea()
                        .allowsHitTesting(false).accessibilityHidden(true)
                }
            }

            VStack(spacing: 0) {
                if !vm.libraryOpen && vm.childPage == nil && (vm.route == .home || vm.route == .more || vm.route == .explore) {
                    LexiconHeader()
                        .frame(maxWidth: isHome ? 640 : .infinity)
                        .background {
                            GeometryReader { geo in
                                Color.clear.preference(key: HomeHeaderHeightKey.self, value: geo.size.height)
                            }
                        }
                        .background(alignment: .top) {
                            if isHome && scheme == .dark && homeMasthead.minY < homeHeaderHeight - 1 {
                                LinearGradient(colors: [Color(hex: "050F18"), Color(hex: "08111A")],
                                               startPoint: .top, endPoint: .bottom)
                                    .ignoresSafeArea(edges: .top)
                            }
                        }
                }

                if isHome {
                    activeScreen.frame(maxWidth: 640, maxHeight: .infinity)
                        .clipped().lexiconEditMenu(engine: vm.engine)
                } else {
                    activeScreen.frame(maxWidth: vm.libraryOpen ? .infinity : 640, maxHeight: .infinity)
                        .clipped().lexiconEditMenu(engine: vm.engine)
                }

                if !hidesBottomNav {
                    BottomNav(docked: true)
                        .frame(maxWidth: 640)
                        .background(isHome && scheme == .dark ? Color(hex: "08111A") : (isHome || scheme == .dark ? lexiconPalette(scheme).background : Color(hex: "F3EBDD")))
                }
            }

            if vm.menuOpen {
                ZStack(alignment: .leading) {
                    Color.black.opacity(0.32)
                        .ignoresSafeArea()
                        .onTapGesture { vm.setSidebarOpen(false) }
                    LexiconSidebar()
                        .environmentObject(vm)
                        .environmentObject(theme)
                }
                .zIndex(15)
                .transition(.move(edge: .leading))
            }

            if vm.searchOpen {
                SearchModal()
                    .environmentObject(vm)
                    .environmentObject(theme)
                    .transition(.opacity)
                    .zIndex(10)
            }

            if let toastMessage = toastMessage {
                VStack {
                    Spacer()
                    HStack(spacing: 8) {
                        Image(systemName: "magnifyingglass")
                            .font(.system(size: 14, weight: .regular))
                        Text(toastMessage)
                            .font(.lexiconBody(13))
                            .lineLimit(2)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .foregroundStyle(lexiconPalette(scheme).background)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(lexiconPalette(scheme).foreground.opacity(0.92))
                    .clipShape(Capsule())
                    .shadow(color: .black.opacity(0.15), radius: 8, y: 2)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 140)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                }
                .zIndex(20)
                .allowsHitTesting(false)
            }
        }
        .coordinateSpace(name: "homeScene")
        .onPreferenceChange(HomeMastheadFrameKey.self) { homeMasthead = $0 }
        .onPreferenceChange(HomeHeaderHeightKey.self) { homeHeaderHeight = $0 }
        .onPreferenceChange(HomeHeroHeightKey.self) { homeHeroHeight = $0 }
        .background(lexiconPalette(scheme).background)
        .sheet(item: selectedWordBinding) { (word: WordEntry) in
            WordDetailSheet(word: word)
                .lexiconTheme()
                .environmentObject(vm)
                .environmentObject(theme)
        }
        .animation(.easeInOut(duration: 0.18), value: vm.route)
        .animation(.easeInOut(duration: 0.25), value: toastMessage)
        .task(id: toastMessage) {
            guard toastMessage != nil else { return }
            do { try await Task.sleep(nanoseconds: 2_500_000_000) }
            catch { return }
            toastMessage = nil
        }
        .onChange(of: vm.errorBanner) { message in
            if let message {
                showToast(message)
                vm.errorBanner = nil
            }
        }
        .onReceive(NotificationCenter.default.publisher(for: .lexiconWordSelected)) { note in
            handleWordSelected(note)
        }
        .onReceive(NotificationCenter.default.publisher(for: .lexiconWordNotFound)) { note in
            handleWordNotFound(note)
        }
        .task {
            if let syncDir = vm.snapshotSyncDir {
                await runSnapshotSyncLoop(dir: syncDir)
                return
            }
            guard let outPath = vm.snapshotOutPath else { return }
            try? await Task.sleep(nanoseconds: 1_500_000_000)
            await MainActor.run {
                captureSelfWindow(to: outPath)
            }
        }
    }

    @MainActor
    private func runSnapshotSyncLoop(dir: String) async {
        let reqFile = (dir as NSString).appendingPathComponent("req.txt")
        let ackFile = (dir as NSString).appendingPathComponent("ack.txt")
        var lastSeq = ""
        while !Task.isCancelled {
            if let raw = try? String(contentsOfFile: reqFile, encoding: .utf8) {
                let parts = raw.trimmingCharacters(in: .whitespacesAndNewlines).components(separatedBy: "|")
                if parts.count == 3 && parts[0] != lastSeq {
                    lastSeq = parts[0]
                    theme.theme = parts[1]
                    vm.applyScreenName(parts[2])
                    try? await Task.sleep(nanoseconds: 450_000_000)
                    try? lastSeq.write(toFile: ackFile, atomically: true, encoding: .utf8)
                }
            }
            try? await Task.sleep(nanoseconds: 120_000_000)
        }
    }

    @MainActor
    private func captureSelfWindow(to outPath: String) {
        guard let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
              let window = scene.windows.first
        else { return }
        let format = UIGraphicsImageRendererFormat()
        format.scale = window.screen.scale
        format.opaque = true
        let renderer = UIGraphicsImageRenderer(size: window.bounds.size, format: format)
        let img = renderer.image { _ in
            window.drawHierarchy(in: window.bounds, afterScreenUpdates: true)
        }
        if let data = img.pngData() {
            let url = URL(fileURLWithPath: outPath)
            try? FileManager.default.createDirectory(
                at: url.deletingLastPathComponent(),
                withIntermediateDirectories: true
            )
            try? data.write(to: url)
            print("[LexiconSnapshot] Saved native iOS window PNG to \(outPath) (\(data.count) bytes)")
        }
    }

    @ViewBuilder
    private var activeScreen: some View {
        if vm.libraryOpen {
            LibraryReadingScreen()
        } else if let child = vm.childPage {
            ChildReadingScreen(page: child, pageId: vm.pageId).id(vm.pageId)
        } else {
            switch vm.route {
        case .home:
            HomeScreen()
        case .dictionaryHome:
            DictionaryHomeScreen()
        case .categoryDirectory:
            CategoryDirectoryScreen()
        case .categoryDetail:
            CategoryDetailScreen()
        case .wordOfTheDay:
            WordOfTheDayScreen()
        case .wordDetail:
            WordDetailProfileScreen()
        case .collections:
            CollectionsHubScreen()
        case .myNotes:
            MyNotesScreen()
        case .studyLists:
            StudyListsScreen()
        case .quickTemplates:
            QuickTemplatesScreen()
        case .searchDiscovery:
            SearchDiscoveryScreen()
        case .searchResults:
            SearchResultsScreen()
        case .expandedExploration:
            ExpandedExplorationScreen()
        case .more, .explore:
            VStack(spacing: 0) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Explore")
                        .font(.lexiconDisplay(20, weight: .semibold))
                        .foregroundStyle(lexiconPalette(scheme).foreground)
                    Text("Paths worth discovering")
                        .font(.lexiconBody(11))
                        .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .padding(.bottom, 4)

                ExploreScreen()
            }
            }
        }
    }

    private func handleWordSelected(_ note: Notification) {
        guard let raw = note.userInfo?["word"] else {
            showToast("Word not found in Lexora")
            return
        }
        if let entry = raw as? WordEntry {
            vm.openChild(ChildPage(kind: .translationStudio, key: entry.word, index: 5))
        } else if let wordString = extractWordString(from: raw) {
            vm.openChild(ChildPage(kind: .translationStudio, key: String(wordString.prefix(4096)), index: 5))
        } else {
            showToast("Word not found in Lexora")
        }
    }

    private func handleWordNotFound(_ note: Notification) {
        if let word = note.userInfo?["word"] as? String {
            vm.openChild(ChildPage(kind: .translationStudio, key: String(word.prefix(4096)), index: 5))
        } else {
            showToast("Word not found in Lexora")
        }
    }

    private func extractWordString(from raw: Any) -> String? {
        if let s = raw as? String { return s }
        let mirror = Mirror(reflecting: raw)
        for child in mirror.children where child.label == "word" {
            if let s = child.value as? String { return s }
        }
        return nil
    }

    private func showToast(_ message: String) {
        toastMessage = message
    }
}


/// Full-height native children share the original countryside visual system.
private struct ChildReadingScreen: View {
    let page: ChildPage
    let pageId: UUID
    @State private var filters = ChildReadingFilters()
    @State private var shelfEntries: [WordEntry]? = nil
    @State private var shelfExportStatus = ""
    @State private var didRestoreAnchor = false
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var confirmation: String? = nil
    @State private var removeWordId = ""
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var word: WordEntry { vm.detailWord }
    private var note: NoteItem? { vm.notes.first { $0.id == page.key } }
    private var list: StudyListItem? { vm.studyLists.first { $0.id == page.key } }
    private var template: VocabTemplate? { vm.templates.first { $0.id == page.key } }
    private var idiom: IdiomPhrase? { LexiconData.idiomsAndPhrases.first { $0.id == page.key } }
    private var translation: WordTranslation? {
        guard page.kind == .translation else { return nil }
        let all = vm.translationsFor(word)
        return all.first { $0.id == page.key } ?? all.first { $0.code == page.key }
    }
    private var catalogLanguage: CatalogLanguage? { vm.catalogInfo?.languages.first { $0.code == page.key } }
    private var sources: [String] { vm.wordSources(word) }
    private var entries: [(WordEntry, WordTranslation)] {
        LexiconData.dictionary.flatMap { entry in LexiconData.translationsFor(entry).map { (entry, $0) } }
    }
    private var heading: String {
        switch page.kind {
        case .collection:
            switch page.index {
            case 1: return "Personal Collections"
            case 2: return "Create & Edit Collection"
            case 3: return "Collection Detail"
            case 4: return "Keep in a Collection"
            default: return page.key
            }
        case .idiom: return page.key.isEmpty ? "Phrase & Idiom Explorer" : (idiom?.phrase ?? "Idiom")
        case .idiomPassage: return page.index == 0 ? "Meaning" : "Usage example"
        case .wordSection: return page.key
        case .wordPassage: return "\(page.key) · \(page.index + 1)"
        case .note: return page.index == 1 ? "Notebook Attachment" : (note?.title ?? "Note")
        case .noteEditor: return "Edit note"
        case .newNote: return "New note"
        case .newStudyList: return "New study list"
        case .newTemplate: return "New template"
        case .wordActions:
            switch page.index {
            case 1: return "Pronunciation Studio"
            case 2: return "Word Builder"
            case 3: return "Word Relationships"
            case 4: return "Etymology Journey"
            case 5: return "Usage & Context"
            default: return "Keep this word"
            }
        case .addToStudy: return "Choose a study list"
        case .editStudyList: return "Edit study list"
        case .editTemplate: return "Edit template"
        case .studyList:
            switch page.index {
            case 1: return "Learning Goals"
            case 2: return "Learning Progress"
            case 3: return "Personal Study Plan"
            default: return list?.title ?? "Study list"
            }
        case .practice: return page.index == 3 ? "Daily Review Desk" : (1...2).contains(page.index) ? "Review Session" : "Flashcards & Practice"
        case .template: return template?.title ?? "Template"
        case .templateDraft: return "Write from template"
        case .history: return page.index == 1 ? "Activity History" : "Search history"
        case .settings: return page.index==18 ? familySourceTitle(page.key) : page.index==16 ? helpArticleTitle(page.key) : (settingsPageNames.indices.contains(page.index) ? settingsPageNames[page.index] : "Settings")
        case .onboarding:
            switch page.index {
            case 1: return "Native Language"
            case 2: return "Language Selection"
            case 3: return "Personalisation"
            case 4: return "Text Selection"
            case 5: return "Profile"
            default: return "Welcome to Lexora"
            }
        case .readingLibrary:
            switch page.index {
            case 1: return "Import Book & Document"
            case 2: return "Book Detail"
            case 3: return "Immersive Reader"
            case 4: return "Passage Explanation"
            case 5: return "Parallel Reading"
            case 6: return "Highlights & Reading Notes"
            case 7: return "Reading Preferences"
            case 8: return "Search Within a Volume"
            default: return "Reading Library"
            }
        case .writingStudio:
            switch page.index {
            case 1: return "Rewrite & Tone"
            case 2: return "Proofreading"
            case 3: return "Paraphrase & Clarity"
            case 4: return "Email & Professional Replies"
            case 5: return "Social & Message Composer"
            case 6: return "Creative Writing Desk"
            case 7: return "Vocabulary Revision"
            default: return "Writing Studio"
            }
        case .draftEditor: return "Draft Editor"
        case .conversation: return page.index == 3 ? "Kept Correspondence" : page.index == 2 ? "Correspondence Archive" : page.index == 1 ? "Live Voice Interpreter" : "Conversation Translator"
        case .translationStudio:
            switch page.index {
            case 1: return "Camera Translator"
            case 2: return "Scan Review"
            case 3: return "Document Translation Import"
            case 7: return "Bilingual Document Reader"
            case 8: return "Manuscript Annotations"
            case 9: return "Passage Translation"
            case 10: return "Search Bilingual Manuscript"
            case 11: return "Voice Search"
            case 4: return "Translation History"
            case 5: return "Selected Text Companion"
            case 6: return "Share to Lexora"
            default: return "Translation Studio"
            }
        case .translation:
            if page.index == 1 { return "Alternatives & Nuance" }
            if page.index == 2 { return "Text Handoff" }
            return "Translation Result"
        case .languages:
            if page.index == 1 { return "Language Pair Manager" }
            if page.index == 3 { return "Install a catalogue" }
            return page.index == 2 ? "Offline Library & Downloads" : "Language Explorer"
        case .language: return page.index < 0 ? "Offline Pack Detail" : (catalogLanguage?.name ?? LexiconData.thirtySixLanguages.first { $0.1 == page.key }?.0 ?? (page.key == "en" ? "English" : entries.first { $0.1.code == page.key }?.1.language ?? "Language"))
        case .sources: return "Word sources"
        case .profile: return "Profile"
        }
    }
    private var subtitle: String {
        switch page.kind {
        case .translation: return page.index == 0 ? translation.map { word.language + " → " + $0.language } ?? word.word : word.word
        case .wordSection, .wordPassage, .wordActions, .addToStudy, .sources: return word.word
        case .note: return note?.category.rawValue ?? ""
        case .studyList, .practice, .editStudyList: return list.map { "\($0.completedWords) of \($0.totalWords) learned" } ?? ""
        case .template: return template?.category.rawValue ?? ""
        case .history: return "Return to words you have discovered."
        case .settings, .onboarding: return ""
        case .readingLibrary: return page.index == 0 ? "Your books and documents" : ""
        case .writingStudio, .draftEditor: return "A quiet place to write"
        case .conversation: return page.index == 3 ? "Read the saved exchange" : page.index == 2 ? "Letters kept under seal" : page.index == 1 ? "Speak, review, and choose an equivalent" : "An exchange of words, letter by letter."
        case .translationStudio:
            if page.index == 3 { return "A private shelf for your manuscripts" }
            if page.index == 7 { return "Read the original at your own pace" }
            if page.index == 8 { return "Notes and translations for this leaf" }
            if page.index == 9 { return "A passage in another language, on your device" }
            if page.index == 11 { return "Speak and review your search on this device" }
            if page.index == 4 { return "Your recent offline word translations" }
            if page.index == 5 { return "Look up or keep a selection" }
            if page.index == 6 { return "Read, translate, or save pasted text" }
            return page.index == 0 ? "Two languages, one quiet desk." : "Read printed words on this device"
        case .languages, .language: return vm.catalogInfo != nil ? "Offline dictionary" : "Available offline word translations"
        case .collection: return "Your saved words"
        case .idiom, .idiomPassage: return idiom?.phrase ?? ""
        default: return "Your private notebook"
        }
    }
    private var illustration: String {
        switch page.kind {
        case .note: return page.index == 1 ? "ill-tpl-write" : (note?.illustration ?? "ill-hero-notes")
        case .noteEditor: return "ill-tpl-write"
        case .newNote: return "ill-note-flowers"
        case .template: return template?.illustration ?? "ill-tpl-write"
        case .templateDraft: return "ill-hero-notes"
        case .editTemplate: return "ill-tpl-exam"
        case .wordActions:
            switch page.index {
            case 1: return "ill-note-lantern"
            case 2: return "ill-builder-tile"
            case 4: return "ill-exp-etymology"
            case 5: return "ill-exp-examples"
            default: return "ill-hero-books"
            }
        case .newTemplate: return "ill-hero-books"
        case .newStudyList: return "ill-col-studylist"
        case .addToStudy: return "ill-col-bookmarks"
        case .studyList:
            switch page.index {
            case 1: return "ill-teacup-books"
            case 2: return "ill-col-favorites"
            case 3: return "ill-books-daisies"
            default: return list?.thumbnail ?? "ill-books-daisies"
            }
        case .practice: return (1...2).contains(page.index) ? "ill-tpl-exam" : "ill-col-studylist"
        case .editStudyList: return "ill-tpl-write"
        case .collection:
            switch page.index {
            case 1: return "ill-hero-books"
            case 2: return "ill-tpl-write"
            case 3: return "ill-books-daisies"
            case 4: return "ill-col-bookmarks"
            default: return page.key == "Favorites" ? "ill-col-favorites" : "ill-col-bookmarks"
            }
        case .wordSection, .wordPassage: return page.key == "Etymology" ? "ill-books-daisies" : "ill-hero-bridge"
        case .idiom: return page.key.isEmpty ? "ill-exp-idioms" : "ill-exp-phrases"
        case .idiomPassage: return page.index == 0 ? "ill-open-book-meadow" : "ill-exp-examples"
        case .history: return page.index == 1 ? "ill-thumb-books" : "ill-col-bookmarks"
        case .readingLibrary:
            switch page.index {
            case 0: return "ill-hero-books"
            case 1: return "ill-tpl-write"
            case 2: return "ill-books-daisies"
            case 3: return "ill-open-book-meadow"
            case 4: return "ill-exp-examples"
            case 5: return "ill-hero-bridge"
            case 6: return "ill-col-notes"
            case 7: return "ill-teacup-books"
            default: return "ill-hero-cottage"
            }
        case .writingStudio:
            switch page.index {
            case 0: return "ill-hero-notes"
            case 1: return "ill-tpl-write"
            case 2: return "ill-tpl-exam"
            case 3: return "ill-exp-examples"
            case 4: return "ill-col-notes"
            case 5: return "ill-thumb-lavender"
            case 6: return "ill-hero-cottage"
            default: return "ill-hero-cottage"
            }
        case .draftEditor: return "ill-tpl-write"
        case .conversation: return page.index == 3 ? "ill-hero-notes" : page.index == 1 ? "ill-note-lantern" : "ill-hero-bridge"
        case .translationStudio:
            switch page.index {
            case 0: return "ill-tpl-write"
            case 1: return "ill-hero-cottage"
            case 2: return "ill-exp-examples"
            case 3: return "ill-hero-books"
            case 4: return "ill-thumb-lavender"
            case 5: return "ill-exp-etymology"
            case 6: return "ill-hero-notes"
            case 7: return "ill-open-book-meadow"
            case 8: return "ill-col-notes"
            case 9: return "ill-open-book-meadow"
            default: return "ill-hero-cottage"
            }
        case .translation: return page.index == 0 ? "ill-open-book-meadow" : page.index == 1 ? "ill-exp-etymology" : "ill-hero-books"
        case .onboarding:
            switch page.index {
            case 0: return "ill-hero-cottage"
            case 1: return "ill-hero-books"
            case 2: return "ill-open-book-meadow"
            case 3: return "ill-col-favorites"
            case 4: return "ill-hero-bridge"
            case 5: return "ill-hero-notes"
            default: return "ill-hero-cottage"
            }
        case .languages:
            switch page.index {
            case 1: return "ill-banner-bridge"
            case 2: return "ill-hero-books"
            default: return "ill-exp-languages"
            }
        case .language: return page.index < 0 ? "ill-thumb-books" : "ill-exp-languages"
        case .sources: return "ill-exp-etymology"
        case .settings:
            switch page.index {
            case 0: return "ill-hero-cottage"
            case 1: return "ill-note-lantern"
            case 2: return "ill-open-book-meadow"
            case 3: return "ill-hero-books"
            case 4: return "ill-col-notes"
            case 5: return "ill-thumb-lavender"
            case 6: return "ill-teacup-books"
            case 7: return "ill-exp-examples"
            case 8: return "ill-books-daisies"
            case 9: return "ill-hero-notes"
            case 10: return "ill-col-studylist"
            case 11: return "ill-thumb-books"
            case 12: return "ill-col-studylist"
            case 13: return "ill-hero-books"
        case 14: return "ill-tpl-write"
        case 15: return "ill-hero-books"
            default: return "ill-hero-cottage"
            }
        default: return "ill-hero-cottage"
        }
    }
    var body: some View {
        ScrollViewReader { proxy in
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                if (page.kind == .readingLibrary && page.index == 3) || (page.kind == .translationStudio && page.index == 7) {
                    Button(page.kind == .translationStudio ? "Back to manuscripts" : "Back to book") { vm.navigateBack() }.padding(.horizontal, 18)
                    HeritageFrontispiece(scene: heritageScene(page)).frame(height: 88).readingAnchor("header")
                } else {
                CountrysideHeroHeader(title: heading, subtitle: subtitle, illustrationBase: illustration,
                    onHistoryClick: { vm.openChild((page.kind == .translationStudio || page.kind == .translation) ? ChildPage(kind: .translationStudio, index: 4) : ChildPage(kind: .history)) },
                    onBack: { vm.navigateBack() },
                    showHistory: !(page.kind == .translationStudio && page.index == 4) && ![.history, .noteEditor, .templateDraft, .newNote, .newStudyList, .newTemplate, .editStudyList, .editTemplate].contains(page.kind), forceStacked: true, preserveComposition: true, frontispiece: heritageScene(page))
                    .readingAnchor("header")
                }
                VStack(alignment: .leading, spacing: 10) { contents }
                    .inlineConfirmation(confirmationTitle,
                           isPresented: Binding(get: { confirmation != nil }, set: { if !$0 { confirmation = nil } })) {
                        Button("Cancel", role: .cancel) { confirmation = nil }
                        Button("Confirm", role: .destructive) {
                            switch confirmation {
                            case "delete": if let note { vm.deleteNote(note.id) }; vm.navigateBack()
                            case "reset": if let list { vm.resetStudyList(list.id) }
                            case "remove_word": if let list { vm.removeWordFromStudyList(list.id, wordId: removeWordId) }
                            case "delete_list": if let list { vm.deleteStudyList(list.id) }; vm.navigateBack(); vm.navigateBack()
                            case "delete_template": if let template { vm.deleteCustomTemplate(template.id) }; vm.navigateBack()
                            case "history": vm.clearRecentSearches()
                            default: break
                            }
                            confirmation = nil
                        }
                    } message: { Text("This action cannot be undone.") }
                    .padding(.horizontal, 18)
            }.padding(.bottom, 24)
        }
        .environment(\.revealConfirmation, { anchor in
            DispatchQueue.main.async { proxy.scrollTo(anchor, anchor: .center) }
        })
        .coordinateSpace(name: "child-reading-scroll")
        .onAppear {
            guard !didRestoreAnchor else { return }
            filters = vm.childReadingFilters(for: pageId)
            let saved = vm.readingAnchor(for: pageId)
            DispatchQueue.main.async {
                if let saved { proxy.scrollTo(saved, anchor: .top) }
                didRestoreAnchor = true
            }
        }
        .onChange(of: filters) { value in
            if vm.pageId == pageId { vm.rememberChildReadingFilters(value, for: pageId) }
        }
        .onPreferenceChange(ChildReadingAnchorKey.self) { positions in
            guard didRestoreAnchor else { return }
            if let top = positions.filter({ $0.value.maxY > 0 })
                .min(by: { $0.value.minY < $1.value.minY })?.key {
                vm.rememberReadingAnchor(top, for: pageId)
            }
        }
        }

    }

    private var confirmationTitle: String {
        switch confirmation {
        case "delete": return "Delete this note?"
        case "reset": return "Reset study progress?"
        case "remove_word": return "Remove this word?"
        case "delete_list": return "Delete this study list?"
        case "delete_template": return "Delete this template?"
        default: return "Clear search history?"
        }
    }

    @ViewBuilder private var contents: some View {
        switch page.kind {
        case .collection:
            if page.index > 0 { PersonalCollections(page: page) } else { collectionContent }
        case .idiom:
            if page.key.isEmpty { PhraseExplorerForm() } else { idiomContent }
        case .idiomPassage: idiomPassageContent
        case .wordSection: sectionContent
        case .wordPassage: passageContent
        case .note:
            if page.index == 1 { NotebookAttachmentDetail(noteId: page.key,attachmentId: page.attachmentId) } else { noteContent }
        case .noteEditor, .templateDraft: editorContent
        case .newNote: newNoteContent
        case .newStudyList: ChildCreateStudyList(initialWords: page.index == 1 ? "" : page.key, initialWordId: page.index == 1 ? page.key : nil)
        case .wordActions:
            switch page.index {
            case 1: pronunciationContents
            case 2: WordBuilderForm(initial: word.word)
            case 3: wordRelationshipContents
            case 4: wordEtymologyContents
            case 5: wordUsageContents
            default: wordActionsContent
            }
        case .addToStudy: addToStudyContent
        case .newTemplate: ChildCreateTemplate()
        case .editStudyList: editStudyContent
        case .editTemplate: editTemplateContent
        case .studyList:
            if (1...3).contains(page.index) { LearningTools(mode: page.index) } else { studyContent }
        case .practice:
            if page.index == 3 { ReviewStudyList(listId:"",ids:vm.studyLists.flatMap(\.wordIds),dueOnly:true,preferredCode:page.sourceCode,acrossVolumes:true) }
            else if (1...2).contains(page.index) {
                if let list { ReviewStudyList(listId:list.id,ids:list.wordIds,dueOnly:page.index == 2,preferredCode:page.sourceCode) }
                else { paragraph("This study list no longer exists.") }
            } else { practiceContent }
        case .template: templateContent
        case .history:
            if page.index == 1 { ActivityHistoryForm() } else { historyContent }
        case .profile: ProfileView()
        case .settings: SettingsTools(mode: page.index,key:page.key)
        case .onboarding: WelcomeForm(mode: page.index)
        case .readingLibrary:
            if page.index == 4 { PassageForm(initial: page.key, sourceCode: page.sourceCode) }
            else if page.index == 5 { ParallelReadingForm(pageId:pageId) }
            else if page.index == 7 { ReaderPreferencesForm() }
            else { ReadingLibraryForm(route: page) }
        case .writingStudio:
            if page.index == 0 { WritingStudioDesk() }
            else if page.index == 7 { VocabularyRevisionForm(page:page,pageId:pageId) }
            else if (4...6).contains(page.index) { GuidedWritingForm(route: page,pageId: pageId) }
            else { WritingRevisionForm(page: page,pageId: pageId) }
        case .draftEditor: WritingDraftForm(route: page,pageId: pageId)
        case .conversation:
            if page.index == 3 { KeptCorrespondence(id:page.key) } else if page.index == 2 { CorrespondenceArchive() } else { ConversationTranslatorForm(voice: page.index == 1) }
        case .translationStudio:
            if page.index == 0 { TranslationStudioForm(initialText: page.key, pageId: pageId, initialSource: page.sourceCode, initialTarget: page.targetCode) }
            else if page.index == 11 { VoiceSearchForm() }
            else if page.index == 3 { DocumentTranslationForm(route: page) }
            else if page.index == 9 { DevicePassageTranslationPage(route: page) }
            else if (7...8).contains(page.index) || page.index == 10 { BilingualDocumentReader(route: page) }
            else if page.index == 4 { TranslationHistoryForm() }
            else if page.index == 6 { ShareInboxForm(route: page,pageId: pageId) }
            else if page.index == 5 { SelectedTextCompanionForm(route: page,pageId: pageId) }
            else { ScanTranslationForm(page: page) }
        case .translation: translationContent
        case .languages:
            if page.index == 1 { LanguagePairForm(initialSource:page.sourceCode) }
            else if page.index == 2 { offlinePackContents }
            else if page.index == 3 { LocalCatalogueInstallForm() }
            else { languagesContent }
        case .language: languageContent
        case .sources: sourcesContent
        }
    }

    @ViewBuilder private var collectionContent: some View {
        link("Personal Collections", "Create a named shelf") { vm.openChild(ChildPage(kind: .collection, index: 1)) }
        let ids = page.key == "Favorites" ? vm.favoriteWordIds : vm.savedWordIds
        let distinctIds = ids.reduce(into: [String]()) { result, id in
            if !result.contains(id) { result.append(id) }
        }
        let records = shelfEntries ?? []
        let languages = ["All languages"] + Array(Set(records.map(\.language))).sorted()
        let language = languages.contains(filters.shelfLanguage) ? filters.shelfLanguage : "All languages"
        let query = filters.shelfQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        let matching = records.filter { entry in
            (language == "All languages" || entry.language == language) &&
            (query.isEmpty || entry.word.localizedCaseInsensitiveContains(query) ||
             entry.definitions.contains { $0.localizedCaseInsensitiveContains(query) })
        }
        let matches = filters.shelfSort == "Alphabetical" ? matching.sorted {
            let comparison = $0.word.localizedCaseInsensitiveCompare($1.word)
            return comparison == .orderedSame ? $0.id < $1.id : comparison == .orderedAscending
        } : matching
        VStack(alignment: .leading,spacing: 12) {
            Text("THE WORDS YOU HAVE KEPT").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            TextField("Search words and meanings",text: Binding(get: { filters.shelfQuery },set: { value in
                filters.shelfQuery = String(value.prefix(160)); filters.shelfLimit = 50; shelfExportStatus = ""
            })).textFieldStyle(.roundedBorder)
            Picker("Language",selection: Binding(get: { language },set: { filters.shelfLanguage = $0; filters.shelfLimit = 50; shelfExportStatus = "" })) {
                ForEach(languages,id: \.self) { Text($0).tag($0) }
            }
            Picker("Order",selection: Binding(get: { filters.shelfSort },set: { filters.shelfSort = $0; filters.shelfLimit = 50; shelfExportStatus = "" })) {
                Text("Recently saved").tag("Recently saved")
                Text("Alphabetical").tag("Alphabetical")
            }
            if shelfEntries == nil { ProgressView("Reading your collection…") }
            else {
                paragraph("\(matches.count) matching entries · \(distinctIds.count) saved references")
                let missing = distinctIds.count - records.count
                if missing > 0 { paragraph("\(missing) references cannot be read from the current dictionary. They remain saved.") }
                Button("Copy matching entries") {
                    var export = ""
                    var tooLarge = false
                    for entry in matches {
                        let line = entry.word + " · " + entry.language + "\n" + entry.definitions.joined(separator: "\n") + "\n\n"
                        if export.utf16.count + line.utf16.count > 262144 { tooLarge = true; break }
                        export.append(line)
                    }
                    if tooLarge { shelfExportStatus = "The selection is too large to copy. Narrow your search or language filter." }
                    else { UIPasteboard.general.string = export; shelfExportStatus = "Copied \(matches.count) entries as plain text." }
                }.buttonStyle(.bordered).disabled(matches.isEmpty)
                if !shelfExportStatus.isEmpty { paragraph(shelfExportStatus) }
                if matches.isEmpty { paragraph(ids.isEmpty ? "Your collection is empty. Save words from their profiles." : "No readable entries match these filters.") }
                ForEach(Array(matches.prefix(filters.shelfLimit))) { entry in
                    link(entry.word, entry.language + (entry.definitions.first.map { " · " + $0 } ?? "")) { vm.openWord(entry) }
                }
                if matches.count > filters.shelfLimit {
                    Button("Show more entries") { filters.shelfLimit += 50 }.buttonStyle(.bordered)
                }
            }
        }
        .task(id: distinctIds) {
            shelfEntries = nil
            var loaded: [WordEntry] = []
            for (index,id) in distinctIds.enumerated() {
                if Task.isCancelled { return }
                if let entry = vm.resolveWord(id) { loaded.append(entry) }
                if index % 16 == 15 { await Task.yield() }
            }
            if !Task.isCancelled { shelfEntries = loaded }
        }
    }
    @ViewBuilder private var idiomContent: some View {
        if let idiom {
            Text("AN EXPRESSION FROM THE LIBRARY").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text(idiom.phrase).font(.lexiconDisplay(30))
            paragraph(idiom.kind + " · English")
            Text("What it means").font(.lexiconDisplay(22))
            paragraph(idiom.meaning)
            Text("In a sentence").font(.lexiconDisplay(22))
            paragraph(idiom.example)
            Button("Hear the expression") { vm.pronounce(idiom.phrase) }.buttonStyle(.borderedProminent)
            Button("Hear slowly") { vm.pronounce(idiom.phrase,language:"English",slow:true) }.buttonStyle(.bordered)
            paragraph("Literal readings, historical origins and cross-language equivalents are not recorded for this entry. Do not infer an idiom's meaning by translating its words individually.")
            link("Study the meaning") { vm.openChild(ChildPage(kind:.idiomPassage,key:idiom.id,index:0)) }
            link("Study the usage example") { vm.openChild(ChildPage(kind:.idiomPassage,key:idiom.id,index:1)) }
            link("Explore the words in context","Dictionary senses, not a new interpretation") { vm.openChild(ChildPage(kind:.readingLibrary,key:idiom.example,index:4,sourceCode:"en")) }
            link("Keep in a Collection") { vm.openChild(ChildPage(kind:.collection,key:idiom.id,index:4,shareKind:"phrase")) }
            link("Keep the expression in Notes") {
                let created = vm.addNote(category:.wordNote,title:idiom.phrase,body:idiom.meaning + "\n\n" + idiom.example)
                vm.openChild(ChildPage(kind:.note,key:created.id))
            }
            link("Copy expression",trailing:false) { UIPasteboard.general.string = idiom.phrase }
            Text("Other expressions in the collection").font(.lexiconDisplay(22))
            ForEach(LexiconData.idiomsAndPhrases.filter { $0.id != idiom.id && $0.kind == idiom.kind }) { related in
                link(related.phrase,"Same catalogue category, not necessarily equivalent") { vm.openChild(ChildPage(kind:.idiom,key:related.id)) }
            }
        } else { paragraph("This phrase is unavailable.") }
    }
    @ViewBuilder private var idiomPassageContent: some View {
        if let idiom {
            let passage = page.index == 0 ? idiom.meaning : idiom.example
            paragraph(passage)
            link("Copy passage", trailing: false) { UIPasteboard.general.string = passage }
            link("Save to notes") {
                let created = vm.addNote(category: .wordNote, title: idiom.phrase, body: passage)
                vm.openChild(ChildPage(kind: .note, key: created.id))
            }
        } else { paragraph("This phrase is unavailable.") }
    }
    @ViewBuilder private var sectionContent: some View {
        let passages = word.sectionItems(page.key)
        if passages.isEmpty { paragraph("No \(page.key.lowercased()) are available for this word.") }
        ForEach(Array(passages.enumerated()), id: \.offset) { index, value in
            link(value) { vm.openChild(ChildPage(kind: .wordPassage, key: page.key, index: index), word: word) }
        }
        link("Word profile", word.word) { vm.openWord(word) }
    }
    @ViewBuilder private var passageContent: some View {
        let passages = word.sectionItems(page.key)
        if passages.indices.contains(page.index) {
            let passage = passages[page.index]
            paragraph(passage)
            if ["Synonyms", "Antonyms", "Related Words"].contains(page.key) {
                link("Look up this word", passage) { vm.lookupSelectedText(passage) }
            }
            link("Copy passage", trailing: false) { UIPasteboard.general.string = passage }
            link("Save to notes", "Create a word note") {
                let created = vm.addNote(category: .wordNote, title: "\(word.word) — \(page.key)", body: passage, linkedWordIds: [word.id])
                vm.openChild(ChildPage(kind: .note, key: created.id))
            }
        } else { paragraph("This passage is no longer available.") }
    }
    @ViewBuilder private var noteContent: some View {
        if let note {
            paragraph(note.body.isEmpty ? "This note is empty." : note.body)
            ForEach(note.linkedWordIds ?? [],id:\.self) { id in
                if let entry = vm.resolveWord(id) { link(entry.word,"Linked vocabulary · "+entry.language) { vm.openWord(entry) } }
                else { paragraph("Unavailable linked vocabulary: "+id) }
            }
            ForEach(note.attachments ?? []) { attachment in
                link(attachment.name,"Attached reading text") { vm.openChild(ChildPage(kind: .note,key: note.id,index: 1,attachmentId: attachment.id)) }
            }
            link("Keep in a Collection") { vm.openChild(ChildPage(kind:.collection,key:note.id,index:4,shareKind:"note")) }
            link("Edit note", note.dateLabel) { vm.openChild(ChildPage(kind: .noteEditor, key: note.id)) }
            link(note.bookmarked ? "Remove bookmark" : "Bookmark note", trailing: false) { vm.toggleNoteBookmark(note.id) }
            link("Copy note", trailing: false) { UIPasteboard.general.string = note.body }
            if !note.body.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                link("Explore note vocabulary", "Open the selected-text companion") {
                    vm.openChild(ChildPage(kind: .translationStudio, key: boundedEditorText(note.body, limit: 4096), index: 5, inputTruncated: note.body.utf16.count > 4096))
                }
            }
            link("Delete note", trailing: false) { confirmation = "delete" }
        } else { paragraph("This note has been removed.") }
    }
    @ViewBuilder private var pronunciationContents: some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .bellFlower)
            Text("THE SOUND OF WORDS").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text(word.word).font(.lexiconDisplay(36)).textSelection(.enabled)
            paragraph(word.language)
            Text("Recorded pronunciation").font(.lexiconDisplay(20))
            paragraph(word.phonetic.isEmpty ? "No phonetic transcription recorded." : word.phonetic)
            paragraph("Syllable boundaries are shown only if supplied in the entry; Lexora does not guess them.")
            PronunciationPlaybackControls(word:word).id(word.id)
            paragraph("Speech uses an installed device voice. Regional pronunciation depends on the voice available; no recorded regional variants are promised.")
            Text("Hear it in a sentence").font(.lexiconDisplay(22))
            if word.examples.isEmpty { paragraph("No recorded examples for this entry.") }
            ForEach(Array(word.examples.prefix(10).enumerated()),id:\.offset) { _,example in
                paragraph(example)
                Button("Listen to example") { vm.pronounce(example,language:word.language) }
            }
            link("Return to word profile",word.word) { vm.openWord(word) }
            link("Keep a pronunciation note") { vm.openChild(ChildPage(kind:.newNote,key:NoteCategory.wordNote.rawValue,index:1),word:word) }
        }.onDisappear { vm.stopPronunciation() }
    }

    @ViewBuilder private var wordRelationshipContents: some View {
        let groups = [("Synonyms",word.synonyms),("Antonyms",word.antonyms),("Related words",word.relatedWords)]
        TranslationWorkshopArtwork(motif: .meaningBranches)
        Text("A FAMILY OF MEANINGS").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
        Text(word.word).font(.lexiconDisplay(32))
        paragraph(word.language + " · " + word.partOfSpeechLabel)
        if let definition = word.definitions.first { paragraph(definition) }
        paragraph("Follow the recorded relationships outward from this entry. Related words need not be interchangeable.")
        TextField("Find a related word",text:$filters.relationshipQuery).textFieldStyle(.roundedBorder)
        Picker("Relationship",selection:$filters.relationshipFilter) {
            ForEach(["All relationships"] + groups.map { $0.0 },id:\.self) { Text($0).tag($0) }
        }.pickerStyle(.menu)
        ForEach(Array(groups.enumerated()),id:\.offset) { _,group in
            if filters.relationshipFilter == "All relationships" || filters.relationshipFilter == group.0 {
                let terms = group.1.enumerated().filter { pair in !group.1.prefix(pair.offset).contains(pair.element) && (filters.relationshipQuery.isEmpty || pair.element.localizedCaseInsensitiveContains(filters.relationshipQuery)) }.map { $0.element }
                Text(group.0 + " · " + String(terms.count)).font(.lexiconDisplay(22))
                if terms.isEmpty { paragraph("No matching recorded terms.") }
                ForEach(Array(terms.prefix(100)),id:\.self) { term in
                    let matches = vm.translationEntries(term,sourceName:word.language).prefix(4)
                    VStack(alignment:.leading,spacing:6) {
                        Text(term).font(.lexiconDisplay(22))
                        if matches.isEmpty { paragraph("No separate local entry for this spelling.") }
                        ForEach(Array(matches)) { candidate in
                            paragraph(candidate.partOfSpeechLabel + " · " + (candidate.definitions.first ?? "No definition recorded"))
                            Button("Read entry") { vm.openWord(candidate) }
                        }
                        Button("Search all languages") { vm.lookupSelectedText(term) }
                    }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
                    .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
                }
            }
        }
        paragraph("Intensity, register and semantic distance are not scored unless supplied by the dictionary. Compare the definitions before substituting a word.")
        link("Return to word profile",word.word) { vm.openWord(word) }
    }

    @ViewBuilder private var wordEtymologyContents: some View {
        TranslationWorkshopArtwork(motif: .originScroll)
        Text("THROUGH THE CENTURIES").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
        Text(word.word).font(.lexiconDisplay(32))
        paragraph(word.language + " · " + word.partOfSpeechLabel)
        Text("The recorded origin").font(.lexiconDisplay(23))
        paragraph(word.etymology.isEmpty ? "No origin is recorded for this entry." : word.etymology)
        Text("Historical record").font(.lexiconDisplay(22))
        if !word.originPeriod.isEmpty && !word.etymology.isEmpty {
            paragraph("Catalogue period: " + word.originPeriod + ". This is the entry's recorded period, not a separately verified earliest attestation.")
        } else { paragraph("No separate dated historical milestone is recorded.") }
        paragraph("Language transitions are preserved in the original etymology text. Lexora does not infer dates or split a prose account into unverified milestones.")
        if !word.etymology.isEmpty {
            Button("Copy origin account") { UIPasteboard.general.string = word.etymology }
            Button("Keep origin in Notes") {
                let note = vm.addNote(category:.wordNote,title:word.word + " — Etymology",body:word.etymology,linkedWordIds:[word.id])
                vm.openChild(ChildPage(kind:.note,key:note.id))
            }.buttonStyle(.bordered)
        }
        let roots = LexiconData.morphemeRoots.filter { root in root.derivatives.contains { $0.caseInsensitiveCompare(word.word) == .orderedSame } }
        if !roots.isEmpty {
            Text("Recorded root notebook connections").font(.lexiconDisplay(22))
            ForEach(roots,id:\.root) { root in
                link(root.root,root.meaning + " · " + root.origin) { vm.openChild(ChildPage(kind:.wordActions,index:2),word:word) }
            }
        }
        if !sources.isEmpty { link("Word sources","Attribution for the original entry") { vm.openChild(ChildPage(kind:.sources),word:word) } }
        else { paragraph("No separate source record is available.") }
        link("Word Relationships") { vm.openChild(ChildPage(kind:.wordActions,index:3),word:word) }
    }

    @ViewBuilder private var wordUsageContents: some View {
        let code = word.language.caseInsensitiveCompare("English") == .orderedSame ? "en" :
            vm.catalogInfo?.languages.first { $0.name.caseInsensitiveCompare(word.language) == .orderedSame }?.code ??
            LexiconData.thirtySixLanguages.first { $0.0.caseInsensitiveCompare(word.language) == .orderedSame }?.1
        TranslationWorkshopArtwork(motif: .fieldNotebook)
        Text("WORDS IN THEIR HABITAT").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
        Text(word.word).font(.lexiconDisplay(32))
        paragraph(word.language + " · " + word.partOfSpeechLabel)
        ForEach(Array(word.definitions.enumerated()),id:\.offset) { _,definition in paragraph(definition) }
        paragraph("Observe the recorded examples and compare their vocabulary and sentence structure. Register and grammatical patterns are not automatically classified.")
        TextField("Find a phrase in the examples",text:$filters.usageQuery).textFieldStyle(.roundedBorder)
        let examples = word.examples.enumerated().filter { pair in
            !word.examples.prefix(pair.offset).contains(pair.element) && (filters.usageQuery.isEmpty || pair.element.localizedCaseInsensitiveContains(filters.usageQuery))
        }.map { $0.element }
        Text("\(examples.count) matching recorded examples").font(.lexiconBody(13)).foregroundStyle(p.accent)
        if examples.isEmpty { paragraph("No recorded examples match. Try clearing the search.") }
        ForEach(Array(examples.enumerated()),id:\.offset) { _,example in
            VStack(alignment:.leading,spacing:8) {
                paragraph(example)
                Button("Listen to the sentence") { vm.pronounce(example,language:word.language) }
                Button("Copy sentence") { UIPasteboard.general.string = example }
                Button("Explore words in this example") { vm.openChild(ChildPage(kind:.readingLibrary,key:boundedEditorText(example,limit:4096),index:4,sourceCode:code)) }.buttonStyle(.bordered)
                Button("Keep in Notes") {
                    let note = vm.addNote(category:.wordNote,title:word.word + " — Usage",body:example,linkedWordIds:[word.id])
                    vm.openChild(ChildPage(kind:.note,key:note.id))
                }
            }.padding(12).frame(maxWidth:.infinity,alignment:.leading)
                .background(p.card,in:RoundedRectangle(cornerRadius:12))
                .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
        }
        paragraph("The examples are supplied by the entry. Literary, academic, professional and conversational categories require explicit source labels, which this catalog does not provide.")
        link("Compare related words") { vm.openChild(ChildPage(kind:.wordActions,index:3),word:word) }
        if !sources.isEmpty { link("Word sources") { vm.openChild(ChildPage(kind:.sources),word:word) } }
    }

    @ViewBuilder private var wordActionsContent: some View {
        link("Word Builder") { vm.openChild(ChildPage(kind: .wordActions, index: 2), word: word) }
        link("Word Relationships") { vm.openChild(ChildPage(kind: .wordActions, index: 3), word: word) }
        link("Etymology Journey") { vm.openChild(ChildPage(kind: .wordActions, index: 4), word: word) }
        link("Usage & Context") { vm.openChild(ChildPage(kind: .wordActions, index: 5), word: word) }
        link("Pronunciation Studio", "Listen at two speeds") {
            vm.openChild(ChildPage(kind: .wordActions, index: 1), word: word)
        }
        paragraph(word.definitions.first ?? "")
        link(vm.isSaved(word.id) ? "Remove bookmark" : "Bookmark word", trailing: false) { vm.toggleSave(word.id) }
        link(vm.isFavorite(word.id) ? "Remove favorite" : "Favorite word", trailing: false) { vm.toggleFavorite(word.id) }
        link("Write a word note") { vm.openChild(ChildPage(kind: .newNote, key: NoteCategory.wordNote.rawValue, index: 1), word: word) }
        if !sources.isEmpty { link("Word sources", "Attribution and revision history") { vm.openChild(ChildPage(kind: .sources), word: word) } }
        if vm.resolveWord(word.id) != nil {
            link("Add to study list") { vm.openChild(ChildPage(kind: .addToStudy), word: word) }
            link("Keep in a Collection") { vm.openChild(ChildPage(kind:.collection,key:word.id,index:4,shareKind:"word"),word:word) }
        } else { paragraph("This entry is not currently available for offline study.") }
    }
    @ViewBuilder private var addToStudyContent: some View {
        ForEach(vm.studyLists) { destination in
            let present = destination.wordIds.contains(word.id)
            link(destination.title, present ? "Already in this list" : "\(destination.totalWords) words") {
                if present || vm.addWordToStudyList(destination.id, wordId: word.id) {
                    vm.openChild(ChildPage(kind: .studyList, key: destination.id))
                }
            }
        }
        link("Create a study list", "Start with this word") {
            vm.openChild(ChildPage(kind: .newStudyList, key: word.id, index: 1), word: word)
        }
    }
    private var newNoteContent: some View {
        let category = NoteCategory(rawValue: page.key) ?? .personal
        return ChildNoteEditor(initialTitle: page.index == 1 ? word.word : "New " + category.rawValue,
                               initialBody: page.index == 1 ? word.definitions.joined(separator: "\n") : "") { title, body in
            let created = vm.addNote(category: category, title: title, body: body, linkedWordIds: page.index == 1 ? [word.id] : [])
            vm.navigateBack()
            vm.openChild(ChildPage(kind: .note, key: created.id))
        }
    }
    @ViewBuilder private var editorContent: some View {
        if page.kind == .noteEditor, let note {
            NotebookEditor(note:note).id(note.id)
        } else if page.kind == .templateDraft, let template {
            ChildNoteEditor(initialTitle: template.title, initialBody: template.sampleWords.isEmpty ? template.subtitle : template.sampleWords.joined(separator: ", ")) { title, body in
                let created = vm.addNote(category: template.category.noteCategory, title: title, body: body)
                vm.navigateBack()
                vm.openChild(ChildPage(kind: .note, key: created.id))
            }
        } else { paragraph("This item is no longer available.") }
    }
    @ViewBuilder private var editStudyContent: some View {
        if let list {
            ChildRenameStudyList(list: list)
            paragraph("Remove words below. Learned progress adjusts automatically.")
            ForEach(Array(Set(list.wordIds)).sorted(), id: \.self) { id in
                link("Remove " + (vm.resolveWord(id)?.word ?? id), trailing: false) {
                    removeWordId = id
                    confirmation = "remove_word"
                }
            }
            if list.id.hasPrefix("sl_custom_") { link("Delete study list", trailing: false) { confirmation = "delete_list" } }
        } else { paragraph("This study list no longer exists.") }
    }
    @ViewBuilder private var editTemplateContent: some View {
        if let template, template.id.hasPrefix("tpl_") { ChildEditTemplate(template: template) }
        else { paragraph("This template cannot be edited.") }
    }
    @ViewBuilder private var studyContent: some View {
        if let list {
            if list.completedWords < list.wordIds.count {
                link("Continue practice", "\(list.percentComplete)% complete") { vm.openChild(ChildPage(kind: .practice, key: list.id)) }
            }
            link("Review all words") { vm.openChild(ChildPage(kind: .practice, key: list.id, index: 1)) }
            link("Learning Goals") { vm.openChild(ChildPage(kind: .studyList, index: 1)) }
            link("Learning Progress") { vm.openChild(ChildPage(kind: .studyList, index: 2)) }
            link("Personal Study Plan") { vm.openChild(ChildPage(kind: .studyList, index: 3)) }
            StudyVolumeDetails(list:list)
            link("Edit study list") { vm.openChild(ChildPage(kind: .editStudyList, key: list.id)) }
            if list.completedWords > 0 { link("Reset progress", "Start this list again", trailing: false) { confirmation = "reset" } }
        } else { paragraph("This study list no longer exists.") }
    }
    @ViewBuilder private var practiceContent: some View {
        if let list {
            if list.completedWords >= list.wordIds.count {
                paragraph("All words learned. Return to your list to revisit them.")
            } else if let entry = vm.resolveWord(list.wordIds[list.completedWords]) {
                FirstPracticeLeaf(list:list,entry:entry).id(list.completedWords)
            } else { paragraph("The next word is unavailable in the offline dictionary.") }
        } else { paragraph("This study list no longer exists.") }
    }
    @ViewBuilder private var templateContent: some View {
        if let template {
            paragraph(template.subtitle)
            link("Write from this template", "Open an editable note") { vm.openChild(ChildPage(kind: .templateDraft, key: template.id)) }
            ForEach(Array(template.sampleWords.enumerated()), id: \.offset) { _, term in
                link(term, "Look up in the dictionary") { vm.lookupSelectedText(term) }
            }
            link(template.starred ? "Unstar template" : "Star template", trailing: false) { vm.toggleTemplateStar(template.id) }
            if template.id.hasPrefix("tpl_") {
                link("Edit template") { vm.openChild(ChildPage(kind: .editTemplate, key: template.id)) }
                link("Delete template", trailing: false) { confirmation = "delete_template" }
            }
        } else { paragraph("This template is no longer available.") }
    }
    @ViewBuilder private var historyContent: some View {
        link("Full activity history", "Search, translations, and notes") { vm.openChild(ChildPage(kind: .history, index: 1)) }
        if vm.recentSearches.isEmpty { paragraph("Your search history is empty.") }
        ForEach(Array(vm.recentSearches.enumerated()), id: \.offset) { _, term in
            link(term, "Search again") { vm.lookupCategoryTerm(term) }
        }
        if !vm.recentSearches.isEmpty { link("Clear search history", trailing: false) { confirmation = "history" } }
        paragraph("Recently viewed words")
        ForEach(vm.recentlyViewedIds, id: \.self) { id in
            if let entry = vm.resolveWord(id) { link(entry.word, "Word profile") { vm.openWord(entry) } }
        }
    }
    @ViewBuilder private var writingContents: some View {
        link("New draft", "An empty page") { vm.openChild(ChildPage(kind: .draftEditor)) }
        link("Rewrite & Tone", "Try a different register") { vm.openChild(ChildPage(kind: .writingStudio, index: 1)) }
        link("Proofreading", "Review spacing and punctuation") { vm.openChild(ChildPage(kind: .writingStudio, index: 2)) }
        link("Paraphrase & Clarity", "Simplify familiar phrases") { vm.openChild(ChildPage(kind: .writingStudio, index: 3)) }
        link("Email & professional replies", "Draft a reply beside the original") { vm.openChild(ChildPage(kind: .writingStudio, index: 4)) }
        link("Social & message composer", "Compose a message, reply, or caption") { vm.openChild(ChildPage(kind: .writingStudio, index: 5)) }
        link("Creative writing desk", "Shape a scene or character") { vm.openChild(ChildPage(kind: .writingStudio, index: 6)) }
        link("Quick templates", "Start from a writing prompt") { vm.navigate(to: .quickTemplates) }
        link("Dictionary", "Find a more precise word") { vm.navigate(to: .dictionaryHome) }
        ForEach(vm.notes.filter { $0.category == .personal }) { draft in
            link(draft.title, "Personal note") { vm.openChild(ChildPage(kind: .noteEditor, key: draft.id)) }
        }
    }

    @ViewBuilder private var translationContent: some View {
        if let translation, page.index == 2 {
            TextHandoffForm(word: word, translation: translation)
        } else if let translation, page.index == 1 {
            TranslationNuanceForm(word: word, translation: translation)
        } else if let translation {
            TranslationResultForm(word: word, translation: translation)
        } else { paragraph("No offline translation is available.") }
    }
    @ViewBuilder private var sourcesContent: some View {
        if sources.isEmpty { paragraph("No source page is recorded for this entry.") }
        else {
            paragraph("Wiktionary contributors. Source pages include attribution and revision history.")
            ForEach(sources, id: \.self) { source in
                link("Copy source link", source, trailing: false) { UIPasteboard.general.string = source }
            }
        }
    }
    @ViewBuilder private var offlinePackContents: some View {
        let info = vm.catalogInfo
        let installed = Dictionary(uniqueKeysWithValues:(info?.languages ?? []).map { ($0.code,$0) })
        let all = (info?.languages.map { ($0.code,$0.name) } ?? []) + [("en","English")] + LexiconData.thirtySixLanguages.map { ($0.1,$0.0) }
        let names = all.enumerated().filter { pair in !all.prefix(pair.offset).contains { $0.0 == pair.element.0 } }.map { $0.element }.sorted { $0.1 < $1.1 }
        let starter = Dictionary(grouping:LexiconData.dictionary.flatMap { LexiconData.translationsFor($0) },by:{ $0.code })
        TranslationWorkshopArtwork(motif: .catalogueCabinet)
        Text("THE OFFLINE CATALOGUE").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
        paragraph("Local resources, kept together in one verified dictionary volume.")
        Text("Integrity and storage").font(.lexiconDisplay(23))
        if vm.catalogLoading { ProgressView("Reading and checking catalogue resources…") }
        else if let info {
            paragraph(info.developmentOnly ? "Development catalog accepted · partial coverage" : info.imported ? "Imported catalog accepted" : "Bundled catalog accepted")
            paragraph("\(info.languages.count) languages · \(info.wordCount) entries · \(info.translationCount) translation records")
            paragraph("Shared database: " + ByteCountFormatter.string(fromByteCount:info.fileSizeBytes,countStyle:.file))
        } else { paragraph("No accepted full catalog. Starter resources remain available.") }
        if let free = (try? FileManager.default.attributesOfFileSystem(forPath:NSHomeDirectory()))?[.systemFreeSize] as? NSNumber {
            paragraph("Device free space: " + ByteCountFormatter.string(fromByteCount:free.int64Value,countStyle:.file))
        }
        Button("Recheck catalogue resources") { vm.recheckBundledCatalog() }.buttonStyle(.borderedProminent).disabled(vm.catalogLoading)
        Text("Acquisition and updates").font(.lexiconDisplay(23))
        paragraph("Install a trusted staged catalogue folder from your device. No remote download source is configured.")
        Button("Manage local catalogue") { vm.openChild(ChildPage(kind:.languages,index:3)) }.buttonStyle(.bordered).disabled(vm.catalogLoading)
        TextField("Find a language volume",text:$filters.languageQuery).textFieldStyle(.roundedBorder)
        Picker("Show",selection:$filters.offlineAvailabilityFilter) { ForEach(["All languages","Catalog installed","Starter only","Not available"],id:\.self) { Text($0).tag($0) } }.pickerStyle(.menu)
        let query = filters.languageQuery.trimmingCharacters(in:.whitespacesAndNewlines)
        let visible = names.filter { pair in
            let status = installed[pair.0] != nil ? "Catalog installed" : (pair.0 == "en" || starter[pair.0] != nil ? "Starter only" : "Not available")
            return (query.isEmpty || pair.0.localizedCaseInsensitiveContains(query) || pair.1.localizedCaseInsensitiveContains(query)) &&
                (filters.offlineAvailabilityFilter == "All languages" || filters.offlineAvailabilityFilter == status)
        }
        if visible.isEmpty { paragraph("No matching volumes.") }
        ForEach(Array(visible.enumerated()),id:\.offset) { _,pair in
            let status = installed[pair.0].map { "\($0.wordCount) catalog entries" } ?? (pair.0 == "en" ? "Starter dictionary" : starter[pair.0].map { "\($0.count) starter equivalents" } ?? "Not installed")
            link(pair.1,status) { vm.openChild(ChildPage(kind:.language,key:pair.0,index:-1)) }
        }
    }

    @ViewBuilder private var languagesContent: some View {
        let installed = Dictionary(uniqueKeysWithValues:(vm.catalogInfo?.languages ?? []).map { ($0.code,$0) })
        let starter = Dictionary(grouping:entries,by:{ $0.1.code })
        let all = (vm.catalogInfo?.languages.map { ($0.code,$0.name) } ?? []) + [("en","English")] + LexiconData.thirtySixLanguages.map { ($0.1,$0.0) } + entries.map { ($0.1.code,$0.1.language) }
        let names = all.enumerated().filter { pair in !all.prefix(pair.offset).contains { $0.0 == pair.element.0 } }.map { $0.element }.sorted { $0.1 < $1.1 }
        let query = filters.languageQuery.trimmingCharacters(in:.whitespacesAndNewlines)
        TranslationWorkshopArtwork(motif: .atlasCompass)
        Text("THE SCHOLAR'S ATLAS").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
        paragraph("Explore the languages of the world, one volume at a time. The atlas includes planned languages as well as resources present on this device.")
        paragraph(vm.catalogLoading ? "Checking bundled dictionary…" : "\(installed.count) catalog languages · \(names.count) atlas entries")
        link("Language Pair Manager","Choose preferred directions") { vm.openChild(ChildPage(kind:.languages,index:1)) }
        link("Offline Library & Downloads","Inspect bundled dictionary resources") { vm.openChild(ChildPage(kind:.languages,index:2)) }
        link("Phrase & Idiom Explorer","Browse recorded English expressions") { vm.openChild(ChildPage(kind:.idiom)) }
        TextField("Find a language",text:$filters.languageQuery).textFieldStyle(.roundedBorder)
        Picker("Availability",selection:$filters.atlasFilter) {
            ForEach(["All languages","Catalog installed","Starter only","Not available"],id:\.self) { Text($0).tag($0) }
        }.pickerStyle(.menu)
        Picker("Language family",selection:$filters.familyFilter) {
            ForEach(["All families"] + Set(names.map { atlasFamily($0.0) }).sorted(),id:\.self) { Text($0).tag($0) }
        }.pickerStyle(.menu)
        let visible = names.filter { pair in
            let code = pair.0
            let native = Locale(identifier:code).localizedString(forLanguageCode:code) ?? code
            let availability = installed[code] != nil ? "Catalog installed" : (code == "en" || starter[code] != nil ? "Starter only" : "Not available")
            return (query.isEmpty || [pair.1,code,native,atlasFamily(code),atlasScript(code)].contains { $0.localizedCaseInsensitiveContains(query) }) &&
                (filters.atlasFilter == "All languages" || filters.atlasFilter == availability) && (filters.familyFilter == "All families" || filters.familyFilter == atlasFamily(code))
        }
        if visible.isEmpty { paragraph("No languages match these filters.") }
        ForEach(Array(visible.enumerated()),id:\.offset) { _,pair in
            let code = pair.0
            let native = Locale(identifier:code).localizedString(forLanguageCode:code) ?? code
            let status = installed[code].map { "\($0.wordCount) catalog entries" } ?? (code == "en" ? "Starter dictionary" : starter[code].map { "\($0.count) starter equivalents" } ?? "Not installed")
            link(pair.1,[native,atlasScript(code),atlasFamily(code),status].joined(separator:" · ")) { vm.openChild(ChildPage(kind:.language,key:code)) }
        }
    }
    @ViewBuilder private var languageContent: some View {
        let locale = Locale(identifier: page.key)
        if let nativeName = locale.localizedString(forLanguageCode: page.key) {
            paragraph(nativeName + " · " + page.key)
        }
        if page.index == 0 {
            TranslationWorkshopArtwork(motif: .languageLeaf)
            Text("A LANGUAGE IN THE ATLAS").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            paragraph("Language group: " + atlasFamily(page.key))
            paragraph("Principal writing system: " + atlasScript(page.key))
            paragraph(["ar","fa","ur"].contains(page.key) ? "Main writing direction: right to left" : atlasScript(page.key) == "Not recorded" ? "Writing direction not recorded" : "Horizontal text is ordinarily read left to right; some scripts also have vertical traditions.")
            paragraph("Regional spelling and pronunciation can vary. The atlas does not infer dialect coverage from a language code.")
            link("Choose a language pair","Set a preferred translation direction") { vm.openChild(ChildPage(kind:.languages,index:1,sourceCode:page.key)) }
            link("Explore this language in Translation Studio","Recorded equivalents only") { vm.openChild(ChildPage(kind:.translationStudio,sourceCode:page.key)) }
            let sample = catalogLanguage != nil ? vm.catalogWords(page.key,offset:0,limit:1).first : LexiconData.dictionary.first { page.key == "en" && $0.language == "English" }
            if let sample {
                link("Listen to a dictionary entry",sample.word) { vm.openChild(ChildPage(kind:.wordActions,index:1),word:sample) }
            }
            Text("Dictionary resources").font(.lexiconDisplay(22))
        }
        if page.index < 0 {
            TranslationWorkshopArtwork(motif: .sealedVolume)
            Text("THE OFFLINE VOLUME RECORD").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            if let language = catalogLanguage, let info = vm.catalogInfo {
                paragraph(language.name)
                paragraph("\(language.wordCount) dictionary entries · \(language.translationCount) translation records")
                paragraph(info.developmentOnly ? "Development catalog with partial coverage." : info.complete ? "Bundled catalog accepted by the coverage and integrity checks." : "Coverage gate has not passed.")
                paragraph("Shared catalog size: \(ByteCountFormatter.string(fromByteCount:info.fileSizeBytes,countStyle:.file)) · schema \(info.schemaVersion)")
                paragraph("SHA-256 of the shared catalog: " + info.sha256)
                paragraph("Languages share one local SQLite catalog. Individual pack sizes, download versions and independent deletion are not supported.")
                if let sample = vm.catalogWords(page.key,offset:0,limit:1).first {
                    link("Inspect a recorded entry",sample.word) { vm.openWord(sample) }
                }
            } else {
                let count = entries.filter { $0.1.code == page.key }.count
                paragraph(page.key == "en" ? "Bundled starter English dictionary." : count > 0 ? "\(count) starter equivalents · included with Lexora" : "No local dictionary records identified for this language.")
                paragraph("No separate pack is installed. No download source is configured.")
            }
            paragraph("Pronunciation depends on an installed device voice. Dictionary availability does not guarantee a speech voice or sentence translation.")
            link("Return to language profile") { vm.openChild(ChildPage(kind:.language,key:page.key,index:0)) }
            link("Offline Library and integrity checks") { vm.openChild(ChildPage(kind:.languages,index:2)) }
        } else if let language = catalogLanguage {
            link("Offline Pack Detail") { vm.openChild(ChildPage(kind: .language, key: page.key, index: -1)) }
            TextField("Search within " + language.name,text:Binding(get:{filters.languageEntryQuery},set:{
                filters.languageEntryQuery = boundedEditorText($0,limit:256); filters.languageEntryLimit = 50
            })).textFieldStyle(.roundedBorder)
            Picker("Search field",selection:Binding(get:{filters.languageEntryScope},set:{
                filters.languageEntryScope = $0; filters.languageEntryLimit = 50
            })) {
                ForEach(["Words","Meanings","Examples"],id:\.self) { Text($0).tag($0) }
            }.pickerStyle(.menu)
            if !filters.languageEntryQuery.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty {
                let matches = vm.searchCatalogLanguage(page.key,query:filters.languageEntryQuery,scope:filters.languageEntryScope,limit:filters.languageEntryLimit)
                paragraph("Showing \(matches.count) matching records from this language only.")
                Button("Return to alphabetical browsing") { filters.languageEntryQuery = ""; filters.languageEntryLimit = 50 }
                if matches.isEmpty { paragraph("No matching records in this language.") }
                ForEach(matches) { entry in link(entry.word,entry.definitions.first) { vm.openWord(entry) } }
                if matches.count == filters.languageEntryLimit && filters.languageEntryLimit < 1000 {
                    Button("Show more matches") { filters.languageEntryLimit = min(1000,filters.languageEntryLimit+50) }
                }
                if matches.count == 1000 { paragraph("Showing the first 1,000 matches. Narrow the search for additional precision.") }
            } else {
                let words = vm.catalogWords(page.key, offset: page.index, limit: 100)
                if words.isEmpty { paragraph("No entries are available on this page.") }
                else { paragraph("Entries \(page.index + 1)–\(page.index + words.count) of \(language.wordCount)") }
                ForEach(words) { entry in
                    link(entry.word, entry.definitions.first) { vm.openWord(entry) }
                }
                if page.index > 0 {
                    link("Previous page") { vm.openChild(ChildPage(kind:.language,key:page.key,index:max(0,page.index-100))) }
                }
                if page.index > 100 {
                    link("First page") { vm.openChild(ChildPage(kind: .language, key: page.key)) }
                }
                if !words.isEmpty && page.index + words.count < language.wordCount {
                    link("Next page") { vm.openChild(ChildPage(kind: .language, key: page.key, index: page.index + words.count)) }
                }
            }
        } else {
            link("Offline Pack Detail") { vm.openChild(ChildPage(kind: .language, key: page.key, index: -1)) }
            let matching = entries.filter { $0.1.code == page.key }.sorted { $0.0.word.localizedCaseInsensitiveCompare($1.0.word) == .orderedAscending }
            if page.key == "en" {
                ForEach(LexiconData.dictionary.filter { $0.language == "English" }) { entry in link(entry.word,entry.definitions.first) { vm.openWord(entry) } }
            }
            if matching.isEmpty && page.key != "en" { paragraph("No translations are available for this language.") }
            ForEach(Array(matching.enumerated()), id: \.offset) { _, pair in
                link(pair.0.word, pair.1.translated) { vm.openChild(ChildPage(kind: .translation, key: pair.1.id), word: pair.0) }
            }
        }
    }
    private func paragraph(_ value: String) -> some View {
        Text(value).font(.lexiconLong(17)).foregroundStyle(p.foreground)
            .fixedSize(horizontal: false, vertical: true).textSelection(.enabled)
            .frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 8)
            .readingAnchor("passage:" + value)
    }
    private func link(_ title: String, _ subtitle: String? = nil, trailing: Bool = true,
                      action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 10) {
                BotanicalSprig(color: p.highlight).frame(width: 18, height: 18).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 3) {
                    Text(title).font(.lexiconDisplay(16)).foregroundStyle(p.foreground)
                    if let subtitle, !subtitle.isEmpty {
                        Text(subtitle).font(.lexiconLong(13)).foregroundStyle(p.mutedForeground)
                    }
                }.fixedSize(horizontal: false, vertical: true).frame(maxWidth: .infinity, alignment: .leading)
                if trailing { Image(systemName: "chevron.right").foregroundStyle(p.primary) }
            }
            .padding(13).frame(minHeight: 56)
            .background(scheme == .dark ? p.card.opacity(0.55) : Color(hex: "FFF8EA").opacity(0.36),
                        in: RoundedRectangle(cornerRadius: 14))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(p.border, lineWidth: 1))
        }.buttonStyle(.plain)
            .readingAnchor("link:" + title + "|" + (subtitle ?? ""))
    }
}

// Anchors preserve the reading place when iOS 16 recreates a parent view.
// The shared coordinate space is confined to each reader.
private struct ChildReadingAnchorKey: PreferenceKey {
    static var defaultValue: [String: CGRect] = [:]
    static func reduce(value: inout [String: CGRect], nextValue: () -> [String: CGRect]) {
        value.merge(nextValue(), uniquingKeysWith: { first, _ in first })
    }
}
private extension View {
    func readingAnchor(_ id: String) -> some View {
        self.id(id).background {
            GeometryReader { geometry in
                Color.clear.preference(key: ChildReadingAnchorKey.self,
                    value: [id: geometry.frame(in: .named("child-reading-scroll"))])
            }
        }
    }
}

private struct ChildNoteEditor: View {
    @State private var title: String
    @State private var text: String
    let onSave: (String, String) -> Void
    @Environment(\.colorScheme) private var scheme
    init(initialTitle: String, initialBody: String, onSave: @escaping (String, String) -> Void) {
        _title = State(initialValue: initialTitle)
        _text = State(initialValue: initialBody)
        self.onSave = onSave
    }
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 12) {
            TextField("Title", text: $title).font(.lexiconDisplay(19)).padding(12)
                .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
            TextEditor(text: $text).font(.lexiconLong(16)).frame(minHeight: 200)
                .scrollContentBackground(.hidden).padding(8)
                .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
                .accessibilityLabel("Your note")
            Button("Save note") { onSave(title, text) }
                .buttonStyle(.borderedProminent).tint(p.primary)
                .disabled(title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }.foregroundStyle(p.foreground)
    }
}

private struct ChildPracticeCard: View {
    let list: StudyListItem
    let entry: WordEntry
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var revealed = false
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 14) {
            Text("Word \(list.completedWords + 1) of \(list.wordIds.count)").font(.lexiconLong(13)).foregroundStyle(p.primary)
            Text(entry.word).font(.lexiconDisplay(30))
            Button("Pronounce") { vm.pronounce(entry.word, language: entry.language) }.buttonStyle(.bordered)
            if revealed {
                ForEach(Array(entry.definitions.enumerated()), id: \.offset) { _, definition in
                    Text(definition).font(.lexiconLong(17)).fixedSize(horizontal: false, vertical: true)
                }
                Button("Mark learned & continue") {
                    if revealed, vm.studyLists.first(where: { $0.id == list.id })?.completedWords == list.completedWords {
                        revealed = false
                        vm.advanceStudyList(list.id)
                    }
                }.buttonStyle(.borderedProminent)
                Button("Read word profile") { vm.openWord(entry) }.buttonStyle(.bordered)
            } else { Button("Reveal meaning") { revealed = true }.buttonStyle(.borderedProminent) }
        }.tint(p.primary).foregroundStyle(p.foreground).padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(p.card.opacity(0.55), in: RoundedRectangle(cornerRadius: 18))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(p.border, lineWidth: 1))
    }
}


private struct ChildCreateStudyList: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var title = ""
    @State private var words: String
    @State private var error = false
    let initialWordId: String?
    init(initialWords: String = "", initialWordId: String? = nil) {
        self.initialWordId = initialWordId
        _words = State(initialValue: initialWords)
    }
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 12) {
            if let initialWordId, let entry = vm.resolveWord(initialWordId) {
                Text(entry.word + " · " + entry.language).font(.lexiconDisplay(19)).foregroundStyle(p.primary)
            }
            Text(initialWordId != nil ? "This exact entry will be included. Add more words if you wish." : "Separate dictionary words with commas. Leave blank to use bookmarked words.")
                .font(.lexiconLong(15)).foregroundStyle(p.mutedForeground)
            TextField("List name", text: $title).font(.lexiconDisplay(18))
                .padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
            TextEditor(text: $words).font(.lexiconLong(16)).frame(minHeight: 150)
                .scrollContentBackground(.hidden).padding(8)
                .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                .accessibilityLabel("Words to study")
            if error { Text("A word is missing or ambiguous. Open its exact dictionary entry and use Add to study list.").font(.lexiconLong(14)) }
            Button("Create study list") {
                if let created = vm.createStudyListRecord(title: title, words: words, initialWordId: initialWordId) {
                    vm.navigateBack()
                    vm.openChild(ChildPage(kind: .studyList, key: created.id))
                } else { error = true }
            }.buttonStyle(.borderedProminent).tint(p.primary)
                .disabled(title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }.foregroundStyle(p.foreground)
    }
}

private struct ChildCreateTemplate: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var title = ""
    @State private var description = ""
    @State private var category: TemplateCategory = .learning
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 10) {
            TextField("Template name", text: $title).font(.lexiconDisplay(18))
                .padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
            TextEditor(text: $description).font(.lexiconLong(16)).frame(minHeight: 140)
                .scrollContentBackground(.hidden).padding(8)
                .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                .accessibilityLabel("Description")
            Text("Category").font(.lexiconDisplay(17))
            ForEach(TemplateCategory.allCases, id: \.self) { choice in
                Button { category = choice } label: {
                    HStack {
                        Text(choice.rawValue).font(.lexiconLong(16))
                        Spacer()
                        if choice == category { Image(systemName: "checkmark") }
                    }.padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
                }.buttonStyle(.plain)
            }
            Button("Create template") {
                let created = vm.createCustomTemplate(title: title, subtitle: description, category: category)
                vm.navigateBack()
                vm.openChild(ChildPage(kind: .template, key: created.id))
            }.buttonStyle(.borderedProminent).tint(p.primary)
                .disabled(title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }.foregroundStyle(p.foreground)
    }
}


private struct ChildRenameStudyList: View {
    let list: StudyListItem
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var name: String
    init(list: StudyListItem) { self.list = list; _name = State(initialValue: list.title) }
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 10) {
            TextField("List name", text: $name).font(.lexiconDisplay(18))
                .padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
            Button("Save name") { vm.renameStudyList(list.id, title: name) }
                .buttonStyle(.borderedProminent).tint(p.primary)
                .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || name == list.title)
        }.foregroundStyle(p.foreground)
    }
}
private struct ChildEditTemplate: View {
    let template: VocabTemplate
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var title: String
    @State private var description: String
    @State private var words: String
    @State private var category: TemplateCategory
    init(template: VocabTemplate) {
        self.template = template
        _title = State(initialValue: template.title)
        _description = State(initialValue: template.subtitle)
        _words = State(initialValue: template.sampleWords.joined(separator: ", "))
        _category = State(initialValue: template.category)
    }
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 12) {
            TextField("Template name", text: $title).font(.lexiconDisplay(18))
                .padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
            TextField("Description", text: $description, axis: .vertical).font(.lexiconLong(16))
                .padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
            TextField("Sample words, separated by commas", text: $words, axis: .vertical).font(.lexiconLong(16))
                .padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
            ForEach(TemplateCategory.allCases, id: \.self) { choice in
                Button { category = choice } label: {
                    HStack {
                        Text(choice.rawValue).font(.lexiconLong(16))
                        Spacer()
                        if category == choice { Image(systemName: "checkmark") }
                    }.padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
                }.buttonStyle(.plain)
            }
            Button("Save template") {
                vm.updateCustomTemplate(template.id, title: title, subtitle: description, category: category, sampleText: words)
                vm.navigateBack()
            }.buttonStyle(.borderedProminent).tint(p.primary)
                .disabled(title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }.foregroundStyle(p.foreground)
    }
}

private struct LocalCatalogueInstallForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var choosing = false
    @State private var selected: URL?
    @State private var confirmRestore = false
    @State private var pickerError = ""
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment:.leading,spacing:12) {
            Text("A new dictionary volume").font(.lexiconDisplay(23)).foregroundStyle(p.accent)
            Text("Choose the folder produced by the Lexicon catalogue staging tool. It must contain catalog.json and lexicon.sqlite. Only select files you trust: a matching SHA-256 checks integrity, not publisher authenticity.").font(.lexiconLong(16))
            Text("The active dictionary is replaced only after a successful copy and verification. Saved words, notes and study lists are not erased. Entries missing from a different corpus may no longer resolve.").font(.lexiconLong(15))
            Button(selected == nil ? "Choose catalogue folder" : "Choose a different folder") { choosing = true }.buttonStyle(.bordered).disabled(vm.catalogLoading)
            if let selected {
                Text("Folder selected. The catalogue can occupy up to 8 GiB of device storage.").font(.lexiconLong(15))
                Button("Verify and install local catalogue") { vm.installLocalCatalog(folder:selected);self.selected = nil }.buttonStyle(.borderedProminent).disabled(vm.catalogLoading)
            }
            if vm.catalogLoading { ProgressView() }
            if !pickerError.isEmpty { Text(pickerError).font(.lexiconLong(15)) }
            if !vm.catalogAcquisitionStatus.isEmpty { Text(vm.catalogAcquisitionStatus).font(.lexiconLong(15)) }
            if vm.importedCatalogPresent { Button("Remove local catalogue",role:.destructive) { confirmRestore = true }.buttonStyle(.bordered).disabled(vm.catalogLoading) }
        }.foregroundStyle(p.foreground)
        .fileImporter(isPresented:$choosing,allowedContentTypes:[.folder]) { result in
            switch result { case .success(let url):selected = url;pickerError = "";case .failure:pickerError = "Folder could not be opened." }
        }
        .inlineConfirmation("Return to bundled dictionary?",isPresented:$confirmRestore,titleVisibility:.visible) {
            Button("Remove catalogue",role:.destructive) { confirmRestore = false;  vm.restoreBundledCatalog() }
            Button("Keep",role:.cancel) { confirmRestore = false;  }
        } message: { Text("The imported database will be removed. Your personal records remain.") }
    }
}


// App-owned confirmations remain in the same scrolling reading surface.
private struct ConfirmationScrollKey: EnvironmentKey {
    static let defaultValue: (UUID) -> Void = { _ in }
}
extension EnvironmentValues {
    fileprivate var revealConfirmation: (UUID) -> Void {
        get { self[ConfirmationScrollKey.self] }
        set { self[ConfirmationScrollKey.self] = newValue }
    }
}
private struct InlineConfirmationPanel<Actions: View, Message: View>: View {
    let title: String
    let actions: Actions
    let message: Message
    @Environment(\.colorScheme) private var scheme
    @Environment(\.revealConfirmation) private var reveal
    @State private var anchor = UUID()
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment:.leading,spacing:12) {
            Text(title).font(.lexiconDisplay(23)).accessibilityAddTraits(.isHeader)
            message.font(.lexiconLong(16))
            VStack(alignment:.leading,spacing:8) { actions }
                .buttonStyle(.bordered)
        }
        .padding(16).frame(maxWidth:.infinity,alignment:.leading)
        .foregroundStyle(p.foreground).background(p.card,in:RoundedRectangle(cornerRadius:12))
        .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
        .id(anchor)
        .onAppear { reveal(anchor) }
    }
}
extension View {
    /// Button actions explicitly clear the binding after the requested action or cancellation.
    func inlineConfirmation<Actions: View, Message: View>(
        _ title: String,isPresented: Binding<Bool>,titleVisibility: Visibility = .visible,
        @ViewBuilder actions: () -> Actions,@ViewBuilder message: () -> Message
    ) -> some View {
        VStack(alignment:.leading,spacing:10) {
            self
            if isPresented.wrappedValue {
                InlineConfirmationPanel(title:title,actions:actions(),message:message())
            }
        }
    }
}
