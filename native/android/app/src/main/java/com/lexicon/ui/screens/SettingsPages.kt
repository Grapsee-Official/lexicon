package com.lexicon.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.LongFontFamily
import com.lexicon.BuildConfig
import com.lexicon.data.*
import java.util.Locale
import kotlin.math.roundToInt

internal const val THEME_PICKER = 21

internal fun matchesPreference(text: String, vararg fields: String): Boolean {
    val haystack = fields.joinToString(" ")
    return text.trim().split(Regex("\\s+")).all { haystack.contains(it, true) }
}

internal fun Context.launchPreference(intent: Intent) {
    runCatching { startActivity(intent) }
        .onFailure {
            Toast.makeText(this, "This action is unavailable on your device.", Toast.LENGTH_SHORT)
                .show()
        }
}

@Composable
private fun Folio.GroupLabel(
    text: String,
    gap: Int = 20,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
) {
    Gap(gap)
    Row(Modifier.fillMaxWidth().heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
        SettingsSection(text, ink, Modifier.weight(1f))
        if (actions.isNotEmpty()) {
            var open by remember { mutableStateOf(false) }
            Box {
                ButtonIcon(Icons.Outlined.MoreHoriz, "More $text options") { open = true }
                FolioMenu(open, { open = false }, actions)
            }
        }
    }
    Gap(5)
}

@Composable
private fun Folio.Preference(
    icon: ImageVector,
    title: String,
    details: String = "",
    checked: Boolean? = null,
    destructive: Boolean = false,
    click: () -> Unit,
) = PreferenceRow(s, icon, title, details, checked, destructive, click = click)

private fun Folio.offline() = vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 2))

@Composable
private fun Folio.PreferenceLink(title: String, details: String, click: () -> Unit) {
    Panel { Preference(Icons.Outlined.FileDownload, title, details, click = click) }
}

private data class SettingDestination(
    val id: Int,
    val title: String,
    val sub: String,
    val icon: ImageVector,
    val keywords: String = "",
)

@Composable
internal fun Folio.SettingsHome() {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val history = when {
        s.privateFocus -> "Private focus is on"
        !s.activityEnabled -> "Activity history is off"
        else -> "History and permissions"
    }
    val context = LocalContext.current
    val notifications = listOfNotNull(
        "Daily word".takeIf { com.lexicon.DailyWordReminder.enabled(context) },
        "Study reminder".takeIf { com.lexicon.StudyReminder.enabled(context) },
    ).joinToString(" · ").ifEmpty { "Reminders are off" }
    val groups = listOf(
        "Preferences" to listOf(
            SettingDestination(1, "Appearance & accessibility", "Reading font, text size and motion",
                Icons.Outlined.Visibility, "theme dark system light contrast spacing artwork touch display"),
            SettingDestination(2, "Language & input", "Keyboard, speech and translation",
                Icons.Outlined.Translate, "native pronunciation pair selection languages"),
            SettingDestination(6, "Notifications", notifications, Icons.Outlined.NotificationsNone, "daily word study reminders schedule"),
        ),
        "Library & privacy" to listOf(
            SettingDestination(4, "Privacy & data", history, Icons.Outlined.Shield, "private focus delete clear history permissions policy"),
            SettingDestination(5, "Backup & restore", "Import or export local files", Icons.Outlined.FolderOpen,
                "notes vocabulary journal collections writing reading"),
            SettingDestination(3, "Storage", "Dictionary and temporary files", Icons.Outlined.Storage, "offline cache"),
            SettingDestination(-1, "Offline library", "Download and manage language packs", Icons.Outlined.FileDownload, "downloaded languages"),
        ),
        "Support" to listOf(
            SettingDestination(8, "Help & about", "Guides, feedback and app information",
                Icons.AutoMirrored.Outlined.HelpOutline, "faq licences version licenses"),
        ),
    )
    PersonalHeader("Settings", "")
    Column(Modifier.padding(horizontal = 16.dp)) {
        PreferenceSearch("Search settings", query) { query = it }
        if (query.isBlank()) {
            GroupLabel("Theme")
            ThemeChoices(vm, s)
        }
        var found = false
        groups.forEach { (group, items) ->
            val rows = items.filter { matchesPreference(query, group, it.title, it.sub, it.keywords) }
            if (rows.isNotEmpty()) {
                found = true
                GroupLabel(group)
                Panel {
                    rows.forEachIndexed { n, row ->
                        if (n > 0) Rule()
                        Preference(row.icon, row.title, row.sub) {
                            focus.clearFocus()
                            if (row.id == -1) offline() else vm.openSettingsPage(row.id)
                        }
                    }
                }
            }
        }
        if (!found) {
            GroupLabel("No matching settings")
            TextButton(onClick = { query = ""; focus.clearFocus() }) { Text("Show all settings", color = green) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Folio.SizeControl() {
    val reader = LocalContext.current.getSharedPreferences("reader_library", 0)
    var points by remember {
        mutableIntStateOf(
            reader
                .getInt("classicSize", if (reader.getBoolean("largeType", false)) 40 else 35)
                .coerceIn(28, 46)
        )
    }
    fun update(value: Int) {
        points = value
        reader.edit().putInt("classicSize", value).putBoolean("largeType", value >= 39).apply()
    }
    Column(Modifier.padding(horizontal = 5.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.FormatSize, null, Modifier.size(23.dp), tint = green)
            Text("Text size", Modifier.weight(1f).padding(horizontal = 14.dp),
                color = ink, fontSize = if (night) 17.sp else 16.sp, fontFamily = if (night) LongFontFamily else BodyFontFamily)
            TextButton(onClick = { update(35) }, enabled = points != 35) {
                Text(if (points == 35) "Default" else "Reset", color = green)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("A", color = green, fontFamily = LongFontFamily, fontSize = 14.sp)
            val slider = Modifier.weight(1f).padding(horizontal = 10.dp)
                .heightIn(min = if (s.largeTargets) 56.dp else 48.dp)
                .semantics { contentDescription = "Reading text size" }
            if (night) {
                Slider(value = points.toFloat(), onValueChange = { update(it.roundToInt()) },
                    modifier = slider, valueRange = 28f..46f, steps = 17,
                    thumb = {
                        val circle = androidx.compose.foundation.shape.CircleShape
                        Box(Modifier.size(19.dp).background(ink, circle).border(2.dp, green, circle))
                    },
                    track = { position ->
                        Box(Modifier.fillMaxWidth().height(4.dp).background(line)) {
                            Spacer(Modifier.fillMaxWidth((position.value - 28f) / 18f).fillMaxHeight().background(green))
                        }
                    })
            } else Slider(points.toFloat(), { update(it.roundToInt()) }, slider,
                valueRange = 28f..46f, steps = 17,
                colors = SliderDefaults.colors(thumbColor = green, activeTrackColor = green,
                    inactiveTrackColor = line, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
            Text("A", color = green, fontFamily = LongFontFamily, fontSize = 25.sp)
        }
    }
}

@Composable
internal fun Folio.ReadingAccess() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("appearance", 0)
    val reader = context.getSharedPreferences("reader_library", 0)
    var motion by remember { mutableStateOf(prefs.getBoolean("reduceMotion", false)) }
    var font by remember {
        mutableStateOf(reader.getString("readerFont", "Literary serif") ?: "Literary serif")
    }
    var spacious by remember { mutableStateOf(reader.getBoolean("openLineSpacing", false)) }
    var menu by remember { mutableStateOf("") }
    PersonalHeader("Appearance & Accessibility", "Comfort in every word.")
    Column(Modifier.padding(horizontal = u * 30)) {
        GroupLabel("Appearance", 10)
        Panel {
            Preference(
                Icons.Outlined.LightMode,
                "Theme",
                when {
                    s.followsSystemTheme -> "System"
                    night -> "Dark"
                    else -> "Light"
                },
            ) {
                vm.openSettingsPage(THEME_PICKER)
            }
            Rule()
            Box {
                Preference(
                    Icons.Outlined.Image,
                    "Artwork",
                    if (s.quietArtwork) "Subtle illustrations" else "Full illustrations",
                ) {
                    menu = "art"
                }
                FolioMenu(
                    menu == "art",
                    { menu = "" },
                    listOf(
                        "Full illustrations" to { vm.setQuietArtwork(false) },
                        "Subtle illustrations" to { vm.setQuietArtwork(true) },
                    ),
                )
            }
        }
        GroupLabel(
            "Reading comfort",
            25,
            listOf(
                "Reading preferences" to
                    {
                        vm.openChild(ChildPage(ChildKind.READING_LIBRARY, index = 7))
                    },
                "Android accessibility" to
                    {
                        context.launchPreference(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
            ),
        )
        Panel {
            SizeControl()
            Rule()
            Box {
                Preference(
                    Icons.Outlined.TextFormat,
                    "Reading font",
                    if (font == "Literary serif") "Classic serif" else font,
                ) {
                    menu = "font"
                }
                FolioMenu(
                    menu == "font",
                    { menu = "" },
                    listOf("Literary serif", "System serif").map { f ->
                        (if (f == "Literary serif") "Classic serif" else f) to
                            {
                                font = f
                                reader.edit().putString("readerFont", f).apply()
                                Unit
                            }
                    },
                )
            }
            Rule()
            Box {
                Preference(
                    Icons.Outlined.FormatLineSpacing,
                    "Line spacing",
                    if (spacious) "Spacious" else "Comfortable",
                ) {
                    menu = "spacing"
                }
                FolioMenu(
                    menu == "spacing",
                    { menu = "" },
                    listOf("Comfortable", "Spacious").map { item ->
                        item to
                            {
                                spacious = item == "Spacious"
                                reader.edit().putBoolean("openLineSpacing", spacious).apply()
                                Unit
                            }
                    },
                )
            }
        }
        GroupLabel("Accessibility", 25)
        Panel {
            Preference(
                Icons.Outlined.Contrast,
                "High contrast",
                checked = s.highContrast,
            ) {
                vm.displayAccess(!s.highContrast, s.largeTargets)
            }
            Rule()
            Preference(
                Icons.Outlined.MotionPhotosOff,
                "Reduce motion",
                checked = motion,
            ) {
                motion = !motion
                prefs.edit().putBoolean("reduceMotion", motion).apply()
            }
            Rule()
            Preference(
                Icons.Outlined.TouchApp,
                "Larger touch targets",
                checked = s.largeTargets,
            ) {
                vm.displayAccess(s.highContrast, !s.largeTargets)
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun Context.keyboardLanguages(): String {
    val manager = getSystemService(InputMethodManager::class.java)
    return runCatching {
            manager.enabledInputMethodList
                .flatMap { manager.getEnabledInputMethodSubtypeList(it, true) }
                .filter { it.mode == "keyboard" }
                .map {
                    Locale.forLanguageTag(it.languageTag.ifBlank { it.locale.replace('_', '-') })
                        .getDisplayLanguage(Locale.ENGLISH)
                }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
        }
        .getOrNull()
        .orEmpty()
        .ifBlank { "Android keyboard settings" }
}

@Composable
internal fun Folio.InputPreferences() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("language_pair", 0)
    val names = languages().associate { it.code to it.name }
    fun name(code: String) = names[code] ?: code
    val native =
        prefs.getString("native", null)
            ?: context
                .getSharedPreferences("personal_profile", 0)
                .getString("language", "en")
                .orEmpty()
    val target = prefs.getString("target", "").orEmpty()
    val direction =
        if (target.isEmpty()) "Choose a language pair"
        else name(prefs.getString("source", "en").orEmpty()) + " → " + name(target)
    var accent by remember { mutableStateOf(prefs.getString("pronunciation", "en-GB")) }
    var panel by remember { mutableStateOf("") }
    var keyboards by remember { mutableStateOf(context.keyboardLanguages()) }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        keyboards = context.keyboardLanguages()
        onPauseOrDispose {}
    }
    PersonalHeader("Language & Input", "Make every language\nfeel closer.")
    Column(Modifier.padding(horizontal = u * 32)) {
        GroupLabel("Languages", 0)
        Panel {
            Preference(Icons.Outlined.Language, "App language", "English") {
                panel = "App language"
            }
            Rule()
            Preference(Icons.Outlined.Translate, "Native language", name(native)) {
                vm.openChild(ChildPage(ChildKind.ONBOARDING, index = 1))
            }
            Rule()
            Preference(Icons.Outlined.SwapHoriz, "Preferred translation", direction) {
                vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1))
            }
        }
        GroupLabel("Input & pronunciation")
        Panel {
            Preference(Icons.Outlined.Keyboard, "Keyboard languages", keyboards) {
                context.launchPreference(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
            Rule()
            Box {
                val options = mapOf("en-GB" to "British English", "en-US" to "American English")
                Preference(
                    Icons.AutoMirrored.Outlined.VolumeUp,
                    "Pronunciation",
                    options.getValue(if (accent == "en-US") "en-US" else "en-GB"),
                ) {
                    panel = "accent"
                }
                FolioMenu(
                    panel == "accent",
                    { panel = "" },
                    options.map { (tag, label) ->
                        label to
                            {
                                accent = tag
                                prefs.edit().putString("pronunciation", tag).apply()
                                Unit
                            }
                    },
                )
            }
            Rule()
            Preference(
                Icons.Outlined.TextFields,
                "Text selection actions",
                "Dictionary and translation",
            ) {
                vm.openChild(ChildPage(ChildKind.ONBOARDING, index = 4))
            }
        }
        GroupLabel("Offline languages")
        PreferenceLink(
            "Manage language packs",
            "Access languages without internet",
        ) {
            offline()
        }
    }
    if (panel == "App language")
        Sheet(panel, { panel = "" }) {
            Text(
                "The Lexora interface is currently available in English. You can choose other languages for learning and translation."
            )
            Option("Explore languages") {
                panel = ""
                vm.openChild(ChildPage(ChildKind.LANGUAGES))
            }
        }
}

private fun Folio.clearActivity(context: Context) {
    context.getSharedPreferences("explore", 0).edit().remove("history").apply()
    val discovery = context.getSharedPreferences("discovery", 0)
    val editor = discovery.edit()
    discovery.all.keys.filter {
        it.startsWith("seen:") || it.startsWith("phrase:") || it.startsWith("built:")
    }.forEach { editor.remove(it) }
    editor.apply()
    vm.clearRecentSearches()
    vm.clearViewedHistory()
    val history = context.getSharedPreferences("translation_history", 0)
    writeTranslationHistory(history, readTranslationHistory(history).filter { it.saved })
    val books = context.getSharedPreferences("reader_library", 0)
    books
        .edit()
        .apply {
            books.all.keys
                .filter { it.endsWith(":opened") || it.endsWith(":historyPage") }
                .forEach { remove(it) }
        }
        .apply()
    ActivityPrivacy(context).clearIndex()
}

@Composable
internal fun Folio.PrivacyData() {
    val context = LocalContext.current
    var panel by remember { mutableStateOf("") }
    PersonalHeader("Privacy & Data", "Your words, your privacy.")
    Column(Modifier.padding(horizontal = u * 32)) {
        GroupLabel("Privacy", 0)
        Panel {
            Preference(
                Icons.Outlined.DarkMode,
                "Private focus mode",
                "Pause activity history",
                checked = s.privateFocus,
            ) {
                vm.activityPreference(!s.privateFocus, s.activityEnabled)
            }
            Rule()
            Preference(
                Icons.Outlined.History,
                "Activity history",
                if (s.privateFocus) "Paused by private focus mode"
                else "Save your recent discoveries",
                checked = s.activityEnabled && !s.privateFocus,
            ) {
                if (s.privateFocus) panel = "Resume activity history?"
                else vm.activityPreference(false, !s.activityEnabled)
            }
            Rule()
            Preference(
                Icons.Outlined.Shield,
                "App permissions",
                "Review access and integrations",
            ) {
                context.openAppPermissions()
            }
        }
        GroupLabel("What gets recorded")
        Panel {
            Preference(Icons.Outlined.Search, "Record searches",
                "Keep recent dictionary queries", checked = s.recordsSearchHistory) {
                vm.setHistoryRecording(!s.recordsSearchHistory, s.recordsViewedHistory)
            }
            Rule()
            Preference(Icons.Outlined.MenuBook, "Record viewed words",
                "Include phrases, word forms, languages and Explore visits", checked = s.recordsViewedHistory) {
                vm.setHistoryRecording(s.recordsSearchHistory, !s.recordsViewedHistory)
            }
            Rule()
            Preference(Icons.Outlined.History, "Manage activity history",
                if (s.privateFocus || !s.activityEnabled) "Recording is paused. Choices apply when you resume."
                else "Find and remove individual records") {
                vm.openChild(ChildPage(ChildKind.HISTORY, index = 2))
            }
        }
        GroupLabel("Data management")
        Panel {
            Preference(
                Icons.Outlined.Download,
                "Offline storage",
                "Manage downloaded language packs",
            ) {
                offline()
            }
            Rule()
            Preference(
                Icons.Outlined.Upload,
                "Export your data",
                "Save a copy of your library",
            ) {
                vm.openSettingsPage(5)
            }
            Rule()
            Preference(
                Icons.Outlined.DeleteOutline,
                "Clear activity history",
                "Remove saved recent activity",
                destructive = true,
            ) {
                panel = "Clear activity history?"
            }
        }
        Gap(38)
        Panel {
            Preference(Icons.Outlined.Description, "Privacy policy") {
                context.launchPreference(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://lexicon.app/privacy"))
                )
            }
        }
    }
    if (panel.isNotEmpty())
        Sheet(panel, { panel = "" }) {
            if (panel.startsWith("Clear")) {
                Text(
                    "This removes searches, viewed words, unsaved translations and recent activity. Your saved translations, reading positions, drafts and notes will stay on this device."
                )
                Option("Clear activity history") {
                    clearActivity(context)
                    panel = ""
                    Toast.makeText(context, "Activity history cleared", Toast.LENGTH_SHORT).show()
                }
            } else {
                Text(
                    "Resuming history will turn off private focus mode. Activity from the pause will stay hidden."
                )
                Option("Resume history") {
                    vm.activityPreference(false, true)
                    panel = ""
                }
            }
            Option("Cancel") { panel = "" }
        }
}

@Composable
internal fun Folio.HelpAbout() {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var panel by remember { mutableStateOf("") }
    fun openGuide(index: Int) {
        panel = ""
        vm.openChild(ChildPage(ChildKind.SETTINGS, helpGuideKeys[index], 16))
    }
    PersonalHeader("Help & About", "A little guidance\nalong the way.")
    val subjects =
        listOf(
            SettingDestination(
                0,
                "Getting started",
                "Explore the essentials",
                Icons.AutoMirrored.Outlined.MenuBook,
                "welcome onboarding",
            ),
            SettingDestination(
                1,
                "Offline & language packs",
                "Download and manage languages",
                Icons.Outlined.Download,
            ),
            SettingDestination(
                2,
                "Phone-wide companion",
                "Text selection and sharing",
                Icons.Outlined.PhoneAndroid,
            ),
        )
    val support =
        listOf(
            SettingDestination(
                3,
                "Frequently asked questions",
                "Find quick answers",
                Icons.AutoMirrored.Outlined.HelpOutline,
                "FAQ",
            ),
            SettingDestination(
                4,
                "Send feedback",
                "Help us improve Lexora",
                Icons.Outlined.ChatBubbleOutline,
                "bug issue",
            ),
            SettingDestination(
                5,
                "About Lexora",
                "Version, libraries and credits",
                Icons.Outlined.Info,
                "version licences licenses",
            ),
        )
    val guides =
        helpEntries.indices.filter { i ->
            guideMatches(i, query)
        }
    Column(Modifier.padding(horizontal = u * 32)) {
        Gap(12)
        PreferenceSearch("Search help", query) { query = it }
        var found = false
        for ((group, items) in
            listOf("Help centre" to subjects, "Support & information" to support)) {
            val rows =
                items.filter { matchesPreference(query, group, it.title, it.sub, it.keywords) }
            if (rows.isNotEmpty()) {
                found = true
                GroupLabel(group)
                Panel {
                    rows.forEachIndexed { n, r ->
                        if (n > 0) Rule()
                        Preference(r.icon, r.title, r.sub) {
                            when (r.id) {
                                0 -> vm.openChild(ChildPage(ChildKind.ONBOARDING, index = 0))
                                1 -> offline()
                                2 -> vm.openChild(ChildPage(ChildKind.ONBOARDING, index = 4))
                                3 -> vm.openChild(ChildPage(ChildKind.SETTINGS, "questions", 16))
                                else -> panel = r.title
                            }
                        }
                    }
                }
            }
        }
        if (query.isNotBlank() && guides.isNotEmpty()) {
            GroupLabel("Guides")
            Panel {
                guides.forEachIndexed { n, i ->
                    if (n > 0) Rule()
                    Label(
                        helpEntries[i].question,
                        26,
                        true,
                        ink,
                        Modifier.fillMaxWidth()
                            .clickable { openGuide(i) }
                            .padding(vertical = u * 22),
                    )
                }
            }
        } else if (!found) {
            Gap(24)
            Label("No matches. Try “reading” or “offline”.", 25, true)
        }
    }
    if (panel.isNotEmpty())
        Sheet(panel, { panel = "" }) {
            when (panel) {
                "Send feedback" -> {
                    Text(
                        "Feedback opens the project’s public issue tracker. Leave out private notes, passages and other personal information."
                    )
                    Option("Open GitHub issues") {
                        panel = ""
                        context.launchPreference(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/Grapsee-Official/lexicon/issues"),
                            )
                        )
                    }
                }
                "About Lexora" -> {
                    Text("Lexora " + BuildConfig.VERSION_NAME)
                    Text(
                        "A personal library for discovering words, reading books and practising languages. Lexora brings these tools together on your device."
                    )
                    Option("Libraries & credits") {
                        panel = ""
                        vm.openSettingsPage(20)
                    }
                }

            }
        }
}
