package com.lexicon.ui.screens

import android.content.SharedPreferences
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.*
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.LongFontFamily
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first

internal data class Classic(
    val id: String,
    val title: String,
    val author: String,
    val synopsis: String,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

internal val classics =
    listOf(
        Classic(
            "113",
            "The Secret Garden",
            "Frances Hodgson Burnett",
            "At a lonely Yorkshire manor, Mary Lennox finds a hidden garden and begins to bring it back to life.",
            59,
            702,
            210,
            226,
        ),
        Classic(
            "1342",
            "Pride and Prejudice",
            "Jane Austen",
            "Elizabeth Bennet meets Mr Darcy and begins to question her first impressions of him and of herself.",
            49,
            1144,
            235,
            270,
        ),
        Classic(
            "45",
            "Anne of Green Gables",
            "L. M. Montgomery",
            "An imaginative orphan arrives at Green Gables and transforms life for the two siblings who take her in.",
            300,
            1144,
            230,
            270,
        ),
        Classic(
            "289",
            "The Wind in the Willows",
            "Kenneth Grahame",
            "Mole discovers a life of friendship and adventure with Rat, Badger and the irrepressible Mr Toad.",
            546,
            1144,
            235,
            270,
        ),
    )

@Composable
private fun readingStore() = LocalContext.current.getSharedPreferences("reader_library", 0)

@Composable
private fun Classic.chapters(): List<String> {
    val assets = LocalContext.current.assets
    return remember(id) { assets.open("reading/$id.txt").bufferedReader().use { it.readLines() } }
}

private fun chapterLabel(index: Int, titles: List<String>): String {
    val number = "Chapter " + (index + 1)
    return if (titles[index] == number) number else number + " · " + titles[index]
}

private fun Classic.position(store: SharedPreferences) =
    store.getInt("$id:page", if (id == "113") 9 else 0)

private fun Classic.progress(store: SharedPreferences, index: Int, count: Int) =
    (index + store.getFloat("$id:fraction", 0f)) / count

private fun Folio.book(id: String = "", index: Int = 2) =
    vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, index))

@Composable
private fun Folio.Cover(b: Classic, mod: Modifier) {
    if(night) {
        val picture=when(b.id){"113"->Moon.Secret;"1342"->Moon.Pride;"45"->Moon.Anne;else->Moon.Willows}
        Nocturne(picture,mod.semantics{contentDescription=b.title},b.width.toFloat()/b.height)
        return
    }
    Paint(
        b.x,
        b.y,
        b.width,
        b.height,
        mod.featherWatercolor(.025f, .035f, .03f, .025f).semantics { contentDescription = b.title },
        artSheet(R.drawable.folio_shelf),
    )
}

@Composable
internal fun Folio.Bookshelf() {
    val store = readingStore()
    val assets = LocalContext.current.assets
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("All") }
    var panel by remember { mutableStateOf("") }
    var sorted by rememberSaveable { mutableStateOf(false) }
    val documents = store.getStringSet("books", emptySet()).orEmpty()
    val recent = classics.maxBy { store.getLong(it.id + ":opened", 0L) }
    val chapters = recent.chapters()
    val index = recent.position(store)
    val progress = recent.progress(store, index, chapters.size)
    val showRecent = query.isBlank() && tab == "All"
    Front(
        "Reading Library",
        "Return to the stories you love.",
        455,
        "Search your library…",
        query,
        { query = it },
        { panel = "Library options" },
        { panel = "Reading history" },
    )
    Column(Modifier.padding(horizontal = u * 34)) {
        if (showRecent) {
            Gap(8)
            Line("Continue reading", 43, Modifier.padding(start = u * 16))
            Ruler()
            Box(Modifier.fillMaxWidth().frame(38).clickable { book(recent.id) }) {
                if (night) Nocturne(
                    Moon.Garden,
                    Modifier.align(Alignment.CenterEnd).width(u * 235),
                    235f / 256f,
                    left = .64f,
                ) else Paint(
                    601,
                    679,
                    191,
                    264,
                    Modifier.align(Alignment.CenterEnd)
                        .width(u * 190)
                        .featherWatercolor(.05f, .05f, .24f),
                )
                Row(
                    Modifier.fillMaxWidth().padding(start = u * 21, top = u * 12, bottom = u * 12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(recent, Modifier.width(u * 207))
                    Column(Modifier.padding(start = u * 16).width(u * 344)) {
                        Line(recent.title, 28)
                        Line(recent.author, 21)
                        Gap(5)
                        Line(chapterLabel(index, chapters), 20)
                        Row(
                            Modifier.padding(vertical = u * 10),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Meter(progress, Modifier.weight(1f))
                            Line(
                                " " + (progress * 100).toInt() + "%",
                                22,
                                Modifier.padding(start = u * 12),
                            )
                        }
                        Line(
                            "Resume reading  ›",
                            22,
                            Modifier.background(fill(Color(0xFF687546)), CircleShape)
                                .clickable { book(recent.id, 3) }
                                .padding(horizontal = u * 21, vertical = u * 7),
                            onFill,
                        )
                    }
                }
            }
            Gap(12)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = u * 16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Line("My bookshelf", 42, Modifier.weight(1f))
            ButtonIcon(Icons.AutoMirrored.Outlined.Sort, "Sort bookshelf") { sorted = !sorted }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = u * 6)) {
            listOf("All", "Books", "Documents", "Saved").forEach { t ->
                Column(
                    Modifier.weight(if (t == "Documents") 1.4f else 1f).clickable { tab = t },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Line(t, 25, color = if (t == tab) green else ink)
                    Gap(11)
                    Spacer(
                        Modifier.fillMaxWidth(.78f)
                            .height(u * 5)
                            .background(if (t == tab) green else line, CircleShape)
                    )
                }
            }
        }
        Gap(4)
        val results =
            classics
                .filter { b ->
                    (!showRecent || b != recent) &&
                        tab != "Documents" &&
                        (tab != "Saved" || store.getBoolean(b.id + ":saved", false)) &&
                        (b.title + " " + b.author).contains(query.trim(), true)
                }
                .let { if (sorted) it.sortedBy { b -> b.title } else it }
        results.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(u * 14)) {
                row.forEach { b ->
                    Column(
                        Modifier.weight(1f).clickable { book(b.id) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (night) {
                            Box(Modifier.fillMaxWidth(.95f).aspectRatio(b.width.toFloat() / b.height)) {
                                Cover(b, Modifier.fillMaxSize().padding(bottom = u * 24))
                                Line(b.title, 19, Modifier.align(Alignment.BottomCenter), green)
                            }
                        } else Cover(b, Modifier.fillMaxWidth(.95f))
                        Line(b.author, 21)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
            Gap(7)
        }
        val docs =
            documents.filter { store.getString("$it:title", "").orEmpty().contains(query, true) }
        if (tab == "All" || tab == "Documents") {
            docs.forEach { id ->
                Label(
                    store.getString("$id:title", "Document").orEmpty(),
                    25,
                    true,
                    mod = Modifier.fillMaxWidth().frame().clickable { book(id) }.padding(u * 22),
                )
                Gap(10)
            }
            if (tab == "Documents")
                Chip("Import book or document", icon = Icons.Outlined.Add) { book(index = 1) }
        } else if (results.isEmpty())
            Label(
                if (tab == "Saved") "Bookmark a book to keep it here." else "No matching books.",
                23,
                true,
            )
        Gap(5)
        Banner(30, 1490, 768, 230, "Highlights & notes") { panel = "Highlights & notes" }
    }
    if (panel == "Highlights & notes") ReadingNotes(null) { panel = "" }
    else if (panel.isNotEmpty())
        Sheet(panel, { panel = "" }) {
            if (panel == "Reading history") {
                val opened =
                    (classics.map { it.id } + documents)
                        .filter { store.contains("$it:opened") }
                        .sortedByDescending { store.getLong("$it:opened", 0) }
                if (opened.isEmpty()) Text("Open a chapter to start your history.")
                opened.forEach { id ->
                    Option(
                        classics.find { it.id == id }?.title
                            ?: store.getString("$id:title", "Document").orEmpty()
                    ) {
                        panel = ""
                        book(id, 3)
                    }
                }
            } else if (panel == "Book credits") {
                Text(
                    remember {
                        assets.open("reading/sources.txt").bufferedReader().use { it.readText() }
                    }
                )
            } else {
                Option("Import book or document") {
                    panel = ""
                    book(index = 1)
                }
                Option("Parallel reading") {
                    panel = ""
                    book(index = 5)
                }
                Option("Reading preferences") {
                    panel = ""
                    book(index = 7)
                }
                Option("Sort by title") {
                    sorted = true
                    panel = ""
                }
                Option("Book credits") { panel = "Book credits" }
            }
        }
}

@Composable
internal fun Folio.BookDetail(id: String) {
    val b = classics.first { it.id == id }
    val store = readingStore()
    val titles = b.chapters()
    val index = b.position(store)
    val progress = b.progress(store, index, titles.size)
    var saved by remember { mutableStateOf(store.getBoolean("$id:saved", false)) }
    var notes by remember { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(false) }
    fun open(i: Int) {
        if (index != i) store.edit().putInt("$id:page", i).putFloat("$id:fraction", 0f).apply()
        book(id, 3)
    }
    Front(
        b.title,
        b.author,
        435,
        if (progress > 0) "Continue reading" else "Start reading",
        "",
        {},
        { open(index) },
        {
            saved = !saved
            store.edit().putBoolean("$id:saved", saved).apply()
        },
        saved,
        id != "113",
        reading = true,
    )
    Column(Modifier.padding(horizontal = u * 36)) {
        Gap(26)
        Row(
            Modifier.fillMaxWidth()
                .frame(35)
                .clickable { open(index) }
                .padding(horizontal = u * 26, vertical = u * 23),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(b, Modifier.width(u * 210))
            Column(Modifier.padding(start = u * 26)) {
                Line("Your reading progress", 31)
                Gap(7)
                Label(chapterLabel(index, titles), 26, true)
                Gap(17)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Meter(progress, Modifier.weight(1f))
                    Line("  " + (progress * 100).toInt() + "%", 26)
                }
            }
        }
        Column(Modifier.padding(horizontal = u * 18)) {
            Gap(32)
            Line("About the book", 39)
            Gap(6)
            Label(b.synopsis, 27, true)
            Gap(34)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Line("Chapters", 39, Modifier.weight(1f))
                Line(
                    if (all) "Show less" else "All " + titles.size,
                    20,
                    Modifier.clickable { all = !all }.padding(u * 12),
                    green,
                    false,
                )
            }
            val start = (index - 1).coerceIn(0, titles.size - 3)
            (if (all) titles.indices else start..start + 2).forEach { i ->
                HorizontalDivider(color = line)
                Row(
                    Modifier.fillMaxWidth()
                        .background(
                            if (index == i) wash else Color.Transparent,
                            RoundedCornerShape(u * 10),
                        )
                        .clickable { open(i) }
                        .padding(horizontal = u * 18, vertical = u * 19),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Line((i + 1).toString(), 26, Modifier.width(u * 72), green)
                    Label(titles[i], 25, true)
                }
            }
            HorizontalDivider(color = line)
        }
        Gap(30)
        Banner(39, 1280, 861, 236, "Highlights & notes") { notes = true }
    }
    if (notes) ReadingNotes(id) { notes = false }
}

@Composable
private fun Folio.ReadingNotes(id: String?, close: () -> Unit) {
    val store = readingStore()
    Sheet("Highlights & notes", close) {
        var empty = true
        classics
            .filter { id == null || it.id == id }
            .forEach { b ->
                val titles = b.chapters()
                titles.forEachIndexed { i, t ->
                    val note = store.getString(b.id + ":note:" + i, "").orEmpty()
                    val highlights =
                        store.getStringSet(b.id + ":highlights:" + i, emptySet()).orEmpty()
                    if (highlights.isNotEmpty()) {
                        empty = false
                        val assets = LocalContext.current.assets
                        val passages =
                            remember(b.id, i) {
                                assets
                                    .open("reading/" + b.id + "-" + i + ".txt")
                                    .bufferedReader()
                                    .use { it.readText() }
                                    .split("\n\n")
                            }
                        highlights
                            .mapNotNull { it.toIntOrNull() }
                            .sorted()
                            .forEach { paragraph ->
                                val passage = passages.getOrNull(paragraph).orEmpty()
                                Option(
                                    b.title +
                                        " · " +
                                        t +
                                        "\n“" +
                                        passage.take(115) +
                                        (if (passage.length > 115) "…" else "") +
                                        "”"
                                ) {
                                    store
                                        .edit()
                                        .putInt(b.id + ":page", i)
                                        .putInt(b.id + ":jump", paragraph)
                                        .apply()
                                    close()
                                    book(b.id, 3)
                                }
                            }
                    }
                    if (note.isNotBlank() || store.getBoolean(b.id + ":mark:" + i, false)) {
                        empty = false
                        Option(b.title + " · " + t + if (note.isEmpty()) "" else "\n" + note) {
                            if (b.position(store) != i)
                                store
                                    .edit()
                                    .putInt(b.id + ":page", i)
                                    .putFloat(b.id + ":fraction", 0f)
                                    .apply()
                            close()
                            book(b.id, 3)
                        }
                    }
                }
            }
        if (id == null)
            store.getStringSet("books", emptySet()).orEmpty().forEach { doc ->
                empty = false
                Option(store.getString("$doc:title", "Document").orEmpty()) {
                    close()
                    book(doc, 6)
                }
            }
        if (empty)
            Text("Tap a paragraph to highlight it, or choose Aa → Chapter note while reading.")
    }
}

@Composable
internal fun Folio.Reader(id: String) {
    val store = readingStore()
    val b = classics.first { it.id == id }
    val titles = b.chapters()
    var index by rememberSaveable { mutableIntStateOf(b.position(store)) }
    var panel by remember { mutableStateOf("") }
    var font by remember {
        mutableIntStateOf(
            store.getInt("classicSize", if (store.getBoolean("largeType", false)) 40 else 35)
        )
    }
    val assets = LocalContext.current.assets
    val density = LocalDensity.current
    key(index) {
        val paragraphs =
            remember(index) {
                assets
                    .open("reading/$id-$index.txt")
                    .bufferedReader()
                    .use { it.readText() }
                    .split("\n\n")
            }
        var mark by remember { mutableStateOf(store.getBoolean("$id:mark:$index", false)) }
        var note by remember { mutableStateOf(store.getString("$id:note:$index", "").orEmpty()) }
        val highlightKey = "$id:highlights:$index"
        var highlights by remember {
            mutableStateOf(store.getStringSet(highlightKey, emptySet()).orEmpty().toSet())
        }
        val jump = remember { store.getInt("$id:jump", -1) }
        val scroll = rememberScrollState()
        val positions = remember { mutableStateMapOf<Int, Int>() }
        fun passage(n: Int): Modifier {
            val key = n.toString()
            val marked = key in highlights
            return Modifier.fillMaxWidth()
                .then(
                    if (jump == n)
                        Modifier.onPlaced { positions[n] = it.positionInParent().y.toInt() }
                    else Modifier
                )
                .background(if (marked) green.copy(alpha = .18f) else Color.Transparent)
                .clickable(
                    onClickLabel = if (marked) "Remove highlight" else "Highlight paragraph"
                ) {
                    highlights = if (marked) highlights - key else highlights + key
                    store.edit().putStringSet(highlightKey, highlights).apply()
                }
        }
        val restored = remember {
            if (index == b.position(store)) store.getFloat("$id:fraction", 0f) else 0f
        }
        val fraction by remember {
            derivedStateOf {
                if (scroll.maxValue in 1 until Int.MAX_VALUE)
                    scroll.value.toFloat() / scroll.maxValue
                else restored
            }
        }
        LaunchedEffect(Unit) {
            store
                .edit()
                .apply {
                    if (s.activityEnabled && !s.privateFocus) {
                        putLong("$id:opened", System.currentTimeMillis())
                        putInt("$id:historyPage", index)
                    } else if (!store.contains("$id:historyPage") && store.contains("$id:opened")) {
                        putInt("$id:historyPage", store.getInt("$id:page", 0))
                    }
                }
                .putInt("$id:page", index)
                .putFloat("$id:fraction", restored)
                .apply()
            if (jump in paragraphs.indices) {
                val y = snapshotFlow { positions[jump] }.first { it != null } ?: 0
                scroll.scrollTo(y)
                store.edit().remove("$id:jump").apply()
            } else if (restored > 0f) {
                snapshotFlow { scroll.maxValue }.first { it < Int.MAX_VALUE }
                scroll.scrollTo((restored * scroll.maxValue).toInt())
            }
            snapshotFlow { scroll.isScrollInProgress }
                .collect { moving ->
                    if (!moving) store.edit().putFloat("$id:fraction", fraction).apply()
                }
        }
        val progress = (index + fraction) / titles.size
        Column(
            Modifier.fillMaxSize()
                .background(Brush.horizontalGradient(listOf(paper, surface, paper)))
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = u * 26),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ButtonIcon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Back", vm::navigateBack)
                Spacer(Modifier.width(u * 54))
                Text(
                    b.title.uppercase(Locale.ENGLISH),
                    Modifier.weight(1f).clickable { panel = "Chapters" },
                    fontSize = size(19),
                    letterSpacing = size(3),
                    fontFamily = LongFontFamily,
                    color = green,
                    textAlign = TextAlign.Center,
                )
                Line(
                    "Aa",
                    36,
                    Modifier.clickable { panel = "Reading options" }.padding(u * 12),
                    green,
                )
                Saved(mark) {
                    mark = !mark
                    store.edit().putBoolean("$id:mark:$index", mark).apply()
                }
            }
            Column(
                Modifier.weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = u * 74),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth(.6f)) { Ruler() }
                if (titles[index] != "Chapter " + (index + 1))
                    Line("Chapter " + (index + 1), 31, color = green, italic = true)
                Text(
                    titles[index],
                    color = ink,
                    fontFamily = LongFontFamily,
                    fontSize = size(if (titles[index].length < 14) 65 else 42),
                    textAlign = TextAlign.Center,
                    lineHeight = size(if (titles[index].length < 14) 76 else 52),
                )
                Box(Modifier.fillMaxWidth(.6f)) { Ruler() }
                Gap(19)
                val style =
                    TextStyle(
                        color = if (night) ink else Color(0xFF211F18),
                        fontFamily = if (store.getString("readerFont","Literary serif")=="System serif") androidx.compose.ui.text.font.FontFamily.Serif else LongFontFamily,
                        fontSize = size(font),
                        lineHeight = size(if(store.getBoolean("openLineSpacing",false)) font*17/10 else font*7/5),
                    )
                SelectionContainer {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(u * 21),
                    ) {
                        val first = paragraphs.first()
                        val measurer = rememberTextMeasurer()
                        val rest = first.drop(1)
                        val split =
                            remember(font, rest, u) {
                                val layout =
                                    measurer.measure(
                                        AnnotatedString(rest),
                                        style,
                                        maxLines = 3,
                                        constraints =
                                            Constraints(
                                                maxWidth =
                                                    with(density) {
                                                        (u * (680 - font * 3)).roundToPx()
                                                    }
                                            ),
                                    )
                                layout.getLineEnd(layout.lineCount - 1)
                            }
                        Column(passage(0)) {
                            Row {
                                Text(
                                    first.take(1),
                                    Modifier.width(u * (font * 3)),
                                    fontFamily = LongFontFamily,
                                    color = green,
                                    fontSize = size(font * 7 / 2),
                                    lineHeight = size(font * 7 / 2),
                                    textAlign = TextAlign.Center,
                                )
                                Text(rest.take(split).trimEnd(), style = style)
                            }
                            if (split < rest.length)
                                Text(rest.drop(split).trimStart(), style = style)
                        }
                        paragraphs.drop(1).forEachIndexed { n, text ->
                            Text(
                                text,
                                passage(n + 1),
                                style = style.copy(textIndent = TextIndent(firstLine = size(font))),
                            )
                        }
                    }
                }
                Gap(32)
                if (index < titles.lastIndex) Chip("Next chapter", true) { index++ }
                else Chip("Return to library") { book(index = 0) }
                Gap(30)
            }
            Row(
                Modifier.fillMaxWidth()
                    .clickable { panel = "Chapters" }
                    .padding(horizontal = u * 44, vertical = u * 9),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (index > 0)
                    ButtonIcon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous chapter") {
                        index--
                    }
                Line((progress * 100).toInt().toString() + "%", 22)
                Meter(progress, Modifier.weight(1f).padding(horizontal = u * 28))
                Line("Chapter " + (index + 1) + " of " + titles.size, 22)
                if (index < titles.lastIndex)
                    ButtonIcon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next chapter") {
                        index++
                    }
            }
        }
        if (panel.isNotEmpty())
            Sheet(panel, { panel = "" }) {
                when (panel) {
                    "Chapters" ->
                        titles.forEachIndexed { i, t ->
                            Option("${i+1}  $t") {
                                panel = ""
                                index = i
                            }
                        }
                    "Chapter note" -> {
                        OutlinedTextField(
                            note,
                            { note = it },
                            label = { Text("Note or favourite passage") },
                        )
                        Option("Save") {
                            store.edit().putString("$id:note:$index", note.trim()).apply()
                            panel = ""
                        }
                    }
                    else -> {
                        listOf(29 to "Small", 35 to "Standard", 40 to "Large", 47 to "Extra large")
                            .forEach { (n, t) ->
                                Option(t + if (font == n) "   ✓" else "") {
                                    font = n
                                    store.edit().putInt("classicSize", font).apply()
                                    panel = ""
                                }
                            }
                        Text("Tap any paragraph to add or remove a highlight.")
                        Option("Chapter note") { panel = "Chapter note" }
                        Option("Chapters") { panel = "Chapters" }
                    }
                }
            }
    }
}
