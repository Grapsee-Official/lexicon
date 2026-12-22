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
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.LongFontFamily
import kotlinx.coroutines.*

private val italianExpressions =
    listOf(
        IdiomPhrase(
            "it1",
            "Voltare pagina",
            "Make a fresh start.",
            "È tempo di voltare pagina.",
            "Idiom",
        ),
        IdiomPhrase(
            "it2",
            "Una boccata d’aria",
            "A breath of fresh air.",
            "Usciamo a prendere una boccata d’aria.",
            "Phrase",
        ),
        IdiomPhrase(
            "it3",
            "Rompere il ghiaccio",
            "Break the ice.",
            "Una battuta per rompere il ghiaccio.",
            "Idiom",
        ),
        IdiomPhrase("it4", "Buon viaggio", "Have a good trip.", "Buon viaggio, Maria!", "Phrase"),
        IdiomPhrase("it5", "Al settimo cielo", "Over the moon.", "Sono al settimo cielo!", "Idiom"),
    )
private val expressions =
    LexiconData.idiomsAndPhrases +
        listOf(
            IdiomPhrase(
                "moon",
                "Once in a blue moon",
                "Very rarely.",
                "We meet once in a blue moon.",
                "Idiom",
            ),
            IdiomPhrase(
                "ice",
                "Break the ice",
                "Make people feel at ease.",
                "A little music helped to break the ice.",
                "Idiom",
            ),
            IdiomPhrase(
                "road",
                "Hit the road",
                "Set out on a journey.",
                "Let’s hit the road before dawn.",
                "Idiom",
            ),
            IdiomPhrase(
                "way",
                "On the way",
                "While travelling.",
                "We stopped for tea on the way.",
                "Phrase",
            ),
            IdiomPhrase(
                "cloud",
                "On cloud nine",
                "Extremely happy.",
                "He was on cloud nine after the concert.",
                "Idiom",
            ),
        )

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
    val records = if (language == "Italian") italianExpressions else expressions
    val featured = records.first { it.id in listOf("ip2", "it1") }
    fun mark(p: IdiomPhrase) {
        saved = if (p.id in saved) saved - p.id else saved + p.id
        prefs.edit().putStringSet("expressions", saved).apply()
    }
    fun show(p: IdiomPhrase) {
        detail = p
        prefs.edit().putLong("phrase:" + p.id, System.currentTimeMillis()).apply()
    }
    Front(
        "Phrases & Idioms",
        "Explore the little stories hidden within language.",
        428,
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
                if(night) Nocturne(Moon.Leaf,Modifier.align(Alignment.CenterEnd).fillMaxWidth(.49f),1.65f,.25f) else Paint(
                    430,
                    688,
                    385,
                    227,
                    Modifier.align(Alignment.CenterEnd)
                        .fillMaxWidth(.51f)
                        .featherWatercolor(.05f, .05f, .14f),
                )
                if(!night) Paint(
                    289,
                    764,
                    141,
                    151,
                    Modifier.align(Alignment.BottomStart)
                        .padding(start = u * 248)
                        .width(u * 139)
                        .featherWatercolor(.3f, .08f, .25f),
                )
                Column(Modifier.padding(start = u * 32, top = u * 16, bottom = u * 14)) {
                    Line(featured.phrase, 36)
                    Line(
                        "Idiom",
                        18,
                        Modifier.padding(vertical = u * 5)
                            .background(wash, CircleShape)
                            .padding(horizontal = u * 14, vertical = u * 2),
                        green,
                        false,
                    )
                    Line("Make a fresh start.", 22, color = green, serif = false)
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
            Title("Explore by theme", "View all") {
                theme = ""
                all = true
                tab = "All"
            }
            Row(horizontalArrangement = Arrangement.spacedBy(u * 12)) {
                listOf(
                        "Everyday" to Icons.Outlined.LocalCafe,
                        "Nature" to Icons.Outlined.Spa,
                        "Feelings" to Icons.Outlined.FavoriteBorder,
                        "Travel" to Icons.Outlined.Signpost,
                    )
                    .forEach { (t, icon) ->
                        Column(
                            Modifier.weight(1f)
                                .frame(26, if (t == theme) wash else surface)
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
            Gap(4)
        }
        Title(
            if (browse) "Popular expressions" else theme.ifBlank { "Expressions" },
            if (all) "Show less" else "View all",
        ) {
            all = !all
        }
        val results =
            records
                .filter { p ->
                    (tab == "All" || tab == p.kind + "s") &&
                        (theme == "" || theme == p.theme()) &&
                        (p.phrase + " " + p.meaning + " " + p.example).contains(query.trim(), true)
                }
                .sortedBy {
                    when (it.id) {
                        "ip1" -> 0
                        "moon" -> 1
                        "ice" -> 2
                        else -> 3
                    }
                }
        if (results.isEmpty()) Label("No matching expressions.", 23, true)
        results.take(if (browse && !all) 3 else results.size).forEach { p ->
            Row(
                Modifier.fillMaxWidth()
                    .frame(22)
                    .clickable { show(p) }
                    .padding(start = u * 32, end = u * 10, top = u * 7, bottom = u * 7),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Line(p.phrase, 28)
                    Label(if (p.id == "ip1") "A welcome change." else p.meaning, 20, color = green)
                }
                Saved(p.id in saved) { mark(p) }
            }
            Gap(9)
        }
        Gap(5)
        Banner(32, 1523, 788, 146, "Saved expressions · Revisit your favourites") {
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
                        (expressions + italianExpressions)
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
                vm.pronounce(p.phrase, if (p.id.startsWith("it")) "Italian" else "English")
            }
            Option(if (p.id in saved) "Remove bookmark" else "Bookmark") { mark(p) }
            if (p in LexiconData.idiomsAndPhrases)
                Option("Study this expression") {
                    detail = null
                    vm.openChild(ChildPage(ChildKind.IDIOM, p.id))
                }
        }
    }
}

private data class Formation(val base: String, val meaning: String, val forms: List<String>)

private val families =
    listOf(
        Formation(
            "help",
            "give assistance",
            listOf(
                "Not providing help.",
                "Someone who helps.",
                "Providing help.",
                "Unable to help oneself.",
            ),
        ),
        Formation(
            "care",
            "give attention",
            listOf(
                "Lacking in care.",
                "Someone who cares for another.",
                "Taking care to avoid mistakes.",
                "Not paying enough attention.",
            ),
        ),
        Formation(
            "hope",
            "expect something good",
            listOf("Having little hope.", "Someone who hopes.", "Full of hope.", "Without hope."),
        ),
    )

private data class Form(
    val prefix: String,
    val suffix: String,
    val type: String,
    val definition: String,
    val family: Formation,
) {
    val word =
        prefix + family.base + (if (family.base.endsWith("e") && suffix == "er") "r" else suffix)
    val parts =
        listOf(
            if (prefix == "") "—" else "$prefix-",
            family.base,
            if (suffix == "") "—" else "-$suffix",
        )
}

private val forms =
    families
        .flatMap { f ->
            listOf(
                Form("un", "ful", "adjective", f.forms[0], f),
                Form("", "er", "noun", f.forms[1], f),
                Form("", "ful", "adjective", f.forms[2], f),
                Form("", "less", "adjective", f.forms[3], f),
                Form("", "", "verb", f.meaning, f),
            )
        }
        .filterNot { it.word == "uncareful" || it.word == "unhopeful" || it.word == "hoper" }

@Composable
internal fun Folio.Builder() {
    val prefs = discoveryPrefs()
    var query by rememberSaveable { mutableStateOf("") }
    var word by rememberSaveable { mutableStateOf("unhelpful") }
    var roots by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var panel by remember { mutableStateOf("") }
    var saved by remember {
        mutableStateOf(prefs.getStringSet("built", emptySet()).orEmpty().toSet())
    }
    val current = forms.first { it.word == word }
    fun choose(form: Form) {
        word = form.word
        query = ""
        panel = ""
        roots = false
        prefs.edit().putLong("built:$word", System.currentTimeMillis()).apply()
    }
    Front(
        "Word Builder",
        "Discover how words grow and take shape.",
        355,
        "Search a word or root…",
        query,
        { query = it },
        { panel = "Word tools" },
        { panel = "Recently built" },
        submit = { forms.find { it.word.equals(query.trim(), true) }?.let(::choose) },
    )
    Column(Modifier.padding(horizontal = u * 32)) {
        Gap(6)
        Tags(
            listOf("English ⌄", "Build a word", "Explore roots"),
            if (roots) "Explore roots" else "Build a word",
        ) {
            if (it == "English ⌄") panel = "Language"
            else {
                roots = it == "Explore roots"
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
            if (query.isNotBlank()) Chip("Look up in dictionary") { vm.submitSearch(query, true) }
        } else {
            Title("Build a word")
            Column(
                Modifier.fillMaxWidth().frame(30).padding(horizontal = u * 24, vertical = u * 21)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    current.parts.forEachIndexed { i, part ->
                        if (i > 0) Line("+", 34, Modifier.padding(horizontal = u * 14), green)
                        var open by remember { mutableStateOf(false) }
                        Box(Modifier.weight(1f)) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .frame(20)
                                    .clickable { open = true }
                                    .padding(horizontal = u * 20, vertical = u * 8),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Line(labels[i], 18, serif = false)
                                    Line(part, 32, color = green)
                                }
                                Symbol(Icons.Outlined.ExpandMore, null, 28)
                            }
                            DropdownMenu(
                                expanded = open,
                                onDismissRequest = { open = false },
                                modifier = Modifier.background(surface),
                            ) {
                                val options =
                                    forms
                                        .filter { i == 1 || it.family == current.family }
                                        .sortedByDescending { f ->
                                            f.parts.zip(current.parts).count {
                                                it.first == it.second
                                            }
                                        }
                                        .distinctBy { it.parts[i] }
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
                }
                Ruler()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Line(word, 42)
                            Line(
                                current.type,
                                19,
                                Modifier.padding(start = u * 19)
                                    .background(wash, CircleShape)
                                    .padding(horizontal = u * 14, vertical = u * 3),
                                green,
                                false,
                            )
                        }
                        Label(current.definition, 23, true, green)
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
                current.parts.forEachIndexed { i, part ->
                    if (i > 0) HorizontalDivider(color = line)
                    Row(
                        Modifier.padding(vertical = u * 6),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Line(part, 27, Modifier.width(u * 140), green)
                        val meaning =
                            when (part) {
                                "un-" -> "not"
                                "-ful" -> "having or providing"
                                "-less" -> "without"
                                "-er" -> "a person who"
                                "—" -> "No " + labels[i].lowercase()
                                else -> current.family.meaning
                            }
                        Line(meaning, 20, color = green, serif = false)
                    }
                }
            }
            Gap(12)
            Title("Word family", if (expanded) "Show less" else "View all") { expanded = !expanded }
            Column(Modifier.fillMaxWidth().frame()) {
                forms
                    .filter { it.family == current.family && it != current }
                    .take(if (expanded) 5 else 3)
                    .forEachIndexed { i, form ->
                        if (i > 0) HorizontalDivider(color = line)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { choose(form) }
                                .padding(horizontal = u * 36, vertical = u * 14),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Line(form.word, 27)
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
        Banner(34, 1346, 866, 159, "Saved words · Revisit your discoveries") {
            panel = "Saved words"
        }
    }
    if (panel != "")
        Sheet(panel, { panel = "" }) {
            when (panel) {
                "Language" -> {
                    Text("The word builder covers English word families.")
                    Option("Language Explorer") {
                        panel = ""
                        vm.openChild(ChildPage(ChildKind.LANGUAGES))
                    }
                }
                "Word tools" -> {
                    Option("Free-form word builder") { panel = "Free-form word builder" }
                    Option("Explore roots") {
                        panel = ""
                        roots = true
                    }
                    Option("Saved words") { panel = "Saved words" }
                }
                "Free-form word builder" -> WordBuilderForm(vm, current.family.base, ink, green)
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
