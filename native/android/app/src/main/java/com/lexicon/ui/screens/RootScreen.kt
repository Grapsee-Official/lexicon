package com.lexicon.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.lexicon.data.StudioLanguage
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconData
import com.lexicon.data.NoteCategory
import com.lexicon.data.TemplateCategory
import com.lexicon.data.sectionItems
import com.lexicon.data.noteCategory
import com.lexicon.ui.components.CountrysideHeroHeader
import com.lexicon.ui.components.heritageScene
import com.lexicon.ui.components.HeritageFrontispiece
import com.lexicon.ui.components.VoiceSearchForm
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.lexicon.data.WordEntry
import kotlinx.coroutines.yield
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

    BackHandler(enabled = state.menuOpen) {
        viewModel.setSidebarOpen(false)
    }
    BackHandler(enabled = state.routeHistory.isNotEmpty()) {
        viewModel.navigateBack()
    }
    // Focused external-app handoffs (Selected Text, Share Inbox, device passage,
    // text handoff) are tasks, not browsing: hide the dock there.
    val focusedHandoff = state.childPage?.let { child ->
        (child.kind == ChildKind.TRANSLATION_STUDIO && child.index in setOf(5, 6, 9)) ||
            (child.kind == ChildKind.TRANSLATION && child.index == 2)
    } == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
    ) {
        if (!isHome && !state.quietArtwork) {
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
                ScreenRoute.MORE, ScreenRoute.EXPLORE -> NonHomeTab(
                    title = "Explore",
                    subtitle = "Paths worth discovering",
                    viewModel = viewModel,
                ) {
                    ExploreScreen(viewModel = viewModel)
                }
            }
            }
        }

        // All non-Home destinations reserve the dock's actual measured height.
        // Home owns its own dock; no duplicate navigation while scrolling.
        if (!isHome && !focusedHandoff) {
            BottomNav(viewModel = viewModel, modifier = Modifier.widthIn(max = 640.dp))
        }
        }

        if (state.menuOpen) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
                    .clickable { viewModel.setSidebarOpen(false) },
            ) {
                Box(
                    modifier = Modifier.align(Alignment.CenterStart)
                        .clickable(enabled = false) { }
                        .widthIn(max = 320.dp),
                ) {
                    com.lexicon.ui.components.LexiconSidebar(viewModel = viewModel)
                }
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
            4 -> "Keep in a Collection"
            else -> page.key
        }
        ChildKind.IDIOM -> if (page.key.isEmpty()) "Phrase & Idiom Explorer" else idiom?.phrase ?: "Idiom"
        ChildKind.IDIOM_PASSAGE -> if (page.index == 0) "Meaning" else "Usage example"
        ChildKind.WORD_SECTION -> page.key
        ChildKind.WORD_PASSAGE -> page.key + " · " + (page.index + 1)
        ChildKind.NOTE -> if (page.index == 1) "Notebook Attachment" else note?.title ?: "Note"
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
        ChildKind.PRACTICE -> if(page.index == 3) "Daily Review Desk" else if (page.index in 1..2) "Review Session" else "Flashcards & Practice"
        ChildKind.TEMPLATE -> template?.title ?: "Template"
        ChildKind.TEMPLATE_DRAFT -> "Write from template"
        ChildKind.HISTORY -> if (page.index == 1) "Activity History" else "Search history"
        ChildKind.SETTINGS -> when(page.index){16->helpArticleTitle(page.key);18->familySourceTitle(page.key);else->settingsPageNames.getOrElse(page.index){"Settings"}}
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
            8 -> "Search Within a Volume"
            else -> "Reading Library"
        }
        ChildKind.WRITING_STUDIO -> when (page.index) {
            1 -> "Rewrite & Tone"
            2 -> "Proofreading"
            3 -> "Paraphrase & Clarity"
            4 -> "Email & Professional Replies"
            5 -> "Social & Message Composer"
            6 -> "Creative Writing Desk"
            7 -> "Vocabulary Revision"
            else -> "Writing Studio"
        }
        ChildKind.DRAFT_EDITOR -> "Draft Editor"
        ChildKind.CONVERSATION -> when(page.index) { 1 -> "Live Voice Interpreter"; 2 -> "Correspondence Archive"; 3 -> "Kept Correspondence"; else -> "Conversation Translator" }
        ChildKind.TRANSLATION_STUDIO -> when (page.index) {
            1 -> "Camera Translator"
            2 -> "Scan Review"
            3 -> "Document Translation Import"
            7 -> "Bilingual Document Reader"
            8 -> "Manuscript Annotations"
            9 -> "Passage Translation"
            10 -> "Search Bilingual Manuscript"
            11 -> "Voice Search"
            4 -> "Translation History"
            5 -> "Selected Text Companion"
            6 -> "Share to Lexora"
            else -> "Translation Studio"
        }
        ChildKind.TRANSLATION -> when (page.index) {
            1 -> "Alternatives & Nuance"
            2 -> "Text Handoff"
            else -> "Translation Result"
        }
        ChildKind.LANGUAGES -> when (page.index) {
            1 -> "Language Pair Manager"
            2 -> "Offline Library & Downloads"
            3 -> "Install a catalogue"
            else -> "Language Explorer"
        }
        ChildKind.LANGUAGE -> if (page.index < 0) "Offline Pack Detail" else catalogLanguage?.name ?: LexiconData.thirtySixLanguages.firstOrNull { it.second == page.key }?.first ?: if (page.key == "en") "English" else entries.firstOrNull { it.second.code == page.key }?.second?.language ?: "Language"
        ChildKind.SOURCES -> "Word sources"
        ChildKind.PROFILE -> "Profile"
    }
    val subtitle = when (page.kind) {
        ChildKind.TRANSLATION -> if (page.index == 0 && translation != null) word.language + " → " + translation.language else word.word
        ChildKind.WORD_SECTION, ChildKind.WORD_PASSAGE, ChildKind.WORD_ACTIONS, ChildKind.ADD_TO_STUDY, ChildKind.SOURCES -> word.word
        ChildKind.NOTE -> note?.category?.label.orEmpty()
        ChildKind.STUDY_LIST, ChildKind.PRACTICE, ChildKind.EDIT_STUDY_LIST -> list?.let { it.completedWords.toString() + " of " + it.totalWords + " learned" }.orEmpty()
        ChildKind.TEMPLATE -> template?.category?.label.orEmpty()
        ChildKind.HISTORY -> "Return to words you have discovered."
        ChildKind.SETTINGS, ChildKind.ONBOARDING -> ""
        ChildKind.READING_LIBRARY -> if (page.index == 0) "Your books and documents" else ""
        ChildKind.WRITING_STUDIO, ChildKind.DRAFT_EDITOR -> "A quiet place to write"
        ChildKind.CONVERSATION -> when(page.index) { 1 -> "Speak, review, and choose an equivalent"; 2 -> "Letters kept under seal"; 3 -> "Read the saved exchange"; else -> "An exchange of words, letter by letter." }
        ChildKind.TRANSLATION_STUDIO -> when (page.index) {
            0 -> "Two languages, one quiet desk."
            3 -> "A private shelf for your manuscripts"
            7 -> "Read the original at your own pace"
            8 -> "Notes and translations for this leaf"
            9 -> "A passage in another language, on your device"
            11 -> "Speak and review your search on this device"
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
        ChildKind.NOTE -> if (page.index == 1) "ill_tpl_write" else note?.illustration ?: "ill_hero_notes"
        ChildKind.NOTE_EDITOR -> "ill_tpl_write"
        ChildKind.NEW_NOTE -> "ill_note_flowers"
        ChildKind.TEMPLATE -> template?.illustration ?: "ill_tpl_write"
        ChildKind.TEMPLATE_DRAFT -> "ill_hero_notes"
        ChildKind.EDIT_TEMPLATE -> "ill_tpl_exam"
        ChildKind.NEW_TEMPLATE -> "ill_hero_books"
        ChildKind.STUDY_LIST -> when (page.index) {
            1 -> "ill_teacup_books"
            2 -> "ill_col_favorites"
            3 -> "ill_books_daisies"
            else -> list?.thumbnail ?: "ill_books_daisies"
        }
        ChildKind.PRACTICE -> if (page.index in 1..2) "ill_tpl_exam" else "ill_col_studylist"
        ChildKind.EDIT_STUDY_LIST -> "ill_tpl_write"
        ChildKind.WORD_ACTIONS -> when (page.index) {
            1 -> "ill_note_lantern"
            2 -> "ill_builder_tile"
            4 -> "ill_exp_etymology"
            5 -> "ill_exp_examples"
            else -> "ill_hero_books"
        }
        ChildKind.NEW_STUDY_LIST -> "ill_col_studylist"
        ChildKind.ADD_TO_STUDY -> "ill_col_bookmarks"
        ChildKind.COLLECTION -> when (page.index) {
            1 -> "ill_hero_books"
            2 -> "ill_tpl_write"
            3 -> "ill_books_daisies"
            4 -> "ill_col_bookmarks"
            else -> if (page.key == "Favorites") "ill_col_favorites" else "ill_col_bookmarks"
        }
        ChildKind.WORD_SECTION, ChildKind.WORD_PASSAGE -> if (page.key == "Etymology") "ill_books_daisies" else "ill_hero_bridge"
        ChildKind.IDIOM -> if (page.key.isEmpty()) "ill_exp_idioms" else "ill_exp_phrases"
        ChildKind.IDIOM_PASSAGE -> if (page.index == 0) "ill_open_book_meadow" else "ill_exp_examples"
        ChildKind.HISTORY -> if (page.index == 1) "ill_thumb_books" else "ill_col_bookmarks"
        ChildKind.READING_LIBRARY -> when (page.index) {
            0 -> "ill_hero_books"
            1 -> "ill_tpl_write"
            2 -> "ill_books_daisies"
            3 -> "ill_open_book_meadow"
            4 -> "ill_exp_examples"
            5 -> "ill_hero_bridge"
            6 -> "ill_col_notes"
            7 -> "ill_teacup_books"
            else -> "ill_hero_cottage"
        }
        ChildKind.WRITING_STUDIO -> when (page.index) {
            0 -> "ill_hero_notes"
            1 -> "ill_tpl_write"
            2 -> "ill_tpl_exam"
            3 -> "ill_exp_examples"
            4 -> "ill_col_notes"
            5 -> "ill_thumb_lavender"
            6 -> "ill_hero_cottage"
            else -> "ill_hero_cottage"
        }
        ChildKind.DRAFT_EDITOR -> "ill_tpl_write"
        ChildKind.CONVERSATION -> if (page.index == 3) "ill_hero_notes" else if (page.index == 1) "ill_note_lantern" else "ill_hero_bridge"
        ChildKind.TRANSLATION_STUDIO -> when (page.index) {
            0 -> "ill_tpl_write"
            1 -> "ill_hero_cottage"
            2 -> "ill_exp_examples"
            3 -> "ill_hero_books"
            4 -> "ill_thumb_lavender"
            5 -> "ill_exp_etymology"
            6 -> "ill_hero_notes"
            7 -> "ill_open_book_meadow"
            8 -> "ill_col_notes"
            9 -> "ill_open_book_meadow"
            else -> "ill_hero_cottage"
        }
        ChildKind.TRANSLATION -> when (page.index) {
            0 -> "ill_open_book_meadow"
            1 -> "ill_exp_etymology"
            else -> "ill_hero_books"
        }
        ChildKind.ONBOARDING -> when (page.index) {
            0 -> "ill_hero_cottage"
            1 -> "ill_hero_books"
            2 -> "ill_open_book_meadow"
            3 -> "ill_col_favorites"
            4 -> "ill_hero_bridge"
            5 -> "ill_hero_notes"
            else -> "ill_hero_cottage"
        }
        ChildKind.LANGUAGES -> when (page.index) {
            1 -> "ill_banner_bridge"
            2 -> "ill_hero_books"
            else -> "ill_exp_languages"
        }
        ChildKind.LANGUAGE -> if (page.index < 0) "ill_thumb_books" else "ill_exp_languages"
        ChildKind.SOURCES -> "ill_exp_etymology"
        ChildKind.SETTINGS -> when (page.index) {
            0 -> "ill_hero_cottage"
            1 -> "ill_note_lantern"
            2 -> "ill_open_book_meadow"
            3 -> "ill_hero_books"
            4 -> "ill_col_notes"
            5 -> "ill_thumb_lavender"
            6 -> "ill_teacup_books"
            7 -> "ill_exp_examples"
            8 -> "ill_books_daisies"
            9 -> "ill_hero_notes"
            10 -> "ill_col_studylist"
            11 -> "ill_thumb_books"
            12 -> "ill_col_studylist"
            13 -> "ill_hero_books"
            14 -> "ill_tpl_write"
            15 -> "ill_hero_books"
            else -> "ill_hero_cottage"
        }
        else -> "ill_hero_cottage"
    }
    val ink = if (state.isDark) DarkForeground else DeepForest
    val accent = if (state.isDark) DarkAccent else BrandGreen
    val card = if (state.isDark) DarkCard.copy(alpha = .55f) else Color(0xFFFFF8EA).copy(alpha = .36f)
    val rule = if (state.isDark) DarkChipBorder else OldWoodGold.copy(alpha = .32f)
    val context = LocalContext.current
    var languageQuery by rememberSaveable { mutableStateOf("") }
    var languageEntryQuery by rememberSaveable { mutableStateOf("") }
    var languageEntryScope by rememberSaveable { mutableStateOf("Words") }
    var languageEntryLimit by rememberSaveable { mutableStateOf(50) }
    val entrySearch = remember(page.key,page.kind,languageEntryQuery,languageEntryScope,languageEntryLimit,state.catalogInfo) {
        if (page.kind == ChildKind.LANGUAGE && page.index >= 0 && catalogLanguage != null && languageEntryQuery.isNotBlank())
            vm.searchCatalogLanguage(page.key,languageEntryQuery,languageEntryScope,languageEntryLimit)
        else emptyList()
    }
    var atlasFilter by rememberSaveable { mutableStateOf("All languages") }
    var offlineAvailabilityFilter by rememberSaveable { mutableStateOf("All languages") }
    var familyFilter by rememberSaveable { mutableStateOf("All families") }
    var phraseQuery by rememberSaveable { mutableStateOf("") }
    var phraseKind by rememberSaveable { mutableStateOf("All expressions") }
    var relationshipQuery by rememberSaveable { mutableStateOf("") }
    var relationshipFilter by rememberSaveable { mutableStateOf("All relationships") }
    var usageQuery by rememberSaveable { mutableStateOf("") }
    var shelfQuery by rememberSaveable { mutableStateOf("") }
    var shelfLanguage by rememberSaveable { mutableStateOf("All languages") }
    var shelfSort by rememberSaveable { mutableStateOf("Recently saved") }
    var shelfLimit by rememberSaveable { mutableStateOf(50) }
    var shelfExportStatus by rememberSaveable { mutableStateOf("") }
    val ids = if (page.kind == ChildKind.COLLECTION && page.index == 0) (if (page.key == "Favorites") state.favoriteWordIds else state.savedWordIds).distinct() else emptyList()
    var loaded by remember(ids,state.catalogInfo) { mutableStateOf<List<WordEntry>?>(null) }
    LaunchedEffect(ids,state.catalogInfo) {
        val records = ArrayList<WordEntry>()
        ids.forEachIndexed { index,id ->
            vm.resolveWord(id)?.let(records::add)
            if (index % 16 == 15) yield()
        }
        loaded = records
    }
    val records = loaded.orEmpty()
    val languages = listOf("All languages") + records.map { it.language }.distinct().sorted()
    val actualLanguage = shelfLanguage.takeIf { it in languages } ?: "All languages"
    val query = shelfQuery.trim()
    val matches = remember(records,query,actualLanguage,shelfSort) {
        val filtered = records.filter { entry ->
            (actualLanguage == "All languages" || entry.language == actualLanguage) &&
                (entry.word.contains(query,true) || entry.definitions.any { it.contains(query,true) })
        }
        if (shelfSort == "Alphabetical") filtered.sortedWith(compareBy<WordEntry> { it.word.lowercase(java.util.Locale.ROOT) }.thenBy { it.id }) else filtered
    }
    val clipboard = LocalClipboardManager.current
    if (translation != null && page.index == 0) {
        LaunchedEffect(word.id, translation.identity) {
            recordTranslationHistory(context, TranslationHistoryItem(word.id, word.word, translation.identity,
                translation.language, translation.translated, System.currentTimeMillis(), word.language.substringBefore(" (")))
        }
    }
    var confirm by remember(page) { mutableStateOf("") }
    var removeWordId by remember(page) { mutableStateOf("") }
    val row: @Composable (String, String?, Boolean, () -> Unit) -> Unit = { heading, sub, arrow, action ->
        ChildLink(heading, sub, ink, accent, card, rule, arrow, action)
    }
    val childListState = rememberLazyListState()
    LaunchedEffect(confirm) { if (confirm.isNotEmpty()) childListState.scrollToItem(1) }
    LazyColumn(Modifier.fillMaxSize().testTag("child:" + page.kind.name), state = childListState, contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            if ((page.kind == ChildKind.READING_LIBRARY && page.index == 3) || (page.kind == ChildKind.TRANSLATION_STUDIO && page.index == 7)) {
                Column {
                    TextButton(onClick = { vm.navigateBack() }) { Text(if (page.kind == ChildKind.TRANSLATION_STUDIO) "Back to manuscripts" else "Back to book") }
                    HeritageFrontispiece(heritageScene(page), state.isDark, Modifier.fillMaxWidth().height(88.dp))
                }
            } else CountrysideHeroHeader(title, subtitle, art, state.isDark,
                onHistoryClick = { vm.openChild(if (page.kind in setOf(ChildKind.TRANSLATION_STUDIO, ChildKind.TRANSLATION)) ChildPage(ChildKind.TRANSLATION_STUDIO, index = 4) else ChildPage(ChildKind.HISTORY)) },
                onBack = { vm.navigateBack() },
                showHistory = !(page.kind == ChildKind.TRANSLATION_STUDIO && page.index == 4) && page.kind !in setOf(ChildKind.HISTORY, ChildKind.NOTE_EDITOR, ChildKind.TEMPLATE_DRAFT, ChildKind.NEW_NOTE, ChildKind.NEW_STUDY_LIST, ChildKind.NEW_TEMPLATE, ChildKind.EDIT_STUDY_LIST, ChildKind.EDIT_TEMPLATE),
                forceStacked = true, preserveComposition = true, frontispiece = heritageScene(page))
        }
        if (confirm.isNotEmpty()) item(key = "inline-confirmation") {
            if (confirm.isNotEmpty()) InlineConfirmation(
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
        when (page.kind) {
            ChildKind.COLLECTION -> if (page.index > 0) {
                item { PersonalCollections(vm, page, ink, accent, card, rule) }
            } else {
                item { row("Personal Collections", "Create a named shelf", true) { vm.openChild(ChildPage(ChildKind.COLLECTION, index = 1)) } }
                item {
                    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("THE WORDS YOU HAVE KEPT",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp)
                        OutlinedTextField(shelfQuery,{ shelfQuery = it.take(160); shelfLimit = 50; shelfExportStatus = "" },
                            label = { Text("Search words and meanings") },singleLine = true,modifier = Modifier.fillMaxWidth())
                        StudioLanguagePicker("Language",actualLanguage,languages.map { StudioLanguage(it,it) },"",ink,accent) {
                            shelfLanguage = it; shelfLimit = 50; shelfExportStatus = ""
                        }
                        StudioLanguagePicker("Order",shelfSort,listOf("Recently saved","Alphabetical").map { StudioLanguage(it,it) },"",ink,accent) {
                            shelfSort = it; shelfLimit = 50; shelfExportStatus = ""
                        }
                        if (loaded == null) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                        else {
                            ChildParagraph(matches.size.toString() + " matching entries · " + ids.size + " saved references",ink)
                            val missing = ids.size - records.size
                            if (missing > 0) ChildParagraph("$missing references cannot be read from the current dictionary. They remain saved.",ink)
                            OutlinedButton(enabled = matches.isNotEmpty(),onClick = {
                                val export = StringBuilder()
                                var tooLarge = false
                                for (entry in matches) {
                                    val line = entry.word + " · " + entry.language + "\n" + entry.definitions.joinToString("\n") + "\n\n"
                                    if (export.length + line.length > 262144) { tooLarge = true; break }
                                    export.append(line)
                                }
                                if (tooLarge) shelfExportStatus = "The selection is too large to copy. Narrow your search or language filter."
                                else {
                                    clipboard.setText(AnnotatedString(export.toString()))
                                    shelfExportStatus = "Copied " + matches.size + " entries as plain text."
                                }
                            },modifier = Modifier.fillMaxWidth()) { Text("Copy matching entries") }
                            if (shelfExportStatus.isNotBlank()) ChildParagraph(shelfExportStatus,ink)
                        }
                    }
                }
                if (loaded != null && matches.isEmpty()) item {
                    ChildParagraph(if (ids.isEmpty()) "Your collection is empty. Save words from their profiles." else "No readable entries match these filters.",ink)
                }
                matches.take(shelfLimit).forEach { entry -> item(key = "shelf-entry:" + entry.id) {
                    row(entry.word, entry.language + (entry.definitions.firstOrNull()?.let { " · " + it } ?: ""), true) { vm.openWord(entry) }
                } }
                if (matches.size > shelfLimit) item {
                    TextButton(onClick = { shelfLimit += 50 },modifier = Modifier.fillMaxWidth()) { Text("Show more entries") }
                }
            }
            ChildKind.IDIOM -> {
                if (page.key.isEmpty()) {
                    item {
                        Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("THE BOOK OF EXPRESSIONS",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                            ChildParagraph("Discover the expressions that carry more than their individual words. The current curated collection is English.",ink)
                            OutlinedTextField(phraseQuery,{ phraseQuery = it.take(160) },label = { Text("Find an expression") },singleLine = true,modifier = Modifier.fillMaxWidth())
                            StudioLanguagePicker("Kind",phraseKind,(listOf("All expressions")+LexiconData.idiomsAndPhrases.map { it.kind }.distinct().sorted()).map { StudioLanguage(it,it) },"",ink,accent) { phraseKind = it }
                        }
                    }
                    val query = phraseQuery.trim()
                    val phrases = LexiconData.idiomsAndPhrases.filter {
                        (phraseKind == "All expressions" || it.kind == phraseKind) && listOf(it.phrase,it.kind,it.meaning,it.example).any { text -> text.contains(query,ignoreCase = true) }
                    }
                    item { ChildParagraph(phrases.size.toString() + " of " + LexiconData.idiomsAndPhrases.size + " recorded English expressions",ink) }
                    if (phrases.isEmpty()) item { ChildParagraph("No matching phrases.", ink) }
                    phrases.forEach { phrase -> item {
                        row(phrase.phrase, phrase.kind + " · " + phrase.meaning, true) { vm.openChild(ChildPage(ChildKind.IDIOM, phrase.id)) }
                    } }
                } else if (idiom == null) item { ChildParagraph("This phrase is unavailable.", ink) }
                else {
                    item {
                        Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("AN EXPRESSION FROM THE LIBRARY",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp)
                            Text(idiom.phrase,color = ink,fontFamily = DisplayFontFamily,fontSize = 30.sp)
                            ChildParagraph(idiom.kind + " · English",ink)
                            Text("What it means",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                            ChildParagraph(idiom.meaning,ink)
                            Text("In a sentence",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                            ChildParagraph(idiom.example,ink)
                            Button(onClick = { vm.pronounce(idiom.phrase) },modifier = Modifier.fillMaxWidth()) { Text("Hear the expression") }
                            OutlinedButton(onClick = { vm.pronounce(idiom.phrase,"English",true) },modifier = Modifier.fillMaxWidth()) { Text("Hear slowly") }
                            ChildParagraph("Literal readings, historical origins and cross-language equivalents are not recorded for this entry. Do not infer an idiom's meaning by translating its words individually.",ink)
                        }
                    }
                    item { row("Study the meaning",null,true) { vm.openChild(ChildPage(ChildKind.IDIOM_PASSAGE,idiom.id,0)) } }
                    item { row("Study the usage example",null,true) { vm.openChild(ChildPage(ChildKind.IDIOM_PASSAGE,idiom.id,1)) } }
                    item { row("Explore the words in context","Dictionary senses, not a new interpretation",true) { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,idiom.example,4,sourceCode = "en")) } }
                    item { row("Keep in a Collection",null,true) { vm.openChild(ChildPage(ChildKind.COLLECTION,idiom.id,4,shareKind = "phrase")) } }
                    item { row("Keep the expression in Notes",null,true) {
                        vm.addNote(NoteCategory.WORD_NOTE,idiom.phrase,idiom.meaning + "\n\n" + idiom.example).let { vm.openChild(ChildPage(ChildKind.NOTE,it.id)) }
                    } }
                    item { row("Copy expression",null,false) { clipboard.setText(AnnotatedString(idiom.phrase)) } }
                    item { ChildParagraph("Other expressions in the collection",accent) }
                    LexiconData.idiomsAndPhrases.filter { it.id != idiom.id && it.kind == idiom.kind }.forEach { related -> item {
                        row(related.phrase,"Same catalogue category, not necessarily equivalent",true) { vm.openChild(ChildPage(ChildKind.IDIOM,related.id)) }
                    } }
                }
            }
            ChildKind.IDIOM_PASSAGE -> {
                if (idiom == null) item { ChildParagraph("This phrase is unavailable.", ink) }
                else {
                    val passage = if (page.index == 0) idiom.meaning else idiom.example
                    item { ChildParagraph(passage, ink) }
                    item { row("Copy passage", null, false) { clipboard.setText(AnnotatedString(passage)) } }
                    item { row("Save to notes", null, true) {
                        vm.addNote(NoteCategory.WORD_NOTE, idiom.phrase, passage).let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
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
                        vm.addNote(NoteCategory.WORD_NOTE, word.word + " — " + page.key, passage, listOf(word.id)).let { vm.openChild(ChildPage(ChildKind.NOTE, it.id)) }
                    } }
                }
            }
            ChildKind.NOTE -> {
                if (note == null) item { ChildParagraph("This note has been removed.", ink) }
                else if (page.index == 1) item { NotebookAttachmentDetail(vm,note.id,page.attachmentId,ink,accent) }
                else {
                    item { ChildParagraph(note.body.ifBlank { "This note is empty." }, ink) }
                    note.linkedWordIds.forEach { id -> item { vm.resolveWord(id)?.let { entry -> row(entry.word,"Linked vocabulary · "+entry.language,true) { vm.openWord(entry) } } ?: ChildParagraph("Unavailable linked vocabulary: "+id,ink) } }
                    note.attachments.forEach { attachment -> item(key = "note-attachment:" + attachment.id) {
                        row(attachment.name,"Attached reading text",true) { vm.openChild(ChildPage(ChildKind.NOTE,note.id,index = 1,attachmentId = attachment.id)) }
                    } }
                    item { row("Keep in a Collection",null,true) { vm.openChild(ChildPage(ChildKind.COLLECTION,note.id,4,shareKind = "note")) } }
                    item { row("Edit note", note.dateLabel, true) { vm.openChild(ChildPage(ChildKind.NOTE_EDITOR, note.id)) } }
                    item { row(if (note.bookmarked) "Remove bookmark" else "Bookmark note", null, false) { vm.toggleNoteBookmark(note.id) } }
                    item { row("Copy note", null, false) { clipboard.setText(AnnotatedString(note.body)) } }
                    if (note.body.isNotBlank()) item { row("Explore note vocabulary", "Open the selected-text companion", true) {
                        vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, note.body.take(4096).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }, 5, inputTruncated = note.body.length > 4096))
                    } }
                    item { row("Delete note", null, false) { confirm = "delete" } }
                }
            }
            ChildKind.WORD_ACTIONS -> if (page.index == 2) {
                item { WordBuilderForm(vm, word.word, ink, accent) }
            } else if (page.index == 3) {
                val groups = listOf("Synonyms" to word.synonyms,"Antonyms" to word.antonyms,"Related words" to word.relatedWords)
                item {
                    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TranslationWorkshopArtwork(TranslationMotif.meaningBranches, accent, MaterialTheme.colorScheme.surface)
                        Text("A FAMILY OF MEANINGS",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                        Text(word.word,color = ink,fontFamily = DisplayFontFamily,fontSize = 32.sp)
                        ChildParagraph(word.language + " · " + word.partOfSpeechLabel,ink)
                        word.definitions.firstOrNull()?.let { ChildParagraph(it,ink) }
                        ChildParagraph("Follow the recorded relationships outward from this entry. Related words need not be interchangeable.",ink)
                        OutlinedTextField(relationshipQuery,{ relationshipQuery = it.take(100) },label = { Text("Find a related word") },singleLine = true,modifier = Modifier.fillMaxWidth())
                        StudioLanguagePicker("Relationship",relationshipFilter,(listOf("All relationships")+groups.map { it.first }).map { StudioLanguage(it,it) },"",ink,accent) { relationshipFilter = it }
                    }
                }
                groups.filter { relationshipFilter == "All relationships" || relationshipFilter == it.first }.forEach { (heading,terms) ->
                    val matching = terms.distinct().filter { it.contains(relationshipQuery.trim(),true) }
                    item { ChildParagraph(heading + " · " + matching.size,accent) }
                    if (matching.isEmpty()) item { ChildParagraph("No matching recorded terms.",ink) }
                    matching.take(100).forEach { term -> item {
                        val matches = remember(term,word.language,state.catalogInfo) { vm.translationEntries(term,word.language).take(4) }
                        Column(Modifier.padding(horizontal = 18.dp,vertical = 6.dp),verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(term,color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                            if (matches.isEmpty()) ChildParagraph("No separate local entry for this spelling.",ink)
                            matches.forEach { candidate ->
                                ChildParagraph(candidate.partOfSpeechLabel + " · " + (candidate.definitions.firstOrNull() ?: "No definition recorded"),ink)
                                TextButton(onClick = { vm.openWord(candidate) }) { Text("Read entry") }
                            }
                            TextButton(onClick = { vm.lookupSelectedText(term) }) { Text("Search all languages") }
                        }
                    } }
                }
                item { ChildParagraph("Intensity, register and semantic distance are not scored unless supplied by the dictionary. Compare the definitions before substituting a word.",ink) }
                item { row("Return to word profile",word.word,true) { vm.openWord(word) } }
            } else if (page.index == 4) {
                item {
                    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TranslationWorkshopArtwork(TranslationMotif.originScroll, accent, MaterialTheme.colorScheme.surface)
                        Text("THROUGH THE CENTURIES",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                        Text(word.word,color = ink,fontFamily = DisplayFontFamily,fontSize = 32.sp)
                        ChildParagraph(word.language + " · " + word.partOfSpeechLabel,ink)
                        Text("The recorded origin",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
                        ChildParagraph(word.etymology.ifBlank { "No origin is recorded for this entry." },ink)
                        Text("Historical record",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                        if (word.originPeriod.isNotBlank() && word.etymology.isNotBlank()) ChildParagraph("Catalogue period: " + word.originPeriod + ". This is the entry's recorded period, not a separately verified earliest attestation.",ink)
                        else ChildParagraph("No separate dated historical milestone is recorded.",ink)
                        ChildParagraph("Language transitions are preserved in the original etymology text. Lexora does not infer dates or split a prose account into unverified milestones.",ink)
                        if (word.etymology.isNotBlank()) {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(word.etymology)) }) { Text("Copy origin account") }
                            OutlinedButton(onClick = {
                                vm.addNote(NoteCategory.WORD_NOTE,word.word + " — Etymology",word.etymology, listOf(word.id)).let { vm.openChild(ChildPage(ChildKind.NOTE,it.id)) }
                            },modifier = Modifier.fillMaxWidth()) { Text("Keep origin in Notes") }
                        }
                    }
                }
                val roots = LexiconData.morphemeRoots.filter { root -> root.derivatives.any { it.equals(word.word,true) } }
                if (roots.isNotEmpty()) {
                    item { ChildParagraph("Recorded root notebook connections",accent) }
                    roots.forEach { root -> item { row(root.root,root.meaning + " · " + root.origin,true) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS,index = 2),word) } } }
                }
                if (sources.isNotEmpty()) item { row("Word sources","Attribution for the original entry",true) { vm.openChild(ChildPage(ChildKind.SOURCES),word) } }
                else item { ChildParagraph("No separate source record is available.",ink) }
                item { row("Word Relationships",null,true) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS,index = 3),word) } }
            } else if (page.index == 5) {
                val code = if (word.language.equals("English",true)) "en" else state.catalogInfo?.languages?.firstOrNull { it.name.equals(word.language,true) }?.code
                    ?: LexiconData.thirtySixLanguages.firstOrNull { it.first.equals(word.language,true) }?.second
                item {
                    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TranslationWorkshopArtwork(TranslationMotif.fieldNotebook, accent, MaterialTheme.colorScheme.surface)
                        Text("WORDS IN THEIR HABITAT",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                        Text(word.word,color = ink,fontFamily = DisplayFontFamily,fontSize = 32.sp)
                        ChildParagraph(word.language + " · " + word.partOfSpeechLabel,ink)
                        word.definitions.forEach { ChildParagraph(it,ink) }
                        ChildParagraph("Observe the recorded examples and compare their vocabulary and sentence structure. Register and grammatical patterns are not automatically classified.",ink)
                        OutlinedTextField(usageQuery,{ usageQuery = it.take(160) },label = { Text("Find a phrase in the examples") },singleLine = true,modifier = Modifier.fillMaxWidth())
                    }
                }
                val examples = word.examples.distinct().filter { it.contains(usageQuery.trim(),true) }
                item { ChildParagraph(examples.size.toString() + " matching recorded examples",accent) }
                if (examples.isEmpty()) item { ChildParagraph("No recorded examples match. Try clearing the search.",ink) }
                examples.forEach { example -> item {
                    Column(Modifier.padding(horizontal = 18.dp,vertical = 6.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChildParagraph(example,ink)
                        TextButton(onClick = { vm.pronounce(example,word.language) }) { Text("Listen to the sentence") }
                        TextButton(onClick = { clipboard.setText(AnnotatedString(example)) }) { Text("Copy sentence") }
                        OutlinedButton(onClick = {
                            vm.openChild(ChildPage(ChildKind.READING_LIBRARY,example.take(4096),4,sourceCode = code))
                        },modifier = Modifier.fillMaxWidth()) { Text("Explore words in this example") }
                        TextButton(onClick = {
                            vm.addNote(NoteCategory.WORD_NOTE,word.word + " — Usage",example, listOf(word.id)).let { vm.openChild(ChildPage(ChildKind.NOTE,it.id)) }
                        }) { Text("Keep in Notes") }
                    }
                } }
                item { ChildParagraph("The examples are supplied by the entry. Literary, academic, professional and conversational categories require explicit source labels, which this catalog does not provide.",ink) }
                item { row("Compare related words",null,true) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS,index = 3),word) } }
                if (sources.isNotEmpty()) item { row("Word sources",null,true) { vm.openChild(ChildPage(ChildKind.SOURCES),word) } }
            } else if (page.index == 1) {
                item {
                    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val voices by vm.speechVoiceLabels.collectAsStateWithLifecycle()
                        var selectedVoice by rememberSaveable(word.id) { mutableStateOf("") }
                        var repeatCount by rememberSaveable(word.id) { mutableStateOf(1) }
                        LaunchedEffect(word.id,word.language) { vm.loadPronunciationVoices(word.language) }
                        val voiceId = selectedVoice.takeIf { id -> voices.any { it.first == id } }
                        TranslationWorkshopArtwork(TranslationMotif.bellFlower, accent, MaterialTheme.colorScheme.surface)
                        Text("THE SOUND OF WORDS",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                        Text(word.word,color = ink,fontFamily = DisplayFontFamily,fontSize = 36.sp)
                        ChildParagraph(word.language,ink)
                        Text("Recorded pronunciation",color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
                        ChildParagraph(word.phonetic.ifBlank { "No phonetic transcription recorded." },ink)
                        ChildParagraph("Syllable boundaries are shown only if supplied in the entry; Lexora does not guess them.",ink)
                        Text("Device voice",color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
                        OutlinedButton(onClick = { selectedVoice = "" },modifier = Modifier.fillMaxWidth()) { Text(if (voiceId == null) "✓ Automatic voice" else "Automatic voice") }
                        voices.forEach { (id,label) ->
                            OutlinedButton(onClick = { selectedVoice = id },modifier = Modifier.fillMaxWidth()) { Text((if (voiceId == id) "✓ " else "") + label) }
                        }
                        if (voices.isEmpty()) ChildParagraph("No matching voice is listed yet. Refresh after installing a device voice.",ink)
                        TextButton(onClick = { vm.loadPronunciationVoices(word.language) }) { Text("Refresh device voices") }
                        Text("Repeat playback",color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..3).forEach { count -> OutlinedButton(onClick = { repeatCount = count },modifier = Modifier.weight(1f)) { Text((if (count == repeatCount) "✓ " else "") + count + "×") } }
                        }
                        Button(onClick = { vm.pronounce(word.word,word.language,slow = false,repetitions = repeatCount,voiceId = voiceId) },modifier = Modifier.fillMaxWidth()) { Text("Listen") }
                        OutlinedButton(onClick = { vm.pronounce(word.word,word.language,slow = true,repetitions = repeatCount,voiceId = voiceId) },modifier = Modifier.fillMaxWidth()) { Text("Listen slowly") }
                        TextButton(onClick = { vm.stopPronunciation() }) { Text("Stop audio") }
                        ChildParagraph("Speech uses an installed device voice. Regional pronunciation depends on the voice available; no recorded regional variants are promised.",ink)
                        Text("Hear it in a sentence",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                        if (word.examples.isEmpty()) ChildParagraph("No recorded examples for this entry.",ink)
                        word.examples.take(10).forEach { example ->
                            ChildParagraph(example,ink)
                            TextButton(onClick = { vm.pronounce(example,word.language,slow = false,repetitions = repeatCount,voiceId = voiceId) }) { Text("Listen to example") }
                        }
                        androidx.compose.runtime.DisposableEffect(word.id) { onDispose { vm.stopPronunciation() } }
                    }
                }
                item { row("Return to word profile",word.word,true) { vm.openWord(word) } }
                item { row("Keep a pronunciation note",null,true) { vm.openChild(ChildPage(ChildKind.NEW_NOTE,NoteCategory.WORD_NOTE.name,1),word) } }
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
                }
                if (vm.resolveWord(word.id) != null) item { row("Keep in a Collection",null,true) { vm.openChild(ChildPage(ChildKind.COLLECTION,word.id,4,shareKind = "word"),word) } }
                else item { ChildParagraph("This entry is not currently available for offline study.", ink) }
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
                    val created = vm.addNote(category, heading, body, if (page.index == 1) listOf(word.id) else emptyList())
                    vm.navigateBack()
                    vm.openChild(ChildPage(ChildKind.NOTE, created.id))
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
                        val created = vm.createStudyListRecord(heading, words, if (page.index == 1) page.key else null)
                        if (created != null) {
                            vm.navigateBack()
                            vm.openChild(ChildPage(ChildKind.STUDY_LIST, created.id))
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
                        val created = vm.createCustomTemplate(heading, description, category)
                        vm.navigateBack()
                        vm.openChild(ChildPage(ChildKind.TEMPLATE, created.id))
                    }) { Text("Create template") }
                }
            }
            ChildKind.NOTE_EDITOR, ChildKind.TEMPLATE_DRAFT -> {
                val valid = if (page.kind == ChildKind.NOTE_EDITOR) note != null else template != null
                if (!valid) item { ChildParagraph("This item is no longer available.", ink) }
                else if (page.kind == ChildKind.NOTE_EDITOR && note != null) item { NotebookEditor(vm,note,ink,accent,card,rule) }
                else item {
                    ChildEditor(note?.title ?: template?.title.orEmpty(),
                        note?.body ?: template?.let { it.sampleWords.joinToString(", ").ifBlank { it.subtitle } }.orEmpty()) { heading, body ->
                        if (page.kind == ChildKind.NOTE_EDITOR && note != null) {
                            vm.updateNote(note.id, heading, body); vm.navigateBack()
                        } else if (template != null) {
                            val created = vm.addNote(template.category.noteCategory(), heading, body)
                            vm.navigateBack()
                            vm.openChild(ChildPage(ChildKind.NOTE, created.id))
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
                item { LearningTools(vm, page.index, ink, accent) }
            } else {
                if (list == null) item { ChildParagraph("This study list no longer exists.", ink) }
                else {
                    if (list.completedWords < list.wordIds.size) item {
                        row("Continue practice", list.percentComplete.toString() + "% complete", true) { vm.openChild(ChildPage(ChildKind.PRACTICE, list.id)) }
                    }
                    item { row("Review all words", null, true) { vm.openChild(ChildPage(ChildKind.PRACTICE, list.id, 1)) } }
                    item { row("Learning Goals", null, true) { vm.openChild(ChildPage(ChildKind.STUDY_LIST, index = 1)) } }
                    item { row("Learning Progress", null, true) { vm.openChild(ChildPage(ChildKind.STUDY_LIST, index = 2)) } }
                    item { row("Personal Study Plan", null, true) { vm.openChild(ChildPage(ChildKind.STUDY_LIST, index = 3)) } }
                    item { StudyVolumeDetails(vm,list,ink,accent,card,rule) }
                    item { row("Edit study list", null, true) { vm.openChild(ChildPage(ChildKind.EDIT_STUDY_LIST, list.id)) } }
                    if (list.completedWords > 0) item { row("Reset progress", "Start this list again", false) { confirm = "reset" } }
                }
            }
            ChildKind.PRACTICE -> if (page.index == 3) {
                item { ReviewStudyList(vm,"",state.studyLists.flatMap { it.wordIds }.distinct(),ink,accent,card,rule,true,page.sourceCode,acrossVolumes = true) }
            } else if (page.index in 1..2) {
                if (list == null) item { ChildParagraph("This study list no longer exists.",ink) }
                else item { ReviewStudyList(vm,list.id,list.wordIds,ink,accent,card,rule,page.index == 2,page.sourceCode) }
            } else {
                val index = list?.completedWords ?: 0
                val entry = list?.wordIds?.getOrNull(index)?.let { vm.resolveWord(it) }
                if (list == null) item { ChildParagraph("This list no longer exists.", ink) }
                else if (index >= list.wordIds.size) item { ChildParagraph("All words learned. Return to your list to revisit them.", ink) }
                else if (entry == null) item { ChildParagraph("The next word is unavailable in the offline dictionary.", ink) }
                else item(key = "practice-" + index) { FirstPracticeLeaf(vm,list,entry,ink,accent,card,rule) }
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
                item { ActivityHistoryForm(vm, ink, accent, card, rule) }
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
            ChildKind.PROFILE -> item { ProfileScreen(vm, ink, accent, card, rule) }
            ChildKind.SETTINGS -> item { SettingsTools(vm, page.index, ink,page.key) }
            ChildKind.ONBOARDING -> item { WelcomeForm(vm, page.index, ink, accent, card, rule) }
            ChildKind.READING_LIBRARY -> item {
                when (page.index) {
                    4 -> PassageForm(vm, page.key, ink, accent, card, rule, page.sourceCode)
                    5 -> ParallelReadingForm(vm, ink, accent, card, rule)
                    7 -> ReaderPreferencesForm(ink, accent, card, rule)
                    else -> ReadingLibraryForm(vm, page, ink, accent, card, rule)
                }
            }
            ChildKind.WRITING_STUDIO -> if (page.index == 7) {
                item { VocabularyRevisionForm(vm,page,ink,accent,card,rule) }
            } else if (page.index in 4..6) {
                item { GuidedWritingForm(vm, page, ink, accent, card, rule) }
            } else if (page.index != 0) {
                item { WritingRevisionForm(vm, page, ink, accent, card, rule) }
            } else {
                item { WritingStudioDesk(vm, ink, accent, card, rule) }
            }
            ChildKind.DRAFT_EDITOR -> item { WritingDraftForm(vm, page, ink, accent, card, rule) }
            ChildKind.CONVERSATION -> item { when(page.index) { 2 -> CorrespondenceArchive(vm,ink,accent,card,rule); 3 -> KeptCorrespondence(vm,page.key,ink,accent,card,rule); else -> ConversationTranslator(vm,ink,accent,card,rule,voice=page.index==1) } }
            ChildKind.TRANSLATION_STUDIO -> if (page.index == 11) {
                item { VoiceSearchForm(vm, ink, accent) }
            } else if (page.index == 6) {
                item { ShareInboxForm(vm, page, ink, accent, card, rule) }
            } else if (page.index == 5) {
                item { SelectedTextCompanion(vm, page, ink, accent, card, rule) }
            } else if (page.index == 4) {
                item { TranslationHistoryForm(vm, ink, accent, card, rule) }
            } else if (page.index == 3) {
                item { DocumentTranslationForm(vm, page, ink, accent, card, rule) }
            } else if (page.index == 9) {
                item { DevicePassageTranslationForm(vm, page, ink, accent, card, rule) }
            } else if (page.index in 7..8 || page.index == 10) {
                item { BilingualDocumentReader(vm, page, ink, accent, card, rule) }
            } else if (page.index != 0) {
                item { ScanTranslationForm(vm, page, ink, accent, card, rule) }
            } else {
                item { TranslationStudioForm(vm, page.key, ink, accent, card, rule, initialSource = page.sourceCode, initialTarget = page.targetCode) }
            }
            ChildKind.TRANSLATION -> {
                if (translation == null) item { ChildParagraph("No offline translation is available.", ink) }
                else if (page.index == 2) {
                    item { TextHandoffForm(vm, word, translation, ink, accent, card, rule) }
                } else if (page.index == 1) {
                    item { TranslationNuanceForm(vm, word, translation, ink, accent, card, rule) }
                } else {
                    item { TranslationResultForm(vm, word, translation, ink, accent, card, rule) }
                }
            }
            ChildKind.SOURCES -> {
                if (sources.isEmpty()) item { ChildParagraph("No source page is recorded for this entry.", ink) }
                else {
                    item { ChildParagraph("Wiktionary contributors. Source pages include attribution and revision history.", ink) }
                    sources.forEach { source -> item { row("Copy source link", source, false) { clipboard.setText(AnnotatedString(source)) } } }
                }
            }
            ChildKind.LANGUAGES -> if (page.index == 3) {
                item { LocalCatalogueInstallForm(vm,ink,accent) }
            } else if (page.index == 2) {
                val info = state.catalogInfo
                val names = (info?.languages.orEmpty().map { it.code to it.name } + listOf("en" to "English") +
                    LexiconData.thirtySixLanguages.map { it.second to it.first }).distinctBy { it.first }.sortedBy { it.second }
                val installed = info?.languages.orEmpty().associateBy { it.code }
                val starter = LexiconData.dictionary.flatMap { LexiconData.translationsFor(it) }.groupingBy { it.code }.eachCount()
                item {
                    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TranslationWorkshopArtwork(TranslationMotif.catalogueCabinet, accent, card)
                        Text("THE OFFLINE CATALOGUE",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                        ChildParagraph("Local resources, kept together in one verified dictionary volume.",ink)
                        Text("Integrity and storage",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
                        if (state.catalogLoading) {
                            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                            ChildParagraph("Reading and checking catalogue resources…",ink)
                        } else if (info != null) {
                            ChildParagraph(if (info.developmentOnly) "Development catalog accepted · partial coverage" else if (info.imported) "Imported catalog accepted" else "Bundled catalog accepted",ink)
                            ChildParagraph(info.languages.size.toString() + " languages · " + info.wordCount + " entries · " + info.translationCount + " translation records",ink)
                            ChildParagraph("Shared database: " + android.text.format.Formatter.formatFileSize(context,info.fileSizeBytes),ink)
                        } else ChildParagraph("No accepted full catalog. Starter resources remain available.",ink)
                        ChildParagraph("Device free space: " + android.text.format.Formatter.formatFileSize(context,context.filesDir.usableSpace),ink)
                        Button(enabled = !state.catalogLoading,onClick = { vm.recheckBundledCatalog(context) },modifier = Modifier.fillMaxWidth()) { Text("Recheck catalogue resources") }
                        Text("Acquisition and updates",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
                        ChildParagraph("Install a trusted staged catalogue folder from your device. No remote download source is configured.",ink)
                        Button(enabled = !state.catalogLoading,onClick = { vm.openChild(ChildPage(ChildKind.LANGUAGES,index = 3)) },modifier = Modifier.fillMaxWidth()) { Text("Manage local catalogue") }
                        OutlinedTextField(languageQuery,{ languageQuery = it.take(100) },label = { Text("Find a language volume") },singleLine = true,modifier = Modifier.fillMaxWidth())
                        StudioLanguagePicker("Show",offlineAvailabilityFilter,listOf("All languages","Catalog installed","Starter only","Not available").map { StudioLanguage(it,it) },"",ink,accent) { offlineAvailabilityFilter = it }
                    }
                }
                val visible = names.filter { (code,name) ->
                    val status = when { code in installed -> "Catalog installed"; code == "en" || code in starter -> "Starter only"; else -> "Not available" }
                    (name.contains(languageQuery.trim(),true) || code.contains(languageQuery.trim(),true)) &&
                        (offlineAvailabilityFilter == "All languages" || offlineAvailabilityFilter == status)
                }
                if (visible.isEmpty()) item { ChildParagraph("No matching volumes.",ink) }
                visible.forEach { (code,name) ->
                    item { row(name,installed[code]?.let { it.wordCount.toString() + " catalog entries" } ?: if (code == "en") "Starter dictionary" else starter[code]?.let { it.toString() + " starter equivalents" } ?: "Not installed",true) {
                        vm.openChild(ChildPage(ChildKind.LANGUAGE,code,-1))
                    } }
                }
            } else if (page.index == 1) {
                item { LanguagePairForm(vm,page.sourceCode,ink,accent) }
            } else {
                val info = state.catalogInfo
                val names = (info?.languages.orEmpty().map { it.code to it.name } +
                    listOf("en" to "English") + LexiconData.thirtySixLanguages.map { it.second to it.first } +
                    entries.map { it.second.code to it.second.language }).distinctBy { it.first }.sortedBy { it.second }
                val installed = info?.languages.orEmpty().associateBy { it.code }
                val starter = entries.groupingBy { it.second.code }.eachCount()
                item {
                    TranslationWorkshopArtwork(TranslationMotif.atlasCompass, accent, card)
                    Text("THE SCHOLAR'S ATLAS",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp,modifier = Modifier.padding(horizontal = 18.dp))
                    ChildParagraph("Explore the languages of the world, one volume at a time. The atlas includes planned languages as well as resources present on this device.",ink)
                    ChildParagraph(if (state.catalogLoading) "Checking bundled dictionary…" else installed.size.toString() + " catalog languages · " + names.size + " atlas entries",ink)
                }
                item { row("Language Pair Manager", "Choose preferred directions", true) { vm.openChild(ChildPage(ChildKind.LANGUAGES,index = 1)) } }
                item { row("Offline Library & Downloads", "Inspect bundled dictionary resources", true) { vm.openChild(ChildPage(ChildKind.LANGUAGES,index = 2)) } }
                item { row("Phrase & Idiom Explorer", "Browse recorded English expressions", true) { vm.openChild(ChildPage(ChildKind.IDIOM)) } }
                item {
                    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(languageQuery,{ languageQuery = it.take(100) },label = { Text("Find a language") },singleLine = true,modifier = Modifier.fillMaxWidth())
                        StudioLanguagePicker("Availability",atlasFilter,listOf("All languages","Catalog installed","Starter only","Not available").map { StudioLanguage(it,it) },"",ink,accent) { atlasFilter = it }
                        StudioLanguagePicker("Language family",familyFilter,(listOf("All families")+names.map { atlasFamily(it.first) }.distinct().sorted()).map { StudioLanguage(it,it) },"",ink,accent) { familyFilter = it }
                    }
                }
                val query = languageQuery.trim()
                val visible = names.filter { (code,name) ->
                    val native = java.util.Locale.forLanguageTag(code).let { it.getDisplayLanguage(it) }
                    val available = when { code in installed -> "Catalog installed"; code == "en" || code in starter -> "Starter only"; else -> "Not available" }
                    listOf(name,code,native,atlasFamily(code),atlasScript(code)).any { it.contains(query,true) } &&
                        (atlasFilter == "All languages" || atlasFilter == available) &&
                        (familyFilter == "All families" || familyFilter == atlasFamily(code))
                }
                if (visible.isEmpty()) item { ChildParagraph("No languages match these filters.",ink) }
                visible.forEach { (code,name) -> item {
                    val native = java.util.Locale.forLanguageTag(code).let { it.getDisplayLanguage(it) }
                    val status = installed[code]?.let { it.wordCount.toString() + " catalog entries" } ?: if (code == "en") "Starter dictionary" else if (code in starter) starter[code].toString() + " starter equivalents" else "Not installed"
                    row(name, listOf(native,atlasScript(code),atlasFamily(code),status).joinToString(" · "),true) { vm.openChild(ChildPage(ChildKind.LANGUAGE,code)) }
                } }
            }
            ChildKind.LANGUAGE -> {
                val locale = java.util.Locale.forLanguageTag(page.key.replace('_', '-'))
                val endonym = locale.getDisplayLanguage(locale)
                if (endonym.isNotBlank()) item { ChildParagraph(endonym + " · " + page.key, ink) }
                if (page.index == 0) {
                    item {
                        Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TranslationWorkshopArtwork(TranslationMotif.languageLeaf, accent, card)
                            Text("A LANGUAGE IN THE ATLAS",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                            ChildParagraph("Language group: " + atlasFamily(page.key),ink)
                            ChildParagraph("Principal writing system: " + atlasScript(page.key),ink)
                            ChildParagraph(if (page.key in setOf("ar","fa","ur")) "Main writing direction: right to left" else if (atlasScript(page.key) == "Not recorded") "Writing direction not recorded" else "Horizontal text is ordinarily read left to right; some scripts also have vertical traditions.",ink)
                            ChildParagraph("Regional spelling and pronunciation can vary. The atlas does not infer dialect coverage from a language code.",ink)
                        }
                    }
                    item { row("Choose a language pair","Set a preferred translation direction",true) { vm.openChild(ChildPage(ChildKind.LANGUAGES,index = 1,sourceCode = page.key)) } }
                    item { row("Explore this language in Translation Studio","Recorded equivalents only",true) { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,sourceCode = page.key)) } }
                    val sample = catalogWords.firstOrNull() ?: LexiconData.dictionary.firstOrNull { page.key == "en" && it.language == "English" }
                    if (sample != null) item { row("Listen to a dictionary entry",sample.word,true) { vm.openChild(ChildPage(ChildKind.WORD_ACTIONS,index = 1),sample) } }
                    item { ChildParagraph("Dictionary resources",accent) }
                }
                if (page.index < 0) {
                    val info = state.catalogInfo
                    item { TranslationWorkshopArtwork(TranslationMotif.sealedVolume, accent, card) }
                    item { ChildParagraph("THE OFFLINE VOLUME RECORD",accent) }
                    if (catalogLanguage != null && info != null) {
                        item { ChildParagraph(catalogLanguage.name, ink) }
                        item { ChildParagraph(catalogLanguage.wordCount.toString() + " dictionary entries · " + catalogLanguage.translationCount + " translation records", ink) }
                        item { ChildParagraph(if (info.developmentOnly) "Development catalog with partial coverage." else if (info.complete) "Bundled catalog accepted by the coverage and integrity checks." else "Coverage gate has not passed.", ink) }
                        item { ChildParagraph("Shared catalog size: " + android.text.format.Formatter.formatFileSize(context,info.fileSizeBytes) + " · schema " + info.schemaVersion,ink) }
                        item { ChildParagraph("SHA-256 of the shared catalog: " + info.sha256,ink) }
                        item { ChildParagraph("Languages share one local SQLite catalog. Individual pack sizes, download versions and independent deletion are not supported.",ink) }
                        val sample = vm.catalogWords(page.key,0,1).firstOrNull()
                        if (sample != null) item { row("Inspect a recorded entry",sample.word,true) { vm.openWord(sample) } }
                    } else {
                        val count = entries.count { it.second.code == page.key }
                        item { ChildParagraph(if (page.key == "en") "Bundled starter English dictionary." else if (count > 0) count.toString() + " starter equivalents · included with Lexora" else "No local dictionary records identified for this language.",ink) }
                        item { ChildParagraph("No separate pack is installed. No download source is configured.",ink) }
                    }
                    item { ChildParagraph("Pronunciation depends on an installed device voice. Dictionary availability does not guarantee a speech voice or sentence translation.",ink) }
                    item { row("Return to language profile",null,true) { vm.openChild(ChildPage(ChildKind.LANGUAGE,page.key,0)) } }
                    item { row("Offline Library and integrity checks",null,true) { vm.openChild(ChildPage(ChildKind.LANGUAGES,index = 2)) } }
                } else if (catalogLanguage != null) {
                    item { row("Offline Pack Detail", null, true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, page.key, -1)) } }
                    item {
                        Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(languageEntryQuery,{ languageEntryQuery = it.take(256); languageEntryLimit = 50 },
                                label = { Text("Search within " + catalogLanguage.name) },singleLine = true,modifier = Modifier.fillMaxWidth())
                            StudioLanguagePicker("Search field",languageEntryScope,listOf("Words","Meanings","Examples").map { StudioLanguage(it,it) },"",ink,accent) {
                                languageEntryScope = it; languageEntryLimit = 50
                            }
                            if (languageEntryQuery.isNotBlank()) {
                                ChildParagraph("Showing " + entrySearch.size + " matching records from this language only.",ink)
                                TextButton(onClick = { languageEntryQuery = ""; languageEntryLimit = 50 }) { Text("Return to alphabetical browsing") }
                            }
                        }
                    }
                    if (languageEntryQuery.isNotBlank()) {
                        if (entrySearch.isEmpty()) item { ChildParagraph("No matching records in this language.",ink) }
                        entrySearch.forEach { entry -> item(key = "language-search:" + entry.id) {
                            row(entry.word,entry.definitions.firstOrNull(),true) { vm.openWord(entry) }
                        } }
                        if (entrySearch.size == languageEntryLimit && languageEntryLimit < 1000) item {
                            row("Show more matches",null,true) { languageEntryLimit = (languageEntryLimit + 50).coerceAtMost(1000) }
                        }
                        if (entrySearch.size == 1000) item { ChildParagraph("Showing the first 1,000 matches. Narrow the search for additional precision.",ink) }
                    } else {
                        if (catalogWords.isEmpty()) item { ChildParagraph("No entries are available on this page.", ink) }
                        else item { ChildParagraph("Entries " + (page.index + 1) + "–" + (page.index + catalogWords.size) + " of " + catalogLanguage.wordCount, ink) }
                        catalogWords.forEach { entry -> item { row(entry.word, entry.definitions.firstOrNull(), true) { vm.openWord(entry) } } }
                        if (page.index > 0) item { row("Previous page",null,true) { vm.openChild(ChildPage(ChildKind.LANGUAGE,page.key,(page.index-100).coerceAtLeast(0))) } }
                        if (page.index > 100) item { row("First page", null, true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, page.key)) } }
                        if (catalogWords.isNotEmpty() && page.index.toLong() + catalogWords.size < catalogLanguage.wordCount) item {
                            row("Next page", null, true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, page.key, page.index + catalogWords.size)) }
                        }
                    }
                } else {
                item { row("Offline Pack Detail", null, true) { vm.openChild(ChildPage(ChildKind.LANGUAGE, page.key, -1)) } }
                if (page.key == "en") LexiconData.dictionary.filter { it.language == "English" }.forEach { entry -> item { row(entry.word,entry.definitions.firstOrNull(),true) { vm.openWord(entry) } } }
                val matching = entries.filter { it.second.code == page.key }.sortedBy { it.first.word.lowercase() }
                if (matching.isEmpty() && page.key != "en") item { ChildParagraph("No translations are available for this language.", ink) }
                matching.forEach { pair -> item {
                    row(pair.first.word, pair.second.translated, true) { vm.openChild(ChildPage(ChildKind.TRANSLATION, pair.second.identity), pair.first) }
                } }
                }
            }
        }
    }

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

@Composable
private fun LocalCatalogueInstallForm(vm: LexiconViewModel,ink: Color,accent: Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<android.net.Uri?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { selected = it }
    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("A new dictionary volume",fontFamily = DisplayFontFamily,fontSize = 23.sp,color = accent)
        ChildParagraph("Choose the folder produced by the Lexicon catalogue staging tool. It must contain catalog.json and lexicon.sqlite. Only select files you trust: a matching SHA-256 checks integrity, not publisher authenticity.",ink)
        ChildParagraph("The active dictionary is replaced only after a successful copy and verification. Saved words, notes and study lists are not erased. Entries missing from a different corpus may no longer resolve.",ink)
        OutlinedButton(enabled = !state.catalogLoading,onClick = { picker.launch(null) },modifier = Modifier.fillMaxWidth()) { Text(if(selected == null) "Choose catalogue folder" else "Choose a different folder") }
        if (selected != null) {
            ChildParagraph("Folder selected. The catalogue can occupy up to 8 GiB of device storage.",ink)
            Button(enabled = !state.catalogLoading,onClick = { selected?.let { vm.installLocalCatalog(context,it);selected = null } },modifier = Modifier.fillMaxWidth()) { Text("Verify and install local catalogue") }
        }
        if (state.catalogLoading) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.catalogAcquisitionStatus.isNotEmpty()) ChildParagraph(state.catalogAcquisitionStatus,ink)
        if (state.importedCatalogPresent) {
            OutlinedButton(enabled = !state.catalogLoading,onClick = { confirmRestore = true },modifier = Modifier.fillMaxWidth()) { Text("Remove local catalogue") }
        }
    }
    if (confirmRestore) InlineConfirmation(onDismissRequest = { confirmRestore = false },title = { Text("Return to bundled dictionary?") },text = { Text("The imported database will be removed. Your personal records remain.") },confirmButton = { TextButton(onClick = { confirmRestore = false;vm.restoreBundledCatalog(context) }) { Text("Remove catalogue") } },dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Keep") } })
}


/** Confirmation is a normal, accessible part of the page, not a floating dialog. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun InlineConfirmation(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    val request = remember { BringIntoViewRequester() }
    val colors = androidx.compose.material3.MaterialTheme.colorScheme
    BackHandler(onBack = onDismissRequest)
    androidx.compose.material3.OutlinedCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp).bringIntoViewRequester(request),
        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(containerColor = colors.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outline),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.ProvideTextStyle(androidx.compose.material3.MaterialTheme.typography.titleLarge) { title() }
            androidx.compose.material3.ProvideTextStyle(androidx.compose.material3.MaterialTheme.typography.bodyMedium) { text() }
            Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(4.dp)) {
                confirmButton()
                dismissButton()
            }
        }
    }
    LaunchedEffect(request) {
        androidx.compose.runtime.withFrameNanos { }
        request.bringIntoView()
    }
}
