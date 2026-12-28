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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.*
import com.lexicon.ui.theme.BodyFontFamily
import com.lexicon.ui.theme.LongFontFamily
import kotlinx.coroutines.*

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
    val space = LocalConfiguration.current
    val tall = tallStudyLayout(space.screenWidthDp, space.screenHeightDp)
    val res =
        when (page.kind) {
            ChildKind.COLLECTION -> PageArt.Collection
            ChildKind.NOTE_EDITOR,
            ChildKind.NEW_NOTE -> PageArt.Editor
            ChildKind.HISTORY -> PageArt.History
            ChildKind.PROFILE,
            ChildKind.ONBOARDING -> PageArt.Profile
            ChildKind.SETTINGS ->
                when {
                    state.childPage == null -> PageArt.More
                    page.index == 1 || page.index == 7 -> PageArt.Access
                    page.index == 2 -> PageArt.Input
                    page.index == 4 -> PageArt.Privacy
                    page.index == 8 -> PageArt.Help
                    page.index == THEME_PICKER -> PageArt.Appearance
                    else -> PageArt.Settings
                }
            ChildKind.PRACTICE -> PageArt.Flashcards
            ChildKind.STUDY_LIST ->
                when {
                    page.index == 0 -> PageArt.ListDetail
                    page.index == 2 -> PageArt.Progress
                    tall -> PageArt.Planner
                    else -> PageArt.Week
                }
            ChildKind.READING_LIBRARY ->
                when (page.index) {
                    0 -> PageArt.Shelf
                    2 -> PageArt.Garden
                    else -> PageArt.Reader
                }
            ChildKind.LANGUAGES ->
                if (page.index == 2) PageArt.Packs else PageArt.Explorer
            ChildKind.LANGUAGE -> PageArt.Italiano
            ChildKind.IDIOM -> PageArt.Phrases
            else -> PageArt.Roots
        }
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .folioPaper(state.isDark, state.highContrast)
                .imePadding()
        ) {
            val f = Folio(vm, state, maxWidth / 828f, res)
            if (res == PageArt.Reader)
                Box(Modifier.fillMaxSize().statusBarsPadding()) { f.Reader(page.key) }
            else {
                val scroll = rememberScrollState()
                Column(Modifier.fillMaxSize().illustratedScroll(scroll,
                    WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), f.paper)) {
                    with(f) {
                        when (res) {
                            PageArt.Collection -> CollectionDetail(page)
                            PageArt.Editor -> NoteDesk(page)
                            PageArt.ListDetail -> ListDetail(page.key)
                            PageArt.History -> ActivityLog(searchOnly = page.index == 0)
                            PageArt.More -> PersonalHub(false)
                            PageArt.Settings -> SettingsHome()
                            PageArt.Access -> ReadingAccess()
                            PageArt.Input -> InputPreferences()
                            PageArt.Privacy -> PrivacyData()
                            PageArt.Help -> HelpAbout()
                            PageArt.Profile ->
                                if (page.kind == ChildKind.PROFILE) PersonalHub(true)
                                else Introduction(page.index)
                            PageArt.Appearance -> Appearance()
                            PageArt.Flashcards ->
                                if (page.index == 4) StudySession(page) else Flashcards()
                            PageArt.Progress -> LearningProgress()
                            PageArt.Week,
                            PageArt.Planner -> PersonalPlan()
                            PageArt.Shelf -> Bookshelf()
                            PageArt.Garden -> BookDetail(page.key)
                            PageArt.Explorer -> Explorer()
                            PageArt.Italiano -> LanguageProfile(page.key)
                            PageArt.Packs -> Downloads(page.key)
                            PageArt.Phrases -> Expressions(page.sourceCode ?: "en")
                            else -> Builder(page.key)
                        }
                        Gap(22)
                    }
                }
            }
        }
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
        lineHeight = if (night) size(n) * 1.36f else size(n + 6),
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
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
        Modifier.fillMaxWidth().heightIn(min = if (night) 48.dp else u * 74),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprig(Modifier.size(u * 40, u * 52), night)
        if (night) Text(text, Modifier.padding(start = 8.dp).weight(1f), color = ink,
            fontFamily = LongFontFamily, fontSize = 20.sp, lineHeight = 26.sp)
        else Line(text, 34, Modifier.padding(start = u * 16).weight(1f))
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
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(u * 12)) {
        items.forEach { value ->
            val selected = value == active
            Box(
                Modifier.widthIn(min = 64.dp)
                    .heightIn(min = if (s.largeTargets) 56.dp else 48.dp)
                    .then(if (night) Modifier.indexTerm(selected, s.highContrast)
                        else Modifier.frame(38, if (selected) fill(Color(0xFF657044)) else Color.Transparent))
                    .semantics { this.selected = selected }
                    .clickable { select(value) }.padding(horizontal = 14.dp, vertical = 5.dp),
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
                    if (night) Text(value, fontFamily = LongFontFamily, fontSize = 15.sp, color = if (selected) green else ink)
                    else Line(value, 21, color = if (selected) onFill else ink, serif = false)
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
internal fun Folio.Banner(label: String, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=58.dp).frame()
        .clickable(role=Role.Button,onClick=click).padding(horizontal=16.dp,vertical=10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(label.substringBefore(" · "),30,true)
            if (" · " in label) Label(label.substringAfter(" · "),23,color=green)
        }
        Symbol(Icons.AutoMirrored.Outlined.ArrowForward,null,34)
    }
}

@Composable
internal fun Folio.Front(
    title: String,
    subtitle: String,
    hint: String,
    query: String,
    change: (String) -> Unit,
    tool: () -> Unit,
    corner: () -> Unit,
    saved: Boolean? = null,
    submit: (() -> Unit)? = null,
    reading: Boolean = false,
) {
    Column(Modifier.fillMaxWidth()) {
        PageHeading(title,subtitle) {
            if(saved==null) ButtonIcon(Icons.Outlined.History,"History",corner)
            else ButtonIcon(if(saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                if(saved) "Remove bookmark" else "Bookmark",corner)
        }
        val request = remember { androidx.compose.ui.focus.FocusRequester() }
        val focus = LocalFocusManager.current
        Row(
            Modifier
                .padding(horizontal = u * 30)
                .fillMaxWidth()
                .heightIn(min=50.dp)
                .shadow(u * 9, CircleShape)
                .then(if(night) Modifier.nightSearch(CircleShape,s.highContrast) else Modifier.background(Color(0xfffff3e1), CircleShape))
                .padding(horizontal = u * 18),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (reading) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min=50.dp).clickable(onClick = tool).padding(horizontal = u * 16),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Symbol(Icons.AutoMirrored.Outlined.MenuBook, null, 40)
                    Line(hint, 29, Modifier.padding(start = u * 20).weight(1f), green)
                    Symbol(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, 36)
                }
            } else {
                ButtonIcon(Icons.Outlined.Search, "Search") {
                    if(submit==null) request.requestFocus() else { focus.clearFocus(); submit() }
                }
                BasicTextField(
                    query,
                    change,
                    Modifier.weight(1f).focusRequester(request).semantics { contentDescription = hint },
                    textStyle =
                        TextStyle(color = ink, fontFamily = BodyFontFamily, fontSize = 15.sp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions =
                        KeyboardActions(
                            onSearch = {
                                focus.clearFocus()
                                submit?.invoke()
                            }
                        ),
                    cursorBrush = SolidColor(green),
                    decorationBox = { fieldBody ->
                        Box {
                            if (query.isEmpty())
                                Text(hint, color = if (night) com.lexicon.ui.theme.DarkMutedForeground else green.copy(alpha = .92f), fontFamily = BodyFontFamily, fontSize = 14.sp)
                            fieldBody()
                        }
                    },
                )
                if (query.isNotEmpty()) ButtonIcon(Icons.Outlined.Close, "Clear") { change("") }
                ButtonIcon(Icons.Outlined.Tune, "Options", tool)
            }
        }
    }
}
