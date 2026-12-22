package com.lexicon.ui.screens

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
        }.onSuccess { record.value = it; error.value = false }.onFailure { error.value = true }
    }

    fun save(value: GuildRecord) {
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
            }.onSuccess { error.value = false }.onFailure { error.value = true }
        }
    }

    private fun encode(r: GuildRecord) = JSONObject()
        .put("schema", 1).put("seen", r.seen).put("name", r.name).put("language", r.language)
        .put("interest", r.interest).put("role", r.role).put("cloth", r.cloth).put("gear", r.gear)
        .put("trials", r.trials).put("member", r.member).put("completed", r.completed.joinToString(","))
        .put("decisions", r.decisions).toString()

    private fun decode(raw: String): GuildRecord {
        val j = JSONObject(raw)
        require(j.getInt("schema") == 1)
        return GuildRecord(j.getBoolean("seen"), j.getString("name"), j.getInt("language"),
            j.getInt("interest"), j.getInt("role"), j.getInt("cloth"), j.getInt("gear"),
            j.getString("trials"), j.getBoolean("member"),
            j.getString("completed").split(',').filter(String::isNotBlank).toSet(), j.getString("decisions")).also {
            require(it.language in AlderRoad.languages.indices && it.interest in 0..2 && it.role in 0..2)
            require(it.cloth in 0..2 && it.gear in 0..2 && it.trials.matches(Regex("[01]{0,4}")))
            require(!it.member || (it.name.isNotBlank() && it.trials.length == 4))
            require(it.decisions.matches(Regex("[01]{0,6}")) && it.day - it.decisions.length * 5 in 0..5)
        }
    }
}
