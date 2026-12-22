package com.lexicon.ui.screens

import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Test

class StudyDataTest {
    @Test fun planAdaptsToUsablePhoneHeight() {
        assertEquals(true, tallStudyLayout(360,728))
        assertEquals(false, tallStudyLayout(360,588))
        assertEquals(false, tallStudyLayout(800,600))
    }
    @Test fun weeksRunMondayThroughSundayAcrossYearBoundaries() {
        val sunday = GregorianCalendar(2027, Calendar.JANUARY, 3)
        assertEquals("2026-12-28", sunday.monday().key())
        assertEquals("2027-01-04", sunday.shift(1).monday().key())
        assertEquals("2027-01-03", sunday.key())
    }

    @Test fun onlyThisWeeksRatingsReachTheChart() {
        val friday = GregorianCalendar(2026, Calendar.DECEMBER, 25)
        val history = (-29..0).map { ActivityDay(friday.shift(it).key(), 3, 1) }
        val monday = friday.monday().key()
        val week = studyBars(history, "Week", monday)
        assertEquals(listOf(3,3,3,3,3,0,0), week.map { it.count })
        val month = studyBars(history, "Month", monday)
        assertEquals(6, month.size)
        assertEquals(90, month.sumOf { it.count })
    }

    @Test fun streakAllowsTodayToBeUnfinished() {
        val counts = listOf(4,0,1,2,0).map { ActivityDay("", it, 0) }
        assertEquals(2, reviewStreak(counts))
        assertEquals(2, reviewStreak(counts.dropLast(1)))
        assertEquals(0, reviewStreak(counts + ActivityDay("",0,0)))
        assertEquals(0, reviewStreak(emptyList()))
    }

    @Test fun completionRoundsAndStaysWithinTheMeter() {
        assertEquals(0, percentOf(0,0))
        assertEquals(78, percentOf(267,342))
        assertEquals(100, percentOf(25,20))
    }
}
