package com.lexicon.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.*
import com.lexicon.ui.components.*
import com.lexicon.ui.theme.*

private fun WordEntry.containsTerm(term: String) =
    word.contains(term, true) || definitions.any { it.contains(term, true) }

@Composable
fun CategoryDirectoryScreen(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    val categories = LexiconData.categories.filter {
        it.title.contains(term, true) || it.subtitle.contains(term, true)
    }
    val hits = remember(term) {
        if (term.isEmpty()) emptyList() else LexiconData.categories.flatMap { category ->
            SubjectIndex.words(category.id).filter { it.containsTerm(term) }
        }.sortedByDescending { it.word.startsWith(term, true) }
    }
    BoxWithConstraints(Modifier.fillMaxSize().folioPaper(state.isDark, state.highContrast).imePadding()) {
        val f = Folio(viewModel, state, maxWidth / 709f, PageArt.Dictionary)
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 20.dp)) {
            item {
                IndexBar("Categories", "", f.green, f.ink, leading = {
                    IconButton(onClick = viewModel::navigateBack) { Icon(Icons.Outlined.ChevronLeft, "Back", tint = f.green) }
                }) {
                    IconButton(onClick = viewModel::openSearch) { Icon(Icons.Outlined.Search, "Search dictionary", tint = f.green) }
                }
                Box(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    f.PreferenceSearch("Find a subject or word", query) { query = it }
                }
            }
            items(categories, key = { it.id }) { category ->
                CategoryRow(category, state.isDark) { viewModel.openCategory(category.id) }
            }
            if (hits.isNotEmpty()) {
                item { f.IndexHeading("Matching words") }
                items(hits, key = { it.id }) { f.SubjectRow(it) }
            }
            if (term.isNotEmpty()) item {
                if (categories.isEmpty() && hits.isEmpty()) f.IndexHeading("No matches in these subjects")
                TextButton(onClick = { viewModel.lookupCategoryTerm(term) }, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text("Search the dictionary for “$term”", color = f.green)
                }
            }
        }
    }
}

@Composable
private fun Folio.IndexHeading(title: String) {
    Text(title, Modifier.padding(horizontal = 18.dp, vertical = 10.dp), color = ink,
        fontFamily = LongFontFamily, fontSize = 22.sp, lineHeight = 28.sp)
}

@Composable
private fun Folio.SubjectRow(entry: WordEntry) {
    val saved = entry.id in s.savedWordIds
    val title = entry.word.lowercase()
    Column(Modifier.padding(horizontal = 18.dp)) {
        HorizontalDivider(color = line)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(role = Role.Button) { vm.openWord(entry) }
                .padding(vertical = 14.dp).padding(end = 8.dp)) {
                Text(title, color = ink, fontFamily = LongFontFamily, fontSize = 22.sp, lineHeight = 28.sp)
                Text(entry.partOfSpeechLabel.lowercase() + "   ·   " + entry.phonetic, color = green,
                    fontFamily = LongFontFamily, fontStyle = FontStyle.Italic, fontSize = 15.sp, lineHeight = 21.sp)
                Text(entry.definitions.first(), Modifier.padding(top = 5.dp), color = ink,
                    fontFamily = BodyFontFamily, fontSize = 15.sp, lineHeight = 21.sp)
            }
            IconToggleButton(saved, { vm.toggleSave(entry.id) }, Modifier.size(if (s.largeTargets) 58.dp else 48.dp)) {
                Icon(if (saved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    if (saved) "Remove bookmark for $title" else "Bookmark $title", tint = green)
            }
        }
    }
}

@Composable
fun CategoryDetailScreen(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val category = LexiconData.categories.firstOrNull { it.id == state.selectedCategoryId }
    if (category == null) {
        CategoryDirectoryScreen(viewModel)
        return
    }
    var query by rememberSaveable(category.id) { mutableStateOf("") }
    var alphabetical by rememberSaveable(category.id) { mutableStateOf(false) }
    var savedOnly by rememberSaveable(category.id) { mutableStateOf(false) }
    val words = remember(category.id) { SubjectIndex.words(category.id) }
    val filtered = words.filter { it.containsTerm(query.trim()) && (!savedOnly || it.id in state.savedWordIds) }
    val shown = if (alphabetical) filtered.sortedBy { it.word.lowercase() } else filtered
    BoxWithConstraints(Modifier.fillMaxSize().folioPaper(state.isDark, state.highContrast).imePadding()) {
        val f = Folio(viewModel, state, maxWidth / 709f, PageArt.Dictionary)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                LibraryToolbar(category.title, state.isDark, onHistoryClick = {
                    viewModel.openChild(ChildPage(ChildKind.HISTORY, index = 1))
                }, subtitle = category.subtitle, onBack = viewModel::navigateBack)
                Box(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    f.PreferenceSearch("Search this subject", query) { query = it }
                }
                Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Words to discover", Modifier.weight(1f), color = f.ink,
                        fontFamily = LongFontFamily, fontSize = 21.sp, lineHeight = 26.sp)
                    IconToggleButton(alphabetical, { alphabetical = it }) {
                        Icon(if (alphabetical) Icons.Outlined.FormatListNumbered else Icons.Outlined.SortByAlpha,
                            if (alphabetical) "Restore original order" else "Sort alphabetically", tint = f.green)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${shown.size} of ${words.size}", Modifier.weight(1f), color = f.green, fontSize = 14.sp)
                    Row(Modifier.toggleable(savedOnly, role = Role.Checkbox) { savedOnly = it }
                        .heightIn(min = if (state.largeTargets) 58.dp else 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (savedOnly) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, null,
                            Modifier.size(19.dp), tint = f.green)
                        Text("Bookmarks only", Modifier.padding(start = 8.dp), color = f.ink, fontSize = 15.sp)
                    }
                }
            }
            items(shown, key = { it.id }) { f.SubjectRow(it) }
            if (shown.isEmpty()) item {
                f.IndexHeading(if (savedOnly && query.isBlank()) "No bookmarks in this subject" else "No matching words")
                TextButton(onClick = { savedOnly = false; query = "" }, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text("Show all words", color = f.green)
                }
            }
            if (query.isNotBlank()) item {
                TextButton(onClick = { viewModel.lookupCategoryTerm(query.trim()) }, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text("Search the dictionary for “${query.trim()}”", color = f.green)
                }
            }
        }
    }
}
