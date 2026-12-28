package com.lexicon.ui.screens

import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkCard
import com.lexicon.ui.theme.DarkDeep
import com.lexicon.ui.theme.DarkForeground
import com.lexicon.ui.theme.DarkHighlight
import com.lexicon.ui.theme.DarkMutedForeground
import com.lexicon.ui.theme.DarkPrimary
import com.lexicon.ui.theme.DarkSecondary
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import com.lexicon.ui.components.BottomNav
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.R
import com.lexicon.data.*
import androidx.compose.ui.res.painterResource
import com.lexicon.ui.components.WordOfTheDayCard
import com.lexicon.ui.components.openSearchAcquisition
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.LongFontFamily
import kotlin.math.roundToInt

private data class HomePalette(
    val paper: Color, val leaf: Color, val ink: Color, val rule: Color,
    val card: Color, val dock: Color, val muted: Color, val metadata: Color,
)

private val daylight = HomePalette(
    Color(0xFFFBF5EC), Color(0xFF455B37), Color(0xFF201F1B), Color(0xFFEFE1CE),
    Color(0xFFF9F1E5), Color(0xFFFDF8F0), Color(0xFF574F44), Color(0xFF795F39),
)
private val moonlight = HomePalette(
    DarkDeep, DarkHighlight, DarkForeground, DarkSecondary,
    DarkCard, DarkPrimary, DarkMutedForeground, DarkAccent,
)

// Each source uses its own pixel coordinates on a shared 864-unit layout.
// Keep each painting intact, including the overlap with the search bar.
@Composable
internal fun Art(sheet: ImageBitmap, x: Int, y: Int, w: Int, h: Int, modifier: Modifier) {
    Canvas(modifier) {
        drawImage(sheet, srcOffset = IntOffset(x, y), srcSize = IntSize(w, h),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
    }
}

private fun Modifier.action(label: String, onClick: () -> Unit) =
    semantics { contentDescription = label }.clickable(role = Role.Button, onClick = onClick)

@Composable
internal fun IllustratedHome(vm: LexiconViewModel, night: Boolean) {
    val palette = if (night) moonlight else daylight
    // The painted labels and their controls share one coordinate system.
    // Keep this density override local to Home, never the reader or search.
    val density = LocalDensity.current.density
    CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1f)) {
        Box(Modifier.fillMaxSize().background(palette.paper).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            IllustratedPage(vm, night, palette)
        }
    }
}

@Composable
private fun IllustratedPage(vm: LexiconViewModel, night: Boolean, palette: HomePalette) {
    val leaf = palette.leaf
    val rule = palette.rule
    val ink = palette.ink
    val sheet = artSheet(if (night) R.drawable.night_home else R.drawable.lexora_daylight_atlas)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val daily = LexiconData.featuredWord()
    var notifications by remember { mutableStateOf(false) }
    var voice by remember { mutableStateOf(false) }
    if (voice) VoicePanel(vm) { voice = false }
    val openDaily = { vm.navigate(ScreenRoute.WORD_OF_THE_DAY, word = daily) }
    val directory = { vm.navigate(ScreenRoute.CATEGORY_DIRECTORY) }
    BoxWithConstraints(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
        val u = maxWidth / 864f
        fun type(n: Int) = (u.value * n).sp
        // Absorb small differences in system bars in the whitespace, keeping
        // the illustrated areas at their native aspect ratio on shorter phones.
        val topSpace = (maxHeight - u * 1737).coerceIn(0.dp, u * 30)
        val gap = ((maxHeight - topSpace - u * 1681) / 2.4f).coerceIn(u * 8, u * 23)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(topSpace))
                Box(Modifier.fillMaxWidth().height(u * 630)) {
                    Art(sheet, 0, if (night) 75 else 78, sheet.width, if (night) 628 else 630, Modifier.fillMaxSize().semantics {
                        contentDescription = "Lexora. Words. Wisdom. Worlds. Discover the World of Words. " +
                            "A timeless dictionary crafted for curious minds. Explore meanings, origins, and stories behind every word."
                    })
                    Row(Modifier.fillMaxWidth().height(u * 125)) {
                        Box(Modifier.width(u * 112).fillMaxHeight().action("Menu") { vm.setSidebarOpen(true) })
                        Box(Modifier.width(u * 104).fillMaxHeight().action(if (night) "Switch to daylight" else "Switch to moonlight") { vm.toggleTheme() })
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.width(u * 100).fillMaxHeight().action("Notifications") { notifications = true }) {
                            if (notifications) com.lexicon.ui.components.NotificationPopover(vm) { notifications = false }
                        }
                        Box(Modifier.width(u * 124).fillMaxHeight().action("Profile") { vm.openProfile() })
                    }
                    if (night) {
                        Row(Modifier.offset(u * 38, u * 521).size(u * 640, u * 106)
                            .clip(CircleShape).nightSearch(CircleShape, state.highContrast),
                            verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Button) { vm.openSearch() }
                                .padding(start = u * 26), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Search, null, Modifier.size(u * 43), tint = leaf)
                                Text("Search for a word...", Modifier.padding(start = u * 18),
                                    fontFamily = BodyFontFamily, color = palette.muted, fontSize = type(25))
                            }
                            Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(u * 100)
                                .action("Camera search") { vm.openSearchAcquisition("camera") }.padding(u * 29), tint = leaf)
                            Icon(Icons.Outlined.Mic, null, Modifier.size(u * 100)
                                .action("Voice search") { voice = true }.padding(u * 29), tint = leaf)
                        }
                    } else Row(Modifier.offset(u * 43, u * 528).size(u * 625, u * 90).clip(CircleShape)) {
                        Box(Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Button) { vm.openSearch() },
                            contentAlignment = Alignment.CenterStart) {
                            Text("Search for a word...", fontFamily = BodyFontFamily, color = Color(0xFFB59D7C),
                                fontSize = type(22), modifier = Modifier.padding(start = u * 84)
                                    .width(u * 255).background(Color(0xFFFCFBF9)).padding(horizontal = u * 6, vertical = u * 6))
                        }
                        Box(Modifier.width(u * 74).fillMaxHeight().action("Camera search") { vm.openSearchAcquisition("camera") })
                        Box(Modifier.width(u * 78).fillMaxHeight().action("Voice search") { voice = true })
                    }
                }
                Row(Modifier.padding(start = u * 50, top = u * 10).height(u * 57),
                    horizontalArrangement = Arrangement.spacedBy(u * 14)) {
                    LexiconData.trendingTags.forEachIndexed { i, tag ->
                        Box(Modifier.width(u * listOf(153,154,149,135)[i]).fillMaxHeight()
                            .clip(CircleShape).background(if (night) palette.card else palette.paper).border(u * 1.5f, rule, CircleShape).clickable {
                                LexiconData.getWordById(tag.wordId)?.let { vm.openWord(it) }
                            }, contentAlignment = Alignment.Center) {
                            Text(tag.label, color = leaf, fontFamily = BodyFontFamily, fontSize = type(20))
                        }
                    }
                    val categories = Modifier.size(u * 72, u * 57).action("All categories", directory)
                    if (night) Icon(Icons.Outlined.GridView, null, categories.padding(u * 7), tint = leaf)
                    else Art(sheet, 697, 718, 72, 57, categories)
                }
                Spacer(Modifier.height(gap * .5f))
                if (!night && daily.id == LexiconData.wordOfTheDay.id) {
                    Box(Modifier.fillMaxWidth().height(u * 295)) {
                        Art(sheet, 0, 787, sheet.width, 295, Modifier.fillMaxSize()
                            .action("Word of the day. ${daily.word}. ${daily.definitions.first()}", openDaily))
                        Box(Modifier.offset(u * 274, u * 85).size(u * 78, u * 86)
                            .action("Pronounce ${daily.word}") { vm.pronounce(daily.word) })
                    }
                } else {
                    WordOfTheDayCard(word = daily, viewModel = vm, modifier = Modifier.padding(horizontal = u * 44))
                }
                Spacer(Modifier.height(gap * .5f))
                HomeHeading(palette, "Explore by Category", "View all", u, directory)
                Spacer(Modifier.height(u * 8))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = u * 42),
                    horizontalArrangement = Arrangement.spacedBy(u * 21)) {
                    LexiconData.categories.forEachIndexed { index, category ->
                        // Off-screen cards must not increase the shelf height at large system font sizes.
                        val shape = RoundedCornerShape(u * 24)
                        val width = if (index < 4) 171 else 258
                        Column(Modifier.size(u * width, u * 213).clip(shape)
                            .background(palette.card).border(u, rule, shape)
                            .clickable { vm.openCategory(category.id) },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            if (index < 4) {
                                val artSize = Modifier.size(u * 167, u * 135)
                                if (night) Art(sheet, 46 + index * 190, 1156, 163, 131, artSize)
                                else Art(sheet, 44 + index * 192, 1166, 167, 135, artSize)
                            } else {
                                Image(folioPainter(category.id, night), null,
                                    Modifier.size(u * 167, u * 135).padding(u * 6))
                            }
                            Text(category.title, fontFamily = LongFontFamily, color = ink,
                                fontSize = type(19), lineHeight = type(31), maxLines = 1)
                            Text(category.subtitle, fontFamily = BodyFontFamily, color = if (night) palette.muted else ink,
                                fontSize = type(15), lineHeight = type(27), maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(gap))
                HomeHeading(palette, "From the Library", "View all articles", u) { vm.openLibrary(null) }
                Spacer(Modifier.height(u * 6))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = u * 38),
                    horizontalArrangement = Arrangement.spacedBy(u * 21)) {
                    LexiconData.articles.forEachIndexed { index, article ->
                        val saved = article.id in state.bookmarkedArticleIds
                        val shape = RoundedCornerShape(u * 22)
                        val thumb = if (night) listOf(49,403,683)[index] else listOf(50,409,693)[index]
                        Row(Modifier.size(u * (if (index == 0) 350 else 262), u * 172)
                            .clip(shape).background(if (night) palette.card else palette.paper).border(u, rule, shape).clickable { vm.openLibrary(article.id) }) {
                            if (index == 0) Spacer(Modifier.width(u * 12))
                            val width = if (index == 0) 109 else 99
                            val thumbSize = Modifier.size(u * width, u * 170)
                            if (night) Art(sheet, thumb, 1465, if (index == 0) 108 else 98, 171, thumbSize)
                            else Art(sheet, thumb, 1477, width, 170, thumbSize)
                            Column(Modifier.weight(1f).fillMaxHeight().padding(start = u * 16, top = u * 18)) {
                                Text(article.title, modifier = Modifier.padding(end = u * 10), color = ink, fontFamily = LongFontFamily, fontSize = type(18),
                                    lineHeight = type(26), maxLines = 3)
                                Spacer(Modifier.weight(1f))
                                Row(Modifier.fillMaxWidth().height(u * 62), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Schedule, null, Modifier.size(u * 20), tint = palette.metadata)
                                    Text(" ${article.readMinutes} min read", fontSize = type(13), color = palette.metadata)
                                    Spacer(Modifier.weight(1f))
                                    Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        if (saved) "Remove bookmark" else "Bookmark",
                                        Modifier.size(u * 56).clickable { vm.toggleArticleBookmark(article.id) }
                                            .padding(u * 16), tint = leaf)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(gap * .4f))
            }
            if (night) {
                BottomNav(vm)
            } else Box(Modifier.fillMaxWidth().height(u * 158), contentAlignment = Alignment.Center) {
                Row(Modifier.size(u * 810, u * 120).shadow(u * 12, CircleShape,
                    ambientColor = Color(0xFFAC8754), spotColor = Color(0xFFB39672))
                    .background(palette.dock, CircleShape)) {
                    val tabs = listOf(TabKey.HOME, TabKey.DICTIONARY, TabKey.SEARCH, TabKey.COLLECTIONS, TabKey.EXPLORE)
                    tabs.forEachIndexed { i, tab ->
                        val label = tab.name.lowercase().replaceFirstChar { it.uppercase() }
                        val center = listOf(103,254,412,575,744)[i]
                        Column(Modifier.weight(listOf(152f,151f,165f,161f,181f)[i]).fillMaxHeight()
                            .clip(CircleShape).clickable(role = Role.Tab) {
                                if (tab == TabKey.SEARCH) vm.openSearch() else vm.setActiveTab(tab)
                            }.semantics { selected = tab == TabKey.HOME },
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            if (tab == TabKey.SEARCH) {
                                Spacer(Modifier.height(u * 4))
                                val seal = Modifier.size(u * 93).clip(CircleShape).semantics { contentDescription = label }
                                Art(sheet, 366, 1682, 93, 93, seal)
                            } else {
                                Spacer(Modifier.height(u * 19))
                                val icon = Modifier.size(u * 48, u * 47).clip(CircleShape)
                                if (tab == TabKey.EXPLORE) androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Explore, null, icon, tint = leaf)
                                else Art(sheet, center - 24, 1698, 48, 47, icon)
                                Spacer(Modifier.height(u * 5))
                                Text(label, fontFamily = BodyFontFamily, fontSize = type(18), lineHeight = type(27),
                                    color = if (i == 0) leaf else palette.muted)
                                if (i == 0) Box(Modifier.padding(top = u * 5).size(u * 8).background(leaf, CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeading(palette: HomePalette, title: String, action: String, u: Dp, onClick: () -> Unit) {
    val scale = u.value
    Row(Modifier.fillMaxWidth().height(u * 66).padding(horizontal = u * 46),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = palette.ink, fontFamily = LongFontFamily, fontSize = (27 * scale).sp)
        Spacer(Modifier.weight(1f).padding(horizontal = u * 16).height(u)
            .then(if (title == "From the Library") Modifier.background(palette.rule) else Modifier))
        Row(Modifier.fillMaxHeight().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
            Text(action, color = palette.leaf, fontFamily = BodyFontFamily, fontSize = (19 * scale).sp)
            Spacer(Modifier.width(u * 16))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(u * 23), tint = palette.leaf)
        }
    }
}
