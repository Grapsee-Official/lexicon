import SwiftUI
import UIKit
import Speech
import AVFoundation
import UniformTypeIdentifiers
import Vision
import ImageIO
#if canImport(Translation)
import Translation
#endif

struct TranslationStudioForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var session: StudioSession
    @State private var restored = false
    @State private var activeLanguageField: String?
    @State private var languageQuery = ""
    @State private var visibleLanguageCount = 8
    @State private var lookup = StudioLookup(sources: [], matches: [])
    @AppStorage("lexora.pair.target") private var defaultTarget = ""
    @AppStorage("lexora.pair.sourceName") private var defaultSource = ""
    @AppStorage("lexora.studio.recentPairs") private var recentEncoded = ""
    let pageId: UUID
    let initialSource: String?
    let initialTarget: String?

    init(initialText: String, pageId: UUID, initialSource: String? = nil, initialTarget: String? = nil) {
        self.pageId = pageId
        self.initialSource = initialSource
        self.initialTarget = initialTarget
        _session = State(initialValue: StudioSession(draft: String(initialText.prefix(512))))
    }

    private var languages: [StudioLanguage] {
        let installed = vm.catalogInfo?.languages.map { StudioLanguage(code: $0.code, name: $0.name) } ?? []
        let starter = [StudioLanguage(code: "en", name: "English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code: $0.1, name: $0.0) }
        var seen = Set<String>()
        return (installed + starter).filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private func name(_ code: String) -> String { languages.first { $0.code == code }?.name ?? code }
    private var recent: [StudioPair] {
        recentEncoded.components(separatedBy: ",").compactMap(StudioPair.decode).filter { pair in
            languages.contains { $0.code == pair.source } && languages.contains { $0.code == pair.target }
        }
    }
    private var detectedCode: String? {
        guard lookup.sources.count == 1 else { return nil }
        return studioLanguageCode(lookup.sources[0], languages: languages)
    }
    private var swapSource: String { session.source.isEmpty ? (detectedCode ?? "") : session.source }
    private var clean: String { session.draft.trimmingCharacters(in: .whitespacesAndNewlines) }

    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 14) {
            CorrespondenceArtwork()
            Text("THE CORRESPONDENCE DESK").font(.lexiconDisplay(12)).tracking(1.5).foregroundStyle(p.accent)
            paper {
                languagePicker("From", current: session.source.isEmpty ? "Detect from word" : name(session.source), automatic: "Detect from word") { code in
                    session.source = code
                    if !code.isEmpty && code == session.target { session.target = "" }
                    clearLookup()
                }
                TextEditor(text: Binding(get: { session.draft }, set: changeText))
                    .font(.lexiconLong(18)).foregroundStyle(p.foreground)
                    .scrollContentBackground(.hidden).frame(minHeight: 105)
                    .padding(5).background(p.background, in: RoundedRectangle(cornerRadius: 9))
                    .accessibilityLabel("Word or recorded phrase").accessibilityIdentifier("studio-input")
                Text("\(session.draft.count) / 512 · exact dictionary entries")
                    .font(.lexiconBody(12)).foregroundStyle(p.mutedForeground)
                ViewThatFits(in: .horizontal) {
                    HStack {
                        pasteButton.fixedSize(horizontal: true, vertical: false)
                        Spacer(minLength: 12)
                        clearButton.fixedSize(horizontal: true, vertical: false)
                    }
                    VStack(alignment: .leading) {
                        pasteButton
                        clearButton
                    }
                }.buttonStyle(.borderless)
                LocalLanguageSuggestions(text:session.draft,languages:languages){code in
                    session.source=code;if session.target==code{session.target=""};clearLookup()
                }
                if session.source.isEmpty {
                    Text("Choose a source language to use the microphone.").font(.lexiconLong(13)).foregroundStyle(p.mutedForeground)
                } else {
                    InterpreterMicrophoneView(language: session.source, onTranscript: changeText)
                }
                Button { vm.openChild(ChildPage(kind: .translationStudio, index: 1)) } label: {
                    Label("Camera Translator", systemImage: "camera")
                }.buttonStyle(.borderless)
            }
            Button {
                let previous = swapSource
                session.source = session.target
                session.target = previous
                clearLookup()
            } label: {
                Label("Swap languages", systemImage: "arrow.up.arrow.down").frame(maxWidth: .infinity, minHeight: 44)
            }.buttonStyle(.bordered).tint(p.primary)
                .disabled(swapSource.isEmpty || session.target.isEmpty || swapSource == session.target)
                .accessibilityIdentifier("studio-swap")
            paper {
                languagePicker("To", current: session.target.isEmpty ? "All destinations" : name(session.target), automatic: "All destinations") { code in
                    session.target = code
                    if !code.isEmpty && code == session.source { session.source = "" }
                    clearLookup()
                }
                Text(vm.catalogLoading ? "Checking the offline library…" :
                    vm.catalogInfo == nil ? "Starter dictionary · translation coverage varies by language." :
                    vm.catalogInfo?.developmentOnly == true ? "Partial development library · only recorded equivalents." :
                    "Offline dictionary · only recorded equivalents.")
                    .font(.lexiconLong(14)).foregroundStyle(p.foreground)
                Button("Find translations", action: submit)
                    .font(.lexiconBody(16)).frame(maxWidth: .infinity, minHeight: 44)
                    .buttonStyle(.borderedProminent).tint(p.primary).disabled(clean.isEmpty)
                    .accessibilityIdentifier("studio-translate")
                Text("Dictionary equivalents, not automatic sentence translation.")
                    .font(.lexiconLong(13)).foregroundStyle(p.mutedForeground)
                Button("Translate a passage on device") {
                    vm.rememberStudioSession(session, for: pageId)
                    vm.openChild(ChildPage(kind: .translationStudio, key: session.draft, index: 9, sourceCode: session.source, targetCode: session.target))
                }.buttonStyle(.bordered)
            }
            if !session.submitted.isEmpty {
                Text("From the dictionary").font(.lexiconDisplay(22))
                if session.source.isEmpty {
                    Text(lookup.sources.isEmpty ? "No exact source language match." :
                         lookup.sources.count == 1 ? "Matching source: " + lookup.sources[0] + "." :
                         "This spelling occurs in: " + lookup.sources.joined(separator: ", ") + ". Choose a source to narrow it.")
                        .font(.lexiconLong(15))
                }
                Text(lookup.matches.isEmpty ? "No recorded equivalent for this selection. Try another language or a single dictionary word." : lookup.matches.count > 1 ? "Multiple recorded equivalents — catalog order, not a ranking. Choose a sense." : "Recorded dictionary equivalent — not a generated sentence.")
                    .font(.lexiconLong(14)).foregroundStyle(p.accent)
                ForEach(lookup.matches, id: \.self) { match in
                    Button {
                        vm.rememberStudioSession(session, for: pageId)
                        vm.openChild(ChildPage(kind: .translation, key: match.translation.id), word: match.entry)
                    } label: {
                        VStack(alignment: .leading, spacing: 5) {
                            Text(match.translation.translated).font(.lexiconDisplay(21)).foregroundStyle(p.foreground)
                            Text(studioLanguageName(match.entry.language) + " → " + match.translation.language + " · " + match.entry.partOfSpeechLabel)
                                .font(.lexiconBody(12)).foregroundStyle(p.accent)
                            if let variant = match.translation.sourceLanguage, !variant.isEmpty, variant != match.translation.code {
                                Text("Variant · " + variant).font(.lexiconBody(12)).foregroundStyle(p.accent)
                            }
                            Text(match.translation.sense.flatMap { $0.isEmpty ? nil : $0 } ?? "Translation sense not recorded")
                                .font(.lexiconLong(14)).foregroundStyle(p.foreground)
                        }.frame(maxWidth: .infinity, alignment: .leading).padding(12)
                            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
                    }.buttonStyle(.plain)
                        .accessibilityIdentifier("studio-result:" + match.entry.id + ":" + match.translation.code)
                }
            }
            if !recent.isEmpty {
                Text("Recent language pairs").font(.lexiconDisplay(20))
                ForEach(recent, id: \.self) { pair in
                    Button(name(pair.source) + " → " + name(pair.target)) {
                        session.source = pair.source; session.target = pair.target; clearLookup()
                    }.buttonStyle(.bordered)
                }
                Button("Clear recent pairs") { recentEncoded = "" }.font(.lexiconBody(13))
            }
            Text("Letters & manuscripts").font(.lexiconDisplay(20))
            ForEach([3, 4, 5, 6], id: \.self) { index in
                Button(["Document Translation Import", "Translation History", "Selected Text Companion", "Share to Lexora"][index - 3]) {
                    vm.rememberStudioSession(session, for: pageId)
                    vm.openChild(ChildPage(kind: .translationStudio, index: index))
                }.buttonStyle(.bordered)
            }
        }
        .foregroundStyle(p.foreground).tint(p.primary)
        .onAppear {
            guard !restored else { return }
            if let saved = vm.studioSession(for: pageId) { session = saved }
            else {
                session.source = initialSource.map { code in languages.contains { $0.code == code } ? code : "" } ?? studioLanguageCode(defaultSource, languages: languages) ?? ""
                session.target = initialTarget.map { code in languages.contains { $0.code == code } ? code : "" } ?? (languages.contains { $0.code == defaultTarget } ? defaultTarget : "")
                if session.source == session.target { session.target = "" }
            }
            refreshLookup()
            restored = true
        }
        .onChange(of: session) { value in if restored { vm.rememberStudioSession(value, for: pageId) } }
        .onChange(of: vm.catalogInfo) { _ in refreshLookup() }
    }

    private var pasteButton: some View {
        Button("Paste") {
            if let value = UIPasteboard.general.string { changeText(value) }
        }
    }

    private var clearButton: some View {
        Button("Clear") { changeText("") }.disabled(session.draft.isEmpty)
    }

    private func paper<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        let p = lexiconPalette(scheme)
        return VStack(alignment: .leading, spacing: 10, content: content)
            .padding(12).frame(maxWidth: .infinity, alignment: .leading)
            .background(p.card, in: RoundedRectangle(cornerRadius: 14))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(p.border, lineWidth: 1))
    }

    private func languagePicker(_ label: String, current: String, automatic: String, select: @escaping (String) -> Void) -> some View {
        let p = lexiconPalette(scheme)
        let expanded = activeLanguageField == label
        let term = languageQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        let matches = expanded ? languages.filter {
            term.isEmpty || $0.name.localizedCaseInsensitiveContains(term) || $0.code.localizedCaseInsensitiveContains(term)
        } : []
        let showAutomatic = term.isEmpty || automatic.localizedCaseInsensitiveContains(term)

        func row(_ title: String, code: String) -> some View {
            Button {
                select(code)
                activeLanguageField = nil
            } label: {
                HStack {
                    Text(title)
                    Spacer()
                    if title == current { Image(systemName: "checkmark").accessibilityHidden(true) }
                }.frame(minHeight: 44)
            }
            .buttonStyle(.borderless)
            .accessibilityAddTraits(title == current ? .isSelected : [])
        }

        return VStack(alignment: .leading, spacing: 6) {
            Text(label).font(.lexiconDisplay(14)).foregroundStyle(p.accent)
            Button {
                languageQuery = ""
                visibleLanguageCount = 8
                activeLanguageField = expanded ? nil : label
            } label: {
                HStack {
                    Text(current).font(.lexiconDisplay(19))
                    Spacer()
                    Image(systemName: expanded ? "chevron.up" : "chevron.down")
                        .font(.lexiconBody(12)).accessibilityHidden(true)
                }.padding(10).frame(minHeight: 44).foregroundStyle(p.foreground)
                    .background(p.background, in: RoundedRectangle(cornerRadius: 9))
            }
            .buttonStyle(.plain)
            .accessibilityLabel(label + " language")
            .accessibilityValue(current)
            .accessibilityIdentifier("studio-language:" + label)
            if expanded {
                TextField("Search languages", text: $languageQuery)
                    .textFieldStyle(.roundedBorder)
                    .onChange(of: languageQuery) { _ in visibleLanguageCount = 8 }
                if showAutomatic { row(automatic, code: "") }
                ForEach(Array(matches.prefix(visibleLanguageCount))) { row($0.name, code: $0.code) }
                if matches.isEmpty && !showAutomatic { Text("No matching languages.") }
                if matches.count > visibleLanguageCount {
                    Button("Show more languages") { visibleLanguageCount += 8 }
                }
            }
        }
    }

    private func changeText(_ text: String) { session.draft = String(text.prefix(512)); clearLookup() }
    private func clearLookup() { session.submitted = ""; lookup = StudioLookup(sources: [], matches: []) }
    private func refreshLookup() {
        guard !session.submitted.isEmpty else { return }
        let sourceName = session.source.isEmpty ? nil : name(session.source)
        lookup = studioLookup(vm.translationEntries(session.submitted, sourceName: sourceName),
                              source: session.source, target: session.target, languages: languages, translations: vm.translationsFor)
    }
    private func submit() {
        guard !clean.isEmpty else { return }
        session.submitted = clean
        refreshLookup()
        let actual = session.source.isEmpty ? (detectedCode ?? "") : session.source
        if !lookup.matches.isEmpty && !actual.isEmpty && !session.target.isEmpty && actual != session.target {
            recentEncoded = rememberStudioPair(recent, pair: StudioPair(source: actual, target: session.target)).map(\.encoded).joined(separator: ",")
        }
        vm.rememberStudioSession(session, for: pageId)
    }
}

private struct CorrespondenceArtwork: View {
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let p = lexiconPalette(scheme)
        Canvas { context, size in
            let scale = min(size.width / 216, size.height / 128)
            let origin = CGPoint(x: (size.width - 216 * scale) / 2, y: (size.height - 128 * scale) / 2)
            func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
                CGPoint(x: origin.x + x * scale, y: origin.y + y * scale)
            }
            func oval(_ x: CGFloat, _ y: CGFloat, _ width: CGFloat, _ height: CGFloat) -> Path {
                Path(ellipseIn: CGRect(origin: point(x, y), size: CGSize(width: width * scale, height: height * scale)))
            }
            context.fill(oval(10, 18, 196, 98), with: .color(p.accent.opacity(0.09)))
            let strokes: [[CGPoint]] = [
                [CGPoint(x: 22, y: 73), CGPoint(x: 98, y: 61), CGPoint(x: 110, y: 103), CGPoint(x: 33, y: 115), CGPoint(x: 22, y: 73)],
                [CGPoint(x: 22, y: 73), CGPoint(x: 65, y: 94), CGPoint(x: 98, y: 61)],
                [CGPoint(x: 67, y: 73), CGPoint(x: 60, y: 35), CGPoint(x: 133, y: 18), CGPoint(x: 145, y: 77), CGPoint(x: 108, y: 86)],
                [CGPoint(x: 76, y: 46), CGPoint(x: 124, y: 34)],
                [CGPoint(x: 78, y: 54), CGPoint(x: 116, y: 44)],
                [CGPoint(x: 81, y: 62), CGPoint(x: 126, y: 51)],
                [CGPoint(x: 145, y: 106), CGPoint(x: 159, y: 78), CGPoint(x: 173, y: 55), CGPoint(x: 188, y: 40)],
                [CGPoint(x: 159, y: 78), CGPoint(x: 148, y: 69), CGPoint(x: 145, y: 58), CGPoint(x: 155, y: 62), CGPoint(x: 159, y: 78)],
                [CGPoint(x: 172, y: 57), CGPoint(x: 162, y: 47), CGPoint(x: 162, y: 34), CGPoint(x: 172, y: 44), CGPoint(x: 172, y: 57)],
                [CGPoint(x: 178, y: 52), CGPoint(x: 182, y: 35), CGPoint(x: 195, y: 28), CGPoint(x: 190, y: 41), CGPoint(x: 178, y: 52)],
                [CGPoint(x: 157, y: 85), CGPoint(x: 171, y: 73), CGPoint(x: 186, y: 73), CGPoint(x: 177, y: 82), CGPoint(x: 157, y: 85)]
            ]
            for (index, points) in strokes.enumerated() {
                let path = Path { path in
                    path.addLines(points.map { point($0.x, $0.y) })
                }
                if index == 0 { context.fill(path, with: .color(p.card)) }
                if index >= 7 { context.fill(path, with: .color(p.accent.opacity(0.22))) }
                context.stroke(path, with: .color(p.accent), lineWidth: 1.45 * scale)
            }
            context.fill(oval(58, 87, 14, 14), with: .color(p.border))
            context.fill(oval(61, 90, 8, 8), with: .color(p.accent))
        }
        .frame(height: 104)
        .accessibilityHidden(true)
    }
}

struct ConversationTranslatorForm: View {
    let voice: Bool
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var submitted = ""
    @State private var lookup = StudioLookup(sources: [], matches: [])
    @State private var visibleCount = 20
    @State private var confirm = false
    @State private var status = ""
    @State private var microphoneBusy = false

    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var session: ConversationSession { vm.conversation }
    private var clean: String { session.draft.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var languages: [StudioLanguage] {
        let installed = vm.catalogInfo?.languages.map { StudioLanguage(code: $0.code, name: $0.name) } ?? []
        let starter = [StudioLanguage(code: "en", name: "English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code: $0.1, name: $0.0) }
        var seen = Set<String>()
        return (installed + starter).filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private func name(_ code: String) -> String { languages.first { $0.code == code }?.name ?? code }
    private var lookupKey: [String] { [clean, session.source, session.target, String(session.autoLookup), String(microphoneBusy)] }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TranslationWorkshopArtwork(motif: voice ? .voice : .conversation)
            Text(voice ? "THE LANTERN ROOM" : "THE CORRESPONDENCE JOURNAL").font(.lexiconDisplay(12)).tracking(1.4).foregroundStyle(p.accent)
            Text("Choose a recorded dictionary equivalent or review a machine-translated passage before sending. Both languages stay visible.").font(.lexiconLong(15))
            paper {
                languagePicker(first: true)
                languagePicker(first: false)
            }
            Button("Writing now: " + name(session.source) + " → " + name(session.target) + " · Swap turn") {
                vm.conversation.speaker = 1 - session.speaker; clearLookup()
            }.buttonStyle(.bordered)
            paper {
                Text("Letter from " + name(session.source)).font(.lexiconDisplay(20))
                TextField("Word, phrase or passage", text: Binding(get: { session.draft }, set: updateDraft), axis: .vertical)
                    .lineLimit(2...5).textFieldStyle(.roundedBorder).disabled(microphoneBusy).accessibilityIdentifier("conversation-input")
                HStack {
                    Button("Paste") { if let value = UIPasteboard.general.string { updateDraft(value) } }
                    Spacer()
                    Button("Clear") { updateDraft("") }.disabled(session.draft.isEmpty)
                }.disabled(microphoneBusy)
                if voice {
                    Text("Speak in " + name(session.source) + ". Review the completed transcript before choosing an equivalent.").font(.lexiconLong(14))
                    InterpreterMicrophoneView(language: session.source, onTranscript: updateDraft, onBusyChange: { microphoneBusy = $0 })
                }
                Button("Find an equivalent", action: find).buttonStyle(.borderedProminent)
                    .disabled(microphoneBusy || clean.isEmpty || clean.utf16.count > 512 || session.turns.count >= conversationTurnLimit)
                    .accessibilityIdentifier("conversation-lookup")
                Button("Translate passage on device") {
                    vm.openChild(ChildPage(kind:.translationStudio,key:clean,index:9,sourceCode:session.source,targetCode:session.target,
                        conversationSpeaker:session.speaker,conversationCount:session.turns.count))
                }.buttonStyle(.bordered).disabled(microphoneBusy || clean.isEmpty || session.turns.count >= conversationTurnLimit)
                if clean.utf16.count > 512 { Text("Dictionary equivalents accept up to 512 text units. Use passage translation for longer letters.").font(.lexiconLong(14)) }
                Toggle("Automatic lookup", isOn: Binding(get: { session.autoLookup }, set: { vm.conversation.autoLookup = $0 }))
                Toggle("Pass the turn after sending", isOn: Binding(get: { session.autoAdvance }, set: { vm.conversation.autoAdvance = $0 }))
            }
            if session.turns.count >= conversationTurnLimit {
                Text("This journal holds 100 turns. Save or copy it, then start a new exchange.").font(.lexiconLong(15))
            }
            if !microphoneBusy && !submitted.isEmpty && submitted == clean {
                Text("Choose what to send").font(.lexiconDisplay(21))
                if lookup.matches.isEmpty { Text("No direct offline equivalent for this selection in the chosen language pair.").font(.lexiconLong(15)) }
                ForEach(Array(lookup.matches.prefix(visibleCount)), id: \.self) { candidate in
                    Button { accept(candidate) } label: {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(candidate.translation.translated).font(.lexiconDisplay(19))
                            Text(candidate.translation.sense.flatMap { $0.isEmpty ? nil : $0 } ?? "Sense not recorded").font(.lexiconLong(13))
                            Text("Send this equivalent").font(.lexiconBody(12)).foregroundStyle(p.accent)
                        }.frame(maxWidth: .infinity, alignment: .leading).padding(12)
                            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
                    }.buttonStyle(.plain).disabled(session.turns.count >= conversationTurnLimit)
                }
                if lookup.matches.count > visibleCount { Button("Show more equivalents") { visibleCount += 20 } }
            }
            if !voice {
                Button("Open Live Voice Interpreter") { vm.openChild(ChildPage(kind: .conversation, index: 1)) }.buttonStyle(.bordered)
            } else { Button("Back to conversation") { vm.navigateBack() } }
            Button("Correspondence Archive") { vm.openChild(ChildPage(kind:.conversation,index:2)) }.buttonStyle(.bordered).disabled(microphoneBusy)
            Text("Letters exchanged · " + String(session.turns.count)).font(.lexiconDisplay(22))
            if session.turns.isEmpty { Text("Your letters will be gathered here as you exchange words.").font(.lexiconLong(15)) }
            ForEach(Array(session.turns.enumerated().reversed()), id: \.offset) { _, turn in letter(turn) }
            if !status.isEmpty { Text(status).font(.lexiconBody(13)) }
            if !session.turns.isEmpty {
                Text("The conversation stays in this app session unless you explicitly keep an archive snapshot, save a note or share it.").font(.lexiconLong(14))
                let transcript = conversationNote(session.turns)
                if transcript.utf16.count > 32000 { Text("This exchange is too long for a portable note. Keep the complete correspondence in the archive instead.").font(.lexiconLong(14)) }
                Button("Save correspondence") {
                    let note = vm.addNote(category: .personal, title: "Correspondence", body: conversationNote(session.turns))
                    do {
                        let sources = Array(Set(session.turns.map(\.sourceLanguage))).sorted().joined(separator: " / ")
                        let targets = Array(Set(session.turns.map(\.targetLanguage))).sorted().joined(separator: " / ")
                        TranslationHistoryItem.append(.init(wordId: note.id, original: "Correspondence", translationId: "note",
                            language: targets, translated: String(session.turns.count) + " saved turns",date: Date(),
                            source: sources,kind: "Correspondence",saved: true),explicit: true)
                        vm.openChild(ChildPage(kind: .note, key: note.id))
                    }
                }.buttonStyle(.bordered).disabled(transcript.utf16.count > 32000)
                Button("Copy correspondence") { UIPasteboard.general.string = transcript; status = "Correspondence copied." }.buttonStyle(.bordered).disabled(transcript.utf16.count > 262144)
                if transcript.utf16.count <= 262144 { ShareLink(item: transcript) { Label("Share correspondence", systemImage: "square.and.arrow.up") }.buttonStyle(.bordered) }
                Button("Clear correspondence", role: .destructive) { confirm = true }
            }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .task(id: lookupKey) {
                guard session.autoLookup, !microphoneBusy, !clean.isEmpty, clean.utf16.count <= 512 else { return }
                do { try await Task.sleep(nanoseconds: 450_000_000) } catch { return }
                guard !Task.isCancelled, !microphoneBusy else { return }
                find()
            }
            .onChange(of: vm.catalogInfo) { _ in if !submitted.isEmpty { find() } }
            .inlineConfirmation("Clear this correspondence?", isPresented: $confirm, titleVisibility: .visible) {
                Button("Clear", role: .destructive) { confirm = false; 
                    vm.conversation.draft = ""; vm.conversation.turns = []; vm.conversation.speaker = 0
                    clearLookup()
                }
                Button("Cancel", role: .cancel) { confirm = false; }
            } message: { Text("The current draft and exchanged turns will be removed. Saved notes are not affected.") }
    }
    private func paper<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8, content: content).padding(12).frame(maxWidth: .infinity, alignment: .leading)
            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
    }
    private func languagePicker(first: Bool) -> some View {
        let current = first ? session.first : session.second
        let other = first ? session.second : session.first
        return VStack(alignment: .leading, spacing: 4) {
            Text(first ? "CORRESPONDENT I" : "CORRESPONDENT II").font(.lexiconDisplay(12)).tracking(1).foregroundStyle(p.accent)
            Menu {
                ForEach(languages.filter { $0.code != other }) { language in
                    Button(language.name) {
                        if first { vm.conversation.first = language.code } else { vm.conversation.second = language.code }
                        clearLookup()
                    }
                }
            } label: {
                HStack { Text(name(current)).font(.lexiconDisplay(19)); Spacer(); Image(systemName: "chevron.down") }
                    .padding(10).frame(minHeight: 44).background(p.background, in: RoundedRectangle(cornerRadius: 9))
            }
        }
    }
    private func letter(_ turn: ConversationTurn) -> some View {
        VStack(alignment: .leading, spacing: 5) {
            Text("Correspondent " + String(turn.speaker + 1) + " · " + turn.sourceLanguage).font(.lexiconBody(12)).foregroundStyle(p.accent)
            Text(turn.original).font(.lexiconLong(18)).textSelection(.enabled)
            Rectangle().fill(p.border).frame(height: 1)
            Text(turn.targetLanguage).font(.lexiconBody(12)).foregroundStyle(p.accent)
            Text(turn.translated).font(.lexiconDisplay(23)).textSelection(.enabled)
            if turn.machineTranslated { Text("Machine translation · review before use").font(.lexiconLong(14)) }
            if !turn.sense.isEmpty { Text(turn.sense).font(.lexiconLong(15)) }
            Button("Speak translation") { vm.pronounce(turn.translated, language: turn.targetLanguage) }
            Button("Speak original") { vm.pronounce(turn.original, language: turn.sourceLanguage) }
            if !turn.machineTranslated {
                Button("Translation Result") {
                    if let entry = vm.resolveWord(turn.wordId), vm.translationsFor(entry).contains(where: { $0.id == turn.translationId }) {
                        vm.openChild(ChildPage(kind: .translation, key: turn.translationId), word: entry)
                    } else { status = "This dictionary record is no longer available." }
                }
            }
        }.padding(12).frame(maxWidth: .infinity, alignment: .leading)
            .background(turn.speaker == 0 ? p.card : p.secondary.opacity(0.20), in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
            .padding(turn.speaker == 0 ? .trailing : .leading, 16)
    }
    private func clearLookup() { submitted = ""; lookup = StudioLookup(sources: [], matches: []); visibleCount = 20; status = "" }
    private func updateDraft(_ value: String) { vm.conversation.draft = boundedEditorText(value,limit:4096); clearLookup() }
    private func find() {
        guard !clean.isEmpty, clean.utf16.count <= 512 else { return }
        submitted = clean
        lookup = studioLookup(vm.translationEntries(clean, sourceName: name(session.source)),
                              source: session.source, target: session.target, languages: languages, translations: vm.translationsFor)
    }
    private func accept(_ candidate: StudioMatch) {
        guard submitted == clean, let next = acceptConversationTurn(session, candidate: candidate, languages: languages) else { return }
        vm.conversation = next; clearLookup()
    }
}

private struct InterpreterMicrophoneView: View {
    let language: String
    let onTranscript: (String) -> Void
    var onBusyChange: (Bool) -> Void = { _ in }
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.colorScheme) private var scheme
    @StateObject private var microphone = InterpreterMicrophone()

    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 7) {
            if microphone.active {
                HStack(spacing: 4) {
                    ForEach(Array([0.35, 0.58, 0.83, 1.0, 0.72, 0.45, 0.25].enumerated()), id: \.offset) { _, scale in
                        RoundedRectangle(cornerRadius: 3).fill(p.primary)
                            .frame(width: 4, height: 4 + 25 * CGFloat(microphone.level * scale))
                    }
                    Text(microphone.finishing ? "Finishing" : "Microphone level").font(.lexiconBody(12))
                }.frame(height: 30)
            }
            Button(microphone.active ? "Finish listening" : "Start microphone") {
                if microphone.active { microphone.finish() }
                else { microphone.start(language: language, onTranscript: onTranscript) }
            }.buttonStyle(.bordered).disabled(microphone.finishing || (microphone.busy && !microphone.active))
                .accessibilityIdentifier("voice-record")
            if microphone.busy { Button("Cancel recording") { microphone.stop(message: "Recording cancelled.") } }
            if !microphone.status.isEmpty { Text(microphone.status).font(.lexiconBody(13)) }
            if !microphone.preview.isEmpty {
                Text(microphone.busy ? "Live transcript · provisional" : "Unconfirmed transcript").font(.lexiconBody(12))
                Text(microphone.preview).font(.lexiconLong(17)).textSelection(.enabled)
                if !microphone.busy {
                    Button("Use provisional text") {
                        onTranscript(microphone.preview)
                        microphone.stop(message: "Draft copied from an unconfirmed transcript. Review it carefully.")
                    }
                }
            }
        }.onChange(of: microphone.busy) { onBusyChange($0) }
            .onDisappear { microphone.stop(); onBusyChange(false) }
            .onChange(of: language) { _ in microphone.stop() }
            .onChange(of: scenePhase) { phase in if phase != .active { microphone.stop(message: "Recording stopped.") } }
    }
}

@MainActor
private final class InterpreterMicrophone: ObservableObject {
    @Published private(set) var active = false
    @Published private(set) var busy = false
    @Published private(set) var finishing = false
    @Published private(set) var status = ""
    @Published private(set) var preview = ""
    @Published private(set) var level: Double = 0
    private let engine = AVAudioEngine()
    private var task: SFSpeechRecognitionTask?
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var timeout: Task<Void, Never>?
    private var hasTap = false
    private var audioActive = false
    private var attempt = UUID()

    func start(language: String, onTranscript: @escaping (String) -> Void) {
        stop()
        guard let recognizer = SFSpeechRecognizer(locale: Locale(identifier: language)),
              recognizer.supportsOnDeviceRecognition, recognizer.isAvailable else {
            status = "On-device speech recognition is unavailable for this language."
            return
        }
        let token = attempt
        busy = true
        status = "Preparing the offline microphone…"
        SFSpeechRecognizer.requestAuthorization { permission in
            Task { @MainActor in
                guard token == self.attempt else { return }
                guard permission == .authorized else {
                    self.stop(message: "Allow speech recognition to transcribe speech.")
                    return
                }
                AVAudioSession.sharedInstance().requestRecordPermission { granted in
                    Task { @MainActor in
                        guard token == self.attempt else { return }
                        guard granted else {
                            self.stop(message: "Allow microphone access to transcribe speech.")
                            return
                        }
                        self.listen(recognizer, token: token, onTranscript: onTranscript)
                    }
                }
            }
        }
    }

    private func listen(_ recognizer: SFSpeechRecognizer, token: UUID, onTranscript: @escaping (String) -> Void) {
        let audio = AVAudioSession.sharedInstance()
        do {
            try audio.setCategory(.record, mode: .measurement)
            try audio.setActive(true)
            audioActive = true
            let node = engine.inputNode
            let format = node.outputFormat(forBus: 0)
            guard format.sampleRate > 0, format.channelCount > 0 else {
                stop(message: "No microphone input is available.")
                return
            }
            let request = SFSpeechAudioBufferRecognitionRequest()
            request.requiresOnDeviceRecognition = true
            request.shouldReportPartialResults = true
            self.request = request
            node.installTap(onBus: 0, bufferSize: 1024, format: format) { [weak self] buffer, time in
                request.append(buffer)
                // Derive the meter from the captured signal, not an animated placeholder.
                guard time.isSampleTimeValid, time.sampleTime >= 0, buffer.frameLength > 0,
                      (time.sampleTime / Int64(buffer.frameLength)) % 5 == 0,
                      let samples = buffer.floatChannelData?[0] else { return }
                var energy: Double = 0
                for index in 0..<Int(buffer.frameLength) {
                    let value = Double(samples[index])
                    energy += value * value
                }
                let rms = sqrt(energy / Double(buffer.frameLength))
                let value = max(0, min(1, (20 * log10(max(rms, 0.00001)) + 60) / 60))
                Task { @MainActor in
                    guard let self, self.attempt == token, self.active, !self.finishing else { return }
                    self.level = value
                }
            }
            hasTap = true
            try engine.start()
            active = true
            status = "Listening on this device…"
            timeout = Task { [weak self] in
                do { try await Task.sleep(nanoseconds: 60_000_000_000) } catch { return }
                guard let self, token == self.attempt else { return }
                self.stop(message: "Recording ended. Start again or use the available draft.", keepPreview: true)
            }
            task = recognizer.recognitionTask(with: request) { result, error in
                Task { @MainActor in
                    guard token == self.attempt else { return }
                    if let result {
                        let text = result.bestTranscription.formattedString
                        if result.isFinal {
                            if text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                                self.stop(message: "No completed transcript was returned.", keepPreview: true)
                            } else {
                                self.stop(message: "Transcript ready. Review the text before translation.")
                                onTranscript(text)
                            }
                            return
                        }
                        self.preview = text
                    }
                    if error != nil { self.stop(message: "Speech could not be recognized offline.", keepPreview: true) }
                }
            }
        } catch {
            stop(message: "Could not start microphone recording.")
        }
    }

    func finish() {
        guard active, !finishing else { return }
        finishing = true
        level = 0
        engine.stop()
        request?.endAudio()
        status = "Finishing transcription…"
    }

    func stop(message: String = "", keepPreview: Bool = false) {
        attempt = UUID()
        timeout?.cancel()
        timeout = nil
        engine.stop()
        if hasTap { engine.inputNode.removeTap(onBus: 0); hasTap = false }
        request?.endAudio()
        task?.cancel()
        task = nil
        if audioActive { try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation) }
        audioActive = false
        request = nil
        active = false
        busy = false
        finishing = false
        level = 0
        if !keepPreview { preview = "" }
        status = message
    }
}

struct ScanTranslationForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let page: ChildPage

    var body: some View {
        if page.index == 1 {
            ScanCaptureForm(incomingImage: page.shareKind == "image" ? URL(string: page.key) : nil)
        } else if let draft = vm.scanDrafts.first(where: { $0.id == page.key }) {
            ScanReviewForm(draft: draft)
        } else {
            Text("This scan is no longer in the current session. Return to the camera to read another page.")
            Button("Back") { vm.navigateBack() }
        }
    }
}

private struct ScanReviewForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let draft: ScanDraft
    @State private var edit: ScanReviewEdit
    @State private var restored = false
    @State private var uncertainOnly = true
    @State private var confirmRestore = false
    @State private var status = ""
    @State private var shown = 12

    init(draft: ScanDraft) {
        self.draft = draft
        _edit = State(initialValue: ScanReviewEdit(text: draft.text, source: draft.source))
    }
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var languages: [StudioLanguage] {
        let installed = vm.catalogInfo?.languages.map { StudioLanguage(code: $0.code, name: $0.name) } ?? []
        let starter = [StudioLanguage(code: "en", name: "English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code: $0.1, name: $0.0) }
        var seen = Set<String>()
        return (installed + starter).filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var language: String { languages.first { $0.code == edit.source }?.name ?? "Not specified" }
    private var selection: String {
        let text = edit.text as NSString
        guard edit.selection.location <= text.length, edit.selection.length <= text.length - edit.selection.location else { return "" }
        return text.substring(with: edit.selection)
    }
    private var passage: String { (selection.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? edit.text : selection).trimmingCharacters(in: .whitespacesAndNewlines) }
    private var lines: [(offset: Int, element: ScanLine)] {
        Array(draft.lines.enumerated()).filter { !uncertainOnly || $0.element.confidence.map { $0 < 0.65 } != false }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TranslationWorkshopArtwork(motif: .review)
            Text("THE MANUSCRIPT CORRECTOR").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Read the captured words as a manuscript. Correct any letters or punctuation before keeping or looking up the passage.").font(.lexiconLong(15))
            if draft.truncated { Text("This scan reached the local page limit. Scan a smaller portion for the remaining text.").font(.lexiconLong(15)) }
            Menu {
                Button("Not specified") { edit.source = "" }
                ForEach(languages) { item in Button(item.name) { edit.source = item.code } }
            } label: {
                HStack {
                    Text("Source language · " + language).font(.lexiconDisplay(18))
                    Spacer()
                    Image(systemName: "chevron.down")
                }.padding(10).frame(minHeight: 44).background(p.card, in: RoundedRectangle(cornerRadius: 10))
            }
            paper {
                Text("Reviewed manuscript").font(.lexiconDisplay(23))
                ScanManuscriptEditor(text: $edit.text, selection: $edit.selection, ink: UIColor(p.foreground))
                    .frame(minHeight: 240).accessibilityIdentifier("scan-editor")
                Text(String(edit.text.count) + " characters · " + (edit.text == draft.text ? "Original recognition" : "Edited"))
                    .font(.lexiconBody(12)).foregroundStyle(p.accent)
                if !selection.isEmpty {
                    Text("Selection · " + String(selection.count) + " characters").font(.lexiconBody(13)).foregroundStyle(p.accent)
                    Text(selection).font(.lexiconLong(16)).textSelection(.enabled)
                    Button("Copy selection") { UIPasteboard.general.string = selection; status = "Selection copied." }
                } else { Text("Touch and hold text to select a word or phrase.").font(.lexiconLong(14)) }
                Button("Restore original recognition") { confirmRestore = true }.disabled(edit.text == draft.text)
            }
            Text("Marginal notes").font(.lexiconDisplay(22))
            Text("Recognition confidence is available per line, not per character. These annotations refer to the original scan, not your corrected text.").font(.lexiconLong(15))
            Toggle("Only lines to review", isOn: $uncertainOnly).onChange(of: uncertainOnly) { _ in shown = 12 }
            if lines.isEmpty { Text("No lines in this view. Review the manuscript for spelling and punctuation anyway.").font(.lexiconLong(15)) }
            ForEach(Array(lines.prefix(shown)), id: \.offset) { index, line in
                paper {
                    Text("Line " + String(index + 1) + " · " + scanReviewLabel(line.confidence)).font(.lexiconBody(12)).foregroundStyle(p.accent)
                    Text(line.text).font(.lexiconLong(16)).textSelection(.enabled)
                    Button("Locate in manuscript") {
                        let range = (edit.text as NSString).range(of: line.text)
                        if range.location == NSNotFound { status = "This original line no longer matches the edited manuscript." }
                        else { edit.selection = range; status = "Original line selected in the manuscript." }
                    }
                }
            }
            if lines.count > shown { Button("More lines") { shown += 12 } }
            Text("Keep or explore").font(.lexiconDisplay(22))
            Text("Look up a word or recorded phrase of up to 512 text units, or translate a passage using the device translator.").font(.lexiconLong(15))
            Button("Use reviewed text in dictionary search") {
                persist(); vm.discoveryDraft = passage; vm.openSearch()
            }.buttonStyle(.bordered).disabled(passage.isEmpty || passage.utf16.count > 512)
            Button("Explore selected text in Translation Studio") {
                persist()
                vm.openChild(ChildPage(kind: .translationStudio, key: passage, sourceCode: edit.source))
            }.buttonStyle(.borderedProminent).disabled(passage.isEmpty || passage.utf16.count > 512).accessibilityIdentifier("scan-translate")
            Button("Translate selected passage on device") {
                persist()
                vm.openChild(ChildPage(kind: .translationStudio, key: passage, index: 9, sourceCode: edit.source))
            }.buttonStyle(.bordered).disabled(passage.isEmpty)
            Button("Keep reviewed manuscript in Notes") {
                persist()
                let note = vm.addNote(category: .personal, title: "Scanned manuscript · " + language, body: edit.text)
                vm.openChild(ChildPage(kind: .note, key: note.id))
            }.buttonStyle(.bordered).disabled(edit.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            Button("Copy whole manuscript") { UIPasteboard.general.string = edit.text; status = "Reviewed manuscript copied." }
                .buttonStyle(.bordered).disabled(edit.text.isEmpty)
            ShareLink(item: edit.text) { Label("Export as plain text", systemImage: "square.and.arrow.up") }
                .buttonStyle(.bordered).disabled(edit.text.isEmpty)
            if !status.isEmpty { Text(status).font(.lexiconBody(13)) }
            Text("The original scan stays separate. Nothing is added to your library unless you choose to keep it.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                guard !restored else { return }
                edit = vm.scanReviewEdit(for: draft)
                restored = true
            }
            .onChange(of: edit) { _ in if restored { persist() } }
            .inlineConfirmation("Restore recognized text?", isPresented: $confirmRestore, titleVisibility: .visible) {
                Button("Restore", role: .destructive) { confirmRestore = false; 
                    edit.text = draft.text; edit.selection = NSRange(location: 0, length: 0); status = "Original recognition restored."
                }
                Button("Cancel", role: .cancel) { confirmRestore = false; }
            } message: { Text("Your corrections will be replaced by the original scan.") }
    }
    private func persist() { vm.rememberScanReview(edit, id: draft.id) }
    private func paper<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8, content: content).padding(12).frame(maxWidth: .infinity, alignment: .leading)
            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
    }
}

/// UITextView preserves native text selection and the selected range on iOS 16+.
func boundedEditorText(_ text: String, limit: Int) -> String {
    guard text.utf16.count > limit else { return text }
    var result = ""
    var size = 0
    for character in text {
        let next = String(character).utf16.count
        if size + next > limit { break }
        result.append(character); size += next
    }
    return result
}

struct ScanManuscriptEditor: UIViewRepresentable {
    @Binding var text: String
    @Binding var selection: NSRange
    let ink: UIColor
    var maxTextUnits = scanTextLimit
    var editorLabel = "Correct recognized text"
    var allowsAutocorrection = false
    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }
    func makeUIView(context: Context) -> UITextView {
        let view = UITextView()
        view.backgroundColor = .clear
        view.textColor = ink
        view.font = UIFontMetrics(forTextStyle: .body).scaledFont(for: UIFont(name: "Lora-Regular", size: 18) ?? UIFont.systemFont(ofSize: 18))
        view.adjustsFontForContentSizeCategory = true
        view.textContainerInset = UIEdgeInsets(top: 8, left: 6, bottom: 8, right: 6)
        view.autocorrectionType = allowsAutocorrection ? .default : .no
        view.accessibilityLabel = editorLabel
        view.delegate = context.coordinator
        return view
    }
    func updateUIView(_ view: UITextView, context: Context) {
        context.coordinator.parent = self
        context.coordinator.updating = true
        defer { context.coordinator.updating = false }
        view.textColor = ink
        // A composing IME owns marked text until it commits the edit.
        guard view.markedTextRange == nil else { return }
        if view.text != text { view.text = text }
        let length = (text as NSString).length
        let start = min(selection.location, length)
        let range = NSRange(location: start, length: min(selection.length, length - start))
        if view.selectedRange != range { view.selectedRange = range }
    }
    final class Coordinator: NSObject, UITextViewDelegate {
        var parent: ScanManuscriptEditor
        var updating = false
        init(parent: ScanManuscriptEditor) { self.parent = parent }
        func textViewDidChange(_ view: UITextView) {
            guard !updating else { return }
            // Don't cut marked text while an input method is composing.
            guard view.markedTextRange == nil else { return }
            let bounded = boundedEditorText(view.text,limit:parent.maxTextUnits)
            if view.text != bounded {
                updating = true; view.text = bounded; updating = false
            }
            parent.text = bounded
            parent.selection = view.selectedRange
        }
        func textViewDidChangeSelection(_ view: UITextView) {
            guard !updating, view.markedTextRange == nil else { return }
            parent.selection = view.selectedRange
        }
    }
}

private struct ScanCaptureForm: View {
    let incomingImage: URL?
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var picker: LexiconPhotoSource?
    @State private var source = ""
    @State private var image: UIImage?
    @State private var candidate: ScanDraft?
    @State private var reading = false
    @State private var status = ""
    @State private var attempt = UUID()

    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var recognitionLanguages: [String] {
        let request = VNRecognizeTextRequest()
        request.recognitionLevel = .accurate
        return (try? request.supportedRecognitionLanguages()) ?? []
    }
    private var languages: [StudioLanguage] {
        let supported = Set(recognitionLanguages.map { $0.split(separator: "-").first.map(String.init) ?? $0 })
        let all = [StudioLanguage(code: "en", name: "English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code: $0.1, name: $0.0) }
        return all.filter { supported.contains($0.code) }.sorted { $0.name < $1.name }
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TranslationWorkshopArtwork(motif: .capture)
            Text("A WINDOW INTO THE PRINTED PAGE").font(.lexiconDisplay(12)).tracking(1.2).foregroundStyle(p.accent)
            Menu {
                Button("Detect automatically") { source = "" }
                ForEach(languages) { language in Button(language.name) { source = language.code } }
            } label: {
                HStack {
                    Text("Reading language · " + (languages.first { $0.code == source }?.name ?? "Automatic")).font(.lexiconDisplay(18))
                    Spacer()
                    Image(systemName: "chevron.down")
                }.padding(10).frame(minHeight: 44).background(p.card, in: RoundedRectangle(cornerRadius: 10))
            }.disabled(reading)
            Text("Vision reads the photograph locally. Available recognition languages depend on this device.").font(.lexiconLong(15))
            VStack(alignment: .leading, spacing: 10) {
                if let image {
                    Image(uiImage: image).resizable().scaledToFit().frame(maxHeight: 320)
                        .frame(maxWidth: .infinity).accessibilityLabel("Captured page")
                } else {
                    Text("A page to discover").font(.lexiconDisplay(24))
                    Text("Hold the printed page steady in even light. Use the camera's flash controls if needed.").font(.lexiconLong(15))
                }
                if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
                if reading { ProgressView().frame(maxWidth: .infinity) }
                if let candidate {
                    if candidate.truncated { Text("Only the first part of this page fits the local scan limit.").font(.lexiconLong(14)) }
                    Button("Review recognized passage") {
                        vm.openScanReview(ScanDraft(id: candidate.id, source: source, lines: candidate.lines, truncated: candidate.truncated))
                    }.buttonStyle(.borderedProminent).accessibilityIdentifier("scan-review")
                }
                if let incomingImage {
                    Button("Read the shared image") { openSharedImage(incomingImage) }
                        .buttonStyle(.bordered).disabled(reading)
                }
                Button {
                    picker = .camera
                } label: {
                    Label("Open camera", systemImage: "camera").frame(maxWidth: .infinity, minHeight: 44)
                }.buttonStyle(.borderedProminent).disabled(reading || !UIImagePickerController.isSourceTypeAvailable(.camera))
                    .accessibilityIdentifier("scan-camera")
                Button {
                    picker = .library
                } label: {
                    Label("Choose a photograph", systemImage: "photo").frame(maxWidth: .infinity, minHeight: 44)
                }.buttonStyle(.bordered).disabled(reading || !UIImagePickerController.isSourceTypeAvailable(.photoLibrary))
                if reading {
                    Button("Cancel scan") {
                        attempt = UUID(); reading = false; candidate = nil; image = nil; status = "Scan cancelled."
                    }
                }
            }.padding(12).frame(maxWidth: .infinity, alignment: .leading)
                .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
            Text("Camera images are not added to your notebook or uploaded. Only reviewed text stays in this app session.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
            .sheet(item: $picker) { selected in
                LexiconPhotoPicker(source: selected, onImage: { captured in
                    picker = nil
                    recognize(captured)
                }, onCancel: { picker = nil }).ignoresSafeArea()
            }
            .onDisappear { attempt = UUID(); reading = false; image = nil }
    }
    private func openSharedImage(_ url: URL) {
        guard url.isFileURL, !reading else { return }
        let token = UUID()
        attempt = token; reading = true; status = "Opening the shared photograph…"
        candidate = nil; image = nil
        DispatchQueue.global(qos: .userInitiated).async {
            let accessed = url.startAccessingSecurityScopedResource()
            defer { if accessed { url.stopAccessingSecurityScopedResource() } }
            let options: [CFString: Any] = [kCGImageSourceShouldCache: false]
            let thumbnailOptions: [CFString: Any] = [
                kCGImageSourceCreateThumbnailFromImageAlways: true,
                kCGImageSourceCreateThumbnailWithTransform: true,
                kCGImageSourceThumbnailMaxPixelSize: 2400
            ]
            let pixels = CGImageSourceCreateWithURL(url as CFURL, options as CFDictionary)
                .flatMap { CGImageSourceCreateThumbnailAtIndex($0,0,thumbnailOptions as CFDictionary) }
            DispatchQueue.main.async {
                guard token == attempt else { return }
                reading = false
                if let pixels { recognize(UIImage(cgImage: pixels)) }
                else { status = "The shared photograph could not be opened. Choose it again using the photo picker." }
            }
        }
    }
    private func recognize(_ original: UIImage) {
        let token = UUID()
        attempt = token
        reading = true
        candidate = nil
        status = "Reading the page on this device…"
        let width = original.size.width * original.scale
        let height = original.size.height * original.scale
        guard width > 0, height > 0 else { reading = false; status = "Unreadable photograph."; return }
        let ratio = min(1, 2400 / max(width, height))
        let size = CGSize(width: max(1, width * ratio), height: max(1, height * ratio))
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let normalized = UIGraphicsImageRenderer(size: size, format: format).image { _ in
            original.draw(in: CGRect(origin: .zero, size: size))
        }
        image = normalized
        guard let pixels = normalized.cgImage else { reading = false; status = "Unreadable photograph."; return }
        let requestedSource = source
        let supported = recognitionLanguages
        DispatchQueue.global(qos: .userInitiated).async {
            let request = VNRecognizeTextRequest()
            request.recognitionLevel = .accurate
            request.usesLanguageCorrection = false
            if requestedSource.isEmpty { request.automaticallyDetectsLanguage = true }
            else if let code = supported.first(where: { $0 == requestedSource || $0.hasPrefix(requestedSource + "-") }) {
                request.recognitionLanguages = [code]
            }
            let handler = VNImageRequestHandler(cgImage: pixels, orientation: .up)
            var draft: ScanDraft?
            var message = "Text recognition failed on this device."
            do {
                try handler.perform([request])
                let lines = (request.results ?? []).compactMap { observation -> ScanLine? in
                    guard let best = observation.topCandidates(1).first else { return nil }
                    return ScanLine(text: best.string, confidence: best.confidence)
                }
                let result = prepareScanDraft(id: UUID().uuidString, source: requestedSource, lines: lines)
                if result.lines.isEmpty { message = "No readable lines were found. Try a clearer photograph." }
                else { draft = result; message = "Page read · " + String(result.lines.count) + " recognized lines" }
            } catch {}
            DispatchQueue.main.async {
                guard attempt == token else { return }
                candidate = draft
                status = message
                reading = false
            }
        }
    }
}

struct DocumentTranslationForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let route: ChildPage
    @State private var choosing = false
    @State private var selectedId = ""
    @State private var loading = false
    @State private var message = ""
    @State private var confirmRemoval = false
    @State private var attempt = UUID()
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var document: TranslationManuscript? { vm.manuscripts.first { $0.id == selectedId } }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code: $0.code, name: $0.name) } ?? []) +
            [StudioLanguage(code: "en", name: "English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code: $0.1, name: $0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TranslationWorkshopArtwork(motif: .importBook)
            Text("THE ACQUISITION SHELF").font(.lexiconDisplay(12)).tracking(1.4).foregroundStyle(p.accent)
            Text("Bring a letter, a manuscript or a passage into the private reading room.").font(.lexiconLong(15))
            if route.shareKind == "document", let url = URL(string: route.key), url.isFileURL {
                Button("Import the shared manuscript") { loadDocument(.success(url)) }
                    .buttonStyle(.bordered).disabled(loading || vm.manuscripts.count >= 8)
            }
            Button("Choose a document") { choosing = true }
                .buttonStyle(.borderedProminent).disabled(loading || vm.manuscripts.count >= 8)
            if vm.manuscripts.count >= 8 { Text("Eight manuscripts are open. Remove one from this session before importing another.").font(.lexiconLong(15)) }
            if loading { ProgressView() }
            if !message.isEmpty { Text(message).font(.lexiconLong(14)) }
            if vm.manuscriptStorageWarning { Text("Some saved manuscripts could not be read. Their files have not been overwritten. Manage the shelf in Privacy & Data Control.").font(.lexiconLong(14)) }
            if !vm.manuscripts.isEmpty {
                Text("Manuscripts on the desk").font(.lexiconDisplay(22))
                ForEach(vm.manuscripts.reversed()) { item in
                    Button {
                        selectedId = item.id
                        message = ""
                    } label: {
                        VStack(alignment: .leading, spacing: 5) {
                            Text(item.name).font(.lexiconDisplay(18))
                            Text(String(item.sections.count) + " reading sections" + (vm.keptManuscriptIds.contains(item.id) ? " · Kept" : " · Session") + (item.id == selectedId ? " · Selected" : ""))
                                .font(.lexiconBody(12)).foregroundStyle(p.accent)
                        }.frame(maxWidth: .infinity, alignment: .leading).padding(12)
                            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
                    }.buttonStyle(.plain)
                }
            }
            if let doc = document {
                VStack(alignment: .leading, spacing: 9) {
                    Text(doc.name).font(.lexiconDisplay(24))
                    Text((doc.sourceDescription ?? "UTF-8 reading text") + " · " + String(doc.text.utf8.count) + " reading-text bytes").font(.lexiconLong(15))
                    Text(String(doc.sections.count) + " reading sections · not original printed page numbers").font(.lexiconLong(14))
                    if doc.translatedSections.isEmpty {
                        languageMenu(doc, source: true)
                        languageMenu(doc, source: false)
                    } else {
                        Text("Languages are fixed while supplied translations are attached. Remove them before changing languages.").font(.lexiconLong(14))
                    }
                    Text(vm.catalogLoading ? "Checking the offline dictionary…" : vm.catalogInfo == nil ?
                         "Starter dictionary available. Coverage varies by language." : "Offline dictionary available. Individual word coverage varies.").font(.lexiconLong(14))
                    Text("First leaf").font(.lexiconDisplay(16)).foregroundStyle(p.accent)
                    Text(String((doc.sections.first ?? "").prefix(300))).font(.lexiconLong(16)).textSelection(.enabled)
                    Button("Open Bilingual Document Reader") {
                        vm.openChild(ChildPage(kind: .translationStudio, key: doc.id, index: 7))
                    }.buttonStyle(.borderedProminent)
                    Button("Keep original in reading library") {
                        vm.openChild(ChildPage(kind: .readingLibrary, key: doc.id, index: 1, shareKind: "manuscript"))
                    }.buttonStyle(.bordered)
                    ManuscriptKeepControls(id: doc.id)
                    Button("Remove this manuscript", role: .destructive) { confirmRemoval = true }
                }.padding(14).frame(maxWidth: .infinity, alignment: .leading)
                    .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
            }
            Text("Supported formats: UTF-8 and BOM-marked UTF-16 text, Markdown source, and PDFs up to 16 MiB and 12 pages. PDFKit reads embedded text; Vision recognises image-only pages locally. Reading text is limited to 256 KiB. Unprotected EPUB and DOCX main text can also be imported (16 MiB package limit). Images, layout, and protected resources are not retained. Use Keep manuscript to retain the original, supplied translations, reading position and notes on this device. Unsaved changes remain in the session. No document is uploaded by Lexora.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                if selectedId.isEmpty { selectedId = route.key.isEmpty || route.shareKind == "document" ? vm.manuscripts.last?.id ?? "" : route.key }
            }
            .onDisappear { attempt = UUID(); loading = false }
            .fileImporter(isPresented: $choosing, allowedContentTypes: readingDocumentTypes, onCompletion: loadDocument)
            .inlineConfirmation("Remove this manuscript?", isPresented: $confirmRemoval, titleVisibility: .visible) {
                Button("Remove", role: .destructive) { confirmRemoval = false; 
                    if vm.removeManuscript(selectedId) { selectedId = "" }
                    else { message = "Unable to remove the saved copy. Nothing has been discarded." }
                }
                Button("Cancel", role: .cancel) { confirmRemoval = false; }
            } message: { Text("This removes the session and any saved manuscript snapshot, including its notes and supplied translations. Original files, notebook entries and reading-library copies are unchanged.") }
    }
    private func languageMenu(_ doc: TranslationManuscript, source: Bool) -> some View {
        let code = source ? doc.source : doc.target
        let name = languages.first { $0.code == code }?.name ?? (source ? "Not specified" : "All destinations")
        return Menu {
            Button(source ? "Not specified" : "All destinations") { setLanguage(doc.id, source: source, code: "") }
            ForEach(languages.filter { source || $0.code != doc.source }) { language in
                Button(language.name) { setLanguage(doc.id, source: source, code: language.code) }
            }
        } label: {
            HStack {
                Text((source ? "Original · " : "Destination · ") + name).font(.lexiconDisplay(17))
                Spacer(); Image(systemName: "chevron.down")
            }.padding(10).frame(minHeight: 44).background(p.background, in: RoundedRectangle(cornerRadius: 9))
        }
    }
    private func setLanguage(_ id: String, source: Bool, code: String) {
        vm.editManuscript(id) {
            if source {
                $0.source = code
                if $0.target == code { $0.target = "" }
            } else { $0.target = code }
        }
    }
    private func loadDocument(_ result: Result<URL, Error>) {
        guard case .success(let url) = result else { return }
        let token = UUID()
        attempt = token; loading = true; message = ""
        DispatchQueue.global(qos: .userInitiated).async {
            let imported = Result<TranslationManuscript,Error> {
                let document = try importReadingText(url)
                return TranslationManuscript(id:UUID().uuidString,name:String(url.lastPathComponent.prefix(240)),
                    byteCount:document.text.utf8.count,sections:manuscriptSections(document.text),sourceDescription:document.description)
            }
            DispatchQueue.main.async {
                guard attempt == token else { return }
                loading = false
                switch imported {
                case .success(let imported):
                    if vm.importManuscript(imported) {
                        selectedId = imported.id; message = "Manuscript opened. Choose the reading languages below."
                    } else { message = "The translation desk is full. Close a manuscript first." }
                case .failure(let error): message = (error as? ReadingImportFailure)?.message ?? "This document could not be imported. Your previous manuscript is unchanged."
                }
            }
        }
    }
}

private struct ManuscriptKeepControls: View {
    @EnvironmentObject private var vm: LexiconViewModel
    let id: String
    @State private var status = ""
    var body: some View {
        let kept = vm.keptManuscriptIds.contains(id)
        let changed = vm.dirtyManuscriptIds.contains(id)
        VStack(alignment: .leading, spacing: 8) {
            Text(!kept ? "Session only. Keep a private snapshot to reopen this manuscript after restarting." :
                changed ? "There are changes since your last saved snapshot." :
                "Saved on this device, outside system backup.").font(.lexiconLong(14))
            Button(kept ? "Save manuscript changes" : "Keep manuscript") {
                status = vm.keepManuscript(id) ? "Manuscript snapshot saved." :
                    "Unable to save this snapshot. The previous saved version and current session are unchanged."
            }.buttonStyle(.bordered).disabled(kept && !changed)
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }
    }
}

struct BilingualDocumentReader: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.dynamicTypeSize) private var typeSize
    let route: ChildPage
    @State private var selected = ""
    @State private var submitted = ""
    @State private var reverse = false
    @State private var showBookmarks = false
    @State private var resultLimit = 20
    @State private var jump = ""
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var id: String { route.key }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }
    }
    private func name(_ code: String) -> String { languages.first { $0.code == code }?.name ?? "Unspecified language" }
    var body: some View {
        if let doc = vm.manuscripts.first(where: { $0.id == id }), !doc.sections.isEmpty {
            let index = min(max(doc.position, 0), doc.sections.count - 1)
            if route.index == 10 {
                ManuscriptTextSearch(original:doc.sections,translations:doc.translatedSections,leafName:"Leaf"){index in
                    vm.editManuscript(id){$0.position=index};vm.openChild(ChildPage(kind:.translationStudio,key:id,index:7))
                }
            } else if route.index == 8 {
                ManuscriptAnnotations(document: doc, position: index, targetName: name(doc.target))
            } else {
                reader(doc, index: index)
            }
        } else { Text("This manuscript is no longer open. Return to the acquisition shelf.") }
    }
    private func reader(_ doc: TranslationManuscript, index: Int) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            TranslationWorkshopArtwork(motif: .reader)
            Text("THE READING ROOM").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text(doc.name).font(.lexiconDisplay(24))
            ManuscriptKeepControls(id: doc.id)
            Button("Search original and translated leaves"){vm.openChild(ChildPage(kind:.translationStudio,key:id,index:10))}.buttonStyle(.bordered)
            Text("Leaf \(index + 1) of \(doc.sections.count) · \(doc.translatedSections.count) supplied translations").font(.lexiconBody(13)).foregroundStyle(p.accent)
            ProgressView(value: Double(index + 1), total: Double(doc.sections.count)).tint(p.primary)
            HStack {
                Button("Previous") { move(index - 1, in: doc) }.disabled(index == 0)
                Spacer()
                Button("Next") { move(index + 1, in: doc) }.disabled(index + 1 >= doc.sections.count)
            }
            Menu {
                ForEach(["Original", "Translation", "Facing leaves"], id: \.self) { mode in
                    Button(mode) { vm.editManuscript(id) { $0.displayMode = mode } }
                }
            } label: {
                HStack {
                    Text("Reading view · " + doc.displayMode).font(.lexiconDisplay(17))
                    Spacer(); Image(systemName: "chevron.down")
                }.padding(10).frame(minHeight: 44).background(p.card, in: RoundedRectangle(cornerRadius: 10))
            }
            leaves(doc, index: index)
            Button(doc.bookmarks.contains(index) ? "Remove this bookmark" : "Bookmark this leaf") {
                vm.editManuscript(id) { item in
                    if !item.bookmarks.insert(index).inserted { item.bookmarks.remove(index) }
                }
            }.buttonStyle(.bordered)
            Button("Annotations & supplied translation") { vm.openChild(ChildPage(kind: .translationStudio, key: id, index: 8)) }.buttonStyle(.bordered)
            if let note = doc.notes[index], !note.isEmpty {
                Text("From your margin").font(.lexiconDisplay(17)).foregroundStyle(p.accent)
                Text(note).font(.lexiconLong(16)).textSelection(.enabled)
            }
            controls(doc, index: index)
            lookupPanel(doc)
            Button("Explore this original passage") { vm.openChild(ChildPage(kind: .readingLibrary, key: doc.sections[index], index: 4, sourceCode: doc.source)) }.buttonStyle(.bordered)
            ShareLink(item: exportLeaf(doc, index: index)) { Label("Share this leaf", systemImage: "square.and.arrow.up") }.buttonStyle(.bordered)
            Button("Keep original in reading library") { vm.openChild(ChildPage(kind: .readingLibrary, key: doc.id, index: 1, shareKind: "manuscript")) }.buttonStyle(.bordered)
            Button("Back to acquisition shelf") { vm.navigateBack() }.buttonStyle(.bordered)
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear { jump = String(index + 1) }
    }
    @ViewBuilder private func leaves(_ doc: TranslationManuscript, index: Int) -> some View {
        let original = ManuscriptLeaf(heading: "I · ORIGINAL", language: name(doc.source), text: doc.sections[index], large: doc.largeType, spacious: doc.spacious)
        let translated = ManuscriptLeaf(heading: (doc.machineTranslatedLeaves ?? []).contains(index) ? "II · MACHINE TRANSLATION" : "II · SUPPLIED TRANSLATION", language: name(doc.target),
            text: doc.translatedSections[index] ?? "No supplied translation for this leaf. Add one in the annotations below.", large: doc.largeType, spacious: doc.spacious)
        if doc.displayMode == "Facing leaves" {
            if sizeClass == .regular && typeSize < .xLarge { HStack(alignment: .top, spacing: 9) { original; translated } }
            else { VStack(spacing: 9) { original; translated } }
        } else if doc.displayMode == "Translation" { translated }
        else { original }
    }
    private func controls(_ doc: TranslationManuscript, index: Int) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Reading controls").font(.lexiconDisplay(20))
            Toggle("Larger type", isOn: Binding(get: { doc.largeType }, set: { value in vm.editManuscript(id) { $0.largeType = value } }))
            Toggle("Spacious lines", isOn: Binding(get: { doc.spacious }, set: { value in vm.editManuscript(id) { $0.spacious = value } }))
            HStack {
                TextField("Leaf number", text: $jump).keyboardType(.numberPad).textFieldStyle(.roundedBorder)
                    .onChange(of: jump) { value in jump = String(value.filter(\.isNumber).prefix(5)) }
                Button("Go") { if let number = Int(jump) { move(number - 1, in: doc) } }
                    .disabled(Int(jump).map { !(1...doc.sections.count).contains($0) } ?? true)
            }
            Button(showBookmarks ? "Hide bookmarks" : "Bookmarks · " + String(doc.bookmarks.count)) { showBookmarks.toggle() }
            if showBookmarks {
                if doc.bookmarks.isEmpty { Text("No bookmarked leaves yet.").font(.lexiconLong(15)) }
                ForEach(doc.bookmarks.sorted().filter { doc.sections.indices.contains($0) }, id: \.self) { mark in
                    Button("Leaf \(mark + 1)") { move(mark, in: doc) }
                }
            }
        }
    }
    private func lookupPanel(_ doc: TranslationManuscript) -> some View {
        let source = reverse && !doc.target.isEmpty ? doc.target : doc.source
        let target = reverse && !doc.target.isEmpty ? doc.source : doc.target
        let matches: [StudioMatch] = submitted.isEmpty ? [] :
            studioLookup(vm.translationEntries(submitted, sourceName: languages.first { $0.code == source }?.name),
                         source: source, target: target, languages: languages, translations: vm.translationsFor).matches
        return VStack(alignment: .leading, spacing: 8) {
            Text("A word in the margin").font(.lexiconDisplay(22))
            Text("Select and copy a word from the manuscript, then paste it here. The dictionary never silently invents a translated passage.").font(.lexiconLong(15))
            if !doc.target.isEmpty {
                Button("Look up in " + name(source) + " · Change direction") { reverse.toggle(); submitted = ""; resultLimit = 20 }
            }
            TextField("Selected word or phrase", text: $selected).textFieldStyle(.roundedBorder)
                .onChange(of: selected) { value in if value.count > 512 { selected = String(value.prefix(512)) }; submitted = "" }
            Button("Paste selection") { selected = String((UIPasteboard.general.string ?? "").prefix(512)); submitted = "" }
            Button("Find recorded equivalents") { submitted = selected.trimmingCharacters(in: .whitespacesAndNewlines); resultLimit = 20 }
                .buttonStyle(.borderedProminent).disabled(selected.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            if !submitted.isEmpty && matches.isEmpty { Text("No recorded translation for this selection.").font(.lexiconLong(15)) }
            ForEach(Array(matches.prefix(resultLimit)), id: \.self) { match in
                Button { vm.openChild(ChildPage(kind: .translation, key: match.translation.id), word: match.entry) } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(match.translation.translated).font(.lexiconDisplay(19))
                        Text(match.translation.language + " · " + match.entry.partOfSpeechLabel).font(.lexiconBody(12)).foregroundStyle(p.accent)
                        if let sense = match.translation.sense, !sense.isEmpty { Text(sense).font(.lexiconLong(14)) }
                    }.frame(maxWidth: .infinity, alignment: .leading).padding(12)
                        .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
                }.buttonStyle(.plain)
            }
            if matches.count > resultLimit { Button("More equivalents") { resultLimit += 20 } }
        }
    }
    private func move(_ index: Int, in doc: TranslationManuscript) {
        guard doc.sections.indices.contains(index) else { return }
        vm.editManuscript(id) { $0.position = index }
        jump = String(index + 1); selected = ""; submitted = ""; resultLimit = 20
    }
    private func exportLeaf(_ doc: TranslationManuscript, index: Int) -> String {
        var text = doc.name + "\nLeaf " + String(index + 1) + "\n\nOriginal:\n" + doc.sections[index]
        if let translation = doc.translatedSections[index] { text += ((doc.machineTranslatedLeaves ?? []).contains(index) ? "\n\nMachine translation:\n" : "\n\nSupplied translation:\n") + translation }
        if let note = doc.notes[index] { text += "\n\nReading note:\n" + note }
        return text
    }
}

private struct ManuscriptLeaf: View {
    @Environment(\.colorScheme) private var scheme
    let heading: String
    let language: String
    let text: String
    let large: Bool
    let spacious: Bool
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 10) {
            Text(heading).font(.lexiconDisplay(12)).tracking(1).foregroundStyle(p.accent)
            Text(language).font(.lexiconDisplay(18))
            Rectangle().fill(p.border).frame(height: 1)
            Text(text).font(.lexiconLong(large ? 23 : 18)).lineSpacing(spacious ? 10 : 5)
                .textSelection(.enabled).fixedSize(horizontal: false, vertical: true)
        }.padding(15).frame(maxWidth: .infinity, alignment: .leading)
            .foregroundStyle(p.foreground).background(p.card, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
    }
}

private struct ManuscriptAnnotations: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let document: TranslationManuscript
    let position: Int
    let targetName: String
    @State private var note: String
    @State private var translation: String
    @State private var message = ""
    @State private var confirmClear = false

    init(document: TranslationManuscript, position: Int, targetName: String) {
        self.document = document; self.position = position; self.targetName = targetName
        _note = State(initialValue: document.notes[position] ?? "")
        _translation = State(initialValue: document.translatedSections[position] ?? "")
    }
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading, spacing: 12) {
            TranslationWorkshopArtwork(motif: .notes)
            Text("THE READER'S MARGINALIA").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            ManuscriptLeaf(heading: "ORIGINAL · LEAF " + String(position + 1), language: document.name,
                           text: document.sections[position], large: false, spacious: true)
            Text("Personal reading note").font(.lexiconDisplay(22))
            TextEditor(text: $note).font(.lexiconLong(17)).scrollContentBackground(.hidden)
                .frame(minHeight: 110).padding(6).background(p.card, in: RoundedRectangle(cornerRadius: 10))
                .accessibilityLabel("Your observations").onChange(of: note) { value in
                    if value.count > 4096 { note = String(value.prefix(4096)) }; message = ""
                }
            Button("Save reading note") {
                let clean = note.trimmingCharacters(in: .whitespacesAndNewlines)
                vm.editManuscript(document.id) { $0.notes[position] = clean.isEmpty ? nil : clean }
                message = "Reading note saved in the open manuscript. Keep or update its snapshot to retain it after restart."
            }.buttonStyle(.borderedProminent)
            Button("Keep in my notebook") {
                let title = document.name + " · Leaf " + String(position + 1)
                let supplied = document.translatedSections[position].map { ((document.machineTranslatedLeaves ?? []).contains(position) ? "\n\nMachine translation:\n" : "\n\nSupplied translation:\n") + $0 } ?? ""
                let item = vm.addNote(category: .personal, title: title, body: document.sections[position] + supplied + "\n\nReading note:\n" + note)
                do {
                    TranslationHistoryItem.append(.init(wordId: item.id,original: title,translationId: "note",language: targetName,
                        translated: "Saved manuscript annotation",date: Date(),source: document.source,kind: "Manuscript",saved: true),explicit: true)
                    vm.openChild(ChildPage(kind: .note, key: item.id))
                }
            }.buttonStyle(.bordered).disabled(note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            Text("Supplied translation").font(.lexiconDisplay(22))
            if (document.machineTranslatedLeaves ?? []).contains(position) { Text("The attached text originated from machine translation. Review it before use.").font(.lexiconLong(14)) }
            if document.target.isEmpty {
                Text("Choose a destination language on the acquisition shelf before attaching a translation.").font(.lexiconLong(15))
            } else {
                Text("Attach reviewed text in " + targetName + ". Machine translations need review before you keep them.").font(.lexiconLong(15))
                Button("Translate this leaf on device") { vm.openChild(ChildPage(kind: .translationStudio, key: document.sections[position], index: 9, sourceCode: document.source, targetCode: document.target, manuscriptId: document.id, manuscriptLeaf: position)) }.buttonStyle(.bordered)
                TextEditor(text: $translation).font(.lexiconLong(17)).scrollContentBackground(.hidden)
                    .frame(minHeight: 160).padding(6).background(p.card, in: RoundedRectangle(cornerRadius: 10))
                    .accessibilityLabel("Translation for this leaf").onChange(of: translation) { value in
                        if value.count > 8192 { translation = String(value.prefix(8192)) }; message = ""
                    }
                Button("Paste translation") { translation = String((UIPasteboard.general.string ?? "").prefix(8192)) }
                Button("Attach to this leaf") {
                    vm.editManuscript(document.id) { $0.translatedSections[position] = translation; $0.displayMode = "Facing leaves" }
                    message = "Supplied translation attached."
                }.buttonStyle(.borderedProminent).disabled(translation.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if document.translatedSections[position] != nil { Button("Remove supplied translation", role: .destructive) { confirmClear = true } }
            }
            if !message.isEmpty { Text(message).font(.lexiconBody(13)) }
            ManuscriptKeepControls(id: document.id)
            Button("Return to the reading room") { vm.navigateBack() }.buttonStyle(.bordered)
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onChange(of: document.translatedSections[position]) { value in translation = value ?? "" }
            .inlineConfirmation("Remove supplied translation?", isPresented: $confirmClear, titleVisibility: .visible) {
                Button("Remove", role: .destructive) { confirmClear = false; 
                    vm.editManuscript(document.id) { $0.translatedSections[position] = nil; $0.machineTranslatedLeaves?.remove(position) }
                    translation = ""; message = "Supplied translation removed."
                }
                Button("Cancel", role: .cancel) { confirmClear = false; }
            } message: { Text("Only the attached translation of this leaf will be removed. The original manuscript is unchanged.") }
    }
}

struct TranslationHistoryItem: Codable, Identifiable {
    let wordId: String
    let original: String
    let translationId: String
    let language: String
    let translated: String
    let date: Date
    var source: String? = nil
    var kind: String? = nil
    var saved: Bool? = nil
    var recordKind: String { kind ?? "Word" }
    var isSaved: Bool { saved ?? false }
    var id: String { recordKind + "\u{001f}" + wordId + "\u{001f}" + translationId }
    var pair: String {
        let from = source.flatMap { $0.isEmpty ? nil : $0 } ?? "Source not recorded"
        return from + " → " + (language.isEmpty ? "Unspecified" : language)
    }
    private static let storageKey = "lexora.translation-history"
    static let recordingKey = "lexora.translation-history.recordWords"

    static func load() -> [Self] {
        guard let data = UserDefaults.standard.data(forKey: storageKey),
              let items = try? JSONDecoder().decode([Self].self, from: data) else { return [] }
        var seen = Set<String>()
        return Array(items.filter { !$0.wordId.isEmpty && ["Word","Correspondence","Manuscript","Passage"].contains($0.recordKind) && seen.insert($0.id).inserted }.prefix(100))
    }
    static func save(_ items: [Self]) {
        if let data = try? JSONEncoder().encode(Array(items.prefix(100))) {
            UserDefaults.standard.set(data, forKey: storageKey)
        }
    }
    static func append(_ item: Self, explicit: Bool = false) {
        if !explicit, UserDefaults.standard.object(forKey: recordingKey) != nil, !UserDefaults.standard.bool(forKey: recordingKey) { return }
        let existing = load()
        var updated = item
        updated.saved = item.isSaved || existing.first(where: { $0.id == item.id })?.isSaved == true
        let combined = [updated] + existing.filter { $0.id != updated.id }
        let keep = Array((combined.filter(\.isSaved) + combined.filter { !$0.isSaved }).prefix(100))
        save(keep.sorted { $0.date > $1.date })
    }
    static func record(word: WordEntry, translation: WordTranslation) {
        append(Self(wordId: word.id, original: word.word, translationId: translation.id,
                    language: translation.language, translated: translation.translated, date: Date(),
                    source: studioLanguageName(word.language)))
    }
}

struct TranslationHistoryForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @AppStorage(TranslationHistoryItem.recordingKey) private var recording = true
    @State private var history = TranslationHistoryItem.load()
    @State private var query = ""
    @State private var kind = "All records"
    @State private var pair = "All language pairs"
    @State private var savedOnly = false
    @State private var pending: String?
    @State private var confirming = false
    @State private var status = ""
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var pairs: [String] { Array(Set(history.map(\.pair))).sorted() }
    private var items: [TranslationHistoryItem] {
        let needle = query.trimmingCharacters(in: .whitespacesAndNewlines)
        return history.filter { item in
            (kind == "All records" || item.recordKind == kind) &&
            (pair == "All language pairs" || item.pair == pair) && (!savedOnly || item.isSaved) &&
            (needle.isEmpty || [item.original,item.language,item.source ?? "",item.translated,item.recordKind].contains { $0.localizedCaseInsensitiveContains(needle) })
        }.sorted { $0.date > $1.date }
    }
    var body: some View {
        let days = Dictionary(grouping: items) { Calendar.current.startOfDay(for: $0.date) }
        VStack(alignment: .leading, spacing: 12) {
            TranslationWorkshopArtwork(motif: .archive)
            Text("THE CORRESPONDENCE ARCHIVE").font(.lexiconDisplay(12)).tracking(1.4).foregroundStyle(p.accent)
            Text("Find words you have explored and manuscripts or letters you explicitly kept. Saved notes remain separate from this index.").font(.lexiconLong(15))
            TextField("Search the archive", text: $query).textFieldStyle(.roundedBorder)
                .onChange(of: query) { value in if value.count > 256 { query = String(value.prefix(256)) } }
            Picker("Record type",selection: $kind) {
                ForEach(["All records","Word","Correspondence","Manuscript","Passage"],id: \.self) { Text($0).tag($0) }
            }.pickerStyle(.menu)
            Picker("Language pair",selection: $pair) {
                ForEach(["All language pairs"] + pairs,id: \.self) { Text($0).tag($0) }
            }.pickerStyle(.menu)
            Toggle("Saved records only",isOn: $savedOnly)
            Text(String(items.count) + " records · " + String(history.filter(\.isSaved).count) + " saved · 100-record limit").font(.lexiconBody(13)).foregroundStyle(p.accent)
            if items.isEmpty { Text(history.isEmpty ? "Your correspondence archive is empty." : "No records match these filters.").font(.lexiconLong(15)) }
            ForEach(days.keys.sorted(by: >), id: \.self) { day in
                Text(day,style: .date).font(.lexiconDisplay(20))
                ForEach(days[day] ?? []) { item in archiveCard(item) }
            }
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
            Text("Private archive settings").font(.lexiconDisplay(22))
            Toggle("Remember viewed word translations",isOn: $recording)
            Text("Turning off automatic history stops new word-view records. Explicitly saved letters and manuscript notes may still be indexed. Existing records remain until removed.").font(.lexiconLong(15))
            Button("Clear entire archive",role: .destructive) { pending = "all"; confirming = true }.disabled(history.isEmpty)
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                history = TranslationHistoryItem.load()
                if !pairs.contains(pair) { pair = "All language pairs" }
            }
            .inlineConfirmation(pending == "all" ? "Clear translation archive?" : "Remove archive record?",isPresented: $confirming,titleVisibility: .visible) {
                Button("Remove",role: .destructive) { confirming = false; 
                    if pending == "all" { history = [] }
                    else { history.removeAll { $0.id == pending } }
                    TranslationHistoryItem.save(history)
                    if !pairs.contains(pair) { pair = "All language pairs" }
                    pending = nil; status = "Archive updated."
                }
                Button("Cancel",role: .cancel) { confirming = false;  pending = nil }
            } message: { Text("Only archive records will be removed. Saved notebook entries and original files are unaffected.") }
    }
    private func archiveCard(_ item: TranslationHistoryItem) -> some View {
        VStack(alignment: .leading,spacing: 5) {
            Text(item.recordKind.uppercased() + (item.isSaved ? " · SAVED" : "")).font(.lexiconBody(12)).tracking(1).foregroundStyle(p.accent)
            Text(item.original).font(.lexiconDisplay(20)).textSelection(.enabled)
            if !item.translated.isEmpty { Text(item.translated).font(.lexiconLong(16)).textSelection(.enabled) }
            Text(item.pair).font(.lexiconBody(12)).foregroundStyle(p.accent)
            Button(item.recordKind == "Word" ? "Open dictionary record" : "Open saved notebook entry") {
                if item.recordKind == "Word" {
                    if let word = vm.resolveWord(item.wordId), vm.translationsFor(word).contains(where: { $0.id == item.translationId }) {
                        vm.openChild(ChildPage(kind: .translation,key: item.translationId),word: word)
                    } else { status = "The original dictionary record is no longer available. The saved history text remains readable." }
                } else if vm.notes.contains(where: { $0.id == item.wordId }) {
                    vm.openChild(ChildPage(kind: .note,key: item.wordId))
                } else { status = "The linked notebook entry is no longer available." }
            }
            Button(item.isSaved ? "Unsave archive record" : "Keep in archive") {
                if let index = history.firstIndex(where: { $0.id == item.id }) {
                    history[index].saved = !item.isSaved; TranslationHistoryItem.save(history)
                }
            }
            Button("Copy record") {
                UIPasteboard.general.string = [item.original,item.pair,item.translated].filter { !$0.isEmpty }.joined(separator: "\n")
                status = "Archive record copied."
            }
            Button("Remove record",role: .destructive) { pending = item.id; confirming = true }
        }.padding(12).frame(maxWidth: .infinity,alignment: .leading)
            .background(p.card,in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border,lineWidth: 1))
    }
}

struct SelectedTextCompanionForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let route: ChildPage
    let pageId: UUID
    @State private var session: CompanionSession
    @State private var restored = false
    @State private var contextOpen = false
    @State private var status = ""
    @State private var limit = 12
    @State private var target = ""

    init(route: ChildPage, pageId: UUID) {
        self.route = route; self.pageId = pageId
        _session = State(initialValue: CompanionSession(text: String(route.key.prefix(4096)), source: route.sourceCode ?? "",
            truncated: route.inputTruncated || route.key.count > 4096))
        _target = State(initialValue: route.targetCode ?? "")
    }
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var sourceName: String? { languages.first { $0.code == session.source }?.name }
    private var targetName: String? { languages.first { $0.code == target }?.name }
    private var chosen: String {
        let value = session.text as NSString
        let range = session.selection
        guard range.location <= value.length, range.length <= value.length - range.location else { return "" }
        return value.substring(with: range).trimmingCharacters(in: .whitespacesAndNewlines)
    }
    private var term: String { chosen.isEmpty ? session.text.trimmingCharacters(in: .whitespacesAndNewlines) : chosen }
    private var panelEntries: [WordEntry] {
        guard !term.isEmpty, term.utf16.count <= 512 else { return [] }
        return vm.translationEntries(term,sourceName: sourceName)
    }
    private var exact: [WordEntry] {
        guard !session.mode.isEmpty, !term.isEmpty, term.utf16.count <= 512 else { return [] }
        return vm.translationEntries(term,sourceName: sourceName)
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if route.index == 6 {
                TranslationWorkshopArtwork(motif: .inbox)
            } else {
                Watercolor(scene: "companion-header", height: 84)
            }
            Text(route.index == 6 ? "THE INCOMING LETTER" : "A NOTE IN THE MARGIN").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text(route.index == 6 ? "Read the text shared with Lexora. Nothing is fetched from a shared link." :
                 "Keep your place in the original reading. Explore the selected words without inventing their surrounding context.").font(.lexiconLong(15))
            manuscript
            Button("Translate a word or recorded phrase") {
                persist()
                vm.openChild(ChildPage(kind: .translationStudio,key: term,sourceCode: session.source,targetCode: target.isEmpty ? nil : target))
            }.buttonStyle(.borderedProminent).disabled(term.isEmpty || term.utf16.count > 512)
            Button("Translate passage on device") { vm.openChild(ChildPage(kind: .translationStudio, key: term, index: 9, sourceCode: session.source, targetCode: target.isEmpty ? nil : target)) }.buttonStyle(.bordered).disabled(term.isEmpty)
            if term.utf16.count > 512 { Text("Select a shorter word or phrase within the passage for dictionary translation.").font(.lexiconLong(15)) }
            ForEach(["Definitions","Explain","Synonyms","Antonyms","Examples","Pronunciation"],id: \.self) { action in
                Button(action) { session.mode = action; limit = 12; status = "" }
                    .buttonStyle(.bordered).disabled(term.isEmpty || term.utf16.count > 512)
            }
            Button("Explore passage meanings") {
                persist()
                vm.openChild(ChildPage(kind: .readingLibrary,key: term,index: 4,sourceCode: session.source))
            }.buttonStyle(.bordered).disabled(term.isEmpty)
            Button("Draft a reply in Writing Studio") {
                persist()
                vm.openChild(ChildPage(kind: .writingStudio,key: term,index: 4,sourceCode: session.source))
            }.buttonStyle(.bordered).disabled(term.isEmpty)
            if !session.mode.isEmpty { results }
            if !panelEntries.isEmpty {
                Text("Recorded equivalents").font(.lexiconDisplay(22))
                Text(panelEntries.count > 1 ? "Multiple recorded entries — catalog order, not a ranking. Choose a sense." : "Recorded dictionary equivalent — not a generated sentence.")
                    .font(.lexiconLong(14)).foregroundStyle(p.accent)
                ForEach(Array(panelEntries.prefix(5))) { entry in
                    VStack(alignment:.leading,spacing:5) {
                        Text(entry.word).font(.lexiconDisplay(20))
                        Text(entry.language + " · " + entry.partOfSpeechLabel).font(.lexiconBody(12)).foregroundStyle(p.accent)
                        let equivalents = vm.translationsFor(entry).filter { target.isEmpty || $0.code == target }.prefix(5)
                        if equivalents.isEmpty { Text("No recorded equivalent in the chosen language.").font(.lexiconLong(15)) }
                        ForEach(Array(equivalents)) { equivalent in
                            HStack(spacing: 8) {
                                VStack(alignment:.leading,spacing:2) {
                                    Text(equivalent.translated).font(.lexiconLong(16))
                                    Text(equivalent.language + ((equivalent.sense ?? "").isEmpty ? "" : " · " + (equivalent.sense ?? ""))).font(.lexiconBody(12)).foregroundStyle(p.accent)
                                }
                                Spacer()
                                Button("Copy") { UIPasteboard.general.string = equivalent.translated; status = "Equivalent copied." }
                                Button("Hear") { vm.pronounce(equivalent.translated, language: equivalent.language) }
                            }
                        }
                    }.padding(12).frame(maxWidth:.infinity,alignment:.leading)
                        .background(p.card,in:RoundedRectangle(cornerRadius:12))
                        .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
                }
            }
            Text("Keep the discovery").font(.lexiconDisplay(22))
            Button("Keep selection in Notes") {
                var body = term
                if let sourceName { body += "\n\nSource language: " + sourceName }
                if !session.context.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    body += "\n\nContext supplied by reader:\n" + session.context
                }
                persist()
                let item = vm.addNote(category:.wordNote,title:String(term.prefix(72)),body:body)
                vm.openChild(ChildPage(kind:.note,key:item.id))
            }.buttonStyle(.bordered).disabled(term.isEmpty)
            Button("Copy selection") { UIPasteboard.general.string = term; status = "Selection copied." }
                .buttonStyle(.bordered).disabled(term.isEmpty)
            Button("Hear the selection") { vm.pronounce(term, language: sourceName ?? "English") }
                .buttonStyle(.bordered).disabled(term.isEmpty || term.count > 512)
            ShareLink(item: term) { Label("Share selection", systemImage: "square.and.arrow.up") }
                .buttonStyle(.bordered).disabled(term.isEmpty)
            Text("To use a result in another app, copy it and switch back — Lexora cannot replace text inside another iOS app.")
                .font(.lexiconLong(13))
            if !status.isEmpty { Text(status).font(.lexiconBody(13)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                guard !restored else { return }
                if let stored = vm.companionSession(for:pageId) { session = stored; contextOpen = !stored.context.isEmpty }
                restored = true
                // A selection arriving from the edit menu / share lands with definitions showing.
                if session.mode.isEmpty && !term.isEmpty && term.utf16.count <= 512 { session.mode = "Definitions" }
            }
            .onChange(of: session) { _ in if restored { persist() } }
    }
    private var manuscript: some View {
        VStack(alignment: .leading,spacing: 8) {
            Text("The selected passage").font(.lexiconDisplay(22))
            if session.truncated { Text("Only the first 4,096 text units are present. Select a smaller excerpt in the source app for the remaining text.").font(.lexiconLong(15)) }
            ScanManuscriptEditor(text: Binding(get: { session.text },set: change),selection: $session.selection,ink: UIColor(p.foreground),maxTextUnits:4096,editorLabel:"Selected passage")
                .frame(minHeight: 145).accessibilityIdentifier("companion-input")
            HStack {
                Button("Paste") { if let value = UIPasteboard.general.string { change(value); session.selection = NSRange(location:0,length:0) } }
                Spacer()
                Button("Clear") { change(""); session.selection = NSRange(location:0,length:0) }.disabled(session.text.isEmpty)
            }
            if !chosen.isEmpty { Text("Working on: " + String(chosen.prefix(150)) + (chosen.count > 150 ? "…" : "")).font(.lexiconLong(14)) }
            Menu {
                Button("Not specified") { session.source = ""; session.mode = "" }
                ForEach(languages) { item in Button(item.name) { session.source = item.code; session.mode = ""; limit = 12 } }
            } label: {
                HStack {
                    Text("Source language · " + (sourceName ?? "Not specified")).font(.lexiconDisplay(17))
                    Spacer(); Image(systemName:"chevron.down")
                }.padding(10).frame(minHeight:44).background(p.background,in:RoundedRectangle(cornerRadius:9))
            }
            Menu {
                Button("All destinations") { target = ""; session.mode = "" }
                ForEach(languages) { item in Button(item.name) { target = item.code; session.mode = ""; limit = 12 } }
            } label: {
                HStack {
                    Text("Destination language · " + (targetName ?? "All destinations")).font(.lexiconDisplay(17))
                    Spacer(); Image(systemName:"chevron.down")
                }.padding(10).frame(minHeight:44).background(p.background,in:RoundedRectangle(cornerRadius:9))
            }
            Button(contextOpen ? "Hide surrounding context" : "Add surrounding context") { contextOpen.toggle() }
            if contextOpen {
                Text("The source app supplies only the selected text. Add context yourself if needed; it is not used to guess a meaning.").font(.lexiconLong(14))
                TextField("Optional surrounding passage",text:$session.context,axis:.vertical).lineLimit(2...5).textFieldStyle(.roundedBorder)
                    .onChange(of:session.context) { value in if value.count > 4096 { session.context = String(value.prefix(4096)) } }
            }
        }.padding(12).frame(maxWidth:.infinity,alignment:.leading)
            .background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
    }
    private var results: some View {
        let entries = exact
        return VStack(alignment:.leading,spacing:9) {
            Text(session.mode).font(.lexiconDisplay(23))
            Text(entries.isEmpty ? "No exact dictionary record for this selection and language. Try a shorter word or a different language." : entries.count > 1 ? "Multiple recorded entries — catalog order, not a ranking. Open an entry to choose a sense." : "Recorded dictionary equivalent — not a generated sentence.")
                .font(.lexiconLong(14)).foregroundStyle(p.accent)
            ForEach(Array(entries.prefix(limit))) { entry in
                VStack(alignment:.leading,spacing:5) {
                    Text(entry.word).font(.lexiconDisplay(23))
                    Text(entry.language + " · " + entry.partOfSpeechLabel).font(.lexiconBody(12)).foregroundStyle(p.accent)
                    if session.mode == "Definitions" {
                        if entry.definitions.isEmpty { Text("No definition recorded.") }
                        ForEach(Array(entry.definitions.enumerated()),id:\.offset) { _, definition in Text(definition).font(.lexiconLong(16)).textSelection(.enabled) }
                    } else if session.mode == "Antonyms" {
                        if entry.antonyms.isEmpty { Text("No antonyms recorded.") }
                        ForEach(Array(entry.antonyms.enumerated()), id: \.offset) { _, antonym in
                            Button(antonym) { change(antonym) }.buttonStyle(.borderless)
                        }
                    } else if session.mode == "Synonyms" {
                        if entry.synonyms.isEmpty { Text("No synonyms recorded.") }
                        ForEach(Array(entry.synonyms.enumerated()), id: \.offset) { _, synonym in
                            Button(synonym) { change(synonym) }.buttonStyle(.borderless)
                        }
                    } else if session.mode == "Explain" {
                        Text("Recorded explanation from the dictionary entry — not a generated interpretation.").font(.lexiconLong(14))
                        if entry.definitions.isEmpty { Text("No definition recorded.") }
                        ForEach(Array(entry.definitions.enumerated()),id:\.offset) { _, definition in Text(definition).font(.lexiconLong(16)).textSelection(.enabled) }
                        if !entry.examples.isEmpty {
                            Text("In use:").font(.lexiconLong(14))
                            ForEach(Array(entry.examples.enumerated()),id:\.offset) { _, example in Text(example).font(.lexiconLong(16)).textSelection(.enabled) }
                        }
                        Text(entry.etymology.isEmpty ? "No origin is recorded for this entry." : entry.etymology).font(.lexiconLong(16)).textSelection(.enabled)
                    } else if session.mode == "Examples" {
                        if entry.examples.isEmpty { Text("No examples recorded for this entry.") }
                        ForEach(Array(entry.examples.enumerated()), id: \.offset) { _, example in
                            Text(example).font(.lexiconLong(16)).textSelection(.enabled)
                            Button("Hear this example") { vm.pronounce(example, language: entry.language) }
                            Button("Copy this example") { UIPasteboard.general.string = example; status = "Example copied." }
                        }
                    } else {
                        Text(entry.phonetic.isEmpty ? "Phonetic notation not recorded." : entry.phonetic).font(.lexiconLong(16))
                        Button("Speak this word") { vm.pronounce(entry.word,language:entry.language) }
                    }
                    if !entry.definitions.isEmpty { Button("Copy first definition") { UIPasteboard.general.string = entry.definitions.first; status = "Definition copied." } }
                    Button("Read complete dictionary entry") { persist(); vm.openWord(entry) }
                    Button("Keep this word") { persist(); vm.openChild(ChildPage(kind:.wordActions,index:0), word:entry) }
                }.padding(12).frame(maxWidth:.infinity,alignment:.leading)
                    .background(p.card,in:RoundedRectangle(cornerRadius:12))
                    .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
            }
            if entries.count > limit { Button("More dictionary entries") { limit += 12 } }
        }
    }
    private func change(_ text: String) {
        let bounded = String(text.prefix(4096))
        session.truncated = bounded.count < text.count
        session.text = bounded; session.mode = ""; status = ""; limit = 12
    }
    private func persist() { vm.rememberCompanionSession(session,for:pageId) }
}

/// The paired leaves stay selectable and reflow vertically on small screens.
private struct TranslationPageArtwork: View {
    @Environment(\.colorScheme) private var scheme
    var marginalia = false

    var body: some View {
        let p = lexiconPalette(scheme)
        Canvas { context, size in
            let scale = min(size.width / 216, size.height / 128)
            let origin = CGPoint(x: (size.width - 216 * scale) / 2, y: (size.height - 128 * scale) / 2)
            let wash = Path(ellipseIn: CGRect(x: origin.x + 3 * scale, y: origin.y + 19 * scale,
                                              width: 210 * scale, height: 94 * scale))
            context.fill(wash, with: .color(p.accent.opacity(0.10)))
            let strokes: [[CGPoint]] = marginalia ? [
                [CGPoint(x: 41, y: 19), CGPoint(x: 153, y: 19), CGPoint(x: 153, y: 106), CGPoint(x: 41, y: 106), CGPoint(x: 41, y: 19)],
                [CGPoint(x: 64, y: 20), CGPoint(x: 64, y: 106)],
                [CGPoint(x: 77, y: 39), CGPoint(x: 135, y: 39)],
                [CGPoint(x: 77, y: 51), CGPoint(x: 135, y: 51)],
                [CGPoint(x: 77, y: 63), CGPoint(x: 118, y: 63)],
                [CGPoint(x: 77, y: 75), CGPoint(x: 105, y: 75)],
                [CGPoint(x: 118, y: 95), CGPoint(x: 124, y: 76), CGPoint(x: 174, y: 31), CGPoint(x: 185, y: 29), CGPoint(x: 187, y: 40), CGPoint(x: 137, y: 88), CGPoint(x: 118, y: 95)],
                [CGPoint(x: 124, y: 76), CGPoint(x: 137, y: 88)],
                [CGPoint(x: 169, y: 36), CGPoint(x: 181, y: 46)],
                [CGPoint(x: 118, y: 95), CGPoint(x: 129, y: 91)]
            ] : [
                [CGPoint(x: 16, y: 32), CGPoint(x: 42, y: 22), CGPoint(x: 78, y: 27), CGPoint(x: 107, y: 42), CGPoint(x: 136, y: 27), CGPoint(x: 172, y: 22), CGPoint(x: 200, y: 32), CGPoint(x: 200, y: 96), CGPoint(x: 169, y: 88), CGPoint(x: 136, y: 92), CGPoint(x: 107, y: 106), CGPoint(x: 78, y: 92), CGPoint(x: 45, y: 88), CGPoint(x: 16, y: 96), CGPoint(x: 16, y: 32)],
                [CGPoint(x: 107, y: 42), CGPoint(x: 107, y: 106)],
                [CGPoint(x: 27, y: 47), CGPoint(x: 47, y: 39), CGPoint(x: 72, y: 42), CGPoint(x: 94, y: 52)],
                [CGPoint(x: 27, y: 58), CGPoint(x: 47, y: 50), CGPoint(x: 72, y: 53), CGPoint(x: 94, y: 63)],
                [CGPoint(x: 27, y: 69), CGPoint(x: 47, y: 61), CGPoint(x: 72, y: 64), CGPoint(x: 94, y: 74)],
                [CGPoint(x: 120, y: 52), CGPoint(x: 144, y: 42), CGPoint(x: 169, y: 39), CGPoint(x: 189, y: 47)],
                [CGPoint(x: 120, y: 63), CGPoint(x: 144, y: 53), CGPoint(x: 169, y: 50), CGPoint(x: 189, y: 58)],
                [CGPoint(x: 120, y: 74), CGPoint(x: 144, y: 64), CGPoint(x: 169, y: 61), CGPoint(x: 189, y: 69)],
                [CGPoint(x: 164, y: 23), CGPoint(x: 164, y: 54), CGPoint(x: 171, y: 49), CGPoint(x: 178, y: 56), CGPoint(x: 178, y: 25)]
            ]
            for (index, points) in strokes.enumerated() {
                let path = Path { path in
                    path.addLines(points.map { CGPoint(x: origin.x + $0.x * scale, y: origin.y + $0.y * scale) })
                }
                let detail = index == (marginalia ? 6 : 8)
                if index == 0 || detail { context.fill(path, with: .color(p.card)) }
                if detail { context.fill(path, with: .color(p.accent.opacity(0.22))) }
                context.stroke(path, with: .color(p.accent), lineWidth: 1.5 * scale)
            }
        }
        .frame(height: 88)
        .accessibilityHidden(true)
    }
}

struct TranslationResultForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.dynamicTypeSize) private var typeSize
    let word: WordEntry
    let translation: WordTranslation
    @State private var copied = ""
    @State private var lookupDraft = ""
    @State private var lookupTerm = ""
    @State private var targetLookup = true
    @State private var matches: [WordEntry] = []

    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var sourceLanguage: String { studioLanguageName(word.language) }
    private var lookupLanguage: String { targetLookup ? translation.language : sourceLanguage }
    private var noteBody: String { bilingualNoteBody(word, translation) }

    var body: some View {
        let alternatives = translationAlternatives(translation, records: vm.translationsFor(word))
        VStack(alignment: .leading, spacing: 13) {
            TranslationPageArtwork()
            Text("A BILINGUAL FOLIO").font(.lexiconDisplay(12)).tracking(1.5).foregroundStyle(p.accent)
            if sizeClass == .regular && typeSize < .xLarge {
                HStack(alignment: .top, spacing: 8) { original; translated }
            } else {
                VStack(spacing: 8) { original; translated }
            }
            if !copied.isEmpty { Text(copied).font(.lexiconBody(13)).foregroundStyle(p.accent) }
            Text("Recorded dictionary equivalent — not a generated sentence.").font(.lexiconLong(13)).foregroundStyle(p.accent)
            if let sense = translation.sense, !sense.isEmpty {
                Text("In this sense").font(.lexiconDisplay(21))
                Text(sense).font(.lexiconLong(16)).textSelection(.enabled)
            }
            if let variant = translation.sourceLanguage, !variant.isEmpty, variant != translation.code {
                Text("Recorded language variant: " + variant).font(.lexiconLong(14))
            }
            Button {
                let note = vm.addNote(category: .wordNote, title: word.word + " — " + translation.language, body: noteBody, linkedWordIds: [word.id])
                vm.openChild(ChildPage(kind: .note, key: note.id))
            } label: {
                Label("Keep in my notebook", systemImage: "bookmark").frame(maxWidth: .infinity, minHeight: 44)
            }.buttonStyle(.borderedProminent).accessibilityIdentifier("translation-save")
            ShareLink(item: noteBody) { Label("Share both languages", systemImage: "square.and.arrow.up").frame(maxWidth: .infinity, minHeight: 44) }
                .buttonStyle(.bordered)
            Button("Copy both languages") { copy(noteBody, label: "Bilingual entry copied") }.buttonStyle(.bordered)
            Text("Other ways to say it").font(.lexiconDisplay(22))
            if alternatives.isEmpty { Text("No other equivalent in this language is recorded for this entry.").font(.lexiconLong(15)) }
            else { Text("Multiple recorded equivalents — catalog order, not a ranking. Choose a sense.").font(.lexiconLong(14)).foregroundStyle(p.accent) }
            ForEach(Array(alternatives.prefix(5)), id: \.id) { alternative in
                Button { vm.openChild(ChildPage(kind: .translation, key: alternative.id), word: word) } label: {
                    VStack(alignment: .leading, spacing: 5) {
                        Text(alternative.translated).font(.lexiconDisplay(18))
                        if let sense = alternative.sense, !sense.isEmpty { Text(sense).font(.lexiconLong(13)) }
                    }.frame(maxWidth: .infinity, alignment: .leading).padding(12)
                        .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
                }.buttonStyle(.plain)
            }
            Button("Alternatives & Nuance") {
                vm.openChild(ChildPage(kind: .translation, key: translation.id, index: 1), word: word)
            }.accessibilityIdentifier("translation-nuance")
            lookupPanel
            Button("Read the original dictionary entry") { vm.openWord(word) }.buttonStyle(.bordered)
            if !vm.wordSources(word).isEmpty {
                Button("Word sources") { vm.openChild(ChildPage(kind: .sources), word: word) }.buttonStyle(.bordered)
            }
            Button("Text Handoff") {
                vm.openChild(ChildPage(kind: .translation, key: translation.id, index: 2), word: word)
            }.buttonStyle(.bordered).accessibilityIdentifier("translation-handoff")
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear { TranslationHistoryItem.record(word: word, translation: translation) }
            .onChange(of: vm.catalogInfo) { _ in if !lookupTerm.isEmpty { find() } }
    }

    private var original: some View {
        leaf("I · ORIGINAL", language: sourceLanguage, text: word.word, phonetic: word.phonetic,
             speak: { vm.pronounce(word.word, language: word.language) },
             copyAction: { copy(word.word, label: "Original copied") })
    }
    private var translated: some View {
        leaf("II · TRANSLATION", language: translation.language, text: translation.translated, phonetic: translation.transliteration,
             speak: { vm.pronounce(translation.translated, language: translation.language) },
             copyAction: { copy(translation.translated, label: "Translation copied") })
    }
    private func leaf(_ label: String, language: String, text: String, phonetic: String,
                      speak: @escaping () -> Void, copyAction: @escaping () -> Void) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(label).font(.lexiconDisplay(12)).tracking(1.2).foregroundStyle(p.accent)
            Text(language).font(.lexiconDisplay(19))
            Rectangle().fill(p.border).frame(height: 1)
            Text(text).font(.lexiconLong(25)).textSelection(.enabled).fixedSize(horizontal: false, vertical: true)
            if !phonetic.isEmpty { Text(phonetic).font(.lexiconLong(15)).textSelection(.enabled) }
            ViewThatFits {
                HStack {
                    Button(action: speak) { Label("Speak", systemImage: "speaker.wave.2").frame(minHeight: 44) }
                    Button(action: copyAction) { Label("Copy", systemImage: "doc.on.doc").frame(minHeight: 44) }
                }
                VStack(alignment: .leading) {
                    Button("Speak", action: speak).frame(minHeight: 44)
                    Button("Copy", action: copyAction).frame(minHeight: 44)
                }
            }.buttonStyle(.borderless)
        }.padding(14).frame(maxWidth: .infinity, alignment: .leading)
            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
    }
    private var lookupPanel: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Read a little deeper").font(.lexiconDisplay(21))
            Text("Select and copy a word from either folio, then paste it below. Lookup stays in the chosen language.").font(.lexiconLong(15))
            Button("Look up in " + lookupLanguage + " · Change") {
                targetLookup.toggle(); lookupTerm = ""; matches = []
            }.buttonStyle(.bordered)
            TextField("Selected word or phrase", text: Binding(get: { lookupDraft }, set: changeLookup), axis: .vertical)
                .lineLimit(1...3).textFieldStyle(.roundedBorder)
            VStack(alignment: .leading) {
                Button("Paste") { if let text = UIPasteboard.general.string { changeLookup(text) } }
                    .frame(minHeight: 44)
                Button("Use entry") { changeLookup(targetLookup ? translation.translated : word.word) }
                    .frame(minHeight: 44)
            }.buttonStyle(.borderless)
            Button("Find dictionary entry", action: find).buttonStyle(.borderedProminent)
                .disabled(lookupDraft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            if !lookupTerm.isEmpty && matches.isEmpty { Text("No exact entry in " + lookupLanguage + ".") }
            ForEach(matches) { match in
                Button(match.word + " · " + match.partOfSpeechLabel) { vm.openWord(match) }.buttonStyle(.bordered)
            }
        }.padding(12).frame(maxWidth: .infinity, alignment: .leading)
            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
    }
    private func copy(_ text: String, label: String) { UIPasteboard.general.string = text; copied = label }
    private func changeLookup(_ value: String) { lookupDraft = String(value.prefix(256)); lookupTerm = ""; matches = [] }
    private func find() {
        lookupTerm = lookupDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        matches = lookupTerm.isEmpty ? [] : vm.translationEntries(lookupTerm, sourceName: lookupLanguage)
    }
}


struct TranslationNuanceForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let word: WordEntry
    let translation: WordTranslation
    @State private var query = ""
    @State private var chosen = ""
    @State private var knownOnly = false
    @State private var copied = false
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var groups: [TranslationSenseGroup] { translationSenseGroups(translation, records: vm.translationsFor(word)) }
    private var selected: WordTranslation? {
        groups.flatMap(\.records).first { $0.id == chosen && $0.id != translation.id }
    }
    private var filtered: [TranslationSenseGroup] {
        groups.filter { !knownOnly || !$0.sense.isEmpty }.compactMap { group in
            let rows = group.records.filter { translationMatchesQuery($0, query: query) }
            return rows.isEmpty ? nil : TranslationSenseGroup(sense: group.sense, records: rows)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TranslationPageArtwork(marginalia: true)
            Text("THE SCHOLAR'S MARGINALIA").font(.lexiconDisplay(12)).tracking(1.2).foregroundStyle(p.accent)
            Text(word.word + " · " + studioLanguageName(word.language) + " → " + translation.language).font(.lexiconDisplay(23))
            Text("Words may share a meaning without being interchangeable. Compare the exact equivalents recorded for this entry.").font(.lexiconLong(15))
            record(translation, label: "Current equivalent")
            if let selected {
                record(selected, label: "Compared equivalent")
                Text(comparisonText(selected)).font(.lexiconLong(15))
                Button("Hear compared equivalent") { vm.pronounce(selected.translated, language: selected.language) }
                Button("Clear comparison") { chosen = "" }
                Button("Translation Result") { vm.openChild(ChildPage(kind: .translation, key: selected.id), word: word) }.buttonStyle(.bordered)
            }
            TextField("Find an equivalent or sense", text: Binding(get: { query }, set: { query = String($0.prefix(256)) }))
                .textFieldStyle(.roundedBorder)
            Toggle("Only equivalents with a recorded sense", isOn: $knownOnly)
            if filtered.isEmpty { Text("No equivalents match these filters.").font(.lexiconLong(15)) }
            ForEach(filtered) { group in
                Text(group.sense.isEmpty ? "Sense not recorded" : group.sense).font(.lexiconDisplay(19))
                ForEach(group.records) { row in
                    if row.id != translation.id {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(row.translated).font(.lexiconLong(20)).textSelection(.enabled)
                            if !row.transliteration.isEmpty { Text(row.transliteration).font(.lexiconLong(15)) }
                            if let variant = row.sourceLanguage, !variant.isEmpty, variant != row.code { Text("Variant: " + variant).font(.lexiconLong(14)) }
                            Button(chosen == row.id ? "In comparison" : "Compare with current") { chosen = row.id }.disabled(chosen == row.id)
                            Button("Translation Result") { vm.openChild(ChildPage(kind: .translation, key: row.id), word: word) }
                        }.padding(12).frame(maxWidth: .infinity, alignment: .leading)
                            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
                    } else { Text("Current: " + row.translated).font(.lexiconLong(15)) }
                }
            }
            Text("Source entry meanings").font(.lexiconDisplay(21))
            if word.definitions.isEmpty { Text("No source definition is recorded.").font(.lexiconLong(15)) }
            ForEach(Array(word.definitions.enumerated()), id: \.offset) { index, meaning in
                Text("\(index + 1). " + meaning).font(.lexiconLong(16)).textSelection(.enabled)
            }
            Text("Editorial notes").font(.lexiconDisplay(21))
            Text("The library does not currently supply separate literal, natural, formal, informal, professional, conversational or cultural-register labels. A missing label is not evidence that a phrase is appropriate in every context.").font(.lexiconLong(15))
            Button("Copy comparison") {
                UIPasteboard.general.string = [translation, selected].compactMap { $0 }.map { bilingualNoteBody(word, $0) }.joined(separator: "\n\n")
                copied = true
            }.buttonStyle(.bordered)
            if copied { Text("Comparison copied.").font(.lexiconBody(13)).foregroundStyle(p.accent) }
            if !vm.wordSources(word).isEmpty {
                Button("Word sources") { vm.openChild(ChildPage(kind: .sources), word: word) }.buttonStyle(.bordered)
            }
        }.foregroundStyle(p.foreground).tint(p.primary)
    }

    private func record(_ row: WordTranslation, label: String) -> some View {
        VStack(alignment: .leading, spacing: 5) {
            Text(label.uppercased()).font(.lexiconDisplay(12)).tracking(1).foregroundStyle(p.accent)
            Text(row.translated).font(.lexiconLong(24)).textSelection(.enabled)
            if !row.transliteration.isEmpty { Text(row.transliteration).font(.lexiconLong(15)) }
            Text(row.sense.flatMap { $0.isEmpty ? nil : "Recorded sense: " + $0 } ?? "Sense not recorded").font(.lexiconLong(15))
            if let variant = row.sourceLanguage, !variant.isEmpty, variant != row.code { Text("Recorded variant: " + variant).font(.lexiconLong(14)) }
        }.padding(14).frame(maxWidth: .infinity, alignment: .leading)
            .background(p.card, in: RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.border, lineWidth: 1))
    }
    private func comparisonText(_ other: WordTranslation) -> String {
        let first = (translation.sense ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        let second = (other.sense ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        if first.isEmpty || second.isEmpty { return "At least one sense is not recorded; equivalence of meaning is not established." }
        if first == second { return "Both have the same recorded sense. Register and interchangeability are not established." }
        return "The dictionary records different sense descriptions. Read them before choosing."
    }
}


struct ShareInboxForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let route: ChildPage
    let pageId: UUID
    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment: .leading,spacing: 12) {
            if route.shareKind == nil {
                SelectedTextCompanionForm(route: route,pageId: pageId)
                Text("Bring another manuscript").font(.lexiconDisplay(21))
            } else {
                TranslationWorkshopArtwork(motif: .inbox)
                Text("THE INCOMING LETTER").font(.lexiconDisplay(12)).tracking(1.4).foregroundStyle(p.accent)
                VStack(alignment:.leading,spacing:9) {
                    Text(route.shareKind == "document" ? "A shared manuscript" : route.shareKind == "image" ? "A shared photograph" : "Attachment unavailable").font(.lexiconDisplay(24))
                    Text("The sender has shared a file, not the surrounding app or its private context. The file is not opened until you choose to read it.").font(.lexiconLong(15))
                    if route.shareKind == "document" || route.shareKind == "image" {
                        Button(route.shareKind == "document" ? "Open manuscript import" : "Open local image reader") {
                            var next = route
                            next.index = route.shareKind == "document" ? 3 : 1
                            vm.openChild(next)
                        }.buttonStyle(.borderedProminent)
                    } else { Text("This attachment type is not supported. Open a supported document or image instead.").font(.lexiconLong(15)) }
                }.padding(14).frame(maxWidth:.infinity,alignment:.leading)
                    .background(p.card,in:RoundedRectangle(cornerRadius:12))
                    .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
            }
            Button("Choose a text document") { vm.openChild(ChildPage(kind:.translationStudio,index:3)) }.buttonStyle(.bordered)
            Button("Choose an image") { vm.openChild(ChildPage(kind:.translationStudio,index:1)) }.buttonStyle(.bordered)
            if route.shareKind != nil {
                Button("Paste text instead") { vm.openChild(ChildPage(kind:.translationStudio,index:5)) }.buttonStyle(.bordered)
            }
            Text("Open In supports compatible files. A system-wide iOS text share extension is not installed. No link is fetched and no file is uploaded.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
}


struct TextHandoffForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let word: WordEntry
    let translation: WordTranslation
    @State private var status = ""

    var body: some View {
        let p = lexiconPalette(scheme)
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .returnLetter)
            Text("THE RETURNING LETTER").font(.lexiconDisplay(12)).tracking(1.4).foregroundStyle(p.accent)
            Text("Review both words before carrying the result back to your conversation or manuscript.").font(.lexiconLong(15))
            ManuscriptLeaf(heading:"I · ORIGINAL",language:word.language,text:word.word,large:false,spacious:true)
            ManuscriptLeaf(heading:"II · RECORDED EQUIVALENT",language:translation.language,text:translation.translated,large:false,spacious:true)
            if let sense = translation.sense, !sense.isEmpty {
                Text("Recorded sense").font(.lexiconDisplay(18))
                Text(sense).font(.lexiconLong(16)).textSelection(.enabled)
            }
            Text("A dictionary equivalent may have a different register or grammatical form. Check that it fits your sentence.").font(.lexiconLong(15))
            Button("Copy result") { UIPasteboard.general.string = translation.translated; status = "Result copied. Paste it where needed." }.buttonStyle(.borderedProminent)
            Button("Copy both languages") { UIPasteboard.general.string = bilingualNoteBody(word,translation); status = "Bilingual entry copied." }.buttonStyle(.bordered)
            ShareLink(item:translation.translated) { Label("Share result",systemImage:"square.and.arrow.up") }.buttonStyle(.bordered)
            Text("Switch back to your original app and paste the result. Lexora cannot directly replace text in another iOS app from this screen.").font(.lexiconLong(15))
            if !status.isEmpty { Text(status).font(.lexiconBody(13)).foregroundStyle(p.accent) }
            Button("Return to translation") { vm.navigateBack() }.buttonStyle(.bordered)
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
}

enum TranslationMotif {
    case conversation, voice, capture, review, importBook, reader, notes, archive, selection, inbox, returnLetter, writingDesk, bookshelf, boundVolume, readingWindow, proof, clarity
    case atlasCompass, languageLeaf, pairedLetters, catalogueCabinet, sealedVolume, rootHerbarium, memoryLeaf, hourglass, gardenGrowth, seasonsCalendar, waxSeal, brassKey, bellFlower, readingSpectacles, openGuide, pairedLeaves, quillInk, storyHearth, meaningBranches, originScroll, fieldNotebook

    var strokes: [[CGPoint]] {
        switch self {
        case .meaningBranches:
            return [
                [CGPoint(x: 108, y: 110), CGPoint(x: 108, y: 86), CGPoint(x: 105, y: 64), CGPoint(x: 108, y: 40), CGPoint(x: 108, y: 17)],
                [CGPoint(x: 108, y: 91), CGPoint(x: 85, y: 80), CGPoint(x: 61, y: 68), CGPoint(x: 39, y: 44)],
                [CGPoint(x: 61, y: 68), CGPoint(x: 48, y: 69), CGPoint(x: 30, y: 63)],
                [CGPoint(x: 85, y: 80), CGPoint(x: 82, y: 58), CGPoint(x: 72, y: 42)],
                [CGPoint(x: 105, y: 64), CGPoint(x: 128, y: 52), CGPoint(x: 152, y: 38), CGPoint(x: 179, y: 24)],
                [CGPoint(x: 128, y: 52), CGPoint(x: 130, y: 30), CGPoint(x: 140, y: 16)],
                [CGPoint(x: 108, y: 90), CGPoint(x: 135, y: 82), CGPoint(x: 161, y: 68), CGPoint(x: 183, y: 63)],
                [CGPoint(x: 135, y: 82), CGPoint(x: 144, y: 99), CGPoint(x: 161, y: 112)],
                [CGPoint(x: 39, y: 44), CGPoint(x: 24, y: 34), CGPoint(x: 25, y: 47), CGPoint(x: 39, y: 52), CGPoint(x: 39, y: 44)],
                [CGPoint(x: 72, y: 42), CGPoint(x: 61, y: 24), CGPoint(x: 56, y: 35), CGPoint(x: 62, y: 46), CGPoint(x: 72, y: 42)],
                [CGPoint(x: 108, y: 17), CGPoint(x: 98, y: 8), CGPoint(x: 94, y: 19), CGPoint(x: 107, y: 27), CGPoint(x: 108, y: 17)],
                [CGPoint(x: 140, y: 16), CGPoint(x: 151, y: 9), CGPoint(x: 153, y: 20), CGPoint(x: 143, y: 27), CGPoint(x: 140, y: 16)],
                [CGPoint(x: 179, y: 24), CGPoint(x: 193, y: 14), CGPoint(x: 197, y: 25), CGPoint(x: 186, y: 36), CGPoint(x: 179, y: 24)],
                [CGPoint(x: 183, y: 63), CGPoint(x: 198, y: 55), CGPoint(x: 200, y: 65), CGPoint(x: 190, y: 77), CGPoint(x: 183, y: 63)],
                [CGPoint(x: 30, y: 63), CGPoint(x: 15, y: 59), CGPoint(x: 19, y: 72), CGPoint(x: 30, y: 72), CGPoint(x: 30, y: 63)],
                [CGPoint(x: 161, y: 112), CGPoint(x: 173, y: 115), CGPoint(x: 171, y: 102), CGPoint(x: 161, y: 96), CGPoint(x: 161, y: 112)],
                [CGPoint(x: 83, y: 113), CGPoint(x: 108, y: 110), CGPoint(x: 132, y: 114)]
            ]
        case .originScroll:
            return [
                [CGPoint(x: 45, y: 23), CGPoint(x: 156, y: 23), CGPoint(x: 170, y: 30), CGPoint(x: 173, y: 44), CGPoint(x: 164, y: 52), CGPoint(x: 151, y: 52)],
                [CGPoint(x: 45, y: 23), CGPoint(x: 32, y: 29), CGPoint(x: 27, y: 40), CGPoint(x: 31, y: 51), CGPoint(x: 43, y: 55), CGPoint(x: 54, y: 47), CGPoint(x: 54, y: 33), CGPoint(x: 45, y: 23)],
                [CGPoint(x: 54, y: 40), CGPoint(x: 54, y: 93), CGPoint(x: 62, y: 105), CGPoint(x: 160, y: 105)],
                [CGPoint(x: 151, y: 52), CGPoint(x: 151, y: 93), CGPoint(x: 145, y: 100)],
                [CGPoint(x: 160, y: 105), CGPoint(x: 175, y: 104), CGPoint(x: 183, y: 94), CGPoint(x: 178, y: 83), CGPoint(x: 164, y: 80), CGPoint(x: 151, y: 88)],
                [CGPoint(x: 164, y: 80), CGPoint(x: 164, y: 94), CGPoint(x: 173, y: 96)],
                [CGPoint(x: 69, y: 42), CGPoint(x: 135, y: 42)],
                [CGPoint(x: 69, y: 50), CGPoint(x: 121, y: 50)],
                [CGPoint(x: 69, y: 61), CGPoint(x: 137, y: 61)],
                [CGPoint(x: 69, y: 69), CGPoint(x: 129, y: 69)],
                [CGPoint(x: 69, y: 80), CGPoint(x: 108, y: 80)],
                [CGPoint(x: 88, y: 93), CGPoint(x: 98, y: 86), CGPoint(x: 107, y: 93), CGPoint(x: 98, y: 99), CGPoint(x: 88, y: 93)],
                [CGPoint(x: 98, y: 86), CGPoint(x: 98, y: 82)],
                [CGPoint(x: 20, y: 115), CGPoint(x: 53, y: 115), CGPoint(x: 85, y: 116), CGPoint(x: 117, y: 115), CGPoint(x: 151, y: 116), CGPoint(x: 196, y: 115)],
                [CGPoint(x: 15, y: 95), CGPoint(x: 24, y: 87), CGPoint(x: 30, y: 95), CGPoint(x: 24, y: 102), CGPoint(x: 15, y: 95)],
                [CGPoint(x: 190, y: 38), CGPoint(x: 198, y: 30), CGPoint(x: 204, y: 38), CGPoint(x: 198, y: 45), CGPoint(x: 190, y: 38)]
            ]
        case .fieldNotebook:
            return [
                [CGPoint(x: 17, y: 100), CGPoint(x: 48, y: 88), CGPoint(x: 69, y: 91), CGPoint(x: 97, y: 81), CGPoint(x: 122, y: 83), CGPoint(x: 150, y: 72), CGPoint(x: 179, y: 80), CGPoint(x: 204, y: 70)],
                [CGPoint(x: 17, y: 108), CGPoint(x: 43, y: 102), CGPoint(x: 70, y: 105), CGPoint(x: 99, y: 95), CGPoint(x: 131, y: 98), CGPoint(x: 163, y: 86), CGPoint(x: 204, y: 83)],
                [CGPoint(x: 39, y: 87), CGPoint(x: 39, y: 39), CGPoint(x: 26, y: 54), CGPoint(x: 15, y: 76), CGPoint(x: 39, y: 69), CGPoint(x: 60, y: 76), CGPoint(x: 51, y: 53), CGPoint(x: 39, y: 39)],
                [CGPoint(x: 175, y: 80), CGPoint(x: 175, y: 26), CGPoint(x: 161, y: 43), CGPoint(x: 148, y: 65), CGPoint(x: 175, y: 57), CGPoint(x: 198, y: 65), CGPoint(x: 188, y: 43), CGPoint(x: 175, y: 26)],
                [CGPoint(x: 73, y: 43), CGPoint(x: 108, y: 36), CGPoint(x: 141, y: 43), CGPoint(x: 141, y: 91), CGPoint(x: 109, y: 86), CGPoint(x: 73, y: 92), CGPoint(x: 73, y: 43)],
                [CGPoint(x: 108, y: 36), CGPoint(x: 109, y: 86)],
                [CGPoint(x: 80, y: 51), CGPoint(x: 101, y: 46)],
                [CGPoint(x: 80, y: 59), CGPoint(x: 101, y: 54)],
                [CGPoint(x: 80, y: 68), CGPoint(x: 101, y: 63)],
                [CGPoint(x: 116, y: 46), CGPoint(x: 134, y: 51)],
                [CGPoint(x: 116, y: 55), CGPoint(x: 134, y: 60)],
                [CGPoint(x: 116, y: 64), CGPoint(x: 134, y: 69)],
                [CGPoint(x: 116, y: 73), CGPoint(x: 129, y: 77)],
                [CGPoint(x: 83, y: 97), CGPoint(x: 109, y: 91), CGPoint(x: 135, y: 96)],
                [CGPoint(x: 17, y: 115), CGPoint(x: 197, y: 115)],
                [CGPoint(x: 83, y: 19), CGPoint(x: 88, y: 13), CGPoint(x: 96, y: 13), CGPoint(x: 100, y: 19)],
                [CGPoint(x: 113, y: 19), CGPoint(x: 119, y: 12), CGPoint(x: 126, y: 12), CGPoint(x: 130, y: 19)]
            ]
        case .conversation:
            return [
                [CGPoint(x: 25, y: 28), CGPoint(x: 121, y: 28), CGPoint(x: 121, y: 78), CGPoint(x: 76, y: 78), CGPoint(x: 51, y: 95), CGPoint(x: 51, y: 78), CGPoint(x: 25, y: 78), CGPoint(x: 25, y: 28)],
                [CGPoint(x: 96, y: 48), CGPoint(x: 190, y: 48), CGPoint(x: 190, y: 97), CGPoint(x: 170, y: 97), CGPoint(x: 170, y: 111), CGPoint(x: 148, y: 97), CGPoint(x: 96, y: 97), CGPoint(x: 96, y: 48)],
                [CGPoint(x: 42, y: 43), CGPoint(x: 99, y: 43)],
                [CGPoint(x: 42, y: 55), CGPoint(x: 83, y: 55)],
                [CGPoint(x: 113, y: 63), CGPoint(x: 175, y: 63)],
                [CGPoint(x: 113, y: 75), CGPoint(x: 160, y: 75)]
            ]
        case .voice:
            return [
                [CGPoint(x: 80, y: 43), CGPoint(x: 135, y: 43), CGPoint(x: 145, y: 96), CGPoint(x: 70, y: 96), CGPoint(x: 80, y: 43)],
                [CGPoint(x: 91, y: 43), CGPoint(x: 91, y: 30), CGPoint(x: 98, y: 22), CGPoint(x: 116, y: 22), CGPoint(x: 124, y: 30), CGPoint(x: 124, y: 43)],
                [CGPoint(x: 79, y: 103), CGPoint(x: 136, y: 103)],
                [CGPoint(x: 108, y: 86), CGPoint(x: 97, y: 79), CGPoint(x: 98, y: 70), CGPoint(x: 108, y: 57), CGPoint(x: 116, y: 70), CGPoint(x: 119, y: 79), CGPoint(x: 108, y: 86)],
                [CGPoint(x: 53, y: 48), CGPoint(x: 44, y: 59), CGPoint(x: 42, y: 73), CGPoint(x: 47, y: 85)],
                [CGPoint(x: 160, y: 48), CGPoint(x: 169, y: 59), CGPoint(x: 171, y: 73), CGPoint(x: 166, y: 85)]
            ]
        case .capture:
            return [
                [CGPoint(x: 49, y: 33), CGPoint(x: 49, y: 20), CGPoint(x: 71, y: 20)],
                [CGPoint(x: 145, y: 20), CGPoint(x: 167, y: 20), CGPoint(x: 167, y: 42)],
                [CGPoint(x: 167, y: 87), CGPoint(x: 167, y: 108), CGPoint(x: 145, y: 108)],
                [CGPoint(x: 71, y: 108), CGPoint(x: 49, y: 108), CGPoint(x: 49, y: 87)],
                [CGPoint(x: 76, y: 28), CGPoint(x: 130, y: 28), CGPoint(x: 145, y: 44), CGPoint(x: 145, y: 99), CGPoint(x: 76, y: 99), CGPoint(x: 76, y: 28)],
                [CGPoint(x: 130, y: 28), CGPoint(x: 130, y: 44), CGPoint(x: 145, y: 44)],
                [CGPoint(x: 85, y: 56), CGPoint(x: 134, y: 56)],
                [CGPoint(x: 85, y: 67), CGPoint(x: 134, y: 67)],
                [CGPoint(x: 85, y: 78), CGPoint(x: 119, y: 78)]
            ]
        case .review:
            return [
                [CGPoint(x: 60, y: 23), CGPoint(x: 143, y: 23), CGPoint(x: 143, y: 105), CGPoint(x: 60, y: 105), CGPoint(x: 60, y: 23)],
                [CGPoint(x: 76, y: 43), CGPoint(x: 124, y: 43)],
                [CGPoint(x: 76, y: 56), CGPoint(x: 124, y: 56)],
                [CGPoint(x: 76, y: 69), CGPoint(x: 113, y: 69)],
                [CGPoint(x: 76, y: 82), CGPoint(x: 106, y: 82)],
                [CGPoint(x: 121, y: 77), CGPoint(x: 132, y: 90), CGPoint(x: 161, y: 59)]
            ]
        case .importBook:
            return [
                [CGPoint(x: 32, y: 82), CGPoint(x: 118, y: 82), CGPoint(x: 118, y: 102), CGPoint(x: 32, y: 102), CGPoint(x: 32, y: 82)],
                [CGPoint(x: 42, y: 61), CGPoint(x: 107, y: 61), CGPoint(x: 107, y: 82), CGPoint(x: 42, y: 82), CGPoint(x: 42, y: 61)],
                [CGPoint(x: 53, y: 43), CGPoint(x: 112, y: 43), CGPoint(x: 112, y: 61), CGPoint(x: 53, y: 61), CGPoint(x: 53, y: 43)],
                [CGPoint(x: 154, y: 25), CGPoint(x: 154, y: 76)],
                [CGPoint(x: 139, y: 62), CGPoint(x: 154, y: 77), CGPoint(x: 169, y: 62)],
                [CGPoint(x: 131, y: 94), CGPoint(x: 178, y: 94), CGPoint(x: 178, y: 80)]
            ]
        case .reader:
            return [
                [CGPoint(x: 27, y: 32), CGPoint(x: 62, y: 23), CGPoint(x: 106, y: 36), CGPoint(x: 151, y: 23), CGPoint(x: 189, y: 32), CGPoint(x: 189, y: 93), CGPoint(x: 152, y: 84), CGPoint(x: 106, y: 102), CGPoint(x: 62, y: 84), CGPoint(x: 27, y: 93), CGPoint(x: 27, y: 32)],
                [CGPoint(x: 106, y: 36), CGPoint(x: 106, y: 102)],
                [CGPoint(x: 41, y: 48), CGPoint(x: 63, y: 41), CGPoint(x: 91, y: 49)],
                [CGPoint(x: 41, y: 61), CGPoint(x: 63, y: 54), CGPoint(x: 91, y: 62)],
                [CGPoint(x: 122, y: 49), CGPoint(x: 151, y: 41), CGPoint(x: 175, y: 48)],
                [CGPoint(x: 122, y: 62), CGPoint(x: 151, y: 54), CGPoint(x: 175, y: 61)],
                [CGPoint(x: 150, y: 24), CGPoint(x: 150, y: 50), CGPoint(x: 158, y: 45), CGPoint(x: 165, y: 52), CGPoint(x: 165, y: 26)]
            ]
        case .notes:
            return [
                [CGPoint(x: 51, y: 21), CGPoint(x: 132, y: 21), CGPoint(x: 145, y: 36), CGPoint(x: 145, y: 104), CGPoint(x: 51, y: 104), CGPoint(x: 51, y: 21)],
                [CGPoint(x: 132, y: 21), CGPoint(x: 132, y: 36), CGPoint(x: 145, y: 36)],
                [CGPoint(x: 67, y: 47), CGPoint(x: 124, y: 47)],
                [CGPoint(x: 67, y: 60), CGPoint(x: 124, y: 60)],
                [CGPoint(x: 67, y: 73), CGPoint(x: 106, y: 73)],
                [CGPoint(x: 117, y: 97), CGPoint(x: 125, y: 79), CGPoint(x: 162, y: 40), CGPoint(x: 176, y: 53), CGPoint(x: 138, y: 92), CGPoint(x: 117, y: 97)],
                [CGPoint(x: 125, y: 79), CGPoint(x: 138, y: 92)]
            ]
        case .archive:
            return [
                [CGPoint(x: 47, y: 41), CGPoint(x: 166, y: 41), CGPoint(x: 166, y: 104), CGPoint(x: 47, y: 104), CGPoint(x: 47, y: 41)],
                [CGPoint(x: 41, y: 25), CGPoint(x: 172, y: 25), CGPoint(x: 172, y: 41), CGPoint(x: 41, y: 41), CGPoint(x: 41, y: 25)],
                [CGPoint(x: 67, y: 58), CGPoint(x: 146, y: 58), CGPoint(x: 146, y: 84), CGPoint(x: 67, y: 84), CGPoint(x: 67, y: 58)],
                [CGPoint(x: 93, y: 71), CGPoint(x: 120, y: 71)]
            ]
        case .selection:
            return [
                [CGPoint(x: 84, y: 21), CGPoint(x: 147, y: 21)],
                [CGPoint(x: 70, y: 39), CGPoint(x: 147, y: 39)],
                [CGPoint(x: 70, y: 57), CGPoint(x: 147, y: 57)],
                [CGPoint(x: 70, y: 75), CGPoint(x: 119, y: 75)],
                [CGPoint(x: 70, y: 93), CGPoint(x: 119, y: 93)],
                [CGPoint(x: 61, y: 34), CGPoint(x: 52, y: 34), CGPoint(x: 52, y: 80), CGPoint(x: 61, y: 80)],
                [CGPoint(x: 159, y: 34), CGPoint(x: 168, y: 34), CGPoint(x: 168, y: 62), CGPoint(x: 159, y: 62)],
                [CGPoint(x: 121, y: 78), CGPoint(x: 150, y: 78), CGPoint(x: 150, y: 102), CGPoint(x: 121, y: 102), CGPoint(x: 121, y: 78)]
            ]
        case .inbox:
            return [
                [CGPoint(x: 44, y: 54), CGPoint(x: 80, y: 38), CGPoint(x: 136, y: 38), CGPoint(x: 174, y: 54), CGPoint(x: 174, y: 101), CGPoint(x: 44, y: 101), CGPoint(x: 44, y: 54)],
                [CGPoint(x: 44, y: 54), CGPoint(x: 109, y: 82), CGPoint(x: 174, y: 54)],
                [CGPoint(x: 76, y: 58), CGPoint(x: 76, y: 24), CGPoint(x: 141, y: 24), CGPoint(x: 141, y: 58)],
                [CGPoint(x: 89, y: 37), CGPoint(x: 127, y: 37)],
                [CGPoint(x: 89, y: 47), CGPoint(x: 119, y: 47)]
            ]
        case .returnLetter:
            return [
                [CGPoint(x: 41, y: 59), CGPoint(x: 126, y: 59), CGPoint(x: 126, y: 102), CGPoint(x: 41, y: 102), CGPoint(x: 41, y: 59)],
                [CGPoint(x: 41, y: 59), CGPoint(x: 83, y: 83), CGPoint(x: 126, y: 59)],
                [CGPoint(x: 163, y: 83), CGPoint(x: 163, y: 52), CGPoint(x: 154, y: 40), CGPoint(x: 137, y: 40)],
                [CGPoint(x: 148, y: 29), CGPoint(x: 137, y: 40), CGPoint(x: 148, y: 51)]
            ]
        case .writingDesk:
            return [
                [CGPoint(x: 25, y: 89), CGPoint(x: 190, y: 89), CGPoint(x: 190, y: 98), CGPoint(x: 25, y: 98), CGPoint(x: 25, y: 89)],
                [CGPoint(x: 40, y: 98), CGPoint(x: 40, y: 113)],
                [CGPoint(x: 175, y: 98), CGPoint(x: 175, y: 113)],
                [CGPoint(x: 57, y: 62), CGPoint(x: 126, y: 62), CGPoint(x: 126, y: 89), CGPoint(x: 57, y: 89), CGPoint(x: 57, y: 62)],
                [CGPoint(x: 137, y: 69), CGPoint(x: 164, y: 69), CGPoint(x: 164, y: 89), CGPoint(x: 137, y: 89), CGPoint(x: 137, y: 69)],
                [CGPoint(x: 152, y: 69), CGPoint(x: 161, y: 44), CGPoint(x: 184, y: 25), CGPoint(x: 178, y: 46), CGPoint(x: 152, y: 69)]
            ]
        case .bookshelf:
            return [
                [CGPoint(x: 34, y: 25), CGPoint(x: 179, y: 25), CGPoint(x: 179, y: 103), CGPoint(x: 34, y: 103), CGPoint(x: 34, y: 25)],
                [CGPoint(x: 34, y: 65), CGPoint(x: 179, y: 65)],
                [CGPoint(x: 48, y: 32), CGPoint(x: 64, y: 32), CGPoint(x: 64, y: 65), CGPoint(x: 48, y: 65), CGPoint(x: 48, y: 32)],
                [CGPoint(x: 72, y: 40), CGPoint(x: 88, y: 40), CGPoint(x: 88, y: 65), CGPoint(x: 72, y: 65), CGPoint(x: 72, y: 40)],
                [CGPoint(x: 101, y: 35), CGPoint(x: 117, y: 35), CGPoint(x: 117, y: 65), CGPoint(x: 101, y: 65), CGPoint(x: 101, y: 35)],
                [CGPoint(x: 58, y: 76), CGPoint(x: 153, y: 76), CGPoint(x: 153, y: 91), CGPoint(x: 58, y: 91), CGPoint(x: 58, y: 76)]
            ]
        case .boundVolume:
            return [
                [CGPoint(x: 55, y: 24), CGPoint(x: 157, y: 24), CGPoint(x: 157, y: 103), CGPoint(x: 55, y: 103), CGPoint(x: 55, y: 24)],
                [CGPoint(x: 70, y: 24), CGPoint(x: 70, y: 103)],
                [CGPoint(x: 85, y: 43), CGPoint(x: 140, y: 43), CGPoint(x: 140, y: 77), CGPoint(x: 85, y: 77), CGPoint(x: 85, y: 43)],
                [CGPoint(x: 96, y: 55), CGPoint(x: 129, y: 55)],
                [CGPoint(x: 96, y: 65), CGPoint(x: 122, y: 65)]
            ]
        case .readingWindow:
            return [
                [CGPoint(x: 57, y: 100), CGPoint(x: 57, y: 52), CGPoint(x: 64, y: 34), CGPoint(x: 82, y: 22), CGPoint(x: 107, y: 18), CGPoint(x: 132, y: 22), CGPoint(x: 150, y: 34), CGPoint(x: 157, y: 52), CGPoint(x: 157, y: 100), CGPoint(x: 57, y: 100)],
                [CGPoint(x: 107, y: 18), CGPoint(x: 107, y: 100)],
                [CGPoint(x: 57, y: 61), CGPoint(x: 157, y: 61)],
                [CGPoint(x: 48, y: 101), CGPoint(x: 166, y: 101)],
                [CGPoint(x: 69, y: 92), CGPoint(x: 82, y: 78), CGPoint(x: 100, y: 90)],
                [CGPoint(x: 116, y: 92), CGPoint(x: 135, y: 79), CGPoint(x: 148, y: 88)]
            ]
        case .proof:
            return [
                [CGPoint(x: 50, y: 23), CGPoint(x: 142, y: 23), CGPoint(x: 142, y: 104), CGPoint(x: 50, y: 104), CGPoint(x: 50, y: 23)],
                [CGPoint(x: 65, y: 42), CGPoint(x: 121, y: 42)],
                [CGPoint(x: 65, y: 57), CGPoint(x: 102, y: 57)],
                [CGPoint(x: 65, y: 73), CGPoint(x: 116, y: 73)],
                [CGPoint(x: 65, y: 89), CGPoint(x: 103, y: 89)],
                [CGPoint(x: 118, y: 81), CGPoint(x: 133, y: 94), CGPoint(x: 166, y: 57)]
            ]
        case .atlasCompass:
            return [
                [CGPoint(x: 27, y: 37), CGPoint(x: 61, y: 24), CGPoint(x: 106, y: 36), CGPoint(x: 152, y: 24), CGPoint(x: 189, y: 37), CGPoint(x: 189, y: 96), CGPoint(x: 152, y: 83), CGPoint(x: 106, y: 95), CGPoint(x: 61, y: 83), CGPoint(x: 27, y: 96), CGPoint(x: 27, y: 37)],
                [CGPoint(x: 61, y: 24), CGPoint(x: 61, y: 83)],
                [CGPoint(x: 106, y: 36), CGPoint(x: 106, y: 95)],
                [CGPoint(x: 152, y: 24), CGPoint(x: 152, y: 83)],
                [CGPoint(x: 34, y: 71), CGPoint(x: 45, y: 58), CGPoint(x: 55, y: 61), CGPoint(x: 69, y: 47), CGPoint(x: 81, y: 52), CGPoint(x: 95, y: 42)],
                [CGPoint(x: 115, y: 71), CGPoint(x: 129, y: 58), CGPoint(x: 139, y: 63), CGPoint(x: 151, y: 48), CGPoint(x: 163, y: 52), CGPoint(x: 177, y: 40)],
                [CGPoint(x: 100, y: 16), CGPoint(x: 108, y: 3), CGPoint(x: 116, y: 16), CGPoint(x: 108, y: 30), CGPoint(x: 100, y: 16)],
                [CGPoint(x: 108, y: 3), CGPoint(x: 108, y: 30)],
                [CGPoint(x: 95, y: 16), CGPoint(x: 121, y: 16)],
                [CGPoint(x: 35, y: 86), CGPoint(x: 49, y: 78)],
                [CGPoint(x: 164, y: 78), CGPoint(x: 181, y: 87)]
            ]
        case .languageLeaf:
            return [
                [CGPoint(x: 49, y: 22), CGPoint(x: 150, y: 22), CGPoint(x: 169, y: 40), CGPoint(x: 169, y: 105), CGPoint(x: 49, y: 105), CGPoint(x: 49, y: 22)],
                [CGPoint(x: 150, y: 22), CGPoint(x: 150, y: 40), CGPoint(x: 169, y: 40)],
                [CGPoint(x: 63, y: 38), CGPoint(x: 89, y: 38)],
                [CGPoint(x: 63, y: 50), CGPoint(x: 143, y: 50)],
                [CGPoint(x: 63, y: 61), CGPoint(x: 130, y: 61)],
                [CGPoint(x: 63, y: 72), CGPoint(x: 136, y: 72)],
                [CGPoint(x: 94, y: 99), CGPoint(x: 106, y: 89), CGPoint(x: 120, y: 89), CGPoint(x: 134, y: 79), CGPoint(x: 151, y: 85)],
                [CGPoint(x: 106, y: 89), CGPoint(x: 103, y: 78), CGPoint(x: 115, y: 83), CGPoint(x: 106, y: 89)],
                [CGPoint(x: 134, y: 79), CGPoint(x: 136, y: 68), CGPoint(x: 147, y: 72), CGPoint(x: 134, y: 79)]
            ]
        case .pairedLetters:
            return [
                [CGPoint(x: 22, y: 40), CGPoint(x: 89, y: 26), CGPoint(x: 96, y: 81), CGPoint(x: 29, y: 94), CGPoint(x: 22, y: 40)],
                [CGPoint(x: 22, y: 40), CGPoint(x: 61, y: 64), CGPoint(x: 89, y: 26)],
                [CGPoint(x: 29, y: 94), CGPoint(x: 50, y: 57)],
                [CGPoint(x: 96, y: 81), CGPoint(x: 72, y: 57)],
                [CGPoint(x: 126, y: 31), CGPoint(x: 190, y: 44), CGPoint(x: 181, y: 101), CGPoint(x: 117, y: 87), CGPoint(x: 126, y: 31)],
                [CGPoint(x: 126, y: 31), CGPoint(x: 150, y: 66), CGPoint(x: 190, y: 44)],
                [CGPoint(x: 117, y: 87), CGPoint(x: 143, y: 58)],
                [CGPoint(x: 181, y: 101), CGPoint(x: 160, y: 64)],
                [CGPoint(x: 90, y: 99), CGPoint(x: 104, y: 108), CGPoint(x: 121, y: 101)],
                [CGPoint(x: 104, y: 108), CGPoint(x: 104, y: 95)],
                [CGPoint(x: 102, y: 20), CGPoint(x: 112, y: 11), CGPoint(x: 125, y: 17)]
            ]
        case .catalogueCabinet:
            return [
                [CGPoint(x: 42, y: 21), CGPoint(x: 174, y: 21), CGPoint(x: 174, y: 105), CGPoint(x: 42, y: 105), CGPoint(x: 42, y: 21)],
                [CGPoint(x: 36, y: 15), CGPoint(x: 180, y: 15), CGPoint(x: 180, y: 21), CGPoint(x: 36, y: 21), CGPoint(x: 36, y: 15)],
                [CGPoint(x: 49, y: 28), CGPoint(x: 167, y: 28), CGPoint(x: 167, y: 61), CGPoint(x: 49, y: 61), CGPoint(x: 49, y: 28)],
                [CGPoint(x: 49, y: 68), CGPoint(x: 167, y: 68), CGPoint(x: 167, y: 98), CGPoint(x: 49, y: 98), CGPoint(x: 49, y: 68)],
                [CGPoint(x: 94, y: 40), CGPoint(x: 122, y: 40), CGPoint(x: 122, y: 51), CGPoint(x: 94, y: 51), CGPoint(x: 94, y: 40)],
                [CGPoint(x: 94, y: 79), CGPoint(x: 122, y: 79), CGPoint(x: 122, y: 90), CGPoint(x: 94, y: 90), CGPoint(x: 94, y: 79)],
                [CGPoint(x: 53, y: 105), CGPoint(x: 53, y: 112)],
                [CGPoint(x: 163, y: 105), CGPoint(x: 163, y: 112)],
                [CGPoint(x: 30, y: 45), CGPoint(x: 30, y: 91), CGPoint(x: 24, y: 102)],
                [CGPoint(x: 186, y: 45), CGPoint(x: 186, y: 91), CGPoint(x: 192, y: 102)]
            ]
        case .sealedVolume:
            return [
                [CGPoint(x: 64, y: 23), CGPoint(x: 145, y: 23), CGPoint(x: 159, y: 37), CGPoint(x: 159, y: 104), CGPoint(x: 64, y: 104), CGPoint(x: 53, y: 94), CGPoint(x: 53, y: 33), CGPoint(x: 64, y: 23)],
                [CGPoint(x: 64, y: 23), CGPoint(x: 64, y: 104)],
                [CGPoint(x: 71, y: 31), CGPoint(x: 138, y: 31), CGPoint(x: 151, y: 42), CGPoint(x: 151, y: 94), CGPoint(x: 71, y: 94), CGPoint(x: 71, y: 31)],
                [CGPoint(x: 87, y: 49), CGPoint(x: 135, y: 49)],
                [CGPoint(x: 87, y: 60), CGPoint(x: 129, y: 60)],
                [CGPoint(x: 87, y: 71), CGPoint(x: 114, y: 71)],
                [CGPoint(x: 139, y: 78), CGPoint(x: 149, y: 73), CGPoint(x: 159, y: 78), CGPoint(x: 163, y: 88), CGPoint(x: 159, y: 98), CGPoint(x: 149, y: 103), CGPoint(x: 139, y: 98), CGPoint(x: 135, y: 88), CGPoint(x: 139, y: 78)],
                [CGPoint(x: 143, y: 88), CGPoint(x: 148, y: 93), CGPoint(x: 156, y: 83)],
                [CGPoint(x: 145, y: 102), CGPoint(x: 142, y: 113), CGPoint(x: 149, y: 109), CGPoint(x: 156, y: 113), CGPoint(x: 153, y: 102)]
            ]
        case .rootHerbarium:
            return [
                [CGPoint(x: 107, y: 110), CGPoint(x: 108, y: 75), CGPoint(x: 105, y: 49), CGPoint(x: 109, y: 15)],
                [CGPoint(x: 108, y: 34), CGPoint(x: 94, y: 24), CGPoint(x: 74, y: 26), CGPoint(x: 85, y: 42), CGPoint(x: 108, y: 34)],
                [CGPoint(x: 108, y: 53), CGPoint(x: 125, y: 37), CGPoint(x: 145, y: 38), CGPoint(x: 133, y: 55), CGPoint(x: 108, y: 53)],
                [CGPoint(x: 106, y: 69), CGPoint(x: 86, y: 51), CGPoint(x: 66, y: 53), CGPoint(x: 79, y: 72), CGPoint(x: 106, y: 69)],
                [CGPoint(x: 107, y: 83), CGPoint(x: 125, y: 67), CGPoint(x: 145, y: 70), CGPoint(x: 131, y: 88), CGPoint(x: 107, y: 83)],
                [CGPoint(x: 107, y: 94), CGPoint(x: 92, y: 107), CGPoint(x: 79, y: 112)],
                [CGPoint(x: 107, y: 97), CGPoint(x: 120, y: 107), CGPoint(x: 136, y: 112)],
                [CGPoint(x: 106, y: 103), CGPoint(x: 102, y: 115)],
                [CGPoint(x: 39, y: 30), CGPoint(x: 54, y: 30)],
                [CGPoint(x: 39, y: 35), CGPoint(x: 50, y: 35)],
                [CGPoint(x: 162, y: 58), CGPoint(x: 181, y: 58)],
                [CGPoint(x: 162, y: 63), CGPoint(x: 175, y: 63)]
            ]
        case .memoryLeaf:
            return [
                [CGPoint(x: 51, y: 31), CGPoint(x: 142, y: 21), CGPoint(x: 151, y: 98), CGPoint(x: 60, y: 109), CGPoint(x: 51, y: 31)],
                [CGPoint(x: 63, y: 39), CGPoint(x: 132, y: 31)],
                [CGPoint(x: 66, y: 51), CGPoint(x: 128, y: 44)],
                [CGPoint(x: 69, y: 63), CGPoint(x: 113, y: 58)],
                [CGPoint(x: 89, y: 94), CGPoint(x: 102, y: 79), CGPoint(x: 111, y: 67)],
                [CGPoint(x: 102, y: 79), CGPoint(x: 89, y: 77), CGPoint(x: 93, y: 85), CGPoint(x: 102, y: 79)],
                [CGPoint(x: 111, y: 67), CGPoint(x: 126, y: 64), CGPoint(x: 119, y: 75), CGPoint(x: 111, y: 67)],
                [CGPoint(x: 151, y: 44), CGPoint(x: 168, y: 42), CGPoint(x: 176, y: 48), CGPoint(x: 170, y: 87), CGPoint(x: 154, y: 90)],
                [CGPoint(x: 160, y: 56), CGPoint(x: 165, y: 58), CGPoint(x: 164, y: 69)]
            ]
        case .hourglass:
            return [
                [CGPoint(x: 80, y: 18), CGPoint(x: 136, y: 18), CGPoint(x: 136, y: 26), CGPoint(x: 80, y: 26), CGPoint(x: 80, y: 18)],
                [CGPoint(x: 80, y: 102), CGPoint(x: 136, y: 102), CGPoint(x: 136, y: 110), CGPoint(x: 80, y: 110), CGPoint(x: 80, y: 102)],
                [CGPoint(x: 85, y: 26), CGPoint(x: 86, y: 42), CGPoint(x: 97, y: 55), CGPoint(x: 108, y: 64), CGPoint(x: 119, y: 73), CGPoint(x: 130, y: 86), CGPoint(x: 131, y: 102)],
                [CGPoint(x: 131, y: 26), CGPoint(x: 130, y: 42), CGPoint(x: 119, y: 55), CGPoint(x: 108, y: 64), CGPoint(x: 97, y: 73), CGPoint(x: 86, y: 86), CGPoint(x: 85, y: 102)],
                [CGPoint(x: 92, y: 42), CGPoint(x: 124, y: 42)],
                [CGPoint(x: 94, y: 96), CGPoint(x: 108, y: 85), CGPoint(x: 122, y: 96)],
                [CGPoint(x: 108, y: 70), CGPoint(x: 108, y: 80)],
                [CGPoint(x: 65, y: 100), CGPoint(x: 57, y: 87), CGPoint(x: 47, y: 79), CGPoint(x: 34, y: 78)],
                [CGPoint(x: 57, y: 87), CGPoint(x: 60, y: 75), CGPoint(x: 70, y: 78), CGPoint(x: 57, y: 87)],
                [CGPoint(x: 151, y: 100), CGPoint(x: 159, y: 85), CGPoint(x: 171, y: 78), CGPoint(x: 183, y: 77)],
                [CGPoint(x: 159, y: 85), CGPoint(x: 155, y: 73), CGPoint(x: 145, y: 76), CGPoint(x: 159, y: 85)]
            ]
        case .gardenGrowth:
            return [
                [CGPoint(x: 34, y: 102), CGPoint(x: 182, y: 102)],
                [CGPoint(x: 66, y: 102), CGPoint(x: 66, y: 63)],
                [CGPoint(x: 108, y: 102), CGPoint(x: 108, y: 44)],
                [CGPoint(x: 150, y: 102), CGPoint(x: 150, y: 24)],
                [CGPoint(x: 66, y: 76), CGPoint(x: 49, y: 63), CGPoint(x: 39, y: 65), CGPoint(x: 49, y: 80), CGPoint(x: 66, y: 76)],
                [CGPoint(x: 66, y: 66), CGPoint(x: 77, y: 53), CGPoint(x: 87, y: 55), CGPoint(x: 78, y: 70), CGPoint(x: 66, y: 66)],
                [CGPoint(x: 108, y: 65), CGPoint(x: 92, y: 51), CGPoint(x: 82, y: 53), CGPoint(x: 92, y: 69), CGPoint(x: 108, y: 65)],
                [CGPoint(x: 108, y: 48), CGPoint(x: 121, y: 35), CGPoint(x: 132, y: 38), CGPoint(x: 123, y: 53), CGPoint(x: 108, y: 48)],
                [CGPoint(x: 150, y: 48), CGPoint(x: 133, y: 34), CGPoint(x: 125, y: 35), CGPoint(x: 135, y: 52), CGPoint(x: 150, y: 48)],
                [CGPoint(x: 150, y: 29), CGPoint(x: 161, y: 15), CGPoint(x: 176, y: 17), CGPoint(x: 166, y: 32), CGPoint(x: 150, y: 29)],
                [CGPoint(x: 44, y: 108), CGPoint(x: 72, y: 108)],
                [CGPoint(x: 90, y: 108), CGPoint(x: 126, y: 108)],
                [CGPoint(x: 145, y: 108), CGPoint(x: 176, y: 108)]
            ]
        case .seasonsCalendar:
            return [
                [CGPoint(x: 48, y: 25), CGPoint(x: 168, y: 25), CGPoint(x: 168, y: 104), CGPoint(x: 48, y: 104), CGPoint(x: 48, y: 25)],
                [CGPoint(x: 48, y: 43), CGPoint(x: 168, y: 43)],
                [CGPoint(x: 74, y: 17), CGPoint(x: 74, y: 34)],
                [CGPoint(x: 142, y: 17), CGPoint(x: 142, y: 34)],
                [CGPoint(x: 59, y: 53), CGPoint(x: 157, y: 53)],
                [CGPoint(x: 59, y: 69), CGPoint(x: 157, y: 69)],
                [CGPoint(x: 59, y: 85), CGPoint(x: 157, y: 85)],
                [CGPoint(x: 59, y: 101), CGPoint(x: 157, y: 101)],
                [CGPoint(x: 59, y: 53), CGPoint(x: 59, y: 101)],
                [CGPoint(x: 73, y: 53), CGPoint(x: 73, y: 101)],
                [CGPoint(x: 87, y: 53), CGPoint(x: 87, y: 101)],
                [CGPoint(x: 101, y: 53), CGPoint(x: 101, y: 101)],
                [CGPoint(x: 115, y: 53), CGPoint(x: 115, y: 101)],
                [CGPoint(x: 129, y: 53), CGPoint(x: 129, y: 101)],
                [CGPoint(x: 143, y: 53), CGPoint(x: 143, y: 101)],
                [CGPoint(x: 157, y: 53), CGPoint(x: 157, y: 101)],
                [CGPoint(x: 104, y: 72), CGPoint(x: 110, y: 79), CGPoint(x: 125, y: 60)]
            ]
        case .waxSeal:
            return [
                [CGPoint(x: 54, y: 25), CGPoint(x: 163, y: 25), CGPoint(x: 163, y: 97), CGPoint(x: 54, y: 97), CGPoint(x: 54, y: 25)],
                [CGPoint(x: 63, y: 34), CGPoint(x: 153, y: 34), CGPoint(x: 153, y: 88), CGPoint(x: 63, y: 88), CGPoint(x: 63, y: 34)],
                [CGPoint(x: 70, y: 45), CGPoint(x: 144, y: 45)],
                [CGPoint(x: 70, y: 56), CGPoint(x: 127, y: 56)],
                [CGPoint(x: 70, y: 67), CGPoint(x: 108, y: 67)],
                [CGPoint(x: 145, y: 65), CGPoint(x: 155, y: 60), CGPoint(x: 166, y: 65), CGPoint(x: 170, y: 76), CGPoint(x: 166, y: 87), CGPoint(x: 155, y: 92), CGPoint(x: 145, y: 87), CGPoint(x: 141, y: 76), CGPoint(x: 145, y: 65)],
                [CGPoint(x: 150, y: 76), CGPoint(x: 155, y: 69), CGPoint(x: 160, y: 76), CGPoint(x: 155, y: 83), CGPoint(x: 150, y: 76)],
                [CGPoint(x: 150, y: 92), CGPoint(x: 146, y: 109), CGPoint(x: 155, y: 104), CGPoint(x: 164, y: 109), CGPoint(x: 160, y: 92)]
            ]
        case .brassKey:
            return [
                [CGPoint(x: 59, y: 22), CGPoint(x: 73, y: 17), CGPoint(x: 89, y: 22), CGPoint(x: 99, y: 35), CGPoint(x: 99, y: 52), CGPoint(x: 89, y: 64), CGPoint(x: 73, y: 69), CGPoint(x: 59, y: 64), CGPoint(x: 49, y: 52), CGPoint(x: 49, y: 35), CGPoint(x: 59, y: 22)],
                [CGPoint(x: 66, y: 33), CGPoint(x: 79, y: 30), CGPoint(x: 87, y: 37), CGPoint(x: 87, y: 49), CGPoint(x: 79, y: 56), CGPoint(x: 66, y: 53), CGPoint(x: 61, y: 43), CGPoint(x: 66, y: 33)],
                [CGPoint(x: 92, y: 57), CGPoint(x: 146, y: 94), CGPoint(x: 153, y: 84), CGPoint(x: 163, y: 91), CGPoint(x: 156, y: 101), CGPoint(x: 170, y: 110), CGPoint(x: 164, y: 119), CGPoint(x: 91, y: 68)],
                [CGPoint(x: 42, y: 83), CGPoint(x: 54, y: 95), CGPoint(x: 66, y: 97)],
                [CGPoint(x: 54, y: 95), CGPoint(x: 57, y: 84), CGPoint(x: 67, y: 89), CGPoint(x: 54, y: 95)],
                [CGPoint(x: 42, y: 83), CGPoint(x: 30, y: 78), CGPoint(x: 22, y: 82)]
            ]
        case .bellFlower:
            return [
                [CGPoint(x: 108, y: 21), CGPoint(x: 108, y: 10)],
                [CGPoint(x: 95, y: 25), CGPoint(x: 121, y: 25), CGPoint(x: 132, y: 44), CGPoint(x: 137, y: 78), CGPoint(x: 145, y: 88), CGPoint(x: 71, y: 88), CGPoint(x: 79, y: 78), CGPoint(x: 84, y: 44), CGPoint(x: 95, y: 25)],
                [CGPoint(x: 77, y: 88), CGPoint(x: 77, y: 96), CGPoint(x: 139, y: 96), CGPoint(x: 139, y: 88)],
                [CGPoint(x: 98, y: 97), CGPoint(x: 100, y: 106), CGPoint(x: 108, y: 111), CGPoint(x: 116, y: 106), CGPoint(x: 118, y: 97)],
                [CGPoint(x: 66, y: 35), CGPoint(x: 59, y: 48), CGPoint(x: 59, y: 65)],
                [CGPoint(x: 48, y: 29), CGPoint(x: 38, y: 47), CGPoint(x: 38, y: 69)],
                [CGPoint(x: 150, y: 35), CGPoint(x: 157, y: 48), CGPoint(x: 157, y: 65)],
                [CGPoint(x: 168, y: 29), CGPoint(x: 178, y: 47), CGPoint(x: 178, y: 69)],
                [CGPoint(x: 44, y: 103), CGPoint(x: 53, y: 99), CGPoint(x: 65, y: 104)],
                [CGPoint(x: 151, y: 104), CGPoint(x: 163, y: 99), CGPoint(x: 172, y: 103)]
            ]
        case .readingSpectacles:
            return [
                [CGPoint(x: 25, y: 54), CGPoint(x: 39, y: 45), CGPoint(x: 65, y: 45), CGPoint(x: 84, y: 55), CGPoint(x: 88, y: 73), CGPoint(x: 78, y: 90), CGPoint(x: 57, y: 96), CGPoint(x: 37, y: 89), CGPoint(x: 25, y: 74), CGPoint(x: 25, y: 54)],
                [CGPoint(x: 128, y: 55), CGPoint(x: 147, y: 45), CGPoint(x: 173, y: 45), CGPoint(x: 187, y: 54), CGPoint(x: 187, y: 74), CGPoint(x: 175, y: 89), CGPoint(x: 155, y: 96), CGPoint(x: 138, y: 90), CGPoint(x: 128, y: 73), CGPoint(x: 128, y: 55)],
                [CGPoint(x: 88, y: 60), CGPoint(x: 98, y: 54), CGPoint(x: 118, y: 54), CGPoint(x: 128, y: 60)],
                [CGPoint(x: 25, y: 54), CGPoint(x: 11, y: 37)],
                [CGPoint(x: 187, y: 54), CGPoint(x: 202, y: 37)],
                [CGPoint(x: 36, y: 63), CGPoint(x: 45, y: 55), CGPoint(x: 61, y: 55)],
                [CGPoint(x: 139, y: 63), CGPoint(x: 147, y: 55), CGPoint(x: 164, y: 55)],
                [CGPoint(x: 72, y: 105), CGPoint(x: 108, y: 110), CGPoint(x: 144, y: 105)]
            ]
        case .openGuide:
            return [
                [CGPoint(x: 30, y: 32), CGPoint(x: 62, y: 23), CGPoint(x: 108, y: 37), CGPoint(x: 153, y: 23), CGPoint(x: 186, y: 32), CGPoint(x: 186, y: 101), CGPoint(x: 153, y: 91), CGPoint(x: 108, y: 106), CGPoint(x: 62, y: 91), CGPoint(x: 30, y: 101), CGPoint(x: 30, y: 32)],
                [CGPoint(x: 108, y: 37), CGPoint(x: 108, y: 106)],
                [CGPoint(x: 43, y: 47), CGPoint(x: 65, y: 41), CGPoint(x: 95, y: 50)],
                [CGPoint(x: 43, y: 60), CGPoint(x: 65, y: 54), CGPoint(x: 95, y: 63)],
                [CGPoint(x: 43, y: 73), CGPoint(x: 65, y: 67), CGPoint(x: 95, y: 76)],
                [CGPoint(x: 131, y: 49), CGPoint(x: 151, y: 41), CGPoint(x: 173, y: 47)],
                [CGPoint(x: 131, y: 62), CGPoint(x: 151, y: 54), CGPoint(x: 173, y: 60)],
                [CGPoint(x: 131, y: 75), CGPoint(x: 151, y: 67), CGPoint(x: 173, y: 73)],
                [CGPoint(x: 107, y: 16), CGPoint(x: 114, y: 5), CGPoint(x: 121, y: 16), CGPoint(x: 114, y: 27), CGPoint(x: 107, y: 16)]
            ]
        case .pairedLeaves:
            return [
                [CGPoint(x: 25, y: 24), CGPoint(x: 92, y: 24), CGPoint(x: 92, y: 103), CGPoint(x: 25, y: 103), CGPoint(x: 25, y: 24)],
                [CGPoint(x: 124, y: 24), CGPoint(x: 191, y: 24), CGPoint(x: 191, y: 103), CGPoint(x: 124, y: 103), CGPoint(x: 124, y: 24)],
                [CGPoint(x: 38, y: 37), CGPoint(x: 79, y: 37)],
                [CGPoint(x: 38, y: 49), CGPoint(x: 79, y: 49)],
                [CGPoint(x: 38, y: 61), CGPoint(x: 79, y: 61)],
                [CGPoint(x: 38, y: 73), CGPoint(x: 79, y: 73)],
                [CGPoint(x: 38, y: 85), CGPoint(x: 70, y: 85)],
                [CGPoint(x: 137, y: 37), CGPoint(x: 178, y: 37)],
                [CGPoint(x: 137, y: 49), CGPoint(x: 178, y: 49)],
                [CGPoint(x: 137, y: 61), CGPoint(x: 178, y: 61)],
                [CGPoint(x: 137, y: 73), CGPoint(x: 178, y: 73)],
                [CGPoint(x: 137, y: 85), CGPoint(x: 169, y: 85)],
                [CGPoint(x: 97, y: 49), CGPoint(x: 119, y: 49)],
                [CGPoint(x: 113, y: 43), CGPoint(x: 119, y: 49), CGPoint(x: 113, y: 55)],
                [CGPoint(x: 119, y: 75), CGPoint(x: 97, y: 75)],
                [CGPoint(x: 103, y: 69), CGPoint(x: 97, y: 75), CGPoint(x: 103, y: 81)]
            ]
        case .quillInk:
            return [
                [CGPoint(x: 89, y: 91), CGPoint(x: 89, y: 104), CGPoint(x: 136, y: 104), CGPoint(x: 136, y: 91), CGPoint(x: 128, y: 78), CGPoint(x: 97, y: 78), CGPoint(x: 89, y: 91)],
                [CGPoint(x: 96, y: 70), CGPoint(x: 129, y: 70), CGPoint(x: 129, y: 78), CGPoint(x: 96, y: 78), CGPoint(x: 96, y: 70)],
                [CGPoint(x: 109, y: 82), CGPoint(x: 125, y: 56), CGPoint(x: 144, y: 31), CGPoint(x: 173, y: 13), CGPoint(x: 164, y: 38), CGPoint(x: 148, y: 61), CGPoint(x: 126, y: 72), CGPoint(x: 109, y: 82)],
                [CGPoint(x: 109, y: 82), CGPoint(x: 173, y: 13)],
                [CGPoint(x: 142, y: 45), CGPoint(x: 159, y: 43)],
                [CGPoint(x: 132, y: 58), CGPoint(x: 149, y: 57)],
                [CGPoint(x: 36, y: 99), CGPoint(x: 71, y: 99)],
                [CGPoint(x: 41, y: 90), CGPoint(x: 76, y: 90)],
                [CGPoint(x: 34, y: 107), CGPoint(x: 75, y: 107)]
            ]
        case .storyHearth:
            return [
                [CGPoint(x: 46, y: 104), CGPoint(x: 46, y: 48), CGPoint(x: 108, y: 15), CGPoint(x: 170, y: 48), CGPoint(x: 170, y: 104), CGPoint(x: 46, y: 104)],
                [CGPoint(x: 37, y: 48), CGPoint(x: 108, y: 8), CGPoint(x: 179, y: 48)],
                [CGPoint(x: 65, y: 104), CGPoint(x: 65, y: 57), CGPoint(x: 92, y: 57), CGPoint(x: 92, y: 104)],
                [CGPoint(x: 124, y: 61), CGPoint(x: 151, y: 61), CGPoint(x: 151, y: 84), CGPoint(x: 124, y: 84), CGPoint(x: 124, y: 61)],
                [CGPoint(x: 137, y: 61), CGPoint(x: 137, y: 84)],
                [CGPoint(x: 124, y: 72), CGPoint(x: 151, y: 72)],
                [CGPoint(x: 139, y: 25), CGPoint(x: 139, y: 13), CGPoint(x: 152, y: 13), CGPoint(x: 152, y: 32)],
                [CGPoint(x: 49, y: 112), CGPoint(x: 168, y: 112)],
                [CGPoint(x: 31, y: 100), CGPoint(x: 31, y: 69), CGPoint(x: 19, y: 86), CGPoint(x: 31, y: 80), CGPoint(x: 41, y: 86)],
                [CGPoint(x: 186, y: 100), CGPoint(x: 186, y: 67), CGPoint(x: 173, y: 86), CGPoint(x: 186, y: 80), CGPoint(x: 199, y: 86)]
            ]
        case .clarity:
            return [
                [CGPoint(x: 45, y: 31), CGPoint(x: 171, y: 31), CGPoint(x: 171, y: 97), CGPoint(x: 45, y: 97), CGPoint(x: 45, y: 31)],
                [CGPoint(x: 62, y: 46), CGPoint(x: 153, y: 46)],
                [CGPoint(x: 62, y: 60), CGPoint(x: 133, y: 60)],
                [CGPoint(x: 62, y: 74), CGPoint(x: 111, y: 74)],
                [CGPoint(x: 62, y: 88), CGPoint(x: 85, y: 88)]
            ]
        }
    }
}

struct TranslationWorkshopArtwork: View {
    @Environment(\.colorScheme) private var scheme
    @Environment(\.quietArtwork) private var quietArtwork
    let motif: TranslationMotif

    var body: some View {
        let p = lexiconPalette(scheme)
        let strokes = motif.strokes
        Canvas { context, size in
            let scale = min(size.width / 216, size.height / 128)
            let origin = CGPoint(x: (size.width - 216 * scale) / 2, y: (size.height - 128 * scale) / 2)
            let wash = CGRect(x: origin.x + 14 * scale, y: origin.y + 23 * scale,
                              width: 188 * scale, height: 88 * scale)
            context.fill(Path(ellipseIn: wash), with: .color(p.accent.opacity(0.09)))
            for points in strokes {
                let closed = points.first == points.last
                let path = Path { path in
                    path.addLines(points.map { CGPoint(x: origin.x + $0.x * scale, y: origin.y + $0.y * scale) })
                    if closed { path.closeSubpath() }
                }
                if closed {
                    context.fill(path, with: .color(p.card))
                    context.fill(path, with: .color(p.accent.opacity(0.10)))
                }
                context.stroke(path, with: .color(p.accent), lineWidth: 1.6 * scale)
            }
        }
        .frame(height: quietArtwork ? 0 : 84)
        .opacity(quietArtwork ? 0 : 1)
        .accessibilityHidden(true)
    }
}


struct DevicePassageTranslationPage: View {
    let route: ChildPage
    var body: some View {
        #if canImport(Translation)
        if #available(iOS 18.0, *) { DevicePassageTranslationForm(route: route) }
        else { Text("Passage translation requires iOS 18 or newer. Recorded dictionary equivalents remain available.").font(.lexiconLong(16)) }
        #else
        Text("This build does not include the system Translation framework. Recorded dictionary equivalents remain available.").font(.lexiconLong(16))
        #endif
    }
}

#if canImport(Translation)
@available(iOS 18.0, *)
private struct DevicePassageTranslationForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let route: ChildPage
    @State private var draft: String
    @State private var source: String
    @State private var target: String
    @State private var result = ""
    @State private var confirmReplace = false
    @State private var message = ""
    @State private var availability: LanguageAvailability.Status?
    @State private var refresh = 0
    @State private var configuration: TranslationSession.Configuration?
    @State private var operation: Operation?
    private struct Operation {
        let id = UUID()
        let source: String
        let target: String
        let text: String
        let prepare: Bool
    }

    init(route: ChildPage) {
        self.route = route
        _draft = State(initialValue: String(route.key.prefix(4096)))
        _source = State(initialValue: route.sourceCode ?? "")
        _target = State(initialValue: route.targetCode ?? "")
    }
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var languages: [StudioLanguage] {
        var seen = Set<String>()
        return ([StudioLanguage(code: "en", name: "English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code: $0.1, name: $0.0) })
            .filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private func name(_ code: String) -> String { languages.first { $0.code == code }?.name ?? code }
    private var valid: Bool { !source.isEmpty && !target.isEmpty && source != target }
    private var manuscript: TranslationManuscript? { vm.manuscripts.first { $0.id == route.manuscriptId } }
    private var nextConversation: ConversationSession? {
        guard let speaker = route.conversationSpeaker,let count = route.conversationCount else { return nil }
        return acceptDeviceConversationTurn(vm.conversation,source:source,target:target,original:draft,
            translated:result,speaker:speaker,count:count,languages:languages)
    }
    private var canAttach: Bool {
        guard let doc = manuscript, let index = route.manuscriptLeaf, doc.sections.indices.contains(index) else { return false }
        return doc.sections[index] == draft && doc.source == source && doc.target == target &&
            (1...8192).contains(result.utf16.count)
    }
    private func attach() {
        guard canAttach, let doc = manuscript, let index = route.manuscriptLeaf else {
            message = "The original leaf or language pair has changed. Translation was not attached."; return
        }
        vm.editManuscript(doc.id) { item in
            item.translatedSections[index] = result
            var machine = item.machineTranslatedLeaves ?? []
            machine.insert(index)
            item.machineTranslatedLeaves = machine
            item.displayMode = "Facing leaves"
        }
        vm.navigateBack()
    }
    private var installed: Bool { if case .installed? = availability { return true }; return false }
    private var downloadable: Bool { if case .supported? = availability { return true }; return false }
    private var pairKey: String { source + "|" + target + "|" + String(refresh) }
    private func reset() { result = ""; message = ""; availability = nil }
    private func start(prepare: Bool) {
        guard operation == nil, valid else { return }
        message = ""; result = ""
        operation = Operation(source: source, target: target, text: draft, prepare: prepare)
        configuration = TranslationSession.Configuration(source: Locale.Language(identifier: source), target: Locale.Language(identifier: target))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TranslationWorkshopArtwork(motif: .pairedLeaves)
            Text("Machine translation uses Apple's system Translation framework. It is separate from recorded dictionary meanings.").font(.lexiconLong(15))
            Group {
                Picker("Original language", selection: $source) {
                    Text("Choose language").tag("")
                    ForEach(languages, id: \.code) { Text($0.name).tag($0.code) }
                }
                Picker("Destination language", selection: $target) {
                    Text("Choose language").tag("")
                    ForEach(languages, id: \.code) { Text($0.name).tag($0.code) }
                }
                Button("Swap languages") { let old = source; source = target; target = old; reset() }.buttonStyle(.bordered).disabled(!valid)
                TextEditor(text: $draft)
                    .font(.lexiconLong(17)).scrollContentBackground(.hidden)
                    .frame(minHeight: 160).padding(6).background(p.card, in: RoundedRectangle(cornerRadius: 10))
                    .accessibilityLabel("Original passage")
                Text("\(draft.count) / 4096 characters").font(.lexiconBody(13))
            }.disabled(operation != nil)
            LocalLanguageSuggestions(text:draft,languages:languages,enabled:operation==nil){code in source=code;reset()}
            if route.key.count > 4096 { Text("Only the first 4096 characters were brought to this desk.").font(.lexiconLong(14)) }
            Text(!valid ? "Choose two different languages." : installed ? "Installed on-device language pair is available." : downloadable ? "This pair needs language resources. Prepare it using Apple's system download prompt." : availability == nil ? "Checking system translation resources…" : "This language pair is not supported by the device translator.").font(.lexiconLong(15))
            if operation != nil {
                ProgressView()
                Button("Cancel") { operation = nil; configuration = nil; message = "Translation cancelled."; refresh += 1 }.buttonStyle(.bordered)
            } else {
                if downloadable { Button("Prepare languages") { start(prepare: true) }.buttonStyle(.borderedProminent) }
                Button("Translate on device") { start(prepare: false) }.buttonStyle(.borderedProminent)
                    .disabled(!installed || draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if valid { Button("Check availability again") { refresh += 1 } }
            }
            if !message.isEmpty { Text(message).font(.lexiconLong(14)) }
            if !result.isEmpty && operation == nil {
                Text("Machine translation · " + name(target)).font(.lexiconDisplay(22))
                Text(result).font(.lexiconLong(17)).textSelection(.enabled)
                Text("Review the meaning before sharing or attaching this translation.").font(.lexiconLong(14))
                if route.manuscriptId != nil {
                    if !canAttach { Text("To attach to the original leaf, keep its exact text and language pair. The result must fit the 8192-unit annotation limit.").font(.lexiconLong(14)) }
                    Button("Attach machine translation to original leaf") {
                        if let index = route.manuscriptLeaf, manuscript?.translatedSections[index] != nil { confirmReplace = true }
                        else { attach() }
                    }.buttonStyle(.borderedProminent).disabled(!canAttach)
                }
                if route.conversationSpeaker != nil {
                    Button("Send reviewed machine translation") {
                        if let next = nextConversation { vm.conversation = next; vm.navigateBack() }
                        else { message = "The original conversation turn has changed. Nothing was sent." }
                    }.buttonStyle(.borderedProminent).disabled(nextConversation == nil)
                    if nextConversation == nil { Text("The original draft, language pair and turn must remain unchanged to send this translation.").font(.lexiconLong(14)) }
                }
                Button("Copy translation") { UIPasteboard.general.string = result; message = "Translation copied." }.buttonStyle(.bordered)
                ShareLink(item: result).buttonStyle(.bordered)
                Button("Keep in my notebook") {
                    let note = vm.addNote(category: .personal, title: "Passage · " + name(source) + " → " + name(target),
                        body: "Original:\n" + draft + "\n\nMachine translation (Apple on-device):\n" + result)
                    TranslationHistoryItem.append(.init(wordId: note.id, original: draft, translationId: "device-passage", language: name(target), translated: result, date: Date(), source: name(source), kind: "Passage", saved: true), explicit: true)
                    vm.openChild(ChildPage(kind: .note, key: note.id))
                }.buttonStyle(.borderedProminent)
            }
        }.foregroundStyle(p.foreground).padding(.horizontal, 18)
        .onChange(of: source) { _ in reset() }
        .onChange(of: target) { _ in reset() }
        .onChange(of: draft) { value in if value.count > 4096 { draft = String(value.prefix(4096)) }; result = ""; message = "" }
        .task(id: pairKey) {
            availability = nil
            guard valid else { return }
            let status = await LanguageAvailability().status(from: Locale.Language(identifier: source), to: Locale.Language(identifier: target))
            if !Task.isCancelled { availability = status }
        }
        .translationTask(configuration) { session in
            guard let request = operation else { return }
            do {
                if request.prepare {
                    try await session.prepareTranslation()
                    if operation?.id == request.id && !Task.isCancelled { message = "Language preparation finished. Checking availability." }
                } else {
                    let status = await LanguageAvailability().status(from: Locale.Language(identifier: request.source), to: Locale.Language(identifier: request.target))
                    guard operation?.id == request.id && !Task.isCancelled else { return }
                    if case .installed = status {
                        let response = try await session.translate(request.text)
                        if operation?.id == request.id && !Task.isCancelled {
                            if response.targetText.isEmpty || response.targetText.count > 16384 { message = "No usable translation was returned." }
                            else { result = response.targetText }
                        }
                    } else { message = "Prepare this language pair before translating." }
                }
            } catch {
                if operation?.id == request.id && !Task.isCancelled { message = "The system translator could not finish this request." }
            }
            if operation?.id == request.id { operation = nil; configuration = nil; refresh += 1 }
        }
        .inlineConfirmation("Replace existing leaf translation?", isPresented: $confirmReplace, titleVisibility: .visible) {
            Button("Replace translation", role: .destructive) { confirmReplace = false;  attach() }
            Button("Cancel", role: .cancel) { confirmReplace = false; }
        } message: { Text("The existing translation will be replaced with this machine translation. The original text and reading notes will stay unchanged.") }
        .onDisappear { operation = nil; configuration = nil }
    }
}
#endif


private struct SavedCorrespondence: Codable, Identifiable {
    let id:String
    let title:String
    let savedAt:Date
    let session:ConversationSession
    var valid:Bool {
        savedAt.timeIntervalSince1970.isFinite && savedAt.timeIntervalSince1970 >= 0.001 && savedAt.timeIntervalSince1970 <= 253402300799.999 && UUID(uuidString:id) != nil && !title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty && title.utf16.count <= 160 &&
        !session.first.isEmpty && !session.second.isEmpty && session.first != session.second &&
        session.first.utf16.count <= 40 && session.second.utf16.count <= 40 && (0...1).contains(session.speaker) &&
        session.draft.utf16.count <= 4096 && session.turns.count <= conversationTurnLimit &&
        session.turns.allSatisfy { turn in
            (0...1).contains(turn.speaker) && !turn.original.isEmpty && turn.original.utf16.count <= 4096 &&
            !turn.translated.isEmpty && turn.translated.utf16.count <= 16384 && turn.sense.utf16.count <= 16384 &&
            turn.sourceLanguage.utf16.count <= 160 && turn.targetLanguage.utf16.count <= 160 &&
            turn.wordId.utf16.count <= 1024 && turn.translationId.utf16.count <= 65536
        }
    }
}
private enum CorrespondenceShelf {
    private struct Archive: Codable { let version:Int; let records:[SavedCorrespondence] }
    private static let maxBytes = 16*1024*1024
    private struct PortableRecord:Codable {
        let id:String
        let title:String
        let savedAt:Int64
        let session:ConversationSession
        init(_ item:SavedCorrespondence) {
            id=item.id;title=item.title;savedAt=Int64((item.savedAt.timeIntervalSince1970*1000).rounded());session=item.session
        }
        var record:SavedCorrespondence {
            SavedCorrespondence(id:id,title:title,savedAt:Date(timeIntervalSince1970:Double(savedAt)/1000),session:session)
        }
    }
    private struct PortableArchive:Codable {let version:Int;let records:[PortableRecord]}
    static func exportCopy(_ rows:[SavedCorrespondence])throws->Data {
        guard !rows.isEmpty,rows.count<=20,rows.allSatisfy(\.valid),Set(rows.map{$0.id.lowercased()}).count==rows.count else{throw CocoaError(.fileWriteUnknown)}
        let data=try JSONEncoder().encode(PortableArchive(version:1,records:rows.map(PortableRecord.init)))
        guard data.count<=maxBytes else{throw CocoaError(.fileWriteUnknown)}
        return data
    }
    static func readCopy(_ bytes:Data)throws->[SavedCorrespondence] {
        guard (1...maxBytes).contains(bytes.count) else{throw CocoaError(.fileReadTooLarge)}
        let archive=try JSONDecoder().decode(PortableArchive.self,from:bytes)
        let records=archive.records.map(\.record)
        guard archive.version==1,(1...20).contains(records.count),records.allSatisfy(\.valid),
            Set(records.map{$0.id.lowercased()}).count==records.count else{throw CocoaError(.fileReadCorruptFile)}
        return records
    }
    private static func file(create:Bool) throws -> URL {
        guard let base=FileManager.default.urls(for:.applicationSupportDirectory,in:.userDomainMask).first else { throw CocoaError(.fileNoSuchFile) }
        var root=base.appendingPathComponent("CorrespondenceShelf",isDirectory:true)
        if create {
            try FileManager.default.createDirectory(at:root,withIntermediateDirectories:true)
            var values=URLResourceValues()
            values.isExcludedFromBackup=true
            try root.setResourceValues(values)
        }
        return root.appendingPathComponent("archive.json")
    }
    static func load()->[SavedCorrespondence]? {
        do {
            let url=try file(create:false)
            guard FileManager.default.fileExists(atPath:url.path) else { return [] }
            let handle=try FileHandle(forReadingFrom:url)
            defer { try? handle.close() }
            guard let bytes=try handle.read(upToCount:maxBytes+1),bytes.count <= maxBytes else { return nil }
            let archive=try JSONDecoder().decode(Archive.self,from:bytes)
            guard archive.version == 1,archive.records.count <= 20,archive.records.allSatisfy(\.valid),
                Set(archive.records.map(\.id)).count == archive.records.count else { return nil }
            return archive.records
        } catch { return nil }
    }
    static func write(_ rows:[SavedCorrespondence])->Bool {
        do {
            guard load() != nil,rows.count <= 20,rows.allSatisfy(\.valid),Set(rows.map{$0.id.lowercased()}).count == rows.count else { return false }
            let bytes=try JSONEncoder().encode(Archive(version:1,records:rows))
            guard bytes.count <= maxBytes else { return false }
            try bytes.write(to:file(create:true),options:[.atomic,.completeFileProtectionUntilFirstUserAuthentication])
            return true
        } catch { return false }
    }
}

private struct CorrespondenceCopyDocument:FileDocument {
    static var readableContentTypes:[UTType]{[.json]}
    var data:Data
    init(data:Data){self.data=data}
    init(configuration:ReadConfiguration)throws{
        guard let bytes=configuration.file.regularFileContents,bytes.count<=16*1024*1024 else{throw CocoaError(.fileReadTooLarge)}
        data=bytes
    }
    func fileWrapper(configuration:WriteConfiguration)throws->FileWrapper{FileWrapper(regularFileWithContents:data)}
}
struct CorrespondenceArchive: View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var records=CorrespondenceShelf.load()
    @State private var document=CorrespondenceCopyDocument(data:Data())
    @State private var imported:[SavedCorrespondence]?
    @State private var importing=false
    @State private var exporting=false
    @State private var busy=false
    @State private var title=""
    @State private var query=""
    @State private var status=""
    @State private var pending:SavedCorrespondence?
    @State private var removing=false
    private var p:LexiconPalette { lexiconPalette(scheme) }
    var body:some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif:.archive)
            Text("LETTERS KEPT UNDER SEAL").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Keep a complete private snapshot of exchanged turns, the language direction and any unfinished letter. These snapshots are excluded from device backup and are saved only when you choose.").font(.lexiconLong(15))
            if let rows=records {
                Text("\(rows.count) of 20 volumes · 16 MiB total storage limit").font(.lexiconLong(14))
                Text("Portable backups contain the full conversation text, including unfinished drafts. They are unencrypted; choose a private destination. Restoring adds only missing snapshot IDs.").font(.lexiconLong(15))
                Button("Export correspondence archive"){
                    do{document=CorrespondenceCopyDocument(data:try CorrespondenceShelf.exportCopy(rows));exporting=true}
                    catch{status="Unable to encode this archive."}
                }.buttonStyle(.bordered).disabled(busy || rows.isEmpty)
                Button("Choose correspondence backup"){importing=true}.buttonStyle(.bordered).disabled(busy || imported != nil)
                if busy{ProgressView("Reading correspondence…")}
                if let imported {
                    let existing=Set(rows.map{$0.id.lowercased()})
                    let missing=imported.filter{!existing.contains($0.id.lowercased())}
                    Text("\(imported.count) snapshots · \(missing.count) new · \(imported.count-missing.count) existing IDs skipped.").font(.lexiconLong(15))
                    Button("Restore missing snapshots"){
                        guard let latest=CorrespondenceShelf.load() else{status="The local archive is unreadable; no data was replaced.";return}
                        let ids=Set(latest.map{$0.id.lowercased()})
                        let additions=imported.filter{!ids.contains($0.id.lowercased())}
                        let next=latest+additions
                        if CorrespondenceShelf.write(next){records=next;self.imported=nil;status="\(additions.count) snapshots restored."}
                        else{status="Unable to restore within the archive capacity."}
                    }.buttonStyle(.borderedProminent).disabled(busy || missing.isEmpty || rows.count+missing.count>20)
                    Button("Discard backup preview"){self.imported=nil}
                }
                TextField("Correspondence title",text:Binding(get:{title},set:{title=boundedEditorText($0,limit:160)})).textFieldStyle(.roundedBorder)
                Button("Keep current correspondence") {
                    let row=SavedCorrespondence(id:UUID().uuidString,title:title.trimmingCharacters(in:.whitespacesAndNewlines),savedAt:Date(),session:vm.conversation)
                    let next=[row]+rows
                    if CorrespondenceShelf.write(next) { records=next;title="";status="Correspondence kept in the archive." }
                    else { status="The snapshot could not be saved within the archive limits. No existing volume was removed." }
                }.buttonStyle(.borderedProminent).disabled(busy || title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || rows.count >= 20 || (vm.conversation.turns.isEmpty && vm.conversation.draft.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty))
                TextField("Find kept correspondence",text:Binding(get:{query},set:{query=boundedEditorText($0,limit:160)})).textFieldStyle(.roundedBorder)
                ForEach(rows.filter { query.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || $0.title.localizedCaseInsensitiveContains(query) }) { row in
                    VStack(alignment:.leading,spacing:5) {
                        Text(row.title).font(.lexiconDisplay(23))
                        Text("\(row.session.turns.count) turns · \(row.session.first) / \(row.session.second) · "+row.savedAt.formatted(date:.abbreviated,time:.shortened)).font(.lexiconLong(14))
                        Button("Read kept correspondence"){vm.openChild(ChildPage(kind:.conversation,key:row.id,index:3))}.buttonStyle(.bordered)
                        Button("Resume a copy"){removing=false;pending=row}
                        Button("Remove snapshot",role:.destructive){removing=true;pending=row}
                    }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
                        .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
                }
                if let row=pending {
                    Text(removing ? "Remove "+row.title+" from the private archive? Other notes and the current exchange remain unchanged." : "Resume "+row.title+"? This replaces the current in-memory exchange. The saved snapshot remains unchanged.").font(.lexiconLong(15))
                    Button(removing ? "Confirm removal" : "Confirm resume",role:removing ? .destructive : nil) {
                        if removing {
                            let next=rows.filter{$0.id != row.id}
                            if CorrespondenceShelf.write(next){records=next;status="Snapshot removed."}else{status="Unable to remove the snapshot."}
                            pending=nil
                        }else{vm.conversation=row.session;pending=nil;vm.navigateBack()}
                    }.buttonStyle(.borderedProminent)
                    Button("Cancel"){pending=nil}
                }
            } else { Text("The archive cannot be read. Existing stored data has not been overwritten.").font(.lexiconLong(15)) }
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
        .fileExporter(isPresented:$exporting,document:document,contentType:.json,defaultFilename:"lexora-correspondence.json"){result in
            document=CorrespondenceCopyDocument(data:Data())
            switch result{case .success:status="Correspondence backup saved.";case .failure:status="Unable to write the backup."}
        }
        .fileImporter(isPresented:$importing,allowedContentTypes:[.json,.plainText]){result in
            guard case .success(let url)=result else{return}
            busy=true;imported=nil;status=""
            DispatchQueue.global(qos:.userInitiated).async{
                let access=url.startAccessingSecurityScopedResource();defer{if access{url.stopAccessingSecurityScopedResource()}}
                let loaded=try? {()->[SavedCorrespondence] in
                    let handle=try FileHandle(forReadingFrom:url);defer{try? handle.close()}
                    var data=Data()
                    while let chunk=try handle.read(upToCount:16384),!chunk.isEmpty{
                        guard chunk.count<=16*1024*1024-data.count else{throw CocoaError(.fileReadTooLarge)}
                        data.append(chunk)
                    }
                    return try CorrespondenceShelf.readCopy(data)
                }()
                DispatchQueue.main.async{busy=false;imported=loaded;if loaded==nil{status="Invalid or unsupported correspondence backup."}}
            }
        }
    }
}


struct KeptCorrespondence:View {
    @EnvironmentObject private var vm:LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let id:String
    @State private var row:SavedCorrespondence?
    @State private var query=""
    @State private var arrangement="Facing letters"
    @State private var shown=20
    @State private var status=""
    init(id:String){
        self.id=id
        _row=State(initialValue:CorrespondenceShelf.load()?.first{$0.id==id})
    }
    private var p:LexiconPalette{lexiconPalette(scheme)}
    var body:some View{
        VStack(alignment:.leading,spacing:12){
            if let row {
                Text(row.title).font(.lexiconDisplay(26))
                Text("Read-only archive · "+row.savedAt.formatted(date:.abbreviated,time:.shortened)+" · \(row.session.turns.count) exchanged letters").font(.lexiconLong(14))
                Text("Read and search the saved exchange without replacing the current conversation. Machine translations are retained with their original label.").font(.lexiconLong(15))
                TextField("Find a passage",text:Binding(get:{query},set:{query=boundedEditorText($0,limit:160);shown=20})).textFieldStyle(.roundedBorder)
                Picker("Reading arrangement",selection:$arrangement){
                    ForEach(["Facing letters","Original only","Translation only"],id:\.self){Text($0).tag($0)}
                }.pickerStyle(.menu)
                let needle=query.trimmingCharacters(in:.whitespacesAndNewlines)
                let matches=row.session.turns.enumerated().filter{_,turn in
                    needle.isEmpty || [turn.original,turn.translated,turn.sense,turn.sourceLanguage,turn.targetLanguage].contains{$0.localizedCaseInsensitiveContains(needle)}
                }
                Text("\(matches.count) matching letters").font(.lexiconLong(14))
                ForEach(Array(matches.prefix(shown)),id:\.offset){index,turn in
                    VStack(alignment:.leading,spacing:8){
                        Text("Letter \(index+1) · Speaker \(turn.speaker+1)").font(.lexiconDisplay(16)).foregroundStyle(p.accent)
                        if arrangement != "Translation only"{
                            Text(turn.sourceLanguage).font(.lexiconBody(12)).foregroundStyle(p.accent)
                            Text(turn.original).font(.lexiconLong(19)).textSelection(.enabled)
                        }
                        if arrangement != "Original only"{
                            Text(turn.targetLanguage+(turn.machineTranslated ? " · Machine translation" : " · Recorded equivalent")).font(.lexiconBody(12)).foregroundStyle(p.accent)
                            Text(turn.translated).font(.lexiconLong(19)).textSelection(.enabled)
                            if !turn.sense.isEmpty{Text(turn.sense).font(.lexiconLong(15))}
                        }
                        Button("Copy both versions"){UIPasteboard.general.string=turn.original+"\n\n"+turn.translated;status="Letter copied."}
                        if !turn.wordId.isEmpty{
                            Button("Open recorded dictionary entry"){
                                if let entry=vm.resolveWord(turn.wordId){vm.openWord(entry)}
                                else{status="The original dictionary entry is unavailable."}
                            }
                        }
                    }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
                        .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
                }
                if matches.count>shown{Button("Read more letters"){shown+=20}.buttonStyle(.bordered)}
                if !row.session.draft.isEmpty && needle.isEmpty{
                    Text("Unfinished letter").font(.lexiconDisplay(22))
                    Text(row.session.source).foregroundStyle(p.accent)
                    Text(row.session.draft).font(.lexiconLong(19)).textSelection(.enabled)
                }
                let transcript=conversationNote(row.session.turns)
                Button("Copy exchanged transcript"){UIPasteboard.general.string=transcript;status="Complete exchanged transcript copied."}
                    .buttonStyle(.bordered).disabled(transcript.isEmpty || transcript.utf16.count>262144)
                if transcript.utf16.count>262144{Text("The exchange is too large to copy at once. Copy individual letters or export the archive.").font(.lexiconLong(14))}
                if !status.isEmpty{Text(status).font(.lexiconLong(14))}
            }else{Text("This kept correspondence is missing or unreadable.").font(.lexiconLong(16))}
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
}
