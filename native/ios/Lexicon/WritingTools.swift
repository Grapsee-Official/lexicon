import SwiftUI
import UIKit
import UniformTypeIdentifiers

struct WritingDraftSession: Equatable {
    var id: String
    var title: String
    var body: String
    var language: String
    var selection = NSRange(location:0,length:0)
    var savedTitle = ""
    var savedBody = ""
    var savedLanguage = ""
    var wasSaved = false
    var status = ""
}

struct WritingDraftForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let route: ChildPage
    let pageId: UUID
    let available: Bool
    @State private var session: WritingDraftSession
    @State private var restored = false
    @State private var undo: [String] = []
    @State private var redo: [String] = []
    @State private var choosingFile = false
    @State private var exportingFile = false
    @State private var fileBusy = false
    @State private var pendingFile: ImportedReadingText?
    @State private var pendingFilename = ""
    @State private var exportFile = WritingTextDocument(text: "")

    init(route: ChildPage,pageId: UUID) {
        self.route = route; self.pageId = pageId
        let existing = route.index == 1 ? WritingDeskStore.load().first { $0.id == route.key } : nil
        available = route.index != 1 || existing != nil
        let body = existing?.body ?? boundedEditorText(route.key,limit:16000)
        let language = existing?.language ?? route.sourceCode ?? "en"
        _session = State(initialValue: WritingDraftSession(id:existing?.id ?? UUID().uuidString,title:existing?.title ?? "",body:body,language:language,
            savedTitle:existing?.title ?? "",savedBody:existing?.body ?? "",savedLanguage:language,wasSaved:existing != nil,
            status:route.index == 0 && route.key.utf16.count > 16000 ? "The opening text exceeded the editor limit. Only its first 16,000 text units were loaded." : ""))
    }
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var dirty: Bool {
        !session.wasSaved || session.title != session.savedTitle || session.body != session.savedBody || session.language != session.savedLanguage
    }
    private var selection: String {
        let text = session.body as NSString
        let range = session.selection
        guard range.location <= text.length,range.length <= text.length - range.location else { return "" }
        return text.substring(with:range)
    }
    private var nonempty: Bool { !session.body.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty }
    var body: some View {
        if !available { Text("This saved manuscript is unavailable. Return to the writing room.").font(.lexiconLong(16)) }
        else {
            VStack(alignment:.leading,spacing:12) {
                TranslationWorkshopArtwork(motif: .notes)
                Text("AN OPEN MANUSCRIPT").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
                Text(dirty ? "Unsaved changes · Save your manuscript before leaving the desk." : "Saved manuscript").font(.lexiconLong(14))
                languageMenu
                LocalLanguageSuggestions(text:session.body,languages:languages){session.language=$0}
                manuscript
                fileImportControls
                Button("Save manuscript") { _ = save() }.buttonStyle(.borderedProminent).disabled(!nonempty && session.title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
                if !session.status.isEmpty { Text(session.status).font(.lexiconLong(14)) }
                Text("Words in the margin").font(.lexiconDisplay(22))
                Text(selection.isEmpty ? "Touch and hold a word or passage to select it for dictionary help." :
                    "Selected: " + String(selection.prefix(120)) + (selection.count > 120 ? "…" : "")).font(.lexiconLong(15))
                Button("Explore selected words") {
                    persist()
                    vm.openChild(ChildPage(kind:.translationStudio,key:selection,index:5,sourceCode:session.language))
                }.buttonStyle(.bordered).disabled(selection.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || selection.utf16.count > 4096)
                Button("Copy selection") { UIPasteboard.general.string = selection; session.status = "Selection copied." }.buttonStyle(.bordered).disabled(selection.isEmpty)
                Text("The editor's annotations").font(.lexiconDisplay(22))
                if session.language != "en" { Text("The current wording rules cover English only. Your original language remains unchanged.").font(.lexiconLong(15)) }
                Button("Review tone") { inspect(1) }.buttonStyle(.bordered).disabled(!nonempty || session.language != "en")
                Button("Check punctuation and spacing") { inspect(2) }.buttonStyle(.bordered).disabled(!nonempty || session.language != "en")
                Button("Explore clearer wording") { inspect(3) }.buttonStyle(.bordered).disabled(!nonempty || session.language != "en")
                Button("Find dictionary alternatives") { inspect(7) }.buttonStyle(.bordered).disabled(!nonempty)
                Text("Editorial tools create separate suggestions. They never overwrite this manuscript automatically.").font(.lexiconLong(15))
                Text("Keep or carry your words").font(.lexiconDisplay(22))
                Button("Keep a separate copy in Notes") {
                    persist()
                    let title = session.title.trimmingCharacters(in:.whitespacesAndNewlines)
                    let note = vm.addNote(category:.personal,title:title.isEmpty ? "Untitled manuscript" : title,body:session.body)
                    vm.openChild(ChildPage(kind:.note,key:note.id))
                }.buttonStyle(.bordered).disabled(!nonempty)
                Button("Export as text file") {
                    exportFile = WritingTextDocument(text:session.body); exportingFile = true
                }.buttonStyle(.bordered).disabled(!nonempty || fileBusy)
                Button("Copy manuscript") { UIPasteboard.general.string = session.body; session.status = "Manuscript copied." }.buttonStyle(.bordered).disabled(!nonempty)
                if nonempty { ShareLink(item:session.body) { Label("Share manuscript",systemImage:"square.and.arrow.up") }.buttonStyle(.bordered) }
                Button("Save and return") { if save() { vm.navigateBack() } }.buttonStyle(.bordered).disabled(!nonempty && session.title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            }.foregroundStyle(p.foreground).tint(p.primary)
                .onAppear {
                    guard !restored else { return }
                    if let previous = vm.writingDraftSession(for:pageId) { session = previous }
                    restored = true
                }
                .onChange(of:session) { _ in if restored { persist() } }
                .fileImporter(isPresented:$choosingFile,allowedContentTypes:readingDocumentTypes,onCompletion:loadFile)
                .fileExporter(isPresented:$exportingFile,document:exportFile,contentType:.plainText,defaultFilename:exportFilename) { result in
                    exportFile = WritingTextDocument(text:"")
                    switch result {
                    case .success: session.status = "Text file exported."
                    case .failure: session.status = "The text file could not be written. Your manuscript is unchanged."
                    }
                }
        }
    }
    private var languageMenu: some View {
        Menu {
            ForEach(languages) { item in Button(item.name) { session.language = item.code } }
        } label: {
            HStack {
                Text("Writing language · " + (languages.first { $0.code == session.language }?.name ?? "Unspecified")).font(.lexiconDisplay(17))
                Spacer(); Image(systemName:"chevron.down")
            }.padding(10).frame(minHeight:44).background(p.card,in:RoundedRectangle(cornerRadius:10))
        }
    }
    private var manuscript: some View {
        VStack(alignment:.leading,spacing:8) {
            TextField("Manuscript title",text:$session.title).font(.lexiconDisplay(23)).textFieldStyle(.roundedBorder)
                .onChange(of:session.title) { value in session.title = boundedEditorText(value,limit:160) }
            ScanManuscriptEditor(text:Binding(get:{ session.body },set:change),selection:$session.selection,ink:UIColor(p.foreground),
                maxTextUnits:16000,editorLabel:"Your own words",allowsAutocorrection:true)
                .frame(minHeight:260)
            Text("\(session.body.split(whereSeparator:\.isWhitespace).count) whitespace-delimited words · \(session.body.utf16.count) / 16,000 text units")
                .font(.lexiconBody(12)).foregroundStyle(p.accent)
            HStack {
                Button("Undo") {
                    if let previous = undo.popLast() { redo = Array((redo + [session.body]).suffix(24)); session.body = previous; session.selection = NSRange(location:0,length:0) }
                }.disabled(undo.isEmpty)
                Button("Redo") {
                    if let next = redo.popLast() { undo = Array((undo + [session.body]).suffix(24)); session.body = next; session.selection = NSRange(location:0,length:0) }
                }.disabled(redo.isEmpty)
                Spacer()
                Button("Paste") {
                    guard let pasted = UIPasteboard.general.string else { return }
                    let value = session.body as NSString
                    let range = session.selection
                    guard range.location <= value.length,range.length <= value.length - range.location else { return }
                    let next = value.replacingCharacters(in:range,with:pasted)
                    if next.utf16.count <= 16000 { change(next); session.selection = NSRange(location:range.location + pasted.utf16.count,length:0) }
                    else { session.status = "The manuscript limit is 16,000 text units. The previous text is unchanged." }
                }
            }
        }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
    }
    private var exportFilename: String {
        let clean = session.title.unicodeScalars.map { scalar in
            CharacterSet.alphanumerics.contains(scalar) || scalar == " " || scalar == "-" || scalar == "_" ? String(scalar) : "_"
        }.joined().trimmingCharacters(in:.whitespacesAndNewlines)
        return clean.isEmpty ? "lexora-manuscript" : boundedEditorText(clean,limit:80)
    }
    private var fileImportControls: some View {
        VStack(alignment:.leading,spacing:10) {
            Text("Bring a written leaf").font(.lexiconDisplay(22))
            Button("Import a document") { choosingFile = true }.buttonStyle(.bordered)
                .disabled(fileBusy || pendingFile != nil)
            if fileBusy { ProgressView("Reading file…") }
            if let document = pendingFile {
                Text(pendingFilename + " · " + document.description).font(.lexiconLong(15))
                Text("Review this extracted text. The existing manuscript will only change if you insert it. The source file is untouched.").font(.lexiconLong(14))
                Text(boundedEditorText(document.text,limit:1800)).font(.lexiconLong(17)).textSelection(.enabled)
                if document.text.utf16.count > 1800 {
                    Text("Preview shows the first 1,800 text units; insertion uses the entire extracted passage.").font(.lexiconLong(14))
                }
                let original = session.body as NSString
                let range = session.selection
                let valid = range.location <= original.length && range.length <= original.length - range.location
                let fits = valid && original.length - range.length + document.text.utf16.count <= 16000
                if !fits { Text("This text would exceed the editor limit or the selected range is unavailable. Adjust the manuscript first.").font(.lexiconLong(14)) }
                Button(range.length > 0 ? "Replace selected text" : "Insert at cursor") {
                    guard fits else { return }
                    change(original.replacingCharacters(in:range,with:document.text))
                    session.selection = NSRange(location:range.location+document.text.utf16.count,length:0)
                    if session.title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty { session.title = pendingFilename }
                    pendingFile = nil
                    session.status = "Imported text inserted. Save the manuscript to keep it."
                }.buttonStyle(.borderedProminent).disabled(!fits || fileBusy)
                Button("Discard extracted text") { pendingFile = nil }.buttonStyle(.bordered)
            }
        }
    }
    private func loadFile(_ result: Result<URL,Error>) {
        guard case .success(let url) = result else { return }
        fileBusy = true; pendingFile = nil; session.status = ""
        DispatchQueue.global(qos:.userInitiated).async {
            let loaded = Result<ImportedReadingText,Error> {
                let document = try importReadingText(url)
                guard document.text.utf16.count <= 16000 else {
                    throw ReadingImportFailure(message:"The extracted text exceeds the 16,000-text-unit editor limit. No existing text has changed.")
                }
                return document
            }
            DispatchQueue.main.async {
                fileBusy = false
                guard vm.childPage == route else { return }
                switch loaded {
                case .success(let document):
                    pendingFilename = boundedEditorText(url.lastPathComponent,limit:160)
                    pendingFile = document
                case .failure(let error):
                    session.status = (error as? ReadingImportFailure)?.message ?? "The file could not be opened. Your manuscript is unchanged."
                }
            }
        }
    }
    private func change(_ value: String) {
        guard value != session.body else { return }
        guard value.utf16.count <= 16000 else { session.status = "The manuscript limit is 16,000 text units. The previous text is unchanged."; return }
        undo = Array((undo + [session.body]).suffix(24)); redo = []; session.body = value; session.status = ""
    }
    private func save() -> Bool {
        let row = DeskDraft(id:session.id,title:session.title,body:session.body,language:session.language,updated:Date())
        guard WritingDeskStore.save(row) else { session.status = "The manuscript could not be saved. Check whether the writing desk is full."; return false }
        session.wasSaved = true; session.savedTitle = session.title; session.savedBody = session.body; session.savedLanguage = session.language
        session.status = "Manuscript saved in the writing desk."; persist()
        return true
    }
    private func inspect(_ index: Int) {
        persist()
        vm.openChild(ChildPage(kind:.writingStudio,key:selection.isEmpty ? session.body : selection,index:index,sourceCode:session.language))
    }
    private func persist() { vm.rememberWritingDraftSession(session,for:pageId) }
}

private struct WritingTextDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.plainText] }
    var text: String
    init(text: String) { self.text = text }
    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents, data.count <= 64000,
              let decoded = String(data:data,encoding:.utf8), decoded.utf16.count <= 16000 else {
            throw CocoaError(.fileReadCorruptFile)
        }
        text = decoded
    }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents:Data(text.utf8))
    }
}

struct EditorialMark: Identifiable {
    let range: NSRange
    let original: String
    let replacement: String
    let label: String
    let reason: String
    var id: String { "\(range.location):\(NSMaxRange(range)):\(label)" }
}
private struct EditorialRule {
    let phrase: String
    let replacement: String
    let reason: String
    init(_ phrase: String,_ replacement: String,_ reason: String) {
        self.phrase = phrase; self.replacement = replacement; self.reason = reason
    }
}
private let formalRules = [
    EditorialRule("can't","cannot","An expanded contraction may suit formal prose."),
    EditorialRule("don't","do not","An expanded contraction may suit formal prose."),
    EditorialRule("won't","will not","An expanded contraction may suit formal prose."),
    EditorialRule("isn't","is not","An expanded contraction may suit formal prose."),
    EditorialRule("aren't","are not","An expanded contraction may suit formal prose."),
    EditorialRule("haven't","have not","An expanded contraction may suit formal prose."),
    EditorialRule("couldn't","could not","An expanded contraction may suit formal prose."),
    EditorialRule("wouldn't","would not","An expanded contraction may suit formal prose."),
    EditorialRule("shouldn't","should not","An expanded contraction may suit formal prose."),
    EditorialRule("wasn't","was not","An expanded contraction may suit formal prose."),
    EditorialRule("weren't","were not","An expanded contraction may suit formal prose."),
    EditorialRule("doesn't","does not","An expanded contraction may suit formal prose."),
    EditorialRule("didn't","did not","An expanded contraction may suit formal prose."),
    EditorialRule("hasn't","has not","An expanded contraction may suit formal prose."),
    EditorialRule("hadn't","had not","An expanded contraction may suit formal prose."),
    EditorialRule("mustn't","must not","An expanded contraction may suit formal prose.")]
private let conversationalRules = [
    EditorialRule("approximately","about","A shorter familiar equivalent; check precision in technical contexts."),
    EditorialRule("inquire","ask","A more conversational alternative; check the intended sense."),
    EditorialRule("commence","begin","A familiar alternative to this formal verb."),
    EditorialRule("subsequently","afterwards","A less formal alternative when describing sequence."),
    EditorialRule("utilise","use","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("utilize","use","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("assistance","help","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("endeavour","try","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("endeavor","try","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("terminate","end","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("purchase","buy","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("reside","live","A familiar alternative; confirm the intended sense and register."),
    EditorialRule("ascertain","find out","A familiar alternative; confirm the intended sense and register.")]
private let clarityRules = [
    EditorialRule("in order to","to","The shorter phrase often expresses the same purpose."),
    EditorialRule("at this point in time","now","A shorter expression for the present moment."),
    EditorialRule("due to the fact that","because","A shorter expression of cause; check the sentence."),
    EditorialRule("in the event that","if","A shorter conditional expression."),
    EditorialRule("prior to","before","A shorter expression of time or order."),
    EditorialRule("subsequent to","after","A shorter expression of time or order."),
    EditorialRule("with regard to","regarding","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("for the purpose of","for","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("in spite of the fact that","although","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("on the grounds that","because","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("at a later date","later","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("a period of time","a period","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("in the near future","soon","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("in relation to","about","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("make a decision","decide","A shorter expression may preserve the meaning in context. Review before accepting."),
    EditorialRule("give consideration to","consider","A shorter expression may preserve the meaning in context. Review before accepting.")]

private struct GrammarRule {
    let phrase: String, replacement: String, label: String, reason: String
    init(_ phrase: String,_ replacement: String,_ label: String,_ reason: String) {
        self.phrase = phrase; self.replacement = replacement; self.label = label; self.reason = reason
    }
}
private let grammarRules = [
    GrammarRule("could of","could have","Possible auxiliary verb error","After the modal 'could', the perfect auxiliary is 'have', not 'of'. Review dialect and dialogue."),
    GrammarRule("would of","would have","Possible auxiliary verb error","After 'would', the perfect auxiliary is 'have'."),
    GrammarRule("should of","should have","Possible auxiliary verb error","After 'should', the perfect auxiliary is 'have'."),
    GrammarRule("must of","must have","Possible auxiliary verb error","After 'must', the perfect auxiliary is 'have'."),
    GrammarRule("might of","might have","Possible auxiliary verb error","After 'might', the perfect auxiliary is 'have'."),
    GrammarRule("may of","may have","Possible auxiliary verb error","After 'may', the perfect auxiliary is 'have'."),
    GrammarRule("more better","better","Possible double comparative","In standard English, 'better' already expresses comparison. Preserve deliberate dialect."),
    GrammarRule("more worse","worse","Possible double comparative","In standard English, 'worse' already expresses comparison."),
    GrammarRule("most easiest","easiest","Possible double superlative","'Easiest' already expresses the superlative."),
    GrammarRule("most hardest","hardest","Possible double superlative","'Hardest' already expresses the superlative."),
    GrammarRule("between you and I","between you and me","Possible pronoun case","Standard English ordinarily uses the object form after the preposition 'between'.")
]

/// Exclude complete fenced code blocks, inline code and paired quotations.
private func protectedEditorialRanges(_ text: String) -> [NSRange] {
    let original = text as NSString
    var ranges: [NSRange] = []
    var fence: (start: Int, marker: Character, size: Int)?
    var offset = 0
    for line in text.components(separatedBy:"\n") {
        let trimmed = line.trimmingCharacters(in:.whitespacesAndNewlines)
        let first = trimmed.first
        let size = first == "`" || first == "~" ? trimmed.prefix(while: { $0 == first }).count : 0
        if let active = fence {
            if first == active.marker && size >= active.size && trimmed.dropFirst(size).trimmingCharacters(in:.whitespacesAndNewlines).isEmpty {
                ranges.append(NSRange(location:active.start,length:offset + line.utf16.count - active.start))
                fence = nil
            }
        } else if size >= 3, let first { fence = (offset,first,size) }
        offset += line.utf16.count + 1
    }
    if let fence { ranges.append(NSRange(location:fence.start,length:original.length-fence.start)) }
    if let regex = try? NSRegularExpression(pattern:"`+[^`\\r\\n]+`+|\"[^\"\\r\\n]*\"|“[^”]*”|‘[^’]*’") {
        ranges += regex.matches(in:text,range:NSRange(location:0,length:original.length)).map(\.range)
    }
    return ranges
}

func editorialMarks(_ text: String,mode: Int,style: String) -> [EditorialMark] {
    let original = text as NSString
    let whole = NSRange(location:0,length:original.length)
    var marks: [EditorialMark] = []
    func matches(_ pattern: String) -> [NSTextCheckingResult] {
        (try? NSRegularExpression(pattern:pattern))?.matches(in:text,range:whole) ?? []
    }
    let protected = matches("(?m)^(?:[ \\t]{4,}|\\t|[ \\t]*\u{0060}\u{0060}\u{0060}).*$|(?i:https?://\\S+|www\\.\\S+|[\\w.+-]+@[\\w.-]+\\.[\\w-]+)").map(\.range) + protectedEditorialRanges(text)
    func add(_ match: NSTextCheckingResult,_ replacement: String,_ label: String,_ reason: String) {
        let old = original.substring(with:match.range)
        guard old != replacement, !protected.contains(where:{ NSIntersectionRange($0,match.range).length > 0 }) else { return }
        marks.append(EditorialMark(range:match.range,original:old,replacement:replacement,label:label,reason:reason))
    }
    func preserveCase(_ old: String,_ replacement: String) -> String {
        if old == old.uppercased() { return replacement.uppercased() }
        if old.first?.isUppercase == true { return replacement.prefix(1).uppercased() + String(replacement.dropFirst()) }
        return replacement
    }
    if mode == 2 {
        for rule in grammarRules {
            let phrase = NSRegularExpression.escapedPattern(for:rule.phrase)
            for match in matches("(?i)(?<![\\p{L}\\p{M}\\p{N}_])" + phrase + "(?![\\p{L}\\p{M}\\p{N}_])") {
                add(match,preserveCase(original.substring(with:match.range),rule.replacement),rule.label,rule.reason)
            }
        }
        for match in matches("(?<=[^\\s]) {2,}(?=[^\\s])") { add(match," ","Extra spacing","A single space is customary between prose words. Keep intentional alignment.") }
        for match in matches("(?<=[\\p{L}\\p{N}]) +(?=[,;!?])") { add(match,"","Punctuation spacing","English prose usually has no space before this punctuation.") }
        for match in matches("(?m)(?<=[^\\s]) +(?=\\r?$)") { add(match,"","Trailing space","A trailing space is often unnecessary. Keep intentional line-break formatting.") }
        for match in matches("(?i)(?<![\\p{L}\\p{M}\\p{N}])([a-z]+) +\\1(?![\\p{L}\\p{M}\\p{N}])") {
            add(match,original.substring(with:match.range(at:1)),"Repeated word","This may be an accidental repetition. Some repeated words are grammatical or deliberate.")
        }
    } else {
        let rules: [EditorialRule]
        if mode == 3 || style == "Concise" { rules = clarityRules }
        else if style == "Formal" || style == "Academic" { rules = formalRules }
        else if style == "Conversational" || style == "Friendly" { rules = conversationalRules }
        else { rules = [] }
        for rule in rules {
            let phrase = NSRegularExpression.escapedPattern(for:rule.phrase).replacingOccurrences(of:"'",with:"['’]")
            for match in matches("(?i)(?<![\\p{L}\\p{M}\\p{N}_])" + phrase + "(?![\\p{L}\\p{M}\\p{N}_])") {
                let old = original.substring(with:match.range)
                let value: String
                if old == old.uppercased() { value = rule.replacement.uppercased() }
                else if old.first?.isUppercase == true { value = rule.replacement.prefix(1).uppercased() + String(rule.replacement.dropFirst()) }
                else { value = rule.replacement }
                add(match,value,mode == 3 ? "Clarity" : "Wording",rule.reason)
            }
        }
    }
    var result: [EditorialMark] = []
    for mark in marks.sorted(by:{ $0.range.location == $1.range.location ? $0.range.length > $1.range.length : $0.range.location < $1.range.location }) {
        if let last = result.last, NSMaxRange(last.range) > mark.range.location { continue }
        result.append(mark)
        if result.count == 150 { break }
    }
    return result
}

func editorialPreview(_ original: String,marks: [EditorialMark],accepted: Set<String>) -> String {
    let result = NSMutableString(string:original)
    for mark in marks.filter({ accepted.contains($0.id) }).sorted(by:{ $0.range.location > $1.range.location }) {
        guard NSMaxRange(mark.range) <= result.length, result.substring(with:mark.range) == mark.original else { continue }
        result.replaceCharacters(in:mark.range,with:mark.replacement)
    }
    return String(result)
}
private func editorialPurpose(_ mode: Int) -> String {
    if mode == 1 { return "Compare recorded wording alternatives. Your tone and intention remain yours." }
    if mode == 2 { return "Read the manuscript with marginal notes. Review common grammatical constructions, punctuation and repetition. This rule-based review is not a comprehensive grammar checker." }
    return "Look for shorter familiar English expressions. Preserve deliberate rhythm, imagery and meaning."
}
private func toneGuidance(_ style: String) -> String {
    switch style {
    case "Formal": return "Use precise wording and a respectful register; expand contractions only where appropriate."
    case "Conversational": return "Prefer familiar language and natural phrasing."
    case "Friendly": return "Use a personal greeting, warmth and considerate phrasing; review the familiar-word suggestions."
    case "Concise": return "Remove unnecessary repetition and retain every material fact."
    case "Academic": return "Distinguish evidence from interpretation; keep technical vocabulary and qualifications."
    case "Confident": return "State the central point plainly without adding certainty the evidence does not support."
    case "Persuasive": return "Give reasons and a clear request without inventing evidence."
    case "Expressive": return "Choose imagery and rhythm that fit your own voice."
    default: return "Keep the natural rhythm of the original."
    }
}

struct EditorialSession: Equatable {
    var original: String
    var style = "Formal"
    var submitted = false
    var accepted: Set<String> = []
    var rejected: Set<String> = []
    var shown = 12
    var status = ""
}

struct WritingRevisionForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let page: ChildPage
    let pageId: UUID
    @State private var session: EditorialSession
    @State private var restored = false

    init(page: ChildPage,pageId: UUID) {
        self.page = page; self.pageId = pageId
        _session = State(initialValue:EditorialSession(original:boundedEditorText(page.key,limit:16000)))
    }
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var english: Bool { page.sourceCode == nil || page.sourceCode == "" || page.sourceCode == "en" }
    private var marks: [EditorialMark] { session.submitted && english ? editorialMarks(session.original,mode:page.index,style:session.style) : [] }
    var body: some View {
        let all = marks
        let preview = editorialPreview(session.original,marks:all,accepted:session.accepted)
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: page.index == 1 ? .quillInk : page.index == 2 ? .proof : .clarity)
            Text(page.index == 1 ? "THE EDITOR'S CORRESPONDENCE" : page.index == 2 ? "MARGINAL CORRECTIONS" : "THE CLEARER EXPRESSION")
                .font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text(editorialPurpose(page.index)).font(.lexiconLong(15))
            Text(english ? "Rules: English only · Suggestions require your approval." : "No rules for this selected language. Copy or explore the passage in the dictionary.").font(.lexiconLong(14))
            paper {
                Text("Original manuscript").font(.lexiconDisplay(23))
                TextEditor(text:Binding(get:{ session.original },set:change)).font(.lexiconLong(18)).scrollContentBackground(.hidden)
                    .frame(minHeight:180).accessibilityLabel("Original manuscript")
                Button("Paste manuscript") { if let value = UIPasteboard.general.string { change(value) } }
                Text("\(session.original.utf16.count) / 16,000 text units").font(.lexiconBody(12)).foregroundStyle(p.accent)
            }
            if page.index == 1 {
                Picker("Editorial intention",selection:Binding(get:{ session.style },set:{ session.style = $0; reset() })) {
                    ForEach(["Formal","Conversational","Friendly","Concise","Academic","Confident","Persuasive","Expressive"],id:\.self) { Text($0).tag($0) }
                }.pickerStyle(.menu)
                Text(toneGuidance(session.style)).font(.lexiconLong(15))
                if ["Confident","Persuasive","Expressive"].contains(session.style) { Text("This intention provides a writing guide only; no automated transformation is available.").font(.lexiconLong(14)) }
            }
            if page.index == 2 { Text("Checks include common auxiliary-verb and comparison errors, pronoun case, spacing and repetition. Quoted text and fenced code are protected; every suggestion still needs judgement.").font(.lexiconLong(15)) }
            if page.index == 3 {
                Text("The rules compare fixed phrases, not entire sentence meanings. Review each alternative in its context.").font(.lexiconLong(15))
                Button("Explore recorded synonyms in this passage") {
                    persist();vm.openChild(ChildPage(kind:.writingStudio,key:session.original,index:7,sourceCode:page.sourceCode ?? "en"))
                }.buttonStyle(.bordered).disabled(session.original.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            }
            Button("Examine manuscript") { reset(); session.submitted = true }.buttonStyle(.borderedProminent)
                .disabled(!english || session.original.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            if session.submitted {
                Text("Editorial annotations").font(.lexiconDisplay(23))
                Text("\(all.count) suggestions · \(session.accepted.count) accepted · \(session.rejected.count) declined" + (all.count == 150 ? " · Review limit reached" : "")).font(.lexiconBody(13))
                if all.isEmpty { Text("No matching suggestions. This does not certify that the text is correct or complete.").font(.lexiconLong(15)) }
                ForEach(Array(all.prefix(session.shown))) { mark in annotation(mark) }
                if all.count > session.shown { Button("More annotations") { session.shown += 12 } }
                if !all.isEmpty {
                    Text("Revised manuscript").font(.lexiconDisplay(23))
                    paper { Text(preview).font(.lexiconLong(18)).textSelection(.enabled) }
                    Button("Copy accepted revision") { UIPasteboard.general.string = preview; session.status = "Accepted revision copied." }.buttonStyle(.bordered).disabled(session.accepted.isEmpty)
                    Button("Open as a separate manuscript") {
                        persist()
                        vm.openChild(ChildPage(kind:.draftEditor,key:preview,sourceCode:"en"))
                    }.buttonStyle(.borderedProminent).disabled(session.accepted.isEmpty || preview.utf16.count > 16000)
                    if preview.utf16.count > 16000 { Text("This revision exceeds the draft limit. Copy it or decline some expansions.").font(.lexiconLong(14)) }
                }
            }
            Button("Explore words in the original") {
                persist()
                vm.openChild(ChildPage(kind:.translationStudio,key:session.original,index:5,sourceCode:page.sourceCode))
            }.buttonStyle(.bordered).disabled(session.original.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || session.original.utf16.count > 4096)
            if !session.status.isEmpty { Text(session.status).font(.lexiconLong(14)) }
            Button("Return without changing original") { vm.navigateBack() }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                guard !restored else { return }
                if let prior = vm.editorialSession(for:pageId) { session = prior }
                restored = true
            }
            .onChange(of:session) { _ in if restored { persist() } }
    }
    private func annotation(_ mark: EditorialMark) -> some View {
        let original = session.original as NSString
        let first = max(0,mark.range.location - 45)
        let last = min(original.length,NSMaxRange(mark.range) + 45)
        let leading = original.substring(with: NSRange(location: first, length: mark.range.location - first))
        let trailingStart = NSMaxRange(mark.range)
        let trailing = original.substring(with: NSRange(location: trailingStart, length: last - trailingStart))
        let excerpt = ["…", leading, "[", mark.original, "]", trailing, "…"].joined()
        return paper {
            Text(mark.label.uppercased()).font(.lexiconBody(12)).foregroundStyle(p.accent)
            Text(excerpt)
                .font(.lexiconLong(16)).textSelection(.enabled)
            Text("Suggested: " + (mark.replacement.isEmpty ? "(remove extra space)" : mark.replacement)).font(.lexiconDisplay(19))
            Text(mark.reason).font(.lexiconLong(15))
            if session.accepted.contains(mark.id) || session.rejected.contains(mark.id) {
                Text(session.accepted.contains(mark.id) ? "Accepted" : "Declined").foregroundStyle(p.accent)
                Button("Reconsider") { session.accepted.remove(mark.id); session.rejected.remove(mark.id) }
            } else {
                HStack {
                    Button("Accept") { session.accepted.insert(mark.id) }.buttonStyle(.bordered)
                    Button("Decline") { session.rejected.insert(mark.id) }.buttonStyle(.bordered)
                }
            }
        }
    }
    private func change(_ value: String) {
        guard value.utf16.count <= 16000 else { session.status = "Choose a passage of up to 16,000 text units."; return }
        session.original = value; reset()
    }
    private func reset() {
        session.submitted = false; session.accepted = []; session.rejected = []; session.shown = 12; session.status = ""
    }
    private func persist() { vm.rememberEditorialSession(session,for:pageId) }
    private func paper<Content:View>(@ViewBuilder _ content: () -> Content) -> some View {
        VStack(alignment:.leading,spacing:8,content:content).padding(12).frame(maxWidth:.infinity,alignment:.leading)
            .background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
    }
}

private func correspondenceKinds(_ mode: Int) -> [String] {
    if mode == 4 { return ["Reply","Job application","Request","Follow-up"] }
    if mode == 5 { return ["Message","Caption","Comment","Reply"] }
    return ["Scene","Poetry","Dialogue","Description"]
}
struct GuidedWritingSession: Equatable {
    var kind: String
    var draft: String
    var language: String
    var showOriginal: Bool
    var original = ""
    var source = "en"
    var title = ""
    var intention = ""
    var target = ""
    var audience = ""
    var setting = ""
    var character = ""
    var tension = ""
    var imagery = ""
    var checks: Set<Int> = []
    var originalSelection = NSRange(location:0,length:0)
    var draftSelection = NSRange(location:0,length:0)
    var id = UUID().uuidString
    var status = ""
}
struct GuidedWritingForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let route: ChildPage
    let pageId: UUID
    @State private var session: GuidedWritingSession
    @State private var restored = false
    init(route: ChildPage,pageId: UUID) {
        self.route = route; self.pageId = pageId
        _session = State(initialValue:GuidedWritingSession(kind:correspondenceKinds(route.index)[0],
            draft:boundedEditorText(route.key,limit:16000),language:route.sourceCode ?? "en",showOriginal:route.index == 4))
    }
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var mode: Int { route.index }
    private var empty: Bool { session.draft.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var prompt: String {
        switch session.kind {
        case "Job application": return "Refer to the actual role and request. Mention only experience and availability you can confirm."
        case "Request": return "State your request, its context and a practical next step."
        case "Follow-up": return "Refer to the earlier letter and ask a specific question."
        case "Caption": return "Begin with the moment behind the image."
        case "Poetry": return "Listen to the rhythm and choose a concrete image."
        case "Dialogue": return "Give each speaker a reason to speak."
        case "Description": return "Notice light, texture, scent and sound."
        default: return mode == 6 ? "Give the scene a place, a character and a change that matters." : "Acknowledge the reader, answer the actual question and state your next step."
        }
    }
    private var output: String { mode == 4 && !session.title.isEmpty ? "Subject: " + session.title + "\n\n" + session.draft : session.draft }
    var body: some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: mode == 4 ? .returnLetter : mode == 5 ? .pairedLetters : .storyHearth)
            Text(mode == 4 ? "THE CORRESPONDENCE TABLE" : mode == 5 ? "THE PERSONAL LETTER" : "THE STORYTELLER'S WINDOW").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Picker("Intention",selection:$session.kind) {
                ForEach(correspondenceKinds(mode),id:\.self) { Text($0).tag($0) }
            }.pickerStyle(.menu)
            Text(prompt).font(.lexiconLong(16))
            if mode != 6 {
                if mode == 5 { Button(session.showOriginal ? "Hide original message" : "Read original message") { session.showOriginal.toggle() } }
                if session.showOriginal { incoming }
            }
            if mode != 6 {
                TextField("Reader or recipient (optional)",text:$session.audience).textFieldStyle(.roundedBorder)
                    .onChange(of:session.audience) { value in session.audience = boundedEditorText(value,limit:300); session.checks = [] }
            }
            TextField(mode == 6 ? "Scene or idea" : "What must your message say?",text:$session.intention,axis:.vertical)
                .lineLimit(2...5).textFieldStyle(.roundedBorder)
                .onChange(of:session.intention) { value in session.intention = boundedEditorText(value,limit:1000) }
            if mode == 6 { storyNotebook }
            manuscript
            review
            actions
            Text("Nothing is sent automatically. Incoming text and planning fields remain in the current session; only the outgoing draft is saved.").font(.lexiconLong(14))
            if !session.status.isEmpty { Text(session.status).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                guard !restored else { return }
                if let prior = vm.guidedWritingSession(for:pageId) { session = prior }
                restored = true
            }
            .onChange(of:session) { _ in if restored { persist() } }
            .onChange(of:session.draft) { _ in session.checks = [] }
            .onChange(of:session.original) { _ in session.checks = [] }
            .onChange(of:session.kind) { _ in session.checks = [] }
            .onChange(of:session.language) { _ in session.checks = [] }
            .onChange(of:session.source) { _ in session.checks = [] }
            .onChange(of:session.title) { _ in session.checks = [] }
            .onChange(of:session.intention) { _ in session.checks = [] }
    }
    private var incoming: some View {
        paper {
            Text("The incoming letter").font(.lexiconDisplay(23))
            languageMenu("Incoming language",$session.source)
            ScanManuscriptEditor(text:$session.original,selection:$session.originalSelection,ink:UIColor(p.foreground),maxTextUnits:16000,editorLabel:"Original text").frame(minHeight:160)
            Button("Paste incoming text") { paste(incoming:true) }
            Button("Understand selected words") { explore(incoming:true) }.buttonStyle(.bordered).disabled(session.original.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            Text("Select a difficult word to find recorded meanings or translations. The original remains separate.").font(.lexiconLong(14))
        }
    }
    private var storyNotebook: some View {
        paper {
            Text("The storyteller's notebook").font(.lexiconDisplay(23))
            Text("A place to gather details before they become a story.").font(.lexiconLong(15))
            storyField("Place, season and time",$session.setting,1000)
            storyField("Character or narrative voice",$session.character,1000)
            storyField("Desire, tension or change",$session.tension,1000)
            storyField("Light, texture, scent and sound",$session.imagery,1500)
            Button("Keep planning notes separately") {
                let fields = [("Form",session.kind),("Idea",session.intention),("Setting",session.setting),("Voice",session.character),("Change",session.tension),("Sensory details",session.imagery)]
                let body = fields.filter { !$0.1.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty }.map { $0.0 + "\n" + $0.1 }.joined(separator:"\n\n")
                persist()
                let note = vm.addNote(category:.idea,title:session.title.isEmpty ? "Story notebook" : session.title,body:body)
                vm.openChild(ChildPage(kind:.note,key:note.id))
            }.buttonStyle(.bordered).disabled([session.intention,session.setting,session.character,session.tension,session.imagery].allSatisfy { $0.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty })
            Text("Choose a word in your draft to explore its recorded meanings. Let the language follow the character rather than replacing the character's voice.").font(.lexiconLong(14))
        }
    }
    private func storyField(_ label: String,_ value: Binding<String>,_ limit: Int) -> some View {
        TextField(label,text:Binding(get:{ value.wrappedValue },set:{ value.wrappedValue = boundedEditorText($0,limit:limit) }),axis:.vertical)
            .lineLimit(1...5).textFieldStyle(.roundedBorder)
    }
    private var manuscript: some View {
        VStack(alignment:.leading,spacing:8) {
            Text(mode == 4 ? "Your reply" : "Your own words").font(.lexiconDisplay(23))
            languageMenu("Writing language",$session.language)
            TextField(mode == 4 ? "Subject" : "Title (optional)",text:$session.title).textFieldStyle(.roundedBorder)
                .onChange(of:session.title) { value in session.title = boundedEditorText(value,limit:160) }
            paper {
                ScanManuscriptEditor(text:$session.draft,selection:$session.draftSelection,ink:UIColor(p.foreground),maxTextUnits:16000,editorLabel:"Manuscript",allowsAutocorrection:true).frame(minHeight:240)
                Text("\(session.draft.utf16.count) / 16,000 text units").font(.lexiconBody(12)).foregroundStyle(p.accent)
                Button("Paste into manuscript") { paste(incoming:false) }
                Button("Explore selected expression") { explore(incoming:false) }.buttonStyle(.bordered).disabled(selected(incoming:false).trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            }
        }
    }
    private var review: some View {
        let labels = mode == 4 ? ["I understood the request","Facts and dates are correct","The reply answers the question","The next step is clear"] :
            mode == 5 ? ["My point is clear","The tone suits the reader","Names and facts are accurate","I have read it before sharing"] :
            ["The voice is my own","The details serve the scene","The rhythm suits the form","The words express the intended meaning"]
        return VStack(alignment:.leading,spacing:8) {
            if mode == 5 {
                Text("Length and rhythm").font(.lexiconDisplay(21))
                TextField("Your own length target (optional)",text:$session.target).keyboardType(.numberPad).textFieldStyle(.roundedBorder)
                    .onChange(of:session.target) { value in session.target = String(value.filter { "0123456789".contains($0) }.prefix(5)) }
                let count = session.draft.unicodeScalars.count
                Text("\(count) Unicode code points").font(.lexiconBody(13))
                if let goal = Int(session.target),goal > 0 {
                    Text(count > goal ? "\(count-goal) over your target." : "\(goal-count) remaining.").font(.lexiconLong(15))
                }
                Text("This is your own target, not a platform-specific post limit.").font(.lexiconLong(14))
            }
            Text(mode == 6 ? "Read as a storyteller" : "Read it once more").font(.lexiconDisplay(22))
            ForEach(Array(labels.enumerated()),id:\.offset) { n,label in
                Toggle(label,isOn:Binding(get:{ session.checks.contains(n) },set:{ checked in
                    if checked { session.checks.insert(n) } else { session.checks.remove(n) }
                }))
            }
            Text("A personal review, not an automated accuracy certificate.").font(.lexiconLong(14))
        }
    }
    private var actions: some View {
        VStack(alignment:.leading,spacing:8) {
            if session.language != "en" { Text("Editorial wording rules currently cover English only.").font(.lexiconLong(14)) }
            Button("Review tone") { revise(1) }.buttonStyle(.bordered).disabled(empty || session.language != "en")
            Button("Review punctuation and spacing") { revise(2) }.buttonStyle(.bordered).disabled(empty || session.language != "en")
            Button("Review clearer wording") { revise(3) }.buttonStyle(.bordered).disabled(empty || session.language != "en")
            Button("Save manuscript") {
                let row = DeskDraft(id:session.id,title:session.title.isEmpty ? session.kind : session.title,body:session.draft,language:session.language,updated:Date())
                session.status = WritingDeskStore.save(row) ? "Saved in your writing desk." : "Unable to save. Check your draft shelf."
            }.buttonStyle(.borderedProminent).disabled(empty)
            Button("Open separate manuscript in Draft Editor") {
                persist(); vm.openChild(ChildPage(kind:.draftEditor,key:session.draft,sourceCode:session.language))
            }.buttonStyle(.bordered).disabled(empty)
            Button("Copy draft") { UIPasteboard.general.string = output; session.status = "Draft copied." }.buttonStyle(.bordered).disabled(empty)
            if !empty { ShareLink(item:output) { Label("Share draft",systemImage:"square.and.arrow.up") }.buttonStyle(.bordered) }
        }
    }
    private func languageMenu(_ label: String,_ value: Binding<String>) -> some View {
        Menu { ForEach(languages) { item in Button(item.name) { value.wrappedValue = item.code } } } label: {
            HStack {
                Text(label + " · " + (languages.first { $0.code == value.wrappedValue }?.name ?? value.wrappedValue)).font(.lexiconDisplay(17))
                Spacer(); Image(systemName:"chevron.down")
            }.padding(10).frame(minHeight:44).background(p.background,in:RoundedRectangle(cornerRadius:9))
        }
    }
    private func selected(incoming: Bool) -> String {
        let value = (incoming ? session.original : session.draft) as NSString
        let range = incoming ? session.originalSelection : session.draftSelection
        guard range.location <= value.length,range.length <= value.length-range.location else { return "" }
        return value.substring(with:range)
    }
    private func paste(incoming: Bool) {
        guard let copied = UIPasteboard.general.string else { return }
        let value = (incoming ? session.original : session.draft) as NSString
        let range = incoming ? session.originalSelection : session.draftSelection
        guard range.location <= value.length,range.length <= value.length-range.location else { return }
        let next = value.replacingCharacters(in:range,with:copied)
        guard next.utf16.count <= 16000 else { session.status = "Choose a shorter excerpt. Existing text is unchanged."; return }
        let position = NSRange(location:range.location+copied.utf16.count,length:0)
        if incoming { session.original = next; session.originalSelection = position }
        else { session.draft = next; session.draftSelection = position }
    }
    private func explore(incoming: Bool) {
        let selection = selected(incoming:incoming)
        let text = selection.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty ? (incoming ? session.original : session.draft) : selection
        guard text.utf16.count <= 4096 else { session.status = "Select a shorter excerpt, up to 4,096 text units."; return }
        persist()
        vm.openChild(ChildPage(kind:.translationStudio,key:text,index:5,sourceCode:incoming ? session.source : session.language))
    }
    private func revise(_ index: Int) {
        let selection = selected(incoming:false)
        persist(); vm.openChild(ChildPage(kind:.writingStudio,key:selection.isEmpty ? session.draft : selection,index:index,sourceCode:session.language))
    }
    private func persist() { vm.rememberGuidedWritingSession(session,for:pageId) }
    private func paper<Content:View>(@ViewBuilder _ content: () -> Content) -> some View {
        VStack(alignment:.leading,spacing:8,content:content).padding(12).frame(maxWidth:.infinity,alignment:.leading)
            .background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
    }
}

struct DeskDraft: Codable, Identifiable {
    let id: String
    var title: String
    var body: String
    var language: String
    var updated: Date
}

private let writingBackupBytes=4*1024*1024
private struct PortableDeskDraft:Codable {
    let id:String
    let title:String
    let body:String
    let language:String
    let updated:Int64
    init(_ draft:DeskDraft) {
        id=draft.id;title=draft.title;body=draft.body;language=draft.language
        updated=Int64(draft.updated.timeIntervalSince1970*1000)
    }
    var draft:DeskDraft{DeskDraft(id:id,title:title,body:body,language:language,updated:Date(timeIntervalSince1970:Double(updated)/1000))}
    var valid:Bool{
        guard UUID(uuidString:id) != nil,title.utf16.count<=160,body.utf16.count<=16000,
              !title.contains("\u{0}"),!body.contains("\u{0}"),
              !title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || !body.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty,
              language.utf16.count<=64,language.range(of:"^[A-Za-z0-9-]*$",options:.regularExpression) != nil,
              updated>=0,updated<=253402300799999 else{return false}
        return true
    }
}
private struct PortableWritingArchive:Codable {
    let format:String
    let drafts:[PortableDeskDraft]
    static func validated(_ rows:[PortableDeskDraft])throws->[DeskDraft] {
        guard rows.count<=50,rows.allSatisfy(\.valid),Set(rows.map{$0.id.lowercased()}).count==rows.count else{throw CocoaError(.fileReadCorruptFile)}
        return rows.map(\.draft)
    }
    static func read(_ data:Data)throws->[DeskDraft] {
        guard data.count<=writingBackupBytes else{throw CocoaError(.fileReadTooLarge)}
        let archive=try JSONDecoder().decode(Self.self,from:data)
        guard archive.format=="lexora-writing-v1" else{throw CocoaError(.fileReadCorruptFile)}
        return try validated(archive.drafts)
    }
    static func write(_ rows:[DeskDraft])throws->Data {
        guard rows.allSatisfy({$0.updated.timeIntervalSince1970.isFinite && $0.updated.timeIntervalSince1970>=0 && $0.updated.timeIntervalSince1970<=253402300799.999}) else{throw CocoaError(.fileReadCorruptFile)}
        let portable=rows.map(PortableDeskDraft.init)
        _=try validated(portable)
        let data=try JSONEncoder().encode(Self(format:"lexora-writing-v1",drafts:portable))
        guard data.count<=writingBackupBytes else{throw CocoaError(.fileWriteOutOfSpace)}
        return data
    }
}
enum WritingDeskStore {
    private static let key = "lexora.writing-desk.drafts"
    static func checkedLoad()throws->[DeskDraft] {
        guard let stored=UserDefaults.standard.object(forKey:key) else{return []}
        guard let data=stored as? Data,data.count<=writingBackupBytes else{throw CocoaError(.fileReadCorruptFile)}
        let rows=try JSONDecoder().decode([DeskDraft].self,from:data)
        _=try PortableWritingArchive.write(rows)
        return rows.sorted{$0.updated>$1.updated}
    }
    static func load()->[DeskDraft]{(try? checkedLoad()) ?? []}
    private static func write(_ items:[DeskDraft])->Bool{
        guard (try? PortableWritingArchive.write(items)) != nil,
              let data=try? JSONEncoder().encode(items),data.count<=writingBackupBytes else{return false}
        UserDefaults.standard.set(data,forKey:key)
        return true
    }
    static func save(_ draft:DeskDraft)->Bool{
        guard let existing=try? checkedLoad(),
              existing.count<50 || existing.contains(where:{$0.id.caseInsensitiveCompare(draft.id) == .orderedSame}) else{return false}
        return write([draft]+existing.filter{$0.id.caseInsensitiveCompare(draft.id) != .orderedSame})
    }
    static func remove(_ id:String)->Bool{
        guard let existing=try? checkedLoad() else{return false}
        return write(existing.filter{$0.id.caseInsensitiveCompare(id) != .orderedSame})
    }
    static func restore(_ drafts:[DeskDraft])throws->Int{
        let current=try checkedLoad()
        let ids=Set(current.map{$0.id.lowercased()})
        let additions=drafts.filter{!ids.contains($0.id.lowercased())}
        guard additions.isEmpty || write(current+additions) else{throw CocoaError(.fileWriteUnknown)}
        return additions.count
    }
}
private struct WritingArchiveDocument:FileDocument{
    static var readableContentTypes:[UTType]{[.json]}
    var data:Data
    init(data:Data){self.data=data}
    init(configuration:ReadConfiguration)throws{
        guard let bytes=configuration.file.regularFileContents,bytes.count<=writingBackupBytes else{throw CocoaError(.fileReadTooLarge)}
        data=bytes
    }
    func fileWrapper(configuration:WriteConfiguration)throws->FileWrapper{FileWrapper(regularFileWithContents:data)}
}
struct WritingBackupForm:View {
    @State private var rows=try? WritingDeskStore.checkedLoad()
    @State private var pending:[DeskDraft]?
    @State private var busy=false
    @State private var importing=false
    @State private var exporting=false
    @State private var document=WritingArchiveDocument(data:Data())
    @State private var status=""
    var body:some View{
        VStack(alignment:.leading,spacing:12){
            Text("Your words, kept together").font(.lexiconDisplay(25))
            Text("Carry saved manuscripts, titles, languages and last edited dates between devices. Unsaved sessions are excluded. This is an unencrypted private file; no text is uploaded.").font(.lexiconLong(16))
            if let rows{
                Text("\(rows.count) saved drafts · 50 drafts and 4 MiB maximum").font(.lexiconLong(14))
                Button("Export writing archive"){
                    do{document=WritingArchiveDocument(data:try PortableWritingArchive.write(WritingDeskStore.checkedLoad()));exporting=true}
                    catch{status="Unable to export the complete writing desk."}
                }.buttonStyle(.borderedProminent).disabled(busy || rows.isEmpty)
                Button("Choose writing archive"){importing=true}.buttonStyle(.bordered).disabled(busy)
                if let pending{
                    let ids=Set(rows.map{$0.id.lowercased()}),missing=pending.filter{!ids.contains($0.id.lowercased())}
                    Text("\(pending.count) drafts · \(missing.count) new · \(pending.count-missing.count) existing IDs skipped. Existing manuscripts are never replaced.").font(.lexiconLong(15))
                    ForEach(Array(missing.prefix(10))){row in Text(row.title.isEmpty ? "Untitled manuscript" : row.title).font(.lexiconLong(15))}
                    if missing.count>10{Text("And \(missing.count-10) more drafts.").font(.lexiconLong(14))}
                    Button("Restore new drafts"){
                        do{let count=try WritingDeskStore.restore(pending);self.rows=try WritingDeskStore.checkedLoad();self.pending=nil;status="\(count) drafts restored."}
                        catch{status="Unable to restore the archive. Existing manuscripts are unchanged."}
                    }.buttonStyle(.borderedProminent).disabled(busy || missing.isEmpty || ids.count+missing.count>50)
                    Button("Discard backup preview"){self.pending=nil}
                }
            }else{Text("The writing store is unreadable. Nothing has been overwritten.").font(.lexiconLong(15))}
            if busy{ProgressView("Reading archive…")}
            if !status.isEmpty{Text(status).font(.lexiconLong(14))}
        }
        .fileExporter(isPresented:$exporting,document:document,contentType:.json,defaultFilename:"lexora-writing.json"){result in
            document=WritingArchiveDocument(data:Data())
            switch result{case .success:status="Writing archive saved.";case .failure:status="Unable to write the archive."}
        }
        .fileImporter(isPresented:$importing,allowedContentTypes:[.json,.plainText]){result in
            guard case .success(let url)=result else{return}
            pending=nil;busy=true;status=""
            DispatchQueue.global(qos:.userInitiated).async{
                let access=url.startAccessingSecurityScopedResource();defer{if access{url.stopAccessingSecurityScopedResource()}}
                let loaded=try? {()->[DeskDraft] in
                    let handle=try FileHandle(forReadingFrom:url);defer{try? handle.close()}
                    var data=Data()
                    while let chunk=try handle.read(upToCount:8192),!chunk.isEmpty{
                        guard chunk.count<=writingBackupBytes-data.count else{throw CocoaError(.fileReadTooLarge)}
                        data.append(chunk)
                    }
                    return try PortableWritingArchive.read(data)
                }()
                DispatchQueue.main.async{busy=false;pending=loaded;if loaded==nil{status="This writing archive is invalid or exceeds its limits."}}
            }
        }
    }
}

struct WritingStudioDesk: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var drafts = WritingDeskStore.load()
    @State private var query = ""
    @State private var status = ""
    @State private var pending: DeskDraft?
    @State private var confirming = false
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }
    }
    private var visible: [DeskDraft] {
        let needle = query.trimmingCharacters(in:.whitespacesAndNewlines)
        return drafts.filter { needle.isEmpty || $0.title.localizedCaseInsensitiveContains(needle) || $0.body.localizedCaseInsensitiveContains(needle) }
    }
    var body: some View {
        VStack(alignment:.leading,spacing:13) {
            TranslationWorkshopArtwork(motif: .writingDesk)
            Text("THE LITERARY WRITING ROOM").font(.lexiconDisplay(12)).tracking(1.4).foregroundStyle(p.accent)
            Text("A place for your own words").font(.lexiconDisplay(26))
            Text("Begin with a thought, a letter or a scene. Keep your voice; use the dictionary and editorial tools only when you need them.").font(.lexiconLong(16))
            paper {
                Button("Open a blank manuscript") { vm.openChild(ChildPage(kind:.draftEditor)) }.buttonStyle(.borderedProminent)
                Button("Begin with copied text") {
                    let input = UIPasteboard.general.string ?? ""
                    if input.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty { status = "There is no text to paste." }
                    else if input.utf16.count > 16000 { status = "Select a shorter passage of up to 16,000 text units." }
                    else { vm.openChild(ChildPage(kind:.draftEditor,key:input)) }
                }.buttonStyle(.bordered)
                if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
            }
            Text("The editor's desk").font(.lexiconDisplay(22))
            action("Rewrite & Tone","Compare English register and wording alternatives") { open(1) }
            action("Grammar & Proofreading","Review common grammar patterns, spacing and punctuation") { open(2) }
            action("Paraphrase & Clarity","Review simpler expressions without replacing your meaning") { open(3) }
            Text("The correspondence table").font(.lexiconDisplay(22))
            action("Email & Professional Replies","Write beside the incoming letter") { open(4) }
            action("Social & Message Composer","Prepare a message in your own voice") { open(5) }
            Text("The storyteller's corner").font(.lexiconDisplay(22))
            action("Creative Writing Desk","Find a scene, character or expression") { open(6) }
            action("Quick templates","Choose a starting point from your templates") { vm.navigate(to:.quickTemplates) }
            action("Vocabulary & expression","Find exact meanings, synonyms and pronunciation") {
                vm.openChild(ChildPage(kind:.translationStudio,index:5))
            }
            action("Vocabulary Revision","Revise vocabulary in a draft") { open(7) }
            Text("Your manuscripts").font(.lexiconDisplay(23))
            Button("Carry your writing desk"){vm.openChild(ChildPage(kind:.settings,index:14))}.buttonStyle(.bordered)
            TextField("Find a draft",text:$query).textFieldStyle(.roundedBorder)
                .onChange(of:query) { value in if value.count > 160 { query = String(value.prefix(160)) } }
            if visible.isEmpty { Text(drafts.isEmpty ? "No saved drafts yet. Your first manuscript begins with a blank page." : "No matching drafts.").font(.lexiconLong(15)) }
            ForEach(visible) { draft in
                paper {
                    Text(draft.title.isEmpty ? "Untitled manuscript" : draft.title).font(.lexiconDisplay(21))
                    Text((languages.first { $0.code == draft.language }?.name ?? draft.language) + " · " + draft.updated.formatted(date:.abbreviated,time:.omitted))
                        .font(.lexiconBody(12)).foregroundStyle(p.accent)
                    Text(String(draft.body.prefix(140)) + (draft.body.count > 140 ? "…" : "")).font(.lexiconLong(15))
                    Button("Continue manuscript") { vm.openChild(ChildPage(kind:.draftEditor,key:draft.id,index:1)) }
                    Button("Remove draft",role:.destructive) { pending = draft; confirming = true }
                }
            }
            if drafts.count >= 50 { Text("Your desk holds 50 saved manuscripts. Remove an old draft or keep it in Notes before saving another.").font(.lexiconLong(15)) }
            Text("Drafts stay in your writing desk. Editorial rules are limited to English; other languages can still be written and explored in the dictionary.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear { drafts = WritingDeskStore.load() }
            .inlineConfirmation("Remove manuscript?",isPresented:$confirming,titleVisibility:.visible) {
                Button("Remove",role:.destructive) { confirming = false; 
                    if let pending, WritingDeskStore.remove(pending.id) { drafts = WritingDeskStore.load(); status = "Draft removed." }
                    else { status = "The draft could not be removed." }
                    pending = nil
                }
                Button("Cancel",role:.cancel) { confirming = false;  pending = nil }
            } message: { Text("Only this saved draft will be removed. Notes and previously exported copies are unchanged.") }
    }
    private func open(_ index: Int) { vm.openChild(ChildPage(kind:.writingStudio,index:index)) }
    private func paper<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        VStack(alignment:.leading,spacing:8,content:content).padding(14).frame(maxWidth:.infinity,alignment:.leading)
            .background(p.card,in:RoundedRectangle(cornerRadius:14))
            .overlay(RoundedRectangle(cornerRadius:14).stroke(p.border,lineWidth:1))
    }
    private func action(_ title: String,_ detail: String,perform: @escaping () -> Void) -> some View {
        Button(action:perform) {
            paper {
                Text(title).font(.lexiconDisplay(19)).foregroundStyle(p.foreground)
                Text(detail).font(.lexiconLong(13)).foregroundStyle(p.mutedForeground)
            }
        }.buttonStyle(.plain)
    }
}


struct VocabularyRevisionSession:Equatable {
    var text:String
    var language:String
    var selection=NSRange(location:0,length:0)
    var searched=false
    var chosenId=""
    var replacement=""
    var status=""
    var undo:[String]=[]
}
struct VocabularyRevisionForm:View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let pageId:UUID
    @State private var session:VocabularyRevisionSession
    @State private var restored=false
    init(page:ChildPage,pageId:UUID){
        self.pageId=pageId
        _session=State(initialValue:VocabularyRevisionSession(text:boundedEditorText(page.key,limit:16000),language:page.sourceCode ?? "en"))
    }
    private var p:LexiconPalette {lexiconPalette(scheme)}
    private var languages:[StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map{StudioLanguage(code:$0.code,name:$0.name)} ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map{StudioLanguage(code:$0.1,name:$0.0)}
        var seen=Set<String>()
        return all.filter{seen.insert($0.code).inserted}.sorted{$0.name < $1.name}
    }
    private var selected:String {
        let value=session.text as NSString
        let range=session.selection
        guard range.location<=value.length,range.length<=value.length-range.location else{return ""}
        return value.substring(with:range)
    }
    private var entries:[WordEntry] {
        guard session.searched,!selected.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty,selected.utf16.count<=160,
            let language=languages.first(where:{$0.code==session.language}) else{return []}
        return vm.translationEntries(selected.trimmingCharacters(in:.whitespacesAndNewlines),sourceName:language.name)
    }
    private var chosen:WordEntry? {entries.first{$0.id==session.chosenId}}
    private var synonyms:[String] {
        var seen=Set<String>()
        return (chosen?.synonyms ?? []).filter{!$0.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty && $0.caseInsensitiveCompare(selected.trimmingCharacters(in:.whitespacesAndNewlines)) != .orderedSame && $0.utf16.count<=160 && seen.insert($0).inserted}
    }
    private var preview:String? {
        guard chosen != nil,synonyms.contains(session.replacement) else{return nil}
        let value=session.text as NSString
        let range=session.selection
        guard range.location<=value.length,range.length<=value.length-range.location else{return nil}
        return value.replacingCharacters(in:range,with:session.replacement)
    }
    private func reset(){session.searched=false;session.chosenId="";session.replacement="";session.status=""}
    private func persist(){vm.rememberVocabularyRevisionSession(session,for:pageId)}
    var body:some View {
        VStack(alignment:.leading,spacing:12){
            TranslationWorkshopArtwork(motif:.meaningBranches)
            Text("THE THESAURUS MARGIN").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Select an exact occurrence in this working copy, choose its recorded dictionary sense and inspect its synonyms. A related word is not necessarily a valid replacement in every sentence.").font(.lexiconLong(15))
            Picker("Language",selection:Binding(get:{session.language},set:{session.language=$0;reset()})){
                ForEach(languages){Text($0.name).tag($0.code)}
            }.pickerStyle(.menu)
            ScanManuscriptEditor(text:Binding(get:{session.text},set:{value in
                if value != session.text {session.undo.removeAll();session.text=boundedEditorText(value,limit:16000);reset()}
            }),selection:Binding(get:{session.selection},set:{range in
                if range != session.selection {session.selection=range;reset()}
            }),ink:UIColor(p.foreground),maxTextUnits:16000,editorLabel:"Working passage",allowsAutocorrection:true).frame(minHeight:220)
            Text(selected.isEmpty ? "Touch and hold a word or phrase to select an occurrence." : "Selected occurrence: "+boundedEditorText(selected,limit:160)).font(.lexiconLong(15))
            Button("Find exact dictionary senses"){session.searched=true;session.chosenId="";session.replacement="";session.status=""}
                .buttonStyle(.borderedProminent).disabled(selected.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || selected.utf16.count>160 || !languages.contains{$0.code==session.language})
            if session.searched {
                let matches=entries
                if matches.isEmpty{Text("No exact dictionary entry for this selection in the chosen language.").font(.lexiconLong(15))}
                ForEach(Array(matches.prefix(64))){entry in
                    Button{session.chosenId=entry.id;session.replacement=""} label:{
                        VStack(alignment:.leading,spacing:5){
                            Text(entry.word+" · "+entry.partOfSpeechLabel).font(.lexiconDisplay(18))
                            Text(entry.definitions.first ?? "Meaning not recorded").font(.lexiconLong(15))
                            if session.chosenId==entry.id{Text("Selected sense record").foregroundStyle(p.accent)}
                        }.frame(maxWidth:.infinity,alignment:.leading)
                    }.buttonStyle(.bordered)
                }
                if chosen != nil {
                    Text("Recorded synonyms").font(.lexiconDisplay(23))
                    let options=synonyms
                    if options.isEmpty{Text("No synonyms are recorded for this entry.").font(.lexiconLong(15))}
                    ForEach(Array(options.prefix(100)),id:\.self){candidate in
                        Button(session.replacement==candidate ? "✓ "+candidate : candidate){session.replacement=candidate;session.status=""}
                    }
                    if options.count>100{Text("Showing the first 100 recorded alternatives.").font(.lexiconLong(14))}
                }
            }
            if let proposed=preview {
                Text("Proposed working copy").font(.lexiconDisplay(22))
                Text(proposed).font(.lexiconLong(17)).textSelection(.enabled)
                Text("Only the selected occurrence changes. Review grammar, capitalization and meaning before applying.").font(.lexiconLong(14))
                Button("Apply to working copy"){
                    session.undo=Array((session.undo+[session.text]).suffix(24))
                    let location=session.selection.location
                    let count=session.replacement.utf16.count
                    session.text=proposed;session.selection=NSRange(location:location,length:count)
                    reset();session.status="Replacement applied to this working copy only."
                }.buttonStyle(.borderedProminent).disabled(proposed.utf16.count>16000)
            }
            Button("Undo last applied replacement"){
                if let previous=session.undo.popLast(){session.text=previous;session.selection=NSRange(location:0,length:0);reset()}
            }.buttonStyle(.bordered).disabled(session.undo.isEmpty)
            Button("Copy working passage"){UIPasteboard.general.string=session.text;session.status="Working copy copied."}.buttonStyle(.bordered).disabled(session.text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            Button("Open as a separate manuscript"){
                persist();vm.openChild(ChildPage(kind:.draftEditor,key:session.text,sourceCode:session.language))
            }.buttonStyle(.borderedProminent).disabled(session.text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            if !session.status.isEmpty{Text(session.status).font(.lexiconLong(14))}
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear{
                guard !restored else{return}
                if let previous=vm.vocabularyRevisionSession(for:pageId){session=previous}
                restored=true
            }.onChange(of:session){_ in if restored{persist()}}
    }
}
