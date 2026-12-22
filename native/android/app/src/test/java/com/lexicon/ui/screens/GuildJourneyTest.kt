package com.lexicon.ui.screens

import org.junit.Assert.*
import org.junit.Test

class GuildJourneyTest {
    private val road = AlderRoad
    private fun applicant(score: Int) = road.trials(1).foldIndexed(GuildRecord(name="তিথি",language=1)) { i, r, q ->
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
                assertEquals(r,r.solve(q,q.answer))
                assertEquals(10*(i+1),r.points)
                if(i%5==4) {
                    assertNull(r.next)
                    assertTrue(r.pending)
                    val public=path and (1 shl (i/5))!=0
                    r=r.choose(public)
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
}
