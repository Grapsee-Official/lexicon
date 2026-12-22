package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.lexicon.R
import com.lexicon.data.*

@Composable
internal fun Expedition.Tool(i: Int) {
    val tool = catalog.tools[i]
    when (i) {
        0 -> {
            Banner(tool.title, "The harbour market", R.drawable.explore_market)
            Column(Modifier.padding(horizontal = 16.dp)) {
                Section("Choose a language")
                ListPanel {
                    catalog.locales.forEachIndexed { n, item ->
                        if (n != 0) RuleLine()
                        Option(item.title, item.sub, listOf("En", "It", "ব", "Es", "Fr")[n]) { open(item.id) }
                    }
                }
                Section("At the market", "phrasebook")
                Action("Compare five languages") { open("compare") }
                ListPanel {
                    Option("Translate text", "Open the translation studio") { native(ChildKind.TRANSLATION_STUDIO) }
                    RuleLine()
                    Option("Language Explorer", "Languages and offline packs") { native(ChildKind.LANGUAGES) }
                }
            }
        }
        1 -> RootShelf()
        2 -> {
            Banner(tool.title, "Everyday expressions", R.drawable.explore_market)
            var query by rememberSaveable { mutableStateOf("") }
            var filter by rememberSaveable { mutableIntStateOf(0) }
            val categories = listOf("All", "Everyday", "Nature", "Journey")
            Column(Modifier.padding(horizontal = 16.dp)) {
                Find("Search expressions…", query) { query = it }
                Choices(categories, filter) { filter = it }
                Section("Expressions")
                val matches = catalog.expressions.matching(query).filter { filter == 0 || it.sub == categories[filter] }
                if (matches.isEmpty()) Caption("No expressions match these filters.")
                matches.forEach { EntryRow(it, true) }
                Action("Browse the idiom library") { native(ChildKind.IDIOM) }
            }
        }
        3, 7 -> Plan(i == 7)
        4 -> Directory()
        5 -> WritingRoom()
        6 -> Trails()
        8 -> History()
    }
}

@Composable
internal fun Expedition.Language(i: Int) {
    val comparison = key == "compare"
    val languages = catalog.languages
    val language = languages[i]
    Banner(if (comparison) "Phrase table" else language[0], "At the market", R.drawable.explore_market)
    Column(Modifier.padding(horizontal = 16.dp)) {
        var phrase by rememberSaveable { mutableIntStateOf(0) }
        if (comparison) Choices(listOf("Greeting", "Thanks", "Directions", "Tea", "Farewell"), phrase) { phrase = it }
        Section(if (comparison) languages.first()[phrase + 3] else "Everyday phrases")
        ListPanel {
            repeat(5) { n ->
                val row = if (comparison) languages[n] else language
                val column = (if (comparison) phrase else n) + 3
                if (n > 0) RuleLine()
                Row(Modifier.clickable { open("phrase-${if (comparison) n else i}-${column - 3}") }.padding(start = 15.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Title(row[column], 17)
                        Caption(if (comparison) row[0] else if (i == 0) catalog.phraseNames[n] else languages.first()[column])
                    }
                    Speak(row[column], row[0])
                }
            }
        }
        if (!comparison) {
            Action(if (lessonInProgress("lesson", i) == null) "Start market lesson" else "Resume market lesson") { open("lesson", i) }
            ButtonText("Compare five languages") { open("compare") }
        } else {
            Section("Practise a language")
            catalog.locales.forEach { EntryRow(it) }
        }
    }
}

internal val railPhrases = mapOf(
    0 to listOf("One ticket, please.", "Which platform?", "Is this seat free?", "Where do we change trains?", "We’ve arrived."),
    1 to listOf("Un biglietto, per favore.", "Quale binario?", "È libero questo posto?", "Dove cambiamo treno?", "Siamo arrivati."),
    3 to listOf("Un billete, por favor.", "¿Qué andén?", "¿Está libre este asiento?", "¿Dónde cambiamos de tren?", "Hemos llegado."),
    4 to listOf("Un billet, s’il vous plaît.", "Quel quai ?", "Cette place est libre ?", "Où change-t-on de train ?", "Nous sommes arrivés.")
)

@Composable
internal fun Expedition.Phrasebook() {
    Banner("Phrasebook", "At the market", R.drawable.explore_market)
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Find("Find a phrase or translation…", query) { query = it }
        Choices(listOf("All", "Saved") + catalog.locales.map { it.title }, selected) { selected = it }
        val items = catalog.phrases.matching(query).filter { phrase ->
            selected == 0 || (selected == 1 && phrase.id in saved) || phrase.id.startsWith("phrase-${selected - 2}-")
        }
        if (items.isEmpty()) Caption(if (selected == 1 && query.isEmpty()) "Bookmark a phrase to keep it here." else "No matching phrases.")
        items.forEach { PhraseRow(it) }
    }
}

@Composable
private fun Expedition.PhraseRow(item: DiscoveryEntry) {
    Row(Modifier.padding(bottom = 7.dp).fillMaxWidth().panel { open(item.id) }.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Title(item.title, 17); Caption(item.sub) }
        Speak(item.title, item.sub.substringBefore(" ·"))
        Bookmark(item)
    }
}

@Composable
internal fun Expedition.Phrase(item: DiscoveryEntry) {
    val number = catalog.phrases.indexOf(item)
    val language = number / catalog.phraseNames.size
    val use = number % catalog.phraseNames.size
    val context = listOf("At the baker’s counter in the morning", "After someone gives you directions",
        "In the village square", "At a café by the harbour", "Leaving a friend’s house")
    Banner(item.title, item.sub, item.art)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Prose(context[use], 17, Modifier.weight(1f))
            Speak(item.title, catalog.locales[language].title)
        }
        Section("In other languages")
        catalog.phrases.filterIndexed { n, other -> n % catalog.phraseNames.size == use && other != item }.forEach { PhraseRow(it) }
        Action("Practise ${catalog.locales[language].title}") { open("lesson", language) }
        ButtonText("All phrases") { open("phrasebook") }
    }
}

internal val trainLanguages = railPhrases.keys.filter { it != 0 }

internal fun Expedition.lessonInProgress(mode: String, language: Int): TrailRound? {
    val phrases = if (mode == "travel") railPhrases[language] ?: return null else catalog.phraseNames
    return TrailRound.decode(prefs.getString("round:$mode:$language", null), phrases.indices.map { it.toString() })
        ?.takeUnless { it.complete }
}

@Composable
internal fun Expedition.Lesson(scroll: ScrollState) {
    val travel = key == "travel"
    if (travel && index != 1 && "editions2" !in editions) return Edition(2)
    val lang = catalog.languages.getOrNull(index) ?: return Unavailable()
    val answers = if (travel) railPhrases[index] ?: return Unavailable() else lang.drop(3)
    val englishClues = listOf("Greet a shopkeeper before noon.", "Show gratitude.", "Ask for directions to the market.",
        "Order a hot drink made with tea leaves.", "Say goodbye until the next day.")
    val prompts = when {
        travel -> railPhrases.getValue(0)
        index == 0 -> englishClues
        else -> catalog.languages[0].drop(3)
    }
    val bestKey = "best:$key:$index"
    val roundKey = "round:$key:$index"
    val full = answers.indices.map { it.toString() }
    var encoded by rememberSaveable { mutableStateOf((lessonInProgress(key, index) ?: TrailRound(full)).encode()) }
    val round = TrailRound.decode(encoded, full) ?: return Unavailable()
    var choice by rememberSaveable { mutableIntStateOf(-1) }
    val cursor = round.marks.length
    val complete = round.complete
    val correct = round.marks.count { it == '+' }
    fun advance(next: TrailRound) {
        val edit = prefs.edit()
        if (next.complete) {
            edit.remove(roundKey)
            if (next.deck == full) {
                edit.putInt(bestKey, maxOf(next.marks.count { it == '+' }, prefs.getInt(bestKey, 0)))
            }
        } else edit.putString(roundKey, next.encode())
        edit.apply()
        encoded = next.encode()
        choice = -1
    }
    LaunchedEffect(round) { scroll.scrollTo(0) }
    Banner(if (complete) "Lesson results" else lang[0], if (travel) "On the train" else "At the market",
        if (travel) R.drawable.explore_valley else R.drawable.explore_market)
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (complete) {
            Section(lang[0])
            Meter("$correct of ${round.deck.size} correct", "Best full lesson · ${prefs.getInt(bestKey, correct)} of ${answers.size}", correct.toFloat() / round.deck.size)
            if (round.missed.isNotEmpty()) Action("Retry missed phrases") { advance(TrailRound(round.missed)) }
            Section("Listen again")
            round.deck.forEachIndexed { n, id ->
                val i = id.toInt()
                val answer = answers[i]
                Row(Modifier.padding(bottom = 7.dp).fillMaxWidth().panel().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Caption(if (round.marks[n] == '+') "Correct" else "Review this phrase", color = green)
                        Title(answer, 17)
                        Caption(prompts[i])
                    }
                    Speak(answer, lang[0])
                }
            }
            Action("Repeat full lesson") { advance(TrailRound(full)) }
            if (travel) ButtonText("The Traveller’s Pocketbook") { open("editions2") }
            else ButtonText("Compare the phrases") { open("compare") }
        } else {
            val q = round.deck[cursor].toInt()
            Section("Phrase ${cursor + 1} of ${round.deck.size}")
            Column(Modifier.fillMaxWidth().panel().padding(16.dp)) {
                Caption("Choose the ${lang[0]} phrase")
                Title(prompts[q], 20)
            }
            Spacer(Modifier.height(14.dp))
            ListPanel {
                val options = rememberSaveable(q) { listOf(q, (q + 1) % 5, (q + 3) % 5).shuffled().toIntArray() }
                options.forEachIndexed { n, option ->
                    if (n > 0) RuleLine()
                    val result = when {
                        choice < 0 -> ""
                        option == q -> "Correct answer"
                        option == choice -> "Your answer"
                        else -> ""
                    }
                    Option(answers[option], result) {
                        if (choice < 0) choice = option else vm.pronounce(answers[option], lang[0])
                    }
                }
            }
            if (choice >= 0) Action(if (cursor == round.deck.lastIndex) "See results" else "Next phrase") {
                if (choice >= 0 && round.encode() == encoded) advance(round.grade(choice == q))
            }
            if (cursor > 0 || round.deck != full) {
                ButtonText("Restart full lesson") { advance(TrailRound(full)) }
            }
        }
    }
}

@Composable
internal fun Expedition.RootShelf() {
    Banner("Word Builder", "Roots & endings", R.drawable.explore_workshop)
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Find("Search a word, root or ending…", query) { query = it }
        Section("Choose a word")
        val matches = catalog.builds.indices.filter { i -> catalog.builds[i].any { it.contains(query.trim(), true) } }
        if (matches.isEmpty()) Caption("No word family found. Try help, use or -ful.")
        matches.forEach { i ->
            val item = catalog.roots[i]
            val parts = catalog.builds[i].slice(1..3).filter { it.isNotBlank() }
            EntryRow(item.copy(sub = parts.joinToString("  ·  ")), true)
        }
        Action("Open the full word builder") { native(ChildKind.WORD_ACTIONS, 2) }
    }
}

@Composable
internal fun Expedition.Builder(i: Int) {
    val word = catalog.builds[i]
    var part by rememberSaveable { mutableIntStateOf(if (word[1].isEmpty()) 2 else 1) }
    val parts = (1..3).filter { word[it].isNotEmpty() }
    Banner(if (key == "tools1") "Word Builder" else word[0], "Roots & endings", R.drawable.explore_workshop)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("Build a word")
        Column(Modifier.fillMaxWidth().panel().padding(14.dp)) {
            Choices(parts.map { word[it] }, parts.indexOf(part)) { part = parts[it] }
            Caption(listOf("", "Prefix", "Root", "Suffix")[part], color = green)
            Prose("${word[part]}  ·  ${word[part + 3]}", mod = Modifier.padding(bottom = 12.dp))
            RuleLine()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Title(word[0], 26, Modifier.weight(1f))
                Speak(word[0])
            }
            Caption(word[7], size = 15)
        }
        Section("Word family")
        ListPanel {
            word.drop(8).forEachIndexed { n, family ->
                if (n != 0) RuleLine()
                Option(family) { vm.submitSearch(family, true) }
            }
        }
        Section("Explore roots", "tools1")
        catalog.roots.filter { it != entry }.take(2).forEach { EntryRow(it, true) }
        Action("Open the full word builder") { native(ChildKind.WORD_ACTIONS, 2) }
    }
}

@Composable
internal fun Expedition.Shop() {
    Banner(catalog.shop.title, "Premium editions", catalog.shop.art)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("Illustrated editions", "owned", "My editions")
        catalog.editions.forEach { edition ->
            Row(Modifier.padding(bottom = 12.dp).fillMaxWidth().panel { open(edition.id) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Painting(edition.art, Modifier.width(110.dp).height(78.dp).clip(round))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Caption(if (edition.id in editions) "IN YOUR LIBRARY" else "PREVIEW", size = 10, color = green)
                    Title(edition.title, 16)
                    Caption(edition.sub)
                }
            }
        }
        Prose("Try an edition for free. There’s no payment or subscription.", 15, Modifier.padding(12.dp))
    }
}

@Composable
internal fun Expedition.Edition(i: Int) {
    val item = catalog.editions[i]
    val access = item.id in editions
    val lessons = trainLanguages
    val contents = when (i) {
        0 -> catalog.bonus.map { it.title }
        1 -> catalog.prompts.drop(1)
        else -> lessons.map { catalog.locales[it].title + " on the train" }
    }
    var preview by rememberSaveable { mutableStateOf(false) }
    fun visit(j: Int) {
        when (i) {
            0 -> open(catalog.bonus[j].id)
            1 -> open("journal", j + 1)
            else -> open("travel", lessons[j])
        }
    }
    Banner(item.title, if (access) "Your edition" else "Premium edition", item.art)
    Column(Modifier.padding(16.dp)) {
        Prose(item.body)
        Section("Inside the edition")
        ListPanel {
            contents.forEachIndexed { j, title ->
                if (j > 0) RuleLine()
                val detail = when {
                    !access && j != 0 -> "Premium"
                    i == 2 && lessonInProgress("travel", lessons[j]) != null -> "Resume lesson"
                    !access -> "Sample"
                    else -> ""
                }
                Option(title, detail) {
                    if (j == 0 || access) visit(j) else preview = true
                }
            }
        }
        if (access) {
            Action("Open edition") { visit(0) }
            ButtonText("My editions") { open("owned") }
        }
        else if (preview) {
            Section("Demo access")
            Prose("Save the complete edition on this device for free.", 15)
            Action("Add free edition") {
                editions = editions + item.id
                saved = saved + item.id
                prefs.edit().putStringSet("editions", editions).putStringSet("saved", saved).apply()
            }
            ButtonText("Cancel") { preview = false }
        } else {
            Action("Try full edition free") { preview = true }
            Caption("Demo access only. No payment or subscription.")
        }
    }
}
