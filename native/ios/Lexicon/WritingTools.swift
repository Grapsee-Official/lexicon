import SwiftUI
import UIKit

struct WritingDraftForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var title = ""
    @State private var draft: String
    @State private var undo: [String] = []
    @State private var redo: [String] = []

    init(initial: String) { _draft = State(initialValue: initial) }

    private var editing: Binding<String> {
        Binding(get: { draft }, set: { value in
            guard value.count <= 16_000, value != draft else { return }
            undo = Array((undo + [draft]).suffix(24))
            redo = []
            draft = value
        })
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TextField("Title", text: $title).textFieldStyle(.roundedBorder)
            TextEditor(text: editing)
                .font(.lexiconLong(17))
                .frame(minHeight: 225)
                .accessibilityLabel("Draft")
            Text("\(draft.split(whereSeparator: \.isWhitespace).count) words").font(.lexiconBody(13))
            HStack {
                Button("Undo") {
                    if let previous = undo.popLast() { redo.append(draft); draft = previous }
                }.disabled(undo.isEmpty)
                Button("Redo") {
                    if let next = redo.popLast() { undo.append(draft); draft = next }
                }.disabled(redo.isEmpty)
            }
            Button("Save to Notes") {
                let label = String(title.trimmingCharacters(in: .whitespacesAndNewlines).prefix(160))
                vm.addNote(category: .personal, title: label.isEmpty ? "Untitled draft" : label, body: draft)
                if let note = vm.notes.first { vm.openChild(ChildPage(kind: .note, key: note.id)) }
            }
            .buttonStyle(.borderedProminent)
            .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            Button("Review tone") {
                vm.openChild(ChildPage(kind: .writingStudio, key: draft, index: 1))
            }.disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
    }
}

struct WritingRevisionForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let page: ChildPage
    @State private var original: String
    @State private var suggestion: String?
    @State private var friendly = false

    init(page: ChildPage) {
        self.page = page
        _original = State(initialValue: page.key)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(page.index == 1 ? "Preview a few offline English tone changes." :
                 page.index == 2 ? "Check spacing and common punctuation spacing." :
                 "Preview simpler versions of common English phrases.").font(.lexiconLong(15))
            TextEditor(text: $original).font(.lexiconLong(17)).frame(minHeight: 165)
                .accessibilityLabel("Original")
                .onChange(of: original) { value in
                    if value.count > 16_000 { original = String(value.prefix(16_000)) }
                    suggestion = nil
                }
            if page.index == 1 {
                Toggle("Conversational tone", isOn: $friendly).onChange(of: friendly) { _ in suggestion = nil }
            }
            Button("Preview changes") { suggestion = reviseDraft() }
                .buttonStyle(.borderedProminent)
                .disabled(original.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            if let suggestion {
                if suggestion == original { Text("No changes suggested by the offline rules.") }
                else {
                    Text("Suggested version").font(.lexiconDisplay(18))
                    Text(suggestion).font(.lexiconLong(17)).textSelection(.enabled)
                    Button("Copy suggestion") { UIPasteboard.general.string = suggestion }
                    Button("Open as draft") { vm.openChild(ChildPage(kind: .draftEditor, key: suggestion)) }
                }
            }
        }
    }

    private func reviseDraft() -> String {
        if page.index == 2 {
            return original.replacingOccurrences(of: " {2,}", with: " ", options: .regularExpression)
                .replacingOccurrences(of: " +([,;!?])", with: "$1", options: .regularExpression)
                .replacingOccurrences(of: " +(?=\\n|$)", with: "", options: .regularExpression)
        }
        let phrases: [(String, String)] = page.index == 3
            ? [("in order to", "to"), ("at this point in time", "now"), ("due to the fact that", "because")]
            : friendly ? [("approximately", "about"), ("purchase", "buy"), ("assist", "help")]
                       : [("can't", "cannot"), ("don't", "do not")]
        return phrases.reduce(original) { text, phrase in
            let escaped = NSRegularExpression.escapedPattern(for: phrase.0)
            let pattern = "(?<![\\p{L}\\p{N}])" + escaped + "(?![\\p{L}\\p{N}])"
            guard let regex = try? NSRegularExpression(pattern: pattern, options: .caseInsensitive) else { return text }
            var result = text
            for match in regex.matches(in: text, range: NSRange(text.startIndex..<text.endIndex, in: text)).reversed() {
                guard let range = Range(match.range, in: result) else { continue }
                let value = String(result[range])
                let corrected: String
                if value == value.uppercased() { corrected = phrase.1.uppercased() }
                else if value.first?.isUppercase == true { corrected = phrase.1.prefix(1).uppercased() + String(phrase.1.dropFirst()) }
                else { corrected = phrase.1 }
                result.replaceSubrange(range, with: corrected)
            }
            return result
        }
    }
}

struct GuidedWritingForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let mode: Int
    @State private var original = ""
    @State private var draft = ""

    private var prompt: String {
        switch mode {
        case 4: return "Acknowledge the message, answer its main question, and state a clear next step."
        case 5: return "Start with one clear thought. Read it aloud to check how it sounds."
        default: return "Where does the scene take place? What does your character want, and what stands in their way?"
        }
    }

    var body: some View {
        let empty = draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        VStack(alignment: .leading, spacing: 12) {
            if mode == 4 {
                TextField("Incoming email", text: $original, axis: .vertical).lineLimit(3...10)
                    .textFieldStyle(.roundedBorder)
                    .onChange(of: original) { if $0.count > 16_000 { original = String($0.prefix(16_000)) } }
                Button("Paste email") {
                    if let text = UIPasteboard.general.string { original = String(text.prefix(16_000)) }
                }
            }
            Text(prompt).font(.lexiconLong(15))
            TextField(mode == 4 ? "Reply" : mode == 5 ? "Message or caption" : "Scene draft",
                      text: $draft, axis: .vertical)
                .lineLimit(6...16)
                .textFieldStyle(.roundedBorder)
                .onChange(of: draft) { if $0.count > 16_000 { draft = String($0.prefix(16_000)) } }
            Button("Continue in Draft Editor") { vm.openChild(ChildPage(kind: .draftEditor, key: draft)) }
                .buttonStyle(.borderedProminent).disabled(empty)
            Button("Review tone") { vm.openChild(ChildPage(kind: .writingStudio, key: draft, index: 1)) }.disabled(empty)
            Button("Copy draft") { UIPasteboard.general.string = draft }.disabled(empty)
            if mode != 6 && !empty { ShareLink(item: draft) { Label("Share draft", systemImage: "square.and.arrow.up") } }
        }
    }
}


struct DeskDraft: Codable, Identifiable {
    let id: String
    var title: String
    var body: String
    var language: String
    var updated: Date
}

enum WritingDeskStore {
    private static let key = "lexora.writing-desk.drafts"
    static func load() -> [DeskDraft] {
        guard let data = UserDefaults.standard.data(forKey: key),
              let drafts = try? JSONDecoder().decode([DeskDraft].self, from: data) else { return [] }
        return drafts.sorted { $0.updated > $1.updated }
    }
    private static func write(_ items: [DeskDraft]) -> Bool {
        guard let data = try? JSONEncoder().encode(items) else { return false }
        UserDefaults.standard.set(data,forKey:key)
        return true
    }
    static func save(_ draft: DeskDraft) -> Bool {
        let existing = load()
        guard existing.count < 50 || existing.contains(where: { $0.id == draft.id }) else { return false }
        return write([draft] + existing.filter { $0.id != draft.id })
    }
    static func remove(_ id: String) -> Bool { write(load().filter { $0.id != id }) }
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
            action("Rewrite & Tone","Compare a few recorded English wording rules") { open(1) }
            action("Grammar & Proofreading","Review spacing and punctuation; not a full grammar engine") { open(2) }
            action("Paraphrase & Clarity","Review simpler expressions without replacing your meaning") { open(3) }
            Text("The correspondence table").font(.lexiconDisplay(22))
            action("Email & professional replies","Write beside the incoming letter") { open(4) }
            action("Social & message composer","Prepare a message in your own voice") { open(5) }
            Text("The storyteller's corner").font(.lexiconDisplay(22))
            action("Creative writing desk","Find a scene, character or expression") { open(6) }
            action("Quick templates","Choose a starting point from your templates") { vm.navigate(to:.quickTemplates) }
            action("Vocabulary & expression","Find exact meanings, synonyms and pronunciation") {
                vm.openChild(ChildPage(kind:.translationStudio,index:5))
            }
            Text("Your manuscripts").font(.lexiconDisplay(23))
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
            .confirmationDialog("Remove manuscript?",isPresented:$confirming,titleVisibility:.visible) {
                Button("Remove",role:.destructive) {
                    if let pending, WritingDeskStore.remove(pending.id) { drafts = WritingDeskStore.load(); status = "Draft removed." }
                    else { status = "The draft could not be removed." }
                    pending = nil
                }
                Button("Cancel",role:.cancel) { pending = nil }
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
