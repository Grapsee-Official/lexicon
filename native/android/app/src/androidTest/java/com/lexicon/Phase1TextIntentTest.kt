package com.lexicon

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lexicon.data.ChildKind
import com.lexicon.data.LexiconViewModel
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Controlled instrumentation host, not evidence about any third-party app. */
@RunWith(AndroidJUnit4::class)
class Phase1TextIntentTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private fun selected(text: String, readOnly: Boolean) =
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_PROCESS_TEXT
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, text)
            putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, readOnly)
        }
    private fun assertStudio(activity: MainActivity, expected: String, index: Int) {
        val page = ViewModelProvider(activity)[LexiconViewModel::class.java].uiState.value.childPage
        assertEquals(ChildKind.TRANSLATION_STUDIO, page?.kind)
        assertEquals(expected, page?.key)
        assertEquals(index, page?.index)
    }

    @Test fun nativeFiltersResolveForSelectionAndShare() {
        for (action in listOf(Intent.ACTION_PROCESS_TEXT, Intent.ACTION_SEND)) {
            val probe = Intent(action).setType("text/plain").setPackage(context.packageName)
            assertTrue(context.packageManager.queryIntentActivities(probe, 0)
                .any { it.activityInfo.name == MainActivity::class.java.name })
        }
    }

    @Test fun writableSelectionReturnsOnlyExplicitReplacement() {
        ActivityScenario.launchActivityForResult<MainActivity>(selected("A Bengali book", false)).use { scenario ->
            scenario.onActivity {
                assertStudio(it, "A Bengali book", 5)
                assertTrue(it.hasOriginalTextCaller())
                assertFalse(it.canReplaceOriginalSelection("different text"))
                assertFalse(it.replaceOriginalSelection("A Bengali book", " "))
                assertTrue(it.replaceOriginalSelection("A Bengali book", "একটি বাংলা বই"))
            }
            val result = scenario.result
            assertEquals(Activity.RESULT_OK, result.resultCode)
            assertEquals("একটি বাংলা বই", result.resultData?.getStringExtra(Intent.EXTRA_PROCESS_TEXT))
        }
    }

    @Test fun readOnlySelectionCanReturnButCannotReplace() {
        ActivityScenario.launchActivityForResult<MainActivity>(selected("বাংলা", true)).use { scenario ->
            scenario.onActivity {
                assertStudio(it, "বাংলা", 5)
                assertTrue(it.hasOriginalTextCaller())
                assertFalse(it.replaceOriginalSelection("বাংলা", "Bengali"))
                assertTrue(it.returnToTextCaller())
            }
            assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
        }
    }

    @Test fun longSelectionDoesNotSplitSurrogatesOrAllowReplacement() {
        val original = "a".repeat(4095) + "🌿" + "tail"
        ActivityScenario.launchActivityForResult<MainActivity>(selected(original, false)).use { scenario ->
            scenario.onActivity {
                assertStudio(it, "a".repeat(4095), 5)
                val page = ViewModelProvider(it)[LexiconViewModel::class.java].uiState.value.childPage
                assertTrue(page?.inputTruncated == true)
                assertFalse(it.canReplaceOriginalSelection(original))
                assertTrue(it.returnToTextCaller())
            }
            assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
        }
    }

    @Test fun textShareRoutesWithoutGrantingReplacement() {
        val share = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "  日本語  ")
        }
        ActivityScenario.launch<MainActivity>(share).use { scenario ->
            scenario.onActivity {
                assertStudio(it, "日本語", 6)
                assertFalse(it.hasOriginalTextCaller())
                assertFalse(it.canReplaceOriginalSelection("日本語"))
            }
        }
    }
}
