package com.lexicon.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.theme.*

internal val Folio.secondaryInk get() = if (night && !s.highContrast) DarkMutedForeground else green
internal val Folio.target get() = if (s.largeTargets) 56.dp else 48.dp

@Composable
fun DictionaryHomeScreen(viewModel: LexiconViewModel) = FolioPage(viewModel, PageArt.Dictionary) {
    val query = s.browse.dictionaryDraft
    val focus = LocalFocusManager.current
    fun submit(term: String) {
        focus.clearFocus()
        if (term.isNotBlank()) vm.submitSearch(term)
    }
    LaunchedEffect(Unit) { vm.setSearchScopeTab("All") }
    val filters = listOf(
        IndexFilter("language", R.string.dict_language, s.filterLanguage, "All Languages"),
        IndexFilter("pos", R.string.dict_type, s.filterPos, "All Types"),
        IndexFilter("difficulty", R.string.dict_level, s.filterDifficulty, "Any Level"),
        IndexFilter("sort", R.string.dict_sort, s.filterSort, "Relevance")
    )
    val compact = LocalConfiguration.current.screenHeightDp < 700
    Masthead(compact)
    LookupField(query, stringResource(R.string.dict_search),
        { vm.updateBrowse { current -> current.copy(dictionaryDraft = it) } }, { submit(query) }) {
        FilterMenu(filters)
    }
    Column(Modifier.padding(horizontal = u * 32)) {
        val active = filters.filter { it.value != it.initial }
        if (active.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(active.joinToString(" · ") { it.value }, Modifier.weight(1f), color = ink,
                    fontFamily = LongFontFamily, fontSize = 15.sp)
                ButtonIcon(Icons.Outlined.Close, stringResource(R.string.dict_reset)) {
                    active.forEach { vm.selectSearchFilter(it.key, it.initial) }
                }
            }
        }
        if (query.isNotBlank()) {
            Results(query, active.isNotEmpty())
        } else {
            val issue = currentIssue()
            Suggestions(issue.word, ::submit)
            DailyPreview(issue, compact)
            RecentEntries(issue.word, ::submit)
        }
        SavedLinks()
    }
}

private data class IndexFilter(val key: String, val label: Int, val value: String, val initial: String)

@Composable
private fun Folio.FilterMenu(filters: List<IndexFilter>) {
    val focus = LocalFocusManager.current
    var open by remember { mutableStateOf(false) }
    var group by remember { mutableStateOf<IndexFilter?>(null) }
    val filter = group
    val options = if (filter == null) emptyList() else vm.searchFilterOptions(filter.key)
    fun dismiss() {
        open = false
        group = null
    }
    Box {
        ButtonIcon(Icons.Outlined.Tune, stringResource(R.string.dict_filters)) {
            focus.clearFocus()
            open = true
        }
        if (filter != null && options.size > 10) {
            FilterOptions(filter.key, stringResource(filter.label), ::dismiss)
        } else {
            DropdownMenu(open, ::dismiss, modifier = Modifier.widthIn(min = 222.dp),
                shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, line), containerColor = surface) {
                if (filter == null) {
                    filters.forEachIndexed { i, item ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = line, thickness = .5.dp)
                        DropdownMenuItem(text = {
                            Column(Modifier.padding(vertical = 8.dp)) {
                                Text(stringResource(item.label), color = ink, fontFamily = LongFontFamily, fontSize = 16.sp)
                                Text(item.value, color = secondaryInk, fontFamily = BodyFontFamily, fontSize = 13.sp)
                            }
                        }, trailingIcon = {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = green)
                        }, onClick = { group = item })
                    }
                } else {
                    DropdownMenuItem(text = {
                        Text(stringResource(filter.label), color = green, fontFamily = LongFontFamily, fontSize = 17.sp)
                    }, leadingIcon = {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.dict_filters), tint = green)
                    }, onClick = { group = null })
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = line)
                    options.forEach { option ->
                        DropdownMenuItem(text = {
                            Text(option, color = ink, fontFamily = LongFontFamily, fontSize = 16.sp)
                        }, trailingIcon = {
                            if (option == filter.value) Icon(Icons.Outlined.Check, null, tint = green)
                        }, modifier = Modifier.semantics { selected = option == filter.value }, onClick = {
                            vm.selectSearchFilter(filter.key, option)
                            dismiss()
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun Folio.Masthead(compact: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = if (compact) 58.dp else 72.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        ButtonIcon(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.section_categories)) {
            vm.navigate(ScreenRoute.CATEGORY_DIRECTORY)
        }
        DisplayLine(stringResource(R.string.nav_dictionary), 32, Modifier.weight(1f))
        ButtonIcon(Icons.Outlined.History, stringResource(R.string.dict_history)) {
            vm.openChild(ChildPage(ChildKind.HISTORY))
        }
    }
}

// Fit the display face to the available measure. At large accessibility scales
// allow a second line instead of indefinitely shrinking the type.
@Composable
private fun Folio.DisplayLine(value: String, preferred: Int, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.semantics { heading() }, contentAlignment = Alignment.Center) {
        val measure = rememberTextMeasurer()
        val style = TextStyle(fontFamily = ChapterFontFamily, fontSize = preferred.sp, color = ink)
        val width = measure.measure(value, style, softWrap = false).size.width.coerceAtLeast(1)
        val size = (preferred * constraints.maxWidth.toFloat() / width).coerceIn(21f, preferred.toFloat())
        Text(value, style = style.copy(fontSize = size.sp, lineHeight = (size * 1.3f).sp), textAlign = TextAlign.Center)
    }
}

// Only offer complete words along the margin. The menu holds every other
// suggestion even on narrow screens and with enlarged text.
@Composable
private fun Folio.Suggestions(daily: WordEntry, submit: (String) -> Unit) {
    val words = s.popularSearches.filterNot { it.equals(daily.word, true) }
    if (words.isEmpty()) {
        TextButton(onClick = vm::restorePopularSearches, modifier = Modifier.fillMaxWidth().heightIn(min = target)) {
            Text(stringResource(R.string.dict_restore), color = green, fontFamily = LongFontFamily, fontStyle = FontStyle.Italic)
        }
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val style = TextStyle(fontFamily = LongFontFamily, fontStyle = FontStyle.Italic, fontSize = 14.sp, color = secondaryInk)
        val measure = rememberTextMeasurer()
        var shown = 0
        val density = LocalDensity.current
        val padding = with(density) { 12.dp.roundToPx() } + measure.measure("·", style).size.width
        var remaining = with(density) { (u * 645 - target).roundToPx() }
        for (word in words.take(3)) {
            remaining -= measure.measure(word, style).size.width + padding
            if (remaining < 0) break
            shown++
        }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly) {
            if (shown == 0) Text(stringResource(R.string.dict_suggest), style = style)
            words.take(shown).forEachIndexed { i, word ->
                if (i > 0) Text("·", color = green, fontSize = 14.sp)
                Box(Modifier.clickable(role = Role.Button) { submit(word) }.heightIn(min = target),
                    contentAlignment = Alignment.Center) { Text(word, style = style) }
            }
        }
        Box {
            var open by remember { mutableStateOf(false) }
            ButtonIcon(Icons.Outlined.MoreHoriz, stringResource(R.string.dict_suggest)) { open = true }
            DropdownMenu(open, { open = false }, containerColor = surface) {
                words.drop(shown).forEach { word ->
                    DropdownMenuItem(text = { Text(word, color = ink, fontFamily = LongFontFamily, fontSize = 16.sp) },
                        onClick = { open = false; submit(word) })
                }
                DropdownMenuItem(text = { Text(stringResource(R.string.dict_clear), color = green) },
                    onClick = { open = false; vm.clearPopularSearches() })
            }
        }
    }
}

@Composable
private fun Folio.RecentEntries(daily: WordEntry, submit: (String) -> Unit) {
    val history = s.recentSearches.isNotEmpty()
    val words = if (history) s.recentSearches.take(3) else LexiconData.dictionary.asSequence()
        .map { it.word }.filterNot { it.equals(daily.word, true) || it.lowercase() in s.popularSearches }
        .distinct().take(3).toList()
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = target), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(if (history) R.string.dict_recent else R.string.dict_browse),
            Modifier.weight(1f).semantics { heading() }, fontFamily = ChapterFontFamily, color = ink,
            fontSize = 21.sp, lineHeight = 28.sp)
        if (history) {
            Row(Modifier.clickable(role = Role.Button) { vm.openChild(ChildPage(ChildKind.HISTORY)) }
                .heightIn(min = target).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.action_view_all), color = green, fontSize = 13.sp, fontFamily = BodyFontFamily)
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(start = 6.dp).size(17.dp), tint = green)
            }
        }
    }
    words.forEach { term ->
        val match = LexiconData.dictionary.firstOrNull { it.word.equals(term, true) }
        val detail = match?.let { listOf(it.partOfSpeechLabel.lowercase(), it.phonetic)
            .filter(String::isNotBlank).joinToString("  ·  ") }
        IndexRow(term, detail, if (history) Icons.Outlined.History else Icons.AutoMirrored.Outlined.MenuBook) {
            submit(term)
        }
    }
}

@Composable
private fun Folio.Results(query: String, filtered: Boolean) {
    val hits = remember(query, s.searchScopeTab, s.filterLanguage, s.filterPos, s.filterDifficulty, s.filterSort, s.catalogInfo) {
        vm.searchWords(query, 8)
    }
    Text(stringResource(R.string.dict_results), Modifier.padding(vertical = 14.dp).semantics { heading() },
        fontFamily = ChapterFontFamily, fontSize = 21.sp, color = ink)
    if (hits.isEmpty()) {
        Text(stringResource(if (filtered) R.string.dict_filtered_none else R.string.dict_none),
            Modifier.padding(bottom = 12.dp), color = secondaryInk, fontSize = 16.sp, fontFamily = LongFontFamily)
    }
    hits.forEach { word ->
        IndexRow(word.word, word.definitions.firstOrNull()) {
            vm.addRecentSearch(word.word)
            vm.openWord(word)
        }
    }
}

@Composable
private fun Folio.IndexRow(title: String, detail: String?, icon: ImageVector? = null, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open).heightIn(min = target)
        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 14.dp).size(19.dp), tint = green)
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = ink, fontFamily = LongFontFamily, fontSize = 18.sp, lineHeight = 25.sp)
            if (!detail.isNullOrBlank()) Text(detail, color = secondaryInk,
                fontFamily = if (icon == null) LongFontFamily else BodyFontFamily,
                fontSize = 14.sp, lineHeight = 21.sp)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(21.dp), tint = green)
    }
    HorizontalDivider(color = line, thickness = .5.dp)
}

@Composable
private fun Folio.SavedLinks() {
    @Composable fun Link(label: Int, kind: String, count: Int, icon: ImageVector, mod: Modifier) {
        Row(mod.clickable(role = Role.Button) { vm.openChild(ChildPage(ChildKind.COLLECTION, kind)) }
            .heightIn(min = target + 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
            Icon(icon, null, Modifier.size(18.dp), tint = green)
            Text(stringResource(label), Modifier.weight(1f, fill = false), fontFamily = LongFontFamily,
                color = ink, fontSize = 15.sp, lineHeight = 21.sp)
            Text(count.toString(), color = green, fontSize = 14.sp, fontFamily = BodyFontFamily)
        }
    }
    val favourite = s.favoriteWordIds.size
    val saved = s.savedWordIds.size
    if (LocalDensity.current.fontScale > 1.12f || u * 709 < 350.dp || maxOf(favourite, saved) >= 100) {
        Column {
            Link(R.string.dict_favourites, "Favorites", favourite, Icons.Outlined.FavoriteBorder, Modifier.fillMaxWidth())
            HorizontalDivider(color = line, thickness = .5.dp)
            Link(R.string.dict_bookmarks, "Bookmarks", saved, Icons.Outlined.BookmarkBorder, Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Link(R.string.dict_favourites, "Favorites", favourite, Icons.Outlined.FavoriteBorder, Modifier.weight(1f))
            VerticalDivider(Modifier.height(24.dp), color = line)
            Link(R.string.dict_bookmarks, "Bookmarks", saved, Icons.Outlined.BookmarkBorder, Modifier.weight(1f))
        }
    }
}
