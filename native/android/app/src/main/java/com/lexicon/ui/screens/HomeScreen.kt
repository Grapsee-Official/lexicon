package com.lexicon.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.BuildConfig
import androidx.compose.ui.platform.LocalContext
import com.lexicon.data.LexiconData
import com.lexicon.data.LexiconViewModel

@Composable
fun HomeScreen(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Match the canonical Wanderlust reference during explicit debug captures;
    // ordinary users retain the correctly rotating daily-word feature.
    val isCapture = BuildConfig.DEBUG &&
        ((context as? android.app.Activity)?.intent?.hasExtra("lexicon_screen") == true)
    val libraryFixture = if (isCapture) (context as? android.app.Activity)
        ?.intent?.getStringExtra("lexicon_screen") else null
    // Library state lives in the ViewModel (mirrors iOS) so Explore can open
    // it directly; the debug-capture fixture seeds it once on first composition.
    LaunchedEffect(libraryFixture) {
        when (libraryFixture) {
            "library" -> viewModel.openLibrary()
            "library_article" -> viewModel.openLibraryArticle(LexiconData.articles.firstOrNull()?.id ?: "")
        }
    }
    val articleToRead = LexiconData.articles.firstOrNull { it.id == state.libraryArticleId }

    if (state.libraryOpen) {
        LibraryReaderScreen(
            selectedArticle = articleToRead,
            articles = LexiconData.articles,
            bookmarkedArticleIds = state.bookmarkedArticleIds,
            isDark = state.isDark,
            onSelect = { viewModel.selectLibraryArticle(it?.id) },
            onBack = { viewModel.selectLibraryArticle(null) },
            onToggleBookmark = { viewModel.toggleArticleBookmark(it) },
            onDismiss = { viewModel.closeLibrary() },
        )
        return
    }

    IllustratedHome(viewModel, night = state.isDark, isCapture = isCapture)
}
