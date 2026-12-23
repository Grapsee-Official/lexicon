package com.lexicon.ui.screens

import com.lexicon.world.*
import org.junit.Assert.*
import org.junit.Test

class GuildGroundTest {
    @Test fun allLandmarksConnectedWithoutWalkingThroughObstacles() {
        for (area in Alderwick.districts) for (start in area.stops.values) for (end in area.stops.values) {
            val path = requireNotNull(area.ground.route(start.at,end.at)) { "${start.id} to ${end.id}" }
            for (i in 0..path.length.toInt()) {
                val p = path.position(i.toFloat())
                assertTrue("${start.id} to ${end.id} at $p", p in area.ground)
            }
            assertEquals(end.id, Journey(start.id).walkTo(end.at).stop)
        }
    }

    @Test fun tableIsSolidButTapOnRegistrarLeadsToHerDesk() {
        val area = Alderwick.house
        assertEquals("desks", area.atTap(Point(174,560))?.id)
        val p = Point(154,415)
        val q = Point(154,719)
        assertNull(area.ground.route(p,Point(154,569)))
        assertTrue(area.ground.route(p,q)!!.points.any { it.x > 300 })
        assertNull(Alderwick.valley.ground.route(Point(318,856),Point(200,550)))
    }

    @Test fun nearbyNameDoesNotGrantAccessOrChangeTheLastStop() {
        val walker = Journey("jetty").walkTo(Point(503,752))
        assertEquals("jetty",walker.stop)
        assertEquals("Near Boat house",walker.location)
        assertEquals(walker, walker.cross())
        assertFalse(walker.at("inn"))
        assertEquals("slip",walker.walkTo(walker.nearest.at).cross().stop)
    }

    @Test fun progressRequiresActualArrival() {
        val quay = Journey("quay")
        val away = quay.walkTo(Point(670,442))
        assertTrue(away.valid())
        assertEquals(away,away.cross())
        assertEquals(quay,away.walkTo(quay.feet))
        assertEquals("jetty",away.walkTo(quay.feet).cross().stop)
        val pier = Journey("roll").walkTo(Point(261,727))
        assertEquals(pier,pier.beginRescue())
        assertFalse(away.copy(roam = Point(Float.NaN,10f)).valid())
        assertFalse(away.copy(roam = Point(100,556)).valid())
        assertFalse(away.copy(roam = quay.feet).valid())
    }
}
