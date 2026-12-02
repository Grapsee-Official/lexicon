package com.lexicon.data

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Explicit local snapshots, excluded from Android device/cloud backup. */
internal class ManuscriptShelf(context: Context) {
    private val directory = File(context.noBackupFilesDir, "manuscript-shelf")
    private val maxBytes = 8 * 1024 * 1024
    private val identity = Regex("[A-Za-z0-9-]{1,100}")
    private fun file(id: String): AtomicFile {
        require(identity.matches(id))
        return AtomicFile(File(directory, "$id.json"))
    }
    private fun strings(values: JSONArray): List<String> =
        (0 until values.length().also { require(it <= 1024) }).map { values.get(it) as String }
    private fun annotations(values: JSONObject): Map<Int, String> {
        require(values.length() <= 1024)
        return values.keys().asSequence().associate { key ->
            val index = key.toInt()
            require(index.toString() == key)
            index to (values.get(key) as String)
        }
    }

    private fun valid(item: TranslationManuscript): Boolean =
        identity.matches(item.id) && item.name.isNotBlank() && item.name.length <= 1024 &&
        item.byteCount in 1..MANUSCRIPT_BYTE_LIMIT && item.sections.size in 1..1024 &&
        item.sections.all { it.isNotEmpty() } && item.text.isNotBlank() &&
        item.text.toByteArray(Charsets.UTF_8).size <= MANUSCRIPT_BYTE_LIMIT &&
        '\u0000' !in item.text && item.position in item.sections.indices &&
        item.bookmarks.all { it in item.sections.indices } &&
        item.notes.all { (index, value) -> index in item.sections.indices && value.length <= 32768 } &&
        item.translatedSections.all { (index, value) -> index in item.sections.indices && value.length <= 65536 } &&
        item.machineTranslatedLeaves.all { it in item.translatedSections } &&
        item.source.length <= 40 && item.target.length <= 40 && item.sourceDescription.length <= 300 &&
        item.displayMode in setOf("Original", "Translation", "Facing leaves")

    fun exportCopy(item: TranslationManuscript): ByteArray = encode(item)
    fun readCopy(data: ByteArray): TranslationManuscript {
        val item = decodeBytes(data)
        return item.copy(id = java.util.UUID.randomUUID().toString())
    }
    private fun encode(item: TranslationManuscript): ByteArray {
        require(valid(item))
        fun indexed(values: Map<Int,String>) = JSONObject().apply {
            values.forEach { (index,value) -> put(index.toString(),value) }
        }
        return JSONObject().put("version",1).put("id",item.id).put("name",item.name)
            .put("byteCount",item.byteCount).put("sections",JSONArray(item.sections))
            .put("source",item.source).put("target",item.target).put("position",item.position)
            .put("bookmarks",JSONArray(item.bookmarks)).put("notes",indexed(item.notes))
            .put("translatedSections",indexed(item.translatedSections)).put("largeType",item.largeType)
            .put("spacious",item.spacious).put("displayMode",item.displayMode).put("sourceDescription",item.sourceDescription).put("machineTranslatedLeaves",JSONArray(item.machineTranslatedLeaves)).toString().toByteArray(Charsets.UTF_8)
            .also { require(it.size <= maxBytes) }
    }
    private fun decode(id:String): TranslationManuscript {
        val data = file(id).openRead().use { stream ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16384)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                require(output.size() + n <= maxBytes)
                output.write(buffer,0,n)
            }
            output.toByteArray()
        }
        return decodeBytes(data).also { require(it.id == id) }
    }
    private fun decodeBytes(data:ByteArray):TranslationManuscript {
        require(data.size in 1..maxBytes)
        val json = JSONObject(Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(data)).toString())
        require(json.getInt("version") == 1)
        val id = json.get("id") as String
        val marks = json.getJSONArray("bookmarks")
        require(marks.length() <= 1024)
        return TranslationManuscript(id,json.getString("name"),json.getInt("byteCount"),
            strings(json.getJSONArray("sections")),json.getString("source"),json.getString("target"),
            json.getInt("position"),(0 until marks.length()).map { marks.getInt(it) }.toSet(),
            annotations(json.getJSONObject("notes")),annotations(json.getJSONObject("translatedSections")),
            json.getBoolean("largeType"),json.getBoolean("spacious"),json.getString("displayMode"),json.optString("sourceDescription"),
            json.optJSONArray("machineTranslatedLeaves")?.let { array -> require(array.length() <= 1024); (0 until array.length()).map { array.getInt(it) }.toSet() }.orEmpty())
            .also { require(valid(it)) }
    }
    data class LoadResult(val items: List<TranslationManuscript>,val hasUnreadable: Boolean)
    fun load(): LoadResult {
        if (!directory.exists()) return LoadResult(emptyList(),false)
        val files = directory.listFiles() ?: return LoadResult(emptyList(),true)
        val names = files.map { it.name.removeSuffix(".bak").removeSuffix(".new") }
            .filter { it.endsWith(".json") }.map { it.removeSuffix(".json") }.distinct().sorted()
        val items = names.take(8).mapNotNull { id -> runCatching { decode(id) }.getOrNull() }
        return LoadResult(items,items.size != names.size)
    }
    fun save(item:TranslationManuscript): Boolean = runCatching {
        val bytes = encode(item)
        require(directory.isDirectory || directory.mkdirs())
        val destination = file(item.id)
        val names = directory.listFiles()?.map { it.name.removeSuffix(".bak").removeSuffix(".new") }
            ?.filter { it.endsWith(".json") }?.distinct() ?: error("Shelf unavailable")
        require(destination.baseFile.name in names || names.size < 8)
        val output = destination.startWrite()
        try { output.write(bytes); destination.finishWrite(output) }
        catch (error:Exception) { destination.failWrite(output); throw error }
    }.isSuccess
    fun remove(id:String):Boolean = runCatching {
        val destination = file(id)
        destination.delete()
        require(!destination.baseFile.exists() && !File(destination.baseFile.path + ".bak").exists() &&
            !File(destination.baseFile.path + ".new").exists())
    }.isSuccess
    fun clear():Boolean = runCatching { !directory.exists() || directory.deleteRecursively() }.getOrDefault(false)
}
