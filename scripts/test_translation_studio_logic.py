#!/usr/bin/env python3
"""Compile the actual portable native model files and verify Translation Studio contracts."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
KOTLIN = ROOT / "native/android/app/src/main/java/com/lexicon/data/Models.kt"
SWIFT = ROOT / "native/ios/Lexicon/Models/LexiconModels.swift"
KT = r'''
import com.lexicon.data.*
fun main() {
    val languages = listOf(StudioLanguage("en","English"), StudioLanguage("de","German"),
        StudioLanguage("fr","French"), StudioLanguage("no","Norwegian"))
    fun entry(id: String, language: String) = WordEntry(id,"gift","",PartOfSpeech.NOUN,
        emptyList(),"",emptyList(),emptyList(),emptyList(),language)
    val english = entry("e", "English (UK)")
    val german = entry("g", "German")
    val englishTranslations = listOf(
        WordTranslation("French","fr","cadeau",sense="present",sourceLanguage="fr"),
        WordTranslation("French","fr","don",sense="talent",sourceLanguage="fr"),
        WordTranslation("Norwegian","no","gave",sourceLanguage="nb"),
        WordTranslation("French","fr"," ",sourceLanguage="fr"),
        WordTranslation("English","en","gift"))
    val germanTranslations = listOf(WordTranslation("French","fr","poison",sourceLanguage="fr"))
    val fixtures = mapOf("e" to englishTranslations, "g" to germanTranslations)
    fun lookup(source: String, target: String) = studioLookup(listOf(english,german),source,target,languages) {
        fixtures[it.id].orEmpty() + fixtures[it.id].orEmpty()
    }
    check(lookup("","fr").sources == listOf("English","German"))
    check(lookup("","fr").matches.map { it.translation.translated } == listOf("cadeau","don","poison"))
    check(lookup("en","fr").matches.map { it.entry.id }.distinct() == listOf("e"))
    check(lookup("de","fr").matches.single().translation.translated == "poison")
    check(lookup("en","no").matches.single().translation.sourceLanguage == "nb")
    check(lookup("en","en").matches.isEmpty())
    check(lookup("xx","fr").sources.isEmpty())
    check(lookup("en","de").matches.isEmpty())
    check(lookup("en","").matches.size == 3)
    check(studioLanguageCode("English (UK)",languages) == "en")
    val pair = StudioPair("en","fr")
    check(StudioPair.decode(pair.encoded) == pair)
    for (invalid in listOf("en|en","en|","|fr","en|fr|de","EN|fr","en|fr\n")) check(StudioPair.decode(invalid) == null)
    val recent = (listOf("fr","de","it","es","no","ja","ko")).map { StudioPair("en",it) }
    check(rememberStudioPair(recent,pair).size == 6)
    check(rememberStudioPair(recent,pair).first() == pair)
    check(rememberStudioPair(recent,pair).count { it == pair } == 1)
    val current = englishTranslations.first()
    val alternatives = translationAlternatives(current, englishTranslations + englishTranslations)
    check(alternatives.map { it.translated } == listOf("don"))
    check(bilingualNoteBody(english,current) == "English: gift\nFrench: cadeau\nRecorded sense: present")
    val unsensed = WordTranslation("French","fr","offrande")
    val groups = translationSenseGroups(current, englishTranslations + unsensed + unsensed)
    check(groups.map { it.sense } == listOf("present","talent",""))
    check(groups.last().records == listOf(unsensed))
    check(translationMatchesQuery(current,"PRESENT"))
    check(!translationMatchesQuery(current,"talent"))
    val session = ConversationSession(draft = "gift")
    val chosen = lookup("en","fr").matches.first()
    val sent = acceptConversationTurn(session,chosen,languages) ?: error("expected valid turn")
    check(sent.speaker == 1 && sent.draft.isEmpty() && sent.turns.single().translationId == chosen.translation.identity)
    check(acceptConversationTurn(session.copy(second="de"),chosen,languages) == null)
    check(acceptConversationTurn(session.copy(speaker=1),chosen,languages) == null)
    check(acceptConversationTurn(session.copy(draft=""),chosen,languages) == null)
    check(acceptConversationTurn(session.copy(autoAdvance=false),chosen,languages)?.speaker == 0)
    check(acceptConversationTurn(session.copy(turns=List(100){sent.turns.first()}),chosen,languages) == null)
    check(conversationNote(sent.turns) == "Correspondent 1\nEnglish: gift\nFrench: cadeau\nRecorded sense: present")
    println("PASS Kotlin Translation Studio contract: language ambiguity, exact filters, target variants, sense identity, missing coverage, recent pairs")
}
'''
SW = r'''
import Foundation
let languages = [StudioLanguage(code:"en",name:"English"), StudioLanguage(code:"de",name:"German"),
    StudioLanguage(code:"fr",name:"French"),StudioLanguage(code:"no",name:"Norwegian")]
func entry(_ id: String, _ language: String) -> WordEntry {
    WordEntry(id:id,word:"gift",phonetic:"",partOfSpeech:.noun,definitions:[],etymology:"",
        synonyms:[],antonyms:[],examples:[],language:language)
}
let english = entry("e","English (UK)")
let german = entry("g","German")
let englishTranslations = [
    WordTranslation(language:"French",code:"fr",translated:"cadeau",sense:"present",sourceLanguage:"fr"),
    WordTranslation(language:"French",code:"fr",translated:"don",sense:"talent",sourceLanguage:"fr"),
    WordTranslation(language:"Norwegian",code:"no",translated:"gave",sourceLanguage:"nb"),
    WordTranslation(language:"French",code:"fr",translated:" ",sourceLanguage:"fr"),
    WordTranslation(language:"English",code:"en",translated:"gift")]
let germanTranslations = [WordTranslation(language:"French",code:"fr",translated:"poison",sourceLanguage:"fr")]
let fixtures = ["e":englishTranslations,"g":germanTranslations]
func lookup(_ source: String,_ target: String) -> StudioLookup {
    studioLookup([english,german],source:source,target:target,languages:languages) {
        let rows = fixtures[$0.id] ?? []; return rows + rows
    }
}
precondition(lookup("","fr").sources == ["English","German"])
precondition(lookup("","fr").matches.map { $0.translation.translated } == ["cadeau","don","poison"])
precondition(Set(lookup("en","fr").matches.map { $0.entry.id }) == ["e"])
precondition(lookup("de","fr").matches.first?.translation.translated == "poison")
precondition(lookup("en","no").matches.first?.translation.sourceLanguage == "nb")
precondition(lookup("en","en").matches.isEmpty)
precondition(lookup("xx","fr").sources.isEmpty)
precondition(lookup("en","de").matches.isEmpty)
precondition(lookup("en","").matches.count == 3)
precondition(studioLanguageCode("English (UK)",languages:languages) == "en")
let pair = StudioPair(source:"en",target:"fr")
precondition(StudioPair.decode(pair.encoded) == pair)
for invalid in ["en|en","en|","|fr","en|fr|de","EN|fr","en|fr\n"] { precondition(StudioPair.decode(invalid) == nil) }
let recent = ["fr","de","it","es","no","ja","ko"].map { StudioPair(source:"en",target:$0) }
precondition(rememberStudioPair(recent,pair:pair).count == 6)
precondition(rememberStudioPair(recent,pair:pair).first == pair)
precondition(rememberStudioPair(recent,pair:pair).filter { $0 == pair }.count == 1)
let current = englishTranslations[0]
let alternatives = translationAlternatives(current, records: englishTranslations + englishTranslations)
precondition(alternatives.map(\.translated) == ["don"])
precondition(bilingualNoteBody(english,current) == "English: gift\nFrench: cadeau\nRecorded sense: present")
let unsensed = WordTranslation(language:"French",code:"fr",translated:"offrande")
let groups = translationSenseGroups(current, records: englishTranslations + [unsensed,unsensed])
precondition(groups.map(\.sense) == ["present","talent",""])
precondition(groups.last?.records == [unsensed])
precondition(translationMatchesQuery(current,query:"PRESENT"))
precondition(!translationMatchesQuery(current,query:"talent"))
let session = ConversationSession(draft:"gift")
let chosen = lookup("en","fr").matches[0]
let sent = acceptConversationTurn(session,candidate:chosen,languages:languages)!
precondition(sent.speaker == 1 && sent.draft.isEmpty && sent.turns.first?.translationId == chosen.translation.id)
var modified = session
modified.second = "de"
precondition(acceptConversationTurn(modified,candidate:chosen,languages:languages) == nil)
modified = session; modified.speaker = 1
precondition(acceptConversationTurn(modified,candidate:chosen,languages:languages) == nil)
modified = session; modified.draft = ""
precondition(acceptConversationTurn(modified,candidate:chosen,languages:languages) == nil)
modified = session; modified.autoAdvance = false
precondition(acceptConversationTurn(modified,candidate:chosen,languages:languages)?.speaker == 0)
modified = session; modified.turns = Array(repeating:sent.turns[0],count:100)
precondition(acceptConversationTurn(modified,candidate:chosen,languages:languages) == nil)
precondition(conversationNote(sent.turns) == "Correspondent 1\nEnglish: gift\nFrench: cadeau\nRecorded sense: present")
print("PASS Swift Translation Studio contract: language ambiguity, exact filters, target variants, sense identity, missing coverage, recent pairs")
'''
with tempfile.TemporaryDirectory(prefix="lexicon-studio-") as tmp:
    work = Path(tmp)
    kt = work / "Test.kt"
    kt.write_text(KT, encoding="utf-8")
    jar = work / "test.jar"
    subprocess.run(["kotlinc", str(KOTLIN), str(kt), "-include-runtime", "-d", str(jar)], check=True)
    subprocess.run(["java", "-jar", str(jar)], check=True)
    swift = work / "main.swift"
    swift.write_text(SW, encoding="utf-8")
    binary = work / "test"
    subprocess.run(["swiftc", str(SWIFT), str(swift), "-o", str(binary)], check=True)
    subprocess.run([str(binary)], check=True)
