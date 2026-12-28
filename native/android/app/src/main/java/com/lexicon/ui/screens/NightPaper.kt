package com.lexicon.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.lexicon.data.ChildKind
import com.lexicon.data.LexiconUiState
import com.lexicon.data.ScreenRoute
import com.lexicon.ui.theme.*

/** Light on the page, the two colours of a raised panel, and its secondary ink. */
internal enum class NightPaper(val light: Color, val top: Color, val base: Color, val detail: Color) {
    Dictionary(Color(0xff11202a), DarkPrimary, DarkCard, DarkMutedForeground),
    Library(Color(0xff121c24), Color(0xff101b22), DarkCard, Color(0xffcbbda9)),
    Study(Color(0xff142129), Color(0xff111e24), DarkCard, Color(0xffd0c2ae)),
    Languages(Color(0xff102029), Color(0xff0e1b23), DarkCard, DarkMutedForeground),
    Reading(Color(0xff0c161e), DarkMidnightPaper, DarkCard, Color(0xffd0c4b2)),
    Settings(Color(0xff101d25), Color(0xff101a22), DarkCard, DarkMutedForeground),
    Explore(Color(0xff13242f), DarkPrimary, DarkCard, Color(0xffcbbda9)),
}

internal val LexiconUiState.nightPaper: NightPaper
    get() = when (childPage?.kind) {
        ChildKind.SETTINGS, ChildKind.PROFILE, ChildKind.ONBOARDING, ChildKind.HISTORY -> NightPaper.Settings
        ChildKind.READING_LIBRARY -> NightPaper.Reading
        ChildKind.EXPLORE -> NightPaper.Explore
        ChildKind.PRACTICE, ChildKind.STUDY_LIST, ChildKind.ADD_TO_STUDY,
        ChildKind.EDIT_STUDY_LIST, ChildKind.NEW_STUDY_LIST -> NightPaper.Study
        ChildKind.LANGUAGE, ChildKind.LANGUAGES, ChildKind.TRANSLATION, ChildKind.TRANSLATION_STUDIO,
        ChildKind.CONVERSATION, ChildKind.IDIOM, ChildKind.IDIOM_PASSAGE -> NightPaper.Languages
        ChildKind.COLLECTION, ChildKind.NOTE, ChildKind.NEW_NOTE, ChildKind.NOTE_EDITOR,
        ChildKind.TEMPLATE, ChildKind.TEMPLATE_DRAFT, ChildKind.EDIT_TEMPLATE, ChildKind.NEW_TEMPLATE,
        ChildKind.WRITING_STUDIO, ChildKind.DRAFT_EDITOR -> NightPaper.Library
        ChildKind.WORD_SECTION, ChildKind.WORD_PASSAGE, ChildKind.WORD_ACTIONS, ChildKind.SOURCES -> NightPaper.Dictionary
        null -> when (route) {
            ScreenRoute.EXPLORE -> NightPaper.Explore
            ScreenRoute.MORE -> NightPaper.Settings
            ScreenRoute.STUDY_LISTS -> NightPaper.Study
            ScreenRoute.COLLECTIONS, ScreenRoute.MY_NOTES, ScreenRoute.QUICK_TEMPLATES -> NightPaper.Library
            else -> NightPaper.Dictionary
        }
    }

// The page wash stays still while the text scrolls. The outer margins meet the dock.
internal fun Modifier.nightPage(page: NightPaper, contrast: Boolean): Modifier {
    if (contrast) return background(DarkDeep)
    return drawWithCache {
        val sky = Brush.radialGradient(
            0f to page.light, .84f to DarkDeep,
            center = Offset(size.width * .5f, 0f),
            radius = minOf(size.width, size.height * .6f).coerceAtLeast(1f),
        )
        onDrawBehind { drawRect(sky) }
    }
}

// A narrow engraved rule for page titles. The sprig is the existing section mark.
@Composable
internal fun ChapterRule(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val edge = DarkAccent.copy(.05f)
        val brass = DarkAccent.copy(.62f)
        Spacer(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(edge, brass))))
        Sprig(Modifier.size(16.dp, 18.dp).graphicsLayer { rotationZ = 29f }, true)
        Spacer(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(brass, edge))))
    }
}

// Directory entries sit on the same sheet, separated by hairlines rather than tiles.
internal fun Modifier.ledgerEdges(contrast: Boolean = false) = drawWithCache {
    val rule = if (contrast) DarkMutedForeground else DarkAccent.copy(.34f)
    val stroke = 1.dp.toPx()
    onDrawBehind {
        drawLine(rule, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
        drawLine(rule, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
    }
}

// Underline the selected index term without reducing its touch area.
internal fun Modifier.indexTerm(selected: Boolean, contrast: Boolean) = drawWithCache {
    val color = if (selected) DarkHighlight else if (contrast) DarkMutedForeground else DarkSecondary
    val stroke = (if (selected) 2.dp else 1.dp).toPx()
    val y = size.height - stroke / 2
    onDrawBehind { drawLine(color, Offset(0f, y), Offset(size.width, y), stroke) }
}

internal fun Modifier.nightPanel(page: NightPaper, shape: Shape, contrast: Boolean, raised: Boolean = false): Modifier {
    if (contrast) return background(DarkDeep, shape).border(1.dp, DarkMutedForeground, shape)
    if (!raised) return background(page.top.copy(.62f), shape).border(1.dp, DarkSecondary, shape)
    // A bookbinder's double line around featured entries and active study material.
    return background(Brush.verticalGradient(listOf(page.light, page.base)), shape)
        .border(1.dp, DarkAccent.copy(.54f), shape)
        .drawWithCache {
            val inset = 4.dp.toPx()
            val bounds = Size((size.width - inset * 2).coerceAtLeast(0f), (size.height - inset * 2).coerceAtLeast(0f))
            val style = Stroke(.6.dp.toPx())
            val corner = CornerRadius(12.dp.toPx())
            onDrawBehind {
                drawRoundRect(DarkAccent.copy(.20f), Offset(inset, inset), bounds, corner, style)
            }
        }
}

internal fun Modifier.cover(state: LexiconUiState, day: Color, shape: Shape): Modifier =
    if (state.isDark) nightPanel(state.nightPaper, shape, state.highContrast, raised = true)
    else background(day, shape)

internal fun Modifier.nightSearch(shape: Shape, contrast: Boolean) =
    background(DarkSearchPill, shape).border(1.dp, if (contrast) DarkForeground else DarkAccent.copy(.32f), shape)
