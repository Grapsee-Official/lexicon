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

    @StateObject private var speech = LexiconLocalSpeech()
    @State private var chooseSource = false
    @State private var source: LexiconPhotoSource?
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        HStack(spacing: 9) {
            if includeCamera && cameraFirst { cameraButton }
            if includeVoice { microphoneButton }
            if includeCamera && !cameraFirst { cameraButton }
        }
        .confirmationDialog("Read a printed word", isPresented: $chooseSource, titleVisibility: .visible) {
            if UIImagePickerController.isSourceTypeAvailable(.camera) {
                Button("Camera") { source = .camera }
            }
            if UIImagePickerController.isSourceTypeAvailable(.photoLibrary) {
                Button("Choose photo") { source = .library }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Text recognition happens on this device. Choose the word you want to look up.")
        }
        .sheet(item: $source) { selected in
            LexiconOCRSheet(source: selected) { word in
                source = nil
                onText(word)
            } onClose: {
                source = nil
            }
        }
        .alert("Search assistance", isPresented: Binding(
            get: { speech.errorMessage != nil },
            set: { if !$0 { speech.errorMessage = nil } }
        )) {
            Button("Done", role: .cancel) { speech.errorMessage = nil }
        } message: { Text(speech.errorMessage ?? "") }
        .onDisappear { speech.cancel() }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didEnterBackgroundNotification)) { _ in
            speech.cancel()
        }
    }

    private var cameraButton: some View {
        Button {
            speech.cancel()
            chooseSource = true
        } label: {
            Image(systemName: "camera")
                .font(.system(size: iconSize, weight: .regular))
                .foregroundStyle(tint)
                .frame(width: targetSize, height: targetSize)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Scan a printed word")
    }

    private var microphoneButton: some View {
        Button {
            if speech.listening { speech.finish() }
            else { speech.start(onText: onText) }
        } label: {
            Image(systemName: speech.listening ? "mic.fill" : "mic")
                .font(.system(size: iconSize, weight: .regular))
                .foregroundStyle(tint)
                .frame(width: targetSize, height: targetSize)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(speech.listening ? "Finish listening" : "On-device voice search")
    }
}

private enum LexiconPhotoSource: String, Identifiable {
    case camera, library
    var id: String { rawValue }
    var pickerType: UIImagePickerController.SourceType { self == .camera ? .camera : .photoLibrary }
}

private struct LexiconPhotoPicker: UIViewControllerRepresentable {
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

private struct LexiconOCRSheet: View {
    let source: LexiconPhotoSource
    let onWord: (String) -> Void
    let onClose: () -> Void
    @State private var reading = false
    @State private var words: [String]?
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        if reading || words != nil {
            NavigationStack {
                Group {
                    if reading {
                        ProgressView("Reading the page…")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else if let words, !words.isEmpty {
                        List(words, id: \.self) { word in
                            Button { onWord(word) } label: {
                                Text(word).font(.lexiconLong(18))
                                    .foregroundStyle(lexiconPalette(scheme).foreground)
                            }
                        }
                        .scrollContentBackground(.hidden)
                    } else {
                        Text("No readable words were found. Try a clearer photograph.")
                            .font(.lexiconLong(16)).padding(24)
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                }
                .background(lexiconPalette(scheme).background)
                .navigationTitle("Choose a word")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Close", action: onClose) } }
            }
        } else {
            LexiconPhotoPicker(source: source, onImage: recognise, onCancel: onClose)
                .ignoresSafeArea()
        }
    }

    private func recognise(_ image: UIImage) {
        reading = true
        // Normalise camera orientation before passing pixels to Vision.
        let orientation: CGImagePropertyOrientation
        switch image.imageOrientation {
        case .up: orientation = .up
        case .down: orientation = .down
        case .left: orientation = .left
        case .right: orientation = .right
        case .upMirrored: orientation = .upMirrored
        case .downMirrored: orientation = .downMirrored
        case .leftMirrored: orientation = .leftMirrored
        case .rightMirrored: orientation = .rightMirrored
        @unknown default: orientation = .up
        }
        guard let pixels = image.cgImage else { words = []; reading = false; return }
        DispatchQueue.global(qos: .userInitiated).async {
            let request = VNRecognizeTextRequest()
            request.recognitionLevel = .accurate
            request.usesLanguageCorrection = false
            if #available(iOS 16.0, *) { request.automaticallyDetectsLanguage = true }
            let handler = VNImageRequestHandler(cgImage: pixels, orientation: orientation)
            var found: [String] = []
            if (try? handler.perform([request])) != nil {
                let lines = (request.results ?? []).compactMap { $0.topCandidates(1).first?.string }
                var seen = Set<String>()
                for line in lines {
                    line.enumerateSubstrings(in: line.startIndex..<line.endIndex, options: [.byWords]) { word, _, _, _ in
                        if let word, seen.insert(word.lowercased()).inserted, found.count < 80 {
                            found.append(word)
                        }
                    }
                }
            }
            DispatchQueue.main.async { words = found; reading = false }
        }
    }
}

/// Speech never falls back to a remote recognizer. Audio is held only for
/// the current recognition request, and is discarded on cancel/background.
@MainActor
private final class LexiconLocalSpeech: ObservableObject {
    @Published var listening = false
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

    func start(onText: @escaping (String) -> Void) {
        cancel()
        let token = UUID()
        generation = token
        guard let local = SFSpeechRecognizer(locale: Locale.current), local.supportsOnDeviceRecognition else {
            errorMessage = "Offline speech recognition is unavailable for this device language. You can still type your search."
            return
        }
        SFSpeechRecognizer.requestAuthorization { status in
            Task { @MainActor in
                guard self.generation == token else { return }
                guard status == .authorized else {
                    self.errorMessage = "Speech recognition permission was not granted."
                    return
                }
                AVAudioSession.sharedInstance().requestRecordPermission { allowed in
                    Task { @MainActor in
                        guard self.generation == token else { return }
                        guard allowed else { self.errorMessage = "Microphone permission was not granted."; return }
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
        guard listening else { return }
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
        latest = ""
        if sessionActive {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
            sessionActive = false
        }
    }
}
