package com.lexicon.ui.screens

import com.lexicon.world.*
import org.junit.Assert.*
import org.junit.Test

class GuildPortraitTest {
    @Test fun portraitIdsSurviveReorderingAndUnknownIdsAreInvalid() {
        assertEquals("sorrel", GuildRecord().portrait)
        assertFalse(GuildRecord(portrait = "unknown").valid())
        assertEquals(20, Travellers.all.map { it.id }.toSet().size)
        assertEquals(AlderRoad.cloaks.size, Travellers.cloaks.size)
        for (model in Travellers.all) {
            assertEquals(model, Travellers[model.id])
            val r = GuildRecord(portrait = model.id)
            assertTrue(r.valid())
            assertEquals(model.id, r.copy(journey = Journey("master")).portrait)
        }
    }

    @Test fun eachFaceIsDistinctAndUnaffectedByCloakChanges() {
        val heads = Travellers.all.map { m ->
            val variants = Travellers.cloaks.indices.map { Portrait(m,it).draw(headOnly = true) }
            assertEquals(1, variants.distinct().size)
            assertEquals(3, Travellers.cloaks.indices.map { Portrait(m,it).draw() }.distinct().size)
            variants.first()
        }
        assertEquals(Travellers.all.size,heads.distinct().size)
    }
}
