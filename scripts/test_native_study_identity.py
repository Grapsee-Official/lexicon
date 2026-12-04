#!/usr/bin/env python3
"""Compile real native createStudyList methods against deterministic host stubs.
Tests identity and atomic validation, not Android/iOS runtime or visual rendering.
"""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
kt = (ROOT / "native/android/app/src/main/java/com/lexicon/data/LexiconViewModel.kt").read_text()
swift = (ROOT / "native/ios/Lexicon/Data/LexiconViewModel.swift").read_text()
kt_method = kt[kt.index("    fun createStudyList("):kt.index("    fun addWordToStudyList(")]
swift_start = swift.index("    func createStudyList(")
swift_method = swift[swift_start:swift.index("    @discardableResult\n    func addWordToStudyList", swift_start)]

kt_fixture = '''data class WordEntry(val id:String,val word:String)
data class StudyListItem(val id:String,val title:String,val totalWords:Int,val completedWords:Int,val thumbnail:String,val wordIds:List<String>)
object LexiconData { val dictionary=listOf(WordEntry("wanderlust","Wanderlust"),WordEntry("bank","Bank")) }
class Catalog { fun exact(token:String)=when(token.lowercase()) { "bank" -> listOf(WordEntry("bank-en-noun","Bank"),WordEntry("bank-en-verb","Bank")); "café" -> listOf(WordEntry("cafe-fr","Café")); else -> emptyList() } }
class Engine { fun lookup(token:String):WordEntry? = if(token=="fuzzy") WordEntry("wrong","fuzz") else null }
data class State(val savedWordIds:List<String> = listOf("wanderlust"),val studyLists:List<StudyListItem> = emptyList())
class Store(var value:State) { fun update(block:(State)->State) { value=block(value) } }
class Prefs { fun saveStudyLists(lists:List<StudyListItem>) {} }
class Harness {
    val _uiState=Store(State())
    val prefs:Prefs?=null
    val catalog:Catalog?=Catalog()
    val engine=Engine()
    fun resolveWord(id:String):WordEntry? = (LexiconData.dictionary + catalog!!.exact("bank") + catalog.exact("café")).firstOrNull { it.id==id }
    fun mapEngineEntry(e:WordEntry)=e
'''
kt_tests = '''
}
fun main() {
    val vm=Harness()
    fun ids()=vm._uiState.value.studyLists.last().wordIds
    check(vm.createStudyList(" A ", "", "bank-en-verb")); check(ids()==listOf("bank-en-verb"))
    check(vm.createStudyList("B", "Café, Café; Wanderlust", "bank-en-noun")); check(ids()==listOf("bank-en-noun","cafe-fr","wanderlust"))
    check(vm.createStudyList("C", "")); check(ids()==listOf("wanderlust"))
    val count=vm._uiState.value.studyLists.size
    check(!vm.createStudyList("D", "Wanderlust, Bank")); check(!vm.createStudyList("D", "Café, unknown")); check(!vm.createStudyList("D","fuzzy")); check(!vm.createStudyList("D","","missing")); check(!vm.createStudyList(" ","Café")); check(!vm.createStudyList("D",",;")); check(vm._uiState.value.studyLists.size==count)
    vm._uiState.value=vm._uiState.value.copy(savedWordIds=listOf("wanderlust","missing")); check(!vm.createStudyList("D",""))
    check(vm._uiState.value.studyLists.size==count)
    println("PASS Kotlin: selected identity, deduplication, bookmarks, atomic rejection, fuzzy rejection")
}
'''
swift_fixture = '''import Foundation
struct WordEntry { let id:String; let word:String }
struct StudyListItem { let id:String; let title:String; let totalWords:Int; let completedWords:Int; let thumbnail:String; let wordIds:[String] }
enum LexiconData { static let dictionary=[WordEntry(id:"wanderlust",word:"Wanderlust"),WordEntry(id:"bank",word:"Bank")] }
struct Catalog { func exact(_ token:String)->[WordEntry] { switch token.lowercased() { case "bank":return [WordEntry(id:"bank-en-noun",word:"Bank"),WordEntry(id:"bank-en-verb",word:"Bank")]; case "café":return [WordEntry(id:"cafe-fr",word:"Café")]; default:return [] } } }
struct Engine { func lookup(word:String)->WordEntry? { word == "fuzzy" ? WordEntry(id:"wrong",word:"fuzz") : nil } }
final class Harness {
    var savedWordIds=["wanderlust"]
    var studyLists:[StudyListItem]=[]
    let catalog:Catalog?=Catalog()
    let engine=Engine()
    func resolveWord(_ id:String)->WordEntry? { (LexiconData.dictionary + catalog!.exact("bank") + catalog!.exact("café")).first { $0.id==id } }
    func persistLibrary() {}
'''
swift_tests = '''
}
let vm=Harness()
func ids()->[String] { vm.studyLists.last!.wordIds }
precondition(vm.createStudyList(title:" A ",words:"",initialWordId:"bank-en-verb")); precondition(ids()==["bank-en-verb"])
precondition(vm.createStudyList(title:"B",words:"Café, Café; Wanderlust",initialWordId:"bank-en-noun")); precondition(ids()==["bank-en-noun","cafe-fr","wanderlust"])
precondition(vm.createStudyList(title:"C",words:"")); precondition(ids()==["wanderlust"])
let count=vm.studyLists.count
precondition(!vm.createStudyList(title:"D",words:"Wanderlust, Bank")); precondition(!vm.createStudyList(title:"D",words:"Café, unknown")); precondition(!vm.createStudyList(title:"D",words:"fuzzy")); precondition(!vm.createStudyList(title:"D",words:"",initialWordId:"missing")); precondition(!vm.createStudyList(title:" ",words:"Café")); precondition(!vm.createStudyList(title:"D",words:",;")); precondition(vm.studyLists.count==count)
vm.savedWordIds=["wanderlust","missing"]; precondition(!vm.createStudyList(title:"D",words:"")); precondition(vm.studyLists.count==count)
print("PASS Swift: selected identity, deduplication, bookmarks, atomic rejection, fuzzy rejection")
'''
with tempfile.TemporaryDirectory(prefix="lexicon-study-identity-") as tmp:
    directory = Path(tmp)
    kotlin = directory / "Study.kt"
    kotlin.write_text(kt_fixture + kt_method + kt_tests, encoding="utf-8")
    jar = directory / "study.jar"
    subprocess.run(["kotlinc", str(kotlin), "-include-runtime", "-d", str(jar)], check=True)
    subprocess.run(["java", "-jar", str(jar)], check=True)
    swift_file = directory / "main.swift"
    swift_file.write_text(swift_fixture + swift_method + swift_tests, encoding="utf-8")
    binary = directory / "study-swift"
    subprocess.run(["swiftc", str(swift_file), "-o", str(binary)], check=True)
    subprocess.run([str(binary)], check=True)
