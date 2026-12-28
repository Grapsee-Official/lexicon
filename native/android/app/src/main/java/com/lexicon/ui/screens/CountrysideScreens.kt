package com.lexicon.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.theme.*

internal fun countrysideAdaptiveColumns(
    screenWidthDp: Int,
    fontScale: Float,
    maxColumns: Int = 4,
    accessibleMinCardWidthDp: Int = 260,
): Int {
    val minimum = if (fontScale >= 1.3f) accessibleMinCardWidthDp else 165
    return ((screenWidthDp - 32).coerceAtLeast(0) + 8).div(minimum + 8).coerceIn(1, maxColumns)
}

internal val LexiconUiState.libraryInk get() = when {
    highContrast -> if (isDark) Color.White else Color.Black
    isDark -> DarkForeground
    else -> Color(0xFF18362F)
}
internal val LexiconUiState.libraryAccent get() = if (isDark) DarkHighlight else Color(0xFF305245)
internal val LexiconUiState.libraryLine get() = (if (isDark) nightPaper.detail else libraryAccent).copy(alpha = if (highContrast) .60f else .21f)
internal val LexiconUiState.libraryBinding get() = if (isDark) DarkSelected else Color(0xFF244537)
internal val libraryIvory @Composable get() = if (MaterialTheme.colorScheme.background == DarkBackground) DarkForeground else Color(0xFFFFF2D9)

@Composable
internal fun LibraryButton(state: LexiconUiState, label: String, action: () -> Unit) {
    Button(
        action,
        Modifier.heightIn(min = if (state.largeTargets) 56.dp else 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = state.libraryBinding, contentColor = libraryIvory),
    ) {
        Text(label, Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp))
    }
}

@Composable
private fun LibraryIndex(
    vm: LexiconViewModel,
    state: LexiconUiState,
    title: String,
    actionLabel: String,
    action: () -> Unit,
    rows: LazyListScope.(Folio) -> Unit,
) {
    val folio = Folio(vm, state, 1.dp, PageArt.More)
    LazyColumn(
        Modifier.fillMaxSize().folioPaper(state.isDark, state.highContrast).statusBarsPadding().imePadding(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item("title") {
            IndexBar(
                title, "", state.libraryAccent, state.libraryInk,
                leading = if (state.routeHistory.isNotEmpty()) {
                    { folio.ButtonIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", vm::navigateBack) }
                } else null,
            ) {
                folio.ButtonIcon(Icons.Outlined.History, "History") { vm.openChild(ChildPage(ChildKind.HISTORY)) }
                folio.ButtonIcon(Icons.Outlined.Add, actionLabel, action)
            }
        }
        rows(folio)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryFilters(state: LexiconUiState, filters: List<String>, active: String, select: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        filters.forEach { option ->
            val selected = option == active
            val shape = RoundedCornerShape(11.dp)
            Box(
                Modifier.widthIn(min = 48.dp).heightIn(min = if (state.largeTargets) 56.dp else 48.dp)
                    .then(if (state.isDark) Modifier.indexTerm(selected, state.highContrast)
                        else Modifier.clip(shape).background(if (selected) state.libraryBinding else Color.Transparent)
                            .border(1.dp, if (selected) Color.Transparent else state.libraryLine, shape))
                    .selectable(selected, role = Role.RadioButton) { select(option) }
                    .padding(horizontal = if (state.isDark) 7.dp else 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(option, fontFamily = if (state.isDark) LongFontFamily else BodyFontFamily,
                    fontSize = if (state.isDark) 15.sp else 14.sp, lineHeight = 20.sp,
                    color = if (selected && state.isDark) DarkHighlight else if (selected) libraryIvory else state.libraryInk)
            }
        }
    }
}

@Composable
internal fun rememberPersonalShelves(store: SharedPreferences): List<PersonalShelf> {
    var shelves by remember(store) { mutableStateOf(readShelves(store)) }
    DisposableEffect(store) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "shelves") shelves = readShelves(store)
        }
        store.registerOnSharedPreferenceChangeListener(listener)
        onDispose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return shelves
}

@Composable
private fun LibraryRow(
    state: LexiconUiState,
    icon: ImageVector,
    title: String,
    detail: String,
    accent: Color = state.libraryAccent,
    trailing: (@Composable () -> Unit)? = null,
    open: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 18.dp)) {
        HorizontalDivider(color = state.libraryLine)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = if (state.largeTargets) 68.dp else 60.dp)
                    .clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = open)
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, Modifier.size(23.dp), tint = accent)
                Column(Modifier.weight(1f).padding(start = 13.dp, end = 10.dp)) {
                    Text(title, fontFamily = LongFontFamily, fontSize = 20.sp, lineHeight = 25.sp, color = state.libraryInk)
                    if (detail.isNotBlank()) Text(detail, fontSize = 14.sp, lineHeight = 20.sp,
                        color = if (state.isDark) state.nightPaper.detail else state.libraryAccent, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (trailing == null) Icon(Icons.AutoMirrored.Outlined.ArrowForward, null,
                    Modifier.size(18.dp), tint = state.libraryAccent)
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun LibraryEmpty(
    state: LexiconUiState,
    title: String,
    hint: String,
    actionLabel: String,
    action: () -> Unit,
) {
    Column(
        Modifier.padding(horizontal = 18.dp).fillMaxWidth().padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Text(title, fontFamily = LongFontFamily, fontSize = 25.sp, lineHeight = 32.sp, color = state.libraryInk)
        Text(hint, fontSize = 15.sp, lineHeight = 22.sp, color = state.libraryAccent)
        LibraryButton(state, actionLabel, action)
    }
}

@Composable
private fun LibraryCategory(
    state: LexiconUiState,
    choices: List<String>,
    active: String,
    select: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { menu = true }, Modifier.heightIn(min = 48.dp)) {
            Text(active, color = state.libraryAccent, modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Outlined.ExpandMore, "Choose category", Modifier.size(18.dp), tint = state.libraryAccent)
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice) },
                    trailingIcon = if (active == choice) ({ Icon(Icons.Outlined.Check, "Selected") }) else null,
                    onClick = {
                        menu = false
                        select(choice)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyNotesScreen(viewModel: LexiconViewModel) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val query = s.browse.notesQuery.trim()
    val category = s.browse.notesCategory
    val categories = listOf("All", "Personal", "Word Notes", "Study", "Ideas")
    var bookmarkedOnly by rememberSaveable { mutableStateOf(false) }
    var noteTypes by rememberSaveable { mutableStateOf(false) }
    val notes = s.notes.filter { note ->
        (category == "All" || when (note.category) {
            NoteCategory.WORD_NOTE -> "Word Notes"
            NoteCategory.PERSONAL -> "Personal"
            NoteCategory.STUDY -> "Study"
            NoteCategory.IDEA -> "Ideas"
        } == category) && (!bookmarkedOnly || note.bookmarked) &&
            (note.title.contains(query, true) || note.body.contains(query, true))
    }.sortedByDescending { it.updatedAt ?: 0 }
    fun write() {
        val type = when (category) {
            "Word Notes" -> NoteCategory.WORD_NOTE
            "Study" -> NoteCategory.STUDY
            "Ideas" -> NoteCategory.IDEA
            else -> NoteCategory.PERSONAL
        }
        viewModel.openChild(ChildPage(ChildKind.NEW_NOTE, type.name))
    }
    fun templates() = viewModel.navigate(ScreenRoute.QUICK_TEMPLATES)
    LibraryIndex(viewModel, s, "Notes", "New note", ::write) { folio ->
        item("search") {
            Column(Modifier.padding(horizontal = 18.dp)) {
                folio.PreferenceSearch("Search your notes...", s.browse.notesQuery) { value ->
                    viewModel.updateBrowse { it.copy(notesQuery = value) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibraryCategory(s, listOf("All categories") + categories.drop(1), if (category == "All") "All categories" else category) { option ->
                        viewModel.updateBrowse { it.copy(notesCategory = if (option == "All categories") "All" else option) }
                    }
                    FilterChip(
                        selected = bookmarkedOnly, onClick = { bookmarkedOnly = !bookmarkedOnly },
                        label = { Text("Bookmarked") }, modifier = Modifier.heightIn(min = 48.dp),
                        leadingIcon = { Icon(if (bookmarkedOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            null, Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(labelColor = s.libraryInk,
                            selectedContainerColor = s.libraryBinding, selectedLabelColor = libraryIvory,
                            selectedLeadingIconColor = libraryIvory),
                    )
                }
            }
        }
        if (notes.isEmpty()) item("empty") {
            if (s.notes.isEmpty()) {
                LibraryEmpty(s, "Start your notebook", "Write a note or begin with a template.", "New note", ::write)
            } else {
                LibraryEmpty(s, "No matching notes", "Try another word or change the filters.", "Clear filters") {
                    bookmarkedOnly = false
                    viewModel.updateBrowse { it.copy(notesQuery = "", notesCategory = "All") }
                }
            }
        } else {
            item("count") {
                SettingsSection(settingsCount(R.plurals.library_notes, notes.size), s.libraryInk,
                    Modifier.padding(start = 18.dp, top = 12.dp, bottom = 6.dp))
            }
            items(notes, key = { it.id }) { note ->
                val date = remember(note.updatedAt, note.dateLabel) {
                    note.updatedAt?.let {
                        java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(it))
                    } ?: note.dateLabel
                }
                Column(Modifier.padding(horizontal = 18.dp)) {
                    HorizontalDivider(color = s.libraryLine)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) {
                                    viewModel.openChild(ChildPage(ChildKind.NOTE, note.id))
                                }.padding(vertical = 14.dp, horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(listOf(note.category.label, date).filter { it.isNotBlank() }.joinToString(" · "),
                                fontSize = 13.sp, lineHeight = 18.sp, color = s.libraryAccent)
                            Text(note.title, fontFamily = LongFontFamily, fontSize = 24.sp,
                                lineHeight = 29.sp, color = s.libraryInk)
                            if (note.body.isNotBlank()) Text(androidx.compose.runtime.remember(note.body) { notebookReadingText(note.body) }, fontFamily = LongFontFamily,
                                fontSize = 17.sp, lineHeight = 23.sp, color = s.libraryInk,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Column {
                            IconButton(onClick = { viewModel.toggleNoteBookmark(note.id) }) {
                                Icon(if (note.bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    if (note.bookmarked) "Remove note bookmark" else "Bookmark note", tint = s.libraryAccent)
                            }
                            var menu by remember(note.id) { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { menu = true }) {
                                    Icon(Icons.Outlined.MoreVert, "Note options", tint = s.libraryAccent)
                                }
                                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("Edit note") }, onClick = {
                                        menu = false
                                        viewModel.openChild(ChildPage(ChildKind.NOTE_EDITOR, note.id))
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
        item("templates") {
            Spacer(Modifier.height(16.dp))
            LibraryRow(s, Icons.Outlined.Description, "Quick Templates", "Start with a reusable layout", open = ::templates)
            LibraryRow(s, Icons.Outlined.EditNote, "Choose a note type", "") { noteTypes = true }
        }
    }
    if (noteTypes) Sheet("New note", { noteTypes = false }) {
        NoteCategory.entries.forEach { type ->
            Option(if (type == NoteCategory.WORD_NOTE) type.label else "${type.label} note") {
                noteTypes = false
                viewModel.openChild(ChildPage(ChildKind.NEW_NOTE, type.name))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickTemplatesScreen(viewModel: LexiconViewModel) {
    val s by viewModel.uiState.collectAsStateWithLifecycle()
    val query = s.browse.templateQuery.trim()
    val filter = s.browse.templateFilter
    var starredOnly by rememberSaveable { mutableStateOf(false) }
    val templates = s.templates.filter { template ->
        (filter == "All" || template.category.label == filter) &&
            (!starredOnly || template.starred) &&
            (template.title.contains(query, true) || template.subtitle.contains(query, true) || template.sampleWords.any { it.contains(query, true) })
    }
    fun create() = viewModel.openChild(ChildPage(ChildKind.NEW_TEMPLATE))
    LibraryIndex(viewModel, s, "Quick Templates", "New template", ::create) { folio ->
        item("search") {
            Column(Modifier.padding(horizontal = 18.dp)) {
                folio.PreferenceSearch("Search templates...", s.browse.templateQuery) { value ->
                    viewModel.updateBrowse { it.copy(templateQuery = value) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LibraryCategory(s, listOf("All categories") + TemplateCategory.entries.map { it.label },
                        if (filter == "All") "All categories" else filter) { option ->
                        viewModel.updateBrowse { it.copy(templateFilter = if (option == "All categories") "All" else option) }
                    }
                    FilterChip(selected = starredOnly, onClick = { starredOnly = !starredOnly },
                        label = { Text("Starred") }, modifier = Modifier.heightIn(min = 48.dp),
                        leadingIcon = { Icon(if (starredOnly) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            null, Modifier.size(17.dp)) },
                        colors = FilterChipDefaults.filterChipColors(labelColor = s.libraryInk,
                            selectedContainerColor = s.libraryBinding, selectedLabelColor = libraryIvory,
                            selectedLeadingIconColor = libraryIvory))
                }
            }
        }
        if (templates.isEmpty()) item("empty") {
            LibraryEmpty(s, "No matching templates", "Change the category or search for another template.", "Clear filters") {
                starredOnly = false
                viewModel.updateBrowse { it.copy(templateFilter = "All", templateQuery = "") }
            }
        }
        templates.groupBy { it.category }.forEach { (category, group) ->
            item("category:" + category.name) {
                SettingsSection(category.label, s.libraryInk, Modifier.padding(start = 18.dp, top = 16.dp, bottom = 7.dp))
            }
            items(group, key = { it.id }) { template ->
                val icon = when (category) {
                    TemplateCategory.LEARNING -> Icons.AutoMirrored.Outlined.MenuBook
                    TemplateCategory.EXAM -> Icons.Outlined.School
                    TemplateCategory.WRITING -> Icons.Outlined.Edit
                    TemplateCategory.DAILY_LIFE -> Icons.Outlined.Lightbulb
                }
                LibraryRow(s, icon, template.title, template.subtitle, trailing = {
                    IconButton(onClick = { viewModel.toggleTemplateStar(template.id) }) {
                        Icon(if (template.starred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            if (template.starred) "Unstar ${template.title}" else "Star ${template.title}", tint = s.libraryAccent)
                    }
                }) { viewModel.openChild(ChildPage(ChildKind.TEMPLATE, template.id)) }
            }
        }
    }
}

@Composable
internal fun Folio.LibrarySummary(
    title: String,
    detail: String,
    progress: Float? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
            .cover(s, s.libraryBinding, RoundedCornerShape(15.dp)).padding(horizontal = 17.dp, vertical = 15.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, fontFamily = LongFontFamily, fontSize = 25.sp, lineHeight = 31.sp, color = libraryIvory)
        if (detail.isNotBlank()) Text(detail, fontSize = 14.sp, lineHeight = 20.sp, color = libraryIvory)
        if (progress != null) LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = if (night) DarkAccent else Color(0xFFF0D594), trackColor = libraryIvory.copy(alpha = .25f),
        )
        if (action != null && onAction != null) {
            Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (night) DarkSelected else libraryIvory, contentColor = if (night) DarkForeground else s.libraryBinding)) {
                Text(action, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
