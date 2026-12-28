package com.lexicon.ui.screens

import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DarkHighlight
import com.lexicon.ui.theme.DarkRule
import com.lexicon.ui.theme.DarkSecondary
import com.lexicon.ui.theme.DarkSelected
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.lexicon.StudyReminder
import com.lexicon.data.*
import com.lexicon.ui.theme.LongFontFamily
import java.util.Calendar
import org.json.JSONArray

private val Folio.studyCover get() = if (night) DarkSecondary else Color(0xFF253F35)
private val Folio.studyOnCover get() = if (night) DarkForeground else Color(0xFFFFF1D6)

@Composable
private fun StudyCaption(text: String, color: Color) {
    if (MaterialTheme.colorScheme.background == com.lexicon.ui.theme.DarkBackground) {
        Text(text, color = color, fontFamily = LongFontFamily, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            fontSize = 14.sp, lineHeight = 20.sp)
    } else Text(text, color = color, fontSize = 13.sp, lineHeight = 19.sp)
}

@Composable
private fun Folio.StudyButton(label: String, click: () -> Unit) {
    Button(
        onClick = click,
        modifier = Modifier.heightIn(min = if (s.largeTargets) 56.dp else 48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (night) DarkSelected else studyCover,
            contentColor = if (night) onFill else studyOnCover,
        ),
    ) {
        Text(label, modifier = Modifier.weight(1f, fill = false), textAlign = TextAlign.Center)
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp))
    }
}

@Composable
private fun Folio.StudyHistory(data: StudyData, dismiss: () -> Unit) {
    Sheet("Study history", dismiss) {
        val active = data.days.filter { it.count > 0 || data.completed(it.day).isNotEmpty() }
        if (active.isEmpty()) Text("Reviews and completed study tasks will appear here.")
        active.asReversed().forEach { day ->
            Text(day.day, fontFamily = LongFontFamily)
            Text("${day.count} reviews · ${day.remembered} remembered · ${data.completed(day.day).size} tasks done")
        }
        Option("Learning progress") {
            dismiss()
            studyPage(2)
        }
        Option("Personal study plan") {
            dismiss()
            studyPage(3)
        }
    }
}

@Composable
private fun Folio.StudyLinks() {
    PreferencePanel(s, "Study tools") {
        PreferenceRow(s, Icons.Outlined.Insights, "Learning progress", click = { studyPage(2) })
        HorizontalDivider(color = line)
        PreferenceRow(s, Icons.Outlined.CalendarToday, "Personal study plan", click = { studyPage(3) })
    }
}

@Composable
internal fun Folio.Flashcards() {
    val data = studyData()
    val deck = data.recent
    val pinned = data.prefs.getBoolean("pinned:" + deck.id, false)
    val learned = deck.cards.count { it.id in data.mastered }
    val hasReviewed = deck.cards.any { data.records[it.id] != null }
    var filter by rememberSaveable { mutableStateOf("Starter decks") }
    var schedule by rememberSaveable { mutableStateOf(false) }
    val choices = when (filter) {
        "My decks" -> data.decks.filter { it in data.lists || data.prefs.getBoolean("pinned:" + it.id, false) }
        else -> data.topics + data.italian
    }
    PageHeading("Flashcards & Review", "") {
        ButtonIcon(
            if (pinned) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            if (pinned) "Unpin ${deck.title}" else "Pin ${deck.title}",
        ) { data.prefs.edit().putBoolean("pinned:" + deck.id, !pinned).apply() }
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).cover(s, studyCover, RoundedCornerShape(20.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudyCaption(if (hasReviewed) "Last practised deck" else "Start with a deck", studyOnCover)
            Text(deck.title, fontSize = 30.sp, lineHeight = 36.sp, fontFamily = LongFontFamily, color = studyOnCover)
            StudyCaption("${deck.cards.size} cards · $learned mastered", studyOnCover)
            LinearProgressIndicator(
                progress = { learned.toFloat() / deck.cards.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = if (night) DarkAccent else Color(0xFFE4C783),
                trackColor = studyOnCover.copy(alpha = .22f),
            )
            Button(
                onClick = { review(deck.id) },
                colors = ButtonDefaults.buttonColors(containerColor = if (night) DarkSelected else studyOnCover, contentColor = if (night) DarkForeground else studyCover),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(if (hasReviewed) "Practise this deck" else "Start review") }
        }
        Column {
            PreferenceRow(
                s, Icons.Outlined.History, "Due for review",
                if (data.due.size == 1) "1 card ready" else "${data.due.size} cards ready",
                click = { if (data.due.isEmpty()) schedule = true else review("due") },
            )
            HorizontalDivider(color = line)
            PreferenceRow(
                s, Icons.Outlined.DateRange, "Spaced repetition",
                "See when cards return", click = { schedule = true },
            )
        }
        Column {
            SettingsSection("Browse decks", ink)
            Tags(listOf("Starter decks", "My decks"), filter) { filter = it }
            if (choices.isEmpty()) StudyCaption("Create a study list or pin a deck to see it here.", green)
            choices.forEach { item ->
                PreferenceRow(
                    s, Icons.Outlined.Style, item.title,
                    if (item.cards.size == 1) "1 card" else "${item.cards.size} cards",
                    click = { review(item.id) },
                )
                HorizontalDivider(color = line)
            }
            if (filter == "My decks") TextButton(onClick = { vm.navigate(ScreenRoute.STUDY_LISTS) }) {
                Text("Manage study lists", color = green)
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    StudyLinks()
    if (schedule) Sheet("Spaced repetition", { schedule = false }) {
        Text(if (data.due.isEmpty()) "No cards are due right now." else "${data.due.size} cards ready to review.")
        Text("Again brings a card back in ten minutes. Hard brings it back tomorrow. Remembered starts at three days for a new card, with longer intervals as recall improves.")
        if (data.due.isNotEmpty()) Option("Review due cards") {
            schedule = false
            review("due")
        }
        Option("Review all enrolled cards") {
            schedule = false
            review("review")
        }
        Option("Learning progress") {
            schedule = false
            studyPage(2)
        }
    }
}

@Composable
internal fun Folio.StudySession(page: ChildPage) {
    val data = studyData()
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("learning_recall", 0)
    val deck =
        remember(page.key) {
            if (!page.key.startsWith("shelf:")) data.decks.find { it.id == page.key }
            else {
                val id = page.key.removePrefix("shelf:")
                val shelf =
                    readShelves(context.getSharedPreferences("personal_shelves", 0)).find {
                        it.id == id
                    }
                val ids =
                    when (id) {
                        "Favorites" -> s.favoriteWordIds
                        "Bookmarks" -> s.savedWordIds
                        else -> shelf?.words.orEmpty()
                    }
                Deck(
                    page.key,
                    shelf?.title ?: id,
                    ids.mapNotNull { key ->
                        vm.resolveWord(key)?.let { word ->
                            word.definitions.firstOrNull()?.let {
                                StudyCard(key, word.word, it, word.language)
                            }
                        }
                    },
                )
            }
        }
    val name = deck?.title ?: if (page.key == "due") "Spaced repetition" else "Review"
    val session = "session:folio:" + page.key
    val cards = remember(page.key) { deck?.cards ?: data.sessionCards(page.key) }
    val byId = remember { cards.associateBy { it.id } }
    val pending = remember(page.key) { pendingReview(prefs, page.key, byId.keys) }
    val limit = if (page.key == "italian") cards.size else s.todayGoalWords.coerceIn(1, 50)
    var queue by rememberSaveable {
        mutableStateOf(ArrayList(pending.ifEmpty {
            val ids = cards.map { it.id }
            if (page.key == "due" || page.key == "review") ids.take(limit)
            else reviewBatch(ids, ids.associateWith(data.journal::record), limit)
        }))
    }
    val length = rememberSaveable {
        if (pending.isEmpty()) queue.size
        else prefs.getInt("$session:length", minOf(cards.size, limit)).coerceAtLeast(queue.size)
    }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    val card = queue.firstOrNull()?.let { byId[it] }
    LaunchedEffect(page.key) {
        prefs.edit().putInt("$session:length", length).apply()
        if (deck != null && cards.isNotEmpty() && !page.key.startsWith("shelf:"))
            data.prefs.edit().putString("recentDeck", deck.id).apply()
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = u * 30, vertical = u * 20),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ButtonIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", vm::navigateBack)
        Line(name, 32, Modifier.weight(1f).padding(start = u * 10))
        if (card != null) Line("${length-queue.size+1} / $length", 22, color = green)
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = u * 44),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Meter(if (length == 0) 0f else 1 - queue.size.toFloat() / length, Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
        if (card == null) {
            Line(if (length > 0) "Review complete" else "No cards ready", 39)
            Gap(18)
            Label(
                if (length > 0) "$length cards reviewed."
                else "Choose another deck or check back later.",
                26,
                true,
            )
            Gap(30)
            StudyButton("Learning progress") { studyPage(2) }
            Gap(25)
            Chip("Back", false) { vm.navigateBack() }
        } else {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).cover(s, studyCover, RoundedCornerShape(20.dp))
                    .heightIn(min = 240.dp).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            ) {
                StudyCaption(card.language, studyOnCover)
                Text(
                    card.word,
                    color = studyOnCover,
                    fontSize = 34.sp,
                    fontFamily = LongFontFamily,
                    lineHeight = 40.sp,
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = { vm.pronounce(card.word, card.language) }) {
                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, "Listen", tint = studyOnCover)
                }
                if (revealed) {
                    HorizontalDivider(color = studyOnCover.copy(alpha = .35f))
                    Text(card.definition, color = studyOnCover, fontFamily = LongFontFamily,
                        fontSize = 22.sp, lineHeight = 30.sp, textAlign = TextAlign.Center)
                }
            }
            Gap(34)
            if (revealed) {
                Row(horizontalArrangement = Arrangement.spacedBy(u * 14)) {
                    listOf("Again", "Hard", "Remembered").forEachIndexed { rating, label ->
                        Box(
                            Modifier.weight(if (rating == 2) 1.55f else 1f)
                                .heightIn(min=48.dp)
                                .frame(28, if (rating == 2) fill(Color(0xFF65733F)) else surface)
                                .clickable {
                                    if (queue.firstOrNull() != card.id) return@clickable
                                    val next = queue.drop(1)
                                    if (data.journal.rate(card.id, rating, session, next)) {
                                        if (next.isEmpty()) {
                                            val task =
                                                data.tasks.firstOrNull { it.deck == page.key }?.id
                                            if (task != null) data.complete(data.today, task, true)
                                        }
                                        if (rating == 2) {
                                            val list = data.lists.find { it.id == page.key }
                                            val ordered =
                                                s.studyLists.firstOrNull {
                                                    it.id == list?.id ||
                                                        (page.key == "all" &&
                                                            it.wordIds.getOrNull(
                                                                it.completedWords
                                                            ) == card.id)
                                                }
                                            if (
                                                ordered != null &&
                                                    ordered.wordIds.getOrNull(
                                                        ordered.completedWords
                                                    ) == card.id
                                            )
                                                vm.advanceStudyList(ordered.id)
                                        }
                                        revealed = false
                                        queue = ArrayList(next)
                                        failure = false
                                    } else failure = true
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = if (rating == 2) onFill else green,
                                fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(6.dp))
                        }
                    }
                }
                if (failure) Label("Could not save the review. Please try again.", 23, true)
            } else StudyButton("Show answer") { revealed = true }
        }
    }
}

@Composable
internal fun Folio.LearningProgress() {
    val data = studyData()
    var period by rememberSaveable { mutableStateOf("Week") }
    var selectedBar by rememberSaveable(period) { mutableIntStateOf(-1) }
    var history by rememberSaveable { mutableStateOf(false) }
    var info by rememberSaveable { mutableStateOf(false) }
    val monday = data.now.monday()
    val bars = studyBars(data.days, period, monday.key())
    val since = when (period) {
        "Week" -> monday.key()
        "Month" -> data.days.first().day
        else -> ""
    }
    val reviewed = data.records.values.filterNotNull().count { record ->
        Calendar.getInstance().apply { timeInMillis = record.last }.key() >= since
    }
    val mastered = data.mastered.size
    val total = data.enrolled.size
    val percent = percentOf(mastered, total)
    val reviews = bars.sumOf { it.count }
    val high = bars.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    val languages = data.enrolled.groupBy { it.language }.toList().sortedByDescending { it.second.size }

    PageHeading("Learning Progress", "") {
        ButtonIcon(Icons.Outlined.History, "Study history") { history = true }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).cover(s, studyCover, RoundedCornerShape(20.dp))
                .clickable(role = Role.Button, onClickLabel = "How mastery is measured") { info = true }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StudyCaption("Vocabulary mastered", studyOnCover)
            Text("$mastered of $total", fontFamily = LongFontFamily, fontSize = 38.sp,
                lineHeight = 45.sp, color = studyOnCover)
            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = if (night) DarkAccent else Color(0xFFE4C783),
                trackColor = studyOnCover.copy(alpha = .22f),
            )
            StudyCaption("$percent% mastered · ${data.streak} day streak", studyOnCover)
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSection("Review activity", ink)
            Tags(listOf("Week", "Month", "All time"), period) { period = it }
            Text(
                when (period) {
                    "Week" -> monday.display("MMM d") + " – " + monday.shift(6).display("MMM d")
                    "Month" -> "Last 30 days"
                    else -> "All recorded cards"
                },
                fontFamily = LongFontFamily, fontSize = 21.sp, lineHeight = 27.sp, color = ink,
            )
            StudyCaption(
                if (reviewed == 1) "1 distinct card reviewed" else "$reviewed distinct cards reviewed",
                green,
            )
            if (period == "All time") StudyCaption("Daily review history covers the last 30 days.", green)
            if (reviews == 0) {
                HorizontalDivider(color = line)
                StudyCaption("No review sessions recorded for this chart yet.", green)
            } else {
                val active = bars.getOrNull(selectedBar)
                val activeDate = if (period == "Week") monday.shift(selectedBar.coerceAtLeast(0))
                    else data.now.shift(-29 + selectedBar.coerceAtLeast(0) * 5)
                val selectedDates = if (period == "Week") activeDate.display("EEE, MMM d")
                    else activeDate.display("MMM d") + " – " + activeDate.shift(4).display("MMM d")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    bars.forEachIndexed { index, bar ->
                        val date = if (period == "Week") monday.shift(index) else data.now.shift(-29 + index * 5)
                        val description = date.display("EEEE, MMM d") +
                            (if (period == "Week") "" else " through " + date.shift(4).display("MMM d")) +
                            ", ${bar.count} reviews"
                        Column(
                            Modifier.widthIn(min = if (s.largeTargets) 56.dp else 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (index == selectedBar) wash else Color.Transparent)
                                .selectable(index == selectedBar, role = Role.RadioButton) { selectedBar = index }
                                .semantics { contentDescription = description }
                                .padding(horizontal = 7.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.height(82.dp).width(24.dp), contentAlignment = Alignment.BottomCenter) {
                                Box(
                                    Modifier.fillMaxWidth().height(2.dp + (76.dp * (bar.count.toFloat() / high)))
                                        .background(if (index == selectedBar) (if (night) DarkHighlight else studyCover) else if (night) DarkRule else green.copy(alpha = .52f),
                                            RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)),
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(if (period == "Week") studyDays[index] else bar.label, fontSize = 12.sp, color = green)
                        }
                    }
                }
                StudyCaption(
                    if (active == null) {
                        if (reviews == 1) "1 review in chart" else "$reviews reviews in chart"
                    }
                    else "$selectedDates · ${active.count} " + if (active.count == 1) "review" else "reviews",
                    green,
                )
            }
        }
        Column {
            SettingsSection("By language", ink)
            languages.forEach { (name, words) ->
                val count = words.count { it.id in data.mastered }
                val code = learningLanguageCode(name, s.catalogInfo?.languages.orEmpty().map { it.code to it.name })
                val description = "$count of ${words.size} mastered"
                if (code != null) {
                    PreferenceRow(s, Icons.Outlined.Language, name, description) {
                        vm.openChild(ChildPage(ChildKind.LANGUAGE, code))
                    }
                } else {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text(name, color = ink)
                        StudyCaption(description, green)
                    }
                }
                HorizontalDivider(color = line)
            }
        }
        StudyButton(if (data.due.isEmpty()) "Browse decks" else "Review due cards") {
            if (data.due.isEmpty()) openCards() else review("due")
        }
    }
    if (history) StudyHistory(data) { history = false }
    if (info) Sheet("Vocabulary mastered", { info = false }) {
        Text("A card counts as mastered once its review interval reaches one week. Changing the date range filters review activity. Mastery and streak show your current standing.")
        Text("The chart counts repeat reviews. Distinct cards are counted by their latest review date.")
    }
}

@Composable
internal fun Folio.PersonalPlan() {
    val data = studyData()
    val context = LocalContext.current
    var week by rememberSaveable { mutableIntStateOf(0) }
    val monday = data.now.monday().shift(week * 7)
    val todayIndex = (data.now.get(Calendar.DAY_OF_WEEK) + 5) % 7
    var day by rememberSaveable { mutableIntStateOf(todayIndex) }
    val date = monday.shift(day)
    val key = date.key()
    val today = key == data.today
    var panel by rememberSaveable { mutableStateOf("") }
    val done = data.completed(key)
    val days = data.practiceDays
    val target = data.target
    val scheduled = studyDays[day] in days || done.isNotEmpty()
    val minutes = data.tasks.filter { it.id in done }.sumOf { it.minutes }
    val next = data.tasks.firstOrNull { it.id !in done }

    fun start(task: PracticeTask) {
        if (task.id == "reading") {
            val store = context.getSharedPreferences("reader_library", 0)
            val ids = classics.map { it.id } + store.getStringSet("books", emptySet()).orEmpty()
            val recent = ids.filter { store.getLong("$it:opened", 0L) > 0L }
                .maxByOrNull { store.getLong("$it:opened", 0L) }
            if (recent != null) vm.openChild(ChildPage(ChildKind.READING_LIBRARY, recent, 3))
            else vm.openChild(ChildPage(ChildKind.READING_LIBRARY))
        } else review(task.deck)
    }

    PageHeading("Personal Study Plan", "") {
        ButtonIcon(Icons.Outlined.History, "Study history") { panel = "History" }
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(20.dp)).cover(s, studyCover, RoundedCornerShape(20.dp))
            .padding(horizontal = 3.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { week-- }) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous week", tint = studyOnCover)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(monday.display("MMM d") + " – " + monday.shift(6).display("MMM d"),
                    color = studyOnCover, fontFamily = LongFontFamily, fontSize = 20.sp,
                    lineHeight = 25.sp, textAlign = TextAlign.Center)
                if (week == 0) StudyCaption("This week", studyOnCover)
            }
            IconButton(onClick = { week++ }) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next week", tint = studyOnCover)
            }
        }
        BoxWithConstraints {
            val minimum = if (s.largeTargets) 56.dp else 48.dp
            val width = maxOf(minimum, maxWidth / 7)
            val density = LocalDensity.current
            val strip = rememberScrollState()
            val visibleWidth = with(density) { maxWidth.roundToPx() }
            val stepWidth = with(density) { width.roundToPx() }
            LaunchedEffect(day, visibleWidth, stepWidth, strip.maxValue) {
                if (strip.maxValue != Int.MAX_VALUE) {
                    val left = day * stepWidth
                    if (left < strip.value) strip.scrollTo(left)
                    else if (left + stepWidth > strip.value + visibleWidth) {
                        strip.scrollTo((left + stepWidth - visibleWidth).coerceAtMost(strip.maxValue))
                    }
                }
            }
            Row(Modifier.horizontalScroll(strip).selectableGroup()) {
                studyDays.forEachIndexed { index, name ->
                    val current = monday.shift(index)
                    val selected = index == day
                    val tone = if (selected) studyCover else studyOnCover
                    Column(
                        Modifier.width(width).heightIn(min = minimum).padding(horizontal = 1.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (selected) studyOnCover else Color.Transparent)
                            .selectable(selected, role = Role.RadioButton) { day = index }
                            .semantics {
                                contentDescription = current.display("EEEE, MMM d") +
                                    if (name in days) ", practice day" else ", rest day"
                            }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(name, color = tone, fontSize = 12.sp, lineHeight = 17.sp)
                        Text(current.get(Calendar.DAY_OF_MONTH).toString(), color = tone,
                            fontFamily = LongFontFamily, fontSize = 21.sp, lineHeight = 25.sp)
                    }
                }
            }
        }
        if (!today) TextButton(onClick = { week = 0; day = todayIndex }) {
            Text("Return to today", color = studyOnCover)
        }
    }
    Spacer(Modifier.height(16.dp))
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            SettingsSection(if (today) "Today’s plan" else date.display("EEEE, MMM d"), ink)
            StudyCaption(
                if (scheduled) "${done.size} of ${data.tasks.size} tasks done · $minutes of $target planned minutes"
                else "Rest day",
                green,
            )
            if (scheduled) {
                Meter(minutes.toFloat().div(target).coerceIn(0f, 1f), Modifier.fillMaxWidth())
                data.tasks.forEach { task ->
                    val complete = task.id in done
                    var actions by remember(key, task.id) { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            PreferenceRow(
                                s,
                                if (complete) Icons.Outlined.CheckCircleOutline else Icons.Outlined.PlayCircleOutline,
                                task.title,
                                "${task.minutes} planned min" + if (complete) " · Done" else "",
                                trailing = {},
                            ) { start(task) }
                        }
                        if (key <= data.today) Box {
                            ButtonIcon(Icons.Outlined.MoreVert, "Options for " + task.title) { actions = true }
                            DropdownMenu(actions, { actions = false }, Modifier.background(surface)) {
                                DropdownMenuItem(
                                    text = { Text(if (complete) "Mark incomplete" else "Mark complete", color = ink) },
                                    onClick = {
                                        actions = false
                                        data.complete(key, task.id, !complete)
                                    },
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = line)
                }
            }
            StudyButton(
                when {
                    !scheduled -> "Browse flashcards"
                    next == null -> "View progress"
                    else -> "Start ${next.title.lowercase()}"
                },
            ) {
                when {
                    !scheduled -> openCards()
                    next == null -> studyPage(2)
                    else -> start(next)
                }
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    PreferencePanel(s, "Study goals") {
        PreferenceRow(s, Icons.Outlined.Tune, "Adjust study plan",
            "$target min a day · ${days.size} days a week", click = { panel = "Goals" })
    }
    when (panel) {
        "History" -> StudyHistory(data) { panel = "" }
        "Goals" ->
            Sheet("Adjust study plan", { panel = "" }) {
                var minutesGoal by remember { mutableIntStateOf(target) }
                var selectedDays by remember { mutableStateOf(days) }
                var words by remember { mutableIntStateOf(s.todayGoalWords) }
                fun update() {
                    data.prefs
                        .edit()
                        .putInt("targetMinutes", minutesGoal)
                        .putStringSet("practiceDays", selectedDays)
                        .apply()
                    vm.setDailyStudyGoal(words)
                    panel = if (StudyReminder.reschedule(context)) "" else "Reminder"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Daily target · $minutesGoal min", Modifier.weight(1f))
                    IconButton({ minutesGoal = (minutesGoal - 5).coerceAtLeast(5) }) {
                        Icon(Icons.Outlined.Remove, "Fewer minutes")
                    }
                    IconButton({ minutesGoal = (minutesGoal + 5).coerceAtMost(120) }) {
                        Icon(Icons.Outlined.Add, "More minutes")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$words words daily", Modifier.weight(1f))
                    IconButton({ words = (words - 1).coerceAtLeast(1) }) {
                        Icon(Icons.Outlined.Remove, "Fewer words")
                    }
                    IconButton({ words = (words + 1).coerceAtMost(50) }) {
                        Icon(Icons.Outlined.Add, "More words")
                    }
                }
                Text("Weekly goal · ${selectedDays.size} days")
                Row(Modifier.fillMaxWidth()) {
                    studyDays.forEach { d ->
                        val active = d in selectedDays
                        Box(
                            Modifier.weight(1f)
                                .padding(1.dp)
                                .heightIn(min = 48.dp)
                                .background(
                                    if (active) fill(Color(0xFF687649)) else Color.Transparent,
                                    CircleShape,
                                )
                                .semantics {
                                    contentDescription = d
                                    selected = active
                                }
                                .clickable {
                                    selectedDays =
                                        if (active) selectedDays - d else selectedDays + d
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                d.take(1),
                                color =
                                    if (active) onFill else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Text(
                    "Use a task’s menu to log its planned minutes. Practice days also control study reminders."
                )
                Button(::update, Modifier.fillMaxWidth()) { Text("Save plan") }
                Option("Reminder settings") {
                    panel = ""
                    vm.openSettingsPage(6)
                }
            }
        "Reminder" ->
            Sheet("Plan saved", { panel = "" }) {
                Text("Study reminders could not be rescheduled.")
                Option("Check reminders") {
                    panel = ""
                    vm.openChild(ChildPage(ChildKind.SETTINGS, index = 6))
                }
            }
    }
}
