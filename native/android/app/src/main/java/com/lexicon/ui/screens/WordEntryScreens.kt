package com.lexicon.ui.screens

import androidx.compose.ui.platform.testTag

import com.lexicon.data.ChildPage
import com.lexicon.data.ChildKind

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.LexiconData
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.ScreenRoute
import com.lexicon.data.WordEntry
import com.lexicon.ui.components.BotanicalSectionTitle
import com.lexicon.ui.components.paperWash
import com.lexicon.ui.components.CountrysideHeroHeader
import com.lexicon.ui.components.CountrysidePainting
import com.lexicon.ui.components.CountrysideQuoteBanner
import com.lexicon.ui.components.CountrysideSearchPill
import com.lexicon.ui.components.LeafSprig
import com.lexicon.ui.components.resolveCountrysideDrawable
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.BrandGreen
import com.lexicon.ui.theme.CardSurface
import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkBackground
import com.lexicon.ui.theme.DarkCard
import com.lexicon.ui.theme.DarkChipBorder
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DarkHighlight
import com.lexicon.ui.theme.DarkMutedForeground
import com.lexicon.ui.theme.DeepForest
import com.lexicon.ui.theme.DisplayFontFamily
import com.lexicon.ui.theme.LongFontFamily
import com.lexicon.ui.theme.OldWoodGold
import com.lexicon.ui.theme.WarmCream
import com.lexicon.ui.theme.WarmGrey

@Composable
fun ExpandedExplorationScreen(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The approved Expanded Exploration reference is a complete word-detail
    // reading page, not Dictionary Home. Only the explicit translations route
    // opens the 36-language directory below.
    if (!state.detailExpanded36) {
        WordDetailProfileScreen(viewModel = viewModel)
        return
    }
    val isDark = state.isDark
    val word = state.detailWord
    val bg = if (isDark) DarkBackground else WarmCream
    val cardBg = if (isDark) DarkCard else CardSurface
    val border = if (isDark) DarkChipBorder else DeepForest.copy(alpha = 0.11f)
    val fg = if (isDark) DarkForeground else DeepForest
    val muted = if (isDark) DarkMutedForeground else WarmGrey
    val accent = if (isDark) DarkAccent else OldWoodGold

    var query by remember { mutableStateOf("") }
    var showAll36 by remember(state.detailExpanded36) { mutableStateOf(state.detailExpanded36) }
    val translations = remember(word.id, state.catalogInfo) { viewModel.translationsFor(word) }
    val churchRes = resolveCountrysideDrawable("ill_banner_church", isDark, "dictionary-panorama")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            ,
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hero") {
            CountrysideHeroHeader(
                title = "Dictionary",
                subtitle = "Look up any word, anytime.",
                illustrationBase = "ill_hero_cottage",
                isDark = isDark,
                onHistoryClick = { viewModel.openChild(ChildPage(ChildKind.HISTORY)) },
                onBack = if (state.routeHistory.isNotEmpty()) ({ viewModel.navigateBack() }) else null,
                onLogoToggleTheme = { viewModel.toggleTheme() },
                heroHeight = 142.dp,
            )
        }

        item(key = "search") {
            CountrysideSearchPill(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search for a word...",
                isDark = isDark,
                showFilter = true,
                onFilterClick = { showAll36 = !showAll36 },
                onSubmit = { if (query.isNotBlank()) viewModel.lookupCategoryTerm(query) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // Popular Searches
        item(key = "popular_searches") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BotanicalSectionTitle(
                    title = "Popular Searches",
                    isDark = isDark,
                    actionLabel = if (state.popularSearches.isEmpty()) "Restore" else "Clear All",
                    isClearAction = state.popularSearches.isNotEmpty(),
                    onAction = {
                        if (state.popularSearches.isEmpty()) viewModel.restorePopularSearches()
                        else viewModel.clearPopularSearches()
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                if (state.popularSearches.isNotEmpty()) {
                    val scroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scroll)
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        state.popularSearches.forEach { term ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .border(1.dp, border, CircleShape)
                                    .clickable { viewModel.lookupCategoryTerm(term) }
                                    .padding(horizontal = 13.dp, vertical = 6.dp),
                            ) {
                                Text(term, color = fg, style = TextStyle(fontFamily = BodyFontFamily, fontSize = 11.5.sp))
                            }
                        }
                    }
                }
            }
        }

        // Stacked Books & Daisies Quote Card
        item(key = "books_quote") {
            CountrysideQuoteBanner(
                quote = "Words are doors to new worlds.",
                attribution = "Lexora",
                illustrationBase = "ill_books_daisies",
                isDark = isDark,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // Progressively Expandable 36-Language Word Exploration Panel
        item(key = "expanded_36_panel") {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAll36 = !showAll36 },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Language, contentDescription = null, tint = if (isDark) DarkAccent else BrandGreen, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "${word.word} · ${translations.map { it.code }.distinct().size} available languages",
                                color = fg,
                                style = TextStyle(fontFamily = DisplayFontFamily, fontSize = 15.5.sp),
                            )
                            Text(
                                text = "${word.phonetic} · ${if (showAll36) "Hide translations" else "View available translations"}",
                                color = muted,
                                style = TextStyle(fontFamily = BodyFontFamily, fontSize = 10.5.sp),
                            )
                        }
                    }
                    Text(
                        text = if (showAll36) "Collapse" else "Expand →",
                        color = if (isDark) DarkAccent else BrandGreen,
                        style = TextStyle(fontFamily = BodyFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp),
                    )
                }

                if (translations.isEmpty()) {
                    Text(
                        "This word has no offline translations yet.",
                        color = muted,
                        style = TextStyle(fontFamily = BodyFontFamily, fontSize = 11.sp),
                    )
                }
                val visibleTranslations = if (showAll36) translations else translations.take(4)
                // One column on compact phones: never truncate long translated words.
                val translationColumns = if (
                    androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 390
                ) 1 else 2
                visibleTranslations.chunked(translationColumns).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        pair.forEach { tr ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg.copy(alpha = 0.65f))
                                    .border(1.dp, border, RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button) { viewModel.openChild(ChildPage(ChildKind.TRANSLATION, tr.identity), word) }
                                    .heightIn(min = 44.dp)
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                            ) {
                                Text("${tr.language} (${tr.code.uppercase()})", color = muted, style = TextStyle(fontFamily = BodyFontFamily, fontSize = 9.sp))
                                Text(tr.translated, color = fg, style = TextStyle(fontFamily = DisplayFontFamily, fontSize = 12.sp))
                                if (tr.sense.isNotBlank()) Text(tr.sense, color = muted, style = TextStyle(fontFamily = BodyFontFamily, fontSize = 10.sp))
                            }
                        }
                    }
                }
            }
        }

        // Recently Searched cards
        item(key = "recently_searched") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BotanicalSectionTitle(
                    title = "Recently viewed",
                    isDark = isDark,
                    actionLabel = "View all",
                    onAction = { viewModel.openChild(ChildPage(ChildKind.HISTORY)) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    state.recentlyViewedIds.forEach { id ->
                        val entry = viewModel.resolveWord(id) ?: return@forEach
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, border, RoundedCornerShape(14.dp))
                                .clickable { viewModel.openWord(entry) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.word.lowercase(), color = fg, style = TextStyle(fontFamily = DisplayFontFamily, fontSize = 15.sp))
                                Text("${entry.partOfSpeechLabel}  •  ${entry.phonetic}", color = muted, style = TextStyle(fontFamily = BodyFontFamily, fontStyle = FontStyle.Italic, fontSize = 11.sp))
                            }
                            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Quick Access 4-tile box
        item(key = "quick_access") {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, border, RoundedCornerShape(16.dp))
                    .padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Column {
                        Text("Quick Access", color = fg, style = TextStyle(fontFamily = DisplayFontFamily, fontSize = 15.sp))
                        Text("Jump to useful tools and features.", color = muted, style = TextStyle(fontFamily = BodyFontFamily, fontSize = 10.5.sp))
                    }
                }
                val qaItems = listOf(
                    Triple("Word of\nthe Day", Icons.AutoMirrored.Outlined.MenuBook, ScreenRoute.WORD_OF_THE_DAY),
                    Triple("Favourite\nWords", Icons.Outlined.StarOutline, ScreenRoute.COLLECTIONS),
                    Triple("Bookmarks", Icons.Outlined.BookmarkBorder, ScreenRoute.COLLECTIONS),
                    Triple("Study\nLists", Icons.Outlined.Description, ScreenRoute.STUDY_LISTS),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    qaItems.forEach { (label, ic, target) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bg.copy(alpha = 0.65f))
                                .border(1.dp, border, RoundedCornerShape(12.dp))
                                .clickable { viewModel.navigate(target) }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(ic, contentDescription = null, tint = if (isDark) DarkAccent else BrandGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(label, color = fg, style = TextStyle(fontFamily = BodyFontFamily, fontSize = 9.5.sp, lineHeight = 11.5.sp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            }
        }

        // Panoramic English church meadow strip
        item(key = "church_panorama") {
            Image(
                painter = churchRes,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .aspectRatio(1440f / 450f),
            )
        }
    }
}
