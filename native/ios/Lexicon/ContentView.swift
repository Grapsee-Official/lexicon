//
//  ContentView.swift
//  Lexicon
//

import SwiftUI
import Speech
import UniformTypeIdentifiers
import AVFoundation
import UIKit

struct ContentView: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    @State private var toastMessage: String? = nil
    @State private var homeMasthead: CGRect = .zero
    @State private var homeHeaderHeight: CGFloat = 0
    @State private var homeHeroHeight: CGFloat = 0

    private var isHome: Bool { vm.route == .home && !vm.libraryOpen && vm.childPage == nil }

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
                if !isHome {
                    if scheme != .dark {
                        Image("paper-texture").resizable().opacity(0.20).ignoresSafeArea()
                            .allowsHitTesting(false).accessibilityHidden(true)
                    }
                    CountrysideMaterialOverlay(isDark: scheme == .dark).ignoresSafeArea()
                        .allowsHitTesting(false).accessibilityHidden(true)
                }
            }

            VStack(spacing: 0) {
                if !vm.libraryOpen && vm.childPage == nil && (vm.route == .home || vm.route == .more) {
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

                BottomNav(docked: true)
                    .frame(maxWidth: 640)
                    .background(isHome && scheme == .dark ? Color(hex: "08111A") : (isHome || scheme == .dark ? lexiconPalette(scheme).background : Color(hex: "F3EBDD")))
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
        case .more:
            VStack(spacing: 0) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Settings")
                        .font(.lexiconDisplay(20, weight: .semibold))
                        .foregroundStyle(lexiconPalette(scheme).foreground)
                    Text("Make Lexora yours")
                        .font(.lexiconBody(11))
                        .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .padding(.bottom, 4)

                MoreScreen()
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
    @State private var didRestoreAnchor = false
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var confirmation: String? = nil
    @State private var removeWordId = ""
    @State private var languageQuery = ""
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
        case .collection: return page.key
        case .idiom: return idiom?.phrase ?? "Idiom"
        case .idiomPassage: return page.index == 0 ? "Meaning" : "Usage example"
        case .wordSection: return page.key
        case .wordPassage: return "\(page.key) · \(page.index + 1)"
        case .note: return note?.title ?? "Note"
        case .noteEditor: return "Edit note"
        case .newNote: return "New note"
        case .newStudyList: return "New study list"
        case .newTemplate: return "New template"
        case .wordActions: return "Keep this word"
        case .addToStudy: return "Choose a study list"
        case .editStudyList: return "Edit study list"
        case .editTemplate: return "Edit template"
        case .studyList: return list?.title ?? "Study list"
        case .practice: return "Practice"
        case .template: return template?.title ?? "Template"
        case .templateDraft: return "Write from template"
        case .history: return "Search history"
        case .readingLibrary:
            switch page.index {
            case 1: return "Import Book & Document"
            case 2: return "Book Detail"
            case 3: return "Immersive Reader"
            case 4: return "Passage Explanation"
            case 5: return "Parallel Reading"
            case 6: return "Highlights & Reading Notes"
            case 7: return "Reading Preferences"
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
            default: return "Writing Studio"
            }
        case .draftEditor: return "Draft Editor"
        case .conversation: return page.index == 1 ? "Live Voice Interpreter" : "Conversation Translator"
        case .translationStudio:
            switch page.index {
            case 1: return "Camera Translator"
            case 2: return "Scan Review"
            case 3: return "Document Translation"
            case 4: return "Translation History"
            case 5: return "Selected Text Companion"
            case 6: return "Share to Lexora"
            default: return "Translation Studio"
            }
        case .translation:
            if page.index == 1 { return "Translation Nuance" }
            if page.index == 2 { return "Text Handoff" }
            return translation?.language ?? "Translation"
        case .languages: return "Language Explorer"
        case .language: return catalogLanguage?.name ?? entries.first { $0.1.code == page.key }?.1.language ?? "Language"
        case .sources: return "Word sources"
        }
    }
    private var subtitle: String {
        switch page.kind {
        case .wordSection, .wordPassage, .translation, .wordActions, .addToStudy, .sources: return word.word
        case .note: return note?.category.rawValue ?? ""
        case .studyList, .practice, .editStudyList: return list.map { "\($0.completedWords) of \($0.totalWords) learned" } ?? ""
        case .template: return template?.category.rawValue ?? ""
        case .history: return "Return to words you have discovered."
        case .readingLibrary: return page.index == 0 ? "Your books and documents" : ""
        case .writingStudio, .draftEditor: return "A quiet place to write"
        case .conversation: return "Take turns looking up words"
        case .translationStudio:
            if page.index == 3 { return "Import a plain-text document for offline reading" }
            if page.index == 4 { return "Your recent offline word translations" }
            if page.index == 5 { return "Look up or keep a selection" }
            if page.index == 6 { return "Read, translate, or save pasted text" }
            return page.index == 0 ? "Offline word translation" : "Read printed words on this device"
        case .languages, .language: return vm.catalogInfo != nil ? "Offline dictionary" : "Available offline word translations"
        case .collection: return "Your saved words"
        case .idiom, .idiomPassage: return idiom?.phrase ?? ""
        default: return "Your private notebook"
        }
    }
    private var illustration: String {
        switch page.kind {
        case .note, .noteEditor, .newNote: return "ill-hero-notes"
        case .template, .templateDraft, .editTemplate: return template?.illustration ?? "ill-tpl-write"
        case .newTemplate, .newStudyList, .wordActions, .addToStudy: return "ill-hero-books"
        case .studyList, .practice, .editStudyList: return list?.thumbnail ?? "ill-books-daisies"
        case .collection: return page.key == "Favorites" ? "ill-col-favorites" : "ill-col-bookmarks"
        case .wordSection, .wordPassage: return page.key == "Etymology" ? "ill-books-daisies" : "ill-hero-bridge"
        case .idiom, .idiomPassage: return "ill-hero-bridge"
        case .readingLibrary: return "ill-hero-books"
        case .writingStudio, .draftEditor: return "ill-hero-notes"
        case .conversation: return "ill-hero-books"
        case .translationStudio: return "ill-hero-notes"
        case .translation, .languages, .language, .sources: return "ill-hero-books"
        default: return "ill-hero-cottage"
        }
    }
    var body: some View {
        ScrollViewReader { proxy in
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                if page.kind == .readingLibrary && page.index == 3 {
                    Button("Back to book") { vm.navigateBack() }.padding(.horizontal, 18)
                } else {
                CountrysideHeroHeader(title: heading, subtitle: subtitle, illustrationBase: illustration,
                    onHistoryClick: { vm.openChild(ChildPage(kind: .history)) },
                    onBack: { vm.navigateBack() },
                    showHistory: ![.history, .noteEditor, .templateDraft, .newNote, .newStudyList, .newTemplate, .editStudyList, .editTemplate].contains(page.kind), forceStacked: true, preserveComposition: true)
                    .readingAnchor("header")
                }
                VStack(alignment: .leading, spacing: 10) { contents }.padding(.horizontal, 18)
            }.padding(.bottom, 24)
        }
        .coordinateSpace(name: "child-reading-scroll")
        .onAppear {
            guard !didRestoreAnchor else { return }
            let saved = vm.readingAnchor(for: pageId)
            DispatchQueue.main.async {
                if let saved { proxy.scrollTo(saved, anchor: .top) }
                didRestoreAnchor = true
            }
        }
        .onPreferenceChange(ChildReadingAnchorKey.self) { positions in
            guard didRestoreAnchor else { return }
            if let top = positions.filter({ $0.value.maxY > 0 })
                .min(by: { $0.value.minY < $1.value.minY })?.key {
                vm.rememberReadingAnchor(top, for: pageId)
            }
        }
        }
        .alert(confirmationTitle,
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
        case .collection: collectionContent
        case .idiom: idiomContent
        case .idiomPassage: idiomPassageContent
        case .wordSection: sectionContent
        case .wordPassage: passageContent
        case .note: noteContent
        case .noteEditor, .templateDraft: editorContent
        case .newNote: newNoteContent
        case .newStudyList: ChildCreateStudyList(initialWords: page.index == 1 ? "" : page.key, initialWordId: page.index == 1 ? page.key : nil)
        case .wordActions: wordActionsContent
        case .addToStudy: addToStudyContent
        case .newTemplate: ChildCreateTemplate()
        case .editStudyList: editStudyContent
        case .editTemplate: editTemplateContent
        case .studyList: studyContent
        case .practice: practiceContent
        case .template: templateContent
        case .history: historyContent
        case .readingLibrary:
            if page.index == 4 { PassageForm(initial: page.key) }
            else if page.index == 5 { ParallelReadingForm() }
            else if page.index == 7 { ReaderPreferencesForm() }
            else { ReadingLibraryForm(route: page) }
        case .writingStudio:
            if page.index == 0 { writingContents }
            else if (4...6).contains(page.index) { GuidedWritingForm(mode: page.index) }
            else { WritingRevisionForm(page: page) }
        case .draftEditor: WritingDraftForm(initial: page.key)
        case .conversation: ConversationTranslatorForm(voice: page.index == 1)
        case .translationStudio:
            if page.index == 0 { TranslationStudioForm(initialText: page.key) }
            else if page.index == 3 { DocumentTranslationForm() }
            else if page.index == 4 { TranslationHistoryForm() }
            else if (5...6).contains(page.index) { SelectedTextCompanionForm(initialText: page.key, shared: page.index == 6) }
            else { ScanTranslationForm(page: page) }
        case .translation: translationContent
        case .languages: languagesContent
        case .language: languageContent
        case .sources: sourcesContent
        }
    }

    @ViewBuilder private var collectionContent: some View {
        let ids = page.key == "Favorites" ? vm.favoriteWordIds : vm.savedWordIds
        if ids.isEmpty { paragraph("Your collection is empty. Save words from their profiles.") }
        ForEach(ids, id: \.self) { id in
            if let entry = vm.resolveWord(id) {
                link(entry.word, entry.definitions.first) { vm.openWord(entry) }
            }
        }
    }
    @ViewBuilder private var idiomContent: some View {
        if let idiom {
            paragraph(idiom.kind)
            link("Meaning", idiom.meaning) { vm.openChild(ChildPage(kind: .idiomPassage, key: idiom.id, index: 0)) }
            link("Usage example", idiom.example) { vm.openChild(ChildPage(kind: .idiomPassage, key: idiom.id, index: 1)) }
        } else { paragraph("This phrase is unavailable.") }
    }
    @ViewBuilder private var idiomPassageContent: some View {
        if let idiom {
            let passage = page.index == 0 ? idiom.meaning : idiom.example
            paragraph(passage)
            link("Copy passage", trailing: false) { UIPasteboard.general.string = passage }
            link("Save to notes") {
                vm.addNote(category: .wordNote, title: idiom.phrase, body: passage)
                if let created = vm.notes.first { vm.openChild(ChildPage(kind: .note, key: created.id)) }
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
                vm.addNote(category: .wordNote, title: "\(word.word) — \(page.key)", body: passage)
                if let created = vm.notes.first { vm.openChild(ChildPage(kind: .note, key: created.id)) }
            }
        } else { paragraph("This passage is no longer available.") }
    }
    @ViewBuilder private var noteContent: some View {
        if let note {
            paragraph(note.body.isEmpty ? "This note is empty." : note.body)
            link("Edit note", note.dateLabel) { vm.openChild(ChildPage(kind: .noteEditor, key: note.id)) }
            link(note.bookmarked ? "Remove bookmark" : "Bookmark note", trailing: false) { vm.toggleNoteBookmark(note.id) }
            link("Copy note", trailing: false) { UIPasteboard.general.string = note.body }
            link("Delete note", trailing: false) { confirmation = "delete" }
        } else { paragraph("This note has been removed.") }
    }
    @ViewBuilder private var wordActionsContent: some View {
        paragraph(word.definitions.first ?? "")
        link(vm.isSaved(word.id) ? "Remove bookmark" : "Bookmark word", trailing: false) { vm.toggleSave(word.id) }
        link(vm.isFavorite(word.id) ? "Remove favorite" : "Favorite word", trailing: false) { vm.toggleFavorite(word.id) }
        link("Write a word note") { vm.openChild(ChildPage(kind: .newNote, key: NoteCategory.wordNote.rawValue, index: 1), word: word) }
        if !sources.isEmpty { link("Word sources", "Attribution and revision history") { vm.openChild(ChildPage(kind: .sources), word: word) } }
        if vm.resolveWord(word.id) != nil {
            link("Add to study list") { vm.openChild(ChildPage(kind: .addToStudy), word: word) }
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
            vm.addNote(category: category, title: title, body: body)
            let created = vm.notes.first
            vm.navigateBack()
            if let created { vm.openChild(ChildPage(kind: .note, key: created.id)) }
        }
    }
    @ViewBuilder private var editorContent: some View {
        if page.kind == .noteEditor, let note {
            ChildNoteEditor(initialTitle: note.title, initialBody: note.body) { title, body in
                vm.updateNote(note.id, title: title, body: body)
                vm.navigateBack()
            }
        } else if page.kind == .templateDraft, let template {
            ChildNoteEditor(initialTitle: template.title, initialBody: template.sampleWords.isEmpty ? template.subtitle : template.sampleWords.joined(separator: ", ")) { title, body in
                vm.addNote(category: template.category.noteCategory, title: title, body: body)
                let created = vm.notes.first
                vm.navigateBack()
                if let created { vm.openChild(ChildPage(kind: .note, key: created.id)) }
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
            ForEach(Array(list.wordIds.enumerated()), id: \.offset) { index, id in
                if let entry = vm.resolveWord(id) {
                    link(entry.word, index < list.completedWords ? "Learned" : "To learn") { vm.openWord(entry) }
                }
            }
            link("Edit study list") { vm.openChild(ChildPage(kind: .editStudyList, key: list.id)) }
            if list.completedWords > 0 { link("Reset progress", "Start this list again", trailing: false) { confirmation = "reset" } }
        } else { paragraph("This study list no longer exists.") }
    }
    @ViewBuilder private var practiceContent: some View {
        if let list {
            if list.completedWords >= list.wordIds.count {
                paragraph("All words learned. Return to your list to revisit them.")
            } else if let entry = vm.resolveWord(list.wordIds[list.completedWords]) {
                ChildPracticeCard(list: list, entry: entry).id(list.completedWords)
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
            Text("Original · " + word.language).font(.lexiconBody(13))
            paragraph(word.word).textSelection(.enabled)
            Text("Result · " + translation.language).font(.lexiconBody(13))
            paragraph(translation.translated).textSelection(.enabled)
            link("Copy result", trailing: false) { UIPasteboard.general.string = translation.translated }
            ShareLink(item: translation.translated) { Label("Share result", systemImage: "square.and.arrow.up") }
                .buttonStyle(.bordered)
            link("Return to translation", trailing: false) { vm.navigateBack() }
        } else if let translation, page.index == 1 {
            if let sense = translation.sense, !sense.isEmpty {
                Text("Recorded sense").font(.lexiconDisplay(18))
                paragraph(sense)
            }
            if !word.definitions.isEmpty {
                Text("Source meanings").font(.lexiconDisplay(18))
                ForEach(Array(word.definitions.enumerated()), id: \.offset) { _, meaning in paragraph(meaning) }
            }
            let alternatives = vm.translationsFor(word).filter { $0.code == translation.code && $0.id != translation.id }
            Text("Alternatives in " + translation.language).font(.lexiconDisplay(18))
            if alternatives.isEmpty { paragraph("The offline entry has no other recorded translations for this language.") }
            ForEach(alternatives, id: \.id) { alternative in
                link(alternative.translated, alternative.sense) {
                    vm.openChild(ChildPage(kind: .translation, key: alternative.id), word: word)
                }
            }
        } else if let translation {
            Text("Original · " + word.language).font(.lexiconBody(13))
            paragraph(word.word).textSelection(.enabled)
            Text("Translation · " + translation.language).font(.lexiconBody(13))
            paragraph(translation.translated).textSelection(.enabled)
                .onAppear { TranslationHistoryItem.record(word: word, translation: translation) }
            if !translation.transliteration.isEmpty { paragraph(translation.transliteration) }
            if let sense = translation.sense, !sense.isEmpty { paragraph(sense) }
            link("Copy translation", trailing: false) { UIPasteboard.general.string = translation.translated }
            link("Copy, share, or return") {
                vm.openChild(ChildPage(kind: .translation, key: translation.id, index: 2), word: word)
            }
            link("Explore meaning and alternatives") {
                vm.openChild(ChildPage(kind: .translation, key: translation.id, index: 1), word: word)
            }
            link("Pronounce translation", trailing: false) {
                vm.pronounce(translation.translated, language: translation.language)
            }
            ShareLink(item: word.word + "\n" + translation.translated) {
                Label("Share translation", systemImage: "square.and.arrow.up")
            }
            .buttonStyle(.bordered)
            link("Look up translation", translation.translated) { vm.lookupSelectedText(translation.translated) }
            link("Save bilingual note") {
                vm.addNote(category: .wordNote, title: "\(word.word) — \(translation.language)", body: [translation.translated, translation.transliteration, translation.sense ?? ""].filter { !$0.isEmpty }.joined(separator: "\n"))
                if let created = vm.notes.first { vm.openChild(ChildPage(kind: .note, key: created.id)) }
            }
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
    @ViewBuilder private var languagesContent: some View {
        let query = languageQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        TextField("Search languages", text: $languageQuery).textFieldStyle(.roundedBorder)
        if let info = vm.catalogInfo {
            paragraph(info.developmentOnly ? "Development catalog — partial coverage." : "Verified offline dictionary · \(info.wordCount) entries.")
            ForEach(info.languages.filter { query.isEmpty || $0.name.localizedCaseInsensitiveContains(query) || $0.code.localizedCaseInsensitiveContains(query) }) { language in
                link(language.name, "\(language.wordCount) entries") { vm.openChild(ChildPage(kind: .language, key: language.code)) }
            }
        } else {
            let groups = Dictionary(grouping: entries, by: { $0.1.code })
            let codes = groups.keys.sorted { (groups[$0]?.first?.1.language ?? $0) < (groups[$1]?.first?.1.language ?? $1) }
            paragraph(vm.catalogLoading ? "Checking the bundled dictionary." : "Starter translations only. A full catalog is not installed.")
            ForEach(codes.filter { query.isEmpty || $0.localizedCaseInsensitiveContains(query) || (groups[$0]?.first?.1.language.localizedCaseInsensitiveContains(query) ?? false) }, id: \.self) { code in
                if let group = groups[code], let sample = group.first?.1 {
                    link(sample.language, "\(group.count) available word translations") { vm.openChild(ChildPage(kind: .language, key: code)) }
                }
            }
        }
    }
    @ViewBuilder private var languageContent: some View {
        let locale = Locale(identifier: page.key)
        if let nativeName = locale.localizedString(forLanguageCode: page.key) {
            paragraph(nativeName + " · " + page.key)
        }
        if let language = catalogLanguage {
            let words = vm.catalogWords(page.key, offset: page.index, limit: 100)
            if words.isEmpty { paragraph("No entries are available on this page.") }
            else { paragraph("Entries \(page.index + 1)–\(page.index + words.count) of \(language.wordCount)") }
            ForEach(words) { entry in
                link(entry.word, entry.definitions.first) { vm.openWord(entry) }
            }
            if !words.isEmpty && page.index + words.count < language.wordCount {
                link("Next page") { vm.openChild(ChildPage(kind: .language, key: page.key, index: page.index + words.count)) }
            }
        } else {
            let matching = entries.filter { $0.1.code == page.key }.sorted { $0.0.word.localizedCaseInsensitiveCompare($1.0.word) == .orderedAscending }
            if matching.isEmpty { paragraph("No translations are available for this language.") }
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
                if vm.createStudyList(title: title, words: words, initialWordId: initialWordId) {
                    let created = vm.studyLists.last
                    vm.navigateBack()
                    if let created { vm.openChild(ChildPage(kind: .studyList, key: created.id)) }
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
                vm.createCustomTemplate(title: title, subtitle: description, category: category)
                let created = vm.templates.first
                vm.navigateBack()
                if let created { vm.openChild(ChildPage(kind: .template, key: created.id)) }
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

private struct TranslationStudioForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var draft: String

    init(initialText: String) { _draft = State(initialValue: initialText) }
    @State private var submitted = ""

    private var matches: [(WordEntry, WordTranslation)] {
        guard !submitted.isEmpty else { return [] }
        return vm.translationEntries(submitted)
            .flatMap { entry in vm.translationsFor(entry).map { (entry, $0) } }
    }

    var body: some View {
        let results = matches
        VStack(alignment: .leading, spacing: 12) {
            Button("Scan a printed word") { vm.openChild(ChildPage(kind: .translationStudio, index: 1)) }
            Button("Import a text document") { vm.openChild(ChildPage(kind: .translationStudio, index: 3)) }
            Button("Translation history") { vm.openChild(ChildPage(kind: .translationStudio, index: 4)) }
            Button("Selected Text Companion") { vm.openChild(ChildPage(kind: .translationStudio, index: 5)) }
            Button("Bring text from another app") { vm.openChild(ChildPage(kind: .translationStudio, index: 6)) }
            TextField("Source word", text: $draft)
                .textFieldStyle(.roundedBorder)
                .submitLabel(.search)
                .onSubmit(findTranslations)
                .onChange(of: draft) { _ in submitted = "" }
            ViewThatFits {
                HStack(spacing: 16) { actions }
                VStack(alignment: .leading, spacing: 12) { actions }
            }
            if !submitted.isEmpty {
                Text(results.isEmpty ? "No offline translation is available for this word." : "Choose a destination language")
                    .font(.lexiconLong(15))
            }
            ForEach(Array(results.enumerated()), id: \.offset) { _, pair in
                Button {
                    vm.openChild(ChildPage(kind: .translation, key: pair.1.id), word: pair.0)
                } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(pair.1.language).font(.lexiconDisplay(18))
                        Text(pair.0.language + " · " + pair.0.partOfSpeech.displayValue)
                            .font(.lexiconBody(12))
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .buttonStyle(.bordered)
            }
        }
    }

    @ViewBuilder private var actions: some View {
        Button("Paste") {
            if let text = UIPasteboard.general.string { draft = text }
        }
        Button("Clear") { draft = ""; submitted = "" }
            .disabled(draft.isEmpty)
        Button("Find translations", action: findTranslations)
            .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
    }

    private func findTranslations() {
        submitted = draft.trimmingCharacters(in: .whitespacesAndNewlines)
    }
}

private struct ConversationTranslatorForm: View {
    let voice: Bool
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var code = ""
    @State private var reverse = false
    @State private var draft = ""
    @State private var turns: [Turn] = []
    @State private var missing = false

    private struct Turn: Identifiable {
        let id = UUID()
        let source: String
        let original: String
        let target: String
        let translation: String
    }

    private static let languages: [WordTranslation] = {
        let candidates = LexiconData.dictionary.flatMap { LexiconData.translationsFor($0) }
        var seen = Set<String>()
        return candidates.filter { seen.insert($0.code).inserted }.sorted { $0.language < $1.language }
    }()

    var body: some View {
        if let partner = Self.languages.first(where: { $0.code == code }) ?? Self.languages.first {
            let source = reverse ? partner.language : "English"
            let target = reverse ? "English" : partner.language
            VStack(alignment: .leading, spacing: 12) {
                Menu("Partner language: " + partner.language) {
                    ForEach(Self.languages, id: \.code) { item in
                        Button(item.language) { code = item.code; missing = false }
                    }
                }
                Button(source + " → " + target + " · Swap") { reverse.toggle(); missing = false }
                TextField("Word in " + source, text: $draft)
                    .textFieldStyle(.roundedBorder)
                    .onChange(of: draft) { _ in missing = false }
                Button("Translate turn") { translate(partner, source: source, target: target) }
                    .buttonStyle(.borderedProminent)
                    .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if voice {
                    InterpreterMicrophoneView(language: reverse ? partner.code : "en") { draft = $0 }
                } else {
                    Button("Open Live Voice Interpreter") {
                        vm.openChild(ChildPage(kind: .conversation, index: 1))
                    }
                }
                if missing { Text("No offline match for this word and language pair.").font(.lexiconLong(15)) }
                if !turns.isEmpty { Text("Conversation").font(.lexiconDisplay(20)) }
                ForEach(Array(turns.reversed())) { turn in
                    VStack(alignment: .leading, spacing: 6) {
                        Text(turn.source + " · " + turn.original).font(.lexiconBody(13))
                        Text(turn.translation).font(.lexiconLong(17)).textSelection(.enabled)
                        Button("Speak in " + turn.target) { vm.pronounce(turn.translation, language: turn.target) }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(lexiconPalette(scheme).card, in: RoundedRectangle(cornerRadius: 14))
                }
            }
        } else {
            Text("No conversation languages are installed.")
        }
    }

    private func translate(_ partner: WordTranslation, source: String, target: String) {
        let input = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !input.isEmpty else { return }
        let candidates = reverse ? LexiconData.dictionary : vm.translationEntries(input)
        let answers = candidates.filter {
            $0.language.components(separatedBy: " (").first?.caseInsensitiveCompare("English") == .orderedSame
        }.flatMap { entry in
            vm.translationsFor(entry).filter {
                $0.code == partner.code && (!reverse || $0.translated.caseInsensitiveCompare(input) == .orderedSame)
            }.map { reverse ? entry.word : $0.translated }
        }
        var seen = Set<String>()
        let distinct = answers.filter { seen.insert($0).inserted }
        guard !distinct.isEmpty else { missing = true; return }
        turns.append(Turn(source: source, original: input, target: target, translation: distinct.joined(separator: " / ")))
        draft = ""
        missing = false
        reverse.toggle()
    }
}

private struct InterpreterMicrophoneView: View {
    let language: String
    let onTranscript: (String) -> Void
    @StateObject private var microphone = InterpreterMicrophone()

    var body: some View {
        Button(microphone.active ? "Stop listening" : "Start microphone") {
            if microphone.active { microphone.finish() }
            else { microphone.start(language: language, onTranscript: onTranscript) }
        }
        .buttonStyle(.bordered)
        if !microphone.status.isEmpty { Text(microphone.status).font(.lexiconBody(13)) }
        Color.clear.frame(height: 0)
            .onDisappear { microphone.stop() }
            .onChange(of: language) { _ in microphone.stop() }
    }
}

@MainActor
private final class InterpreterMicrophone: ObservableObject {
    @Published private(set) var active = false
    @Published private(set) var status = ""
    private let engine = AVAudioEngine()
    private var task: SFSpeechRecognitionTask?
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var hasTap = false
    private var audioActive = false
    private var attempt = UUID()

    func start(language: String, onTranscript: @escaping (String) -> Void) {
        stop()
        guard let recognizer = SFSpeechRecognizer(locale: Locale(identifier: language)),
              recognizer.supportsOnDeviceRecognition, recognizer.isAvailable else {
            status = "On-device speech recognition is unavailable for this language."
            return
        }
        let token = attempt
        SFSpeechRecognizer.requestAuthorization { permission in
            Task { @MainActor in
                guard token == self.attempt else { return }
                guard permission == .authorized else {
                    self.status = "Allow speech recognition to transcribe speech."
                    return
                }
                AVAudioSession.sharedInstance().requestRecordPermission { granted in
                    Task { @MainActor in
                        guard token == self.attempt else { return }
                        guard granted else {
                            self.status = "Allow microphone access to transcribe speech."
                            return
                        }
                        self.listen(recognizer, token: token, onTranscript: onTranscript)
                    }
                }
            }
        }
    }

    private func listen(_ recognizer: SFSpeechRecognizer, token: UUID, onTranscript: @escaping (String) -> Void) {
        let audio = AVAudioSession.sharedInstance()
        do {
            try audio.setCategory(.record, mode: .measurement)
            try audio.setActive(true)
            audioActive = true
            let node = engine.inputNode
            let format = node.outputFormat(forBus: 0)
            guard format.sampleRate > 0, format.channelCount > 0 else {
                stop()
                status = "No microphone input is available."
                return
            }
            let request = SFSpeechAudioBufferRecognitionRequest()
            request.requiresOnDeviceRecognition = true
            request.shouldReportPartialResults = true
            self.request = request
            node.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in request.append(buffer) }
            hasTap = true
            try engine.start()
            active = true
            status = "Listening offline…"
            task = recognizer.recognitionTask(with: request) { result, error in
                Task { @MainActor in
                    guard token == self.attempt else { return }
                    if let result { onTranscript(result.bestTranscription.formattedString) }
                    if result?.isFinal == true || error != nil {
                        self.stop()
                        if result == nil { self.status = "Speech could not be recognized offline." }
                    }
                }
            }
        } catch {
            stop()
            status = "Could not start microphone recording."
        }
    }

    func finish() {
        engine.stop()
        request?.endAudio()
        status = "Finishing transcription…"
    }

    func stop() {
        attempt = UUID()
        engine.stop()
        if hasTap { engine.inputNode.removeTap(onBus: 0); hasTap = false }
        request?.endAudio()
        task?.cancel()
        task = nil
        if audioActive {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
        audioActive = false
        request = nil
        active = false
        status = ""
    }
}

private struct ScanTranslationForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let page: ChildPage
    @State private var corrected: String

    init(page: ChildPage) {
        self.page = page
        _corrected = State(initialValue: page.key)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if page.index == 1 {
                Text("Photograph a printed word or choose a photo. Recognition works on this device.")
                    .font(.lexiconLong(15))
                LexiconSearchInputButtons(iconSize: 23, tint: lexiconPalette(scheme).foreground,
                                          includeVoice: false, targetSize: 44) { word in
                    vm.openChild(ChildPage(kind: .translationStudio, key: word, index: 2))
                }
            } else {
                TextField("Recognized word", text: $corrected)
                    .textFieldStyle(.roundedBorder)
                Button("Use in Translation Studio") {
                    vm.openChild(ChildPage(kind: .translationStudio,
                                          key: corrected.trimmingCharacters(in: .whitespacesAndNewlines)))
                }
                .buttonStyle(.borderedProminent)
                .disabled(corrected.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
        }
    }
}

private struct DocumentTranslationForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var choosing = false
    @State private var name = ""
    @State private var pages: [String] = []
    @State private var page = 0
    @State private var reading = false
    @State private var failure = ""
    @State private var selected = ""
    @State private var lookedUp = ""

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if reading, pages.indices.contains(page) {
                Text("Bilingual Document Reader").font(.lexiconDisplay(23))
                Text("\(name) · \(page + 1) of \(pages.count)").font(.lexiconBody(13))
                Text(pages[page]).font(.lexiconLong(17)).textSelection(.enabled)
                ViewThatFits {
                    HStack { readingControls }
                    VStack(alignment: .leading) { readingControls }
                }
                TextField("Look up a word", text: $selected)
                    .textFieldStyle(.roundedBorder)
                    .onChange(of: selected) { _ in lookedUp = "" }
                Button("Paste selected word") { selected = UIPasteboard.general.string ?? selected }
                Button("Find word translations") { lookedUp = selected.trimmingCharacters(in: .whitespacesAndNewlines) }
                    .buttonStyle(.bordered)
                    .disabled(selected.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if !lookedUp.isEmpty {
                    let results = vm.translationEntries(lookedUp).flatMap { vm.translationsFor($0) }
                    if results.isEmpty { Text("No offline word translations found.") }
                    ForEach(Array(results.enumerated()), id: \.offset) { _, match in
                        Text(match.language + ": " + match.translated).textSelection(.enabled)
                    }
                }
            } else {
                Text("UTF-8 plain text · up to 256 KB. The reader shows the source and offline word translations.")
                    .font(.lexiconLong(15))
                Button("Choose text file") { choosing = true }.buttonStyle(.borderedProminent)
                if !failure.isEmpty { Text(failure).font(.lexiconBody(13)) }
                if !pages.isEmpty {
                    Text("\(name) · \(pages.count) reading sections")
                    Button("Open Bilingual Document Reader") { reading = true }
                }
            }
        }
        .fileImporter(isPresented: $choosing, allowedContentTypes: [.plainText], onCompletion: loadDocument)
    }

    @ViewBuilder private var readingControls: some View {
        Button("Previous") { page -= 1 }.disabled(page == 0)
        Button("Next") { page += 1 }.disabled(page + 1 >= pages.count)
        Button("Document info") { reading = false }
    }

    private func loadDocument(_ result: Result<URL, Error>) {
        failure = ""
        do {
            let url = try result.get()
            let accessed = url.startAccessingSecurityScopedResource()
            defer { if accessed { url.stopAccessingSecurityScopedResource() } }
            let handle = try FileHandle(forReadingFrom: url)
            defer { try? handle.close() }
            let data = try handle.read(upToCount: 262_145) ?? Data()
            guard data.count <= 262_144,
                  let text = String(data: data, encoding: .utf8),
                  !text.contains("\u{0}") else { throw CocoaError(.fileReadCorruptFile) }
            let sections = text.components(separatedBy: .newlines).flatMap { line -> [String] in
                var remainder = line[...]
                var sections: [String] = []
                while !remainder.isEmpty {
                    sections.append(String(remainder.prefix(1800)))
                    remainder = remainder.dropFirst(1800)
                }
                return sections
            }.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            guard !sections.isEmpty else { throw CocoaError(.fileReadCorruptFile) }
            name = url.lastPathComponent
            pages = sections
            page = 0
            reading = false
        } catch {
            failure = "Choose a readable UTF-8 text file up to 256 KB."
        }
    }
}

private struct TranslationHistoryItem: Codable, Identifiable {
    let wordId: String
    let original: String
    let translationId: String
    let language: String
    let translated: String
    let date: Date
    var id: String { wordId + " · " + translationId }

    private static let storageKey = "lexora.translation-history"

    static func load() -> [Self] {
        guard let data = UserDefaults.standard.data(forKey: storageKey),
              let items = try? JSONDecoder().decode([Self].self, from: data) else { return [] }
        return Array(items.prefix(100))
    }

    static func save(_ items: [Self]) {
        if let data = try? JSONEncoder().encode(items) {
            UserDefaults.standard.set(data, forKey: storageKey)
        }
    }

    static func record(word: WordEntry, translation: WordTranslation) {
        let item = Self(wordId: word.id, original: word.word, translationId: translation.id,
                        language: translation.language, translated: translation.translated, date: Date())
        save(Array(([item] + load().filter { $0.id != item.id }).prefix(100)))
    }
}

private struct TranslationHistoryForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var history = TranslationHistoryItem.load()
    @State private var query = ""

    var body: some View {
        let filter = query.trimmingCharacters(in: .whitespacesAndNewlines)
        let items = history.filter { entry in
            filter.isEmpty || [entry.original, entry.translated, entry.language].contains { $0.localizedCaseInsensitiveContains(filter) }
        }
        let days = Dictionary(grouping: items) { Calendar.current.startOfDay(for: $0.date) }
        VStack(alignment: .leading, spacing: 12) {
            TextField("Search translations", text: $query).textFieldStyle(.roundedBorder)
            if items.isEmpty { Text(history.isEmpty ? "No translations yet." : "No matching translations.") }
            ForEach(days.keys.sorted(by: >), id: \.self) { day in
                Text(day, style: .date).font(.lexiconDisplay(18))
                ForEach(days[day] ?? []) { entry in
                    Text(entry.original + " → " + entry.translated + " · " + entry.language).textSelection(.enabled)
                    ViewThatFits {
                        HStack { actions(entry) }
                        VStack(alignment: .leading) { actions(entry) }
                    }
                }
            }
        }
        .onAppear { history = TranslationHistoryItem.load() }
    }

    @ViewBuilder private func actions(_ entry: TranslationHistoryItem) -> some View {
        Button("Open") {
            if let word = vm.resolveWord(entry.wordId) {
                vm.openChild(ChildPage(kind: .translation, key: entry.translationId), word: word)
            }
        }
        Button("Remove from history") {
            history.removeAll { $0.id == entry.id }
            TranslationHistoryItem.save(history)
        }
    }
}

private struct SelectedTextCompanionForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var selection: String
    @State private var lookup = false

    let shared: Bool

    init(initialText: String, shared: Bool = false) {
        self.shared = shared
        _selection = State(initialValue: initialText)
    }

    var body: some View {
        let term = selection.trimmingCharacters(in: .whitespacesAndNewlines)
        VStack(alignment: .leading, spacing: 12) {
            TextField(shared ? "Shared text or link" : "Selected text", text: $selection, axis: .vertical)
                .lineLimit(2...8)
                .textFieldStyle(.roundedBorder)
                .onChange(of: selection) { value in
                    if value.count > 4096 { selection = String(value.prefix(4096)) }
                    lookup = false
                }
            Button("Paste selection") {
                if let text = UIPasteboard.general.string { selection = String(text.prefix(4096)) }
            }
            Button("Find word translations") {
                vm.openChild(ChildPage(kind: .translationStudio, key: term))
            }.buttonStyle(.borderedProminent).disabled(term.isEmpty)
            Button("Definitions and synonyms") { lookup = true }.disabled(term.isEmpty)
            if lookup {
                let matches = vm.translationEntries(term)
                if matches.isEmpty { Text("No exact offline dictionary entry for this selection.") }
                ForEach(matches, id: \.id) { entry in
                    Text(entry.word + " · " + entry.language).font(.lexiconDisplay(18))
                    ForEach(Array(entry.definitions.enumerated()), id: \.offset) { _, definition in
                        Text(definition).font(.lexiconLong(16))
                    }
                    if !entry.synonyms.isEmpty { Text("Synonyms: " + entry.synonyms.joined(separator: ", ")) }
                    Button("Pronounce") { vm.pronounce(entry.word, language: entry.language) }
                }
            }
            Button("Save selection as a note") {
                vm.addNote(category: .wordNote, title: String(term.prefix(72)), body: term)
                if let note = vm.notes.first { vm.openChild(ChildPage(kind: .note, key: note.id)) }
            }.disabled(term.isEmpty)
        }
    }
}

private struct WritingDraftForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var title = ""
    @State private var draft: String
    @State private var undo: [String] = []
    @State private var redo: [String] = []

    init(initial: String) { _draft = State(initialValue: initial) }

    private var editing: Binding<String> {
        Binding(get: { draft }, set: { value in
            guard value.count <= 16_000, value != draft else { return }
            undo = Array((undo + [draft]).suffix(24))
            redo = []
            draft = value
        })
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TextField("Title", text: $title).textFieldStyle(.roundedBorder)
            TextEditor(text: editing)
                .font(.lexiconLong(17))
                .frame(minHeight: 225)
                .accessibilityLabel("Draft")
            Text("\(draft.split(whereSeparator: \.isWhitespace).count) words").font(.lexiconBody(13))
            HStack {
                Button("Undo") {
                    if let previous = undo.popLast() { redo.append(draft); draft = previous }
                }.disabled(undo.isEmpty)
                Button("Redo") {
                    if let next = redo.popLast() { undo.append(draft); draft = next }
                }.disabled(redo.isEmpty)
            }
            Button("Save to Notes") {
                let label = String(title.trimmingCharacters(in: .whitespacesAndNewlines).prefix(160))
                vm.addNote(category: .personal, title: label.isEmpty ? "Untitled draft" : label, body: draft)
                if let note = vm.notes.first { vm.openChild(ChildPage(kind: .note, key: note.id)) }
            }
            .buttonStyle(.borderedProminent)
            .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            Button("Review tone") {
                vm.openChild(ChildPage(kind: .writingStudio, key: draft, index: 1))
            }.disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
    }
}

private struct WritingRevisionForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let page: ChildPage
    @State private var original: String
    @State private var suggestion: String?
    @State private var friendly = false

    init(page: ChildPage) {
        self.page = page
        _original = State(initialValue: page.key)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(page.index == 1 ? "Preview a few offline English tone changes." :
                 page.index == 2 ? "Check spacing and common punctuation spacing." :
                 "Preview simpler versions of common English phrases.").font(.lexiconLong(15))
            TextEditor(text: $original).font(.lexiconLong(17)).frame(minHeight: 165)
                .accessibilityLabel("Original")
                .onChange(of: original) { value in
                    if value.count > 16_000 { original = String(value.prefix(16_000)) }
                    suggestion = nil
                }
            if page.index == 1 {
                Toggle("Conversational tone", isOn: $friendly).onChange(of: friendly) { _ in suggestion = nil }
            }
            Button("Preview changes") { suggestion = reviseDraft() }
                .buttonStyle(.borderedProminent)
                .disabled(original.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            if let suggestion {
                if suggestion == original { Text("No changes suggested by the offline rules.") }
                else {
                    Text("Suggested version").font(.lexiconDisplay(18))
                    Text(suggestion).font(.lexiconLong(17)).textSelection(.enabled)
                    Button("Copy suggestion") { UIPasteboard.general.string = suggestion }
                    Button("Open as draft") { vm.openChild(ChildPage(kind: .draftEditor, key: suggestion)) }
                }
            }
        }
    }

    private func reviseDraft() -> String {
        if page.index == 2 {
            return original.replacingOccurrences(of: " {2,}", with: " ", options: .regularExpression)
                .replacingOccurrences(of: " +([,;!?])", with: "$1", options: .regularExpression)
                .replacingOccurrences(of: " +(?=\\n|$)", with: "", options: .regularExpression)
        }
        let phrases: [(String, String)] = page.index == 3
            ? [("in order to", "to"), ("at this point in time", "now"), ("due to the fact that", "because")]
            : friendly ? [("approximately", "about"), ("purchase", "buy"), ("assist", "help")]
                       : [("can't", "cannot"), ("don't", "do not")]
        return phrases.reduce(original) { text, phrase in
            let escaped = NSRegularExpression.escapedPattern(for: phrase.0)
            let pattern = "(?<![\\p{L}\\p{N}])" + escaped + "(?![\\p{L}\\p{N}])"
            guard let regex = try? NSRegularExpression(pattern: pattern, options: .caseInsensitive) else { return text }
            var result = text
            for match in regex.matches(in: text, range: NSRange(text.startIndex..<text.endIndex, in: text)).reversed() {
                guard let range = Range(match.range, in: result) else { continue }
                let value = String(result[range])
                let corrected: String
                if value == value.uppercased() { corrected = phrase.1.uppercased() }
                else if value.first?.isUppercase == true { corrected = phrase.1.prefix(1).uppercased() + String(phrase.1.dropFirst()) }
                else { corrected = phrase.1 }
                result.replaceSubrange(range, with: corrected)
            }
            return result
        }
    }
}

private struct GuidedWritingForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let mode: Int
    @State private var original = ""
    @State private var draft = ""

    private var prompt: String {
        switch mode {
        case 4: return "Acknowledge the message, answer its main question, and state a clear next step."
        case 5: return "Start with one clear thought. Read it aloud to check how it sounds."
        default: return "Where does the scene take place? What does your character want, and what stands in their way?"
        }
    }

    var body: some View {
        let empty = draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        VStack(alignment: .leading, spacing: 12) {
            if mode == 4 {
                TextField("Incoming email", text: $original, axis: .vertical).lineLimit(3...10)
                    .textFieldStyle(.roundedBorder)
                    .onChange(of: original) { if $0.count > 16_000 { original = String($0.prefix(16_000)) } }
                Button("Paste email") {
                    if let text = UIPasteboard.general.string { original = String(text.prefix(16_000)) }
                }
            }
            Text(prompt).font(.lexiconLong(15))
            TextField(mode == 4 ? "Reply" : mode == 5 ? "Message or caption" : "Scene draft",
                      text: $draft, axis: .vertical)
                .lineLimit(6...16)
                .textFieldStyle(.roundedBorder)
                .onChange(of: draft) { if $0.count > 16_000 { draft = String($0.prefix(16_000)) } }
            Button("Continue in Draft Editor") { vm.openChild(ChildPage(kind: .draftEditor, key: draft)) }
                .buttonStyle(.borderedProminent).disabled(empty)
            Button("Review tone") { vm.openChild(ChildPage(kind: .writingStudio, key: draft, index: 1)) }.disabled(empty)
            Button("Copy draft") { UIPasteboard.general.string = draft }.disabled(empty)
            if mode != 6 && !empty { ShareLink(item: draft) { Label("Share draft", systemImage: "square.and.arrow.up") } }
        }
    }
}

private struct ReadingLibraryForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let route: ChildPage
    @State private var choosing = false
    @State private var books: [Book] = Book.load()
    @State private var sections: [String] = []
    @State private var message = ""
    @AppStorage("lexora.reader.large-type") private var largeType = false
    @AppStorage("lexora.reader.open-spacing") private var openLineSpacing = false
    @State private var noteText = ""
    @State private var noteSection: Int?
    @State private var confirmRemoval = false

    private struct Book: Codable, Identifiable {
        let id: UUID
        let title: String
        var position = 0
        var bookmarks: Set<Int> = []
        var sectionNotes: [Int: String]?

        static let storage = "lexora.reading-library"

        static func load() -> [Self] {
            guard let data = UserDefaults.standard.data(forKey: storage),
                  let books = try? JSONDecoder().decode([Self].self, from: data) else { return [] }
            return books
        }

        static func file(_ id: UUID) throws -> URL {
            let directory = try FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask,
                                                       appropriateFor: nil, create: true)
                .appendingPathComponent("ReadingLibrary", isDirectory: true)
            try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
            return directory.appendingPathComponent(id.uuidString)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            switch route.index {
            case 0:
                Button("Import a document") { vm.openChild(ChildPage(kind: .readingLibrary, index: 1)) }
                    .buttonStyle(.borderedProminent)
                Button("Parallel reading") { vm.openChild(ChildPage(kind: .readingLibrary, index: 5)) }
                Button("Reading preferences") { vm.openChild(ChildPage(kind: .readingLibrary, index: 7)) }
                if books.isEmpty { Text("Your shelf is empty. Import a plain-text book or document.") }
                ForEach(books.sorted { $0.title.localizedStandardCompare($1.title) == .orderedAscending }) { book in
                    Button(book.title) { open(book, index: 2) }.buttonStyle(.bordered)
                }
            case 1:
                Text("UTF-8 plain-text files up to 256 KB are kept in your offline library.").font(.lexiconLong(15))
                Button("Choose a text file") { choosing = true }.buttonStyle(.borderedProminent)
                if !message.isEmpty { Text(message) }
            default:
                if let book = books.first(where: { $0.id.uuidString == route.key }), !sections.isEmpty {
                    bookContents(book)
                    if !message.isEmpty { Text(message) }
                } else if !message.isEmpty { Text(message) }
            }
        }
        .fileImporter(isPresented: $choosing, allowedContentTypes: [.plainText], onCompletion: importFile)
        .onAppear {
            books = Book.load()
            guard route.index >= 2,
                  let id = UUID(uuidString: route.key),
                  let url = try? Book.file(id),
                  let text = try? String(contentsOf: url, encoding: .utf8) else {
                if route.index >= 2 { message = "This document could not be opened." }
                return
            }
            sections = split(text)
            if sections.isEmpty { message = "This document has no readable text." }
        }
    }

    @ViewBuilder private func bookContents(_ book: Book) -> some View {
        let position = min(max(book.position, 0), sections.count - 1)
        Text(book.title).font(.lexiconDisplay(23))
        Text("Section \(position + 1) of \(sections.count)").font(.lexiconBody(13))
        if route.index == 6 {
            sectionNotes(book, position: position)
        } else if route.index == 2 {
            Button("Continue reading") { open(book, index: 3) }.buttonStyle(.borderedProminent)
            Button("Highlights and notes") { open(book, index: 6) }
            Button("Remove from library", role: .destructive) { confirmRemoval = true }
                .confirmationDialog("Remove this document?", isPresented: $confirmRemoval, titleVisibility: .visible) {
                    Button("Remove", role: .destructive) { remove(book) }
                } message: {
                    Text("The imported copy, reading position, and bookmarks will be removed from Lexora.")
                }
            if !book.bookmarks.isEmpty { Text("Bookmarks").font(.lexiconDisplay(19)) }
            ForEach(book.bookmarks.sorted(), id: \.self) { mark in
                if sections.indices.contains(mark) {
                    Button("Section \(mark + 1)") { update(book, position: mark); open(book, index: 3) }
                }
            }
        } else {
            ViewThatFits {
                HStack { controls(book, position: position) }
                VStack(alignment: .leading) { controls(book, position: position) }
            }
            Text(sections[position])
                .font(.lexiconLong(largeType ? 23 : 17))
                .lineSpacing(openLineSpacing ? 12 : (largeType ? 10 : 6))
                .textSelection(.enabled)
            Button(book.bookmarks.contains(position) ? "Remove bookmark" : "Bookmark section") {
                if let index = books.firstIndex(where: { $0.id == book.id }) {
                    if !books[index].bookmarks.insert(position).inserted { books[index].bookmarks.remove(position) }
                    save()
                }
            }
            Button("Highlights and notes") { open(book, index: 6) }
            Button("Explore this passage") {
                vm.openChild(ChildPage(kind: .readingLibrary, key: sections[position], index: 4))
            }
            Button("Look up selected text") { vm.openChild(ChildPage(kind: .translationStudio, index: 5)) }
        }
    }

    @ViewBuilder private func sectionNotes(_ book: Book, position: Int) -> some View {
        let notes = book.sectionNotes ?? [:]
        let positions = book.bookmarks.union(notes.keys).union([position]).sorted()
        let selected = noteSection ?? position
        Text("Notes and bookmarked sections").font(.lexiconDisplay(19))
        ForEach(positions.filter { sections.indices.contains($0) }, id: \.self) { section in
            Button("Section \(section + 1)" + (section == selected ? " · editing" : "")) {
                noteSection = section
                noteText = notes[section] ?? ""
            }
            if section == selected {
                Text(sections[section]).font(.lexiconLong(16)).textSelection(.enabled)
                TextField("Reading note", text: $noteText, axis: .vertical)
                    .lineLimit(3...8).textFieldStyle(.roundedBorder)
                    .onChange(of: noteText) { if $0.count > 4096 { noteText = String($0.prefix(4096)) } }
                    .onAppear { noteText = notes[section] ?? "" }
                Button("Save note") { updateNote(book, section: section, value: noteText) }
                    .disabled(noteText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if notes[section] != nil {
                    Button("Remove note", role: .destructive) {
                        updateNote(book, section: section, value: nil)
                        noteText = ""
                    }
                }
                Button("Read this section") { update(book, position: section); open(book, index: 3) }
            }
        }
    }

    private func updateNote(_ book: Book, section: Int, value: String?) {
        guard let index = books.firstIndex(where: { $0.id == book.id }) else { return }
        var notes = books[index].sectionNotes ?? [:]
        notes[section] = value?.trimmingCharacters(in: .whitespacesAndNewlines)
        books[index].sectionNotes = notes
        save()
    }

    @ViewBuilder private func controls(_ book: Book, position: Int) -> some View {
        Button("Previous") { update(book, position: position - 1) }.disabled(position == 0)
        Button("Next") { update(book, position: position + 1) }.disabled(position == sections.count - 1)
        Button(largeType ? "Smaller text" : "Larger text") { largeType.toggle() }
    }

    private func open(_ book: Book, index: Int) {
        vm.openChild(ChildPage(kind: .readingLibrary, key: book.id.uuidString, index: index))
    }

    private func update(_ book: Book, position: Int) {
        guard sections.indices.contains(position), let i = books.firstIndex(where: { $0.id == book.id }) else { return }
        books[i].position = position
        save()
    }

    private func remove(_ book: Book) {
        do {
            let file = try Book.file(book.id)
            if FileManager.default.fileExists(atPath: file.path) { try FileManager.default.removeItem(at: file) }
            books.removeAll { $0.id == book.id }
            save()
            vm.navigateBack()
        } catch {
            message = "The imported copy could not be removed."
        }
    }

    private func save() {
        if let data = try? JSONEncoder().encode(books) {
            UserDefaults.standard.set(data, forKey: Book.storage)
        }
    }

    private func split(_ text: String) -> [String] {
        text.components(separatedBy: .newlines).flatMap { line -> [String] in
            var remaining = line[...]
            var parts: [String] = []
            while !remaining.isEmpty {
                parts.append(String(remaining.prefix(1800)))
                remaining = remaining.dropFirst(1800)
            }
            return parts
        }.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }

    private func importFile(_ result: Result<URL, Error>) {
        message = ""
        do {
            let url = try result.get()
            let accessed = url.startAccessingSecurityScopedResource()
            defer { if accessed { url.stopAccessingSecurityScopedResource() } }
            let handle = try FileHandle(forReadingFrom: url)
            defer { try? handle.close() }
            let bytes = try handle.read(upToCount: 262_145) ?? Data()
            guard bytes.count <= 262_144, let text = String(data: bytes, encoding: .utf8),
                  !text.contains("\u{0}"), !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
                throw CocoaError(.fileReadCorruptFile)
            }
            let book = Book(id: UUID(), title: url.lastPathComponent)
            try text.write(to: Book.file(book.id), atomically: true, encoding: .utf8)
            books.append(book)
            save()
            open(book, index: 2)
        } catch {
            message = "Choose a readable UTF-8 text file up to 256 KB."
        }
    }
}

private struct PassageForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var passage: String
    @State private var submitted = ""

    init(initial: String) { _passage = State(initialValue: initial) }

    private var terms: [WordEntry] {
        let tokens = submitted.split { !$0.isLetter && $0 != "'" && $0 != "’" && $0 != "-" }
        var seen = Set<String>()
        return tokens.filter { $0.count >= 4 && seen.insert($0.lowercased()).inserted }.prefix(16)
            .compactMap { vm.translationEntries(String($0)).first { !$0.definitions.isEmpty } }
    }

    var body: some View {
        let matches = terms
        VStack(alignment: .leading, spacing: 12) {
            Text("Find recorded meanings for words in a passage.").font(.lexiconLong(15))
            TextField("Passage", text: $passage, axis: .vertical).lineLimit(4...12).textFieldStyle(.roundedBorder)
                .onChange(of: passage) {
                    if $0.count > 4096 { passage = String($0.prefix(4096)) }
                    submitted = ""
                }
            Button("Paste passage") {
                if let text = UIPasteboard.general.string { passage = String(text.prefix(4096)) }
            }
            Button("Find word meanings") { submitted = passage.trimmingCharacters(in: .whitespacesAndNewlines) }
                .buttonStyle(.borderedProminent).disabled(passage.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            if !submitted.isEmpty && matches.isEmpty { Text("No offline entries found for these words.") }
            ForEach(Array(matches.enumerated()), id: \.offset) { _, entry in
                Text(entry.word).font(.lexiconDisplay(18))
                Text(entry.definitions.first ?? "").font(.lexiconLong(16))
                Button("Open word entry") { vm.openWord(entry) }
            }
        }
    }
}

private struct ParallelReadingForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var original = ""
    @State private var translation = ""
    @State private var reading = false
    @State private var index = 0

    var body: some View {
        let source = paragraphs(original)
        let target = paragraphs(translation)
        VStack(alignment: .leading, spacing: 12) {
            if !reading {
                Text("Paste two versions of a text. Put matching paragraphs on matching lines.").font(.lexiconLong(15))
                TextField("Original", text: $original, axis: .vertical).lineLimit(3...8).textFieldStyle(.roundedBorder)
                    .onChange(of: original) { if $0.count > 16_000 { original = String($0.prefix(16_000)) } }
                Button("Paste original") { if let text = UIPasteboard.general.string { original = String(text.prefix(16_000)) } }
                TextField("Translation", text: $translation, axis: .vertical).lineLimit(3...8).textFieldStyle(.roundedBorder)
                    .onChange(of: translation) { if $0.count > 16_000 { translation = String($0.prefix(16_000)) } }
                Button("Paste translation") { if let text = UIPasteboard.general.string { translation = String(text.prefix(16_000)) } }
                Button("Read in parallel") { index = 0; reading = true }
                    .buttonStyle(.borderedProminent).disabled(source.isEmpty || source.count != target.count)
                if !source.isEmpty && !target.isEmpty && source.count != target.count {
                    Text("The two versions need the same number of paragraphs.")
                }
            } else if source.indices.contains(index), target.indices.contains(index) {
                Text("Paragraph \(index + 1) of \(source.count)").font(.lexiconBody(13))
                Text("Original").font(.lexiconDisplay(18))
                Text(source[index]).font(.lexiconLong(17)).textSelection(.enabled)
                Text("Translation").font(.lexiconDisplay(18))
                Text(target[index]).font(.lexiconLong(17)).textSelection(.enabled)
                ViewThatFits {
                    HStack { controls(count: source.count) }
                    VStack(alignment: .leading) { controls(count: source.count) }
                }
                Button("Look up selected text") { vm.openChild(ChildPage(kind: .translationStudio, index: 5)) }
            }
        }
    }

    private func paragraphs(_ text: String) -> [String] {
        text.components(separatedBy: .newlines).filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }

    @ViewBuilder private func controls(count: Int) -> some View {
        Button("Previous") { index -= 1 }.disabled(index == 0)
        Button("Next") { index += 1 }.disabled(index + 1 >= count)
        Button("Edit texts") { reading = false }
    }
}

private struct ReaderPreferencesForm: View {
    @AppStorage("lexora.reader.large-type") private var largeType = false
    @AppStorage("lexora.reader.open-spacing") private var openLineSpacing = false

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Toggle("Larger text", isOn: $largeType)
            Toggle("Spacious lines", isOn: $openLineSpacing)
            Text("The lane wound quietly towards the river.")
                .font(.lexiconLong(largeType ? 23 : 17))
                .lineSpacing(openLineSpacing ? 12 : (largeType ? 10 : 6))
        }
    }
}
