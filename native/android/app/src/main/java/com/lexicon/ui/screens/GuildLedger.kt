package com.lexicon.ui.screens

import com.lexicon.world.Crew
import com.lexicon.world.Rescue
import com.lexicon.world.TideLeg
import com.lexicon.world.Journey
import com.lexicon.world.Travellers

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

/** One local traveller, like the app's personal profile. Keep the last valid save on recovery. */
internal class GuildLedger private constructor(private val app: Context) :
    SQLiteOpenHelper(app, "alderwick.db", null, 1) {
    companion object {
        @Volatile private var instance: GuildLedger? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: GuildLedger(context.applicationContext).also { instance = it }
        }
    }

    private val disk = Executors.newSingleThreadExecutor()
    val record = MutableStateFlow<GuildRecord?>(null)
    val committed = MutableStateFlow<GuildRecord?>(null)
    val error = MutableStateFlow(false)
    init { load() }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE ledger(revision INTEGER PRIMARY KEY, snapshot TEXT NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = error("Unknown schema")

    fun load() = disk.execute {
        runCatching {
            readableDatabase.rawQuery("SELECT snapshot FROM ledger ORDER BY revision DESC", null).use { rows ->
                if (rows.count == 0) {
                    val name = app.getSharedPreferences("personal_profile", 0).getString("name","").orEmpty()
                    GuildRecord(name = name.trim().take(28))
                } else {
                    var saved: GuildRecord? = null
                    while (saved == null && rows.moveToNext()) saved = runCatching { decode(rows.getString(0)) }.getOrNull()
                    checkNotNull(saved)
                }
            }
        }.onSuccess { committed.value = it; record.value = it; error.value = false }.onFailure { error.value = true }
    }

    fun save(value: GuildRecord) {
        if (!value.valid()) {
            error.value = true
            return
        }
        record.value = value
        disk.execute {
            runCatching {
                val db = writableDatabase
                db.beginTransaction()
                try {
                    db.execSQL("INSERT INTO ledger(snapshot) VALUES (?)", arrayOf(encode(value)))
                    db.execSQL("DELETE FROM ledger WHERE revision < (SELECT max(revision)-2 FROM ledger)")
                    db.setTransactionSuccessful()
                } finally { db.endTransaction() }
            }.onSuccess { committed.value = value; error.value = false }.onFailure { error.value = true }
        }
    }

    private fun encode(r: GuildRecord) = JSONObject()
        .put("schema", 1).put("seen", r.seen).put("name", r.name).put("language", r.language)
        .put("interest", r.interest).put("role", r.role).put("cloth", r.cloth).put("gear", r.gear)
        .put("examVersion", r.examVersion).put("trials", r.trials).put("member", r.member).put("completed", r.completed.joinToString(","))
        .put("decisions", r.decisions).put("notes", JSONObject(r.notes))
        .put("portrait", r.portrait)
        .put("journey", JSONObject().put("version", 4)
            .put("x", r.journey.roam?.x?.toDouble()).put("y", r.journey.roam?.y?.toDouble())
            .put("tide", r.journey.rescue.leg.name).put("rescueRoute", r.journey.rescue.route)
            .put("pilot", r.journey.rescue.pilot).put("freight", r.journey.crew.order)
            .put("collected", r.journey.crew.collected)
            .put("delivered", r.journey.crew.delivered.joinToString(","))
            .put("owned", r.journey.crew.owned.joinToString(","))
            .put("signalled", r.journey.signalled).put("stop", r.journey.stop)
            .put("finds", r.journey.finds).put("ending", r.journey.ending).put("weapon", r.journey.weapon))
        .toString()

    private fun decode(raw: String): GuildRecord {
        val j = JSONObject(raw)
        require(j.getInt("schema") == 1)
        return GuildRecord(j.getBoolean("seen"), j.getString("name"), j.getInt("language"),
            j.getInt("interest"), j.getInt("role"), j.getInt("cloth"), j.getInt("gear"),
            j.getString("trials"), j.getBoolean("member"),
            j.getString("completed").split(',').filter(String::isNotBlank).toSet(), j.getString("decisions"),
            if (j.has("notes")) j.getJSONObject("notes").let { notes ->
                notes.keys().asSequence().associateWith { notes.getString(it) }
            } else emptyMap(),
            if (j.has("journey")) j.getJSONObject("journey").let { world ->
                val version = world.getInt("version")
                require(version in 1..4)
                require(world.has("x") == world.has("y"))
                Journey(world.getString("stop"), world.getString("finds"),
                    world.getString("ending"), world.getString("weapon"), version >= 2 && world.getBoolean("signalled"),
                    if (version < 3) Rescue() else Rescue(TideLeg.valueOf(world.getString("tide")),
                        world.getString("rescueRoute"), world.getBoolean("pilot")),
                    if (version < 3) Crew() else Crew(world.getString("freight"), world.getBoolean("collected"),
                        world.getString("delivered").split(',').filter(String::isNotBlank).toSet(),
                        world.getString("owned").split(',').filter(String::isNotBlank).toSet()),
                    if (version >= 4 && world.has("x")) com.lexicon.world.Point(
                        world.getDouble("x").toFloat(), world.getDouble("y").toFloat()) else null)
            } else Journey(),
            if (j.has("portrait")) j.getString("portrait") else Travellers.DEFAULT,
            when {
                j.has("examVersion") -> j.getInt("examVersion")
                j.getString("trials").isEmpty() -> GuildAssessment.CURRENT
                else -> 1
            }
        ).also { require(it.valid()) }
    }
}
