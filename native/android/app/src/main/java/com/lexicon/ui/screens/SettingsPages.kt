package com.lexicon.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.lexicon.BuildConfig
import com.lexicon.data.*
import com.lexicon.ui.components.featherWatercolor
import java.util.Locale
import kotlin.math.roundToInt

internal const val THEME_PICKER = 21

internal fun matchesPreference(text: String, vararg fields: String): Boolean {
    val haystack = fields.joinToString(" ")
    return text.trim().split(Regex("\\s+")).all { haystack.contains(it, true) }
}

private fun Context.launchPreference(intent: Intent) {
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
    Row(Modifier.fillMaxWidth().height(u * 78), verticalAlignment = Alignment.CenterVertically) {
        // Each folio has a different sprig beside its first section.
        val top =
            when (s.childPage?.index) {
                0 -> 556
                1,
                7 -> 365
                8 -> 477
                else -> 433
            }
        if (night)
            Sprig(Modifier.size(u * 43, u * 56).featherWatercolor(.14f, .14f, .14f, .14f), true)
        else
            Paint(
                24,
                top,
                57,
                if (top == 556) 74 else 68,
                Modifier.width(u * 45).featherWatercolor(.08f, .08f, .08f, .08f),
            )
        Line(text, if (text.length > 20) 35 else 39, Modifier.weight(1f).padding(start = u * 12))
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

// Positions below are the vertical centres of the pen-and-ink icons on each supplied sheet.
// Keep interactive labels, status and switch values in Compose.
@Composable
private fun Folio.Mark(y: Int, icon: ImageVector, color: Color = green) {
    Box(Modifier.width(u * 115), contentAlignment = Alignment.Center) {
        if (night || s.highContrast || y == 0) Icon(icon, null, Modifier.size(u * 51), tint = color)
        else
            Paint(
                65,
                y - 41,
                84,
                82,
                Modifier.width(u * 76).featherWatercolor(.10f, .10f, .1f, .1f),
            )
    }
}

@Composable
private fun Folio.Preference(
    y: Int,
    icon: ImageVector,
    title: String,
    details: String = "",
    height: Int = 111,
    checked: Boolean? = null,
    destructive: Boolean = false,
    click: () -> Unit,
) {
    val tone = if (!destructive) green else if (night) Color(0xffffa68c) else Color(0xff9a3214)
    val act =
        if (checked == null) Modifier.clickable(role = Role.Button, onClick = click)
        else Modifier.toggleable(checked, role = Role.Switch, onValueChange = { click() })
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = if (s.largeTargets) maxOf(56.dp, u * height) else u * height)
            .then(act),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Mark(y, icon, tone)
        Rule(true, if (details.isEmpty()) 54 else 65)
        Column(
            Modifier.weight(1f).padding(start = u * 29, end = u * 8, top = u * 8, bottom = u * 8)
        ) {
            Line(
                title,
                when {
                    title.length > 25 -> 29
                    title.length > 20 -> 31
                    else -> 32
                },
                color = if (destructive) tone else ink,
            )
            if (details.isNotBlank()) {
                Gap(4)
                Line(details, if (details.length > 34) 20 else 22, color = ink, serif = false)
            }
        }
        if (checked == null) Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, 40)
        else
            Box(
                Modifier.padding(end = u * 10)
                    .size(u * 85, u * 48)
                    .frame(
                        35,
                        if (checked) fill(Color(0xff717b36)) else if (night) line else Color(0xffddcbb0),
                    )
                    .padding(u * 5),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(Modifier.size(u * 38).background(Color(0xfffffaf0), CircleShape))
            }
    }
}

private fun Folio.offline() = vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 2))

@Composable
private fun Folio.BookBanner(
    title: String,
    details: String,
    x: Int,
    y: Int,
    w: Int,
    h: Int,
    about: Boolean = false,
    click: () -> Unit,
) {
    // The whole stack, sprigs and the cast shadow fit inside the trailing slot.
    Box(
        Modifier.fillMaxWidth()
            .frame(29, Color.Transparent)
            .clickable(role = Role.Button, onClick = click)
    ) {
        val pad = if (about) 9 else 53
        if(night) NightInset(Moon.BridgeBooks, Modifier.matchParentSize()) else Paint(
            x,
            y,
            w,
            h,
            Modifier.align(Alignment.CenterEnd)
                .padding(end = u * pad)
                .width(u * (w * 828f / sheet.width))
                .alpha(if (s.quietArtwork) .45f else 1f)
                .featherWatercolor(.1f, .09f, .14f, .12f),
        )
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = u * (if (about) 154 else 133))
                .padding(horizontal = u * 24),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (about) Sprig(Modifier.size(u * 51, u * 70), night)
            Column(Modifier.weight(1f).padding(start = u * 8)) {
                Line(title, if (about) 46 else 33, color = if (about) green else ink)
                Gap(6)
                Line(details, if (about) 20 else 22, serif = false)
            }
            if (!about) Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, 39)
        }
    }
}

private data class SettingDestination(
    val id: Int,
    val title: String,
    val sub: String,
    val icon: ImageVector,
    val y: Int,
    val keywords: String = "",
)

@Composable
internal fun Folio.SettingsHome() {
    var query by rememberSaveable { mutableStateOf("") }
    PersonalHeader("Settings", "A little care for your journey.", 441)
    val preferences =
        listOf(
            SettingDestination(
                1,
                "Appearance & Accessibility",
                "Themes, text size and readability",
                Icons.Outlined.Visibility,
                705,
                "dark light contrast line spacing font artwork touch motion",
            ),
            SettingDestination(
                2,
                "Language & Input",
                "Languages, keyboard and translation",
                Icons.Outlined.Translate,
                828,
                "native pronunciation speech selection",
            ),
        )
    val support =
        listOf(
            SettingDestination(
                4,
                "Privacy & Data",
                "Offline storage, history and data controls",
                Icons.Outlined.Shield,
                1063,
                "private focus delete clear export permissions policy",
            ),
            SettingDestination(
                8,
                "Help & About",
                "Guides, support and app information",
                Icons.AutoMirrored.Outlined.MenuBook,
                1186,
                "feedback faq licences version",
            ),
        )
    val extra =
        listOf(
            SettingDestination(
                6,
                "Notifications",
                "Reminders and daily words",
                Icons.Outlined.NotificationsNone,
                0,
            ),
            SettingDestination(
                5,
                "Backup & restore",
                "Export notes and vocabulary",
                Icons.Outlined.CloudUpload,
                0,
            ),
            SettingDestination(
                3,
                "Storage",
                "Dictionary and temporary files",
                Icons.Outlined.Storage,
                0,
            ),
        )
    Column(Modifier.padding(horizontal = u * 31)) {
        SearchPill("Search settings…", query, { query = it }, emptyList())
        val groups =
            listOf(
                "Preferences" to preferences,
                "Privacy & support" to support,
                "More settings" to extra,
            )
        val downloads =
            matchesPreference(query, "Offline ready Manage your downloaded languages packs")
        var found = false
        groups.forEachIndexed { i, (group, items) ->
            val rows =
                items.filter { matchesPreference(query, group, it.title, it.sub, it.keywords) }
            if (rows.isNotEmpty() && (i != 2 || query.isNotBlank())) {
                found = true
                GroupLabel(group, 35)
                Gap(12)
                Panel {
                    rows.forEachIndexed { n, r ->
                        if (n > 0) Rule()
                        Preference(r.y, r.icon, r.title, r.sub, 122) { vm.openSettingsPage(r.id) }
                    }
                }
            }
        }
        if (downloads) {
            Gap(45)
            BookBanner(
                "Offline ready",
                "Manage your downloaded languages",
                502,
                1290,
                331,
                130,
                click = ::offline,
            )
        }
        if (!found && !downloads) {
            Gap(28)
            Label("No settings found. Try “font” or “history”.", 26, true)
        }
        if (query.isBlank()) {
            Gap(36)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = u * 207),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { Rule() }
                Line("Lexora", 28, Modifier.padding(horizontal = u * 25), green, italic = true)
                Box(Modifier.weight(1f)) { Rule() }
            }
        }
    }
}

@Composable
private fun Folio.SizeControl() {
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
    Row(
        Modifier.heightIn(min = if (s.largeTargets) 64.dp else u * 106),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Mark(812, Icons.Outlined.FormatSize)
        Rule(true)
        Column(Modifier.weight(1f).padding(start = u * 27, end = u * 19, top = u * 5)) {
            Line("Text size", 30)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Line("A", 25, color = green)
                Slider(
                    points.toFloat(),
                    { update(it.roundToInt()) },
                    Modifier.weight(1f)
                        .height(if (s.largeTargets) 48.dp else u * 52)
                        .semantics { contentDescription = "Reading text size" }
                        .drawWithContent {
                            val inset = (u * 16).toPx()
                            val y = size.height / 2
                            val end = size.width - inset
                            val x = inset + (end - inset) * (points - 28) / 18f
                            drawLine(
                                line,
                                Offset(inset, y),
                                Offset(end, y),
                                (u * 7).toPx(),
                                StrokeCap.Round,
                            )
                            drawLine(
                                green,
                                Offset(inset, y),
                                Offset(x, y),
                                (u * 7).toPx(),
                                StrokeCap.Round,
                            )
                            drawCircle(green, inset, Offset(x, y))
                            drawCircle(surface, inset * .8f, Offset(x, y))
                        },
                    valueRange = 28f..46f,
                    steps = 17,
                )
                Line("A", 41, color = green)
            }
        }
        Rule(true)
        Line(
            if (points == 35) "Default" else "$points",
            22,
            Modifier.width(u * 130)
                .clickable(onClickLabel = "Reset text size") { update(35) }
                .padding(vertical = u * 26),
            serif = false,
            center = true,
        )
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
    PersonalHeader("Appearance & Accessibility", "Comfort in every word.", 386)
    Column(Modifier.padding(horizontal = u * 30)) {
        GroupLabel("Appearance", 10)
        Panel {
            Preference(
                492,
                Icons.Outlined.LightMode,
                "Theme",
                when {
                    s.followsSystemTheme -> "System"
                    night -> "Dark"
                    else -> "Light"
                },
                91,
            ) {
                vm.openSettingsPage(THEME_PICKER)
            }
            Rule()
            Box {
                Preference(
                    600,
                    Icons.Outlined.Image,
                    "Artwork",
                    if (s.quietArtwork) "Subtle illustrations" else "Full illustrations",
                    91,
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
                    923,
                    Icons.Outlined.TextFormat,
                    "Reading font",
                    if (font == "Literary serif") "Classic serif" else font,
                    92,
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
                    1027,
                    Icons.Outlined.FormatLineSpacing,
                    "Line spacing",
                    if (spacious) "Spacious" else "Comfortable",
                    92,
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
                1226,
                Icons.Outlined.Contrast,
                "High contrast",
                height = 91,
                checked = s.highContrast,
            ) {
                vm.displayAccess(!s.highContrast, s.largeTargets)
            }
            Rule()
            Preference(
                1317,
                Icons.Outlined.MotionPhotosOff,
                "Reduce motion",
                height = 91,
                checked = motion,
            ) {
                motion = !motion
                prefs.edit().putBoolean("reduceMotion", motion).apply()
            }
            Rule()
            Preference(
                1409,
                Icons.Outlined.TouchApp,
                "Larger touch targets",
                height = 91,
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
    PersonalHeader("Language & Input", "Make every language\nfeel closer.", 426)
    Column(Modifier.padding(horizontal = u * 32)) {
        GroupLabel("Languages", 0)
        Panel {
            Preference(569, Icons.Outlined.Language, "App language", "English") {
                panel = "App language"
            }
            Rule()
            Preference(689, Icons.Outlined.Translate, "Native language", name(native)) {
                vm.openChild(ChildPage(ChildKind.ONBOARDING, index = 1))
            }
            Rule()
            Preference(805, Icons.Outlined.SwapHoriz, "Preferred translation", direction) {
                vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1))
            }
        }
        GroupLabel("Input & pronunciation")
        Panel {
            Preference(1037, Icons.Outlined.Keyboard, "Keyboard languages", keyboards) {
                context.launchPreference(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
            Rule()
            Box {
                val options = mapOf("en-GB" to "British English", "en-US" to "American English")
                Preference(
                    1150,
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
                1266,
                Icons.Outlined.TextFields,
                "Text selection actions",
                "Dictionary and translation",
            ) {
                vm.openChild(ChildPage(ChildKind.ONBOARDING, index = 4))
            }
        }
        GroupLabel("Offline languages")
        BookBanner(
            "Manage language packs",
            "Access languages without internet",
            528,
            1443,
            230,
            126,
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
    PersonalHeader("Privacy & Data", "Your words, your privacy.", 433)
    Column(Modifier.padding(horizontal = u * 32)) {
        GroupLabel(
            "Privacy",
            0,
            listOf(
                "Manage activity history" to
                    {
                        vm.openChild(ChildPage(ChildKind.HISTORY, index = 2))
                    },
                (if (s.recordsSearchHistory) "Stop recording searches" else "Record searches") to
                    {
                        vm.setHistoryRecording(!s.recordsSearchHistory, s.recordsViewedHistory)
                    },
                (if (s.recordsViewedHistory) "Stop recording viewed words"
                else "Record viewed words") to
                    {
                        vm.setHistoryRecording(s.recordsSearchHistory, !s.recordsViewedHistory)
                    },
            ),
        )
        Panel {
            Preference(
                570,
                Icons.Outlined.DarkMode,
                "Private focus mode",
                "Pause activity history",
                checked = s.privateFocus,
            ) {
                vm.activityPreference(!s.privateFocus, s.activityEnabled)
            }
            Rule()
            Preference(
                689,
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
                805,
                Icons.Outlined.Shield,
                "App permissions",
                "Review access and integrations",
            ) {
                context.launchPreference(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                )
            }
        }
        GroupLabel("Data management")
        Panel {
            Preference(
                1036,
                Icons.Outlined.Download,
                "Offline storage",
                "Manage downloaded language packs",
            ) {
                offline()
            }
            Rule()
            Preference(
                1154,
                Icons.Outlined.Upload,
                "Export your data",
                "Save a copy of your library",
            ) {
                vm.openSettingsPage(5)
            }
            Rule()
            Preference(
                1267,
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
            Preference(1423, Icons.Outlined.Description, "Privacy policy") {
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
    PersonalHeader("Help & About", "A little guidance\nalong the way.", 350)
    val subjects =
        listOf(
            SettingDestination(
                0,
                "Getting started",
                "Explore the essentials",
                Icons.AutoMirrored.Outlined.MenuBook,
                632,
                "welcome onboarding",
            ),
            SettingDestination(
                1,
                "Offline & language packs",
                "Download and manage languages",
                Icons.Outlined.Download,
                748,
            ),
            SettingDestination(
                2,
                "Phone-wide companion",
                "Text selection and sharing",
                Icons.Outlined.PhoneAndroid,
                852,
            ),
        )
    val support =
        listOf(
            SettingDestination(
                3,
                "Frequently asked questions",
                "Find quick answers",
                Icons.AutoMirrored.Outlined.HelpOutline,
                1101,
                "FAQ",
            ),
            SettingDestination(
                4,
                "Send feedback",
                "Help us improve Lexora",
                Icons.Outlined.ChatBubbleOutline,
                1213,
                "bug issue",
            ),
            SettingDestination(
                5,
                "About Lexora",
                "Our story and open-source credits",
                Icons.Outlined.Info,
                1314,
                "version licences licenses",
            ),
        )
    val guides =
        helpEntries.indices.filter { i ->
            val item = helpEntries[i]
            matchesPreference(query, item.topic, item.question, item.answer)
        }
    Column(Modifier.padding(horizontal = u * 32)) {
        Gap(12)
        SearchPill("Search for help…", query, { query = it }, emptyList())
        var found = false
        for ((group, items) in
            listOf("Help centre" to subjects, "Support & information" to support)) {
            val rows =
                items.filter { matchesPreference(query, group, it.title, it.sub, it.keywords) }
            if (rows.isNotEmpty()) {
                found = true
                GroupLabel(group, 39)
                Gap(13)
                Panel {
                    rows.forEachIndexed { n, r ->
                        if (n > 0) Rule()
                        Preference(r.y, r.icon, r.title, r.sub, 102) {
                            when (r.id) {
                                0 -> vm.openChild(ChildPage(ChildKind.ONBOARDING, index = 0))
                                1 -> offline()
                                2 -> vm.openChild(ChildPage(ChildKind.ONBOARDING, index = 4))
                                else -> panel = r.title
                            }
                        }
                    }
                }
            }
        }
        if (query.isBlank()) {
            Gap(58)
            BookBanner(
                "Lexora",
                "Language, learning and discovery.",
                456,
                1439,
                354,
                149,
                about = true,
            ) {
                panel = "About Lexora"
            }
        } else if (guides.isNotEmpty()) {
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
                    Option("Open-source credits") {
                        panel = ""
                        vm.openSettingsPage(20)
                    }
                }
                else ->
                    helpEntries.forEachIndexed { i, item -> Option(item.question) { openGuide(i) } }
            }
        }
}
