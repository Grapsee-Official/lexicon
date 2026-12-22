package com.lexicon.ui.screens

import org.junit.Assert.*
import org.junit.Test

class ExploreCatalogTest {
    private val data = ExploreCatalog

    @Test fun destinationsHaveStableDistinctKeysAndArtwork() {
        val records = with(data) {
            tools + stories + curios + words + trails + readings + companion + expressions +
                roots + locales + editions + bonus + featured + shop + walks + detours + phrases + decks + places
        }
        assertEquals(records.size, data.entries.size)
        records.forEach {
            assertSame(it, data.entries[it.id])
            assertTrue(it.title.isNotBlank() && it.body.isNotBlank())
            assertNotEquals(0, it.art)
        }
        assertTrue(data.curios.all { it.source.startsWith("https://") })
    }

    @Test fun eachCollectionHasTwoDifferentTales() {
        data.stories.forEachIndexed { i, shelf ->
            assertEquals(shelf.title, data.readings[i].sub)
            assertEquals(shelf.title, data.companion[i].sub)
            assertNotEquals(data.companion[i].body, data.readings[i].body)
        }
    }

    @Test fun everyPracticeWordHasALinkAndDefinition() {
        assertEquals(data.words.size, data.examples.size)
        data.trails.forEachIndexed { i, story ->
            val deck = data.trailWords[i]
            assertTrue(deck.isNotEmpty())
            deck.forEach { n ->
                val title = data.words[n].title
                assertTrue(title, Regex("\\b$title\\b", RegexOption.IGNORE_CASE).containsMatchIn(story.body))
                assertEquals(3, data.examples[n].size)
            }
        }
    }

    @Test fun lessonsAreCompleteAndSearchIsCaseInsensitive() {
        data.languages.forEachIndexed { i, phrases ->
            assertEquals(data.locales[i].title, phrases[0])
            assertEquals(5, phrases.drop(3).distinct().size)
        }
        assertEquals("Verdant", data.words.matching("  vErDaNt  ").single().title)
        assertEquals("Bengali", data.locales.matching("বাংলা").single().title)
    }
}
