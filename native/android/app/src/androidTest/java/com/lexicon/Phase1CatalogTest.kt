package com.lexicon

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lexicon.engine.LexiconEngine
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import android.os.SystemClock

@RunWith(AndroidJUnit4::class)
class Phase1CatalogTest {
    @Test fun actualFiveLanguageCatalogueThroughJni() {
        val inst=InstrumentationRegistry.getInstrumentation()
        val dir=File(inst.targetContext.cacheDir,"phase1-native-catalog").apply { mkdirs() }
        val asset=inst.context.assets
        val db=File(dir,"lexicon.sqlite")
        asset.open("phase1_catalog/lexicon.sqlite").use { source -> db.outputStream().use { source.copyTo(it) } }
        val cases=JSONArray(asset.open("phase1_catalog/cases.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val engine=LexiconEngine()
        try {
            val begin=SystemClock.elapsedRealtimeNanos()
            assertTrue("Actual canonical catalogue failed to load",engine.loadDatabase(dir.absolutePath))
            val loadMs=(SystemClock.elapsedRealtimeNanos()-begin)/1_000_000.0
            val times=mutableListOf<Double>()
            val languages=mutableSetOf<String>()
            var supplementary=0
            for(i in 0 until cases.length()){
                val item=cases.getJSONObject(i)
                val id=item.getString("id")
                val word=item.getString("word")
                val defs=item.getJSONArray("definitions")
                val expected=(0 until defs.length()).map { defs.getString(it) }
                val start=SystemClock.elapsedRealtimeNanos()
                val byId=engine.getWordById(id)
                times.add((SystemClock.elapsedRealtimeNanos()-start)/1_000_000.0)
                assertNotNull(id,byId)
                assertEquals(id,byId!!.id)
                assertEquals(word,byId.word)
                assertEquals(expected,byId.definitions)
                assertEquals(id,engine.lookup(word)?.id)
                assertEquals(id,engine.lookup(item.getString("nfd"))?.id)
                assertTrue(engine.prefixSearch(item.getString("prefix"),20).isNotEmpty())
                if(word.any { it.isHighSurrogate() })supplementary++
                languages.add(item.getString("language"))
            }
            assertEquals(setOf("ar","bn","en","th","zh"),languages)
            assertTrue(cases.length()>=100)
            assertFalse(engine.loadDatabase(File(dir,"missing").absolutePath))
            assertEquals(cases.getJSONObject(0).getString("id"),engine.lookup(cases.getJSONObject(0).getString("word"))?.id)
            assertTrue(engine.fuzzySearch("test",1,0).isEmpty())
            val sorted=times.sorted()
            fun p(n:Double)=sorted[(kotlin.math.ceil(n*sorted.size).toInt()-1).coerceAtLeast(0)]
            android.util.Log.i("LexoraPhase1","CATALOG JNI PASS cases=${cases.length()} supplementary=$supplementary load_ms=$loadMs p50_ms=${p(.50)} p95_ms=${p(.95)} p99_ms=${p(.99)} engine_bytes=${engine.getMemoryUsage().totalBytes}")
        } finally {
            engine.close()
            dir.deleteRecursively()
        }
    }
}
