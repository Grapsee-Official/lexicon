package com.lexicon.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.ScreenRoute
import com.lexicon.data.WordTranslation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ExpandedExplorationScreen(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    if (!state.detailExpanded36) {
        WordDetailProfileScreen(viewModel)
        return
    }
    val word = state.detailWord
    var query by rememberSaveable(word.id) { mutableStateOf("") }
    var expanded by rememberSaveable(word.id) { mutableStateOf(true) }
    val entries by produceState<List<WordTranslation>?>(null, word.id, state.catalogInfo) {
        value = withContext(Dispatchers.IO) { viewModel.translationsFor(word) }
    }
    val matches = remember(entries, query) {
        val term = query.trim()
        entries.orEmpty().filter {
            it.language.contains(term, true) || it.translated.contains(term, true) ||
                it.code.equals(term, true) || it.sense.contains(term, true)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().folioPaper(state.isDark,state.highContrast).imePadding()) {
        val page = Folio(viewModel, state, maxWidth / 709f, PageArt.Daily)
        with(page) {
            LazyColumn(Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                item {
                    PageHeading(word.word, "Translations") {
                        ButtonIcon(Icons.Outlined.History, "History") {
                            vm.openChild(ChildPage(ChildKind.HISTORY))
                        }
                    }
                    Column(Modifier.padding(horizontal=16.dp)) {
                        SearchPill("Find a language or translation", query, { query = it }, emptyList())
                        if (entries == null) {
                            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else if (matches.isEmpty()) {
                            Label(if (entries.isNullOrEmpty()) "No offline translations for this word."
                                else "No translations match your search.", 26, true, mod=Modifier.padding(vertical=14.dp))
                        } else {
                            val count = matches.map { it.code }.distinct().size
                            Heading(if (count == 1) "1 language" else "$count languages",
                                if (matches.size <= 4) "" else if (expanded) "Show less" else "View all") {
                                expanded = !expanded
                            }
                        }
                    }
                }
                items(if (expanded) matches else matches.take(4)) { entry ->
                    Row(Modifier.padding(horizontal=16.dp).fillMaxWidth().frame()
                        .clickable(role=Role.Button) {
                            vm.openChild(ChildPage(ChildKind.TRANSLATION, entry.identity), word)
                        }.heightIn(min=56.dp).padding(horizontal=12.dp,vertical=8.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Label(entry.language + " · " + entry.code.uppercase(),22,color=green)
                            Label(entry.translated,32,true)
                            if (entry.sense.isNotBlank()) Label(entry.sense,23)
                        }
                        Symbol(Icons.AutoMirrored.Outlined.ArrowForward,null)
                    }
                }
                item {
                    Column(Modifier.padding(horizontal=16.dp)) {
                        if (query.isNotBlank()) TextButton(onClick={ vm.lookupCategoryTerm(query) }) {
                            Label("Look up “" + query.trim() + "” in the dictionary",23,color=green)
                        }
                        if (s.recentlyViewedIds.isNotEmpty()) {
                            Heading("Recently viewed","History") { vm.openChild(ChildPage(ChildKind.HISTORY, index = 1)) }
                            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                s.recentlyViewedIds.forEach { id ->
                                    vm.resolveWord(id)?.let { entry -> Chip(entry.word) { vm.openWord(entry) } }
                                }
                            }
                        }
                        Heading("Quick access")
                        Option("Word of the Day") { vm.navigate(ScreenRoute.WORD_OF_THE_DAY) }
                        Option("Favourite words") { vm.openChild(ChildPage(ChildKind.COLLECTION,"Favorites")) }
                        Option("Bookmarks") { vm.openChild(ChildPage(ChildKind.COLLECTION,"Bookmarks")) }
                        Option("Study lists") { vm.navigate(ScreenRoute.STUDY_LISTS) }
                    }
                }
            }
        }
    }
}
