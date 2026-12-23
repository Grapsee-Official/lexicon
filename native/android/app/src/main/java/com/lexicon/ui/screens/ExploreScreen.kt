package com.lexicon.ui.screens

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.*
import kotlinx.coroutines.launch

internal val catalog = ExploreCatalog
private val display = FontFamily(Font(R.font.playfair_display))
internal val round = RoundedCornerShape(16.dp)

internal class Expedition(
    val vm: LexiconViewModel, val state: LexiconUiState, val page: ChildPage?, val context: Context,
) {
    val key = page?.key.orEmpty()
    val destination = key.substringBefore('/')
    val entry = catalog.entries[key]
    val index = page?.index ?: 0
    val night = state.isDark
    val paper = if (night) DarkDeep else Color(0xFFFBF5E9)
    val card = if (night) DarkMidnightPaper else Color(0xFFFDF8ED)
    val ink = when {
        state.highContrast -> if (night) Color.White else Color.Black
        night -> DarkForeground
        else -> Color(0xFF222D21)
    }
    val muted = if (state.highContrast) ink else if (night) DarkMutedForeground else Color(0xFF605C51)
    val green = if (night) DarkHighlight else Color(0xFF526332)
    val line = if (state.highContrast) ink.copy(alpha = .55f) else if (night) DarkSecondary else Color(0xFFE5D6B8)
    val wash = if (night) DarkPrimary else Color(0xFFF2E8D2)
    val prefs = context.getSharedPreferences("explore", 0)
    fun ids(name: String) = prefs.getStringSet(name, emptySet()).orEmpty().toSet()
    var saved by mutableStateOf(ids("saved"))
    var read by mutableStateOf(ids("read"))
    var editions by mutableStateOf(ids("editions"))
    var history by mutableStateOf(prefs.getString("history", "").orEmpty().split(',').filter { it in catalog.entries })
    fun store(name: String, ids: Set<String>): Set<String> {
        prefs.edit().putStringSet(name, ids).apply()
        return ids
    }
    fun bookmark(id: String) {
        saved = store("saved", if (id in saved) saved - id else saved + id)
    }
    fun open(id: String, number: Int = 0) {
        vm.openChild(ChildPage(ChildKind.EXPLORE, id, number))
    }
    fun returnTo(id: String) {
        val stack = vm.uiState.value.readingHistory
        val target = stack.indexOfLast { it.childPage == ChildPage(ChildKind.EXPLORE, id) }
        if (target < 0) open(id) else repeat(stack.size - target) { vm.navigateBack() }
    }
    fun native(kind: ChildKind, number: Int = 0) = vm.openChild(ChildPage(kind, index = number))
    fun rememberVisit() {
        if (entry == null || key == "tools8" || !canOpen(key) || state.privateFocus || !state.activityEnabled || !state.recordsViewedHistory) return
        history = (listOf(key) + history.filterNot { it == key }).take(50)
        prefs.edit().putString("history", history.joinToString(",")).apply()
    }
    fun Modifier.panel(onTap: (() -> Unit)? = null) = clip(round).background(card)
        .border(1.dp, line, round).then(if (onTap == null) Modifier else Modifier.clickable(onClick = onTap))
}

@Composable
internal fun ExploreScreen(viewModel: LexiconViewModel, page: ChildPage? = null) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val expedition = remember(state.pageId, state.isDark, state.highContrast, state.largeTargets, state.quietArtwork, state.privateFocus, state.activityEnabled, state.recordsViewedHistory) {
        Expedition(viewModel, state, page, context)
    }
    with(expedition) {
        if (destination == "guild") {
            GuildScreen()
            return
        }
        // Returning with Back must not rewrite history, especially after the user cleared it.
        var visited by rememberSaveable { mutableStateOf(false) }
        DisposableEffect(state.pageId) {
            if (!visited) {
                rememberVisit()
                visited = true
            }
            onDispose { vm.stopPronunciation() }
        }
        Column(Modifier.fillMaxSize().background(paper).statusBarsPadding().imePadding()) {
            if (page != null) Toolbar()
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(bottom = 22.dp)) {
                if (!canOpen(key)) Edition(0)
                else when (destination) {
                    "" -> Feed(scroll)
                    "allTools" -> NativeTools()
                    "tools", "more", "stories", "curios", "words", "search", "saved" -> Directory()
                    "shop" -> Shop()
                    "lesson", "travel" -> Lesson(scroll)
                    "phrasebook" -> Phrasebook()
                    "progress" -> TrailProgress()
                    "notebook" -> Notebook()
                    "sources" -> Archive()
                    "owned" -> EditionShelf()
                    "note" -> FieldNote()
                    "roots" -> RootShelf()
                    "compare" -> Language(0)
                    "review" -> Review(scroll)
                    "journal" -> Journal()
                    else -> entry?.let { item ->
                        when (item) {
                            in catalog.walks -> Walk(catalog.walks.indexOf(item))
                            in catalog.phrases -> Phrase(item)
                            in catalog.decks -> Deck(item)
                            in catalog.tools -> Tool(catalog.tools.indexOf(item))
                            in catalog.stories -> Collection(catalog.stories.indexOf(item))
                            in catalog.words -> Word(catalog.words.indexOf(item))
                            in catalog.roots -> Builder(catalog.roots.indexOf(item))
                            in catalog.expressions -> Expression(item)
                            in catalog.locales -> Language(catalog.locales.indexOf(item))
                            in catalog.editions -> Edition(catalog.editions.indexOf(item))
                            else -> Reader(item)
                        }
                    } ?: Unavailable()
                }
            }
        }
    }
}

@Composable
internal fun ExploreBookmarksLink(viewModel: LexiconViewModel) {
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

@Composable
private fun Expedition.Toolbar() {
    val label = when (entry) {
        in catalog.companion, in catalog.readings, in catalog.bonus -> entry!!.sub
        in catalog.walks, in catalog.trails, in catalog.detours -> "Word trails"
        in catalog.phrases -> "Phrasebook"
        in catalog.decks -> "Flashcards"
        in catalog.stories -> "Story collections"
        in catalog.editions -> catalog.shop.title
        in catalog.locales -> "Languages"
        in catalog.expressions -> "Phrases & Idioms"
        in catalog.roots -> "Word Builder"
        in catalog.tools -> "Explore tools"
        else -> when (destination) {
            "lesson", "travel" -> catalog.locales.getOrNull(index)?.title ?: "Languages"
            "note" -> "Field notes"
            "journal" -> "Writing Studio"
            "review" -> "Flashcards"
            else -> "Explore"
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { vm.navigateBack() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = green) }
        Title(label, 16, Modifier.weight(1f), center = true, color = green)
        if (entry != null) Bookmark(entry)
        else if (key == "search") IconButton(onClick = { open("saved") }) {
            Icon(Icons.Outlined.Bookmarks, "Saved from Explore", tint = green)
        } else SearchButton()
    }
}

@Composable
internal fun Expedition.Bookmark(item: DiscoveryEntry) {
    val marked = item.id in saved
    IconButton(onClick = { bookmark(item.id) }) {
        Icon(if (marked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            if (marked) "Unsave ${item.title}" else "Save ${item.title}", tint = green)
    }
}

@Composable
private fun Expedition.SearchButton(mod: Modifier = Modifier) {
    IconButton(modifier = mod, onClick = { open("search") }) { Icon(Icons.Outlined.Search, "Search Explore", tint = green) }
}

@Composable
internal fun Expedition.Title(value: String, size: Int = 20, mod: Modifier = Modifier, center: Boolean = false, color: Color = ink) {
    Text(value, mod, fontFamily = if (size >= 25) display else LongFontFamily, fontSize = size.sp,
        lineHeight = (size * 1.18f).sp, fontWeight = FontWeight.SemiBold, color = color,
        letterSpacing = (-size * .03f).sp, textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

@Composable
internal fun Expedition.Caption(value: String, mod: Modifier = Modifier, size: Int = 12, color: Color = muted) {
    Text(value, mod, fontSize = size.sp, lineHeight = (size * 1.38f).sp, color = color, fontFamily = BodyFontFamily)
}

@Composable
internal fun Expedition.ButtonText(label: String, onTap: () -> Unit) {
    Row(Modifier.clip(CircleShape).clickable(onClick = onTap).padding(vertical = if (state.largeTargets) 17.dp else 10.dp, horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Caption(label, size = 12, color = green)
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(start = 5.dp).size(16.dp), tint = green)
    }
}

@Composable
internal fun Expedition.Action(label: String, onTap: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Pill(label, onTap)
    }
}

@Composable
private fun Expedition.Pill(label: String, onTap: () -> Unit) {
    Row(Modifier.shadow(3.dp, CircleShape).background(green, CircleShape).clip(CircleShape)
        .clickable(onClick = onTap).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontFamily = LongFontFamily, color = paper, fontSize = 14.sp)
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(start = 9.dp).size(17.dp), tint = paper)
    }
}

private fun nocturne(id: Int) = when (id) {
    R.drawable.explore_bridge -> Moon.Willow
    R.drawable.explore_workshop -> Moon.Study
    R.drawable.explore_library -> Moon.Library
    R.drawable.explore_journal -> Moon.Journal
    R.drawable.explore_market, R.drawable.explore_s1 -> Moon.Shop
    R.drawable.explore_s0 -> Moon.Cottage
    R.drawable.explore_s2, R.drawable.explore_c2 -> Moon.Church
    R.drawable.explore_s3 -> Moon.Garden
    R.drawable.explore_s4 -> Moon.Mill
    R.drawable.explore_s5 -> Moon.Tuscany
    R.drawable.explore_s6 -> Moon.Arch
    R.drawable.explore_s7 -> Moon.Brook
    R.drawable.explore_s8 -> Moon.Lane
    R.drawable.explore_o0, R.drawable.explore_c1 -> Moon.Globe
    R.drawable.explore_o1, R.drawable.explore_c4 -> Moon.Secret
    R.drawable.explore_o2 -> Moon.Letter
    R.drawable.explore_o3 -> Moon.Cards
    R.drawable.explore_o4, R.drawable.explore_c0 -> Moon.Books
    R.drawable.explore_o5 -> Moon.Nib
    R.drawable.explore_o6 -> Moon.Atlas
    R.drawable.explore_o7 -> Moon.Calendar
    R.drawable.explore_o8 -> Moon.Planner
    R.drawable.explore_c3 -> Moon.Lavender
    R.drawable.explore_c5 -> Moon.Robin
    R.drawable.explore_leaf -> Moon.Leaf
    else -> Moon.Manor
}

@Composable
internal fun Expedition.Painting(id: Int, mod: Modifier, miniature: Boolean = false) {
    val original = !night || id == R.drawable.explore_lanterns || id == R.drawable.explore_keeper
    val painter = when {
        original -> painterResource(id)
        id == R.drawable.explore_brand -> folioPainter("crest", true)
        else -> nocturne(id).painter()
    }
    val art = mod.alpha(if (state.quietArtwork) .45f else 1f)
    if (!original) {
        NightVignette(painter, art, left = .1f, edge = .1f)
    } else {
        // Multiply by the paper colour directly. PorterDuff tint replaces the ink on older Android.
        val ornament = id == R.drawable.explore_brand || id == R.drawable.explore_leaf
        val blend = if (miniature && !night) remember(id) {
            ColorFilter.colorMatrix(ColorMatrix().apply {
                // The crest and sprig were painted on cream paper. Match their edges to this page.
                when (id) {
                    R.drawable.explore_brand -> setToScale(251f / 252, 245f / 239, 233f / 221, 1f)
                    R.drawable.explore_leaf -> setToScale(251f / 254, 245f / 243, 233f / 228, 1f)
                    else -> setToScale(card.red, card.green, card.blue, 1f)
                }
            })
        } else null
        Image(painter, null, if (ornament) art.featherWatercolor(.17f, .17f, .08f, .08f) else art,
            contentScale = ContentScale.Fit, colorFilter = blend)
    }
}

@Composable
internal fun Expedition.Section(title: String, link: String? = null, label: String = "View all") {
    Row(Modifier.fillMaxWidth().padding(top = if (link == "tools") 0.dp else 10.dp, bottom = 6.dp).heightIn(min = 35.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Title(title)
            Box(Modifier.padding(horizontal = 10.dp).weight(1f).height(1.dp).background(line))
            Painting(R.drawable.explore_leaf, Modifier.size(20.dp, 14.dp), true)
            Box(Modifier.padding(horizontal = 8.dp).weight(1f).height(1.dp).background(line))
        }
        if (link != null) ButtonText(label) { open(link) }
    }
}

@Composable
internal fun Expedition.Overline(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Eco, null, Modifier.size(15.dp), tint = green)
        Text(text.uppercase(), Modifier.padding(start = 5.dp), fontFamily = BodyFontFamily, fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp, letterSpacing = 1.4.sp, color = green)
    }
}

@Composable
internal fun Expedition.Banner(title: String, eyebrow: String, art: Int) {
    val ratio = when (art) {
        R.drawable.explore_bridge -> 1.54f
        R.drawable.explore_keeper -> 2.57f
        R.drawable.explore_workshop, R.drawable.explore_market, R.drawable.explore_library,
        R.drawable.explore_lanterns, R.drawable.explore_journal, R.drawable.explore_valley -> 2.265f
        else -> 1.5f
    }
    Painting(art, Modifier.fillMaxWidth().aspectRatio(ratio).featherWatercolor(.09f, .23f))
    Column(Modifier.padding(horizontal = 18.dp)) {
        Overline(eyebrow)
        Title(title, 30, Modifier.padding(top = 5.dp, bottom = 9.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(line))
    }
}

@Composable
internal fun Expedition.Find(hint: String, query: String, change: (String) -> Unit) {
    Row(Modifier.padding(top = 14.dp).fillMaxWidth().shadow(2.dp, CircleShape).background(card, CircleShape)
        .border(1.dp, line, CircleShape).padding(horizontal = 14.dp).heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Search, null, Modifier.size(22.dp), tint = green)
        BasicTextField(query, change, Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 11.dp),
            singleLine = true, textStyle = TextStyle(color = ink, fontFamily = BodyFontFamily, fontSize = 15.sp),
            cursorBrush = SolidColor(green), decorationBox = { field ->
                if (query.isEmpty()) Caption(hint, size = 14)
                field()
            })
        if (query.isNotEmpty()) IconButton(onClick = { change("") }) { Icon(Icons.Outlined.Close, "Clear", tint = green) }
    }
}

@Composable
internal fun Expedition.Choices(labels: List<String>, active: Int, choose: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val selected = i == active
            Caption(label, Modifier.clip(CircleShape).background(if (selected) green else paper)
                .border(1.dp, if (selected) green else line, CircleShape).clickable { choose(i) }
                .padding(horizontal = 15.dp, vertical = 11.dp), 13, if (selected) paper else green)
        }
    }
}

@Composable
internal fun Expedition.Cells(items: List<DiscoveryEntry>, tools: Boolean = false) {
    items.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { item ->
                if (tools) ToolTile(item, Modifier.weight(1f).fillMaxHeight(), true)
                else Tile(item, Modifier.weight(1f).fillMaxHeight())
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Expedition.ToolTile(item: DiscoveryEntry, mod: Modifier, large: Boolean) {
    if (large) {
        Box(mod.panel { open(item.id) }.padding(10.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.align(Alignment.TopEnd).size(17.dp), tint = green)
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Painting(item.art, Modifier.size(69.dp), true)
                Title(item.title, 16, Modifier.padding(vertical = 4.dp), true)
                Caption(item.sub)
            }
        }
    } else {
        Row(mod.panel { open(item.id) }.heightIn(min = 72.dp).padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Painting(item.art, Modifier.size(43.dp), true)
            Column(Modifier.padding(start = 5.dp)) {
                Title(item.title, 14)
                Caption(item.sub, Modifier.padding(top = 3.dp), 11)
            }
        }
    }
}

@Composable
private fun Expedition.Tile(item: DiscoveryEntry, mod: Modifier) {
    val isWord = item in catalog.words
    val square = item in catalog.curios
    Column(mod.panel { open(item.id) }) {
        if (isWord) Painting(item.art, Modifier.padding(top = 10.dp).size(64.dp).align(Alignment.CenterHorizontally), true)
        else Painting(item.art, Modifier.fillMaxWidth().aspectRatio(if (square) 1f else 1.505f))
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = if (isWord) Alignment.CenterHorizontally else Alignment.Start) {
            Title(item.title, 15)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption(item.sub, Modifier.padding(top = 3.dp), 11)
                if (!isWord && !square) {
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(14.dp), tint = green)
                }
            }
        }
    }
}

@Composable
private fun Expedition.Shelf(title: String, key: String, items: List<DiscoveryEntry>, fraction: Float) {
    Box(Modifier.padding(horizontal = 16.dp)) { Section(title, key) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tileWidth = maxWidth * fraction
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { Tile(it, Modifier.width(tileWidth).fillMaxHeight()) }
        }
    }
}

@Composable
private fun Expedition.Feed(scroll: ScrollState) {
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxWidth()) {
        if (!night) Painting(R.drawable.explore_sky, Modifier.fillMaxWidth(.62f).alpha(.46f).align(Alignment.TopEnd)
            .aspectRatio(3.33f).featherWatercolor(.1f, .3f, .25f))
        Row(Modifier.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Painting(R.drawable.explore_brand, Modifier.size(70.dp, 46.dp), true)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Title("Lexora", 25, color = green)
                Caption("Explore")
            }
            IconButton(onClick = { open("saved") }) {
                Icon(if (saved.isEmpty()) Icons.Outlined.BookmarkBorder else Icons.Outlined.Bookmark,
                    "Saved from Explore", tint = green)
            }
            SearchButton(Modifier.shadow(3.dp, CircleShape).background(card, CircleShape).border(1.dp, line, CircleShape))
        }
    }
    val pager = rememberPagerState { catalog.trails.size }
    HorizontalPager(pager, Modifier.padding(horizontal = 14.dp).clip(RoundedCornerShape(21.dp))
        .border(1.dp, line, RoundedCornerShape(21.dp))) { i ->
        val trail = catalog.trails[i]
        BoxWithConstraints(Modifier.fillMaxWidth().background(card).clickable { open(catalog.walks[i].id) }) {
            Spacer(Modifier.fillMaxWidth().height(maxWidth * .53f))
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                Painting(trail.art, Modifier.fillMaxHeight()
                    .aspectRatio(if (i == 0 && !night) 1.54f else 1.505f, matchHeightConstraintsFirst = true)
                    .featherWatercolor(0f, 0f, .52f))
            }
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                .29f to card, .405f to card.copy(alpha = .68f), .59f to card.copy(alpha = 0f))))
            Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Overline("Story trail")
                val title = trail.title.split(" ", limit = 4)
                Title(title.take(2).joinToString(" ") + "\n" + title.drop(2).joinToString(" "), if (this@BoxWithConstraints.maxWidth < 345.dp) 24 else 26)
                Caption("${catalog.trailWords[i].size} words · 2 endings", size = 12, color = ink)
                Pill(when {
                    finishedWalk(i) -> "Revisit trail"
                    trail.id in read -> "Continue journey"
                    else -> "Begin journey"
                }) { open(catalog.walks[i].id) }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(catalog.trails.size) { i ->
            Box(Modifier.semantics { contentDescription = catalog.trails[i].title }.clickable { scope.launch { pager.scrollToPage(i) } }.padding(8.dp, 10.dp)
                .size(if (pager.currentPage == i) 17.dp else 5.dp, 5.dp)
                .background(if (pager.currentPage == i) green else line, CircleShape))
        }
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        GuildEntrance()
        Section("Explore tools", "tools")
        catalog.tools.take(4).chunked(2).forEach { two ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                two.forEach { ToolTile(it, Modifier.weight(1f).fillMaxHeight(), false) }
            }
        }
    }
    Shelf("Story collections", "stories", catalog.stories, .40f)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("Featured", "tools4", "Library")
        EntryRow(catalog.featured, bookmark = true)
    }
    Shelf("Curiosities", "curios", catalog.curios, .34f)
    Shelf("Words for the road", "words", catalog.words, .31f)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Section("More to explore", "more")
        catalog.tools.drop(4).forEach { EntryRow(it) }
        Spacer(Modifier.height(15.dp))
        EntryRow(catalog.shop)
        Section("Your journey")
        catalog.places.take(3).forEach { EntryRow(it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ButtonText("Saved from Explore") { open("saved") }
            ButtonText("Back to top") { scope.launch { scroll.scrollTo(0) } }
        }
    }
}
