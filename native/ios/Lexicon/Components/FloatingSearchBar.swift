//
//  FloatingSearchBar.swift
//  Lexicon
//

import SwiftUI
import UIKit
import Vision
import Speech
import AVFoundation
import ImageIO

struct FloatingSearchBar: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme

    var placeholder: String = "Search for a word..."
    var sceneIntegrated: Bool = false
    var referencePageWidth: CGFloat? = nil

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    private var isDark: Bool { scheme == .dark }
    private var integrated: Bool { isDark && sceneIntegrated }
    private var referenceHeight: CGFloat { (referencePageWidth ?? 0) * 60 / 591 }
    private var iconSize: CGFloat { referencePageWidth.map { min(23, max(14, $0 * 21 / 591)) } ?? 15 }
    private var verticalPadding: CGFloat {
        referencePageWidth.map { min(14, max(7, $0 * 12 / 591)) } ?? (integrated ? 11 : 9)
    }

    private var iconColor: Color {
        integrated ? Color(hex: "D0AD75") : (isDark ? LexiconColors.accentDark : LexiconColors.highlight)
    }

    private var textColor: Color {
        isDark ? LexiconColors.mutedForegroundDark : LexiconColors.highlight.opacity(0.85)
    }

    private var pillBorder: Color {
        isDark && sceneIntegrated ? Color(hex: "B6A486").opacity(0.19)
            : (isDark ? LexiconColors.goldBorderDark : LexiconColors.foreground.opacity(0.08))
    }

    var body: some View {
        HStack(spacing: 9) {
            Button {
                UIImpactFeedbackGenerator(style: .light).impactOccurred()
                vm.openSearch()
            } label: {
                HStack(spacing: 9) {
                Image(systemName: "magnifyingglass")
                    .font(.system(size: iconSize, weight: .regular))
                    .foregroundStyle(iconColor)
                    .lexiconDecorative()

                Text(placeholder)
                    .font(.lexiconBody(integrated && !dynamicTypeSize.isAccessibilitySize ? 11.5 : 13))
                    .foregroundStyle(textColor)
                    .lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)

                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(LexiconAccessibilityLabels.openSearch))
            .accessibilityHint(Text("Opens dictionary search"))

            LexiconSearchInputButtons(iconSize: iconSize, tint: iconColor) { text in
                vm.discoveryDraft = text
                vm.openSearch()
            }
        }
            .padding(.horizontal, 15)
            .padding(.vertical, verticalPadding)
            .frame(minHeight: referenceHeight)
            .background {
                if integrated {
                    LinearGradient(colors: [
                        Color(hex: "0D171F"),
                        Color(hex: "0B151D")
                    ], startPoint: .top, endPoint: .bottom)
                } else {
                    lexiconPalette(scheme).searchPill
                }
            }
            .clipShape(Capsule())
            .overlay(Capsule().stroke(pillBorder, lineWidth: 1))
            .shadow(
                color: isDark ? .clear : LexiconColors.foreground.opacity(0.10),
                radius: 7,
                x: 0,
                y: 3
            )
            .contentShape(Capsule())
    }
}


// The same native input actions are used by Home, Search Discovery, and
// the legacy search modal. Captured words remain editable before lookup.
@MainActor
struct LexiconSearchInputButtons: View {
    let iconSize: CGFloat
    let tint: Color
    var includeCamera = true
    var includeVoice = true
    var cameraFirst = true
    var targetSize: CGFloat? = nil
    let onText: (String) -> Void
    @EnvironmentObject private var vm: LexiconViewModel

    var body: some View {
        HStack(spacing: 9) {
            if includeCamera && cameraFirst { cameraButton }
            if includeVoice { microphoneButton }
            if includeCamera && !cameraFirst { cameraButton }
        }
    }
    private var cameraButton: some View {
        Button {
            vm.openChild(ChildPage(kind: .translationStudio, index: 1))
        } label: {
            Image(systemName: "camera").font(.system(size: iconSize, weight: .regular))
                .foregroundStyle(tint).frame(width: targetSize, height: targetSize).contentShape(Rectangle())
        }.buttonStyle(.plain).accessibilityLabel("Scan a printed word")
    }
    private var microphoneButton: some View {
        Button {
            vm.openChild(ChildPage(kind: .translationStudio, index: 11))
        } label: {
            Image(systemName: "mic").font(.system(size: iconSize, weight: .regular))
                .foregroundStyle(tint).frame(width: targetSize, height: targetSize).contentShape(Rectangle())
        }.buttonStyle(.plain).accessibilityLabel("On-device voice search")
    }
}

enum LexiconPhotoSource: String, Identifiable {
    case camera, library
    var id: String { rawValue }
    var pickerType: UIImagePickerController.SourceType { self == .camera ? .camera : .photoLibrary }
}

struct LexiconPhotoPicker: UIViewControllerRepresentable {
    let source: LexiconPhotoSource
    let onImage: (UIImage) -> Void
    let onCancel: () -> Void

    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = source.pickerType
        picker.delegate = context.coordinator
        picker.allowsEditing = false
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let parent: LexiconPhotoPicker
        init(parent: LexiconPhotoPicker) { self.parent = parent }
        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { parent.onCancel() }
        func imagePickerController(_ picker: UIImagePickerController,
                                   didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            guard let image = info[.originalImage] as? UIImage else { parent.onCancel(); return }
            parent.onImage(image)
        }
    }
}

@MainActor
struct VoiceSearchForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @StateObject private var speech = LexiconLocalSpeech()
    @State private var draft = ""
    @State private var language = Locale.current.identifier
    @State private var notice = ""
    private var languages: [StudioLanguage] {
        let all = [StudioLanguage(code: Locale.current.identifier, name: Locale.current.localizedString(forIdentifier: Locale.current.identifier) ?? "Device language"), StudioLanguage(code: "en", name: "English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code: $0.1, name: $0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Speak a word or phrase").font(.lexiconDisplay(25))
            Text("Audio is processed only by your device’s offline recognizer. Availability depends on installed speech languages.").font(.lexiconLong(15))
            Picker("Speech language", selection: $language) {
                ForEach(languages, id: \.code) { Text($0.name).tag($0.code) }
            }.disabled(speech.listening || speech.preparing)
            if speech.listening {
                Text(speech.finishing ? "Preparing recognised words…" : "Listening…").accessibilityAddTraits(.updatesFrequently)
                Button("Finish listening") { speech.finish() }.buttonStyle(.bordered).disabled(speech.finishing)
                Button("Cancel recording") { speech.cancel(); notice = "Recording cancelled." }
            } else {
                Button(speech.preparing ? "Waiting for permission…" : "Start listening") {
                    notice = ""
                    speech.start(locale: Locale(identifier: language)) { text in
                        draft = boundedEditorText(text, limit: 512)
                        notice = "Review the recognised words before searching."
                    }
                }.buttonStyle(.borderedProminent).disabled(speech.preparing)
            }
            TextField("Reviewed search text", text: $draft, axis: .vertical)
                .textFieldStyle(.roundedBorder).lineLimit(2...5)
                .onChange(of: draft) { value in if value.utf16.count > 512 { draft = boundedEditorText(value, limit: 512) } }
                .disabled(speech.listening || speech.preparing)
            if let error = speech.errorMessage { Text(error).font(.lexiconLong(15)) }
            if !notice.isEmpty { Text(notice).font(.lexiconLong(15)) }
            Button("Use text in dictionary search") {
                vm.discoveryDraft = draft.trimmingCharacters(in: .whitespacesAndNewlines)
                vm.openSearch()
            }.buttonStyle(.borderedProminent)
                .disabled(draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || speech.listening || speech.preparing)
        }
        .onDisappear { speech.cancel() }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didEnterBackgroundNotification)) { _ in speech.cancel() }
    }
}

/// Speech never falls back to a remote recognizer. Audio is held only for
/// the current recognition request, and is discarded on cancel/background.
@MainActor
private final class LexiconLocalSpeech: ObservableObject {
    @Published var listening = false
    @Published var preparing = false
    @Published var finishing = false
    @Published var errorMessage: String?
    private let audio = AVAudioEngine()
    private var recognition: SFSpeechRecognitionTask?
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var recognizer: SFSpeechRecognizer?
    private var tapped = false
    private var sessionActive = false
    private var generation = UUID()
    private var latest = ""
    private var deliver: ((String) -> Void)?

    func start(locale: Locale = .current, onText: @escaping (String) -> Void) {
        cancel()
        errorMessage = nil
        let token = UUID()
        generation = token
        guard let local = SFSpeechRecognizer(locale: locale), local.supportsOnDeviceRecognition else {
            errorMessage = "Offline speech recognition is unavailable for this device language. You can still type your search."
            return
        }
        preparing = true
        SFSpeechRecognizer.requestAuthorization { status in
            Task { @MainActor in
                guard self.generation == token else { return }
                guard status == .authorized else {
                    self.preparing = false
                    self.errorMessage = "Speech recognition permission was not granted."
                    return
                }
                AVAudioSession.sharedInstance().requestRecordPermission { allowed in
                    Task { @MainActor in
                        guard self.generation == token else { return }
                        guard allowed else { self.preparing = false; self.errorMessage = "Microphone permission was not granted."; return }
                        self.begin(local, token: token, onText: onText)
                    }
                }
            }
        }
    }

    private func begin(_ local: SFSpeechRecognizer, token: UUID, onText: @escaping (String) -> Void) {
        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.record, mode: .measurement)
            try session.setActive(true)
            sessionActive = true
            recognizer = local
            deliver = onText
            latest = ""
            let bufferRequest = SFSpeechAudioBufferRecognitionRequest()
            bufferRequest.requiresOnDeviceRecognition = true
            bufferRequest.shouldReportPartialResults = true
            request = bufferRequest
            let input = audio.inputNode
            let format = input.outputFormat(forBus: 0)
            guard format.sampleRate > 0, format.channelCount > 0 else {
                cancel()
                errorMessage = "No microphone input is available."
                return
            }
            input.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in
                bufferRequest.append(buffer)
            }
            tapped = true
            recognition = local.recognitionTask(with: bufferRequest) { result, error in
                Task { @MainActor in
                    guard self.generation == token else { return }
                    if let result { self.latest = result.bestTranscription.formattedString }
                    if result?.isFinal == true || error != nil { self.complete() }
                }
            }
            audio.prepare()
            try audio.start()
            preparing = false
            listening = true
            Task { @MainActor in
                try? await Task.sleep(nanoseconds: 18_000_000_000)
                if self.generation == token && self.listening { self.finish() }
            }
        } catch {
            cancel()
            errorMessage = "Offline speech recognition could not start."
        }
    }

    func finish() {
        guard listening, !finishing else { return }
        finishing = true
        stopAudio()
        request?.endAudio()
        let token = generation
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: 2_000_000_000)
            if self.generation == token { self.complete() }
        }
    }

    private func complete() {
        let text = latest.trimmingCharacters(in: .whitespacesAndNewlines)
        let callback = deliver
        cancel()
        if text.isEmpty { errorMessage = "No offline speech result. Try speaking again." }
        else { callback?(text) }
    }

    private func stopAudio() {
        if audio.isRunning { audio.stop() }
        if tapped { audio.inputNode.removeTap(onBus: 0); tapped = false }
    }

    func cancel() {
        generation = UUID()
        stopAudio()
        request?.endAudio()
        recognition?.cancel()
        recognition = nil
        request = nil
        recognizer = nil
        deliver = nil
        listening = false
        preparing = false
        finishing = false
        latest = ""
        if sessionActive {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
            sessionActive = false
        }
    }
}
