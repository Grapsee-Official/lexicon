package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lexicon.R
import com.lexicon.data.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun trailDay(date: Date = Date()) = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

internal fun dailyQueue(words: List<DiscoveryEntry>, done: Set<String>, goal: Int): List<DiscoveryEntry> {
    val remaining = words.filterNot { it.id in done }
    return remaining.take((goal - (words.size - remaining.size)).coerceAtLeast(0))
}

// The serialized order is also the order of the marks. Preserve the selected starting
// word and keep a retry independent from the screen that launched the original round.
internal data class TrailRound(val deck: List<String>, val marks: String = "") {
    val complete get() = deck.size == marks.length
    val missed get() = deck.filterIndexed { i, _ -> marks.getOrNull(i) == '-' }
    fun encode() = deck.joinToString(",") + "|" + marks
    fun grade(known: Boolean) = if (complete) this else copy(marks = marks + if (known) "+" else "-")
    companion object {
        fun decode(raw: String?, validIds: List<String> = ExploreCatalog.words.map { it.id }): TrailRound? {
            if (raw == null || '|' !in raw) return null
            val deck = raw.substringBefore('|').split(',')
            val marks = raw.substringAfter('|')
            if (marks.length > deck.size || marks.any { it !in "+-" } || deck.distinct() != deck ||
                deck.any { it !in validIds }) return null
            return TrailRound(deck, marks)
        }
    }
}

internal fun Expedition.practised(): Set<String> =
    if (prefs.getString("date", "") == trailDay()) ids("practised").intersect(catalog.words.map { it.id }.toSet()) else emptySet()

internal fun Expedition.practise(items: List<DiscoveryEntry>) {
    val deck = items.filter { it in catalog.words }.map { it.id }.distinct()
    if (deck.isNotEmpty()) open("review/" + TrailRound(deck).encode())
}

private fun DiscoveryEntry.recallKey() = "explore-" + title.lowercase()

private fun Expedition.cardsFor(id: String): List<DiscoveryEntry> {
    val journal = RecallJournal(context)
    val known = ids("known")
    return when (id) {
        "deck-saved" -> catalog.words.filter { it.id in saved }
        "deck-learning" -> catalog.words.filter { it.id !in known && journal.record(it.recallKey()) != null }
        "deck-due" -> catalog.words.filter { (journal.record(it.recallKey())?.due ?: Long.MAX_VALUE) <= System.currentTimeMillis() }
        else -> catalog.words
    }
}

@Composable
internal fun Expedition.Meter(title: String, detail: String, fraction: Float) {
    Column(Modifier.fillMaxWidth().panel().padding(16.dp)) {
        Title(title, 17)
        Box(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(8.dp).background(wash, CircleShape)) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(green, CircleShape))
        }
        Caption(detail)
    }
}

@Composable
internal fun Expedition.Plan(study: Boolean) {
    Banner(if (study) "Study plan" else "Flashcards", "A little every day", R.drawable.explore_valley)
    val words = catalog.words
    val done = practised()
    val goals = listOf(3, 5, 7, 9)
    var goal by remember { mutableIntStateOf(prefs.getInt("goal", 5).coerceIn(1, words.size)) }
    val queue = dailyQueue(words, done, goal)
    val last = TrailRound.decode(prefs.getString("lastRound", null))
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (study) {
            Section("Daily trail goal")
            Choices(goals.map { "$it words" }, goals.indexOf(goal)) {
                goal = goals[it]
                prefs.edit().putInt("goal", goal).apply()
            }
        }
        Section("Today’s practice", "progress", "Progress")
        Meter(if (done.size >= goal) "Goal met · ${done.size} words reviewed" else "${done.size} of $goal words reviewed",
            "${ids("known").size} of ${words.size} trail words remembered", done.size.toFloat() / goal)
        if (last != null && !last.complete && !study) {
            Action("Resume card ${last.marks.length + 1} of ${last.deck.size}") { open("review/" + last.encode()) }
        } else if (study && queue.isEmpty()) {
            Action("See today’s progress") { open("progress") }
        } else {
            Action(if (study) "Practise ${queue.size} more" else "Start review") {
                practise(if (study) queue else words)
            }
        }
        Section(if (study) "Up next" else "Your decks")
        if (study) {
            if (queue.isEmpty()) Caption("Your next set will be ready tomorrow.")
            queue.forEach { EntryRow(it, true) }
        } else {
            ListPanel {
                catalog.decks.forEachIndexed { n, deck ->
                    if (n > 0) RuleLine()
                    val count = cardsFor(deck.id).size
                    Option(deck.title, if (count == 1) "1 card" else "$count cards") { open(deck.id) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        EntryRow(catalog.tools[if (study) 8 else 7])
        Action(if (study) "Personal study plan" else "My study lists") {
            if (study) native(ChildKind.STUDY_LIST, 3) else vm.navigate(ScreenRoute.STUDY_LISTS)
        }
    }
}

@Composable
internal fun Expedition.Deck(item: DiscoveryEntry) {
    val cards = cardsFor(item.id)
    Banner(item.title, item.sub, item.art)
    Column(Modifier.padding(16.dp)) {
        if (cards.isEmpty()) {
            Prose(when (item.id) {
                "deck-saved" -> "Bookmark a trail word to make your own deck."
                "deck-due" -> "Nothing is due. A missed card comes back in ten minutes. Remembered words get a longer break."
                else -> "When you choose “Still learning” during a review, the word will appear here."
            })
            Action(if (item.id == "deck-saved") "Browse trail words" else "See all cards") {
                open(if (item.id == "deck-saved") "words" else "deck-road")
            }
        } else {
            val known = ids("known")
            val count = cards.count { it.id in known }
            Meter(if (cards.size == 1) "1 card" else "${cards.size} cards", "$count remembered", count.toFloat() / cards.size)
            Action("Review this deck") { practise(cards) }
            Section("Inside the deck")
            cards.forEach { EntryRow(it, true) }
        }
    }
}

@Composable
internal fun Expedition.TrailProgress() {
    val done = practised()
    val known = ids("known")
    val goal = prefs.getInt("goal", 5).coerceIn(1, catalog.words.size)
    val last = TrailRound.decode(prefs.getString("lastRound", null))
    Banner("Trail progress", "Your journey", R.drawable.explore_valley)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("Today", "tools7", "Study plan")
        Meter("${done.size} reviewed · goal $goal", "${known.size} remembered across all sessions", done.size.toFloat() / goal)
        if (last != null) {
            Section(if (last.complete) "Last review" else "In progress")
            ListPanel {
                last.deck.forEachIndexed { n, id ->
                    if (n > 0) RuleLine()
                    Option(catalog.entries.getValue(id).title, when (last.marks.getOrNull(n)) {
                        '+' -> "Remembered"
                        '-' -> "Still learning"
                        else -> "Up next"
                    }) { open(id) }
                }
            }
            if (!last.complete) Action("Resume review") { open("review/" + last.encode()) }
            else if (last.missed.isNotEmpty()) Action("Review missed cards") { practise(last.missed.map { catalog.entries.getValue(it) }) }
        }
        Section("Reading", "tools4", "Library")
        val completed = catalog.reading.filter { canOpen(it.id) && it.id in read }
        val available = catalog.reading.count { canOpen(it.id) }
        Meter("${completed.size} of $available pieces read", "${catalog.walks.indices.count { finishedWalk(it) }} of ${catalog.walks.size} journeys complete",
            completed.size.toFloat() / available)
        Section("Market lessons", "tools0", "Languages")
        LessonLinks("lesson", catalog.locales.indices.toList())
        val train = trainLanguages.filter { it == 1 || "editions2" in editions }
        if (train.any { prefs.contains("best:travel:$it") || prefs.contains("round:travel:$it") }) {
            Section("Train lessons", "editions2", "Pocketbook")
            LessonLinks("travel", train)
        }
        Action("Learning progress across Lexora") { native(ChildKind.STUDY_LIST, 2) }
    }
}

@Composable
private fun Expedition.LessonLinks(mode: String, languages: List<Int>) {
    ListPanel {
        languages.forEachIndexed { n, i ->
            if (n > 0) RuleLine()
            val best = prefs.getInt("best:$mode:$i", -1)
            val active = lessonInProgress(mode, i)
            val label = when {
                active != null -> "Resume · phrase ${active.marks.length + 1} of ${active.deck.size}"
                best >= 0 -> "Best result · $best of 5"
                else -> "Start a lesson"
            }
            Option(catalog.locales[i].title, label) { open(mode, i) }
        }
    }
}

@Composable
internal fun Expedition.Review(scroll: ScrollState) {
    var encoded by rememberSaveable { mutableStateOf(key.substringAfter('/')) }
    val round = TrailRound.decode(encoded) ?: return Unavailable()
    var revealed by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val journal = remember { RecallJournal(context) }
    val cursor = round.marks.length
    LaunchedEffect(encoded) { if (cursor > 0 || scroll.value > 0) scroll.scrollTo(0) }
    Banner(if (round.complete) "Review complete" else "Flashcards", "Words for the road", R.drawable.explore_workshop)
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (round.complete) {
            val hits = round.deck.size - round.missed.size
            Section("Your results")
            Meter("$hits of ${round.deck.size} remembered", if (round.missed.isEmpty()) "Every card remembered" else "${round.missed.size} for another try",
                hits.toFloat() / round.deck.size)
            fun restart(deck: List<String>) {
                encoded = TrailRound(deck).encode()
                prefs.edit().putString("lastRound", encoded).apply()
            }
            if (round.missed.isNotEmpty()) {
                Action("Review missed cards") { restart(round.missed) }
                round.missed.forEach { EntryRow(catalog.entries.getValue(it), true) }
            }
            Action("Review again") { restart(round.deck) }
            ButtonText("Trail progress") { open("progress") }
        } else {
            val word = catalog.entries.getValue(round.deck[cursor])
            Section("Card ${cursor + 1} of ${round.deck.size}")
            Column(Modifier.fillMaxWidth().panel { revealed = true }.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Painting(word.art, Modifier.size(70.dp), true)
                Title(word.title, 30)
                Caption(word.sub)
                Row { Speak(word.title); Bookmark(word) }
                if (revealed) {
                    Prose(word.body)
                    Caption(catalog.examples[catalog.words.indexOf(word)][0], Modifier.padding(top = 10.dp), 14)
                }
            }
            if (!revealed) Action("Reveal meaning") { revealed = true }
            else {
                fun rate(ok: Boolean) {
                    if (!revealed) return
                    if (!journal.rate(word.recallKey(), if (ok) 2 else 0)) {
                        error = true
                        return
                    }
                    val next = round.grade(ok)
                    val known = ids("known")
                    prefs.edit().putString("date", trailDay()).putStringSet("practised", practised() + word.id)
                        .putStringSet("known", if (ok) known + word.id else known - word.id)
                        .putString("lastRound", next.encode()).apply()
                    error = false
                    revealed = false
                    encoded = next.encode()
                }
                if (error) Caption("Couldn’t save this review. Try again.")
                Action("I knew it") { rate(true) }
                Action("Still learning") { rate(false) }
            }
        }
    }
}
