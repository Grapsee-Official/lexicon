package com.lexicon.ui.screens

import com.lexicon.world.*
import org.junit.Assert.*
import org.junit.Test

class GuildRescueTest {
    private fun Journey.walkTo(goal: String): Journey {
        var j = this
        repeat(Alderwick.districts.size) {
            val next = j.routeTo(goal)
            for (leg in j.area.walk(j.stop, next)) j = j.arrive(leg.to)
            assertEquals(next,j.stop)
            if (next == goal) return j
            j = j.cross()
        }
        error("No route to $goal")
    }

    @Test fun allDoorsConnectFromEveryStop() {
        for (start in Alderwick.places.keys) for (goal in Alderwick.places.keys) {
            assertEquals(goal,Journey(start).walkTo(goal).stop)
        }
    }

    private fun rescue(route: String): Journey {
        var j = Journey("mill").answer(errands.first().solution)
        val bell = j.objective
        assertEquals(j,j.beginRescue())
        j = j.walkTo("roll").beginRescue()
        repeat(7) {
            val id = checkNotNull(j.rescue.leg.destination)
            assertEquals(j.routeTo(id),j.guide)
            j = j.walkTo(id)
            val task = j.rescue.task
            if (task == null) {
                assertEquals(TideLeg.LENS,j.rescue.leg)
                assertEquals(j,j.chooseRoute("unknown"))
                j = j.chooseRoute(route)
                assertEquals(j,j.chooseRoute(if (route == "boat") "light" else "boat"))
            } else {
                assertEquals(j,j.rescueAnswer(task.wrong))
                val elsewhere = j.walkTo("entry")
                assertEquals(elsewhere,elsewhere.rescueAnswer(task.solution))
                j = j.rescueAnswer(task.solution)
                assertEquals(j,j.rescueAnswer(task.solution))
            }
            assertTrue(GuildRecord(journey = j).valid())
        }
        assertTrue(j.rescue.finished)
        assertEquals(bell,j.objective)
        assertEquals(j.routeTo(bell!!.where),j.guide)
        assertEquals(j,j.beginRescue())
        return j
    }

    @Test fun soloRescuePersistsItsChoiceAndReturnsToBell() {
        val shore = rescue("light")
        val skiff = rescue("boat")
        assertEquals("Blue lens",shore.rescue.keepsake)
        assertEquals("Ash oar",skiff.rescue.keepsake)
        assertNotEquals(shore.rescue.outcome,skiff.rescue.outcome)
        val solo = GuildRecord(journey = shore)
        assertEquals(solo,solo.transfer())
        assertFalse(solo.copy(journey = shore.copy(rescue = shore.rescue.copy(pilot = true))).valid())
        val desk = shore.walkTo("roll")
        assertEquals(desk,desk.takeFreight("flour"))
    }

    @Test fun joiningAndReturningPreservesRankAndSettledAccounts() {
        val member = GuildRecord(name="Mita",trials="1010",journey=rescue("boat")).join()
        val pilot = member.transfer()
        assertTrue(pilot.valid())
        assertEquals("Pilots’ Guild",pilot.affiliation)
        assertEquals(member.points,pilot.points)
        var j = pilot.journey
        assertEquals(j,j.buyGear("Signal flag"))
        var earned = 0
        for (job in cargoes) {
            j = j.walkTo("roll").takeFreight(job.id)
            assertEquals(j,j.takeFreight("hinges"))
            assertEquals(j,j.deliverFreight())
            val blocked = pilot.copy(journey = j.walkTo("master"))
            assertEquals(blocked,blocked.transfer())
            assertEquals(j,j.collectFreight(job.task.solution))
            j = j.walkTo(job.task.where)
            assertEquals(j,j.collectFreight(job.task.wrong))
            j = j.collectFreight(job.task.solution)
            assertEquals(j,j.deliverFreight())
            j = j.walkTo("roll").deliverFreight()
            earned += job.fare
            assertEquals(earned,j.crew.coins)
            assertEquals(j,j.takeFreight(job.id))
            assertEquals(j,j.deliverFreight())
            assertTrue(j.valid())
        }
        j = j.walkTo("stores")
        for (item in crewOutfit.keys) {
            j = j.buyGear(item)
            assertEquals(item,j.weapon)
            assertEquals(j,j.buyGear(item))
        }
        assertEquals(0,j.crew.coins)
        val returned = pilot.copy(journey = j.walkTo("master")).transfer()
        assertTrue(returned.valid())
        assertEquals(member.affiliation,returned.affiliation)
        assertEquals(j.kit,returned.journey.kit)
        assertEquals(member.points,returned.points)
    }

    @Test fun malformedSavesCannotGrantEquipmentOrCredit() {
        assertFalse(Journey(weapon="Boat hook").valid())
        assertFalse(Rescue(TideLeg.RIDGE,"boat").valid())
        assertFalse(Rescue(TideLeg.LENS,pilot=true).valid())
        assertFalse(Crew(order="pears",delivered=setOf("pears")).valid(true))
        assertFalse(Crew(owned=setOf("Boat hook"),delivered=setOf("flour")).valid(true))
        assertFalse(Crew(owned=setOf("other")).valid(true))
        assertFalse(Crew(collected=true).valid(true))
        assertFalse(Crew(order="flour").valid(false))
        assertFalse(Journey(crew=Crew(delivered=setOf("flour"))).valid())
    }
}
