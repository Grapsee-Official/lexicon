package com.lexicon.ui.screens

import com.lexicon.world.*
import org.junit.Assert.*
import org.junit.Test

class GuildWorldTest {
    @Test fun irisOnlyDirectsTheTravellerToTheNextLead() {
        val clues = listOf("mill", "quay", "steps", "reed beds", "tower")
        for ((index, hint) in clues.withIndex()) {
            val j = Journey("dispatch", "MQTRB".take(index))
            assertTrue(GuildRecord(journey = j).encounter().contains(hint))
        }
        val pilot = Journey("dispatch", "MQTRBL", "pilot")
        assertTrue(GuildRecord(journey = pilot).encounter().contains("night watch"))
    }

    @Test fun everyRoadIsWalkableInBothDirectionsAndStaysOnTheSheet() {
        for (area in Alderwick.districts) {
            for (road in area.roads) {
                assertTrue(road.length > 0f)
                for (i in 0..100) {
                    val p = road.position(road.length * i / 100)
                    assertTrue(p.x in 0f..800f && p.y in 0f..960f)
                    assertTrue(p.distance(road.reversed().position(road.length * (100-i) / 100)) < .001f)
                }
            }
            for (a in area.stops.keys) for (b in area.stops.keys) {
                val path = area.walk(a,b)
                assertEquals(a == b, path.isEmpty())
                var j = Journey(a)
                for (leg in path) {
                    assertEquals(j.here.at, leg.points.first())
                    j = j.arrive(leg.to)
                    assertEquals(j.here.at, leg.points.last())
                }
                assertEquals(b,j.stop)
                assertEquals(path.sumOf { it.length.toDouble() },area.walk(b,a).sumOf { it.length.toDouble() },.001)
            }
        }
    }

    @Test fun crossingsNeedExplicitActionsAndCannotSkipTheBridge() {
        for (stop in Alderwick.places.values) {
            val j = Journey(stop.id)
            assertEquals(j,j.cross().cross())
            assertEquals(stop.exit ?: stop.id, j.cross().stop)
            assertTrue(j.area.walk(stop.id,"nowhere").isEmpty())
        }
        val j = Journey()
        assertEquals(j, j.arrive("mill"))
        assertEquals(j, j.arrive("entry"))
        assertTrue(j.area.walk("road","mill").any { it.to == "bridge" })
        assertTrue(j.area.walk("road","bell").isEmpty())
        assertEquals(j, j.answer(errands.first().solution))
        assertEquals(j, j.decide("pilot"))
    }

    @Test fun bothEndingsCanBeReachedUsingOnlyTheVisibleGuideAndRoads() {
        for (district in Alderwick.districts) for (start in district.stops.keys) {
            var j = Journey(start)
            var moves = 0
            while (j.objective != null) {
                assertTrue(++moves < 30)
                val next = checkNotNull(j.guide)
                val task = j.task
                j = when {
                    task != null -> {
                        assertEquals(j,j.answer(task.wrong))
                        val after = j.answer(task.solution)
                        assertEquals(after,after.answer(task.solution))
                        after
                    }
                    j.stop == next -> j.cross()
                    else -> j.area.walk(j.stop,next).fold(j) { prev, segment -> prev.arrive(segment.to) }
                }
                assertTrue(j.valid())
            }
            assertEquals("dispatch",j.stop)
            assertEquals("Copper bell",j.decide("village").reward)
            assertEquals("Pilot’s whistle",j.decide("pilot").reward)
            for (side in listOf("pilot", "village")) {
                var watch = j.decide(side)
                val signal = checkNotNull(watch.watch)
                assertEquals(watch, watch.signal(signal.answer))
                while (watch.watchHere == null) {
                    assertTrue(++moves < 40)
                    val nextStop = checkNotNull(watch.guide)
                    watch = if (nextStop == watch.stop) watch.cross()
                        else watch.area.walk(watch.stop,nextStop).fold(watch) { prev, leg -> prev.arrive(leg.to) }
                }
                assertEquals(watch, watch.signal(signal.other))
                val done = watch.signal(signal.answer)
                assertTrue(done.valid() && done.signalled)
                assertEquals(done,done.signal(signal.other))
                assertEquals(signal.result,done.description("Iris"))
                assertNull(done.guide)
            }
            assertEquals(j.decide("pilot"),j.decide("pilot").decide("village"))
            assertTrue(GuildRecord(journey=j).valid())
            assertEquals(j, GuildRecord(name="Iris",trials="1111",journey=j).join().journey)
        }
    }

    @Test fun rejectsInvalidSnapshotsAndEquipment() {
        val start = Journey()
        assertFalse(start.copy(signalled=true).valid())
        assertFalse(start.copy(ending="village").valid())
        assertFalse(start.copy(stop="nowhere").valid())
        assertFalse(start.copy(finds="MQTT").valid())
        assertFalse(GuildRecord(journey=start.copy(weapon="unknown")).valid())
        for (item in Journey.equipment) {
            assertEquals(start,start.equip(item))
            for (id in listOf("smith","arms")) assertEquals(item,Journey(id).equip(item).weapon)
        }
    }
}
