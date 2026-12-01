//
//  CountrysideScreens.swift
//  Lexicon
//
//  Implements:
//    - Page 4: CollectionsHubScreen
//    - Page 5: MyNotesScreen
//    - Page 6: StudyListsScreen
//    - Page 7: QuickTemplatesScreen
//    - Page 8: SearchDiscoveryScreen
//

import SwiftUI

// MARK: - Page 4: Collections Hub
struct CollectionsHubScreen: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var query: String {
        get { vm.browse.collectionQuery }
        nonmutating set { vm.browse.collectionQuery = newValue }
    }
    private var filter: String {
        get { vm.collectionFilter }
        nonmutating set { vm.collectionFilter = newValue }
    }
    private var showAllRecent: Bool {
        get { vm.browse.collectionShowAll }
        nonmutating set { vm.browse.collectionShowAll = newValue }
    }
    @State private var showCategoryPicker = false
    private var isDark: Bool { scheme == .dark }

    var body: some View {
        let p = lexiconPalette(scheme)

        ScrollView {
            VStack(spacing: 11) {
                CountrysideHeroHeader(
                    title: "Collections",
                    subtitle: "Save, organize and revisit your favorite words.",
                    illustrationBase: "ill-hero-cottage",
                    onHistoryClick: { vm.openChild(ChildPage(kind: .history)) },
                    onLogoToggleTheme: { theme.toggle() },
                    heroHeight: 140,
                    onBack: vm.routeHistory.isEmpty ? nil : { vm.navigateBack() },
                    bottomContent: { AnyView(
                        CountrysideSearchPill(
                            text: Binding(get: { query }, set: { query = $0 }),
                            placeholder: "Search in your collections...",
                            showFilter: true,
                            onFilterClick: { showCategoryPicker = true }
                        )
                        .padding(.horizontal, 16)
                    ) }
                )

                CountrysideFilterPills(
                    items: [
                        ("All", nil),
                        ("Favorites", "heart"),
                        ("Bookmarks", "bookmark"),
                        ("Notes", "doc.text"),
                        ("Study Lists", "graduationcap"),
                    ],
                    selected: filter,
                    onSelect: { sel in
                        if sel == "Notes" { vm.navigate(to: .myNotes) }
                        else if sel == "Study Lists" { vm.navigate(to: .studyLists) }
                        else { filter = sel }
                    }
                )

                // My Collections 2x2 Grid
                VStack(spacing: 8) {
                    BotanicalSectionTitle(
                        title: "My Collections",
                        sprigAfterTitle: true,
                        actionLabel: nil
                    )
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: dynamicTypeSize.isAccessibilitySize ? 260 : 165), spacing: 8)], spacing: 8) {
                        collectionQuadCard(title: "Favorites", count: "\(vm.favoriteWordIds.count) words", icon: "heart", art: "ill-col-favorites", p: p) {
                            vm.openChild(ChildPage(kind: .collection, key: "Favorites"))
                        }
                        collectionQuadCard(title: "Bookmarks", count: "\(vm.savedWordIds.count) words", icon: "bookmark", art: "ill-col-bookmarks", p: p) {
                            vm.openChild(ChildPage(kind: .collection, key: "Bookmarks"))
                        }
                        collectionQuadCard(title: "My Notes", count: "\(vm.notes.count) notes", icon: "doc.text", art: "ill-col-notes", p: p) {
                            vm.navigate(to: .myNotes)
                        }
                        collectionQuadCard(title: "Study List", count: "\(vm.studyLists.reduce(0) { $0 + $1.totalWords }) words", icon: "graduationcap", art: "ill-col-studylist", p: p) {
                            vm.navigate(to: .studyLists)
                        }
                    }
                    .padding(.horizontal, 16)
                }

                // Recently Added
                VStack(spacing: 8) {
                    BotanicalSectionTitle(
                        title: "Recently Added",
                        actionLabel: showAllRecent ? "Show less" : "View all",
                        onAction: { showAllRecent = !showAllRecent }
                    )
                    let ids = filter == "Favorites" ? vm.favoriteWordIds
                        : filter == "Bookmarks" ? vm.savedWordIds
                        : (vm.savedWordIds + vm.favoriteWordIds).reduce(into: [String]()) { acc, id in
                            if !acc.contains(id) { acc.append(id) }
                        }
                    let thumbs = ["ill-thumb-lavender", "ill-thumb-cottage", "ill-thumb-bridge"]
                    let recents: [(String, String)] = ids.enumerated().map { index, id in
                        (id, thumbs[index % thumbs.count])
                    }.filter { pair in
                        guard let entry = LexiconData.getWordById(pair.0) else { return false }
                        return query.isEmpty || entry.word.localizedCaseInsensitiveContains(query)
                    }
                    VStack(spacing: 7) {
                        ForEach(showAllRecent || !query.isEmpty || filter != "All" ? recents : Array(recents.prefix(3)), id: \.0) { (id, thumb) in
                            if let entry = LexiconData.getWordById(id),
                               query.isEmpty || entry.word.localizedCaseInsensitiveContains(query) {
                                let fav = vm.isFavorite(entry.id)
                                HStack(spacing: 10) {
                                    Image(countrysideImageName(thumb, isDark: isDark))
                                        .resizable()
                                        .scaledToFit()
                                         .frame(width: 56, height: 42)
                                        .clipShape(RoundedRectangle(cornerRadius: 9, style: .continuous))

                                    Button { vm.openWord(entry) } label: {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(entry.word)
                                                .font(.lexiconDisplay(14.5))
                                                .foregroundStyle(p.foreground)
                                            Text("\(entry.partOfSpeech.displayValue)  •  \(entry.phonetic)")
                                                .font(.lexiconBody(10.5).italic())
                                                .foregroundStyle(p.mutedForeground)
                                        }
                                        .frame(maxWidth: .infinity, alignment: .leading)
                                    }
                                    .buttonStyle(.plain)

                                    Button { vm.toggleFavorite(entry.id) } label: {
                                        Image(systemName: fav ? "heart.fill" : "heart")
                                            .font(.system(size: 14))
                                            .foregroundStyle(fav ? p.highlight : p.mutedForeground)
                                    }
                                    .buttonStyle(.plain)

                                    Image(systemName: "chevron.right")
                                        .font(.system(size: 12))
                                        .foregroundStyle(p.mutedForeground)
                                }
                                .padding(7)
                                .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(p.border, lineWidth: 1))
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                }

                CountrysideQuoteBanner(
                    quote: "A collection of words is a collection of worlds.",
                    attribution: "Lexora",
                    illustrationBase: "ill-banner-bridge"
                )
                .padding(.horizontal, 16)
            }
            .padding(.bottom, 16)
        }
        .confirmationDialog("Collection filter", isPresented: $showCategoryPicker, titleVisibility: .visible) {
            ForEach(["All", "Favorites", "Bookmarks"], id: \.self) { option in
                Button(filter == option ? "✓ " + option : option) { filter = option }
            }
            Button("Cancel", role: .cancel) {}
        }
    }

    private func collectionQuadCard(title: String, count: String, icon: String, art: String, p: LexiconPalette, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            ZStack(alignment: .bottomTrailing) {
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        p.card
                        HStack(spacing: 0) {
                            Spacer(minLength: 0)
                            Image(countrysideImageName(art, isDark: isDark))
                                .resizable()
                                .scaledToFit()
                                .frame(width: geo.size.width * 0.86, height: dynamicTypeSize.isAccessibilitySize ? 146 : 112, alignment: .bottomTrailing)
                        }
                        VStack(alignment: .leading, spacing: 0) {
                            Image(systemName: icon)
                                .font(.system(size: 12))
                                .foregroundStyle(p.foreground)
                                .frame(width: 28, height: 28)
                                .overlay(Circle().stroke(p.border, lineWidth: 1))
                            Spacer()
                            Text(title).font(.lexiconDisplay(14.5)).foregroundStyle(p.foreground)
                            Text(count).font(.lexiconBody(10)).foregroundStyle(p.mutedForeground)
                        }
                        .padding(11)
                    }
                }
                Image(systemName: "arrow.right")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(p.foreground)
                    // A glyph-only halo maintains contrast on watercolor flowers;
                    // no opaque control background erases the painting.
                    .shadow(color: (isDark ? Color.black : Color.white).opacity(0.92), radius: 2)
                    .frame(width: 24, height: 24)
                    .padding(9)
            }
            .frame(height: dynamicTypeSize.isAccessibilitySize ? 146 : 112)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(p.border, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Page 5: My Notes
/// Reference bookplates remain paired where their measured width permits.
private struct CountrysideEditorialGrid<Content: View>: View {
    let accessibleMinCardWidth: CGFloat
    @ViewBuilder let content: () -> Content
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var width: CGFloat = 358

    private var columnCount: Int {
        let minimum: CGFloat = dynamicTypeSize >= .xxLarge ? accessibleMinCardWidth : 165
        return width >= minimum * 2 + 8 ? 2 : 1
    }

    var body: some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: columnCount), spacing: 8) {
            content()
        }
        .background {
            GeometryReader { proxy in
                Color.clear
                    .onAppear { width = proxy.size.width }
                    .onChange(of: proxy.size.width) { width = $0 }
            }
        }
    }
}

struct MyNotesScreen: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var query: String {
        get { vm.browse.notesQuery }
        nonmutating set { vm.browse.notesQuery = newValue }
    }
    private var selectedCat: String {
        get { vm.browse.notesCategory }
        nonmutating set { vm.browse.notesCategory = newValue }
    }
    private var showAllNotes: Bool {
        get { vm.browse.notesShowAll }
        nonmutating set { vm.browse.notesShowAll = newValue }
    }
    @State private var showCategoryPicker = false
    @State private var editingNote: NoteItem? = nil
    @State private var editorTitle = ""
    @State private var editorBody = ""
    private var isDark: Bool { scheme == .dark }

    private func noteScene(_ category: NoteCategory) -> String {
        switch category {
        case .wordNote: return "notes-flowers"
        case .study: return "notes-books"
        case .personal: return "notes-quill"
        case .idea: return "notes-lantern"
        }
    }

    var body: some View {
        let p = lexiconPalette(scheme)
        let filtered = vm.notes.filter { n in
            let catOk = selectedCat == "All"
                || (selectedCat == "Word Notes" && n.category == .wordNote)
                || (selectedCat == "Personal" && n.category == .personal)
                || (selectedCat == "Study" && n.category == .study)
                || (selectedCat == "Ideas" && n.category == .idea)
            let qOk = query.isEmpty || n.title.localizedCaseInsensitiveContains(query) || n.body.localizedCaseInsensitiveContains(query)
            return catOk && qOk
        }

        ScrollView {
            VStack(spacing: 11) {
                CountrysideHeroHeader(
                    title: "Notes",
                    subtitle: "Capture thoughts, meanings and your language journey.",
                    illustrationBase: "ill-hero-notes",
                    onHistoryClick: { vm.openChild(ChildPage(kind: .history)) },
                    onLogoToggleTheme: { theme.toggle() },
                    heroHeight: 142,
                    onBack: vm.routeHistory.isEmpty ? nil : { vm.navigateBack() },
                    bottomContent: { AnyView(
                        CountrysideSearchPill(
                            text: Binding(get: { query }, set: { query = $0 }), placeholder: "Search your notes...", showFilter: true,
                            onFilterClick: { showCategoryPicker = true }
                        )
                            .padding(.horizontal, 16)
                    ) }
                )

                CountrysideFilterPills(
                    items: [
                        ("All", nil),
                        ("Personal", "person"),
                        ("Word Notes", "book"),
                        ("Study", "graduationcap"),
                        ("Ideas", "lightbulb"),
                    ],
                    selected: selectedCat,
                    onSelect: { selectedCat = $0 }
                )

                VStack(spacing: 8) {
                    BotanicalSectionTitle(
                        title: "My Notes",
                        sprigAfterTitle: true,
                        actionLabel: query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && selectedCat == "All" ? (showAllNotes ? "Show less" : "View all") : nil,
                        onAction: { showAllNotes = !showAllNotes }
                    )
                    CountrysideEditorialGrid(accessibleMinCardWidth: 260) {
                        if filtered.isEmpty {
                            Text("No notes match your search. Choose a Quick Template to start.")
                                .font(.lexiconBody(13))
                                .foregroundStyle(p.mutedForeground)
                                .padding(12)
                        }
                        ForEach(showAllNotes || !query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || selectedCat != "All" ? filtered : Array(filtered.prefix(4))) { note in
                            GeometryReader { card in
                                ZStack(alignment: .bottomTrailing) {
                                CountrysidePainting(name: countrysideImageName(note.illustration ?? "ill-note-flowers", isDark: isDark, scene: noteScene(note.category)),
                                    fadeLeft: 0.10, fadeBottom: 0.06)
                                    .frame(width: card.size.width * (dynamicTypeSize.isAccessibilitySize ? 0.32 : 0.48),
                                           height: card.size.height * 0.88)

                                VStack(alignment: .leading, spacing: 0) {
                                    HStack {
                                        Text(note.category.rawValue)
                                            .font(.lexiconBody(8.5))
                                            .foregroundStyle(p.foreground)
                                            .padding(.horizontal, 8)
                                            .padding(.vertical, 2.5)
                                            .background(p.highlight.opacity(0.22))
                                            .clipShape(Capsule())
                                        Spacer()
                                        Menu {
                                            Button("Edit note") {
                                                editorTitle = note.title
                                                editorBody = note.body
                                                editingNote = note
                                            }
                                            Button(note.bookmarked ? "Remove bookmark" : "Bookmark note") {
                                                vm.toggleNoteBookmark(note.id)
                                            }
                                        } label: {
                                            Image(systemName: "ellipsis").font(.system(size: 13))
                                                .foregroundStyle(p.mutedForeground)
                                                .frame(width: 26, height: 24)
                                        }.accessibilityLabel("Note options")
                                    }
                                    Spacer(minLength: 4)
                                    // The ink and watercolor each have room to breathe.
                                    // Keep all paint visible without adding an opaque patch.
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(note.title)
                                            .font(.lexiconDisplay(14))
                                            .foregroundStyle(p.foreground)
                                            .lineLimit(2)
                                            .frame(width: max(1, card.size.width * 0.88 - 11), alignment: .leading)
                                        Text(note.body)
                                            .font(.lexiconLong(11))
                                            .foregroundStyle(p.foreground.opacity(0.88))
                                            .lineLimit(dynamicTypeSize >= .xxLarge ? 4 : 3)
                                            .frame(width: max(1, card.size.width * (dynamicTypeSize >= .xxLarge ? 0.68 : 0.62) - 11), alignment: .leading)
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    Spacer(minLength: 4)
                                    HStack {
                                        HStack(spacing: 4) {
                                            Image(systemName: "calendar")
                                                .font(.system(size: 9))
                                                .foregroundStyle(p.mutedForeground)
                                            Text(note.dateLabel)
                                                .font(.lexiconBody(10))
                                                .foregroundStyle(p.mutedForeground)
                                        }
                                        Spacer()
                                        Button { vm.toggleNoteBookmark(note.id) } label: {
                                            Image(systemName: note.bookmarked ? "bookmark.fill" : "bookmark")
                                                .font(.system(size: 11.5))
                                                .foregroundStyle(note.bookmarked ? p.highlight : p.mutedForeground)
                                        }
                                        .buttonStyle(.plain)
                                        .accessibilityLabel(note.bookmarked ? "Remove note bookmark" : "Bookmark note")
                                    }
                                }
                                .padding(11)
                                }
                            }
                            .aspectRatio(dynamicTypeSize.isAccessibilitySize ? 1.45 : 368.0 / 249.0, contentMode: .fit)
                            .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(p.border, lineWidth: 1))
                            .onTapGesture { vm.openChild(ChildPage(kind: .note, key: note.id)) }
                            .accessibilityAction(named: Text("Read note")) { vm.openChild(ChildPage(kind: .note, key: note.id)) }
                        }
                    }
                    .padding(.horizontal, 16)
                }

                // Quick Templates strip
                VStack(alignment: .leading, spacing: 6) {
                    BotanicalSectionTitle(
                        title: "Quick Templates",
                        actionLabel: "View all",
                        onAction: { vm.navigate(to: .quickTemplates) }
                    )
                    Text("Use a template to start a new note.")
                        .font(.lexiconBody(10.5))
                        .foregroundStyle(p.mutedForeground)
                        .padding(.horizontal, 16)

                    let starters: [(String, String, NoteCategory)] = [
                        ("Word Note", "book", .wordNote),
                        ("Study Note", "graduationcap", .study),
                        ("Idea", "lightbulb", .idea),
                        ("Favourite", "star", .personal),
                    ]
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 7), count: dynamicTypeSize.isAccessibilitySize ? 2 : 4), spacing: 7) {
                        ForEach(starters, id: \.0) { s in
                            Button {
                                editorTitle = "New \(s.0)"
                                editorBody = ""
                                editingNote = NoteItem(
                                    id: "__new_note__", category: s.2,
                                    title: editorTitle, body: "", dateLabel: ""
                                )
                            } label: {
                                VStack(spacing: 4) {
                                    Image(systemName: s.1)
                                        .font(.system(size: 14))
                                        .foregroundStyle(p.primary)
                                    Text(s.0)
                                        .font(.lexiconBody(9.5))
                                        .foregroundStyle(p.foreground)
                                }
                                .frame(maxWidth: .infinity)
                                .frame(minHeight: 49)
                                .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                                .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
                                .overlay(RoundedRectangle(cornerRadius: 13, style: .continuous).stroke(p.border, lineWidth: 1))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 16)
                }

                CountrysideQuoteBanner(
                    quote: "A well-written note is a small step towards wisdom.",
                    attribution: "Lexora",
                    illustrationBase: "ill-banner-church"
                )
                .padding(.horizontal, 16)
            }
            .padding(.bottom, 16)
        }
        .confirmationDialog("Note category", isPresented: $showCategoryPicker, titleVisibility: .visible) {
            ForEach(["All", "Personal", "Word Notes", "Study", "Ideas"], id: \.self) { option in
                Button(selectedCat == option ? "✓ " + option : option) { selectedCat = option }
            }
            Button("Cancel", role: .cancel) {}
        }
        .sheet(item: $editingNote) { note in
            NavigationStack {
                Form {
                    TextField("Title", text: $editorTitle)
                    TextEditor(text: $editorBody)
                        .frame(minHeight: 180)
                    if note.id != "__new_note__" {
                        Button("Delete Note", role: .destructive) {
                            vm.deleteNote(note.id)
                            editingNote = nil
                        }
                    }
                }
                .font(.lexiconLong(15))
                .scrollContentBackground(.hidden)
                .background(lexiconPalette(scheme).card)
                .navigationTitle(note.id == "__new_note__" ? "Create note" : "Edit note")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel") { editingNote = nil }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Save") {
                            if note.id == "__new_note__" {
                                vm.addNote(category: note.category, title: editorTitle, body: editorBody)
                            } else {
                                vm.updateNote(note.id, title: editorTitle, body: editorBody)
                            }
                            editingNote = nil
                        }.disabled(editorTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                }
            }
            .presentationDragIndicator(.visible)
        }
    }
}

// MARK: - Page 6: Study Lists
struct StudyListsScreen: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var query: String {
        get { vm.browse.studyQuery }
        nonmutating set { vm.browse.studyQuery = newValue }
    }
    @State private var practicingList: StudyListItem? = nil
    @State private var answerRevealed = false
    @State private var showCreateList = false
    @State private var showStudyFilter = false
    private var showAllLists: Bool {
        get { vm.browse.studyShowAll }
        nonmutating set { vm.browse.studyShowAll = newValue }
    }
    @State private var readingList: StudyListItem? = nil
    @State private var pageWidth: CGFloat = 390
    private var studyFilter: String {
        get { vm.browse.studyFilter }
        nonmutating set { vm.browse.studyFilter = newValue }
    }
    @State private var newListTitle = ""
    @State private var newListWords = ""
    @State private var listError = false
    private var isDark: Bool { scheme == .dark }

    var body: some View {
        let p = lexiconPalette(scheme)
        let totalWords = vm.studyLists.reduce(0) { $0 + $1.totalWords }
        let completedWords = vm.studyLists.reduce(0) { $0 + $1.completedWords }
        let overallPct = totalWords > 0 ? (completedWords * 100) / totalWords : 0
        let ringProgress = min(1, max(0, Double(vm.todayStudiedWords) / Double(max(1, vm.todayGoalWords))))
        let visibleLists = vm.studyLists.filter { list in
            guard query.isEmpty || list.title.localizedCaseInsensitiveContains(query) else { return false }
            switch studyFilter {
            case "In progress": return list.completedWords < list.totalWords
            case "Completed": return list.totalWords > 0 && list.completedWords >= list.totalWords
            default: return true
            }
        }

        ScrollView {
            VStack(spacing: 11) {
                CountrysideHeroHeader(
                    title: "Study List",
                    subtitle: "Learn, practice and grow one word at a time.",
                    illustrationBase: "ill-hero-cottage",
                    onHistoryClick: { vm.openChild(ChildPage(kind: .history)) },
                    onLogoToggleTheme: { theme.toggle() },
                    heroHeight: 140,
                    onBack: vm.routeHistory.isEmpty ? nil : { vm.navigateBack() },
                    bottomContent: { AnyView(
                        CountrysideSearchPill(
                            text: Binding(get: { query }, set: { query = $0 }),
                            placeholder: "Search your study lists...",
                            showFilter: true,
                            onFilterClick: { showStudyFilter = true }
                        )
                        .padding(.horizontal, 16)
                    ) }
                )

                // 4 Stat Cards
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 7), count: dynamicTypeSize >= .xxLarge || pageWidth < 302 ? 2 : 4), spacing: 7) {
                    statTile("book", "\(vm.studyLists.count)", "Active Lists", p: p)
                    statTile("checkmark.circle", "\(totalWords)", "Total Words", p: p)
                    statTile("chart.bar", "\(overallPct)%", "Overall Progress", p: p)
                    statTile("star", "\(vm.dayStreak)", "Day Streak", p: p)
                }.padding(.horizontal, 16)

                // Today's Study Card
                VStack(spacing: 10) {
                    HStack {
                        HStack(spacing: 6) {
                            BotanicalSprig(color: p.highlight).frame(width: 16, height: 16)
                            Text("Today’s Study")
                                .font(.lexiconDisplay(17))
                                .foregroundStyle(p.foreground)
                        }
                        Spacer()
                        Button {
                            if let list = vm.studyLists.first(where: {
                                !$0.wordIds.isEmpty && $0.completedWords < $0.wordIds.count
                            }) {
                                vm.openChild(ChildPage(kind: .studyList, key: list.id))
                                vm.openChild(ChildPage(kind: .practice, key: list.id))
                            }
                        } label: {
                            HStack(spacing: 4) {
                                Text("View details").font(.lexiconBody(11))
                                Image(systemName: "arrow.right").font(.system(size: 10))
                            }
                            .foregroundStyle(p.highlight)
                        }
                        .buttonStyle(.plain)
                        .disabled(!vm.studyLists.contains(where: {
                            !$0.wordIds.isEmpty && $0.completedWords < $0.wordIds.count
                        }))
                    }
                    .padding(.horizontal, 14)
                    HStack(spacing: 12) {
                        ZStack {
                            Circle()
                                .stroke(p.border, lineWidth: 7)
                            Circle()
                                .trim(from: 0, to: ringProgress)
                                .stroke(p.primary, style: StrokeStyle(lineWidth: 7, lineCap: .round))
                                .rotationEffect(.degrees(-90))
                            VStack(spacing: 0) {
                                Text("\(vm.todayStudiedWords)/\(vm.todayGoalWords)")
                                    .font(.lexiconBody(15, weight: .semibold))
                                    .foregroundStyle(p.foreground)
                                Text("words")
                                    .font(.lexiconBody(9))
                                    .foregroundStyle(p.mutedForeground)
                            }
                        }
                        .frame(width: dynamicTypeSize.isAccessibilitySize ? 100 : 76, height: dynamicTypeSize.isAccessibilitySize ? 100 : 76)

                        Rectangle().fill(p.border).frame(width: 1, height: 60)

                        VStack(spacing: 4) {
                            Text(ringProgress >= 1 ? "Goal reached!" : "Keep going!")
                                .font(.lexiconDisplay(15))
                                .foregroundStyle(p.foreground)
                            Text("“Small steps\nlead to big progress.”")
                                .font(.lexiconLong(10.5))
                                .foregroundStyle(p.mutedForeground)
                                .multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity)

                        if !dynamicTypeSize.isAccessibilitySize {
                            CountrysidePainting(name: countrysideImageName("ill-books-daisies", isDark: isDark, scene: "study-books"),
                                fadeLeft: 0.10, fadeBottom: 0.04)
                                .frame(width: 112, height: 88)
                        }
                    }
                    .padding(.horizontal, 14)
                    .padding(.bottom, 4)
                }
                .padding(.vertical, 12)
                .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(p.border, lineWidth: 1))
                .padding(.horizontal, 16)

                // Your Study Lists
                VStack(spacing: 8) {
                    BotanicalSectionTitle(
                        title: "Your Study Lists",
                        actionLabel: query.isEmpty && studyFilter == "All lists" ? (showAllLists ? "Show less" : "View all") : nil,
                        onAction: { showAllLists = !showAllLists }
                    )
                    VStack(spacing: 7) {
                        if visibleLists.isEmpty {
                            Text("No study lists match your search.")
                                .font(.lexiconBody(13))
                                .foregroundStyle(p.mutedForeground)
                                .padding(12)
                        }
                        ForEach(showAllLists || !query.isEmpty || studyFilter != "All lists" ? visibleLists : Array(visibleLists.prefix(4))) { sl in
                            let narrow = pageWidth < 362 || dynamicTypeSize >= .xLarge
                            HStack(spacing: 7) {
                                Image(countrysideImageName(sl.thumbnail, isDark: isDark, scene: studyScene(sl.thumbnail)))
                                    .resizable()
                                    .scaledToFit()
                                         .frame(width: narrow ? 48 : 60, height: 44)
                                    .clipShape(RoundedRectangle(cornerRadius: 9, style: .continuous))

                                Button {
                                    vm.openChild(ChildPage(kind: .studyList, key: sl.id))
                                } label: {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(sl.title)
                                            .font(.lexiconDisplay(13.5))
                                            .foregroundStyle(p.foreground)
                                            .lineLimit(narrow ? 3 : 2)
                                        Text("\(sl.totalWords) words • \(sl.percentComplete)% complete")
                                            .font(.lexiconBody(9.5))
                                            .foregroundStyle(p.mutedForeground)
                                        if narrow { studyProgress(sl.percentComplete, p: p) }
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                }
                                .buttonStyle(.plain)

                                if !narrow { studyProgress(sl.percentComplete, p: p).frame(width: min(112, max(52, (pageWidth - 32) * 0.23))) }

                                Button { vm.openChild(ChildPage(kind: .studyList, key: sl.id)); vm.openChild(ChildPage(kind: .practice, key: sl.id)) } label: {
                                    Image(systemName: "play.fill")
                                        .font(.system(size: 10))
                                        .foregroundStyle(isDark ? LexiconColors.backgroundDark : .white)
                                        .frame(width: 26, height: 26)
                                        .background(p.primary)
                                        .clipShape(Circle())
                                        .frame(width: 44, height: 44)
                                        .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel("Practice \(sl.title)")

                                Menu {
                                    Button("Reset progress") { vm.resetStudyList(sl.id) }
                                    if sl.id.hasPrefix("sl_custom_") {
                                        Button("Delete list", role: .destructive) { vm.deleteStudyList(sl.id) }
                                    }
                                } label: {
                                    Image(systemName: "ellipsis")
                                        .rotationEffect(.degrees(90))
                                        .font(.system(size: 14))
                                        .foregroundStyle(p.mutedForeground)
                                        .frame(width: 30, height: 36)
                                }
                                .accessibilityLabel("Manage \(sl.title)")
                            }
                            .padding(5)
                            .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(p.border, lineWidth: 1))
                        }
                    }
                    .padding(.horizontal, 16)
                }

                CountrysideQuoteBanner(
                    quote: "Knowledge is a journey, not a destination.",
                    attribution: "Lexora",
                    illustrationBase: "ill-banner-bridge"
                )
                .padding(.horizontal, 16)
                Button { listError = false; showCreateList = true } label: {
                    HStack(spacing: 10) {
                        Image(systemName: "plus").foregroundStyle(p.highlight)
                        Text("New study list").font(.lexiconDisplay(16)).foregroundStyle(p.foreground)
                        Spacer()
                        Image(systemName: "arrow.right").foregroundStyle(p.highlight)
                    }.padding(14).background(p.card, in: RoundedRectangle(cornerRadius: 14))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(p.border, lineWidth: 1))
                }.buttonStyle(.plain).padding(.horizontal, 16)
            }
            .padding(.bottom, 16)
        }
        .background {
            GeometryReader { geo in
                Color.clear.onAppear { pageWidth = geo.size.width }
                    .onChange(of: geo.size.width) { pageWidth = $0 }
            }
        }
        .task {
            while !Task.isCancelled {
                vm.refreshStudyDay()
                do { try await Task.sleep(nanoseconds: 30_000_000_000) }
                catch { break }
            }
        }
        .sheet(item: $readingList) { list in
            readingListSheet(list)
                .presentationDragIndicator(.visible)
        }
        .confirmationDialog("Study lists", isPresented: $showStudyFilter, titleVisibility: .visible) {
            ForEach(["All lists", "In progress", "Completed"], id: \.self) { option in
                Button(studyFilter == option ? "✓ " + option : option) { studyFilter = option }
            }
            Button("Cancel", role: .cancel) {}
        }
        .sheet(item: $practicingList) { list in
            reviewSheet(list)
                .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $showCreateList) {
            NavigationStack {
                Form {
                    Section {
                        TextField("List name", text: $newListTitle)
                        TextField("Words, separated by commas", text: $newListWords, axis: .vertical)
                            .lineLimit(2...4)
                        Text("Leave words blank to use bookmarks. Only known offline words are added.")
                            .font(.lexiconBody(12))
                            .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                        if listError {
                            Text("No matching words found. Try Serendipity or Wanderlust.")
                                .font(.lexiconBody(12)).foregroundStyle(.red)
                        }
                    } header: { Text("Your vocabulary notebook") }
                }
                .navigationTitle("New study list")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel") { showCreateList = false }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Create") {
                            if vm.createStudyList(title: newListTitle, words: newListWords) {
                                showCreateList = false
                                newListTitle = ""
                                newListWords = ""
                                query = ""
                                studyFilter = "All lists"
                                showAllLists = true
                            } else {
                                listError = true
                            }
                        }
                        .disabled(newListTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                }
            }
            .presentationDragIndicator(.visible)
        }

    }

    private func readingListSheet(_ list: StudyListItem) -> some View {
        let p = lexiconPalette(scheme)
        let current = vm.studyLists.first(where: { $0.id == list.id }) ?? list
        return NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Image(countrysideImageName(current.thumbnail, isDark: isDark, scene: studyScene(current.thumbnail)))
                        .resizable().scaledToFit().frame(height: 122)
                        .frame(maxWidth: .infinity).accessibilityHidden(true)
                    Text(current.title).font(.lexiconDisplay(27)).foregroundStyle(p.foreground)
                    Text("\(current.completedWords) of \(current.totalWords) words studied")
                        .font(.lexiconLong(14)).foregroundStyle(p.mutedForeground)
                    studyProgress(current.percentComplete, p: p)
                    ForEach(Array(current.wordIds.enumerated()), id: \.offset) { index, id in
                        if let entry = LexiconData.getWordById(id) {
                            Button {
                                readingList = nil
                                vm.openWord(entry)
                            } label: {
                                HStack(spacing: 10) {
                                    Image(systemName: index < current.completedWords ? "checkmark.circle" : "book")
                                        .foregroundStyle(p.highlight)
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(entry.word).font(.lexiconDisplay(16)).foregroundStyle(p.foreground)
                                        Text(entry.phonetic).font(.lexiconLong(12)).foregroundStyle(p.mutedForeground)
                                    }
                                    Spacer()
                                    Image(systemName: "chevron.right").foregroundStyle(p.primary)
                                }.padding(12).background(p.card, in: RoundedRectangle(cornerRadius: 12))
                                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
                            }.buttonStyle(.plain)
                        }
                    }
                }.padding(18)
            }.background(p.card)
                .navigationTitle("Study notebook")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Close") { readingList = nil }
                    }
                }
        }
    }

    private func studyScene(_ name: String) -> String? {
        switch name {
        case "ill-thumb-lavender": return "study-vocab"
        case "ill-thumb-cottage": return "study-exam"
        case "ill-thumb-books": return "study-advanced"
        case "ill-thumb-meadow": return "study-travel"
        default: return nil
        }
    }

    private func studyProgress(_ percent: Int, p: LexiconPalette) -> some View {
        GeometryReader { geo in
            ZStack(alignment: .leading) {
                Capsule().fill(p.border)
                Capsule().fill(p.primary)
                    .frame(width: geo.size.width * CGFloat(min(100, max(0, percent))) / 100)
            }
        }.frame(height: 5).accessibilityHidden(true)
    }

    private func reviewSheet(_ list: StudyListItem) -> some View {
        let p = lexiconPalette(scheme)
        let current = vm.studyLists.first(where: { $0.id == list.id }) ?? list
        let nextId = current.wordIds.dropFirst(current.completedWords).first
        let entry = nextId.flatMap { LexiconData.getWordById($0) }
        return NavigationStack {
            VStack(alignment: .leading, spacing: 18) {
                if let entry {
                    Text(entry.word)
                        .font(.lexiconDisplay(30))
                        .foregroundStyle(p.foreground)
                    Text(entry.phonetic)
                        .font(.lexiconBody(16))
                        .foregroundStyle(p.mutedForeground)
                    if answerRevealed {
                        Text(entry.definitions.first ?? "")
                            .font(.lexiconLong(18))
                            .foregroundStyle(p.foreground)
                        if let example = entry.examples.first {
                            Text(example)
                                .font(.lexiconLong(15).italic())
                                .foregroundStyle(p.mutedForeground)
                        }
                    } else {
                        Text("Recall the meaning, then reveal the answer.")
                            .font(.lexiconBody(16))
                            .foregroundStyle(p.mutedForeground)
                    }
                } else {
                    Text("All available words reviewed. Beautiful work!")
                        .font(.lexiconDisplay(20))
                        .foregroundStyle(p.foreground)
                }
                Spacer()
                Button(entry == nil ? "Done" : answerRevealed ? "Mark learned" : "Reveal meaning") {
                    guard entry != nil else { practicingList = nil; return }
                    if !answerRevealed {
                        answerRevealed = true
                    } else {
                        vm.advanceStudyList(current.id)
                        answerRevealed = false
                        if current.completedWords + 1 >= current.wordIds.count { practicingList = nil }
                    }
                }
                .buttonStyle(.borderedProminent)
                .tint(p.primary)
            }
            .padding(24)
                .navigationTitle(current.title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { practicingList = nil; answerRevealed = false }
                }
            }
        }
    }

    private func statTile(_ icon: String, _ num: String, _ label: String, p: LexiconPalette) -> some View {
        VStack(spacing: 3) {
            Image(systemName: icon)
                .font(.system(size: 14))
                .foregroundStyle(p.primary)
            Text(num)
                .font(.lexiconBody(14, weight: .semibold))
                .foregroundStyle(p.foreground)
            Text(label)
                .font(.lexiconBody(10.5))
                .foregroundStyle(p.mutedForeground)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        .frame(maxWidth: .infinity, minHeight: 65)
        .padding(.vertical, 3)
        .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(p.border, lineWidth: 1))
    }
}

// MARK: - Page 7: Quick Templates
struct QuickTemplatesScreen: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var query: String {
        get { vm.browse.templateQuery }
        nonmutating set { vm.browse.templateQuery = newValue }
    }
    private var filter: String {
        get { vm.browse.templateFilter }
        nonmutating set { vm.browse.templateFilter = newValue }
    }
    private var showAllTemplates: Bool {
        get { vm.browse.templateShowAll }
        nonmutating set { vm.browse.templateShowAll = newValue }
    }
    @State private var showCategoryPicker = false
    @State private var showCreateTemplate = false
    @State private var templateForNote: VocabTemplate? = nil
    @State private var templateNoteTitle = ""
    @State private var templateNoteBody = ""
    @State private var newTemplateTitle = ""
    @State private var newTemplateDescription = ""
    @State private var newTemplateCategory: TemplateCategory = .learning
    private var isDark: Bool { scheme == .dark }

    private func templateScene(_ name: String) -> String? {
        switch name {
        case "ill-tpl-daily": return "template-vocab"
        case "ill-tpl-exam": return "template-exam"
        case "ill-tpl-write": return "template-writing"
        case "ill-tpl-travel": return "template-travel"
        default: return nil
        }
    }

    var body: some View {
        let p = lexiconPalette(scheme)
        let filtered = vm.templates.filter { t in
            (filter == "All" || t.category.rawValue == filter) &&
                (query.isEmpty || t.title.localizedCaseInsensitiveContains(query))
        }

        ScrollView {
            VStack(spacing: 11) {
                CountrysideHeroHeader(
                    title: "Quick Templates",
                    subtitle: "Start with a template, or create your own.",
                    illustrationBase: "ill-hero-cottage",
                    onHistoryClick: { vm.openChild(ChildPage(kind: .history)) },
                    onLogoToggleTheme: { theme.toggle() },
                    heroHeight: 140,
                    onBack: vm.routeHistory.isEmpty ? nil : { vm.navigateBack() },
                    bottomContent: { AnyView(
                        CountrysideSearchPill(
                            text: Binding(get: { query }, set: { query = $0 }), placeholder: "Search templates...", showFilter: true,
                            onFilterClick: { showCategoryPicker = true }
                        )
                            .padding(.horizontal, 16)
                    ) }
                )

                CountrysideFilterPills(
                    items: [
                        ("All", nil),
                        ("Learning", "book"),
                        ("Writing", "pencil"),
                        ("Exam", "graduationcap"),
                        ("Daily Life", "lightbulb"),
                    ],
                    selected: filter,
                    onSelect: { filter = $0 }
                )

                VStack(spacing: 8) {
                    BotanicalSectionTitle(
                        title: "Popular Templates",
                        actionLabel: query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && filter == "All" ? (showAllTemplates ? "Show less" : "View all") : nil,
                        onAction: { showAllTemplates = !showAllTemplates }
                    )
                    CountrysideEditorialGrid(accessibleMinCardWidth: 270) {
                        if filtered.isEmpty {
                            Text("No templates match your search or category.")
                                .font(.lexiconBody(13))
                                .foregroundStyle(p.mutedForeground)
                                .padding(12)
                        }
                        ForEach(showAllTemplates || !query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || filter != "All" ? filtered : Array(filtered.prefix(4))) { tpl in
                            VStack(spacing: 0) {
                                ZStack(alignment: .topTrailing) {
                                    // Full watercolor aspect, never a fixed-height
                                    // thumbnail; the native star sits on blank paper.
                                    Image(countrysideImageName(tpl.illustration, isDark: isDark, scene: templateScene(tpl.illustration)))
                                        .resizable()
                                        .aspectRatio(370.0 / 152.0, contentMode: .fit)
                                        .frame(maxWidth: .infinity)
                                        .accessibilityHidden(true)
                                    Button { vm.toggleTemplateStar(tpl.id) } label: {
                                        Image(systemName: tpl.starred ? "star.fill" : "star")
                                            .font(.system(size: 14, weight: .medium))
                                            .foregroundStyle(p.highlight)
                                            .frame(width: 22, height: 22)
                                            .background(p.card, in: Circle())
                                            .frame(width: 44, height: 44)
                                            .contentShape(Rectangle())
                                    }
                                    .accessibilityLabel(tpl.starred ? "Unstar \(tpl.title)" : "Star \(tpl.title)")
                                    .padding(2)
                                    .buttonStyle(.plain)
                                }

                                Rectangle().fill(p.border).frame(height: 1)
                                Button {
                                    vm.openChild(ChildPage(kind: .template, key: tpl.id))
                                } label: {
                                    HStack {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(tpl.title)
                                                .font(.lexiconDisplay(13))
                                                .foregroundStyle(p.foreground)
                                                .lineLimit(2)
                                            Text(tpl.subtitle)
                                                .font(.lexiconBody(11))
                                                .foregroundStyle(p.mutedForeground)
                                                .lineLimit(2)
                                                .multilineTextAlignment(.leading)
                                        }
                                        Spacer(minLength: 4)
                                        Image(systemName: "arrow.right")
                                            .font(.system(size: 10))
                                            .foregroundStyle(p.foreground)
                                            .frame(width: 22, height: 22)
                                            .overlay(Circle().stroke(p.border, lineWidth: 1))
                                    }
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .frame(minHeight: 47)
                                }
                                .buttonStyle(.plain)
                            }
                            .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(p.border, lineWidth: 1))
                        }
                    }
                    .padding(.horizontal, 16)
                }

                // Create Your Own
                VStack(spacing: 8) {
                    BotanicalSectionTitle(
                        title: "Create Your Own",
                        actionLabel: "View all",
                        onAction: { showCreateTemplate = true }
                    )
                    Button {
                        showCreateTemplate = true
                    } label: {
                        ZStack(alignment: .trailing) {
                            Image(countrysideImageName("ill-note-flowers", isDark: isDark, scene: "template-create"))
                                .resizable()
                                .scaledToFit()
                                .frame(width: 132, height: 74)

                            HStack(spacing: 12) {
                                Image(systemName: "plus")
                                    .font(.system(size: 18))
                                    .foregroundStyle(p.foreground)
                                    .frame(width: 44, height: 44)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 11, style: .continuous)
                                            .stroke(p.highlight, style: StrokeStyle(lineWidth: 1, dash: [4, 3]))
                                    )
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("New Template").font(.lexiconDisplay(15)).foregroundStyle(p.foreground)
                                    Text("Create a custom template for your needs.").font(.lexiconBody(10.5)).foregroundStyle(p.mutedForeground)
                                }
                                Spacer()
                            }
                            .padding(.horizontal, 14)
                        }
                        .frame(height: 74)
                        .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(p.border, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .padding(.horizontal, 16)
                }

                CountrysideQuoteBanner(
                    quote: "Better words. A brighter mind.",
                    attribution: "Lexora",
                    illustrationBase: "ill-banner-church"
                )
                .padding(.horizontal, 16)
            }
            .padding(.bottom, 16)
        }
        .confirmationDialog("Template category", isPresented: $showCategoryPicker, titleVisibility: .visible) {
            ForEach(["All", "Learning", "Writing", "Exam", "Daily Life"], id: \.self) { option in
                Button(filter == option ? "✓ " + option : option) { filter = option }
            }
            Button("Cancel", role: .cancel) {}
        }
        .sheet(isPresented: $showCreateTemplate) {
            NavigationStack {
                Form {
                    TextField("Template name", text: $newTemplateTitle)
                    TextField("Description", text: $newTemplateDescription, axis: .vertical)
                    Picker("Category", selection: $newTemplateCategory) {
                        ForEach(TemplateCategory.allCases, id: \.self) { cat in
                            Text(cat.rawValue).tag(cat)
                        }
                    }
                }
                .font(.lexiconLong(15))
                .scrollContentBackground(.hidden)
                .background(lexiconPalette(scheme).card)
                .navigationTitle("New template")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel") { showCreateTemplate = false }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Create") {
                            vm.createCustomTemplate(title: newTemplateTitle, subtitle: newTemplateDescription, category: newTemplateCategory)
                            newTemplateTitle = ""
                            newTemplateDescription = ""
                            filter = "All"
                            query = ""
                            showCreateTemplate = false
                        }
                        .disabled(newTemplateTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                }
            }
            .presentationDragIndicator(.visible)
        }
        .sheet(item: $templateForNote) { tpl in
            NavigationStack {
                Form {
                    Text(tpl.subtitle)
                        .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                    TextField("Note title", text: $templateNoteTitle)
                    TextEditor(text: $templateNoteBody)
                        .frame(minHeight: 180)
                }
                .font(.lexiconLong(15))
                .scrollContentBackground(.hidden)
                .background(lexiconPalette(scheme).card)
                .navigationTitle("Write from template")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel") { templateForNote = nil }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Save note") {
                            let category: NoteCategory
                            switch tpl.category {
                            case .learning, .exam: category = .study
                            case .writing: category = .wordNote
                            case .dailyLife: category = .personal
                            }
                            vm.addNote(category: category, title: templateNoteTitle, body: templateNoteBody)
                            templateForNote = nil
                            vm.navigate(to: .myNotes)
                        }
                        .disabled(templateNoteTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                }
            }
            .presentationDragIndicator(.visible)
        }
    }
}

// MARK: - Page 8: Search & Discovery
struct SearchDiscoveryScreen: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var isDark: Bool { scheme == .dark }

    var body: some View {
        let p = lexiconPalette(scheme)
        let trimmed = vm.discoveryDraft.trimmingCharacters(in: .whitespacesAndNewlines)

        ScrollView {
            VStack(spacing: 11) {
                CountrysideHeroHeader(
                    title: "Search",
                    subtitle: "Find any word, explore its meaning, and discover more.",
                    illustrationBase: "ill-hero-cottage",
                    onHistoryClick: { vm.openChild(ChildPage(kind: .history)) },
                    onLogoToggleTheme: { theme.toggle() },
                    heroHeight: 140,
                    onBack: vm.routeHistory.isEmpty ? nil : { vm.navigateBack() },
                    bottomContent: { AnyView(
                        CountrysideSearchPill(
                            text: $vm.discoveryDraft,
                            placeholder: "Search for a word...",
                            onSubmit: { if !trimmed.isEmpty { vm.submitSearch(trimmed) } },
                            showMicOnly: true
                        )
                        .padding(.horizontal, 16)
                    ) }
                )

                CountrysideFilterPills(
                    items: [
                        ("All", nil),
                        ("Words", "book"),
                        ("Meanings", "list.bullet"),
                        ("Examples", "quote.opening"),
                        ("Idioms", "star"),
                    ],
                    selected: vm.searchScopeTab,
                    onSelect: { vm.searchScopeTab = $0 }
                )

                if !trimmed.isEmpty && vm.searchScopeTab != "Idioms" {
                    let matches = vm.searchWords(trimmed, limit: 6)
                    VStack(spacing: 8) {
                        BotanicalSectionTitle(
                            title: "Suggestions (\(matches.count))",
                            actionLabel: "Full Results",
                            onAction: { vm.submitSearch(trimmed) }
                        )
                        VStack(spacing: 0) {
                            if matches.isEmpty {
                                Text("No offline match for “\(trimmed)” with current filters.")
                                    .font(.lexiconBody(13))
                                    .foregroundStyle(p.mutedForeground)
                                    .padding(16)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                            }
                            ForEach(Array(matches.enumerated()), id: \.element.id) { idx, w in
                                if idx > 0 { Rectangle().fill(p.border).frame(height: 1) }
                                Button { vm.addRecentSearch(w.word); vm.openWord(w) } label: {
                                    HStack {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(w.word.lowercased()).font(.lexiconDisplay(15)).foregroundStyle(p.foreground)
                                            Text("\(w.partOfSpeech.displayValue)  •  \(w.phonetic)").font(.lexiconBody(10.5).italic()).foregroundStyle(p.mutedForeground)
                                        }
                                        Spacer()
                                        Image(systemName: "chevron.right").font(.system(size: 12)).foregroundStyle(p.mutedForeground)
                                    }
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 10)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(p.border, lineWidth: 1))
                        .padding(.horizontal, 16)
                    }
                } else if vm.searchScopeTab == "Idioms" {
                    VStack(spacing: 8) {
                        BotanicalSectionTitle(
                            title: "Countryside Idioms & Phrases",
                            actionLabel: "All Words",
                            onAction: { vm.searchScopeTab = "All" }
                        )
                        VStack(spacing: 0) {
                            let idioms = LexiconData.idiomsAndPhrases.filter { ip in
                                trimmed.isEmpty
                                    || ip.phrase.localizedCaseInsensitiveContains(trimmed)
                                    || ip.meaning.localizedCaseInsensitiveContains(trimmed)
                                    || ip.example.localizedCaseInsensitiveContains(trimmed)
                            }
                            if idioms.isEmpty {
                                Text("No matching idioms. Try another expression.")
                                    .font(.lexiconBody(13))
                                    .foregroundStyle(p.mutedForeground)
                                    .padding(14)
                            }
                            ForEach(Array(idioms.enumerated()), id: \.element.id) { idx, ip in
                                if idx > 0 { Rectangle().fill(p.border).frame(height: 1) }
                                Button { vm.openChild(ChildPage(kind: .idiom, key: ip.id)) } label: {
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text("\(ip.phrase) (\(ip.kind))").font(.lexiconDisplay(14)).foregroundStyle(p.foreground)
                                        Text(ip.meaning).font(.lexiconBody(11)).foregroundStyle(p.mutedForeground)
                                        Text(ip.example).font(.lexiconBody(10.5).italic()).foregroundStyle(p.mutedForeground)
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .padding(12)
                                }
                                .buttonStyle(.plain)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                        }
                        .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(p.border, lineWidth: 1))
                        .padding(.horizontal, 16)
                    }
                } else {
                    VStack(spacing: 8) {
                        BotanicalSectionTitle(
                            title: "Recent Searches",
                            actionLabel: vm.recentSearches.isEmpty ? nil : "Clear All",
                            isClearAction: true,
                            onAction: { vm.clearRecentSearches() }
                        )
                        VStack(spacing: 0) {
                            if vm.recentSearches.isEmpty {
                                Text("Your search history is clear. Tap any filter below to explore.")
                                    .font(.lexiconBody(12))
                                    .foregroundStyle(p.mutedForeground)
                                    .padding(16)
                            } else {
                                ForEach(Array(vm.recentSearches.prefix(5).enumerated()), id: \.offset) { idx, term in
                                    let entry = LexiconData.getWordById(term)
                                    if idx > 0 { Rectangle().fill(p.border).frame(height: 1) }
                                    Button { vm.submitSearch(term) } label: {
                                        HStack(spacing: 12) {
                                            Image(systemName: "clock.arrow.circlepath")
                                                .font(.system(size: 15))
                                                .foregroundStyle(p.mutedForeground)
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text(term.lowercased())
                                                    .font(.lexiconDisplay(15))
                                                    .foregroundStyle(p.foreground)
                                                Text(entry.map { "\($0.partOfSpeech.displayValue)  •  \($0.phonetic)" } ?? "Search again for word details")
                                                    .font(.lexiconBody(10.5).italic())
                                                    .foregroundStyle(p.mutedForeground)
                                            }
                                            Spacer()
                                            Image(systemName: "chevron.right")
                                                .font(.system(size: 12))
                                                .foregroundStyle(p.mutedForeground)
                                        }
                                        .padding(.horizontal, 14)
                                        .padding(.vertical, 10)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                        .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(p.border, lineWidth: 1))
                        .padding(.horizontal, 16)
                    }
                }

                // 4 Search Filters
                VStack(spacing: 8) {
                    BotanicalSectionTitle(title: "Search Filters", actionLabel: nil)
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 7), count: dynamicTypeSize.isAccessibilitySize ? 2 : 4), spacing: 7) {
                        filterTile("globe", "Language", vm.filterLanguage, key: "language", p: p)
                        filterTile("book", "Part of Speech", vm.filterPos, key: "pos", p: p)
                        filterTile("chart.bar", "Difficulty", vm.filterDifficulty, key: "difficulty", p: p)
                        filterTile("star", "Sort By", vm.filterSort, key: "sort", p: p)
                    }.padding(.horizontal, 16)
                }

                CountrysideQuoteBanner(
                    quote: "A word is a doorway to a bigger world.",
                    attribution: "Lexora",
                    illustrationBase: "ill-banner-bridge"
                )
                .padding(.horizontal, 16)
            }
            .padding(.bottom, 16)
        }
    }

    private func filterTile(_ icon: String, _ title: String, _ value: String, key: String, p: LexiconPalette) -> some View {
        Menu {
            ForEach(vm.searchFilterOptions(key), id: \.self) { option in
                Button {
                    vm.selectSearchFilter(key, value: option)
                } label: {
                    if option == value {
                        Label(option, systemImage: "checkmark")
                    } else {
                        Text(option)
                    }
                }
            }
        } label: {
            VStack(spacing: 3) {
                Image(systemName: icon)
                    .font(.system(size: 14))
                    .foregroundStyle(p.primary)
                Text(title)
                    .font(.lexiconBody(10.5))
                    .foregroundStyle(p.mutedForeground)
                    .multilineTextAlignment(.center)
                Text("\(value) ⌄")
                    .font(.lexiconBody(10.5, weight: .medium))
                    .foregroundStyle(p.foreground)
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity, minHeight: 65)
            .padding(.vertical, 3)
            .background(isDark ? p.card : Color(hex: "FFF8EA").opacity(0.17))
            .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 13, style: .continuous).stroke(p.border, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}
