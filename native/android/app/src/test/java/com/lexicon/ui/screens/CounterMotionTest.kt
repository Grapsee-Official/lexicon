package com.lexicon.ui.screens

import com.lexicon.world.CounterMotion
import com.lexicon.world.Alderwick
import org.junit.Assert.*
import org.junit.Test

class CounterMotionTest {
    @Test fun greetsOnlyTheVisitorAtThisCounter() {
        val desks = mapOf("desks" to Triple(178f,572f,1f), "dispatch" to Triple(613f,572f,1f),
            "master" to Triple(400f,173f,.75f))
        for ((id,desk) in desks) for (stop in Alderwick.house.stops.values) {
            assertEquals(id == stop.id, CounterMotion.withinReach(stop.at, desk.first, desk.second, desk.third))
        }
    }

    @Test fun pausesAtTheLastStrokeAndResumesAfterTheHandReturns() {
        val clerk = CounterMotion()
        fun tick(t: Long, here: Boolean) = clerk.update(t, here, here, false, 900)
        tick(0,false)
        tick(200,false)
        tick(300,true)
        assertEquals(2,clerk.exposure)
        assertEquals(0f,clerk.rise,0f)
        tick(700,true)
        tick(1000,true)
        assertEquals(3,clerk.exposure)
        tick(15000,true)
        assertEquals(200L,clerk.writingTime)
        tick(15100,false)
        assertEquals(200L,clerk.writingTime)
        tick(15500,false)
        assertEquals(0f,clerk.rise,0f)
        assertTrue(clerk.writingTime > 200L)
    }

    @Test fun reducedMotionUsesStillExposures() {
        val clerk = CounterMotion()
        for (time in 0L..10000L step 112L) {
            clerk.update(time, true, true, true, 0)
            assertEquals(2,clerk.exposure)
            assertEquals(0L,clerk.writingTime)
        }
    }
}
