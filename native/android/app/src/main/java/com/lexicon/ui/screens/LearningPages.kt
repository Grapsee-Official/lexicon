package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.lexicon.R
import com.lexicon.StudyReminder
import com.lexicon.data.*
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.LongFontFamily
import java.util.Calendar
import kotlinx.coroutines.*
import org.json.JSONArray

@Composable
private fun Folio.StudyPainting(
    title: String,
    subtitle: String,
    bottom: Int,
    history: () -> Unit,
    bookmark: Boolean? = null,
) {
    val scale = 828f / sheet.width
    val flash = bookmark != null
    val h = u * ((bottom - 60) * scale)
    Box(Modifier.fillMaxWidth().height(h)) {
        if (!night) {
            Paint(
                0,
                60,
                sheet.width,
                bottom - 60,
                Modifier.fillMaxWidth()
                    .semantics { contentDescription = "$title. $subtitle" }
                    .featherWatercolor(0f, .05f),
            )
        } else {
            Moonrise(Modifier.matchParentSize(), wideTitle = true)
            Column(
                Modifier.padding(start = u * 36, top = if (flash) u * 78 else u * 56)
                    .fillMaxWidth(.49f)
            ) {
                Label(title, if (flash) 46 else 39, true, ink)
                Gap(14)
                Label(subtitle, 25, true, italic = flash)
            }
        }
        if (flash)
            Box(
                Modifier.align(Alignment.TopStart)
                    .padding(start = u * 19)
                    .size(u * 70)
                    .semantics { contentDescription = "Back" }
                    .clickable { vm.navigateBack() },
                contentAlignment = Alignment.Center,
            ) {
                if (night) Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, null, 42)
            }
        val y =
            when (bottom) {
                428 -> 114
                335 -> 95
                else -> 100
            }
        Box(
            Modifier.align(Alignment.TopEnd)
                .offset(x = -u * 22, y = u * ((y - 60) * scale - 34))
                .size(u * 68)
                .semantics {
                    contentDescription =
                        if (!flash) "Study history"
                        else if (bookmark == true) "Unpin deck" else "Pin deck"
                }
                .clickable(onClick = history),
            contentAlignment = Alignment.Center,
        ) {
            if (flash && (night || bookmark == true))
                Symbol(
                    if (bookmark == true) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    null,
                    41,
                    Modifier.background(paper, CircleShape),
                )
            else if (night) Symbol(Icons.Outlined.History, null, 40)
        }
    }
}

@Composable
private fun Folio.CalendarMenu(label: String, items: List<String>, select: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = u * 32)) {
        Row(
            Modifier.fillMaxWidth()
                .height(u * 65)
                .shadow(u * 7, CircleShape)
                .background(surface, CircleShape)
                .clickable { show = true }
                .padding(horizontal = u * 28),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Symbol(Icons.Outlined.CalendarToday, null, 33)
            Line(label, 25, Modifier.weight(1f).padding(start = u * 23), green, true)
            Symbol(Icons.Outlined.ExpandMore, null, 37)
        }
        DropdownMenu(show, { show = false }, Modifier.background(surface)) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item, fontFamily = LongFontFamily, color = ink) },
                    onClick = {
                        show = false
                        select(item)
                    },
                )
            }
        }
    }
}

@Composable
private fun Folio.StudyHistory(data: StudyData, dismiss: () -> Unit) {
    Sheet("Study history", dismiss) {
        val active = data.days.filter { it.count > 0 || data.completed(it.day).isNotEmpty() }
        if (active.isEmpty()) Text("Reviews and completed study tasks will appear here.")
        active.asReversed().forEach { day ->
            Text(day.day, fontFamily = LongFontFamily)
            Text(
                "${day.count} reviews · ${day.remembered} remembered · ${data.completed(day.day).size} tasks done"
            )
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
private fun Folio.StudyAction(label: String, click: () -> Unit) {
    Row(
        Modifier.background(fill(Color(0xFF69783C)), CircleShape)
            .clickable(onClick = click)
            .padding(horizontal = u * 38, vertical = u * 11),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Line(label, 25, color = onFill)
        Icon(
            Icons.AutoMirrored.Outlined.ArrowForward,
            null,
            Modifier.padding(start = u * 14).size(u * 28),
            onFill,
        )
    }
}

@Composable
internal fun Folio.Flashcards(tall: Boolean) {
    val data = studyData()
    val deck = data.recent
    var pinned by remember { mutableStateOf(data.prefs.getBoolean("pinned:" + deck.id, false)) }
    var panel by remember { mutableStateOf("") }
    val learned = deck.cards.count { it.id in data.mastered }
    val percent = percentOf(learned, deck.cards.size)
    StudyPainting(
        "Flashcards & Review",
        "Learn, recall and retain words that truly matter.",
        420,
        {
            pinned = !pinned
            data.prefs.edit().putBoolean("pinned:" + deck.id, pinned).apply()
        },
        pinned,
    )
    if (tall) Gap(19)
    Column(Modifier.padding(horizontal = u * 42)) {
        Row(horizontalArrangement = Arrangement.spacedBy(u * 14)) {
            listOf("Flashcards", "Review", "Spaced\nRepetition", "My Decks").forEachIndexed {
                i,
                label ->
                val rect =
                    listOf(
                        intArrayOf(66, 437, 167, 120),
                        intArrayOf(287, 436, 159, 121),
                        intArrayOf(501, 435, 151, 100),
                        intArrayOf(708, 437, 155, 118),
                    )[i]
                Column(
                    Modifier.weight(1f)
                        .height(u * (if (tall) 195 else 174))
                        .shadow(u * 7, RoundedCornerShape(u * 26))
                        .frame(26, if (i == 0) wash else surface)
                        .then(
                            if (i == 0) Modifier.border(u * 2, green, RoundedCornerShape(u * 26))
                            else Modifier
                        )
                        .clickable {
                            when (i) {
                                0 -> review(deck.id)
                                1 -> review("review")
                                2 -> panel = "Spaced repetition"
                                else -> panel = "My decks"
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if(night) Nocturne(listOf(Moon.Cards,Moon.Calendar,Moon.Chart,Moon.Deck)[i],Modifier.width(u*(if(tall)148 else 133)),1.4f) else Paint(
                        rect[0],
                        rect[1],
                        rect[2],
                        rect[3],
                        Modifier.width(u * (if (tall) 148 else 133))
                            .featherWatercolor(.08f, .07f, .09f, .09f),
                    )
                    Text(
                        label,
                        fontSize = size(24),
                        lineHeight = size(25),
                        fontFamily = LongFontFamily,
                        color = ink,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Gap(if (tall) 40 else 26)
        Box(
            Modifier.fillMaxWidth()
                .height(u * (if (tall) 235 else 218))
                .shadow(u * 7, RoundedCornerShape(u * 32))
                .frame(32)
                .clickable { review(deck.id) }
        ) {
            if(night) Nocturne(Moon.Books,Modifier.align(Alignment.CenterStart).width(u*250),1.18f) else Paint(
                50,
                648,
                287,
                237,
                Modifier.align(Alignment.CenterStart)
                    .width(u * (if (tall) 263 else 253))
                    .featherWatercolor(.04f, .06f, .04f, .08f),
            )
            if(night) Nocturne(Moon.Lavender,Modifier.align(Alignment.TopEnd).width(u*132),1.5f) else Paint(
                705,
                647,
                179,
                122,
                Modifier.align(Alignment.TopEnd).width(u * 159).featherWatercolor(.04f, .1f, .06f),
            )
            Column(Modifier.padding(start = u * 265, top = u * 34, end = u * 30)) {
                Text(
                    "CONTINUE REVIEW",
                    color = green,
                    fontFamily = LongFontFamily,
                    fontSize = size(17),
                    letterSpacing = size(3),
                )
                Gap(9)
                Line(deck.title, 34)
                Gap(9)
                Line("${deck.cards.size} cards   ·   $percent% mastered", 22)
                Gap(15)
                Meter(percent / 100f, Modifier.fillMaxWidth(.78f))
            }
            Icon(
                Icons.Filled.PlayArrow,
                "Start review",
                Modifier.align(Alignment.BottomEnd)
                    .padding(end = u * 30, bottom = u * 24)
                    .size(u * 61)
                    .background(fill(Color(0xFF60712C)), CircleShape)
                    .padding(u * 11),
                onFill,
            )
        }
        Gap(if (tall) 36 else 20)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Spacer(
                Modifier.size(u * 108, u * 2)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, green)))
            )
            Line("Your Study Today", 30, Modifier.padding(horizontal = u * 22), green)
            Spacer(
                Modifier.size(u * 108, u * 2)
                    .background(Brush.horizontalGradient(listOf(green, Color.Transparent)))
            )
        }
        Gap(if (tall) 27 else 14)
        val today = data.days.last()
        val metrics =
            listOf(
                data.due.size.toString(),
                if (today.count == 0) "—" else "${percentOf(today.remembered,today.count)}%",
                data.streak.toString(),
            )
        Row(
            Modifier.fillMaxWidth().clickable { studyPage(2) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("Cards to review", "Recall rate", "Day streak").forEachIndexed { i, label ->
                if (i > 0) Spacer(Modifier.size(u * 2, u * 60).background(line))
                Row(
                    Modifier.weight(if (i == 0) 1.25f else 1f),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (night)
                        Symbol(
                            listOf(
                                Icons.Outlined.Style,
                                Icons.Outlined.CheckCircleOutline,
                                Icons.Outlined.LocalFireDepartment,
                            )[i],
                            null,
                            46,
                        )
                    else
                        Paint(
                            listOf(84, 401, 685)[i],
                            969,
                            70,
                            65,
                            Modifier.width(u * 58).featherWatercolor(.08f, .09f, .06f, .08f),
                        )
                    Column(Modifier.padding(start = u * 9)) {
                        Line(metrics[i], 32)
                        Line(label, 19)
                    }
                }
            }
        }
        Gap(if (tall) 49 else 31)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Line("Explore Decks", 33, Modifier.weight(1f))
            Line(
                "See All  →",
                22,
                Modifier.clickable { panel = "Explore decks" }.padding(u * 10),
                green,
                false,
            )
        }
        Gap(if (tall) 19 else 10)
        Row(horizontalArrangement = Arrangement.spacedBy(u * 13)) {
            data.topics.forEachIndexed { i, topic ->
                Column(
                    Modifier.weight(1f)
                        .height(u * (if (tall) 228 else 211))
                        .shadow(u * 7, RoundedCornerShape(u * 26))
                        .frame(26)
                        .clickable { review(topic.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if(night) Nocturne(listOf(Moon.Tea,Moon.Windmill,Moon.Letter,Moon.Nib)[i],Modifier.fillMaxWidth(.96f),1.43f) else Paint(
                        listOf(52, 278, 495, 716)[i],
                        1143,
                        182,
                        127,
                        Modifier.fillMaxWidth(.96f).featherWatercolor(.05f, .06f, .06f, .06f),
                    )
                    Text(
                        listOf(
                            "Everyday\nPhrases",
                            "Travel &\nPlaces",
                            "Expressions\n& Idioms",
                            "Academic\nWords",
                        )[i],
                        fontSize = size(21),
                        lineHeight = size(24),
                        fontFamily = LongFontFamily,
                        color = ink,
                        textAlign = TextAlign.Center,
                    )
                    Gap(6)
                    Line("${topic.cards.size} cards", 18)
                }
            }
        }
    }
    Gap(if (tall) 27 else 14)
    if(night) Nocturne(Moon.Crossing,Modifier.fillMaxWidth().height(u*122)) else Paint(0, 1382, 934, 137, Modifier.fillMaxWidth().featherWatercolor(.09f, .11f))
    if (panel.isNotBlank())
        Sheet(panel, { panel = "" }) {
            if (panel == "Spaced repetition") {
                Text(
                    "${data.due.size} cards are ready. A missed card returns in ten minutes. Hard cards return tomorrow. Remembered cards start at three days and double up to 90 days."
                )
                if (data.due.isNotEmpty())
                    Option("Review due cards") {
                        panel = ""
                        review("due")
                    }
                Option("Learning progress") {
                    panel = ""
                    studyPage(2)
                }
            } else {
                val choices =
                    if (panel == "My decks")
                        data.decks.filter {
                            it in data.lists || data.prefs.getBoolean("pinned:" + it.id, false)
                        }
                    else data.decks
                choices
                    .sortedByDescending { data.prefs.getBoolean("pinned:" + it.id, false) }
                    .forEach { item ->
                        Option(item.title + " · " + item.cards.size + " cards") {
                            panel = ""
                            review(item.id)
                        }
                    }
                Option("Manage study lists") {
                    panel = ""
                    vm.navigate(ScreenRoute.STUDY_LISTS)
                }
                Option("Personal study plan") {
                    panel = ""
                    studyPage(3)
                }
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
    val pending = remember {
        val stored =
            runCatching { JSONArray(prefs.getString(session, "[]")) }.getOrElse { JSONArray() }
        (0 until stored.length()).map { stored.optString(it) }.filter { it in byId }
    }
    val limit = if (page.key == "italian") cards.size else s.todayGoalWords.coerceIn(1, 50)
    var queue by rememberSaveable {
        mutableStateOf(ArrayList(pending.ifEmpty { cards.take(limit).map { it.id } }))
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
        Gap(66)
        if(night) Nocturne(Moon.Church,Modifier.fillMaxWidth(.8f),1.6f) else Paint(
            434,
            109,
            486,
            304,
            Modifier.fillMaxWidth(.8f).featherWatercolor(.21f, .1f, .19f, .08f),
        )
        Gap(24)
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
            StudyAction("Learning progress") { studyPage(2) }
            Gap(25)
            Chip("Back", false) { vm.navigateBack() }
        } else {
            Column(
                Modifier.fillMaxWidth()
                    .frame(38)
                    .clickable { revealed = !revealed }
                    .padding(u * 38),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(u * 20),
            ) {
                Line(card.language, 23, color = green, serif = false)
                Text(
                    card.word,
                    color = ink,
                    fontSize = size(49),
                    fontFamily = LongFontFamily,
                    lineHeight = size(59),
                    textAlign = TextAlign.Center,
                )
                ButtonIcon(Icons.AutoMirrored.Outlined.VolumeUp, "Listen") {
                    vm.pronounce(card.word, card.language)
                }
                Ruler()
                if (revealed) Label(card.definition, 31, true)
                else Line("Tap to reveal", 25, color = green)
            }
            Gap(34)
            if (revealed) {
                Row(horizontalArrangement = Arrangement.spacedBy(u * 14)) {
                    listOf("Again", "Hard", "Remembered").forEachIndexed { rating, label ->
                        Box(
                            Modifier.weight(if (rating == 2) 1.55f else 1f)
                                .height(u * 90)
                                .frame(38, if (rating == 2) fill(Color(0xFF65733F)) else surface)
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
                            Line(label, 24, color = if (rating == 2) onFill else green)
                        }
                    }
                }
                if (failure) Label("Could not save the review. Please try again.", 23, true)
            } else StudyAction("Show answer") { revealed = true }
        }
    }
}

@Composable
private fun Folio.Flag(code: String) {
    if (code == "en" || code == "it")
        Art(
            artSheet(R.drawable.folio_planner),
            63,
            if (code == "en") 728 else 810,
            54,
            54,
            Modifier.size(u * 49).clip(CircleShape),
        )
    else Symbol(Icons.Outlined.Language, null, 47)
}

@Composable
internal fun Folio.LearningProgress() {
    val data = studyData()
    var period by rememberSaveable { mutableStateOf("Week") }
    var history by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    val periods = listOf("Week", "Month", "All time")
    val choices = listOf("This week", "Last 30 days", "All time")
    val start = data.now.monday().key()
    val bars = studyBars(data.days, period, start)
    val since =
        when (period) {
            "Week" -> start
            "Month" -> data.days.first().day
            else -> ""
        }
    val reviewed =
        data.records.values.filterNotNull().count { record ->
            val last = Calendar.getInstance().apply { timeInMillis = record.last }
            last.key() >= since
        }
    val mastered = data.mastered.size
    val total = data.enrolled.size
    val percent = percentOf(mastered, total)
    StudyPainting("Learning Progress", "Every word is a step forward.", 350, { history = true })
    CalendarMenu(choices[periods.indexOf(period)], choices) {
        period = periods[choices.indexOf(it)]
    }
    Column(Modifier.padding(horizontal = u * 33)) {
        Gap(36)
        Row(horizontalArrangement = Arrangement.spacedBy(u * 18)) {
            periods.forEach { p ->
                Box(
                    Modifier.width(u * 147)
                        .height(u * 57)
                        .frame(34, if (period == p) fill(Color(0xFF748048)) else Color.Transparent)
                        .semantics { selected = period == p }
                        .clickable { period = p },
                    contentAlignment = Alignment.Center,
                ) {
                    Line(p, 23, color = if (period == p) onFill else ink, serif = false)
                }
            }
        }
        Gap(36)
        Row(
            Modifier.fillMaxWidth()
                .height(u * 134)
                .frame(23)
                .clickable { info = true }
                .padding(horizontal = u * 24),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Sprig(Modifier.size(u * 50, u * 67), night)
            Column(Modifier.weight(1f).padding(start = u * 15)) {
                Line("Vocabulary mastered", 32)
                Gap(6)
                Line("$mastered of $total words", 23, color = green, serif = false)
            }
            Spacer(Modifier.size(u * 2, u * 90).background(line))
            Box(Modifier.width(u * 198), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.size(u * 105),
                    strokeWidth = u * 12,
                    trackColor = line,
                    color = if (night) green else Color(0xFF75863B),
                    strokeCap = StrokeCap.Round,
                )
                Line("$percent%", 27, color = green)
            }
        }
        Gap(31)
        Title("Your activity")
        Row(horizontalArrangement = Arrangement.spacedBy(u * 13)) {
            listOf("Words reviewed", "Current streak").forEachIndexed { i, label ->
                Row(
                    Modifier.weight(1f)
                        .height(u * 97)
                        .frame(21)
                        .clickable { history = true }
                        .padding(horizontal = u * 25),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!night)
                        Paint(
                            if (i == 0) 60 else 459,
                            852,
                            67,
                            65,
                            Modifier.width(u * 59).featherWatercolor(.08f, .08f, .09f, .09f),
                        )
                    else
                        Symbol(
                            if (i == 0) Icons.AutoMirrored.Outlined.MenuBook
                            else Icons.Outlined.LocalFireDepartment,
                            null,
                            48,
                        )
                    Spacer(
                        Modifier.padding(horizontal = u * 21).size(u * 2, u * 60).background(line)
                    )
                    Column {
                        Line(
                            if (i == 0) "$reviewed"
                            else if (data.streak == 1) "1 day" else "${data.streak} days",
                            32,
                            color = green,
                        )
                        Line(label, 20, color = green, serif = false)
                    }
                }
            }
        }
        Gap(31)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Title(if (period == "Week") "Weekly activity" else "Last 30 days")
            }
            val n = bars.sumOf { it.count }
            Line(if (n == 1) "1 review" else "$n reviews", 21, color = green, serif = false)
        }
        val high = bars.maxOf { it.count }.coerceAtLeast(1)
        Row(
            Modifier.fillMaxWidth()
                .frame(25)
                .clickable { history = true }
                .padding(horizontal = u * 34, vertical = u * 10),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEach { bar ->
                Column(
                    Modifier.weight(1f).height(u * 154),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Line(bar.count.toString(), 21, color = green, serif = false)
                    Box(
                        Modifier.fillMaxWidth(.69f)
                            .height(u * (bar.count.toFloat() / high * 93 + 3))
                            .background(
                                Brush.verticalGradient(
                                    if (night) listOf(green, Color(0xFFA67F51))
                                    else listOf(Color(0xFF9AA35D), Color(0xFFB6B274))
                                ),
                                RoundedCornerShape(topStart = u * 10, topEnd = u * 10),
                            )
                    )
                    HorizontalDivider(color = green.copy(alpha = .48f), thickness = u)
                    Gap(4)
                    Line(bar.label, 20, color = green, serif = false)
                }
            }
        }
        Gap(25)
        val languages =
            data.enrolled.groupBy { it.language }.entries.sortedByDescending { it.value.size }
        var showAll by rememberSaveable { mutableStateOf(false) }
        Title(
            "By language",
            if (languages.size <= 2) "" else if (showAll) "Show less" else "View all",
        ) {
            showAll = !showAll
        }
        languages.take(if (showAll) languages.size else 2).forEach { (name, words) ->
            val count = words.count { it.id in data.mastered }
            val p = percentOf(count, words.size)
            val code =
                learningLanguageCode(
                    name,
                    s.catalogInfo?.languages.orEmpty().map { it.code to it.name },
                )
            Row(
                Modifier.fillMaxWidth()
                    .frame(20)
                    .clickable {
                        if (code != null) vm.openChild(ChildPage(ChildKind.LANGUAGE, code))
                        else openCards()
                    }
                    .padding(horizontal = u * 26, vertical = u * 9),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Flag(code.orEmpty())
                Spacer(Modifier.padding(horizontal = u * 22).size(u * 2, u * 48).background(line))
                Column(Modifier.width(u * 212)) {
                    Line(name, 26)
                    Line(
                        "$count / ${words.size} " + if (words.size == 1) "word" else "words",
                        19,
                        color = green,
                        serif = false,
                    )
                }
                Meter(p / 100f, Modifier.weight(1f))
                Line("$p%", 22, Modifier.width(u * 85), green, false, center = true)
            }
            Gap(7)
        }
        Gap(28)
        Banner(33, 1527, 785, 122, "Review your words · Continue practising") { openCards() }
    }
    if (history) StudyHistory(data) { history = false }
    if (info)
        Sheet("Vocabulary mastered", { info = false }) {
            Text(
                "A card counts as mastered once its review interval reaches a week. Mastery and streak show your current standing. The date filter changes the review totals."
            )
            Text(
                "Words reviewed counts distinct cards in the selected period. The chart includes repeats. Monthly and all-time views show the last 30 days in five-day groups, labelled by their start date."
            )
            Option("Review due cards") {
                info = false
                review("due")
            }
        }
}

@Composable
internal fun Folio.PersonalPlan(tall: Boolean) {
    val data = studyData()
    val context = LocalContext.current
    @Composable
    fun planTitle(text: String, link: String = "", action: () -> Unit = {}) {
        Row(
            Modifier.height(u * (if (tall) 68 else 56)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Sprig(Modifier.size(u * 41, u * 49), night)
            Line(text, if (tall) 32 else 30, Modifier.padding(start = u * 14).weight(1f))
            if (link.isNotEmpty())
                Line(
                    link + "  →",
                    22,
                    Modifier.clickable(onClick = action).padding(vertical = u * 10),
                    green,
                    false,
                )
        }
    }
    var week by rememberSaveable { mutableIntStateOf(0) }
    val monday = data.now.monday().shift(week * 7)
    var day by rememberSaveable { mutableIntStateOf((data.now.get(Calendar.DAY_OF_WEEK) + 5) % 7) }
    val date = monday.shift(day)
    val key = date.key()
    val today = key == data.today
    var panel by remember { mutableStateOf("") }
    var done by remember(key) { mutableStateOf(data.completed(key)) }
    var days by remember { mutableStateOf(data.practiceDays) }
    var target by remember { mutableIntStateOf(data.target) }
    val minutes = data.tasks.filter { it.id in done }.sumOf { it.minutes }
    val percent = percentOf(minutes, target)
    val upcoming = (1..14).map { date.shift(it) }.filter { it.display("EEE") in days }
    fun select(d: Calendar) {
        val offset =
            (0..7).firstOrNull {
                data.now.monday().shift((week + it) * 7).key() == d.monday().key()
            } ?: 0
        week += offset
        day = (d.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }
    fun taskName(task: PracticeTask) =
        when (task.id) {
            "review" -> "Italian · ${data.italian.cards.size} cards · ${task.minutes} min"
            "vocabulary" ->
                "English · ${minOf(s.todayGoalWords,data.all.cards.size)} words · ${task.minutes} min"
            else -> "English · ${task.minutes} min"
        }
    fun start(task: PracticeTask) {
        if (task.id == "reading") {
            val store = context.getSharedPreferences("reader_library", 0)
            val recent = classics.maxBy { store.getLong(it.id + ":opened", 0) }
            vm.openChild(ChildPage(ChildKind.READING_LIBRARY, recent.id, 3))
        } else review(task.deck)
    }
    fun mark(task: PracticeTask) {
        data.complete(key, task.id, task.id !in done)
        done = data.completed(key)
    }
    StudyPainting(
        "Personal Study Plan",
        "A little learning every day.",
        if (tall) 428 else 335,
        { panel = "History" },
    )
    val caption =
        when (week) {
            0 -> "This week"
            1 -> "Next week"
            -1 -> "Last week"
            else -> monday.display("MMM d") + " – " + monday.shift(6).display("MMM d")
        }
    CalendarMenu(caption, listOf("Previous week", "This week", "Next week")) { label ->
        week =
            when (label) {
                "Previous week" -> week - 1
                "This week" -> 0
                else -> week + 1
            }
        day = if (week == 0) (data.now.get(Calendar.DAY_OF_WEEK) + 5) % 7 else 0
    }
    Column(Modifier.padding(horizontal = u * 34)) {
        Gap(if (tall) 13 else 8)
        Row(horizontalArrangement = Arrangement.spacedBy(u * 9)) {
            studyDays.forEachIndexed { i, name ->
                val active = i == day
                val d = monday.shift(i)
                Column(
                    Modifier.weight(1f)
                        .height(u * (if (tall) 80 else 62))
                        .frame(24, if (active) fill(Color(0xFF737F42)) else surface)
                        .semantics {
                            contentDescription = d.display("EEEE, MMM d")
                            selected = active
                        }
                        .clickable { day = i },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Line(name.take(1), 22, color = if (active) onFill else green)
                    Line(
                        d.get(Calendar.DAY_OF_MONTH).toString(),
                        25,
                        color = if (active) onFill else ink,
                    )
                }
            }
        }
        Gap(if (tall) 7 else 3)
        val scheduled = studyDays[day] in days || done.isNotEmpty()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                planTitle(if (today) "Today’s plan" else date.display("EEEE, MMM d"))
            }
            Line(
                if (scheduled) "${done.size} of ${data.tasks.size} done" else "Rest day",
                21,
                color = green,
                serif = false,
            )
        }
        Column(if (tall) Modifier else Modifier.frame(27).padding(horizontal = u * 12)) {
            if (scheduled)
                data.tasks.forEachIndexed { i, task ->
                    val complete = task.id in done
                    Row(
                        Modifier.fillMaxWidth()
                            .height(u * (if (tall) 74 else 63))
                            .then(if (tall) Modifier.frame(21) else Modifier)
                            .clickable { start(task) }
                            .padding(horizontal = u * 22),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (tall) Flag(task.code)
                        else
                            Symbol(
                                if (i == 1) Icons.Outlined.Style
                                else Icons.AutoMirrored.Outlined.MenuBook,
                                null,
                                45,
                            )
                        Spacer(
                            Modifier.padding(horizontal = u * 24)
                                .size(u * 2, u * 47)
                                .background(line)
                        )
                        Column(Modifier.weight(1f)) {
                            Line(task.title, 26)
                            Line(taskName(task), 19, color = green, serif = false)
                        }
                        Box(
                            Modifier.size(u * 62).clickable {
                                if (complete) mark(task) else start(task)
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Symbol(
                                if (complete) Icons.Filled.CheckCircle
                                else Icons.Outlined.PlayCircleOutline,
                                if (complete) "Undo " + task.title else "Start " + task.title,
                                43,
                            )
                        }
                        Box {
                            var show by remember(key) { mutableStateOf(false) }
                            ButtonIcon(Icons.Outlined.MoreHoriz, "Options for " + task.title) {
                                show = true
                            }
                            DropdownMenu(show, { show = false }, Modifier.background(surface)) {
                                DropdownMenuItem(
                                    text = { Text("Start practice", color = ink) },
                                    onClick = {
                                        show = false
                                        start(task)
                                    },
                                )
                                if (key <= data.today)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (complete) "Mark incomplete"
                                                else "Mark complete · ${task.minutes} min",
                                                color = ink,
                                            )
                                        },
                                        onClick = {
                                            show = false
                                            mark(task)
                                        },
                                    )
                                DropdownMenuItem(
                                    text = { Text("Adjust study plan", color = ink) },
                                    onClick = {
                                        show = false
                                        panel = "Goals"
                                    },
                                )
                            }
                        }
                    }
                    if (tall) Gap(7) else HorizontalDivider(color = line)
                }
            else
                Label(
                    "Enjoy a quiet day, or practise whenever you like.",
                    24,
                    true,
                    mod = Modifier.padding(u * 18),
                )
            Gap(if (tall) 6 else 3)
            Box(Modifier.align(Alignment.CenterHorizontally)) {
                val next = data.tasks.firstOrNull { it.id !in done }
                StudyAction(
                    if (next == null) "View progress"
                    else if (!scheduled) "Practise now" else "Continue studying"
                ) {
                    if (!scheduled) openCards() else if (next == null) studyPage(2) else start(next)
                }
            }
            if (!tall) Gap(4)
        }
        Gap(if (tall) 7 else 1)
        planTitle("Your study goals")
        Column(
            Modifier.fillMaxWidth()
                .frame(23)
                .clickable { panel = "Goals" }
                .padding(horizontal = u * 24, vertical = u * 6)
        ) {
            val goals =
                listOf("Daily target" to "$target min", "Weekly goal" to "${days.size} days")
            if (tall)
                Row(
                    Modifier.fillMaxWidth().height(u * 72),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    goals.forEachIndexed { i, (label, value) ->
                        if (i == 1) Spacer(Modifier.size(u * 2, u * 66).background(line))
                        Row(
                            Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Symbol(
                                if (i == 0) Icons.Outlined.Timer else Icons.Outlined.DateRange,
                                null,
                                48,
                            )
                            Column(Modifier.padding(start = u * 22)) {
                                Line(label, 24)
                                Line(value, 32, color = green)
                            }
                        }
                    }
                }
            else
                goals.forEachIndexed { i, (label, value) ->
                    if (i == 1) HorizontalDivider(color = line)
                    Row(
                        Modifier.fillMaxWidth().height(u * 38),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Symbol(
                            if (i == 0) Icons.Outlined.CalendarToday else Icons.Outlined.Schedule,
                            null,
                            31,
                        )
                        Line(label, 24, Modifier.weight(1f).padding(start = u * 22))
                        Line(value, 23, color = green)
                    }
                }
            Gap(7)
            HorizontalDivider(color = line)
            val stamp = "$minutes / $target min" + if (today) " today" else ""
            Row(
                Modifier.fillMaxWidth().height(u * 42),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Line(if (tall) "$percent%" else stamp, 21, color = green)
                Meter(percent / 100f, Modifier.weight(1f).padding(horizontal = u * 20))
                Line(if (tall) stamp else "$percent%", 21, color = green)
            }
        }
        Gap(if (tall) 6 else 1)
        planTitle("Coming up", "View week") { panel = "Week" }
        Column(if (tall) Modifier else Modifier.frame().padding(horizontal = u * 15)) {
            if (upcoming.isEmpty())
                Label("Choose practice days to plan your next session.", 22, true)
            upcoming.take(2).forEachIndexed { i, d ->
                val title =
                    if (d.key() == data.now.shift(1).key()) "Tomorrow" else d.display("EEEE")
                if (i == 1 && !tall) HorizontalDivider(color = line)
                Row(
                    Modifier.fillMaxWidth()
                        .height(u * (if (tall) 68 else 58))
                        .then(if (tall) Modifier.frame(20) else Modifier)
                        .clickable { select(d) }
                        .padding(horizontal = u * 24),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (tall) {
                        Symbol(Icons.Outlined.CalendarToday, null, 33)
                        Spacer(
                            Modifier.padding(horizontal = u * 26)
                                .size(u * 2, u * 40)
                                .background(line)
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Line(title, 24)
                        Line(
                            if (d.get(Calendar.DAY_OF_WEEK) % 2 == 1) "Italian vocabulary"
                            else "Reading practice",
                            19,
                            color = green,
                            serif = false,
                        )
                    }
                    Symbol(
                        if (tall) Icons.Outlined.MoreHoriz
                        else Icons.AutoMirrored.Outlined.ArrowForward,
                        null,
                        31,
                    )
                }
                if (tall) Gap(7)
            }
        }
        Gap(if (tall) 10 else 6)
        if (tall)
            Banner(35, 1540, 783, 141, "Adjust study plan · Make it your own") { panel = "Goals" }
        else Banner(36, 1366, 862, 145, "Adjust study plan · Make it your own") { panel = "Goals" }
    }
    when (panel) {
        "History" -> StudyHistory(data) { panel = "" }
        "Week" ->
            Sheet(caption, { panel = "" }) {
                studyDays.forEachIndexed { i, name ->
                    val d = monday.shift(i)
                    val status =
                        if (name in days) "${data.completed(d.key()).size} of 3 done"
                        else "Rest day"
                    Option(d.display("EEE, MMM d") + "   ·   " + status) {
                        day = i
                        panel = ""
                    }
                }
            }
        "Goals" ->
            Sheet("Adjust study plan", { panel = "" }) {
                var minutesGoal by remember { mutableIntStateOf(target) }
                var selectedDays by remember { mutableStateOf(days) }
                var words by remember { mutableIntStateOf(s.todayGoalWords) }
                fun update() {
                    target = minutesGoal
                    days = selectedDays
                    data.prefs
                        .edit()
                        .putInt("targetMinutes", target)
                        .putStringSet("practiceDays", days)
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
                                .height(39.dp)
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
                    "Completed tasks count their planned minutes. Use the task menu to log reading. Practice days also control existing study reminders."
                )
                Button(::update, Modifier.fillMaxWidth()) { Text("Save plan") }
                Option("Language and reminder settings") {
                    panel = ""
                    studyPage(1)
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
