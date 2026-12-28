package com.lexicon.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.lexicon.data.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

// Configuration reports the usable viewport, excluding system bars on older Android.
internal fun tallStudyLayout(width: Int, height: Int) = height >= width * 1.95f

internal val studyDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

internal fun Calendar.shift(days: Int) =
    (clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, days) }

internal fun Calendar.monday() = shift(-((get(Calendar.DAY_OF_WEEK) + 5) % 7))

internal fun Calendar.display(pattern: String) = SimpleDateFormat(pattern, Locale.US).format(time)

internal fun Calendar.key() = display("yyyy-MM-dd")

internal fun percentOf(value: Int, total: Int) =
    if (total == 0) 0 else (value * 100.0 / total).roundToInt().coerceIn(0, 100)

internal data class StudyCard(
    val id: String,
    val word: String,
    val definition: String,
    val language: String = "English",
)

internal data class Deck(val id: String, val title: String, val cards: List<StudyCard>)

internal data class PracticeTask(
    val id: String,
    val title: String,
    val minutes: Int,
    val deck: String,
)

internal data class ActivityDay(val day: String, val count: Int, val remembered: Int)

internal data class ActivityBar(val label: String, val count: Int)

internal fun studyBars(days: List<ActivityDay>, period: String, monday: String): List<ActivityBar> {
    if (period == "Week") {
        val week = days.filter { it.day >= monday }
        return studyDays.mapIndexed { i, day ->
            ActivityBar(day.take(1), week.getOrNull(i)?.count ?: 0)
        }
    }
    // The journal retains 30 local calendar days. Never invent older dates
    // from a word's latest review timestamp.
    return days.chunked(5).map {
        ActivityBar(it.first().day.takeLast(2), it.sumOf { day -> day.count })
    }
}

internal fun reviewStreak(days: List<ActivityDay>): Int =
    days
        .asReversed()
        .drop(if (days.lastOrNull()?.count == 0) 1 else 0)
        .takeWhile { it.count > 0 }
        .size

private val italianCards =
    listOf(
            "casa" to "house",
            "libro" to "book",
            "giardino" to "garden",
            "sole" to "sun",
            "fiore" to "flower",
            "albero" to "tree",
            "strada" to "road",
            "ponte" to "bridge",
            "fiume" to "river",
            "mattina" to "morning",
            "parola" to "word",
            "scuola" to "school",
        )
        .map { (word, meaning) -> StudyCard("practice:it:$word", word, meaning, "Italian") }

internal class StudyData(context: Context, val f: Folio) {
    val prefs = context.getSharedPreferences("learning", 0)
    val journal = RecallJournal(context)
    val now = Calendar.getInstance()
    val today = now.key()
    val days =
        (-29..0).map { offset ->
            val (key, n, correct) = journal.activity(offset)
            ActivityDay(key, n, correct)
        }
    val streak = maxOf(f.s.dayStreak, reviewStreak(days))
    val lists =
        f.s.studyLists.map { list ->
            Deck(
                list.id,
                list.title,
                list.wordIds.distinct().mapNotNull { id ->
                    f.vm.resolveWord(id)?.let { entry ->
                        entry.definitions.firstOrNull()?.let {
                            StudyCard(id, entry.word, it, entry.language.substringBefore(" ("))
                        }
                    }
                },
            )
        }
    val vocabulary = lists.flatMap { it.cards }.distinctBy { it.id }
    val italian = Deck("italian", "Italian vocabulary", italianCards)
    val topics =
        listOf(
            Deck(
                "everyday",
                "Everyday Phrases",
                listOf(
                        "How are you?" to "Ask someone how they are feeling.",
                        "See you soon" to "Say goodbye when you expect to meet again.",
                        "Take your time" to "There is no need to hurry.",
                        "Much appreciated" to "Express gratitude.",
                    )
                    .map { (term, meaning) -> StudyCard("practice:phrase:$term", term, meaning) },
            ),
            Deck(
                "travel",
                "Travel & Places",
                listOf(
                        "footpath" to "A path for people walking.",
                        "hamlet" to "A very small village.",
                        "crossroads" to "A place where roads meet.",
                        "itinerary" to "A plan for a journey.",
                    )
                    .map { (term, meaning) -> StudyCard("practice:travel:$term", term, meaning) },
            ),
            Deck(
                "idioms",
                "Expressions & Idioms",
                LexiconData.idiomsAndPhrases.map {
                    StudyCard("practice:idiom:" + it.id, it.phrase, it.meaning, it.language)
                },
            ),
            Deck(
                "academic",
                "Academic Words",
                listOf(
                        "hypothesis" to "An idea that can be tested.",
                        "inference" to "A conclusion drawn from evidence.",
                        "analysis" to "A detailed examination of something.",
                        "citation" to "A reference to a source.",
                    )
                    .map { (term, meaning) -> StudyCard("practice:academic:$term", term, meaning) },
            ),
        )
    val cards = (vocabulary + italianCards + topics.flatMap { it.cards }).distinctBy { it.id }
    val records = cards.associate { it.id to journal.record(it.id) }
    val mastered = records.filterValues { (it?.interval ?: 0) >= 7 }.keys
    val enrolled =
        (vocabulary + italianCards + cards.filter { records[it.id] != null }).distinctBy { it.id }
    val due =
        enrolled
            .filter { (records[it.id]?.due ?: 0L) <= now.timeInMillis }
            .sortedBy { records[it.id]?.due ?: 0L }
    val all = Deck("all", "Everyday Vocabulary", vocabulary)
    val decks = listOf(all, italian) + lists + topics
    val recent =
        decks.find { it.id == prefs.getString("recentDeck", "all") && it.cards.isNotEmpty() }
            ?: decks.first { it.cards.isNotEmpty() }
    val target = prefs.getInt("targetMinutes", 20).coerceIn(5, 120)
    val practiceDays = prefs.getStringSet("practiceDays", studyDays.toSet()).orEmpty().toSet()
    val tasks =
        listOf(
            PracticeTask("vocabulary", "Daily vocabulary", 5, "all"),
            PracticeTask("review", "Flashcard review", 5, "italian"),
            PracticeTask("reading", "Reading practice", 10, "reading"),
        )

    fun completed(date: String) = prefs.getStringSet("done:$date", emptySet()).orEmpty().toSet()

    fun complete(date: String, task: String, value: Boolean) {
        val done = completed(date)
        prefs.edit().putStringSet("done:$date", if (value) done + task else done - task).apply()
    }

    fun sessionCards(key: String): List<StudyCard> =
        when (key) {
            "due" -> due
            "review" -> enrolled.sortedBy { records[it.id]?.due ?: 0L }
            else -> decks.find { it.id == key }?.cards.orEmpty()
        }
}

@Composable
internal fun Folio.studyData(): StudyData {
    val context = LocalContext.current
    val plan = remember(context) { context.getSharedPreferences("learning", Context.MODE_PRIVATE) }
    val recall = remember(context) { context.getSharedPreferences("learning_recall", Context.MODE_PRIVATE) }
    var change by remember { mutableIntStateOf(0) }
    DisposableEffect(plan, recall) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> change++ }
        plan.registerOnSharedPreferenceChangeListener(listener)
        recall.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            plan.unregisterOnSharedPreferenceChangeListener(listener)
            recall.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    return remember(s.studyLists, s.catalogInfo, s.dayStreak, change) { StudyData(context, this) }
}

internal fun Folio.studyPage(index: Int) =
    vm.openChild(ChildPage(ChildKind.STUDY_LIST, index = index))

internal fun Folio.openCards() = vm.openChild(ChildPage(ChildKind.PRACTICE))

internal fun Folio.review(deck: String) = vm.openChild(ChildPage(ChildKind.PRACTICE, deck, 4))

internal fun pendingReview(prefs: SharedPreferences, key: String, ids: Set<String>): List<String> {
    val stored = runCatching { org.json.JSONArray(prefs.getString("session:folio:$key", "[]")) }
        .getOrElse { org.json.JSONArray() }
    return (0 until stored.length()).map { stored.optString(it) }.filter { it in ids }.distinct()
}

internal fun reviewBatch(ids: List<String>, records: Map<String, RecallRecord?>, limit: Int): List<String> =
    ids.sortedBy { records[it]?.due ?: Long.MIN_VALUE }.take(limit)
