package com.lexicon.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import android.content.Intent
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconData
import com.lexicon.data.NoteCategory
import com.lexicon.data.TemplateCategory
import com.lexicon.data.sectionItems
import com.lexicon.data.noteCategory
import com.lexicon.ui.components.CountrysideHeroHeader
import com.lexicon.ui.components.rememberSearchInputActions
import com.lexicon.ui.components.LeafSprig
import com.lexicon.ui.theme.DisplayFontFamily
import com.lexicon.ui.theme.LongFontFamily
import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkCard
import com.lexicon.ui.theme.DarkChipBorder
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DeepForest
import com.lexicon.ui.theme.OldWoodGold
import com.lexicon.ui.theme.BrandGreen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.lexicon.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.ScreenRoute
import com.lexicon.ui.components.BottomNav
import com.lexicon.ui.components.CountrysideMaterialOverlay
import com.lexicon.ui.components.LexiconHeader
import com.lexicon.ui.components.SearchModal
import com.lexicon.ui.components.WordDetailSheet
import com.lexicon.ui.theme.DarkBackground
import com.lexicon.ui.theme.LexiconTextStyles
import com.lexicon.ui.theme.WarmCream

@Composable
fun RootScreen(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val route = state.route
    val isHome = route == ScreenRoute.HOME && state.childPage == null
    val bg = if (state.isDark) DarkBackground else if (isHome) WarmCream else Color(0xFFF3EBDD)
    val pageStates = rememberSaveableStateHolder()
    val livePages = state.readingHistory.map { it.pageId }.toSet() + state.pageId
    var retainedPages by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(livePages) {
        (retainedPages - livePages).forEach { pageStates.removeState(it) }
        retainedPages = livePages
    }

    BackHandler(enabled = state.routeHistory.isNotEmpty()) {
        viewModel.navigateBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
    ) {
        if (!isHome) {
            if (!state.isDark) Image(painterResource(R.drawable.paper_texture), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, alpha = .20f)
            CountrysideMaterialOverlay(isDark = state.isDark, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Keep each real history entry's native scroll and saveable form state.
        // Avoid animating an outgoing screen against the incoming mutable word.
        Box(Modifier.weight(1f).then(if (isHome) Modifier else Modifier.widthIn(max = 640.dp)).fillMaxWidth()) {
            pageStates.SaveableStateProvider(state.pageId) {
            val child = state.childPage
            if (child != null) {
                ChildReadingScreen(viewModel, child)
            } else when (route) {
                ScreenRoute.HOME -> HomeScreen(viewModel = viewModel)
                ScreenRoute.DICTIONARY_HOME -> DictionaryHomeScreen(viewModel = viewModel)
                ScreenRoute.CATEGORY_DIRECTORY -> CategoryDirectoryScreen(viewModel)
                ScreenRoute.CATEGORY_DETAIL -> CategoryDetailScreen(viewModel)
                ScreenRoute.WORD_OF_THE_DAY -> WordOfTheDayScreen(viewModel = viewModel)
                ScreenRoute.WORD_DETAIL -> WordDetailProfileScreen(viewModel = viewModel)
                ScreenRoute.COLLECTIONS -> CollectionsHubScreen(viewModel = viewModel)
                ScreenRoute.MY_NOTES -> MyNotesScreen(viewModel = viewModel)
                ScreenRoute.STUDY_LISTS -> StudyListsScreen(viewModel = viewModel)
                ScreenRoute.QUICK_TEMPLATES -> QuickTemplatesScreen(viewModel = viewModel)
                ScreenRoute.SEARCH_DISCOVERY -> SearchDiscoveryScreen(viewModel = viewModel)
                ScreenRoute.SEARCH_RESULTS -> SearchResultsScreen(viewModel = viewModel)
                ScreenRoute.EXPANDED_EXPLORATION -> ExpandedExplorationScreen(viewModel = viewModel)
                ScreenRoute.MORE -> NonHomeTab(
                    title = "Settings",
                    subtitle = "Make Lexora yours",
                    viewModel = viewModel,
                ) {
                    MoreScreen(viewModel = viewModel)
                }
            }
            }
        }

        // All non-Home destinations reserve the dock's actual measured height.
        // Home owns its own dock; no duplicate navigation while scrolling.
        if (!isHome) {
            BottomNav(viewModel = viewModel, modifier = Modifier.widthIn(max = 640.dp))
        }
        }

        WordDetailSheet(viewModel = viewModel)
        SearchModal(viewModel = viewModel)
    }
}

@Composable
private fun NonHomeTab(
    title: String,
    subtitle: String,
    viewModel: LexiconViewModel,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LexiconHeader(viewModel = viewModel)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Text(
                text = title,
                style = LexiconTextStyles.SectionTitle,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = LexiconTextStyles.HeroParagraph,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            content()
        }
    }
}


/** All children use the same dock, paper, typography, and real native data. */
@Composable
private fun ChildReadingScreen(vm: LexiconViewModel, page: ChildPage) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val word = state.detailWord
    val note = state.notes.firstOrNull { it.id == page.key }
    val list = state.studyLists.firstOrNull { it.id == page.key }
    val template = state.templates.firstOrNull { it.id == page.key }
    val idiom = LexiconData.idiomsAndPhrases.firstOrNull { it.id == page.key }
    val translation = remember(page, word.id, state.catalogInfo) {
        if (page.kind == ChildKind.TRANSLATION)
            vm.translationsFor(word).let { all -> all.firstOrNull { it.identity == page.key } ?: all.firstOrNull { it.code == page.key } }
        else null
    }
    val catalogLanguage = state.catalogInfo?.languages?.firstOrNull { it.code == page.key }
    val catalogWords = remember(page, state.catalogInfo) {
        if (page.kind == ChildKind.LANGUAGE && catalogLanguage != null) vm.catalogWords(page.key, page.index, 100) else emptyList()
    }
    val sources = remember(page.kind, word.id, state.catalogInfo) {
        if (page.kind in setOf(ChildKind.SOURCES, ChildKind.WORD_ACTIONS)) vm.wordSources(word) else emptyList()
    }
    val entries = remember(page, state.catalogInfo) {
        if (state.catalogInfo == null && page.kind in setOf(ChildKind.LANGUAGE, ChildKind.LANGUAGES))
            LexiconData.dictionary.flatMap { entry -> LexiconData.translationsFor(entry).map { entry to it } }
        else emptyList()
    }
    val title = when (page.kind) {
        ChildKind.COLLECTION -> page.key
        ChildKind.IDIOM -> idiom?.phrase ?: "Idiom"
        ChildKind.IDIOM_PASSAGE -> if (page.index == 0) "Meaning" else "Usage example"
        ChildKind.WORD_SECTION -> page.key
        ChildKind.WORD_PASSAGE -> page.key + " · " + (page.index + 1)
        ChildKind.NOTE -> note?.title ?: "Note"
        ChildKind.NOTE_EDITOR -> "Edit note"
        ChildKind.NEW_NOTE -> "New note"
        ChildKind.NEW_STUDY_LIST -> "New study list"
        ChildKind.NEW_TEMPLATE -> "New template"
        ChildKind.WORD_ACTIONS -> "Keep this word"
        ChildKind.ADD_TO_STUDY -> "Choose a study list"
        ChildKind.EDIT_STUDY_LIST -> "Edit study list"
        ChildKind.EDIT_TEMPLATE -> "Edit template"
        ChildKind.STUDY_LIST -> list?.title ?: "Study list"
        ChildKind.PRACTICE -> "Practice"
        ChildKind.TEMPLATE -> template?.title ?: "Template"
        ChildKind.TEMPLATE_DRAFT -> "Write from template"
        ChildKind.HISTORY -> "Search history"
        ChildKind.READING_LIBRARY -> when (page.index) {
            1 -> "Import Book & Document"
            2 -> "Book Detail"
            3 -> "Immersive Reader"
            4 -> "Passage Explanation"
            5 -> "Parallel Reading"
            6 -> "Highlights & Reading Notes"
            7 -> "Reading Preferences"
            else -> "Reading Library"
        }
        ChildKind.WRITING_STUDIO -> when (page.index) {
            1 -> "Rewrite & Tone"
            2 -> "Proofreading"
            3 -> "Paraphrase & Clarity"
            4 -> "Email & Professional Replies"
            5 -> "Social & Message Composer"
            6 -> "Creative Writing Desk"
            else -> "Writing Studio"
        }
        ChildKind.DRAFT_EDITOR -> "Draft Editor"
        ChildKind.CONVERSATION -> if (page.index == 1) "Live Voice Interpreter" else "Conversation Translator"
        ChildKind.TRANSLATION_STUDIO -> when (page.index) {
            1 -> "Camera Translator"
            2 -> "Scan Review"
            3 -> "Document Translation"
            4 -> "Translation History"
            5 -> "Selected Text Companion"
            6 -> "Share to Lexora"
            else -> "Translation Studio"
        }
        ChildKind.TRANSLATION -> when (page.index) {
            1 -> "Translation Nuance"
            2 -> "Text Handoff"
            else -> translation?.language ?: "Translation"
        }
        ChildKind.LANGUAGES -> "Language Explorer"
        ChildKind.LANGUAGE -> catalogLanguage?.name ?: entries.firstOrNull { it.second.code == page.key }?.second?.language ?: "Language"
        ChildKind.SOURCES -> "Word sources"
    }
    val subtitle = when (page.kind) {
        ChildKind.WORD_SECTION, ChildKind.WORD_PASSAGE, ChildKind.TRANSLATION, ChildKind.WORD_ACTIONS, ChildKind.ADD_TO_STUDY, ChildKind.SOURCES -> word.word
        ChildKind.NOTE -> note?.category?.label.orEmpty()
        ChildKind.STUDY_LIST, ChildKind.PRACTICE, ChildKind.EDIT_STUDY_LIST -> list?.let { it.completedWords.toString() + " of " + it.totalWords + " learned" }.orEmpty()
        ChildKind.TEMPLATE -> template?.category?.label.orEmpty()
        ChildKind.HISTORY -> "Return to words you have discovered."
        ChildKind.READING_LIBRARY -> if (page.index == 0) "Your books and documents" else ""
        ChildKind.WRITING_STUDIO, ChildKind.DRAFT_EDITOR -> "A quiet place to write"
        ChildKind.CONVERSATION -> "Take turns looking up words"
        ChildKind.TRANSLATION_STUDIO -> when (page.index) {
            0 -> "Offline word translation"
            3 -> "Import a plain-text document for offline reading"
            4 -> "Your recent offline word translations"
            5 -> "Look up or keep a selection"
            6 -> "Read, translate, or save shared text"
            else -> "Read printed words on this device"
        }
        ChildKind.LANGUAGES, ChildKind.LANGUAGE -> if (state.catalogInfo != null) "Offline dictionary" else "Available offline word translations"
        ChildKind.COLLECTION -> "Your saved words"
        ChildKind.IDIOM, ChildKind.IDIOM_PASSAGE -> idiom?.phrase.orEmpty()
        else -> "Your private notebook"
    }
    val art = when (page.kind) {
        ChildKind.NOTE, ChildKind.NOTE_EDITOR, ChildKind.NEW_NOTE -> "ill_hero_notes"
        ChildKind.TEMPLATE, ChildKind.TEMPLATE_DRAFT, ChildKind.EDIT_TEMPLATE -> template?.illustration ?: "ill_tpl_write"
        ChildKind.NEW_TEMPLATE -> "ill_hero_books"
        ChildKind.STUDY_LIST, ChildKind.PRACTICE, ChildKind.EDIT_STUDY_LIST -> list?.thumbnail ?: "ill_books_daisies"
        ChildKind.NEW_STUDY_LIST, ChildKind.WORD_ACTIONS, ChildKind.ADD_TO_STUDY -> "ill_hero_books"
        ChildKind.COLLECTION -> if (page.key == "Favorites") "ill_col_favorites" else "ill_col_bookmarks"
        ChildKind.WORD_SECTION, ChildKind.WORD_PASSAGE -> if (page.key == "Etymology") "ill_books_daisies" else "ill_hero_bridge"
        ChildKind.IDIOM, ChildKind.IDIOM_PASSAGE -> "ill_hero_bridge"
        ChildKind.READING_LIBRARY -> "ill_hero_books"
        ChildKind.WRITING_STUDIO, ChildKind.DRAFT_EDITOR -> "ill_hero_notes"
        ChildKind.CONVERSATION -> "ill_hero_books"
        ChildKind.TRANSLATION_STUDIO -> "ill_hero_notes"
        ChildKind.TRANSLATION, ChildKind.LANGUAGES, ChildKind.LANGUAGE, ChildKind.SOURCES -> "ill_hero_books"
        else -> "ill_hero_cottage"
    }
    val ink = if (state.isDark) DarkForeground else DeepForest
    val accent = if (state.isDark) DarkAccent else BrandGreen
    val card = if (state.isDark) DarkCard.copy(alpha = .55f) else Color(0xFFFFF8EA).copy(alpha = .36f)
    val rule = if (state.isDark) DarkChipBorder else OldWoodGold.copy(alpha = .32f)
    var draft by rememberSaveable { mutableStateOf(if (page.kind == ChildKind.TRANSLATION_STUDIO) page.key else "") }
    var submitted by rememberSaveable { mutableStateOf("") }
    val matches = remember(submitted, state.catalogInfo) {
        if (page.kind != ChildKind.TRANSLATION_STUDIO || submitted.isEmpty()) emptyList() else vm.translationEntries(submitted)
            .flatMap { entry -> vm.translationsFor(entry).map { entry to it } }
    }
    var languageQuery by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    if (translation != null && page.index == 0) {
        LaunchedEffect(word.id, translation.identity) {
            val preferences = context.getSharedPreferences("translation_history", android.content.Context.MODE_PRIVATE)
            val item = TranslationHistoryItem(word.id, word.word, translation.identity, translation.language, translation.translated, System.currentTimeMillis())
            val recent = readTranslationHistory(preferences)
                .filterNot { it.wordId == item.wordId && it.translationId == item.translationId }
            writeTranslationHistory(preferences, (listOf(item) + recent).take(100))
        }
    }
    var confirm by remember(page) { mutableStateOf("") }
    var removeWordId by remember(page) { mutableStateOf("") }
    val row: @Composable (String, String?, Boolean, () -> Unit) -> Unit = { heading, sub, arrow, action ->
        ChildLink(heading, sub, ink, accent, card, rule, arrow, action)
    }
    LazyColumn(Modifier.fillMaxSize().testTag("child:" + page.kind.name), contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            if (page.kind == ChildKind.READING_LIBRARY && page.index == 3) {
                TextButton(onClick = { vm.navigateBack() }) { Text("Back to book") }
            } else CountrysideHeroHeader(title, subtitle, art, state.isDark,
                onHistoryClick = { vm.openChild(ChildPage(ChildKind.HISTORY)) },
                onBack = { vm.navigateBack() },
                showHistory = page.kind !in setOf(ChildKind.HISTORY, ChildKind.NOTE_EDITOR, ChildKind.TEMPLATE_DRAFT, ChildKind.NEW_NOTE, ChildKind.NEW_STUDY_LIST, ChildKind.NEW_TEMPLATE, ChildKind.EDIT_STUDY_LIST, ChildKind.EDIT_TEMPLATE),
                forceStacked = true, preserveComposition = true)
        }
        when (page.kind) {
            ChildKind.COLLECTION -> {
                val ids = if (page.key == "Favorites") state.favoriteWordIds else state.savedWordIds
                if (ids.isEmpty()) item { ChildParagraph("Your collection is empty. Save words from their profiles.", ink) }
                ids.forEach { id -> item {
                    val entry = vm.resolveWord(id)
                    if (entry != null) row(entry.word, entry.definitions.firstOrNull(), true) { vm.openWord(entry) }
                } }
            }
            ChildKind.IDIOM -> {
                if (idiom == null) item { ChildParagraph("This phrase is unavailable.", ink) }
                else {
                    item { ChildParagraph(idiom.kind, ink) }
                    item { row("Meaning", idiom.meaning, true) { vm.openChild(ChildPage(ChildKind.IDIOM_PASSAGE, idiom.id, 0)) } }
                    item { row("Usage example", idiom.example, true) { vm.openChild(ChildPage(ChildKind.IDIOM_PASSAGE, idiom.id, 1)) } }
                }
            }
            ChildKind.IDIOM_PASSAGE -> {
                if (idiom == null) item { ChildParagraph("This phrase is unavailable.", ink) }
                else {
                    val passage = if (page.index == 0) idiom.meaning else idiom.example
                    item { ChildParagraph(passage, ink) }
                    item { row("Copy passage", null, false) { clipboard.setText(AnnotatedString(passage)) } }
                    item { row("Save to notes", null, true) {
                        vm.addNote(NoteCategory.WORD_NOTE, idiom.phrase, passage)
                        vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
                    } }
                }
            }
            ChildKind.WORD_SECTION -> {
                val passages = word.sectionItems(page.key)
                if (passages.isEmpty()) item { ChildParagraph("No " + page.key.lowercase() + " are available for this word.", ink) }
                passages.forEachIndexed { index, value -> item {
                    row(value, null, true) { vm.openChild(ChildPage(ChildKind.WORD_PASSAGE, page.key, index), word) }
                } }
                item { row("Word profile", word.word, true) { vm.openWord(word) } }
            }
            ChildKind.WORD_PASSAGE -> {
                val passage = word.sectionItems(page.key).getOrNull(page.index)
                if (passage == null) item { ChildParagraph("This passage is no longer available.", ink) }
                else {
                    item { ChildParagraph(passage, ink) }
                    if (page.key in setOf("Synonyms", "Antonyms", "Related Words")) item {
                        row("Look up this word", passage, true) { vm.lookupSelectedText(passage) }
                    }
                    item { row("Copy passage", null, false) { clipboard.setText(AnnotatedString(passage)) } }
                    item { row("Save to notes", "Create a word note", true) {
                        vm.addNote(NoteCategory.WORD_NOTE, word.word + " — " + page.key, passage)
                        vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
                    } }
                }
            }
            ChildKind.NOTE -> {
                if (note == null) item { ChildParagraph("This note has been removed.", ink) }
                else {
                    item { ChildParagraph(note.body.ifBlank { "This note is empty." }, ink) }
                    item { row("Edit note", note.dateLabel, true) { vm.openChild(ChildPage(ChildKind.NOTE_EDITOR, note.id)) } }
                    item { row(if (note.bookmarked) "Remove bookmark" else "Bookmark note", null, false) { vm.toggleNoteBookmark(note.id) } }
                    item { row("Copy note", null, false) { clipboard.setText(AnnotatedString(note.body)) } }
                    item { row("Delete note", null, false) { confirm = "delete" } }
                }
            }
            ChildKind.WORD_ACTIONS -> {
                item { ChildParagraph(word.definitions.firstOrNull().orEmpty(), ink) }
                item { row(if (vm.isSaved(word.id)) "Remove bookmark" else "Bookmark word", null, false) { vm.toggleSave(word.id) } }
                item { row(if (vm.isFavorite(word.id)) "Remove favorite" else "Favorite word", null, false) { vm.toggleFavorite(word.id) } }
                item { row("Write a word note", null, true) {
                    vm.openChild(ChildPage(ChildKind.NEW_NOTE, NoteCategory.WORD_NOTE.name, 1), word)
                } }
                if (sources.isNotEmpty()) item { row("Word sources", "Attribution and revision history", true) { vm.openChild(ChildPage(ChildKind.SOURCES), word) } }
                if (vm.resolveWord(word.id) != null) item {
                    row("Add to study list", null, true) { vm.openChild(ChildPage(ChildKind.ADD_TO_STUDY), word) }
                } else item { ChildParagraph("This entry is not currently available for offline study.", ink) }
            }
            ChildKind.ADD_TO_STUDY -> {
                state.studyLists.forEach { destination -> item {
                    val present = word.id in destination.wordIds
                    row(destination.title, if (present) "Already in this list" else destination.totalWords.toString() + " words", true) {
                        if (present || vm.addWordToStudyList(destination.id, word.id)) vm.openChild(ChildPage(ChildKind.STUDY_LIST, destination.id))
                    }
                } }
                item { row("Create a study list", "Start with this word", true) {
                    vm.openChild(ChildPage(ChildKind.NEW_STUDY_LIST, word.id, 1), word)
                } }
            }
            ChildKind.NEW_NOTE -> item {
                val category = NoteCategory.entries.firstOrNull { it.name == page.key } ?: NoteCategory.PERSONAL
                ChildEditor(if (page.index == 1) word.word else "New " + category.label,
                    if (page.index == 1) word.definitions.joinToString("\n") else "") { heading, body ->
                    vm.addNote(category, heading, body)
                    val created = vm.uiState.value.notes.firstOrNull()
                    vm.navigateBack()
                    if (created != null) vm.openChild(ChildPage(ChildKind.NOTE, created.id))
                }
            }
            ChildKind.NEW_STUDY_LIST -> item {
                var heading by rememberSaveable { mutableStateOf("") }
                val initialWord = if (page.index == 1) vm.resolveWord(page.key) else null
                var words by rememberSaveable { mutableStateOf(if (page.index == 1) "" else page.key) }
                var error by rememberSaveable { mutableStateOf(false) }
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (initialWord != null) Text(initialWord.word + " · " + initialWord.language, color = accent, fontFamily = DisplayFontFamily, fontSize = 19.sp)
                    Text(if (page.index == 1) "This exact entry will be included. Add more words if you wish." else "Separate dictionary words with commas. Leave blank to use bookmarked words.", color = ink, fontFamily = LongFontFamily)
                    OutlinedTextField(heading, { heading = it; error = false }, label = { Text("List name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(words, { words = it; error = false }, label = { Text("Words to study") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                    if (error) Text("A word is missing or ambiguous. Open its exact dictionary entry and use Add to study list.", color = ink, fontFamily = LongFontFamily)
                    Button(enabled = heading.isNotBlank(), onClick = {
                        if (vm.createStudyList(heading, words, if (page.index == 1) page.key else null)) {
                            val created = vm.uiState.value.studyLists.lastOrNull()
                            vm.navigateBack()
                            if (created != null) vm.openChild(ChildPage(ChildKind.STUDY_LIST, created.id))
                        } else error = true
                    }) { Text("Create study list") }
                }
            }
            ChildKind.NEW_TEMPLATE -> item {
                var heading by rememberSaveable { mutableStateOf("") }
                var description by rememberSaveable { mutableStateOf("") }
                var category by rememberSaveable { mutableStateOf(TemplateCategory.LEARNING) }
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(heading, { heading = it }, label = { Text("Template name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                    Text("Category", color = ink, fontFamily = DisplayFontFamily)
                    TemplateCategory.entries.forEach { choice ->
                        OutlinedButton(onClick = { category = choice }, modifier = Modifier.fillMaxWidth()) {
                            Text((if (category == choice) "✓ " else "") + choice.label)
                        }
                    }
                    Button(enabled = heading.isNotBlank(), onClick = {
                        vm.createCustomTemplate(heading, description, category)
                        val created = vm.uiState.value.templates.firstOrNull()
                        vm.navigateBack()
                        if (created != null) vm.openChild(ChildPage(ChildKind.TEMPLATE, created.id))
                    }) { Text("Create template") }
                }
            }
            ChildKind.NOTE_EDITOR, ChildKind.TEMPLATE_DRAFT -> {
                val valid = if (page.kind == ChildKind.NOTE_EDITOR) note != null else template != null
                if (!valid) item { ChildParagraph("This item is no longer available.", ink) }
                else item {
                    ChildEditor(note?.title ?: template?.title.orEmpty(),
                        note?.body ?: template?.let { it.sampleWords.joinToString(", ").ifBlank { it.subtitle } }.orEmpty()) { heading, body ->
                        if (page.kind == ChildKind.NOTE_EDITOR && note != null) {
                            vm.updateNote(note.id, heading, body); vm.navigateBack()
                        } else if (template != null) {
                            vm.addNote(template.category.noteCategory(), heading, body)
                            val created = vm.uiState.value.notes.firstOrNull()
                            vm.navigateBack()
                            if (created != null) vm.openChild(ChildPage(ChildKind.NOTE, created.id))
                        }
                    }
                }
            }
            ChildKind.EDIT_STUDY_LIST -> {
                if (list == null) item { ChildParagraph("This study list no longer exists.", ink) }
                else {
                    item {
                        var name by rememberSaveable(list.id) { mutableStateOf(list.title) }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("List name") }, singleLine = true)
                            Button(enabled = name.isNotBlank() && name.trim() != list.title, onClick = { vm.renameStudyList(list.id, name) }) { Text("Save name") }
                        }
                    }
                    item { ChildParagraph("Remove words below. Learned progress adjusts automatically.", ink) }
                    list.wordIds.distinct().forEach { id -> item(key = "remove:" + id) {
                        val name = vm.resolveWord(id)?.word ?: id
                        row("Remove " + name, null, false) { removeWordId = id; confirm = "remove_word" }
                    } }
                    if (list.id.startsWith("sl_custom_")) item { row("Delete study list", null, false) { confirm = "delete_list" } }
                }
            }
            ChildKind.EDIT_TEMPLATE -> {
                if (template == null || !template.id.startsWith("tpl_")) item { ChildParagraph("This template cannot be edited.", ink) }
                else item {
                    var heading by rememberSaveable(template.id) { mutableStateOf(template.title) }
                    var description by rememberSaveable(template.id) { mutableStateOf(template.subtitle) }
                    var samples by rememberSaveable(template.id) { mutableStateOf(template.sampleWords.joinToString(", ")) }
                    var category by rememberSaveable(template.id) { mutableStateOf(template.category) }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(heading, { heading = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Template name") }, singleLine = true)
                        OutlinedTextField(description, { description = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Description") }, minLines = 3)
                        OutlinedTextField(samples, { samples = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Sample words, separated by commas") }, minLines = 2)
                        TemplateCategory.entries.forEach { choice ->
                            OutlinedButton(onClick = { category = choice }, modifier = Modifier.fillMaxWidth()) { Text((if (category == choice) "✓ " else "") + choice.label) }
                        }
                        Button(enabled = heading.isNotBlank(), onClick = {
                            vm.updateCustomTemplate(template.id, heading, description, category, samples)
                            vm.navigateBack()
                        }) { Text("Save template") }
                    }
                }
            }
            ChildKind.STUDY_LIST -> {
                if (list == null) item { ChildParagraph("This study list no longer exists.", ink) }
                else {
                    if (list.completedWords < list.wordIds.size) item {
                        row("Continue practice", list.percentComplete.toString() + "% complete", true) { vm.openChild(ChildPage(ChildKind.PRACTICE, list.id)) }
                    }
                    list.wordIds.forEachIndexed { index, id -> item {
                        val entry = vm.resolveWord(id)
                        if (entry != null) row(entry.word, if (index < list.completedWords) "Learned" else "To learn", true) { vm.openWord(entry) }
                    } }
                    item { row("Edit study list", null, true) { vm.openChild(ChildPage(ChildKind.EDIT_STUDY_LIST, list.id)) } }
                    if (list.completedWords > 0) item { row("Reset progress", "Start this list again", false) { confirm = "reset" } }
                }
            }
            ChildKind.PRACTICE -> {
                val index = list?.completedWords ?: 0
                val entry = list?.wordIds?.getOrNull(index)?.let { vm.resolveWord(it) }
                if (list == null) item { ChildParagraph("This list no longer exists.", ink) }
                else if (index >= list.wordIds.size) item { ChildParagraph("All words learned. Return to your list to revisit them.", ink) }
                else if (entry == null) item { ChildParagraph("The next word is unavailable in the offline dictionary.", ink) }
                else item(key = "practice-" + index) {
                    var revealed by rememberSaveable(list.id, index) { mutableStateOf(false) }
                    Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(card).border(1.dp, rule, RoundedCornerShape(18.dp)).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Word " + (index + 1) + " of " + list.wordIds.size, color = accent, fontFamily = LongFontFamily, fontSize = 13.sp)
                        Text(entry.word, color = ink, fontFamily = DisplayFontFamily, fontSize = 30.sp)
                        OutlinedButton(onClick = { vm.pronounce(entry.word, entry.language) }) { Text("Pronounce") }
                        if (revealed) {
                            entry.definitions.forEach { Text(it, color = ink, fontFamily = LongFontFamily, fontSize = 17.sp) }
                            Button(onClick = {
                                if (revealed && vm.uiState.value.studyLists.firstOrNull { it.id == list.id }?.completedWords == index) {
                                    revealed = false; vm.advanceStudyList(list.id)
                                }
                            }) { Text("Mark learned & continue") }
                            OutlinedButton(onClick = { vm.openWord(entry) }) { Text("Read word profile") }
                        } else Button(onClick = { revealed = true }) { Text("Reveal meaning") }
                    }
                }
            }
            ChildKind.TEMPLATE -> {
                if (template == null) item { ChildParagraph("This template is no longer available.", ink) }
                else {
                    item { ChildParagraph(template.subtitle, ink) }
                    item { row("Write from this template", "Open an editable note", true) { vm.openChild(ChildPage(ChildKind.TEMPLATE_DRAFT, template.id)) } }
                    template.sampleWords.forEach { term -> item { row(term, "Look up in the dictionary", true) { vm.lookupSelectedText(term) } } }
                    item { row(if (template.starred) "Unstar template" else "Star template", null, false) { vm.toggleTemplateStar(template.id) } }
                    if (template.id.startsWith("tpl_")) {
                        item { row("Edit template", null, true) { vm.openChild(ChildPage(ChildKind.EDIT_TEMPLATE, template.id)) } }
                        item { row("Delete template", null, false) { confirm = "delete_template" } }
                    }
                }
            }
            ChildKind.HISTORY -> {
                if (state.recentSearches.isEmpty()) item { ChildParagraph("Your search history is empty.", ink) }
                state.recentSearches.forEach { term -> item { row(term, "Search again", true) { vm.lookupCategoryTerm(term) } } }
                if (state.recentSearches.isNotEmpty()) item { row("Clear search history", null, false) { confirm = "history" } }
                item { ChildParagraph("Recently viewed words", ink) }
                state.recentlyViewedIds.forEach { id -> item {
                    vm.resolveWord(id)?.let { entry -> row(entry.word, "Word profile", true) { vm.openWord(entry) } }
                } }
            }
            ChildKind.READING_LIBRARY -> item {
                when (page.index) {
                    4 -> PassageForm(vm, page.key, ink)
                    5 -> ParallelReadingForm(vm, ink)
                    7 -> ReaderPreferencesForm(ink)
                    else -> ReadingLibraryForm(vm, page, ink)
                }
            }
            ChildKind.WRITING_STUDIO -> if (page.index in 4..6) {
                item { GuidedWritingForm(vm, page.index, ink) }
            } else if (page.index != 0) {
                item { WritingRevisionForm(vm, page, ink) }
            } else {
                item { row("New draft", "An empty page", true) { vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR)) } }
                item { row("Rewrite & Tone", "Try a different register", true) { vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, index = 1)) } }
                item { row("Proofreading", "Review spacing and punctuation", true) { vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, index = 2)) } }
                item { row("Paraphrase & Clarity", "Simplify familiar phrases", true) { vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, index = 3)) } }
                item { row("Email & professional replies", "Draft a reply beside the original", true) { vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, index = 4)) } }
                item { row("Social & message composer", "Compose a message, reply, or caption", true) { vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, index = 5)) } }
                item { row("Creative writing desk", "Shape a scene or character", true) { vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, index = 6)) } }
                item { row("Quick templates", "Start from a writing prompt", true) { vm.navigate(ScreenRoute.QUICK_TEMPLATES) } }
                item { row("Dictionary", "Find a more precise word", true) { vm.navigate(ScreenRoute.DICTIONARY_HOME) } }
                state.notes.filter { it.category == NoteCategory.PERSONAL }.forEach { draft ->
                    item { row(draft.title, "Personal note", true) { vm.openChild(ChildPage(ChildKind.NOTE_EDITOR, draft.id)) } }
                }
            }
            ChildKind.DRAFT_EDITOR -> item { WritingDraftForm(vm, ink, page.key) }
            ChildKind.CONVERSATION -> item { ConversationTranslator(vm, ink, card, voice = page.index == 1) }
            ChildKind.TRANSLATION_STUDIO -> if (page.index in 5..6) {
                item { SelectedTextCompanion(vm, page.key, ink, shared = page.index == 6) }
            } else if (page.index == 4) {
                item { TranslationHistoryForm(vm, ink) }
            } else if (page.index == 3) {
                item { DocumentTranslationForm(vm, ink) }
            } else if (page.index != 0) {
                item { ScanTranslationForm(vm, page, ink) }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 1)) }) { Text("Scan a printed word") }
                        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 3)) }) { Text("Import a text document") }
                        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 4)) }) { Text("Translation history") }
                        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 5)) }) { Text("Selected Text Companion") }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it; submitted = "" },
                            label = { Text("Source word") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { clipboard.getText()?.text?.let { draft = it; submitted = "" } }) { Text("Paste") }
                            TextButton(onClick = { draft = ""; submitted = "" }, enabled = draft.isNotEmpty()) { Text("Clear") }
                            TextButton(onClick = { submitted = draft.trim() }, enabled = draft.isNotBlank()) { Text("Find translations") }
                        }
                    }
                }
                if (submitted.isNotEmpty()) {
                    if (matches.isEmpty()) item { ChildParagraph("No offline translation is available for this word.", ink) }
                    else item { ChildParagraph("Choose a destination language", ink) }
                }
                matches.forEach { (entry, match) ->
                    item {
                        row(match.language, entry.language + " · " + entry.partOfSpeech, true) {
                            vm.openChild(ChildPage(ChildKind.TRANSLATION, match.identity), entry)
                        }
                    }
                }
            }
            ChildKind.TRANSLATION -> {
                if (translation == null) item { ChildParagraph("No offline translation is available.", ink) }
                else if (page.index == 2) {
                    item { ChildParagraph("Original · " + word.language, accent) }
                    item { SelectionContainer { ChildParagraph(word.word, ink) } }
                    item { ChildParagraph("Result · " + translation.language, accent) }
                    item { SelectionContainer { ChildParagraph(translation.translated, ink) } }
                    item { row("Copy result", null, false) { clipboard.setText(AnnotatedString(translation.translated)) } }
                    item { row("Share result", null, false) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, translation.translated)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share result"))
                    } }
                    item { row("Return to translation", null, false) { vm.navigateBack() } }
                } else if (page.index == 1) {
                    translation.sense.takeIf { it.isNotBlank() }?.let { sense ->
                        item { ChildParagraph("Recorded sense", accent) }
                        item { ChildParagraph(sense, ink) }
                    }
                    if (word.definitions.isNotEmpty()) item { ChildParagraph("Source meanings", accent) }
                    word.definitions.forEach { meaning -> item { ChildParagraph(meaning, ink) } }
                    val alternatives = vm.translationsFor(word).filter { it.code == translation.code && it.identity != translation.identity }
                    item { ChildParagraph("Alternatives in " + translation.language, accent) }
                    if (alternatives.isEmpty()) item { ChildParagraph("The offline entry has no other recorded translations for this language.", ink) }
                    alternatives.forEach { alternative ->
                        item { row(alternative.translated, alternative.sense, true) {
                            vm.openChild(ChildPage(ChildKind.TRANSLATION, alternative.identity), word)
                        } }
                    }
                } else {
                    item { ChildParagraph("Original · " + word.language, accent) }
                    item { SelectionContainer { ChildParagraph(word.word, ink) } }
                    item { ChildParagraph("Translation · " + translation.language, accent) }
                    item { SelectionContainer { ChildParagraph(translation.translated, ink) } }
                    if (translation.transliteration.isNotBlank()) item { ChildParagraph(translation.transliteration, ink) }
                    if (translation.sense.isNotBlank()) item { ChildParagraph(translation.sense, ink) }
                    item { row("Copy translation", null, false) { clipboard.setText(AnnotatedString(translation.translated)) } }
                    item { row("Copy, share, or return", null, true) {
                        vm.openChild(ChildPage(ChildKind.TRANSLATION, translation.identity, index = 2), word)
                    } }
                    item { row("Explore meaning and alternatives", null, true) {
                        vm.openChild(ChildPage(ChildKind.TRANSLATION, translation.identity, 1), word)
                    } }
                    item { row("Pronounce translation", null, false) { vm.pronounce(translation.translated, translation.language) } }
                    item { row("Share translation", null, false) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, word.word + "\n" + translation.translated)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share translation"))
                    } }
                    item { row("Look up translation", translation.translated, true) { vm.lookupSelectedText(translation.translated) } }
                    item { row("Save bilingual note", null, true) {
                        vm.addNote(NoteCategory.WORD_NOTE, word.word + " — " + translation.language, listOf(translation.translated, translation.transliteration, translation.sense).filter { it.isNotBlank() }.joinToString("\n"))
                        vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
                    } }
                }
            }
            ChildKind.SOURCES -> {
                if (sources.isEmpty()) item { ChildParagraph("No source page is recorded for this entry.", ink) }
                else {
                    item { ChildParagraph("Wiktionary contributors. Source pages include attribution and revision history.", ink) }
                    sources.forEach { source -> item { row("Copy source link", source, false) { clipboard.setText(AnnotatedString(source)) } } }
                }
            }
            ChildKind.LANGUAGES -> {
                val query = languageQuery.trim()
                item {
                    OutlinedTextField(languageQuery, { languageQuery = it }, label = { Text("Search languages") },
                        singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp))
                }
                val info = state.catalogInfo
                if (info != null) {
                    item { ChildParagraph(if (info.developmentOnly) "Development catalog — partial coverage." else "Verified offline dictionary · " + info.wordCount + " entries.", ink) }
                    info.languages.filter { it.name.contains(query, true) || it.code.contains(query, true) }.forEach { language -> item {
                        row(language.name, language.wordCount.toString() + " entries", true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, language.code)) }
                    } }
                } else item { ChildParagraph(if (state.catalogLoading) "Checking the bundled dictionary." else "Starter translations only. A full catalog is not installed.", ink) }
                val installedCodes = info?.languages?.map { it.code }?.toSet().orEmpty()
                entries.filter { it.second.code !in installedCodes && (it.second.language.contains(query, true) || it.second.code.contains(query, true)) }
                    .groupBy { it.second.code }.values.sortedBy { it.first().second.language }.forEach { group -> item {
                    val t = group.first().second
                    row(t.language, group.size.toString() + " available word translations", true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, t.code)) }
                } }
            }
            ChildKind.LANGUAGE -> {
                val locale = java.util.Locale.forLanguageTag(page.key.replace('_', '-'))
                val endonym = locale.getDisplayLanguage(locale)
                if (endonym.isNotBlank()) item { ChildParagraph(endonym + " · " + page.key, ink) }
                if (catalogLanguage != null) {
                    if (catalogWords.isEmpty()) item { ChildParagraph("No entries are available on this page.", ink) }
                    else item { ChildParagraph("Entries " + (page.index + 1) + "–" + (page.index + catalogWords.size) + " of " + catalogLanguage.wordCount, ink) }
                    catalogWords.forEach { entry -> item { row(entry.word, entry.definitions.firstOrNull(), true) { vm.openWord(entry) } } }
                    if (catalogWords.isNotEmpty() && page.index.toLong() + catalogWords.size < catalogLanguage.wordCount) item {
                        row("Next page", null, true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, page.key, page.index + catalogWords.size)) }
                    }
                } else {
                val matching = entries.filter { it.second.code == page.key }.sortedBy { it.first.word.lowercase() }
                if (matching.isEmpty()) item { ChildParagraph("No translations are available for this language.", ink) }
                matching.forEach { pair -> item {
                    row(pair.first.word, pair.second.translated, true) { vm.openChild(ChildPage(ChildKind.TRANSLATION, pair.second.identity), pair.first) }
                } }
                }
            }
        }
    }
    if (confirm.isNotEmpty()) AlertDialog(
        onDismissRequest = { confirm = "" },
        title = { Text(when (confirm) { "delete" -> "Delete this note?"; "reset" -> "Reset study progress?"; "delete_list" -> "Delete this study list?"; "remove_word" -> "Remove this word?"; "delete_template" -> "Delete this template?"; else -> "Clear search history?" }) },
        text = { Text("This action cannot be undone.") },
        confirmButton = { TextButton(onClick = {
            when (confirm) {
                "delete" -> { if (note != null) vm.deleteNote(note.id); vm.navigateBack() }
                "reset" -> if (list != null) vm.resetStudyList(list.id)
                "remove_word" -> if (list != null) vm.removeWordFromStudyList(list.id, removeWordId)
                "delete_list" -> { if (list != null) vm.deleteStudyList(list.id); vm.navigateBack(); vm.navigateBack() }
                "delete_template" -> { if (template != null) vm.deleteCustomTemplate(template.id); vm.navigateBack() }
                "history" -> vm.clearRecentSearches()
            }
            confirm = ""
        }) { Text("Confirm") } },
        dismissButton = { TextButton(onClick = { confirm = "" }) { Text("Cancel") } }
    )
}

@Composable
private fun ChildParagraph(text: String, ink: Color) {
    SelectionContainer {
        Text(text, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            color = ink, style = TextStyle(fontFamily = LongFontFamily, fontSize = 17.sp, lineHeight = 25.sp))
    }
}

@Composable
private fun ChildLink(title: String, subtitle: String?, ink: Color, accent: Color, card: Color, rule: Color,
                      trailing: Boolean, action: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(shape).background(card)
        .border(1.dp, rule, shape).testTag("child-action:" + title).clickable(role = Role.Button, onClick = action)
        .heightIn(min = 56.dp).padding(13.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LeafSprig(color = accent, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = ink, fontFamily = DisplayFontFamily, fontSize = 16.sp)
            if (!subtitle.isNullOrBlank()) Text(subtitle, color = ink.copy(alpha = .75f), fontFamily = LongFontFamily, fontSize = 13.sp)
        }
        if (trailing) Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ChildEditor(initialTitle: String, initialBody: String, onSave: (String, String) -> Unit) {
    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle) }
    var body by rememberSaveable(initialBody) { mutableStateOf(initialBody) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth().testTag("child-editor-title"), label = { Text("Title") },
            singleLine = true, textStyle = TextStyle(fontFamily = DisplayFontFamily, fontSize = 19.sp))
        OutlinedTextField(body, { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).testTag("child-editor-body"),
            label = { Text("Your note") }, minLines = 7, textStyle = TextStyle(fontFamily = LongFontFamily, fontSize = 16.sp))
        Button(onClick = { onSave(title, body) }, enabled = title.isNotBlank(), modifier = Modifier.testTag("child-editor-save")) { Text("Save note") }
    }
}

@Composable
private fun ConversationTranslator(vm: LexiconViewModel, ink: Color, card: Color, voice: Boolean) {
    val languages = remember {
        LexiconData.dictionary.flatMap { entry -> LexiconData.translationsFor(entry) }
            .distinctBy { it.code }.sortedBy { it.language }
    }
    if (languages.isEmpty()) {
        ChildParagraph("No conversation languages are installed.", ink)
        return
    }
    var code by rememberSaveable { mutableStateOf(languages.first().code) }
    val partner = languages.firstOrNull { it.code == code } ?: languages.first()
    var reverse by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var turns by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var missing by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val sourceLanguage = if (reverse) partner.language else "English"
    val targetLanguage = if (reverse) "English" else partner.language
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text("Partner language: " + partner.language) }
            androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                languages.forEach { language ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(language.language) },
                        onClick = { code = language.code; expanded = false; missing = false },
                    )
                }
            }
        }
        OutlinedButton(onClick = { reverse = !reverse; missing = false }) {
            Text("$sourceLanguage → $targetLanguage · Swap")
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it; missing = false },
            label = { Text("Word in $sourceLanguage") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(enabled = draft.isNotBlank(), onClick = {
            val input = draft.trim()
            val candidates = if (reverse) LexiconData.dictionary else vm.translationEntries(input)
            val answers = candidates.filter { it.language.substringBefore(" (").equals("English", ignoreCase = true) }
                .flatMap { entry ->
                    vm.translationsFor(entry).filter { match ->
                        match.code == partner.code && (!reverse || match.translated.equals(input, ignoreCase = true))
                    }.map { match -> if (reverse) entry.word else match.translated }
                }.distinct()
            if (answers.isEmpty()) missing = true
            else {
                turns = ArrayList(turns + listOf(sourceLanguage, input, targetLanguage, answers.joinToString(" / ")))
                draft = ""
                reverse = !reverse
                missing = false
            }
        }) { Text("Translate turn") }
        if (voice) {
            InterpreterMicrophone(if (reverse) partner.code else "en") { draft = it; missing = false }
        } else {
            TextButton(onClick = { vm.openChild(ChildPage(ChildKind.CONVERSATION, index = 1)) }) {
                Text("Open Live Voice Interpreter")
            }
        }
        if (missing) ChildParagraph("No offline match for this word and language pair.", ink)
        if (turns.isNotEmpty()) {
            Text("Conversation", color = ink, fontFamily = DisplayFontFamily, fontSize = 20.sp)
            turns.chunked(4).asReversed().forEach { turn ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(card).padding(12.dp)) {
                    Text(turn[0] + " · " + turn[1], color = ink)
                    SelectionContainer { Text(turn[3], color = ink, fontFamily = LongFontFamily) }
                    TextButton(onClick = { vm.pronounce(turn[3], turn[2]) }) { Text("Speak in " + turn[2]) }
                }
            }
        }
    }
}

@Composable
private fun InterpreterMicrophone(language: String, onTranscript: (String) -> Unit) {
    val context = LocalContext.current
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var listening by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    fun stop() {
        val previous = recognizer
        recognizer = null
        previous?.cancel()
        previous?.destroy()
        listening = false
    }
    fun start() {
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            status = "On-device speech recognition is unavailable. You can type a word above."
            return
        }
        stop()
        val active = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
        if (active == null) {
            status = "Could not open the offline recognizer."
            return
        }
        recognizer = active
        active.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { if (recognizer === active) status = "Finishing transcription…" }
            override fun onError(error: Int) {
                if (recognizer !== active) return
                status = "Speech could not be recognized offline for this language."
                stop()
            }
            override fun onResults(results: Bundle?) {
                if (recognizer !== active) return
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onTranscript)
                status = ""
                stop()
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== active) return
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onTranscript)
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        listening = true
        status = "Listening offline…"
        runCatching {
            active.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            })
        }.onFailure { stop(); status = "Could not start offline speech recognition." }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else status = "Allow microphone access to transcribe speech."
    }
    DisposableEffect(language) {
        onDispose { stop() }
    }
    OutlinedButton(onClick = {
        if (listening) recognizer?.stopListening()
        else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED) start()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }) {
        Text(if (listening) "Stop listening" else "Start microphone")
    }
    if (status.isNotEmpty()) Text(status)
}

@Composable
private fun ScanTranslationForm(vm: LexiconViewModel, page: ChildPage, ink: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (page.index == 1) {
            val capture = rememberSearchInputActions { text ->
                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = text, index = 2))
            }
            ChildParagraph("Photograph a printed word or choose a photo. Latin-script recognition works on this device.", ink)
            Button(onClick = capture.camera) { Text("Open camera or photos") }
        } else {
            var corrected by rememberSaveable { mutableStateOf(page.key) }
            OutlinedTextField(value = corrected, onValueChange = { corrected = it },
                label = { Text("Recognized word") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(enabled = corrected.isNotBlank(), onClick = {
                vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = corrected.trim()))
            }) { Text("Use in Translation Studio") }
        }
    }
}

@Composable
private fun DocumentTranslationForm(vm: LexiconViewModel, ink: Color) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var document by remember { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var pageNumber by remember { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf("") }
    var lookedUp by rememberSaveable { mutableStateOf("") }
    val pages = remember(document) {
        document.lineSequence().flatMap { it.chunked(1800).asSequence() }.filter { it.isNotBlank() }.toList()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        error = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val label = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    } ?: "Imported text"
                    val data = resolver.openInputStream(uri)?.use { stream ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= 262_144)
                            output.write(buffer, 0, count)
                        }
                        Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(output.toByteArray())).toString()
                    } ?: error("File unavailable")
                    require(data.isNotBlank() && '\u0000' !in data)
                    label to data.removePrefix("\uFEFF")
                }
            }
            result.onSuccess { (label, data) ->
                name = label
                document = data
                reading = false
                pageNumber = 0
            }.onFailure { error = "Choose a readable UTF-8 text file up to 256 KB." }
            loading = false
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!reading || pages.isEmpty()) {
            ChildParagraph("UTF-8 plain text · up to 256 KB. The reader shows the source and offline word translations.", ink)
            Button(onClick = { picker.launch(arrayOf("text/plain")) }, enabled = !loading) { Text("Choose text file") }
            if (loading) ChildParagraph("Opening document…", ink)
            if (error.isNotEmpty()) ChildParagraph(error, ink)
            if (pages.isNotEmpty()) {
                ChildParagraph("$name · ${pages.size} reading sections", ink)
                Button(onClick = { reading = true }) { Text("Open Bilingual Document Reader") }
            }
        } else {
            Text("Bilingual Document Reader", color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp)
            ChildParagraph("$name · ${pageNumber + 1} of ${pages.size}", ink)
            SelectionContainer { ChildParagraph(pages[pageNumber], ink) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = pageNumber > 0, onClick = { pageNumber -= 1 }) { Text("Previous") }
                TextButton(enabled = pageNumber + 1 < pages.size, onClick = { pageNumber += 1 }) { Text("Next") }
                TextButton(onClick = { reading = false }) { Text("Document info") }
            }
            OutlinedTextField(selected, { selected = it; lookedUp = "" }, label = { Text("Look up a word") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { clipboard.getText()?.text?.let { selected = it; lookedUp = "" } }) { Text("Paste selected word") }
            Button(enabled = selected.isNotBlank(), onClick = { lookedUp = selected.trim() }) { Text("Find word translations") }
            val results = remember(lookedUp) {
                if (lookedUp.isEmpty()) emptyList() else vm.translationEntries(lookedUp)
                    .flatMap { entry -> vm.translationsFor(entry) }
            }
            if (lookedUp.isNotEmpty() && results.isEmpty()) ChildParagraph("No offline word translations found.", ink)
            results.forEach { match -> SelectionContainer { ChildParagraph(match.language + ": " + match.translated, ink) } }
        }
    }
}

private data class TranslationHistoryItem(
    val wordId: String,
    val original: String,
    val translationId: String,
    val language: String,
    val translated: String,
    val date: Long,
)

private fun readTranslationHistory(preferences: android.content.SharedPreferences): List<TranslationHistoryItem> {
    val json = runCatching { org.json.JSONArray(preferences.getString("entries", "[]")) }
        .getOrElse { org.json.JSONArray() }
    return (0 until minOf(json.length(), 100)).mapNotNull { index ->
        json.optJSONObject(index)?.let {
            TranslationHistoryItem(it.optString("wordId"), it.optString("original"), it.optString("translationId"),
                it.optString("language"), it.optString("translated"), it.optLong("date"))
        }
    }
}

private fun writeTranslationHistory(preferences: android.content.SharedPreferences, history: List<TranslationHistoryItem>) {
    val json = org.json.JSONArray()
    history.forEach { entry ->
        json.put(org.json.JSONObject().put("wordId", entry.wordId).put("original", entry.original)
            .put("translationId", entry.translationId).put("language", entry.language)
            .put("translated", entry.translated).put("date", entry.date))
    }
    preferences.edit().putString("entries", json.toString()).apply()
}

@Composable
private fun TranslationHistoryForm(vm: LexiconViewModel, ink: Color) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("translation_history", android.content.Context.MODE_PRIVATE) }
    var history by remember { mutableStateOf(readTranslationHistory(preferences)) }
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = history.filter { entry ->
        listOf(entry.original, entry.language, entry.translated).any { it.contains(query.trim(), ignoreCase = true) }
    }
    val dateFormat = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(query, { query = it }, label = { Text("Search translations") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        if (filtered.isEmpty()) ChildParagraph(if (history.isEmpty()) "No translations yet." else "No matching translations.", ink)
        filtered.groupBy { dateFormat.format(java.util.Date(it.date)) }.forEach { (day, items) ->
            Text(day, color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
            items.forEach { item ->
                Column {
                    SelectionContainer { ChildParagraph(item.original + " → " + item.translated + " · " + item.language, ink) }
                    Row {
                        TextButton(onClick = {
                            vm.resolveWord(item.wordId)?.let { entry ->
                                vm.openChild(ChildPage(ChildKind.TRANSLATION, item.translationId), entry)
                            }
                        }) { Text("Open") }
                        TextButton(onClick = {
                            history = history.filterNot { it == item }
                            writeTranslationHistory(preferences, history)
                        }) { Text("Remove from history") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedTextCompanion(vm: LexiconViewModel, initialText: String, ink: Color, shared: Boolean) {
    val clipboard = LocalClipboardManager.current
    var selection by rememberSaveable { mutableStateOf(initialText) }
    var lookup by rememberSaveable { mutableStateOf(false) }
    val term = selection.trim()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(selection, { selection = it.take(4096); lookup = false },
            label = { Text(if (shared) "Shared text or link" else "Selected text") }, modifier = Modifier.fillMaxWidth(), maxLines = 8)
        TextButton(onClick = {
            clipboard.getText()?.text?.take(4096)?.let { selection = it; lookup = false }
        }) { Text("Paste selection") }
        Button(enabled = term.isNotEmpty(), onClick = {
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = term))
        }) { Text("Find word translations") }
        OutlinedButton(enabled = term.isNotEmpty(), onClick = { lookup = true }) { Text("Definitions and synonyms") }
        if (lookup) {
            val matches = remember(term) { vm.translationEntries(term) }
            if (matches.isEmpty()) ChildParagraph("No exact offline dictionary entry for this selection.", ink)
            matches.forEach { entry ->
                ChildParagraph(entry.word + " · " + entry.language, ink)
                entry.definitions.forEach { ChildParagraph(it, ink) }
                if (entry.synonyms.isNotEmpty()) ChildParagraph("Synonyms: " + entry.synonyms.joinToString(", "), ink)
                TextButton(onClick = { vm.pronounce(entry.word, entry.language) }) { Text("Pronounce") }
            }
        }
        TextButton(enabled = term.isNotEmpty(), onClick = {
            vm.addNote(NoteCategory.WORD_NOTE, term.take(72), term)
            vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
        }) { Text("Save selection as a note") }
    }
}

@Composable
private fun WritingDraftForm(vm: LexiconViewModel, ink: Color, initial: String) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf(initial) }
    var undo by remember { mutableStateOf(listOf<String>()) }
    var redo by remember { mutableStateOf(listOf<String>()) }
    val count = remember(body) { body.splitToSequence(Regex("\\s+")).count { it.isNotBlank() } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(title, { title = it.take(160) }, label = { Text("Title") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        OutlinedTextField(body, {
            if (it.length <= 16_000) { undo = (undo + body).takeLast(24); redo = emptyList(); body = it }
        }, label = { Text("Draft") }, minLines = 8, maxLines = 20, modifier = Modifier.fillMaxWidth())
        ChildParagraph("$count words", ink)
        Row {
            TextButton(enabled = undo.isNotEmpty(), onClick = {
                redo = redo + body
                body = undo.last()
                undo = undo.dropLast(1)
            }) { Text("Undo") }
            TextButton(enabled = redo.isNotEmpty(), onClick = {
                undo = undo + body
                body = redo.last()
                redo = redo.dropLast(1)
            }) { Text("Redo") }
        }
        Button(enabled = body.isNotBlank(), onClick = {
            vm.addNote(NoteCategory.PERSONAL, title.trim().ifEmpty { "Untitled draft" }, body)
            vm.uiState.value.notes.firstOrNull()?.let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
        }) { Text("Save to Notes") }
        TextButton(enabled = body.isNotBlank(), onClick = {
            vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, body, index = 1))
        }) { Text("Review tone") }
    }
}

@Composable
private fun WritingRevisionForm(vm: LexiconViewModel, page: ChildPage, ink: Color) {
    var original by rememberSaveable { mutableStateOf(page.key) }
    var suggestion by rememberSaveable { mutableStateOf<String?>(null) }
    var friendly by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChildParagraph(when (page.index) {
            1 -> "Preview a few offline English tone changes."
            2 -> "Check spacing and common punctuation spacing."
            else -> "Preview simpler versions of common English phrases."
        }, ink)
        OutlinedTextField(original, { original = it.take(16_000); suggestion = null },
            label = { Text("Original") }, minLines = 5, maxLines = 15, modifier = Modifier.fillMaxWidth())
        if (page.index == 1) {
            OutlinedButton(onClick = { friendly = !friendly; suggestion = null }) {
                Text(if (friendly) "Tone: conversational" else "Tone: formal")
            }
        }
        Button(enabled = original.isNotBlank(), onClick = { suggestion = reviseDraft(original, page.index, friendly) }) {
            Text("Preview changes")
        }
        suggestion?.let { revision ->
            if (revision == original) ChildParagraph("No changes suggested by the offline rules.", ink)
            else {
                Text("Suggested version", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
                SelectionContainer { ChildParagraph(revision, ink) }
                TextButton(onClick = { clipboard.setText(AnnotatedString(revision)) }) { Text("Copy suggestion") }
                Button(onClick = { vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR, revision)) }) { Text("Open as draft") }
            }
        }
    }
}

private fun reviseDraft(text: String, mode: Int, friendly: Boolean): String {
    val phrases = when {
        mode == 3 -> listOf("in order to" to "to", "at this point in time" to "now", "due to the fact that" to "because")
        mode != 1 -> emptyList()
        friendly -> listOf("approximately" to "about", "purchase" to "buy", "assist" to "help")
        else -> listOf("can't" to "cannot", "don't" to "do not")
    }
    var revision = text
    phrases.forEach { (original, replacement) ->
        revision = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(original) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
            .replace(revision) { match ->
                if (match.value.all { !it.isLetter() || it.isUpperCase() }) replacement.uppercase()
                else if (match.value.first().isUpperCase()) replacement.replaceFirstChar { it.titlecase() }
                else replacement
            }
    }
    return if (mode == 2) revision.replace(Regex(" {2,}"), " ")
        .replace(Regex(" +([,;!?])"), "$1").lines().joinToString("\n") { it.trimEnd() } else revision
}

@Composable
private fun GuidedWritingForm(vm: LexiconViewModel, mode: Int, ink: Color) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var original by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable { mutableStateOf("") }
    val prompt = when (mode) {
        4 -> "Acknowledge the message, answer its main question, and state a clear next step."
        5 -> "Start with one clear thought. Read it aloud to check how it sounds."
        else -> "Where does the scene take place? What does your character want, and what stands in their way?"
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mode == 4) {
            OutlinedTextField(original, { original = it.take(16_000) }, label = { Text("Incoming email") },
                minLines = 3, maxLines = 10, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { original = clipboard.getText()?.text?.take(16_000) ?: original }) { Text("Paste email") }
        }
        ChildParagraph(prompt, ink)
        OutlinedTextField(draft, { draft = it.take(16_000) },
            label = { Text(if (mode == 4) "Reply" else if (mode == 5) "Message or caption" else "Scene draft") },
            minLines = 6, maxLines = 16, modifier = Modifier.fillMaxWidth())
        Button(enabled = draft.isNotBlank(), onClick = { vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR, draft)) }) {
            Text("Continue in Draft Editor")
        }
        TextButton(enabled = draft.isNotBlank(), onClick = {
            vm.openChild(ChildPage(ChildKind.WRITING_STUDIO, draft, index = 1))
        }) { Text("Review tone") }
        TextButton(enabled = draft.isNotBlank(), onClick = { clipboard.setText(AnnotatedString(draft)) }) { Text("Copy draft") }
        if (mode != 6) {
            TextButton(enabled = draft.isNotBlank(), onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, draft)
                }
                context.startActivity(Intent.createChooser(intent, "Share draft"))
            }) { Text("Share draft") }
        }
    }
}

@Composable
private fun ReadingLibraryForm(vm: LexiconViewModel, route: ChildPage, ink: Color) {
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("reader_library", android.content.Context.MODE_PRIVATE) }
    val root = remember(context) { java.io.File(context.filesDir, "reading_library") }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var index by rememberSaveable(route.key) { mutableStateOf(store.getInt(route.key + ":page", 0)) }
    var largeType by remember { mutableStateOf(store.getBoolean("largeType", false)) }
    val openLineSpacing = store.getBoolean("openLineSpacing", false)
    var confirmRemoval by remember { mutableStateOf(false) }
    var savedSections by remember(route.key) { mutableStateOf(store.getStringSet(route.key + ":marks", emptySet()).orEmpty().toSet()) }
    val id = route.key.takeIf { it.matches(Regex("[0-9a-f-]{36}")) }
    val title = id?.let { store.getString(it + ":title", null) }
    val sections = remember(id) {
        id?.let { key ->
            runCatching { java.io.File(root, key).readText().lineSequence()
                .flatMap { it.chunked(1800).asSequence() }.filter { it.isNotBlank() }.toList() }.getOrNull()
        }.orEmpty()
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        message = ""
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = context.contentResolver
                    val label = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    } ?: "Imported text"
                    val content = resolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val size = input.read(buffer)
                            if (size < 0) break
                            require(output.size() + size <= 262_144)
                            output.write(buffer, 0, size)
                        }
                        Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(output.toByteArray())).toString()
                    } ?: throw java.io.IOException("File unavailable")
                    require(content.isNotBlank() && '\u0000' !in content)
                    val key = java.util.UUID.randomUUID().toString()
                    root.mkdirs()
                    val file = android.util.AtomicFile(java.io.File(root, key))
                    val output = file.startWrite()
                    try { output.write(content.removePrefix("\uFEFF").toByteArray()); file.finishWrite(output) }
                    catch (issue: java.io.IOException) { file.failWrite(output); throw issue }
                    key to label
                }
            }
            busy = false
            imported.onSuccess { (key, label) ->
                val ids = store.getStringSet("books", emptySet()).orEmpty() + key
                store.edit().putStringSet("books", ids).putString(key + ":title", label).apply()
                vm.openChild(ChildPage(ChildKind.READING_LIBRARY, key, 2))
            }.onFailure { message = "Choose a readable UTF-8 text file up to 256 KB." }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (route.index) {
            0 -> {
                Button(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, index = 1)) }) { Text("Import a document") }
                val books = store.getStringSet("books", emptySet()).orEmpty()
                    .mapNotNull { key -> store.getString(key + ":title", null)?.let { key to it } }
                    .sortedBy { it.second.lowercase() }
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, index = 5)) }) { Text("Parallel reading") }
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, index = 7)) }) { Text("Reading preferences") }
                if (books.isEmpty()) ChildParagraph("Your shelf is empty. Import a plain-text book or document.", ink)
                books.forEach { (key, name) ->
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, key, 2)) },
                        modifier = Modifier.fillMaxWidth()) { Text(name) }
                }
            }
            1 -> {
                ChildParagraph("UTF-8 plain-text files up to 256 KB are kept in your offline library.", ink)
                Button(enabled = !busy, onClick = { picker.launch(arrayOf("text/plain")) }) { Text("Choose a text file") }
                if (busy) ChildParagraph("Importing…", ink)
                if (message.isNotEmpty()) ChildParagraph(message, ink)
            }
            else -> if (id == null || title == null || sections.isEmpty()) {
                ChildParagraph("This document could not be opened.", ink)
            } else {
                val position = index.coerceIn(sections.indices)
                fun move(to: Int) {
                    index = to
                    store.edit().putInt(id + ":page", to).apply()
                }
                Text(title, color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
                ChildParagraph("Section ${position + 1} of ${sections.size}", ink)
                if (route.index == 6) {
                    BookPassageNotes(vm, id, title, sections, store, ink)
                } else if (route.index == 2) {
                    Button(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, 3)) }) { Text("Continue reading") }
                    TextButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, 6)) }) { Text("Highlights and notes") }
                    TextButton(onClick = { confirmRemoval = true }) { Text("Remove from library") }
                    if (message.isNotEmpty()) ChildParagraph(message, ink)
                    if (savedSections.isNotEmpty()) Text("Bookmarks", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
                    savedSections.mapNotNull(String::toIntOrNull).filter { it in sections.indices }.sorted().forEach { mark ->
                        TextButton(onClick = { move(mark); vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, 3)) }) {
                            Text("Section ${mark + 1}")
                        }
                    }
                } else {
                    Row {
                        TextButton(enabled = position > 0, onClick = { move(position - 1) }) { Text("Previous") }
                        TextButton(enabled = position < sections.lastIndex, onClick = { move(position + 1) }) { Text("Next") }
                        TextButton(onClick = { largeType = !largeType; store.edit().putBoolean("largeType", largeType).apply() }) { Text(if (largeType) "Smaller text" else "Larger text") }
                    }
                    SelectionContainer {
                        Text(sections[position], color = ink, fontFamily = LongFontFamily,
                            fontSize = if (largeType) 23.sp else 17.sp,
                            lineHeight = ((if (largeType) 34 else 27) + if (openLineSpacing) 6 else 0).sp)
                    }
                    TextButton(onClick = {
                        val key = position.toString()
                        savedSections = if (key in savedSections) savedSections - key else savedSections + key
                        store.edit().putStringSet(id + ":marks", savedSections).apply()
                    }) { Text(if (position.toString() in savedSections) "Remove bookmark" else "Bookmark section") }
                    TextButton(onClick = { vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, 6)) }) { Text("Highlights and notes") }
                    TextButton(onClick = {
                        vm.openChild(ChildPage(ChildKind.READING_LIBRARY, sections[position], index = 4))
                    }) { Text("Explore this passage") }
                    TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 5)) }) {
                        Text("Look up selected text")
                    }
                }
            }
        }
    }
    if (confirmRemoval && id != null) {
        AlertDialog(
            onDismissRequest = { confirmRemoval = false },
            title = { Text("Remove this document?") },
            text = { Text("The imported copy, reading position, and bookmarks will be removed from Lexora.") },
            dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemoval = false
                    val file = java.io.File(root, id)
                    if (file.exists() && !file.delete()) {
                        message = "The imported copy could not be removed."
                    } else {
                        val ids = store.getStringSet("books", emptySet()).orEmpty() - id
                        store.edit().putStringSet("books", ids)
                            .remove(id + ":title").remove(id + ":page").remove(id + ":marks").remove(id + ":readingNotes").apply()
                        vm.navigateBack()
                    }
                }) { Text("Remove") }
            },
        )
    }
}

@Composable
private fun PassageForm(vm: LexiconViewModel, initial: String, ink: Color) {
    val clipboard = LocalClipboardManager.current
    var passage by rememberSaveable { mutableStateOf(initial) }
    var submitted by rememberSaveable { mutableStateOf("") }
    val terms = remember(submitted) {
        Regex("[\\p{L}][\\p{L}\\p{M}'’\\-]*").findAll(submitted).map { it.value }
            .filter { it.length >= 4 }.distinctBy { it.lowercase() }.take(16)
            .mapNotNull { word ->
                vm.translationEntries(word).firstOrNull { it.definitions.isNotEmpty() }
            }.toList()
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChildParagraph("Find recorded meanings for words in a passage.", ink)
        OutlinedTextField(passage, { passage = it.take(4096); submitted = "" }, label = { Text("Passage") },
            minLines = 4, maxLines = 12, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = { clipboard.getText()?.text?.let { passage = it.take(4096); submitted = "" } }) {
            Text("Paste passage")
        }
        Button(onClick = { submitted = passage.trim() }, enabled = passage.isNotBlank()) { Text("Find word meanings") }
        if (submitted.isNotEmpty() && terms.isEmpty()) ChildParagraph("No offline entries found for these words.", ink)
        terms.forEach { entry ->
            Text(entry.word, color = ink, fontFamily = DisplayFontFamily, fontSize = 17.sp)
            ChildParagraph(entry.definitions.first(), ink)
            TextButton(onClick = { vm.openWord(entry) }) { Text("Open word entry") }
        }
    }
}

@Composable
private fun ParallelReadingForm(vm: LexiconViewModel, ink: Color) {
    val clipboard = LocalClipboardManager.current
    var original by rememberSaveable { mutableStateOf("") }
    var translation by rememberSaveable { mutableStateOf("") }
    var reading by rememberSaveable { mutableStateOf(false) }
    var index by rememberSaveable { mutableStateOf(0) }
    val source = original.lineSequence().filter { it.isNotBlank() }.toList()
    val target = translation.lineSequence().filter { it.isNotBlank() }.toList()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!reading) {
            ChildParagraph("Paste two versions of a text. Put matching paragraphs on matching lines.", ink)
            OutlinedTextField(original, { original = it.take(16_000) }, label = { Text("Original") },
                minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { original = clipboard.getText()?.text?.take(16_000) ?: original }) { Text("Paste original") }
            OutlinedTextField(translation, { translation = it.take(16_000) }, label = { Text("Translation") },
                minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { translation = clipboard.getText()?.text?.take(16_000) ?: translation }) { Text("Paste translation") }
            Button(enabled = source.isNotEmpty() && source.size == target.size, onClick = { index = 0; reading = true }) {
                Text("Read in parallel")
            }
            if (source.isNotEmpty() && target.isNotEmpty() && source.size != target.size) {
                ChildParagraph("The two versions need the same number of paragraphs.", ink)
            }
        } else if (index in source.indices && index in target.indices) {
            ChildParagraph("Paragraph ${index + 1} of ${source.size}", ink)
            Text("Original", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
            SelectionContainer { ChildParagraph(source[index], ink) }
            Text("Translation", color = ink, fontFamily = DisplayFontFamily, fontSize = 18.sp)
            SelectionContainer { ChildParagraph(target[index], ink) }
            Row {
                TextButton(enabled = index > 0, onClick = { index-- }) { Text("Previous") }
                TextButton(enabled = index < source.lastIndex, onClick = { index++ }) { Text("Next") }
                TextButton(onClick = { reading = false }) { Text("Edit texts") }
            }
            TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, index = 5)) }) {
                Text("Look up selected text")
            }
        }
    }
}

@Composable
private fun ReaderPreferencesForm(ink: Color) {
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("reader_library", android.content.Context.MODE_PRIVATE) }
    var large by remember { mutableStateOf(store.getBoolean("largeType", false)) }
    var spacious by remember { mutableStateOf(store.getBoolean("openLineSpacing", false)) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = {
            large = !large
            store.edit().putBoolean("largeType", large).apply()
        }) { Text(if (large) "Text size: Large" else "Text size: Standard") }
        OutlinedButton(onClick = {
            spacious = !spacious
            store.edit().putBoolean("openLineSpacing", spacious).apply()
        }) { Text(if (spacious) "Line spacing: Spacious" else "Line spacing: Standard") }
        Text("The lane wound quietly towards the river.", color = ink, fontFamily = LongFontFamily,
            fontSize = if (large) 23.sp else 17.sp, lineHeight = ((if (large) 34 else 27) + if (spacious) 6 else 0).sp)
    }
}

@Composable
private fun BookPassageNotes(vm: LexiconViewModel, id: String, title: String, sections: List<String>,
                             store: android.content.SharedPreferences, ink: Color) {
    val key = id + ":readingNotes"
    var notes by remember(id) {
        val json = runCatching { org.json.JSONObject(store.getString(key, "{}")) }.getOrElse { org.json.JSONObject() }
        mutableStateOf(json.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to json.optString(k) } }.toMap())
    }
    val marks = store.getStringSet(id + ":marks", emptySet()).orEmpty().mapNotNull(String::toIntOrNull)
    val current = store.getInt(id + ":page", 0).coerceIn(sections.indices)
    val positions = (marks + notes.keys + current).distinct().filter { it in sections.indices }.sorted()
    var editing by rememberSaveable { mutableStateOf(current) }
    var draft by rememberSaveable { mutableStateOf(notes[current].orEmpty()) }
    fun save(replacement: Map<Int, String>) {
        notes = replacement
        val json = org.json.JSONObject()
        notes.forEach { (position, note) -> json.put(position.toString(), note) }
        store.edit().putString(key, json.toString()).apply()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChildParagraph("Notes and bookmarked sections · " + title, ink)
        positions.forEach { section ->
            TextButton(onClick = { editing = section; draft = notes[section].orEmpty() }) {
                Text("Section ${section + 1}" + if (section == editing) " · editing" else "")
            }
            if (section == editing) {
                SelectionContainer { ChildParagraph(sections[section], ink) }
                OutlinedTextField(draft, { draft = it.take(4096) }, label = { Text("Reading note") },
                    minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
                Button(enabled = draft.isNotBlank(), onClick = { save(notes + (section to draft.trim())) }) { Text("Save note") }
                if (section in notes) TextButton(onClick = { save(notes - section); draft = "" }) { Text("Remove note") }
                TextButton(onClick = {
                    store.edit().putInt(id + ":page", section).apply()
                    vm.openChild(ChildPage(ChildKind.READING_LIBRARY, id, index = 3))
                }) { Text("Read this section") }
            }
        }
    }
}
