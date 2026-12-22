package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.unit.*
import com.lexicon.data.*
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.BodyFontFamily
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun Folio.SearchPill(
    hint: String,
    query: String,
    change: (String) -> Unit,
    options: List<Pair<String, () -> Unit>>,
) {
    var show by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .height(u * 73)
            .shadow(u * 7, CircleShape)
            .background(surface, CircleShape)
            .padding(horizontal = u * 21),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol(Icons.Outlined.Search, null, 39)
        BasicTextField(
            query,
            { change(it.take(160)) },
            Modifier.weight(1f).padding(horizontal = u * 19).semantics {
                contentDescription = hint
            },
            singleLine = true,
            textStyle = TextStyle(color = ink, fontFamily = BodyFontFamily, fontSize = size(24)),
            cursorBrush = SolidColor(green),
            decorationBox = { field ->
                Box {
                    if (query.isEmpty()) Line(hint, 24, color = green, serif = false)
                    field()
                }
            },
        )
        if (query.isNotEmpty()) ButtonIcon(Icons.Outlined.Close, "Clear search") { change("") }
        if (options.isNotEmpty())
            Box {
                ButtonIcon(Icons.Outlined.Tune, "Filter options") { show = true }
                FolioMenu(show, { show = false }, options)
            }
    }
}

@Composable
private fun Folio.RecordRow(
    icon: ImageVector,
    title: String,
    sub: String,
    detail: String = "",
    checked: Boolean = false,
    iconAction: (() -> Unit)? = null,
    action: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .height(u * 85)
            .frame(24, Color.Transparent)
            .clickable(onClick = action)
            .padding(end = u * 16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(u * 103)
                .fillMaxHeight()
                .then(
                    if (iconAction != null)
                        Modifier.clickable(onClickLabel = "Toggle bookmark", onClick = iconAction)
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            Symbol(icon, null, 36)
        }
        Rule(true, 55)
        Column(Modifier.weight(1f).padding(horizontal = u * 22)) {
            Line(title, 30)
            Line(sub, 21, color = green, serif = false)
        }
        if (detail.isNotEmpty()) Line(detail, 21, Modifier.padding(end = u * 11), green, false)
        if (checked)
            Symbol(Icons.Outlined.CheckCircle, "Mastered", 39, Modifier.padding(end = u * 16))
        Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, 35)
    }
    Gap(8)
}

@Composable
internal fun Folio.ChooseWord(
    title: String,
    existing: List<String>,
    close: () -> Unit,
    add: (WordEntry) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Sheet(title, close) {
        OutlinedTextField(
            query,
            { query = it.take(120) },
            singleLine = true,
            label = { Text("Find a word") },
        )
        val options =
            remember(query, existing, s.catalogInfo) {
                (if (query.isBlank())
                        (s.savedWordIds + s.favoriteWordIds)
                            .distinct()
                            .take(20)
                            .mapNotNull(vm::resolveWord) + LexiconData.dictionary
                    else vm.searchWords(query, 24))
                    .distinctBy { it.id }
                    .filter { it.id !in existing }
                    .take(18)
            }
        if (options.isEmpty()) Text("No new matches. Try another word.")
        options.forEach { item ->
            Option(item.word + " · " + item.language) {
                add(item)
                close()
            }
        }
    }
}

@Composable
internal fun Folio.CollectionDetail(page: ChildPage) {
    val store = LocalContext.current.getSharedPreferences("personal_shelves", 0)
    var shelves by remember { mutableStateOf(readShelves(store)) }
    val custom = page.index == 3
    val fav = page.key == "Favorites"
    val shelf = shelves.find { it.id == page.key }
    if (custom && shelf == null) {
        Label("This collection is unavailable.", 27, mod = Modifier.padding(u * 36))
        Pill("Back") { vm.navigateBack() }
        return
    }
    val ids = shelf?.words ?: if (fav) s.favoriteWordIds else s.savedWordIds
    val heading = shelf?.title ?: if (fav) "Favourites" else "Bookmarks"
    val label =
        shelf
            ?.language
            ?.takeIf { it.isNotBlank() }
            ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.ENGLISH) }
            .orEmpty()
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("Words") }
    var sort by rememberSaveable { mutableStateOf("Saved order") }
    var limit by rememberSaveable(query, tab) { mutableIntStateOf(5) }
    var add by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val entries by
        produceState<List<WordEntry>?>(null, ids, s.catalogInfo) {
            value = withContext(Dispatchers.IO) { ids.distinct().mapNotNull(vm::resolveWord) }
        }
    val words = entries.orEmpty()
    val phrases = LexiconData.idiomsAndPhrases.filter { it.id in shelf?.phrases.orEmpty() }
    val notes =
        if (custom) s.notes.filter { it.id in shelf!!.notes }
        else s.notes.filter { note -> note.linkedWordIds.any { it in ids } }
    val journal = rememberJournal()
    val count = remember(words) { words.count { (journal.record(it.id)?.interval ?: 0) >= 7 } }
    fun manage() {
        vm.openChild(page.copy(index = if (custom) 5 else -1))
    }
    fun edit() {
        vm.openChild(
            if (custom) page.copy(index = 2) else ChildPage(ChildKind.COLLECTION, index = 1)
        )
    }
    fun change(id: String) {
        if (shelf == null) {
            if (fav) vm.toggleFavorite(id) else vm.toggleSave(id)
            return
        }
        val next =
            shelves.map {
                if (it.id == shelf.id) it.copy(words = if (id in ids) ids - id else ids + id)
                else it
            }
        if (writeShelves(store, next)) shelves = next
        else message = "Couldn’t update the collection."
    }
    fun newNote() {
        vm.openChild(
            ChildPage(ChildKind.NEW_NOTE, NoteCategory.PERSONAL.name, sourceCode = shelf?.id)
        )
    }
    val actions =
        listOf(
            "Personal collections" to { vm.openChild(ChildPage(ChildKind.COLLECTION, index = 1)) },
            "Create study list" to
                {
                    val created = vm.createStudyListFromIds(heading.take(160), words.map { it.id })
                    if (created == null) message = "Add readable words to create a study list."
                    else vm.openChild(ChildPage(ChildKind.STUDY_LIST, created.id))
                },
            "Manage & export" to ::manage,
        )
    PersonalHeader(
        heading,
        "${ids.size} saved words\n" +
            listOf(label, shelf?.category?.plus(" collection") ?: "Personal collection")
                .filter { it.isNotBlank() }
                .joinToString(" · "),
        426,
        true,
        actions,
    )
    val options = listOf("Saved order", "A to Z", "Z to A").map { it to { sort = it } }
    Column(Modifier.padding(horizontal = u * 34)) {
        SearchPill("Search this collection…", query, { query = it }, options)
        Gap(24)
        Row(Modifier.fillMaxWidth(.82f)) {
            Tags(
                if (custom) listOf("All", "Words", "Phrases", "Notes")
                else listOf("All", "Words", "Notes"),
                tab,
            ) {
                tab = it
            }
        }
        Gap(19)
        var menu by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Title(if (tab == "All") "Saved items" else "Saved " + tab.lowercase())
            }
            Box {
                Row(
                    Modifier.clickable { menu = true }.padding(u * 12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Symbol(Icons.Outlined.SwapVert, null, 32)
                    Line(" Sort", 22, color = green, serif = false)
                }
                FolioMenu(menu, { menu = false }, options)
            }
        }
        data class Entry(
            val title: String,
            val detail: String,
            val icon: ImageVector,
            val toggle: (() -> Unit)? = null,
            val open: () -> Unit,
        )
        val results =
            buildList {
                    if (tab == "Words" || tab == "All")
                        words.forEach { w ->
                            add(
                                Entry(
                                    w.word,
                                    w.partOfSpeechLabel +
                                        " · " +
                                        w.definitions.firstOrNull().orEmpty(),
                                    Icons.Filled.Bookmark,
                                    { change(w.id) },
                                ) {
                                    vm.openWord(w)
                                }
                            )
                        }
                    if (tab == "Phrases" || tab == "All")
                        phrases.forEach { p ->
                            add(
                                Entry(p.phrase, p.meaning, Icons.Outlined.ChatBubbleOutline) {
                                    vm.openChild(ChildPage(ChildKind.IDIOM, p.id))
                                }
                            )
                        }
                    if (tab == "Notes" || tab == "All")
                        notes.forEach { n ->
                            add(
                                Entry(n.title, n.body, Icons.Outlined.Edit) {
                                    vm.openChild(ChildPage(ChildKind.NOTE_EDITOR, n.id))
                                }
                            )
                        }
                }
                .filter { it.title.contains(query, true) || it.detail.contains(query, true) }
                .let { rows ->
                    when (sort) {
                        "A to Z" -> rows.sortedBy { it.title.lowercase() }
                        "Z to A" -> rows.sortedByDescending { it.title.lowercase() }
                        else -> rows
                    }
                }
        if (entries == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (results.isEmpty())
            Label(
                if (query.isEmpty()) "Nothing saved here yet." else "No matching entries.",
                25,
                true,
                green,
                Modifier.padding(u * 24),
            )
        results.take(limit).forEach { e ->
            RecordRow(e.icon, e.title, e.detail, iconAction = e.toggle, action = e.open)
        }
        if (results.size > 5)
            Pill(if (limit >= results.size) "Show less" else "View more") {
                limit = if (limit >= results.size) 5 else limit + 25
            }
        if (message.isNotEmpty()) Label(message, 22)
        Gap(16)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (tab == "Notes" && custom) Pill("New note", icon = Icons.Outlined.Add) { newNote() }
            else Pill("Add words", icon = Icons.Outlined.Add) { add = true }
            Pill(if (custom) "Edit collection" else "Collections", icon = Icons.Outlined.Edit) {
                edit()
            }
        }
        Gap(19)
        Title("Practise your words")
        val percent = percentOf(count, words.size)
        Row(
            Modifier.fillMaxWidth()
                .height(u * 107)
                .frame(23, Color.Transparent)
                .clickable { if (words.isEmpty()) add = true else review("shelf:" + page.key) }
                .padding(horizontal = u * 24),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Symbol(Icons.Outlined.TrackChanges, null, 50, Modifier.padding(end = u * 24))
            Rule(true)
            Column(Modifier.weight(1f).padding(horizontal = u * 25)) {
                Line("$count of ${words.size} mastered", 25)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Meter(percent / 100f, Modifier.weight(1f))
                    Line("  $percent%", 21, serif = false)
                }
            }
            Rule(true)
            Line("Start review ", 21, Modifier.padding(start = u * 24), green, false)
            Symbol(Icons.AutoMirrored.Outlined.ArrowForward, null, 30)
        }
        Gap(37)
        Box(
            Modifier.fillMaxWidth().frame().clickable {
                if (custom && notes.isEmpty()) newNote()
                else if (custom) {
                    tab = "Notes"
                    query = ""
                } else vm.navigate(ScreenRoute.MY_NOTES)
            }
        ) {
            if (!night)
                Paint(
                    36,
                    1505,
                    782,
                    142,
                    Modifier.fillMaxWidth().semantics { contentDescription = "Collection notes" },
                )
            else {
                NightInset(Moon.River,Modifier.fillMaxWidth().aspectRatio(2.9f/.54f))
                Column(Modifier.padding(u * 27)) {
                    Line("Collection notes", 31, italic = true)
                    Line("Revisit your thoughts →", 22, color = green)
                }
            }
        }
    }
    if (add) ChooseWord("Add words", ids, { add = false }) { change(it.id) }
}

@Composable
private fun rememberJournal(): RecallJournal {
    val ctx = LocalContext.current
    return remember(ctx) { RecallJournal(ctx) }
}

@Composable
internal fun Folio.ListDetail(id: String) {
    val list = s.studyLists.find { it.id == id }
    if (list == null) {
        Label("This study list is unavailable.", 26, mod = Modifier.padding(u * 32))
        Pill("Back") { vm.navigateBack() }
        return
    }
    val data = studyData()
    val items = remember(list, s.catalogInfo) { list.wordIds.mapNotNull(vm::resolveWord) }
    val mastered = data.mastered
    val count = items.count { it.id in mastered }
    val pct = percentOf(count, items.size)
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("All") }
    var sort by rememberSaveable { mutableStateOf(false) }
    var add by remember { mutableStateOf(false) }
    var limit by rememberSaveable(query, tab) { mutableIntStateOf(12) }
    val actions =
        listOf(
            "Edit study list" to { vm.openChild(ChildPage(ChildKind.EDIT_STUDY_LIST, list.id)) },
            "Learning progress" to { studyPage(2) },
            "Personal study plan" to { studyPage(3) },
            "Learning goals" to { studyPage(1) },
            "Study in order" to { vm.openChild(ChildPage(ChildKind.PRACTICE, id)) },
        )
    PersonalHeader("Study List Detail", list.title, 393, list.title != "Daily Vocabulary", actions)
    Column(Modifier.padding(horizontal = u * 32)) {
        Row(
            Modifier.fillMaxWidth()
                .height(u * 177)
                .shadow(u * 5, RoundedCornerShape(u * 29))
                .frame(29)
                .padding(horizontal = u * 16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if(night) Nocturne(Moon.Lavender,Modifier.width(u*93),.72f) else Paint(48, 412, 111, 156, Modifier.width(u * 93).featherWatercolor(.1f, .1f, .1f, .1f))
            Rule(true, 125)
            Column(Modifier.weight(1f).padding(horizontal = u * 24)) {
                Line(list.title, 33)
                Line(
                    "${items.map{it.language}.distinct().singleOrNull()?:"Vocabulary"} · ${items.size} words",
                    22,
                    serif = false,
                )
                Gap(16)
                Meter(pct / 100f, Modifier.fillMaxWidth())
                Gap(9)
                Row {
                    Line("$count of ${items.size} mastered", 21, Modifier.weight(1f), green, false)
                    Line("$pct%", 21, color = green, serif = false)
                }
            }
            Rule(true, 120)
            Spacer(Modifier.width(u * 17))
            val n = minOf(s.todayGoalWords, items.size)
            Pill(
                if (n == 0) "Add words" else "Review $n " + if (n == 1) "word" else "words",
                true,
            ) {
                if (n == 0) add = true else review(id)
            }
        }
        Gap(23)
        SearchPill(
            "Find a word…",
            query,
            { query = it },
            listOf("List order" to { sort = false }, "A to Z" to { sort = true }),
        )
        Gap(23)
        Row(Modifier.fillMaxWidth(.64f)) {
            Tags(listOf("All", "To review", "Mastered"), tab) { tab = it }
        }
        Gap(18)
        Title("Your words", "+  Add words") { add = true }
        val filtered =
            items
                .filter { w ->
                    (tab == "All" || (w.id in mastered) == (tab == "Mastered")) &&
                        (w.word.contains(query, true) ||
                            w.definitions.any { it.contains(query, true) })
                }
                .let { if (sort) it.sortedBy { w -> w.word.lowercase() } else it }
        if (filtered.isEmpty())
            Label("No words in this view.", 24, true, green, Modifier.padding(u * 20))
        filtered.take(limit).forEach { w ->
            val learned = w.id in mastered
            RecordRow(
                if (w.id in s.savedWordIds) Icons.Filled.Bookmark
                else Icons.Outlined.BookmarkBorder,
                w.word,
                w.partOfSpeechLabel + " · " + if (learned) "Mastered" else "To review",
                checked = learned,
                iconAction = { vm.toggleSave(w.id) },
            ) {
                vm.openWord(w)
            }
        }
        if (filtered.size > limit) Pill("View more") { limit += 12 }
    }
    if (add)
        ChooseWord("Add words", list.wordIds, { add = false }) { vm.addWordToStudyList(id, it.id) }
}

private data class LogEntry(
    val group: String,
    val title: String,
    val sub: String,
    val date: Long,
    val open: () -> Unit,
)

internal fun calendarGroup(date: Long, today: Calendar): String {
    if (date <= 0L) return "Earlier"
    val day = (today.clone() as Calendar).apply { timeInMillis = date }
    return when (day.key()) {
        today.key() -> "Today"
        today.shift(-1).key() -> "Yesterday"
        else -> day.display("MMM d, yyyy")
    }
}

@Composable
internal fun Folio.ActivityLog() {
    val context = LocalContext.current
    val today = remember { Calendar.getInstance() }
    val time = remember { android.text.format.DateFormat.getTimeFormat(context) }
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("All") }
    var range by rememberSaveable { mutableStateOf("Any date") }
    var limit by rememberSaveable(query, tab, range) { mutableIntStateOf(14) }
    val rows =
        remember(s.recentSearchDates, s.recentlyViewedDates, s.notes, s.catalogInfo) {
            buildList {
                    val privacy = ActivityPrivacy(context)
                    val viewed =
                        s.recentlyViewedIds.mapNotNull { id ->
                            vm.resolveWord(id)?.let { w ->
                                LogEntry(
                                    "Dictionary",
                                    w.word,
                                    "Dictionary · " + w.language,
                                    s.recentlyViewedDates[id] ?: 0L,
                                ) {
                                    vm.openWord(w)
                                }
                            }
                        }
                    val searches =
                        s.recentSearches.map { term ->
                            LogEntry(
                                "Dictionary",
                                term,
                                "Dictionary · Search",
                                s.recentSearchDates[term] ?: 0L,
                            ) {
                                vm.lookupCategoryTerm(term)
                            }
                        }
                    addAll(
                        (viewed + searches)
                            .sortedByDescending { it.date }
                            .distinctBy { it.title.lowercase() }
                    )
                    readTranslationHistory(context.getSharedPreferences("translation_history", 0))
                        .filter { privacy.visible(it.date) }
                        .forEach { row ->
                            add(
                                LogEntry("Translation", row.original, row.pair, row.date) {
                                    val entry =
                                        if (row.kind == "Word") vm.resolveWord(row.wordId) else null
                                    if (entry != null)
                                        vm.openChild(
                                            ChildPage(ChildKind.TRANSLATION, row.translationId),
                                            entry,
                                        )
                                    else
                                        vm.openChild(
                                            ChildPage(ChildKind.TRANSLATION_STUDIO, index = 4)
                                        )
                                }
                            )
                        }
                    val reader = context.getSharedPreferences("reader_library", 0)
                    (reader.getStringSet("books", emptySet()).orEmpty() + classics.map { it.id })
                        .forEach { id ->
                            val opened = reader.getLong("$id:opened", 0)
                            val name =
                                classics.find { it.id == id }?.title
                                    ?: reader.getString("$id:title", "Untitled volume").orEmpty()
                            if (opened > 0 && privacy.visible(opened))
                                add(
                                    LogEntry(
                                        "Reading",
                                        name,
                                        "Reading · Chapter " + (reader.getInt("$id:historyPage", reader.getInt("$id:page", 0)) + 1),
                                        opened,
                                    ) {
                                        vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, 3))
                                    }
                                )
                        }
                    WritingDeskStore(context).load().filter { privacy.visible(it.updated) }.forEach { d ->
                        add(
                            LogEntry("Writing", d.title, "Writing · Draft", d.updated) {
                                vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR, d.id, 1))
                            }
                        )
                    }
                    s.notes.forEach { n ->
                        n.updatedAt?.takeIf { privacy.visible(it) }?.let { stamp ->
                            add(
                                LogEntry("Writing", n.title, "Writing · Note", stamp) {
                                    vm.openChild(ChildPage(ChildKind.NOTE_EDITOR, n.id))
                                }
                            )
                        }
                    }
                }
                .sortedByDescending { it.date }
        }
    val visible =
        rows.filter {
            (tab == "All" || tab == it.group) &&
                (it.title.contains(query, true) || it.sub.contains(query, true)) &&
                when (range) {
                    "Today" -> calendarGroup(it.date, today) == "Today"
                    "Last 7 days" ->
                        it.date > 0 &&
                            Calendar.getInstance().apply { timeInMillis = it.date }.key() >=
                                today.shift(-6).key()
                    else -> true
                }
        }
    fun manage() {
        vm.openChild(ChildPage(ChildKind.HISTORY, index = 2))
    }
    PersonalHeader(
        "Activity History",
        "Revisit your words and\ndiscoveries.",
        395,
        actions =
            listOf("Manage history" to ::manage, "Privacy & data" to { vm.openSettingsPage(4) }),
    )
    Column(Modifier.padding(horizontal = u * 32)) {
        SearchPill(
            "Search your history…",
            query,
            { query = it },
            listOf("Any date", "Today", "Last 7 days").map { it to { range = it } },
        )
        Gap(26)
        Tags(listOf("All", "Dictionary", "Translation", "Reading", "Writing"), tab) { tab = it }
        if (range != "Any date") Pill("$range  ×") { range = "Any date" }
        if (visible.isEmpty()) {
            Gap(45)
            Label(
                if (rows.isEmpty())
                    "Words, translations, books and writing will appear here as you explore."
                else "No matching activity.",
                27,
                true,
                green,
            )
        }
        visible
            .take(limit)
            .groupBy { calendarGroup(it.date, today) }
            .forEach { (group, entries) ->
                Gap(24)
                Title(group)
                Gap(3)
                entries.forEach { r ->
                    val icon =
                        when (r.group) {
                            "Reading" -> Icons.AutoMirrored.Outlined.MenuBook
                            "Writing" -> Icons.Outlined.Edit
                            "Translation" -> Icons.Outlined.Translate
                            else -> Icons.Outlined.Book
                        }
                    RecordRow(
                        icon,
                        r.title,
                        r.sub,
                        if (r.date > 0) time.format(Date(r.date)) else "",
                        action = r.open,
                    )
                }
            }
        if (visible.size > limit) Pill("View more") { limit += 14 }
        Gap(27)
        Pill("Manage history", icon = Icons.Outlined.Tune, action = ::manage)
    }
}
