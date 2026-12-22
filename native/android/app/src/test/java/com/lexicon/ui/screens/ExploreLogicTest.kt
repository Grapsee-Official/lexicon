package com.lexicon.ui.screens

import org.junit.Assert.*
import org.junit.Test

class ExploreLogicTest {
    private val words = ExploreCatalog.words
    private val ids = words.map { it.id }

    @Test fun dailyGoalCountsOnlyTodaysDistinctTrailWords() {
        val done = setOf(ids[0], ids[2], "retired-word")
        assertEquals(listOf(words[1], words[3], words[4]), dailyQueue(words, done, 5))
        assertTrue(dailyQueue(words, done, 2).isEmpty())
        assertTrue(dailyQueue(words, done, 1).isEmpty())
        assertEquals(words, dailyQueue(words, emptySet(), 100))
    }

    @Test fun reviewRestoresOrderAndGradesOnlyOncePerCard() {
        val deck = listOf(ids[5], ids[2], ids[0])
        val first = TrailRound(deck).grade(false).grade(true)
        val restored = TrailRound.decode(first.encode())!!
        assertEquals(first, restored)
        assertFalse(restored.complete)
        val final = restored.grade(false)
        assertTrue(final.complete)
        assertEquals(listOf(ids[5], ids[0]), final.missed)
        assertEquals(final, final.grade(true))
    }

    @Test fun missingEveryCardStillCreatesAFreshAttempt() {
        for (deck in listOf(ids.take(1), ids)) {
            val finished = deck.fold(TrailRound(deck)) { round, _ -> round.grade(false) }
            assertTrue(finished.complete)
            val retry = TrailRound(finished.missed)
            assertFalse(retry.complete)
            assertEquals(deck, retry.deck)
            assertEquals("", retry.marks)
        }
    }

    @Test fun malformedOrObsoleteRoundsAreIgnored() {
        val id = ids.first()
        listOf(null, "", "|", id, "retired|", "$id,$id|+", "$id|++", "$id|?", "$id|+|").forEach {
            assertNull(it, TrailRound.decode(it))
        }
    }

    @Test fun partialLessonAndRetryPreservePhraseIndices() {
        val valid = listOf("0", "1", "2", "3", "4")
        val partial = TrailRound.decode("0,1,2,3,4|+-+", valid)!!
        val retry = TrailRound(partial.grade(false).grade(true).missed)
        assertEquals(listOf("1", "3"), retry.deck)
        assertEquals(retry, TrailRound.decode(retry.encode(), valid))
        assertNull(TrailRound.decode("1,5|+", valid))
        assertNull(TrailRound.decode("0,1|+"))
    }

    @Test fun journeysHaveTwoDistinctEndingsAndAReadingForEachFork() = with(ExploreCatalog) {
        assertEquals(trails.size, walks.size)
        assertEquals(walks.size * 2, detours.size)
        walks.forEachIndexed { i, walk ->
            val pair = detours.slice(i * 2..i * 2 + 1)
            assertEquals(walk.title, trails[i].title)
            assertTrue(pair.all { it.sub == walk.sub && it in reading })
            assertNotEquals(pair.first().body, pair.last().body)
        }
        assertEquals(curios.size, sourceTitles.size)
        assertEquals(curios.size, sourceLibraries.size)
    }

    @Test fun marketAndRailLessonsAreDistinctAndAligned() = with(ExploreCatalog) {
        assertEquals(25, phrases.size)
        languages.forEachIndexed { lang, row ->
            phraseNames.indices.forEach { n ->
                val entry = entries.getValue("phrase-$lang-$n")
                assertEquals(row[n + 3], entry.title)
                assertEquals(languages[0][n + 3], entry.body)
            }
        }
        assertEquals(listOf("Italian", "Spanish", "French"), trainLanguages.map { locales[it].title })
        railPhrases.forEach { (i, answers) ->
            assertEquals(5, answers.distinct().size)
            assertTrue(answers.intersect(languages[i].drop(3).toSet()).isEmpty())
        }
    }
}
