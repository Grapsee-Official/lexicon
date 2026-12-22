package com.lexicon.ui.screens

import com.lexicon.data.ActivityWindow
import org.junit.Assert.*
import org.junit.Test

class SettingsPagesTest {
    @Test
    fun searchUsesEveryTermAcrossLabelAndDescription() {
        assertTrue(matchesPreference("  ARTWORK  contrast ", "High contrast", "Artwork"))
        assertTrue(matchesPreference("  ", "Theme"))
        assertFalse(matchesPreference("light permissions", "Light", "Appearance"))
    }

    @Test
    fun pausedEditsStayOutOfHistoryAfterRecordingResumes() {
        val pause = ActivityWindow().change(false, 10).change(false, 15)
        assertTrue(pause.visible(9))
        assertFalse(pause.visible(10))
        assertFalse(pause.visible(20))
        val resumed = pause.change(true, 21).change(false, 30).change(true, 40)
        assertTrue(resumed.visible(9))
        assertFalse(resumed.visible(11))
        assertFalse(resumed.visible(21))
        assertTrue(resumed.visible(22))
        assertFalse(resumed.visible(35))
        assertTrue(resumed.visible(41))
    }

    @Test
    fun clearingWhilePausedDoesNotExposeOldActivity() {
        val resumed = ActivityWindow(clearedThrough = 40, pausedSince = 30).change(true, 50)
        assertFalse(resumed.visible(1))
        assertFalse(resumed.visible(40))
        assertFalse(resumed.visible(45))
        assertTrue(resumed.visible(51))
    }
}
