package com.lexicon.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconViewModel
import com.lexicon.data.ScreenRoute
import com.lexicon.ui.components.BotanicalSectionTitle
import com.lexicon.ui.components.CountrysideFilterPills
import com.lexicon.ui.components.CountrysideSearchPill
import com.lexicon.ui.components.LibraryToolbar
import com.lexicon.ui.theme.*

@Composable
fun CollectionsHubScreen(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = state.isDark
    val cardBg = if (isDark) DarkCard else Color(0xFFFFF8EA).copy(alpha = .17f)
    val border = if (isDark) DarkChipBorder else OldWoodGold.copy(alpha = .28f)
    val fg = if (isDark) DarkForeground else DeepForest
    val muted = if (isDark) DarkMutedForeground else WarmGrey
    val accent = if (isDark) DarkHighlight else OldWoodGold
    fun Modifier.shelfSurface(radius: Int): Modifier {
        val shape = RoundedCornerShape(radius.dp)
        return clip(shape).then(if (isDark) Modifier.nightPanel(NightPaper.Library, shape, state.highContrast)
            else Modifier.background(cardBg).border(1.dp, border, shape))
    }

    val query = state.browse.collectionQuery
    val filter = state.collectionFilter
    val shelfPrefs = LocalContext.current.getSharedPreferences("personal_shelves",0)
    val personalShelves = remember(shelfPrefs) { readShelves(shelfPrefs) }
    val showAllRecent = state.browse.collectionShowAll
    var showCategoryPicker by remember { mutableStateOf(false) }

    val filterItems = listOf(
        "All" to null,
        "Favorites" to Icons.Outlined.FavoriteBorder,
        "Bookmarks" to Icons.Outlined.BookmarkBorder,
        "Notes" to Icons.Outlined.Description,
        "Study Lists" to Icons.Outlined.School,
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize().folioPaper(isDark, state.highContrast),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "toolbar") {
            LibraryToolbar(
                title = "Collections",
                isDark = isDark,
                onHistoryClick = { viewModel.openChild(ChildPage(ChildKind.HISTORY)) },
                onBack = if (state.routeHistory.isNotEmpty()) ({ viewModel.navigateBack() }) else null,
                onLogoToggleTheme = { viewModel.toggleTheme() },
                bottomContent = {
                    CountrysideSearchPill(
                        value = query,
                        onValueChange = { viewModel.updateBrowse { previous -> previous.copy(collectionQuery = it) } },
                        placeholder = "Search in your collections...",
                        isDark = isDark,
                        showFilter = true,
                        onFilterClick = { showCategoryPicker = !showCategoryPicker },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                },
            )
        }
        if (showCategoryPicker) item(key = "inline-filter") {
            InlineLibraryFilter("Collection filter",listOf("All","Favorites","Bookmarks"),filter,fg,
                onChoose = { option -> viewModel.setCollectionFilter(option); showCategoryPicker = false },
                onClose = { showCategoryPicker = false })
        }

        item(key = "pills") {
            CountrysideFilterPills(
                items = filterItems,
                selected = filter,
                isDark = isDark,
                onSelect = { selected ->
                    when (selected) {
                        // Study Lists has no in-place segment (its hub is a
                        // destination); Notes filters Recently Added below.
                        "Study Lists" -> viewModel.navigate(ScreenRoute.STUDY_LISTS)
                        else -> viewModel.setCollectionFilter(selected)
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item(key = "explore-saved") {
            ExploreBookmarksLink(viewModel)
        }

        // My Collections 2x2 Grid (Favorites, Bookmarks, My Notes, Study List)
        item(key = "grid") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BotanicalSectionTitle(
                    title = "My Collections",
                    isDark = isDark,
                    sprigAfterTitle = true,
                    actionLabel = null,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                val cards = listOf(
                    QuadCollectionSpec("Favourites", if (state.favoriteWordIds.size == 1) "1 word" else "${state.favoriteWordIds.size} words", Icons.Outlined.FavoriteBorder) {
                        viewModel.openChild(ChildPage(ChildKind.COLLECTION, "Favorites"))
                    },
                    QuadCollectionSpec("Bookmarks", if (state.savedWordIds.size == 1) "1 word" else "${state.savedWordIds.size} words", Icons.Outlined.BookmarkBorder) {
                        viewModel.openChild(ChildPage(ChildKind.COLLECTION, "Bookmarks"))
                    },
                    QuadCollectionSpec("My Notes", "${state.notes.size} notes", Icons.Outlined.Description) {
                        viewModel.navigate(ScreenRoute.MY_NOTES)
                    },
                    QuadCollectionSpec("Study List", "${state.studyLists.sumOf { it.totalWords }} words", Icons.Outlined.School) {
                        viewModel.navigate(ScreenRoute.STUDY_LISTS)
                    },
                )
                val titleStyle = TextStyle(fontFamily = DisplayFontFamily, fontSize = 17.sp)
                val measurer = rememberTextMeasurer()
                val widest = cards.maxOf { measurer.measure(it.title, titleStyle, softWrap = false).size.width }
                val padding = 14.dp
                val separation = 12.dp
                val symbol = 22.dp
                val chevron = 24.dp
                val gutter = 8.dp
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    val chrome = (padding + separation) * 2 + symbol + chevron
                    val available = (maxWidth - gutter) / 2 - chrome
                    val collectionColumns = if (with(androidx.compose.ui.platform.LocalDensity.current) {
                        available.roundToPx() >= widest
                    }) 2 else 1
                    Column(verticalArrangement = Arrangement.spacedBy(gutter)) {
                        cards.chunked(collectionColumns).forEach { rowCards ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gutter),
                            ) {
                                rowCards.forEach { spec ->
                                    Row(
                                        Modifier.weight(1f).heightIn(min = 66.dp)
                                            .shelfSurface(14)
                                            .clickable(role = Role.Button, onClick = spec.onClick)
                                            .padding(horizontal = padding, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(separation),
                                    ) {
                                        val icon = if (isDark && collectionColumns == 1) Modifier.background(accent.copy(.09f), RoundedCornerShape(11.dp))
                                            .padding(8.dp).size(21.dp) else Modifier.size(symbol)
                                        Icon(spec.icon, null, icon, tint = accent)
                                        Column(Modifier.weight(1f)) {
                                            Text(spec.title, color = fg, style = titleStyle)
                                            Text(spec.countLabel, color = muted, fontFamily = BodyFontFamily, fontSize = 13.sp)
                                        }
                                        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(chevron), tint = accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        personalShelves.filter { it.title.contains(query, true) }.forEach { shelf ->
            item(key = "shelf-" + shelf.id) {
                Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().shelfSurface(16)
                    .clickable { viewModel.openChild(ChildPage(ChildKind.COLLECTION, shelf.id, 3)) }
                    .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(shelf.title, Modifier.weight(1f), color = fg, fontFamily = DisplayFontFamily, fontSize = 17.sp)
                    Text(if (shelf.words.size == 1) "1 word" else "${shelf.words.size} words", color = accent, fontSize = 12.sp)
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = accent)
                }
            }
        }
        item(key = "create-collection") {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                    .shelfSurface(16)
                    .clickable(role = Role.Button) { viewModel.openChild(ChildPage(ChildKind.COLLECTION, index = 2)) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Create collection", color = fg, style = TextStyle(fontFamily = DisplayFontFamily, fontSize = 16.sp))
                    Text("Start a new shelf for the words you keep", color = muted, style = TextStyle(fontFamily = BodyFontFamily, fontSize = 11.sp))
                }
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = fg.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
            }
        }

        // Recent saved entries; the Favorites, Bookmarks and Notes filters show real user state.
        item(key = "recently_added") {
            if (filter == "Notes") {
                val matchingNotes = state.notes.filter { note ->
                    query.isBlank() || note.title.contains(query.trim(), ignoreCase = true) || note.body.contains(query.trim(), ignoreCase = true)
                }
                val shownNotes = if (showAllRecent || query.isNotBlank()) matchingNotes else matchingNotes.take(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotanicalSectionTitle(
                        title = "Recently Added",
                        isDark = isDark,
                        actionLabel = if (matchingNotes.size <= 3 || query.isNotBlank()) null else if (showAllRecent) "Show less" else "View all",
                        onAction = { viewModel.updateBrowse { previous -> previous.copy(collectionShowAll = !showAllRecent) } },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        if (matchingNotes.isEmpty()) Text(if (state.notes.isEmpty()) "No notes yet. Notes you write will appear here." else "No notes match your search.", color = muted,
                            style = TextStyle(fontFamily = BodyFontFamily, fontSize = 11.5.sp), modifier = Modifier.padding(horizontal = 4.dp))
                        shownNotes.forEach { note ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .shelfSurface(14)
                                    .clickable(role = Role.Button) { viewModel.openChild(ChildPage(ChildKind.NOTE, note.id)) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Outlined.Description, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(note.title, color = fg, style = TextStyle(fontFamily = DisplayFontFamily, fontSize = 14.5.sp))
                                    Text(note.body.take(80), color = muted, style = TextStyle(fontFamily = BodyFontFamily, fontSize = 10.5.sp), maxLines = 1)
                                }
                                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
                            }
                        }
                        TextButton(onClick = { viewModel.navigate(ScreenRoute.MY_NOTES) }) { Text("Open all notes") }
                    }
                }
            } else {
            val ids = when (filter) {
                "Favorites" -> state.favoriteWordIds
                "Bookmarks" -> state.savedWordIds
                else -> (state.savedWordIds + state.favoriteWordIds).distinct()
            }
            val allMatches = ids.mapNotNull(viewModel::resolveWord).filter {
                query.isBlank() || it.word.contains(query.trim(), ignoreCase = true)
            }
            val canExpand = query.isBlank() && filter == "All" && allMatches.size > 3
            val recentDefs = if (canExpand && !showAllRecent) allMatches.take(3) else allMatches

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BotanicalSectionTitle(
                    title = "Recently Added",
                    isDark = isDark,
                    actionLabel = if (!canExpand) null else if (showAllRecent) "Show less" else "View all",
                    onAction = { viewModel.updateBrowse { previous -> previous.copy(collectionShowAll = !showAllRecent) } },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (recentDefs.isEmpty()) Text(
                        if (query.isBlank()) "Words you save will appear here." else "No saved words match.",
                        color = muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
                    recentDefs.forEach { entry ->
                        val fav = state.favoriteWordIds.contains(entry.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shelfSurface(14)
                                .clickable { viewModel.openWord(entry) }
                                .padding(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.word, color = fg, style = TextStyle(fontFamily = DisplayFontFamily, fontSize = 14.5.sp))
                                Text("${entry.partOfSpeech.label()}  •  ${entry.phonetic}", color = muted, style = TextStyle(fontFamily = BodyFontFamily, fontStyle = FontStyle.Italic, fontSize = 10.5.sp))
                            }
                            Icon(
                                imageVector = if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (fav) accent else muted,
                                modifier = Modifier
                                    .size(48.dp).clickable { viewModel.toggleFavorite(entry.id) }.padding(13.dp),
                            )
                            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = muted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            }
        }

    }


}

private data class QuadCollectionSpec(
    val title: String,
    val countLabel: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
private fun ExploreBookmarksLink(viewModel: LexiconViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val color = if (state.isDark) DarkHighlight else Color(0xFF526332)
    Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(round).clickable {
        viewModel.openChild(ChildPage(ChildKind.EXPLORE, "saved"))
    }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Explore, null, tint = color)
        Text("Saved from Explore", Modifier.weight(1f).padding(horizontal = 10.dp), fontFamily = LongFontFamily, color = color)
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = color)
    }
}

/** Non-modal filter controls belong to the scrollable catalogue itself. */
@Composable
private fun InlineLibraryFilter(title:String,options:List<String>,selected:String,ink:Color,onChoose:(String)->Unit,onClose:()->Unit) {
    val colors=androidx.compose.material3.MaterialTheme.colorScheme
    androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth().padding(horizontal=16.dp),
        colors=androidx.compose.material3.CardDefaults.outlinedCardColors(containerColor=colors.surface),
        border=androidx.compose.foundation.BorderStroke(1.dp,colors.outline)) {
        Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(title,color=ink,fontFamily=DisplayFontFamily,fontSize=20.sp)
            if(options.isEmpty()) Text("No matching options.",color=ink)
            options.forEach { option ->
                Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(role=Role.RadioButton){onChoose(option)}.padding(horizontal=8.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.RadioButton(selected=selected==option,onClick=null)
                    Text(if (option == "Favorites") "Favourites" else option,color=ink,modifier=Modifier.weight(1f))
                }
            }
            TextButton(onClick=onClose){Text("Close filters")}
        }
    }
}
