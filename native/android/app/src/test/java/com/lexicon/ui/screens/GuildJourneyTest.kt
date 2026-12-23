package com.lexicon.ui.screens

import com.lexicon.data.LexiconData
import org.junit.Assert.*
import org.junit.Test

class GuildJourneyTest {
    private val road = AlderRoad
    private fun applicant(score: Int) = (0..3).fold(GuildRecord(name="তিথি",language=1)) { r, i ->
        val q = r.assessment[i]
        r.trial(if(i<score) q.answer else q.other)
    }

    @Test fun registrationIsOptionalAndRequiresAllFourTrialsAndConsent() {
        val blank=GuildRecord()
        assertEquals(blank,blank.join())
        assertEquals(blank,blank.trial(road.assessment.first().answer))
        assertFalse(blank.copy(name="Tavi",trials="111").join().member)
        for(score in 0..4) {
            val r=applicant(score)
            assertFalse(r.member)
            assertNull(r.next)
            assertEquals(score,r.score)
            assertEquals(score/2,r.join().rank)
            assertEquals(r.join(),r.join().trial("Read it"))
        }
    }

    @Test fun soloDiscoveriesSurviveJoiningAndCannotFarmRank() {
        var r=GuildRecord()
        road.solo.forEach { r=r.solve(it,it.answer) }
        assertEquals(3,r.completed.size)
        assertEquals(0,r.points)
        val joined=r.copy(name="Tavi",trials="0000").join()
        assertEquals(r.completed,joined.completed)
        assertEquals(0,joined.points)
        assertEquals(joined,joined.solve(road.solo.first(),road.solo.first().answer))
        assertEquals(r,r.solve(road.chapters.first(),road.chapters.first().answer))
    }

    @Test fun allBranchesReachAnEndingWithoutSkippingOrDuplicatingRewards() {
        for(path in 0..63) {
            var r=applicant(0).join()
            for((i,standard) in road.chapters.withIndex()) {
                val q = requireNotNull(r.next)
                assertEquals(standard.id,q.id)
                if (i > 0 && i % 5 == 0) assertEquals(r.decisions.last() == '1',q == standard)
                assertEquals(r,r.solve(q,q.other))
                assertEquals(r,r.choose(true))
                val later=road.chapters[(i+1)%30]
                assertEquals(r,r.solve(later,later.answer))
                r=r.solve(q,q.answer)
                assertEquals(q,r.journal.first())
                assertTrue(r.valid())
                assertEquals(i / 5, r.region)
                assertTrue(r.rankFraction in 0f..1f)
                assertEquals(r,r.solve(q,q.answer))
                assertEquals(10*(i+1),r.points)
                if(i%5==4) {
                    assertNull(r.next)
                    assertTrue(r.pending)
                    val public=path and (1 shl (i/5))!=0
                    r=r.choose(public)
                    assertTrue(r.valid())
                    assertEquals((i / 5 + 1).coerceAtMost(5), r.region)
                    val region=road.provinces[i/5]
                    assertEquals(if(public)region.publicResult else region.privateResult,r.consequence(i/5))
                }
            }
            assertTrue(r.finished)
            assertEquals('S',road.letters[r.rank])
            assertNull(r.next)
            assertEquals(30,r.day)
        }
    }

    @Test fun dispatchIdsAndOptionsAreUnambiguous() {
        val all=road.solo+road.chapters
        assertEquals(all.size,all.distinctBy { it.id }.size)
        assertEquals(road.provinces.size*5,road.chapters.size)
        for(q in all+road.privateRoutes.values+road.languages.indices.flatMap { road.trials(it) }) {
            assertEquals(3,q.options.distinct().size)
            assertTrue(q.answer in q.options)
            assertTrue(q.discovery.isNotBlank())
        }
    }

    @Test fun eachRouteHasASearchableWordAndMeaning() {
        for (m in road.solo + road.chapters + road.privateRoutes.values) {
            val word = requireNotNull(m.fieldWord)
            assertTrue(word.word.isNotBlank() && word.definitions.first().isNotBlank())
            assertEquals(word, LexiconData.getWordById(word.id))
            assertTrue(word.examples.first().contains(word.word, ignoreCase = true))
        }
        val first = road.chapters.first()
        val r = applicant(1).join().solve(first, first.answer)
        assertEquals(listOf(first), r.entries("undamaged", JournalFilter.ALL))
    }

    @Test fun notesAndSearchFollowTheActualRouteWithoutLeakingUnseenLetters() {
        var r = applicant(2).join()
        assertEquals(r, r.annotate("m01", "not yet"))
        repeat(5) {
            val m = requireNotNull(r.next)
            r = r.solve(m, m.answer)
        }
        r = r.choose(false)
        val m = requireNotNull(r.next)
        assertNotEquals(road.chapters[5], m)
        r = r.solve(m, m.answer).annotate(m.id, "  নদীর চিঠি  ")
        val solo = road.solo.first()
        r = r.solve(solo, solo.answer)
        assertTrue(r.valid())
        assertEquals(listOf(solo), r.entries("", JournalFilter.SOLO))
        assertEquals(listOf(m), r.entries("  THORN FERRY ", JournalFilter.GUILD).filter { it.regionIndex == 1 })
        assertEquals(listOf(m), r.entries("চিঠি", JournalFilter.NOTES))
        assertEquals("নদীর চিঠি", r.notes[m.id])
        assertTrue(r.entries(road.chapters[5].passage, JournalFilter.ALL).isEmpty())
        assertEquals(r, r.annotate(m.id, "a".repeat(NOTE_LIMIT + 1)))
        assertTrue(r.annotate(m.id, "   ").notes.isEmpty())
        assertEquals(r, r.solve(m, m.answer))
    }

    @Test fun invalidSnapshotsCannotSkipMissionsOrGrantMembership() {
        val r = applicant(4).join()
        assertTrue(GuildRecord().valid())
        assertTrue(r.valid())
        assertFalse(r.copy(completed = setOf("m02")).valid())
        assertFalse(r.copy(completed = setOf("retired")).valid())
        assertFalse(r.copy(notes = mapOf("m01" to "Missing letter")).valid())
        assertFalse(r.copy(completed = road.chapters.take(6).map { it.id }.toSet()).valid())
        assertFalse(r.copy(decisions = "1").valid())
        assertFalse(r.copy(trials = "101").valid())
        assertFalse(r.copy(seen = false).valid())
        assertFalse(GuildRecord(seen = true, completed = setOf("m01")).valid())
        assertFalse(GuildRecord(name = " ", trials = "10").valid())
        assertTrue(GuildRecord(name = "Nell", trials = "10").valid())
    }

    @Test fun rankMeterStaysWithinItsBandIncludingAtTheFinalRank() {
        var r = applicant(4).join()
        assertEquals(80, r.nextThreshold)
        assertEquals(0f, r.rankFraction)
        repeat(30) {
            val m = requireNotNull(r.next)
            r = r.solve(m, m.answer)
            if (r.pending) r = r.choose(true)
            assertTrue(r.rankFraction in 0f..1f)
        }
        assertNull(r.nextThreshold)
        assertEquals(1f, r.rankFraction)
    }
}
