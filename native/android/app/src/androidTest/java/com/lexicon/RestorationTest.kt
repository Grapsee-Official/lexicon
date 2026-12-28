package com.lexicon

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.LexiconData
import com.lexicon.data.ScreenRoute
import com.lexicon.ui.screens.RootScreen
import com.lexicon.ui.theme.LexiconTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import com.lexicon.ui.screens.TranslationHistoryItem
import com.lexicon.ui.screens.recordTranslationHistory
import com.lexicon.ui.screens.readTranslationHistory
import com.lexicon.ui.screens.writeTranslationHistory
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RestorationTest {
    @Test fun templateDraftKeepsPromptAndDistinctWords() {
        val vm = LexiconViewModel()
        val template = vm.createCustomTemplate("Field notes", "Describe a walk.",
            com.lexicon.data.TemplateCategory.WRITING, "meadow, Meadow;rain")
        assertEquals(listOf("meadow", "rain"), template.sampleWords)
        vm.openChild(ChildPage(ChildKind.TEMPLATE, template.id))
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        compose.onNodeWithText("Write from template").performScrollTo().performClick()
        compose.onNodeWithTag("child-editor-body").assertTextContains("Describe a walk.\n\n• meadow\n• rain")
        compose.onNodeWithTag("child-editor-body").performTextReplacement("A walk after rain")
        compose.onNodeWithTag("child-editor-save").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("A walk after rain", vm.uiState.value.notes.first().body)
            assertEquals(template, vm.uiState.value.templates.first { it.id == template.id })
        }
    }

    @Test fun linkedPassageOpensReadableSearchableNote() {
        val base = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val file = "passage_" + System.nanoTime()
        val store = base.getSharedPreferences(file, 0)
        val context = object : android.content.ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int) =
                if (name == "translation_history") store else super.getSharedPreferences(name, mode)
        }
        try {
            val vm = LexiconViewModel()
            val raw = "**Wild rose**\nA *quiet* <u>garden</u>"
            val note = vm.addNote(com.lexicon.data.NoteCategory.PERSONAL, "Field journal", raw)
            writeTranslationHistory(store, listOf(TranslationHistoryItem(note.id, "Rose", "passage",
                "French", "Rose", System.currentTimeMillis(), "English", "Passage", true)))
            vm.openChild(ChildPage(ChildKind.HISTORY, index = 2))
            compose.setContent {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides context) {
                    LexiconTheme(darkTheme = true) { RootScreen(vm) }
                }
            }
            compose.onNodeWithContentDescription("More activity types").performClick()
            compose.onNodeWithText("Translations").performClick()
            compose.onNodeWithText("Open record").performScrollTo().performClick()
            compose.onNodeWithText("Wild rose\nA quiet garden").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Find in note").performClick()
            compose.onNodeWithContentDescription("Search this note").performTextReplacement("GARDEN")
            compose.onNodeWithText("A quiet garden").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Close find").performClick()
            compose.onNodeWithContentDescription("Show original text").performClick()
            compose.onNodeWithText(raw).performScrollTo().assertIsDisplayed()
        } finally {
            base.deleteSharedPreferences(file)
        }
    }

    @Test fun archiveLoadsNextPageAndFiltersBeyondFirstTwelve() {
        val base = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val file = "archive_page_" + System.nanoTime()
        val store = base.getSharedPreferences(file, 0)
        val context = object : android.content.ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int) =
                if (name == "translation_history") store else super.getSharedPreferences(name, mode)
        }
        try {
            writeTranslationHistory(store, (1..13).map {
                TranslationHistoryItem("id$it", "Entry $it", "fr", "French", "Mot $it", 100L - it)
            })
            val vm = LexiconViewModel()
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 4))
            compose.setContent {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides context) {
                    LexiconTheme(darkTheme = true) { RootScreen(vm) }
                }
            }
            compose.onNodeWithText("Entry 13").assertDoesNotExist()
            compose.onNodeWithText("Show next 1").performScrollTo().performClick()
            compose.onNodeWithText("Entry 13").performScrollTo().performClick()
            compose.onNodeWithText("Copy record").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Search the archive").performScrollTo().performTextReplacement("Mot 13")
            compose.onNodeWithText("Entry 13").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Entry 1").assertDoesNotExist()
        } finally {
            base.deleteSharedPreferences(file)
        }
    }

    @Test fun privateTranslationsAndSavedRecordsSurviveArchiveRotation() {
        val base = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "test_archive_" + System.nanoTime()
        val files = mutableSetOf<String>()
        val context = object : android.content.ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int): android.content.SharedPreferences {
                files.add(prefix + name)
                return base.getSharedPreferences(prefix + name, mode)
            }
        }
        try {
            val archive = context.getSharedPreferences("translation_history", 0)
            val prefs = com.lexicon.data.LexiconPrefs(context)
            val item = TranslationHistoryItem("rose", "rose", "fr", "French", "rose", 200L)
            prefs.saveHistoryPreferences(true, false)
            recordTranslationHistory(context, item)
            assertTrue(readTranslationHistory(archive).isEmpty())
            val kept = (1..100).map { item.copy(wordId = "saved$it", saved = true) }
            writeTranslationHistory(archive, kept)
            recordTranslationHistory(context, item.copy(saved = true), explicit = true)
            assertEquals(101, readTranslationHistory(archive).size)
            prefs.saveHistoryPreferences(true, true)
            recordTranslationHistory(context, item.copy(wordId = "recent"))
            val loaded = readTranslationHistory(archive)
            assertEquals(102, loaded.size)
            assertTrue(loaded.containsAll(kept))
        } finally {
            files.forEach { base.deleteSharedPreferences(it) }
        }
    }

    @Test fun manageHistoryFiltersRecordsAndCancelsRemoval() {
        val vm = LexiconViewModel()
        vm.addRecentSearch("hawthorn")
        vm.addRecentSearch("bluebell")
        vm.openChild(ChildPage(ChildKind.HISTORY, index = 2))
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        compose.onNodeWithContentDescription("Find in history").performTextReplacement("thorn")
        compose.onNodeWithText("bluebell").assertDoesNotExist()
        compose.onNodeWithText("hawthorn").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Forget activity").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertTrue("hawthorn" in vm.uiState.value.recentSearches) }
        compose.onNodeWithContentDescription("More activity types").performScrollTo().performClick()
        compose.onNodeWithText("Notes").performClick()
        compose.onNodeWithText("No matching notes.").performScrollTo().assertIsDisplayed()
    }

    @Test fun searchBuildLibrariesAndExpandVersion() {
        val vm = LexiconViewModel()
        vm.openSettingsPage(20)
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        compose.onNodeWithContentDescription("Search libraries").performTextReplacement("language-id:")
        compose.onNodeWithText("language-id").performScrollTo().performClick()
        compose.onNodeWithText("Copy dependency").performScrollTo().assertIsDisplayed()
    }

    @get:Rule val compose = createComposeRule()

    @Test fun nightDictionaryOpensTheFeaturedEntry() {
        val vm = LexiconViewModel()
        vm.setDarkMode(true)
        vm.navigate(ScreenRoute.DICTIONARY_HOME)
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        val word = LexiconData.featuredWord()
        compose.onNode(androidx.compose.ui.test.hasText("Word of the Day") and
            androidx.compose.ui.test.hasText(word.word)).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(ScreenRoute.WORD_OF_THE_DAY, vm.uiState.value.route)
            assertEquals(word.id, vm.uiState.value.detailWord.id)
        }
        compose.onNodeWithContentDescription("Pronounce").assertIsDisplayed()
    }

    @Test fun previousDailyWordKeepsItsOwnBookmarkAndReturnsToToday() {
        val vm = LexiconViewModel()
        vm.setDarkMode(true)
        vm.navigate(ScreenRoute.WORD_OF_THE_DAY)
        val today = vm.uiState.value.detailWord
        val yesterday = LexiconData.featuredWord(-1)
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        compose.onNodeWithTag("daily-archive").performClick()
        compose.onNodeWithTag("daily-choice-0").assertIsSelected()
        compose.onNodeWithTag("daily-choice-1").performClick()
        compose.onNodeWithContentDescription("Bookmark").performClick()
        compose.runOnIdle {
            assertEquals(yesterday.id, vm.uiState.value.detailWord.id)
            assertEquals(listOf(yesterday.id), vm.uiState.value.savedWordIds)
        }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Bookmark").assertIsDisplayed()
        compose.runOnIdle { assertEquals(today.id, vm.uiState.value.detailWord.id) }
    }

    @Test fun dailyOriginOpensTheSameWordAndRetainsItsParent() {
        val vm = LexiconViewModel()
        vm.navigate(ScreenRoute.WORD_OF_THE_DAY)
        val word = vm.uiState.value.detailWord
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithTag("word-section:Etymology").performScrollTo().performClick()
        compose.onNodeWithTag("child:WORD_SECTION").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(ChildPage(ChildKind.WORD_SECTION, "Etymology"), vm.uiState.value.childPage)
            assertEquals(word.id, vm.uiState.value.detailWord.id)
            vm.navigateBack()
        }
        compose.onNodeWithTag("word-section:Etymology").assertIsDisplayed()
        compose.runOnIdle { assertEquals(ScreenRoute.WORD_OF_THE_DAY, vm.uiState.value.route) }
    }

    @Test fun dictionaryBookmarkIsIndependentOfOpeningTheEntry() {
        val vm = LexiconViewModel()
        vm.setDarkMode(true)
        vm.navigate(ScreenRoute.DICTIONARY_HOME)
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        val word = LexiconData.featuredWord()
        compose.onNodeWithContentDescription("Bookmark ${word.word}").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(word.id in vm.uiState.value.savedWordIds)
            assertEquals(ScreenRoute.DICTIONARY_HOME, vm.uiState.value.route)
        }
        compose.onNodeWithContentDescription("Remove bookmark for ${word.word}").performClick()
        compose.runOnIdle { assertTrue(word.id !in vm.uiState.value.savedWordIds) }
        compose.onNodeWithText("Bookmarks").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(ChildKind.COLLECTION, vm.uiState.value.childPage?.kind) }
    }

    @Test fun dictionarySuggestionsCanBeClearedAndRestoredWithoutClearingHistory() {
        val vm = LexiconViewModel()
        vm.navigate(ScreenRoute.DICTIONARY_HOME)
        vm.addRecentSearch("solitude")
        val before = vm.uiState.value
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithContentDescription("Word suggestions").performClick()
        compose.onNodeWithText("Clear suggestions").performClick()
        compose.runOnIdle {
            assertTrue(vm.uiState.value.popularSearches.isEmpty())
            assertEquals(before.recentSearches, vm.uiState.value.recentSearches)
        }
        compose.onNodeWithText("Restore suggestions").performClick()
        compose.runOnIdle { assertEquals(before.popularSearches, vm.uiState.value.popularSearches) }
    }

    @Test fun dictionaryFiltersChangeResultsAndResetInPlace() {
        val vm = LexiconViewModel()
        vm.navigate(ScreenRoute.DICTIONARY_HOME)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithContentDescription("Search for a word...").performTextReplacement("solitude")
        compose.onNodeWithText("Solitude").assertIsDisplayed()
        compose.onNodeWithContentDescription("Search filters").performClick()
        compose.onNodeWithText("Part of speech").performClick()
        compose.onNodeWithText("verb").performScrollTo().performClick()
        compose.onNodeWithText("Solitude").assertDoesNotExist()
        compose.onNodeWithContentDescription("Reset filters").performClick()
        compose.onNodeWithText("Solitude").assertIsDisplayed()
        compose.runOnIdle { assertEquals("solitude", vm.uiState.value.browse.dictionaryDraft) }
    }

    @Test fun nightSettingsDoesNotAnnounceExploreAsSelected() {
        val vm = LexiconViewModel()
        vm.setDarkMode(true)
        vm.openSettingsPage(0)
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        compose.onNodeWithText("Explore").assertIsNotSelected()
        compose.onNodeWithText("Dark").assertIsSelected()
    }

    @Test fun darkModeKeepsTheCurrentPageAndSelectedTab() {
        val vm = LexiconViewModel()
        vm.setDarkMode(true)
        vm.setActiveTab(com.lexicon.data.TabKey.COLLECTIONS)
        compose.setContent {
            val state = vm.uiState.collectAsState().value
            LexiconTheme(darkTheme = state.isDark) { RootScreen(vm) }
        }
        val tab = compose.onNode(androidx.compose.ui.test.hasText("Collections") and
            androidx.compose.ui.test.hasClickAction())
        tab.assertIsSelected()
        val query = compose.onNode(androidx.compose.ui.test.hasSetTextAction())
        query.performTextReplacement("garden")
        compose.onNodeWithContentDescription("Use light theme").performClick()
        query.assertTextContains("garden")
        compose.onNodeWithContentDescription("Use dark theme").performClick()
        query.assertTextContains("garden")
        compose.runOnIdle {
            assertTrue(vm.uiState.value.isDark)
            assertEquals(ScreenRoute.COLLECTIONS, vm.uiState.value.route)
        }
        compose.onNodeWithContentDescription("Search").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Search for a word...").assertIsDisplayed()
        tab.performClick().assertIsSelected()
        query.assertTextContains("garden")
    }

    @Test fun searchOpensMatchingWordAndRestoresDraft() {
        val vm = LexiconViewModel()
        vm.navigate(ScreenRoute.DICTIONARY_HOME)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        val search = compose.onNodeWithContentDescription("Search for a word...")
        search.performTextReplacement("solitude")
        compose.onNodeWithText("Solitude").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(ScreenRoute.WORD_DETAIL, vm.uiState.value.route)
            assertEquals("solitude", vm.uiState.value.detailWord.word.lowercase())
        }
        compose.onNodeWithContentDescription("Bookmark").performClick()
        compose.onNodeWithContentDescription("Remove bookmark").assertIsDisplayed()
        compose.runOnIdle { assertTrue(vm.uiState.value.detailWord.id in vm.uiState.value.savedWordIds) }
        compose.onNodeWithContentDescription("Back").performClick()
        search.assertTextContains("solitude")
        compose.runOnIdle { assertEquals(ScreenRoute.DICTIONARY_HOME, vm.uiState.value.route) }
    }

    @Test fun listFilterAndMenuActOnTheSelectedList() {
        val vm = LexiconViewModel()
        vm.navigate(ScreenRoute.STUDY_LISTS)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        val search = compose.onNodeWithContentDescription("Search your study lists...")
        search.performTextReplacement("not a list")
        compose.onNodeWithText("No study lists match.").performScrollTo().assertIsDisplayed()
        search.performScrollTo().performTextReplacement("Exam")
        compose.onNodeWithText("Daily Vocabulary").assertDoesNotExist()
        compose.onNodeWithContentDescription("Options for Exam Preparation").performScrollTo().performClick()
        compose.onNodeWithText("Study list details").performClick()
        compose.runOnIdle { assertEquals("sl2", vm.uiState.value.childPage?.key) }
        compose.onNodeWithContentDescription("Back").performClick()
        search.assertTextContains("Exam")
    }

    @Test fun loadingAndFilteringPopulatedBookmarksKeepsRowsUsable() {
        val vm = LexiconViewModel()
        val word = LexiconData.serendipityEntry
        vm.toggleSave(word.id)
        vm.openChild(ChildPage(ChildKind.COLLECTION, "Bookmarks"))
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.waitUntil(5000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText(word.word))
                .fetchSemanticsNodes().isNotEmpty()
        }
        val search = compose.onNodeWithContentDescription("Search this collection…")
        search.performTextReplacement("no-such-word")
        compose.onNodeWithText("No matching entries.").performScrollTo().assertIsDisplayed()
        search.performScrollTo().performTextReplacement("seren")
        compose.onNodeWithText(word.word).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(ScreenRoute.WORD_DETAIL, vm.uiState.value.route)
            assertEquals(word.id, vm.uiState.value.detailWord.id)
        }
        compose.onNodeWithContentDescription("Back").performClick()
        search.assertTextContains("seren")
    }

    @Test fun translationsFilterAndRetainTheSelectedEntry() {
        val vm = LexiconViewModel()
        val word = LexiconData.serendipityEntry
        val french = vm.translationsFor(word).first { it.code == "fr" }
        vm.openWordExpanded(word)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        val filter = compose.onNodeWithContentDescription("Find a language or translation")
        filter.performTextReplacement("no-such-language")
        compose.onNodeWithText("No translations match your search.").assertIsDisplayed()
        filter.performTextReplacement("French")
        compose.waitUntil(5000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText(french.translated))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(french.translated).performClick()
        compose.runOnIdle { assertEquals(french.identity, vm.uiState.value.childPage?.key) }
        compose.runOnIdle { vm.navigateBack() }
        filter.assertTextContains("French")
    }

    @Test fun categoryDirectoryReturnsFromSelectedCategory() {
        val vm = LexiconViewModel()
        vm.navigate(ScreenRoute.CATEGORY_DIRECTORY)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithText("Vocabulary").performClick()
        compose.onNodeWithText("Words to discover").assertIsDisplayed()
        compose.onNodeWithText("serendipity").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Categories").assertIsDisplayed()
    }

    @Test fun templateStarDoesNotOpenTheTemplate() {
        val vm = LexiconViewModel()
        vm.navigate(ScreenRoute.QUICK_TEMPLATES)
        val first = vm.uiState.value.templates.first()
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithContentDescription("Star " + first.title).performClick()
        compose.onNodeWithContentDescription("Unstar " + first.title).assertIsDisplayed()
        compose.runOnIdle { assertEquals(null, vm.uiState.value.childPage) }
        compose.onNodeWithText(first.title).performClick()
        compose.runOnIdle { assertEquals(ChildPage(ChildKind.TEMPLATE, first.id), vm.uiState.value.childPage) }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(8000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun selectedTextFollowsTheEditedWordAndClearsOldResults() {
        val vm = LexiconViewModel()
        val word = LexiconData.serendipityEntry
        vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, word.word, 5))
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        waitForText(word.definitions.first())
        val input = compose.onNodeWithTag("companion-input")
        input.performTextReplacement("solitude")
        val next = vm.translationEntries("solitude").first()
        waitForText(next.definitions.first())
        compose.onNodeWithText(word.definitions.first()).assertDoesNotExist()
        input.performTextReplacement("")
        compose.onNodeWithText(next.definitions.first()).assertDoesNotExist()
        compose.onNodeWithText("Enter a word to see its meanings, examples and translations.").assertIsDisplayed()
    }

    @Test fun selectedTextFiltersTranslationsAndOpensWordTools() {
        val vm = LexiconViewModel()
        val word = LexiconData.serendipityEntry
        val translations = vm.translationsFor(word)
        vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, word.word, 5))
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithTag("studio-language:To").performClick()
        compose.onNodeWithTag("option-filter").performTextReplacement("fren")
        compose.onNodeWithText("French").performClick()
        val french = translations.first { it.code == "fr" }
        waitForText(french.translated)
        compose.onNodeWithText(translations.first { it.code == "de" }.translated).assertDoesNotExist()
        compose.onNodeWithContentDescription("More word tools").performClick()
        compose.onNodeWithText("Pronunciation").performClick()
        compose.onNodeWithText("Speak this word").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Selection options").performScrollTo().performClick()
        compose.onNodeWithText("Add context").performClick()
        compose.onNodeWithText("Context to include in Notes").performScrollTo().assertIsDisplayed()
    }

    @Test fun draftEditorTracksChangesAndRestoresThePreviousText() {
        val vm = LexiconViewModel()
        vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR))
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        val input = compose.onNodeWithTag("draft-body")
        compose.onNodeWithTag("draft-title").performTextReplacement("Field notes")
        input.performTextReplacement("A quiet stream")
        compose.onNodeWithText("3 words").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Undo").performClick()
        compose.onNodeWithText("0 words").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Redo").performClick()
        input.assertTextContains("A quiet stream")
        compose.onNodeWithTag("draft-title").assertTextContains("Field notes")
    }

    @Test fun drawerGroupsAndDestinationsAreIndependent() {
        val vm = LexiconViewModel()
        vm.setSidebarOpen(true)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithText("Language tools").performScrollTo().performClick()
        compose.onNodeWithText("Language pairs").assertExists()
        compose.onNodeWithText("Preferences").performScrollTo().performClick()
        compose.onNodeWithText("Language pairs").assertDoesNotExist()
        compose.onNodeWithText("Notifications").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(!vm.uiState.value.menuOpen)
            assertEquals(ChildPage(ChildKind.SETTINGS, index = 6), vm.uiState.value.childPage)
        }
    }

    @Test fun drawerThemeFollowsSystemOnlyWhenSelected() {
        val vm = LexiconViewModel()
        vm.setSidebarOpen(true)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithText("System").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(vm.uiState.value.followsSystemTheme) }
        compose.onNodeWithText("Dark").performScrollTo().performClick()
        compose.runOnIdle {
            vm.updateSystemTheme(false)
            assertTrue(vm.uiState.value.isDark && !vm.uiState.value.followsSystemTheme)
        }
        compose.onNodeWithText("Light").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Close menu").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(!vm.uiState.value.isDark && !vm.uiState.value.menuOpen)
            assertEquals(ScreenRoute.HOME, vm.uiState.value.route)
        }
    }

    @Test fun settingsSearchRestoresFilterAndRevealsAllGroupsWhenCleared() {
        val vm = LexiconViewModel()
        vm.setSidebarOpen(true)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithText("Settings").performScrollTo().performClick()
        compose.onNodeWithText("Backup & restore").assertExists()
        val query = compose.onNodeWithContentDescription("Search settings")
        query.performTextReplacement("font")
        compose.onNodeWithText("Storage").assertDoesNotExist()
        compose.onNodeWithText("Appearance & accessibility").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back").performScrollTo().performClick()
        query.assertTextContains("font")
        query.performTextReplacement("nothing matches this")
        compose.onNodeWithText("No matching settings").assertExists()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Storage").performScrollTo().assertIsDisplayed()
    }

    @Test fun sourceReferenceCreatesANoteLinkedToTheDisplayedWord() {
        val vm = LexiconViewModel()
        val word = LexiconData.serendipityEntry
        vm.openChild(ChildPage(ChildKind.SOURCES), word)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithText("Save as a linked note").performScrollTo().performClick()
        compose.runOnIdle {
            val state = vm.uiState.value
            val note = state.notes.single { it.id == state.childPage?.key }
            assertEquals(listOf(word.id), note.linkedWordIds)
            assertTrue(note.body.contains(word.word))
        }
    }

    @Test fun guidedBuilderOpensTheChosenWord() {
        val vm = LexiconViewModel()
        vm.openChild(ChildPage(ChildKind.WORD_ACTIONS, "Ephemeral", 2))
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithText("ephemerality").performScrollTo().performClick()
        compose.onNodeWithText("The quality of being short-lived.").performScrollTo().assertIsDisplayed()
    }

    @Test fun idiomSearchOpensTheMatchingEntry() {
        val vm = LexiconViewModel()
        vm.navigate(ScreenRoute.SEARCH_DISCOVERY)
        vm.setDiscoveryDraft("moon")
        vm.setSearchScopeTab("Idioms")
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithText("Once in a blue moon").performScrollTo().performClick()
        compose.runOnIdle {
            val match = LexiconData.expressionsMatching("moon", "English").single()
            assertEquals(ChildPage(ChildKind.IDIOM, match.id), vm.uiState.value.childPage)
        }
    }

    @Test fun lanternAtlasLetsReadersChooseAChapterDirectly() {
        val vm = LexiconViewModel()
        vm.openChild(ChildPage(ChildKind.EXPLORE, "editions0"))
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithText("The Crossing").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("bonus1", vm.uiState.value.childPage?.key) }
    }

    @Test fun expressionPracticeChecksBothAnswersAndReturnsToTheEntry() {
        val vm = LexiconViewModel()
        vm.openChild(ChildPage(ChildKind.IDIOM, "moon"))
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        for ((action, answer) in listOf("Study the meaning" to "Very rarely.",
            "Study the usage example" to "We meet once in a blue moon.")) {
            compose.onNodeWithText(action).performScrollTo().performClick()
            compose.onNodeWithText(answer).performScrollTo().performClick()
            compose.onNodeWithText("Return to expression").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(ChildPage(ChildKind.IDIOM, "moon"), vm.uiState.value.childPage) }
        }
    }

    @Test fun categoryBookmarkFilterAndBackPreserveTheSelectedEntry() {
        val vm = LexiconViewModel()
        vm.openCategory("geography")
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        compose.onNodeWithContentDescription("Bookmark archipelago").performClick()
        compose.onNodeWithText("Bookmarks only").performClick()
        compose.onNodeWithText("1 of 6").assertIsDisplayed()
        compose.onNodeWithText("archipelago").performClick()
        compose.runOnIdle {
            assertEquals("subject-archipelago", vm.uiState.value.detailWord.id)
            vm.navigateBack()
        }
        compose.onNodeWithText("1 of 6").assertIsDisplayed()
        compose.onNodeWithContentDescription("Remove bookmark for archipelago").performClick()
        compose.onNodeWithText("Show all words").performClick()
        compose.onNodeWithText("6 of 6").assertIsDisplayed()
    }
}
