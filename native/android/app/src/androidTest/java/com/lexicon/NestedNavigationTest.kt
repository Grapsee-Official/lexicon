package com.lexicon

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconData
import com.lexicon.data.LexiconViewModel
import com.lexicon.ui.screens.RootScreen
import com.lexicon.ui.theme.LexiconTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NestedNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun wordSectionAndPassageReturnToExactParent() {
        val vm = LexiconViewModel()
        val entry = LexiconData.serendipityEntry
        vm.openWord(entry)
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        compose.onNodeWithTag("word-profile-scroll")
            .performScrollToNode(hasTestTag("word-section:Synonyms"))
        compose.onNodeWithTag("word-section:Synonyms").performClick()
        compose.onNodeWithTag("child:WORD_SECTION").assertIsDisplayed()
        val first = entry.synonyms.first { it.isNotBlank() }
        compose.onNodeWithTag("child:WORD_SECTION")
            .performScrollToNode(hasTestTag("child-action:" + first))
        compose.onNodeWithTag("child-action:" + first).performClick()
        compose.onNodeWithTag("child:WORD_PASSAGE").assertIsDisplayed()
        compose.runOnIdle { assertEquals(ChildPage(ChildKind.WORD_PASSAGE, "Synonyms", 0), vm.uiState.value.childPage) }
        compose.onNodeWithTag("child:WORD_PASSAGE").performScrollToNode(hasTestTag("reading-back"))
        compose.onNodeWithTag("reading-back").performClick()
        compose.onNodeWithTag("child:WORD_SECTION").assertIsDisplayed()
        compose.onNodeWithTag("child:WORD_SECTION").performScrollToNode(hasTestTag("reading-back"))
        compose.onNodeWithTag("reading-back").performClick()
        compose.onNodeWithTag("word-profile-scroll").assertIsDisplayed()
        compose.runOnIdle {
            assertNull(vm.uiState.value.childPage)
            assertEquals(entry.id, vm.uiState.value.detailWord.id)
        }
    }

    @Test
    fun wordNoteEditorSavesRealNoteAndReturnsToWordActions() {
        val vm = LexiconViewModel()
        vm.openWord(LexiconData.serendipityEntry)
        compose.setContent { LexiconTheme(darkTheme = true) { RootScreen(vm) } }
        compose.onNodeWithTag("word-profile-scroll").performScrollToNode(hasTestTag("word-keep"))
        compose.onNodeWithTag("word-keep").performClick()
        compose.onNodeWithTag("child:WORD_ACTIONS").performScrollToNode(hasTestTag("child-action:Write a word note"))
        compose.onNodeWithTag("child-action:Write a word note").performClick()
        compose.onNodeWithTag("child:NEW_NOTE").performScrollToNode(hasTestTag("child-editor-title"))
        compose.onNodeWithTag("child-editor-title").performTextReplacement("Countryside regression note")
        compose.onNodeWithTag("child:NEW_NOTE").performScrollToNode(hasTestTag("child-editor-body"))
        compose.onNodeWithTag("child-editor-body").performTextReplacement("A real saved passage.")
        compose.onNodeWithTag("child:NEW_NOTE").performScrollToNode(hasTestTag("child-editor-save"))
        compose.onNodeWithTag("child-editor-save").performClick()
        compose.onNodeWithTag("child:NOTE").assertIsDisplayed()
        compose.runOnIdle {
            val note = vm.uiState.value.notes.first()
            assertEquals("Countryside regression note", note.title)
            assertEquals("A real saved passage.", note.body)
            assertEquals(note.id, vm.uiState.value.childPage?.key)
        }
        compose.onNodeWithTag("child:NOTE").performScrollToNode(hasTestTag("reading-back"))
        compose.onNodeWithTag("reading-back").performClick()
        compose.onNodeWithTag("child:WORD_ACTIONS").assertIsDisplayed()
    }

    @Test
    fun studioResultAndBilingualNoteUseExactEntryAndReturn() {
        val vm = LexiconViewModel()
        val word = LexiconData.serendipityEntry
        val expected = LexiconData.translationsFor(word).first { it.code == "fr" }
        vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = word.word))
        compose.setContent { LexiconTheme(darkTheme = false) { RootScreen(vm) } }
        val studio = compose.onNodeWithTag("child:TRANSLATION_STUDIO")
        studio.performScrollToNode(hasTestTag("studio-translate"))
        compose.onNodeWithTag("studio-translate").performClick()
        val resultTag = "studio-result:" + word.id + ":" + expected.code
        studio.performScrollToNode(hasTestTag(resultTag))
        compose.onNodeWithTag(resultTag).performClick()
        compose.runOnIdle { assertEquals(expected.identity, vm.uiState.value.childPage?.key) }
        val result = compose.onNodeWithTag("child:TRANSLATION")
        result.performScrollToNode(hasTestTag("translation-save"))
        compose.onNodeWithTag("translation-save").performClick()
        compose.runOnIdle {
            val note = vm.uiState.value.notes.first()
            assertEquals(com.lexicon.data.bilingualNoteBody(word, expected), note.body)
            assertEquals(ChildKind.NOTE, vm.uiState.value.childPage?.kind)
        }
        compose.onNodeWithTag("child:NOTE").performScrollToNode(hasTestTag("reading-back"))
        compose.onNodeWithTag("reading-back").performClick()
        result.assertIsDisplayed()
        result.performScrollToNode(hasTestTag("reading-back"))
        compose.onNodeWithTag("reading-back").performClick()
        studio.performScrollToNode(hasTestTag(resultTag))
        compose.onNodeWithTag(resultTag).assertIsDisplayed()
    }

}
