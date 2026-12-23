package com.lexicon.ui.screens

import com.lexicon.world.Journey
import org.junit.Assert.*
import org.junit.Test

class GuildAssessmentTest {
    @Test fun everyRegistrationPathCanBeReplayedWithTheSameQuestionsAndMarks() {
        val questions = mutableMapOf<String, Dispatch>()
        val allCorrect = mutableSetOf<List<String>>()
        for (language in AlderRoad.languages.indices) for (interest in AlderRoad.interests.indices)
            for (role in AlderRoad.roles.indices) for (bits in 0..15) {
                var r = GuildRecord(name = "Ali", language = language, role = role, interest = interest)
                val seen = (0..3).map { i ->
                    val q = r.assessment[i]
                    assertEquals(3, q.options.toSet().size)
                    assertTrue(q.options.none(String::isBlank))
                    assertTrue(q.discovery.isNotBlank())
                    assertEquals(questions.getOrPut(q.id) { q }, q)
                    assertEquals(r, r.trial("outside"))
                    r = r.trial(if (bits and (1 shl i) != 0) q.answer else q.third)
                    assertTrue(r.valid() && r.seen && r.registrationPending && !r.needsInvitation)
                    q
                }
                val member = r.join()
                assertTrue(member.member && member.valid() && !member.registrationPending)
                assertEquals(Integer.bitCount(bits), member.score)
                assertEquals(seen, member.assessment)
                assertEquals(member, member.trial(seen.last().answer))
                if (bits == 15) allCorrect += seen.map { it.id }
            }
        assertEquals(25, questions.size)
        assertEquals(45, allCorrect.size)
    }

    @Test fun legacyApplicantsFinishOnTheOriginalEditionAndKeepTheirLicence() {
        val old = GuildRecord(name = "Mia", examVersion = 1, trials = "10", language = 2)
        assertTrue(old.registrationPending && !old.needsInvitation)
        val questions = AlderRoad.trials(2)
        val member = old.trial(questions[2].answer).trial(questions[3].answer).join()
        assertTrue(member.valid() && member.member)
        assertEquals("1011", member.trials)
        assertEquals(questions, member.assessment)
        assertEquals(20, member.points)
        assertEquals(member, member.preferences(role = 1))
        assertEquals(old, old.preferences(language = 2))
        for (changed in listOf(old.preferences(language = 1), old.preferences(interest = 2), old.preferences(role = 2))) {
            assertEquals("", changed.trials)
            assertEquals(2, changed.examVersion)
        }
        assertEquals(old, old.preferences(interest = -1))
        assertFalse(old.copy(examVersion = 0).valid())
        assertFalse(old.copy(examVersion = 3).valid())
    }

    @Test fun nellRemembersTheRecipientAndTheBakerRemembersTheRecipe() {
        val desk = GuildRecord(name = "Mia", trials = "1011", journey = Journey(stop = "desks"))
        val member = desk.join()
        assertNotEquals(desk.encounter(), member.encounter())
        assertEquals(3, AlderRoad.roles.indices.map { member.copy(role = it).encounter() }.toSet().size)
        var r = member
        repeat(5) { val q = requireNotNull(r.next); r = r.solve(q, q.answer) }
        assertTrue(r.choose(true).encounter().contains("square"))
        assertTrue(r.choose(false).encounter().contains("ferry"))
        val guest = GuildRecord(journey = Journey(stop = "hearth"))
        val solo = AlderRoad.solo.first()
        assertFalse(guest.encounter().contains("lavender"))
        assertTrue(guest.solve(solo, solo.answer).encounter().contains("lavender"))
    }
}
