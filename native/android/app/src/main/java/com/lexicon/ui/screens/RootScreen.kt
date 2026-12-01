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
        if (page.kind == ChildKind.LANGUAGE && page.index >= 0 && catalogLanguage != null) vm.catalogWords(page.key, page.index, 100) else emptyList()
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
        ChildKind.COLLECTION -> when (page.index) {
            1 -> "Personal Collections"
            2 -> "Create & Edit Collection"
            3 -> "Collection Detail"
            else -> page.key
        }
        ChildKind.IDIOM -> if (page.key.isEmpty()) "Phrase & Idiom Explorer" else idiom?.phrase ?: "Idiom"
        ChildKind.IDIOM_PASSAGE -> if (page.index == 0) "Meaning" else "Usage example"
        ChildKind.WORD_SECTION -> page.key
        ChildKind.WORD_PASSAGE -> page.key + " · " + (page.index + 1)
        ChildKind.NOTE -> note?.title ?: "Note"
        ChildKind.NOTE_EDITOR -> "Edit note"
        ChildKind.NEW_NOTE -> "New note"
        ChildKind.NEW_STUDY_LIST -> "New study list"
        ChildKind.NEW_TEMPLATE -> "New template"
        ChildKind.WORD_ACTIONS -> when (page.index) {
            1 -> "Pronunciation Studio"
            2 -> "Word Builder"
            3 -> "Word Relationships"
            4 -> "Etymology Journey"
            5 -> "Usage & Context"
            else -> "Keep this word"
        }
        ChildKind.ADD_TO_STUDY -> "Choose a study list"
        ChildKind.EDIT_STUDY_LIST -> "Edit study list"
        ChildKind.EDIT_TEMPLATE -> "Edit template"
        ChildKind.STUDY_LIST -> when (page.index) {
            1 -> "Learning Goals"
            2 -> "Learning Progress"
            3 -> "Personal Study Plan"
            else -> list?.title ?: "Study list"
        }
        ChildKind.PRACTICE -> if (page.index == 1) "Review Session" else "Flashcards & Practice"
        ChildKind.TEMPLATE -> template?.title ?: "Template"
        ChildKind.TEMPLATE_DRAFT -> "Write from template"
        ChildKind.HISTORY -> if (page.index == 1) "Activity History" else "Search history"
        ChildKind.SETTINGS -> settingsPageNames.getOrElse(page.index) { "Settings" }
        ChildKind.ONBOARDING -> when (page.index) {
            1 -> "Native Language"
            2 -> "Language Selection"
            3 -> "Personalisation"
            4 -> "Text Selection"
            5 -> "Profile"
            else -> "Welcome to Lexora"
        }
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
        ChildKind.LANGUAGES -> when (page.index) {
            1 -> "Language Pair Manager"
            2 -> "Offline Packs"
            else -> "Language Explorer"
        }
        ChildKind.LANGUAGE -> if (page.index < 0) "Offline Pack Detail" else catalogLanguage?.name ?: entries.firstOrNull { it.second.code == page.key }?.second?.language ?: "Language"
        ChildKind.SOURCES -> "Word sources"
    }
    val subtitle = when (page.kind) {
        ChildKind.WORD_SECTION, ChildKind.WORD_PASSAGE, ChildKind.TRANSLATION, ChildKind.WORD_ACTIONS, ChildKind.ADD_TO_STUDY, ChildKind.SOURCES -> word.word
        ChildKind.NOTE -> note?.category?.label.orEmpty()
        ChildKind.STUDY_LIST, ChildKind.PRACTICE, ChildKind.EDIT_STUDY_LIST -> list?.let { it.completedWords.toString() + " of " + it.totalWords + " learned" }.orEmpty()
        ChildKind.TEMPLATE -> template?.category?.label.orEmpty()
        ChildKind.HISTORY -> "Return to words you have discovered."
        ChildKind.SETTINGS, ChildKind.ONBOARDING -> ""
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
        ChildKind.WORD_ACTIONS -> when (page.index) {
            1 -> "ill_note_lantern"
            2 -> "ill_builder_tile"
            4 -> "ill_exp_etymology"
            5 -> "ill_exp_examples"
            else -> "ill_hero_books"
        }
        ChildKind.NEW_STUDY_LIST, ChildKind.ADD_TO_STUDY -> "ill_hero_books"
        ChildKind.COLLECTION -> if (page.key == "Favorites") "ill_col_favorites" else "ill_col_bookmarks"
        ChildKind.WORD_SECTION, ChildKind.WORD_PASSAGE -> if (page.key == "Etymology") "ill_books_daisies" else "ill_hero_bridge"
        ChildKind.IDIOM, ChildKind.IDIOM_PASSAGE -> "ill_hero_bridge"
        ChildKind.READING_LIBRARY -> when (page.index) {
            4 -> "ill_exp_examples"
            5 -> "ill_hero_bridge"
            6 -> "ill_col_notes"
            7 -> "ill_teacup_books"
            else -> "ill_hero_books"
        }
        ChildKind.WRITING_STUDIO -> when (page.index) {
            2 -> "ill_tpl_exam"
            6 -> "ill_hero_cottage"
            else -> "ill_hero_notes"
        }
        ChildKind.DRAFT_EDITOR -> "ill_tpl_write"
        ChildKind.CONVERSATION -> if (page.index == 1) "ill_note_lantern" else "ill_hero_bridge"
        ChildKind.TRANSLATION_STUDIO -> when (page.index) {
            1, 2 -> "ill_open_book_meadow"
            3 -> "ill_hero_books"
            4 -> "ill_thumb_lavender"
            else -> "ill_hero_notes"
        }
        ChildKind.TRANSLATION, ChildKind.LANGUAGES, ChildKind.LANGUAGE, ChildKind.SOURCES -> "ill_hero_books"
        else -> "ill_hero_cottage"
    }
    val ink = if (state.isDark) DarkForeground else DeepForest
    val accent = if (state.isDark) DarkAccent else BrandGreen
    val card = if (state.isDark) DarkCard.copy(alpha = .55f) else Color(0xFFFFF8EA).copy(alpha = .36f)
    val rule = if (state.isDark) DarkChipBorder else OldWoodGold.copy(alpha = .32f)
    var draft by rememberSaveable { mutableStateOf(if (page.kind == ChildKind.TRANSLATION_STUDIO) page.key else "") }
    var submitted by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val pairPreferences = context.getSharedPreferences("language_pair", android.content.Context.MODE_PRIVATE)
    val preferredTarget = pairPreferences.getString("target", null)
    val preferredSource = pairPreferences.getString("sourceName", null)
    val matches = remember(submitted, state.catalogInfo, preferredSource, preferredTarget) {
        if (page.kind != ChildKind.TRANSLATION_STUDIO || submitted.isEmpty()) emptyList() else vm.translationEntries(submitted)
            .flatMap { entry -> vm.translationsFor(entry).map { entry to it } }
            .sortedByDescending { (if (it.second.code == preferredTarget) 2 else 0) + (if (it.first.language == preferredSource) 1 else 0) }
    }
    var languageQuery by rememberSaveable { mutableStateOf("") }
    var phraseQuery by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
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
            ChildKind.COLLECTION -> if (page.index > 0) {
                item { PersonalCollections(vm, page, ink) }
            } else {
                item { row("Personal collections", "Create a named shelf", true) { vm.openChild(ChildPage(ChildKind.COLLECTION, index = 1)) } }
                val ids = if (page.key == "Favorites") state.favoriteWordIds else state.savedWordIds
                if (ids.isEmpty()) item { ChildParagraph("Your collection is empty. Save words from their profiles.", ink) }
                ids.forEach { id -> item {
                    val entry = vm.resolveWord(id)
                    if (entry != null) row(entry.word, entry.definitions.firstOrNull(), true) { vm.openWord(entry) }
                } }
            }
            ChildKind.IDIOM -> {
                if (page.key.isEmpty()) {
                    item {
                        OutlinedTextField(phraseQuery, { phraseQuery = it }, label = { Text("Search phrases and idioms") },
                            singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp))
                    }
                    val query = phraseQuery.trim()
                    val phrases = LexiconData.idiomsAndPhrases.filter {
                        listOf(it.phrase, it.kind, it.meaning).any { text -> text.contains(query, ignoreCase = true) }
                    }
                    if (phrases.isEmpty()) item { ChildParagraph("No matching phrases.", ink) }
                    phrases.forEach { phrase -> item {
                        row(phrase.phrase, phrase.kind, true) { vm.openChild(ChildPage(ChildKind.IDIOM, phrase.id)) }
                    } }
                } else if (idiom == null) item { ChildParagraph("This phrase is unavailable.", ink) }
                else {
                    item { ChildParagraph(idiom.kind + " · English", ink) }
                    item { row("Hear this phrase", null, false) { vm.pronounce(idiom.phrase) } }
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
            ChildKind.WORD_ACTIONS -> if (page.index == 2) {
                item { WordBuilderForm(vm, word.word, ink) }
            } else if (page.index == 3) {
                listOf("Synonyms" to word.synonyms, "Antonyms" to word.antonyms, "Related words" to word.relatedWords)
                    .filter { it.second.isNotEmpty() }.forEach { (section, terms) ->
                        item { ChildParagraph(section, accent) }
                        terms.forEach { term -> item { row(term, "Look up word", true) { vm.lookupSelectedText(term) } } }
                    }
                if (word.synonyms.isEmpty() && word.antonyms.isEmpty() && word.relatedWords.isEmpty()) {
                    item { ChildParagraph("No word relationships are recorded in this entry.", ink) }
                }
            } else if (page.index == 4) {
                item { ChildParagraph(word.etymology.ifBlank { "No origin is recorded for this entry." }, ink) }
                if (sources.isNotEmpty()) item { row("Word sources", null, true) { vm.openChild(ChildPage(ChildKind.SOURCES), word) } }
            } else if (page.index == 5) {
                if (word.examples.isEmpty()) item { ChildParagraph("No usage examples are recorded for this entry.", ink) }
                word.examples.forEach { example ->
                    item { ChildParagraph(example, ink) }
                    item { row("Explore this example", null, true) {
                        vm.openChild(ChildPage(ChildKind.READING_LIBRARY, example.take(4096), 4))
                    } }
                }
            } else if (page.index == 1) {
                item { ChildParagraph(word.word, ink) }
                if (word.phonetic.isNotBlank()) item { ChildParagraph(word.phonetic, ink) }
                item { row("Play pronunciation", word.language, false) { vm.pronounce(word.word, word.language) } }
                item { row("Play slowly", word.language, false) { vm.pronounce(word.word, word.language, slow = true) } }
            } else {
                item { ChildParagraph(word.definitions.firstOrNull().orEmpty(), ink) }
                item { row("Pronunciation Studio", "Listen at two speeds", true) {
                    vm.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 1), word)
                } }
                item { row("Word Builder", null, true) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 2), word) } }
                item { row("Word Relationships", null, true) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 3), word) } }
                item { row("Etymology Journey", null, true) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 4), word) } }
                item { row("Usage & Context", null, true) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS, index = 5), word) } }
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
            ChildKind.STUDY_LIST -> if (page.index in 1..3) {
                item { LearningTools(vm, page.index, ink) }
            } else {
                if (list == null) item { ChildParagraph("This study list no longer exists.", ink) }
                else {
                    if (list.completedWords < list.wordIds.size) item {
                        row("Continue practice", list.percentComplete.toString() + "% complete", true) { vm.openChild(ChildPage(ChildKind.PRACTICE, list.id)) }
                    }
                    item { row("Review all words", null, true) { vm.openChild(ChildPage(ChildKind.PRACTICE, list.id, 1)) } }
                    item { row("Learning goals", null, true) { vm.openChild(ChildPage(ChildKind.STUDY_LIST, index = 1)) } }
                    item { row("Learning progress", null, true) { vm.openChild(ChildPage(ChildKind.STUDY_LIST, index = 2)) } }
                    item { row("Personal study plan", null, true) { vm.openChild(ChildPage(ChildKind.STUDY_LIST, index = 3)) } }
                    list.wordIds.forEachIndexed { index, id -> item {
                        val entry = vm.resolveWord(id)
                        if (entry != null) row(entry.word, if (index < list.completedWords) "Learned" else "To learn", true) { vm.openWord(entry) }
                    } }
                    item { row("Edit study list", null, true) { vm.openChild(ChildPage(ChildKind.EDIT_STUDY_LIST, list.id)) } }
                    if (list.completedWords > 0) item { row("Reset progress", "Start this list again", false) { confirm = "reset" } }
                }
            }
            ChildKind.PRACTICE -> if (page.index == 1) {
                item { ReviewStudyList(vm, list?.wordIds.orEmpty(), ink) }
            } else {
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
            ChildKind.HISTORY -> if (page.index == 1) {
                item { ActivityHistoryForm(vm, ink) }
            } else {
                item { row("Full activity history", "Search, translations, and notes", true) { vm.openChild(ChildPage(ChildKind.HISTORY, index = 1)) } }
                if (state.recentSearches.isEmpty()) item { ChildParagraph("Your search history is empty.", ink) }
                state.recentSearches.forEach { term -> item { row(term, "Search again", true) { vm.lookupCategoryTerm(term) } } }
                if (state.recentSearches.isNotEmpty()) item { row("Clear search history", null, false) { confirm = "history" } }
                item { ChildParagraph("Recently viewed words", ink) }
                state.recentlyViewedIds.forEach { id -> item {
                    vm.resolveWord(id)?.let { entry -> row(entry.word, "Word profile", true) { vm.openWord(entry) } }
                } }
            }
            ChildKind.SETTINGS -> item { SettingsTools(vm, page.index, ink) }
            ChildKind.ONBOARDING -> item { WelcomeForm(vm, page.index, ink) }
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
                    val activity = context as? android.app.Activity
                    val sourceIntent = activity?.intent
                    val selectedExternally = sourceIntent?.action == Intent.ACTION_PROCESS_TEXT
                    val replaceable = selectedExternally && activity?.callingActivity != null &&
                        sourceIntent?.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true) == false
                    if (replaceable && activity != null) item {
                        row("Replace selected text", null, false) {
                            activity.setResult(android.app.Activity.RESULT_OK,
                                Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, translation.translated))
                            activity.finish()
                        }
                    }
                    if (activity != null && (selectedExternally || sourceIntent?.action == Intent.ACTION_SEND)) item {
                        row("Return to source app", null, false) { activity.finish() }
                    }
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
            ChildKind.LANGUAGES -> if (page.index == 2) {
                val info = state.catalogInfo
                item {
                    ChildParagraph(when {
                        state.catalogLoading -> "Checking bundled resources…"
                        info != null -> "${info.languages.size} languages · ${info.wordCount} dictionary entries"
                        else -> "Starter translations are available. No full offline catalog is installed."
                    }, ink)
                }
                info?.languages.orEmpty().forEach { language ->
                    item { row(language.name, "Installed · ${language.wordCount} entries", true) {
                        vm.openChild(ChildPage(ChildKind.LANGUAGE, language.code, -1))
                    } }
                }
                item {
                    TextButton(enabled = !state.catalogLoading, onClick = { vm.recheckBundledCatalog(context) }) {
                        Text("Check bundled resources again")
                    }
                }
            } else if (page.index == 1) {
                item { LanguagePairForm(state.catalogInfo?.languages?.map { it.code to it.name }.orEmpty(), ink) }
            } else {
                item { row("Language pair manager", "Choose a preferred source and destination", true) {
                    vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 1))
                } }
                item { row("Offline packs", "Check installed dictionary resources", true) { vm.openChild(ChildPage(ChildKind.LANGUAGES, index = 2)) } }
                item { row("Phrases and idioms", "Browse figurative English", true) { vm.openChild(ChildPage(ChildKind.IDIOM)) } }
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
                if (page.index < 0) {
                    val info = state.catalogInfo
                    if (catalogLanguage != null && info != null) {
                        item { ChildParagraph(catalogLanguage.name, ink) }
                        item { ChildParagraph("${catalogLanguage.wordCount} entries · ${catalogLanguage.translationCount} translations", ink) }
                        item { ChildParagraph(if (info.developmentOnly) "Development catalog with partial coverage." else "Installed in the verified offline catalog.", ink) }
                    } else {
                        val count = entries.count { it.second.code == page.key }
                        item { ChildParagraph("$count starter translations · included with Lexora", ink) }
                    }
                } else if (catalogLanguage != null) {
                    item { row("Offline pack details", null, true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, page.key, -1)) } }
                    if (catalogWords.isEmpty()) item { ChildParagraph("No entries are available on this page.", ink) }
                    else item { ChildParagraph("Entries " + (page.index + 1) + "–" + (page.index + catalogWords.size) + " of " + catalogLanguage.wordCount, ink) }
                    catalogWords.forEach { entry -> item { row(entry.word, entry.definitions.firstOrNull(), true) { vm.openWord(entry) } } }
                    if (catalogWords.isNotEmpty() && page.index.toLong() + catalogWords.size < catalogLanguage.wordCount) item {
                        row("Next page", null, true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, page.key, page.index + catalogWords.size)) }
                    }
                } else {
                item { row("Offline pack details", null, true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, page.key, -1)) } }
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
internal fun ChildParagraph(text: String, ink: Color) {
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
