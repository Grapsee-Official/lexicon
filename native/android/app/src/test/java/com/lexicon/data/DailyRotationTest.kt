package com.lexicon.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyRotationTest {
    @Test fun archiveKeepsTheExistingUtcSequence() {
        val expected = listOf("serendipity", "solitude", "wanderlust", "ephemeral")
        assertTrue(LexiconData.dailyCount > expected.size)
        expected.forEachIndexed { offset, id ->
            assertEquals(id, LexiconData.wordForDay(20_812L + offset).id)
        }
        for (day in -30L..30L) {
            val entry = LexiconData.wordForDay(day)
            assertEquals(entry, LexiconData.wordForDay(day + LexiconData.dailyCount))
            assertTrue(entry.definitions.isNotEmpty() && entry.examples.isNotEmpty() && entry.etymology.isNotBlank())
        }
    }

    @Test fun expressionsUseStableIdsAndRespectLanguage() {
        val catalogue = LexiconData.idiomsAndPhrases
        assertEquals(catalogue.size, catalogue.distinctBy { it.id }.size)
        assertEquals("Once in a blue moon", LexiconData.expressionsMatching(" MOON ", "English").single().phrase)
        assertEquals("Al settimo cielo", LexiconData.expressionsMatching("moon", "it").single().phrase)
        catalogue.forEach {
            assertTrue(it in LexiconData.expressionsMatching(it.phrase, it.language))
            assertTrue(it in LexiconData.expressionsMatching(it.example))
        }
    }

    @Test fun guidedFamiliesAreDistinctAndIncludeTheExploreLessons() {
        assertEquals(guidedForms.size, guidedForms.distinctBy { it.word }.size)
        assertEquals(4, guidedForms.count { it.family.base == "care" })
        assertTrue(guidedForms.map { it.word }.containsAll(listOf(
            "unhelpful", "reusable", "unkindness", "careless", "hopeful", "ephemeral", "carer", "usable"
        )))
        assertTrue(guidedForms.groupBy { it.family }.values.all { family ->
            family.size > 1 && family.any { it.word == it.family.base }
        })
    }

    @Test fun eachArchiveWindowContainsDistinctWords() {
        for (end in 20000L..20007L) {
            val choices = List(LexiconData.dailyCount) { LexiconData.wordForDay(end - it).id }
            assertEquals(choices.size, choices.distinct().size)
        }
    }
}
