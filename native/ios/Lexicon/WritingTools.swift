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
