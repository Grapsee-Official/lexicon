package com.lexicon.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.lexicon.data.*
import com.lexicon.ui.theme.LongFontFamily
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

@Composable
internal fun Folio.Explorer() {
    val prefs = discoveryPrefs()
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("All") }
    var sorted by rememberSaveable { mutableStateOf(false) }
    var limit by rememberSaveable(query, tab) { mutableIntStateOf(12) }
    var history by remember { mutableStateOf(false) }
    val packs = remember { Argos.packs.values.toList() }
    val supported = remember(packs) { packs.flatMap { it.id.split("_") }.toSet() }
    val installed = remember(context, packs) {
        packs.filter { it.installed(context) }.flatMap { it.id.split("_") }.toSet()
    }
    val languages = catalogue()
    val pinned = languages.filter { prefs.getBoolean("pin:$it", false) }
    val visible = languages.filter { code ->
        val matchesFilter = when (tab) {
            "Bookmarked" -> code in pinned
            "With offline packs" -> code in installed
            else -> true
        }
        matchesFilter && listOf(languageName(code), nativeName(code), code).any { it.contains(query.trim(), true) }
    }.let { if (sorted) it.sortedBy(::languageName) else it }
    fun detail(code: String): String = listOf(
        nativeName(code).takeUnless { it.equals(languageName(code), true) }.orEmpty(),
        if (code in installed) "Offline pack installed" else "",
    ).filter { it.isNotBlank() }.joinToString(" · ")

    PageHeading("Language Explorer", "") {
        ButtonIcon(Icons.Outlined.History, "Recently viewed") { history = true }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PreferenceSearch("Search languages…", query) { query = it }
        LibraryFilters(s, listOf("All", "Bookmarked", "With offline packs"), tab) { tab = it }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).cover(s, s.libraryBinding, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { offline() }.padding(15.dp)) {
            Text("Offline Library", color = libraryIvory, fontFamily = LongFontFamily, fontSize = 22.sp, lineHeight = 27.sp)
            Text("Find translation packs by language pair", color = libraryIvory, fontSize = 14.sp, lineHeight = 21.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SettingsSection("Languages", s.libraryInk) }
            if (visible.size > 1) TextButton(onClick = { sorted = !sorted }) {
                Text(if (sorted) "A to Z" else "Featured", color = s.libraryAccent)
                Icon(Icons.Outlined.SwapVert, "Change language sort", Modifier.size(18.dp), tint = s.libraryAccent)
            }
        }
        if (visible.isEmpty()) {
            Text(when {
                query.isNotBlank() -> "No languages match this search and filter."
                tab == "Bookmarked" -> "Bookmark a language from its profile to see it here."
                else -> "Install a translation pack to see its languages here."
            }, color = s.libraryInk, fontSize = 16.sp, lineHeight = 23.sp)
            if (query.isNotBlank() || tab != "All") TextButton(onClick = { query = ""; tab = "All" }) {
                Text("Clear filters")
            }
        }
        Column {
            visible.take(limit).forEach { code ->
                HorizontalDivider(color = s.libraryLine)
                val icon = if (code in pinned) Icons.Outlined.BookmarkBorder
                    else if (code in supported) Icons.Outlined.Language else Icons.AutoMirrored.Outlined.MenuBook
                PreferenceRow(s, icon, languageName(code), detail(code)) { profile(code) }
            }
        }
        if (visible.size > limit) TextButton(onClick = { limit += 20 }) { Text("Show more languages") }
        HorizontalDivider(color = s.libraryLine)
        PreferenceRow(s, Icons.Outlined.SwapHoriz, "Language pair manager",
            "Find the route for two languages") { vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1)) }
    }
    if (history) Sheet("Recently viewed", { history = false }) {
        val recent = languages.filter { prefs.contains("seen:$it") }.sortedByDescending { prefs.getLong("seen:$it", 0L) }
        if (recent.isEmpty()) Text("Open a language to see it here.")
        recent.forEach { code ->
            Option(languageName(code)) {
                history = false
                profile(code)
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

private data class LanguageResult(val term: String, val detail: String, val entry: WordEntry, val translationId: String?)

@Composable
internal fun Folio.LanguageProfile(code: String) {
    val prefs = discoveryPrefs()
    val name = languageName(code)
    val context = LocalContext.current
    val available = remember(code) { Argos.packs.values.filter { code in it.id.split("_") } }
    val installed = remember(code, context) { available.count { it.installed(context) } }
    var saved by remember(code) { mutableStateOf(prefs.getBoolean("pin:$code", false)) }
    var query by rememberSaveable { mutableStateOf("") }
    var browse by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(code, s.privateFocus, s.activityEnabled) {
        if (s.activityEnabled && s.recordsViewedHistory && !s.privateFocus) prefs.edit().putLong("seen:$code", System.currentTimeMillis()).apply()
    }
    val greeting = greetings[code]
    val words = key(code, query, browse, panel == "Pronunciation", s.catalogInfo) {
        produceState<List<LanguageResult>?>(null) {
            value = if (!browse && query.isBlank() && panel != "Pronunciation") emptyList()
            else withContext(Dispatchers.IO) {
                val records = if (query.isBlank()) vm.catalogWords(code, 0, 35)
                    else vm.searchCatalogLanguage(code, query.trim(), "Words", 35)
                if (records.isNotEmpty()) records.map {
                    LanguageResult(it.word, it.definitions.firstOrNull().orEmpty(), it, null)
                } else LexiconData.dictionary.mapNotNull { entry ->
                    val translation = if (code == "en") null else LexiconData.translationsFor(entry).firstOrNull { it.code == code }
                    val term = if (code == "en") entry.word else translation?.translated
                    term?.takeIf { it.contains(query.trim(), true) }?.let {
                        LanguageResult(it, if (translation == null) entry.definitions.firstOrNull().orEmpty()
                            else "${entry.word} · English", entry, translation?.identity)
                    }
                }.take(35)
            }
        }.value
    }
    IndexBar(name, nativeName(code).takeUnless { it.equals(name, true) }.orEmpty(), s.libraryAccent,
        s.libraryInk, leading = { ButtonIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", vm::navigateBack) }) {
        ButtonIcon(if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            if (saved) "Remove language bookmark" else "Bookmark language") {
            saved = !saved
            prefs.edit().putBoolean("pin:$code", saved).apply()
        }
        ButtonIcon(Icons.Outlined.MoreVert, "Language options") { panel = "Language options" }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        PreferenceSearch("Search $name words…", query) { query = it }
        if (query.isNotBlank() || browse) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SettingsSection(if (query.isBlank()) "Dictionary entries" else "Search results", s.libraryInk)
                }
                if (browse) TextButton(onClick = { browse = false; query = "" }) { Text("Close dictionary") }
            }
            if (words == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (words.isEmpty()) Text("No local entries found.", color = s.libraryInk, fontSize = 16.sp)
            else Column {
                words.forEach { word ->
                    HorizontalDivider(color = s.libraryLine)
                    PreferenceRow(s, Icons.AutoMirrored.Outlined.MenuBook, word.term, word.detail) {
                        if (word.translationId != null) {
                            vm.openChild(ChildPage(ChildKind.TRANSLATION, word.translationId), word.entry)
                        } else vm.openWord(word.entry)
                    }
                }
            }
        } else {
            if (greeting != null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).cover(s, s.libraryBinding, RoundedCornerShape(16.dp)).padding(17.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(greeting, color = libraryIvory, fontFamily = LongFontFamily, fontSize = 32.sp, lineHeight = 40.sp)
                    Text("Good morning", color = libraryIvory, fontSize = 15.sp)
                    TextButton(onClick = { vm.pronounce(greeting, name) }) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, null, Modifier.size(18.dp), tint = libraryIvory)
                        Spacer(Modifier.width(8.dp))
                        Text("Listen", color = libraryIvory)
                    }
                }
            }
            Column {
                PreferenceRow(s, Icons.AutoMirrored.Outlined.MenuBook, "Dictionary", "Browse local entries") { browse = true }
                HorizontalDivider(color = s.libraryLine)
                if (code in listOf("en", "it")) {
                    PreferenceRow(s, Icons.Outlined.ChatBubbleOutline, "Phrases & idioms", "Browse $name expressions") {
                        vm.openChild(ChildPage(ChildKind.IDIOM, sourceCode = code))
                    }
                    HorizontalDivider(color = s.libraryLine)
                }
                PreferenceRow(s, Icons.AutoMirrored.Outlined.VolumeUp, "Pronunciation", "Listen to local words") {
                    panel = "Pronunciation"
                }
                HorizontalDivider(color = s.libraryLine)
                PreferenceRow(s, Icons.Outlined.FileDownload, "Offline translation",
                    when {
                        installed == 1 -> "1 direction installed"
                        installed > 1 -> "$installed directions installed"
                        available.isNotEmpty() -> "Choose a language pair to download"
                        else -> "Browse available language pairs"
                    }) { offline(if (available.isEmpty()) "" else code) }
            }
            SettingsSection("Language details", s.libraryInk)
            Text(
                listOf(atlasFamily(code), atlasScript(code),
                    if (code in setOf("ar", "fa", "ur", "he")) "Right to left" else "Left to right")
                    .joinToString(" · "),
                color = s.libraryAccent, fontSize = 15.sp, lineHeight = 22.sp,
            )
        }
    }
    if (panel.isNotEmpty()) Sheet(panel, { panel = "" }) {
        if (panel == "Pronunciation") {
            val terms = (listOfNotNull(greeting) + words.orEmpty().map { it.term }).distinct().take(12)
            if (words == null && terms.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (terms.isEmpty()) Text("No local words are available to pronounce.")
            terms.forEach { term -> Option(term) { vm.pronounce(term, name) } }
        } else {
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
    var limit by rememberSaveable(query, tab) { mutableIntStateOf(8) }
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
                    message = "Transfer cancelled."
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
    PageHeading("Offline Library", "") {
        ButtonIcon(Icons.Outlined.Storage, "Offline storage") { panel = "Offline storage" }
        ButtonIcon(Icons.Outlined.History, "Download history") { panel = "Download history" }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PreferenceSearch("Find a language pack…", query) { query = it }
        LibraryFilters(s, listOf("All", "Installed", "Available"), tab) { tab = it }
        current?.let { pack ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).cover(s, s.libraryBinding, RoundedCornerShape(14.dp)).padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(pack.caption(), color = libraryIvory, fontFamily = LongFontFamily,
                    fontSize = 22.sp, lineHeight = 27.sp)
                Text(when {
                    paused -> "Paused at $percent%"
                    percent >= 100 -> "Verifying and installing"
                    else -> "$percent% downloaded"
                }, color = libraryIvory, fontSize = 15.sp)
                if (percent >= 100 && !paused) LinearProgressIndicator(Modifier.fillMaxWidth(), color = libraryIvory)
                else LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth(),
                    color = libraryIvory, trackColor = libraryIvory.copy(alpha = .25f))
                Row {
                    if (percent < 100) TextButton(onClick = { paused = !paused }) {
                        Text(if (paused) "Resume" else "Pause", color = libraryIvory)
                    }
                    TextButton(onClick = { job?.cancel() }) { Text("Cancel transfer", color = libraryIvory) }
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = s.libraryInk, fontSize = 15.sp,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (tab != "Available") {
            SettingsSection("Installed on this device", s.libraryInk)
            val matches = installed.filter { it in shown }
            if (matches.isEmpty()) Text(
                if (installed.isEmpty()) "No translation packs installed." else "No installed packs match your search.",
                color = s.libraryAccent, fontSize = 15.sp, lineHeight = 21.sp,
            ) else Column {
                Text(Formatter.formatFileSize(context, bytes) + " in translation models", color = s.libraryAccent, fontSize = 14.sp)
                matches.forEach { pack ->
                    HorizontalDivider(color = s.libraryLine)
                    PreferenceRow(s, Icons.Outlined.CheckCircleOutline, pack.caption(), "Ready offline") { selected = pack }
                }
            }
        }
        if (tab != "Installed") {
            SettingsSection("Available language pairs", s.libraryInk)
            if (waiting.isEmpty()) Text("No available packs match your search.", color = s.libraryInk, fontSize = 15.sp)
            Column {
                waiting.take(limit).forEach { pack ->
                    HorizontalDivider(color = s.libraryLine)
                    PreferenceRow(s, Icons.Outlined.FileDownload, pack.caption(),
                        Formatter.formatFileSize(context, pack.bytes)) { selected = pack }
                }
            }
            if (waiting.size > limit) TextButton(onClick = { limit += 24 }) { Text("Show more pairs") }
        }
        if (shown.isEmpty() && query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("Clear pack search") }
        HorizontalDivider(color = s.libraryLine)
        PreferenceRow(s, Icons.Outlined.SwapHoriz, "Language pair manager",
            "Find a route using two languages") { vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1)) }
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
                    tab = "Installed"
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
