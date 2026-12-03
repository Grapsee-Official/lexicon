package com.lexicon

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.lexicon.data.ChildKind
import com.lexicon.data.LexiconViewModel
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** A real native intent round-trip in a controlled emulator host, not third-party evidence. */
@RunWith(AndroidJUnit4::class)
class Phase1TextIntentTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun assertStudio(activity: MainActivity, expected: String, index: Int) {
        val page = ViewModelProvider(activity)[LexiconViewModel::class.java].uiState.value.childPage
        assertEquals(ChildKind.TRANSLATION_STUDIO, page?.kind)
        assertEquals(expected, page?.key)
        assertEquals(index, page?.index)
    }

    private fun withResumedLexora(block: (MainActivity) -> Unit) {
        val deadline = SystemClock.uptimeMillis() + 20000
        while (SystemClock.uptimeMillis() < deadline) {
            var executed = false
            var failure: Throwable? = null
            instrumentation.runOnMainSync {
                val activity = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED).filterIsInstance<MainActivity>().singleOrNull()
                if (activity != null) {
                    executed = true
                    try { block(activity) } catch (error: Throwable) { failure = error }
                }
            }
            failure?.let { throw it }
            if (executed) return
            SystemClock.sleep(100)
        }
        fail("Lexora did not resume after controlled host PROCESS_TEXT launch")
    }

    private fun roundTrip(text: String, readOnly: Boolean, replacement: String? = null,
                          verify: (MainActivity) -> Unit) {
        val intent = Intent(context, Phase1ProcessTextHost::class.java)
        ActivityScenario.launch<Phase1ProcessTextHost>(intent).use { scenario ->
            lateinit var host: Phase1ProcessTextHost
            scenario.onActivity {
                host = it
                it.processSelection(text, readOnly)
            }
            withResumedLexora(verify)
            assertTrue("Original host did not receive Activity result", host.returned.await(15, TimeUnit.SECONDS))
            assertEquals(if (replacement == null) Activity.RESULT_CANCELED else Activity.RESULT_OK, host.responseCode)
            assertEquals(replacement, host.responseText)
            scenario.onActivity {
                assertFalse(it.isFinishing)
                assertEquals(replacement ?: text, it.editorText())
            }
        }
    }

    @Test fun nativeFiltersResolveForSelectionAndShare() {
        for (action in listOf(Intent.ACTION_PROCESS_TEXT, Intent.ACTION_SEND)) {
            val probe = Intent(action).setType("text/plain").setPackage(context.packageName)
            assertTrue(context.packageManager.queryIntentActivities(probe, 0)
                .any { it.activityInfo.name == MainActivity::class.java.name })
        }
    }

    @Test fun writableSelectionReturnsOnlyExplicitReplacement() {
        roundTrip("A Bengali book", false, "একটি বাংলা বই") {
            assertStudio(it, "A Bengali book", 5)
            assertTrue(it.hasOriginalTextCaller())
            assertFalse(it.canReplaceOriginalSelection("different text"))
            assertFalse(it.replaceOriginalSelection("A Bengali book", " "))
            assertTrue(it.replaceOriginalSelection("A Bengali book", "একটি বাংলা বই"))
        }
    }

    @Test fun readOnlySelectionCanReturnButCannotReplace() {
        roundTrip("বাংলা", true) {
            assertStudio(it, "বাংলা", 5)
            assertTrue(it.hasOriginalTextCaller())
            assertFalse(it.replaceOriginalSelection("বাংলা", "Bengali"))
            assertTrue(it.returnToTextCaller())
        }
    }

    @Test fun longSelectionDoesNotSplitSurrogatesOrAllowReplacement() {
        val original = "a".repeat(4095) + "🌿" + "tail"
        roundTrip(original, false) {
            assertStudio(it, "a".repeat(4095), 5)
            val page = ViewModelProvider(it)[LexiconViewModel::class.java].uiState.value.childPage
            assertTrue(page?.inputTruncated == true)
            assertFalse(it.canReplaceOriginalSelection(original))
            assertTrue(it.returnToTextCaller())
        }
    }

    @Test fun trimmedWritableSelectionPreservesBoundaryWhitespace() {
        roundTrip("  Solitude  ", false, "  নির্জনতা  ") {
            assertStudio(it, "Solitude", 5)
            assertEquals("  Solitude  ", it.originalSelectionForReplacement("Solitude"))
            assertFalse(it.canReplaceOriginalSelection("Another word"))
            assertEquals("  নির্জনতা  ", it.replacementForOriginalSelection("Solitude", "নির্জনতা"))
            assertTrue(it.replaceOriginalSelection("Solitude", "নির্জনতা"))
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
