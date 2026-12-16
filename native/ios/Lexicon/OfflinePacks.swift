import SwiftUI
import CryptoKit
import ZIPFoundation

struct OfflinePack: Identifiable, Hashable {
    let id: String
    let url: URL
    let bytes: Int64
    let digest: String
    var label: String { id.replacingOccurrences(of: "_", with: " → ") }
    static let root = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        .appendingPathComponent("TranslationPacks", isDirectory: true)
    var folder: URL { Self.root.appendingPathComponent(id + "-" + digest, isDirectory: true) }
    var installed: Bool {
        let exists = { (name: String) in FileManager.default.fileExists(atPath: folder.appendingPathComponent(name).path) }
        return exists("model/model.bin") && (exists("sentencepiece.model") || exists("bpe.model"))
    }
    var diskBytes: Int64 {
        let files = FileManager.default.enumerator(at: folder, includingPropertiesForKeys: [.fileSizeKey])
        var total: Int64 = 0
        while let file = files?.nextObject() as? URL {
            total += Int64((try? file.resourceValues(forKeys: [.fileSizeKey]).fileSize) ?? 0)
        }
        return total
    }
    static let catalog: [String: OfflinePack] = {
        var result = [String: OfflinePack]()
        for line in String(cString: lexora_catalog()).split(separator: "\n") {
            guard let row = try? JSONSerialization.jsonObject(with: Data(line.utf8)) as? [Any],
                  row.count == 4, let id = row[0] as? String, let address = row[1] as? String,
                  let url = URL(string: address), let bytes = row[2] as? NSNumber,
                  let digest = row[3] as? String else { continue }
            result[id] = OfflinePack(id: id, url: url, bytes: bytes.int64Value, digest: digest)
        }
        return result
    }()
    static let languages: [StudioLanguage] = {
        let codes = Set(catalog.keys.compactMap { $0.split(separator: "_").first.map(String.init) })
        let special = ["pb":"Portuguese (Brazil)", "zt":"Chinese (Traditional)", "zh":"Chinese (Simplified)"]
        return codes.map { code in
            StudioLanguage(code: code, name: special[code] ?? Locale(identifier: "en").localizedString(forLanguageCode: code) ?? code)
        }.sorted { $0.name < $1.name }
    }()
    static func route(_ from: String, _ to: String) -> [OfflinePack] {
        guard from != to else { return [] }
        if let direct = catalog[from + "_" + to] { return [direct] }
        guard let a = catalog[from + "_en"], let b = catalog["en_" + to] else { return [] }
        return [a,b]
    }
}

actor PackStore {
    static let shared = PackStore()
    enum Failure: Error { case invalidPack, unavailable }
    private var pending = Set<String>()

    func install(_ pack: OfflinePack) async throws {
        if pack.installed { return }
        guard pending.insert(pack.id).inserted else { throw Failure.unavailable }
        defer { pending.remove(pack.id) }
        let fm = FileManager.default
        var root = OfflinePack.root
        try fm.createDirectory(at: root, withIntermediateDirectories: true)
        var flags = URLResourceValues()
        flags.isExcludedFromBackup = true
        try root.setResourceValues(flags)
        let capacity = try root.resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey])
        if let free = capacity.volumeAvailableCapacityForImportantUsage, free < pack.bytes * 3 { throw Failure.unavailable }
        let (url,response) = try await URLSession.shared.download(from: pack.url)
        defer { try? fm.removeItem(at: url) }
        guard (response as? HTTPURLResponse)?.statusCode == 200,
              try url.resourceValues(forKeys: [.fileSizeKey]).fileSize == Int(pack.bytes) else { throw Failure.invalidPack }
        let input = try FileHandle(forReadingFrom: url)
        defer { try? input.close() }
        var hash = SHA256()
        while let chunk = try input.read(upToCount: 1024 * 1024), !chunk.isEmpty {
            try Task.checkCancellation()
            hash.update(data: chunk)
        }
        guard hash.finalize().map({ String(format: "%02x", $0) }).joined() == pack.digest else { throw Failure.invalidPack }
        let stage = root.appendingPathComponent("." + pack.id)
        try? fm.removeItem(at: stage)
        defer { try? fm.removeItem(at: stage) }
        try fm.createDirectory(at: stage.appendingPathComponent("model"), withIntermediateDirectories: true)
        let archive = try Archive(url: url, accessMode: .read)
        for entry in archive where entry.type == .file {
            try Task.checkCancellation()
            let path = entry.path.split(separator: "/").dropFirst().joined(separator: "/")
            guard ["sentencepiece.model","bpe.model"].contains(path) ||
                    path.range(of: #"^model/[A-Za-z0-9_-][A-Za-z0-9_.-]*$"#, options: .regularExpression) != nil else { continue }
            _ = try archive.extract(entry, to: stage.appendingPathComponent(path))
        }
        guard fm.fileExists(atPath: stage.appendingPathComponent("model/model.bin").path),
              ["sentencepiece.model","bpe.model"].contains(where: { fm.fileExists(atPath: stage.appendingPathComponent($0).path) })
        else { throw Failure.invalidPack }
        try Task.checkCancellation()
        if fm.fileExists(atPath: pack.folder.path) { try fm.removeItem(at: pack.folder) }
        try fm.moveItem(at: stage, to: pack.folder)
    }

    func remove(_ pack: OfflinePack) throws { try FileManager.default.removeItem(at: pack.folder) }

    func translate(_ text: String, from: String, to: String) throws -> String {
        let route = OfflinePack.route(from, to)
        guard !route.isEmpty, !text.utf8.contains(0) else { throw Failure.unavailable }
        var result = text
        for pack in route {
            try Task.checkCancellation()
            guard pack.installed, let raw = lexora_translate(pack.folder.path, result) else { throw Failure.unavailable }
            defer { lexora_release(raw) }
            result = String(cString: raw)
            guard !result.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { throw Failure.unavailable }
        }
        return result
    }
}

struct PackSettings: View {
    @State private var from = "en"
    @State private var to = ""
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Offline translation").font(.headline)
            Picker("From", selection: $from) {
                Text("Choose language").tag("")
                ForEach(OfflinePack.languages) { Text($0.name).tag($0.code) }
            }
            Picker("To", selection: $to) {
                Text("Choose language").tag("")
                ForEach(OfflinePack.languages) { Text($0.name).tag($0.code) }
            }
            Button("Swap languages") { (from, to) = (to, from) }
            PackControls(from: from, to: to) {}
        }
    }
}

struct PackControls: View {
    let from: String
    let to: String
    let changed: () -> Void
    @State private var installed = [OfflinePack]()
    @State private var removing: OfflinePack?
    @State private var busy = false
    @State private var message = ""
    private var route: [OfflinePack] { OfflinePack.route(from, to) }
    private var missing: [OfflinePack] { route.filter { !installed.contains($0) } }
    private func refresh() {
        installed = OfflinePack.catalog.values.filter { $0.installed }.sorted { $0.id < $1.id }
    }
    private func update(_ remove: OfflinePack? = nil) {
        let needed = missing
        busy = true
        message = ""
        Task {
            defer { refresh(); busy = false; changed() }
            do {
                if let pack = remove { try await PackStore.shared.remove(pack) }
                else { for pack in needed { try await PackStore.shared.install(pack) } }
            } catch { message = "Could not update packs. Check storage and connection, then retry." }
        }
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if route.count == 2 { Text("Via English · both packs are required.") }
            if busy { ProgressView() }
            else if !missing.isEmpty {
                Text(missing.map(\.label).joined(separator: " + "))
                Button("Download · " + ByteCountFormatter.string(fromByteCount: missing.reduce(Int64(0)) { $0 + $1.bytes }, countStyle: .file)) {
                    update()
                }.buttonStyle(.borderedProminent)
            } else if !route.isEmpty { Text("Ready offline") }
            if !message.isEmpty { Text(message) }
            if !installed.isEmpty {
                DisclosureGroup("Installed packs (\(installed.count))") {
                    ForEach(installed) { pack in
                        Button("Remove " + pack.label + " · " + ByteCountFormatter.string(fromByteCount: pack.diskBytes, countStyle: .file), role: .destructive) {
                            removing = pack
                        }.disabled(busy)
                    }
                }
            }
        }.onAppear { refresh() }
        .alert("Remove language pack?", isPresented: Binding(get: { removing != nil }, set: { if !$0 { removing = nil } }), presenting: removing) { pack in
            Button("Remove", role: .destructive) { update(pack) }
            Button("Cancel", role: .cancel) {}
        } message: { pack in Text("All routes using " + pack.label + " will need it downloaded again.") }
    }
}
