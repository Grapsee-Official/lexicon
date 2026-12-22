package com.lexicon.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.components.featherWatercolor
import java.util.Locale
import kotlinx.coroutines.*

private val featured = listOf("en", "it", "es", "fr", "bn", "zh", "ja")

private fun locale(code: String) = Locale.forLanguageTag(code.replace('_', '-'))

private fun nativeName(code: String) =
    locale(code).let { l -> l.getDisplayLanguage(l).replaceFirstChar { it.titlecase(l) } }

private fun languageName(code: String) =
    when (code) {
        "bn" -> "Bengali"
        "zt" -> "Chinese (Traditional)"
        "pb" -> "Portuguese (Brazil)"
        else -> locale(code).getDisplayLanguage(Locale.ENGLISH)
    }

private fun Folio.catalogue() =
    (featured +
            s.catalogInfo?.languages.orEmpty().map { it.code } +
            LexiconData.thirtySixLanguages.map { it.second })
        .distinct()

private fun Folio.offline(code: String = "") = vm.openChild(ChildPage(ChildKind.LANGUAGES, code, 2))

private fun Folio.profile(code: String) = vm.openChild(ChildPage(ChildKind.LANGUAGE, code))

@Composable
internal fun discoveryPrefs() = LocalContext.current.getSharedPreferences("discovery", 0)

private fun badge(code: String) =
    when (code) {
        "bn" -> "ব"
        "zh" -> "中"
        "ja" -> "あ"
        "es" -> "◎"
        else -> code.take(2).replaceFirstChar { it.uppercase() }
    }

@Composable
private fun Folio.Coin(code: String, diameter: Int = 54) {
    if (code in listOf("it", "en"))
        Paint(
            if (code == "it") 445 else 56,
            712,
            50,
            50,
            Modifier.width(u * diameter).clip(CircleShape),
            artSheet(R.drawable.folio_explorer),
        )
    else
        Box(
            Modifier.size(u * diameter).background(fill(Color(0xFF82895C)), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (code == "es")
                Icon(Icons.Outlined.Language, null, Modifier.size(u * 41), onFill)
            else Line(badge(code), 29, color = onFill)
        }
}

@Composable
private fun Folio.Entry(
    name: String,
    detail: String,
    code: String = "",
    icon: ImageVector? = null,
    end: ImageVector = Icons.AutoMirrored.Outlined.ArrowForward,
    click: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .frame(26)
            .clickable(onClick = click)
            .padding(horizontal = u * 22, vertical = if (icon == null) u * 8 else u * 12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon == null) Coin(code)
        else
            Box(
                Modifier.size(u * 60).background(fill(Color(0xFF737F4D)), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, Modifier.size(u * 37), onFill)
            }
        Spacer(Modifier.padding(horizontal = u * 22).size(u * 2, u * 49).background(line))
        Column(Modifier.weight(1f)) {
            Line(name, 28)
            Line(detail, 20, color = green, serif = false)
        }
        Symbol(end, null, 29, Modifier.border(u * 2, line, CircleShape).padding(u * 9))
    }
    Gap(if (icon == null) 8 else 12)
}

@Composable
internal fun Folio.Explorer() {
    val prefs = discoveryPrefs()
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("All") }
    var sorted by rememberSaveable { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(false) }
    var panel by remember { mutableStateOf("") }
    val installed = remember {
        Argos.packs.values.filter { it.installed(context) }.flatMap { it.id.split("_") }.toSet()
    }
    val languages = catalogue()
    val pinned = languages.filter { prefs.getBoolean("pin:$it", it == "en" || it == "it") }
    val visible =
        languages.filter { code ->
            (tab == "All" || (code in installed) == (tab == "Downloaded")) &&
                (languageName(code) + " " + nativeName(code) + " " + code).contains(
                    query.trim(),
                    true,
                )
        }
    val rest =
        visible.filter { it !in pinned }.let { if (sorted) it.sortedBy(::languageName) else it }
    Front(
        "Language Explorer",
        "Discover the languages of our wonderful world.",
        415,
        "Search languages…",
        query,
        { query = it },
        { panel = "Language options" },
        { panel = "Recently viewed" },
    )
    Column(Modifier.padding(horizontal = u * 35)) {
        Gap(13)
        Tags(
            listOf("All", "✓  Downloaded", "↓  Available"),
            when (tab) {
                "Downloaded" -> "✓  Downloaded"
                "Available" -> "↓  Available"
                else -> "All"
            },
        ) {
            tab = it.substringAfterLast(" ")
        }
        Gap(9)
        val yours = pinned.filter { it in visible }
        if (yours.isNotEmpty()) {
            Title("Your languages", "Manage") { panel = "Your languages" }
            Gap(2)
            yours.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(u * 18)) {
                    pair.forEach { code ->
                        Box(Modifier.weight(1f).frame().clickable { profile(code) }) {
                            if(night) Nocturne(Moon.Books,Modifier.align(Alignment.BottomEnd).width(u*108),1f) else Paint(
                                276,
                                699,
                                120,
                                117,
                                Modifier.align(Alignment.BottomEnd)
                                    .width(u * 112)
                                    .featherWatercolor(.07f, .05f, .12f, .06f),
                            )
                            Row(Modifier.padding(start = u * 17, top = u * 17, bottom = u * 18)) {
                                Coin(code, 47)
                                Column(Modifier.padding(start = u * 18).width(u * 191)) {
                                    Line(languageName(code), 27)
                                    Line(nativeName(code), 20, color = green, serif = false)
                                    Gap(7)
                                    Line(
                                        if (code in installed) "✓  Downloaded"
                                        else if (
                                            s.catalogInfo?.languages?.any { it.code == code } ==
                                                true
                                        )
                                            "✓  Dictionary"
                                        else "Bookmarked",
                                        18,
                                        color = green,
                                        serif = false,
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Gap(10)
            }
        }
        if (visible.isEmpty())
            Label(
                if (tab == "Downloaded")
                    "No translation packs found. Open the offline library to download one."
                else "No matching languages.",
                24,
                true,
            )
        if (rest.isNotEmpty()) {
            Gap(3)
            Title("Explore languages", if (sorted) "Featured" else "Sort") { sorted = !sorted }
            Gap(2)
            rest.take(if (all || query.isNotBlank()) Int.MAX_VALUE else 5).forEach { code ->
                Entry(languageName(code), nativeName(code), code) { profile(code) }
            }
            if (query.isBlank() && rest.size > 5)
                Line(
                    if (all) "Show less" else "View all languages",
                    20,
                    Modifier.align(Alignment.End)
                        .clickable { all = !all }
                        .padding(horizontal = u * 9, vertical = u * 3),
                    green,
                    false,
                )
        }
        Gap(9)
        Banner(34, 1465, 760, 201, "Offline language library · Manage downloads") { offline() }
    }
    if (panel.isNotBlank())
        Sheet(panel, { panel = "" }) {
            when (panel) {
                "Recently viewed" -> {
                    val history =
                        languages
                            .filter { prefs.contains("seen:$it") }
                            .sortedByDescending { prefs.getLong("seen:$it", 0L) }
                    if (history.isEmpty()) Text("Open a language to see it here.")
                    history.forEach { code ->
                        Option(languageName(code)) {
                            panel = ""
                            profile(code)
                        }
                    }
                }
                "Your languages" -> {
                    Text("Use the bookmark on a language profile to keep it here.")
                    pinned.forEach { code ->
                        Option(languageName(code)) {
                            panel = ""
                            profile(code)
                        }
                    }
                    Option("Manage downloads") {
                        panel = ""
                        offline()
                    }
                }
                else -> {
                    Option("Language pair manager") {
                        panel = ""
                        vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1))
                    }
                    Option("Offline library") {
                        panel = ""
                        offline()
                    }
                    Option("Show all languages") {
                        all = true
                        tab = "All"
                        query = ""
                        panel = ""
                    }
                }
            }
        }
}

private val greetings =
    mapOf(
        "it" to "Buongiorno",
        "en" to "Good morning",
        "es" to "Buenos días",
        "fr" to "Bonjour",
        "bn" to "সুপ্রভাত",
        "ja" to "おはようございます",
        "zh" to "早上好",
        "de" to "Guten Morgen",
        "pt" to "Bom dia",
    )

@Composable
internal fun Folio.LanguageProfile(code: String) {
    val prefs = discoveryPrefs()
    val name = languageName(code)
    val context = LocalContext.current
    val available = remember(code) { Argos.packs.values.filter { code in it.id.split("_") } }
    val installed = remember(code) { available.any { it.installed(context) } }
    var saved by remember {
        mutableStateOf(prefs.getBoolean("pin:$code", code in listOf("en", "it")))
    }
    var query by rememberSaveable { mutableStateOf("") }
    var panel by remember { mutableStateOf("") }
    LaunchedEffect(code) { prefs.edit().putLong("seen:$code", System.currentTimeMillis()).apply() }
    val greeting = greetings[code] ?: nativeName(code)
    val words =
        remember(code, query, s.catalogInfo) {
            val records =
                if (query.isBlank()) vm.catalogWords(code, 0, 35)
                else vm.searchCatalogLanguage(code, query.trim(), "Words", 35)
            if (records.isNotEmpty()) records.map { it.word to it }
            else
                LexiconData.dictionary.mapNotNull { entry ->
                    val term =
                        if (code == "en") entry.word
                        else LexiconData.translationsFor(entry).find { it.code == code }?.translated
                    term?.takeIf { it.contains(query.trim(), true) }?.let { it to entry }
                }
        }
    Front(
        name,
        nativeName(code) + " · " + atlasFamily(code),
        428,
        "Search $name words…",
        query,
        { query = it },
        { panel = "Language options" },
        {
            saved = !saved
            prefs.edit().putBoolean("pin:$code", saved).apply()
        },
        saved,
        code != "it",
        submit = { panel = "Dictionary" },
    )
    Column(Modifier.padding(horizontal = u * 35)) {
        Gap(17)
        if (query.isNotBlank()) {
            if (words.isEmpty()) Label("No local matches.", 25, true)
            words.forEach { (word, entry) ->
                Entry(word, entry.definitions.firstOrNull().orEmpty(), code) { vm.openWord(entry) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(u * 14)) {
                listOf(
                        "Family" to atlasFamily(code),
                        "Script" to atlasScript(code),
                        "Direction" to
                            if (code in setOf("ar", "fa", "ur", "he")) "Right to left"
                            else "Left to right",
                    )
                    .forEachIndexed { i, (caption, value) ->
                        Row(
                            Modifier.weight(1f)
                                .height(u * 110)
                                .frame()
                                .padding(horizontal = u * 13),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (i == 1) Line("Aa", 34, color = green)
                            else
                                Symbol(
                                    if (i == 0) Icons.Outlined.People
                                    else if (value == "Right to left")
                                        Icons.AutoMirrored.Outlined.ArrowBack
                                    else Icons.AutoMirrored.Outlined.ArrowForward,
                                    null,
                                    38,
                                )
                            Spacer(
                                Modifier.padding(horizontal = u * 11)
                                    .size(u * 2, u * 50)
                                    .background(line)
                            )
                            Column {
                                Line(caption, 25)
                                Line(value, 18, color = green, serif = false)
                            }
                        }
                    }
            }
            Gap(25)
            Title("Explore $name")
            Gap(8)
            Entry("Dictionary", "Words and meanings", icon = Icons.AutoMirrored.Outlined.MenuBook) {
                panel = "Dictionary"
            }
            Entry(
                "Phrases & idioms",
                "Everyday expressions",
                icon = Icons.Outlined.ChatBubbleOutline,
            ) {
                if (code in listOf("en", "it"))
                    vm.openChild(ChildPage(ChildKind.IDIOM, sourceCode = code))
                else panel = "Expressions"
            }
            Entry(
                "Pronunciation",
                "Listen and practise",
                icon = Icons.AutoMirrored.Outlined.VolumeUp,
            ) {
                panel = "Pronunciation"
            }
            Gap(9)
            Title("A little $name")
            Box(Modifier.fillMaxWidth().frame(30)) {
                if(night) NightInset(if(code=="it")Moon.Olive else Moon.Lane,Modifier.fillMaxWidth().aspectRatio(2.1f/.58f)) else Paint(
                    316,
                    1171,
                    499,
                    225,
                    Modifier.align(Alignment.CenterEnd)
                        .fillMaxWidth(.63f)
                        .featherWatercolor(.06f, .06f, .24f),
                )
                Column(
                    Modifier.padding(horizontal = u * 38, vertical = u * 24).fillMaxWidth(.48f)
                ) {
                    Label(greeting, 37, true, italic = true)
                    Label(if (code in greetings) "Good morning" else name, 24, color = green)
                    Gap(12)
                    ButtonIcon(Icons.Outlined.PlayCircleOutline, "Listen") {
                        vm.pronounce(greeting, name)
                    }
                }
            }
            Gap(18)
            Box(Modifier.fillMaxWidth().frame(30).clickable { offline(code) }) {
                if(night) NightInset(Moon.BridgeBooks,Modifier.fillMaxWidth().aspectRatio(2.1f/.55f)) else Paint(
                    374,
                    1423,
                    440,
                    212,
                    Modifier.align(Alignment.CenterEnd)
                        .fillMaxWidth(.57f)
                        .featherWatercolor(.07f, .06f, .08f),
                )
                Column(Modifier.padding(horizontal = u * 30, vertical = u * 30)) {
                    Line("Offline language pack", 29)
                    Gap(12)
                    Line(
                        if (installed) "✓  Downloaded"
                        else if (available.isEmpty()) "See offline resources" else "Available",
                        21,
                        color = green,
                        serif = false,
                    )
                    Gap(23)
                    Line("Manage pack  →", 22, color = green, serif = false)
                }
            }
        }
    }
    if (panel != "")
        Sheet(panel, { panel = "" }) {
            when (panel) {
                "Dictionary" -> {
                    if (words.isEmpty()) Text("No local entries found for this language.")
                    words.forEach { (term, entry) ->
                        Option(term + " · " + entry.definitions.firstOrNull().orEmpty()) {
                            panel = ""
                            vm.openWord(entry)
                        }
                    }
                }
                "Pronunciation" ->
                    (listOf(greeting) + words.map { it.first }).distinct().take(12).forEach { term
                        ->
                        Option("▷   " + term) { vm.pronounce(term, name) }
                    }
                "Expressions" -> {
                    Text("The expression collections are available in English and Italian.")
                    Option("Browse expressions") {
                        panel = ""
                        vm.openChild(ChildPage(ChildKind.IDIOM))
                    }
                }
                else -> {
                    Option("Language pair manager") {
                        panel = ""
                        vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1, sourceCode = code))
                    }
                    Option("Translation Studio") {
                        panel = ""
                        vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, sourceCode = code))
                    }
                    Option("Offline dictionary details") {
                        panel = ""
                        vm.openChild(ChildPage(ChildKind.LANGUAGE, code, -1))
                    }
                }
            }
        }
}

private fun Argos.Pack.caption() = id.split("_").joinToString(" → ") { languageName(it) }

@Composable
internal fun Folio.Downloads(code: String) {
    val context = LocalContext.current
    val prefs = discoveryPrefs()
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf("All") }
    var query by rememberSaveable { mutableStateOf(if (code.isBlank()) "" else languageName(code)) }
    var panel by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Argos.Pack?>(null) }
    var current by remember { mutableStateOf<Argos.Pack?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var paused by remember { mutableStateOf(false) }
    var percent by remember { mutableIntStateOf(0) }
    var version by remember { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val packs = remember {
        Argos.packs.values.sortedWith(
            compareBy<Argos.Pack> {
                    listOf("en_it", "en_es", "en_fr", "en_bn", "it_en").indexOf(it.id).let { i ->
                        if (i < 0) 100 else i
                    }
                }
                .thenBy { it.caption() }
        )
    }
    val installed = remember(version) { packs.filter { it.installed(context) } }
    val bytes by
        produceState(0L, version) {
            value =
                withContext(Dispatchers.IO) {
                    installed.sumOf { pack ->
                        pack.dir(context).walkTopDown().filter { it.isFile }.sumOf { it.length() }
                    }
                }
        }
    val shown =
        packs.filter {
            it.caption().contains(query.trim(), true) || it.id.contains(query.trim(), true)
        }
    val waiting = shown.filter { it !in installed && it != current }
    fun change(pack: Argos.Pack, remove: Boolean) {
        if (job?.isActive == true) return
        percent = 0
        paused = false
        message = ""
        if (!remove) current = pack
        job =
            scope.launch {
                try {
                    if (remove) Argos.remove(context, pack)
                    else
                        Argos.install(context, pack) { n ->
                            val p = (n * 100 / pack.bytes).toInt()
                            if (p != percent) percent = p
                            while (paused) delay(150)
                        }
                    prefs.edit().putLong("download:" + pack.id, System.currentTimeMillis()).apply()
                    message = pack.caption() + if (remove) " removed." else " is ready offline."
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message =
                        "Could not update " +
                            pack.caption() +
                            ". Check your connection and free space."
                } finally {
                    current = null
                    version++
                }
            }
    }
    Front(
        "Offline Library",
        "Carry your languages wherever you go.",
        428,
        "Find a language pack…",
        query,
        { query = it },
        { panel = "Offline storage" },
        { panel = "Download history" },
    )
    Column(Modifier.padding(horizontal = u * 35)) {
        Gap(13)
        Tags(listOf("All", "✓  Installed", "↓  Available"), tab) { tab = it }
        Gap(13)
        Column(Modifier.fillMaxWidth().frame().padding(horizontal = u * 25, vertical = u * 16)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Sprig(Modifier.size(u * 52, u * 66), night)
                Column(Modifier.weight(1f).padding(start = u * 15)) {
                    Line("Offline storage", 31)
                    Line(Formatter.formatFileSize(context, bytes), 36, color = green)
                    Line(
                        if (installed.size == 1) "1 installed translation pack"
                        else "${installed.size} installed translation packs",
                        20,
                        color = green,
                        serif = false,
                    )
                }
                Line(
                    "Manage   →",
                    22,
                    Modifier.clickable { panel = "Offline storage" }.padding(u * 12),
                    green,
                    false,
                )
            }
            Gap(13)
            Meter(
                bytes.toFloat() / (bytes + context.filesDir.usableSpace).coerceAtLeast(1),
                Modifier.fillMaxWidth(),
            )
        }
        if (message.isNotBlank())
            Label(message, 21, true, mod = Modifier.padding(vertical = u * 12))
        if (!tab.endsWith("Available")) {
            Gap(12)
            Title("Downloaded")
            val matches = installed.filter { it in shown }
            if (matches.isEmpty())
                Label(
                    if (installed.isEmpty()) "No translation packs installed yet."
                    else "No matching installed packs.",
                    22,
                    true,
                    mod = Modifier.padding(bottom = u * 18),
                )
            matches.forEach { p ->
                Entry(
                    p.caption(),
                    "✓  Ready offline",
                    p.id.substringAfter("_"),
                    end = Icons.Outlined.MoreHoriz,
                ) {
                    selected = p
                }
            }
        }
        current?.let { pack ->
            Title("Downloading")
            Row(
                Modifier.fillMaxWidth().frame().padding(u * 17),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Line(pack.caption(), 25)
                    Line(if (percent == 100) "Verifying…" else "$percent%", 20)
                    Meter(percent / 100f, Modifier.fillMaxWidth())
                }
                if (percent < 100)
                    ButtonIcon(
                        if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        if (paused) "Resume" else "Pause",
                    ) {
                        paused = !paused
                    }
                ButtonIcon(Icons.Outlined.Close, "Cancel") { job?.cancel() }
            }
        }
        if (!tab.endsWith("Installed")) {
            Gap(10)
            Title("Available packs", if (expanded) "Show less" else "View all") {
                expanded = !expanded
            }
            if (waiting.isEmpty()) Label("No matching downloads.", 22, true)
            waiting
                .take(
                    if (expanded) Int.MAX_VALUE
                    else if (installed.isNotEmpty() && tab == "All") 3 else 5
                )
                .forEach { p ->
                    Entry(
                        p.caption(),
                        Formatter.formatFileSize(context, p.bytes),
                        p.id.substringAfter("_"),
                        end = Icons.Outlined.FileDownload,
                    ) {
                        selected = p
                    }
                }
        }
        Gap(12)
        Banner(36, 1505, 783, 143, "Ready for the road · Your installed packs work offline") {
            panel = "Offline storage"
        }
    }
    selected?.let { p ->
        Sheet(p.caption(), { selected = null }) {
            val remove = p in installed
            if (job?.isActive == true) Text("Finish or cancel the current transfer first.")
            else {
                Text(
                    if (remove) "Remove this direction from offline translation?"
                    else
                        "Download this Argos translation pack? Keep the library open while it downloads."
                )
                Option(
                    if (remove) "Remove pack"
                    else "Download · " + Formatter.formatFileSize(context, p.bytes)
                ) {
                    selected = null
                    change(p, remove)
                }
            }
            Option("Cancel") { selected = null }
        }
    }
    if (panel != "")
        Sheet(panel, { panel = "" }) {
            if (panel == "Download history") {
                val history =
                    packs
                        .filter { prefs.contains("download:" + it.id) }
                        .sortedByDescending { prefs.getLong("download:" + it.id, 0) }
                if (history.isEmpty()) Text("No recent changes.")
                history.forEach { p ->
                    Option(p.caption() + if (p in installed) " · Installed" else " · Removed") {
                        panel = ""
                        selected = p
                    }
                }
            } else {
                Text(
                    Formatter.formatFileSize(context, context.filesDir.usableSpace) +
                        " available on device"
                )
                Option("Manage installed packs") {
                    tab = "✓  Installed"
                    query = ""
                    panel = ""
                }
                Option("Offline dictionary catalogue") {
                    panel = ""
                    vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 4))
                }
                Option("Install local dictionary") {
                    panel = ""
                    vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 3))
                }
                Option("Language pair manager") {
                    panel = ""
                    vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1))
                }
            }
        }
}
