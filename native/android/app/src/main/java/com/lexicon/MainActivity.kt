package com.lexicon

import android.content.Intent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Process
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconData
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.ScreenRoute
import com.lexicon.data.TabKey
import com.lexicon.textclassifier.LexiconWordActionReceiver
import com.lexicon.ui.screens.RootScreen
import com.lexicon.ui.theme.DarkBackground
import com.lexicon.ui.theme.LexiconTheme
import com.lexicon.ui.theme.WarmCream

class MainActivity : ComponentActivity() {

    private val viewModel: LexiconViewModel by viewModels()
    private var originalProcessText: String? = null
    private var originalProcessCaller: android.content.ComponentName? = null
    private var originalProcessWritable = false

    fun hasOriginalTextCaller(): Boolean = originalProcessCaller != null &&
        callingActivity == originalProcessCaller && intent.action == Intent.ACTION_PROCESS_TEXT && !isFinishing

    fun originalSelectionForReplacement(original: String): String? {
        val selection = originalProcessText ?: return null
        if (!hasOriginalTextCaller() || !originalProcessWritable || original.isBlank()) return null
        // The lookup form trims boundary whitespace. Preserve the caller's exact
        // selection and allow only the identical trimmed content, not an edited
        // passage, fuzzy match, or another caller's selection.
        return selection.takeIf { it.trim() == original.trim() }
    }

    fun canReplaceOriginalSelection(original: String): Boolean =
        originalSelectionForReplacement(original) != null

    fun replacementForOriginalSelection(original: String, replacement: String): String? {
        val selection = originalSelectionForReplacement(original) ?: return null
        if (replacement.isBlank()) return null
        val first = selection.indexOfFirst { !it.isWhitespace() }
        val last = selection.indexOfLast { !it.isWhitespace() }
        if (first < 0) return null
        return selection.substring(0, first) + replacement.trim() + selection.substring(last + 1)
    }

    fun replaceOriginalSelection(original: String, replacement: String): Boolean {
        val reviewed = replacementForOriginalSelection(original, replacement) ?: return false
        originalProcessWritable = false
        setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, reviewed))
        finish()
        return true
    }

    fun returnToTextCaller(): Boolean {
        if (!hasOriginalTextCaller()) return false
        originalProcessWritable = false
        setResult(RESULT_CANCELED)
        finish()
        return true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val profile = getSharedPreferences("personal_profile",MODE_PRIVATE)
        val firstOrdinaryLaunch = savedInstanceState == null && intent.action == Intent.ACTION_MAIN &&
            !profile.contains("setupSeen") && !profile.contains("name") && !profile.contains("language") &&
            getSharedPreferences("lexicon_prefs",MODE_PRIVATE).all.isEmpty() &&
            (!BuildConfig.DEBUG || listOf("lexicon_screen","lexora_theme","lexora_tab").none { intent.hasExtra(it) })
        viewModel.attachPrefs(applicationContext)
        val homePreview = BuildConfig.DEBUG && BuildConfig.APPLICATION_ID.endsWith(".debug.home")
        // A preview update can inherit the previous APK's system theme preference.
        if (homePreview && intent.action == Intent.ACTION_MAIN && savedInstanceState == null &&
            !profile.getBoolean("folioPreview4Seen", false)) {
            viewModel.setDarkMode(false)
            profile.edit().putBoolean("folioPreview4Seen", true).apply()
        }
        if (intent.action == Intent.ACTION_PROCESS_TEXT && callingActivity != null) {
            originalProcessCaller = callingActivity
            originalProcessText = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            originalProcessWritable = originalProcessText?.length?.let { it in 1..512 } == true &&
                !intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        }
        handleIncomingIntent(intent)
        if (firstOrdinaryLaunch && viewModel.uiState.value.route == ScreenRoute.HOME && viewModel.uiState.value.childPage == null) {
            profile.edit().putBoolean("setupSeen",true).apply()
            viewModel.openChild(ChildPage(ChildKind.ONBOARDING))
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            LaunchedEffect(systemDark, state.followsSystemTheme) { viewModel.updateSystemTheme(systemDark) }
            LexiconTheme(darkTheme = if (state.followsSystemTheme) systemDark else state.isDark,quietArtwork=state.quietArtwork) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = if (state.isDark) DarkBackground else WarmCream,
                ) {
                    RootScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // A singleTop delivery is not a new activity-for-result contract.
        // Never reuse the old caller for a later, unrelated selection.
        originalProcessCaller = null
        originalProcessText = null
        originalProcessWritable = false
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return

        val args = incoming.extras
        if (BuildConfig.DEBUG && args != null) {
            args.getString("lexora_theme")?.lowercase()?.let { mode ->
                when (mode) {
                    "dark" -> viewModel.setDarkMode(true)
                    "light" -> viewModel.setDarkMode(false)
                }
            }
            args.getString("lexora_tab")?.lowercase()?.let { tab ->
                when (tab) {
                    "home" -> viewModel.setActiveTab(TabKey.HOME)
                    "dictionary" -> viewModel.setActiveTab(TabKey.DICTIONARY)
                    "search" -> viewModel.setActiveTab(TabKey.SEARCH)
                    "collections" -> viewModel.setActiveTab(TabKey.COLLECTIONS)
                    "more" -> viewModel.setActiveTab(TabKey.MORE)
                    "explore" -> viewModel.setActiveTab(TabKey.EXPLORE)
                    "profile" -> viewModel.openProfile()
                    "sidebar" -> viewModel.setSidebarOpen(true)
                }
            }
            args.getString("lexicon_screen")?.lowercase()?.let { scr ->
                when (scr) {
                    "welcome" -> viewModel.openChild(ChildPage(ChildKind.ONBOARDING))
                    "settings" -> viewModel.openSettingsPage(0)
                    "appearance", "access" -> viewModel.openSettingsPage(1)
                    "input" -> viewModel.openSettingsPage(2)
                    "privacy" -> viewModel.openSettingsPage(4)
                    "help" -> viewModel.openSettingsPage(8)
                    "history" -> viewModel.openChild(ChildPage(ChildKind.HISTORY, index = 1))
                    "shelf" -> viewModel.openChild(ChildPage(ChildKind.COLLECTION, "Bookmarks"))
                    "list_detail" -> viewModel.uiState.value.studyLists.firstOrNull()?.let { viewModel.openChild(ChildPage(ChildKind.STUDY_LIST, it.id)) }
                    "editor" -> viewModel.uiState.value.notes.firstOrNull()?.let { viewModel.openChild(ChildPage(ChildKind.NOTE_EDITOR, it.id)) } ?: viewModel.openChild(ChildPage(ChildKind.NEW_NOTE))
                    "flashcards" -> viewModel.openChild(ChildPage(ChildKind.PRACTICE))
                    "progress" -> viewModel.openChild(ChildPage(ChildKind.STUDY_LIST, index = 2))
                    "plan" -> viewModel.openChild(ChildPage(ChildKind.STUDY_LIST, index = 3))
                    "reading" -> viewModel.openChild(ChildPage(ChildKind.READING_LIBRARY))
                    "book" -> viewModel.openChild(ChildPage(ChildKind.READING_LIBRARY, "113", 2))
                    "reader" -> viewModel.openChild(ChildPage(ChildKind.READING_LIBRARY, "113", 3))
                    "languages" -> viewModel.openChild(ChildPage(ChildKind.LANGUAGES))
                    "italian" -> viewModel.openChild(ChildPage(ChildKind.LANGUAGE, "it"))
                    "downloads" -> viewModel.openChild(ChildPage(ChildKind.LANGUAGES, index = 2))
                    "phrases" -> viewModel.openChild(ChildPage(ChildKind.IDIOM))
                    "builder" -> viewModel.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 2))
                    "1", "dictionary_home", "dict_home" -> viewModel.navigate(ScreenRoute.DICTIONARY_HOME)
                    "2", "wotd", "word_of_the_day" -> viewModel.navigate(ScreenRoute.WORD_OF_THE_DAY, word = LexiconData.serendipityEntry)
                    "3", "word_detail", "detail" -> viewModel.navigate(ScreenRoute.WORD_DETAIL, word = LexiconData.serendipityEntry)
                    "4", "collections" -> viewModel.navigate(ScreenRoute.COLLECTIONS)
                    "5", "notes", "my_notes" -> viewModel.navigate(ScreenRoute.MY_NOTES)
                    "6", "study_lists", "study" -> viewModel.navigate(ScreenRoute.STUDY_LISTS)
                    "7", "templates", "quick_templates" -> viewModel.navigate(ScreenRoute.QUICK_TEMPLATES)
                    "8", "search", "search_discovery" -> viewModel.navigate(ScreenRoute.SEARCH_DISCOVERY)
                    "9", "results", "search_results" -> {
                        viewModel.setSearchQuery("serendipity")
                        viewModel.navigate(ScreenRoute.SEARCH_RESULTS, word = LexiconData.serendipityEntry)
                    }
                    "10", "expanded", "expanded_exploration" -> viewModel.navigate(ScreenRoute.EXPANDED_EXPLORATION, word = LexiconData.serendipityEntry, expand36 = false)
                    "10_expanded", "translations" -> viewModel.navigate(ScreenRoute.EXPANDED_EXPLORATION, word = LexiconData.serendipityEntry, expand36 = true)
                    "translation_studio" -> viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = "serendipity", index = 0))
                    "conversation" -> viewModel.openChild(ChildPage(ChildKind.CONVERSATION, key = "", index = 0))
                    "voice_interpreter" -> viewModel.openChild(ChildPage(ChildKind.CONVERSATION, key = "", index = 1))
                    "camera_translator" -> viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = "", index = 1))
                    "scan_review" -> viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = "serendipity", index = 2))
                    "document_translation" -> viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = "", index = 3))
                    "selected_text" -> viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = "serendipity", index = 5))
                    "draft_editor" -> viewModel.openChild(ChildPage(ChildKind.DRAFT_EDITOR, key = "", index = 0))
                    "home", "library", "library_article" -> viewModel.setActiveTab(TabKey.HOME)
                    "more" -> viewModel.setActiveTab(TabKey.MORE)
                    "explore" -> viewModel.setActiveTab(TabKey.EXPLORE)
                    "profile" -> viewModel.openProfile()
                    "sidebar" -> viewModel.setSidebarOpen(true)
                }
            }
        }
        if (incoming.action == DailyWordReminder.ACTION_OPEN) {
            viewModel.navigate(ScreenRoute.WORD_OF_THE_DAY)
            return
        }
        if (incoming.action == StudyReminder.ACTION_OPEN) {
            viewModel.openChild(ChildPage(ChildKind.STUDY_LIST, index = 3))
            return
        }
        val sending = incoming.action == Intent.ACTION_SEND
        if (sending) {
            @Suppress("DEPRECATION")
            val stream = runCatching { incoming.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) }.getOrNull()
                ?: incoming.clipData?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.uri
            if (stream != null) {
                val mime = incoming.type.orEmpty().lowercase()
                val kind = when {
                    mime in com.lexicon.data.readingDocumentMimeTypes -> "document"
                    mime.startsWith("image/") -> "image"
                    else -> "unsupported"
                }
                // Only a read grant from the sending app is accepted; never read file://
                // or our own private scan provider through an externally supplied URI.
                val authorized = stream.scheme == "content" &&
                    !stream.authority.isNullOrBlank() && stream.authority != packageName + ".scanfiles" &&
                    incoming.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0 &&
                    checkUriPermission(stream, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION) == PackageManager.PERMISSION_GRANTED
                viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,
                    key = if (authorized && kind != "unsupported") stream.toString() else "",
                    index = 6, shareKind = if (authorized) kind else "unavailable"))
                return
            }
            if (incoming.type.orEmpty().startsWith("image/") || incoming.type in com.lexicon.data.readingDocumentMimeTypes.filterNot { it.startsWith("text/") }) {
                viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 6, shareKind = "unavailable"))
                return
            }
        }
        val shared = sending && incoming.type in setOf("text/plain","text/markdown")
        val rawWord = when {
            shared -> incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            incoming.action == Intent.ACTION_PROCESS_TEXT ->
                incoming.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            incoming.action == LexiconWordActionReceiver.ACTION_LOOKUP_WORD ->
                incoming.getStringExtra(LexiconWordActionReceiver.EXTRA_WORD)
            BuildConfig.DEBUG -> args?.getString("lexora_word")
            else -> null
        }?.trim()
        if (!rawWord.isNullOrEmpty()) {
            val prefix = rawWord.take(4096)
            val bounded = if (prefix.lastOrNull()?.isHighSurrogate() == true) prefix.dropLast(1) else prefix
            viewModel.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, bounded, index = if (shared) 6 else 5,
                inputTruncated = bounded.length < rawWord.length))
        }
    }
}
