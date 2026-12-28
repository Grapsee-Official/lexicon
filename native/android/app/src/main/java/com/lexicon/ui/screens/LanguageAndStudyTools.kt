package com.lexicon.ui.screens

import com.lexicon.ui.theme.DarkAccent
import com.lexicon.ui.theme.DarkHighlight
import com.lexicon.ui.theme.DarkRule
import com.lexicon.ui.theme.DarkSelected
import java.util.Calendar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.lexicon.DailyWordReminder
import com.lexicon.StudyReminder
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import com.lexicon.data.WordEntry
import com.lexicon.data.StudioLanguage
import com.lexicon.ui.theme.LongFontFamily
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp
import com.lexicon.data.NoteCategory
import com.lexicon.data.PortableNoteRecord
import com.lexicon.data.NoteAttachment
import com.lexicon.data.importReadingText
import com.lexicon.data.readingDocumentMimeTypes
import com.lexicon.data.DocumentImportFailure
import com.lexicon.data.PortableVocabulary
import com.lexicon.data.PortableStudyList
import com.lexicon.data.PortableTemplate
import com.lexicon.data.TemplateCategory
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage
import com.lexicon.data.LexiconData
import com.lexicon.ui.theme.DisplayFontFamily
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lexicon.data.LexiconViewModel

@Composable
internal fun LanguagePairForm(vm:LexiconViewModel, initialSource:String?, ink: Color,accent:Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val preferences = remember(context) { context.getSharedPreferences("language_pair",android.content.Context.MODE_PRIVATE) }
    val choices = remember(state.catalogInfo) {
        (listOf("en" to "English") + state.catalogInfo?.languages.orEmpty().map { it.code to it.name } +
            LexiconData.thirtySixLanguages.map { it.second to it.first }).distinctBy { it.first }.sortedBy { it.second }
    }
    val starter = remember { LexiconData.dictionary.flatMap { LexiconData.translationsFor(it) }.map { it.code }.toSet() + "en" }
    var source by rememberSaveable { mutableStateOf(initialSource ?: preferences.getString("source","en").orEmpty()) }
    var target by rememberSaveable { mutableStateOf(preferences.getString("target","").orEmpty()) }
    var native by rememberSaveable { mutableStateOf(preferences.getString("native",null) ?: context.getSharedPreferences("personal_profile",android.content.Context.MODE_PRIVATE).getString("language","en").orEmpty()) }
    var pairs by rememberSaveable { mutableStateOf(ArrayList(preferences.getString("preferredPairs","").orEmpty().split(",").filter { it.contains(":") }.distinct().take(20))) }
    var status by rememberSaveable { mutableStateOf("") }
    fun name(code:String) = choices.firstOrNull { it.first == code }?.second ?: code
    fun valid(s:String,t:String) = s != t && choices.any { it.first == s } && choices.any { it.first == t }
    fun savePairs(next:List<String>) {
        if (preferences.edit().putString("preferredPairs",next.joinToString(",")).commit()) pairs = ArrayList(next)
        else status = "Unable to save preferred pairs."
    }
    fun readiness(code:String):String = when {
        state.catalogInfo?.languages?.any { it.code == code } == true -> "Catalog present"
        code in starter -> "Starter records only"
        else -> "No local records identified"
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("A TABLE OF CORRESPONDENCE",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp)
        ChildParagraph("Keep the languages you return to most often. A saved pair is a preference, not a promise of offline sentence translation.",ink)
        LanguagePairChoice("Native language",native,choices) {
            if (preferences.edit().putString("native",it).commit()) native = it
            else status = "Unable to save native language."
        }
        LanguagePairChoice("Source",source,choices) { source = it; status = "" }
        ChildParagraph(readiness(source),ink)
        LanguagePairChoice("Destination",target,choices) { target = it; status = "" }
        ChildParagraph(readiness(target),ink)
        OutlinedButton(enabled = valid(source,target),onClick = { val previous = source; source = target; target = previous; status = "" }) { Text("Reverse direction") }
        Button(enabled = valid(source,target),onClick = {
            val key = source + ":" + target
            val next = (listOf(key) + pairs.filterNot { it == key }).take(20)
            if (preferences.edit().putString("source",source).putString("sourceName",name(source)).putString("target",target)
                    .putString("preferredPairs",next.joinToString(",")).commit()) {
                pairs = ArrayList(next); status = "Default pair saved for new Translation Studio sessions."
            } else status = "Unable to save the default pair."
        }) { Text("Save as default pair") }
        Text("Preferred directions",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
        if (pairs.isEmpty()) ChildParagraph("No preferred pairs yet.",ink)
        pairs.forEach { pair ->
            val parts = pair.split(":")
            if (parts.size == 2 && valid(parts[0],parts[1])) {
                ChildParagraph(name(parts[0]) + " → " + name(parts[1]),ink)
                Row {
                    TextButton(onClick = { source = parts[0]; target = parts[1]; status = "" }) { Text("Choose") }
                    TextButton(onClick = { savePairs(pairs.filterNot { it == pair }) }) { Text("Forget") }
                }
            }
        }
        ChildParagraph("Installed entries do not guarantee a direct translation for every word or language pair. Native language is recorded independently of the default translation direction.",ink)
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
}

@Composable
private fun LanguagePairChoice(title: String, code: String, choices: List<Pair<String, String>>, select: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text("$title: " + (choices.firstOrNull { it.first == code }?.second ?: "Choose")) }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { (key, label) ->
                androidx.compose.material3.DropdownMenuItem(text = { Text(label) }, onClick = { open = false; select(key) })
            }
        }
    }
}

@Composable
internal fun WordBuilderForm(vm:LexiconViewModel, initial:String, ink:Color,accent:Color) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var prefix by rememberSaveable { mutableStateOf("") }
    var base by rememberSaveable { mutableStateOf(initial) }
    var suffix by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    val candidate = prefix.trim() + base.trim() + suffix.trim()
    val matches = remember(submitted,state.catalogInfo) { if (submitted.isEmpty()) emptyList() else vm.translationEntries(submitted) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Try a spelling", color = ink, fontFamily = DisplayFontFamily, fontSize = 24.sp)
        ChildParagraph("Edit the base or add an ending, then check the spelling against your offline dictionary.",ink)
        OutlinedTextField(prefix,{ prefix = it.take(40); submitted = "" },label = { Text("Prefix") },singleLine = true,modifier = Modifier.fillMaxWidth())
        OutlinedTextField(base,{ base = it.take(80); submitted = "" },label = { Text("Base word") },singleLine = true,modifier = Modifier.fillMaxWidth())
        OutlinedTextField(suffix,{ suffix = it.take(40); submitted = "" },label = { Text("Suffix") },singleLine = true,modifier = Modifier.fillMaxWidth())
        Text(candidate.ifBlank { "Your spelling" },color = ink,fontFamily = DisplayFontFamily,fontSize = 28.sp)
        Button(enabled = base.isNotBlank(),onClick = { submitted = candidate }) { Text("Check spelling in dictionary") }
        if (prefix.isNotEmpty() || suffix.isNotEmpty() || base != initial || submitted.isNotEmpty()) TextButton(onClick = { prefix = ""; suffix = ""; base = initial; submitted = "" }) { Text("Restore starting word") }
        if (submitted.isNotEmpty() && matches.isEmpty()) ChildParagraph("No matching offline entry. This is not proof that the spelling is invalid.",ink)
        matches.take(20).forEach { entry ->
            Text(entry.word + " · " + entry.language,color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
            entry.definitions.take(2).forEach { ChildParagraph(it,ink) }
            OutlinedButton(onClick = { vm.openWord(entry) }) { Text("Open dictionary entry") }
        }
        Text("The root notebook",color = ink,fontFamily = DisplayFontFamily,fontSize = 24.sp)
        ChildParagraph("A small curated collection of historical roots, not an automatic morpheme analysis.",ink)
        OutlinedTextField(query,{ query = it.take(100) },label = { Text("Find a root or derivative") },singleLine = true,modifier = Modifier.fillMaxWidth())
        val roots = LexiconData.morphemeRoots.filter { root -> (listOf(root.root,root.meaning,root.origin)+root.derivatives).any { it.contains(query.trim(),true) } }
        if (roots.isEmpty()) ChildParagraph("No recorded roots match.",ink)
        roots.forEach { root ->
            Text(root.root,color = accent,fontFamily = DisplayFontFamily,fontSize = 24.sp)
            ChildParagraph(root.meaning + " · " + root.origin,ink)
            root.derivatives.forEach { term ->
                TextButton(onClick = { base = term; prefix = ""; suffix = ""; submitted = term }) { Text(term + " · check dictionary") }
            }
        }
    }
}

// Independent word-level review journal. Legacy ordered list progress is not a mastery score.
internal data class RecallRecord(val attempts:Int,val recalled:Int,val interval:Int,val due:Long,val last:Long)
private const val RECALL_BACKUP_LIMIT = 4 * 1024 * 1024
private const val RECALL_RECORD_LIMIT = 10000
private data class PortableRecall(val id:String,val attempts:Int,val recalled:Int,val interval:Int,val due:Long,val last:Long) {
    fun valid():Boolean = id.isNotBlank() && id.length<=512 && '\u0000' !in id &&
        attempts in 1..1000000 && recalled in 0..attempts && interval in 0..90 &&
        last in 1L..253402300799999L && due in last..253402300799999L && due-last <= 90L*86400000
    fun encoded() = listOf(attempts,recalled,interval,due,last).joinToString("|")
}
private fun encodeRecallArchive(rows:List<PortableRecall>):ByteArray {
    require(rows.size in 1..RECALL_RECORD_LIMIT && rows.all { it.valid() } && rows.distinctBy { it.id }.size==rows.size)
    val records=org.json.JSONArray()
    rows.forEach { row -> records.put(org.json.JSONObject().put("id",row.id).put("attempts",row.attempts)
        .put("recalled",row.recalled).put("interval",row.interval).put("due",row.due).put("last",row.last)) }
    return org.json.JSONObject().put("format","lexora-recall").put("version",1).put("records",records)
        .toString().toByteArray(Charsets.UTF_8).also { require(it.size<=RECALL_BACKUP_LIMIT) }
}
private fun decodeRecallArchive(data:ByteArray):List<PortableRecall> {
    require(data.size in 1..RECALL_BACKUP_LIMIT)
    val json=org.json.JSONObject(Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(data)).toString())
    require(json.getString("format")=="lexora-recall" && json.getInt("version")==1)
    val records=json.getJSONArray("records")
    require(records.length() in 1..RECALL_RECORD_LIMIT)
    val rows=(0 until records.length()).map { index ->
        val row=records.getJSONObject(index)
        fun number(key:String):Long {
            val value=row.get(key)
            require(value is Int || value is Long)
            return (value as Number).toLong()
        }
        fun small(key:String):Int = number(key).also { require(it in 0L..1000000L) }.toInt()
        PortableRecall(row.get("id") as String,small("attempts"),small("recalled"),small("interval"),number("due"),number("last"))
            .also { require(it.valid()) }
    }
    require(rows.distinctBy { it.id }.size==rows.size)
    return rows
}
internal class RecallJournal(context:android.content.Context) {
    private val prefs = context.getSharedPreferences("learning_recall",android.content.Context.MODE_PRIVATE)
    fun record(id:String):RecallRecord? = prefs.getString("word:"+id,null)?.let { encoded ->
        runCatching {
            val fields = encoded.split("|")
            RecallRecord(fields[0].toInt(),fields[1].toInt(),fields[2].toInt(),fields[3].toLong(),fields[4].toLong())
        }.getOrNull()?.takeIf { it.attempts > 0 && it.recalled in 0..it.attempts && it.interval in 0..90 }
    }
    fun rate(id:String,rating:Int,sessionKey:String? = null,nextQueue:List<String>? = null):Boolean {
        if (rating !in 0..2) return false
        val prior = record(id)
        val now = System.currentTimeMillis()
        val interval = when(rating) {
            0 -> 0
            1 -> 1
            else -> if ((prior?.interval ?: 0) < 1) 3 else ((prior?.interval ?: 1)*2).coerceAtMost(90)
        }
        val attempts = ((prior?.attempts ?: 0).coerceAtMost(999999)) + 1
        val recalled = ((prior?.recalled ?: 0).coerceAtMost(999999) + if (rating == 2) 1 else 0).coerceAtMost(attempts)
        val next = RecallRecord(attempts, recalled,
            interval,now + if (rating == 0) 600_000L else interval*86_400_000L,now)
        val today = dayKey(0)
        val edit = prefs.edit().putString("word:"+id,listOf(next.attempts,next.recalled,next.interval,next.due,next.last).joinToString("|"))
        val attemptsKey = "day:"+today+":attempts"
        val rememberedKey = "day:"+today+":remembered"
        edit.putInt(attemptsKey,(prefs.getInt(attemptsKey,0).coerceIn(0,999999))+1)
        edit.putInt(rememberedKey,(prefs.getInt(rememberedKey,0).coerceIn(0,999999))+if (rating == 2) 1 else 0)
        val cutoff = dayKey(-29)
        prefs.all.keys.filter { it.startsWith("day:") && it.substringAfter("day:").substringBefore(":") < cutoff }.forEach { edit.remove(it) }
        if (sessionKey != null && nextQueue != null) edit.putString(sessionKey,org.json.JSONArray(nextQueue).toString())
        return edit.commit()
    }
    internal fun backupBytes():ByteArray {
        val keys=prefs.all.keys.filter { it.startsWith("word:") }.sorted()
        require(keys.size in 1..RECALL_RECORD_LIMIT)
        return encodeRecallArchive(keys.map { key ->
            val id=key.removePrefix("word:")
            val row=record(id) ?: error("Unreadable recall record")
            PortableRecall(id,row.attempts,row.recalled,row.interval,row.due,row.last)
        })
    }
    internal fun backupCount():Int = prefs.all.keys.count { it.startsWith("word:") }
    private fun hasRecord(id:String):Boolean = prefs.contains("word:"+id)
    internal fun previewBackup(data:ByteArray):Pair<Int,Int> {
        val records=decodeRecallArchive(data)
        return records.size to records.count { !hasRecord(it.id) }
    }
    internal fun restoreBackup(data:ByteArray):Int {
        val records=decodeRecallArchive(data)
        val missing=records.filter { !hasRecord(it.id) }
        require(backupCount()+missing.size<=RECALL_RECORD_LIMIT)
        if(missing.isEmpty()) return 0
        val edit=prefs.edit()
        missing.forEach { edit.putString("word:"+it.id,it.encoded()) }
        check(edit.commit())
        return missing.size
    }
    private fun dayKey(offset:Int):String {
        val date = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR,offset) }
        return java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(date.time)
    }
    fun activity(offset:Int):Triple<String,Int,Int> {
        val day = dayKey(offset)
        val attempts = prefs.getInt("day:"+day+":attempts",0).coerceAtLeast(0)
        return Triple(day,attempts,prefs.getInt("day:"+day+":remembered",0).coerceIn(0,attempts))
    }
    fun due(id:String,now:Long = System.currentTimeMillis()):Boolean = record(id)?.due?.let { it <= now } ?: true
}

@Composable
internal fun RecallLeaf(vm:LexiconViewModel,entry:WordEntry,ink:Color,accent:Color,card:Color,rule:Color,
                        practiceWords:List<WordEntry> = emptyList(),onRating:(Int)->Boolean) {
    var revealed by rememberSaveable(entry.id) { mutableStateOf(false) }
    var error by rememberSaveable(entry.id) { mutableStateOf(false) }
    var mode by rememberSaveable(entry.id) { mutableStateOf("Meaning") }
    var answer by rememberSaveable(entry.id) { mutableStateOf("") }
    var selected by rememberSaveable(entry.id) { mutableStateOf("") }
    val correct = entry.definitions.firstOrNull().orEmpty()
    val choices = remember(entry.id,practiceWords) {
        (practiceWords.filter { it.id != entry.id && it.language == entry.language && it.word != entry.word }
            .flatMap { it.definitions.take(1) }.filter { it.isNotBlank() && it != correct }.distinct().take(3) + correct)
            .distinct().sortedBy { (entry.id + it).hashCode() }
    }
    val recognition = correct.isNotBlank() && choices.size >= 3
    val activeMode = if (mode == "Recognition" && !recognition) "Meaning" else mode
    fun reset() { revealed = false; error = false; answer = ""; selected = "" }
    fun normalized(value:String) = java.text.Normalizer.normalize(value.trim(),java.text.Normalizer.Form.NFC)
    Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("A LEAF FOR REMEMBRANCE",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        if (practiceWords.isNotEmpty()) {
            listOf("Meaning","Spelling","Recognition").forEach { option ->
                OutlinedButton(enabled = option != "Recognition" || recognition,onClick = { mode = option; reset() },modifier = Modifier.fillMaxWidth()) { Text((if (activeMode == option) "✓ " else "") + option) }
            }
            if (!recognition) ChildParagraph("Recognition needs at least two other distinct recorded meanings in this language.",ink)
        }
        if (activeMode != "Spelling" || revealed) Text(entry.word,color = ink,fontFamily = DisplayFontFamily,fontSize = 34.sp)
        ChildParagraph(entry.language + " · " + entry.partOfSpeechLabel,ink)
        TextButton(onClick = { vm.pronounce(entry.word,entry.language) }) { Text("Listen") }
        if (!revealed) {
            when (activeMode) {
                "Spelling" -> {
                    ChildParagraph("Listen, then type the word exactly, including its accents.",ink)
                    OutlinedTextField(value = answer,onValueChange = { answer = it },label = { Text("Your spelling") },singleLine = true,keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(autoCorrectEnabled = false),modifier = Modifier.fillMaxWidth())
                    Button(enabled = answer.isNotBlank(),onClick = { revealed = true },modifier = Modifier.fillMaxWidth()) { Text("Check spelling") }
                    TextButton(onClick = { revealed = true }) { Text("Reveal spelling") }
                }
                "Recognition" -> {
                    ChildParagraph("Choose the recorded meaning of this word.",ink)
                    choices.forEach { choice -> OutlinedButton(onClick = { selected = choice; revealed = true },modifier = Modifier.fillMaxWidth()) { Text(choice) } }
                }
                else -> {
                    ChildParagraph("Recall its meaning in your own words before turning the leaf.",ink)
                    Button(onClick = { revealed = true },modifier = Modifier.fillMaxWidth()) { Text("Reveal meaning") }
                }
            }
        } else {
            if (activeMode == "Spelling") ChildParagraph(if (answer.isBlank()) "Spelling revealed." else if (normalized(answer) == normalized(entry.word)) "Exact spelling." else "Your spelling: " + answer + " · Recorded spelling: " + entry.word,ink)
            if (activeMode == "Recognition") ChildParagraph(if (selected == correct) "Matches the recorded definition." else "Your choice: " + selected + " · Recorded meaning: " + correct,ink)
            if (entry.definitions.isEmpty()) ChildParagraph("No definition recorded for this entry.",ink)
            entry.definitions.forEach { Text(it,color = ink,fontFamily = LongFontFamily,fontSize = 18.sp) }
            entry.examples.take(2).forEach { ChildParagraph(it,ink) }
            val equivalents = vm.translationsFor(entry).take(8)
            if (equivalents.isNotEmpty()) {
                Text("Recorded equivalents",color = accent,fontFamily = DisplayFontFamily,fontSize = 19.sp)
                equivalents.forEach { ChildParagraph(it.language + " · " + it.translated,ink) }
            }
            ChildParagraph("How well did you remember it?",ink)
            listOf(0 to "Not yet · revisit in 10 minutes",1 to "With effort · tomorrow",2 to "I remembered · a longer interval").forEach { (rating,label) ->
                OutlinedButton(enabled = entry.definitions.isNotEmpty(),onClick = {
                    if (onRating(rating)) reset() else error = true
                },modifier = Modifier.fillMaxWidth()) { Text(label) }
            }
            if (error) ChildParagraph("Review could not be saved. Your place is unchanged.",ink)
        }
    }
    androidx.compose.runtime.DisposableEffect(entry.id) { onDispose { vm.stopPronunciation() } }
}

@Composable
internal fun FirstPracticeLeaf(vm:LexiconViewModel,list:com.lexicon.data.StudyListItem,entry:WordEntry,ink:Color,accent:Color,card:Color,rule:Color) {
    val context = LocalContext.current
    val journal = remember(context) { RecallJournal(context) }
    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChildParagraph("Leaf " + (list.completedWords+1) + " of " + list.wordIds.size,accent)
        RecallLeaf(vm,entry,ink,accent,card,rule) { rating ->
            val current = vm.uiState.value.studyLists.firstOrNull { it.id == list.id }
            if (current == null || current.completedWords != list.completedWords || current.wordIds.getOrNull(current.completedWords) != entry.id) false
            else if (!journal.rate(entry.id,rating)) false
            else { if (rating == 2) vm.advanceStudyList(list.id); true }
        }
        ChildParagraph("Only a remembered word advances the original ordered study list. Other ratings schedule a return; you may revisit it later in Review Session.",ink)
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.PRACTICE,list.id,1)) },modifier = Modifier.fillMaxWidth()) { Text("Review Session") }
    }
}

@Composable
internal fun ReviewStudyList(vm:LexiconViewModel,listId:String,ids:List<String>,ink:Color,accent:Color,card:Color,rule:Color,dueOnly:Boolean = false,preferredCode:String? = null,acrossVolumes:Boolean = false) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val journal = remember(context) { RecallJournal(context) }
    val store = remember(context) { context.getSharedPreferences("learning_recall",android.content.Context.MODE_PRIVATE) }
    val oldStore = remember(context) { context.getSharedPreferences("learning_sessions",android.content.Context.MODE_PRIVATE) }
    val sessionKey = (if (acrossVolumes) "session:all-volumes:" else "session:" + listId + ":") + dueOnly + (preferredCode?.takeIf { it.isNotBlank() }?.let { ":" + it } ?: "")
    val available = remember(ids,state.catalogInfo,preferredCode) {
        ids.distinct().filter { id -> vm.resolveWord(id)?.let { word ->
            word.definitions.isNotEmpty() && (preferredCode.isNullOrBlank() || learningLanguageCode(word.language,state.catalogInfo?.languages.orEmpty().map { it.code to it.name }) == preferredCode)
        } == true }
    }
    fun loadQueue():ArrayList<String> = runCatching {
        val json = org.json.JSONArray(store.getString(sessionKey,null) ?: oldStore.getString(sessionKey,"[]"))
        ArrayList((0 until minOf(json.length(),50)).map { json.getString(it) }.filter { it in ids }.distinct())
    }.getOrElse { arrayListOf() }
    var queue by rememberSaveable(sessionKey) { mutableStateOf(loadQueue()) }
    var started by rememberSaveable(sessionKey) { mutableStateOf(queue.isNotEmpty()) }
    var completed by rememberSaveable(sessionKey) { mutableStateOf(0) }
    var remembered by rememberSaveable(sessionKey) { mutableStateOf(0) }
    var status by rememberSaveable(sessionKey) { mutableStateOf("") }
    var filterDue by rememberSaveable(sessionKey) { mutableStateOf(dueOnly) }
    var refresh by remember { mutableStateOf(0) }
    val records = remember(available,refresh,completed) { available.associateWith { journal.record(it) } }
    val today = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0) }.timeInMillis
    val reviewedToday = records.values.count { it != null && it.last >= today && it.last <= System.currentTimeMillis() }
    val remaining = (state.todayGoalWords.coerceIn(1,50) - reviewedToday).coerceAtLeast(0)
    val eligible = remember(available,filterDue,refresh,records) {
        val now = System.currentTimeMillis()
        available.filter { !filterDue || (records[it]?.due ?: Long.MIN_VALUE) <= now }
            .sortedBy { records[it]?.due ?: Long.MIN_VALUE }
    }
    var beyondGoal by rememberSaveable(sessionKey) { mutableStateOf(false) }
    fun save(next:List<String>):Boolean {
        if (!store.edit().putString(sessionKey,org.json.JSONArray(next).toString()).commit()) { status = "Unable to save review position."; return false }
        queue = ArrayList(next); return true
    }
    Column(Modifier.padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE QUIET REVIEW DESK",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        if (state.catalogLoading && queue.isEmpty()) ChildParagraph("Checking dictionary resources…",ink)
        if (!started) {
            ChildParagraph("Return to words whose meanings you wish to keep. The review uses your own confidence ratings, not a timed examination.",ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Checkbox(checked = filterDue,onCheckedChange = { filterDue = it })
                Text("Only words due for review",color = ink)
            }
            ChildParagraph(eligible.size.toString() + " available · " + (ids.distinct().size-available.size) + " outside scope, unavailable or without definitions",ink)
            val goal = state.todayGoalWords.coerceIn(1,50)
            val limit = if(acrossVolumes && !beyondGoal) remaining else goal
            if(acrossVolumes) {
                ChildParagraph("Across all study volumes · each word appears once. " + reviewedToday + " distinct words reviewed today of " + goal + ".",ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = beyondGoal,onCheckedChange = { beyondGoal = it })
                    Text("Continue beyond today’s target",color = ink)
                }
            }
            Button(enabled = eligible.isNotEmpty() && limit > 0 && !state.catalogLoading,onClick = {
                if (save(eligible.take(limit))) { started = true; completed = 0; remembered = 0; status = "" }
            },modifier = Modifier.fillMaxWidth()) { Text("Begin up to " + minOf(limit,eligible.size) + " leaves") }
            TextButton(onClick = { refresh++ }) { Text("Refresh due words") }
        } else if (queue.isEmpty()) {
            Text("The desk is quiet again",color = ink,fontFamily = DisplayFontFamily,fontSize = 25.sp)
            ChildParagraph(if (completed > 0) "$completed reviewed in this visit · $remembered remembered" else "No remaining leaves in this session.",ink)
            ChildParagraph("Your recorded ratings are kept for future review. A remembered rating is not a mastery certificate.",ink)
            Button(onClick = { started = false; refresh++ }) { Text("Choose another review") }
        } else {
            val id = queue.first()
            val entry = vm.resolveWord(id)
            ChildParagraph(queue.size.toString() + " leaves remaining in this visit",accent)
            if(acrossVolumes) {
                val volumes = state.studyLists.filter { id in it.wordIds }.map { it.title }
                if(volumes.isNotEmpty()) ChildParagraph("From: " + volumes.take(3).joinToString(" · ") + if(volumes.size > 3) " · and " + (volumes.size-3) + " more" else "",ink)
            }
            if (entry == null || entry.definitions.isEmpty()) {
                ChildParagraph("This entry is not currently available for recall.",ink)
                OutlinedButton(onClick = { save(queue.drop(1)) }) { Text("Leave this word for another visit") }
            } else androidx.compose.runtime.key(id) {
                RecallLeaf(vm,entry,ink,accent,card,rule,practiceWords = remember(id,available,state.catalogInfo) { available.asSequence().take(100).mapNotNull { vm.resolveWord(it) }.toList() }) { rating ->
                    val next = queue.drop(1)
                    if (queue.firstOrNull() != id || !journal.rate(id,rating,sessionKey,next)) false
                    else {
                        queue = ArrayList(next)
                        completed++; if (rating == 2) remembered++; status = ""; true
                    }
                }
                TextButton(onClick = { save(queue.drop(1)) }) { Text("Leave this word for another visit") }
            }
            var discard by rememberSaveable(sessionKey) { mutableStateOf(false) }
            if(discard) {
                ChildParagraph("Discard only the remaining queue? Previously recorded ratings are retained.",ink)
                TextButton(onClick = { if(save(emptyList())) { started = false;discard = false;refresh++ } }) { Text("Discard remaining queue") }
                TextButton(onClick = { discard = false }) { Text("Keep reviewing") }
            } else TextButton(onClick = { discard = true }) { Text("Start a different review") }
            TextButton(onClick = { vm.navigateBack() }) { Text("Close the desk and resume later") }
            ChildParagraph("The remaining queue is saved on this device. Review does not change the older ordered-list completion counter.",ink)
        }
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
}

internal fun learningLanguageCode(name:String,installed:List<Pair<String,String>>):String? =
    (installed + listOf("en" to "English") + LexiconData.thirtySixLanguages.map { it.second to it.first }).firstOrNull { it.second.equals(name,true) }?.first

@Composable
internal fun LearningTools(vm: LexiconViewModel, mode: Int, ink: Color,accent:Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val preferences = remember(context) { context.getSharedPreferences("learning", android.content.Context.MODE_PRIVATE) }
    val goal = state.todayGoalWords
    var scheduleStatus by rememberSaveable { mutableStateOf("") }
    var preferred by rememberSaveable { mutableStateOf(preferences.getString("preferredLanguage","").orEmpty()) }
    var days by rememberSaveable { mutableStateOf(ArrayList(preferences.getStringSet("practiceDays",setOf("Mon","Tue","Wed","Thu","Fri","Sat","Sun")).orEmpty())) }
    val languages = remember(state.catalogInfo) {
        (listOf(com.lexicon.data.StudioLanguage("en","English")) + state.catalogInfo?.languages.orEmpty().map { com.lexicon.data.StudioLanguage(it.code,it.name) } +
            LexiconData.thirtySixLanguages.map { com.lexicon.data.StudioLanguage(it.second,it.first) }).distinctBy { it.code }.sortedBy { it.name }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (mode) {
            1 -> {
                Text("A PACE OF YOUR OWN",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                Text("A little learning, often",color = ink,fontFamily = DisplayFontFamily,fontSize = 26.sp)
                ChildParagraph("Choose a gentle daily target. This also sets the maximum number of leaves offered in a new review session.",ink)
                ChildParagraph(goal.toString() + " words per day",ink)
                Row {
                    TextButton(enabled = goal > 1,onClick = { vm.setDailyStudyGoal(goal-1) }) { Text("Fewer") }
                    TextButton(enabled = goal < 50,onClick = { vm.setDailyStudyGoal(goal+1) }) { Text("More") }
                }
                StudioLanguagePicker("Preferred study language",languages.firstOrNull { it.code == preferred }?.name ?: "All languages",languages,"All languages",ink,accent) {
                    preferred = it; preferences.edit().putString("preferredLanguage",it).apply()
                }
                Text("Days at the desk",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                listOf("Mon","Tue","Wed","Thu","Fri","Sat","Sun").forEach { day ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = day in days,onCheckedChange = { selected ->
                            days = ArrayList(if (selected) days + day else days.filterNot { it == day })
                            preferences.edit().putStringSet("practiceDays",days.toSet()).apply()
                            scheduleStatus = if (StudyReminder.reschedule(context)) "" else "Study reminders could not be rescheduled. Open Notifications & Reminders to retry."
                        })
                        Text(day,color = ink)
                    }
                }
                ChildParagraph("Chosen days guide your personal study plan; they do not prevent study on other days.",ink)
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.SETTINGS,index = 6)) }) { Text("Notifications & Reminders") }
                ChildParagraph("Optional study reminders follow these selected days. Selecting no days pauses them.",ink)
                if (scheduleStatus.isNotBlank()) ChildParagraph(scheduleStatus,ink)
                OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.STUDY_LIST,index = 3)) }) { Text("Personal Study Plan") }
            }
            2 -> {
                val journal = remember(context) { RecallJournal(context) }
                val allIds = state.studyLists.flatMap { it.wordIds }.distinct()
                val words = allIds.mapNotNull { vm.resolveWord(it) }
                val records = words.mapNotNull { journal.record(it.id) }
                val attempts = records.sumOf { it.attempts.toLong() }
                val recalled = records.sumOf { it.recalled.toLong() }
                val due = words.count { journal.due(it.id) && it.definitions.isNotEmpty() }
                Text("THE GARDEN OF REMEMBRANCE",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                Text("What has taken root",color = ink,fontFamily = DisplayFontFamily,fontSize = 26.sp)
                ChildParagraph(records.size.toString() + " distinct words reviewed · " + due + " due or not yet reviewed",ink)
                ChildParagraph(words.size.toString() + " available dictionary entries · " + (allIds.size-words.size) + " unavailable",ink)
                ChildParagraph(records.count { it.interval >= 7 }.toString() + " words on intervals of a week or longer",ink)
                if (attempts > 0) {
                    Text("Remembered ratings",color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
                    androidx.compose.material3.LinearProgressIndicator(progress = (recalled.toDouble()/attempts).toFloat(),modifier = Modifier.fillMaxWidth(),color = accent)
                    ChildParagraph(recalled.toString() + " of " + attempts + " self-assessed attempts",ink)
                } else ChildParagraph("No recall ratings recorded for current lists yet.",ink)
                Text("The last seven days",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                val history = (-6..0).map { journal.activity(it) }
                val maximum = maxOf(1,history.maxOf { it.second })
                history.forEach { (day,count,known) ->
                    ChildParagraph(day + " · " + count + " reviews · " + known + " remembered",ink)
                    androidx.compose.material3.LinearProgressIndicator(progress = count.toFloat()/maximum,modifier = Modifier.fillMaxWidth(),color = accent)
                }
                ChildParagraph("History counts actual recorded review attempts across all lists, including repeats. Retains 30 days; earlier history is not reconstructed.",ink)
                Text("By language",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                words.groupBy { it.language }.toSortedMap().forEach { (language,entries) ->
                    val rated = entries.count { journal.record(it.id) != null }
                    ChildParagraph(language + " · " + rated + " of " + entries.size + " reviewed",ink)
                    androidx.compose.material3.LinearProgressIndicator(progress = rated.toFloat()/entries.size,modifier = Modifier.fillMaxWidth(),color = accent)
                }
                Text("Your study volumes",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                state.studyLists.forEach { list ->
                    ChildParagraph(list.title + " · " + list.completedWords.coerceIn(0,list.wordIds.size) + " of " + list.wordIds.size + " marked learned",ink)
                    TextButton(onClick = { vm.openChild(ChildPage(ChildKind.STUDY_LIST,list.id)) }) { Text("Open volume") }
                }
                ChildParagraph("Recall ratings and the older ordered list counter describe different things. Neither measures permanent mastery.",ink)
                OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.STUDY_LIST,index = 3)) }) { Text("Personal Study Plan") }
            }
            else -> {
                val journal = remember(context) { RecallJournal(context) }
                var refreshed by remember { mutableStateOf(0) }
                val now = remember(refreshed) { System.currentTimeMillis() }
                val installed = state.catalogInfo?.languages.orEmpty().map { it.code to it.name }
                val all = state.studyLists.flatMap { it.wordIds }.distinct().mapNotNull { vm.resolveWord(it) }
                val eligible = all.filter { it.definitions.isNotEmpty() && (preferred.isBlank() || learningLanguageCode(it.language,installed) == preferred) }
                val dueIds = eligible.filter { journal.due(it.id,now) }.map { it.id }.toSet()
                val todayStart = java.util.Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY,0); set(Calendar.MINUTE,0); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0) }.timeInMillis
                val reviewedToday = eligible.count { journal.record(it.id)?.last?.let { time -> time >= todayStart && time <= now } == true }
                val weekdays = listOf("Sun","Mon","Tue","Wed","Thu","Fri","Sat")
                val nextDay = (0..6).firstOrNull { offset ->
                    val date = java.util.Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR,offset) }
                    weekdays[date.get(Calendar.DAY_OF_WEEK)-1] in days
                }
                Text("A PAGE FOR EVERY SEASON",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                Text("Your next quiet hour",color = ink,fontFamily = DisplayFontFamily,fontSize = 26.sp)
                ChildParagraph("Study language: " + (languages.firstOrNull { it.code == preferred }?.name ?: "All languages"),ink)
                ChildParagraph(when(nextDay) { null -> "No regular study days chosen."; 0 -> "Today is one of your chosen study days."; else -> "Next planned study day is in " + nextDay + if (nextDay == 1) " day." else " days." },ink)
                ChildParagraph(reviewedToday.toString() + " distinct words reviewed today · target " + goal,ink)
                androidx.compose.material3.LinearProgressIndicator(progress = (reviewedToday.toFloat()/goal).coerceIn(0f,1f),modifier = Modifier.fillMaxWidth(),color = accent)
                val remainingGoal = (goal-reviewedToday).coerceAtLeast(0)
                ChildParagraph(dueIds.size.toString() + " words due or awaiting first review. Suggested next visit: " + minOf(remainingGoal,dueIds.size) + " words.",ink)
                if (remainingGoal == 0) ChildParagraph("Your chosen target has been met. You may stop or continue without pressure.",ink)
                Button(enabled = eligible.isNotEmpty(),onClick = { vm.openChild(ChildPage(ChildKind.PRACTICE,index = 3,sourceCode = preferred.takeIf { it.isNotBlank() })) },modifier = Modifier.fillMaxWidth()) { Text("Daily Review Desk") }
                Text("Return to a study volume",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                val ranked = state.studyLists.map { list -> list to list.wordIds.distinct().count { it in dueIds } }.sortedByDescending { it.second }
                ranked.filter { it.second > 0 }.forEach { (list,count) ->
                    ChildParagraph(list.title + " · " + count + " due",ink)
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.PRACTICE,list.id,2,sourceCode = preferred.takeIf { it.isNotBlank() })) },modifier = Modifier.fillMaxWidth()) { Text("Review Session") }
                }
                if (ranked.none { it.second > 0 }) ChildParagraph("No matching words are due. Return later or explore your study lists.",ink)
                val upcoming = eligible.mapNotNull { journal.record(it.id)?.due }.filter { it > now }.sorted()
                if (upcoming.isNotEmpty()) ChildParagraph("Next scheduled review: " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT).format(java.util.Date(upcoming.first())),ink)
                ChildParagraph("A word shared by multiple volumes is counted once in your daily target. Volume counts may overlap. Review intervals are suggestions, not deadlines.",ink)
                TextButton(onClick = { refreshed++ }) { Text("Refresh today's plan") }
                OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.STUDY_LIST,index = 1)) }) { Text("Learning Goals") }
                OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.STUDY_LIST,index = 2)) }) { Text("Learning Progress") }
            }
        }
    }
}

internal data class PersonalShelf(val id:String,val title:String,val description:String,val words:List<String>,
    val phrases:List<String> = emptyList(),val notes:List<String> = emptyList(),val category:String = "Personal",
    val language:String = "",val cover:String = "Sage")
private const val SHELF_BACKUP_BYTES = 4*1024*1024
private const val NOTE_REFERENCE_PREFIX = "unresolved-note:"
private fun PersonalShelf.validForBackup():Boolean {
    fun validIds(values:List<String>,limit:Int)=values.size<=5000 && values.distinct().size==values.size &&
        values.all { it.isNotBlank() && it.length<=limit && '\u0000' !in it }
    return runCatching { java.util.UUID.fromString(id).toString().equals(id,true) }.getOrDefault(false) &&
        title.isNotBlank() && title.length<=400 && description.length<=2000 &&
        category in listOf("Personal","Literature","Study","Travel","Writing") && language.length<=40 &&
        cover in listOf("Sage","Leather","Midnight") && validIds(words,512) && validIds(phrases,512) && validIds(notes,1024)
}
private fun shelfJson(item:PersonalShelf)=org.json.JSONObject().put("id",item.id).put("title",item.title)
    .put("description",item.description).put("words",org.json.JSONArray(item.words))
    .put("phrases",org.json.JSONArray(item.phrases)).put("notes",org.json.JSONArray(item.notes))
    .put("category",item.category).put("language",item.language).put("cover",item.cover)
private fun decodeShelves(array:org.json.JSONArray):List<PersonalShelf> {
    require(array.length()<=100)
    return (0 until array.length()).map { index ->
        val item=array.getJSONObject(index)
        fun text(key:String,fallback:String)=if(item.isNull(key))fallback else item.get(key) as String
        fun refs(key:String):List<String> {
            if(item.isNull(key))return emptyList()
            val list=item.getJSONArray(key)
            require(list.length()<=5000)
            return (0 until list.length()).map{list.get(it) as String}
        }
        PersonalShelf(item.get("id") as String,item.get("title") as String,item.get("description") as String,
            refs("words"),refs("phrases"),refs("notes"),text("category","Personal"),text("language",""),text("cover","Sage"))
            .also{require(it.validForBackup())}
    }.also{require(it.distinctBy{row->row.id}.size==it.size)}
}
private fun checkedShelves(store:android.content.SharedPreferences):List<PersonalShelf> {
    val raw=store.getString("shelves","[]") ?: "[]"
    require(raw.toByteArray(Charsets.UTF_8).size<=SHELF_BACKUP_BYTES)
    return decodeShelves(org.json.JSONArray(raw))
}
internal fun writeShelves(store:android.content.SharedPreferences,rows:List<PersonalShelf>):Boolean=runCatching {
    checkedShelves(store)
    require(rows.size<=100 && rows.distinctBy{it.id}.size==rows.size && rows.all{it.validForBackup()})
    val json=org.json.JSONArray()
    rows.forEach{json.put(shelfJson(it))}
    val raw=json.toString()
    require(raw.toByteArray(Charsets.UTF_8).size<=SHELF_BACKUP_BYTES)
    store.edit().putString("shelves",raw).commit()
}.getOrDefault(false)

private fun notebookFingerprint(note:com.lexicon.data.NoteItem):String {
    val row=PortableNoteRecord.from(note)
    val digest=java.security.MessageDigest.getInstance("SHA-256")
    fun field(value:String) {
        val bytes=value.toByteArray(Charsets.UTF_8)
        digest.update((bytes.size.toString()+":").toByteArray(Charsets.US_ASCII));digest.update(bytes)
    }
    field("lexora-note-link-v1");field(row.category.label);field(row.title);field(row.body);field(if(row.bookmarked)"1" else "0")
    val ids=row.linkedWordIds.distinct().sortedWith { first,second ->
        val a=first.toByteArray(Charsets.UTF_8);val b=second.toByteArray(Charsets.UTF_8)
        var result=0
        for(j in 0 until minOf(a.size,b.size)){result=(a[j].toInt() and 255)-(b[j].toInt() and 255);if(result!=0)break}
        if(result==0)a.size-b.size else result
    }
    field(ids.size.toString());ids.forEach(::field)
    field(row.attachments.size.toString())
    row.attachments.forEach { field(it.id);field(it.name);field(it.text);field(it.sourceDescription) }
    return digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
}
private class CollectionNoteLinks(notes:List<com.lexicon.data.NoteItem>) {
    private val signatures=notes.associate { it.id to notebookFingerprint(it) }
    private val bySignature=signatures.entries.groupBy({it.value},{it.key})
    fun portable(id:String)=if(id.startsWith(NOTE_REFERENCE_PREFIX))id else NOTE_REFERENCE_PREFIX+(signatures[id]?:"-")+":"+id
    fun resolve(ref:String):String {
        if(!ref.startsWith(NOTE_REFERENCE_PREFIX))return ref
        val value=ref.removePrefix(NOTE_REFERENCE_PREFIX)
        val hash=value.substringBefore(':');val id=value.substringAfter(':',"")
        if(hash.length!=64 || id.isBlank())return ref
        if(signatures[id]==hash)return id
        return bySignature[hash]?.singleOrNull() ?: ref
    }
}
private fun collectionBackup(rows:List<PersonalShelf>,links:CollectionNoteLinks):ByteArray {
    require(rows.isNotEmpty() && rows.size<=100)
    val array=org.json.JSONArray()
    rows.forEach { row ->
        val exported=row.copy(notes=row.notes.map(links::portable).distinct())
        require(exported.validForBackup());array.put(shelfJson(exported))
    }
    return org.json.JSONObject().put("format","lexora-collections").put("version",1).put("collections",array)
        .toString().toByteArray(Charsets.UTF_8).also{require(it.size<=SHELF_BACKUP_BYTES)}
}
private fun readCollectionBackup(data:ByteArray):List<PersonalShelf> {
    require(data.size in 1..SHELF_BACKUP_BYTES)
    val json=org.json.JSONObject(Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(data)).toString())
    require(json.getString("format")=="lexora-collections" && json.getInt("version")==1)
    return decodeShelves(json.getJSONArray("collections")).also { rows ->
        require(rows.isNotEmpty() && rows.all { row -> row.notes.all { ref ->
            ref.startsWith(NOTE_REFERENCE_PREFIX) && ref.removePrefix(NOTE_REFERENCE_PREFIX).substringBefore(':')
                .let{it=="-" || it.matches(Regex("[0-9a-f]{64}"))} &&
                ref.removePrefix(NOTE_REFERENCE_PREFIX).substringAfter(':',"").isNotBlank()
        } })
    }
}

internal fun readShelves(store:android.content.SharedPreferences):List<PersonalShelf> {
    val data = runCatching { org.json.JSONArray(store.getString("shelves","[]")) }.getOrElse { org.json.JSONArray() }
    return (0 until minOf(data.length(),100)).mapNotNull { index ->
        val item = data.optJSONObject(index) ?: return@mapNotNull null
        fun ids(key:String):List<String> {
            val arr = item.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.distinct()
        }
        PersonalShelf(item.optString("id"),item.optString("title"),item.optString("description"),ids("words"),ids("phrases"),ids("notes"),
            item.optString("category","Personal"),item.optString("language"),item.optString("cover","Sage"))
    }
}
@Composable
internal fun PersonalCollections(vm:LexiconViewModel,page:ChildPage,ink:Color,accent:Color,card:Color,rule:Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val store = remember(context) { context.getSharedPreferences("personal_shelves",android.content.Context.MODE_PRIVATE) }
    var shelves by remember { mutableStateOf(readShelves(store)) }
    val shelf = shelves.firstOrNull { it.id == page.key }
    var title by rememberSaveable(page.key) { mutableStateOf(shelf?.title.orEmpty()) }
    var description by rememberSaveable(page.key) { mutableStateOf(shelf?.description.orEmpty()) }
    var category by rememberSaveable(page.key) { mutableStateOf(shelf?.category ?: "Personal") }
    var language by rememberSaveable(page.key) { mutableStateOf(shelf?.language.orEmpty()) }
    var cover by rememberSaveable(page.key) { mutableStateOf(shelf?.cover ?: "Sage") }
    var chosen by rememberSaveable(page.key) { mutableStateOf(ArrayList(shelf?.words.orEmpty())) }
    var phrases by rememberSaveable(page.key) { mutableStateOf(ArrayList(shelf?.phrases.orEmpty())) }
    var notes by rememberSaveable(page.key) { mutableStateOf(ArrayList(shelf?.notes.orEmpty())) }
    var query by rememberSaveable(page.key) { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("Alphabetical") }
    var section by rememberSaveable { mutableStateOf("Words") }
    var showContents by rememberSaveable(page.key) { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    val languages = remember(state.catalogInfo) {
        (listOf(StudioLanguage("en","English"))+state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) }+
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) }).distinctBy { it.code }.sortedBy { it.name }
    }
    fun matches(vararg values:String) = values.any { it.contains(query.trim(),true) }
    fun persist(next:List<PersonalShelf>):Boolean {
        if (!writeShelves(store,next)) { status = "Unable to save the shelf. Check collection size or storage integrity."; return false }
        shelves = next; return true
    }
    fun selected(ids:ArrayList<String>,id:String) = ArrayList(if (id in ids) ids-id else ids+id)
    fun label(code:String) = languages.firstOrNull { it.code == code }?.name ?: code.ifBlank { "Any language" }
    @Composable fun picker(label:String,value:String,values:List<String>,change:(String)->Unit) {
        StudioLanguagePicker(label,value,values.map { StudioLanguage(it,it) },"",ink,accent,change)
    }
    @Composable fun volume(item:PersonalShelf) {
        val spine = if (state.isDark) when (item.cover) {
            "Leather" -> DarkRule
            "Midnight" -> DarkSelected
            else -> DarkAccent
        } else when(item.cover) { "Leather" -> Color(0xFF8C634C); "Midnight" -> Color(0xFF334A5E); else -> Color(0xFF657D5A) }
        Row(Modifier.fillMaxWidth().background(card,RoundedCornerShape(10.dp)).border(1.dp,rule,RoundedCornerShape(10.dp)).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp,72.dp).background(spine,RoundedCornerShape(3.dp)))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.title,color = ink,fontFamily = DisplayFontFamily,fontSize = 25.sp)
                Text(item.category+" · "+label(item.language),color = accent,fontSize = 12.sp)
                ChildParagraph(item.words.size.toString()+" words · "+item.phrases.size+" phrases · "+item.notes.size+" notes",ink)
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when(page.index) {
            4 -> {
                val kind = page.shareKind
                val label = when(kind) {
                    "word" -> vm.resolveWord(page.key)?.word
                    "phrase" -> LexiconData.idiomsAndPhrases.firstOrNull { it.id == page.key }?.phrase
                    "note" -> state.notes.firstOrNull { it.id == page.key }?.title
                    else -> null
                }
                if (label == null) ChildParagraph("This item is no longer available.",ink)
                else {
                    Text("A PLACE FOR YOUR DISCOVERY",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                    Text(label,color = ink,fontFamily = DisplayFontFamily,fontSize = 26.sp)
                    ChildParagraph("Keep a reference to this exact record. The original remains unchanged and may belong to more than one volume.",ink)
                    fun contains(item:PersonalShelf) = when(kind) {
                        "word" -> page.key in item.words
                        "phrase" -> page.key in item.phrases
                        else -> page.key in item.notes
                    }
                    fun adding(item:PersonalShelf):PersonalShelf = when(kind) {
                        "word" -> item.copy(words = (item.words+page.key).distinct())
                        "phrase" -> item.copy(phrases = (item.phrases+page.key).distinct())
                        else -> item.copy(notes = (item.notes+page.key).distinct())
                    }
                    OutlinedTextField(query,{query = it.take(160)},label = { Text("Find a volume") },modifier = Modifier.fillMaxWidth())
                    shelves.filter { matches(it.title,it.description) }.sortedBy { it.title.lowercase() }.forEach { item ->
                        volume(item)
                        OutlinedButton(onClick = {
                            if (contains(item) || persist(shelves.map { if (it.id == item.id) adding(it) else it }))
                                vm.openChild(ChildPage(ChildKind.COLLECTION,item.id,3))
                        },modifier = Modifier.fillMaxWidth()) { Text(if (contains(item)) "Already kept · Open volume" else "Keep in this volume") }
                    }
                    Text("Bind a new volume",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                    OutlinedTextField(title,{title = it.take(100)},label = { Text("New collection name") },modifier = Modifier.fillMaxWidth())
                    Button(enabled = title.isNotBlank() && shelves.size < 100,onClick = {
                        val created = adding(PersonalShelf(java.util.UUID.randomUUID().toString(),title.trim(),"",emptyList()))
                        if (persist(shelves+created)) vm.openChild(ChildPage(ChildKind.COLLECTION,created.id,3))
                    },modifier = Modifier.fillMaxWidth()) { Text("Create volume and keep item") }
                }
            }
            1 -> {
                Text("THE PERSONAL BOOKCASE",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
                ChildParagraph("Keep the words, expressions and thoughts that you wish to return to.",ink)
                Button(enabled = shelves.size < 100,onClick = { vm.openChild(ChildPage(ChildKind.COLLECTION,index = 2)) },modifier = Modifier.fillMaxWidth()) { Text("Create & Edit Collection") }
                OutlinedButton(onClick={vm.openChild(ChildPage(ChildKind.SETTINGS,index=13))},modifier=Modifier.fillMaxWidth()){Text("Collection Backup")}
                OutlinedTextField(query,{ query = it.take(160) },label = { Text("Find a collection") },modifier = Modifier.fillMaxWidth())
                val visible = shelves.filter { matches(it.title,it.description,it.category) }.sortedBy { it.title.lowercase() }
                if (visible.isEmpty()) ChildParagraph("No matching volumes. Your discoveries can begin with an empty shelf.",ink)
                visible.forEach { item ->
                    volume(item)
                    OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.COLLECTION,item.id,3)) },modifier = Modifier.fillMaxWidth()) { Text("Collection Detail") }
                }
            }
            2 -> if (page.key.isNotBlank() && shelf == null) ChildParagraph("This volume no longer exists.",ink) else {
                OutlinedTextField(title,{ title = it.take(100) },label = { Text("Name") },modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description,{ description = it.take(500) },label = { Text("Description") },modifier = Modifier.fillMaxWidth(),maxLines = 5)
                picker("Category",category,listOf("Personal","Literature","Study","Travel","Writing")) { category = it }
                StudioLanguagePicker("Language",label(language),languages,"Any language",ink,accent) { language = it }
                picker("Binding colour",cover,listOf("Sage","Leather","Midnight")) { cover = it }
                Button(enabled = title.isNotBlank() && (shelf != null || shelves.size < 100),onClick = {
                    val updated = PersonalShelf(shelf?.id ?: java.util.UUID.randomUUID().toString(),title.trim(),description.trim(),chosen,phrases,notes,category,language,cover)
                    val next = if (shelf == null) shelves+updated else shelves.map { if (it.id == updated.id) updated else it }
                    if (persist(next)) {
                        vm.navigateBack()
                        if (shelf == null) vm.openChild(ChildPage(ChildKind.COLLECTION, updated.id, 3))
                    }
                },modifier = Modifier.fillMaxWidth()) { Text("Save collection") }
                PreferenceRow(state, Icons.Outlined.FolderOpen,
                    if (showContents) "Hide contents" else "Choose collection contents",
                    settingsCount(com.lexicon.R.plurals.library_words, chosen.size) + " · " +
                        settingsCount(com.lexicon.R.plurals.library_notes, notes.size) +
                        if (phrases.isEmpty()) "" else " · ${phrases.size} expressions",
                ) { showContents = !showContents }
                if (showContents) {
                    picker("Contents",section,listOf("Words","Phrases","Notes")) { section = it; query = "" }
                    OutlinedTextField(query,{ query = it.take(160) },label = { Text("Find an item") },modifier = Modifier.fillMaxWidth())
                    when(section) {
                        "Words" -> (state.savedWordIds+state.favoriteWordIds+chosen).distinct().forEach { id ->
                            val word = vm.resolveWord(id)
                            if (matches(word?.word ?: id,word?.language.orEmpty())) TextButton(onClick = { chosen = selected(chosen,id) }) {
                                Text((if (id in chosen) "✓ " else "+ ")+(word?.word ?: "Unavailable entry: "+id)+(word?.let { " · "+it.language } ?: ""))
                            }
                        }
                        "Phrases" -> {
                            LexiconData.idiomsAndPhrases.filter { matches(it.phrase,it.meaning) }.forEach { item ->
                                TextButton(onClick = { phrases = selected(phrases,item.id) }) { Text((if (item.id in phrases) "✓ " else "+ ")+item.phrase) }
                            }
                            phrases.filter { id -> LexiconData.idiomsAndPhrases.none { it.id == id } }.forEach { id ->
                                if (matches(id,"Unavailable phrase")) TextButton(onClick = { phrases = selected(phrases,id) }) {
                                    Text("Remove unavailable phrase · " + id.takeLast(12))
                                }
                            }
                        }
                        else -> {
                            state.notes.filter { matches(it.title,it.body) }.forEach { item ->
                                TextButton(onClick = { notes = selected(notes,item.id) }) { Text((if (item.id in notes) "✓ " else "+ ")+item.title) }
                            }
                            notes.filter { id -> state.notes.none { it.id == id } }.forEach { id ->
                                if (matches(id,"Unavailable note")) TextButton(onClick = { notes = selected(notes,id) }) {
                                    Text("Remove unavailable note · " + id.takeLast(12))
                                }
                            }
                        }
                    }
                }
            }
            3,5 -> if (shelf == null) ChildParagraph("This collection is unavailable.",ink) else {
                volume(shelf)
                if (shelf.description.isNotBlank()) ChildParagraph(shelf.description,ink)
                picker("Contents",section,listOf("Words","Phrases","Notes")) { section = it; query = "" }
                picker("Order",sort,listOf("Alphabetical","Reverse alphabetical","Saved order")) { sort = it }
                OutlinedTextField(query,{ query = it.take(160) },label = { Text("Search this volume") },modifier = Modifier.fillMaxWidth())
                val entries = shelf.words.mapNotNull { vm.resolveWord(it) }
                val expressions = shelf.phrases.mapNotNull { id -> LexiconData.idiomsAndPhrases.firstOrNull { it.id == id } }
                val annotations = shelf.notes.mapNotNull { id -> state.notes.firstOrNull { it.id == id } }
                fun <T> ordered(items:List<T>,name:(T)->String):List<T> = when(sort) {
                    "Alphabetical" -> items.sortedBy { name(it).lowercase() }
                    "Reverse alphabetical" -> items.sortedByDescending { name(it).lowercase() }
                    else -> items
                }
                val missing = shelf.words.size-entries.size+shelf.phrases.size-expressions.size+shelf.notes.size-annotations.size
                if (missing > 0) ChildParagraph(missing.toString()+" linked records are currently unavailable. Saved identifiers are retained.",ink)
                when(section) {
                    "Words" -> ordered(entries.filter { matches(it.word,it.language,it.definitions.joinToString(" ")) },{ it.word }).forEach {
                        TextButton(onClick = { vm.openWord(it) }) { Text(it.word+" · "+it.language) }
                    }
                    "Phrases" -> ordered(expressions.filter { matches(it.phrase,it.meaning) },{ it.phrase }).forEach {
                        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.IDIOM,it.id)) }) { Text(it.phrase) }
                    }
                    else -> ordered(annotations.filter { matches(it.title,it.body) },{ it.title }).forEach {
                        TextButton(onClick = { vm.openChild(ChildPage(ChildKind.NOTE,it.id)) }) { Text(it.title) }
                    }
                }
                val studyEntries = ordered(entries.filter { matches(it.word,it.language,it.definitions.joinToString(" ")) },{ it.word })
                if (section == "Words") {
                    OutlinedButton(enabled = studyEntries.isNotEmpty(),onClick = {
                        val created = vm.createStudyListFromIds(shelf.title.take(160),studyEntries.map { it.id })
                        if (created != null) vm.openChild(ChildPage(ChildKind.STUDY_LIST,created.id))
                        else status = "Unable to create a study list. Check the list capacity and dictionary availability."
                    },modifier = Modifier.fillMaxWidth()) { Text("Create study list from matching words") }
                    ChildParagraph("The new study list contains only the " + studyEntries.size + " readable matching words, in the selected order. This collection is unchanged.",ink)
                }
                val export = listOf(shelf.title,shelf.description,"WORDS\n"+entries.joinToString("\n") { it.word+" · "+it.language },
                    "PHRASES\n"+expressions.joinToString("\n") { it.phrase+" — "+it.meaning },
                    "NOTES\n"+annotations.joinToString("\n\n") { it.title+"\n"+it.body }).joinToString("\n\n")
                OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.COLLECTION,shelf.id,2)) },modifier = Modifier.fillMaxWidth()) { Text("Create & Edit Collection") }
                val exportFits = export.length <= 262144
                if (!exportFits) ChildParagraph("This volume exceeds the text-sharing limit. Copy individual records instead.",ink)
                TextButton(enabled = exportFits,onClick = { clipboard.setText(AnnotatedString(export)); status = "Volume copied." }) { Text("Copy entire volume") }
                TextButton(enabled = exportFits,onClick = {
                    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT,export) },"Share collection")) }
                        .onFailure { status = "No sharing destination is available." }
                }) { Text("Share a text copy") }
                TextButton(onClick = { deleting = true }) { Text("Remove collection") }
            }
        }
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
    if (deleting && shelf != null) InlineConfirmation(onDismissRequest = { deleting = false },title = { Text("Remove this volume?") },
        text = { Text("Only the collection and its links are removed. Your original words, phrases and notes remain.") },
        confirmButton = { TextButton(onClick = { if (persist(shelves.filterNot { it.id == shelf.id })) vm.navigateBack(); deleting = false }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } })
}

@Composable
internal fun ActivityHistoryForm(vm:LexiconViewModel,ink:Color,accent:Color,card:Color,rule:Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val translations = remember(context) { context.getSharedPreferences("translation_history",android.content.Context.MODE_PRIVATE) }
    val reading = remember(context) { context.getSharedPreferences("reader_library",android.content.Context.MODE_PRIVATE) }
    var revision by remember { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var section by rememberSaveable { mutableStateOf("Searches") }
    var period by rememberSaveable { mutableStateOf("Any date") }
    var pair by rememberSaveable { mutableStateOf("All pairs") }
    var pending by remember { mutableStateOf<Pair<String,String>?>(null) }
    val page = Folio(vm, state, 0.5.dp, PageArt.History)
    val privacy = remember(context, state.activityEnabled, state.privateFocus, revision) {
        com.lexicon.data.ActivityPrivacy(context)
    }
    val history = remember(privacy) {
        readTranslationHistory(translations).filter { privacy.visible(it.date) }.sortedByDescending { it.date }
    }
    val drafts = remember(privacy) { WritingDeskStore(context).load().filter { privacy.visible(it.updated) } }
    val books = remember(privacy) {
        (reading.getStringSet("books", emptySet()).orEmpty() + classics.map { it.id })
            .filter { id -> reading.getLong("$id:opened", 0).let { it > 0 && privacy.visible(it) } }
            .sortedByDescending { reading.getLong("$it:opened", 0) }
    }
    fun bookTitle(id: String) = classics.find { it.id == id }?.title
        ?: reading.getString("$id:title", "Untitled volume").orEmpty()
    val format = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT)
    fun matches(vararg values:String) = values.any { it.contains(query.trim(),true) }
    fun within(date:Long):Boolean {
        if (period == "Any date") return true
        val start = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY,0); set(java.util.Calendar.MINUTE,0); set(java.util.Calendar.SECOND,0); set(java.util.Calendar.MILLISECOND,0)
            if (period == "Last 7 days") add(java.util.Calendar.DAY_OF_YEAR,-6)
        }.timeInMillis
        return date >= start && date <= System.currentTimeMillis()
    }
    @Composable fun leaf(title:String,detail:String,open:(()->Unit)?,forget:(()->Unit)? = null) {
        page.Rule()
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp, lineHeight = 29.sp)
            SettingsBody(detail, ink)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val actions: @Composable () -> Unit = {
                    if (open != null) TextButton(onClick = open) { Text("Open record") }
                    if (forget != null) TextButton(onClick = forget) { Text("Forget activity") }
                }
                if (maxWidth.value < 270 * androidx.compose.ui.platform.LocalDensity.current.fontScale)
                    Column { actions() }
                else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { actions() }
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!state.activityEnabled || state.privateFocus) {
            SettingsBody("Recording is paused. You can still manage earlier activity.", ink)
        }
        WorkTabs(listOf("Searches", "Viewed words", "Translations", "Reading", "Writing", "Notes"),
            section, ink, accent, "More activity types") {
            section = it
            query = ""
            period = "Any date"
            pair = "All pairs"
        }
        page.PreferenceSearch("Find in history", query) { query = it.take(160) }
        WorkTabs(listOf("Any date", "Today", "Last 7 days"), period, ink, accent, "More date ranges") { period = it }
        when(section) {
            "Searches" -> {
                ChildParagraph("The last eight distinct searches. Older records without dates appear only under Any date.",ink)
                val rows = state.recentSearches.filter { matches(it) && within(state.recentSearchDates[it] ?: 0L) }
                if (rows.isEmpty()) ChildParagraph("No matching searches.",ink)
                rows.forEach { term ->
                    val date = state.recentSearchDates[term]?.let { format.format(java.util.Date(it)) } ?: "Date not recorded"
                    leaf(term,"Search again · " + date,{ vm.lookupCategoryTerm(term) },{ pending = "Searches" to term })
                }
            }
            "Viewed words" -> {
                ChildParagraph("The last eight distinct viewed entries. Older records without dates appear only under Any date.",ink)
                val rows = state.recentlyViewedIds.filter { id -> val entry = vm.resolveWord(id); within(state.recentlyViewedDates[id] ?: 0L) && matches(entry?.word ?: id,entry?.language.orEmpty()) }
                if (rows.isEmpty()) ChildParagraph("No matching viewed words.",ink)
                rows.forEach { id ->
                    val word = vm.resolveWord(id)
                    leaf(word?.word ?: "Unavailable entry",(word?.language ?: id) + " · " + (state.recentlyViewedDates[id]?.let { format.format(java.util.Date(it)) } ?: "Date not recorded"),word?.let { { vm.openWord(it) } },{ pending = "Viewed words" to id })
                }
            }
            "Translations" -> {
                StudioLanguagePicker("Language pair",pair,(listOf("All pairs")+history.map { it.pair }.distinct().sorted()).map { StudioLanguage(it,it) },"",ink,accent) { pair = it }
                val rows = history.filter { within(it.date) && (pair == "All pairs" || pair == it.pair) && matches(it.original,it.translated,it.pair) }
                if (rows.isEmpty()) ChildParagraph("No matching translation records.",ink)
                var count by rememberSaveable(query, pair, period) { mutableStateOf(12) }
                rows.take(count).forEach { row ->
                    val word = if (row.kind == "Word") vm.resolveWord(row.wordId) else null
                    val open: (() -> Unit)? = when {
                        word != null -> ({ vm.openChild(ChildPage(ChildKind.TRANSLATION, row.translationId), word) })
                        row.kind != "Word" && state.notes.any { it.id == row.wordId } ->
                            ({ vm.openChild(ChildPage(ChildKind.NOTE, row.wordId)) })
                        else -> null
                    }
                    leaf(row.original+" → "+row.translated,row.pair+" · "+row.kind+" · "+format.format(java.util.Date(row.date))+(if (row.saved) " · Saved" else ""),
                        open, { pending = "Translations" to row.identity })
                }
                if (rows.size > count) WorkLink("Show next ${minOf(12, rows.size - count)}", ink, accent) { count += 12 }
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 4)) }) { Text("Open Translation History") }
            }
            "Reading" -> {
                val rows = books.filter { id -> within(reading.getLong(id+":opened",0)) && matches(bookTitle(id),reading.getString(id+":language","").orEmpty()) }
                if (rows.isEmpty()) ChildParagraph("No matching recently opened books.",ink)
                rows.forEach { id ->
                    leaf(bookTitle(id),"Last opened "+format.format(java.util.Date(reading.getLong(id+":opened",0)))+" · Section "+(reading.getInt(id+":historyPage", reading.getInt(id+":page",0))+1),
                        { vm.openChild(ChildPage(ChildKind.READING_LIBRARY,id,3)) },{ pending = "Reading" to id })
                }
            }
            "Writing" -> {
                val rows = drafts.filter { within(it.updated) && matches(it.title,it.body,it.language) }
                if (rows.isEmpty()) ChildParagraph("No matching saved manuscripts.",ink)
                rows.forEach { row -> leaf(row.title,row.language+" · Last edited "+format.format(java.util.Date(row.updated)),{ vm.openChild(ChildPage(ChildKind.DRAFT_EDITOR,key = row.id,index = 1)) }) }
                ChildParagraph("These are saved manuscripts, not separate writing-assistance logs. Manage or remove the original in Writing Studio.",ink)
                TextButton(onClick = { vm.openChild(ChildPage(ChildKind.WRITING_STUDIO)) }) { Text("Writing Studio") }
            }
            else -> {
                val rows = state.notes.filter { note ->
                    note.updatedAt?.let { privacy.visible(it) && within(it) } == true && matches(note.title, note.body)
                }
                if (rows.isEmpty()) ChildParagraph("No matching notes.",ink)
                rows.forEach { note -> leaf(note.title,note.updatedAt?.let { "Last edited "+format.format(java.util.Date(it)) } ?: "First kept "+note.dateLabel,{ vm.openChild(ChildPage(ChildKind.NOTE,note.id)) }) }
                ChildParagraph("Notes are personal records, not disposable history. Remove them only from the note itself.",ink)
            }
        }
    }
    pending?.let { (kind,id) ->
        InlineConfirmation(onDismissRequest = { pending = null },title = { Text("Forget this activity?") },
            text = { Text(if (kind == "Translations") "This removes the translation history record, including its saved copy if present." else "This removes only the recent activity marker, not your saved vocabulary or reading position.") },
            confirmButton = { TextButton(onClick = {
                when(kind) {
                    "Searches" -> vm.forgetSearch(id)
                    "Viewed words" -> vm.forgetViewedWord(id)
                    "Translations" -> writeTranslationHistory(translations,readTranslationHistory(translations).filterNot { it.identity == id })
                    "Reading" -> reading.edit().remove(id+":opened").remove(id+":historyPage").apply()
                }
                revision++; pending = null
            }) { Text("Forget") } },dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } })
    }
}

@Composable
internal fun WelcomeForm(vm:LexiconViewModel,mode:Int,ink:Color,accent:Color,card:Color,rule:Color) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val profile = remember(context) { context.getSharedPreferences("personal_profile",android.content.Context.MODE_PRIVATE) }
    val pair = remember(context) { context.getSharedPreferences("language_pair",android.content.Context.MODE_PRIVATE) }
    val choices = remember(state.catalogInfo) {
        (listOf(StudioLanguage("en","English"))+state.catalogInfo?.languages.orEmpty().map { StudioLanguage(it.code,it.name) }+
            LexiconData.thirtySixLanguages.map { StudioLanguage(it.second,it.first) }).distinctBy { it.code }.sortedBy { it.name }
    }
    val starter = remember { LexiconData.dictionary.flatMap { LexiconData.translationsFor(it) }.map { it.code }.toSet()+"en" }
    var name by rememberSaveable { mutableStateOf(profile.getString("name","").orEmpty()) }
    var native by rememberSaveable { mutableStateOf(pair.getString("native",null) ?: profile.getString("language","en").orEmpty()) }
    var source by rememberSaveable { mutableStateOf(pair.getString("source","en").orEmpty()) }
    var target by rememberSaveable { mutableStateOf(pair.getString("target","").orEmpty()) }
    var interests by rememberSaveable { mutableStateOf(ArrayList(profile.getStringSet("interests",emptySet()).orEmpty().sorted())) }
    var query by rememberSaveable { mutableStateOf("") }
    var localOnly by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    fun open(index:Int) = vm.openChild(ChildPage(ChildKind.ONBOARDING,index = index))
    fun finishSetup() {
        if (profile.edit().putBoolean("setupSeen",true).commit()) {
            if (state.routeHistory.isNotEmpty() || state.readingHistory.isNotEmpty()) vm.navigateBack()
            else vm.setActiveTab(com.lexicon.data.TabKey.HOME)
        }
        else message = "Unable to save the setup preference."
    }
    fun label(code:String) = choices.firstOrNull { it.code == code }?.name ?: code.ifBlank { "Not selected" }
    fun localName(code:String):String = java.util.Locale.forLanguageTag(code).let { it.getDisplayLanguage(it) }.ifBlank { code }
    fun readiness(code:String):String = when {
        state.catalogInfo?.languages?.any { it.code == code } == true -> "Local catalogue"
        code in starter -> "Starter records"
        else -> "No local records yet"
    }
    fun usable(code:String) = choices.any { it.code == code }
    @Composable fun heading(text:String) { Text(text,color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp) }
    @Composable fun paper(title:String,body:String,action:String,click:()->Unit) {
        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(12.dp)).border(1.dp,rule,RoundedCornerShape(12.dp)).padding(14.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title,color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
            ChildParagraph(body,ink)
            TextButton(onClick = click) { Text(action) }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (mode in 1..4) {
            ChildParagraph("A little introduction · $mode of 4",accent)
            androidx.compose.material3.LinearProgressIndicator(progress = mode/4f,modifier = Modifier.fillMaxWidth(),color = accent)
        }
        when(mode) {
            0 -> {
                heading("A LITTLE WORLD OF WORDS")
                Text("Come in, curious soul.",color = ink,fontFamily = DisplayFontFamily,fontSize = 34.sp)
                ChildParagraph("A place for the words you meet along the way, the books you linger over, and the thoughts you wish to keep.",ink)
                ChildParagraph("Read in your own time. Discover languages at your own pace. Your personal notebook stays on this device; no account is required.",ink)
                Button(onClick = { open(1) },modifier = Modifier.fillMaxWidth()) { Text("Begin my journey") }
                TextButton(onClick = { finishSetup() }) { Text("Explore without setup") }
                paper("A companion beside the page","Bring an unfamiliar word or a passage from another app.","See how it works") { open(4) }
            }
            1 -> {
                heading("THE LANGUAGE YOU CALL HOME")
                ChildParagraph("Choose the language you understand best. This preference is independent of the languages you read and translate.",ink)
                ChildParagraph("Selected: "+label(native),accent)
                OutlinedTextField(query,{ query = it.take(100) },label = { Text("Find your language") },singleLine = true,modifier = Modifier.fillMaxWidth())
                val visible = choices.filter { listOf(it.code,it.name,localName(it.code)).any { value -> value.contains(query.trim(),true) } }
                if (visible.isEmpty()) ChildParagraph("No languages match your search.",ink)
                visible.forEach { item ->
                    OutlinedButton(onClick = { native = item.code },modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text((if (native == item.code) "✓ " else "")+item.name,color = ink)
                            Text(localName(item.code)+" · "+item.code,color = accent,fontSize = 12.sp)
                        }
                    }
                }
                Button(enabled = usable(native),onClick = {
                    if (pair.edit().putString("native",native).commit()) {
                        profile.edit().putString("language",native).apply(); open(2)
                    } else message = "Unable to save native language."
                },modifier = Modifier.fillMaxWidth()) { Text("Keep this language and continue") }
            }
            2 -> {
                heading("A WINDOW INTO ANOTHER LANGUAGE")
                ChildParagraph("Choose a default direction for Translation Studio. A language preference does not install resources or guarantee a translation.",ink)
                StudioLanguagePicker("Source",label(source),choices,"",ink,accent) { source = it }
                StudioLanguagePicker("Destination",label(target),choices,"Choose later",ink,accent) { target = it }
                ChildParagraph(label(source)+" · "+readiness(source),ink)
                if (target.isNotBlank()) ChildParagraph(label(target)+" · "+readiness(target),ink)
                TextButton(enabled = usable(source) && usable(target) && source != target,onClick = { val old = source; source = target; target = old }) { Text("Reverse direction") }
                OutlinedTextField(query,{ query = it.take(100) },label = { Text("Search the language catalogue") },singleLine = true,modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { localOnly = !localOnly }) { Text(if (localOnly) "✓ Local resources only" else "Show local resources only") }
                val visible = choices.filter { (!localOnly || readiness(it.code) != "No local records yet") && listOf(it.name,it.code,localName(it.code)).any { v -> v.contains(query.trim(),true) } }
                if (visible.isEmpty()) ChildParagraph("No matching languages.",ink)
                visible.forEach { item ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(item.name+" · "+localName(item.code),color = ink,fontFamily = DisplayFontFamily,fontSize = 19.sp)
                        val script = java.util.Locale.forLanguageTag(item.code).script
                        ChildParagraph(item.code+" · "+readiness(item.code)+(if (script.isNotBlank()) " · "+script else ""),ink)
                        TextButton(enabled = item.code != source,onClick = { target = item.code }) { Text(if (target == item.code) "✓ Destination" else "Choose destination") }
                    }
                }
                Button(enabled = usable(source) && usable(target) && source != target,onClick = {
                    val key = source+":"+target
                    val saved = pair.getString("preferredPairs","").orEmpty().split(",").filter { it.contains(":") && it != key }
                    if (pair.edit().putString("source",source).putString("sourceName",label(source)).putString("target",target).putString("preferredPairs",(listOf(key)+saved).distinct().take(20).joinToString(",")).commit()) open(3)
                    else message = "Unable to save translation direction."
                },modifier = Modifier.fillMaxWidth()) { Text("Keep this direction and continue") }
                TextButton(onClick = { open(3) }) { Text("Choose a direction later") }
            }
            3 -> {
                heading("MAKE YOURSELF AT HOME")
                ChildParagraph("What brings you to this little library? Choose as many as you wish, or leave them for another day.",ink)
                val options = listOf("Reading" to "Find meaning without leaving a story.","Writing" to "Shape a thought into words.","Translation" to "Meet a language beyond your own.","Communication" to "Carry words between people.","Study" to "Remember the words you discover.")
                options.forEach { (key,detail) ->
                    paper((if (key in interests) "✓ " else "")+key,detail,if (key in interests) "Remove preference" else "Choose interest") {
                        interests = ArrayList(if (key in interests) interests-key else interests+key)
                        profile.edit().putStringSet("interests",interests.toSet()).apply()
                    }
                }
                Button(onClick = { open(4) },modifier = Modifier.fillMaxWidth()) { Text("Continue") }
                ChildParagraph("Interests are local preferences and help organise your Explore shortcuts. Nothing is locked away.",ink)
            }
            4 -> {
                heading("A COMPANION BEYOND THE DOOR")
                paper("1. Select a word or passage","In compatible Android apps, select text and look for Lexora in the selection actions or overflow menu.","Try a sample") {
                    vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = "serendipity",index = 5,sourceCode = "en"))
                }
                paper("2. Share or copy","If a selection action is unavailable, use the system Share menu for supported content, or copy the passage and paste it into Lexora.","Open the companion") {
                    vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index = 5))
                }
                ChildParagraph("Lexora receives only the text or file you explicitly send. Replacement is available only for an eligible writable Android text-action caller. No floating overlay or broad accessibility permission is needed.",ink)
                Button(onClick = { finishSetup() },modifier = Modifier.fillMaxWidth()) { Text("Enter the library") }
                TextButton(onClick = { open(5) }) { Text("Personalise my profile") }
            }
            else -> {
                heading("YOUR OWN CORNER OF THE LIBRARY")
                Text(name.ifBlank { "Curious Soul" },color = ink,fontFamily = DisplayFontFamily,fontSize = 30.sp)
                ChildParagraph("A local profile, not an online account.",ink)
                OutlinedTextField(name,{ name = it.take(80); message = "" },label = { Text("Display name (optional)") },singleLine = true,modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    message = if (profile.edit().putString("name",name.trim()).commit()) "Profile saved on this device." else "Unable to save profile."
                },modifier = Modifier.fillMaxWidth()) { Text("Save profile") }
                paper("Language & Input",label(native)+" · "+label(source)+" → "+label(target),"Native Language") { open(1) }
                TextButton(onClick = { open(2) }) { Text("Language Selection") }
                paper("Personalisation",interests.joinToString(" · ").ifBlank { "No interests chosen" },"Personalisation") { open(3) }
                paper("Activity History",state.savedWordIds.size.toString()+" bookmarks · "+state.notes.size+" notes · "+state.studyLists.size+" study lists","Activity History") { vm.openChild(ChildPage(ChildKind.HISTORY,index = 1)) }
                paper("Local data","No cloud account or synchronisation service is configured.","Privacy & Data Control") { vm.openChild(ChildPage(ChildKind.SETTINGS,index = 4)) }
                Button(onClick = { finishSetup() },modifier = Modifier.fillMaxWidth()) { Text("Return to the library") }
            }
        }
        if (message.isNotBlank()) ChildParagraph(message,ink)
    }
}

internal val settingsPageNames = listOf(
    "Settings", "Appearance & Themes", "Language & Input", "Offline Storage",
    "Privacy & Data Control", "Backup & Restore", "Notifications & Reminders",
    "Accessibility & Reading Controls", "Help & About", "Notebook Backup", "Vocabulary Backup", "Manuscript Storage", "Learning Journal Backup", "Collection Backup", "Writing Backup", "Reading Volume Backup", "Help Article", "Complete Library Directory", "Choose a Source Word", "Temporary Files", "Libraries & credits",
)

@Composable
internal fun SettingsTools(vm: LexiconViewModel, mode: Int, ink: Color, key:String="") {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    var reminders by remember { mutableStateOf(DailyWordReminder.enabled(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { approved ->
        if (approved) {
            reminders = DailyWordReminder.enable(context)
            if (!reminders) message = "The daily word reminder could not be scheduled."
        }
        else message = "Notifications are disabled in system settings."
    }
    var studyReminder by remember { mutableStateOf(StudyReminder.enabled(context)) }
    var studyHour by rememberSaveable { mutableStateOf(StudyReminder.hour(context)) }
    var studyMinute by rememberSaveable { mutableStateOf(StudyReminder.minute(context)) }
    val askStudy = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { approved ->
        if (approved) {
            studyReminder = StudyReminder.enable(context)
            if (!studyReminder) message = "The study reminder could not be scheduled."
        } else message = "Notifications are disabled in system settings."
    }
    fun navigate(kind: ChildKind, index: Int) { vm.openChild(ChildPage(kind, index = index)) }
    val inset = if (mode in 9..20) 18.dp else 0.dp
    Column(Modifier.fillMaxWidth().padding(horizontal = inset), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (mode) {
            0 -> listOf("Reading and language" to listOf(1, 2, 7),
                "On this device" to listOf(3, 4, 5), "Support" to listOf(6, 8)).forEach { (group, pages) ->
                Text(group, color = ink, fontFamily = DisplayFontFamily, fontSize = 22.sp)
                pages.forEach { page ->
                    OutlinedButton(onClick = { navigate(ChildKind.SETTINGS, page) },
                        modifier = Modifier.fillMaxWidth()) { Text(settingsPageNames[page]) }
                }
            }
            1 -> {
                val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
                OutlinedButton(onClick = { vm.followSystemTheme(systemDark) }) {
                    Text(if (state.followsSystemTheme) "✓ System" else "System")
                }
                OutlinedButton(onClick = { vm.setDarkMode(false) }) { Text(if (!state.followsSystemTheme && !state.isDark) "✓ Daylight" else "Daylight") }
                OutlinedButton(onClick = { vm.setDarkMode(true) }) { Text(if (!state.followsSystemTheme && state.isDark) "✓ Moonlight" else "Moonlight") }
                QuietArtworkControl(vm,state.quietArtwork,ink)
                TextButton(onClick = { navigate(ChildKind.READING_LIBRARY, 7) }) { Text("Reading Preferences") }
            }
            2 -> {
                TextButton(onClick = { navigate(ChildKind.ONBOARDING, 1) }) { Text("Native Language") }
                TextButton(onClick = { navigate(ChildKind.LANGUAGES, 1) }) { Text("Language Pair Manager") }
                TextButton(onClick = { navigate(ChildKind.LANGUAGES, 0) }) { Text("Language Explorer") }
                TextButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) } }) { Text("Manage system keyboards") }
            }
            3 -> {
                PreferencePanel(state, "Dictionary") {
                    val catalog = state.catalogInfo
                    val summary = if (catalog == null) "Bundled starter dictionary"
                        else "${catalog.wordCount} entries · ${catalog.languages.size} languages · ${catalog.translationCount} translations"
                    PreferenceRow(state, Icons.Outlined.FileDownload, "Offline library", summary) {
                        navigate(ChildKind.LANGUAGES, 2)
                    }
                    PreferenceRow(state, Icons.Outlined.Storage, "Temporary files", "Review files before clearing") {
                        navigate(ChildKind.SETTINGS, 19)
                    }
                }
                PreferencePanel(state, "Offline translation") {
                    PackManager(ink, if (state.isDark) com.lexicon.ui.theme.DarkHighlight else com.lexicon.ui.theme.BrandGreen)
                }
            }
            4 -> {
                ChildParagraph("Search history, translation history, notes, and imported books are stored on this device.", ink)
                TextButton(onClick = {
                    val uri = android.net.Uri.fromParts("package", context.packageName, null)
                    runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)) }
                }) { Text("Manage app permissions") }
                TextButton(onClick = { navigate(ChildKind.HISTORY, 1) }) { Text("Activity History") }
                TextButton(onClick = { navigate(ChildKind.TRANSLATION_STUDIO, 4) }) { Text("Translation History") }
                TextButton(onClick = { navigate(ChildKind.SETTINGS, 11) }) { Text("Manuscript Storage") }
                Text("Your discovery journal",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                ChildParagraph("Pause either kind of automatic recording without deleting existing entries. This does not affect saved words, notes, or study records.",ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Switch(checked = state.recordsSearchHistory,onCheckedChange = {
                        vm.setHistoryRecording(it,state.recordsViewedHistory)
                    })
                    Text("Record recent searches",color = ink,modifier = Modifier.padding(start = 12.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Switch(checked = state.recordsViewedHistory,onCheckedChange = {
                        vm.setHistoryRecording(state.recordsSearchHistory,it)
                    })
                    Text("Record recently viewed words",color = ink,modifier = Modifier.padding(start = 12.dp))
                }
                TextButton(enabled = state.recentSearches.isNotEmpty(),onClick = { confirm = "searches" }) { Text("Clear recent searches") }
                TextButton(enabled = state.recentlyViewedIds.isNotEmpty(),onClick = { confirm = "viewed words" }) { Text("Clear recently viewed words") }
                TextButton(enabled = state.recentSearches.isNotEmpty() || state.recentlyViewedIds.isNotEmpty(),onClick = { confirm = "dictionary activity" }) { Text("Clear both discovery histories") }
            }
            5 -> BackupDirectory(vm, state, ink)
            9 -> PortableNotesBackup(vm, ink)
            10 -> VocabularyBackup(vm, ink)
            11 -> ManuscriptStorage(vm, ink)
            12 -> RecallBackupForm(ink)
            13 -> CollectionBackupForm(vm,ink)
            14 -> WritingBackupForm(ink)
            15 -> ReadingBackupForm(vm,key,ink)
            16 -> if (key == "questions") HelpLibrary(vm, ink) else HelpArticle(vm,key,ink)
            17 -> FamilyDirectory(vm,ink)
            18 -> FamilySourceWord(vm,key,ink)
            19 -> CacheMaintenanceForm(ink)
            20 -> Folio(vm, state, 1.dp, PageArt.Help).LibraryIndex()
            6 -> {
                fun localTime(hour: Int, minute: Int): String {
                    val time = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                    }
                    return android.text.format.DateFormat.getTimeFormat(context).format(time.time)
                }
                val days = StudyReminder.practiceDays(context)
                val schedule = when (days.size) {
                    0 -> "Paused until you select practice days"
                    7 -> "Every day"
                    else -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                        .filter { it in days }.joinToString(", ")
                }
                PreferencePanel(state, "Daily word") {
                    PreferenceRow(state, Icons.Outlined.NotificationsNone, "Word of the Day",
                        "Around " + localTime(9, 0), checked = reminders) {
                        message = ""
                        when {
                            reminders -> { DailyWordReminder.disable(context); reminders = false }
                            DailyWordReminder.allowed(context) -> {
                                reminders = DailyWordReminder.enable(context)
                                if (!reminders) message = "The daily word reminder could not be scheduled."
                            }
                            Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                                context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED ->
                                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else -> message = "Allow notifications in Android settings to receive the daily word."
                        }
                    }
                }
                PreferencePanel(state, "Study schedule") {
                    PreferenceRow(state, Icons.Outlined.Alarm, "Study reminder", schedule, checked = studyReminder) {
                        message = ""
                        when {
                            studyReminder -> { StudyReminder.disable(context); studyReminder = false }
                            StudyReminder.allowed(context) -> {
                                studyReminder = StudyReminder.enable(context)
                                if (!studyReminder) message = "The study reminder could not be scheduled."
                            }
                            Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                                context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED ->
                                askStudy.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else -> message = "Allow study reminders in Android settings."
                        }
                    }
                    PreferenceRow(state, Icons.Outlined.Schedule, "Reminder time", localTime(studyHour, studyMinute)) {
                        android.app.TimePickerDialog(context, { _, hour, minute ->
                            if (StudyReminder.setTime(context, hour, minute)) {
                                studyHour = hour
                                studyMinute = minute
                                message = "Study reminder time saved."
                            } else message = "Could not change the reminder. The previous time is still selected."
                        }, studyHour, studyMinute, android.text.format.DateFormat.is24HourFormat(context)).show()
                    }
                    PreferenceRow(state, Icons.Outlined.DateRange, "Practice days", "Edit your personal study plan") {
                        navigate(ChildKind.STUDY_LIST, 3)
                    }
                    PreferenceRow(state, Icons.Outlined.School, "Learning goals") { navigate(ChildKind.STUDY_LIST, 1) }
                    if (studyReminder) PreferenceRow(state, Icons.Outlined.Refresh, "Refresh schedule") {
                        message = if (StudyReminder.reschedule(context)) "Schedule refreshed." else "Could not refresh the schedule."
                    }
                }
                if (message.isNotEmpty()) ChildParagraph(message, ink)
                PreferencePanel(state, "On this device") {
                    PreferenceRow(state, Icons.Outlined.Settings, "Android notifications", "Manage permissions and sounds") {
                        if (Build.VERSION.SDK_INT >= 26) context.launchPreference(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        else context.openAppPermissions()
                    }
                }
            }
            7 -> {
                QuietArtworkControl(vm,state.quietArtwork,ink)
                ChildParagraph("Text size and display magnification follow your device settings. Reading Preferences can be adjusted separately for imported books.",ink)
                TextButton(onClick = { navigate(ChildKind.READING_LIBRARY, 7) }) { Text("Reading Preferences") }
                TextButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }) {
                    Text("Open system accessibility settings")
                }
            }
            else -> {
                val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
                ChildParagraph("Lexora · $version", ink)
                ChildParagraph("Offline dictionary and translation tools, reading, writing, and study.", ink)
                TextButton(onClick = { navigate(ChildKind.ONBOARDING, 4) }) { Text("Text Selection") }
                TextButton(onClick = { navigate(ChildKind.SETTINGS, 4) }) { Text("Privacy & Data Control") }
                TextButton(onClick = { navigate(ChildKind.LANGUAGES, 2) }) { Text("Offline Library & Downloads") }
                TextButton(onClick={navigate(ChildKind.SETTINGS,20)}){Text("Libraries & credits")}
                HelpLibrary(vm,ink)
            }
        }
    }
    confirm?.let { selected -> InlineConfirmation(
        onDismissRequest = { confirm = null },
        title = { Text("Clear " + selected + "?") },
        text = { Text("Only the selected discovery history is removed. Saved records, translation history and study progress remain unchanged.") },
        confirmButton = { TextButton(onClick = {
            if (selected != "viewed words") vm.clearRecentSearches()
            if (selected != "searches") vm.clearViewedHistory()
            confirm = null
        }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
    ) }
}

internal fun atlasFamily(code:String):String = when(code) {
    "en","de","nl","sv","no","da","is" -> "Germanic"
    "fr","es","it","pt","ro" -> "Romance"
    "ga","cy","gd" -> "Celtic"
    "pl","cs","ru","uk" -> "Slavic"
    "fi","hu" -> "Uralic"
    "el" -> "Hellenic"
    "tr" -> "Turkic"
    "ar" -> "Semitic"
    "fa" -> "Iranian"
    "hi","bn","ur" -> "Indo-Aryan"
    "ta" -> "Dravidian"
    "ja" -> "Japonic"
    "ko" -> "Koreanic"
    "zh" -> "Sinitic"
    "vi" -> "Austroasiatic"
    "th" -> "Kra-Dai"
    "id" -> "Austronesian"
    "sw" -> "Bantu"
    "la" -> "Italic"
    else -> "Not recorded"
}

internal fun atlasScript(code:String):String = when(code) {
    "en","de","nl","sv","no","da","is","fr","es","it","pt","ro","ga","cy","gd","pl","cs","fi","hu","tr","vi","id","sw","la" -> "Latin"
    "ru","uk" -> "Cyrillic"
    "el" -> "Greek"
    "ar" -> "Arabic"
    "fa","ur" -> "Perso-Arabic"
    "hi" -> "Devanagari"
    "bn" -> "Bengali"
    "ta" -> "Tamil"
    "ja" -> "Kanji and kana"
    "ko" -> "Hangul"
    "zh" -> "Han"
    "th" -> "Thai"
    else -> "Not recorded"
}

/** The existing note is saved locally as it changes; links retain exact dictionary identities. */
@Composable
internal fun NotebookEditor(vm:LexiconViewModel,note:com.lexicon.data.NoteItem,ink:Color,accent:Color,card:Color,rule:Color) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var title by rememberSaveable(note.id) { mutableStateOf(note.title) }
    var text by rememberSaveable(note.id,stateSaver = androidx.compose.ui.text.input.TextFieldValue.Saver) {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(note.body))
    }
    var links by rememberSaveable(note.id) { mutableStateOf(ArrayList(note.linkedWordIds)) }
    var query by rememberSaveable(note.id) { mutableStateOf("") }
    var status by rememberSaveable(note.id) { mutableStateOf("") }
    fun save() { vm.updateNotebook(note.id,title,text.text,links) }
    fun edit(next:androidx.compose.ui.text.input.TextFieldValue) {
        if (next.text.length > maxOf(32000,note.body.length)) { status = "This manuscript has reached its text limit."; return }
        val changed = next.text != text.text
        text = next
        if (changed) { save(); status = "" }
    }
    val start = minOf(text.selection.start,text.selection.end).coerceIn(0,text.text.length)
    val end = maxOf(text.selection.start,text.selection.end).coerceIn(start,text.text.length)
    val selected = text.text.substring(start,end)
    fun insert(prefix:String,suffix:String = "",replacement:String = selected) {
        val value = prefix+replacement+suffix
        val next = text.text.replaceRange(start,end,value)
        edit(androidx.compose.ui.text.input.TextFieldValue(next,androidx.compose.ui.text.TextRange(start+value.length)))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("THE PRIVATE NOTEBOOK",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        ChildParagraph("First kept: "+note.dateLabel,ink)
        note.updatedAt?.let { ChildParagraph("Last edited: "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it)),ink) }
        OutlinedTextField(title,{ title = it.take(maxOf(160,note.title.length)); save() },label = { Text("Title") },modifier = Modifier.fillMaxWidth())
        Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(10.dp)).border(1.dp,rule,RoundedCornerShape(10.dp)).padding(12.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(text,::edit,label = { Text("Your manuscript") },minLines = 9,maxLines = 18,modifier = Modifier.fillMaxWidth(),
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = LongFontFamily,fontSize = 18.sp,lineHeight = 28.sp,color = ink))
            ChildParagraph(text.text.length.toString()+" text units · "+text.text.split(Regex("\\s+")).count { it.isNotBlank() }+" whitespace-delimited words",ink)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(enabled = selected.isNotEmpty(),onClick = { insert("**","**") }) { Text("Bold") }
                TextButton(enabled = selected.isNotEmpty(),onClick = { insert("*","*") }) { Text("Italic") }
                TextButton(onClick = { insert("\n> ","\n") }) { Text("Quote") }
            }
            TextButton(onClick = { clipboard.getText()?.text?.let { insert("","",it) } }) { Text("Paste at selection") }
            ChildParagraph("Formatting uses portable Markdown markers in the note text.",ink)
            OutlinedButton(enabled = selected.isNotBlank() && selected.length <= 4096,onClick = {
                save(); vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,key = selected,index = 5))
            },modifier = Modifier.fillMaxWidth()) { Text("Selected Text Companion") }
        }
        Text("Words tucked into the margin",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
        links.toList().forEach { id ->
            val entry = vm.resolveWord(id)
            ChildParagraph(entry?.let { it.word+" · "+it.language } ?: "Unavailable dictionary entry: "+id,ink)
            Row {
                TextButton(enabled = entry != null,onClick = { entry?.let { save(); vm.openWord(it) } }) { Text("Read entry") }
                TextButton(onClick = { links = ArrayList(links-id); save() }) { Text("Unlink") }
            }
        }
        OutlinedTextField(query,{ query = it.take(128) },label = { Text("Find a word to link") },modifier = Modifier.fillMaxWidth(),singleLine = true)
        if (query.isNotBlank()) vm.translationEntries(query.trim()).take(20).filter { it.id !in links }.forEach { entry ->
            TextButton(onClick = { links = ArrayList(links+entry.id); save(); query = "" }) { Text("Link "+entry.word+" · "+entry.language) }
        }
        Button(onClick = { save(); vm.navigateBack() },modifier = Modifier.fillMaxWidth()) { Text("Save and close notebook") }
        TextButton(onClick = { clipboard.setText(AnnotatedString(title+"\n\n"+text.text)); status = "Note copied." }) { Text("Copy manuscript") }
        NotebookAttachments(vm,note.id,ink,accent)
        ChildParagraph("Edits are kept locally as you write. A blank title retains the last saved name.",ink)
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
}

@Composable
internal fun StudyVolumeDetails(vm:LexiconViewModel,list:com.lexicon.data.StudyListItem,ink:Color,accent:Color,card:Color,rule:Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val journal = remember(context) { RecallJournal(context) }
    var filter by rememberSaveable(list.id) { mutableStateOf("All words") }
    var query by rememberSaveable(list.id) { mutableStateOf("") }
    var adding by rememberSaveable(list.id) { mutableStateOf(false) }
    var addQuery by rememberSaveable(list.id) { mutableStateOf("") }
    var status by rememberSaveable(list.id) { mutableStateOf("") }
    val now = System.currentTimeMillis()
    val dueCount = list.wordIds.distinct().count { vm.resolveWord(it) != null && journal.due(it,now) }
    val total = list.wordIds.size
    val learned = list.completedWords.coerceIn(0,total)
    val formatter = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT)
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("THE STUDY VOLUME",color = accent,fontFamily = DisplayFontFamily,fontSize = 12.sp,letterSpacing = 1.3.sp)
        Text(list.title,color = ink,fontFamily = DisplayFontFamily,fontSize = 26.sp)
        if (total > 0) androidx.compose.material3.LinearProgressIndicator(progress = learned.toFloat()/total,modifier = Modifier.fillMaxWidth(),color = accent)
        ChildParagraph("$learned of $total completed in first practice · $dueCount available for review",ink)
        ChildParagraph("The review journal is shared by word identity across study lists. First-practice completion and recall are separate.",ink)
        Button(enabled = dueCount > 0,onClick = { vm.openChild(ChildPage(ChildKind.PRACTICE,list.id,2)) },modifier = Modifier.fillMaxWidth()) { Text("Review Session") }
        StudioLanguagePicker("Show",filter,listOf("All words","To learn","Completed","Due for review","Unavailable").map { StudioLanguage(it,it) },"",ink,accent) { filter = it }
        OutlinedTextField(query,{ query = it.take(128) },label = { Text("Find a word in this volume") },modifier = Modifier.fillMaxWidth(),singleLine = true)
        val rows = list.wordIds.mapIndexed { index,id -> Triple(index,id,vm.resolveWord(id)) }.filter { (index,id,entry) ->
            (query.isBlank() || (entry?.word ?: id).contains(query.trim(),true) || entry?.language?.contains(query.trim(),true) == true) &&
            when(filter) {
                "To learn" -> index >= learned
                "Completed" -> index < learned
                "Due for review" -> entry != null && journal.due(id,now)
                "Unavailable" -> entry == null
                else -> true
            }
        }
        if (rows.isEmpty()) ChildParagraph("No words match this view.",ink)
        rows.forEach { (index,id,entry) ->
            val recall = journal.record(id)
            Column(Modifier.fillMaxWidth().background(card,RoundedCornerShape(10.dp)).border(1.dp,rule,RoundedCornerShape(10.dp)).padding(12.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry?.word ?: "Unavailable entry",color = ink,fontFamily = DisplayFontFamily,fontSize = 22.sp)
                ChildParagraph((entry?.language ?: id)+" · "+if (index < learned) "First practice completed" else "To learn",ink)
                if (recall == null) ChildParagraph("No recall rating recorded yet.",ink)
                else {
                    ChildParagraph("Remembered without help: "+recall.recalled+" of "+recall.attempts+" ratings",ink)
                    ChildParagraph("Review: "+if (recall.due <= now) "Due now" else formatter.format(java.util.Date(recall.due)),ink)
                    ChildParagraph(if (recall.interval == 0) "Current interval: 10 minutes" else "Current interval: "+recall.interval+" days",ink)
                }
                if (entry != null) TextButton(onClick = { vm.openWord(entry) }) { Text("Read word profile") }
            }
        }
        OutlinedButton(onClick = { adding = !adding },modifier = Modifier.fillMaxWidth()) { Text(if (adding) "Close word catalogue" else "Add a word to this volume") }
        if (adding) {
            OutlinedTextField(addQuery,{ addQuery = it.take(128) },label = { Text("Exact word or spelling") },modifier = Modifier.fillMaxWidth(),singleLine = true)
            val candidates = if (addQuery.isBlank()) (state.savedWordIds+state.favoriteWordIds).distinct().mapNotNull { vm.resolveWord(it) }
                else vm.translationEntries(addQuery.trim()).take(20)
            val available = candidates.filter { it.id !in list.wordIds }
            if (available.isEmpty()) ChildParagraph("No additional matching entries.",ink)
            available.forEach { entry ->
                TextButton(onClick = { status = if (vm.addWordToStudyList(list.id,entry.id)) "Added "+entry.word else "Could not add this entry." }) { Text("Add "+entry.word+" · "+entry.language+" · "+entry.partOfSpeechLabel) }
            }
        }
        if (status.isNotBlank()) ChildParagraph(status,ink)
        ChildParagraph("Resetting first practice does not erase the separate recall journal. Difficulty is not inferred from an unrecorded level.",ink)
    }
}

@Composable
private fun PortableNotesBackup(vm: LexiconViewModel, ink: Color) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.uiState.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<List<PortableNoteRecord>?>(null) }
    var legacy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var exportText by remember { mutableStateOf<String?>(null) }
    fun encode(): String? = runCatching {
        val records = state.notes.map { PortableNoteRecord.from(it) }
        require(records.size in 1..1000)
        require(records.all { record ->
            record.title.length in 1..160 && record.body.length <= 32000 &&
                record.linkedWordIds.size <= 1000 && record.linkedWordIds.all { it.isNotBlank() && it.length <= 512 } &&
                record.attachments.size <= 5 && record.attachments.all { it.valid() } && record.attachments.distinctBy { it.id }.size == record.attachments.size
        })
        val entries = org.json.JSONArray()
        records.forEach { note ->
            entries.put(org.json.JSONObject().put("category", note.category.label)
                .put("title", note.title).put("body", note.body)
                .put("bookmarked", note.bookmarked).put("linkedWordIds", org.json.JSONArray(note.linkedWordIds))
                .put("attachments",org.json.JSONArray().apply { note.attachments.forEach { attachment ->
                    put(org.json.JSONObject().put("id",attachment.id).put("name",attachment.name).put("text",attachment.text).put("sourceDescription",attachment.sourceDescription))
                } }))
        }
        org.json.JSONObject().put("format", "lexora-notes").put("version", 3).put("notes", entries)
            .toString().also { require(it.length <= 262144) }
    }.getOrElse { status = "The notebook exceeds the portable backup limits. Shorten unusually long notes before exporting."; null }
    fun review(raw: String) {
        status = ""
        pending = null
        pending = runCatching {
            require(raw.length in 1..262144)
            val backup = org.json.JSONObject(raw)
            val version = backup.getInt("version")
            require(backup.getString("format") == "lexora-notes" && version in 1..3)
            val entries = backup.getJSONArray("notes")
            require(entries.length() in 1..1000)
            val records = (0 until entries.length()).map { index ->
                val item = entries.getJSONObject(index)
                val category = NoteCategory.values().first { it.label == (item.get("category") as String) }
                val title = (item.get("title") as String).trim()
                val body = item.get("body") as String
                require(title.length in 1..160 && body.length <= 32000)
                val links = if (version == 1) emptyList() else item.getJSONArray("linkedWordIds").let { ids ->
                    require(ids.length() <= 1000)
                    (0 until ids.length()).map { (ids.get(it) as String).also { id -> require(id.isNotBlank() && id.length <= 512) } }
                }
                val bookmark = if (version == 1) false else item.get("bookmarked") as Boolean
                val attachments = if (version < 3) emptyList() else item.getJSONArray("attachments").let { array ->
                    require(array.length() <= 5)
                    (0 until array.length()).map { position ->
                        val attachment = array.getJSONObject(position)
                        NoteAttachment(attachment.get("id") as String,attachment.get("name") as String,
                            attachment.get("text") as String,attachment.get("sourceDescription") as String).also { require(it.valid()) }
                    }.also { require(it.distinctBy { attachment -> attachment.id }.size == it.size) }
                }
                PortableNoteRecord(category, title, body, links, bookmark, attachments).normalized()
            }.distinct()
            legacy = version == 1
            records
        }.getOrElse { status = "This is not a supported notes backup, or it exceeds the supported limits."; null }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val payload = exportText
        exportText = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (payload == null) {
            status = "The export was interrupted. Please start it again."
            return@rememberLauncherForActivityResult
        }
        busy = true
        scope.launch {
            val written = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                        ?: error("No writable stream")
                }.isSuccess
            }
            busy = false
            status = if (written) "Notebook backup saved." else "The backup could not be written. Your notes are unchanged."
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        pending = null
        status = ""
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= 786432)
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    } ?: error("No readable stream")
                    Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                }.getOrNull()
            }
            busy = false
            if (raw == null) status = "The file could not be read as a supported UTF-8 backup." else review(raw)
        }
    }
    SettingsBody("Keep a private copy of your note text, categories, bookmarks, linked dictionary entries and extracted text attachments. The file is unencrypted; keep it somewhere private. Original note identifiers and dates are not transferred.", ink)
    SettingsBody(when (state.notes.size) {
        0 -> "Create a note to enable export, or restore an existing backup below."
        1 -> "1 note on this device"
        else -> "${state.notes.size} notes on this device"
    }, ink)
    Button(modifier = Modifier.fillMaxWidth(), enabled = !busy && state.notes.isNotEmpty(), onClick = {
        encode()?.let { payload ->
            exportText = payload
            runCatching { export.launch("lexora-notebook.json") }.onFailure { exportText = null; status = "No document picker is available." }
        }
    }) { Text("Save notebook backup file") }
    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !busy && state.notes.isNotEmpty(), onClick = {
        encode()?.let { payload -> clipboard.setText(AnnotatedString(payload)); status = "Backup copied. Store it somewhere private." }
    }) { Text("Copy notes backup") }
    SettingsSection("Restore a notebook", ink, Modifier.fillMaxWidth().padding(top = 10.dp))
    Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
        runCatching { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            .onFailure { status = "No document picker is available." }
    }) { Text("Open backup file") }
    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { review(clipboard.getText()?.text.orEmpty()) }) { Text("Review backup from clipboard") }
    if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    pending?.let { entries ->
        Text("Review your incoming notebook", color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp)
        SettingsBody("${entries.size} distinct notes · ${entries.sumOf { it.linkedWordIds.size }} vocabulary links", ink)
        if (legacy) SettingsBody("This older backup contains note text only. Existing matching notes will be kept.", ink)
        else SettingsBody("Exact matching notes will be skipped. Different copies are added without overwriting local notes. Restored notes receive new local identifiers and today's date.", ink)
        entries.take(5).forEach { SettingsBody(it.title, ink) }
        if (entries.size > 5) SettingsBody("And ${entries.size - 5} more notes.", ink)
        Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
            val count = vm.restorePortableNotes(entries, legacy)
            status = "Added $count notes."
            pending = null
        }) { Text("Restore missing notes") }
        TextButton(onClick = { pending = null }) { Text("Cancel restore") }
    }
    if (status.isNotEmpty()) SettingsBody(status, ink)
}

private fun validPortableWordId(id: String): Boolean =
    id.isNotBlank() && id.length <= 512 && id.none { it == ',' || it == '\n' || it == '\r' || it == '\u0000' }

private fun validVocabulary(backup: PortableVocabulary): Boolean =
    backup.savedWordIds.size <= 5000 && backup.favoriteWordIds.size <= 5000 &&
        (backup.savedWordIds + backup.favoriteWordIds).all(::validPortableWordId) &&
        backup.studyLists.size <= 200 && backup.studyLists.all {
            it.title.isNotBlank() && it.title.length <= 160 && it.wordIds.size <= 5000 &&
                it.wordIds.all(::validPortableWordId) && it.wordIds.distinct().size == it.wordIds.size
        } && backup.templates.size <= 200 && backup.templates.all {
            it.title.isNotBlank() && it.title.length <= 160 && it.subtitle.length <= 2000 &&
                it.sampleWords.size <= 500 && it.sampleWords.all { word -> word.length in 1..512 }
        }

private fun encodeVocabulary(value: PortableVocabulary): String {
    require(!value.isEmpty() && validVocabulary(value))
    val lists = org.json.JSONArray()
    value.studyLists.forEach {
        lists.put(org.json.JSONObject().put("title", it.title).put("wordIds", org.json.JSONArray(it.wordIds)))
    }
    val templates = org.json.JSONArray()
    value.templates.forEach {
        templates.put(org.json.JSONObject().put("title", it.title).put("subtitle", it.subtitle)
            .put("category", it.category.label).put("starred", it.starred).put("sampleWords", org.json.JSONArray(it.sampleWords)))
    }
    return org.json.JSONObject().put("format", "lexora-vocabulary").put("version", 1)
        .put("vocabulary", org.json.JSONObject().put("savedWordIds", org.json.JSONArray(value.savedWordIds))
            .put("favoriteWordIds", org.json.JSONArray(value.favoriteWordIds)).put("studyLists", lists)
            .put("templates", templates)).toString().also { require(it.length <= 262144) }
}

private fun decodeVocabulary(raw: String): PortableVocabulary {
    require(raw.length in 1..262144)
    val root = org.json.JSONObject(raw)
    require(root.getString("format") == "lexora-vocabulary" && root.getInt("version") == 1)
    val value = root.getJSONObject("vocabulary")
    fun strings(obj: org.json.JSONObject, key: String, limit: Int): List<String> {
        val array = obj.getJSONArray(key)
        require(array.length() <= limit)
        return (0 until array.length()).map { array.get(it) as String }
    }
    val lists = value.getJSONArray("studyLists")
    val templates = value.getJSONArray("templates")
    require(lists.length() <= 200 && templates.length() <= 200)
    return PortableVocabulary(strings(value, "savedWordIds", 5000).distinct(), strings(value, "favoriteWordIds", 5000).distinct(),
        (0 until lists.length()).map { n ->
            val row = lists.getJSONObject(n)
            PortableStudyList((row.get("title") as String).trim(), strings(row, "wordIds", 5000))
        }.distinct(),
        (0 until templates.length()).map { n ->
            val row = templates.getJSONObject(n)
            PortableTemplate((row.get("title") as String).trim(), row.get("subtitle") as String,
                TemplateCategory.entries.first { it.label == row.get("category") as String },
                row.get("starred") as Boolean, strings(row, "sampleWords", 500))
        }.distinct()
    ).also { require(!it.isEmpty() && validVocabulary(it)) }
}

@Composable
private fun VocabularyBackup(vm: LexiconViewModel, ink: Color) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val state by vm.uiState.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<PortableVocabulary?>(null) }
    var payload by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    fun review(raw: String?) {
        pending = null
        status = ""
        pending = runCatching { decodeVocabulary(raw.orEmpty()) }.getOrElse {
            status = "This file is not a supported vocabulary backup, or exceeds its limits."; null
        }
    }
    fun encode(): String? = runCatching { encodeVocabulary(vm.portableVocabulary()) }.getOrElse {
        status = "The vocabulary record exceeds the portable backup limits."; null
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val text = payload
        payload = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (text == null) { status = "Export interrupted. Please start again."; return@rememberLauncherForActivityResult }
        busy = true
        scope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        ?: error("No writable stream")
                }.isSuccess
            }
            busy = false
            status = if (success) "Vocabulary backup saved." else "Unable to write the backup. Your library is unchanged."
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; pending = null; status = ""
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= 786432)
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    } ?: error("No readable stream")
                    Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                }.getOrNull()
            }
            busy = false; review(raw)
        }
    }
    SettingsBody("Transfer saved words, favourites, custom lists and templates between installations. This unencrypted file does not include notes, built-in list changes, recall history, completion counters or imported books.", ink)
    val hasContent = state.savedWordIds.isNotEmpty() || state.favoriteWordIds.isNotEmpty() ||
        state.studyLists.any { it.id.startsWith("sl_custom_") } || state.templates.any { it.id.startsWith("tpl_") }
    if (!hasContent) SettingsBody("Save a word, list or template to create your first vocabulary backup.", ink)
    Button(modifier = Modifier.fillMaxWidth(), enabled = hasContent && !busy, onClick = {
        encode()?.let {
            payload = it
            runCatching { exporter.launch("lexora-vocabulary.json") }.onFailure { payload = null; status = "No document picker is available." }
        }
    }) { Text("Save vocabulary backup file") }
    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = hasContent && !busy, onClick = {
        encode()?.let { clipboard.setText(AnnotatedString(it)); status = "Vocabulary backup copied." }
    }) { Text("Copy vocabulary backup") }
    SettingsSection("Restore vocabulary", ink, Modifier.fillMaxWidth().padding(top = 10.dp))
    Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
        runCatching { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            .onFailure { status = "No document picker is available." }
    }) { Text("Open vocabulary backup file") }
    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { review(clipboard.getText()?.text) }) { Text("Review vocabulary from clipboard") }
    if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    pending?.let { backup ->
        Text("Review incoming vocabulary", color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp)
        SettingsBody("${backup.savedWordIds.size} saved words · ${backup.favoriteWordIds.size} favourites · ${backup.studyLists.size} study lists · ${backup.templates.size} templates", ink)
        SettingsBody("Exact matches are skipped. Existing records and progress are not overwritten. New lists begin at zero progress; references remain linked by dictionary ID even when their dictionary is unavailable.", ink)
        backup.studyLists.take(5).forEach { SettingsBody(it.title + " · " + it.wordIds.size + " words", ink) }
        backup.templates.take(5).forEach { SettingsBody(it.title + " · " + it.category.label, ink) }
        Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
            val result = vm.restorePortableVocabulary(backup)
            pending = null
            status = "Added ${result.saved} saved words, ${result.favorites} favourites, ${result.lists} lists and ${result.templates} templates."
        }) { Text("Merge vocabulary") }
        TextButton(onClick = { pending = null }) { Text("Cancel restore") }
    }
    if (status.isNotEmpty()) SettingsBody(status, ink)
}


@Composable
private fun ManuscriptStorage(vm: LexiconViewModel, ink: Color) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val shelf=remember(context){com.lexicon.data.ManuscriptShelf(context)}
    var exportData by remember{mutableStateOf<ByteArray?>(null)}
    var incoming by remember{mutableStateOf<com.lexicon.data.TranslationManuscript?>(null)}
    var busy by remember{mutableStateOf(false)}
    var pendingId by rememberSaveable { mutableStateOf<String?>(null) }
    var clearAll by rememberSaveable { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("") }
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val bytes=exportData;exportData=null
        if(uri==null)return@rememberLauncherForActivityResult
        if(bytes==null){status="Export interrupted. Please start again.";return@rememberLauncherForActivityResult}
        busy=true
        scope.launch{
            val ok=withContext(Dispatchers.IO){runCatching{context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(bytes)} ?: error("No output stream")}.isSuccess}
            busy=false;status=if(ok)"Manuscript copy exported." else "Unable to write the manuscript copy."
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri==null)return@rememberLauncherForActivityResult
        busy=true;incoming=null;status=""
        scope.launch{
            incoming=withContext(Dispatchers.IO){runCatching{
                val bytes=context.contentResolver.openInputStream(uri)?.use{input->
                    val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(16384)
                    while(true){val n=input.read(buffer);if(n<0)break;require(n<=8*1024*1024-output.size());output.write(buffer,0,n)}
                    output.toByteArray()
                } ?: error("No readable stream")
                shelf.readCopy(bytes)
            }.getOrNull()}
            busy=false
            if(incoming==null)status="Invalid or unsupported manuscript copy."
        }
    }
    Text("THE PRIVATE ARCHIVE", color = ink, fontFamily = DisplayFontFamily, fontSize = 23.sp)
    SettingsBody("Export a complete working manuscript, including unsaved changes, to an unencrypted file. Restoring creates a new private volume; it never replaces an existing manuscript.",ink)
    OutlinedButton(enabled=!busy && incoming==null && state.manuscripts.size<8,onClick={
        runCatching{importer.launch(arrayOf("application/json","text/plain"))}.onFailure{status="Unable to open the document picker."}
    },modifier=Modifier.fillMaxWidth()){Text("Choose manuscript copy")}
    incoming?.let { document ->
        Text(document.name,color=ink,fontFamily=DisplayFontFamily,fontSize=22.sp)
        SettingsBody(document.sections.size.toString()+" leaves · "+document.translatedSections.size+" translations · "+document.notes.size+" annotations · "+document.bookmarks.size+" bookmarks",ink)
        Button(enabled=!busy && state.manuscripts.size<8,onClick={
            if(vm.restoreManuscriptCopy(document)){incoming=null;status="A new private manuscript was restored."}
            else status="Unable to restore the copy within the eight-volume storage limit."
        },modifier=Modifier.fillMaxWidth()){Text("Restore as new private volume")}
        TextButton(onClick={incoming=null}){Text("Discard import")}
    }
    if(busy)androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    SettingsBody("Only manuscripts you explicitly keep are restored after restart. Their snapshots include supplied translations, notes, bookmarks and reading position. These files are excluded from Android system backup.",ink)
    SettingsBody("${state.keptManuscriptIds.size} saved · ${state.manuscripts.size - state.keptManuscriptIds.size} session only",ink)
    if (state.manuscriptStorageWarning) SettingsBody("Some saved files could not be read. They remain in private storage. Removing the entire archive also removes these unreadable files.",ink)
    if (state.manuscripts.isEmpty()) SettingsBody("No readable manuscripts on the desk.",ink)
    state.manuscripts.forEach { manuscript ->
        val kept = manuscript.id in state.keptManuscriptIds
        val changed = manuscript.id in state.dirtyManuscriptIds
        Column(Modifier.fillMaxWidth().border(1.dp,ink.copy(alpha = .16f),RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(manuscript.name,color = ink,fontFamily = DisplayFontFamily,fontSize = 20.sp)
            SettingsBody("${manuscript.sections.size} leaves · " + if (!kept) "Session only" else if (changed) "Unsaved changes" else "Saved on this device",ink)
            OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,manuscript.id,3)) },modifier = Modifier.fillMaxWidth()) { Text("Document Translation Import") }
            OutlinedButton(enabled=!busy,onClick={
                val bytes=runCatching{shelf.exportCopy(manuscript)}.getOrNull()
                if(bytes==null)status="The manuscript exceeds the portable limits."
                else{exportData=bytes;runCatching{exporter.launch("lexora-manuscript.json")}.onFailure{exportData=null;status="Unable to open the document picker."}}
            },modifier=Modifier.fillMaxWidth()){Text("Export complete manuscript copy")}
            TextButton(enabled=!busy,onClick = { pendingId = manuscript.id }) { Text("Remove manuscript") }
        }
    }
    OutlinedButton(enabled = !busy && (state.manuscripts.isNotEmpty() || state.manuscriptStorageWarning),onClick = { clearAll = true },modifier = Modifier.fillMaxWidth()) { Text("Remove entire manuscript archive") }
    if (status.isNotEmpty()) SettingsBody(status,ink)
    val pending = pendingId
    if (clearAll || pending != null) InlineConfirmation(
        onDismissRequest = { pendingId = null; clearAll = false },
        title = { Text(if (clearAll) "Remove the entire archive?" else "Remove this manuscript?") },
        text = { Text("The selected manuscript data, including saved snapshots and unsaved session changes, will be removed. Original files, separate reading-library copies and notebook entries are unchanged.") },
        confirmButton = { TextButton(onClick = {
            val success = if (clearAll) vm.clearManuscriptShelf() else pending?.let { vm.removeManuscript(it) } == true
            status = if (success) "Manuscript data removed." else "Unable to remove all selected data. Please retry."
            pendingId = null; clearAll = false
        }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { pendingId = null; clearAll = false }) { Text("Cancel") } }
    )
}

@Composable
internal fun NotebookAttachments(vm: LexiconViewModel,noteId: String,ink: Color,accent: Color) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.uiState.collectAsStateWithLifecycle()
    val attachments = state.notes.firstOrNull { it.id == noteId }?.attachments.orEmpty()
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<NoteAttachment?>(null) }
    var status by rememberSaveable(noteId) { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; status = ""; pending = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val label = context.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }.orEmpty().ifBlank { "Imported text" }.take(240).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
                    val imported = importReadingText(context,uri,label)
                    require(imported.text.length <= 16384) { "Choose an attachment containing at most 16,384 text units." }
                    NoteAttachment(java.util.UUID.randomUUID().toString(),label,imported.text,imported.description)
                        .also { require(it.valid()) }
                }
            }
            busy = false
            result.onSuccess { pending = it }.onFailure { error ->
                status = (error as? DocumentImportFailure)?.message ?: error.message?.takeIf { it.startsWith("Choose an attachment") } ?: "Unable to import this text attachment."
            }
        }
    }
    Text("Leaves tucked into the notebook",color = ink,fontFamily = DisplayFontFamily,fontSize = 23.sp)
    ChildParagraph("Keep up to five extracted text attachments with this note. Text, Markdown, supported PDFs, EPUB and DOCX are accepted. Each attachment is limited to 16,384 text units; original files and layout are not kept.",ink)
    attachments.forEach { attachment ->
        OutlinedButton(onClick = { vm.openChild(ChildPage(ChildKind.NOTE,noteId,index = 1,attachmentId = attachment.id)) },
            modifier = Modifier.fillMaxWidth()) { Text(attachment.name) }
    }
    OutlinedButton(enabled = !busy && attachments.size < 5 && pending == null,onClick = {
        runCatching { picker.launch(readingDocumentMimeTypes) }.onFailure { status = "The document picker could not open." }
    },modifier = Modifier.fillMaxWidth()) { Text("Import a text attachment") }
    if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    pending?.let { item ->
        Text("Review attachment",color = accent,fontFamily = DisplayFontFamily,fontSize = 20.sp)
        ChildParagraph(item.name + " · " + item.sourceDescription,ink)
        ChildParagraph(item.text.take(1200).let { if (it.length < item.text.length) it + "…" else it },ink)
        Button(onClick = {
            val saved = vm.addNoteAttachment(noteId,item.name,item.text,item.sourceDescription)
            if (saved) { status = "Attachment kept in your notebook."; pending = null }
            else status = "Unable to keep this attachment. It may already exist, or the note is full."
        },modifier = Modifier.fillMaxWidth()) { Text("Keep attachment") }
        TextButton(onClick = { pending = null }) { Text("Cancel import") }
    }
    if (status.isNotBlank()) ChildParagraph(status,ink)
}

@Composable
internal fun NotebookAttachmentDetail(vm: LexiconViewModel,noteId: String,attachmentId: String?,ink: Color,accent: Color) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val attachment = state.notes.firstOrNull { it.id == noteId }?.attachments?.firstOrNull { it.id == attachmentId }
    var removing by rememberSaveable { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("") }
    if (attachment == null) ChildParagraph("This attachment is no longer available.",ink)
    else Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(attachment.name,color = ink,fontFamily = DisplayFontFamily,fontSize = 28.sp)
        ChildParagraph(attachment.sourceDescription,ink)
        ChildParagraph(attachment.text,ink)
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(attachment.text)); status = "Attachment text copied." },modifier = Modifier.fillMaxWidth()) { Text("Copy attachment text") }
        OutlinedButton(onClick = {
            val text = attachment.text.take(4096).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
            vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,text,5,inputTruncated = attachment.text.length > text.length))
        },modifier = Modifier.fillMaxWidth()) { Text("Selected Text Companion") }
        TextButton(onClick = { removing = true }) { Text("Remove attachment") }
        if (removing) {
            ChildParagraph("Remove this extracted text from the notebook? The original file and the note itself remain unchanged.",ink)
            Button(onClick = {
                if (vm.removeNoteAttachment(noteId,attachment.id)) vm.navigateBack() else status = "This attachment could not be removed."
            }) { Text("Confirm removal") }
            TextButton(onClick = { removing = false }) { Text("Keep attachment") }
        }
        if (status.isNotBlank()) ChildParagraph(status,ink)
    }
}


@Composable
private fun RecallBackupForm(ink:Color) {
    val context=LocalContext.current
    val journal=remember(context) { RecallJournal(context) }
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf(journal.backupCount()) }
    var status by rememberSaveable { mutableStateOf("") }
    var payload by remember { mutableStateOf<ByteArray?>(null) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    var preview by remember { mutableStateOf<Pair<Int,Int>?>(null) }
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val data=payload
        payload=null
        if(uri==null) return@rememberLauncherForActivityResult
        if(data==null){status="Export was interrupted. Start again.";return@rememberLauncherForActivityResult}
        busy=true
        scope.launch {
            val success=withContext(Dispatchers.IO){runCatching {
                context.contentResolver.openOutputStream(uri,"wt")?.use { it.write(data) } ?: error("No output stream")
            }.isSuccess}
            busy=false;status=if(success) "Learning journal backup saved." else "Could not write the backup file."
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri==null) return@rememberLauncherForActivityResult
        busy=true;pending=null;preview=null;status=""
        scope.launch {
            val data=withContext(Dispatchers.IO){runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val output=java.io.ByteArrayOutputStream()
                    val buffer=ByteArray(8192)
                    while(true) {
                        val n=input.read(buffer)
                        if(n<0) break
                        require(output.size()+n<=RECALL_BACKUP_LIMIT)
                        output.write(buffer,0,n)
                    }
                    output.toByteArray()
                } ?: error("No readable stream")
            }.getOrNull()}
            busy=false
            val summary=data?.let { runCatching { journal.previewBackup(it) }.getOrNull() }
            if(summary==null) status="This is not a supported learning journal backup or exceeds its limits."
            else {pending=data;preview=summary}
        }
    }
    SettingsBody("Keep per-word self-assessed ratings, repetition intervals and review dates. This unencrypted file does not include study lists, daily activity totals, or unfinished review queues. Restore your vocabulary separately.",ink)
    SettingsBody(settingsCount(com.lexicon.R.plurals.settings_backup_journal, count) + " · up to 10,000 records and 4 MiB per file",ink)
    Button(enabled=!busy && count>0,onClick={
        val data=runCatching { journal.backupBytes() }.getOrNull()
        if(data==null) status="The journal contains unreadable records or exceeds the backup limit. Existing data is unchanged."
        else {payload=data;runCatching { exporter.launch("lexora-learning-journal.json") }.onFailure {payload=null;status="The document picker could not open."}}
    },modifier=Modifier.fillMaxWidth()){Text("Export learning journal")}
    OutlinedButton(enabled=!busy,onClick={
        runCatching { importer.launch(arrayOf("application/json","text/plain")) }.onFailure{status="The document picker could not open."}
    },modifier=Modifier.fillMaxWidth()){Text("Choose journal backup")}
    if(busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    preview?.let { (total,missing) ->
        Text("Review the journal",color=ink,fontFamily=DisplayFontFamily,fontSize=22.sp)
        SettingsBody("$total records · $missing not already on this device. Existing records are never overwritten; dictionary references may remain unresolved until their catalogue is installed.",ink)
        Button(enabled=!busy && missing>0,onClick={
            val data=pending
            if(data!=null) {
                val result=runCatching { journal.restoreBackup(data) }
                result.onSuccess { restored -> count=journal.backupCount();status="$restored missing records restored.";pending=null;preview=null }
                    .onFailure {status="Restore failed. Check the journal size and available storage."}
            }
        },modifier=Modifier.fillMaxWidth()){Text("Restore missing ratings")}
        TextButton(onClick={pending=null;preview=null}){Text("Discard backup preview")}
    }
    if(status.isNotBlank()) SettingsBody(status,ink)
}


@Composable
private fun CollectionBackupForm(vm:LexiconViewModel,ink:Color) {
    val context=LocalContext.current
    val store=remember(context){context.getSharedPreferences("personal_shelves",android.content.Context.MODE_PRIVATE)}
    val state by vm.uiState.collectAsStateWithLifecycle()
    val scope=rememberCoroutineScope()
    var rows by remember{mutableStateOf(runCatching{checkedShelves(store)}.getOrNull())}
    var pending by remember{mutableStateOf<List<PersonalShelf>?>(null)}
    var payload by remember{mutableStateOf<ByteArray?>(null)}
    var busy by remember{mutableStateOf(false)}
    var status by rememberSaveable{mutableStateOf("")}
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val data=payload;payload=null
        if(uri==null)return@rememberLauncherForActivityResult
        if(data==null){status="Export interrupted. Start again.";return@rememberLauncherForActivityResult}
        busy=true
        scope.launch{
            val saved=withContext(Dispatchers.IO){runCatching{context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(data)} ?: error("No output stream")}.isSuccess}
            busy=false;status=if(saved)"Collection backup saved." else "Could not write the backup."
        }
    }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri==null)return@rememberLauncherForActivityResult
        busy=true;pending=null;status=""
        scope.launch{
            pending=withContext(Dispatchers.IO){runCatching{
                val bytes=context.contentResolver.openInputStream(uri)?.use{input->
                    val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=SHELF_BACKUP_BYTES);out.write(buffer,0,n)}
                    out.toByteArray()
                } ?: error("No readable stream")
                readCollectionBackup(bytes)
            }.getOrNull()}
            busy=false
            if(pending==null)status="This collection backup is invalid or exceeds its limits."
        }
    }
    SettingsBody("Export named collections, binding colours and exact dictionary references. Linked notebook notes are represented by content fingerprints, not their contents. Restore notebook notes separately, then relink them. Keep the unencrypted backup private.",ink)
    if(rows==null)SettingsBody("The existing collection store is unreadable. It has not been overwritten.",ink)
    else {
        SettingsBody(settingsCount(com.lexicon.R.plurals.settings_backup_collections, rows.orEmpty().size) + " · up to 100 collections and 4 MiB per file",ink)
        Button(enabled=!busy && rows.orEmpty().isNotEmpty(),onClick={
            val data=runCatching{collectionBackup(checkedShelves(store),CollectionNoteLinks(state.notes))}.getOrNull()
            if(data==null)status="Unable to export the complete bookcase within its limits."
            else {payload=data;runCatching{exporter.launch("lexora-collections.json")}.onFailure{payload=null;status="Could not open the document picker."}}
        },modifier=Modifier.fillMaxWidth()){Text("Export collection backup")}
        OutlinedButton(enabled=!busy,onClick={runCatching{importer.launch(arrayOf("application/json","text/plain"))}.onFailure{status="Could not open the document picker."}},modifier=Modifier.fillMaxWidth()){Text("Choose collection backup")}
        pending?.let{imported->
            val existing=rows.orEmpty().map{it.id}.toSet()
            val missing=imported.filter{it.id !in existing}
            SettingsBody(imported.size.toString()+" collections · "+missing.size+" new · "+(imported.size-missing.size)+" existing IDs skipped. Existing collections will not be overwritten.",ink)
            Button(enabled=!busy && missing.isNotEmpty() && existing.size+missing.size<=100,onClick={
                val result=runCatching{
                    val current=checkedShelves(store);val ids=current.map{it.id}.toSet();val links=CollectionNoteLinks(state.notes)
                    val additions=imported.filter{it.id !in ids}.map{row->row.copy(notes=row.notes.map(links::resolve).distinct())}
                    val next=current+additions
                    check(writeShelves(store,next));rows=next
                    additions.size to additions.sumOf{row->row.notes.count{it.startsWith(NOTE_REFERENCE_PREFIX)}}
                }
                result.onSuccess{(added,unresolved)->pending=null;status="$added collections restored · $unresolved unresolved note references retained."}
                    .onFailure{status="Unable to restore collections. Existing records are unchanged."}
            },modifier=Modifier.fillMaxWidth()){Text("Restore new collections")}
            TextButton(onClick={pending=null}){Text("Discard backup preview")}
        }
        val unresolved=rows.orEmpty().sumOf{row->row.notes.count{it.startsWith(NOTE_REFERENCE_PREFIX)}}
        SettingsBody("$unresolved unresolved imported note references. Relinking uses the exact original ID with matching content, or a unique matching fingerprint.",ink)
        OutlinedButton(enabled=!busy && unresolved>0,onClick={
            val result=runCatching{
                val current=checkedShelves(store);val links=CollectionNoteLinks(state.notes);var repaired=0
                val next=current.map{row->row.copy(notes=row.notes.map{ref->links.resolve(ref).also{if(it!=ref)repaired++}}.distinct())}
                check(writeShelves(store,next));rows=next;repaired
            }
            result.onSuccess{status="$it note references relinked. Ambiguous or unavailable matches remain unresolved."}
                .onFailure{status="Unable to save note links."}
        },modifier=Modifier.fillMaxWidth()){Text("Relink restored notebook notes")}
    }
    if(busy)androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    if(status.isNotBlank())SettingsBody(status,ink)
}

@Composable
private fun QuietArtworkControl(vm:LexiconViewModel,quiet:Boolean,ink:Color) {
    Text("Illustration intensity",color=ink,fontFamily=DisplayFontFamily,fontSize=22.sp)
    Row(verticalAlignment=Alignment.CenterVertically) {
        androidx.compose.material3.Switch(checked=quiet,onCheckedChange=vm::setQuietArtwork)
        Text("Quiet Artwork",color=ink,modifier=Modifier.padding(start=12.dp))
    }
    ChildParagraph("Shorter shared page illustrations, fewer secondary engravings and no interior paper texture. The countryside palette and original artwork are retained; return to full illustrations at any time.",ink)
}
internal data class HelpEntry(val topic:String,val question:String,val answer:String,val kind:ChildKind,val index:Int)
internal val helpGuideKeys=listOf("translation","communication","documents","text-selection","writing","reading","languages","offline-storage","study","personal-library","profile","privacy","backup","accessibility","reminders")
private val helpGuideSteps=listOf(
    listOf("Select the source and destination languages.","Enter a passage and check whether the device supports the requested translation pair.","Read the result beside the original before copying or keeping it."),
    listOf("Choose the languages of both participants.","Check the recognized or typed text before accepting a turn.","Keep a named conversation snapshot only when you want it retained."),
    listOf("Choose an image or a supported document from the acquisition controls.","Review the extracted text and correct recognition errors.","Keep the reviewed text in the library, or send it to the translation tools."),
    listOf("Select text with the host application's native selection controls.","Choose Lexora where the operating system makes the action available, or share the selection.","Review the result; copy it back if the host does not permit replacement."),
    listOf("Open a draft or enter text in an editorial tool.","Review recorded alternatives and supported checks one at a time.","Keep only edits you accept; save the resulting draft separately."),
    listOf("Open a kept volume from the library.","Search Within a Volume or open Highlights & Reading Notes to return to a section.","Use Parallel Reading for aligned pairs and review generated translations before accepting them."),
    listOf("Open the language directory and choose a language.","Check the installed catalogue coverage and recorded entries.","Choose a preferred translation direction without assuming every word has an equivalent."),
    listOf("Inspect available catalogue resources and local storage.","Select a trusted staged catalogue folder with its database and metadata.","Wait for integrity verification before using the newly installed catalogue."),
    listOf("Choose a study list or create one from kept entries.","Recall the meaning before revealing the recorded answer.","Record your own recall rating and return for the next scheduled review."),
    listOf("Create a named collection or open an existing one.","Add references to words, phrases or notes.","Remove a reference without deleting the underlying record; restore notebook records before collection links."),
    listOf("Open the local profile.","Set your preferred languages and personal details.","Export portable backups separately before moving to another device."),
    listOf("Open Privacy & Data Control.","Choose independently whether to record recent searches or viewed words.","Review deletion actions and keep only the history you want."),
    listOf("Choose Backup & Restore for the records you want to transfer.","Export the archive to a private location; these archives are not encrypted.","Review the import contents before restoring, and restore linked records in the appropriate order."),
    listOf("Choose reading size, spacing and appearance in Reading Preferences.","Enable Quiet Artwork for a less decorated reading surface.","Use system accessibility settings for additional display and assistive controls."),
    listOf("Choose a daily study goal and practice days.","Set the local reminder time in Notifications & Reminders.","Allow system notification permission; exact delivery depends on the operating system.")
)
private val helpGuideRelated=listOf(listOf(6,2),listOf(0,11),listOf(5,0),listOf(0,11),listOf(9,5),listOf(2,13),listOf(7,0),listOf(6,12),listOf(14,9),listOf(12,8),listOf(6,12),listOf(12,10),listOf(9,11),listOf(5,10),listOf(8,13))
internal fun helpArticleTitle(key:String):String=if (key == "questions") "Frequently asked questions" else helpEntries.getOrNull(helpGuideKeys.indexOf(key))?.topic ?: "The librarian's guide"
private val helpDestinationLabels=listOf(
    "Passage Translation","Conversation Translator","Import Book & Document","Text Selection",
    "Writing Studio","Reading Library","Language Explorer","Install a catalogue",
    "Personal Study Plan","Personal Collections","Profile","Privacy & Data Control",
    "Backup & Restore","Accessibility & Reading Controls","Notifications & Reminders"
)
internal val helpEntries=listOf(
    HelpEntry("Translation","How do I translate a sentence?","Choose Translation Studio, then Passage Translation. Dictionary results are recorded equivalents, not generated sentences. Choose the source and destination, then download the required Argos packs here or in Settings. Subsequent translations work offline.",ChildKind.TRANSLATION_STUDIO,9),
    HelpEntry("Communication","Can I keep a conversation?","Open the Correspondence Archive from the Conversation Translator and keep a named snapshot. Review speech transcription and translation before sending or saving.",ChildKind.CONVERSATION,0),
    HelpEntry("Camera and documents","Which documents can I read?","Use the acquisition shelf for plain text, Markdown, supported PDF, unprotected EPUB and DOCX. Extracted text does not retain original page layout. Check OCR and reading order before keeping a volume.",ChildKind.READING_LIBRARY,1),
    HelpEntry("Text selection","Can Lexora replace selected text in another app?","Android replacement is available only when the original app supplies an editable text-selection handoff. For read-only selections, copy the result and paste it where you need it.",ChildKind.ONBOARDING,4),
    HelpEntry("Writing","Are the editing suggestions generated by a language model?","The editorial tools offer recorded wording alternatives and English rule-based checks. Review every proposed edit. Vocabulary revision uses exact dictionary entries, not automatic rewriting.",ChildKind.WRITING_STUDIO,0),
    HelpEntry("Reading","How do I find a passage again?","Open the saved volume and choose Search Within a Volume, or open Highlights & Reading Notes. Reading positions refer to extracted sections rather than the original page numbers.",ChildKind.READING_LIBRARY,0),
    HelpEntry("Languages","Why is a word or language missing?","Dictionary coverage depends on the installed catalogue. A preferred translation direction does not guarantee that every word has a recorded equivalent. Review available local resources.",ChildKind.LANGUAGES,0),
    HelpEntry("Offline storage","Can I install dictionary resources?","The local installer accepts a trusted staged catalogue folder containing catalog.json and lexicon.sqlite. It checks integrity before switching the active catalogue. There is no configured remote pack service.",ChildKind.LANGUAGES,3),
    HelpEntry("Study","How are review dates calculated?","Review words and choose a self-assessed recall rating. The learning journal records review dates and intervals. Daily goals count distinct reviewed words in the study lists.",ChildKind.STUDY_LIST,3),
    HelpEntry("Personal library","How do collections and notebooks relate?","A collection keeps references to dictionary entries, phrases and notes. Removing a reference from a collection does not remove the original record. Restore notes before relinking imported collections.",ChildKind.COLLECTION,1),
    HelpEntry("Profile","Do I need an account?","The local profile and preferred languages work without a cloud account. No synchronization service is connected. Keep portable backups of records you wish to transfer.",ChildKind.ONBOARDING,5),
    HelpEntry("Privacy","Can I stop recording discovery history?","Use Private focus mode in Privacy & Data to pause automatic history. You can also clear recent activity there. Saving a note or collection is a separate deliberate action.",ChildKind.SETTINGS,4),
    HelpEntry("Backup","What can I move between devices?","Use the Notebook Backup, Vocabulary Backup, Learning Journal Backup, Collection Backup, Writing Backup and Reading Volume Backup pages. Each archive explains which records it includes. These unencrypted files must be kept private.",ChildKind.SETTINGS,5),
    HelpEntry("Accessibility","How can I reduce visual clutter?","Choose subtle illustrations in Appearance & Accessibility to soften the artwork. The day and night palettes remain. Reading Preferences and operating-system accessibility settings are separate controls.",ChildKind.SETTINGS,7),
    HelpEntry("Reminders","How do I change study reminders?","Choose practice days in Learning Goals and a local reminder time in Notifications & Reminders. Notifications require system permission and delivery time is subject to the operating system.",ChildKind.SETTINGS,6)
)
internal fun guideMatches(index: Int, query: String): Boolean {
    val item = helpEntries[index]
    return matchesPreference(query, item.topic, item.question, item.answer,
        helpDestinationLabels[index], *helpGuideSteps[index].toTypedArray())
}

@Composable
private fun HelpLibrary(vm: LexiconViewModel, ink: Color) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val page = Folio(vm, state, 1.dp, PageArt.Help)
    var query by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    page.PreferenceSearch("Search questions and steps", query) { query = it.take(160) }
    val rows = helpEntries.indices.filter { guideMatches(it, query) }
    if (rows.isEmpty()) ChildParagraph("No matching guide. Try a shorter phrase.", ink)
    rows.forEach { i ->
        val item = helpEntries[i]
        PreferenceRow(state, Icons.Outlined.MenuBook, item.question, item.topic) {
            vm.openChild(ChildPage(ChildKind.SETTINGS, helpGuideKeys[i], 16))
        }
        page.Rule()
    }
    TextButton(onClick={
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/Grapsee-Official/lexicon/issues"))) }
            .onFailure{message="No browser is available."}
    }){Text("Project issue tracker")}
    ChildParagraph("The issue tracker is public. Do not attach private manuscripts, notes, or personal conversation text.",ink)
    if(message.isNotBlank())ChildParagraph(message,ink)
}

@Composable
private fun HelpArticle(vm:LexiconViewModel,key:String,ink:Color){
    val n=helpGuideKeys.indexOf(key)
    val item=helpEntries.getOrNull(n)
    if(item==null){ChildParagraph("This guide is unavailable. Return to Help & About.",ink);return}
    Text(item.question,color=ink,fontFamily=DisplayFontFamily,fontSize=25.sp)
    ChildParagraph(item.answer,ink)
    Text("How to proceed",color=ink,fontFamily=DisplayFontFamily,fontSize=20.sp)
    helpGuideSteps[n].forEachIndexed { index, step ->
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text((index + 1).toString().padStart(2, '0'), color = ink.copy(.75f),
                fontFamily = DisplayFontFamily, fontSize = 20.sp)
            ChildParagraph(step, ink)
        }
    }
    OutlinedButton(onClick={vm.openChild(ChildPage(item.kind,index=item.index))},modifier=Modifier.fillMaxWidth()){Text("Open "+helpDestinationLabels.getOrElse(helpEntries.indexOf(item)){"tools"})}
    Text("Related guides",color=ink,fontFamily=DisplayFontFamily,fontSize=20.sp)
    helpGuideRelated[n].forEach{related->
        TextButton(onClick={vm.openChild(ChildPage(ChildKind.SETTINGS,key=helpGuideKeys[related],index=16))}){Text(helpEntries[related].question)}
    }
}

private data class FamilyEntry(val id:Int,val group:Int,val title:String,val detail:String,val page:ChildPage?,val route:com.lexicon.data.ScreenRoute?,val context:Int,val action:String)
private val familyGroups=listOf("Translation & communication","Text selection & handoff","Writing & expression","Reading & literature","Languages & linguistic exploration","Learning & practice","Personal library","Welcome & personal identity","Settings & privacy")
private val familyEntries=listOf(
    FamilyEntry(1,0,"Translation Studio","Choose languages and look up text.",ChildPage(ChildKind.TRANSLATION_STUDIO,index=0),null,-1,"Open"),
    FamilyEntry(2,0,"Translation Result","Select an exact word and a recorded translation.",null,null,0,"Choose a word"),
    FamilyEntry(3,0,"Translation Alternatives & Nuance","Compare recorded equivalents and their senses.",null,null,1,"Choose a word"),
    FamilyEntry(4,0,"Conversation Translator","Exchange reviewed messages between two languages.",ChildPage(ChildKind.CONVERSATION,index=0),null,-1,"Open"),
    FamilyEntry(5,0,"Live Voice Interpreter","Speak, review transcription and translate turns.",ChildPage(ChildKind.CONVERSATION,index=1),null,-1,"Open"),
    FamilyEntry(6,0,"Camera Translator","Capture printed text or choose a photo.",ChildPage(ChildKind.TRANSLATION_STUDIO,index=1),null,-1,"Open"),
    FamilyEntry(7,0,"Scan Review & OCR","Capture or import a page before reviewing recognized text.",ChildPage(ChildKind.TRANSLATION_STUDIO,index=1),null,-1,"Acquire source page"),
    FamilyEntry(8,0,"Document Translation Import","Open a supported document and prepare its manuscript.",ChildPage(ChildKind.TRANSLATION_STUDIO,index=3),null,-1,"Open"),
    FamilyEntry(9,0,"Bilingual Document Reader","Choose a manuscript before opening its facing leaves.",ChildPage(ChildKind.TRANSLATION_STUDIO,index=3),null,100,"Choose manuscript"),
    FamilyEntry(10,0,"Translation History","Find or remove past translation records.",ChildPage(ChildKind.TRANSLATION_STUDIO,index=4),null,-1,"Open"),
    FamilyEntry(11,1,"Selected Text Companion","Look up selected or pasted text.",ChildPage(ChildKind.TRANSLATION_STUDIO,index=5),null,-1,"Open"),
    FamilyEntry(12,1,"Share to Lexora","Review shared or pasted content.",ChildPage(ChildKind.TRANSLATION_STUDIO,index=6),null,-1,"Open"),
    FamilyEntry(13,1,"Text Handoff & Return","Select a recorded translation to copy, share or return.",null,null,2,"Choose a word"),
    FamilyEntry(14,2,"Writing Studio","Open a manuscript or a writing tool.",ChildPage(ChildKind.WRITING_STUDIO,index=0),null,-1,"Open"),
    FamilyEntry(15,2,"Draft Editor","Start a separate working manuscript.",ChildPage(ChildKind.DRAFT_EDITOR,index=0),null,-1,"Open"),
    FamilyEntry(16,2,"Rewrite & Tone Studio","Review local editorial suggestions.",ChildPage(ChildKind.WRITING_STUDIO,index=1),null,-1,"Open"),
    FamilyEntry(17,2,"Grammar & Proofreading","Inspect spelling and rule-based corrections.",ChildPage(ChildKind.WRITING_STUDIO,index=2),null,-1,"Open"),
    FamilyEntry(18,2,"Paraphrase & Clarity","Compare revisions without overwriting the original.",ChildPage(ChildKind.WRITING_STUDIO,index=3),null,-1,"Open"),
    FamilyEntry(19,2,"Email & Professional Reply Assistant","Prepare a reviewed reply.",ChildPage(ChildKind.WRITING_STUDIO,index=4),null,-1,"Open"),
    FamilyEntry(20,2,"Social & Message Composer","Compose a message or caption.",ChildPage(ChildKind.WRITING_STUDIO,index=5),null,-1,"Open"),
    FamilyEntry(21,2,"Creative Writing & Story Desk","Develop a literary draft.",ChildPage(ChildKind.WRITING_STUDIO,index=6),null,-1,"Open"),
    FamilyEntry(22,3,"Reading Library","Browse personal books and documents.",ChildPage(ChildKind.READING_LIBRARY,index=0),null,-1,"Open"),
    FamilyEntry(23,3,"Import Book & Document","Acquire a supported reading volume.",ChildPage(ChildKind.READING_LIBRARY,index=1),null,-1,"Open"),
    FamilyEntry(24,3,"Book Detail","Choose an imported volume to inspect its details.",ChildPage(ChildKind.READING_LIBRARY,index=0),null,100,"Choose a book"),
    FamilyEntry(25,3,"Immersive Reader","Choose an imported volume before reading.",ChildPage(ChildKind.READING_LIBRARY,index=0),null,100,"Choose a book"),
    FamilyEntry(26,3,"Passage Explanation","Bring text for lexical exploration.",ChildPage(ChildKind.READING_LIBRARY,index=4),null,-1,"Open"),
    FamilyEntry(27,3,"Parallel Reading","Prepare and review two aligned versions.",ChildPage(ChildKind.READING_LIBRARY,index=5),null,-1,"Open"),
    FamilyEntry(28,3,"Highlights & Reading Notes","Choose a volume to find its annotated passages.",ChildPage(ChildKind.READING_LIBRARY,index=0),null,100,"Choose a book"),
    FamilyEntry(29,3,"Reading Preferences","Adjust typography and reading comfort.",ChildPage(ChildKind.READING_LIBRARY,index=7),null,-1,"Open"),
    FamilyEntry(30,4,"Language Explorer","Explore the language atlas.",ChildPage(ChildKind.LANGUAGES,index=0),null,-1,"Open"),
    FamilyEntry(31,4,"Language Profile","Choose a language from the atlas.",ChildPage(ChildKind.LANGUAGES,index=0),null,100,"Choose language"),
    FamilyEntry(32,4,"Language Pair Manager","Manage preferred translation directions.",ChildPage(ChildKind.LANGUAGES,index=1),null,-1,"Open"),
    FamilyEntry(33,4,"Offline Language Pack Detail","Choose a language to inspect local coverage.",ChildPage(ChildKind.LANGUAGES,index=2),null,100,"Choose resource"),
    FamilyEntry(34,4,"Download Manager","Inspect and manage offline catalogue resources.",ChildPage(ChildKind.LANGUAGES,index=2),null,-1,"Open"),
    FamilyEntry(35,4,"Pronunciation Studio","Choose a word for pronunciation and phonetics.",null,null,1,"Choose a word"),
    FamilyEntry(36,4,"Phrase & Idiom Explorer","Browse recorded expressions.",ChildPage(ChildKind.IDIOM,index=0),null,-1,"Open"),
    FamilyEntry(37,4,"Phrase & Idiom Detail","Choose a real phrase from the expression library.",ChildPage(ChildKind.IDIOM,index=0),null,100,"Choose expression"),
    FamilyEntry(38,4,"Word Builder","Choose a word to inspect its recorded components.",null,null,2,"Choose a word"),
    FamilyEntry(39,4,"Word Relationships Explorer","Choose a word to explore recorded relationships.",null,null,3,"Choose a word"),
    FamilyEntry(40,4,"Etymology Journey","Choose a word to inspect its recorded origin.",null,null,4,"Choose a word"),
    FamilyEntry(41,4,"Usage & Context Explorer","Choose a word to inspect its recorded examples.",null,null,5,"Choose a word"),
    FamilyEntry(42,5,"Flashcards & Practice","Find words and review study volumes.",ChildPage(ChildKind.PRACTICE,index=0),null,-1,"Open"),
    FamilyEntry(43,5,"Review Session","Start or resume a daily review across study volumes.",ChildPage(ChildKind.PRACTICE,index=3),null,-1,"Open"),
    FamilyEntry(44,5,"Learning Goals","Set learning targets and preferred practice days.",ChildPage(ChildKind.STUDY_LIST,index=1),null,-1,"Open"),
    FamilyEntry(45,5,"Learning Progress","Inspect recorded study activity.",ChildPage(ChildKind.STUDY_LIST,index=2),null,-1,"Open"),
    FamilyEntry(46,5,"Personal Study Plan","Choose a study volume or daily review.",ChildPage(ChildKind.STUDY_LIST,index=3),null,-1,"Open"),
    FamilyEntry(47,6,"Collection Detail","Choose a personal collection from the bookcase.",ChildPage(ChildKind.COLLECTION,index=1),null,100,"Choose collection"),
    FamilyEntry(48,6,"Create & Edit Collection","Bind a new collection; existing collections can be edited from their detail.",ChildPage(ChildKind.COLLECTION,index=2),null,100,"Open"),
    FamilyEntry(49,6,"Note Editor","Choose a notebook entry to edit, or create a new note.",null,com.lexicon.data.ScreenRoute.MY_NOTES,100,"Open"),
    FamilyEntry(50,6,"Study List Detail","Choose a study list to manage its contents.",null,com.lexicon.data.ScreenRoute.STUDY_LISTS,100,"Open"),
    FamilyEntry(51,6,"Full Activity History","Find dictionary, reading and writing activity.",ChildPage(ChildKind.HISTORY,index=1),null,-1,"Open"),
    FamilyEntry(52,7,"Welcome & Onboarding","Revisit the introduction.",ChildPage(ChildKind.ONBOARDING,index=0),null,-1,"Open"),
    FamilyEntry(53,7,"Native Language Setup","Choose your familiar language.",ChildPage(ChildKind.ONBOARDING,index=1),null,-1,"Open"),
    FamilyEntry(54,7,"Language Selection","Select the languages you want to explore.",ChildPage(ChildKind.ONBOARDING,index=2),null,-1,"Open"),
    FamilyEntry(55,7,"Personalisation","Choose interests and activities.",ChildPage(ChildKind.ONBOARDING,index=3),null,-1,"Open"),
    FamilyEntry(56,7,"System Integration Introduction","Understand platform text-selection capabilities.",ChildPage(ChildKind.ONBOARDING,index=4),null,-1,"Open"),
    FamilyEntry(57,7,"Profile & Account","Manage local profile and preferences.",ChildPage(ChildKind.ONBOARDING,index=5),null,-1,"Open"),
    FamilyEntry(58,7,"Explore Hub","Return to the curated gateway of tools.",null,com.lexicon.data.ScreenRoute.EXPLORE,-1,"Open"),
    FamilyEntry(59,8,"Settings Home","Browse application preferences.",ChildPage(ChildKind.SETTINGS,index=0),null,-1,"Open"),
    FamilyEntry(60,8,"Appearance & Themes","Change daylight, midnight and illustration preferences.",ChildPage(ChildKind.SETTINGS,index=1),null,-1,"Open"),
    FamilyEntry(61,8,"Language & Input Preferences","Manage language and input settings.",ChildPage(ChildKind.SETTINGS,index=2),null,-1,"Open"),
    FamilyEntry(62,8,"Offline Storage & Data","Inspect local storage and resources.",ChildPage(ChildKind.SETTINGS,index=3),null,-1,"Open"),
    FamilyEntry(63,8,"Privacy & Data Control","Manage recording and personal information.",ChildPage(ChildKind.SETTINGS,index=4),null,-1,"Open"),
    FamilyEntry(64,8,"Backup & Restore","Export and restore local portable records.",ChildPage(ChildKind.SETTINGS,index=5),null,-1,"Open"),
    FamilyEntry(65,8,"Notifications & Reminders","Manage local reminders.",ChildPage(ChildKind.SETTINGS,index=6),null,-1,"Open"),
    FamilyEntry(66,8,"Accessibility & Reading Controls","Adjust artwork and reading comfort.",ChildPage(ChildKind.SETTINGS,index=7),null,-1,"Open"),
    FamilyEntry(67,8,"Help & About","Find the librarian’s guide and application information.",ChildPage(ChildKind.SETTINGS,index=8),null,-1,"Open")
)

internal fun familySourceTitle(key:String)=familyEntries.firstOrNull { it.id.toString()==key && it.context>=0 }?.title ?: "Choose a source word"

@Composable
private fun FamilyDirectory(vm:LexiconViewModel,ink:Color) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf(-1) }
    val term=query.trim()
    val matches=familyEntries.filter { row -> (group<0 || row.group==group) &&
        (term.isEmpty() || listOf(row.title,row.detail,familyGroups[row.group]).any { it.contains(term,true) }) }
    ChildParagraph("Explore the rooms of the library. Some destinations need a real source record first; the directory will take you to its chooser rather than opening an empty detail.",ink)
    OutlinedTextField(query,{query=it.take(160)},label={Text("Find a room or tool")},singleLine=true,modifier=Modifier.fillMaxWidth())
    TextButton(onClick={group=-1;query=""}){Text("Show every room")}
    StudioLanguagePicker("Room",if(group<0)"All rooms" else familyGroups[group],
        (listOf(StudioLanguage("-1","All rooms"))+familyGroups.mapIndexed { n,title->StudioLanguage(n.toString(),title) }),"",ink,ink){group=it.toIntOrNull()?.takeIf { n->n in -1..familyGroups.lastIndex } ?: -1}
    ChildParagraph(matches.size.toString()+" of "+familyEntries.size+" screen families",ink)
    if(matches.isEmpty())ChildParagraph("No matching room. Try a different search.",ink)
    familyGroups.forEachIndexed { index, title ->
        val items=matches.filter { it.group==index }
        if(items.isNotEmpty()){
            Text(title,color=ink,fontFamily=DisplayFontFamily,fontSize=23.sp)
            items.forEach { item ->
                OutlinedButton(onClick={
                    when {
                        item.context>=0 -> vm.openChild(ChildPage(ChildKind.SETTINGS,key=item.id.toString(),index=18))
                        item.page!=null -> vm.openChild(item.page)
                        item.route!=null -> vm.navigate(item.route)
                    }
                },modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(item.title,fontFamily=DisplayFontFamily,fontSize=18.sp)
                        Text(item.detail,fontFamily=LongFontFamily,fontSize=14.sp)
                        Text(item.action,fontSize=12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilySourceWord(vm:LexiconViewModel,key:String,ink:Color) {
    val entry=familyEntries.firstOrNull { it.id.toString()==key && it.context>=0 }
    if(entry==null){ChildParagraph("This destination is no longer available.",ink);return}
    if(entry.context==100){FamilyRecordChooser(vm,entry,ink);return}
    var query by rememberSaveable(key){mutableStateOf("")}
    var searched by rememberSaveable(key){mutableStateOf("")}
    var chosenId by rememberSaveable(key){mutableStateOf("")}
    val state by vm.uiState.collectAsStateWithLifecycle()
    val matches=remember(searched,state.catalogInfo){if(searched.isBlank())emptyList() else vm.translationEntries(searched).take(100)}
    val word=matches.firstOrNull { it.id==chosenId }
    val translating=entry.id in listOf(2,3,13)
    ChildParagraph(entry.detail+" Enter an exact spelling and select its language and meaning.",ink)
    OutlinedTextField(query,{query=it.take(160);searched="";chosenId=""},label={Text("Word or expression")},singleLine=true,modifier=Modifier.fillMaxWidth())
    Button(enabled=query.isNotBlank()&&!state.catalogLoading,onClick={searched=query.trim();chosenId=""},modifier=Modifier.fillMaxWidth()){Text("Find exact entries")}
    if(searched.isNotBlank()&&matches.isEmpty())ChildParagraph("No exact entry was found in the available dictionary.",ink)
    matches.forEach { record ->
        OutlinedButton(onClick={
            if(translating)chosenId=record.id
            else vm.openChild(ChildPage(ChildKind.WORD_ACTIONS, key = if (entry.context == 2) record.word else "", index = entry.context), record)
        },modifier=Modifier.fillMaxWidth()){
            Column(Modifier.fillMaxWidth()){
                Text(record.word+" · "+record.language,fontFamily=DisplayFontFamily,fontSize=18.sp)
                Text(record.definitions.firstOrNull() ?: record.partOfSpeechLabel,fontFamily=LongFontFamily,fontSize=14.sp)
                if(chosenId==record.id)Text("Selected record")
            }
        }
    }
    if(word!=null&&translating){
        val translations=remember(word.id,state.catalogInfo){vm.translationsFor(word)}
        Text("Recorded translations",color=ink,fontFamily=DisplayFontFamily,fontSize=22.sp)
        if(translations.isEmpty())ChildParagraph("No translation is recorded for this exact entry. Choose another word or use the passage translation studio.",ink)
        translations.take(100).forEach { translation ->
            OutlinedButton(onClick={vm.openChild(ChildPage(ChildKind.TRANSLATION,key=translation.identity,index=entry.context),word)},modifier=Modifier.fillMaxWidth()){
                Text(translation.language+" · "+translation.translated)
            }
        }
    }
}


private data class FamilyRecord(val id:String,val title:String,val detail:String,val route:ChildPage)
@Composable
private fun FamilyRecordChooser(vm:LexiconViewModel,entry:FamilyEntry,ink:Color) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context=LocalContext.current
    var query by rememberSaveable(entry.id){mutableStateOf("")}
    val rows:List<FamilyRecord> = when(entry.id) {
        9 -> state.manuscripts.map { FamilyRecord(it.id,it.name,it.source+" → "+it.target,ChildPage(ChildKind.TRANSLATION_STUDIO,it.id,7)) }
        24,25,28 -> {
            val store=context.getSharedPreferences("reader_library",android.content.Context.MODE_PRIVATE)
            val root=java.io.File(context.filesDir,"reading_library")
            val index=when(entry.id){24->2;25->3;else->6}
            store.getStringSet("books",emptySet()).orEmpty().mapNotNull { id->
                if(!id.matches(Regex("[0-9a-f-]{36}")))return@mapNotNull null
                val title=store.getString(id+":title",null) ?: return@mapNotNull null
                if(!java.io.File(root,id).isFile && index!=2)return@mapNotNull null
                FamilyRecord(id,title,store.getString(id+":author","").orEmpty()+" · "+store.getString(id+":language","").orEmpty(),
                    ChildPage(ChildKind.READING_LIBRARY,id,index))
            }
        }
        31,33 -> {
            val languages=(state.catalogInfo?.languages.orEmpty().map{StudioLanguage(it.code,it.name)}+
                listOf(StudioLanguage("en","English"))+LexiconData.thirtySixLanguages.map{StudioLanguage(it.second,it.first)}).distinctBy{it.code}
            languages.map { item ->
                val local=state.catalogInfo?.languages?.firstOrNull{it.code==item.code}
                FamilyRecord(item.code,item.name,local?.let{it.wordCount.toString()+" catalogued entries"} ?: "Inspect available resources",
                    ChildPage(ChildKind.LANGUAGE,item.code,if(entry.id==33)-1 else 0))
            }
        }
        37 -> LexiconData.idiomsAndPhrases.map{FamilyRecord(it.id,it.phrase,it.meaning,ChildPage(ChildKind.IDIOM,it.id))}
        47,48 -> readShelves(context.getSharedPreferences("personal_shelves",android.content.Context.MODE_PRIVATE)).map{
            FamilyRecord(it.id,it.title,it.description,ChildPage(ChildKind.COLLECTION,it.id,if(entry.id==48)2 else 3))
        }
        49 -> state.notes.map{FamilyRecord(it.id,it.title,it.category.label,ChildPage(ChildKind.NOTE_EDITOR,it.id))}
        50 -> state.studyLists.map{FamilyRecord(it.id,it.title,it.wordIds.size.toString()+" word references",ChildPage(ChildKind.STUDY_LIST,it.id))}
        else -> emptyList()
    }
    val term=query.trim()
    val matches=rows.filter{term.isEmpty() || it.title.contains(term,true) || it.detail.contains(term,true)}.sortedBy{it.title.lowercase()}
    ChildParagraph(entry.detail,ink)
    when(entry.id){
        9 -> TextButton(onClick={vm.openChild(ChildPage(ChildKind.TRANSLATION_STUDIO,index=3))}){Text("Import manuscript")}
        24,25,28 -> TextButton(onClick={vm.openChild(ChildPage(ChildKind.READING_LIBRARY,index=1))}){Text("Bring a book")}
        47,48 -> TextButton(onClick={vm.openChild(ChildPage(ChildKind.COLLECTION,index=2))}){Text("Bind a new volume")}
        49 -> TextButton(onClick={vm.openChild(ChildPage(ChildKind.NEW_NOTE))}){Text("Write a new note")}
        50 -> TextButton(onClick={vm.openChild(ChildPage(ChildKind.NEW_STUDY_LIST))}){Text("Create a study list")}
    }
    OutlinedTextField(query,{query=it.take(160)},label={Text("Find a record")},singleLine=true,modifier=Modifier.fillMaxWidth())
    ChildParagraph(matches.size.toString()+" matching records",ink)
    if(matches.isEmpty())ChildParagraph(if(rows.isEmpty())"No source records are available yet." else "No matching records. Change the search.",ink)
    matches.forEach { item ->
        OutlinedButton(onClick={vm.openChild(item.route)},modifier=Modifier.fillMaxWidth()){
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text(item.title,fontFamily=DisplayFontFamily,fontSize=18.sp)
                if(item.detail.isNotBlank())Text(item.detail,fontFamily=LongFontFamily,fontSize=14.sp)
            }
        }
    }
}


private data class CacheSnapshot(val count:Int,val bytes:Long,val limited:Boolean)
private fun oldCacheFiles(context:android.content.Context):Pair<List<java.io.File>,Boolean> {
    val root=context.cacheDir.canonicalFile
    val cutoff=System.currentTimeMillis()-86400000L
    val queue=java.util.ArrayDeque<java.io.File>()
    queue.add(root)
    val files=mutableListOf<java.io.File>()
    var visited=0
    while(queue.isNotEmpty() && visited<10000){
        val current=queue.removeFirst()
        for(child in current.listFiles().orEmpty()){
            if(++visited>10000)break
            if(runCatching{child.canonicalFile!=child.absoluteFile}.getOrDefault(true))continue
            if(child.isDirectory)queue.add(child)
            else if(child.isFile && child.lastModified() in 1L until cutoff)files.add(child)
        }
    }
    return files to (queue.isNotEmpty() || visited>=10000)
}
@Composable
private fun CacheMaintenanceForm(ink:Color) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var snapshot by remember{mutableStateOf<CacheSnapshot?>(null)}
    var busy by remember{mutableStateOf(false)}
    var confirm by rememberSaveable{mutableStateOf(false)}
    var status by rememberSaveable{mutableStateOf("")}
    fun refresh(clear:Boolean) {
        if(busy)return
        busy=true;confirm=false
        scope.launch {
            val result=withContext(Dispatchers.IO){
                runCatching{
                    val (files,limited)=oldCacheFiles(context)
                    var removed=0
                    if(clear) {
                        val cutoff=System.currentTimeMillis()-86400000L
                        files.forEach{file->
                            if(file.isFile && file.lastModified() in 1L until cutoff &&
                                file.canonicalFile==file.absoluteFile && file.delete())removed++
                        }
                    }
                    val (remaining,more)=if(clear)oldCacheFiles(context)else files to limited
                    Triple(CacheSnapshot(remaining.size,remaining.sumOf{it.length()},more),removed,files.size)
                }.getOrNull()
            }
            busy=false
            if(result==null)status="Temporary files could not be inspected."
            else{
                snapshot=result.first
                if(clear)status="Removed "+result.second+" of "+result.third+" eligible temporary files."
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit){refresh(false)}
    SettingsSection("Cache storage", ink, Modifier.fillMaxWidth())
    SettingsBody("Only cached files unchanged for at least 24 hours can be cleared. Your notes, books, dictionaries and backups stay on this device.",ink)
    snapshot?.let {
        SettingsBody(settingsCount(com.lexicon.R.plurals.settings_cache_eligible, it.count) + " · "+android.text.format.Formatter.formatFileSize(context,it.bytes)+(if(it.limited)" · bounded scan" else ""),ink)
    }
    if(busy)androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
    OutlinedButton(enabled=!busy,onClick={refresh(false)},modifier=Modifier.fillMaxWidth()){Text("Refresh cache information")}
    if(confirm){
        SettingsBody("Remove the eligible temporary files? Recently modified files will be left untouched.",ink)
        Button(enabled=!busy,onClick={refresh(true)},modifier=Modifier.fillMaxWidth()){Text("Remove old temporary files")}
        TextButton(onClick={confirm=false}){Text("Keep files")}
    }else OutlinedButton(enabled=!busy && (snapshot?.count ?: 0)>0,onClick={confirm=true},modifier=Modifier.fillMaxWidth()){Text("Clear old temporary files")}
    if(status.isNotBlank())SettingsBody(status,ink)
}
@Composable
private fun Folio.LibraryIndex() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var status by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableStateOf(12) }
    var expanded by rememberSaveable { mutableStateOf("") }
    val modules by androidx.compose.runtime.produceState<List<String>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            try {
                context.assets.open("lexora-libraries.txt").bufferedReader().useLines { lines ->
                    lines.filter { it.count { char -> char == ':' } == 2 }.toList()
                }
            } catch (_: java.io.IOException) { emptyList() }
        }
    }
    Text("Android libraries", color = ink, fontFamily = DisplayFontFamily, fontSize = 25.sp)
    SettingsBody("Versions resolved for this build. Each library has its own licence terms.", ink)
    PreferenceSearch("Search libraries", query) {
        query = it.take(160)
        limit = 12
        expanded = ""
    }
    val entries = modules
    when {
        entries == null -> androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        entries.isEmpty() -> SettingsBody("The library index could not be read.", ink)
        else -> {
            val matches = entries.filter { matchesPreference(query, it) }
            Text("${matches.size} of ${entries.size} libraries", color = green, fontFamily = LongFontFamily)
            matches.take(limit).forEach { coordinate ->
                val (group, name, version) = coordinate.split(':')
                val open = expanded == coordinate
                Rule()
                PreferenceRow(s, if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    name, group, trailing = { Text(version, color = green, fontSize = 13.sp) }) {
                    expanded = if (open) "" else coordinate
                }
                if (open) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(coordinate, color = ink, fontFamily = LongFontFamily)
                    }
                    TextButton(onClick = { clipboard.setText(AnnotatedString(coordinate)) }) {
                        Text("Copy dependency")
                    }
                }
            }
            if (matches.size > limit) {
                OutlinedButton(onClick = { limit += 12 }, modifier = Modifier.fillMaxWidth()) {
                    Text("Show next ${minOf(12, matches.size - limit)}")
                }
            }
        }
    }
    Rule()
    SettingsSection("Platform & translation", ink, Modifier.fillMaxWidth())
    SettingsBody("Android renders PDF pages with PdfRenderer. Offline translation uses CTranslate2, SentencePiece and separately downloaded Argos language packs. The library index excludes native engines and is not a complete licence inventory.", ink)
    listOf("Native Android dependencies" to "https://github.com/Grapsee-Official/lexicon/blob/main/native/android/app/build.gradle.kts",
        "Project source" to "https://github.com/Grapsee-Official/lexicon").forEach { (title,url)->
        OutlinedButton(onClick={runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)))}.onFailure{status="No browser is available."}},modifier=Modifier.fillMaxWidth()){Text(title)}
    }
    if(status.isNotBlank())SettingsBody(status,ink)
}
