package com.lexicon.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.R
import com.lexicon.data.*
import com.lexicon.ui.components.featherWatercolor
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.LongFontFamily
import kotlinx.coroutines.*

// The new folios share an 828-unit layout. Painting coordinates stay in the
// original artist's grid so rescaling a phone never changes the composition.
internal fun ChildPage.gardenTab(): TabKey? =
    when (kind) {
        ChildKind.PRACTICE ->
            TabKey.COLLECTIONS.takeIf { (key.isEmpty() && index == 0) || index == 4 }
        ChildKind.STUDY_LIST ->
            if (index == 0) TabKey.COLLECTIONS else TabKey.DICTIONARY.takeIf { index in 2..3 }
        ChildKind.COLLECTION -> TabKey.COLLECTIONS.takeIf { index == 3 || index == 0 }
        ChildKind.NOTE_EDITOR,
        ChildKind.NEW_NOTE -> TabKey.COLLECTIONS
        ChildKind.HISTORY -> TabKey.EXPLORE.takeIf { index in 0..1 }
        ChildKind.SETTINGS -> TabKey.EXPLORE.takeIf { index in setOf(0, 1, 2, 4, 7, 8, THEME_PICKER) }
        ChildKind.PROFILE,
        ChildKind.ONBOARDING -> TabKey.EXPLORE
        ChildKind.READING_LIBRARY ->
            TabKey.COLLECTIONS.takeIf {
                index == 0 || (index in 2..3 && classics.any { it.id == key })
            }
        ChildKind.LANGUAGES -> TabKey.DICTIONARY.takeIf { index == 0 || index == 2 }
        ChildKind.LANGUAGE -> TabKey.DICTIONARY.takeIf { index == 0 }
        ChildKind.IDIOM -> TabKey.DICTIONARY.takeIf { index == 0 && key.isEmpty() }
        ChildKind.WORD_ACTIONS -> TabKey.DICTIONARY.takeIf { index == 2 }
        else -> null
    }

@Composable
internal fun GardenPage(vm: LexiconViewModel, page: ChildPage) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    // Both plan paintings have their own composition and native layout.
    val space = LocalConfiguration.current
    val tall = tallStudyLayout(space.screenWidthDp, space.screenHeightDp)
    val res =
        when (page.kind) {
            ChildKind.COLLECTION -> R.drawable.folio_collection
            ChildKind.NOTE_EDITOR,
            ChildKind.NEW_NOTE -> R.drawable.folio_editor
            ChildKind.HISTORY -> R.drawable.folio_history
            ChildKind.PROFILE,
            ChildKind.ONBOARDING -> R.drawable.folio_profile
            ChildKind.SETTINGS ->
                when {
                    state.childPage == null -> R.drawable.folio_more
                    page.index == 1 || page.index == 7 -> R.drawable.folio_access
                    page.index == 2 -> R.drawable.folio_input
                    page.index == 4 -> R.drawable.folio_privacy
                    page.index == 8 -> R.drawable.folio_help
                    page.index == THEME_PICKER -> R.drawable.folio_appearance
                    else -> R.drawable.folio_settings
                }
            ChildKind.PRACTICE -> R.drawable.folio_flashcards
            ChildKind.STUDY_LIST ->
                when {
                    page.index == 0 -> R.drawable.folio_list_detail
                    page.index == 2 -> R.drawable.folio_progress
                    tall -> R.drawable.folio_planner
                    else -> R.drawable.folio_week
                }
            ChildKind.READING_LIBRARY ->
                when (page.index) {
                    0 -> R.drawable.folio_shelf
                    2 -> R.drawable.folio_garden
                    else -> R.drawable.folio_reader
                }
            ChildKind.LANGUAGES ->
                if (page.index == 2) R.drawable.folio_packs else R.drawable.folio_explorer
            ChildKind.LANGUAGE -> R.drawable.folio_italiano
            ChildKind.IDIOM -> R.drawable.folio_phrases
            else -> R.drawable.folio_roots
        }
    val image = artSheet(res)
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(if (state.isDark) com.lexicon.ui.theme.DarkDeep else Color(0xFFFDEDD6))
                .imePadding()
        ) {
            val f = Folio(vm, state, maxWidth / 828f, image,res)
            if (res == R.drawable.folio_reader)
                Box(Modifier.fillMaxSize().statusBarsPadding()) { f.Reader(page.key) }
            else {
                val scroll = rememberScrollState()
                val sky = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                if (
                    !state.isDark &&
                        sky > 0.dp &&
                        !(page.kind == ChildKind.PRACTICE && page.index == 4) &&
                        res in
                            setOf(
                                R.drawable.folio_collection,
                                R.drawable.folio_editor,
                                R.drawable.folio_history,
                                R.drawable.folio_list_detail,
                                R.drawable.folio_more,
                                R.drawable.folio_settings,
                                R.drawable.folio_access,
                                R.drawable.folio_input,
                                R.drawable.folio_privacy,
                                R.drawable.folio_help,
                                R.drawable.folio_profile,
                                R.drawable.folio_appearance,
                                R.drawable.folio_flashcards,
                                R.drawable.folio_progress,
                                R.drawable.folio_week,
                                R.drawable.folio_planner,
                                R.drawable.folio_explorer,
                                R.drawable.folio_roots,
                                R.drawable.folio_packs,
                                R.drawable.folio_phrases,
                                R.drawable.folio_italiano,
                            )
                ) {
                    Image(
                        BitmapPainter(image, IntOffset.Zero, IntSize(image.width, 60)),
                        null,
                        Modifier.fillMaxWidth()
                            .height(sky)
                            .graphicsLayer {
                                alpha = (1f - scroll.value / sky.toPx()).coerceIn(0f, 1f)
                            }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    Brush.horizontalGradient(
                                        .15f to f.paper,
                                        .30f to Color.Transparent,
                                        .71f to Color.Transparent,
                                        .771f to f.paper,
                                    )
                                )
                            },
                        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.78f) }),
                        contentScale = ContentScale.FillBounds,
                    )
                }
                Column(Modifier.fillMaxSize().then(
                    if (state.isDark) Modifier.nightScroll(scroll, sky)
                    else Modifier.statusBarsPadding().verticalScroll(scroll)
                )) {
                    with(f) {
                        when (res) {
                            R.drawable.folio_collection -> CollectionDetail(page)
                            R.drawable.folio_editor -> NoteDesk(page)
                            R.drawable.folio_list_detail -> ListDetail(page.key)
                            R.drawable.folio_history -> ActivityLog()
                            R.drawable.folio_more -> PersonalHub(false)
                            R.drawable.folio_settings -> SettingsHome()
                            R.drawable.folio_access -> ReadingAccess()
                            R.drawable.folio_input -> InputPreferences()
                            R.drawable.folio_privacy -> PrivacyData()
                            R.drawable.folio_help -> HelpAbout()
                            R.drawable.folio_profile ->
                                if (page.kind == ChildKind.PROFILE) PersonalHub(true)
                                else Introduction(page.index)
                            R.drawable.folio_appearance -> Appearance()
                            R.drawable.folio_flashcards ->
                                if (page.index == 4) StudySession(page) else Flashcards(tall)
                            R.drawable.folio_progress -> LearningProgress()
                            R.drawable.folio_week,
                            R.drawable.folio_planner -> PersonalPlan(tall)
                            R.drawable.folio_shelf -> Bookshelf()
                            R.drawable.folio_garden -> BookDetail(page.key)
                            R.drawable.folio_explorer -> Explorer()
                            R.drawable.folio_italiano -> LanguageProfile(page.key)
                            R.drawable.folio_packs -> Downloads(page.key)
                            R.drawable.folio_phrases -> Expressions(page.sourceCode ?: "en")
                            else -> Builder()
                        }
                        Gap(22)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Folio.Paint(
    x: Int,
    y: Int,
    w: Int,
    h: Int,
    mod: Modifier,
    bitmap: ImageBitmap = sheet,
) {
    val filter = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.78f) }) }
    Image(
        BitmapPainter(bitmap, IntOffset(x, y), IntSize(w, h)),
        null,
        mod.aspectRatio(w.toFloat() / h),
        contentScale = ContentScale.Fit,
        colorFilter = filter,
    )
}

@Composable
internal fun Folio.Line(
    value: String,
    n: Int,
    mod: Modifier = Modifier,
    color: Color = ink,
    serif: Boolean = true,
    italic: Boolean = false,
    center: Boolean = false,
) {
    Text(
        value,
        mod,
        color,
        fontFamily = if (serif) LongFontFamily else BodyFontFamily,
        fontSize = size(n),
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        lineHeight = size(n + 6),
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun Folio.Ruler() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = u * 26, vertical = u * 5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(
            Modifier.height(u * 2)
                .weight(1f)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, green)))
        )
        if (!night && s.childPage?.index == 3 && s.childPage?.kind == ChildKind.READING_LIBRARY)
            Paint(
                448,
                140,
                42,
                31,
                Modifier.padding(horizontal = u * 12)
                    .width(u * 35)
                    .featherWatercolor(.12f, .12f, .12f, .12f),
            )
        else
            Sprig(
                Modifier.padding(horizontal = u * 12).size(u * 30, u * 34).graphicsLayer {
                    rotationZ = 34f
                },
                night,
            )
        Spacer(
            Modifier.height(u * 2)
                .weight(1f)
                .background(Brush.horizontalGradient(listOf(green, Color.Transparent)))
        )
    }
}

@Composable
internal fun Folio.Title(text: String, link: String = "", click: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = u * 74),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprig(Modifier.size(u * 40, u * 52), night)
        Line(text, 34, Modifier.padding(start = u * 16).weight(1f))
        if (link.isNotBlank())
            Row(
                Modifier.clickable(onClick = click).padding(vertical = u * 15),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Line(link, 21, color = green, serif = false)
                Symbol(
                    Icons.AutoMirrored.Outlined.ArrowForward,
                    null,
                    29,
                    Modifier.padding(start = u * 10),
                )
            }
    }
}

@Composable
internal fun Folio.Meter(fraction: Float, mod: Modifier = Modifier) {
    Box(mod.height(u * 10).clip(CircleShape).background(line)) {
        Spacer(
            Modifier.fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(if (night) green else Color(0xFF707B45), CircleShape)
        )
    }
}

@Composable
internal fun Folio.Tags(items: List<String>, active: String, select: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(u * 12)) {
        items.forEach { value ->
            val selected = value == active
            Box(
                Modifier.weight(.5f + value.length * .12f)
                    .height(u * 65)
                    .frame(38, if (selected) fill(Color(0xFF657044)) else Color.Transparent)
                    .semantics { this.selected = selected }
                    .clickable { select(value) },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val symbol =
                        when (value) {
                            "Phrases" -> Icons.AutoMirrored.Outlined.MenuBook
                            "Idioms" -> Icons.Outlined.School
                            "Explore roots" -> Icons.Outlined.Spa
                            else -> null
                        }
                    if (symbol != null)
                        Icon(
                            symbol,
                            null,
                            Modifier.padding(end = u * 10).size(u * 29),
                            if (selected) onFill else green,
                        )
                    Line(value, 21, color = if (selected) onFill else ink, serif = false)
                }
            }
        }
    }
}

@Composable
internal fun Folio.Saved(on: Boolean, toggle: () -> Unit) {
    ButtonIcon(
        if (on) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
        if (on) "Remove bookmark" else "Bookmark",
        toggle,
    )
}

@Composable
internal fun Folio.Banner(x: Int, y: Int, w: Int, h: Int, label: String, click: () -> Unit) {
    val mod =
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(u * 28))
            .semantics { contentDescription = label }
            .clickable(onClick = click)
    if (!night) Paint(x, y, w, h, mod.featherWatercolor(.04f, .04f, .03f, .03f))
    else
        Box(mod.frame().heightIn(min = u * 140), contentAlignment = Alignment.CenterStart) {
            NightInset(nightBanner, Modifier.matchParentSize())
            Label(label, 26, true, green, Modifier.fillMaxWidth(.58f).padding(u * 20))
        }
}

// The artist's sky and wash continue behind the live field. The Android status
// bar, actions, editable text and focus handling are supplied by Compose.
@Composable
internal fun Folio.Front(
    title: String,
    subtitle: String,
    field: Int,
    hint: String,
    query: String,
    change: (String) -> Unit,
    tool: () -> Unit,
    corner: () -> Unit,
    saved: Boolean? = null,
    dynamic: Boolean = false,
    submit: () -> Unit = {},
    reading: Boolean = false,
) {
    val scale = 828f / sheet.width
    // The library has more blank sky before its first brushstroke.
    val top = if (field == 455) 94 else 60
    val fieldY = u * ((field - top) * scale)
    val barHeight = u * (if (sheet.width == 934) 76 else 79)
    val back = saved != null && !reading
    Box(Modifier.fillMaxWidth().height(fieldY + barHeight + u * 12)) {
        val live = dynamic || night
        val mod =
            Modifier.fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .featherWatercolor(0f, .14f)
        if (live) {
            val left = if (reading) 476 else if (back) 276 else (sheet.width * .52f).toInt()
            if(night) Moonrise(Modifier.fillMaxWidth().height(fieldY), wideTitle = !back) else if (back && dynamic) {
                // The Tuscany painting has “Italiano” on the book itself.
                Paint(
                    421,
                    144,
                    405,
                    258,
                    Modifier.align(Alignment.BottomEnd)
                        .padding(bottom = barHeight)
                        .fillMaxWidth(.61f)
                        .featherWatercolor(.19f, .16f, .27f, .05f),
                    artSheet(R.drawable.folio_explorer),
                )
            } else
                Paint(
                    left,
                    top,
                    sheet.width - left,
                    field - top,
                    Modifier.align(Alignment.TopEnd)
                        .fillMaxWidth(1f - left.toFloat() / sheet.width)
                        .featherWatercolor(.12f, .18f, .26f, .05f),
                )
            Column(
                Modifier.padding(start = u * 36, top = u * 73)
                    .fillMaxWidth(if (back) .45f else .55f)
            ) {
                Label(title, if (title.length > 15) 36 else 44, true, if(night) ink else green)
                Gap(12)
                Label(subtitle, 23, true)
            }
        } else
            Paint(
                0,
                top,
                sheet.width,
                field + 88 - top,
                mod.semantics { contentDescription = "$title. $subtitle" },
            )
        if (back)
            Box(
                Modifier.align(Alignment.TopStart)
                    .padding(start = u * 24, top = u * 18)
                    .background(paper, CircleShape)
            ) {
                ButtonIcon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", vm::navigateBack)
            }
        val cornerX =
            when (sheet.width) {
                828 -> if (field == 455) 761 else 767
                934 -> if (reading) 862 else 868
                else -> if (back) 794 else 789
            }
        val cornerY =
            when {
                field == 455 -> 132
                back || reading -> 110
                else -> 113
            }
        Box(
            Modifier.offset(u * (cornerX * scale - 37), u * ((cornerY - top) * scale - 37))
                .size(u * 74)
                .clip(CircleShape)
                .background(if (live || saved != null) paper else Color.Transparent)
                .semantics {
                    contentDescription =
                        if (saved == null) "History"
                        else if (saved) "Remove bookmark" else "Bookmark"
                }
                .clickable(onClick = corner),
            contentAlignment = Alignment.Center,
        ) {
            if (saved != null)
                Symbol(
                    if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    null,
                    43,
                )
            else if (live) Symbol(Icons.Outlined.History, null, 40)
        }
        val focus = LocalFocusManager.current
        Row(
            Modifier.offset(y = fieldY - u * 2)
                .padding(horizontal = u * 30)
                .fillMaxWidth()
                .height(barHeight)
                .shadow(u * 9, CircleShape)
                .background(surface, CircleShape)
                .padding(horizontal = u * 18),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (reading) {
                Row(
                    Modifier.fillMaxSize().clickable(onClick = tool).padding(horizontal = u * 16),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Symbol(Icons.AutoMirrored.Outlined.MenuBook, null, 40)
                    Line(hint, 29, Modifier.padding(start = u * 20).weight(1f), green)
                    Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, 36)
                }
            } else {
                ButtonIcon(Icons.Outlined.Search, "Search") {
                    focus.clearFocus()
                    submit()
                }
                BasicTextField(
                    query,
                    change,
                    Modifier.weight(1f).semantics { contentDescription = hint },
                    textStyle =
                        TextStyle(color = ink, fontFamily = BodyFontFamily, fontSize = size(23)),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions =
                        KeyboardActions(
                            onSearch = {
                                focus.clearFocus()
                                submit()
                            }
                        ),
                    cursorBrush = SolidColor(green),
                    decorationBox = { fieldBody ->
                        if (query.isEmpty())
                            Line(hint, 23, color = green.copy(alpha = .87f), serif = false)
                        fieldBody()
                    },
                )
                if (query.isNotEmpty()) ButtonIcon(Icons.Outlined.Close, "Clear") { change("") }
                ButtonIcon(Icons.Outlined.Tune, "Options", tool)
            }
        }
    }
}
