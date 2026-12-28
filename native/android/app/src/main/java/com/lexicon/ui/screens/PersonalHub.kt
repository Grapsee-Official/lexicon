package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.unit.*
import com.lexicon.data.*
import com.lexicon.ui.theme.LongFontFamily

@Composable
internal fun Folio.PersonalHeader(
    title: String,
    subtitle: String,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
    done: (() -> Unit)? = null,
    back: () -> Unit = vm::navigateBack,
) {
    var show by remember { mutableStateOf(false) }
    PageHeading(title,subtitle,back=s.childPage!=null,onBack=back) {
        if (done!=null) TextButton(onClick=done) {
            Symbol(Icons.Outlined.Check,null,36)
            Label("Done",28,color=green)
        }
        if(actions.isNotEmpty()) Box {
            ButtonIcon(Icons.Outlined.MoreHoriz,"More options"){show=true}
            FolioMenu(show,{show=false},actions)
        }
    }
}

@Composable
internal fun Folio.FolioMenu(
    open: Boolean,
    close: () -> Unit,
    actions: List<Pair<String, () -> Unit>>,
) {
    DropdownMenu(open, close, Modifier.background(surface)) {
        actions.forEach { (name, run) ->
            DropdownMenuItem(
                text = { Text(name, color = ink, fontFamily = LongFontFamily) },
                onClick = {
                    close()
                    run()
                },
            )
        }
    }
}

@Composable
internal fun Folio.Rule(vertical: Boolean = false, n: Int = 56) {
    Spacer(
        if (vertical) Modifier.width(u * 2).height(u * n).background(line)
        else Modifier.fillMaxWidth().height(u * 2).background(line)
    )
}

@Composable
internal fun Folio.Pill(
    text: String,
    filled: Boolean = false,
    icon: ImageVector? = null,
    action: () -> Unit,
) {
    val fg = if (filled) onFill else green
    Row(
        Modifier.frame(50, if (filled) fill(Color(0xff687445)) else Color.Transparent)
            .clickable(role = Role.Button, onClick = action)
            .heightIn(min = if (s.largeTargets) 56.dp else 48.dp)
            .padding(horizontal = if (night) 20.dp else u * 26, vertical = u * 14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 6.dp).size(18.dp), tint = fg)
        Line(text, 22, color = fg, serif = false)
    }
}

@Composable
internal fun Folio.Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        if (night) Modifier.fillMaxWidth().ledgerEdges(s.highContrast).padding(horizontal = 3.dp)
        else Modifier.fillMaxWidth().frame(25, surface.copy(.48f)).padding(horizontal = u * 21),
        content = content,
    )
}

@Composable
private fun Folio.Setting(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    run: () -> Unit,
) = PreferenceRow(s, icon, title, subtitle, click = run)

@Composable
private fun Folio.SectionName(title: String) {
    SettingsSection(title, ink, Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp))
}

@Composable
internal fun Folio.languages(): List<StudioLanguage> =
    remember(s.catalogInfo) {
        (listOf(StudioLanguage("en", "English")) +
                s.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code, it.name) } +
                LexiconData.thirtySixLanguages.map { StudioLanguage(it.second, it.first) })
            .distinctBy { it.code }
            .sortedBy { it.name }
    }

@Composable
internal fun Folio.PersonalHub(profile: Boolean) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("personal_profile", 0)
    val pair = context.getSharedPreferences("language_pair", 0)
    val name = prefs.getString("name", "").orEmpty().ifBlank { "Curious Soul" }
    var panel by remember { mutableStateOf("") }
    val langs = languages()
    fun language(code: String) = langs.firstOrNull { it.code == code }?.name ?: code
    fun setup(i: Int) = vm.openChild(ChildPage(ChildKind.ONBOARDING, index = i))
    fun settings(i: Int) = vm.openSettingsPage(i)
    fun history() = vm.openChild(ChildPage(ChildKind.HISTORY, index = 1))
    fun edit() {
        if (profile) setup(5) else vm.openProfile()
    }
    PersonalHeader(
        if (profile) "Profile & Account" else "More",
        if (profile) "Your language journey,\nyour way." else "Make Lexora your own.",
    )
    Column(Modifier.padding(horizontal = u * 32)) {
        ProfileLink(name, s, edit = profile, action = ::edit)
        if (profile) {
            SectionName("Your language journey")
            Panel {
                Setting(
                    Icons.Outlined.Language,
                    "Native language",
                    language(
                        pair.getString("native", null)
                            ?: prefs.getString("language", "en").orEmpty()
                    ),
                ) {
                    setup(1)
                }
                Rule()
                val learning =
                    prefs.getStringSet("learning", null)
                        ?: listOfNotNull(
                                pair.getString("source", "en"),
                                pair.getString("target", null),
                            )
                            .filter { it.isNotBlank() }
                            .toSet()
                Setting(
                    Icons.Outlined.Translate,
                    "Learning languages",
                    learning.joinToString(", ") { language(it) }.ifBlank { "Choose languages" },
                ) {
                    setup(2)
                }
            }
            SectionName("Account & backup")
            Panel {
                Setting(Icons.Outlined.Settings, "Settings", "Appearance, languages and privacy") { settings(0) }
                Rule()
                Setting(Icons.Outlined.PersonOutline, "Account details", "Manage your account") {
                    panel = "Account details"
                }
                Rule()
                Setting(Icons.Outlined.CloudUpload, "Backup & restore", "Manage local backup files") {
                    settings(5)
                }
                Rule()
                Setting(
                    Icons.Outlined.FileDownload,
                    "Export your data",
                    "Take your library with you",
                ) {
                    panel = "Export your data"
                }
            }
            Gap(32)
            Panel {
                Setting(
                    Icons.Outlined.Security,
                    "Privacy & data",
                    "Manage your personal information",
                ) {
                    settings(4)
                }
            }
        } else {
            SectionName("Preferences")
            Panel {
                Setting(Icons.Outlined.Settings, "Settings", "All preferences and device controls") { settings(0) }
                Rule()
                Setting(Icons.Outlined.Palette, "Appearance", "Light, dark and reading themes") {
                    settings(1)
                }
                Rule()
                Setting(Icons.Outlined.Translate, "Language & Input", "Your preferred languages") {
                    settings(2)
                }
                Rule()
                Setting(
                    Icons.Outlined.NotificationsNone,
                    "Notifications",
                    "Reminders and daily words",
                ) {
                    settings(6)
                }
            }
            SectionName("Your Lexora")
            Panel {
                Setting(
                    Icons.AutoMirrored.Outlined.MenuBook,
                    "Offline library",
                    "Downloaded language packs",
                ) {
                    vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 2))
                }
                Rule()
                Setting(Icons.Outlined.Security, "Privacy & data", "Control your information") {
                    settings(4)
                }
                Rule()
                Setting(
                    Icons.Outlined.FilterNone,
                    "Phone-wide companion",
                    "Text selection and sharing",
                ) {
                    setup(4)
                }
            }
            Gap(18)
            Panel {
                Setting(Icons.AutoMirrored.Outlined.HelpOutline, "Help & about") {
                    settings(8)
                }
            }
            Gap(35)
            Panel {
                Setting(
                    Icons.Outlined.History,
                    "Activity History",
                    "Revisit words, books and notes",
                ) {
                    history()
                }
                Rule()
                Setting(
                    Icons.Outlined.School,
                    "Learning & Practice",
                    "Review your flashcards",
                ) {
                    vm.openChild(ChildPage(ChildKind.PRACTICE))
                }
                Rule()
                Setting(
                    Icons.Outlined.Explore,
                    "Explore all tools",
                    "Reading, languages, translation and writing",
                ) {
                    vm.navigate(ScreenRoute.EXPLORE)
                }
                Rule()
                Setting(
                    Icons.Outlined.WavingHand,
                    "Welcome & Onboarding",
                    "Revisit your introduction",
                ) {
                    setup(0)
                }
            }
        }
    }
    if (panel.isNotEmpty())
        Sheet(panel, { panel = "" }) {
            if (panel == "Account details") {
                Text(name, fontFamily = LongFontFamily)
                Text("Local profile on this device. Backups are saved to files you choose.")
                Text(
                    "${s.notes.size} notes · ${s.savedWordIds.size} bookmarks · ${s.studyLists.size} study lists"
                )
                Option("Edit profile") {
                    panel = ""
                    setup(5)
                }
                Option("Activity History") {
                    panel = ""
                    history()
                }
                Option("Interests") {
                    panel = ""
                    setup(3)
                }
                Option("Welcome & Onboarding") {
                    panel = ""
                    setup(0)
                }
            } else
                listOf(9, 10, 12, 13, 14, 15).forEach { i ->
                    Option(settingsPageNames[i]) {
                        panel = ""
                        settings(i)
                    }
                }
        }
}

@Composable
internal fun Folio.Introduction(mode: Int) {
    val ctx = LocalContext.current
    val prefs = ctx.getSharedPreferences("personal_profile", 0)
    val pair = ctx.getSharedPreferences("language_pair", 0)
    val choices = languages()
    val tour = mode == 0
    var step by rememberSaveable { mutableIntStateOf(mode) }
    var name by rememberSaveable { mutableStateOf(prefs.getString("name", "").orEmpty()) }
    var native by rememberSaveable {
        mutableStateOf(
            pair.getString("native", null) ?: prefs.getString("language", "en").orEmpty()
        )
    }
    var learning by rememberSaveable {
        mutableStateOf(
            ArrayList(
                prefs.getStringSet("learning", null)
                    ?: listOfNotNull(pair.getString("source", "en"), pair.getString("target", null))
                        .filter { it.isNotBlank() }
            )
        )
    }
    var interests by rememberSaveable {
        mutableStateOf(ArrayList(prefs.getStringSet("interests", emptySet()).orEmpty()))
    }
    var query by rememberSaveable { mutableStateOf("") }
    fun close() {
        prefs.edit().putBoolean("setupSeen", true).apply()
        vm.navigateBack()
    }
    fun back() {
        if (tour && step > 0) {
            step--
            query = ""
        } else close()
    }
    androidx.activity.compose.BackHandler { back() }
    fun save() {
        when (step) {
            0,
            5 -> prefs.edit().putString("name", name.trim()).apply()
            1 -> {
                prefs.edit().putString("language", native).apply()
                pair.edit().putString("native", native).apply()
            }
            2 -> {
                prefs.edit().putStringSet("learning", learning.toSet()).apply()
                if (
                    tour &&
                        learning.isNotEmpty() &&
                        learning.first() != native &&
                        pair.getString("target", "").isNullOrBlank()
                ) {
                    val src = learning.first()
                    val prev =
                        pair.getString("preferredPairs", "").orEmpty().split(",").filter {
                            it.contains(":")
                        }
                    pair
                        .edit()
                        .putString("source", src)
                        .putString("sourceName", choices.find { it.code == src }?.name ?: src)
                        .putString("target", native)
                        .putString(
                            "preferredPairs",
                            (listOf("$src:$native") + prev).distinct().take(20).joinToString(","),
                        )
                        .apply()
                }
            }
            3 -> prefs.edit().putStringSet("interests", interests.toSet()).apply()
        }
        if (tour && step < 4) {
            step++
            query = ""
        } else close()
    }
    val title =
        listOf(
            "Welcome to Lexora",
            "Native language",
            "Your languages",
            "Your interests",
            "Your companion",
            "Edit profile",
        )[step.coerceIn(0, 5)]
    PersonalHeader(title, "Words. Wisdom.\nWorlds.", back = ::back)
    Column(Modifier.padding(horizontal = u * 42).navigationBarsPadding()) {
        if (tour) {
            Gap(24)
            Meter((step + 1) / 5f, Modifier.fillMaxWidth())
            Gap(26)
        }
        when (step) {
            0,
            5 -> {
                SectionName(if (tour) "Make yourself at home" else "Your name")
                Label(
                    if (tour)
                        "A place for the words you find, the books you love and the thoughts you want to keep."
                    else "This profile stays on your device.",
                    30,
                    true,
                )
                Gap(34)
                BasicTextField(
                    name,
                    { name = it.take(80) },
                    Modifier.fillMaxWidth().frame(44).padding(u * 28).semantics {
                        contentDescription = "Display name"
                    },
                    singleLine = true,
                    textStyle =
                        TextStyle(color = ink, fontSize = size(32), fontFamily = LongFontFamily),
                    cursorBrush = SolidColor(green),
                    decorationBox = { field ->
                        Box {
                            if (name.isBlank()) Line("Your name (optional)", 28, color = green)
                            field()
                        }
                    },
                )
                Gap(30)
                if (tour)
                    Panel {
                        Setting(
                            Icons.AutoMirrored.Outlined.MenuBook,
                            "Discover",
                            "Look up words and explore languages",
                        ) {
                            vm.navigate(ScreenRoute.DICTIONARY_HOME)
                        }
                        Rule()
                        Setting(
                            Icons.Outlined.AutoStories,
                            "Read",
                            "Open a classic or import a document",
                        ) {
                            vm.openChild(ChildPage(ChildKind.READING_LIBRARY))
                        }
                        Rule()
                        Setting(
                            Icons.Outlined.School,
                            "Remember",
                            "Keep notes and practise with flashcards",
                        ) {
                            openCards()
                        }
                    }
            }
            1,
            2 -> {
                SectionName(
                    if (step == 1) "Which language feels like home?" else "What are you learning?"
                )
                if (step == 2)
                    Label(
                        learning
                            .joinToString(", ") { code ->
                                choices.find { it.code == code }?.name ?: code
                            }
                            .ifBlank { "Choose one or more languages." },
                        25,
                        true,
                        green,
                    )
                Gap(16)
                SearchPill("Find a language", query, { query = it }, emptyList())
                Gap(20)
                Column(Modifier.height(u * 560).verticalScroll(rememberScrollState())) {
                    choices
                        .filter { it.name.contains(query, true) || it.code.equals(query, true) }
                        .forEach { lang ->
                            val selected =
                                if (step == 1) native == lang.code else lang.code in learning
                            Row(
                                Modifier.fillMaxWidth().height(u * 87).clickable {
                                    if (step == 1) native = lang.code
                                    else
                                        learning =
                                            ArrayList(
                                                if (selected) learning - lang.code
                                                else learning + lang.code
                                            )
                                },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Line(lang.name, 29, Modifier.weight(1f))
                                Symbol(
                                    if (selected) Icons.Outlined.CheckCircle
                                    else Icons.Outlined.Circle,
                                    if (selected) "Selected" else null,
                                    36,
                                )
                            }
                            Rule()
                        }
                }
                if (!tour && step == 2)
                    Pill("Translation directions") {
                        vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1))
                    }
            }
            3 -> {
                SectionName("What brings you here?")
                listOf("Reading", "Writing", "Translation", "Communication", "Study").forEach {
                    option ->
                    Gap(14)
                    val picked = option in interests
                    Pill(option, picked, if (picked) Icons.Outlined.Check else Icons.Outlined.Add) {
                        interests =
                            ArrayList(if (picked) interests - option else interests + option)
                    }
                }
            }
            else -> {
                SectionName("Beyond the library")
                Label(
                    "Select a word in another app and choose Lexora from the text menu. You can also share a passage with Lexora or paste it here.",
                    30,
                    true,
                )
                Gap(36)
                Panel {
                    Setting(Icons.Outlined.TextFields, "Try a sample", "Look up serendipity") {
                        vm.openChild(
                            ChildPage(
                                ChildKind.TRANSLATION_STUDIO,
                                "serendipity",
                                5,
                                sourceCode = "en",
                            )
                        )
                    }
                    Rule()
                    Setting(Icons.Outlined.ContentPaste, "Open companion", "Paste a passage") {
                        vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 5))
                    }
                }
                Gap(30)
                Label(
                    "Lexora receives only the text or file you send. Available actions depend on the app you’re using.",
                    24,
                    color = green,
                )
            }
        }
        Gap(48)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Pill(
                when {
                    !tour -> "Done"
                    step == 0 -> "Begin my journey"
                    step == 4 -> "Enter the library"
                    else -> "Continue"
                },
                true,
                Icons.AutoMirrored.Outlined.ArrowForward,
            ) {
                save()
            }
            if (tour && step < 4)
                Line("Skip setup", 24, Modifier.clickable { close() }.padding(u * 28), green)
        }
    }
}

@Composable
internal fun Folio.Appearance() {
    val context = LocalContext.current
    val store = context.getSharedPreferences("reader_library", 0)
    val prefs = context.getSharedPreferences("appearance", 0)
    var font by remember {
        mutableStateOf(store.getString("readerFont", "Literary serif").orEmpty())
    }
    var motion by remember { mutableStateOf(prefs.getBoolean("reduceMotion", false)) }
    var show by remember { mutableStateOf(false) }
    PersonalHeader("Appearance & Themes", "")
    Column(Modifier.padding(horizontal = 16.dp)) {
        SectionName("App theme")
        ThemeChoices(vm, s)
        SectionName("Reading appearance")
        Panel {
            SizeControl()
            Rule()
            Box {
                Setting(Icons.Outlined.TextFormat, "Reading font", font) { show = true }
                FolioMenu(
                    show,
                    { show = false },
                    listOf("Literary serif", "System serif").map { label ->
                        label to
                            {
                                font = label
                                store.edit().putString("readerFont", font).apply()
                                Unit
                            }
                    },
                )
            }
        }
        SectionName("Display preferences")
        Panel {
            fun reduce() {
                motion = !motion
                prefs.edit().putBoolean("reduceMotion", motion).apply()
            }
            PreferenceRow(s, Icons.Outlined.MotionPhotosOff, "Reduce motion", checked = motion, click = ::reduce)
            Rule()
            Setting(
                Icons.Outlined.Image,
                "Artwork",
                if (s.quietArtwork) "Subtle illustrations" else "Full illustrations",
            ) {
                vm.setQuietArtwork(!s.quietArtwork)
            }
        }
    }
}
