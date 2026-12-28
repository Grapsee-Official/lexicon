package com.lexicon.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconUiState
import com.lexicon.data.ScreenRoute
import com.lexicon.ui.theme.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NightPaperTest {
    @Test fun inkStaysLegibleAtBothEndsOfEverySurface() {
        for (page in NightPaper.entries) {
            val surfaces = listOf(page.base, page.top, page.light, DarkDeep, DarkPrimary, DarkCard, DarkSecondary)
            for (surface in surfaces) {
                for (ink in listOf(DarkForeground, DarkMutedForeground, page.detail, DarkHighlight, DarkAccent)) {
                    val ratio = (ink.luminance() + .05f) / (surface.luminance() + .05f)
                    assertTrue("$page ink $ink on $surface has contrast $ratio", ratio >= 4.5f)
                }
            }
        }
    }

    @Test fun midnightSurfacesStayCloseToTheNightCover() {
        val scheme = LexiconDarkColors
        assertEquals(Color(0xff071119), scheme.background)
        assertEquals(Color(0xff0b151b), scheme.surface)
        assertEquals(Color(0xff0f171d), DarkMidnightPaper)
        assertEquals(Color(0xff26313a), DarkSecondary)
        val surfaces = with(scheme) {
            listOf(background, surface, primaryContainer, secondaryContainer, tertiaryContainer, surfaceVariant,
                surfaceDim, surfaceBright, surfaceContainerLowest, surfaceContainerLow, surfaceContainer,
                surfaceContainerHigh, surfaceContainerHighest, scrim, DarkSearchPill, DarkSelected)
        }
        for (color in surfaces + NightPaper.entries.flatMap { listOf(it.light, it.top, it.base) }) {
            assertTrue("Unexpected surface $color", color.blue > color.green && color.green > color.red &&
                color.blue <= .29f && color.blue - color.red < .14f)
        }
        val inks = with(scheme) { listOf(primary, secondary, tertiary, onSurface, onBackground, onSurfaceVariant) }
        for (color in inks + NightPaper.entries.map { it.detail }) {
            assertTrue("Expected warm ink $color", color.red > color.green && color.green > color.blue)
        }
        for ((light, dark) in listOf(DarkForeground to DarkSelected, scheme.primary to scheme.onPrimary,
            scheme.secondary to scheme.onSecondary, scheme.tertiary to scheme.onTertiary)) {
            val ratio = (light.luminance() + .05f) / (dark.luminance() + .05f)
            assertTrue("Control contrast $ratio", ratio >= 4.5f)
        }
    }

    @Test fun nestedPagesTakePrecedenceOverTheOpeningTab() {
        val root = LexiconUiState(route = ScreenRoute.COLLECTIONS, isDark = true)
        assertEquals(NightPaper.Library, root.nightPaper)
        val cases = mapOf(
            ChildKind.TRANSLATION_STUDIO to NightPaper.Languages,
            ChildKind.PRACTICE to NightPaper.Study,
            ChildKind.WORD_ACTIONS to NightPaper.Dictionary,
            ChildKind.READING_LIBRARY to NightPaper.Reading,
            ChildKind.PROFILE to NightPaper.Settings,
            ChildKind.EXPLORE to NightPaper.Explore,
        )
        for ((kind, expected) in cases) {
            assertEquals(expected, root.copy(childPage = ChildPage(kind)).nightPaper)
        }
    }
}
