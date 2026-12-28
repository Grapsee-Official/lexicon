package com.lexicon.data

import android.content.Context
import android.speech.tts.TextToSpeech
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lexicon.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import com.lexicon.engine.EngineWordEntry
import com.lexicon.engine.LexiconEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TabKey { HOME, DICTIONARY, SEARCH, COLLECTIONS, EXPLORE, MORE }

// Preserve the reading context, not just the route name. A related word
// or second search must not overwrite the page behind it.
data class ReadingContext(
    val word: WordEntry,
    val query: String,
    val categoryId: String,
    val collectionFilter: String,
    val expanded: Boolean,
    val scope: String,
    val language: String,
    val partOfSpeech: String,
    val difficulty: String,
    val sort: String,
    val childPage: ChildPage?,
    val tab: TabKey,
    val draft: String,
    val browse: BrowseState,
    val pageId: String,
)

data class LexiconUiState(
    val activeTab: TabKey = TabKey.HOME,
    val route: ScreenRoute = ScreenRoute.HOME,
    val pageId: String = java.util.UUID.randomUUID().toString(),
    val routeHistory: List<ScreenRoute> = emptyList(),
    val readingHistory: List<ReadingContext> = emptyList(),
    val childPage: ChildPage? = null,
    val browse: BrowseState = BrowseState(),
    val selectedWord: WordEntry? = null,
    val detailWord: WordEntry = LexiconData.serendipityEntry,
    val detailExpanded36: Boolean = false,
    val searchOpen: Boolean = false,
    val menuOpen: Boolean = false,
    /** Library reader overlay (mirrors iOS libraryOpen). */
    val libraryOpen: Boolean = false,
    val libraryArticleId: String? = null,
    val searchQuery: String = "",
    val discoveryDraft: String = "",
    val collectionFilter: String = "All",
    val selectedCategoryId: String = "vocabulary",
    val searchScopeTab: String = "All",
    val filterLanguage: String = "All Languages",
    val filterPos: String = "All Types",
    val filterDifficulty: String = "Any Level",
    val filterSort: String = "Relevance",
    val savedWordIds: List<String> = emptyList(),
    val favoriteWordIds: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val recentSearchDates: Map<String,Long> = emptyMap(),
    val recordsSearchHistory: Boolean = true,
    val recordsViewedHistory: Boolean = true,
    val popularSearches: List<String> = listOf("serendipity", "eloquence", "nostalgia", "tranquility", "wanderlust"),
    val bookmarkedArticleIds: Set<String> = emptySet(),
    val recentlyViewedIds: List<String> = emptyList(),
    val recentlyViewedDates: Map<String,Long> = emptyMap(),
    val notes: List<NoteItem> = emptyList(),
    val studyLists: List<StudyListItem> = LexiconData.defaultStudyLists,
    val templates: List<VocabTemplate> = LexiconData.defaultTemplates.map { it.copy(starred = false) },
    val todayStudiedWords: Int = 0,
    val todayGoalWords: Int = 10,
    val dayStreak: Int = 0,
    val wordBuilderOpen: Boolean = false,
    val catalogInfo: CatalogInfo? = null,
    val catalogLoading: Boolean = false,
    val importedCatalogPresent: Boolean = false,
    val catalogAcquisitionStatus: String = "",
    val conversation: ConversationSession = ConversationSession(),
    val scanDrafts: List<ScanDraft> = emptyList(),
    val manuscripts: List<TranslationManuscript> = emptyList(),
    val keptManuscriptIds: Set<String> = emptySet(),
    val dirtyManuscriptIds: Set<String> = emptySet(),
    val manuscriptStorageWarning: Boolean = false,
    val isLoading: Boolean = false,
    val errorBanner: String? = null,
    val isDark: Boolean = false,
    val followsSystemTheme: Boolean = false,
    val highContrast: Boolean = false,
    val largeTargets: Boolean = false,
    val privateFocus: Boolean = false,
    val activityEnabled: Boolean = true,
    val quietArtwork: Boolean = false,
)

class LexiconViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(LexiconUiState())
    val uiState: StateFlow<LexiconUiState> = _uiState.asStateFlow()

    fun importManuscript(document: TranslationManuscript): Boolean {
        if (_uiState.value.manuscripts.any { it.id == document.id }) return true
        if (_uiState.value.manuscripts.size >= 8) return false
        _uiState.update { state -> state.copy(manuscripts = state.manuscripts + document) }
        return true
    }
    private var manuscriptShelf: ManuscriptShelf? = null

    fun restoreManuscriptCopy(document:TranslationManuscript):Boolean {
        if (_uiState.value.manuscripts.size >= 8 || _uiState.value.manuscripts.any { it.id == document.id }) return false
        if (manuscriptShelf?.save(document) != true) return false
        _uiState.update { it.copy(manuscripts = it.manuscripts + document, keptManuscriptIds = it.keptManuscriptIds + document.id) }
        return true
    }

    fun editManuscript(id: String, update: (TranslationManuscript) -> TranslationManuscript) {
        _uiState.update { state ->
            val previous = state.manuscripts.firstOrNull { it.id == id } ?: return@update state
            val edited = update(previous)
            if (edited == previous) state else state.copy(
                manuscripts = state.manuscripts.map { if (it.id == id) edited else it },
                dirtyManuscriptIds = state.dirtyManuscriptIds + id)
        }
    }
    fun keepManuscript(id: String): Boolean {
        val item = _uiState.value.manuscripts.firstOrNull { it.id == id } ?: return false
        if (manuscriptShelf?.save(item) != true) return false
        _uiState.update { state -> state.copy(keptManuscriptIds = state.keptManuscriptIds + id,
            dirtyManuscriptIds = state.dirtyManuscriptIds - id) }
        return true
    }
    fun removeManuscript(id: String): Boolean {
        if (id in _uiState.value.keptManuscriptIds && manuscriptShelf?.remove(id) != true) return false
        _uiState.update { state -> state.copy(manuscripts = state.manuscripts.filterNot { it.id == id },
            keptManuscriptIds = state.keptManuscriptIds - id, dirtyManuscriptIds = state.dirtyManuscriptIds - id) }
        return true
    }
    fun clearManuscriptShelf(): Boolean {
        if (manuscriptShelf?.clear() != true) return false
        _uiState.update { it.copy(manuscripts = emptyList(), keptManuscriptIds = emptySet(),
            dirtyManuscriptIds = emptySet(), manuscriptStorageWarning = false) }
        return true
    }

    fun openScanReview(draft: ScanDraft) {
        _uiState.update { state -> state.copy(scanDrafts = (state.scanDrafts.filterNot { it.id == draft.id } + draft).takeLast(8)) }
        openChild(ChildPage(ChildKind.TRANSLATION_STUDIO, key = draft.id, index = 2))
    }

    fun editConversation(update: (ConversationSession) -> ConversationSession) {
        _uiState.update { it.copy(conversation = update(it.conversation)) }
    }

    private var prefs: LexiconPrefs? = null
    private var catalog: OfflineCatalog? = null
    private var speechContext: Context? = null
    private var nativeSpeech: TextToSpeech? = null
    private var speechReady = false
    private data class SpeechRequest(val word:String,val tag:String,val slow:Boolean,val repetitions:Int,val voiceId:String?)
    private var pendingSpeech: SpeechRequest? = null
    private val _speechVoiceLabels = MutableStateFlow<List<Pair<String,String>>>(emptyList())
    val speechVoiceLabels = _speechVoiceLabels.asStateFlow()
    private var voiceLanguage: String? = null
    val engine: LexiconEngine = LexiconEngine()

    init {
        runCatching { engine.loadDatabase(":embedded:") }
    }

    fun attachPrefs(context: Context) {
        speechContext = context.applicationContext
        if (prefs == null) {
            prefs = LexiconPrefs(context.applicationContext)
            val store = prefs!!
            val (saved, recent, isDark) = store.load()
            val progress = store.loadStudyProgress()
            val shelf = ManuscriptShelf(context.applicationContext)
            manuscriptShelf = shelf
            val retained = shelf.load()
            _uiState.update { s ->
                s.copy(
                    savedWordIds = if (store.hasSavedIds) saved else s.savedWordIds,
                    recentSearches = if (store.hasRecentSearches) recent else s.recentSearches,
                    recentlyViewedIds = store.loadViewedIds() ?: s.recentlyViewedIds,
                    recentSearchDates = store.loadSearchDates().filterKeys { it in recent },
                    recordsSearchHistory = store.recordsSearchHistory(),
                    recordsViewedHistory = store.recordsViewedHistory(),
                    recentlyViewedDates = store.loadViewedDates().filterKeys { it in store.loadViewedIds().orEmpty() },
                    favoriteWordIds = store.loadFavoriteIds() ?: s.favoriteWordIds,
                    bookmarkedArticleIds = store.loadArticleBookmarks(),
                    notes = store.loadNotes() ?: s.notes,
                    studyLists = store.loadStudyLists() ?: if (progress == null) s.studyLists else s.studyLists.map { list ->
                        list.copy(completedWords = (progress[list.id] ?: list.completedWords).let { old ->
                            if (old > list.wordIds.size) 0 else old.coerceIn(0, list.wordIds.size)
                        })
                    },
                    templates = store.loadTemplates() ?: s.templates,
                    manuscripts = retained.items,
                    keptManuscriptIds = retained.items.map { it.id }.toSet(),
                    manuscriptStorageWarning = retained.hasUnreadable,
                    todayStudiedWords = store.loadTodayStudied(),
                    todayGoalWords = context.getSharedPreferences("learning",Context.MODE_PRIVATE).getInt("dailyGoal",10).coerceIn(1,50),
                    dayStreak = store.loadDayStreak(),
                    isDark = isDark,
                    followsSystemTheme = context.getSharedPreferences("appearance", Context.MODE_PRIVATE).getBoolean("system", false),
                    highContrast = context.getSharedPreferences("appearance",0).getBoolean("contrast",false),
                    largeTargets = context.getSharedPreferences("appearance",0).getBoolean("largeTargets",false),
                    privateFocus = context.getSharedPreferences("activity",0).getBoolean("focus",false),
                    activityEnabled = context.getSharedPreferences("activity",0).getBoolean("enabled",true),
                    quietArtwork = context.getSharedPreferences("appearance",Context.MODE_PRIVATE).getBoolean("quietArtwork",false),
                )
            }
            loadBundledCatalog(context.applicationContext)
            val externalDb = File(context.filesDir, "lexicon")
            if (File(externalDb, "lexicon.ht").exists()) {
                runCatching { engine.loadDatabase(externalDb.absolutePath) }
            }
        }
    }

    fun recheckBundledCatalog(context: Context) {
        if (!_uiState.value.catalogLoading) loadBundledCatalog(context.applicationContext)
    }

    private fun loadBundledCatalog(context: Context) {
        _uiState.update { it.copy(catalogLoading = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val opened = OfflineCatalog.openPreferred(context, allowDevelopment = BuildConfig.DEBUG)
            val localPresent = OfflineCatalog.hasImported(context)
            var published = false
            try {
                if (!isActive) return@launch
                withContext(Dispatchers.Main) {
                    catalog?.close()
                    catalog = opened
                    published = true
                    _uiState.update { it.copy(catalogInfo = opened?.info, catalogLoading = false, importedCatalogPresent = localPresent,
                        catalogAcquisitionStatus = if(localPresent && opened?.info?.imported != true) "The imported catalogue could not be verified. Bundled or starter resources are active; the imported files are retained." else "") }
                }
            } finally {
                if (!published) opened?.close()
            }
        }
    }

    fun installLocalCatalog(context: Context, folder: android.net.Uri) {
        if (_uiState.value.catalogLoading) return
        val app = context.applicationContext
        _uiState.update { it.copy(catalogLoading = true,catalogAcquisitionStatus = "Copying and verifying the selected catalogue…") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { OfflineCatalog.installLocal(app,folder,BuildConfig.DEBUG) } }
            val opened = result.getOrNull()
            if (opened != null) {
                catalog?.close()
                catalog = opened
                _uiState.update { it.copy(catalogInfo = opened.info, importedCatalogPresent = true,catalogAcquisitionStatus = "Local catalogue installed. Cleaning former copies…") }
                try { withContext(Dispatchers.IO) { OfflineCatalog.pruneImported(app) } }
                finally { _uiState.update { it.copy(catalogLoading = false,catalogAcquisitionStatus = "Local catalogue installed.") } }
            } else {
                _uiState.update { it.copy(catalogLoading = false,catalogAcquisitionStatus = "Installation failed. Check the staged files, coverage, checksum and free storage. Your existing dictionary is unchanged.") }
            }
        }
    }
    fun restoreBundledCatalog(context: Context) {
        if (_uiState.value.catalogLoading) return
        val app = context.applicationContext
        _uiState.update { it.copy(catalogLoading = true,catalogAcquisitionStatus = "Restoring bundled resources…") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching {
                val bundled = OfflineCatalog.openBundled(app,BuildConfig.DEBUG)
                try { OfflineCatalog.forgetImported(app);bundled } catch (error: Throwable) { bundled?.close();throw error }
            } }
            if (result.isSuccess) {
                catalog?.close()
                catalog = result.getOrNull()
                _uiState.update { it.copy(catalogInfo = catalog?.info,importedCatalogPresent = false,catalogAcquisitionStatus = "Removing former copies…") }
                try { withContext(Dispatchers.IO) { OfflineCatalog.pruneImported(app) } }
                finally { _uiState.update { it.copy(catalogLoading = false,
                    catalogAcquisitionStatus = if (catalog != null) "Bundled catalogue restored." else "Imported catalogue removed. Starter resources remain.") } }
            } else _uiState.update { it.copy(catalogLoading = false,catalogAcquisitionStatus = "Unable to restore bundled resources.") }
        }
    }

    private fun LexiconUiState.readingContext() = ReadingContext(
        detailWord, searchQuery, selectedCategoryId, collectionFilter, detailExpanded36,
        searchScopeTab, filterLanguage, filterPos, filterDifficulty, filterSort,
        childPage, activeTab, discoveryDraft, browse, pageId
    )

    /** Child pages retain the parent route, tab, query and selected word. */
    fun openChild(page: ChildPage, word: WordEntry? = null) {
        _uiState.update { s ->
            if (s.childPage == page && (word == null || word.id == s.detailWord.id)) s else s.copy(
                childPage = page, detailWord = word ?: s.detailWord,
                pageId = java.util.UUID.randomUUID().toString(),
                routeHistory = s.routeHistory + s.route,
                readingHistory = s.readingHistory + s.readingContext(),
                searchOpen = false, selectedWord = null, menuOpen = false,
            )
        }
    }

    fun navigate(to: ScreenRoute, word: WordEntry? = null, expand36: Boolean = false,
                 categoryId: String? = null, collection: String? = null) {
        _uiState.update { s ->
            val nextTab = when (to) {
                ScreenRoute.HOME -> TabKey.HOME
                ScreenRoute.DICTIONARY_HOME,
                ScreenRoute.CATEGORY_DIRECTORY,
                ScreenRoute.CATEGORY_DETAIL,
                ScreenRoute.WORD_OF_THE_DAY,
                ScreenRoute.WORD_DETAIL,
                ScreenRoute.SEARCH_RESULTS,
                ScreenRoute.EXPANDED_EXPLORATION -> TabKey.DICTIONARY
                ScreenRoute.SEARCH_DISCOVERY -> TabKey.SEARCH
                ScreenRoute.COLLECTIONS,
                ScreenRoute.MY_NOTES,
                ScreenRoute.STUDY_LISTS,
                ScreenRoute.QUICK_TEMPLATES -> TabKey.COLLECTIONS
                ScreenRoute.MORE, ScreenRoute.EXPLORE -> TabKey.EXPLORE
            }
            val resolvedWord = word ?: if (to == ScreenRoute.WORD_OF_THE_DAY) LexiconData.featuredWord() else s.detailWord
            val viewedWord = if (!s.recordsViewedHistory || s.privateFocus || !s.activityEnabled) null else word ?: if (to == ScreenRoute.WORD_OF_THE_DAY) resolvedWord else null
            val nextViewed = if (viewedWord != null) {
                (listOf(viewedWord.id) + s.recentlyViewedIds.filter { it != viewedWord.id }).take(8)
            } else s.recentlyViewedIds
            val nextViewedDates = if (viewedWord != null)
                (s.recentlyViewedDates + (viewedWord.id to System.currentTimeMillis())).filterKeys { it in nextViewed }
                else s.recentlyViewedDates
            s.copy(
                activeTab = nextTab,
                route = to,
                pageId = java.util.UUID.randomUUID().toString(),
                childPage = null,
                routeHistory = (s.routeHistory + s.route),
                readingHistory = (s.readingHistory + s.readingContext()),
                selectedCategoryId = categoryId ?: s.selectedCategoryId,
                collectionFilter = collection ?: s.collectionFilter,
                detailWord = resolvedWord,
                detailExpanded36 = expand36,
                recentlyViewedIds = nextViewed,
                recentlyViewedDates = nextViewedDates,
                searchOpen = false,
                selectedWord = null,
                menuOpen = false,
            )
        }
        if (word != null || to == ScreenRoute.WORD_OF_THE_DAY) {
            val current = _uiState.value
            prefs?.saveViewedIds(current.recentlyViewedIds,current.recentlyViewedDates)
        }
    }

    fun navigateBack() {
        _uiState.update { s ->
            val prev = s.routeHistory.lastOrNull() ?: ScreenRoute.HOME
            val reading = s.readingHistory.lastOrNull()
            val previousTab = when (prev) {
                ScreenRoute.HOME -> TabKey.HOME
                ScreenRoute.DICTIONARY_HOME, ScreenRoute.CATEGORY_DIRECTORY, ScreenRoute.CATEGORY_DETAIL,
                ScreenRoute.WORD_OF_THE_DAY, ScreenRoute.WORD_DETAIL,
                ScreenRoute.SEARCH_RESULTS, ScreenRoute.EXPANDED_EXPLORATION -> TabKey.DICTIONARY
                ScreenRoute.SEARCH_DISCOVERY -> TabKey.SEARCH
                ScreenRoute.COLLECTIONS, ScreenRoute.MY_NOTES, ScreenRoute.STUDY_LISTS,
                ScreenRoute.QUICK_TEMPLATES -> TabKey.COLLECTIONS
                ScreenRoute.MORE, ScreenRoute.EXPLORE -> TabKey.EXPLORE
            }
            s.copy(
                route = prev,
                pageId = reading?.pageId ?: java.util.UUID.randomUUID().toString(),
                activeTab = reading?.tab ?: previousTab,
                childPage = reading?.childPage,
                discoveryDraft = reading?.draft ?: s.discoveryDraft,
                browse = reading?.browse ?: s.browse,
                routeHistory = s.routeHistory.dropLast(1),
                readingHistory = s.readingHistory.dropLast(1),
                detailWord = reading?.word ?: s.detailWord,
                searchQuery = reading?.query ?: s.searchQuery,
                selectedCategoryId = reading?.categoryId ?: s.selectedCategoryId,
                collectionFilter = reading?.collectionFilter ?: s.collectionFilter,
                searchScopeTab = reading?.scope ?: s.searchScopeTab,
                filterLanguage = reading?.language ?: s.filterLanguage,
                filterPos = reading?.partOfSpeech ?: s.filterPos,
                filterDifficulty = reading?.difficulty ?: s.filterDifficulty,
                filterSort = reading?.sort ?: s.filterSort,
                searchOpen = false,
                selectedWord = null,
                detailExpanded36 = reading?.expanded ?: (prev == ScreenRoute.EXPANDED_EXPLORATION),
            )
        }
    }

    fun setSidebarOpen(open: Boolean) {
        _uiState.update { it.copy(menuOpen = open) }
    }

    /** Opens the Library reader (articleId null = article list). */
    fun openLibrary(articleId: String? = null) {
        val valid = articleId?.takeIf { id -> LexiconData.articles.any { it.id == id } }
        _uiState.update { it.copy(libraryOpen = true, libraryArticleId = valid, menuOpen = false) }
    }

    fun openLibraryArticle(articleId: String) = openLibrary(articleId)

    fun closeLibrary() {
        _uiState.update { if (it.libraryOpen) it.copy(libraryOpen = false, libraryArticleId = null) else it }
    }

    fun selectLibraryArticle(articleId: String?) {
        _uiState.update { it.copy(libraryArticleId = articleId?.takeIf { id -> LexiconData.articles.any { it.id == id } }) }
    }

    /** Avatar entry point: local (offline) profile, never a sign-in wall. */
    fun openProfile() {
        setSidebarOpen(false)
        openChild(ChildPage(ChildKind.PROFILE))
    }

    fun openSettingsPage(index: Int) {
        setSidebarOpen(false)
        openChild(ChildPage(ChildKind.SETTINGS, index = index))
    }

    fun displayAccess(contrast:Boolean, largeTargets:Boolean) {
        speechContext?.getSharedPreferences("appearance",0)?.edit()
            ?.putBoolean("contrast",contrast)?.putBoolean("largeTargets",largeTargets)?.apply()
        _uiState.update { it.copy(highContrast=contrast,largeTargets=largeTargets) }
    }

    fun activityPreference(focus:Boolean, enabled:Boolean) {
        val context = speechContext ?: return
        ActivityPrivacy(context).update(focus, enabled)
        _uiState.update { it.copy(privateFocus=focus,activityEnabled=enabled) }
    }

    fun setQuietArtwork(quiet:Boolean) {
        speechContext?.getSharedPreferences("appearance",Context.MODE_PRIVATE)?.edit()?.putBoolean("quietArtwork",quiet)?.apply()
        _uiState.update { it.copy(quietArtwork=quiet) }
    }

    fun followSystemTheme(dark: Boolean) {
        speechContext?.getSharedPreferences("appearance", Context.MODE_PRIVATE)?.edit()?.putBoolean("system", true)?.apply()
        _uiState.update { it.copy(isDark = dark, followsSystemTheme = true) }
    }

    fun updateSystemTheme(dark: Boolean) {
        _uiState.update { if (it.followsSystemTheme && it.isDark != dark) it.copy(isDark = dark) else it }
    }

    fun setDarkMode(dark: Boolean) {
        speechContext?.getSharedPreferences("appearance", Context.MODE_PRIVATE)?.edit()?.putBoolean("system", false)?.apply()
        _uiState.update { s ->
            prefs?.saveIsDark(dark)
            s.copy(isDark = dark, followsSystemTheme = false)
        }
    }

    fun setActiveTab(tab: TabKey) {
        val targetRoute = when (tab) {
            TabKey.HOME -> ScreenRoute.HOME
            TabKey.DICTIONARY -> ScreenRoute.DICTIONARY_HOME
            TabKey.SEARCH -> ScreenRoute.SEARCH_DISCOVERY
            TabKey.COLLECTIONS -> ScreenRoute.COLLECTIONS
            TabKey.EXPLORE -> ScreenRoute.EXPLORE
            TabKey.MORE -> ScreenRoute.MORE
        }
        _uiState.update {
            it.copy(
                activeTab = tab,
                route = targetRoute,
                pageId = if (it.activeTab == tab && it.route == targetRoute && it.childPage == null && it.routeHistory.isEmpty()) it.pageId else java.util.UUID.randomUUID().toString(),
                childPage = null,
                routeHistory = emptyList(),
                readingHistory = emptyList(),
                searchOpen = false,
                menuOpen = false,
            )
        }
    }

    fun openCategory(id: String) {
        if (LexiconData.categories.none { it.id == id }) return
        navigate(ScreenRoute.CATEGORY_DETAIL, categoryId = id)
    }

    fun resolveWord(id: String): WordEntry? = LexiconData.dictionary.firstOrNull { it.id == id }
        ?: catalog?.byId(id)
        ?: runCatching { engine.getWordById(id)?.let(::mapEngineEntry) }.getOrNull()?.takeIf { it.id == id }

    fun translationEntries(word: String, sourceName: String? = null): List<WordEntry> {
        val clean = word.trim()
        if (clean.isEmpty()) return emptyList()
        val bundled = LexiconData.dictionary.filter {
            it.word.equals(clean, ignoreCase = true) &&
                (sourceName == null || studioLanguageName(it.language).equals(sourceName, true))
        }
        // The catalog's normalized exact index handles full Unicode case-folding.
        val installed = catalog?.exact(clean, sourceName).orEmpty()
        return (installed + bundled).distinctBy { it.id }
    }

    fun translationsFor(word: WordEntry): List<WordTranslation> {
        val reader = catalog ?: return LexiconData.translationsFor(word)
        // A matching spelling and part of speech do not establish matching senses.
        // Keep curated translations with their original entry; never merge homonyms.
        if (reader.byId(word.id) != null) return reader.translations(word.id)
        return LexiconData.translationsFor(word)
    }

    fun catalogWords(code: String, offset: Int, limit: Int = 100): List<WordEntry> =
        catalog?.browse(code, offset, limit).orEmpty()

    fun searchCatalogLanguage(code:String,query:String,scope:String,limit:Int): List<WordEntry> {
        val reader = catalog ?: return emptyList()
        val language = reader.info.languages.firstOrNull { it.code == code } ?: return emptyList()
        if (query.isBlank() || scope !in setOf("Words","Meanings","Examples")) return emptyList()
        return reader.search(query,scope,language.name,limit.coerceIn(1,1000),languageCode = code)
    }

    fun wordSources(word: WordEntry): List<String> = catalog?.sources(word.id).orEmpty()

    fun lookupCategoryTerm(term: String) = submitSearch(term, dictionaryLookup = true)

    /** A selected word must never resolve silently to an unrelated fuzzy match. */
    fun lookupSelectedText(text: String) {
        val term = text.trim()
        if (term.isEmpty()) return
        val catalogMatches = catalog?.exact(term).orEmpty()
        if (catalogMatches.size > 1) { lookupCategoryTerm(term); return }
        val exact = catalogMatches.firstOrNull() ?: LexiconData.dictionary.firstOrNull { it.word.equals(term, ignoreCase = true) }
            ?: runCatching { engine.lookup(term)?.let(::mapEngineEntry) }.getOrNull()
                ?.takeIf { it.word.equals(term, ignoreCase = true) }
        if (exact != null) {
            addRecentSearch(term)
            openWord(exact)
        } else {
            lookupCategoryTerm(term)
        }
    }

    fun openCollectionFilter(filter: String) {
        navigate(ScreenRoute.COLLECTIONS, collection = if (filter in setOf("All", "Favorites", "Bookmarks")) filter else "All")
    }

    private fun pronunciationTag(language:String):String? {
        val base = language.substringBefore(" (").trim()
        return if (base.equals("English", true)) speechContext?.getSharedPreferences("language_pair",0)?.getString("pronunciation","en-GB") ?: "en-GB" else
            LexiconData.thirtySixLanguages.firstOrNull { it.first.equals(base, true) }?.second?.let {
                when (it) { "no" -> "nb-NO"; "zh" -> "zh-CN"; else -> it }
            }
    }

    private fun installedVoices(speech:TextToSpeech,tag:String):List<android.speech.tts.Voice> {
        val requested = Locale.forLanguageTag(tag)
        val accepted = if (requested.language == "nb") setOf("nb","no","nn") else setOf(requested.language)
        return runCatching {
            speech.voices.orEmpty().filter {
                !it.isNetworkConnectionRequired && "notInstalled" !in it.features.orEmpty() &&
                    it.locale.language in accepted
            }.sortedWith(compareByDescending<android.speech.tts.Voice> {
                it.locale.toLanguageTag().equals(tag,true)
            }.thenByDescending { it.locale.language == requested.language }
                .thenByDescending { it.quality }.thenBy { it.name })
        }.getOrDefault(emptyList())
    }

    fun loadPronunciationVoices(language:String) {
        voiceLanguage = pronunciationTag(language)
        _speechVoiceLabels.value = emptyList()
        if (speechReady) publishPronunciationVoices() else prepareSpeech()
    }

    private fun publishPronunciationVoices() {
        val tag = voiceLanguage ?: return
        val speech = nativeSpeech ?: return
        _speechVoiceLabels.value = installedVoices(speech,tag).map {
            it.name to (it.locale.getDisplayName(Locale.getDefault()) + " · " + it.name)
        }
    }

    /** Pronounce only the actual entry's language using a locally available voice. */
    fun pronounce(word:String,language:String = "English") = pronounce(word,language,slow = false)

    fun pronounce(word:String,language:String,slow:Boolean,repetitions:Int = 1,voiceId:String? = null) {
        val clean = word.trim()
        if (clean.isEmpty()) return
        val tag = pronunciationTag(language) ?: run { speechUnavailable(); return }
        val request = SpeechRequest(clean,tag,slow,repetitions.coerceIn(1,3),voiceId)
        val existing = nativeSpeech
        if (existing != null && speechReady) { speakOffline(existing,request); return }
        pendingSpeech = request
        prepareSpeech()
    }

    private fun prepareSpeech() {
        if (nativeSpeech != null) return
        val ctx = speechContext ?: return
        nativeSpeech = TextToSpeech(ctx) { status ->
            Handler(Looper.getMainLooper()).post {
                val speech = nativeSpeech ?: return@post
                speechReady = status == TextToSpeech.SUCCESS
                val request = pendingSpeech
                pendingSpeech = null
                if (speechReady) {
                    publishPronunciationVoices()
                    if (request != null) speakOffline(speech,request)
                } else {
                    speech.shutdown()
                    nativeSpeech = null
                    _speechVoiceLabels.value = emptyList()
                    if (request != null) speechUnavailable()
                }
            }
        }
    }

    private fun speakOffline(speech:TextToSpeech,request:SpeechRequest) {
        val voices = installedVoices(speech,request.tag)
        val voice = if (request.voiceId == null) voices.firstOrNull() else voices.firstOrNull { it.name == request.voiceId }
        if (voice == null || speech.setVoice(voice) != TextToSpeech.SUCCESS ||
            speech.setSpeechRate(if (request.slow) 0.72f else 1f) != TextToSpeech.SUCCESS) {
            speechUnavailable(); return
        }
        repeat(request.repetitions) { index ->
            if (speech.speak(request.word,if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                    null,"lexicon-dictionary-word-" + index) != TextToSpeech.SUCCESS) {
                speech.stop(); speechUnavailable(); return
            }
        }
    }

    fun stopPronunciation() { pendingSpeech = null; nativeSpeech?.stop() }

    private fun speechUnavailable() {
        speechContext?.let { Toast.makeText(it, "No installed pronunciation voice for this language.", Toast.LENGTH_SHORT).show() }
    }

    fun toggleArticleBookmark(id: String) {
        if (LexiconData.articles.none { it.id == id }) return
        _uiState.update { s ->
            s.copy(bookmarkedArticleIds = if (id in s.bookmarkedArticleIds)
                s.bookmarkedArticleIds - id else s.bookmarkedArticleIds + id)
        }
        prefs?.saveArticleBookmarks(_uiState.value.bookmarkedArticleIds)
    }

    fun openWord(word: WordEntry) {
        navigate(ScreenRoute.WORD_DETAIL, word = word, expand36 = false)
    }

    fun openWordExpanded(word: WordEntry) {
        navigate(ScreenRoute.EXPANDED_EXPLORATION, word = word, expand36 = true)
    }

    fun closeWord() {
        _uiState.update { it.copy(selectedWord = null) }
    }

    fun openSearch() {
        navigate(ScreenRoute.SEARCH_DISCOVERY)
    }

    fun closeSearch() {
        _uiState.update { it.copy(searchOpen = false) }
    }

    fun updateBrowse(change: (BrowseState) -> BrowseState) {
        _uiState.update { it.copy(browse = change(it.browse)) }
    }

    fun setCollectionFilter(filter: String) {
        _uiState.update { it.copy(collectionFilter = filter) }
    }

    fun setDiscoveryDraft(q: String) {
        _uiState.update { it.copy(discoveryDraft = q) }
    }

    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun submitSearch(query: String, dictionaryLookup: Boolean = false) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val previous = _uiState.value
        if (dictionaryLookup) _uiState.update { it.copy(searchScopeTab = "All", filterLanguage = "All Languages",
            filterPos = "All Types", filterDifficulty = "Any Level", filterSort = "Relevance") }
        addRecentSearch(trimmed)
        val topMatch = searchWords(trimmed, limit = 1).firstOrNull()
        _uiState.update { current ->
            current.copy(
                searchQuery = trimmed,
                detailWord = topMatch ?: current.detailWord,
                selectedWord = null,
                route = ScreenRoute.SEARCH_RESULTS,
                pageId = if (!dictionaryLookup && previous.childPage == null && previous.route == ScreenRoute.SEARCH_RESULTS && previous.searchQuery == trimmed) previous.pageId else java.util.UUID.randomUUID().toString(),
                childPage = null,
                routeHistory = if (!dictionaryLookup && previous.childPage == null && previous.route == ScreenRoute.SEARCH_RESULTS && previous.searchQuery == trimmed)
                    previous.routeHistory else (previous.routeHistory + previous.route),
                readingHistory = if (!dictionaryLookup && previous.childPage == null && previous.route == ScreenRoute.SEARCH_RESULTS && previous.searchQuery == trimmed)
                    previous.readingHistory else (previous.readingHistory + previous.readingContext()),
                detailExpanded36 = false,
                searchOpen = false,
                activeTab = TabKey.DICTIONARY,
            )
        }
    }

    fun setSearchScopeTab(scope: String) {
        _uiState.update { state ->
            val language = state.filterLanguage
            val supported = LexiconData.idiomsAndPhrases.any { it.language == language }
            state.copy(searchScopeTab = scope,
                filterLanguage = if (scope == "Idioms" && !supported) "All Languages" else language)
        }
    }

    fun searchFilterOptions(which: String): List<String> = when (which) {
        "language" -> if (_uiState.value.searchScopeTab == "Idioms") {
            listOf("All Languages") + LexiconData.idiomsAndPhrases.map { it.language }.distinct().sorted()
        } else listOf("All Languages") + (LexiconData.dictionary
            .map { it.language.substringBefore(" (") } + _uiState.value.catalogInfo?.languages.orEmpty().map { it.name }).distinct().sorted()
        "pos" -> listOf("All Types") + (if (catalog == null) LexiconData.dictionary.map { it.partOfSpeech.label() }
            else PartOfSpeech.entries.map { it.label() }).distinct().sorted()
        "difficulty" -> listOf("Any Level") + LexiconData.dictionary
            .map { it.level }.distinct().sorted()
        "sort" -> listOf("Relevance", "Alphabetical")
        else -> emptyList()
    }

    fun selectSearchFilter(which: String, value: String) {
        if (value !in searchFilterOptions(which)) return
        _uiState.update { state ->
            when (which) {
                "language" -> state.copy(filterLanguage = value)
                "pos" -> state.copy(filterPos = value)
                "difficulty" -> state.copy(filterDifficulty = value)
                "sort" -> state.copy(filterSort = value)
                else -> state
            }
        }
    }

    fun cycleSearchFilter(which: String) {
        _uiState.update { s ->
            when (which) {
                "language" -> {
                    val opts = searchFilterOptions("language")
                    s.copy(filterLanguage = opts[(opts.indexOf(s.filterLanguage) + 1) % opts.size])
                }
                "pos" -> {
                    val opts = searchFilterOptions("pos")
                    s.copy(filterPos = opts[(opts.indexOf(s.filterPos) + 1) % opts.size])
                }
                "difficulty" -> {
                    val opts = listOf("Any Level") + LexiconData.dictionary
                        .map { it.level }.distinct().sorted()
                    s.copy(filterDifficulty = opts[(opts.indexOf(s.filterDifficulty) + 1) % opts.size])
                }
                else -> {
                    val opts = listOf("Relevance", "Alphabetical")
                    s.copy(filterSort = opts[(opts.indexOf(s.filterSort) + 1) % opts.size])
                }
            }
        }
    }

    fun discoverRandomWord() {
        val pool = LexiconData.dictionary
        val current = _uiState.value.detailWord.id
        val next = pool.filter { it.id != current }.randomOrNull() ?: LexiconData.serendipityEntry
        navigate(ScreenRoute.WORD_DETAIL, word = next)
    }

    fun toggleWordBuilder(open: Boolean) {
        _uiState.update { it.copy(wordBuilderOpen = open) }
    }

    fun portableVocabulary(): PortableVocabulary {
        val state = _uiState.value
        return PortableVocabulary(
            state.savedWordIds.distinct(), state.favoriteWordIds.distinct(),
            state.studyLists.filter { it.id.startsWith("sl_custom_") }
                .map { PortableStudyList(it.title, it.wordIds) },
            state.templates.filter { it.id.startsWith("tpl_") }
                .map { PortableTemplate(it.title, it.subtitle, it.category, it.starred, it.sampleWords) },
        )
    }

    /** Merge only missing content, preserving local records, progress and stable word references. */
    fun restorePortableVocabulary(backup: PortableVocabulary): VocabularyRestoreResult {
        val current = _uiState.value
        val saved = backup.savedWordIds.distinct().filterNot { it in current.savedWordIds }
        val favorites = backup.favoriteWordIds.distinct().filterNot { it in current.favoriteWordIds }
        val listKeys = current.studyLists.map { PortableStudyList(it.title, it.wordIds) }.toMutableSet()
        val newLists = backup.studyLists.filter { listKeys.add(it) }.map { list ->
            StudyListItem("sl_custom_" + java.util.UUID.randomUUID(), list.title, list.wordIds.size, 0,
                "ill_thumb_books", list.wordIds)
        }
        val templateKeys = current.templates.map {
            PortableTemplate(it.title, it.subtitle, it.category, it.starred, it.sampleWords)
        }.toMutableSet()
        val newTemplates = backup.templates.filter { templateKeys.add(it) }.map { template ->
            VocabTemplate("tpl_" + java.util.UUID.randomUUID(), template.title, template.subtitle,
                template.category, when (template.category) {
                    TemplateCategory.LEARNING -> "ill_tpl_daily"
                    TemplateCategory.EXAM -> "ill_tpl_exam"
                    TemplateCategory.DAILY_LIFE -> "ill_tpl_travel"
                    TemplateCategory.WRITING -> "ill_tpl_write"
                }, template.starred, template.sampleWords)
        }
        if (saved.isNotEmpty() || favorites.isNotEmpty() || newLists.isNotEmpty() || newTemplates.isNotEmpty()) {
            _uiState.update { state ->
                state.copy(savedWordIds = state.savedWordIds + saved,
                    favoriteWordIds = state.favoriteWordIds + favorites,
                    studyLists = state.studyLists + newLists, templates = newTemplates + state.templates)
            }
            val updated = _uiState.value
            prefs?.saveSavedIds(updated.savedWordIds)
            prefs?.saveFavoriteIds(updated.favoriteWordIds)
            prefs?.saveStudyLists(updated.studyLists)
            prefs?.saveTemplates(updated.templates)
        }
        return VocabularyRestoreResult(saved.size, favorites.size, newLists.size, newTemplates.size)
    }

    fun toggleSave(id: String) {
        _uiState.update { s ->
            val next = if (s.savedWordIds.contains(id)) s.savedWordIds - id else listOf(id) + s.savedWordIds
            prefs?.saveSavedIds(next)
            s.copy(savedWordIds = next)
        }
    }

    fun toggleFavorite(id: String) {
        _uiState.update { s ->
            val next = if (s.favoriteWordIds.contains(id)) s.favoriteWordIds - id else listOf(id) + s.favoriteWordIds
            s.copy(favoriteWordIds = next)
        }
        prefs?.saveFavoriteIds(_uiState.value.favoriteWordIds)
    }

    fun isSaved(id: String): Boolean = _uiState.value.savedWordIds.contains(id)
    fun isFavorite(id: String): Boolean = _uiState.value.favoriteWordIds.contains(id)

    fun addNote(category: NoteCategory, title: String, body: String, linkedWordIds: List<String> = emptyList()): NoteItem {
        val cleanTitle = title.trim().ifEmpty { "Untitled Note" }
        val cleanBody = body.trim()
        val today = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
        val item = NoteItem(
            id = "note_${java.util.UUID.randomUUID()}",
            category = category,
            title = cleanTitle,
            body = cleanBody,
            dateLabel = today,
            updatedAt = System.currentTimeMillis(),
            bookmarked = false,
            illustration = when (category) {
                NoteCategory.WORD_NOTE -> "ill_note_flowers"
                NoteCategory.STUDY -> "ill_col_bookmarks"
                NoteCategory.PERSONAL -> "ill_col_notes"
                NoteCategory.IDEA -> "ill_note_lantern"
            },
            linkedWordIds = linkedWordIds.filter { it.isNotBlank() }.distinct(),
        )
        _uiState.update { it.copy(notes = listOf(item) + it.notes) }
        prefs?.saveNotes(_uiState.value.notes)
        return item
    }

    /** Restore without replacing existing notes; persist the batch once. */
    fun restorePortableNotes(records: List<PortableNoteRecord>, legacy: Boolean): Int {
        val current = _uiState.value.notes
        val existing = current.map(PortableNoteRecord::from).toMutableSet()
        val contentKeys = current.map { Triple(it.category, it.title.trim(), it.body.trim()) }.toMutableSet()
        val today = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
        val additions = records.mapNotNull { raw ->
            val record = raw.normalized()
            if (record.title.isBlank()) return@mapNotNull null
            if (legacy) {
                if (!contentKeys.add(Triple(record.category, record.title, record.body.trim()))) return@mapNotNull null
            } else if (!existing.add(record)) return@mapNotNull null
            NoteItem(
                id = "note_${java.util.UUID.randomUUID()}",
                category = record.category,
                title = record.title,
                body = record.body,
                dateLabel = today,
                bookmarked = record.bookmarked,
                illustration = when (record.category) {
                    NoteCategory.WORD_NOTE -> "ill_note_flowers"
                    NoteCategory.STUDY -> "ill_col_bookmarks"
                    NoteCategory.PERSONAL -> "ill_col_notes"
                    NoteCategory.IDEA -> "ill_note_lantern"
                },
                linkedWordIds = record.linkedWordIds,
                attachments = record.attachments,
            )
        }
        if (additions.isNotEmpty()) {
            _uiState.update { it.copy(notes = additions + it.notes) }
            prefs?.saveNotes(_uiState.value.notes)
        }
        return additions.size
    }

    fun toggleNoteBookmark(noteId: String) {
        _uiState.update { s ->
            s.copy(notes = s.notes.map { if (it.id == noteId) it.copy(bookmarked = !it.bookmarked) else it })
        }
        prefs?.saveNotes(_uiState.value.notes)
    }

    fun updateNote(noteId: String, title: String, body: String) {
        _uiState.update { state ->
            state.copy(notes = state.notes.map { note ->
                if (note.id == noteId) note.copy(title = title.trim(), body = body.trim()) else note
            })
        }
        prefs?.saveNotes(_uiState.value.notes)
    }

    fun updateNotebook(noteId:String,title:String,body:String,linkedWordIds:List<String>) {
        _uiState.update { state ->
            state.copy(notes = state.notes.map { note ->
                if (note.id == noteId) {
                    val nextTitle = title.trim().ifBlank { note.title }
                    val links = linkedWordIds.distinct()
                    if (note.title == nextTitle && note.body == body && note.linkedWordIds == links) note
                    else note.copy(title = nextTitle,body = body,linkedWordIds = links,updatedAt = System.currentTimeMillis())
                } else note
            })
        }
        prefs?.saveNotes(_uiState.value.notes)
    }

    fun addNoteAttachment(noteId: String, name: String, text: String, description: String): Boolean {
        val note = _uiState.value.notes.firstOrNull { it.id == noteId } ?: return false
        val attachment = NoteAttachment(java.util.UUID.randomUUID().toString(),name,text,description)
        if (!attachment.valid() || note.attachments.size >= 5 ||
            note.attachments.any { it.name == name && it.text == text && it.sourceDescription == description }) return false
        _uiState.update { state -> state.copy(notes = state.notes.map {
            if (it.id == noteId) it.copy(attachments = it.attachments + attachment, updatedAt = System.currentTimeMillis()) else it
        }) }
        prefs?.saveNotes(_uiState.value.notes)
        return true
    }

    fun removeNoteAttachment(noteId: String, attachmentId: String): Boolean {
        val note = _uiState.value.notes.firstOrNull { it.id == noteId } ?: return false
        if (note.attachments.none { it.id == attachmentId }) return false
        _uiState.update { state -> state.copy(notes = state.notes.map {
            if (it.id == noteId) it.copy(attachments = it.attachments.filterNot { a -> a.id == attachmentId },
                updatedAt = System.currentTimeMillis()) else it
        }) }
        prefs?.saveNotes(_uiState.value.notes)
        return true
    }

    fun deleteNote(noteId: String) {
        _uiState.update { s -> s.copy(notes = s.notes.filterNot { it.id == noteId }) }
        prefs?.saveNotes(_uiState.value.notes)
    }

    /** Keep a chosen word's exact identity; refuse ambiguous or unresolved typed words. */
    fun createStudyList(title: String, words: String, initialWordId: String? = null): Boolean = createStudyListRecord(title, words, initialWordId) != null

    fun createStudyListRecord(title: String, words: String, initialWordId: String? = null): StudyListItem? {
        val name = title.trim()
        if (name.isBlank()) return null
        val ids = linkedSetOf<String>()
        if (initialWordId != null) {
            if (resolveWord(initialWordId) == null) return null
            ids.add(initialWordId)
        }
        if (words.isBlank() && initialWordId == null) {
            for (id in _uiState.value.savedWordIds) {
                if (resolveWord(id) == null) return null
                ids.add(id)
            }
        } else {
            for (token in words.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }) {
                val matches = catalog?.exact(token).orEmpty()
                if (matches.size > 1) return null
                val curated = LexiconData.dictionary.filter { it.word.equals(token, ignoreCase = true) }
                if (matches.isEmpty() && curated.size > 1) return null
                val entry = matches.singleOrNull()
                    ?: curated.singleOrNull()
                    ?: runCatching { engine.lookup(token)?.let(::mapEngineEntry) }.getOrNull()
                        ?.takeIf { it.word.equals(token, ignoreCase = true) }
                    ?: return null
                ids.add(entry.id)
            }
        }
        return createStudyListFromIds(name,ids.toList())
    }

    fun createStudyListFromIds(title:String, wordIds:List<String>): StudyListItem? {
        val name = title.trim()
        val ids = wordIds.distinct()
        if (name.isBlank() || name.length > 160 || ids.isEmpty() || ids.size > 5000 ||
            ids.any { resolveWord(it) == null } || _uiState.value.studyLists.size >= 200) return null
        val list = StudyListItem(
            id = "sl_custom_" + java.util.UUID.randomUUID().toString(),
            title = name, totalWords = ids.size, completedWords = 0,
            thumbnail = "ill_thumb_books", wordIds = ids,
        )
        _uiState.update { it.copy(studyLists = it.studyLists + list) }
        prefs?.saveStudyLists(_uiState.value.studyLists)
        return list
    }

    fun addWordToStudyList(listId: String, wordId: String): Boolean {
        if (resolveWord(wordId) == null) return false
        val current = _uiState.value.studyLists.firstOrNull { it.id == listId } ?: return false
        if (wordId in current.wordIds) return false
        _uiState.update { s -> s.copy(studyLists = s.studyLists.map { if (it.id == listId) it.appendingWord(wordId) else it }) }
        prefs?.saveStudyLists(_uiState.value.studyLists)
        return true
    }

    fun renameStudyList(id: String, title: String) {
        val name = title.trim()
        if (name.isEmpty()) return
        _uiState.update { s -> s.copy(studyLists = s.studyLists.map { if (it.id == id) it.copy(title = name) else it }) }
        prefs?.saveStudyLists(_uiState.value.studyLists)
    }

    fun removeWordFromStudyList(listId: String, wordId: String) {
        _uiState.update { s -> s.copy(studyLists = s.studyLists.map { if (it.id == listId) it.removingWord(wordId) else it }) }
        prefs?.saveStudyLists(_uiState.value.studyLists)
    }

    fun resetStudyList(id: String) {
        _uiState.update { s ->
            s.copy(studyLists = s.studyLists.map {
                if (it.id == id) it.copy(completedWords = 0) else it
            })
        }
        prefs?.saveStudyLists(_uiState.value.studyLists)
    }

    fun deleteStudyList(id: String) {
        if (!id.startsWith("sl_custom_")) return
        _uiState.update { s -> s.copy(studyLists = s.studyLists.filterNot { it.id == id }) }
        prefs?.saveStudyLists(_uiState.value.studyLists)
    }

    /** Refresh local-calendar progress even when the process survives midnight. */
    fun setDailyStudyGoal(value:Int) {
        val goal = value.coerceIn(1,50)
        speechContext?.getSharedPreferences("learning",Context.MODE_PRIVATE)?.edit()?.putInt("dailyGoal",goal)?.apply()
        _uiState.update { it.copy(todayGoalWords = goal) }
    }

    fun refreshStudyDay() {
        val store = prefs ?: return
        val count = store.loadTodayStudied()
        val streak = store.loadDayStreak()
        _uiState.update { it.copy(todayStudiedWords = count, dayStreak = streak) }
    }

    fun advanceStudyList(listId: String) {
        refreshStudyDay()
        val current = _uiState.value.studyLists.firstOrNull { it.id == listId } ?: return
        if (current.completedWords >= current.wordIds.size || current.wordIds.isEmpty()) return
        val streak = prefs?.recordStudyAndGetStreak() ?: _uiState.value.dayStreak.coerceAtLeast(1)
        _uiState.update { s ->
            s.copy(
                studyLists = s.studyLists.map { sl ->
                    if (sl.id == listId) sl.copy(completedWords = (sl.completedWords + 1).coerceAtMost(sl.wordIds.size)) else sl
                },
                todayStudiedWords = (s.todayStudiedWords.coerceIn(0, 999999) + 1),
                dayStreak = streak,
            )
        }
        prefs?.saveStudyProgress(_uiState.value.studyLists)
        prefs?.saveStudyLists(_uiState.value.studyLists)
        prefs?.saveTodayStudied(_uiState.value.todayStudiedWords)
    }

    fun createCustomTemplate(title: String, subtitle: String, category: TemplateCategory, sampleText: String = ""): VocabTemplate {
        val tpl = VocabTemplate(
            id = "tpl_${java.util.UUID.randomUUID()}",
            title = title.trim().ifEmpty { "Countryside Journal" },
            subtitle = subtitle.trim(),
            sampleWords = templateWords(sampleText),
            category = category,
            illustration = "ill_tpl_write",
            starred = true,
        )
        _uiState.update { it.copy(templates = listOf(tpl) + it.templates) }
        prefs?.saveTemplates(_uiState.value.templates)
        return tpl
    }

    fun updateCustomTemplate(id: String, title: String, subtitle: String, category: TemplateCategory, sampleText: String) {
        if (!id.startsWith("tpl_") || title.isBlank()) return
        val words = templateWords(sampleText)
        _uiState.update { s -> s.copy(templates = s.templates.map {
            if (it.id == id) it.copy(title = title.trim(), subtitle = subtitle.trim(), category = category, sampleWords = words) else it
        }) }
        prefs?.saveTemplates(_uiState.value.templates)
    }

    fun deleteCustomTemplate(id: String) {
        if (!id.startsWith("tpl_")) return
        _uiState.update { s -> s.copy(templates = s.templates.filterNot { it.id == id }) }
        prefs?.saveTemplates(_uiState.value.templates)
    }

    fun toggleTemplateStar(id: String) {
        _uiState.update { s ->
            s.copy(templates = s.templates.map { if (it.id == id) it.copy(starred = !it.starred) else it })
        }
        prefs?.saveTemplates(_uiState.value.templates)
    }

    fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        val state = _uiState.value
        if (trimmed.isEmpty() || !state.recordsSearchHistory || state.privateFocus || !state.activityEnabled) return
        _uiState.update { s ->
            val next = (listOf(trimmed) + s.recentSearches.filter {
                !it.equals(trimmed, ignoreCase = true)
            }).take(8)
            val dates = (s.recentSearchDates + (trimmed to System.currentTimeMillis())).filterKeys { it in next }
            s.copy(recentSearches = next,recentSearchDates = dates)
        }
        val current = _uiState.value
        prefs?.saveRecentSearches(current.recentSearches,current.recentSearchDates)
    }

    fun forgetSearch(term:String) {
        _uiState.update { s -> s.copy(recentSearches = s.recentSearches.filterNot { it == term },recentSearchDates = s.recentSearchDates - term) }
        val current = _uiState.value
        prefs?.saveRecentSearches(current.recentSearches,current.recentSearchDates)
    }
    fun forgetViewedWord(id:String) {
        _uiState.update { s -> s.copy(recentlyViewedIds = s.recentlyViewedIds.filterNot { it == id },recentlyViewedDates = s.recentlyViewedDates - id) }
        val current = _uiState.value
        prefs?.saveViewedIds(current.recentlyViewedIds,current.recentlyViewedDates)
    }

    fun setHistoryRecording(searches:Boolean,viewed:Boolean) {
        _uiState.update { it.copy(recordsSearchHistory = searches,recordsViewedHistory = viewed) }
        prefs?.saveHistoryPreferences(searches,viewed)
    }

    fun clearViewedHistory() {
        _uiState.update { it.copy(recentlyViewedIds = emptyList(),recentlyViewedDates = emptyMap()) }
        prefs?.saveViewedIds(emptyList(),emptyMap())
    }

    fun clearRecentSearches() {
        _uiState.update { it.copy(recentSearches = emptyList(),recentSearchDates = emptyMap()) }
        prefs?.saveRecentSearches(emptyList(),emptyMap())
    }

    fun clearPopularSearches() {
        _uiState.update { it.copy(popularSearches = emptyList()) }
    }

    fun restorePopularSearches() {
        _uiState.update {
            it.copy(popularSearches = listOf("serendipity", "eloquence", "nostalgia", "tranquility", "wanderlust"))
        }
    }

    fun toggleTheme() {
        setDarkMode(!_uiState.value.isDark)
    }

    fun searchWords(query: String, limit: Int = 12): List<WordEntry> {
        val q = query.trim()
        if (q.isEmpty() || limit <= 0) return emptyList()

        val s = _uiState.value
        val catalogResults = if (s.filterDifficulty == "Any Level")
            catalog?.search(q, s.searchScopeTab, s.filterLanguage, limit, s.filterPos).orEmpty()
        else emptyList()
        val out = LinkedHashMap<String, WordEntry>()

        runCatching {
            engine.lookup(q)?.let { e ->
                val mapped = mapEngineEntry(e)
                out[mapped.id] = mapped
            }
            engine.fuzzySearch(q, maxDistance = 2, limit = limit).forEach { sr ->
                val mapped = mapEngineEntry(sr.entry)
                out.putIfAbsent(mapped.id, mapped)
            }
        }

        LexiconData.searchWords(q, limit = LexiconData.dictionary.size).forEach { w ->
            out.putIfAbsent(w.id, w)
        }
        if (s.searchScopeTab == "Examples") {
            LexiconData.dictionary.filter { w ->
                w.examples.any { it.contains(q, ignoreCase = true) }
            }.forEach { out.putIfAbsent(it.id, it) }
        }

        var list = out.values.toList()
        list = when (s.searchScopeTab) {
            "Words" -> list.filter { it.word.contains(q, ignoreCase = true) }
            "Meanings" -> list.filter { it.definitions.any { d -> d.contains(q, ignoreCase = true) } }
            "Examples" -> list.filter { it.examples.any { e -> e.contains(q, ignoreCase = true) } }
            "Idioms" -> emptyList()
            else -> list
        }
        if (s.filterLanguage != "All Languages") {
            list = list.filter { it.language.contains(s.filterLanguage, ignoreCase = true) }
        }
        if (s.filterPos != "All Types") {
            list = list.filter { it.partOfSpeech.label().equals(s.filterPos, ignoreCase = true) }
        }
        if (s.filterDifficulty != "Any Level") {
            list = list.filter { it.level.equals(s.filterDifficulty, ignoreCase = true) }
        }
        fun identity(entry: WordEntry) = Triple(entry.word.lowercase(Locale.ROOT),
            entry.language.substringBefore(" (").trim().lowercase(Locale.ROOT), entry.partOfSpeechLabel.lowercase(Locale.ROOT))
        val catalogIdentities = catalogResults.map(::identity).toSet()
        list = (catalogResults + list.filter { identity(it) !in catalogIdentities }).distinctBy { it.id }
        if (s.filterSort == "Alphabetical") {
            list = list.sortedBy { it.word.lowercase(Locale.ROOT) }
        }
        return list.take(limit)
    }

    private fun mapEngineEntry(e: EngineWordEntry): WordEntry {
        LexiconData.getWordById(e.id)?.let { return it }
        val pos = PartOfSpeech.entries.firstOrNull {
            it.label().equals(e.partOfSpeech, ignoreCase = true)
        } ?: PartOfSpeech.OTHER
        return WordEntry(
            id = e.id,
            word = e.word,
            phonetic = e.phonetic,
            partOfSpeech = pos,
            definitions = e.definitions,
            etymology = e.etymology,
            synonyms = e.synonyms,
            antonyms = e.antonyms,
            examples = e.examples,
            language = e.language,
            originPeriod = "", frequency = "", level = "", sourcePartOfSpeech = e.partOfSpeech,
        )
    }

    override fun onCleared() {
        nativeSpeech?.stop()
        nativeSpeech?.shutdown()
        nativeSpeech = null
        pendingSpeech = null
        speechReady = false
        catalog?.close()
        catalog = null
        runCatching { engine.close() }
        super.onCleared()
    }
}


internal fun templateWords(text: String): List<String> =
    text.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        .distinctBy { it.lowercase(Locale.ROOT) }
