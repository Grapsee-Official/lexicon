package com.lexicon.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NightArtTest {
    @Test
    fun washClearsTheOutsideAndPreservesTheSubject() {
        for (wide in listOf(false, true)) {
            for (grain in listOf(-1f, 0f, 1f)) {
                for (edge in listOf(0f, 1f)) {
                    assertEquals(0f, landscapeOpacity(.8f, edge, grain, wide), .001f)
                }
                assertEquals(0f, landscapeOpacity(.22f, .5f, grain, wide), .001f)
                assertEquals(1f, landscapeOpacity(.8f, .5f, grain, wide), .001f)
            }
        }
    }

    @Test
    fun aWideTitleProtectsMoreOfTheLineWithoutHidingTheSky() {
        fun opacity(y: Float, wide: Boolean) = landscapeOpacity(.52f, y, 0f, wide)
        assertTrue(opacity(.5f, true) < opacity(.5f, false))
        assertTrue(opacity(.14f, true) > opacity(.5f, true))
    }

    @Test
    fun eachNightIllustrationHasOneValidCell() {
        val sheets = Moon.values().groupBy { it.atlas }
        assertEquals(7, sheets.size)
        for (sheet in sheets.values) {
            val layout = sheet.first()
            assertEquals((0 until layout.columns * layout.rows).toList(), sheet.map { it.cell }.sorted())
        }
    }

    @Test
    fun specificScenesWinOverGenericSubjects() {
        assertEquals(Moon.Garden, nightSubject("collection-favorites-ill_col_favorites"))
        assertEquals(Moon.Study, nightSubject("collection-studylist-ill_col_studylist"))
        assertEquals(Moon.Journal, nightSubject("collection-bookmarks-ill_col_bookmarks"))
        assertEquals(Moon.Ink, nightSubject("collection-notes-ill_col_notes"))
        assertEquals(Moon.Books, nightSubject("notes-books"))
        assertEquals(Moon.Post, nightSubject("companion_header"))
    }
}
