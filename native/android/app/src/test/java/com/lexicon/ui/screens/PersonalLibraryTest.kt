package com.lexicon.ui.screens

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Test

class PersonalLibraryTest {
    @Test fun datesUseLocalMidnightAcrossYears() {
        val now = GregorianCalendar(2027, Calendar.JANUARY, 1, 0, 1)
        assertEquals("Today", calendarGroup(now.timeInMillis, now))
        assertEquals("Yesterday", calendarGroup(now.timeInMillis - 120000, now))
        assertEquals("Dec 30, 2026", calendarGroup(now.shift(-2).timeInMillis, now))
        assertEquals("Earlier", calendarGroup(0L, now))
    }

    @Test fun backwardsSelectionKeepsTextAndPlacesCursorAfterFormatting() {
        val result = decorateSelection(TextFieldValue("a leaf falls", TextRange(6, 2)), "**", "**")
        assertEquals("a **leaf** falls", result.text)
        assertEquals(TextRange(10), result.selection)
    }

    @Test fun collapsedSelectionLeavesCursorBetweenTags() {
        val result = decorateSelection(TextFieldValue("a ", TextRange(2)), "<u>", "</u>")
        assertEquals("a <u></u>", result.text)
        assertEquals(TextRange(5), result.selection)
    }
}
