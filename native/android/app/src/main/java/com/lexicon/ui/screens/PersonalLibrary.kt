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
import com.lexicon.R
import com.lexicon.ui.theme.LongFontFamily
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
            .heightIn(min=48.dp)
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
    iconLabel: String,
    iconAction: (() -> Unit)? = null,
    action: () -> Unit,
) {
    HorizontalDivider(color = s.libraryLine)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = if (s.largeTargets) 65.dp else 54.dp)
                .clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = action)
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconAction == null) Icon(icon, null, Modifier.padding(end = 12.dp), tint = s.libraryAccent)
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, color = s.libraryInk, fontFamily = LongFontFamily, fontSize = 21.sp, lineHeight = 26.sp)
                if (sub.isNotBlank()) Text(sub, color = s.libraryAccent, fontSize = 14.sp, lineHeight = 20.sp,
                    maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(17.dp), tint = s.libraryAccent)
        }
        if (iconAction != null) ButtonIcon(icon, iconLabel, iconAction)
    }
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

private data class CollectionRow(
    val title: String,
    val detail: String,
    val icon: ImageVector,
    val toggle: (() -> Unit)? = null,
    val open: () -> Unit,
)

private fun collectionRows(
    words: List<WordEntry>,
    phrases: List<IdiomPhrase>,
    notes: List<NoteItem>,
    tab: String,
    query: String,
    sort: String,
    vm: LexiconViewModel,
    change: (String) -> Unit,
): List<CollectionRow> {
    val rows = mutableListOf<CollectionRow>()
    if (tab == "Words" || tab == "All") for (word in words) {
        rows += CollectionRow(
            word.word,
            listOf(word.partOfSpeechLabel, word.definitions.firstOrNull().orEmpty())
                .filter(String::isNotBlank).joinToString(" · "),
            Icons.Filled.Bookmark,
            { change(word.id) },
        ) { vm.openWord(word) }
    }
    if (tab == "Phrases" || tab == "All") for (phrase in phrases) {
        rows += CollectionRow(phrase.phrase, phrase.meaning, Icons.Outlined.ChatBubbleOutline) {
            vm.openChild(ChildPage(ChildKind.IDIOM, phrase.id))
        }
    }
    if (tab == "Notes" || tab == "All") for (note in notes) {
        rows += CollectionRow(note.title, notebookReadingText(note.body).text, Icons.Outlined.Edit) {
            vm.openChild(ChildPage(ChildKind.NOTE_EDITOR, note.id))
        }
    }
    val filtered = rows.filter { it.title.contains(query, true) || it.detail.contains(query, true) }
    return when (sort) {
        "A to Z" -> filtered.sortedBy { it.title.lowercase() }
        "Z to A" -> filtered.sortedByDescending { it.title.lowercase() }
        else -> filtered
    }
}

@Composable
internal fun Folio.CollectionDetail(page: ChildPage) {
    val store = LocalContext.current.getSharedPreferences("personal_shelves", 0)
    val shelves = rememberPersonalShelves(store)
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
    val words = key(ids, s.catalogInfo) {
        produceState<List<WordEntry>?>(null) {
            value = withContext(Dispatchers.IO) { ids.distinct().mapNotNull(vm::resolveWord) }
        }.value
    }
    if (words == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    val phrases = LexiconData.idiomsAndPhrases.filter { it.id in shelf?.phrases.orEmpty() }
    val notes =
        if (custom) s.notes.filter { it.id in shelf!!.notes }
        else s.notes.filter { note -> note.linkedWordIds.any { it in ids } }
    val context = LocalContext.current
    val journal = remember(context) { RecallJournal(context) }
    val count = words.count { (journal.record(it.id)?.interval ?: 0) >= 7 }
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
        if (!writeShelves(store, next)) message = "Couldn’t update the collection."
    }
    fun newNote() {
        vm.openChild(
            ChildPage(ChildKind.NEW_NOTE, NoteCategory.PERSONAL.name, sourceCode = shelf?.id)
        )
    }
    val actions = buildList {
        if (custom) add("Edit collection" to ::edit)
        addAll(listOf(
            "Personal collections" to { vm.openChild(ChildPage(ChildKind.COLLECTION, index = 1)) },
            "Create study list" to
                {
                    val created = vm.createStudyListFromIds(heading.take(160), words.map { it.id })
                    if (created == null) message = "Add readable words to create a study list."
                    else vm.openChild(ChildPage(ChildKind.STUDY_LIST, created.id))
                },
            "Manage & export" to ::manage,
        ))
    }
    val stats = listOf(
        settingsCount(R.plurals.library_words, words.size),
        settingsCount(R.plurals.library_notes, notes.size),
    ).joinToString(" · ")
    PersonalHeader(heading, listOf(label, shelf?.category.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
        actions)
    Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        shelf?.description?.takeIf { it.isNotBlank() }?.let {
            Text(it, color = s.libraryInk, fontFamily = LongFontFamily, fontSize = 18.sp, lineHeight = 25.sp)
        }
        Text(stats, color = s.libraryAccent, fontSize = 14.sp)
        PreferenceSearch("Search this collection…", query) { query = it }
        LibraryFilters(s, if (custom) listOf("All", "Words", "Phrases", "Notes") else listOf("All", "Words", "Notes"),
            tab) { tab = it }
        val results = collectionRows(words, phrases, notes, tab, query.trim(), sort, vm, ::change)
        var menu by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                SettingsSection(if (tab == "All") "Saved items" else "Saved " + tab.lowercase(), s.libraryInk)
            }
            if (results.size > 1) Box {
                TextButton(onClick = { menu = true }) {
                    Text(sort, color = s.libraryAccent)
                    Icon(Icons.Outlined.ExpandMore, "Sort entries", Modifier.size(18.dp), tint = s.libraryAccent)
                }
                FolioMenu(menu, { menu = false }, listOf("Saved order", "A to Z", "Z to A").map { it to { sort = it } })
            }
        }
        Column(Modifier.fillMaxWidth()) {
            if (results.isEmpty()) Text(
                if (query.isBlank()) "Nothing saved here yet." else "No matching entries.",
                color = s.libraryInk, fontSize = 16.sp, lineHeight = 23.sp,
            )
            results.take(limit).forEach { entry ->
                RecordRow(entry.icon, entry.title, entry.detail, "Remove ${entry.title} from collection", entry.toggle, entry.open)
            }
            if (results.size > limit) TextButton(onClick = { limit += 25 }) { Text("Show more items") }
        }
        if (message.isNotEmpty()) Text(message, color = s.libraryInk)
        if (tab == "Notes") {
            LibraryButton(s, "New note", ::newNote)
        } else {
            if (tab != "Phrases") LibraryButton(s, "Add words") { add = true }
            if (tab != "Phrases" && words.isNotEmpty()) {
                LibrarySummary("Review this collection", "$count of ${words.size} words mastered",
                    count.toFloat() / words.size, "Start review") { review("shelf:" + page.key) }
            }
        }
    }
    if (add) ChooseWord("Add words", ids, { add = false }) { change(it.id) }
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
    PersonalHeader(list.title, "", actions)
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        val available = items.filter { it.id !in mastered }
        val cards = data.lists.find { it.id == id }?.cards.orEmpty()
        val pending = pendingReview(LocalContext.current.getSharedPreferences("learning_recall", 0),
            id, cards.map { it.id }.toSet())
        val n = pending.size.takeIf { it > 0 } ?: minOf(s.todayGoalWords, cards.size)
        if (cards.isEmpty()) {
            LibrarySummary("Start a vocabulary list", "Add dictionary words to practise them together.",
                action = "Add words") { add = true }
        } else {
            LibrarySummary(
                "$count of ${items.size} mastered",
                settingsCount(R.plurals.library_words, available.size) + " still to learn",
                pct / 100f, (if (pending.isEmpty()) "Review " else "Resume ") + settingsCount(R.plurals.library_words, n),
            ) { review(id) }
        }
        PreferenceSearch("Find a word…", query) { query = it }
        LibraryFilters(s, listOf("All", "To learn", "Mastered"), tab) { tab = it }
        val filtered = items.filter { word ->
            (tab == "All" || (word.id in mastered) == (tab == "Mastered")) &&
                (word.word.contains(query.trim(), true) || word.definitions.any { it.contains(query.trim(), true) })
        }.let { if (sort) it.sortedBy { word -> word.word.lowercase() } else it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SettingsSection("Your words", s.libraryInk) }
            if (filtered.size > 1) TextButton(onClick = { sort = !sort }) {
                Text(if (sort) "A to Z" else "List order", color = s.libraryAccent)
                Icon(Icons.Outlined.SwapVert, "Change sort order", Modifier.size(18.dp), tint = s.libraryAccent)
            }
        }
        Column {
            if (filtered.isEmpty()) Text("No words in this view.", color = s.libraryAccent, fontSize = 16.sp)
            filtered.take(limit).forEach { word ->
                val kept = word.id in s.savedWordIds
                RecordRow(
                    if (kept) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    word.word,
                    listOf(word.partOfSpeechLabel, if (word.id in mastered) "Mastered" else "To learn")
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    if (kept) "Remove bookmark ${word.word}" else "Bookmark ${word.word}",
                    iconAction = { vm.toggleSave(word.id) },
                ) { vm.openWord(word) }
            }
            if (filtered.size > limit) TextButton(onClick = { limit += 12 }) { Text("Show more words") }
        }
        if (items.isNotEmpty()) LibraryButton(s, "Add words") { add = true }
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
internal fun Folio.ActivityLog(searchOnly: Boolean) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var translation by remember { mutableStateOf<TranslationHistoryItem?>(null) }
    val today = remember { Calendar.getInstance() }
    val time = remember { android.text.format.DateFormat.getTimeFormat(context) }
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("All") }
    var range by rememberSaveable { mutableStateOf("Any date") }
    var limit by rememberSaveable(query, tab, range) { mutableIntStateOf(14) }
    val rows =
        remember(searchOnly, s.recentSearches, s.recentSearchDates, s.recentlyViewedIds, s.recentlyViewedDates,
            s.notes, s.catalogInfo, s.activityEnabled, s.privateFocus) {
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
                    if (searchOnly) {
                        addAll(searches)
                        return@buildList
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
                                    translation = row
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
                (it.title.contains(query.trim(), true) || it.sub.contains(query.trim(), true)) &&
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
    PageHeading(if (searchOnly) "Search history" else "Activity History", "") {
        ButtonIcon(Icons.Outlined.Tune, "Manage history", ::manage)
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!s.activityEnabled || s.privateFocus) {
            PreferenceRow(s, Icons.Outlined.VisibilityOff, "Activity recording is paused",
                "Review privacy settings") { vm.openSettingsPage(4) }
        }
        PreferenceSearch("Search your history…", query) { query = it }
        if (searchOnly) {
            PreferenceRow(s, Icons.Outlined.History, "Activity History", "View all activity") {
                vm.openChild(ChildPage(ChildKind.HISTORY, index = 1))
            }
        } else {
            Tags(listOf("All", "Dictionary", "Translation", "Reading", "Writing"), tab) { tab = it }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (visible.size == 1) "1 record" else "${visible.size} records",
                color = green, modifier = Modifier.weight(1f), fontSize = 14.sp,
            )
            Box {
                var chooseDate by remember { mutableStateOf(false) }
                TextButton(onClick = { chooseDate = true }) {
                    Text(range, color = green)
                    Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp), tint = green)
                }
                DropdownMenu(chooseDate, { chooseDate = false }, Modifier.background(surface)) {
                    listOf("Any date", "Today", "Last 7 days").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option, color = ink) },
                            onClick = {
                                chooseDate = false
                                range = option
                            },
                        )
                    }
                }
            }
        }
        if (visible.isEmpty()) {
            HorizontalDivider(color = line)
            Text(
                if (searchOnly && rows.isEmpty()) "No dictionary searches recorded."
                else if (rows.isEmpty()) "Your recent activity will appear here."
                else "No activity matches these filters.",
                color = ink, fontFamily = BodyFontFamily, fontSize = 16.sp, lineHeight = 23.sp,
            )
            if (searchOnly && rows.isEmpty()) {
                TextButton(onClick = { vm.openSearch() }) { Text("Search the dictionary", color = green) }
            }
            if (query.isNotBlank() || tab != "All" || range != "Any date") {
                TextButton(onClick = { query = ""; tab = "All"; range = "Any date" }) {
                    Text("Clear filters", color = green)
                }
            }
        }
        visible.take(limit).groupBy { calendarGroup(it.date, today) }.forEach { (group, entries) ->
            Column {
                SettingsSection(group, ink, Modifier.padding(bottom = 6.dp))
                entries.forEach { record ->
                    val icon = when (record.group) {
                        "Reading" -> Icons.AutoMirrored.Outlined.MenuBook
                        "Writing" -> Icons.Outlined.Edit
                        "Translation" -> Icons.Outlined.Translate
                        else -> Icons.Outlined.Book
                    }
                    val details = if (record.date > 0) record.sub + " · " + time.format(Date(record.date))
                        else record.sub
                    HorizontalDivider(color = line.copy(alpha = .55f))
                    PreferenceRow(s, icon, record.title, details, click = record.open)
                }
            }
        }
        if (visible.size > limit) TextButton(onClick = { limit += 14 }) { Text("Show older activity", color = green) }
    }
    translation?.let { entry ->
        Sheet("Translation record", { translation = null }) {
            Text(entry.pair, color = green, fontSize = 14.sp)
            androidx.compose.foundation.text.selection.SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(entry.original, color = ink, fontFamily = com.lexicon.ui.theme.LongFontFamily, fontSize = 25.sp)
                    if (entry.translated.isNotBlank()) Text(entry.translated, color = ink, fontSize = 17.sp)
                }
            }
            val word = if (entry.kind == "Word") vm.resolveWord(entry.wordId) else null
            if (word != null && vm.translationsFor(word).any { it.identity == entry.translationId }) {
                Option("Open dictionary record") {
                    translation = null
                    vm.openChild(ChildPage(ChildKind.TRANSLATION, entry.translationId), word)
                }
            } else if (entry.kind != "Word" && s.notes.any { it.id == entry.wordId }) {
                Option("Open linked note") {
                    translation = null
                    vm.openChild(ChildPage(ChildKind.NOTE, entry.wordId))
                }
            }
            Option("Copy record") {
                clipboard.setText(AnnotatedString(listOf(entry.original, entry.pair, entry.translated)
                    .filter { it.isNotBlank() }.joinToString("\n")))
            }
        }
    }
}
