import SwiftUI
import UIKit
import UserNotifications
import UniformTypeIdentifiers
import CryptoKit

struct LanguagePairForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @AppStorage("lexora.pair.source") private var savedSource = "en"
    @AppStorage("lexora.pair.sourceName") private var savedSourceName = "English"
    @AppStorage("lexora.pair.target") private var savedTarget = ""
    @AppStorage("lexora.pair.native") private var native = UserDefaults.standard.string(forKey:"lexora.profile.language") ?? "en"
    @AppStorage("lexora.pair.preferredPairs") private var encoded = ""
    let initialSource: String?
    @State private var source = ""
    @State private var target = ""
    @State private var status = ""
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var choices: [StudioLanguage] {
        let installed = vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []
        let all = installed + [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var pairs: [String] { Array(encoded.split(separator:",").map(String.init).prefix(20)) }
    private func name(_ code:String) -> String { choices.first { $0.code == code }?.name ?? code }
    private func valid(_ s:String,_ t:String) -> Bool { s != t && choices.contains { $0.code == s } && choices.contains { $0.code == t } }
    private func readiness(_ code:String) -> String {
        if vm.catalogInfo?.languages.contains(where:{ $0.code == code }) == true { return "Catalog present" }
        if code == "en" || LexiconData.dictionary.contains(where:{ LexiconData.translationsFor($0).contains { $0.code == code } }) { return "Starter records only" }
        return "No local records identified"
    }
    var body: some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .pairedLetters)
            Text("A TABLE OF CORRESPONDENCE").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Keep the languages you return to most often. A saved pair is a preference, not a promise of offline sentence translation.").font(.lexiconLong(16))
            picker("Native language",$native)
            picker("Source",$source)
            Text(readiness(source)).font(.lexiconBody(13))
            picker("Destination",$target)
            Text(readiness(target)).font(.lexiconBody(13))
            Button("Reverse direction") { let previous = source; source = target; target = previous; status = "" }.buttonStyle(.bordered).disabled(!valid(source,target))
            Button("Save as default pair") {
                savedSource = source; savedSourceName = name(source); savedTarget = target
                let key = source + ":" + target
                encoded = ([key] + pairs.filter { $0 != key }).prefix(20).joined(separator:",")
                status = "Default pair saved for new Translation Studio sessions."
            }.buttonStyle(.borderedProminent).disabled(!valid(source,target))
            Text("Preferred directions").font(.lexiconDisplay(22))
            if pairs.isEmpty { Text("No preferred pairs yet.").font(.lexiconLong(15)) }
            ForEach(pairs,id:\.self) { pair in
                let parts = pair.split(separator:":").map(String.init)
                if parts.count == 2 && valid(parts[0],parts[1]) {
                    Text(name(parts[0]) + " → " + name(parts[1])).font(.lexiconDisplay(18))
                    HStack {
                        Button("Choose") { source = parts[0]; target = parts[1]; status = "" }
                        Button("Forget",role:.destructive) { encoded = pairs.filter { $0 != pair }.joined(separator:",") }
                    }
                }
            }
            Text("Installed entries do not guarantee a direct translation for every word or language pair. Native language is recorded independently of the default translation direction.").font(.lexiconLong(14))
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear { source = initialSource ?? savedSource; target = savedTarget }
            .onChange(of:source) { _ in status = "" }
            .onChange(of:target) { _ in status = "" }
    }
    private func picker(_ title:String,_ value:Binding<String>) -> some View {
        Picker(title,selection:value) { Text("Choose").tag(""); ForEach(choices) { item in Text(item.name).tag(item.code) } }.pickerStyle(.menu)
    }
}

struct PhraseExplorerForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var query = ""
    @State private var kind = "All expressions"
    private var p: LexiconPalette { lexiconPalette(scheme) }
    var body: some View {
        let term = query.trimmingCharacters(in:.whitespacesAndNewlines)
        let phrases = LexiconData.idiomsAndPhrases.filter {
            (kind == "All expressions" || $0.kind == kind) &&
            (term.isEmpty || [$0.phrase,$0.kind,$0.meaning,$0.example].contains { $0.localizedCaseInsensitiveContains(term) })
        }
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .reader)
            Text("THE BOOK OF EXPRESSIONS").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Discover the expressions that carry more than their individual words. The current curated collection is English.").font(.lexiconLong(16))
            TextField("Find an expression",text:$query).textFieldStyle(.roundedBorder)
            Picker("Kind",selection:$kind) {
                ForEach(["All expressions"] + Set(LexiconData.idiomsAndPhrases.map(\.kind)).sorted(),id:\.self) { Text($0).tag($0) }
            }.pickerStyle(.menu)
            Text("\(phrases.count) of \(LexiconData.idiomsAndPhrases.count) recorded English expressions").font(.lexiconBody(13))
            if phrases.isEmpty { Text("No matching phrases.").font(.lexiconLong(15)) }
            ForEach(phrases) { phrase in
                Button { vm.openChild(ChildPage(kind:.idiom,key:phrase.id)) } label: {
                    VStack(alignment:.leading,spacing:6) {
                        Text(phrase.phrase).font(.lexiconDisplay(22))
                        Text(phrase.kind + " · English").font(.lexiconBody(12)).foregroundStyle(p.accent)
                        Text(phrase.meaning).font(.lexiconLong(15))
                    }.frame(maxWidth:.infinity,alignment:.leading).padding(14).foregroundStyle(p.foreground)
                    .background(p.card,in:RoundedRectangle(cornerRadius:12))
                    .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
                }.buttonStyle(.plain)
            }
            Text("Difficulty levels and multilingual idiom records are not supplied by the current collection.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
}

struct WordBuilderForm: View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let initial:String
    @State private var prefix = ""
    @State private var base:String
    @State private var suffix = ""
    @State private var submitted = ""
    @State private var query = ""
    init(initial:String) { self.initial = initial; _base = State(initialValue:initial) }
    private var p:LexiconPalette { lexiconPalette(scheme) }
    var body:some View {
        let candidate = [prefix,base,suffix].map { $0.trimmingCharacters(in:.whitespacesAndNewlines) }.joined()
        let matches = submitted.isEmpty ? [] : vm.translationEntries(submitted)
        let roots = LexiconData.morphemeRoots.filter { root in query.isEmpty || ([root.root,root.meaning,root.origin]+root.derivatives).contains { $0.localizedCaseInsensitiveContains(query) } }
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .rootHerbarium)
            Text("THE ROOTS OF WORDS").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Join a prefix, a base and a suffix, then compare the resulting spelling with recorded dictionary entries. Spelling alone does not establish grammatical validity or historical origin.").font(.lexiconLong(16))
            TextField("Prefix",text:$prefix).textFieldStyle(.roundedBorder).onChange(of:prefix) { value in prefix = String(value.prefix(40)); submitted = "" }
            TextField("Base word",text:$base).textFieldStyle(.roundedBorder).onChange(of:base) { value in base = String(value.prefix(80)); submitted = "" }
            TextField("Suffix",text:$suffix).textFieldStyle(.roundedBorder).onChange(of:suffix) { value in suffix = String(value.prefix(40)); submitted = "" }
            Text(candidate.isEmpty ? "Your spelling" : candidate).font(.lexiconDisplay(28))
            Button("Check spelling in dictionary") { submitted = candidate }.buttonStyle(.borderedProminent).disabled(base.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            Button("Restore starting word") { prefix = ""; suffix = ""; base = initial; submitted = "" }
            if !submitted.isEmpty && matches.isEmpty { Text("No matching offline entry. This is not proof that the spelling is invalid.").font(.lexiconLong(15)) }
            ForEach(Array(matches.prefix(20))) { entry in
                Text(entry.word + " · " + entry.language).font(.lexiconDisplay(20))
                ForEach(Array(entry.definitions.prefix(2).enumerated()),id:\.offset) { _,definition in Text(definition).font(.lexiconLong(15)) }
                Button("Open dictionary entry") { vm.openWord(entry) }.buttonStyle(.bordered)
            }
            Text("The root notebook").font(.lexiconDisplay(24))
            Text("A small curated collection of historical roots, not an automatic morpheme analysis.").font(.lexiconLong(15))
            TextField("Find a root or derivative",text:$query).textFieldStyle(.roundedBorder)
            if roots.isEmpty { Text("No recorded roots match.").font(.lexiconLong(15)) }
            ForEach(roots,id:\.root) { root in
                VStack(alignment:.leading,spacing:6) {
                    Text(root.root).font(.lexiconDisplay(24)).foregroundStyle(p.accent)
                    Text(root.meaning + " · " + root.origin).font(.lexiconLong(16))
                    ForEach(root.derivatives,id:\.self) { term in
                        Button(term + " · check dictionary") { base = term; prefix = ""; suffix = ""; submitted = term }
                    }
                }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
                    .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
            }
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
}

// Word-level self-reported recall, separate from legacy ordered list progress.
struct RecallRecord: Codable {
    var attempts:Int
    var recalled:Int
    var interval:Int
    var due:Date
    var last:Date
}
private let recallBackupLimit = 4 * 1024 * 1024
private let recallRecordLimit = 10000
private struct PortableRecall: Codable {
    let id:String
    let attempts:Int
    let recalled:Int
    let interval:Int
    let due:Int64
    let last:Int64
    var valid:Bool {
        !id.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty && id.utf16.count<=512 && !id.contains("\u{0}") &&
        (1...1000000).contains(attempts) && (0...attempts).contains(recalled) && (0...90).contains(interval) &&
        (1...253402300799999).contains(last) && due>=last && due<=253402300799999 && due-last<=90*86400000
    }
    var record:RecallRecord {
        RecallRecord(attempts:attempts,recalled:recalled,interval:interval,due:Date(timeIntervalSince1970:Double(due)/1000),
            last:Date(timeIntervalSince1970:Double(last)/1000))
    }
}
private struct RecallArchive:Codable {
    let format:String
    let version:Int
    let records:[PortableRecall]
    var valid:Bool {
        format=="lexora-recall" && version==1 && (1...recallRecordLimit).contains(records.count) &&
        records.allSatisfy(\.valid) && Set(records.map(\.id)).count==records.count
    }
    static func decode(_ data:Data)throws->RecallArchive {
        guard (1...recallBackupLimit).contains(data.count),let value=try? JSONDecoder().decode(Self.self,from:data),value.valid else {
            throw CocoaError(.fileReadCorruptFile)
        }
        return value
    }
}
enum RecallJournal {
    private static func key(_ id:String) -> String { "lexora.recall.word." + id }
    static func record(_ id:String) -> RecallRecord? {
        guard let data = UserDefaults.standard.data(forKey:key(id)),
              let row = try? JSONDecoder().decode(RecallRecord.self,from:data),
              row.attempts > 0, (0...row.attempts).contains(row.recalled), (0...90).contains(row.interval) else { return nil }
        return row
    }
    private static let wordPrefix = "lexora.recall.word."
    static func backupCount()->Int { UserDefaults.standard.dictionaryRepresentation().keys.filter { $0.hasPrefix(wordPrefix) }.count }
    static func backupBytes()throws->Data {
        let ids=UserDefaults.standard.dictionaryRepresentation().keys.filter { $0.hasPrefix(wordPrefix) }.sorted().map { String($0.dropFirst(wordPrefix.count)) }
        guard (1...recallRecordLimit).contains(ids.count) else {throw CocoaError(.fileWriteUnknown)}
        let records=try ids.map { id -> PortableRecall in
            guard let row=record(id) else {throw CocoaError(.fileReadCorruptFile)}
            func millis(_ date:Date)throws->Int64 {
                let value=(date.timeIntervalSince1970*1000).rounded()
                guard value.isFinite,value>=1,value<=253402300799999 else {throw CocoaError(.fileReadCorruptFile)}
                return Int64(value)
            }
            return try PortableRecall(id:id,attempts:row.attempts,recalled:row.recalled,interval:row.interval,due:millis(row.due),last:millis(row.last))
        }
        let archive=RecallArchive(format:"lexora-recall",version:1,records:records)
        guard archive.valid else {throw CocoaError(.fileReadCorruptFile)}
        let data=try JSONEncoder().encode(archive)
        guard data.count<=recallBackupLimit else {throw CocoaError(.fileWriteUnknown)}
        return data
    }
    static func previewBackup(_ data:Data)throws->(Int,Int) {
        let rows=try RecallArchive.decode(data).records
        return (rows.count,rows.filter { UserDefaults.standard.object(forKey:key($0.id))==nil }.count)
    }
    static func restoreBackup(_ data:Data)throws->Int {
        let rows=try RecallArchive.decode(data).records.filter { UserDefaults.standard.object(forKey:key($0.id))==nil }
        guard backupCount()+rows.count<=recallRecordLimit else {throw CocoaError(.fileWriteUnknown)}
        // Encode every record before writing; do not replace any existing keys.
        let encoded=try rows.map { (key($0.id),try JSONEncoder().encode($0.record)) }
        encoded.forEach { UserDefaults.standard.set($0.1,forKey:$0.0) }
        return encoded.count
    }
    private static let activityKey = "lexora.recall.activity"
    private static func dayKey(_ offset:Int) -> String {
        let date = Calendar.current.date(byAdding:.day,value:offset,to:Date()) ?? Date()
        let formatter = DateFormatter(); formatter.locale = Locale(identifier:"en_US_POSIX"); formatter.calendar = Calendar(identifier:.gregorian); formatter.dateFormat = "yyyy-MM-dd"
        return formatter.string(from:date)
    }
    private static func recordActivity(rating:Int) {
        let defaults = UserDefaults.standard, today = dayKey(0), cutoff = dayKey(-29)
        var history = (defaults.dictionary(forKey:activityKey) as? [String:[Int]] ?? [:]).filter { $0.key >= cutoff }
        let row = history[today] ?? []
        history[today] = [min(999999,max(0,row.first ?? 0))+1,min(999999,max(0,row.dropFirst().first ?? 0))+(rating == 2 ? 1 : 0)]
        defaults.set(history,forKey:activityKey)
    }
    static func activity(_ offset:Int) -> (String,Int,Int) {
        let day = dayKey(offset)
        let row = (UserDefaults.standard.dictionary(forKey:activityKey) as? [String:[Int]])?[day] ?? []
        let attempts = max(0,row.first ?? 0)
        return (day,attempts,min(attempts,max(0,row.dropFirst().first ?? 0)))
    }
    static func due(_ id:String,now:Date = Date()) -> Bool { record(id).map { $0.due <= now } ?? true }
    static func rate(_ id:String,_ rating:Int) -> Bool {
        guard (0...2).contains(rating) else { return false }
        let prior = record(id), now = Date()
        let previous = prior?.interval ?? 0
        let interval = rating == 0 ? 0 : rating == 1 ? 1 : previous < 1 ? 3 : min(90,previous*2)
        let attempts = min(999999,prior?.attempts ?? 0)+1
        let recalled = min(attempts,min(999999,prior?.recalled ?? 0)+(rating == 2 ? 1 : 0))
        let row = RecallRecord(attempts:attempts,recalled:recalled,
            interval:interval,due:now.addingTimeInterval(rating == 0 ? 600 : Double(interval)*86400),last:now)
        guard let data = try? JSONEncoder().encode(row) else { return false }
        UserDefaults.standard.set(data,forKey:key(id))
        recordActivity(rating:rating)
        return true
    }
}
struct PronunciationPlaybackControls: View {
    @EnvironmentObject private var vm:LexiconViewModel
    let word:WordEntry
    @State private var selectedVoice = ""
    @State private var repeatCount = 1
    @State private var voices:[(id:String,label:String)] = []
    var body:some View {
        VStack(alignment:.leading,spacing:10) {
            Text("Device voice").font(.lexiconDisplay(20))
            Picker("Device voice",selection:$selectedVoice) {
                Text("Automatic voice").tag("")
                ForEach(voices,id:\.id) { voice in Text(voice.label).tag(voice.id) }
            }.pickerStyle(.menu)
            if voices.isEmpty { Text("No matching device voice is listed. Refresh after installing a voice.").font(.lexiconLong(14)) }
            Button("Refresh device voices") { refresh() }
            Picker("Repeat playback",selection:$repeatCount) {
                ForEach(1...3,id:\.self) { count in Text("\(count)×").tag(count) }
            }.pickerStyle(.segmented)
            Button("Listen") { play(false) }.buttonStyle(.borderedProminent)
            Button("Listen slowly") { play(true) }.buttonStyle(.bordered)
            Button("Stop audio") { vm.stopPronunciation() }
        }.onAppear { refresh() }
    }
    private func refresh() {
        voices = vm.pronunciationVoiceLabels(word.language)
        if !voices.contains(where: { $0.id == selectedVoice }) { selectedVoice = "" }
    }
    private func play(_ slow:Bool) {
        vm.pronounce(word.word,language:word.language,slow:slow,repetitions:repeatCount,voiceId:selectedVoice.isEmpty ? nil : selectedVoice)
    }
}

struct RecallLeaf: View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let entry:WordEntry
    var practiceWords:[WordEntry] = []
    let onRating:(Int)->Bool
    @State private var revealed = false
    @State private var error = false
    @State private var mode = "Meaning"
    @State private var answer = ""
    @State private var selected = ""
    private var correct:String { entry.definitions.first ?? "" }
    private var choices:[String] {
        var seen = Set<String>()
        let other = practiceWords.filter { $0.id != entry.id && $0.language == entry.language && $0.word != entry.word }
            .compactMap { $0.definitions.first }.filter { !$0.isEmpty && $0 != correct && seen.insert($0).inserted }
        return (Array(other.prefix(3)) + [correct]).sorted { lhs,rhs in
            func score(_ value:String) -> UInt64 {
                (entry.id + value).utf8.reduce(UInt64(14695981039346656037)) { ($0 ^ UInt64($1)) &* 1099511628211 }
            }
            return score(lhs) < score(rhs)
        }
    }
    private var recognition:Bool { !correct.isEmpty && choices.count >= 3 }
    private var activeMode:String { mode == "Recognition" && !recognition ? "Meaning" : mode }
    private func reset() { revealed = false; error = false; answer = ""; selected = "" }
    var body:some View {
        let p = lexiconPalette(scheme)
        VStack(alignment:.leading,spacing:10) {
            TranslationWorkshopArtwork(motif: .memoryLeaf)
            Text("A LEAF FOR REMEMBRANCE").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            if !practiceWords.isEmpty {
                ForEach(["Meaning","Spelling","Recognition"],id:\.self) { option in
                    Button((activeMode == option ? "✓ " : "") + option) { mode = option; reset() }.buttonStyle(.bordered).disabled(option == "Recognition" && !recognition)
                }
                if !recognition { Text("Recognition needs at least two other distinct recorded meanings in this language.").font(.lexiconLong(14)) }
            }
            if activeMode != "Spelling" || revealed { Text(entry.word).font(.lexiconDisplay(34)) }
            Text(entry.language + " · " + entry.partOfSpeechLabel).font(.lexiconLong(15))
            Button("Listen") { vm.pronounce(entry.word,language:entry.language) }
            if !revealed {
                if activeMode == "Spelling" {
                    Text("Listen, then type the word exactly, including its accents.").font(.lexiconLong(16))
                    TextField("Your spelling",text:$answer).autocorrectionDisabled().textInputAutocapitalization(.never).textFieldStyle(.roundedBorder)
                    Button("Check spelling") { revealed = true }.buttonStyle(.borderedProminent).disabled(answer.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
                    Button("Reveal spelling") { revealed = true }
                } else if activeMode == "Recognition" {
                    Text("Choose the recorded meaning of this word.").font(.lexiconLong(16))
                    ForEach(choices,id:\.self) { choice in
                        Button(choice) { selected = choice; revealed = true }.buttonStyle(.bordered)
                    }
                } else {
                    Text("Recall its meaning in your own words before turning the leaf.").font(.lexiconLong(16))
                    Button("Reveal meaning") { revealed = true }.buttonStyle(.borderedProminent)
                }
            } else {
                if activeMode == "Spelling" {
                    let trimmed = answer.trimmingCharacters(in:.whitespacesAndNewlines)
                    Text(trimmed.isEmpty ? "Spelling revealed." : trimmed.precomposedStringWithCanonicalMapping == entry.word.precomposedStringWithCanonicalMapping ? "Exact spelling." : "Your spelling: " + trimmed + " · Recorded spelling: " + entry.word).font(.lexiconLong(15))
                }
                if activeMode == "Recognition" {
                    Text(selected == correct ? "Matches the recorded definition." : "Your choice: " + selected + " · Recorded meaning: " + correct).font(.lexiconLong(15))
                }
                if entry.definitions.isEmpty { Text("No definition recorded for this entry.").font(.lexiconLong(15)) }
                ForEach(Array(entry.definitions.enumerated()),id:\.offset) { _,definition in Text(definition).font(.lexiconLong(18)) }
                ForEach(Array(entry.examples.prefix(2).enumerated()),id:\.offset) { _,example in Text(example).font(.lexiconLong(16)) }
                let equivalents = vm.translationsFor(entry).prefix(8)
                if !equivalents.isEmpty {
                    Text("Recorded equivalents").font(.lexiconDisplay(19)).foregroundStyle(p.accent)
                    ForEach(Array(equivalents)) { item in Text(item.language + " · " + item.translated).font(.lexiconLong(15)) }
                }
                Text("How well did you remember it?").font(.lexiconLong(16))
                ratingButton("Not yet · revisit in 10 minutes",0)
                ratingButton("With effort · tomorrow",1)
                ratingButton("I remembered · a longer interval",2)
                if error { Text("Review could not be saved. Your place is unchanged.").font(.lexiconLong(14)) }
            }
        }.padding(16).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1)).foregroundStyle(p.foreground).tint(p.primary)
            .onDisappear { vm.stopPronunciation() }
    }
    private func ratingButton(_ label:String,_ rating:Int) -> some View {
        Button(label) { if onRating(rating) { reset() } else { error = true } }
            .buttonStyle(.bordered).disabled(entry.definitions.isEmpty)
    }
}
struct FirstPracticeLeaf: View {
    @EnvironmentObject private var vm:LexiconViewModel
    let list:StudyListItem
    let entry:WordEntry
    var body:some View {
        VStack(alignment:.leading,spacing:10) {
            Text("Leaf \(list.completedWords+1) of \(list.wordIds.count)").font(.lexiconBody(13))
            RecallLeaf(entry:entry) { rating in
                guard let current = vm.studyLists.first(where:{ $0.id == list.id }),current.completedWords == list.completedWords,
                      current.wordIds.indices.contains(current.completedWords),current.wordIds[current.completedWords] == entry.id,
                      RecallJournal.rate(entry.id,rating) else { return false }
                if rating == 2 { vm.advanceStudyList(list.id) }; return true
            }.id(entry.id)
            Text("Only a remembered word advances the original ordered study list. Other ratings schedule a return; you may revisit it later in Review Session.").font(.lexiconLong(14))
            Button("Review Session") { vm.openChild(ChildPage(kind:.practice,key:list.id,index:1)) }.buttonStyle(.bordered)
        }
    }
}

struct ReviewStudyList: View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let listId:String
    let ids:[String]
    let dueOnly:Bool
    var preferredCode:String? = nil
    var acrossVolumes = false
    @State private var beyondGoal = false
    @State private var discard = false
    @State private var queue:[String] = []
    @State private var started = false
    @State private var restored = false
    @State private var completed = 0
    @State private var remembered = 0
    @State private var status = ""
    @State private var filterDue = false
    @State private var now = Date()
    private var p:LexiconPalette { lexiconPalette(scheme) }
    private var key:String { (acrossVolumes ? "lexora.learning.session.all-volumes." : "lexora.learning.session." + listId + ".") + String(dueOnly) + (preferredCode.map { "." + $0 } ?? "") }
    private var available:[String] {
        var seen = Set<String>()
        return ids.filter { id in
            seen.insert(id).inserted && vm.resolveWord(id).map { entry in
                !entry.definitions.isEmpty && (preferredCode == nil || learningLanguageCode(entry.language,installed:vm.catalogInfo?.languages.map { ($0.code,$0.name) } ?? []) == preferredCode)
            } == true
        }
    }
    private var eligible:[String] {
        let rows = available.enumerated().compactMap { index,id -> (String,Date,Int)? in
            let due = RecallJournal.record(id)?.due ?? .distantPast
            return !filterDue || due <= now ? (id,due,index) : nil
        }
        return rows.sorted { $0.1 == $1.1 ? $0.2 < $1.2 : $0.1 < $1.1 }.map { $0.0 }
    }
    var body:some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .hourglass)
            Text("THE QUIET REVIEW DESK").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            if vm.catalogLoading && queue.isEmpty { ProgressView("Checking dictionary resources…") }
            if !started {
                Text("Return to words whose meanings you wish to keep. The review uses your own confidence ratings, not a timed examination.").font(.lexiconLong(16))
                Toggle("Only words due for review",isOn:$filterDue)
                Text("\(eligible.count) available · \(Set(ids).count-available.count) outside scope, unavailable or without definitions").font(.lexiconLong(15))
                let goal = min(50,max(1,vm.todayGoalWords))
                let day = Calendar.current.startOfDay(for:now)
                let reviewed = available.filter { id in RecallJournal.record(id).map { $0.last >= day && $0.last <= now } ?? false }.count
                let limit = acrossVolumes && !beyondGoal ? max(0,goal-reviewed) : goal
                if acrossVolumes {
                    Text("Across all study volumes · each word appears once. \(reviewed) distinct words reviewed today of \(goal).").font(.lexiconLong(15))
                    Toggle("Continue beyond today’s target",isOn:$beyondGoal)
                }
                Button("Begin up to \(min(limit,eligible.count)) leaves") {
                    save(Array(eligible.prefix(limit))); started = true; completed = 0; remembered = 0; status = ""
                }.buttonStyle(.borderedProminent).disabled(eligible.isEmpty || limit == 0 || vm.catalogLoading)
                Button("Refresh due words") { now = Date() }
            } else if queue.isEmpty {
                Text("The desk is quiet again").font(.lexiconDisplay(25))
                Text(completed > 0 ? "\(completed) reviewed in this visit · \(remembered) remembered" : "No remaining leaves in this session.").font(.lexiconLong(16))
                Text("Your recorded ratings are kept for future review. A remembered rating is not a mastery certificate.").font(.lexiconLong(14))
                Button("Choose another review") { started = false; now = Date() }.buttonStyle(.borderedProminent)
            } else if let id = queue.first {
                Text("\(queue.count) leaves remaining in this visit").font(.lexiconBody(13)).foregroundStyle(p.accent)
                if acrossVolumes {
                    let volumes = vm.studyLists.filter { $0.wordIds.contains(id) }.map(\.title)
                    if !volumes.isEmpty { Text("From: " + volumes.prefix(3).joined(separator:" · ") + (volumes.count > 3 ? " · and \(volumes.count-3) more" : "")).font(.lexiconLong(14)) }
                }
                if let entry = vm.resolveWord(id), !entry.definitions.isEmpty {
                    RecallLeaf(entry:entry,practiceWords:Array(available.prefix(100)).compactMap { vm.resolveWord($0) }) { rating in
                        guard queue.first == id, RecallJournal.rate(id,rating) else { return false }
                        save(Array(queue.dropFirst())); completed += 1; now = Date(); if rating == 2 { remembered += 1 }; return true
                    }.id(id)
                } else { Text("This entry is not currently available for recall.").font(.lexiconLong(15)) }
                Button("Leave this word for another visit") { save(Array(queue.dropFirst())) }
                if discard {
                    Text("Discard only the remaining queue? Previously recorded ratings are retained.").font(.lexiconLong(15))
                    Button("Discard remaining queue",role:.destructive) { save([]);started = false;discard = false;now = Date() }
                    Button("Keep reviewing") { discard = false }
                } else { Button("Start a different review") { discard = true } }
                Button("Close the desk and resume later") { vm.navigateBack() }
                Text("The remaining queue is saved on this device. Review does not change the older ordered-list completion counter.").font(.lexiconLong(14))
            }
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                guard !restored else { return }
                var seen = Set<String>()
                queue = Array((UserDefaults.standard.stringArray(forKey:key) ?? []).filter { ids.contains($0) && seen.insert($0).inserted }.prefix(50))
                started = !queue.isEmpty; filterDue = dueOnly; restored = true
            }
    }
    private func save(_ next:[String]) { UserDefaults.standard.set(next,forKey:key); queue = next }
}

private func learningLanguageCode(_ name:String,installed:[(String,String)]) -> String? {
    (installed + [("en","English")] + LexiconData.thirtySixLanguages.map { ($0.1,$0.0) }).first { $0.1.caseInsensitiveCompare(name) == .orderedSame }?.0
}

struct LearningTools: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @AppStorage("lexora.learning.preferredLanguage") private var preferred = ""
    @AppStorage("lexora.learning.practiceDays") private var days = "Mon,Tue,Wed,Thu,Fri,Sat,Sun"
    @State private var scheduleStatus = ""
    @State private var now = Date()
    let mode: Int
    private var p:LexiconPalette { lexiconPalette(scheme) }
    private var languages:[StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) + [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>(); return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }

    var body: some View {
        let daily = min(max(vm.todayGoalWords, 1), 50)
        VStack(alignment: .leading, spacing: 12) {
            if mode == 1 {
                TranslationWorkshopArtwork(motif: .seasonsCalendar)
                Text("A PACE OF YOUR OWN").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
                Text("A little learning, often").font(.lexiconDisplay(26))
                Text("Choose a gentle daily target. This also sets the maximum number of leaves offered in a new review session.").font(.lexiconLong(16))
                Stepper("\(daily) words per day",value:Binding(get:{ vm.todayGoalWords },set:{ vm.setDailyStudyGoal($0) }),in:1...50)
                Picker("Preferred study language",selection:$preferred) {
                    Text("All languages").tag("")
                    ForEach(languages) { item in Text(item.name).tag(item.code) }
                }.pickerStyle(.menu)
                Text("Days at the desk").font(.lexiconDisplay(22))
                ForEach(["Mon","Tue","Wed","Thu","Fri","Sat","Sun"],id:\.self) { day in
                    Toggle(day,isOn:Binding(get:{ days.split(separator:",").contains(Substring(day)) },set:{ selected in
                        var values = Set(days.split(separator:",").map(String.init))
                        if selected { values.insert(day) } else { values.remove(day) }
                        days = ["Mon","Tue","Wed","Thu","Fri","Sat","Sun"].filter { values.contains($0) }.joined(separator:",")
                        Task { scheduleStatus = await StudyReminderSchedule.refresh() ? "" : "Study reminders could not be rescheduled. Open Notifications & Reminders to retry." }
                    }))
                }
                Text("Chosen days guide your personal study plan; they do not prevent study on other days.").font(.lexiconLong(14))
                Button("Notifications & Reminders") { vm.openChild(ChildPage(kind:.settings,index:6)) }
                Text("Optional study reminders follow these selected days. Selecting no days pauses them.").font(.lexiconLong(14))
                if !scheduleStatus.isEmpty { Text(scheduleStatus).font(.lexiconLong(14)) }
                Button("Personal Study Plan") { vm.openChild(ChildPage(kind:.studyList,index:3)) }.buttonStyle(.bordered)
            } else if mode == 2 {
                progressJournal
            } else {
                studyPlan
            }
        }
    }
    private var studyPlan:some View {
        let installed = vm.catalogInfo?.languages.map { ($0.code,$0.name) } ?? []
        let all = Set(vm.studyLists.flatMap(\.wordIds)).compactMap { vm.resolveWord($0) }
        let eligible = all.filter { !$0.definitions.isEmpty && (preferred.isEmpty || learningLanguageCode($0.language,installed:installed) == preferred) }
        let dueIds = Set(eligible.filter { RecallJournal.due($0.id,now:now) }.map(\.id))
        let todayStart = Calendar.current.startOfDay(for:now)
        let reviewedToday = eligible.filter { entry in RecallJournal.record(entry.id).map { $0.last >= todayStart && $0.last <= now } ?? false }.count
        let remainingGoal = max(0,vm.todayGoalWords-reviewedToday)
        let weekdays = ["Sun","Mon","Tue","Wed","Thu","Fri","Sat"]
        let chosen = Set(days.split(separator:",").map(String.init))
        let nextDay = (0...6).first { offset in
            guard let date = Calendar.current.date(byAdding:.day,value:offset,to:now) else { return false }
            return chosen.contains(weekdays[Calendar.current.component(.weekday,from:date)-1])
        }
        let ranked = vm.studyLists.map { ($0,Set($0.wordIds).intersection(dueIds).count) }.sorted { $0.1 > $1.1 }
        let upcoming = eligible.compactMap { RecallJournal.record($0.id)?.due }.filter { $0 > now }.min()
        return VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .seasonsCalendar)
            Text("A PAGE FOR EVERY SEASON").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Your next quiet hour").font(.lexiconDisplay(26))
            Text("Study language: " + (languages.first { $0.code == preferred }?.name ?? "All languages")).font(.lexiconLong(16))
            if let nextDay {
                Text(nextDay == 0 ? "Today is one of your chosen study days." : "Next planned study day is in \(nextDay) \(nextDay == 1 ? "day" : "days").").font(.lexiconLong(15))
            } else { Text("No regular study days chosen.").font(.lexiconLong(15)) }
            Text("\(reviewedToday) distinct words reviewed today · target \(vm.todayGoalWords)").font(.lexiconLong(16))
            ProgressView(value:Double(min(reviewedToday,vm.todayGoalWords)),total:Double(max(1,vm.todayGoalWords))).tint(p.accent)
            Text("\(dueIds.count) words due or awaiting first review. Suggested next visit: \(min(remainingGoal,dueIds.count)) words.").font(.lexiconLong(16))
            if remainingGoal == 0 { Text("Your chosen target has been met. You may stop or continue without pressure.").font(.lexiconLong(15)) }
            Button("Daily Review Desk") { vm.openChild(ChildPage(kind:.practice,index:3,sourceCode:preferred.isEmpty ? nil : preferred)) }.buttonStyle(.borderedProminent).disabled(eligible.isEmpty)
            Text("Return to a study volume").font(.lexiconDisplay(22))
            if ranked.allSatisfy({ $0.1 == 0 }) { Text("No matching words are due. Return later or explore your study lists.").font(.lexiconLong(15)) }
            ForEach(Array(ranked.enumerated()),id:\.offset) { _,row in
                if row.1 > 0 {
                    Text(row.0.title + " · \(row.1) due").font(.lexiconDisplay(18))
                    Button("Review Session") { vm.openChild(ChildPage(kind:.practice,key:row.0.id,index:2,sourceCode:preferred.isEmpty ? nil : preferred)) }.buttonStyle(.bordered)
                }
            }
            if let upcoming { Text("Next scheduled review: " + upcoming.formatted(date:.abbreviated,time:.shortened)).font(.lexiconLong(15)) }
            Text("A word shared by multiple volumes is counted once in your daily target. Volume counts may overlap. Review intervals are suggestions, not deadlines.").font(.lexiconLong(14))
            Button("Refresh today's plan") { now = Date() }
            Button("Learning Goals") { vm.openChild(ChildPage(kind:.studyList,index:1)) }.buttonStyle(.bordered)
            Button("Learning Progress") { vm.openChild(ChildPage(kind:.studyList,index:2)) }.buttonStyle(.bordered)
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear { now = Date() }
    }
    private var progressJournal:some View {
        let ids = Set(vm.studyLists.flatMap(\.wordIds))
        let words = ids.compactMap { vm.resolveWord($0) }
        let records = words.compactMap { RecallJournal.record($0.id) }
        let attempts = records.reduce(Int64(0)) { $0 + Int64($1.attempts) }
        let recalled = records.reduce(Int64(0)) { $0 + Int64($1.recalled) }
        let due = words.filter { !$0.definitions.isEmpty && RecallJournal.due($0.id) }.count
        let history = (-6...0).map { RecallJournal.activity($0) }
        let maximum = max(1,history.map { $0.1 }.max() ?? 0)
        let groups = Dictionary(grouping:words,by:{ $0.language })
        return VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .gardenGrowth)
            Text("THE GARDEN OF REMEMBRANCE").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("What has taken root").font(.lexiconDisplay(26))
            Text("\(records.count) distinct words reviewed · \(due) due or not yet reviewed").font(.lexiconLong(16))
            Text("\(words.count) available dictionary entries · \(ids.count-words.count) unavailable").font(.lexiconLong(15))
            Text("\(records.filter { $0.interval >= 7 }.count) words on intervals of a week or longer").font(.lexiconLong(15))
            if attempts > 0 {
                Text("Remembered ratings").font(.lexiconDisplay(20))
                ProgressView(value:Double(recalled),total:Double(attempts)).tint(p.accent)
                Text("\(recalled) of \(attempts) self-assessed attempts").font(.lexiconLong(15))
            } else { Text("No recall ratings recorded for current lists yet.").font(.lexiconLong(15)) }
            Text("The last seven days").font(.lexiconDisplay(22))
            ForEach(Array(history.enumerated()),id:\.offset) { _,row in
                Text("\(row.0) · \(row.1) reviews · \(row.2) remembered").font(.lexiconLong(15))
                ProgressView(value:Double(row.1),total:Double(maximum)).tint(p.accent)
            }
            Text("History counts actual recorded review attempts across all lists, including repeats. Retains 30 days; earlier history is not reconstructed.").font(.lexiconLong(14))
            Text("By language").font(.lexiconDisplay(22))
            ForEach(groups.keys.sorted(),id:\.self) { language in
                let entries = groups[language] ?? []
                let rated = entries.filter { RecallJournal.record($0.id) != nil }.count
                Text("\(language) · \(rated) of \(entries.count) reviewed").font(.lexiconLong(15))
                ProgressView(value:Double(rated),total:Double(max(1,entries.count))).tint(p.accent)
            }
            Text("Your study volumes").font(.lexiconDisplay(22))
            ForEach(vm.studyLists) { list in
                Text("\(list.title) · \(min(max(0,list.completedWords),list.wordIds.count)) of \(list.wordIds.count) marked learned").font(.lexiconLong(16))
                Button("Open volume") { vm.openChild(ChildPage(kind:.studyList,key:list.id)) }
            }
            Text("Recall ratings and the older ordered list counter describe different things. Neither measures permanent mastery.").font(.lexiconLong(14))
            Button("Personal Study Plan") { vm.openChild(ChildPage(kind:.studyList,index:3)) }.buttonStyle(.bordered)
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
}

struct PersonalCollections: View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let page:ChildPage
    @State private var shelves = Shelf.load()
    @State private var title = ""
    @State private var description = ""
    @State private var category = "Personal"
    @State private var language = ""
    @State private var cover = "Sage"
    @State private var chosen:[String] = []
    @State private var phrases:[String] = []
    @State private var notes:[String] = []
    @State private var query = ""
    @State private var section = "Words"
    @State private var sort = "Alphabetical"
    @State private var status = ""
    @State private var deleting = false
    @State private var initialized = false
    fileprivate struct Shelf:Codable,Identifiable {
        let id:String
        let title:String
        let description:String
        let words:[String]
        var phrases:[String]?
        var notes:[String]?
        var category:String?
        var language:String?
        var cover:String?
        static let key = "lexora.personal-shelves"
        var validForBackup:Bool {
            func ids(_ values:[String],limit:Int)->Bool {
                values.count<=5000 && Set(values).count==values.count && values.allSatisfy{
                    !$0.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty && $0.utf16.count<=limit && !$0.contains("\u{0}")
                }
            }
            return UUID(uuidString:id) != nil && !title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty &&
                title.utf16.count<=400 && description.utf16.count<=2000 && ["Personal","Literature","Study","Travel","Writing"].contains(category ?? "Personal") &&
                (language ?? "").utf16.count<=40 && ["Sage","Leather","Midnight"].contains(cover ?? "Sage") &&
                ids(words,limit:512) && ids(phrases ?? [],limit:512) && ids(notes ?? [],limit:1024)
        }
        static func checkedLoad()throws->[Self] {
            guard let data=UserDefaults.standard.data(forKey:key) else{return []}
            guard data.count<=shelfBackupBytes,let items=try? JSONDecoder().decode([Self].self,from:data),
                items.count<=100,items.allSatisfy(\.validForBackup),Set(items.map(\.id)).count==items.count else {throw CocoaError(.fileReadCorruptFile)}
            return items
        }
        static func save(_ rows:[Self])->Bool {
            guard (try? checkedLoad()) != nil,rows.count<=100,rows.allSatisfy(\.validForBackup),
                Set(rows.map(\.id)).count==rows.count,let data=try? JSONEncoder().encode(rows),data.count<=shelfBackupBytes else{return false}
            UserDefaults.standard.set(data,forKey:key)
            return true
        }
        static func load()->[Self] { (try? checkedLoad()) ?? [] }
    }
    private var p:LexiconPalette { lexiconPalette(scheme) }
    private var languages:[StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var shelf:Shelf? { shelves.first { $0.id == page.key } }
    private func matches(_ values:String...)->Bool {
        let needle = query.trimmingCharacters(in:.whitespacesAndNewlines)
        return needle.isEmpty || values.contains { $0.localizedCaseInsensitiveContains(needle) }
    }
    private func name(_ code:String)->String { languages.first { $0.code == code }?.name ?? (code.isEmpty ? "Any language" : code) }
    private func ordered<T>(_ values:[T],_ name:(T)->String)->[T] {
        if sort == "Alphabetical" { return values.sorted { name($0).localizedStandardCompare(name($1)) == .orderedAscending } }
        if sort == "Reverse alphabetical" { return values.sorted { name($0).localizedStandardCompare(name($1)) == .orderedDescending } }
        return values
    }
    private func persist(_ next:[Shelf])->Bool {
        guard Shelf.save(next) else { status = "Unable to save the shelf. Check collection size or storage integrity."; return false }
        shelves = next; return true
    }
    private func open(_ item:Shelf,index:Int) { vm.openChild(ChildPage(kind:.collection,key:item.id,index:index)) }
    var body:some View {
        VStack(alignment:.leading,spacing:12) {
            if page.index == 4 { destinationChooser }
            else if page.index == 1 { bookcase }
            else if page.index == 2 {
                if !page.key.isEmpty && shelf == nil { Text("This volume no longer exists.") }
                else { bindingForm }
            } else if let shelf { detail(shelf) }
            else { Text("This collection is unavailable.") }
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                shelves = Shelf.load()
                guard !initialized else { return }
                if page.index == 2,let shelf {
                    title = shelf.title; description = shelf.description; category = shelf.category ?? "Personal"
                    language = shelf.language ?? ""; cover = shelf.cover ?? "Sage"
                    chosen = shelf.words; phrases = shelf.phrases ?? []; notes = shelf.notes ?? []
                }
                initialized = true
            }
    }
    private func volume(_ item:Shelf)->some View {
        HStack(alignment:.center,spacing:12) {
            RoundedRectangle(cornerRadius:3).fill(item.cover == "Leather" ? Color(red:0.55,green:0.39,blue:0.30) : item.cover == "Midnight" ? Color(red:0.20,green:0.29,blue:0.37) : Color(red:0.40,green:0.49,blue:0.35)).frame(width:9,height:72)
            VStack(alignment:.leading,spacing:4) {
                Text(item.title).font(.lexiconDisplay(25))
                Text((item.category ?? "Personal")+" · "+name(item.language ?? "")).font(.lexiconBody(12)).foregroundStyle(p.accent)
                Text("\(item.words.count) words · \(item.phrases?.count ?? 0) phrases · \(item.notes?.count ?? 0) notes").font(.lexiconLong(15))
            }
            Spacer(minLength:0)
        }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:10))
            .overlay(RoundedRectangle(cornerRadius:10).stroke(p.border,lineWidth:1))
    }
    private var destinationLabel: String? {
        switch page.shareKind {
        case "word": return vm.resolveWord(page.key)?.word
        case "phrase": return LexiconData.idiomsAndPhrases.first { $0.id == page.key }?.phrase
        case "note": return vm.notes.first { $0.id == page.key }?.title
        default: return nil
        }
    }
    private func containsDestination(_ item:Shelf) -> Bool {
        switch page.shareKind {
        case "word": return item.words.contains(page.key)
        case "phrase": return (item.phrases ?? []).contains(page.key)
        case "note": return (item.notes ?? []).contains(page.key)
        default: return false
        }
    }
    private func addingDestination(_ item:Shelf) -> Shelf {
        guard !containsDestination(item) else { return item }
        switch page.shareKind {
        case "word":
            return Shelf(id:item.id,title:item.title,description:item.description,words:item.words+[page.key],
                         phrases:item.phrases,notes:item.notes,category:item.category,language:item.language,cover:item.cover)
        case "phrase":
            var copy = item; copy.phrases = (item.phrases ?? [])+[page.key]; return copy
        case "note":
            var copy = item; copy.notes = (item.notes ?? [])+[page.key]; return copy
        default: return item
        }
    }
    private var destinationChooser:some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif:.sealedVolume)
            if let label = destinationLabel {
                Text("A PLACE FOR YOUR DISCOVERY").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
                Text(label).font(.lexiconDisplay(26))
                Text("Keep a reference to this exact record. The original remains unchanged and may belong to more than one volume.").font(.lexiconLong(15))
                TextField("Find a volume",text:$query).textFieldStyle(.roundedBorder)
                ForEach(shelves.filter { matches($0.title,$0.description) }.sorted { $0.title < $1.title }) { item in
                    volume(item)
                    Button(containsDestination(item) ? "Already kept · Open volume" : "Keep in this volume") {
                        if containsDestination(item) || persist(shelves.map { $0.id == item.id ? addingDestination($0) : $0 }) { open(item,index:3) }
                    }.buttonStyle(.bordered)
                }
                Text("Bind a new volume").font(.lexiconDisplay(22))
                TextField("New collection name",text:Binding(get:{title},set:{title = boundedEditorText($0,limit:100)})).textFieldStyle(.roundedBorder)
                Button("Create volume and keep item") {
                    let created = addingDestination(Shelf(id:UUID().uuidString,title:title.trimmingCharacters(in:.whitespacesAndNewlines),
                        description:"",words:[],phrases:[],notes:[],category:"Personal",language:"",cover:"Sage"))
                    if persist(shelves+[created]) { open(created,index:3) }
                }.buttonStyle(.borderedProminent).disabled(title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || shelves.count >= 100)
            } else { Text("This item is no longer available.").font(.lexiconLong(15)) }
        }
    }
    private var bookcase:some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .bookshelf)
            Text("THE PERSONAL BOOKCASE").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Keep the words, expressions and thoughts that you wish to return to.").font(.lexiconLong(16))
            Button("Create & Edit Collection") { vm.openChild(ChildPage(kind:.collection,index:2)) }.buttonStyle(.borderedProminent).disabled(shelves.count >= 100)
            Button("Collection Backup") { vm.openChild(ChildPage(kind:.settings,index:13)) }.buttonStyle(.bordered)
            TextField("Find a collection",text:$query).textFieldStyle(.roundedBorder)
            let visible = shelves.filter { matches($0.title,$0.description,$0.category ?? "") }.sorted { $0.title < $1.title }
            if visible.isEmpty { Text("No matching volumes. Your discoveries can begin with an empty shelf.").font(.lexiconLong(15)) }
            ForEach(visible) { item in
                Button { open(item,index:3) } label: { volume(item) }.buttonStyle(.plain)
            }
        }
    }
    private func toggle(_ ids:Binding<[String]>,_ id:String,_ label:String)->some View {
        Toggle(label,isOn:Binding(get:{ ids.wrappedValue.contains(id) },set:{ enabled in
            if enabled { if !ids.wrappedValue.contains(id) { ids.wrappedValue.append(id) } }
            else { ids.wrappedValue.removeAll { $0 == id } }
        }))
    }
    private var contentsPicker:some View {
        Picker("Contents",selection:$section) { ForEach(["Words","Phrases","Notes"],id:\.self) { Text($0).tag($0) } }.pickerStyle(.segmented)
            .onChange(of:section) { _ in query = "" }
    }
    private var bindingForm:some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .sealedVolume)
            Text("BINDING A PERSONAL VOLUME").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            TextField("Name",text:$title).textFieldStyle(.roundedBorder)
            TextField("Description",text:$description,axis:.vertical).lineLimit(2...5).textFieldStyle(.roundedBorder)
            Picker("Category",selection:$category) { ForEach(["Personal","Literature","Study","Travel","Writing"],id:\.self) { Text($0).tag($0) } }
            Picker("Language",selection:$language) { Text("Any language").tag(""); ForEach(languages) { Text($0.name).tag($0.code) } }
            Picker("Binding colour",selection:$cover) { ForEach(["Sage","Leather","Midnight"],id:\.self) { Text($0).tag($0) } }
            volume(Shelf(id:"",title:title.isEmpty ? "Untitled volume" : title,description:description,words:chosen,phrases:phrases,notes:notes,category:category,language:language,cover:cover))
            Text("Visibility: private on this device. Sharing exports a copy only.").font(.lexiconLong(14))
            contentsPicker
            TextField("Find an item",text:$query).textFieldStyle(.roundedBorder)
            if section == "Words" {
                ForEach(Array(Set(vm.savedWordIds).union(vm.favoriteWordIds).union(chosen)).sorted(),id:\.self) { id in
                    let word = vm.resolveWord(id)
                    if matches(word?.word ?? id,word?.language ?? "") { toggle($chosen,id,(word?.word ?? "Unavailable entry: "+id)+(word.map { " · "+$0.language } ?? "")) }
                }
            } else if section == "Phrases" {
                ForEach(LexiconData.idiomsAndPhrases.filter { matches($0.phrase,$0.meaning) }) { item in toggle($phrases,item.id,item.phrase) }
                ForEach(phrases.filter { id in !LexiconData.idiomsAndPhrases.contains { $0.id == id } },id:\.self) { id in
                    if matches(id,"Unavailable phrase") {
                        Button("Remove unavailable phrase · " + String(id.suffix(12)),role:.destructive){ phrases.removeAll { $0 == id } }
                    }
                }
            } else {
                ForEach(vm.notes.filter { matches($0.title,$0.body) }) { item in toggle($notes,item.id,item.title) }
                ForEach(notes.filter { id in !vm.notes.contains { $0.id == id } },id:\.self) { id in
                    if matches(id,"Unavailable note") {
                        Button("Remove unavailable note · " + String(id.suffix(12)),role:.destructive){ notes.removeAll { $0 == id } }
                    }
                }
            }
            Button("Save collection") {
                let item = Shelf(id:shelf?.id ?? UUID().uuidString,title:String(title.trimmingCharacters(in:.whitespacesAndNewlines).prefix(100)),
                    description:String(description.trimmingCharacters(in:.whitespacesAndNewlines).prefix(500)),words:chosen,phrases:phrases,notes:notes,category:category,language:language,cover:cover)
                let next = shelf == nil ? shelves+[item] : shelves.map { $0.id == item.id ? item : $0 }
                if persist(next) { if shelf != nil { vm.navigateBack() } else { open(item,index:3) } }
            }.buttonStyle(.borderedProminent).disabled(title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || (shelf == nil && shelves.count >= 100))
        }
    }
    private func detail(_ item:Shelf)->some View {
        let words = item.words.compactMap { vm.resolveWord($0) }
        let expressions = (item.phrases ?? []).compactMap { id in LexiconData.idiomsAndPhrases.first { $0.id == id } }
        let annotations = (item.notes ?? []).compactMap { id in vm.notes.first { $0.id == id } }
        let missingWords = item.words.count - words.count
        let missingPhrases = (item.phrases?.count ?? 0) - expressions.count
        let missingNotes = (item.notes?.count ?? 0) - annotations.count
        let missing = missingWords + missingPhrases + missingNotes
        let wordLines = words.map { $0.word + " · " + $0.language }.joined(separator: "\n")
        let phraseLines = expressions.map { $0.phrase + " — " + $0.meaning }.joined(separator: "\n")
        let noteLines = annotations.map { $0.title + "\n" + $0.body }.joined(separator: "\n\n")
        let sections: [String] = [item.title, item.description, "WORDS\n" + wordLines,
                                  "PHRASES\n" + phraseLines, "NOTES\n" + noteLines]
        let export = sections.joined(separator: "\n\n")
        return VStack(alignment:.leading,spacing:12) {
            volume(item)
            if !item.description.isEmpty { Text(item.description).font(.lexiconLong(16)) }
            contentsPicker
            Picker("Order",selection:$sort) { ForEach(["Alphabetical","Reverse alphabetical","Saved order"],id:\.self) { Text($0).tag($0) } }
            TextField("Search this volume",text:$query).textFieldStyle(.roundedBorder)
            if missing > 0 { Text("\(missing) linked records are currently unavailable. Saved identifiers are retained.").font(.lexiconLong(14)) }
            if section == "Words" {
                ForEach(ordered(words.filter { matches($0.word,$0.language,$0.definitions.joined(separator:" ")) },{ $0.word })) { word in
                    Button(word.word+" · "+word.language) { vm.openWord(word) }
                }
            } else if section == "Phrases" {
                ForEach(ordered(expressions.filter { matches($0.phrase,$0.meaning) },{ $0.phrase })) { phrase in
                    Button(phrase.phrase) { vm.openChild(ChildPage(kind:.idiom,key:phrase.id)) }
                }
            } else {
                ForEach(ordered(annotations.filter { matches($0.title,$0.body) },{ $0.title })) { note in
                    Button(note.title) { vm.openChild(ChildPage(kind:.note,key:note.id)) }
                }
            }
            if section == "Words" {
                let studyEntries = ordered(words.filter { matches($0.word,$0.language,$0.definitions.joined(separator:" ")) },{ $0.word })
                Button("Create study list from matching words") {
                    if let created = vm.createStudyListFromIds(title:boundedEditorText(item.title,limit:160),wordIds:studyEntries.map(\.id)) {
                        vm.openChild(ChildPage(kind:.studyList,key:created.id))
                    } else { status = "Unable to create a study list. Check the list capacity and dictionary availability." }
                }.buttonStyle(.bordered).disabled(studyEntries.isEmpty)
                Text("The new study list contains only the \(studyEntries.count) readable matching words, in the selected order. This collection is unchanged.").font(.lexiconLong(14))
            }
            Button("Create & Edit Collection") { open(item,index:2) }.buttonStyle(.bordered)
            if export.utf16.count <= 262144 {
                Button("Copy entire volume") { UIPasteboard.general.string = export; status = "Volume copied." }
                ShareLink(item:export) { Label("Share a text copy",systemImage:"square.and.arrow.up") }
            } else { Text("This volume exceeds the text-sharing limit. Copy individual records instead.").font(.lexiconLong(14)) }
            Button("Remove collection",role:.destructive) { deleting = true }
        }.inlineConfirmation("Remove this volume?",isPresented:$deleting,titleVisibility:.visible) {
            Button("Remove",role:.destructive) { deleting = false;  if persist(shelves.filter { $0.id != item.id }) { vm.navigateBack() } }
            Button("Cancel",role:.cancel) { deleting = false; }
        } message: { Text("Only the collection and its links are removed. Your original words, phrases and notes remain.") }
    }
}

struct ActivityHistoryForm:View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var query = ""
    @State private var section = "Searches"
    @State private var period = "Any date"
    @State private var pair = "All pairs"
    @State private var history = TranslationHistoryItem.load()
    @State private var drafts = WritingDeskStore.load()
    @State private var books = ReadingLibraryForm.recentReading()
    @State private var pending:String?
    @State private var pendingSection = ""
    @State private var confirming = false
    private var p:LexiconPalette { lexiconPalette(scheme) }
    private func matches(_ values:String...)->Bool {
        let term = query.trimmingCharacters(in:.whitespacesAndNewlines)
        return term.isEmpty || values.contains { $0.localizedCaseInsensitiveContains(term) }
    }
    private func within(_ date:Date)->Bool {
        if period == "Any date" { return true }
        let today = Calendar.current.startOfDay(for:Date())
        let start = period == "Last 7 days" ? Calendar.current.date(byAdding:.day,value:-6,to:today) ?? today : today
        return date >= start && date <= Date()
    }
    private func reload() {
        history = TranslationHistoryItem.load(); drafts = WritingDeskStore.load(); books = ReadingLibraryForm.recentReading()
    }
    private func forget(_ id:String) { pending = id; pendingSection = section; confirming = true }
    var body:some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .archive)
            Text("THE JOURNAL OF DISCOVERIES").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Return to words, correspondence, reading places and manuscripts kept on this device. This is an index of existing records, not a record of every action.").font(.lexiconLong(16))
            Picker("Activity",selection:$section) { ForEach(["Searches","Viewed words","Translations","Reading","Writing","Notes"],id:\.self) { Text($0).tag($0) } }
                .onChange(of:section) { _ in query = ""; period = "Any date"; pair = "All pairs"; pending = nil }
            TextField("Find in this journal",text:$query).textFieldStyle(.roundedBorder)
            if section != "Notes" {
                Picker("Date",selection:$period) { ForEach(["Any date","Today","Last 7 days"],id:\.self) { Text($0).tag($0) } }
            }
            records
        }.foregroundStyle(p.foreground).tint(p.primary).onAppear { reload() }
            .inlineConfirmation("Forget this activity?",isPresented:$confirming,titleVisibility:.visible) {
                Button("Forget",role:.destructive) { confirming = false; 
                    if let id = pending {
                        switch pendingSection {
                        case "Searches": vm.forgetSearch(id)
                        case "Viewed words": vm.forgetViewedWord(id)
                        case "Translations": TranslationHistoryItem.save(TranslationHistoryItem.load().filter { $0.id != id })
                        case "Reading": ReadingLibraryForm.forgetReadingActivity(id)
                        default: break
                        }
                    }
                    pending = nil; reload()
                }
                Button("Cancel",role:.cancel) { confirming = false;  pending = nil }
            } message: { Text(pendingSection == "Translations" ? "This removes the translation history record, including its saved copy if present." : "This removes only the recent activity marker, not your saved vocabulary or reading position.") }
    }
    private func leaf(_ title:String,_ detail:String,open:(()->Void)?,forgetId:String? = nil)->some View {
        VStack(alignment:.leading,spacing:5) {
            Text(title).font(.lexiconDisplay(21))
            Text(detail).font(.lexiconLong(15))
            if let open { Button("Return to record",action:open) }
            if let forgetId { Button("Forget activity",role:.destructive) { forget(forgetId) } }
        }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:10))
            .overlay(RoundedRectangle(cornerRadius:10).stroke(p.border,lineWidth:1))
    }
    @ViewBuilder private var records:some View {
        switch section {
        case "Searches":
            Text("The last eight distinct searches. Older records without dates appear only under Any date.").font(.lexiconLong(14))
            let rows = vm.recentSearches.filter { matches($0) && within(vm.recentSearchDates[$0] ?? .distantPast) }
            if rows.isEmpty { Text("No matching searches.") }
            ForEach(Array(rows.enumerated()),id:\.offset) { _,term in
                leaf(term,"Search again · " + (vm.recentSearchDates[term]?.formatted(date:.abbreviated,time:.shortened) ?? "Date not recorded"),open:{ vm.lookupCategoryTerm(term) },forgetId:term)
            }
        case "Viewed words":
            Text("The last eight distinct viewed entries. Older records without dates appear only under Any date.").font(.lexiconLong(14))
            let rows = vm.recentlyViewedIds.filter { id in let entry = vm.resolveWord(id); return within(vm.recentlyViewedDates[id] ?? .distantPast) && matches(entry?.word ?? id,entry?.language ?? "") }
            if rows.isEmpty { Text("No matching viewed words.") }
            ForEach(rows,id:\.self) { id in
                let word = vm.resolveWord(id)
                leaf(word?.word ?? "Unavailable entry",(word?.language ?? id) + " · " + (vm.recentlyViewedDates[id]?.formatted(date:.abbreviated,time:.shortened) ?? "Date not recorded"),open:word.map { entry in { vm.openWord(entry) } },forgetId:id)
            }
        case "Translations":
            Picker("Language pair",selection:$pair) { ForEach(["All pairs"]+Set(history.map(\.pair)).sorted(),id:\.self) { Text($0).tag($0) } }
            let rows = history.filter { within($0.date) && (pair == "All pairs" || pair == $0.pair) && matches($0.original,$0.translated,$0.pair) }.sorted { $0.date > $1.date }
            if rows.isEmpty { Text("No matching translation records.") }
            ForEach(rows) { row in
                let word = row.recordKind == "Word" ? vm.resolveWord(row.wordId) : nil
                leaf(row.original+" → "+row.translated,row.pair+" · "+row.recordKind+" · "+row.date.formatted(date:.abbreviated,time:.shortened)+(row.isSaved ? " · Saved" : ""),
                    open:word.map { entry in { vm.openChild(ChildPage(kind:.translation,key:row.translationId),word:entry) } },forgetId:row.id)
            }
            Button("Open Translation History") { vm.openChild(ChildPage(kind:.translationStudio,index:4)) }
        case "Reading":
            let rows = books.filter { within($0.opened) && matches($0.title,$0.language) }
            if rows.isEmpty { Text("No matching recently opened books.") }
            ForEach(rows) { row in
                leaf(row.title,"Last opened "+row.opened.formatted(date:.abbreviated,time:.shortened)+" · Section \(row.position+1)",
                    open:{ vm.openChild(ChildPage(kind:.readingLibrary,key:row.id,index:3)) },forgetId:row.id)
            }
        case "Writing":
            let rows = drafts.filter { within($0.updated) && matches($0.title,$0.body,$0.language) }
            if rows.isEmpty { Text("No matching saved manuscripts.") }
            ForEach(rows) { row in leaf(row.title,row.language+" · Last edited "+row.updated.formatted(date:.abbreviated,time:.shortened),open:{ vm.openChild(ChildPage(kind:.draftEditor,key:row.id,index:1)) }) }
            Text("These are saved manuscripts, not separate writing-assistance logs. Manage or remove the original in Writing Studio.").font(.lexiconLong(14))
            Button("Writing Studio") { vm.openChild(ChildPage(kind:.writingStudio)) }
        default:
            let rows = vm.notes.filter { matches($0.title,$0.body) }
            if rows.isEmpty { Text("No matching notes.") }
            ForEach(rows) { note in
                leaf(note.title,note.updatedAt.map { "Last edited "+$0.formatted(date:.abbreviated,time:.shortened) } ?? "First kept "+note.dateLabel,open:{ vm.openChild(ChildPage(kind:.note,key:note.id)) })
            }
            Text("Notes are personal records, not disposable history. Remove them only from the note itself.").font(.lexiconLong(14))
        }
    }
}

struct WelcomeForm:View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @AppStorage("lexora.profile.name") private var name = ""
    @AppStorage("lexora.profile.language") private var legacyNative = "en"
    @AppStorage("lexora.pair.native") private var native = ""
    @AppStorage("lexora.pair.source") private var savedSource = "en"
    @AppStorage("lexora.pair.sourceName") private var savedSourceName = "English"
    @AppStorage("lexora.pair.target") private var savedTarget = ""
    @AppStorage("lexora.pair.preferredPairs") private var pairs = ""
    @AppStorage("lexora.profile.interests") private var interests = ""
    @AppStorage("lexora.profile.setupSeen") private var setupSeen = false
    @State private var nameDraft = ""
    @State private var nativeDraft = ""
    @State private var source = ""
    @State private var target = ""
    @State private var query = ""
    @State private var localOnly = false
    @State private var message = ""
    @State private var initialized = false
    let mode:Int
    private var p:LexiconPalette { lexiconPalette(scheme) }
    private var choices:[StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var selectedInterests:Set<String> { Set(interests.split(separator:"|").map(String.init)) }
    private func label(_ code:String)->String { choices.first { $0.code == code }?.name ?? (code.isEmpty ? "Not selected" : code) }
    private func localName(_ code:String)->String { Locale(identifier:code).localizedString(forLanguageCode:code) ?? code }
    private func readiness(_ code:String)->String {
        if vm.catalogInfo?.languages.contains(where:{ $0.code == code }) == true { return "Local catalogue" }
        if code == "en" || LexiconData.dictionary.contains(where:{ LexiconData.translationsFor($0).contains { $0.code == code } }) { return "Starter records" }
        return "No local records yet"
    }
    private func usable(_ code:String)->Bool { choices.contains { $0.code == code } }
    private func open(_ index:Int) { vm.openChild(ChildPage(kind:.onboarding,index:index)) }
    private func finishSetup() {
        setupSeen = true
        if !vm.routeHistory.isEmpty { vm.navigateBack() } else { vm.setActiveTab(.home) }
    }
    private func heading(_ title:String)->some View { Text(title).font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent) }
    private func paper(_ title:String,_ body:String,_ action:String,_ click:@escaping ()->Void)->some View {
        VStack(alignment:.leading,spacing:6) {
            Text(title).font(.lexiconDisplay(23))
            Text(body).font(.lexiconLong(16))
            Button(action,action:click)
        }.padding(14).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
    }
    private var filtered:[StudioLanguage] {
        let term = query.trimmingCharacters(in:.whitespacesAndNewlines)
        return choices.filter { item in
            (!localOnly || readiness(item.code) != "No local records yet") &&
                (term.isEmpty || [item.code,item.name,localName(item.code)].contains { $0.localizedCaseInsensitiveContains(term) })
        }
    }
    var body:some View {
        VStack(alignment:.leading,spacing:14) {
            if (1...4).contains(mode) {
                Text("A little introduction · \(mode) of 4").font(.lexiconBody(13)).foregroundStyle(p.accent)
                ProgressView(value:Double(mode),total:4).tint(p.primary)
            }
            switch mode {
            case 0: welcome
            case 1: nativeLanguage
            case 2: direction
            case 3: interestsPage
            case 4: companion
            default: profile
            }
            if !message.isEmpty { Text(message).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                guard !initialized else { return }
                nameDraft = name; nativeDraft = native.isEmpty ? legacyNative : native
                source = savedSource; target = savedTarget; initialized = true
            }
    }
    private var welcome:some View {
        VStack(alignment:.leading,spacing:14) {
            heading("A LITTLE WORLD OF WORDS")
            Text("Come in, curious soul.").font(.lexiconDisplay(34))
            Text("A place for the words you meet along the way, the books you linger over, and the thoughts you wish to keep.").font(.lexiconLong(18))
            Text("Read in your own time. Discover languages at your own pace. Your personal notebook stays on this device; no account is required.").font(.lexiconLong(16))
            Button("Begin my journey") { open(1) }.buttonStyle(.borderedProminent)
            Button("Explore without setup") { finishSetup() }
            paper("A companion beside the page","Bring an unfamiliar word or a passage from another app.","See how it works") { open(4) }
        }
    }
    private var nativeLanguage:some View {
        VStack(alignment:.leading,spacing:12) {
            heading("THE LANGUAGE YOU CALL HOME")
            Text("Choose the language you understand best. This preference is independent of the languages you read and translate.").font(.lexiconLong(16))
            Text("Selected: "+label(nativeDraft)).font(.lexiconBody(13)).foregroundStyle(p.accent)
            TextField("Find your language",text:$query).textFieldStyle(.roundedBorder)
            if filtered.isEmpty { Text("No languages match your search.") }
            ForEach(filtered) { item in
                Button { nativeDraft = item.code } label: {
                    HStack {
                        VStack(alignment:.leading,spacing:3) {
                            Text(item.name).font(.lexiconDisplay(20))
                            Text(localName(item.code)+" · "+item.code).font(.lexiconBody(12)).foregroundStyle(p.accent)
                        }
                        Spacer(minLength:0)
                        if nativeDraft == item.code { Image(systemName:"checkmark.circle.fill").foregroundStyle(p.primary) }
                    }.padding(10).frame(maxWidth:.infinity,alignment:.leading)
                        .background(p.card,in:RoundedRectangle(cornerRadius:10))
                }.buttonStyle(.plain).accessibilityAddTraits(nativeDraft == item.code ? .isSelected : [])
            }
            Button("Keep this language and continue") { native = nativeDraft; legacyNative = nativeDraft; open(2) }.buttonStyle(.borderedProminent).disabled(!usable(nativeDraft))
        }
    }
    private var direction:some View {
        VStack(alignment:.leading,spacing:12) {
            heading("A WINDOW INTO ANOTHER LANGUAGE")
            Text("Choose a default direction for Translation Studio. A language preference does not install resources or guarantee a translation.").font(.lexiconLong(16))
            Picker("Source",selection:$source) { ForEach(choices) { Text($0.name).tag($0.code) } }
            Picker("Destination",selection:$target) { Text("Choose later").tag(""); ForEach(choices) { Text($0.name).tag($0.code) } }
            Text(label(source)+" · "+readiness(source)).font(.lexiconLong(14))
            if !target.isEmpty { Text(label(target)+" · "+readiness(target)).font(.lexiconLong(14)) }
            Button("Reverse direction") { let old = source; source = target; target = old }.disabled(!usable(source) || !usable(target) || source == target)
            TextField("Search the language catalogue",text:$query).textFieldStyle(.roundedBorder)
            Toggle("Local resources only",isOn:$localOnly)
            if filtered.isEmpty { Text("No matching languages.") }
            ForEach(filtered) { item in
                VStack(alignment:.leading,spacing:4) {
                    Text(item.name+" · "+localName(item.code)).font(.lexiconDisplay(19))
                    Text(item.code+" · "+readiness(item.code)).font(.lexiconLong(14))
                    Button(target == item.code ? "✓ Destination" : "Choose destination") { target = item.code }.disabled(item.code == source)
                }
            }
            Button("Keep this direction and continue") {
                savedSource = source; savedSourceName = label(source); savedTarget = target
                let key = source+":"+target
                pairs = ([key]+pairs.split(separator:",").map(String.init).filter { $0 != key && $0.contains(":") }).prefix(20).joined(separator:",")
                open(3)
            }.buttonStyle(.borderedProminent).disabled(!usable(source) || !usable(target) || source == target)
            Button("Choose a direction later") { open(3) }
        }
    }
    private var interestsPage:some View {
        VStack(alignment:.leading,spacing:12) {
            heading("MAKE YOURSELF AT HOME")
            Text("What brings you to this little library? Choose as many as you wish, or leave them for another day.").font(.lexiconLong(16))
            let options = [("Reading","Find meaning without leaving a story."),("Writing","Shape a thought into words."),("Translation","Meet a language beyond your own."),("Communication","Carry words between people."),("Study","Remember the words you discover.")]
            ForEach(Array(options.enumerated()),id:\.offset) { _,item in
                paper((selectedInterests.contains(item.0) ? "✓ " : "")+item.0,item.1,selectedInterests.contains(item.0) ? "Remove preference" : "Choose interest") {
                    var next = selectedInterests
                    if next.contains(item.0) { next.remove(item.0) } else { next.insert(item.0) }
                    interests = next.sorted().joined(separator:"|")
                }
            }
            Button("Continue") { open(4) }.buttonStyle(.borderedProminent)
            Text("Interests are local preferences and help organise your Explore shortcuts. Nothing is locked away.").font(.lexiconLong(14))
        }
    }
    private var companion:some View {
        VStack(alignment:.leading,spacing:12) {
            heading("A COMPANION BEYOND THE DOOR")
            paper("1. Select a word or passage","Copy text from another app. In Lexora, supported selection actions lead to the same companion.","Try a sample") {
                vm.openChild(ChildPage(kind:.translationStudio,key:"serendipity",index:5,sourceCode:"en"))
            }
            paper("2. Bring the passage to Lexora","Paste text in the companion, or open a supported text or image file in Lexora.","Open the companion") {
                vm.openChild(ChildPage(kind:.translationStudio,index:5))
            }
            Text("Lexora does not install a universal iOS selection action in other apps. It cannot directly replace their text. You choose what to copy, paste or import; no broad accessibility permission is needed.").font(.lexiconLong(16))
            Button("Enter the library") { finishSetup() }.buttonStyle(.borderedProminent)
            Button("Personalise my profile") { open(5) }
        }
    }
    private var profile:some View {
        VStack(alignment:.leading,spacing:12) {
            heading("YOUR OWN CORNER OF THE LIBRARY")
            Text(name.isEmpty ? "Curious Soul" : name).font(.lexiconDisplay(30))
            Text("A local profile, not an online account.").font(.lexiconLong(16))
            TextField("Display name (optional)",text:$nameDraft).textFieldStyle(.roundedBorder).onChange(of:nameDraft) { _ in message = "" }
            Button("Save profile") { name = String(nameDraft.trimmingCharacters(in:.whitespacesAndNewlines).prefix(80)); message = "Profile saved on this device." }.buttonStyle(.borderedProminent)
            paper("Language & Input",label(native.isEmpty ? legacyNative : native)+" · "+label(savedSource)+" → "+label(savedTarget),"Native Language") { open(1) }
            Button("Language Selection") { open(2) }
            paper("Personalisation",interests.isEmpty ? "No interests chosen" : selectedInterests.sorted().joined(separator:" · "),"Personalisation") { open(3) }
            paper("Activity History","\(vm.savedWordIds.count) bookmarks · \(vm.notes.count) notes · \(vm.studyLists.count) study lists","Activity History") { vm.openChild(ChildPage(kind:.history,index:1)) }
            paper("Local data","No cloud account or synchronisation service is configured.","Privacy & Data Control") { vm.openChild(ChildPage(kind:.settings,index:4)) }
            Button("Return to the library") { finishSetup() }.buttonStyle(.borderedProminent)
        }
    }
}

let settingsPageNames = [
    "Settings", "Appearance & Themes", "Language & Input", "Offline Storage",
    "Privacy & Data Control", "Backup & Restore", "Notifications & Reminders",
    "Accessibility & Reading Controls", "Help & About", "Notebook Backup", "Vocabulary Backup", "Manuscript Storage", "Learning Journal Backup", "Collection Backup", "Writing Backup", "Reading Volume Backup", "Help Article", "Complete Library Directory", "Choose a Source Word", "Temporary Files", "Open-source Libraries",
]

struct SettingsTools: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.dynamicTypeSize) private var typeSize
    let mode: Int
    var key:String=""
    @State private var confirm = false
    @State private var historyToClear = ""
    @State private var reminders = false
    @State private var studyReminder = false
    @State private var studyTime = StudyReminderSchedule.time
    @State private var updatingReminder = false
    @State private var message = ""

    private var artwork: TranslationMotif {
        switch mode {
        case 1: return .readingWindow
        case 2: return .pairedLetters
        case 3: return .catalogueCabinet
        case 4: return .brassKey
        case 5: return .waxSeal
        case 6: return .bellFlower
        case 7: return .readingSpectacles
        case 8: return .openGuide
        case 9: return .quillInk
        case 10: return .rootHerbarium
        case 11: return .sealedVolume
        case 12: return .memoryLeaf
        case 13: return .bookshelf
        case 14: return .writingDesk
        case 15: return .readingWindow
        case 16,17,18: return .openGuide
        default: return .quillInk
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if mode<17 { TranslationWorkshopArtwork(motif: artwork) }
            switch mode {
            case 0:
                settingsGroup("Reading and language", pages: [1, 2, 7])
                settingsGroup("On this device", pages: [3, 4, 5])
                settingsGroup("Support", pages: [6, 8])
            case 1:
                if typeSize.isAccessibilitySize {
                    VStack(alignment: .leading, spacing: 8) {
                        ForEach(["system", "light", "dark"], id: \.self) { option in
                            let label = option == "system" ? "System" : option == "light" ? "Daylight" : "Moonlight"
                            Button {
                                theme.theme = option
                            } label: {
                                Label(label, systemImage: theme.theme == option ? "checkmark.circle.fill" : "circle")
                                    .frame(minHeight: 44)
                            }
                            .accessibilityAddTraits(theme.theme == option ? .isSelected : [])
                        }
                    }
                } else {
                    Picker("Theme", selection: $theme.theme) {
                        Text("System").tag("system")
                        Text("Daylight").tag("light")
                        Text("Moonlight").tag("dark")
                    }.pickerStyle(.segmented)
                }
                QuietArtworkControl()
                Button("Reading Preferences") { open(.readingLibrary, 7) }
            case 2:
                Button("Native Language") { open(.onboarding, 1) }
                Button("Language Pair Manager") { open(.languages, 1) }
                Button("Language Explorer") { open(.languages, 0) }
                Text("Manage installed keyboards in iOS Settings → General → Keyboard.").font(.lexiconLong(15))
            case 3:
                PackSettings()
                Text(vm.catalogInfo.map { "\($0.wordCount) installed dictionary entries" } ??
                     "Using the bundled starter dictionary.").font(.lexiconLong(16))
                if let info = vm.catalogInfo {
                    Text("\(info.languages.count) languages · \(info.translationCount) translations").font(.lexiconLong(15))
                }
                Button("Offline Library & Downloads") { open(.languages, 2) }.buttonStyle(.borderedProminent)
                Button("Temporary Files"){open(.settings,19)}
            case 4:
                Text("Search history, translation history, notes, and imported books are stored on this device.").font(.lexiconLong(16))
                Button("Manage app permissions", action: openSystemSettings)
                Button("Activity History") { open(.history, 1) }
                Button("Translation History") { open(.translationStudio, 4) }
                Button("Manuscript Storage") { open(.settings, 11) }
                Text("Your discovery journal").font(.lexiconDisplay(22))
                Text("Pause either kind of automatic recording without deleting existing entries. This does not affect saved words, notes, or study records.").font(.lexiconLong(15))
                Toggle("Record recent searches",isOn:Binding(get:{vm.recordsSearchHistory},set:{
                    vm.setHistoryRecording(searches:$0,viewed:vm.recordsViewedHistory)
                }))
                Toggle("Record recently viewed words",isOn:Binding(get:{vm.recordsViewedHistory},set:{
                    vm.setHistoryRecording(searches:vm.recordsSearchHistory,viewed:$0)
                }))
                Button("Clear recent searches",role:.destructive) { historyToClear = "searches"; confirm = true }.disabled(vm.recentSearches.isEmpty)
                Button("Clear recently viewed words",role:.destructive) { historyToClear = "viewed words"; confirm = true }.disabled(vm.recentlyViewedIds.isEmpty)
                Button("Clear both discovery histories",role:.destructive) { historyToClear = "dictionary activity"; confirm = true }
                    .disabled(vm.recentSearches.isEmpty && vm.recentlyViewedIds.isEmpty)
                    .inlineConfirmation("Clear " + historyToClear + "?",isPresented:$confirm) {
                        Button("Clear",role:.destructive) { confirm = false; 
                            if historyToClear != "viewed words" { vm.clearRecentSearches() }
                            if historyToClear != "searches" { vm.clearViewedHistory() }
                        }
                        Button("Cancel",role:.cancel) { confirm = false; }
                    } message: { Text("Only the selected discovery history is removed. Saved records, translation history and study progress remain unchanged.") }
            case 5:
                Text("Keep a private copy of your work outside this device. Backups are local files you choose to create; no account or cloud service is connected.").font(.lexiconLong(16))
                Text("Your notebook").font(.lexiconDisplay(23))
                Text("Export or restore notes, their bookmarks and linked dictionary entries.").font(.lexiconLong(15))
                Button("Notebook Backup") { open(.settings, 9) }.buttonStyle(.borderedProminent)
                Text("Your vocabulary").font(.lexiconDisplay(23))
                Text("Keep saved words, favourites, custom study lists and templates in a separate portable record.").font(.lexiconLong(15))
                Button("Vocabulary Backup") { open(.settings, 10) }.buttonStyle(.borderedProminent)
                Text("Your learning journal").font(.lexiconDisplay(23))
                Text("Transfer recorded recall ratings and the next review dates without changing existing records.").font(.lexiconLong(15))
                Button("Learning Journal Backup") { open(.settings,12) }.buttonStyle(.borderedProminent)
                Text("Your collections").font(.lexiconDisplay(23))
                Text("Keep collection references and their notebook links in a separate portable record.").font(.lexiconLong(15))
                Button("Collection Backup"){open(.settings,13)}.buttonStyle(.borderedProminent)
                Text("Your writing").font(.lexiconDisplay(23))
                Text("Keep saved drafts and the writing-desk record in a separate portable file.").font(.lexiconLong(15))
                Button("Writing Backup"){open(.settings,14)}.buttonStyle(.borderedProminent)
                Text("Your reading volumes").font(.lexiconDisplay(23))
                Text("Keep imported reading volumes and their records in a separate portable file.").font(.lexiconLong(15))
                Button("Reading Volume Backup"){open(.settings,15)}.buttonStyle(.borderedProminent)
            case 9: PortableNotesBackup()
            case 10: VocabularyBackup()
            case 11: ManuscriptStorage()
            case 12: RecallBackupForm()
            case 13: CollectionBackupForm()
            case 14: WritingBackupForm()
            case 15: ReadingBackupForm(preferred:key)
            case 16: HelpArticle(key:key)
            case 17: FamilyDirectory(pageId:vm.pageId)
            case 18: FamilySourceWord(key:key,pageId:vm.pageId)
            case 19: CacheMaintenanceForm()
            case 20: NativeLibrariesForm()
            case 6:
                Text("Word of the Day · 9:00 AM local time").font(.lexiconLong(16))
                Button(reminders ? "Turn off daily reminder" : "Turn on daily reminder") {
                    Task { await changeReminder() }
                }.buttonStyle(.borderedProminent).disabled(updatingReminder)
                Text("Study reminder").font(.lexiconDisplay(22))
                let chosen = StudyReminderSchedule.chosenDays
                Text(chosen.isEmpty ? "Paused until at least one practice day is chosen." : "On your chosen days: " + chosen.joined(separator: ", ")).font(.lexiconLong(15))
                DatePicker("Local reminder time",selection:$studyTime,displayedComponents:.hourAndMinute).disabled(updatingReminder)
                Button("Save reminder time") {
                    Task {
                        updatingReminder = true
                        let success = await StudyReminderSchedule.setTime(studyTime)
                        if !success { studyTime = StudyReminderSchedule.time }
                        message = success ? "Study reminder time saved." : "Unable to reschedule. The previous time remains selected."
                        updatingReminder = false
                    }
                }.buttonStyle(.bordered).disabled(updatingReminder)
                Button("Learning Goals") { open(.studyList, 1) }
                Button(studyReminder ? "Turn off study reminder" : "Turn on study reminder") {
                    Task { await changeReminder(study: true) }
                }.buttonStyle(.borderedProminent).disabled(updatingReminder)
                if studyReminder { Button("Refresh study reminder schedule") {
                    Task { updatingReminder = true; message = await StudyReminderSchedule.refresh() ? "Study reminder schedule refreshed." : "Unable to refresh the reminder."; updatingReminder = false }
                }.disabled(updatingReminder) }
                Button("Personal Study Plan") { open(.studyList, 3) }
                Button("Open system notification settings") { openSystemSettings() }
                if !message.isEmpty { Text(message).font(.lexiconBody(13)) }
            case 7:
                QuietArtworkControl()
                Text("Text size and display magnification follow your device settings. Reading Preferences can be adjusted separately for imported books.").font(.lexiconLong(15))
                Button("Reading Preferences") { open(.readingLibrary, 7) }
                Button("Open app settings") { openSystemSettings() }
                Text("Use iOS Accessibility settings to adjust display size, contrast, or motion.").font(.lexiconLong(16))
            default:
                Text("Lexora · " + (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "")).font(.lexiconDisplay(21))
                Text("Offline dictionary and translation tools, reading, writing, and study.").font(.lexiconLong(16))
                Button("Text Selection") { open(.onboarding, 4) }
                Button("Privacy & Data Control") { open(.settings, 4) }
                Button("Offline Library & Downloads") { open(.languages, 2) }
                Button("Open-source Libraries"){open(.settings,20)}
                HelpLibrary()
            }
        }
        .task {
            if mode == 6 {
                let pending = await UNUserNotificationCenter.current().pendingNotificationRequests()
                reminders = pending.contains { $0.identifier == "lexora.daily-word" }
                studyReminder = await StudyReminderSchedule.enabled()
                studyTime = StudyReminderSchedule.time
            }
        }
    }

    private func settingsGroup(_ title: String, pages: [Int]) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(.lexiconDisplay(22))
            ForEach(pages, id: \.self) { page in
                Button { open(.settings, page) } label: {
                    HStack {
                        Text(settingsPageNames[page])
                        Spacer()
                        Image(systemName: "chevron.right").accessibilityHidden(true)
                    }
                    .frame(minHeight: 44)
                }.buttonStyle(.bordered)
            }
        }
    }

    private func open(_ kind: ChildKind, _ index: Int) {
        vm.openChild(ChildPage(kind: kind, index: index))
    }

    private func openSystemSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
    }

    @MainActor private func changeReminder(study: Bool = false) async {
        guard !updatingReminder else { return }
        updatingReminder = true
        defer { updatingReminder = false }
        let center = UNUserNotificationCenter.current()
        message = ""
        if study {
            let desired = !studyReminder
            if await StudyReminderSchedule.setEnabled(desired) { studyReminder = desired }
            else { message = "Lexora could not update the study reminder. Check notification permission and try again." }
            return
        }
        let id = "lexora.daily-word"
        if study ? studyReminder : reminders {
            center.removePendingNotificationRequests(withIdentifiers: [id])
            center.removeDeliveredNotifications(withIdentifiers: [id])
            if study { studyReminder = false } else { reminders = false }
            return
        }
        do {
            guard try await center.requestAuthorization(options: [.alert, .sound]) else {
                message = "Notifications are disabled in system settings."
                return
            }
            let content = UNMutableNotificationContent()
            content.title = study ? "A moment at your study desk" : "Word of the Day"
            content.body = study ? "Visit your study plan and revisit a few words." : "Discover a word in Lexora."
            content.sound = .default
            content.userInfo = ["lexoraRoute": study ? "studyPlan" : "dailyWord"]
            let trigger = UNCalendarNotificationTrigger(dateMatching: DateComponents(hour: study ? 18 : 9, minute: 0), repeats: true)
            try await center.add(UNNotificationRequest(identifier: id, content: content, trigger: trigger))
            if study { studyReminder = true } else { reminders = true }
        } catch {
            message = "Lexora could not schedule this reminder."
        }
    }
}

func atlasFamily(_ code:String) -> String {
    switch code {
    case "en","de","nl","sv","no","da","is": return "Germanic"
    case "fr","es","it","pt","ro": return "Romance"
    case "ga","cy","gd": return "Celtic"
    case "pl","cs","ru","uk": return "Slavic"
    case "fi","hu": return "Uralic"
    case "el": return "Hellenic"
    case "tr": return "Turkic"
    case "ar": return "Semitic"
    case "fa": return "Iranian"
    case "hi","bn","ur": return "Indo-Aryan"
    case "ta": return "Dravidian"
    case "ja": return "Japonic"
    case "ko": return "Koreanic"
    case "zh": return "Sinitic"
    case "vi": return "Austroasiatic"
    case "th": return "Kra-Dai"
    case "id": return "Austronesian"
    case "sw": return "Bantu"
    case "la": return "Italic"
    default: return "Not recorded"
    }
}

func atlasScript(_ code:String) -> String {
    switch code {
    case "en","de","nl","sv","no","da","is","fr","es","it","pt","ro","ga","cy","gd","pl","cs","fi","hu","tr","vi","id","sw","la": return "Latin"
    case "ru","uk": return "Cyrillic"
    case "el": return "Greek"
    case "ar": return "Arabic"
    case "fa","ur": return "Perso-Arabic"
    case "hi": return "Devanagari"
    case "bn": return "Bengali"
    case "ta": return "Tamil"
    case "ja": return "Kanji and kana"
    case "ko": return "Hangul"
    case "zh": return "Han"
    case "th": return "Thai"
    default: return "Not recorded"
    }
}

struct NotebookEditor:View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let note:NoteItem
    @State private var title:String
    @State private var text:String
    @State private var links:[String]
    @State private var selection = NSRange(location:0,length:0)
    @State private var query = ""
    @State private var status = ""
    init(note:NoteItem) {
        self.note = note
        _title = State(initialValue:note.title); _text = State(initialValue:note.body)
        _links = State(initialValue:note.linkedWordIds ?? [])
    }
    private var p:LexiconPalette { lexiconPalette(scheme) }
    private var selected:String {
        let value = text as NSString
        guard selection.location <= value.length,selection.length <= value.length-selection.location else { return "" }
        return value.substring(with:selection)
    }
    private func save() { vm.updateNotebook(note.id,title:title,body:text,linkedWordIds:links) }
    private func insert(_ prefix:String,_ suffix:String = "",replacement:String? = nil) {
        let value = text as NSString
        guard selection.location <= value.length,selection.length <= value.length-selection.location else { return }
        let inserted = prefix+(replacement ?? selected)+suffix
        let next = value.replacingCharacters(in:selection,with:inserted)
        guard next.utf16.count <= max(32000,note.body.utf16.count) else { status = "This manuscript has reached its text limit."; return }
        text = next; selection = NSRange(location:selection.location+inserted.utf16.count,length:0)
        save()
    }
    var body:some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .quillInk)
            Text("THE PRIVATE NOTEBOOK").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("First kept: "+note.dateLabel).font(.lexiconLong(14))
            if let updated = note.updatedAt { Text("Last edited: "+updated.formatted(date:.abbreviated,time:.shortened)).font(.lexiconLong(14)) }
            TextField("Title",text:$title).textFieldStyle(.roundedBorder)
                .onChange(of:title) { value in title = String(value.prefix(max(160,note.title.count))); save() }
            VStack(alignment:.leading,spacing:8) {
                ScanManuscriptEditor(text:$text,selection:$selection,ink:UIColor(p.foreground),maxTextUnits:max(32000,note.body.utf16.count),editorLabel:"Your manuscript",allowsAutocorrection:true).frame(minHeight:260)
                Text("\(text.utf16.count) text units · \(text.split(whereSeparator:\.isWhitespace).count) whitespace-delimited words").font(.lexiconBody(12))
                HStack {
                    Button("Bold") { insert("**","**") }.disabled(selected.isEmpty)
                    Button("Italic") { insert("*","*") }.disabled(selected.isEmpty)
                    Button("Quote") { insert("\n> ","\n") }
                }
                Button("Paste at selection") { if let value = UIPasteboard.general.string { insert("",replacement:value) } }
                Text("Formatting uses portable Markdown markers in the note text.").font(.lexiconLong(14))
                Button("Selected Text Companion") {
                    save(); vm.openChild(ChildPage(kind:.translationStudio,key:selected,index:5))
                }.buttonStyle(.bordered).disabled(selected.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || selected.utf16.count > 4096)
            }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:10))
                .overlay(RoundedRectangle(cornerRadius:10).stroke(p.border,lineWidth:1))
            Text("Words tucked into the margin").font(.lexiconDisplay(23))
            ForEach(links,id:\.self) { id in
                let entry = vm.resolveWord(id)
                Text(entry.map { $0.word+" · "+$0.language } ?? "Unavailable dictionary entry: "+id).font(.lexiconLong(16))
                HStack {
                    Button("Read entry") { if let entry { save(); vm.openWord(entry) } }.disabled(entry == nil)
                    Button("Unlink") { links.removeAll { $0 == id }; save() }
                }
            }
            TextField("Find a word to link",text:$query).textFieldStyle(.roundedBorder)
            if !query.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty {
                ForEach(Array(vm.translationEntries(query.trimmingCharacters(in:.whitespacesAndNewlines)).prefix(20)).filter { !links.contains($0.id) }) { entry in
                    Button("Link "+entry.word+" · "+entry.language) { links.append(entry.id); save(); query = "" }
                }
            }
            Button("Save and close notebook") { save(); vm.navigateBack() }.buttonStyle(.borderedProminent)
            Button("Copy manuscript") { UIPasteboard.general.string = title+"\n\n"+text; status = "Note copied." }
            NotebookAttachments(noteId: note.id)
            Text("Edits are kept locally as you write. A blank title retains the last saved name.").font(.lexiconLong(14))
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary).onChange(of:text) { _ in save() }
    }
}

struct StudyVolumeDetails:View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let list:StudyListItem
    @State private var filter = "All words"
    @State private var query = ""
    @State private var adding = false
    @State private var addQuery = ""
    @State private var status = ""
    private var p:LexiconPalette { lexiconPalette(scheme) }
    var body:some View {
        let now = Date()
        let total = list.wordIds.count
        let learned = min(total,max(0,list.completedWords))
        let due = Set(list.wordIds).filter { vm.resolveWord($0) != nil && RecallJournal.due($0,now:now) }.count
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .reader)
            Text("THE STUDY VOLUME").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text(list.title).font(.lexiconDisplay(26))
            if total > 0 { ProgressView(value:Double(learned),total:Double(total)).tint(p.primary) }
            Text("\(learned) of \(total) completed in first practice · \(due) available for review").font(.lexiconLong(16))
            Text("The review journal is shared by word identity across study lists. First-practice completion and recall are separate.").font(.lexiconLong(14))
            Button("Review Session") { vm.openChild(ChildPage(kind:.practice,key:list.id,index:2)) }.buttonStyle(.borderedProminent).disabled(due == 0)
            Picker("Show",selection:$filter) { ForEach(["All words","To learn","Completed","Due for review","Unavailable"],id:\.self) { Text($0).tag($0) } }
            TextField("Find a word in this volume",text:$query).textFieldStyle(.roundedBorder)
            let rows = list.wordIds.enumerated().filter { pair in
                let entry = vm.resolveWord(pair.element)
                guard query.isEmpty || (entry?.word ?? pair.element).localizedCaseInsensitiveContains(query) || entry?.language.localizedCaseInsensitiveContains(query) == true else { return false }
                switch filter {
                case "To learn": return pair.offset >= learned
                case "Completed": return pair.offset < learned
                case "Due for review": return entry != nil && RecallJournal.due(pair.element,now:now)
                case "Unavailable": return entry == nil
                default: return true
                }
            }
            if rows.isEmpty { Text("No words match this view.").font(.lexiconLong(15)) }
            ForEach(rows,id:\.offset) { pair in
                wordCard(pair.element,completed:pair.offset < learned,now:now)
            }
            Button(adding ? "Close word catalogue" : "Add a word to this volume") { adding.toggle() }.buttonStyle(.bordered)
            if adding {
                TextField("Exact word or spelling",text:$addQuery).textFieldStyle(.roundedBorder)
                let candidates = addQuery.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty ?
                    Array(Set(vm.savedWordIds).union(vm.favoriteWordIds)).compactMap { vm.resolveWord($0) } :
                    Array(vm.translationEntries(addQuery.trimmingCharacters(in:.whitespacesAndNewlines)).prefix(20))
                let available = candidates.filter { !list.wordIds.contains($0.id) }
                if available.isEmpty { Text("No additional matching entries.").font(.lexiconLong(15)) }
                ForEach(available) { entry in
                    Button("Add "+entry.word+" · "+entry.language+" · "+entry.partOfSpeechLabel) {
                        status = vm.addWordToStudyList(list.id,wordId:entry.id) ? "Added "+entry.word : "Could not add this entry."
                    }
                }
            }
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
            Text("Resetting first practice does not erase the separate recall journal. Difficulty is not inferred from an unrecorded level.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
    private func wordCard(_ id:String,completed:Bool,now:Date)->some View {
        let entry = vm.resolveWord(id)
        let recall = RecallJournal.record(id)
        return VStack(alignment:.leading,spacing:6) {
            Text(entry?.word ?? "Unavailable entry").font(.lexiconDisplay(22))
            Text((entry?.language ?? id)+" · "+(completed ? "First practice completed" : "To learn")).font(.lexiconLong(15))
            if let recall {
                Text("Remembered without help: \(recall.recalled) of \(recall.attempts) ratings").font(.lexiconLong(15))
                Text("Review: "+(recall.due <= now ? "Due now" : recall.due.formatted(date:.abbreviated,time:.shortened))).font(.lexiconLong(15))
                Text(recall.interval == 0 ? "Current interval: 10 minutes" : "Current interval: \(recall.interval) days").font(.lexiconLong(15))
            } else { Text("No recall rating recorded yet.").font(.lexiconLong(15)) }
            if let entry { Button("Read word profile") { vm.openWord(entry) } }
        }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:10))
            .overlay(RoundedRectangle(cornerRadius:10).stroke(p.border,lineWidth:1))
    }
}

private struct NotebookBackupDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }
    var data: Data
    init(data: Data) { self.data = data }
    init(configuration: ReadConfiguration) throws {
        guard let contents = configuration.file.regularFileContents, contents.count <= 786432 else {
            throw CocoaError(.fileReadTooLarge)
        }
        data = contents
    }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}

private struct PortableNotesBackup: View {
    @EnvironmentObject private var vm: LexiconViewModel
    private struct Backup: Codable {
        let format: String
        let version: Int
        let notes: [PortableNoteRecord]
    }
    @State private var pending: [PortableNoteRecord] = []
    @State private var legacy = false
    @State private var status = ""
    @State private var importing = false
    @State private var exporting = false
    @State private var busy = false
    @State private var document = NotebookBackupDocument(data: Data())

    private var current: [PortableNoteRecord] {
        vm.notes.map { PortableNoteRecord($0).normalized() }
    }

    private func valid(_ entry: PortableNoteRecord) -> Bool {
        (1...160).contains(entry.title.utf16.count) && entry.body.utf16.count <= 32000 &&
        (entry.linkedWordIds ?? []).count <= 1000 &&
        (entry.linkedWordIds ?? []).allSatisfy { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && $0.utf16.count <= 512 } &&
        (entry.attachments ?? []).count <= 5 && (entry.attachments ?? []).allSatisfy(\.valid) && Set((entry.attachments ?? []).map(\.id)).count == (entry.attachments ?? []).count
    }
    private func encode() -> Data? {
        let records = current
        let backup = Backup(format: "lexora-notes", version: 3, notes: records)
        guard (1...1000).contains(records.count), records.allSatisfy(valid),
              let data = try? JSONEncoder().encode(backup),
              let text = String(data: data, encoding: .utf8), text.utf16.count <= 262144 else {
            status = "The notebook exceeds the portable backup limits. Shorten unusually long notes before exporting."
            return nil
        }
        return data
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Keep a private copy of your note text, categories, bookmarks, linked dictionary entries and extracted text attachments. The file is unencrypted; keep it somewhere private. Original note identifiers and dates are not transferred.").font(.lexiconLong(16))
            Text("\(vm.notes.count) notes on this device").font(.lexiconLong(15))
            Button("Save notebook backup file") {
                if let data = encode() { document = NotebookBackupDocument(data: data); exporting = true }
            }.buttonStyle(.borderedProminent).disabled(vm.notes.isEmpty || busy)
            Button("Copy notes backup") {
                if let data = encode(), let text = String(data: data, encoding: .utf8) {
                    UIPasteboard.general.string = text
                    status = "Backup copied. Store it somewhere private."
                }
            }.buttonStyle(.bordered).disabled(vm.notes.isEmpty || busy)
            Text("Restore a notebook").font(.lexiconDisplay(23))
            Button("Open backup file") { importing = true }.buttonStyle(.borderedProminent).disabled(busy)
            Button("Review backup from clipboard") { review(UIPasteboard.general.string) }.buttonStyle(.bordered).disabled(busy)
            if busy { ProgressView("Reading notebook…") }
            if !pending.isEmpty {
                Text("Review your incoming notebook").font(.lexiconDisplay(23))
                Text("\(pending.count) distinct notes · \(pending.reduce(0) { $0 + ($1.linkedWordIds?.count ?? 0) }) vocabulary links").font(.lexiconLong(15))
                Text(legacy ? "This older backup contains note text only. Existing matching notes will be kept." :
                     "Exact matching notes will be skipped. Different copies are added without overwriting local notes. Restored notes receive new local identifiers and today's date.").font(.lexiconLong(14))
                ForEach(Array(pending.prefix(5).enumerated()), id: \.offset) { _, note in
                    Text(note.title).font(.lexiconLong(15))
                }
                if pending.count > 5 { Text("And \(pending.count - 5) more notes.").font(.lexiconLong(14)) }
                Button("Restore missing notes") {
                    let count = vm.restorePortableNotes(pending, legacy: legacy)
                    pending = []
                    status = "Added \(count) notes."
                }.buttonStyle(.borderedProminent).disabled(busy)
                Button("Cancel restore") { pending = [] }.buttonStyle(.bordered)
            }
            if !status.isEmpty { Text(status).font(.lexiconBody(14)) }
        }
        .fileExporter(isPresented: $exporting, document: document, contentType: .json, defaultFilename: "lexora-notebook") { result in
            document = NotebookBackupDocument(data: Data())
            switch result {
            case .success: status = "Notebook backup saved."
            case .failure: status = "The backup could not be written. Your notes are unchanged."
            }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.json, .plainText], onCompletion: importBackup)
    }

    private func importBackup(_ result: Result<URL, Error>) {
        guard case .success(let url) = result else { return }
        pending = []; status = ""; busy = true
        DispatchQueue.global(qos: .userInitiated).async {
            let raw = try? { () -> String in
                let accessed = url.startAccessingSecurityScopedResource()
                defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                let handle = try FileHandle(forReadingFrom: url)
                defer { try? handle.close() }
                var data = Data()
                while let chunk = try handle.read(upToCount: 8192), !chunk.isEmpty {
                    data.append(chunk)
                    guard data.count <= 786432 else { throw CocoaError(.fileReadTooLarge) }
                }
                guard let text = String(data: data, encoding: .utf8) else { throw CocoaError(.fileReadInapplicableStringEncoding) }
                return text
            }()
            DispatchQueue.main.async { busy = false; review(raw) }
        }
    }

    private func review(_ raw: String?) {
        pending = []
        status = ""
        guard let text = raw, text.utf16.count <= 262144,
              let backup = try? JSONDecoder().decode(Backup.self, from: Data(text.utf8)),
              backup.format == "lexora-notes", (1...3).contains(backup.version),
              (1...1000).contains(backup.notes.count) else {
            status = "This is not a supported notes backup, or it exceeds the supported limits."
            return
        }
        let entries = backup.notes.map { raw -> PortableNoteRecord in
            if backup.version == 1 {
                return PortableNoteRecord(category: raw.category, title: raw.title, body: raw.body).normalized()
            }
            if backup.version == 2 {
                return PortableNoteRecord(category: raw.category,title: raw.title,body: raw.body,linkedWordIds: raw.linkedWordIds,bookmarked: raw.bookmarked).normalized()
            }
            return raw.normalized()
        }
        guard (backup.version != 3 || backup.notes.allSatisfy({ $0.attachments != nil })), entries.allSatisfy(valid), backup.version == 1 ||
              backup.notes.allSatisfy({ $0.linkedWordIds != nil && $0.bookmarked != nil }) else {
            status = "This backup contains a note outside the supported limits."
            return
        }
        var seen = Set<PortableNoteRecord>()
        pending = entries.filter { seen.insert($0).inserted }
        legacy = backup.version == 1
    }
}

private struct VocabularyBackup: View {
    @EnvironmentObject private var vm: LexiconViewModel
    private struct Archive: Codable {
        let format: String
        let version: Int
        let vocabulary: PortableVocabulary
    }
    @State private var pending: PortableVocabulary?
    @State private var status = ""
    @State private var importing = false
    @State private var exporting = false
    @State private var busy = false
    @State private var document = NotebookBackupDocument(data: Data())

    private func validWordId(_ value: String) -> Bool {
        !value.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && value.utf16.count <= 512 &&
        !value.contains(",") && !value.contains("\n") && !value.contains("\r") && !value.contains("\0")
    }
    private func valid(_ backup: PortableVocabulary) -> Bool {
        !backup.isEmpty && backup.savedWordIds.count <= 5000 && backup.favoriteWordIds.count <= 5000 &&
        (backup.savedWordIds + backup.favoriteWordIds).allSatisfy(validWordId) &&
        backup.studyLists.count <= 200 && backup.studyLists.allSatisfy {
            !$0.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && $0.title.utf16.count <= 160 &&
            $0.wordIds.count <= 5000 && $0.wordIds.allSatisfy(validWordId) && Set($0.wordIds).count == $0.wordIds.count
        } && backup.templates.count <= 200 && backup.templates.allSatisfy {
            !$0.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && $0.title.utf16.count <= 160 &&
            $0.subtitle.utf16.count <= 2000 && $0.sampleWords.count <= 500 &&
            $0.sampleWords.allSatisfy { (1...512).contains($0.utf16.count) }
        }
    }
    private func encode() -> Data? {
        let value = vm.portableVocabulary()
        guard valid(value),
              let data = try? JSONEncoder().encode(Archive(format: "lexora-vocabulary", version: 1, vocabulary: value)),
              let text = String(data: data, encoding: .utf8), text.utf16.count <= 262144 else {
            status = "The vocabulary record exceeds the portable backup limits."
            return nil
        }
        return data
    }
    private func review(_ raw: String?) {
        pending = nil
        status = ""
        guard let raw, raw.utf16.count <= 262144,
              let archive = try? JSONDecoder().decode(Archive.self, from: Data(raw.utf8)),
              archive.format == "lexora-vocabulary", archive.version == 1, valid(archive.vocabulary) else {
            status = "This file is not a supported vocabulary backup, or exceeds its limits."
            return
        }
        var saved = Set<String>(), favorites = Set<String>(), lists = Set<PortableStudyList>(), templates = Set<PortableTemplate>()
        let value = archive.vocabulary
        pending = PortableVocabulary(savedWordIds: value.savedWordIds.filter { saved.insert($0).inserted },
            favoriteWordIds: value.favoriteWordIds.filter { favorites.insert($0).inserted },
            studyLists: value.studyLists.map { PortableStudyList(title: $0.title.trimmingCharacters(in: .whitespacesAndNewlines), wordIds: $0.wordIds) }.filter { lists.insert($0).inserted },
            templates: value.templates.map { PortableTemplate(title: $0.title.trimmingCharacters(in: .whitespacesAndNewlines),
                subtitle: $0.subtitle, category: $0.category, starred: $0.starred, sampleWords: $0.sampleWords) }.filter { templates.insert($0).inserted })
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Transfer saved words, favourites, custom lists and templates between installations. This unencrypted file does not include notes, built-in list changes, recall history, completion counters or imported books.").font(.lexiconLong(16))
            Button("Save vocabulary backup file") {
                if let data = encode() { document = NotebookBackupDocument(data: data); exporting = true }
            }.buttonStyle(.borderedProminent).disabled(vm.portableVocabulary().isEmpty || busy)
            Button("Copy vocabulary backup") {
                if let data = encode(), let text = String(data: data, encoding: .utf8) {
                    UIPasteboard.general.string = text
                    status = "Vocabulary backup copied."
                }
            }.buttonStyle(.bordered).disabled(vm.portableVocabulary().isEmpty || busy)
            Text("Restore vocabulary").font(.lexiconDisplay(23))
            Button("Open vocabulary backup file") { importing = true }.buttonStyle(.borderedProminent).disabled(busy)
            Button("Review vocabulary from clipboard") { review(UIPasteboard.general.string) }.buttonStyle(.bordered).disabled(busy)
            if busy { ProgressView("Reading vocabulary…") }
            if let backup = pending {
                Text("Review incoming vocabulary").font(.lexiconDisplay(23))
                Text("\(backup.savedWordIds.count) saved words · \(backup.favoriteWordIds.count) favourites · \(backup.studyLists.count) study lists · \(backup.templates.count) templates").font(.lexiconLong(15))
                Text("Exact matches are skipped. Existing records and progress are not overwritten. New lists begin at zero progress; references remain linked by dictionary ID even when their dictionary is unavailable.").font(.lexiconLong(14))
                ForEach(Array(backup.studyLists.prefix(5).enumerated()), id: \.offset) { _, list in
                    Text(list.title + " · \(list.wordIds.count) words").font(.lexiconLong(15))
                }
                ForEach(Array(backup.templates.prefix(5).enumerated()), id: \.offset) { _, template in
                    Text(template.title + " · " + template.category.rawValue).font(.lexiconLong(15))
                }
                Button("Merge vocabulary") {
                    let result = vm.restorePortableVocabulary(backup)
                    pending = nil
                    status = "Added \(result.saved) saved words, \(result.favorites) favourites, \(result.lists) lists and \(result.templates) templates."
                }.buttonStyle(.borderedProminent).disabled(busy)
                Button("Cancel restore") { pending = nil }.buttonStyle(.bordered)
            }
            if !status.isEmpty { Text(status).font(.lexiconBody(14)) }
        }
        .fileExporter(isPresented: $exporting, document: document, contentType: .json, defaultFilename: "lexora-vocabulary") { result in
            document = NotebookBackupDocument(data: Data())
            switch result {
            case .success: status = "Vocabulary backup saved."
            case .failure: status = "Unable to write the backup. Your library is unchanged."
            }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.json, .plainText], onCompletion: importBackup)
    }
    private func importBackup(_ result: Result<URL, Error>) {
        guard case .success(let url) = result else { return }
        pending = nil; status = ""; busy = true
        DispatchQueue.global(qos: .userInitiated).async {
            let raw = try? { () -> String in
                let accessed = url.startAccessingSecurityScopedResource()
                defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                let handle = try FileHandle(forReadingFrom: url)
                defer { try? handle.close() }
                var data = Data()
                while let chunk = try handle.read(upToCount: 8192), !chunk.isEmpty {
                    data.append(chunk)
                    guard data.count <= 786432 else { throw CocoaError(.fileReadTooLarge) }
                }
                guard let text = String(data: data, encoding: .utf8) else { throw CocoaError(.fileReadInapplicableStringEncoding) }
                return text
            }()
            DispatchQueue.main.async { busy = false; review(raw) }
        }
    }
}


private struct ManuscriptCopyDocument:FileDocument {
    static var readableContentTypes:[UTType]{[.json]}
    var data:Data
    init(data:Data){self.data=data}
    init(configuration:ReadConfiguration)throws{
        guard let bytes=configuration.file.regularFileContents,bytes.count<=8*1024*1024 else{throw CocoaError(.fileReadTooLarge)}
        data=bytes
    }
    func fileWrapper(configuration:WriteConfiguration)throws->FileWrapper{FileWrapper(regularFileWithContents:data)}
}
private struct ManuscriptStorage: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var pendingId: String?
    @State private var clearAll = false
    @State private var confirming = false
    @State private var status = ""
    @State private var incoming:TranslationManuscript?
    @State private var busy=false
    @State private var importing=false
    @State private var exporting=false
    @State private var document=ManuscriptCopyDocument(data:Data())
    var body: some View {
        let palette = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 12) {
            Text("THE PRIVATE ARCHIVE").font(.lexiconDisplay(23))
            Text("Export a complete working manuscript, including unsaved changes, to an unencrypted file. Restoring creates a new private volume; it never replaces an existing manuscript.").font(.lexiconLong(15))
            Button("Choose manuscript copy"){importing=true}.buttonStyle(.bordered).disabled(busy || incoming != nil || vm.manuscripts.count>=8)
            if let incoming {
                Text(incoming.name).font(.lexiconDisplay(22))
                Text("\(incoming.sections.count) leaves · \(incoming.translatedSections.count) translations · \(incoming.notes.count) annotations · \(incoming.bookmarks.count) bookmarks").font(.lexiconLong(15))
                Button("Restore as new private volume"){
                    if vm.restoreManuscriptCopy(incoming){self.incoming=nil;status="A new private manuscript was restored."}
                    else{status="Unable to restore the copy within the eight-volume storage limit."}
                }.buttonStyle(.borderedProminent).disabled(busy || vm.manuscripts.count>=8)
                Button("Discard import"){self.incoming=nil}
            }
            if busy{ProgressView("Reading manuscript…")}
            Text("Only manuscripts you explicitly keep are restored after restart. Their snapshots include supplied translations, notes, bookmarks and reading position. These files are excluded from iOS system backup.").font(.lexiconLong(16))
            Text("\(vm.keptManuscriptIds.count) saved · \(vm.manuscripts.count - vm.keptManuscriptIds.count) session only").font(.lexiconLong(15))
            if vm.manuscriptStorageWarning {
                Text("Some saved files could not be read. They remain in private storage. Removing the entire archive also removes these unreadable files.").font(.lexiconLong(14))
            }
            if vm.manuscripts.isEmpty { Text("No readable manuscripts on the desk.").font(.lexiconLong(15)) }
            ForEach(vm.manuscripts) { manuscript in
                let kept = vm.keptManuscriptIds.contains(manuscript.id)
                let changed = vm.dirtyManuscriptIds.contains(manuscript.id)
                VStack(alignment: .leading, spacing: 6) {
                    Text(manuscript.name).font(.lexiconDisplay(20))
                    Text("\(manuscript.sections.count) leaves · " + (!kept ? "Session only" : changed ? "Unsaved changes" : "Saved on this device")).font(.lexiconLong(15))
                    Button("Document Translation Import") { vm.openChild(ChildPage(kind: .translationStudio, key: manuscript.id, index: 3)) }.buttonStyle(.bordered)
                    Button("Export complete manuscript copy"){
                        do{document=ManuscriptCopyDocument(data:try ManuscriptShelf.exportCopy(manuscript));exporting=true}
                        catch{status="The manuscript exceeds the portable limits."}
                    }.buttonStyle(.bordered).disabled(busy)
                    Button("Remove manuscript",role: .destructive) { pendingId = manuscript.id; clearAll = false; confirming = true }.disabled(busy)
                }.padding(12).frame(maxWidth: .infinity,alignment: .leading)
                    .background(palette.card,in: RoundedRectangle(cornerRadius: 12))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(palette.border,lineWidth: 1))
            }
            Button("Remove entire manuscript archive",role: .destructive) {
                pendingId = nil; clearAll = true; confirming = true
            }.buttonStyle(.bordered).disabled(busy || (vm.manuscripts.isEmpty && !vm.manuscriptStorageWarning))
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }
        .fileExporter(isPresented:$exporting,document:document,contentType:.json,defaultFilename:"lexora-manuscript.json"){result in
            document=ManuscriptCopyDocument(data:Data())
            switch result{case .success:status="Manuscript copy exported.";case .failure:status="Unable to write the manuscript copy."}
        }
        .fileImporter(isPresented:$importing,allowedContentTypes:[.json,.plainText]){result in
            guard case .success(let url)=result else{return}
            busy=true;incoming=nil;status=""
            DispatchQueue.global(qos:.userInitiated).async{
                let access=url.startAccessingSecurityScopedResource();defer{if access{url.stopAccessingSecurityScopedResource()}}
                let loaded=try? {()->TranslationManuscript in
                    let handle=try FileHandle(forReadingFrom:url);defer{try? handle.close()}
                    var bytes=Data()
                    while let chunk=try handle.read(upToCount:16384),!chunk.isEmpty{
                        guard chunk.count<=8*1024*1024-bytes.count else{throw CocoaError(.fileReadTooLarge)}
                        bytes.append(chunk)
                    }
                    return try ManuscriptShelf.readCopy(bytes)
                }()
                DispatchQueue.main.async{busy=false;incoming=loaded;if loaded==nil{status="Invalid or unsupported manuscript copy."}}
            }
        }
        .inlineConfirmation(clearAll ? "Remove the entire archive?" : "Remove this manuscript?",isPresented: $confirming,titleVisibility: .visible) {
            Button("Remove",role: .destructive) { confirming = false; 
                let success = clearAll ? vm.clearManuscriptShelf() : pendingId.map { vm.removeManuscript($0) } ?? false
                status = success ? "Manuscript data removed." : "Unable to remove all selected data. Please retry."
                pendingId = nil; clearAll = false
            }
            Button("Cancel",role: .cancel) { confirming = false;  pendingId = nil; clearAll = false }
        } message: {
            Text("The selected manuscript data, including saved snapshots and unsaved session changes, will be removed. Original files, separate reading-library copies and notebook entries are unchanged.")
        }
    }
}


/// Weekly local notifications, serialized so rapid preference changes cannot restore stale schedules.
@MainActor
enum StudyReminderSchedule {
    private static let prefix = "lexora.study-reminder"
    private static let key = "lexora.study-reminder.enabled"
    private static let hourKey = "lexora.study-reminder.hour"
    private static let minuteKey = "lexora.study-reminder.minute"
    private static let weekdays = ["Sun","Mon","Tue","Wed","Thu","Fri","Sat"]
    private static let identifiers = [prefix] + (1...7).map { prefix + "." + String($0) }
    private static var tail: Task<Bool,Never>?
    static var chosenDays: [String] {
        let saved = UserDefaults.standard.string(forKey:"lexora.learning.practiceDays") ?? "Mon,Tue,Wed,Thu,Fri,Sat,Sun"
        let chosen = Set(saved.split(separator:",").map(String.init))
        return ["Mon","Tue","Wed","Thu","Fri","Sat","Sun"].filter { chosen.contains($0) }
    }
    static var time: Date {
        let defaults = UserDefaults.standard
        let hour = min(23,max(0,defaults.object(forKey:hourKey) as? Int ?? 18))
        let minute = min(59,max(0,defaults.object(forKey:minuteKey) as? Int ?? 0))
        return Calendar.current.date(bySettingHour:hour,minute:minute,second:0,of:Date()) ?? Date()
    }
    static func enabled() async -> Bool {
        let defaults = UserDefaults.standard
        if defaults.object(forKey:key) != nil { return defaults.bool(forKey:key) }
        let pending = await UNUserNotificationCenter.current().pendingNotificationRequests()
        if defaults.object(forKey:key) != nil { return defaults.bool(forKey:key) }
        let value = pending.contains { identifiers.contains($0.identifier) }
        defaults.set(value,forKey:key)
        return value
    }
    private static func enqueue(_ work: @escaping @MainActor () async -> Bool) async -> Bool {
        let previous = tail
        let next = Task { @MainActor in
            if let previous { _ = await previous.value }
            return await work()
        }
        tail = next
        return await next.value
    }
    private static func apply(enabled: Bool) async -> Bool {
        let center = UNUserNotificationCenter.current()
        if !enabled {
            center.removePendingNotificationRequests(withIdentifiers:identifiers)
            center.removeDeliveredNotifications(withIdentifiers:identifiers)
            return true
        }
        let chosen = Set(chosenDays)
        let components = Calendar.current.dateComponents([.hour,.minute],from:time)
        let desired = weekdays.enumerated().filter { chosen.contains($0.element) }
        do {
            for (index,_) in desired {
                let content = UNMutableNotificationContent()
                content.title = "A moment at your study desk"
                content.body = "Visit your study plan and revisit a few words."
                content.sound = .default
                content.userInfo = ["lexoraRoute":"studyPlan"]
                let trigger = UNCalendarNotificationTrigger(dateMatching:DateComponents(hour:components.hour,minute:components.minute,weekday:index+1),repeats:true)
                try await center.add(UNNotificationRequest(identifier:prefix + "." + String(index+1),content:content,trigger:trigger))
            }
            let keep = Set(desired.map { prefix + "." + String($0.offset+1) })
            center.removePendingNotificationRequests(withIdentifiers:identifiers.filter { !keep.contains($0) })
            return true
        } catch { return false }
    }
    static func refresh() async -> Bool {
        await enqueue {
            let active = await enabled()
            return await apply(enabled:active)
        }
    }
    static func setEnabled(_ desired: Bool) async -> Bool {
        await enqueue {
            if desired {
                do { guard try await UNUserNotificationCenter.current().requestAuthorization(options:[.alert,.sound]) else { return false } }
                catch { return false }
            }
            let old = await enabled()
            guard await apply(enabled:desired) else {
                _ = await apply(enabled:old)
                return false
            }
            UserDefaults.standard.set(desired,forKey:key)
            return true
        }
    }
    static func setTime(_ date: Date) async -> Bool {
        await enqueue {
            let defaults = UserDefaults.standard
            let previous = Calendar.current.dateComponents([.hour,.minute],from:time)
            let value = Calendar.current.dateComponents([.hour,.minute],from:date)
            defaults.set(value.hour ?? 18,forKey:hourKey)
            defaults.set(value.minute ?? 0,forKey:minuteKey)
            let active = await enabled()
            if await apply(enabled:active) { return true }
            defaults.set(previous.hour ?? 18,forKey:hourKey)
            defaults.set(previous.minute ?? 0,forKey:minuteKey)
            _ = await apply(enabled:active)
            return false
        }
    }
}


struct NotebookAttachments: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let noteId: String
    @State private var choosing = false
    @State private var busy = false
    @State private var pending: NoteAttachment?
    @State private var status = ""
    private var attachments: [NoteAttachment] { vm.notes.first { $0.id == noteId }?.attachments ?? [] }
    var body: some View {
        VStack(alignment: .leading,spacing: 10) {
            Text("Leaves tucked into the notebook").font(.lexiconDisplay(23))
            Text("Keep up to five extracted text attachments with this note. Text, Markdown, supported PDFs, EPUB and DOCX are accepted. Each attachment is limited to 16,384 text units; original files and layout are not kept.").font(.lexiconLong(15))
            ForEach(attachments) { attachment in
                Button(attachment.name) { vm.openChild(ChildPage(kind: .note,key: noteId,index: 1,attachmentId: attachment.id)) }.buttonStyle(.bordered)
            }
            Button("Import a text attachment") { choosing = true }.buttonStyle(.bordered)
                .disabled(busy || attachments.count >= 5 || pending != nil)
            if busy { ProgressView("Reading attachment…") }
            if let item = pending {
                Text("Review attachment").font(.lexiconDisplay(20))
                Text(item.name + " · " + item.sourceDescription).font(.lexiconLong(15))
                Text(String(item.text.prefix(1200)) + (item.text.count > 1200 ? "…" : "")).font(.lexiconLong(15))
                Button("Keep attachment") {
                    if vm.addNoteAttachment(noteId,name: item.name,text: item.text,description: item.sourceDescription) {
                        pending = nil; status = "Attachment kept in your notebook."
                    } else { status = "Unable to keep this attachment. It may already exist, or the note is full." }
                }.buttonStyle(.borderedProminent)
                Button("Cancel import") { pending = nil }.buttonStyle(.bordered)
            }
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }
        .fileImporter(isPresented: $choosing,allowedContentTypes: readingDocumentTypes) { result in
            guard case .success(let url) = result else { return }
            busy = true; status = ""; pending = nil
            DispatchQueue.global(qos: .userInitiated).async {
                let loaded = Result<NoteAttachment,Error> {
                    let item = try importReadingText(url)
                    let name = boundedEditorText(url.lastPathComponent,limit: 240)
                    let attachment = NoteAttachment(id: UUID().uuidString,name: name.isEmpty ? "Imported text" : name,
                        text: item.text,sourceDescription: item.description)
                    guard attachment.valid else { throw ReadingImportFailure(message: "Choose an attachment containing at most 16,384 text units.") }
                    return attachment
                }
                DispatchQueue.main.async {
                    busy = false
                    switch loaded {
                    case .success(let attachment): pending = attachment
                    case .failure(let error): status = (error as? ReadingImportFailure)?.message ?? "Unable to import this text attachment."
                    }
                }
            }
        }
    }
}

struct NotebookAttachmentDetail: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let noteId: String
    let attachmentId: String?
    @State private var removing = false
    @State private var status = ""
    private var attachment: NoteAttachment? {
        vm.notes.first { $0.id == noteId }?.attachments?.first { $0.id == attachmentId }
    }
    var body: some View {
        VStack(alignment: .leading,spacing: 12) {
            if let attachment {
                Text(attachment.name).font(.lexiconDisplay(28))
                Text(attachment.sourceDescription).font(.lexiconLong(15))
                Text(attachment.text).font(.lexiconLong(17)).textSelection(.enabled)
                Button("Copy attachment text") { UIPasteboard.general.string = attachment.text; status = "Attachment text copied." }.buttonStyle(.bordered)
                ShareLink(item: attachment.text).buttonStyle(.bordered)
                Button("Selected Text Companion") {
                    let text = boundedEditorText(attachment.text,limit: 4096)
                    vm.openChild(ChildPage(kind: .translationStudio,key: text,index: 5,inputTruncated: text.utf16.count < attachment.text.utf16.count))
                }.buttonStyle(.bordered)
                Button("Remove attachment",role: .destructive) { removing = true }
                if removing {
                    Text("Remove this extracted text from the notebook? The original file and the note itself remain unchanged.").font(.lexiconLong(15))
                    Button("Confirm removal",role: .destructive) {
                        if vm.removeNoteAttachment(noteId,attachmentId: attachment.id) { vm.navigateBack() }
                        else { status = "This attachment could not be removed." }
                    }.buttonStyle(.bordered)
                    Button("Keep attachment") { removing = false }
                }
                if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
            } else { Text("This attachment is no longer available.").font(.lexiconLong(16)) }
        }
    }
}


private struct RecallBackupDocument:FileDocument {
    static var readableContentTypes:[UTType] { [.json] }
    var data:Data
    init(data:Data){self.data=data}
    init(configuration:ReadConfiguration)throws {
        guard let bytes=configuration.file.regularFileContents,bytes.count<=recallBackupLimit else {throw CocoaError(.fileReadTooLarge)}
        data=bytes
    }
    func fileWrapper(configuration:WriteConfiguration)throws->FileWrapper {FileWrapper(regularFileWithContents:data)}
}
private struct RecallBackupForm:View {
    @State private var count=RecallJournal.backupCount()
    @State private var busy=false
    @State private var importing=false
    @State private var exporting=false
    @State private var document=RecallBackupDocument(data:Data())
    @State private var pending:Data?
    @State private var preview:(Int,Int)?
    @State private var status=""
    var body:some View {
        VStack(alignment:.leading,spacing:12) {
            Text("A record of remembrance").font(.lexiconDisplay(25))
            Text("Keep per-word self-assessed ratings, repetition intervals and review dates. This unencrypted file does not include study lists, daily activity totals, or unfinished review queues. Restore your vocabulary separately.").font(.lexiconLong(16))
            Text("\(count) recorded words · up to 10,000 records and 4 MiB per file").font(.lexiconLong(14))
            Button("Export learning journal") {
                do {document=RecallBackupDocument(data:try RecallJournal.backupBytes());exporting=true}
                catch {status="The journal contains unreadable records or exceeds the backup limit. Existing data is unchanged."}
            }.buttonStyle(.borderedProminent).disabled(busy || count==0)
            Button("Choose journal backup"){importing=true}.buttonStyle(.bordered).disabled(busy)
            if busy {ProgressView("Reading journal…")}
            if let preview {
                Text("Review the journal").font(.lexiconDisplay(22))
                Text("\(preview.0) records · \(preview.1) not already on this device. Existing records are never overwritten; dictionary references may remain unresolved until their catalogue is installed.").font(.lexiconLong(15))
                Button("Restore missing ratings"){
                    guard let pending else{return}
                    do {
                        let restored=try RecallJournal.restoreBackup(pending)
                        count=RecallJournal.backupCount();status="\(restored) missing records restored.";self.pending=nil;self.preview=nil
                    } catch {status="Restore failed. Check the journal size and available storage."}
                }.buttonStyle(.borderedProminent).disabled(busy || preview.1==0)
                Button("Discard backup preview"){pending=nil;self.preview=nil}.buttonStyle(.bordered)
            }
            if !status.isEmpty{Text(status).font(.lexiconLong(14))}
        }
        .fileExporter(isPresented:$exporting,document:document,contentType:.json,defaultFilename:"lexora-learning-journal.json"){result in
            document=RecallBackupDocument(data:Data())
            switch result {case .success:status="Learning journal backup saved.";case .failure:status="Could not write the backup file."}
        }
        .fileImporter(isPresented:$importing,allowedContentTypes:[.json,.plainText]){result in
            guard case .success(let url)=result else{return}
            pending=nil;preview=nil;status="";busy=true
            DispatchQueue.global(qos:.userInitiated).async {
                let access=url.startAccessingSecurityScopedResource()
                defer{if access{url.stopAccessingSecurityScopedResource()}}
                let data:Data?=(try? {
                    let handle=try FileHandle(forReadingFrom:url)
                    defer{try? handle.close()}
                    var bytes=Data()
                    while let chunk=try handle.read(upToCount:8192),!chunk.isEmpty{
                        guard chunk.count<=recallBackupLimit-bytes.count else{throw CocoaError(.fileReadTooLarge)}
                        bytes.append(chunk)
                    }
                    _=try RecallArchive.decode(bytes)
                    return bytes
                }())
                DispatchQueue.main.async {
                    busy=false
                    if let data,let summary=try? RecallJournal.previewBackup(data){pending=data;preview=summary}
                    else{status="This is not a supported learning journal backup or exceeds its limits."}
                }
            }
        }
    }
}


private let shelfBackupBytes=4*1024*1024
private let noteReferencePrefix="unresolved-note:"
private typealias ArchivedShelf=PersonalCollections.Shelf
private func notebookFingerprint(_ note:NoteItem)->String {
    let row=PortableNoteRecord(note).normalized()
    var digest=SHA256()
    func field(_ value:String){
        let bytes=Data(value.utf8)
        digest.update(data:Data((String(bytes.count)+":").utf8));digest.update(data:bytes)
    }
    field("lexora-note-link-v1");field(row.category.rawValue);field(row.title);field(row.body);field(row.bookmarked==true ? "1" : "0")
    let ids=Array(Set(row.linkedWordIds ?? [])).sorted{$0.utf8.lexicographicallyPrecedes($1.utf8)}
    field(String(ids.count));ids.forEach(field)
    let attachments=row.attachments ?? []
    field(String(attachments.count));attachments.forEach{field($0.id);field($0.name);field($0.text);field($0.sourceDescription)}
    return digest.finalize().map{String(format:"%02x",$0)}.joined()
}
private struct CollectionNoteLinks {
    let signatures:[String:String]
    let bySignature:[String:[String]]
    init(_ notes:[NoteItem]){
        var result:[String:String]=[:];notes.forEach{result[$0.id]=notebookFingerprint($0)}
        signatures=result;bySignature=Dictionary(grouping:result.keys,by:{result[$0] ?? ""})
    }
    func portable(_ id:String)->String{
        id.hasPrefix(noteReferencePrefix) ? id : noteReferencePrefix+(signatures[id] ?? "-")+":"+id
    }
    func resolve(_ ref:String)->String{
        guard ref.hasPrefix(noteReferencePrefix) else{return ref}
        let parts=ref.dropFirst(noteReferencePrefix.count).split(separator:":",maxSplits:1,omittingEmptySubsequences:false)
        guard parts.count==2,parts[0].count==64,!parts[1].isEmpty else{return ref}
        let hash=String(parts[0]),id=String(parts[1])
        if signatures[id]==hash{return id}
        if let matches=bySignature[hash],matches.count==1{return matches[0]}
        return ref
    }
}
private struct CollectionArchive:Codable {
    let format:String
    let version:Int
    let collections:[ArchivedShelf]
    static func read(_ data:Data)throws->Self{
        guard (1...shelfBackupBytes).contains(data.count),let archive=try? JSONDecoder().decode(Self.self,from:data),
            archive.format=="lexora-collections",archive.version==1,(1...100).contains(archive.collections.count),
            archive.collections.allSatisfy(\.validForBackup),Set(archive.collections.map(\.id)).count==archive.collections.count,
            archive.collections.allSatisfy({row in (row.notes ?? []).allSatisfy{ref in
                guard ref.hasPrefix(noteReferencePrefix) else{return false}
                let parts=ref.dropFirst(noteReferencePrefix.count).split(separator:":",maxSplits:1,omittingEmptySubsequences:false)
                return parts.count==2 && !parts[1].isEmpty && (parts[0]=="-" || parts[0].range(of:"^[0-9a-f]{64}$",options:.regularExpression) != nil)
            }}) else{throw CocoaError(.fileReadCorruptFile)}
        return archive
    }
    static func write(_ rows:[ArchivedShelf],links:CollectionNoteLinks)throws->Data {
        let exported=rows.map{row->ArchivedShelf in
            var item=row;var seen=Set<String>()
            item.notes=(row.notes ?? []).map(links.portable).filter{seen.insert($0).inserted}
            item.phrases=row.phrases ?? [];item.category=row.category ?? "Personal";item.language=row.language ?? "";item.cover=row.cover ?? "Sage"
            return item
        }
        guard !exported.isEmpty,exported.allSatisfy(\.validForBackup) else{throw CocoaError(.fileReadCorruptFile)}
        let data=try JSONEncoder().encode(Self(format:"lexora-collections",version:1,collections:exported))
        guard data.count<=shelfBackupBytes else{throw CocoaError(.fileWriteUnknown)}
        return data
    }
}
private struct CollectionBackupForm:View {
    @EnvironmentObject private var vm:LexiconViewModel
    @State private var rows=try? ArchivedShelf.checkedLoad()
    @State private var pending:[ArchivedShelf]?
    @State private var busy=false
    @State private var importing=false
    @State private var exporting=false
    @State private var document=RecallBackupDocument(data:Data())
    @State private var status=""
    var body:some View {
        VStack(alignment:.leading,spacing:12){
            Text("The bookcase, carried with you").font(.lexiconDisplay(25))
            Text("Export named collections, binding colours and exact dictionary references. Linked notebook notes are represented by content fingerprints, not their contents. Restore notebook notes separately, then relink them. Keep the unencrypted backup private.").font(.lexiconLong(16))
            if let rows {
                Text("\(rows.count) collections · 100 collections and 4 MiB maximum").font(.lexiconLong(14))
                Button("Export collection backup"){
                    do{document=RecallBackupDocument(data:try CollectionArchive.write(ArchivedShelf.checkedLoad(),links:CollectionNoteLinks(vm.notes)));exporting=true}
                    catch{status="Unable to export the complete bookcase within its limits."}
                }.buttonStyle(.borderedProminent).disabled(busy || rows.isEmpty)
                Button("Choose collection backup"){importing=true}.buttonStyle(.bordered).disabled(busy)
                if let pending {
                    let ids=Set(rows.map(\.id)),missing=pending.filter{!ids.contains($0.id)}
                    Text("\(pending.count) collections · \(missing.count) new · \(pending.count-missing.count) existing IDs skipped. Existing collections will not be overwritten.").font(.lexiconLong(15))
                    Button("Restore new collections"){
                        do {
                            let current=try ArchivedShelf.checkedLoad(),ids=Set(current.map(\.id)),links=CollectionNoteLinks(vm.notes)
                            let additions=pending.filter{!ids.contains($0.id)}.map{row->ArchivedShelf in
                                var item=row;var seen=Set<String>()
                                item.notes=(row.notes ?? []).map(links.resolve).filter{seen.insert($0).inserted}
                                return item
                            }
                            let next=current+additions
                            guard ArchivedShelf.save(next) else{throw CocoaError(.fileWriteUnknown)}
                            self.rows=next;self.pending=nil
                            let unresolved=additions.reduce(0){$0+($1.notes ?? []).filter{$0.hasPrefix(noteReferencePrefix)}.count}
                            status="\(additions.count) collections restored · \(unresolved) unresolved note references retained."
                        }catch{status="Unable to restore collections. Existing records are unchanged."}
                    }.buttonStyle(.borderedProminent).disabled(busy || missing.isEmpty || ids.count+missing.count>100)
                    Button("Discard backup preview"){self.pending=nil}
                }
                let unresolved=rows.reduce(0){$0+($1.notes ?? []).filter{$0.hasPrefix(noteReferencePrefix)}.count}
                Text("\(unresolved) unresolved imported note references. Relinking uses the exact original ID with matching content, or a unique matching fingerprint.").font(.lexiconLong(15))
                Button("Relink restored notebook notes"){
                    do {
                        let current=try ArchivedShelf.checkedLoad(),links=CollectionNoteLinks(vm.notes)
                        var repaired=0
                        let next=current.map{row->ArchivedShelf in
                            var item=row;var seen=Set<String>()
                            item.notes=(row.notes ?? []).map{ref in
                                let id=links.resolve(ref);if id != ref{repaired+=1};return id
                            }.filter{seen.insert($0).inserted}
                            return item
                        }
                        guard ArchivedShelf.save(next) else{throw CocoaError(.fileWriteUnknown)}
                        self.rows=next;status="\(repaired) note references relinked. Ambiguous or unavailable matches remain unresolved."
                    }catch{status="Unable to save note links."}
                }.buttonStyle(.bordered).disabled(busy || unresolved==0)
            }else{Text("The existing collection store is unreadable. It has not been overwritten.").font(.lexiconLong(15))}
            if busy{ProgressView("Reading archive…")}
            if !status.isEmpty{Text(status).font(.lexiconLong(14))}
        }
        .fileExporter(isPresented:$exporting,document:document,contentType:.json,defaultFilename:"lexora-collections.json"){result in
            document=RecallBackupDocument(data:Data())
            switch result{case .success:status="Collection backup saved.";case .failure:status="Could not write the backup."}
        }
        .fileImporter(isPresented:$importing,allowedContentTypes:[.json,.plainText]){result in
            guard case .success(let url)=result else{return}
            pending=nil;busy=true;status=""
            DispatchQueue.global(qos:.userInitiated).async{
                let access=url.startAccessingSecurityScopedResource();defer{if access{url.stopAccessingSecurityScopedResource()}}
                let loaded=try? {()->[ArchivedShelf] in
                    let handle=try FileHandle(forReadingFrom:url);defer{try? handle.close()}
                    var data=Data()
                    while let chunk=try handle.read(upToCount:8192),!chunk.isEmpty{
                        guard chunk.count<=shelfBackupBytes-data.count else{throw CocoaError(.fileReadTooLarge)}
                        data.append(chunk)
                    }
                    return try CollectionArchive.read(data).collections
                }()
                DispatchQueue.main.async{busy=false;pending=loaded;if loaded==nil{status="This collection backup is invalid or exceeds its limits."}}
            }
        }
    }
}

private struct QuietArtworkControl:View {
    @EnvironmentObject private var theme:LexiconThemeState
    var body:some View {
        VStack(alignment:.leading,spacing:8){
            Text("Illustration intensity").font(.lexiconDisplay(22))
            Toggle("Quiet Artwork",isOn:$theme.quietArtwork)
            Text("Shorter shared page illustrations, fewer secondary engravings and no interior paper texture. The countryside palette and original artwork are retained; return to full illustrations at any time.").font(.lexiconLong(15))
        }
    }
}
private struct HelpEntry:Identifiable {
    let topic:String
    let question:String
    let answer:String
    let kind:ChildKind
    let index:Int
    var id:String{question}
}
private let helpGuideKeys=["translation","communication","documents","text-selection","writing","reading","languages","offline-storage","study","personal-library","profile","privacy","backup","accessibility","reminders"]
private let helpGuideSteps:[[String]]=[
    ["Select the source and destination languages.","Enter a passage and check whether the device supports the requested translation pair.","Read the result beside the original before copying or keeping it."],
    ["Choose the languages of both participants.","Check the recognized or typed text before accepting a turn.","Keep a named conversation snapshot only when you want it retained."],
    ["Choose an image or a supported document from the acquisition controls.","Review the extracted text and correct recognition errors.","Keep the reviewed text in the library, or send it to the translation tools."],
    ["Select text with the host application's native selection controls.","Choose Lexicon where the operating system makes the action available, or share the selection.","Review the result; copy it back if the host does not permit replacement."],
    ["Open a draft or enter text in an editorial tool.","Review recorded alternatives and supported checks one at a time.","Keep only edits you accept; save the resulting draft separately."],
    ["Open a kept volume from the library.","Search Within a Volume or open Highlights & Reading Notes to return to a section.","Use Parallel Reading for aligned pairs and review generated translations before accepting them."],
    ["Open the language directory and choose a language.","Check the installed catalogue coverage and recorded entries.","Choose a preferred translation direction without assuming every word has an equivalent."],
    ["Inspect available catalogue resources and local storage.","Select a trusted staged catalogue folder with its database and metadata.","Wait for integrity verification before using the newly installed catalogue."],
    ["Choose a study list or create one from kept entries.","Recall the meaning before revealing the recorded answer.","Record your own recall rating and return for the next scheduled review."],
    ["Create a named collection or open an existing one.","Add references to words, phrases or notes.","Remove a reference without deleting the underlying record; restore notebook records before collection links."],
    ["Open the local profile.","Set your preferred languages and personal details.","Export portable backups separately before moving to another device."],
    ["Open Privacy & Data Control.","Choose independently whether to record recent searches or viewed words.","Review deletion actions and keep only the history you want."],
    ["Choose Backup & Restore for the records you want to transfer.","Export the archive to a private location; these archives are not encrypted.","Review the import contents before restoring, and restore linked records in the appropriate order."],
    ["Choose reading size, spacing and appearance in Reading Preferences.","Enable Quiet Artwork for a less decorated reading surface.","Use system accessibility settings for additional display and assistive controls."],
    ["Choose a daily study goal and practice days.","Set the local reminder time in Notifications & Reminders.","Allow system notification permission; exact delivery depends on the operating system."]
]
private let helpGuideRelated=[[6,2],[0,11],[5,0],[0,11],[9,5],[2,13],[7,0],[6,12],[14,9],[12,8],[6,12],[12,10],[9,11],[5,10],[8,13]]
func helpArticleTitle(_ key:String)->String{
    guard let n=helpGuideKeys.firstIndex(of:key) else{return "The librarian's guide"}
    return helpEntries[n].topic
}
private let helpDestinationLabels=["Passage Translation","Conversation Translator","Import Book & Document","Text Selection","Writing Studio","Reading Library","Language Explorer","Install a catalogue","Personal Study Plan","Personal Collections","Profile","Privacy & Data Control","Backup & Restore","Accessibility & Reading Controls","Notifications & Reminders"]
private let helpEntries:[HelpEntry]=[
    HelpEntry(topic:"Translation",question:"How do I translate a sentence?",answer:"Choose Translation Studio, then Passage Translation. Dictionary results are recorded equivalents, not generated sentences. Choose the source and destination, then download the required Argos packs here or in Settings. Subsequent translations work offline.",kind:.translationStudio,index:9),
    HelpEntry(topic:"Communication",question:"Can I keep a conversation?",answer:"Open the Correspondence Archive from the Conversation Translator and keep a named snapshot. Review speech transcription and translation before sending or saving.",kind:.conversation,index:0),
    HelpEntry(topic:"Camera and documents",question:"Which documents can I read?",answer:"Use the acquisition shelf for plain text, Markdown, supported PDF, unprotected EPUB and DOCX. Extracted text does not retain original page layout. Check OCR and reading order before keeping a volume.",kind:.readingLibrary,index:1),
    HelpEntry(topic:"Text selection",question:"Can Lexicon replace selected text in another app?",answer:"Android replacement is available only when the original app supplies an editable text-selection handoff. On iOS, copy, share or import the text and paste a reviewed result yourself.",kind:.onboarding,index:4),
    HelpEntry(topic:"Writing",question:"Are the editing suggestions generated by a language model?",answer:"The editorial tools offer recorded wording alternatives and English rule-based checks. Review every proposed edit. Vocabulary revision uses exact dictionary entries, not automatic rewriting.",kind:.writingStudio,index:0),
    HelpEntry(topic:"Reading",question:"How do I find a passage again?",answer:"Open the saved volume and choose Search Within a Volume, or open Highlights & Reading Notes. Reading positions refer to extracted sections rather than the original page numbers.",kind:.readingLibrary,index:0),
    HelpEntry(topic:"Languages",question:"Why is a word or language missing?",answer:"Dictionary coverage depends on the installed catalogue. A preferred translation direction does not guarantee that every word has a recorded equivalent. Review available local resources.",kind:.languages,index:0),
    HelpEntry(topic:"Offline storage",question:"Can I install dictionary resources?",answer:"The local installer accepts a trusted staged catalogue folder containing catalog.json and lexicon.sqlite. It checks integrity before switching the active catalogue. There is no configured remote pack service.",kind:.languages,index:3),
    HelpEntry(topic:"Study",question:"How are review dates calculated?",answer:"Review words and choose a self-assessed recall rating. The learning journal records review dates and intervals. Daily goals count distinct reviewed words in the study lists.",kind:.studyList,index:3),
    HelpEntry(topic:"Personal library",question:"How do collections and notebooks relate?",answer:"A collection keeps references to dictionary entries, phrases and notes. Removing a reference from a collection does not remove the original record. Restore notes before relinking imported collections.",kind:.collection,index:1),
    HelpEntry(topic:"Profile",question:"Do I need an account?",answer:"The local profile and preferred languages work without a cloud account. No synchronization service is connected. Keep portable backups of records you wish to transfer.",kind:.onboarding,index:5),
    HelpEntry(topic:"Privacy",question:"Can I stop recording discovery history?",answer:"Privacy & Data Control has separate switches for recent searches and viewed words, plus deletion controls. Saving a note or collection is a separate deliberate action.",kind:.settings,index:4),
    HelpEntry(topic:"Backup",question:"What can I move between devices?",answer:"Use the Notebook Backup, Vocabulary Backup, Learning Journal Backup, Collection Backup, Writing Backup and Reading Volume Backup pages. Each archive explains which records it includes. These unencrypted files must be kept private.",kind:.settings,index:5),
    HelpEntry(topic:"Accessibility",question:"How can I reduce visual clutter?",answer:"Choose Quiet Artwork to shorten the shared page illustrations and omit secondary decoration and paper textures. The day and night palettes remain. Reading Preferences and operating-system accessibility settings are separate controls.",kind:.settings,index:7),
    HelpEntry(topic:"Reminders",question:"How do I change study reminders?",answer:"Choose practice days in Learning Goals and a local reminder time in Notifications & Reminders. Notifications require system permission and delivery time is subject to the operating system.",kind:.settings,index:6)
]
private struct HelpLibrary:View {
    @EnvironmentObject private var vm:LexiconViewModel
    @State private var query=""
    var body:some View {
        VStack(alignment:.leading,spacing:8){
            Text("The librarian's guide").font(.lexiconDisplay(25))
            TextField("Search help topics",text:Binding(get:{query},set:{query=boundedEditorText($0,limit:160)})).textFieldStyle(.roundedBorder)
            let term=query.trimmingCharacters(in:.whitespacesAndNewlines)
            let rows=helpEntries.filter{item in term.isEmpty || [item.topic,item.question,item.answer].contains{ $0.localizedCaseInsensitiveContains(term) }}
            if rows.isEmpty{Text("No matching guide. Try a shorter phrase.").font(.lexiconLong(15))}
            ForEach(rows){item in
                if let n=helpEntries.firstIndex(where:{$0.id==item.id}){
                    Button(item.question){vm.openChild(ChildPage(kind:.settings,key:helpGuideKeys[n],index:16))}.buttonStyle(.bordered)
                }
            }
            if let url=URL(string:"https://github.com/Grapsee-Official/lexicon/issues"){Link("Project issue tracker",destination:url)}
            Text("The issue tracker is public. Do not attach private manuscripts, notes, or personal conversation text.").font(.lexiconLong(14))
        }
    }
}

private struct HelpArticle:View {
    @EnvironmentObject private var vm:LexiconViewModel
    let key:String
    var body:some View {
        VStack(alignment:.leading,spacing:12){
            if let n=helpGuideKeys.firstIndex(of:key){
                let item=helpEntries[n]
                Text(item.question).font(.lexiconDisplay(25))
                Text(item.answer).font(.lexiconLong(15))
                Text("How to proceed").font(.lexiconDisplay(20))
                ForEach(helpGuideSteps[n].indices,id:\.self){index in
                    Text(String(index+1)+". "+helpGuideSteps[n][index]).font(.lexiconLong(15))
                }
                Button("Open "+(helpDestinationLabels.indices.contains(n) ? helpDestinationLabels[n] : "tools")){vm.openChild(ChildPage(kind:item.kind,index:item.index))}.buttonStyle(.bordered)
                Text("Related guides").font(.lexiconDisplay(20))
                ForEach(helpGuideRelated[n],id:\.self){related in
                    Button(helpEntries[related].question){vm.openChild(ChildPage(kind:.settings,key:helpGuideKeys[related],index:16))}.buttonStyle(.bordered)
                }
            }else{Text("This guide is unavailable. Return to Help & About.").font(.lexiconLong(15))}
        }
    }
}

private struct FamilyEntry:Identifiable { let id:Int; let group:Int; let title:String; let detail:String; let page:ChildPage?; let route:ScreenRoute?; let context:Int; let action:String }
private let familyGroups=["Translation & communication","Text selection & handoff","Writing & expression","Reading & literature","Languages & linguistic exploration","Learning & practice","Personal library","Welcome & personal identity","Settings & privacy"]
private let familyEntries:[FamilyEntry]=[
    FamilyEntry(id:1,group:0,title:"Translation Studio",detail:"Choose languages and look up text.",page:ChildPage(kind:.translationStudio,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:2,group:0,title:"Translation Result",detail:"Select an exact word and a recorded translation.",page:nil,route:nil,context:0,action:"Choose a word"),
    FamilyEntry(id:3,group:0,title:"Translation Alternatives & Nuance",detail:"Compare recorded equivalents and their senses.",page:nil,route:nil,context:1,action:"Choose a word"),
    FamilyEntry(id:4,group:0,title:"Conversation Translator",detail:"Exchange reviewed messages between two languages.",page:ChildPage(kind:.conversation,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:5,group:0,title:"Live Voice Interpreter",detail:"Speak, review transcription and translate turns.",page:ChildPage(kind:.conversation,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:6,group:0,title:"Camera Translator",detail:"Capture printed text or choose a photo.",page:ChildPage(kind:.translationStudio,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:7,group:0,title:"Scan Review & OCR",detail:"Capture or import a page before reviewing recognized text.",page:ChildPage(kind:.translationStudio,index:1),route:nil,context:-1,action:"Acquire source page"),
    FamilyEntry(id:8,group:0,title:"Document Translation Import",detail:"Open a supported document and prepare its manuscript.",page:ChildPage(kind:.translationStudio,index:3),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:9,group:0,title:"Bilingual Document Reader",detail:"Choose a manuscript before opening its facing leaves.",page:ChildPage(kind:.translationStudio,index:3),route:nil,context:100,action:"Choose manuscript"),
    FamilyEntry(id:10,group:0,title:"Translation History",detail:"Find or remove past translation records.",page:ChildPage(kind:.translationStudio,index:4),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:11,group:1,title:"Selected Text Companion",detail:"Look up selected or pasted text.",page:ChildPage(kind:.translationStudio,index:5),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:12,group:1,title:"Share to Lexora",detail:"Review shared or pasted content.",page:ChildPage(kind:.translationStudio,index:6),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:13,group:1,title:"Text Handoff & Return",detail:"Select a recorded translation to copy, share or return.",page:nil,route:nil,context:2,action:"Choose a word"),
    FamilyEntry(id:14,group:2,title:"Writing Studio",detail:"Open a manuscript or a writing tool.",page:ChildPage(kind:.writingStudio,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:15,group:2,title:"Draft Editor",detail:"Start a separate working manuscript.",page:ChildPage(kind:.draftEditor,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:16,group:2,title:"Rewrite & Tone Studio",detail:"Review local editorial suggestions.",page:ChildPage(kind:.writingStudio,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:17,group:2,title:"Grammar & Proofreading",detail:"Inspect spelling and rule-based corrections.",page:ChildPage(kind:.writingStudio,index:2),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:18,group:2,title:"Paraphrase & Clarity",detail:"Compare revisions without overwriting the original.",page:ChildPage(kind:.writingStudio,index:3),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:19,group:2,title:"Email & Professional Reply Assistant",detail:"Prepare a reviewed reply.",page:ChildPage(kind:.writingStudio,index:4),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:20,group:2,title:"Social & Message Composer",detail:"Compose a message or caption.",page:ChildPage(kind:.writingStudio,index:5),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:21,group:2,title:"Creative Writing & Story Desk",detail:"Develop a literary draft.",page:ChildPage(kind:.writingStudio,index:6),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:22,group:3,title:"Reading Library",detail:"Browse personal books and documents.",page:ChildPage(kind:.readingLibrary,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:23,group:3,title:"Import Book & Document",detail:"Acquire a supported reading volume.",page:ChildPage(kind:.readingLibrary,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:24,group:3,title:"Book Detail",detail:"Choose an imported volume to inspect its details.",page:ChildPage(kind:.readingLibrary,index:0),route:nil,context:100,action:"Choose a book"),
    FamilyEntry(id:25,group:3,title:"Immersive Reader",detail:"Choose an imported volume before reading.",page:ChildPage(kind:.readingLibrary,index:0),route:nil,context:100,action:"Choose a book"),
    FamilyEntry(id:26,group:3,title:"Passage Explanation",detail:"Bring text for lexical exploration.",page:ChildPage(kind:.readingLibrary,index:4),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:27,group:3,title:"Parallel Reading",detail:"Prepare and review two aligned versions.",page:ChildPage(kind:.readingLibrary,index:5),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:28,group:3,title:"Highlights & Reading Notes",detail:"Choose a volume to find its annotated passages.",page:ChildPage(kind:.readingLibrary,index:0),route:nil,context:100,action:"Choose a book"),
    FamilyEntry(id:29,group:3,title:"Reading Preferences",detail:"Adjust typography and reading comfort.",page:ChildPage(kind:.readingLibrary,index:7),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:30,group:4,title:"Language Explorer",detail:"Explore the language atlas.",page:ChildPage(kind:.languages,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:31,group:4,title:"Language Profile",detail:"Choose a language from the atlas.",page:ChildPage(kind:.languages,index:0),route:nil,context:100,action:"Choose language"),
    FamilyEntry(id:32,group:4,title:"Language Pair Manager",detail:"Manage preferred translation directions.",page:ChildPage(kind:.languages,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:33,group:4,title:"Offline Language Pack Detail",detail:"Choose a language to inspect local coverage.",page:ChildPage(kind:.languages,index:2),route:nil,context:100,action:"Choose resource"),
    FamilyEntry(id:34,group:4,title:"Download Manager",detail:"Inspect and manage offline catalogue resources.",page:ChildPage(kind:.languages,index:2),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:35,group:4,title:"Pronunciation Studio",detail:"Choose a word for pronunciation and phonetics.",page:nil,route:nil,context:1,action:"Choose a word"),
    FamilyEntry(id:36,group:4,title:"Phrase & Idiom Explorer",detail:"Browse recorded expressions.",page:ChildPage(kind:.idiom,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:37,group:4,title:"Phrase & Idiom Detail",detail:"Choose a real phrase from the expression library.",page:ChildPage(kind:.idiom,index:0),route:nil,context:100,action:"Choose expression"),
    FamilyEntry(id:38,group:4,title:"Word Builder",detail:"Choose a word to inspect its recorded components.",page:nil,route:nil,context:2,action:"Choose a word"),
    FamilyEntry(id:39,group:4,title:"Word Relationships Explorer",detail:"Choose a word to explore recorded relationships.",page:nil,route:nil,context:3,action:"Choose a word"),
    FamilyEntry(id:40,group:4,title:"Etymology Journey",detail:"Choose a word to inspect its recorded origin.",page:nil,route:nil,context:4,action:"Choose a word"),
    FamilyEntry(id:41,group:4,title:"Usage & Context Explorer",detail:"Choose a word to inspect its recorded examples.",page:nil,route:nil,context:5,action:"Choose a word"),
    FamilyEntry(id:42,group:5,title:"Flashcards & Practice",detail:"Find words and review study volumes.",page:ChildPage(kind:.practice,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:43,group:5,title:"Review Session",detail:"Start or resume a daily review across study volumes.",page:ChildPage(kind:.practice,index:3),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:44,group:5,title:"Learning Goals",detail:"Set learning targets and preferred practice days.",page:ChildPage(kind:.studyList,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:45,group:5,title:"Learning Progress",detail:"Inspect recorded study activity.",page:ChildPage(kind:.studyList,index:2),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:46,group:5,title:"Personal Study Plan",detail:"Choose a study volume or daily review.",page:ChildPage(kind:.studyList,index:3),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:47,group:6,title:"Collection Detail",detail:"Choose a personal collection from the bookcase.",page:ChildPage(kind:.collection,index:1),route:nil,context:100,action:"Choose collection"),
    FamilyEntry(id:48,group:6,title:"Create & Edit Collection",detail:"Bind a new collection; existing collections can be edited from their detail.",page:ChildPage(kind:.collection,index:2),route:nil,context:100,action:"Open"),
    FamilyEntry(id:49,group:6,title:"Note Editor",detail:"Choose a notebook entry to edit, or create a new note.",page:nil,route:.myNotes,context:100,action:"Open"),
    FamilyEntry(id:50,group:6,title:"Study List Detail",detail:"Choose a study list to manage its contents.",page:nil,route:.studyLists,context:100,action:"Open"),
    FamilyEntry(id:51,group:6,title:"Full Activity History",detail:"Find dictionary, reading and writing activity.",page:ChildPage(kind:.history,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:52,group:7,title:"Welcome & Onboarding",detail:"Revisit the introduction.",page:ChildPage(kind:.onboarding,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:53,group:7,title:"Native Language Setup",detail:"Choose your familiar language.",page:ChildPage(kind:.onboarding,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:54,group:7,title:"Language Selection",detail:"Select the languages you want to explore.",page:ChildPage(kind:.onboarding,index:2),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:55,group:7,title:"Personalisation",detail:"Choose interests and activities.",page:ChildPage(kind:.onboarding,index:3),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:56,group:7,title:"System Integration Introduction",detail:"Understand platform text-selection capabilities.",page:ChildPage(kind:.onboarding,index:4),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:57,group:7,title:"Profile & Account",detail:"Manage local profile and preferences.",page:ChildPage(kind:.onboarding,index:5),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:58,group:7,title:"Explore Hub",detail:"Return to the curated gateway of tools.",page:nil,route:.explore,context:-1,action:"Open"),
    FamilyEntry(id:59,group:8,title:"Settings Home",detail:"Browse application preferences.",page:ChildPage(kind:.settings,index:0),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:60,group:8,title:"Appearance & Themes",detail:"Change daylight, midnight and illustration preferences.",page:ChildPage(kind:.settings,index:1),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:61,group:8,title:"Language & Input Preferences",detail:"Manage language and input settings.",page:ChildPage(kind:.settings,index:2),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:62,group:8,title:"Offline Storage & Data",detail:"Inspect local storage and resources.",page:ChildPage(kind:.settings,index:3),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:63,group:8,title:"Privacy & Data Control",detail:"Manage recording and personal information.",page:ChildPage(kind:.settings,index:4),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:64,group:8,title:"Backup & Restore",detail:"Export and restore local portable records.",page:ChildPage(kind:.settings,index:5),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:65,group:8,title:"Notifications & Reminders",detail:"Manage local reminders.",page:ChildPage(kind:.settings,index:6),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:66,group:8,title:"Accessibility & Reading Controls",detail:"Adjust artwork and reading comfort.",page:ChildPage(kind:.settings,index:7),route:nil,context:-1,action:"Open"),
    FamilyEntry(id:67,group:8,title:"Help & About",detail:"Find the librarian’s guide and application information.",page:ChildPage(kind:.settings,index:8),route:nil,context:-1,action:"Open")
]

func familySourceTitle(_ key:String)->String {familyEntries.first{$0.id.description==key && $0.context>=0}?.title ?? "Choose a source word"}

struct FamilyNavigationSession:Equatable {
    var query=""
    var group = -1
    var searched=""
    var chosenId=""
}
private struct FamilyDirectory:View {
    @EnvironmentObject private var vm:LexiconViewModel
    let pageId:UUID
    @State private var session=FamilyNavigationSession()
    @State private var restored=false
    private var query:String { session.query }
    private var group:Int { session.group }
    private var matches:[FamilyEntry] {
        let term=query.trimmingCharacters(in:.whitespacesAndNewlines)
        return familyEntries.filter { row in (group<0 || row.group==group) &&
            (term.isEmpty || [row.title,row.detail,familyGroups[row.group]].contains{$0.localizedCaseInsensitiveContains(term)}) }
    }
    var body:some View {
        VStack(alignment:.leading,spacing:12){
            Text("Explore the rooms of the library. Some destinations need a real source record first; the directory will take you to its chooser rather than opening an empty detail.").font(.lexiconLong(16))
            TextField("Find a room or tool",text:Binding(get:{query},set:{session.query=boundedEditorText($0,limit:160)})).textFieldStyle(.roundedBorder)
            Picker("Room",selection:$session.group){
                Text("All rooms").tag(-1)
                ForEach(familyGroups.indices,id:\.self){Text(familyGroups[$0]).tag($0)}
            }.pickerStyle(.menu)
            Button("Show every room"){session.group = -1;session.query=""}
            Text("\(matches.count) of \(familyEntries.count) screen families").font(.lexiconBody(14))
            if matches.isEmpty{Text("No matching room. Try a different search.").font(.lexiconLong(15))}
            ForEach(familyGroups.indices,id:\.self){index in
                let items=matches.filter{$0.group==index}
                if !items.isEmpty{
                    Text(familyGroups[index]).font(.lexiconDisplay(23))
                    ForEach(items){item in
                        Button{
                            if item.context>=0{vm.openChild(ChildPage(kind:.settings,key:String(item.id),index:18))}
                            else if let page=item.page{vm.openChild(page)}
                            else if let route=item.route{vm.navigate(to:route)}
                        }label:{
                            VStack(alignment:.leading,spacing:4){
                                Text(item.title).font(.lexiconDisplay(18))
                                Text(item.detail).font(.lexiconLong(14))
                                Text(item.action).font(.lexiconBody(12))
                            }.frame(maxWidth:.infinity,alignment:.leading)
                        }.buttonStyle(.bordered)
                    }
                }
            }
        }
        .onAppear {
            if !restored {session=vm.familyNavigationSession(for:pageId) ?? FamilyNavigationSession();restored=true}
        }.onChange(of:session){value in if restored{vm.rememberFamilyNavigationSession(value,for:pageId)}}
    }
}
private struct FamilySourceWord:View {
    @EnvironmentObject private var vm:LexiconViewModel
    let key:String
    let pageId:UUID
    @State private var session=FamilyNavigationSession()
    @State private var restored=false
    private var query:String {session.query}
    private var searched:String {session.searched}
    private var chosenId:String {session.chosenId}
    private var matches:[WordEntry]{searched.isEmpty ? [] : Array(vm.translationEntries(searched).prefix(100))}
    var body:some View{
        VStack(alignment:.leading,spacing:12){
            if let entry=familyEntries.first(where:{String($0.id)==key && $0.context>=0}){
                if entry.context==100 { FamilyRecordChooser(entry:entry,query:$session.query) }
                else {
                let translating=[2,3,13].contains(entry.id)
                let records=matches
                Text(entry.detail+" Enter an exact spelling and select its language and meaning.").font(.lexiconLong(16))
                TextField("Word or expression",text:Binding(get:{query},set:{session.query=boundedEditorText($0,limit:160);session.searched="";session.chosenId=""})).textFieldStyle(.roundedBorder)
                Button("Find exact entries"){session.searched=query.trimmingCharacters(in:.whitespacesAndNewlines);session.chosenId=""}
                    .buttonStyle(.borderedProminent).disabled(query.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || vm.catalogLoading)
                if !searched.isEmpty && records.isEmpty{Text("No exact entry was found in the available dictionary.").font(.lexiconLong(15))}
                ForEach(records){record in
                    Button{
                        if translating{session.chosenId=record.id}
                        else{vm.openChild(ChildPage(kind:.wordActions,index:entry.context),word:record)}
                    }label:{
                        VStack(alignment:.leading,spacing:4){
                            Text(record.word+" · "+record.language).font(.lexiconDisplay(18))
                            Text(record.definitions.first ?? record.partOfSpeechLabel).font(.lexiconLong(14))
                            if chosenId==record.id{Text("Selected record")}
                        }.frame(maxWidth:.infinity,alignment:.leading)
                    }.buttonStyle(.bordered)
                }
                if translating,let word=records.first(where:{$0.id==chosenId}){
                    let translations=vm.translationsFor(word)
                    Text("Recorded translations").font(.lexiconDisplay(22))
                    if translations.isEmpty{Text("No translation is recorded for this exact entry. Choose another word or use the passage translation studio.").font(.lexiconLong(15))}
                    ForEach(Array(translations.prefix(100)),id:\.id){translation in
                        Button(translation.language+" · "+translation.translated){
                            vm.openChild(ChildPage(kind:.translation,key:translation.id,index:entry.context),word:word)
                        }.buttonStyle(.bordered)
                    }
                }
                }
            }else{Text("This destination is no longer available.").font(.lexiconLong(15))}
        }
        .onAppear{
            if !restored{session=vm.familyNavigationSession(for:pageId) ?? FamilyNavigationSession();restored=true}
        }.onChange(of:session){value in if restored{vm.rememberFamilyNavigationSession(value,for:pageId)}}
    }
}


private struct FamilyRecord:Identifiable {
    let id:String
    let title:String
    let detail:String
    let route:ChildPage
}
private struct FamilyRecordChooser:View {
    @EnvironmentObject private var vm:LexiconViewModel
    let entry:FamilyEntry
    @Binding var query:String
    private var rows:[FamilyRecord] {
        switch entry.id {
        case 9:
            return vm.manuscripts.map { FamilyRecord(id:$0.id,title:$0.name,detail:$0.source+" → "+$0.target,route:ChildPage(kind:.translationStudio,key:$0.id,index:7)) }
        case 24,25,28:
            let index=entry.id==24 ? 2 : entry.id==25 ? 3 : 6
            return ReadingLibraryForm.directoryBooks().filter{$0.available || index==2}.map{
                FamilyRecord(id:$0.id,title:$0.title,detail:$0.author+" · "+$0.language,route:ChildPage(kind:.readingLibrary,key:$0.id,index:index))
            }
        case 31,33:
            let all=(vm.catalogInfo?.languages.map{StudioLanguage(code:$0.code,name:$0.name)} ?? []) +
                [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map{StudioLanguage(code:$0.1,name:$0.0)}
            var seen=Set<String>()
            return all.filter{seen.insert($0.code).inserted}.map{ item in
                let local=vm.catalogInfo?.languages.first{$0.code==item.code}
                return FamilyRecord(id:item.code,title:item.name,detail:local.map{String($0.wordCount)+" catalogued entries"} ?? "Inspect available resources",
                    route:ChildPage(kind:.language,key:item.code,index:entry.id==33 ? -1 : 0))
            }
        case 37:
            return LexiconData.idiomsAndPhrases.map{FamilyRecord(id:$0.id,title:$0.phrase,detail:$0.meaning,route:ChildPage(kind:.idiom,key:$0.id))}
        case 47,48:
            return PersonalCollections.Shelf.load().map{FamilyRecord(id:$0.id,title:$0.title,detail:$0.description,route:ChildPage(kind:.collection,key:$0.id,index:entry.id==48 ? 2 : 3))}
        case 49:
            return vm.notes.map{FamilyRecord(id:$0.id,title:$0.title,detail:$0.category.rawValue,route:ChildPage(kind:.noteEditor,key:$0.id))}
        case 50:
            return vm.studyLists.map{FamilyRecord(id:$0.id,title:$0.title,detail:String($0.wordIds.count)+" word references",route:ChildPage(kind:.studyList,key:$0.id))}
        default:return []
        }
    }
    var body:some View {
        VStack(alignment:.leading,spacing:10){
            Text(entry.detail).font(.lexiconLong(16))
            switch entry.id{
            case 9:Button("Import manuscript"){vm.openChild(ChildPage(kind:.translationStudio,index:3))}
            case 24,25,28:Button("Bring a book"){vm.openChild(ChildPage(kind:.readingLibrary,index:1))}
            case 47,48:Button("Bind a new volume"){vm.openChild(ChildPage(kind:.collection,index:2))}
            case 49:Button("Write a new note"){vm.openChild(ChildPage(kind:.newNote))}
            case 50:Button("Create a study list"){vm.openChild(ChildPage(kind:.newStudyList))}
            default:EmptyView()
            }
            TextField("Find a record",text:Binding(get:{query},set:{query=boundedEditorText($0,limit:160)})).textFieldStyle(.roundedBorder)
            let term=query.trimmingCharacters(in:.whitespacesAndNewlines)
            let source=rows
            let matches=source.filter{term.isEmpty || $0.title.localizedCaseInsensitiveContains(term) || $0.detail.localizedCaseInsensitiveContains(term)}
                .sorted { $0.title.localizedStandardCompare($1.title) == .orderedAscending }
            Text("\(matches.count) matching records").font(.lexiconBody(14))
            if matches.isEmpty{Text(source.isEmpty ? "No source records are available yet." : "No matching records. Change the search.").font(.lexiconLong(15))}
            ForEach(matches){item in
                Button{vm.openChild(item.route)}label:{
                    VStack(alignment:.leading,spacing:4){
                        Text(item.title).font(.lexiconDisplay(18))
                        if !item.detail.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty{Text(item.detail).font(.lexiconLong(14))}
                    }.frame(maxWidth:.infinity,alignment:.leading)
                }.buttonStyle(.bordered)
            }
        }
    }
}


private struct CacheSnapshot {
    let count:Int
    let bytes:Int64
    let limited:Bool
}
private func oldCacheFiles()throws->([URL],Bool){
    let manager=FileManager.default
    let root=try manager.url(for:.cachesDirectory,in:.userDomainMask,appropriateFor:nil,create:true)
    let keys:Set<URLResourceKey>=[.isRegularFileKey,.isSymbolicLinkKey,.contentModificationDateKey,.fileSizeKey]
    guard let iterator=manager.enumerator(at:root,includingPropertiesForKeys:Array(keys),options:[]) else{throw CocoaError(.fileReadUnknown)}
    let cutoff=Date().addingTimeInterval(-86400)
    var files:[URL]=[]
    var visited=0
    while let url=iterator.nextObject() as? URL {
        visited+=1
        if visited>10000{return(files,true)}
        guard let values=try? url.resourceValues(forKeys:keys)else{continue}
        if values.isSymbolicLink==true {iterator.skipDescendants();continue}
        if values.isRegularFile==true,let modified=values.contentModificationDate,modified<cutoff{files.append(url)}
    }
    return(files,false)
}
private struct CacheMaintenanceForm:View {
    @State private var snapshot:CacheSnapshot?
    @State private var busy=false
    @State private var confirm=false
    @State private var status=""
    var body:some View {
        VStack(alignment:.leading,spacing:12){
            Text("A tidy writing desk").font(.lexiconDisplay(25))
            Text("Only ordinary files in this app's cache that have not been modified for at least 24 hours are eligible. Your notes, reading volumes, dictionaries, archives and other permanent records are excluded.").font(.lexiconLong(16))
            if let snapshot{
                Text("\(snapshot.count) eligible files · "+ByteCountFormatter.string(fromByteCount:snapshot.bytes,countStyle:.file)+(snapshot.limited ? " · bounded scan" : "")).font(.lexiconLong(15))
            }
            if busy{ProgressView("Inspecting temporary files…")}
            Button("Refresh cache information"){refresh(clear:false)}.buttonStyle(.bordered).disabled(busy)
            if confirm{
                Text("Remove the eligible temporary files? Recently modified files will be left untouched.").font(.lexiconLong(15))
                Button("Remove old temporary files",role:.destructive){refresh(clear:true)}.buttonStyle(.borderedProminent).disabled(busy)
                Button("Keep files"){confirm=false}
            }else{
                Button("Clear old temporary files",role:.destructive){confirm=true}.buttonStyle(.bordered).disabled(busy || (snapshot?.count ?? 0)==0)
            }
            if !status.isEmpty{Text(status).font(.lexiconLong(15))}
        }.onAppear{if snapshot==nil{refresh(clear:false)}}
    }
    private func refresh(clear:Bool){
        guard !busy else{return}
        busy=true;confirm=false
        DispatchQueue.global(qos:.utility).async {
            let result=try? {()->(CacheSnapshot,Int,Int) in
                let (files,limited)=try oldCacheFiles()
                let keys:Set<URLResourceKey>=[.isRegularFileKey,.isSymbolicLinkKey,.contentModificationDateKey,.fileSizeKey]
                let cutoff=Date().addingTimeInterval(-86400)
                var removed=0
                if clear{
                    for file in files{
                        if let v=try? file.resourceValues(forKeys:keys),v.isRegularFile==true,v.isSymbolicLink != true,
                           let modified=v.contentModificationDate,modified<cutoff,
                           (try? FileManager.default.removeItem(at:file)) != nil {removed+=1}
                    }
                }
                let (remaining,more)=clear ? try oldCacheFiles() : (files,limited)
                let bytes=remaining.reduce(Int64(0)){$0+Int64((try? $1.resourceValues(forKeys:[.fileSizeKey]).fileSize) ?? 0)}
                return(CacheSnapshot(count:remaining.count,bytes:bytes,limited:more),removed,files.count)
            }()
            DispatchQueue.main.async{
                busy=false
                if let result{snapshot=result.0;if clear{status="Removed \(result.1) of \(result.2) eligible temporary files."}}
                else{status="Temporary files could not be inspected."}
            }
        }
    }
}
private struct NativeLibrariesForm:View {
    var body:some View {
        VStack(alignment:.leading,spacing:12){
            Text("The tools behind the library").font(.lexiconDisplay(25))
            Text("Lexicon uses native SwiftUI, Apple platform frameworks, SQLite, ZIPFoundation and the project's C++ dictionary engine. Offline translation uses CTranslate2, SentencePiece, fastBPE, Ruy and separately downloaded Argos packs. License terms differ by dependency.").font(.lexiconLong(16))
            Text("The repository is the authoritative location for this build's dependency declarations. This list is not a complete legal attribution inventory.").font(.lexiconLong(15))
            if let url=URL(string:"https://github.com/Grapsee-Official/lexicon/blob/main/native/ios/Lexicon.xcodeproj/project.pbxproj"){Link("Native iOS dependencies",destination:url)}
            if let url=URL(string:"https://github.com/Grapsee-Official/lexicon"){Link("Project source",destination:url)}
        }
    }
}
