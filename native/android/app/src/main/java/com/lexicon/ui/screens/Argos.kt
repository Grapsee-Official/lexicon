package com.lexicon.ui.screens

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lexicon.data.StudioLanguage
import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray

@Keep
internal object Argos {
    init { System.loadLibrary("lexora_translate") }
    private external fun catalogNative(): String
    private external fun translateNative(path: ByteArray, text: ByteArray): ByteArray?
    data class Pack(val id: String, val url: String, val bytes: Long, val hash: String) {
        fun dir(context: Context) = File(context.noBackupFilesDir, "mt/$id-$hash")
        fun installed(context: Context) = dir(context).resolve("model/model.bin").isFile &&
            (dir(context).resolve("sentencepiece.model").isFile || dir(context).resolve("bpe.model").isFile)
    }
    val packs = catalogNative().lineSequence().filter { it.isNotBlank() }.map {
        val a = JSONArray(it)
        Pack(a.getString(0), a.getString(1), a.getLong(2), a.getString(3))
    }.associateBy { it.id }
    val languages = packs.keys.map { it.substringBefore('_') }.distinct().map { code ->
        StudioLanguage(code, when (code) {
            "pb" -> "Portuguese (Brazil)"
            "zt" -> "Chinese (Traditional)"
            "zh" -> "Chinese (Simplified)"
            else -> Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH)
        })
    }.sortedBy { it.name }
    fun route(from: String, to: String): List<Pack> {
        if (from == to) return emptyList()
        packs["${from}_$to"]?.let { return listOf(it) }
        return listOf(packs["${from}_en"] ?: return emptyList(), packs["en_$to"] ?: return emptyList())
    }
    private val disk = Mutex()
    suspend fun translate(context: Context, route: List<Pack>, text: String) = withContext(Dispatchers.IO) {
        disk.withLock {
            require(route.isNotEmpty() && '\u0000' !in text)
            route.fold(text) { input, pack ->
                ensureActive()
                check(pack.installed(context))
                val result = translateNative(pack.dir(context).path.toByteArray(), input.toByteArray())
                    ?.decodeToString()?.takeIf { it.isNotBlank() } ?: error("Translation failed")
                result
            }
        }
    }
    suspend fun remove(context: Context, pack: Pack) = withContext(Dispatchers.IO) {
        disk.withLock { check(pack.dir(context).deleteRecursively()) }
    }
    suspend fun install(context: Context, pack: Pack, progress: suspend (Long) -> Unit = {}) = withContext(Dispatchers.IO) {
        disk.withLock {
            if (pack.installed(context)) return@withLock
            val dest = pack.dir(context)
            val root = requireNotNull(dest.parentFile)
            root.mkdirs()
            val stage = File(root, ".install")
            stage.deleteRecursively()
            check(stage.mkdir())
            val archive = File(root, ".archive")
            try {
                check(root.usableSpace > pack.bytes * 3)
                val digest = MessageDigest.getInstance("SHA-256")
                val connection = URL(pack.url).openConnection() as HttpsURLConnection
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 20000
                connection.readTimeout = 45000
                try {
                    check(connection.responseCode == 200)
                    connection.inputStream.use { input ->
                        archive.outputStream().use { output ->
                            val buffer = ByteArray(65536)
                            var total = 0L
                            while (true) {
                                ensureActive()
                                val n = input.read(buffer)
                                if (n < 0) break
                                total += n
                                check(total <= pack.bytes)
                                digest.update(buffer, 0, n)
                                output.write(buffer, 0, n)
                                progress(total)
                            }
                            check(total == pack.bytes)
                        }
                    }
                } finally { connection.disconnect() }
                check(digest.digest().joinToString("") { "%02x".format(it) } == pack.hash)
                ZipInputStream(archive.inputStream().buffered()).use { zip ->
                    while (true) {
                        ensureActive()
                        val entry = zip.nextEntry ?: break
                        val name = entry.name.substringAfter('/', "")
                        if (entry.isDirectory || !(name == "sentencepiece.model" || name == "bpe.model" ||
                            name.matches(Regex("model/[a-zA-Z0-9_.-]+")))) continue
                        val file = stage.resolve(name)
                        check(file.canonicalPath.startsWith(stage.canonicalPath + "/"))
                        file.parentFile?.mkdirs()
                        file.outputStream().use { zip.copyTo(it) }
                    }
                }
                check((stage.resolve("sentencepiece.model").isFile || stage.resolve("bpe.model").isFile) && stage.resolve("model/model.bin").isFile)
                ensureActive()
                if (dest.exists()) check(dest.deleteRecursively())
                check(stage.renameTo(dest))
            } finally { archive.delete(); stage.deleteRecursively() }
        }
    }
}

@Composable
internal fun PackManager(ink: Color, accent: Color) {
    var from by rememberSaveable { mutableStateOf("en") }
    var to by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (source in listOf(true, false)) {
            val code = if (source) from else to
            StudioLanguagePicker(if (source) "From" else "To",
                Argos.languages.find { it.code == code }?.name ?: "Choose language",
                Argos.languages, "Choose language", ink, accent) {
                if (source) from = it else to = it
            }
            if (source) HorizontalDivider(color = accent.copy(.22f))
        }
        if (from.isNotBlank() && to.isNotBlank() && from != to) {
            TextButton(onClick = { val old = from; from = to; to = old }) { Text("Swap languages") }
        }
        val hint = when {
            from.isBlank() || to.isBlank() -> "Choose both languages to check available packs."
            from == to -> "Choose two different languages."
            Argos.route(from, to).isEmpty() -> "No offline translation route is available for this pair."
            else -> null
        }
        if (hint != null) Box(Modifier.padding(horizontal = 10.dp)) { SettingsBody(hint, ink) }
        PackControls(from, to, ink) {}
    }
}

@Composable
internal fun PackControls(from: String, to: String, ink: Color, changed: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember(from, to) { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Argos.Pack?>(null) }
    var version by remember { mutableStateOf(0) }
    val route = Argos.route(from, to)
    val installed = remember(version) { Argos.packs.values.filter { it.installed(context) } }
    val missing = route - installed.toSet()
    fun update(remove: Argos.Pack? = null) {
        busy = true
        status = ""
        scope.launch {
            try {
                if (remove != null) Argos.remove(context, remove)
                else missing.forEach { Argos.install(context, it) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "Could not update packs. Check storage and connection, then retry." }
            finally { busy = false; version++; changed() }
        }
    }
    if (route.size == 2) Text("Via English · both packs are required.", color = ink)
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    else if (missing.isNotEmpty()) {
        Text(missing.joinToString(" + ") { it.id.replace("_"," → ") }, color = ink)
        Button(onClick = { update() }) { Text("Download · ${(missing.sumOf { it.bytes } + 999999) / 1000000} MB") }
    } else if (route.isNotEmpty()) Text("Ready offline", color = ink)
    if (status.isNotEmpty()) Text(status, color = ink)
    if (installed.isNotEmpty()) {
        var expanded by remember { mutableStateOf(false) }
        TextButton(onClick = { expanded = !expanded }) { Text("Installed packs (${installed.size})") }
        if (expanded) installed.forEach { pack ->
            val mb = remember(pack) { pack.dir(context).walkTopDown().filter { it.isFile }.sumOf { it.length() } / 1000000 }
            TextButton(onClick = { confirm = pack }, enabled = !busy) {
                Text("Remove ${pack.id.replace("_", " → ")} · $mb MB")
            }
        }
    }
    confirm?.let { pack ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text("Remove ${pack.id.replace("_", " → ")}?") },
            text = { Text("All routes using this pack will need it downloaded again.") },
            confirmButton = { TextButton(onClick = { confirm = null; update(pack) }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } })
    }
}
