package com.lexicon.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.icu.lang.UCharacter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

data class CatalogLanguage(val code: String, val name: String, val wordCount: Long, val translationCount: Long)
data class CatalogInfo(val wordCount: Long, val translationCount: Long, val complete: Boolean,
                       val developmentOnly: Boolean, val languages: List<CatalogLanguage>,
                       val fileSizeBytes: Long = 0, val schemaVersion: Int = 0, val sha256: String = "")

internal class OfflineCatalog private constructor(private val db: SQLiteDatabase, val info: CatalogInfo) : AutoCloseable {
    companion object {
        private const val PREFIX = "offline_catalog/"
        private const val WORD_COLUMNS = "w.id,w.word,w.phonetic,w.part_of_speech,w.definitions,w.etymology,w.synonyms,w.antonyms,w.examples,w.language"
        private const val WORD_FROM = " JOIN catalog_word_languages c ON c.id=w.id JOIN catalog_languages lang ON lang.code=c.code "
        private val posAliases = mapOf("adj" to "adjective", "adv" to "adverb", "prep" to "preposition", "conj" to "conjunction", "intj" to "interjection")
        private fun sha(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(128 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 255) }
        }

        /** No network. Install a signed bundle asset into app-private storage, verify before opening. */
        fun openBundled(context: Context, allowDevelopment: Boolean): OfflineCatalog? = runCatching {
            val manifest = JSONObject(context.assets.open(PREFIX + "catalog.json").bufferedReader().use { it.readText() })
            require(manifest.getInt("catalog_version") == 2 && manifest.getInt("schema_version") == 2)
            require(manifest.getString("file") == "lexicon.sqlite")
            val development = manifest.getBoolean("development_only")
            val complete = manifest.getBoolean("coverage_gate_passed")
            require(allowDevelopment || (!development && complete))
            val expected = manifest.getString("sha256")
            require(expected.matches(Regex("[0-9a-f]{64}")))
            val bytes = manifest.getLong("file_size_bytes")
            require(bytes > 0)
            val directory = File(context.filesDir, "offline_catalog").apply { mkdirs() }
            val target = File(directory, expected + ".sqlite")
            if (!target.isFile || target.length() != bytes || sha(target) != expected) {
                val temp = File.createTempFile("install-", ".tmp", directory)
                try {
                    context.assets.open(PREFIX + "lexicon.sqlite").use { input ->
                        FileOutputStream(temp).use { output ->
                            val buffer = ByteArray(128 * 1024)
                            var copied = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                copied += read
                                require(copied <= bytes)
                                output.write(buffer, 0, read)
                            }
                            output.fd.sync()
                        }
                    }
                    require(temp.length() == bytes && sha(temp) == expected)
                    if (target.exists()) require(target.delete())
                    require(temp.renameTo(target))
                } finally { temp.delete() }
            }
            val database = SQLiteDatabase.openDatabase(target.absolutePath, null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
            try {
                val info = readInfo(database, manifest)
                OfflineCatalog(database, info)
            } catch (error: Throwable) {
                database.close()
                throw error
            }
        }.getOrNull()

        private fun readInfo(database: SQLiteDatabase, manifest: JSONObject): CatalogInfo {
            val metadata = mutableMapOf<String, String>()
            database.rawQuery("SELECT key,value FROM catalog_metadata", null).use { c ->
                while (c.moveToNext()) metadata[c.getString(0)] = c.getString(1)
            }
            require(metadata["catalog_version"] == "2" && metadata["schema_version"] == "2")
            val languages = mutableListOf<CatalogLanguage>()
            database.rawQuery("SELECT code,name,word_count,translation_count FROM catalog_languages ORDER BY name,code", null).use { c ->
                while (c.moveToNext()) languages += CatalogLanguage(c.getString(0), c.getString(1), c.getLong(2), c.getLong(3))
            }
            val words = manifest.getLong("word_count")
            val translations = manifest.getLong("translation_count")
            require(words > 0 && languages.sumOf { it.wordCount } == words && languages.sumOf { it.translationCount } == translations)
            require(metadata["word_count"] == words.toString() && metadata["translation_count"] == translations.toString())
            require(metadata["coverage_gate_passed"] == manifest.getBoolean("coverage_gate_passed").toString())
            require(metadata["development_only"] == manifest.getBoolean("development_only").toString())
            val declared = manifest.getJSONArray("language_codes")
            require((0 until declared.length()).map { declared.getString(it) }.toSet() == languages.map { it.code }.toSet())
            return CatalogInfo(words, translations, manifest.getBoolean("coverage_gate_passed"), manifest.getBoolean("development_only"), languages, manifest.getLong("file_size_bytes"), manifest.getInt("schema_version"), manifest.getString("sha256"))
        }

        private fun fold(value: String): String =
            Normalizer.normalize(UCharacter.foldCase(Normalizer.normalize(value.trim(), Normalizer.Form.NFC), true), Normalizer.Form.NFC)

        // Exclusive binary-collation upper bound for every Unicode prefix.
        private fun upper(prefix: String): String? {
            val points = prefix.codePoints().toArray()
            for (i in points.indices.reversed()) {
                if (points[i] == Character.MAX_CODE_POINT) continue
                points[i] += 1
                if (points[i] in 0xD800..0xDFFF) points[i] = 0xE000
                return String(points, 0, i + 1)
            }
            return null
        }

        private fun pos(raw: String): PartOfSpeech {
            val value = raw.lowercase(Locale.ROOT)
            val name = posAliases[value] ?: value
            return PartOfSpeech.entries.firstOrNull { it.label() == name } ?: PartOfSpeech.OTHER
        }
        private fun stringList(raw: String): List<String> = runCatching {
            val values = JSONArray(raw)
            (0 until values.length()).mapNotNull { values.opt(it) as? String }
        }.getOrDefault(emptyList())
        private fun entry(c: Cursor): WordEntry {
            fun text(index: Int) = if (c.isNull(index)) "" else c.getString(index)
            val rawPos = text(3)
            return WordEntry(id = text(0), word = text(1), phonetic = text(2),
                partOfSpeech = pos(rawPos), definitions = stringList(text(4)), etymology = text(5),
                synonyms = stringList(text(6)), antonyms = stringList(text(7)), examples = stringList(text(8)),
                language = text(9), originPeriod = "", frequency = "", level = "", sourcePartOfSpeech = rawPos)
        }
    }

    private fun words(sql: String, args: List<String>): List<WordEntry> = runCatching {
        db.rawQuery(sql, args.toTypedArray()).use { c -> buildList { while (c.moveToNext()) add(entry(c)) } }
    }.getOrDefault(emptyList())

    fun byId(id: String): WordEntry? = words("SELECT $WORD_COLUMNS FROM words w WHERE w.id=?", listOf(id)).firstOrNull()

    fun exact(spelling: String, preferredLanguage: String? = null): List<WordEntry> {
        val key = fold(spelling)
        if (key.isEmpty()) return emptyList()
        val constraint = if (preferredLanguage == null) "" else " AND lang.name=?"
        val args = listOf(key) + listOfNotNull(preferredLanguage)
        return words("SELECT $WORD_COLUMNS FROM word_lookup l JOIN words w ON w.id=l.id $WORD_FROM WHERE l.folded=?$constraint ORDER BY (c.code='en') DESC,c.code,w.id LIMIT 64", args)
    }

    /** Index-only prefix search followed by escaped phrase search of genuine stored fields. */
    fun search(query: String, scope: String, language: String, limit: Int, partOfSpeech: String = "All Types", languageCode: String? = null): List<WordEntry> {
        val clean = query.trim().take(256)
        val key = fold(clean)
        if (key.isEmpty() || scope == "Idioms" || limit <= 0) return emptyList()
        val count = limit.coerceIn(1, 1000)
        val langConstraint = if (languageCode != null) " AND c.code=?" else if (language == "All Languages") "" else " AND lang.name=?"
        val pos = partOfSpeech.lowercase(Locale.ROOT)
        val posValues = (listOf(pos) + posAliases.filterValues { it == pos }.keys).distinct()
        val posConstraint = if (partOfSpeech == "All Types") "" else if (pos == "other")
            " AND lower(coalesce(w.part_of_speech,'')) NOT IN ('noun','verb','adjective','adj','adverb','adv','pronoun','preposition','prep','conjunction','conj','interjection','intj')"
            else " AND lower(w.part_of_speech) IN (" + posValues.joinToString(",") { "?" } + ")"
        val constraints = langConstraint + posConstraint
        val langArgs = (if (languageCode != null) listOf(languageCode) else if (language == "All Languages") emptyList() else listOf(language)) +
            (if (partOfSpeech == "All Types" || pos == "other") emptyList() else posValues)
        val result = linkedMapOf<String, WordEntry>()
        if (scope == "All" || scope == "Words") {
            val high = upper(key)
            val range = if (high == null) "l.folded>=?" else "l.folded>=? AND l.folded<?"
            val args = listOf(key) + listOfNotNull(high) + langArgs + listOf(key, count.toString())
            val sql = "SELECT $WORD_COLUMNS FROM word_lookup l JOIN words w ON w.id=l.id $WORD_FROM WHERE $range$constraints ORDER BY (l.folded=?) DESC,(c.code='en') DESC,l.folded,c.code,w.id LIMIT ?"
            words(sql, args).forEach { result[it.id] = it }
        }
        if (scope != "Words" && result.size < count) {
            val column = when (scope) { "Meanings" -> "words_fts.definitions"; "Examples" -> "words_fts.examples"; else -> "words_fts" }
            val phrase = "\"" + clean.replace("\"", "\"\"") + "\""
            val args = listOf(phrase) + langArgs + listOf(count.toString())
            val sql = "SELECT $WORD_COLUMNS FROM words_fts JOIN words w ON w.rowid=words_fts.docid $WORD_FROM WHERE $column MATCH ?$constraints ORDER BY (c.code='en') DESC,w.word,w.id LIMIT ?"
            words(sql, args).forEach { result.putIfAbsent(it.id, it) }
        }
        return result.values.take(count)
    }

    fun browse(code: String, offset: Int, limit: Int): List<WordEntry> =
        words("SELECT $WORD_COLUMNS FROM catalog_word_languages c JOIN words w ON w.id=c.id WHERE c.code=? ORDER BY c.sort_key,c.id LIMIT ? OFFSET ?",
            listOf(code, limit.coerceIn(1, 200).toString(), offset.coerceAtLeast(0).toString()))

    fun translations(wordId: String): List<WordTranslation> = runCatching {
        db.rawQuery("""
            SELECT coalesce(reg.name,t.target_language),t.target_language,t.translated,t.transliteration,t.sense,t.source_language
            FROM translations t LEFT JOIN catalog_language_registry reg ON reg.code=t.target_language
            WHERE t.word_id=? ORDER BY reg.name,t.target_language,t.sense,t.translated,t.transliteration,t.source_language
        """.trimIndent(), arrayOf(wordId)).use { c ->
            buildList {
                while (c.moveToNext()) add(WordTranslation(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)))
            }
        }
    }.getOrDefault(emptyList())

    fun sources(wordId: String): List<String> = runCatching {
        db.rawQuery("SELECT DISTINCT page_url FROM word_sources WHERE word_id=? ORDER BY page_url", arrayOf(wordId)).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
    }.getOrDefault(emptyList())

    override fun close() { db.close() }
}
