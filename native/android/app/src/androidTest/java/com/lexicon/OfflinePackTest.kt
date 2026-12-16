package com.lexicon

import android.net.ConnectivityManager
import androidx.test.platform.app.InstrumentationRegistry
import com.lexicon.ui.screens.Argos
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OfflinePackTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val direct = Argos.route("es", "pt")
    private val pivot = Argos.route("es", "fr")

    @Test fun download() = runBlocking {
        assertEquals(50, Argos.languages.size)
        assertEquals(1, direct.size)
        assertEquals(2, pivot.size)
        for (from in Argos.languages) for (to in Argos.languages) {
            assertEquals(from == to, Argos.route(from.code, to.code).isEmpty())
        }
        for (pack in direct + pivot) Argos.install(app, pack)
    }

    @Test fun offline() = runBlocking {
        assertNull(app.getSystemService(ConnectivityManager::class.java).activeNetwork)
        val input = "Buenos días, ¿cómo estás?"
        assertTrue(Argos.translate(app, direct, input).contains("Bom dia"))
        val answer = Argos.translate(app, pivot, input)
        assertTrue(answer, answer.isNotBlank() && answer != input && '▁' !in answer)
        Argos.remove(app, pivot.first())
        assertFalse(pivot.first().installed(app))
        assertTrue(runCatching { Argos.translate(app, pivot, input) }.isFailure)
        assertTrue(direct.first().installed(app))
    }
}
