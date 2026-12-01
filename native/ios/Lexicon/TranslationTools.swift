import SwiftUI
import UIKit
import Speech
import AVFoundation
import UniformTypeIdentifiers

struct TranslationStudioForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var draft: String

    init(initialText: String) { _draft = State(initialValue: initialText) }
    @State private var submitted = ""
    @AppStorage("lexora.pair.target") private var target = ""
    @AppStorage("lexora.pair.sourceName") private var sourceName = ""

    private var matches: [(WordEntry, WordTranslation)] {
        guard !submitted.isEmpty else { return [] }
        return vm.translationEntries(submitted)
            .flatMap { entry in vm.translationsFor(entry).map { (entry, $0) } }
            .sorted { left, right in
                let a = (left.1.code == target ? 2 : 0) + (left.0.language == sourceName ? 1 : 0)
                let b = (right.1.code == target ? 2 : 0) + (right.0.language == sourceName ? 1 : 0)
                return a != b ? a > b : left.1.language < right.1.language
            }
    }

    var body: some View {
        let results = matches
        VStack(alignment: .leading, spacing: 12) {
            Button("Scan a printed word") { vm.openChild(ChildPage(kind: .translationStudio, index: 1)) }
            Button("Import a text document") { vm.openChild(ChildPage(kind: .translationStudio, index: 3)) }
            Button("Translation history") { vm.openChild(ChildPage(kind: .translationStudio, index: 4)) }
            Button("Selected Text Companion") { vm.openChild(ChildPage(kind: .translationStudio, index: 5)) }
            Button("Bring text from another app") { vm.openChild(ChildPage(kind: .translationStudio, index: 6)) }
            TextField("Source word", text: $draft)
                .textFieldStyle(.roundedBorder)
                .submitLabel(.search)
                .onSubmit(findTranslations)
                .onChange(of: draft) { _ in submitted = "" }
            ViewThatFits {
                HStack(spacing: 16) { actions }
                VStack(alignment: .leading, spacing: 12) { actions }
            }
            if !submitted.isEmpty {
                Text(results.isEmpty ? "No offline translation is available for this word." : "Choose a destination language")
                    .font(.lexiconLong(15))
            }
            ForEach(Array(results.enumerated()), id: \.offset) { _, pair in
                Button {
                    vm.openChild(ChildPage(kind: .translation, key: pair.1.id), word: pair.0)
                } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(pair.1.language).font(.lexiconDisplay(18))
                        Text(pair.0.language + " · " + pair.0.partOfSpeech.displayValue)
                            .font(.lexiconBody(12))
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .buttonStyle(.bordered)
            }
        }
    }

    @ViewBuilder private var actions: some View {
        Button("Paste") {
            if let text = UIPasteboard.general.string { draft = text }
        }
        Button("Clear") { draft = ""; submitted = "" }
            .disabled(draft.isEmpty)
        Button("Find translations", action: findTranslations)
            .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
    }

    private func findTranslations() {
        submitted = draft.trimmingCharacters(in: .whitespacesAndNewlines)
    }
}

struct ConversationTranslatorForm: View {
    let voice: Bool
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var code = ""
    @State private var reverse = false
    @State private var draft = ""
    @State private var turns: [Turn] = []
    @State private var missing = false

    private struct Turn: Identifiable {
        let id = UUID()
        let source: String
        let original: String
        let target: String
        let translation: String
    }

    private static let languages: [WordTranslation] = {
        let candidates = LexiconData.dictionary.flatMap { LexiconData.translationsFor($0) }
        var seen = Set<String>()
        return candidates.filter { seen.insert($0.code).inserted }.sorted { $0.language < $1.language }
    }()

    var body: some View {
        if let partner = Self.languages.first(where: { $0.code == code }) ?? Self.languages.first {
            let source = reverse ? partner.language : "English"
            let target = reverse ? "English" : partner.language
            VStack(alignment: .leading, spacing: 12) {
                Menu("Partner language: " + partner.language) {
                    ForEach(Self.languages, id: \.code) { item in
                        Button(item.language) { code = item.code; missing = false }
                    }
                }
                Button(source + " → " + target + " · Swap") { reverse.toggle(); missing = false }
                TextField("Word in " + source, text: $draft)
                    .textFieldStyle(.roundedBorder)
                    .onChange(of: draft) { _ in missing = false }
                Button("Translate turn") { translate(partner, source: source, target: target) }
                    .buttonStyle(.borderedProminent)
                    .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if voice {
                    InterpreterMicrophoneView(language: reverse ? partner.code : "en") { draft = $0 }
                } else {
                    Button("Open Live Voice Interpreter") {
                        vm.openChild(ChildPage(kind: .conversation, index: 1))
                    }
                }
                if missing { Text("No offline match for this word and language pair.").font(.lexiconLong(15)) }
                if !turns.isEmpty { Text("Conversation").font(.lexiconDisplay(20)) }
                ForEach(Array(turns.reversed())) { turn in
                    VStack(alignment: .leading, spacing: 6) {
                        Text(turn.source + " · " + turn.original).font(.lexiconBody(13))
                        Text(turn.translation).font(.lexiconLong(17)).textSelection(.enabled)
                        Button("Speak in " + turn.target) { vm.pronounce(turn.translation, language: turn.target) }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(lexiconPalette(scheme).card, in: RoundedRectangle(cornerRadius: 14))
                }
            }
        } else {
            Text("No conversation languages are installed.")
        }
    }

    private func translate(_ partner: WordTranslation, source: String, target: String) {
        let input = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !input.isEmpty else { return }
        let candidates = reverse ? LexiconData.dictionary : vm.translationEntries(input)
        let answers = candidates.filter {
            $0.language.components(separatedBy: " (").first?.caseInsensitiveCompare("English") == .orderedSame
        }.flatMap { entry in
            vm.translationsFor(entry).filter {
                $0.code == partner.code && (!reverse || $0.translated.caseInsensitiveCompare(input) == .orderedSame)
            }.map { reverse ? entry.word : $0.translated }
        }
        var seen = Set<String>()
        let distinct = answers.filter { seen.insert($0).inserted }
        guard !distinct.isEmpty else { missing = true; return }
        turns.append(Turn(source: source, original: input, target: target, translation: distinct.joined(separator: " / ")))
        draft = ""
        missing = false
        reverse.toggle()
    }
}

private struct InterpreterMicrophoneView: View {
    let language: String
    let onTranscript: (String) -> Void
    @StateObject private var microphone = InterpreterMicrophone()

    var body: some View {
        Button(microphone.active ? "Stop listening" : "Start microphone") {
            if microphone.active { microphone.finish() }
            else { microphone.start(language: language, onTranscript: onTranscript) }
        }
        .buttonStyle(.bordered)
        if !microphone.status.isEmpty { Text(microphone.status).font(.lexiconBody(13)) }
        Color.clear.frame(height: 0)
            .onDisappear { microphone.stop() }
            .onChange(of: language) { _ in microphone.stop() }
    }
}

@MainActor
private final class InterpreterMicrophone: ObservableObject {
    @Published private(set) var active = false
    @Published private(set) var status = ""
    private let engine = AVAudioEngine()
    private var task: SFSpeechRecognitionTask?
    private var request: SFSpeechAudioBufferRecognitionRequest?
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
        SFSpeechRecognizer.requestAuthorization { permission in
            Task { @MainActor in
                guard token == self.attempt else { return }
                guard permission == .authorized else {
                    self.status = "Allow speech recognition to transcribe speech."
                    return
                }
                AVAudioSession.sharedInstance().requestRecordPermission { granted in
                    Task { @MainActor in
                        guard token == self.attempt else { return }
                        guard granted else {
                            self.status = "Allow microphone access to transcribe speech."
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
                stop()
                status = "No microphone input is available."
                return
            }
            let request = SFSpeechAudioBufferRecognitionRequest()
            request.requiresOnDeviceRecognition = true
            request.shouldReportPartialResults = true
            self.request = request
            node.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in request.append(buffer) }
            hasTap = true
            try engine.start()
            active = true
            status = "Listening offline…"
            task = recognizer.recognitionTask(with: request) { result, error in
                Task { @MainActor in
                    guard token == self.attempt else { return }
                    if let result { onTranscript(result.bestTranscription.formattedString) }
                    if result?.isFinal == true || error != nil {
                        self.stop()
                        if result == nil { self.status = "Speech could not be recognized offline." }
                    }
                }
            }
        } catch {
            stop()
            status = "Could not start microphone recording."
        }
    }

    func finish() {
        engine.stop()
        request?.endAudio()
        status = "Finishing transcription…"
    }

    func stop() {
        attempt = UUID()
        engine.stop()
        if hasTap { engine.inputNode.removeTap(onBus: 0); hasTap = false }
        request?.endAudio()
        task?.cancel()
        task = nil
        if audioActive {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
        audioActive = false
        request = nil
        active = false
        status = ""
    }
}

struct ScanTranslationForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let page: ChildPage
    @State private var corrected: String

    init(page: ChildPage) {
        self.page = page
        _corrected = State(initialValue: page.key)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if page.index == 1 {
                Text("Photograph a printed word or choose a photo. Recognition works on this device.")
                    .font(.lexiconLong(15))
                LexiconSearchInputButtons(iconSize: 23, tint: lexiconPalette(scheme).foreground,
                                          includeVoice: false, targetSize: 44) { word in
                    vm.openChild(ChildPage(kind: .translationStudio, key: word, index: 2))
                }
            } else {
                TextField("Recognized word", text: $corrected)
                    .textFieldStyle(.roundedBorder)
                Button("Use in Translation Studio") {
                    vm.openChild(ChildPage(kind: .translationStudio,
                                          key: corrected.trimmingCharacters(in: .whitespacesAndNewlines)))
                }
                .buttonStyle(.borderedProminent)
                .disabled(corrected.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
        }
    }
}

struct DocumentTranslationForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var choosing = false
    @State private var name = ""
    @State private var pages: [String] = []
    @State private var page = 0
    @State private var reading = false
    @State private var failure = ""
    @State private var selected = ""
    @State private var lookedUp = ""

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if reading, pages.indices.contains(page) {
                Text("Bilingual Document Reader").font(.lexiconDisplay(23))
                Text("\(name) · \(page + 1) of \(pages.count)").font(.lexiconBody(13))
                Text(pages[page]).font(.lexiconLong(17)).textSelection(.enabled)
                ViewThatFits {
                    HStack { readingControls }
                    VStack(alignment: .leading) { readingControls }
                }
                TextField("Look up a word", text: $selected)
                    .textFieldStyle(.roundedBorder)
                    .onChange(of: selected) { _ in lookedUp = "" }
                Button("Paste selected word") { selected = UIPasteboard.general.string ?? selected }
                Button("Find word translations") { lookedUp = selected.trimmingCharacters(in: .whitespacesAndNewlines) }
                    .buttonStyle(.bordered)
                    .disabled(selected.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if !lookedUp.isEmpty {
                    let results = vm.translationEntries(lookedUp).flatMap { vm.translationsFor($0) }
                    if results.isEmpty { Text("No offline word translations found.") }
                    ForEach(Array(results.enumerated()), id: \.offset) { _, match in
                        Text(match.language + ": " + match.translated).textSelection(.enabled)
                    }
                }
            } else {
                Text("UTF-8 plain text · up to 256 KB. The reader shows the source and offline word translations.")
                    .font(.lexiconLong(15))
                Button("Choose text file") { choosing = true }.buttonStyle(.borderedProminent)
                if !failure.isEmpty { Text(failure).font(.lexiconBody(13)) }
                if !pages.isEmpty {
                    Text("\(name) · \(pages.count) reading sections")
                    Button("Open Bilingual Document Reader") { reading = true }
                }
            }
        }
        .fileImporter(isPresented: $choosing, allowedContentTypes: [.plainText], onCompletion: loadDocument)
    }

    @ViewBuilder private var readingControls: some View {
        Button("Previous") { page -= 1 }.disabled(page == 0)
        Button("Next") { page += 1 }.disabled(page + 1 >= pages.count)
        Button("Document info") { reading = false }
    }

    private func loadDocument(_ result: Result<URL, Error>) {
        failure = ""
        do {
            let url = try result.get()
            let accessed = url.startAccessingSecurityScopedResource()
            defer { if accessed { url.stopAccessingSecurityScopedResource() } }
            let handle = try FileHandle(forReadingFrom: url)
            defer { try? handle.close() }
            let data = try handle.read(upToCount: 262_145) ?? Data()
            guard data.count <= 262_144,
                  let text = String(data: data, encoding: .utf8),
                  !text.contains("\u{0}") else { throw CocoaError(.fileReadCorruptFile) }
            let sections = text.components(separatedBy: .newlines).flatMap { line -> [String] in
                var remainder = line[...]
                var sections: [String] = []
                while !remainder.isEmpty {
                    sections.append(String(remainder.prefix(1800)))
                    remainder = remainder.dropFirst(1800)
                }
                return sections
            }.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
            guard !sections.isEmpty else { throw CocoaError(.fileReadCorruptFile) }
            name = url.lastPathComponent
            pages = sections
            page = 0
            reading = false
        } catch {
            failure = "Choose a readable UTF-8 text file up to 256 KB."
        }
    }
}

struct TranslationHistoryItem: Codable, Identifiable {
    let wordId: String
    let original: String
    let translationId: String
    let language: String
    let translated: String
    let date: Date
    var id: String { wordId + " · " + translationId }

    private static let storageKey = "lexora.translation-history"

    static func load() -> [Self] {
        guard let data = UserDefaults.standard.data(forKey: storageKey),
              let items = try? JSONDecoder().decode([Self].self, from: data) else { return [] }
        return Array(items.prefix(100))
    }

    static func save(_ items: [Self]) {
        if let data = try? JSONEncoder().encode(items) {
            UserDefaults.standard.set(data, forKey: storageKey)
        }
    }

    static func record(word: WordEntry, translation: WordTranslation) {
        let item = Self(wordId: word.id, original: word.word, translationId: translation.id,
                        language: translation.language, translated: translation.translated, date: Date())
        save(Array(([item] + load().filter { $0.id != item.id }).prefix(100)))
    }
}

struct TranslationHistoryForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var history = TranslationHistoryItem.load()
    @State private var query = ""

    var body: some View {
        let filter = query.trimmingCharacters(in: .whitespacesAndNewlines)
        let items = history.filter { entry in
            filter.isEmpty || [entry.original, entry.translated, entry.language].contains { $0.localizedCaseInsensitiveContains(filter) }
        }
        let days = Dictionary(grouping: items) { Calendar.current.startOfDay(for: $0.date) }
        VStack(alignment: .leading, spacing: 12) {
            TextField("Search translations", text: $query).textFieldStyle(.roundedBorder)
            if items.isEmpty { Text(history.isEmpty ? "No translations yet." : "No matching translations.") }
            ForEach(days.keys.sorted(by: >), id: \.self) { day in
                Text(day, style: .date).font(.lexiconDisplay(18))
                ForEach(days[day] ?? []) { entry in
                    Text(entry.original + " → " + entry.translated + " · " + entry.language).textSelection(.enabled)
                    ViewThatFits {
                        HStack { actions(entry) }
                        VStack(alignment: .leading) { actions(entry) }
                    }
                }
            }
        }
        .onAppear { history = TranslationHistoryItem.load() }
    }

    @ViewBuilder private func actions(_ entry: TranslationHistoryItem) -> some View {
        Button("Open") {
            if let word = vm.resolveWord(entry.wordId) {
                vm.openChild(ChildPage(kind: .translation, key: entry.translationId), word: word)
            }
        }
        Button("Remove from history") {
            history.removeAll { $0.id == entry.id }
            TranslationHistoryItem.save(history)
        }
    }
}

struct SelectedTextCompanionForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @State private var selection: String
    @State private var lookup = false

    let shared: Bool

    init(initialText: String, shared: Bool = false) {
        self.shared = shared
        _selection = State(initialValue: initialText)
    }

    var body: some View {
        let term = selection.trimmingCharacters(in: .whitespacesAndNewlines)
        VStack(alignment: .leading, spacing: 12) {
            TextField(shared ? "Shared text or link" : "Selected text", text: $selection, axis: .vertical)
                .lineLimit(2...8)
                .textFieldStyle(.roundedBorder)
                .onChange(of: selection) { value in
                    if value.count > 4096 { selection = String(value.prefix(4096)) }
                    lookup = false
                }
            Button("Paste selection") {
                if let text = UIPasteboard.general.string { selection = String(text.prefix(4096)) }
            }
            Button("Find word translations") {
                vm.openChild(ChildPage(kind: .translationStudio, key: term))
            }.buttonStyle(.borderedProminent).disabled(term.isEmpty)
            Button("Definitions and synonyms") { lookup = true }.disabled(term.isEmpty)
            if lookup {
                let matches = vm.translationEntries(term)
                if matches.isEmpty { Text("No exact offline dictionary entry for this selection.") }
                ForEach(matches, id: \.id) { entry in
                    Text(entry.word + " · " + entry.language).font(.lexiconDisplay(18))
                    ForEach(Array(entry.definitions.enumerated()), id: \.offset) { _, definition in
                        Text(definition).font(.lexiconLong(16))
                    }
                    if !entry.synonyms.isEmpty { Text("Synonyms: " + entry.synonyms.joined(separator: ", ")) }
                    Button("Pronounce") { vm.pronounce(entry.word, language: entry.language) }
                }
            }
            Button("Save selection as a note") {
                vm.addNote(category: .wordNote, title: String(term.prefix(72)), body: term)
                if let note = vm.notes.first { vm.openChild(ChildPage(kind: .note, key: note.id)) }
            }.disabled(term.isEmpty)
        }
    }
}
