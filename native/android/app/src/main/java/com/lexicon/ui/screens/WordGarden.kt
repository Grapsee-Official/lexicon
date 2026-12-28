package com.lexicon.ui.screens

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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.*
import com.lexicon.data.*
import com.lexicon.ui.theme.LongFontFamily
import kotlinx.coroutines.*

private fun IdiomPhrase.theme() =
    when (id) {
        "ip1",
        "moon",
        "it2" -> "Nature"
        "ip3",
        "cloud",
        "it5" -> "Feelings"
        "road",
        "way",
        "it4" -> "Travel"
        else -> "Everyday"
    }

@Composable
internal fun Folio.Expressions(initial: String) {
    val prefs = discoveryPrefs()
    var language by rememberSaveable {
        mutableStateOf(if (initial == "it") "Italian" else "English")
    }
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("All") }
    var theme by rememberSaveable { mutableStateOf("") }
    var all by rememberSaveable { mutableStateOf(false) }
    var panel by remember { mutableStateOf("") }
    var saved by remember {
        mutableStateOf(prefs.getStringSet("expressions", emptySet()).orEmpty().toSet())
    }
    var detail by remember { mutableStateOf<IdiomPhrase?>(null) }
    val records = LexiconData.idiomsAndPhrases.filter { it.language == language }
    val idioms = records.filter { it.kind == "Idiom" }.ifEmpty { records }
    val featured = idioms[java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR) % idioms.size]
    fun mark(p: IdiomPhrase) {
        saved = if (p.id in saved) saved - p.id else saved + p.id
        prefs.edit().putStringSet("expressions", saved).apply()
    }
    fun show(p: IdiomPhrase) {
        detail = p
        if (s.activityEnabled && s.recordsViewedHistory && !s.privateFocus) prefs.edit().putLong("phrase:" + p.id, System.currentTimeMillis()).apply()
    }
    Front(
        "Phrases & Idioms",
        "Explore the little stories hidden within language.",
        "Search phrases & idioms…",
        query,
        { query = it },
        { panel = "Filter expressions" },
        { panel = "Recently viewed" },
    )
    Column(Modifier.padding(horizontal = u * 34)) {
        Gap(11)
        Tags(listOf("$language ⌄", "All", "Phrases", "Idioms"), tab) {
            if (it.endsWith("⌄")) panel = "Language" else tab = it
        }
        Gap(5)
        val browse = query.isBlank() && theme.isBlank() && tab == "All"
        if (browse) {
            Title("Idiom of the day")
            Box(Modifier.fillMaxWidth().frame(31).clickable { show(featured) }) {
                Column(Modifier.fillMaxWidth().padding(end = u * 32, start = u * 32, top = u * 16, bottom = u * 14)) {
                    if (night) Text(featured.phrase, color = ink, fontFamily = LongFontFamily, fontSize = 22.sp, lineHeight = 29.sp)
                    else Line(featured.phrase, 36)
                    Line(
                        "Idiom",
                        18,
                        Modifier.padding(vertical = u * 5)
                            .background(wash, CircleShape)
                            .padding(horizontal = u * 14, vertical = u * 2),
                        green,
                        false,
                    )
                    Line(featured.meaning, 22, color = green, serif = false)
                    Gap(10)
                    Row(horizontalArrangement = Arrangement.spacedBy(u * 25)) {
                        ButtonIcon(Icons.AutoMirrored.Outlined.VolumeUp, "Listen") {
                            vm.pronounce(featured.phrase, language)
                        }
                        Saved(featured.id in saved) { mark(featured) }
                    }
                }
            }
            Gap(6)
        }
        if (query.isBlank()) {
            Title("Explore by theme", if (theme.isNotBlank()) "Clear" else "") { theme = "" }
            val themes = listOf(
                "Everyday" to Icons.Outlined.LocalCafe,
                "Nature" to Icons.Outlined.Spa,
                "Feelings" to Icons.Outlined.FavoriteBorder,
                "Travel" to Icons.Outlined.Signpost,
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = if (maxWidth / LocalDensity.current.fontScale < 300.dp) 2 else 4
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    themes.chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            group.forEach { (t, icon) ->
                                Column(
                                    Modifier.weight(1f)
                                        .frame(26, if (t == theme) wash else surface)
                                        .semantics { selected = t == theme }
                                        .clickable { theme = if (theme == t) "" else t }
                                        .padding(vertical = u * 16),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    if (t == "Nature") Sprig(Modifier.size(u * 51), night)
                                    else Symbol(icon, null, 51)
                                    Line(t, 25)
                                }
                            }
                        }
                    }
                }
            }
            Gap(4)
        }
        val results =
            records
                .filter { p ->
                    (tab == "All" || tab == p.kind + "s") &&
                        (theme == "" || theme == p.theme()) &&
                        p.matches(query)
                }
                .sortedBy {
                    when (it.id) {
                        "ip1" -> 0
                        "moon" -> 1
                        "ice" -> 2
                        else -> 3
                    }
                }
        val canExpand = browse && results.size > 3
        Title(
            if (browse) "Popular expressions" else theme.ifBlank { "Expressions" },
            if (!canExpand) "" else if (all) "Show less" else "View all",
        ) { all = !all }
        if (results.isEmpty()) Label("No matching expressions.", 23, true)
        results.take(if (canExpand && !all) 3 else results.size).forEach { p ->
            Row(
                Modifier.fillMaxWidth()
                    .frame(22)
                    .clickable { show(p) }
                    .padding(start = u * 32, end = u * 10, top = u * 7, bottom = u * 7),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    if (night) Text(p.phrase, color = ink, fontFamily = LongFontFamily, fontSize = 17.sp, lineHeight = 23.sp)
                    else Line(p.phrase, 28)
                    Label(p.meaning, 20, color = green)
                }
                Saved(p.id in saved) { mark(p) }
            }
            Gap(9)
        }
        Gap(5)
        Banner("Saved expressions · Revisit your favourites") {
            panel = "Saved expressions"
        }
    }
    if (panel != "")
        Sheet(panel, { panel = "" }) {
            when (panel) {
                "Language" ->
                    listOf("English", "Italian").forEach { l ->
                        Option(l) {
                            language = l
                            query = ""
                            theme = ""
                            panel = ""
                        }
                    }
                "Filter expressions" -> {
                    Option("Saved expressions") { panel = "Saved expressions" }
                    Option("Reset filters") {
                        tab = "All"
                        theme = ""
                        query = ""
                        panel = ""
                    }
                    Option("Choose language") { panel = "Language" }
                }
                else -> {
                    val list =
                        LexiconData.idiomsAndPhrases
                            .filter {
                                if (panel == "Saved expressions") it.id in saved
                                else prefs.contains("phrase:" + it.id)
                            }
                            .sortedByDescending { prefs.getLong("phrase:" + it.id, 0) }
                    if (list.isEmpty()) Text("No expressions here yet.")
                    list.forEach { p ->
                        Option(p.phrase) {
                            panel = ""
                            show(p)
                        }
                    }
                }
            }
        }
    detail?.let { p ->
        Sheet(p.phrase, { detail = null }) {
            Text(p.meaning)
            Text("“" + p.example + "”", fontFamily = LongFontFamily, fontStyle = FontStyle.Italic)
            Option("Listen") {
                vm.pronounce(p.phrase, p.language)
            }
            Option(if (p.id in saved) "Remove bookmark" else "Bookmark") { mark(p) }
            Option("Study this expression") {
                detail = null
                vm.openChild(ChildPage(ChildKind.IDIOM, p.id))
            }
        }
    }
}

@Composable
internal fun Folio.Builder(initial: String) {
    val prefs = discoveryPrefs()
    val forms = guidedForms
    val selected = forms.find { it.word.equals(initial, true) }
    val isRoot = LexiconData.morphemeRoots.any { it.root == initial }
    var query by rememberSaveable(initial) { mutableStateOf(if (isRoot) initial else "") }
    var word by rememberSaveable(initial) { mutableStateOf(selected?.word ?: "unhelpful") }
    var roots by rememberSaveable(initial) { mutableStateOf(isRoot) }
    var free by rememberSaveable(initial) { mutableStateOf(initial.isNotBlank() && selected == null && !isRoot) }
    var startingWord by rememberSaveable(initial) { mutableStateOf(initial.takeUnless { isRoot }.orEmpty()) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var panel by remember { mutableStateOf("") }
    var saved by remember {
        mutableStateOf(prefs.getStringSet("built", emptySet()).orEmpty().toSet())
    }
    val current = forms.first { it.word == word }
    fun choose(form: Form) {
        expanded = false
        free = false
        word = form.word
        startingWord = word
        query = ""
        panel = ""
        roots = false
        if (s.activityEnabled && s.recordsViewedHistory && !s.privateFocus) prefs.edit().putLong("built:$word", System.currentTimeMillis()).apply()
    }
    fun edit(value: String) {
        startingWord = value
        query = ""
        panel = ""
        roots = false
        free = true
    }
    fun submit() {
        val term = query.trim()
        if (term.isEmpty()) return
        forms.find { it.word.equals(term, true) }?.let(::choose) ?: edit(term)
    }
    Front(
        "Word Builder",
        "Discover how words grow and take shape.",
        "Search a word or root…",
        query,
        { query = it },
        { panel = "Word tools" },
        { panel = "Recently built" },
        submit = ::submit,
    )
    Column(Modifier.padding(horizontal = u * 32)) {
        Gap(6)
        Tags(
            listOf("Guided", "Free-form", "Explore roots"),
            when { roots -> "Explore roots"; free -> "Free-form"; else -> "Guided" },
        ) {
            if (it == "Free-form") edit(query.trim().ifBlank { startingWord.ifBlank { word } })
            else {
                roots = it == "Explore roots"
                free = false
                query = ""
            }
        }
        Gap(18)
        val labels = listOf("Prefix", "Base", "Suffix")
        if (roots || query.isNotBlank()) {
            Title(if (roots) "Explore roots" else "Word matches")
            val matches = forms.filter { it.word.contains(query.trim(), true) }
            val history =
                LexiconData.morphemeRoots.filter { r ->
                    (listOf(r.root, r.meaning, r.origin) + r.derivatives).any {
                        it.contains(query.trim(), true)
                    }
                }
            if (!roots || query.isNotBlank())
                matches.forEach { form ->
                    Label(
                        form.word + " · " + form.definition,
                        24,
                        true,
                        mod =
                            Modifier.fillMaxWidth()
                                .frame()
                                .clickable { choose(form) }
                                .padding(u * 18),
                    )
                    Gap(10)
                }
            history.forEach { r ->
                Section {
                    Label(r.root + " · " + r.meaning, 26, true)
                    Label(r.origin, 20, color = green)
                    r.derivatives.forEach { term ->
                        Line(
                            "$term  ›",
                            23,
                            Modifier.fillMaxWidth()
                                .clickable { vm.submitSearch(term, true) }
                                .padding(u * 6),
                        )
                    }
                }
                Gap(12)
            }
            if (query.isNotBlank()) {
                if (matches.isEmpty()) Option("Edit “${query.trim()}”") { edit(query.trim()) }
                Chip("Look up in dictionary") { vm.submitSearch(query, true) }
            }
        } else if (free) {
            key(startingWord) { WordBuilderForm(vm, startingWord, ink, green) }
        } else {
            Title("Build a word")
            Column(
                Modifier.fillMaxWidth().frame(30).padding(horizontal = u * 24, vertical = u * 21)
            ) {
                val stacked = current.family.base.length > 6 ||
                    (u * (828 - 64 - 48)) / LocalDensity.current.fontScale < 306.dp
                @Composable fun partSelector(i: Int, modifier: Modifier) {
                    var open by remember { mutableStateOf(false) }
                    val options =
                        forms
                            .filter { i == 1 || it.family == current.family }
                            .sortedByDescending { f ->
                                f.parts.zip(current.parts).count {
                                    it.first == it.second
                                }
                            }
                            .distinctBy { it.parts[i] }
                    Box(modifier) {
                        Row(
                            Modifier.fillMaxWidth().frame(20)
                                .then(if (options.size > 1) Modifier.clickable(role = Role.Button) { open = true } else Modifier)
                                .heightIn(min = if (s.largeTargets) 56.dp else 48.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (stacked) {
                                Line(labels[i], 18, Modifier.weight(1f), serif = false)
                                Line(current.parts[i], 32, Modifier.padding(end = 10.dp), green)
                            } else {
                                Column(Modifier.weight(1f)) {
                                    Line(labels[i], 18, serif = false)
                                    Line(current.parts[i], 32, color = green)
                                }
                            }
                            if (options.size > 1) Symbol(Icons.Outlined.ExpandMore, null, 28)
                        }
                        DropdownMenu(
                            expanded = open,
                            onDismissRequest = { open = false },
                            modifier = Modifier.background(surface),
                        ) {
                            options.forEach { f ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            f.parts[i] + "   ·   " + f.word,
                                            color = ink,
                                            fontFamily = LongFontFamily,
                                        )
                                    },
                                    onClick = {
                                        open = false
                                        choose(f)
                                    },
                                )
                            }
                        }
                    }
                }
                if (stacked) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    current.parts.indices.forEach { partSelector(it, Modifier.fillMaxWidth()) }
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    current.parts.indices.forEach { i ->
                        if (i > 0) Line("+", 34, Modifier.padding(horizontal = 4.dp), green)
                        partSelector(i, Modifier.weight(1f))
                    }
                }
                Ruler()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if (night) Text(word, color = ink, fontFamily = LongFontFamily, fontSize = 23.sp, lineHeight = 30.sp)
                        else Line(word, 42)
                        Line(current.type, 19, color = green, serif = false)
                        Label(current.definition, 23, true)
                    }
                    ButtonIcon(Icons.AutoMirrored.Outlined.VolumeUp, "Listen") {
                        vm.pronounce(word)
                    }
                    Saved(word in saved) {
                        saved = if (word in saved) saved - word else saved + word
                        prefs.edit().putStringSet("built", saved).apply()
                    }
                }
            }
            Gap(17)
            Title("How it’s formed")
            Column(Modifier.fillMaxWidth().frame().padding(horizontal = u * 28, vertical = u * 5)) {
                current.parts.filterNot { it == "—" }.forEachIndexed { i, part ->
                    if (i > 0) HorizontalDivider(color = line)
                    Row(
                        Modifier.padding(vertical = u * 6),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Line(part, 26, Modifier.weight(1f).padding(end = 6.dp), green)
                        val meaning =
                            when (part) {
                                "un-" -> "not"
                                "-ful" -> "having or providing"
                                "-less" -> "without"
                                "-er" -> "a person who"
                                "re-" -> "again"
                                "-able" -> "capable of being"
                                "-ness", "-ity" -> "the state or quality of being"
                                "-ly" -> "in this manner"
                                "-en" -> "make or become"
                                "-ment" -> "a state or result"
                                else -> current.family.meaning
                            }
                        Line(meaning, 21, Modifier.weight(1.4f), color = green, serif = false)
                    }
                }
            }
            Gap(12)
            val relatives = forms.filter { it.family == current.family && it != current }
            Title("Word family", when {
                relatives.size <= 3 -> ""
                expanded -> "Show less"
                else -> "View all"
            }) { expanded = !expanded }
            Column(Modifier.fillMaxWidth().frame()) {
                relatives.take(if (expanded) relatives.size else 3)
                    .forEachIndexed { i, form ->
                        if (i > 0) HorizontalDivider(color = line)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { choose(form) }
                                .heightIn(min = if (s.largeTargets) 56.dp else 48.dp)
                                .padding(horizontal = u * 36, vertical = u * 14),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (night) Text(form.word, color = ink, fontFamily = LongFontFamily, fontSize = 17.sp, lineHeight = 23.sp)
                            else Line(form.word, 27)
                            Line(
                                form.type,
                                18,
                                Modifier.padding(start = u * 24)
                                    .background(wash, CircleShape)
                                    .padding(horizontal = u * 15, vertical = u * 2),
                                green,
                                false,
                                true,
                            )
                            Spacer(Modifier.weight(1f))
                            Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, 27)
                        }
                    }
            }
        }
        Gap(20)
        Banner("Saved words · Revisit your discoveries") {
            panel = "Saved words"
        }
    }
    if (panel != "")
        Sheet(panel, { panel = "" }) {
            when (panel) {
                "Word tools" -> {
                    Option("Free-form word builder") { edit(query.trim().ifBlank { if (free) startingWord else word }) }
                    Option("Explore roots") {
                        panel = ""
                        roots = true
                    }
                    Option("Saved words") { panel = "Saved words" }
                }
                else -> {
                    val list =
                        forms
                            .filter {
                                if (panel == "Saved words") it.word in saved
                                else prefs.contains("built:" + it.word)
                            }
                            .sortedByDescending { prefs.getLong("built:" + it.word, 0) }
                    if (list.isEmpty()) Text("No words here yet.")
                    list.forEach { f -> Option(f.word) { choose(f) } }
                }
            }
        }
}
