package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.unit.*
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.LongFontFamily

@Composable
internal fun Folio.PersonalHeader(
    title: String,
    subtitle: String,
    bottom: Int,
    dynamic: Boolean = false,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
    done: (() -> Unit)? = null,
    back: () -> Unit = vm::navigateBack,
) {
    val scale = 828f / sheet.width
    val live = night || dynamic || s.quietArtwork || s.highContrast
    val short = sheet.width == 934
    val access = bottom == 386
    val appearance = bottom == 360 || access
    val h = u * ((bottom - 60) * scale)
    var show by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().height(h)) {
        if(night) Moonrise(Modifier.matchParentSize()) else
        // Keep the entire daylight landscape behind the personalised title.
        Paint(
            0,
            60,
            sheet.width,
            bottom - 60,
            Modifier.fillMaxWidth()
                .featherWatercolor(0f, .048f, 0f, .023f)
                .alpha(if (s.quietArtwork && live) .45f else 1f)
                .drawWithContent {
                    drawContent()
                    if (!night) {
                        // Continue the clear area behind the real Android indicators
                        // into the treetops, tapering only the paper at this corner.
                        val center = Offset(size.width * .89f, 0f)
                        scale(1f, .155f, center) {
                            drawCircle(
                                Brush.radialGradient(
                                    0f to paper,
                                    .66f to paper,
                                    1f to Color.Transparent,
                                    center = center,
                                    radius = size.width * .18f,
                                ),
                                size.width * .18f,
                                center,
                            )
                        }
                    }
                    if (access) {
                        // The first section's tiny sprig starts underneath the final petals.
                        // Fade that corner alone, preserving the whole right-hand flower bed.
                        drawRect(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, paper),
                                startY = size.height * .925f,
                                endY = size.height * .95f,
                            ),
                            size = androidx.compose.ui.geometry.Size(size.width * .11f, size.height),
                        )
                    }
                    if (live) {
                        val px = size.width / sheet.width
                        // Wash out the original type in soft, overlapping ellipses so the
                        // village and flowers fade into paper without rectangular seams.
                        fun washAt(x: Float, y: Float, rx: Float, ry: Float) {
                            val center = Offset(x * px, (y - 60) * px)
                            scale(1f, ry / rx, center) {
                                drawCircle(
                                    Brush.radialGradient(
                                        0f to paper,
                                        .77f to paper,
                                        1f to Color.Transparent,
                                        center = center,
                                        radius = rx * px,
                                    ),
                                    rx * px,
                                    center,
                                )
                            }
                        }
                        val titleEnd =
                            when {
                                access -> 357f
                                bottom == 441 -> 271f
                                short -> 422f
                                appearance -> 312f
                                bottom == 421 && title == "More" -> 208f
                                bottom == 426 && done != null -> 305f
                                else -> 390f
                            }
                        washAt(
                            titleEnd * .46f,
                            if (appearance) 175f else 199f,
                            titleEnd * .74f,
                            if (appearance) 159f else 139f,
                        )
                        washAt(143f, if (short) 272f else 258f, if (short) 282f else 254f, 108f)
                        washAt(55f, 105f, 110f, 92f)
                        if (done != null || actions.isNotEmpty())
                            washAt(
                                sheet.width - (if (done != null) 90f else 63f),
                                110f,
                                if (done != null) 137f else 90f,
                                82f,
                            )
                    }
                }
                .semantics { if (!live) contentDescription = "$title. $subtitle" },
        )
        if (live)
            Column(
                Modifier.padding(start = u * 31, top = u * (if (appearance) 64 else 89))
                    .width(u * 350)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sprig(Modifier.size(u * 41, u * 54), night)
                    Spacer(Modifier.width(u * 10))
                    if (appearance)
                        Label(
                            if (access) "Appearance &\nAccessibility" else "Appearance &\nThemes",
                            32,
                            true,
                            ink,
                        )
                    else
                        Line(
                            title,
                            when {
                                title.length > 17 -> 28
                                title.length > 13 -> 32
                                else -> 38
                            },
                            Modifier.weight(1f),
                            if (night) ink else green,
                        )
                }
                Gap(if (appearance) 9 else 12)
                Label(
                    subtitle,
                    if (short) 22 else 23,
                    true,
                    if (night) ink else green,
                    Modifier.padding(start = u * 11).width(u * (if (night) 330 else 277)),
                )
            }
        Box(
            Modifier.offset(u * 13, u * (if (appearance) 0 else 6))
                .size(u * 84)
                .semantics { contentDescription = "Back" }
                .clickable(onClick = back),
            contentAlignment = Alignment.Center,
        ) {
            if (live) Symbol(Icons.AutoMirrored.Outlined.ArrowBack, null, 36)
        }
        if (done != null || actions.isNotEmpty())
            Box(Modifier.align(Alignment.TopEnd).padding(end = u * 18, top = u * 4)) {
                Box(
                    Modifier.size(u * (if (done != null) 140 else 84), u * 84)
                        .semantics {
                            contentDescription = if (done != null) "Done" else "More options"
                        }
                        .clickable { if (done != null) done() else show = true },
                    contentAlignment = Alignment.Center,
                ) {
                    if (live) {
                        if (done != null) Line("✓ Done", 26, color = green)
                        else Symbol(Icons.Outlined.MoreHoriz, null, 45)
                    }
                }
                FolioMenu(show, { show = false }, actions)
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
            .clickable(onClick = action)
            .padding(horizontal = u * 26, vertical = u * 14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(u * 31).padding(end = u * 4), tint = fg)
        Line(text, 22, color = fg, serif = false)
    }
}

@Composable
internal fun Folio.Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().frame(25, surface.copy(.48f)).padding(horizontal = u * 21),
        content = content,
    )
}

@Composable
private fun Folio.Setting(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    compact: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    run: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(u * if (compact) 92 else 113).clickable(onClick = run),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(u * 114), contentAlignment = Alignment.Center) {
            Symbol(icon, null, if (compact) 47 else 54)
        }
        Rule(true, if (compact) 53 else 65)
        Column(Modifier.weight(1f).padding(horizontal = u * 29)) {
            Line(title, if (compact) 29 else 33)
            if (subtitle.isNotEmpty()) {
                Gap(3)
                Line(subtitle, 22, color = ink, serif = false)
            }
        }
        if (trailing != null) trailing()
        else Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, 43)
    }
}

@Composable
private fun Folio.SectionName(title: String) {
    Gap(16)
    Row(Modifier.height(u * 76), verticalAlignment = Alignment.CenterVertically) {
        Sprig(Modifier.size(u * 45, u * 60), night)
        Line(title, if (title.length > 26) 33 else 39, Modifier.padding(start = u * 11))
    }
    Gap(5)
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
        421,
    )
    Column(Modifier.padding(horizontal = u * 32)) {
        Row(
            Modifier.fillMaxWidth()
                .height(u * 146)
                .shadow(u * 6, RoundedCornerShape(u * 33))
                .frame(33)
                .clickable { edit() }
                .padding(horizontal = u * 22),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if(night) Nocturne(if(profile) Moon.Lavender else Moon.Leaf,Modifier.size(u*112).clip(CircleShape)) else Paint(54, 441, 118, 118, Modifier.size(u * 112).clip(CircleShape))
            Spacer(Modifier.width(u * 20))
            Rule(true, 98)
            Column(Modifier.weight(1f).padding(start = u * 23)) {
                Line(name, 38)
                Gap(5)
                Line(
                    if (profile) "Personal profile" else "Your personal space",
                    23,
                    color = green,
                    serif = false,
                )
            }
            if (profile) Pill("Edit") { edit() }
            else Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Open profile", 44)
        }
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
                Setting(Icons.Outlined.CloudUpload, "Sync & backup", "Keep your discoveries safe") {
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
            Box(Modifier.fillMaxWidth()) {
                SectionName("Preferences")
                Row(
                    Modifier.align(Alignment.CenterEnd).clickable { settings(0) }.padding(u * 15),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Symbol(Icons.Outlined.Settings, null, 32)
                    Line(" Settings", 23, color = green, serif = false)
                }
            }
            Panel {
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
                Setting(Icons.AutoMirrored.Outlined.HelpOutline, "Help & about", compact = true) {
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
                    "Flashcards, progress and study plan",
                ) {
                    vm.navigate(ScreenRoute.EXPLORE)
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
    PersonalHeader(title, "Words. Wisdom.\nWorlds.", 421, dynamic = true, back = ::back)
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
            if (tour && step == 0 && !s.quietArtwork) {
                Gap(56)
                if(night) Nocturne(Moon.Village,Modifier.fillMaxWidth().height(u*122)) else Paint(
                    0,
                    1380,
                    934,
                    138,
                    Modifier.fillMaxWidth().featherWatercolor(.15f, .23f, .08f, .08f),
                    artSheet(R.drawable.folio_flashcards),
                )
            }
        }
    }
}

@Composable
internal fun Folio.Appearance() {
    val system = isSystemInDarkTheme()
    val context = LocalContext.current
    val store = context.getSharedPreferences("reader_library", 0)
    val prefs = context.getSharedPreferences("appearance", 0)
    var font by remember {
        mutableStateOf(store.getString("readerFont", "Literary serif").orEmpty())
    }
    var textSize by remember {
        mutableFloatStateOf(
            store
                .getInt("classicSize", if (store.getBoolean("largeType", false)) 40 else 35)
                .toFloat()
        )
    }
    var motion by remember { mutableStateOf(prefs.getBoolean("reduceMotion", false)) }
    var show by remember { mutableStateOf(false) }
    val selected =
        when {
            s.followsSystemTheme -> 2
            night -> 1
            else -> 0
        }
    fun follow() {
        if (s.followsSystemTheme) vm.setDarkMode(night) else vm.followSystemTheme(system)
    }
    @Composable
    fun toggle(value: Boolean, action: () -> Unit) {
        Box(
            Modifier.size(u * 82, u * 46)
                .frame(30, if (value) fill(Color(0xff738052)) else line)
                .semantics { stateDescription = if (value) "On" else "Off" }
                .clickable(onClick = action)
                .padding(u * 4),
            contentAlignment = if (value) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(u * 38).background(Color(0xffFFF7EB), CircleShape))
        }
    }
    PersonalHeader("Appearance & Themes", "A world that feels like home.", 360)
    Column(Modifier.padding(horizontal = u * 32)) {
        SectionName("App theme")
        Gap(31)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(u * 22)) {
            listOf("Light", "Dark", "System").forEachIndexed { i, mode ->
                val active = i == selected
                Box(
                    Modifier.weight(1f)
                        .aspectRatio(1.23f)
                        .clip(RoundedCornerShape(u * 22))
                        .background(if (i == 1) Color(0xff0c302d) else Color(0xfffcebd1))
                        .border(
                            if (active) u * 4 else u,
                            if (active) green else line,
                            RoundedCornerShape(u * 22),
                        )
                        .semantics {
                            contentDescription = mode
                            this.selected = active
                        }
                        .clickable {
                            if (i == 2) vm.followSystemTheme(system) else vm.setDarkMode(i == 1)
                        }
                ) {
                    val x = listOf(48, 317, 579)[i]
                    Art(sheet, x, 503, 228, 185, Modifier.fillMaxSize())
                    if (i == 0)
                        Box(
                            Modifier.align(Alignment.TopEnd)
                                .size(u * 55)
                                .background(Color(0xfffcecd3), CircleShape)
                        )
                    if (active)
                        Icon(
                            Icons.Outlined.CheckCircle,
                            "Selected",
                            Modifier.align(Alignment.TopEnd)
                                .padding(u * 9)
                                .size(u * 38)
                                .background(onFill, CircleShape),
                            tint = Color(0xff626d32),
                        )
                }
            }
        }
        Gap(46)
        SectionName("Reading appearance")
        Gap(20)
        Panel {
            Row(Modifier.height(u * 96), verticalAlignment = Alignment.CenterVertically) {
                Line("ᴀA", 42, Modifier.width(u * 114), green, center = true)
                Rule(true)
                Line("Text size", 29, Modifier.padding(horizontal = u * 25))
                Line("A", 24, color = green)
                Slider(
                    textSize,
                    { textSize = it },
                    Modifier.weight(1f)
                        .semantics { contentDescription = "Reader text size" }
                        .drawWithContent {
                            val inset = (u * 17).toPx()
                            val end = size.width - inset
                            val y = size.height / 2
                            val cx =
                                inset + (end - inset) * ((textSize - 28f) / 18f).coerceIn(0f, 1f)
                            drawLine(
                                line,
                                Offset(inset, y),
                                Offset(end, y),
                                (u * 8).toPx(),
                                StrokeCap.Round,
                            )
                            drawLine(
                                green,
                                Offset(inset, y),
                                Offset(cx, y),
                                (u * 8).toPx(),
                                StrokeCap.Round,
                            )
                            drawCircle(green, inset, Offset(cx, y))
                            drawCircle(surface, inset * .9f, Offset(cx, y))
                        },
                    valueRange = 28f..46f,
                    steps = 17,
                    onValueChangeFinished = {
                        store
                            .edit()
                            .putInt("classicSize", textSize.toInt())
                            .putBoolean("largeType", textSize >= 39)
                            .apply()
                    },
                    colors =
                        SliderDefaults.colors(
                            thumbColor = green,
                            activeTrackColor = green,
                            inactiveTrackColor = line,
                            activeTickColor = Color.Transparent,
                            inactiveTickColor = Color.Transparent,
                        ),
                )
                Line("A", 42, color = green)
            }
            Rule()
            Box {
                Setting(Icons.Outlined.TextFormat, "Reading font", font, true) { show = true }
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
        Gap(43)
        SectionName("Display preferences")
        Gap(24)
        Panel {
            Setting(
                Icons.Outlined.DesktopWindows,
                "Follow system theme",
                if (s.followsSystemTheme) "On" else "Off",
                true,
                { toggle(s.followsSystemTheme, ::follow) },
                ::follow,
            )
            Rule()
            fun reduce() {
                motion = !motion
                prefs.edit().putBoolean("reduceMotion", motion).apply()
            }
            Setting(
                Icons.Outlined.PlayCircleOutline,
                "Reduce motion",
                if (motion) "On" else "Off",
                true,
                { toggle(motion, ::reduce) },
                ::reduce,
            )
            Rule()
            Setting(
                Icons.Outlined.Image,
                "Artwork",
                if (s.quietArtwork) "Subtle illustrations" else "Full countryside illustrations",
                true,
            ) {
                vm.setQuietArtwork(!s.quietArtwork)
            }
        }
    }
}
