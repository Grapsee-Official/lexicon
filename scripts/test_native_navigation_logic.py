#!/usr/bin/env python3
"""Compile the production Swift navigation methods with platform stubs.
This verifies state transitions on Linux/macOS; it does not render native UI.
Run: python3 scripts/test_native_navigation_logic.py
"""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
source = (root / "native/ios/Lexicon/Data/LexiconViewModel.swift").read_text()
models = (root / "native/ios/Lexicon/Models/LexiconModels.swift").read_text()
context = source[source.index("    private struct ReadingContext"):source.index("    @Published var childPage")]
navigation = source[source.index("    private func readingContext()"):source.index("    func openCategory(")]

harness = '''
import Foundation
func word(_ id: String) -> WordEntry {
    WordEntry(id: id, word: id, phonetic: "", partOfSpeech: .noun,
              definitions: [], etymology: "", synonyms: [], antonyms: [],
              examples: [], language: "English")
}
enum LexiconData { static func featuredWord() -> WordEntry { word("daily") } }
final class NavigationHarness {
    var activeTab: LexiconTab = .home
    var route: ScreenRoute = .home
    var routeHistory: [ScreenRoute] = []
    var childPage: ChildPage? = nil
    var pageId = UUID()
    var readingAnchors: [UUID: String] = [:]
    var browse = BrowseState()
    var detailWord = word("initial")
    var selectedWord: WordEntry? = nil
    var detailExpanded36 = false
    var searchOpen = false
    var menuOpen = false
    var libraryOpen = false
    var libraryArticleId: String? = nil
    var searchQuery = "initial"
    var discoveryDraft = ""
    var selectedCategoryId = "vocabulary"
    var collectionFilter = "All"
    var searchScopeTab = "All"
    var filterLanguage = "All Languages"
    var filterPos = "All Types"
    var filterDifficulty = "Any Level"
    var filterSort = "Relevance"
    var recentlyViewedIds: [String] = []
    let viewedKey = "lexicon.navigation.harness.viewed"
    func closeLibrary() { libraryOpen = false; libraryArticleId = nil }
'''
tests = '''
let vm = NavigationHarness()
func require(_ condition: @autoclosure () -> Bool, _ message: String) {
    if !condition() { fatalError(message) }
}
func page(_ kind: ChildKind, _ key: String = "", _ index: Int = 0) -> ChildPage {
    ChildPage(kind: kind, key: key, index: index)
}
vm.setActiveTab(.search)
vm.discoveryDraft = "search draft"
vm.searchScopeTab = "Meanings"
vm.filterLanguage = "English"
vm.filterPos = "Noun"
vm.filterDifficulty = "Advanced"
vm.filterSort = "Alphabetical"
vm.navigate(to: .searchResults, word: word("alpha"), query: "alpha")
let resultId = vm.pageId
vm.openChild(page(.wordSection, "Synonyms"))
let sectionId = vm.pageId
vm.rememberReadingAnchor("second-row", for: sectionId)
vm.openChild(page(.wordPassage, "Synonyms", 2))
let passageId = vm.pageId
require(Set([resultId, sectionId, passageId]).count == 3, "unique visit identities")
vm.navigate(to: .wordDetail, word: word("beta"))
vm.navigateBack()
require(vm.childPage == page(.wordPassage, "Synonyms", 2) && vm.detailWord.id == "alpha" && vm.pageId == passageId, "passage and word restored")
vm.navigateBack()
require(vm.childPage == page(.wordSection, "Synonyms") && vm.pageId == sectionId && vm.readingAnchor(for: sectionId) == "second-row", "section and anchor restored")
vm.navigateBack()
require(vm.route == .searchResults && vm.childPage == nil && vm.searchQuery == "alpha" && vm.pageId == resultId && vm.readingAnchor(for: sectionId) == nil, "search result restored and popped anchor evicted")
vm.navigateBack()
require(vm.route == .searchDiscovery && vm.activeTab == .search && vm.discoveryDraft == "search draft", "search parent restored")
require(vm.searchScopeTab == "Meanings" && vm.filterLanguage == "English" && vm.filterPos == "Noun" && vm.filterDifficulty == "Advanced" && vm.filterSort == "Alphabetical", "filters restored")
print("PASS search → result → section → passage → another word → full back path")
vm.setActiveTab(.collections)
vm.browse.collectionQuery = "saved"
vm.browse.collectionShowAll = true
vm.openChild(page(.collection, "Favorites"))
vm.navigate(to: .wordDetail, word: word("gamma"))
vm.openChild(page(.wordSection, "Meanings"))
vm.navigateBack(); vm.navigateBack()
require(vm.childPage == page(.collection, "Favorites") && vm.activeTab == .collections, "collection restored")
vm.navigateBack()
require(vm.browse.collectionQuery == "saved" && vm.browse.collectionShowAll, "collection browsing restored")
print("PASS collections → favorites → word → meanings → back")
let journeys: [[ChildPage]] = [
    [page(.note,"n"), page(.noteEditor,"n")],
    [page(.studyList,"s"), page(.practice,"s")],
    [page(.template,"t"), page(.templateDraft,"t"), page(.note,"new")],
    [page(.languages), page(.language,"fr"), page(.translation,"fr")],
    [page(.idiom,"i"), page(.idiomPassage,"i",1), page(.note,"n")],
    [page(.history), page(.wordSection,"Meanings"), page(.wordPassage,"Meanings",0)]
]
for chain in journeys {
    vm.setActiveTab(.collections)
    for child in chain { vm.openChild(child) }
    let count = vm.routeHistory.count
    vm.openChild(chain.last!)
    require(vm.routeHistory.count == count, "duplicate child pushed")
    for child in chain.reversed() {
        require(vm.childPage == child, "incorrect nested child")
        vm.navigateBack()
    }
    require(vm.childPage == nil && vm.route == .collections && vm.routeHistory.isEmpty, "incorrect root")
}
print("PASS six additional nested journeys and duplicate suppression")
vm.setActiveTab(.dictionary)
for i in 0..<32 { vm.openChild(page(.wordPassage, "Meaning", i)) }
for i in (0..<32).reversed() {
    require(vm.childPage?.index == i, "deep stack lost")
    vm.navigateBack()
}
require(vm.routeHistory.isEmpty && vm.childPage == nil && vm.route == .dictionaryHome, "deep stack root")
vm.openChild(page(.history))
vm.setActiveTab(.home)
require(vm.routeHistory.isEmpty && vm.childPage == nil && vm.route == .home, "tab reset")
vm.navigate(to: .wordOfTheDay)
require(vm.detailWord.id == "daily", "featured word")
vm.navigateBack()
require(vm.route == .home, "daily parent")
print("PASS 32-level stack, tab reset, daily word navigation")
let study = StudyListItem(id: "list", title: "Words", totalWords: 2, completedWords: 2, thumbnail: "art", wordIds: ["a", "b"])
let added = study.appendingWord("c")
require(added.wordIds == ["a", "b", "c"] && added.totalWords == 3 && added.completedWords == 2 && added.percentComplete == 66, "study list append preserves progress")
require(added.appendingWord("c") == added && added.appendingWord("  ") == added, "duplicate and blank IDs rejected")
print("PASS study list membership")
UserDefaults.standard.removeObject(forKey: vm.viewedKey)
'''
with tempfile.TemporaryDirectory(prefix="lexicon-navigation-") as directory:
    main = Path(directory) / "main.swift"
    main.write_text(models + "\n" + harness + context + navigation + "}\n" + tests)
    binary = Path(directory) / "navigation-test"
    subprocess.run(["swiftc", str(main), "-o", str(binary)], check=True)
    subprocess.run([str(binary)], check=True)
