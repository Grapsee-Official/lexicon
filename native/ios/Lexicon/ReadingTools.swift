import SwiftUI
import UIKit
import UniformTypeIdentifiers
import NaturalLanguage
import PDFKit
import Vision
import ZIPFoundation
import CryptoKit
#if canImport(Translation)
import Translation
#endif

struct ReadingLanguageHypothesis: Identifiable {
    let code:String
    let confidence:Double
    var id:String { code }
}
func readingLanguageHypotheses(_ text:String) -> [ReadingLanguageHypothesis] {
    let sample=boundedEditorText(text,limit:4000)
    guard sample.unicodeScalars.filter({CharacterSet.letters.contains($0)}).count >= 40 else { return [] }
    let recognizer=NLLanguageRecognizer()
    recognizer.processString(sample)
    return recognizer.languageHypotheses(withMaximum:3)
        .filter { $0.key != .undetermined && $0.value >= 0.20 }
        .map { ReadingLanguageHypothesis(code:$0.key.rawValue,confidence:$0.value) }
        .sorted { $0.confidence > $1.confidence }
}
struct ReadingLibraryForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let route: ChildPage
    @State private var choosing = false
    @State private var books: [Book] = Book.load()
    @State private var sections: [String] = []
    @State private var message = ""
    @AppStorage("lexora.reader.large-type") private var largeType = false
    @AppStorage("lexora.reader.open-spacing") private var openLineSpacing = false
    @AppStorage("lexora.reader.font") private var readerFont = "Literary serif"
    @AppStorage("lexora.reader.width") private var readerWidth = "Comfortable"
    @AppStorage("lexora.reader.theme") private var readerTheme = "App appearance"
    @AppStorage("lexora.reader.show-language") private var showLanguage = true
    @State private var noteText = ""
    @State private var noteSection: Int?
    @State private var confirmRemoval = false
    @State private var shelfQuery = ""
    @State private var shelfFilter = "All books"
    @State private var shelfLanguage = ""
    @State private var importTitle = ""
    @State private var importAuthor = ""
    @State private var importLanguage = ""
    @State private var importing = false
    @State private var pendingImport: ImportedReadingText?
    @State private var pendingFilename = ""
    @State private var importPreviewExpanded = false
    @State private var languageSuggestions: [ReadingLanguageHypothesis]?
    @State private var identifyingLanguage = false
    @State private var editingMetadata = false
    @State private var jumpQuery = ""
    @State private var readingSelection = NSRange(location:0,length:0)
    @State private var highlightSearch = ""
    @State private var editingHighlight: UUID?
    @State private var highlightNote = ""
    @State private var pendingHighlight: UUID?
    @State private var confirmHighlight = false

    private struct Highlight: Codable,Identifiable {
        let id: UUID
        let section: Int
        let start: Int
        let end: Int
        let quote: String
        var note: String = ""
        var range: NSRange { NSRange(location:max(0,start),length:max(0,end-max(0,start))) }
        func matches(_ text:String) -> Bool {
            let value = text as NSString
            return start >= 0 && end > start && end <= value.length && value.substring(with:range) == quote
        }
    }
    struct ReadingActivity:Identifiable {
        let id:String
        let title:String
        let language:String
        let position:Int
        let opened:Date
    }
    struct DirectoryBook:Identifiable {
        let id:String
        let title:String
        let author:String
        let language:String
        let available:Bool
    }
    static func directoryBooks()->[DirectoryBook] {
        Book.load().map { book in
            DirectoryBook(id:book.id.uuidString,title:book.title,author:book.author ?? "",language:book.language ?? "",
                available:(try? Book.file(book.id)).map { FileManager.default.fileExists(atPath:$0.path) } ?? false)
        }
    }
    static func recentReading()->[ReadingActivity] {
        Book.load().compactMap { book in
            guard let opened = book.opened else { return nil }
            return ReadingActivity(id:book.id.uuidString,title:book.title,language:book.language ?? "",position:book.position,opened:opened)
        }.sorted { $0.opened > $1.opened }
    }
    static func forgetReadingActivity(_ id:String) {
        var books = Book.load()
        guard let index = books.firstIndex(where:{ $0.id.uuidString == id }) else { return }
        books[index].opened = nil
        if let data = try? JSONEncoder().encode(books) { UserDefaults.standard.set(data,forKey:Book.storage) }
    }

    private struct Book: Codable, Identifiable {
        let id: UUID
        var title: String
        var position = 0
        var bookmarks: Set<Int> = []
        var sectionNotes: [Int: String]?
        var highlights: [Highlight]?
        var language: String?
        var opened: Date?
        var author: String?
        var imported: Date?
        var manuscriptId: String?
        var sourceDescription: String?

        static let storage = "lexora.reading-library"

        static func checkedLoad()throws->[Self]{
            guard let value=UserDefaults.standard.object(forKey:storage) else{return []}
            guard let data=value as? Data else{throw CocoaError(.fileReadCorruptFile)}
            let books=try JSONDecoder().decode([Self].self,from:data)
            guard books.count<=100,Set(books.map(\.id)).count==books.count else{throw CocoaError(.fileReadCorruptFile)}
            return books
        }
        static func load()->[Self]{(try? checkedLoad()) ?? []}

        static func file(_ id: UUID) throws -> URL {
            let directory = try FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask,
                                                       appropriateFor: nil, create: true)
                .appendingPathComponent("ReadingLibrary", isDirectory: true)
            try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
            return directory.appendingPathComponent(id.uuidString)
        }
    }

    struct BackupVolumeChoice:Identifiable {
        let id:String
        let title:String
    }
    static func backupVolumes()throws->[BackupVolumeChoice]{
        try Book.checkedLoad().map{BackupVolumeChoice(id:$0.id.uuidString,title:$0.title)}.sorted{$0.title.localizedCaseInsensitiveCompare($1.title) == .orderedAscending}
    }
    static func exportVolume(_ id:String)throws->Data{
        guard let uuid=UUID(uuidString:id),let book=try Book.checkedLoad().first(where:{$0.id==uuid}) else{throw CocoaError(.fileNoSuchFile)}
        let url=try Book.file(uuid)
        let handle=try FileHandle(forReadingFrom:url);defer{try? handle.close()}
        let data=try handle.read(upToCount:262145) ?? Data()
        guard data.count<=262144,let text=String(data:data,encoding:.utf8),!text.isEmpty else{throw CocoaError(.fileReadCorruptFile)}
        let sections=archiveReadingSections(text)
        func millis(_ date:Date?)throws->Int64{
            guard let date else{return 0}
            let value=date.timeIntervalSince1970
            guard value.isFinite,value>=0,value<=253402300799.999 else{throw CocoaError(.fileReadCorruptFile)}
            return Int64(value*1000)
        }
        let row=PortableReadingVolume(format:"lexora-reading-volume-v1",id:id,title:book.title,author:book.author ?? "",
            language:book.language ?? "",sourceDescription:book.sourceDescription ?? "",text:text,
            sectionDigest:readingSectionDigest(sections),position:book.position,bookmarks:book.bookmarks.sorted(),
            notes:(book.sectionNotes ?? [:]).map{PortableReadingNote(section:$0.key,text:$0.value)}.sorted{$0.section<$1.section},
            highlights:(book.highlights ?? []).map{PortableReadingMark(id:$0.id.uuidString,section:$0.section,start:$0.start,end:$0.end,quote:$0.quote,note:$0.note)},
            imported:try millis(book.imported),opened:try millis(book.opened))
        try row.validate()
        let encoded=try JSONEncoder().encode(row)
        guard encoded.count<=readingArchiveBytes else{throw CocoaError(.fileWriteOutOfSpace)}
        return encoded
    }
    static func restoreVolume(_ row:PortableReadingVolume)throws->String{
        try row.validate()
        guard let uuid=UUID(uuidString:row.id) else{throw CocoaError(.fileReadCorruptFile)}
        var books=try Book.checkedLoad()
        guard books.count<100,!books.contains(where:{$0.id==uuid}) else{throw CocoaError(.fileWriteFileExists)}
        var book=Book(id:uuid,title:row.title)
        book.author=row.author;book.language=row.language;book.sourceDescription=row.sourceDescription
        book.position=row.position;book.bookmarks=Set(row.bookmarks)
        book.sectionNotes=Dictionary(uniqueKeysWithValues:row.notes.map{($0.section,$0.text)})
        book.highlights=try row.highlights.map{mark in
            guard let id=UUID(uuidString:mark.id) else{throw CocoaError(.fileReadCorruptFile)}
            return Highlight(id:id,section:mark.section,start:mark.start,end:mark.end,quote:mark.quote,note:mark.note)
        }
        book.imported=row.imported>0 ? Date(timeIntervalSince1970:Double(row.imported)/1000) : nil
        book.opened=row.opened>0 ? Date(timeIntervalSince1970:Double(row.opened)/1000) : nil
        books.append(book)
        let encoded=try JSONEncoder().encode(books)
        let destination=try Book.file(uuid)
        guard !FileManager.default.fileExists(atPath:destination.path) else{throw CocoaError(.fileWriteFileExists)}
        try Data(row.text.utf8).write(to:destination,options:.withoutOverwriting)
        UserDefaults.standard.set(encoded,forKey:Book.storage)
        return uuid.uuidString
    }

    private var incoming: TranslationManuscript? {
        guard route.index == 1, route.shareKind == "manuscript" else { return nil }
        return vm.manuscripts.first { $0.id == route.key }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            switch route.index {
            case 0:
                shelf
            case 1:
                acquisitionShelf
            default:
                if let book = books.first(where: { $0.id.uuidString == route.key }), !sections.isEmpty {
                    bookContents(book)
                    if !message.isEmpty { Text(message) }
                } else if !message.isEmpty { Text(message) }
            }
        }
        .fileImporter(isPresented: $choosing, allowedContentTypes: readingDocumentTypes, onCompletion: importFile)
        .onAppear {
            books = Book.load()
            if route.index == 1, let incoming, importTitle.isEmpty {
                importTitle = boundedEditorText(incoming.name, limit: 160); importLanguage = incoming.source
            }
            guard route.index >= 2,
                  let id = UUID(uuidString: route.key),
                  let url = try? Book.file(id),
                  let text = try? String(contentsOf: url, encoding: .utf8) else {
                if route.index >= 2 { message = "This document could not be opened." }
                return
            }
            sections = split(text)
            if route.index == 3, let index = books.firstIndex(where: { $0.id == id }), !sections.isEmpty {
                books[index].opened = Date(); save()
            }
            if sections.isEmpty { message = "This document has no readable text." }
        }
    }

    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var acquisitionShelf: some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .importBook)
            Text("THE ACQUISITION SHELF").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Bring a volume into the library").font(.lexiconDisplay(25))
            if let incoming {
                Text("Keep the imported reading text of " + incoming.name + " on your reading shelf. The text on this desk is retained exactly. Session translations, bookmarks and annotations are not transferred by this action.").font(.lexiconLong(16))
            } else if route.shareKind == "manuscript" {
                Text("This session manuscript is no longer available. You can still import an original text file.").font(.lexiconLong(16))
            } else {
                Text("Choose UTF-8 or BOM-marked UTF-16 text, Markdown source, or a PDF. Text is limited to 256 KiB; PDFs to 16 MiB and 12 pages. The original file is not edited.").font(.lexiconLong(16))
            }
            VStack(alignment:.leading,spacing:8) {
                TextField("Title (optional, defaults to filename)",text:$importTitle).textFieldStyle(.roundedBorder)
                    .onChange(of:importTitle) { value in importTitle = boundedEditorText(value,limit:160) }
                TextField("Author (if known)",text:$importAuthor).textFieldStyle(.roundedBorder)
                    .onChange(of:importAuthor) { value in importAuthor = boundedEditorText(value,limit:160) }
                Picker("Text language",selection:$importLanguage) {
                    Text("Not specified").tag("")
                    ForEach(languages) { item in Text(item.name).tag(item.code) }
                }.pickerStyle(.menu)
                Text("Choose the reading language yourself, or request a local language suggestion from the extracted text.").font(.lexiconLong(14))
                if let sample=incoming?.text ?? pendingImport?.text {
                    Button("Suggest language on this device") {
                        identifyingLanguage=true; languageSuggestions=nil
                        DispatchQueue.global(qos:.userInitiated).async {
                            let suggestions=readingLanguageHypotheses(sample)
                            DispatchQueue.main.async {
                                identifyingLanguage=false
                                guard vm.childPage == route else { return }
                                languageSuggestions=suggestions
                            }
                        }
                    }.buttonStyle(.bordered).disabled(identifyingLanguage || importing)
                    if identifyingLanguage { ProgressView("Reading language…") }
                    if let suggestions=languageSuggestions {
                        if suggestions.isEmpty { Text("No reliable suggestion. Choose the language manually.").font(.lexiconLong(14)) }
                        else {
                            Text("These are estimates from the first 4,000 text units. Choose one only if it matches the volume.").font(.lexiconLong(14))
                            ForEach(suggestions) { suggestion in
                                let choice=languages.first { $0.code.caseInsensitiveCompare(suggestion.code) == .orderedSame }
                                let name=choice?.name ?? Locale.current.localizedString(forLanguageCode:suggestion.code) ?? suggestion.code
                                Button(name + " · \(Int(suggestion.confidence*100))% model confidence" + (choice == nil ? " · Not listed" : importLanguage == choice?.code ? " · Selected" : "")) {
                                    if let choice { importLanguage=choice.code }
                                }.disabled(choice == nil)
                            }
                        }
                    }
                }
            }.padding(12).frame(maxWidth:.infinity,alignment:.leading)
                .background(p.card,in:RoundedRectangle(cornerRadius:12))
                .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
                .disabled(importing)
            Text("Destination: your personal reading shelf · \(books.count) of 100 volumes").font(.lexiconLong(15))
            if let incoming {
                Button("Keep original in reading library") { keepOriginal(incoming) }.buttonStyle(.borderedProminent).disabled(importing || identifyingLanguage)
            } else if let document = pendingImport {
                Text("THE ACQUISITION LEAF").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
                TranslationWorkshopArtwork(motif: .sealedVolume)
                Text(pendingFilename + " · " + document.description).font(.lexiconLong(15))
                Text("\(document.text.utf16.count) text units · \(document.text.utf8.count) UTF-8 bytes").font(.lexiconLong(14))
                Text("Review the extracted text before keeping it. You can still adjust the title, author and language above. No volume has been created yet.").font(.lexiconLong(15))
                Text(importPreviewExpanded ? document.text : boundedEditorText(document.text,limit:2000))
                    .font(.lexiconLong(17)).textSelection(.enabled)
                if document.text.utf16.count > 2000 {
                    Button(importPreviewExpanded ? "Show shorter preview" : "Read the entire extracted text") { importPreviewExpanded.toggle() }
                }
                Button("Keep reviewed volume") {
                    do {
                        let title = importTitle.trimmingCharacters(in:.whitespacesAndNewlines)
                        let book = try saveReadingCopy(document.text,title:title.isEmpty ? pendingFilename : title,
                            author:importAuthor.trimmingCharacters(in:.whitespacesAndNewlines),language:importLanguage,
                            sourceDescription:document.description)
                        pendingImport = nil
                        open(book,index:2)
                    } catch { message = "The reading copy could not be saved. Your extracted text is still available to retry." }
                }.buttonStyle(.borderedProminent).disabled(importing || identifyingLanguage)
                Button("Discard import",role:.destructive) {
                    pendingImport = nil; importPreviewExpanded = false; languageSuggestions = nil; message = "Import cancelled. No volume was created."
                }.buttonStyle(.bordered).disabled(importing || identifyingLanguage)
            } else {
                Button("Choose a document") { choosing = true }.buttonStyle(.borderedProminent).disabled(importing || books.count >= 100)
            }
            if importing { ProgressView("Preparing your reading copy…") }
            if !message.isEmpty { Text(message).font(.lexiconLong(15)) }
            Text("PDFs use embedded text when available, and local OCR for image-only pages. Review the text for errors; layout and pages are not preserved. Unprotected EPUB and DOCX main text is supported up to 16 MiB; protected files and original formatting are not retained.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
    private var shelf: some View {
        let needle = shelfQuery.trimmingCharacters(in:.whitespacesAndNewlines)
        let filtered = books.filter { book in
            (needle.isEmpty || book.title.localizedCaseInsensitiveContains(needle) || (book.author ?? "").localizedCaseInsensitiveContains(needle)) &&
            (shelfLanguage.isEmpty || book.language == shelfLanguage) &&
            (shelfFilter != "Recently opened" || book.opened != nil) &&
            (shelfFilter != "Bookmarked" || !book.bookmarks.isEmpty)
        }.sorted {
            if $0.opened != $1.opened { return ($0.opened ?? .distantPast) > ($1.opened ?? .distantPast) }
            return $0.title.localizedStandardCompare($1.title) == .orderedAscending
        }
        return VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .bookshelf)
            Text("THE PERSONAL LIBRARY").font(.lexiconDisplay(12)).tracking(1.4).foregroundStyle(p.accent)
            Text("Volumes waiting to be opened").font(.lexiconDisplay(26))
            Text("Return to your own books, revisit a marked passage, or bring a new manuscript into your library.").font(.lexiconLong(16))
            Button("Import Book & Document") { vm.openChild(ChildPage(kind:.readingLibrary,index:1)) }.buttonStyle(.borderedProminent)
            TextField("Find title or author",text:$shelfQuery).textFieldStyle(.roundedBorder)
            Picker("Shelf",selection:$shelfFilter) { ForEach(["All books","Recently opened","Bookmarked"],id:\.self) { Text($0).tag($0) } }.pickerStyle(.menu)
            Picker("Language",selection:$shelfLanguage) {
                Text("All languages").tag("")
                ForEach(languages) { item in Text(item.name).tag(item.code) }
            }.pickerStyle(.menu)
            if filtered.isEmpty { Text("No volumes on this shelf. Import a text file or PDF, or change the filters.").font(.lexiconLong(15)) }
            ForEach(filtered) { book in
                let available = (try? Book.file(book.id)).map { FileManager.default.fileExists(atPath:$0.path) } ?? false
                VStack(alignment:.leading,spacing:6) {
                    Text(book.title).font(.lexiconDisplay(22))
                    Text((languages.first { $0.code == book.language }?.name ?? "Language not specified") + " · " + (available ? "Local text" : "File unavailable")).font(.lexiconBody(12)).foregroundStyle(p.accent)
                    Text("Reading position: section \(book.position+1) · \(book.bookmarks.count) bookmarks").font(.lexiconLong(15))
                    Button("Open volume") { open(book,index:2) }.buttonStyle(.borderedProminent)
                    Button("Continue reading") { open(book,index:3) }.buttonStyle(.bordered).disabled(!available)
                }.padding(14).frame(maxWidth:.infinity,alignment:.leading)
                    .background(p.card,in:RoundedRectangle(cornerRadius:12))
                    .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
            }
            if !vm.manuscripts.isEmpty {
                Text("Manuscripts on the translation desk").font(.lexiconDisplay(22))
                Text("These manuscripts are available for the current session, not permanently stored on your reading shelf.").font(.lexiconLong(15))
                ForEach(vm.manuscripts) { doc in
                    Button(doc.name) { vm.openChild(ChildPage(kind:.translationStudio,key:doc.id,index:7)) }.buttonStyle(.bordered)
                }
            }
            Button("Reading Volume Backup"){vm.openChild(ChildPage(kind:.settings,index:15))}.buttonStyle(.bordered)
            Text("Reading rooms").font(.lexiconDisplay(22))
            Button("Parallel Reading") { vm.openChild(ChildPage(kind:.readingLibrary,index:5)) }.buttonStyle(.bordered)
            Button("Reading Preferences") { vm.openChild(ChildPage(kind:.readingLibrary,index:7)) }.buttonStyle(.bordered)
        }.foregroundStyle(p.foreground).tint(p.primary)
    }

    @ViewBuilder private func bookContents(_ book: Book) -> some View {
        let position = min(max(book.position, 0), sections.count - 1)
        Text(book.title).font(.lexiconDisplay(23))
        Text("Section \(position + 1) of \(sections.count)").font(.lexiconBody(13))
        if route.index == 8 {
            ManuscriptTextSearch(original:sections,translations:[:],leafName:"Section"){index in update(book,position:index);open(book,index:3)}
        } else if route.index == 6 {
            sectionNotes(book, position: position)
        } else if route.index == 2 {
            volumeRecord(book,position:position)
            Button("Highlights & Reading Notes") { open(book, index: 6) }
            Button("Reading Volume Backup"){vm.openChild(ChildPage(kind:.settings,key:book.id.uuidString,index:15))}
            Button("Remove from library", role: .destructive) { confirmRemoval = true }
                .inlineConfirmation("Remove this document?", isPresented: $confirmRemoval, titleVisibility: .visible) {
                    Button("Remove", role: .destructive) { confirmRemoval = false;  remove(book) }
                
                Button("Cancel",role:.cancel) { confirmRemoval = false }
            } message: {
                    Text("The imported copy, reading position, and bookmarks will be removed from Lexora.")
                }
            if !book.bookmarks.isEmpty { Text("Bookmarks").font(.lexiconDisplay(19)) }
            ForEach(book.bookmarks.sorted(), id: \.self) { mark in
                if sections.indices.contains(mark) {
                    Button("Section \(mark + 1)") { update(book, position: mark); open(book, index: 3) }
                }
            }
        } else {
            reader(book,position:position)
        }
    }

    private func reader(_ book: Book,position: Int) -> some View {
        let passage = sections[position]
        let value = passage as NSString
        let range = readingSelection
        let selected = range.location <= value.length && range.length <= value.length-range.location ? value.substring(with:range) : ""
        return VStack(alignment:.leading,spacing:12) {
            ViewThatFits {
                HStack { controls(book,position:position) }
                VStack(alignment:.leading) { controls(book,position:position) }
            }
            ProgressView(value:Double(position+1),total:Double(sections.count)).tint(p.primary)
            Button("Reading Preferences") { vm.openChild(ChildPage(kind:.readingLibrary,index:7)) }
            Button("Search Within a Volume"){open(book,index:8)}
            let colors = readerColors(readerTheme,fallbackInk:p.foreground,fallbackPaper:.clear)
            VStack(alignment:.leading,spacing:8) {
                if showLanguage {
                    Text(languages.first { $0.code == book.language }?.name ?? "Language not specified").font(.lexiconBody(12)).foregroundStyle(colors.0)
                }
                ReaderPassageText(text:passage,selection:$readingSelection,ink:UIColor(colors.0),
                    pointSize:largeType ? 23 : 18,lineSpacing:openLineSpacing ? 12 : 6,
                    highlights:(book.highlights ?? []).filter { $0.section == position && $0.matches(passage) }.map(\.range),
                    systemSerif:readerFont == "System serif").id(position)
            }.padding(.horizontal,readerTheme == "App appearance" ? 0 : 12).padding(.vertical,12)
                .frame(maxWidth:readerWidth == "Comfortable" ? 540 : .infinity,alignment:.leading)
                .background(colors.1,in:RoundedRectangle(cornerRadius:8))
                .frame(maxWidth:.infinity)
            if !selected.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty {
                Text("In the margin").font(.lexiconDisplay(20)).foregroundStyle(p.accent)
                Text(String(selected.prefix(120)) + (selected.count > 120 ? "…" : "")).font(.lexiconLong(15))
                Button("Explore exact selection") { vm.openChild(ChildPage(kind:.translationStudio,key:selected,index:5,sourceCode:book.language)) }.buttonStyle(.bordered)
                Button("Explore selected passage") { vm.openChild(ChildPage(kind:.readingLibrary,key:selected,index:4,sourceCode:book.language)) }.buttonStyle(.bordered)
                Button("Highlight selected passage") {
                    guard let index = books.firstIndex(where:{ $0.id == book.id }) else { return }
                    var items = books[index].highlights ?? []
                    guard !items.contains(where:{ $0.section == position && $0.start == range.location && $0.end == NSMaxRange(range) && $0.quote == selected }) else {
                        message = "This exact selection is already highlighted."; return
                    }
                    guard items.count < 200 else { message = "This volume holds 200 highlights."; return }
                    items.append(Highlight(id:UUID(),section:position,start:range.location,end:NSMaxRange(range),quote:selected))
                    books[index].highlights = items; save(); message = "Passage highlighted."
                }.buttonStyle(.bordered)
                Button("Copy selection") { UIPasteboard.general.string = selected; message = "Selection copied." }
            } else { Text("Touch and hold a word to bring its meaning into the margin.").font(.lexiconLong(15)) }
            Button(book.bookmarks.contains(position) ? "Remove bookmark" : "Bookmark section") {
                if let index = books.firstIndex(where:{ $0.id == book.id }) {
                    if !books[index].bookmarks.insert(position).inserted { books[index].bookmarks.remove(position) }
                    save()
                }
            }.buttonStyle(.bordered)
            Button("Highlights & Reading Notes") { open(book,index:6) }.buttonStyle(.bordered)
            Button("Explore this passage") { vm.openChild(ChildPage(kind:.readingLibrary,key:passage,index:4,sourceCode:book.language)) }.buttonStyle(.bordered)
            ViewThatFits {
                HStack {
                    Button("Previous section") { update(book,position:position-1) }.disabled(position == 0)
                    Spacer()
                    Button("Next section") { update(book,position:position+1) }.disabled(position == sections.count-1)
                }
                VStack(alignment:.leading) {
                    Button("Previous section") { update(book,position:position-1) }.disabled(position == 0)
                    Button("Next section") { update(book,position:position+1) }.disabled(position == sections.count-1)
                }
            }
        }.foregroundStyle(p.foreground).tint(p.primary)
    }

    private func volumeRecord(_ book: Book,position: Int) -> some View {
        VStack(alignment:.leading,spacing:10) {
            TranslationWorkshopArtwork(motif: .sealedVolume)
            Text("THE VOLUME RECORD").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text(book.author.flatMap { $0.isEmpty ? nil : $0 } ?? "Author not recorded").font(.lexiconLong(16))
            Text((languages.first { $0.code == book.language }?.name ?? "Language not specified") + " · " + (book.sourceDescription ?? "UTF-8 reading text")).font(.lexiconBody(13))
            Text("\(sections.count) reading sections").font(.lexiconBody(13))
            Text("Reading position").font(.lexiconDisplay(20))
            ProgressView(value:Double(position+1),total:Double(sections.count)).tint(p.primary)
            Text("Section \(position+1) of \(sections.count) · position, not mastery").font(.lexiconLong(15))
            Button("Continue reading") { open(book,index:3) }.buttonStyle(.borderedProminent)
            Button("Read from the beginning") { update(book,position:0); open(book,index:3) }.buttonStyle(.bordered)
            Button("Open original in Translation Studio") { openTranslation(book) }.buttonStyle(.bordered).disabled(importing)
            if importing { ProgressView("Opening the original…") }
            TextField("Go to section (1–\(sections.count))",text:$jumpQuery).keyboardType(.numberPad).textFieldStyle(.roundedBorder)
                .onChange(of:jumpQuery) { value in jumpQuery = String(value.filter { "0123456789".contains($0) }.prefix(7)) }
            let jump = Int(jumpQuery).flatMap { (1...sections.count).contains($0) ? $0 : nil }
            Button("Open selected section") {
                if let jump { update(book,position:jump-1); open(book,index:3) }
            }.buttonStyle(.bordered).disabled(jump == nil)
            Button("Search Within a Volume"){open(book,index:8)}.buttonStyle(.bordered)
            Text("Opening passage").font(.lexiconDisplay(22))
            Text(String(sections.first?.prefix(480) ?? "")).font(.lexiconLong(16)).textSelection(.enabled)
            Button(editingMetadata ? "Cancel metadata edits" : "Edit volume record") {
                importTitle = book.title; importAuthor = book.author ?? ""; importLanguage = book.language ?? ""; editingMetadata.toggle()
            }
            if editingMetadata {
                TextField("Title",text:$importTitle).textFieldStyle(.roundedBorder)
                    .onChange(of:importTitle) { value in importTitle = boundedEditorText(value,limit:160) }
                TextField("Author",text:$importAuthor).textFieldStyle(.roundedBorder)
                    .onChange(of:importAuthor) { value in importAuthor = boundedEditorText(value,limit:160) }
                Picker("Reading language",selection:$importLanguage) {
                    Text("Not specified").tag("")
                    ForEach(languages) { item in Text(item.name).tag(item.code) }
                }.pickerStyle(.menu)
                Button("Save volume record") {
                    guard let index = books.firstIndex(where:{ $0.id == book.id }) else { return }
                    books[index].title = importTitle.trimmingCharacters(in:.whitespacesAndNewlines)
                    books[index].author = importAuthor.trimmingCharacters(in:.whitespacesAndNewlines)
                    books[index].language = importLanguage
                    save(); editingMetadata = false
                }.buttonStyle(.borderedProminent).disabled(importTitle.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            }
            Text("Imported reading text has reading sections rather than verified chapter metadata. Language settings guide dictionary lookup.").font(.lexiconLong(14))
        }.padding(12).frame(maxWidth:.infinity,alignment:.leading)
            .background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
    }

    @ViewBuilder private func sectionNotes(_ book: Book, position: Int) -> some View {
        let notes = book.sectionNotes ?? [:]
        let positions = book.bookmarks.union(notes.keys).union([position]).sorted()
        let selected = noteSection ?? position
        highlightsJournal(book)
        Text("Notes and bookmarked sections").font(.lexiconDisplay(23))
        ForEach(positions.filter { sections.indices.contains($0) }, id: \.self) { section in
            Button("Section \(section + 1)" + (section == selected ? " · editing" : "")) {
                noteSection = section
                noteText = notes[section] ?? ""
            }
            if section == selected {
                Text(sections[section]).font(.lexiconLong(16)).textSelection(.enabled)
                TextField("Reading note", text: $noteText, axis: .vertical)
                    .lineLimit(3...8).textFieldStyle(.roundedBorder)
                    .onChange(of: noteText) { if $0.count > 4096 { noteText = String($0.prefix(4096)) } }
                    .onAppear { noteText = notes[section] ?? "" }
                Button("Save note") { updateNote(book, section: section, value: noteText) }
                    .disabled(noteText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if notes[section] != nil {
                    Button("Remove note", role: .destructive) {
                        updateNote(book, section: section, value: nil)
                        noteText = ""
                    }
                }
                Button("Read this section") { update(book, position: section); open(book, index: 3) }
            }
        }
    }

    private func highlightsJournal(_ book:Book) -> some View {
        let items = (book.highlights ?? []).filter {
            highlightSearch.isEmpty || $0.quote.localizedCaseInsensitiveContains(highlightSearch) || $0.note.localizedCaseInsensitiveContains(highlightSearch)
        }
        return VStack(alignment:.leading,spacing:10) {
            TranslationWorkshopArtwork(motif: .quillInk)
            Text("THE READER'S JOURNAL").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Highlighted passages").font(.lexiconDisplay(23))
            TextField("Find a highlight",text:$highlightSearch).textFieldStyle(.roundedBorder)
            if items.isEmpty { Text("No matching highlights. Select a passage in the reader to keep it here.").font(.lexiconLong(15)) }
            ForEach(items) { mark in
                let valid = sections.indices.contains(mark.section) && mark.matches(sections[mark.section])
                VStack(alignment:.leading,spacing:6) {
                    Text("Section \(mark.section+1)" + (valid ? "" : " · source range unavailable")).font(.lexiconBody(12)).foregroundStyle(p.accent)
                    Text(mark.quote).font(.lexiconLong(17)).textSelection(.enabled)
                    if !mark.note.isEmpty { Text(mark.note).font(.lexiconLong(15)) }
                    Button("Return to source section") { update(book,position:mark.section); open(book,index:3) }.disabled(!valid)
                    Button("Explore highlighted words") { vm.openChild(ChildPage(kind:.translationStudio,key:mark.quote,index:5,sourceCode:book.language)) }
                    Button("Edit annotation") { editingHighlight = mark.id; highlightNote = mark.note }
                    if editingHighlight == mark.id {
                        TextField("Personal annotation",text:$highlightNote,axis:.vertical).lineLimit(3...7).textFieldStyle(.roundedBorder)
                            .onChange(of:highlightNote) { value in highlightNote = boundedEditorText(value,limit:4096) }
                        Button("Save annotation") {
                            guard let index = books.firstIndex(where:{ $0.id == book.id }),
                                  let markIndex = books[index].highlights?.firstIndex(where:{ $0.id == mark.id }) else { return }
                            books[index].highlights?[markIndex].note = highlightNote.trimmingCharacters(in:.whitespacesAndNewlines)
                            save(); editingHighlight = nil
                        }.buttonStyle(.borderedProminent)
                        Button("Cancel") { editingHighlight = nil }
                    }
                    Button("Remove highlight",role:.destructive) { pendingHighlight = mark.id; confirmHighlight = true }
                }.padding(12).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
                    .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
            }
        }.inlineConfirmation("Remove this highlight?",isPresented:$confirmHighlight,titleVisibility:.visible) {
            Button("Remove",role:.destructive) { confirmHighlight = false; 
                if let index = books.firstIndex(where:{ $0.id == book.id }),let pendingHighlight {
                    books[index].highlights?.removeAll { $0.id == pendingHighlight }; save()
                }
                pendingHighlight = nil
            }
            Button("Cancel",role:.cancel) { confirmHighlight = false;  pendingHighlight = nil }
        } message: { Text("The original passage is unchanged. Its saved highlight and annotation will be removed.") }
    }

    private func updateNote(_ book: Book, section: Int, value: String?) {
        guard let index = books.firstIndex(where: { $0.id == book.id }) else { return }
        var notes = books[index].sectionNotes ?? [:]
        notes[section] = value?.trimmingCharacters(in: .whitespacesAndNewlines)
        books[index].sectionNotes = notes
        save()
    }

    @ViewBuilder private func controls(_ book: Book, position: Int) -> some View {
        Button("Previous") { update(book, position: position - 1) }.disabled(position == 0)
        Button("Next") { update(book, position: position + 1) }.disabled(position == sections.count - 1)
        Button(largeType ? "Smaller text" : "Larger text") { largeType.toggle() }
    }

    private func open(_ book: Book, index: Int) {
        vm.openChild(ChildPage(kind: .readingLibrary, key: book.id.uuidString, index: index))
    }

    private func update(_ book: Book, position: Int) {
        guard sections.indices.contains(position), let i = books.firstIndex(where: { $0.id == book.id }) else { return }
        readingSelection = NSRange(location:0,length:0)
        books[i].position = position
        save()
    }

    private func remove(_ book: Book) {
        do {
            let file = try Book.file(book.id)
            if FileManager.default.fileExists(atPath: file.path) { try FileManager.default.removeItem(at: file) }
            books.removeAll { $0.id == book.id }
            save()
            vm.navigateBack()
        } catch {
            message = "The imported copy could not be removed."
        }
    }

    private func save() {
        if let data = try? JSONEncoder().encode(books) {
            UserDefaults.standard.set(data, forKey: Book.storage)
        }
    }

    private func split(_ text:String)->[String]{archiveReadingSections(text)}

    private func keepOriginal(_ manuscript: TranslationManuscript) {
        guard !importing else { return }
        let title = importTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            let book = try saveReadingCopy(manuscript.text,
                title: title.isEmpty ? boundedEditorText(manuscript.name, limit: 160) : title,
                author: importAuthor.trimmingCharacters(in: .whitespacesAndNewlines),
                language: importLanguage, manuscriptId: manuscript.id, sourceDescription: manuscript.sourceDescription)
            open(book, index: 2)
        } catch { message = "The manuscript could not be kept. Check shelf capacity and available storage." }
    }

    private func saveReadingCopy(_ text: String, title: String, author: String, language: String,
                                 manuscriptId: String? = nil, sourceDescription: String? = nil) throws -> Book {
        guard !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              !text.contains("\u{0}"), text.utf8.count <= 262144 else { throw CocoaError(.fileReadCorruptFile) }
        books = Book.load()
        if let manuscriptId, let existing = books.first(where: { item in
            (item.manuscriptId == manuscriptId || manuscriptId == "library-" + item.id.uuidString) &&
            (try? Book.file(item.id)).map { FileManager.default.fileExists(atPath: $0.path) } == true
        }) { return existing }
        guard books.count < 100 else { throw CocoaError(.fileWriteOutOfSpace) }
        var book = Book(id: UUID(), title: title.isEmpty ? "Imported text" : title)
        book.author = author.isEmpty ? nil : author
        book.language = language.isEmpty ? nil : language
        book.imported = Date()
        book.manuscriptId = manuscriptId
        book.sourceDescription = sourceDescription
        let destination = try Book.file(book.id)
        try text.write(to: destination, atomically: true, encoding: .utf8)
        books.append(book)
        guard let encoded = try? JSONEncoder().encode(books) else {
            books.removeAll { $0.id == book.id }
            try? FileManager.default.removeItem(at: destination)
            throw CocoaError(.fileWriteUnknown)
        }
        UserDefaults.standard.set(encoded, forKey: Book.storage)
        return book
    }

    private func openTranslation(_ book: Book) {
        let id = book.manuscriptId ?? ("library-" + book.id.uuidString)
        if let existing = vm.manuscripts.first(where: { $0.id == id || $0.id == "library-" + book.id.uuidString }) {
            vm.openChild(ChildPage(kind: .translationStudio, key: existing.id, index: 3))
            return
        }
        guard vm.manuscripts.count < 8 else {
            message = "Eight manuscripts are open. Close one from the acquisition shelf first."
            return
        }
        guard !importing else { return }
        importing = true; message = ""
        DispatchQueue.global(qos: .userInitiated).async {
            let document: TranslationManuscript? = try? {
                let file = try Book.file(book.id)
                let handle = try FileHandle(forReadingFrom: file)
                defer { try? handle.close() }
                var bytes = Data()
                while bytes.count <= 262144 {
                    let chunk = try handle.read(upToCount: min(16384,262145 - bytes.count)) ?? Data()
                    if chunk.isEmpty { break }
                    bytes.append(chunk)
                }
                guard bytes.count <= 262144, let text = String(data: bytes, encoding: .utf8),
                      !text.contains("\u{0}"), !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
                    throw CocoaError(.fileReadCorruptFile)
                }
                return TranslationManuscript(id: id, name: book.title, byteCount: bytes.count,
                                             sections: manuscriptSections(text), source: book.language ?? "", sourceDescription: book.sourceDescription)
            }()
            DispatchQueue.main.async {
                importing = false
                guard vm.childPage == route else { return }
                guard let document else { message = "This local copy could not be opened in Translation Studio."; return }
                guard vm.importManuscript(document) else { message = "The translation desk is full. Close a manuscript first."; return }
                vm.openChild(ChildPage(kind: .translationStudio, key: id, index: 3))
            }
        }
    }

    private func importFile(_ result: Result<URL, Error>) {
        guard !importing else { return }
        guard books.count < 100 else { message = "Your reading shelf holds 100 volumes."; return }
        guard case .success(let url) = result else { message = "No document was imported."; return }
        message = ""; importing = true; pendingImport = nil; importPreviewExpanded = false; languageSuggestions = nil
        DispatchQueue.global(qos:.userInitiated).async {
            let loaded = Result<ImportedReadingText,Error> { try importReadingText(url) }
            DispatchQueue.main.async {
                importing = false
                guard vm.childPage == route else { return }
                do {
                    pendingImport = try loaded.get()
                    pendingFilename = boundedEditorText(url.lastPathComponent,limit:160)
                    if importTitle.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty { importTitle = pendingFilename }
                } catch {
                    message = (error as? ReadingImportFailure)?.message ?? "This document could not be read. Existing books are unchanged."
                }
            }
        }
    }
}

/// Read-only selectable text with a natural page height, not a nested scrolling editor.
private struct ReaderPassageText: UIViewRepresentable {
    let text: String
    @Binding var selection: NSRange
    let ink: UIColor
    let pointSize: CGFloat
    let lineSpacing: CGFloat
    var highlights: [NSRange] = []
    var systemSerif = false
    func makeCoordinator() -> Coordinator { Coordinator(self) }
    func makeUIView(context:Context) -> UITextView {
        let view = UITextView()
        view.isEditable = false
        view.isSelectable = true
        view.isScrollEnabled = false
        view.backgroundColor = .clear
        view.textContainerInset = .zero
        view.textContainer.lineFragmentPadding = 0
        view.adjustsFontForContentSizeCategory = true
        view.delegate = context.coordinator
        return view
    }
    func updateUIView(_ view:UITextView,context:Context) {
        context.coordinator.parent = self
        context.coordinator.updating = true
        defer { context.coordinator.updating = false }
        let paragraph = NSMutableParagraphStyle()
        paragraph.lineSpacing = lineSpacing
        let base = UIFont.systemFont(ofSize:pointSize)
        let serif = base.fontDescriptor.withDesign(.serif).map { UIFont(descriptor:$0,size:pointSize) } ?? base
        let font = UIFontMetrics(forTextStyle:.body).scaledFont(for:systemSerif ? serif : (UIFont(name:"Lora-Regular",size:pointSize) ?? serif))
        let attributed = NSMutableAttributedString(string:text,attributes:[.font:font,.foregroundColor:ink,.paragraphStyle:paragraph])
        for range in highlights where range.location <= attributed.length && range.length <= attributed.length-range.location {
            attributed.addAttribute(.backgroundColor,value:UIColor(red:0.72,green:0.62,blue:0.29,alpha:0.25),range:range)
        }
        if !view.attributedText.isEqual(to:attributed) { view.attributedText = attributed }
        let length = (text as NSString).length
        let start = min(selection.location,length)
        let valid = NSRange(location:start,length:min(selection.length,length-start))
        if view.selectedRange != valid { view.selectedRange = valid }
    }
    func sizeThatFits(_ proposal:ProposedViewSize,uiView:UITextView,context:Context) -> CGSize? {
        guard let width = proposal.width,width > 0 else { return nil }
        let size = uiView.sizeThatFits(CGSize(width:width,height:.greatestFiniteMagnitude))
        return CGSize(width:width,height:ceil(size.height))
    }
    final class Coordinator:NSObject,UITextViewDelegate {
        var parent:ReaderPassageText
        var updating = false
        init(_ parent:ReaderPassageText) { self.parent = parent }
        func textViewDidChangeSelection(_ textView:UITextView) {
            guard !updating else { return }
            parent.selection = textView.selectedRange
        }
    }
}

private func passageTerms(_ text: String,code: String) -> [String] {
    let tokenizer = NLTokenizer(unit:.word)
    tokenizer.string = text
    if !code.isEmpty { tokenizer.setLanguage(NLLanguage(rawValue:code)) }
    var seen = Set<String>()
    var terms: [String] = []
    tokenizer.enumerateTokens(in:text.startIndex..<text.endIndex) { range,_ in
        let token = String(text[range])
        if token.contains(where:\.isLetter), token.utf16.count <= 128, seen.insert(token).inserted { terms.append(token) }
        return terms.count < 100
    }
    return terms
}
struct PassageForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @State private var passage: String
    @State private var source: String
    @State private var target = ""
    @State private var submitted = ""
    @State private var selection = NSRange(location:0,length:0)
    @State private var query = ""
    @State private var shown = 10
    @State private var status = ""
    init(initial:String,sourceCode:String? = nil) {
        _passage = State(initialValue:boundedEditorText(initial,limit:4096))
        _source = State(initialValue:sourceCode ?? "")
    }
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private var selected: String {
        let value = passage as NSString
        guard selection.location <= value.length,selection.length <= value.length-selection.location else { return "" }
        return value.substring(with:selection)
    }
    var body: some View {
        let tokens = passageTerms(submitted,code:source)
        let visible = tokens.filter { query.isEmpty || $0.localizedCaseInsensitiveContains(query) }
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .selection)
            Text("READING BETWEEN THE LINES").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            Text("Keep the original passage while exploring its recorded words and possible meanings. No contextual interpretation is invented.").font(.lexiconLong(16))
            languagePicker("Passage language",$source)
            languagePicker("Word equivalents in",$target)
            ScanManuscriptEditor(text:$passage,selection:$selection,ink:UIColor(p.foreground),maxTextUnits:4096,editorLabel:"Original passage").frame(minHeight:180)
            Button("Paste passage") {
                guard let text = UIPasteboard.general.string else { return }
                guard text.utf16.count <= 4096 else { status = "Choose a shorter excerpt of up to 4,096 text units."; return }
                passage = text; selection = NSRange(location:0,length:0); status = ""
            }
            Button("Explore exact selection") { vm.openChild(ChildPage(kind:.translationStudio,key:selected,index:5,sourceCode:source)) }.buttonStyle(.bordered).disabled(selected.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            Button("Gather recorded meanings") { submitted = passage.trimmingCharacters(in:.whitespacesAndNewlines); shown = 10; query = "" }.buttonStyle(.borderedProminent)
                .disabled(passage.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            if !submitted.isEmpty {
                Text("Words in the passage").font(.lexiconDisplay(23))
                Text("Up to 100 distinct word segments; up to five dictionary entries per segment. Segmentation and coverage vary by language.").font(.lexiconLong(14))
                Text(coverageSummary).font(.lexiconLong(14)).foregroundStyle(p.accent)
                TextField("Find a word in this passage",text:$query).textFieldStyle(.roundedBorder).onChange(of:query) { _ in shown = 10 }
                if visible.isEmpty { Text("No word segments match this filter.").font(.lexiconLong(15)) }
                ForEach(Array(visible.prefix(shown)),id:\.self) { token in wordCard(token) }
                if visible.count > shown { Button("More words") { shown += 10 } }
                Text("These are dictionary senses and recorded equivalents, not a translation or interpretation of the whole passage.").font(.lexiconLong(14))
            }
            if !status.isEmpty { Text(status).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onChange(of:passage) { _ in submitted = ""; shown = 10 }
            .onChange(of:source) { _ in submitted = ""; shown = 10 }
    }
    private func languagePicker(_ label:String,_ value:Binding<String>) -> some View {
        Picker(label,selection:value) {
            Text("Not specified").tag("")
            ForEach(languages) { item in Text(item.name).tag(item.code) }
        }.pickerStyle(.menu)
    }
    private var coverageSummary: String {
        let tokens = passageTerms(submitted,code:source)
        let visible = tokens.filter { query.isEmpty || $0.localizedCaseInsensitiveContains(query) }
        let shownTokens = Array(visible.prefix(shown))
        let covered = shownTokens.filter { !vm.translationEntries($0,sourceName:languages.first { $0.code == source }?.name).isEmpty }.count
        return "\(covered) of \(shownTokens.count) shown word segments have recorded entries."
    }
    private func wordCard(_ token:String) -> some View {
        let entries = vm.translationEntries(token,sourceName:languages.first { $0.code == source }?.name).prefix(5)
        return VStack(alignment:.leading,spacing:6) {
            Text(token).font(.lexiconDisplay(22))
            if entries.isEmpty { Text("No exact local dictionary record. The passage remains unchanged.").font(.lexiconLong(15)) }
            ForEach(Array(entries)) { entry in
                Text(entry.language + " · " + entry.partOfSpeechLabel).font(.lexiconBody(12)).foregroundStyle(p.accent)
                if entry.definitions.isEmpty { Text("No definition recorded.").font(.lexiconLong(15)) }
                ForEach(Array(entry.definitions.enumerated()),id:\.offset) { _,definition in Text(definition).font(.lexiconLong(16)).textSelection(.enabled) }
                if !target.isEmpty {
                    let equivalents = vm.translationsFor(entry).filter { $0.code == target }.prefix(5)
                    if equivalents.isEmpty { Text("No recorded equivalent in the chosen language.").font(.lexiconLong(15)) }
                    ForEach(Array(equivalents)) { equivalent in
                        Button(equivalent.translated + (equivalent.sense.flatMap { $0.isEmpty ? nil : " · " + $0 } ?? "")) {
                            vm.openChild(ChildPage(kind:.translation,key:equivalent.id),word:entry)
                        }
                    }
                }
                Button("Open dictionary entry") { vm.openWord(entry) }
            }
        }.padding(12).frame(maxWidth:.infinity,alignment:.leading)
            .background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
    }
}

struct ParallelReadingSession: Equatable {
    var volumeId = UUID().uuidString
    var volumeTitle = ""
    var original = ""
    var translation = ""
    var sourceCode = ""
    var targetCode = ""
    var reading = false
    var index = 0
    var confirmed = false
    var machineAssisted = false
    var display = "Both"
    var status = ""
}
private struct KeptParallelReading: Codable,Identifiable,Equatable {
    let id: String
    let title: String
    let original: String
    let translation: String
    let sourceCode: String
    let targetCode: String
    let position: Int
    let display: String
    let updated: Date
    var machineAssisted: Bool? = nil
    var valid: Bool {
        let count = original.components(separatedBy:.newlines).filter { !$0.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty }.count
        let translated = translation.components(separatedBy:.newlines).filter { !$0.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty }.count
        return UUID(uuidString:id) != nil && !title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty && title.utf16.count <= 160 &&
            original.utf16.count <= 16000 && translation.utf16.count <= 16000 && !original.contains("\u{0}") && !translation.contains("\u{0}") &&
            count > 0 && count == translated && (0..<count).contains(position) &&
            sourceCode.utf16.count <= 40 && targetCode.utf16.count <= 40 && ["Both","Original","Translation"].contains(display)
    }
}
private enum ParallelReadingStore {
    static let key = "lexora.parallel.volumes"
    static func load() -> [KeptParallelReading]? {
        guard let data = UserDefaults.standard.data(forKey:key) else { return [] }
        guard let rows = try? JSONDecoder().decode([KeptParallelReading].self,from:data),
              rows.count <= 30, rows.allSatisfy(\.valid), Set(rows.map(\.id)).count == rows.count else { return nil }
        return rows
    }
    static func write(_ rows:[KeptParallelReading]) -> Bool {
        guard rows.count <= 30, rows.allSatisfy(\.valid),let data = try? JSONEncoder().encode(rows) else { return false }
        UserDefaults.standard.set(data,forKey:key)
        return true
    }
}
struct ParallelReadingForm: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    let pageId: UUID
    @State private var session = ParallelReadingSession()
    @State private var archive = ParallelReadingStore.load()
    @State private var pendingOpen: KeptParallelReading?
    @State private var pendingRemove: String?
    @State private var choosingText = false
    @State private var importingSide: String?
    @State private var importBusy = false
    @State private var pendingText: ImportedReadingText?
    @State private var pendingSide = ""
    @State private var pendingName = ""
    @State private var restored = false
    @State private var sourceSelection = NSRange(location:0,length:0)
    @State private var targetSelection = NSRange(location:0,length:0)
    private var p: LexiconPalette { lexiconPalette(scheme) }
    private var languages: [StudioLanguage] {
        let all = (vm.catalogInfo?.languages.map { StudioLanguage(code:$0.code,name:$0.name) } ?? []) +
            [StudioLanguage(code:"en",name:"English")] + LexiconData.thirtySixLanguages.map { StudioLanguage(code:$0.1,name:$0.0) }
        var seen = Set<String>()
        return all.filter { seen.insert($0.code).inserted }.sorted { $0.name < $1.name }
    }
    private func name(_ code:String) -> String { languages.first { $0.code == code }?.name ?? "Not specified" }
    private var source: [String] { paragraphs(session.original) }
    private var target: [String] { paragraphs(session.translation) }
    private var active: KeptParallelReading? { archive?.first { $0.id == session.volumeId } }
    private func snapshot(date: Date = Date()) -> KeptParallelReading {
        KeptParallelReading(id:session.volumeId,title:session.volumeTitle.trimmingCharacters(in:.whitespacesAndNewlines),
            original:session.original,translation:session.translation,sourceCode:session.sourceCode,targetCode:session.targetCode,
            position:min(max(0,session.index),max(0,source.count-1)),display:session.display,updated:date,machineAssisted:session.machineAssisted)
    }
    private var dirty: Bool {
        if let active { return snapshot(date:active.updated) != normalized(active) }
        return !session.original.isEmpty || !session.translation.isEmpty || !session.volumeTitle.isEmpty
    }
    private func normalized(_ row:KeptParallelReading) -> KeptParallelReading { var copy=row;copy.machineAssisted=row.machineAssisted ?? false;return copy }
    private func openVolume(_ row:KeptParallelReading) {
        session.volumeId = row.id; session.volumeTitle = row.title
        session.original = row.original; session.translation = row.translation
        session.sourceCode = row.sourceCode; session.targetCode = row.targetCode
        session.index = row.position; session.display = row.display; session.machineAssisted = row.machineAssisted ?? false; session.confirmed = true; session.reading = true
        sourceSelection = NSRange(location:0,length:0); targetSelection = sourceSelection
        session.status = ""; pendingOpen = nil
    }
    private func saveVolume() {
        guard let archive else { return }
        let row = snapshot()
        guard session.confirmed,row.valid else { session.status = "Name the volume and confirm its paired texts before keeping it."; return }
        let next = [row] + archive.filter { $0.id != row.id }
        if ParallelReadingStore.write(next) { self.archive = next; session.status = "Paired volume and reading position saved." }
        else { session.status = "Unable to save this volume. The existing archive is unchanged." }
    }
    var body: some View {
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .pairedLeaves)
            Text("TWO LEAVES OF THE SAME BOOK").font(.lexiconDisplay(12)).tracking(1.3).foregroundStyle(p.accent)
            if !session.reading { preparation }
            else if source.indices.contains(session.index),target.indices.contains(session.index) { pairedLeaves }
            if !session.status.isEmpty { Text(session.status).font(.lexiconLong(14)) }
        }.foregroundStyle(p.foreground).tint(p.primary)
            .onAppear {
                guard !restored else { return }
                if let prior = vm.parallelReadingSession(for:pageId) { session = prior }
                restored = true
            }
            .onChange(of:session) { _ in if restored { persist() } }
            .fileImporter(isPresented:$choosingText,allowedContentTypes:readingDocumentTypes,onCompletion:loadText)
    }
    private func chooseText(_ side:String) {
        importingSide = side; choosingText = true
    }
    private func loadText(_ result:Result<URL,Error>) {
        let side = importingSide
        importingSide = nil
        guard case .success(let url) = result,let side else { return }
        importBusy = true; pendingText = nil; session.status = ""
        DispatchQueue.global(qos:.userInitiated).async {
            let loaded = Result<ImportedReadingText,Error> {
                let document = try importReadingText(url)
                guard document.text.utf16.count <= 16000 else { throw ReadingImportFailure(message:"Choose a shorter text of up to 16,000 text units per version.") }
                return document
            }
            DispatchQueue.main.async {
                importBusy = false
                switch loaded {
                case .success(let document):
                    pendingText = document; pendingSide = side; pendingName = boundedEditorText(url.lastPathComponent,limit:160)
                case .failure(let error):
                    session.status = (error as? ReadingImportFailure)?.message ?? "The text could not be imported. Both existing leaves are unchanged."
                }
            }
        }
    }
    private var preparation: some View {
        VStack(alignment:.leading,spacing:10) {
            Text("The paired bookshelf").font(.lexiconDisplay(23))
            if archive == nil { Text("The saved paired bookshelf cannot be read. Its stored contents have not been overwritten.").font(.lexiconLong(15)) }
            ForEach((archive ?? []).sorted { $0.updated > $1.updated }) { row in
                Button(row.title + " · Leaf \(row.position+1)") { if dirty { pendingOpen = row } else { openVolume(row) } }.buttonStyle(.bordered)
                Button("Remove " + row.title,role:.destructive) { pendingRemove = row.id }
            }
            if let row = pendingOpen {
                Text("Open " + row.title + " and discard unsaved edits to the current pair?").font(.lexiconLong(15))
                Button("Open saved volume") { openVolume(row) }.buttonStyle(.borderedProminent)
                Button("Continue editing") { pendingOpen = nil }
            }
            if let id = pendingRemove {
                Text("Remove the saved paired volume? Original files and separate notes will remain unchanged.").font(.lexiconLong(15))
                Button("Confirm removal",role:.destructive) {
                    let next = (archive ?? []).filter { $0.id != id }
                    if ParallelReadingStore.write(next) {
                        archive = next
                        if session.volumeId == id { session.volumeId = UUID().uuidString }
                        session.status = "Saved paired volume removed."
                    } else { session.status = "Unable to remove the volume." }
                    pendingRemove = nil
                }.buttonStyle(.bordered)
                Button("Cancel removal") { pendingRemove = nil }
            }
            TextField("Paired volume title",text:Binding(get:{session.volumeTitle},set:{session.volumeTitle = boundedEditorText($0,limit:160)})).textFieldStyle(.roundedBorder)
            if active != nil {
                Button("Keep as a new volume instead") { session.volumeId = UUID().uuidString; session.status = "Editing a separate copy. Save it under a new name." }
            }
            Text("Bring two existing versions, or prepare a machine-translated draft of the original lines on this device. Review every pair before confirming the alignment.").font(.lexiconLong(15))
            languagePicker("Original language",Binding(get:{session.sourceCode},set:{session.sourceCode=$0;session.confirmed=false}))
            TextEditor(text:Binding(get:{ session.original },set:{ update($0,original:true) })).font(.lexiconLong(17)).frame(minHeight:160).accessibilityLabel("Original text")
            Button("Paste original") { if let text = UIPasteboard.general.string { update(text,original:true) } }
            Button("Import original from file") { chooseText("Original") }.buttonStyle(.bordered).disabled(importBusy || pendingText != nil)
            languagePicker("Translation language",Binding(get:{session.targetCode},set:{session.targetCode=$0;session.confirmed=false}))
            TextEditor(text:Binding(get:{ session.translation },set:{ update($0,original:false) })).font(.lexiconLong(17)).frame(minHeight:160).accessibilityLabel("Supplied translation")
            Button("Paste translation") { if let text = UIPasteboard.general.string { update(text,original:false) } }
            Button("Import translation from file") { chooseText("Translation") }.buttonStyle(.bordered).disabled(importBusy || pendingText != nil)
            if importBusy { ProgressView("Reading text…") }
            if let document = pendingText {
                Text("Review imported " + pendingSide.lowercased()).font(.lexiconDisplay(22))
                Text(pendingName + " · " + document.description).font(.lexiconLong(15))
                Text(boundedEditorText(document.text,limit:1800)).font(.lexiconLong(17)).textSelection(.enabled)
                if document.text.utf16.count > 1800 { Text("Preview shows the first 1,800 text units; the whole extracted text will be used.").font(.lexiconLong(14)) }
                Text("Applying this text replaces only the " + pendingSide.lowercased() + " leaf and requires a new alignment confirmation.").font(.lexiconLong(15))
                Button("Use imported " + pendingSide.lowercased()) {
                    update(document.text,original:pendingSide == "Original"); if pendingSide == "Translation" {session.machineAssisted=false}; pendingText = nil
                }.buttonStyle(.borderedProminent)
                Button("Discard import") { pendingText = nil }.buttonStyle(.bordered)
            }
            #if canImport(Translation)
            if #available(iOS 18.0, *) {
                if !importBusy && pendingText == nil {
                    let input=ParallelTranslationInput(original:session.original,existing:session.translation,source:session.sourceCode,target:session.targetCode,volumeId:session.volumeId)
                    ParallelDeviceTranslation(input:input){proposed in
                        guard session.original==input.original,session.translation==input.existing,session.sourceCode==input.source,
                            session.targetCode==input.target,session.volumeId==input.volumeId else{return}
                        update(proposed,original:false);session.machineAssisted=true
                        session.status="Machine-translated draft inserted. Review and confirm the alignment."
                    }.id(input)
                }
            } else {
                Text("System translation requires iOS 18 or newer. You can supply both versions yourself.").font(.lexiconLong(14))
            }
            #else
            Text("System translation is unavailable in this build. You can supply both versions yourself.").font(.lexiconLong(14))
            #endif
            if session.machineAssisted {Text("The translated text includes machine-generated wording. Review it against the original.").font(.lexiconLong(14))}
            Text("\(source.count) original lines · \(target.count) translated lines").font(.lexiconBody(13))
            if !source.isEmpty && !target.isEmpty && source.count != target.count { Text("The two texts need the same number of non-empty lines.").font(.lexiconLong(15)) }
            Toggle("I have checked the alignment of the two versions.",isOn:$session.confirmed)
            Button("Open the paired leaves") { session.index = min(max(0,session.index),source.count-1); session.reading = true }
                .buttonStyle(.borderedProminent).disabled(importBusy || pendingText != nil || !session.confirmed || source.isEmpty || source.count != target.count)
        }
    }
    private var pairedLeaves: some View {
        VStack(alignment:.leading,spacing:12) {
            Text("Paired leaf \(session.index+1) of \(source.count)").font(.lexiconDisplay(23))
            if session.machineAssisted {Text("Machine-assisted translation · reviewed alignment").font(.lexiconLong(14))}
            ProgressView(value:Double(session.index+1),total:Double(source.count))
            Picker("Show",selection:$session.display) { ForEach(["Both","Original","Translation"],id:\.self) { Text($0).tag($0) } }.pickerStyle(.segmented)
            if session.display != "Translation" { leaf("Original",source[session.index],session.sourceCode,$sourceSelection) }
            if session.display != "Original" { leaf("Translation",target[session.index],session.targetCode,$targetSelection) }
            ViewThatFits {
                HStack { controls }
                VStack(alignment:.leading) { controls }
            }
            TextField("Paired volume title",text:Binding(get:{session.volumeTitle},set:{session.volumeTitle = boundedEditorText($0,limit:160)})).textFieldStyle(.roundedBorder)
            Button(active == nil ? "Keep paired volume" : "Save reading position and edits") { saveVolume() }.buttonStyle(.borderedProminent)
                .disabled(!session.confirmed || session.volumeTitle.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty || archive == nil || (active == nil && (archive?.count ?? 0) >= 30))
            if active != nil { Text(dirty ? "Unsaved changes to the paired volume." : "Saved on this device.").font(.lexiconLong(14)) }
            Button("Edit paired texts") { session.reading = false }.buttonStyle(.bordered)
            Button("Keep this pair in Notes") {
                persist()
                let note = vm.addNote(category:.personal,title:"Paired leaf \(session.index+1)",body:name(session.sourceCode) + "\n" + source[session.index] + "\n\n" + name(session.targetCode) + "\n" + target[session.index])
                vm.openChild(ChildPage(kind:.note,key:note.id))
            }.buttonStyle(.bordered)
            Text("Both leaves advance together. This is a reader-supplied translation, not a verified semantic alignment.").font(.lexiconLong(14))
        }
    }
    private func leaf(_ heading:String,_ text:String,_ code:String,_ selection:Binding<NSRange>) -> some View {
        let value = text as NSString
        let range = selection.wrappedValue
        let selected = range.location <= value.length && range.length <= value.length-range.location ? value.substring(with:range) : ""
        return VStack(alignment:.leading,spacing:8) {
            Text(heading.uppercased() + " · " + name(code)).font(.lexiconBody(12)).foregroundStyle(p.accent)
            ReaderPassageText(text:text,selection:selection,ink:UIColor(p.foreground),pointSize:18,lineSpacing:7).id(heading + String(session.index))
            Button("Look up selected words") {
                guard selected.utf16.count <= 4096 else { session.status = "Select a shorter passage."; return }
                persist(); vm.openChild(ChildPage(kind:.translationStudio,key:selected,index:5,sourceCode:code))
            }.disabled(selected.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty)
            Button("Copy leaf") { UIPasteboard.general.string = text; session.status = "Leaf copied." }
        }.padding(14).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
    }
    @ViewBuilder private var controls: some View {
        Button("Previous pair") { move(-1) }.disabled(session.index == 0)
        Button("Next pair") { move(1) }.disabled(session.index+1 >= source.count)
    }
    private func move(_ delta:Int) {
        session.index += delta; sourceSelection = NSRange(location:0,length:0); targetSelection = sourceSelection; session.status = ""
    }
    private func update(_ text:String,original:Bool) {
        guard text.utf16.count <= 16000 else { session.status = "Choose a shorter text of up to 16,000 text units per version."; return }
        if original { session.original = text } else { session.translation = text }
        session.confirmed = false; session.status = ""
    }
    private func paragraphs(_ text:String) -> [String] { text.components(separatedBy:.newlines).filter { !$0.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty } }
    private func languagePicker(_ label:String,_ value:Binding<String>) -> some View {
        Picker(label,selection:value) { Text("Not specified").tag(""); ForEach(languages) { item in Text(item.name).tag(item.code) } }.pickerStyle(.menu)
    }
    private func persist() { vm.rememberParallelReadingSession(session,for:pageId) }
}

private func readerColors(_ theme:String,fallbackInk:Color,fallbackPaper:Color) -> (Color,Color) {
    switch theme {
    case "Daylight": return (Color(red:49/255,green:70/255,blue:47/255),Color(red:243/255,green:235/255,blue:221/255))
    case "Moonlight": return (Color(red:243/255,green:235/255,blue:221/255),Color(red:26/255,green:31/255,blue:40/255))
    default: return (fallbackInk,fallbackPaper)
    }
}

struct ReaderPreferencesForm: View {
    @Environment(\.colorScheme) private var scheme
    @AppStorage("lexora.reader.large-type") private var largeType = false
    @AppStorage("lexora.reader.open-spacing") private var openLineSpacing = false
    @AppStorage("lexora.reader.font") private var readerFont = "Literary serif"
    @AppStorage("lexora.reader.width") private var readerWidth = "Comfortable"
    @AppStorage("lexora.reader.theme") private var readerTheme = "App appearance"
    @AppStorage("lexora.reader.show-language") private var showLanguage = true
    private var p: LexiconPalette { lexiconPalette(scheme) }
    var body: some View {
        let colors = readerColors(readerTheme,fallbackInk:p.foreground,fallbackPaper:p.card)
        VStack(alignment:.leading,spacing:12) {
            TranslationWorkshopArtwork(motif: .readingWindow)
            Text("BESIDE THE READING WINDOW").font(.lexiconDisplay(12)).tracking(1.4).foregroundStyle(p.accent)
            Text("Make the page your own").font(.lexiconDisplay(25))
            Text("Choose the type, spacing and light that suit the books you read. These preferences apply to your personal-library reader, not the entire application.").font(.lexiconLong(16))
            Picker("Typography",selection:$readerFont) { ForEach(["Literary serif","System serif"],id:\.self) { Text($0).tag($0) } }.pickerStyle(.menu)
            Picker("Page width",selection:$readerWidth) { ForEach(["Comfortable","Full width"],id:\.self) { Text($0).tag($0) } }.pickerStyle(.menu)
            Picker("Reading light",selection:$readerTheme) { ForEach(["App appearance","Daylight","Moonlight"],id:\.self) { Text($0).tag($0) } }.pickerStyle(.menu)
            Toggle("Larger text",isOn:$largeType)
            Toggle("Spacious lines",isOn:$openLineSpacing)
            Toggle("Show recorded reading language",isOn:$showLanguage)
            Text("A sample leaf").font(.lexiconDisplay(22))
            VStack(alignment:.leading,spacing:8) {
                if showLanguage { Text("English").font(.lexiconBody(12)) }
                ReaderPassageText(text:"The lane wound quietly towards the river. Beyond the old stone bridge, the windows of the cottage caught the last light of the afternoon.",
                    selection:.constant(NSRange(location:0,length:0)),ink:UIColor(colors.0),
                    pointSize:largeType ? 23 : 18,lineSpacing:openLineSpacing ? 12 : 6,systemSerif:readerFont == "System serif")
            }.padding(16).frame(maxWidth:readerWidth == "Comfortable" ? 540 : .infinity,alignment:.leading)
                .foregroundStyle(colors.0).background(colors.1,in:RoundedRectangle(cornerRadius:12))
                .overlay(RoundedRectangle(cornerRadius:12).stroke(p.border,lineWidth:1))
                .frame(maxWidth:.infinity)
            Button("Restore reading defaults") {
                largeType = false; openLineSpacing = false; readerFont = "Literary serif"; readerWidth = "Comfortable"
                readerTheme = "App appearance"; showLanguage = true
            }
            Text("Changes are kept on this device. System text scaling remains available.").font(.lexiconLong(14))
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
}


let readingDocumentTypes: [UTType] = [.plainText, UTType(filenameExtension:"md") ?? .plainText, .pdf] +
    [UTType(filenameExtension:"epub") ?? UTType("org.idpf.epub-container"),
     UTType(filenameExtension:"docx") ?? UTType("org.openxmlformats.wordprocessingml.document")].compactMap { $0 }
struct ImportedReadingText { let text: String; let description: String }
struct ReadingImportFailure: Error { let message: String }

/// Local bounded text import. No original PDF or OCR image is retained.
func importReadingText(_ url: URL) throws -> ImportedReadingText {
    let accessed = url.startAccessingSecurityScopedResource()
    defer { if accessed { url.stopAccessingSecurityScopedResource() } }
    let handle = try FileHandle(forReadingFrom:url)
    defer { try? handle.close() }
    var bytes = Data()
    let ext = url.pathExtension.lowercased()
    let declaredPDF = ext == "pdf"
    let epub = ext == "epub"
    let docx = ext == "docx"
    let head = try handle.read(upToCount:8192) ?? Data()
    bytes.append(head)
    let pdf = bytes.starts(with: Data("%PDF-".utf8))
    if declaredPDF && !pdf { throw ReadingImportFailure(message:"This file is not a readable PDF.") }
    let limit = (pdf || epub || docx) ? 16 * 1024 * 1024 : manuscriptByteLimit
    while let chunk = try handle.read(upToCount:8192), !chunk.isEmpty {
        guard bytes.count + chunk.count <= limit else {
            throw ReadingImportFailure(message:(pdf || epub || docx) ? "Choose a document no larger than 16 MiB." : "Choose a text file no larger than 256 KiB.")
        }
        bytes.append(chunk)
    }
    let result: ImportedReadingText
    if epub || docx {
        result = try extractReadingPackage(bytes,epub:epub)
    } else if pdf {
        guard let document = PDFDocument(data:bytes), !document.isLocked, !document.isEncrypted, document.allowsCopying else {
            throw ReadingImportFailure(message:"Protected or damaged PDFs are not supported.")
        }
        guard (1...12).contains(document.pageCount) else { throw ReadingImportFailure(message:"Choose a PDF of 1–12 pages.") }
        var pages:[String] = []
        var recognised = 0, readable = 0, size = 0
        for index in 0..<document.pageCount {
            guard let page = document.page(at:index) else { throw ReadingImportFailure(message:"A PDF page could not be opened.") }
            var text = page.string ?? ""
            if text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty {
                let bounds = page.bounds(for:.mediaBox)
                let longest = max(bounds.width,bounds.height)
                guard longest.isFinite, longest > 0 else { throw ReadingImportFailure(message:"A PDF page has invalid dimensions.") }
                let scale = 2048 / longest
                let size = CGSize(width:max(1,bounds.width*scale),height:max(1,bounds.height*scale))
                let image = page.thumbnail(of:size,for:.mediaBox)
                if let pixels = image.cgImage {
                    let request = VNRecognizeTextRequest()
                    request.recognitionLevel = .accurate
                    request.usesLanguageCorrection = false
                    request.automaticallyDetectsLanguage = true
                    try VNImageRequestHandler(cgImage:pixels,options:[:]).perform([request])
                    text = (request.results ?? []).compactMap { $0.topCandidates(1).first?.string }.joined(separator:"\n")
                    if !text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty { recognised += 1 }
                }
            }
            if !text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty { readable += 1 }
            size += text.utf8.count + 2
            guard size <= manuscriptByteLimit else { throw ReadingImportFailure(message:"The extracted reading text exceeds 256 KiB. Choose a shorter document.") }
            pages.append(text)
        }
        guard readable > 0 else { throw ReadingImportFailure(message:"No readable text was found in this PDF.") }
        result = ImportedReadingText(text:pages.joined(separator:"\n\n"),
            description:"PDF · \(readable) of \(document.pageCount) pages with text" + (recognised > 0 ? " · \(recognised) OCR pages · review for errors" : " · embedded text · review reading order"))
    } else {
        let le = bytes.starts(with:[0xff,0xfe])
        let be = bytes.starts(with:[0xfe,0xff])
        let encoding: String.Encoding = le ? .utf16LittleEndian : be ? .utf16BigEndian : .utf8
        guard var text = String(data:bytes,encoding:encoding) else {
            throw ReadingImportFailure(message:"Choose UTF-8 text or UTF-16 text with a byte-order mark.")
        }
        if text.first == "\u{FEFF}" { text.removeFirst() }
        result = ImportedReadingText(text:text,description:url.pathExtension.lowercased() == "md" ? "Markdown source text" :
            le || be ? "UTF-16 text converted to UTF-8" : "UTF-8 text")
    }
    guard !result.text.contains("\u{0}"), !result.text.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty else {
        throw ReadingImportFailure(message:"No readable text was found.")
    }
    guard result.text.utf8.count <= manuscriptByteLimit else { throw ReadingImportFailure(message:"The extracted reading text exceeds 256 KiB. Choose a shorter document.") }
    return result
}


/// Only read selected ZIP members into bounded memory. Package paths are never extracted to disk.
private final class ReadingPackage {
    private let archive: Archive
    private var entries: [String:Entry] = [:]
    private var expanded = 0
    init(_ bytes:Data) throws {
        archive = try Archive(data:bytes,accessMode:.read)
        for entry in archive {
            guard entries.count < 4096,entry.path.utf8.count <= 2048,entries[entry.path] == nil else { throw invalidReadingPackage() }
            entries[entry.path] = entry
        }
    }
    func has(_ path:String)->Bool { entries[path] != nil }
    func read(_ path:String,limit:Int=4*1024*1024) throws -> Data {
        guard let entry=entries[path],entry.type == .file,entry.uncompressedSize <= UInt64(limit) else { throw invalidReadingPackage() }
        var result=Data()
        let checksum=try archive.extract(entry) { chunk in
            guard chunk.count <= limit-result.count,chunk.count <= 16*1024*1024-self.expanded else { throw invalidReadingPackage() }
            self.expanded += chunk.count
            result.append(chunk)
        }
        guard checksum == entry.checksum,UInt64(result.count)==entry.uncompressedSize else { throw invalidReadingPackage() }
        return result
    }
}
private func invalidReadingPackage()->ReadingImportFailure {
    ReadingImportFailure(message:"This document is damaged, protected, too large, or uses unsupported package content. No reading copy was created.")
}
private func safePackagePath(_ base:String,_ href:String) throws -> String {
    let encoded=String(href.split(separator:"#",maxSplits:1,omittingEmptySubsequences:false).first ?? "")
    guard !encoded.isEmpty,!encoded.contains("?"),!encoded.contains(":"),!encoded.hasPrefix("/"),
        let path=encoded.removingPercentEncoding,!path.hasPrefix("/"),!path.contains("\\"),!path.contains("\u{0}"),!path.contains(":") else { throw invalidReadingPackage() }
    var parts=base.split(separator:"/").dropLast().map(String.init)
    for part in path.split(separator:"/").map(String.init) {
        if part == "." { continue }
        if part == ".." {
            guard !parts.isEmpty else { throw invalidReadingPackage() }
            parts.removeLast()
        } else { parts.append(part) }
    }
    let result=parts.joined(separator:"/")
    guard !result.isEmpty,result.utf8.count <= 2048 else { throw invalidReadingPackage() }
    return result
}
private func packageXML(_ bytes:Data) throws -> Data {
    let encoding: String.Encoding = bytes.starts(with:[0xff,0xfe]) ? .utf16LittleEndian :
        bytes.starts(with:[0xfe,0xff]) ? .utf16BigEndian : .utf8
    guard var value=String(data:bytes,encoding:encoding) else { throw invalidReadingPackage() }
    if value.first == "\u{FEFF}" { value.removeFirst() }
    value=value.replacingOccurrences(of:"<!DOCTYPE\\s+html\\s*>",with:"",options:[.regularExpression,.caseInsensitive])
    guard !value.contains("\u{0}"),value.range(of:"<!DOCTYPE",options:.caseInsensitive)==nil,
        value.range(of:"<!ENTITY",options:.caseInsensitive)==nil else { throw invalidReadingPackage() }
    // The decoded document is now UTF-8 regardless of its original XML encoding.
    value=value.replacingOccurrences(of:"^\\s*<\\?xml[^?]*\\?>",with:"",options:.regularExpression)
    return Data(value.utf8)
}
private final class ReadingXMLDelegate:NSObject,XMLParserDelegate {
    var depth=0
    var failed=false
    let start:(String,String,[String:String],Int)->Void
    let end:(String,String,Int)->Void
    let text:(String)->Void
    init(start:@escaping(String,String,[String:String],Int)->Void,end:@escaping(String,String,Int)->Void,text:@escaping(String)->Void) {
        self.start=start;self.end=end;self.text=text
    }
    func parser(_ parser:XMLParser,didStartElement elementName:String,namespaceURI:String?,qualifiedName:String?,attributes attributeDict:[String:String]) {
        depth+=1
        guard depth<=128 else {failed=true;parser.abortParsing();return}
        start(elementName,namespaceURI ?? "",attributeDict,depth)
    }
    func parser(_ parser:XMLParser,didEndElement elementName:String,namespaceURI:String?,qualifiedName:String?) {
        end(elementName,namespaceURI ?? "",depth);depth-=1
    }
    func parser(_ parser:XMLParser,foundCharacters string:String) {text(string)}
    func parser(_ parser:XMLParser,foundCDATA CDATABlock:Data) {
        if let value=String(data:CDATABlock,encoding:.utf8){text(value)}
    }
    func parser(_ parser:XMLParser,resolveExternalEntityName name:String,systemID:String?) -> Data? {
        failed=true;parser.abortParsing();return nil
    }
}
private func parsePackageXML(_ bytes:Data,start:@escaping(String,String,[String:String],Int)->Void,
                             end:@escaping(String,String,Int)->Void,text:@escaping(String)->Void={_ in}) throws {
    let parser=XMLParser(data:try packageXML(bytes))
    let delegate=ReadingXMLDelegate(start:start,end:end,text:text)
    parser.shouldProcessNamespaces=true
    parser.shouldResolveExternalEntities=false
    parser.delegate=delegate
    guard parser.parse(),!delegate.failed else { throw invalidReadingPackage() }
}
private final class PackageText {
    var value=""
    var count=0
    var exceeded=false
    func append(_ text:String) {
        guard !exceeded else {return}
        let bytes=text.utf8.count
        guard bytes <= manuscriptByteLimit-count else {exceeded=true;return}
        count+=bytes;value.append(text)
    }
    func paragraph(){if !value.isEmpty && value.last != "\n" {append("\n")}}
    func result() throws ->String {
        guard !exceeded else {throw ReadingImportFailure(message:"The extracted reading text exceeds 256 KiB. Choose a shorter document.")}
        return value.trimmingCharacters(in:.whitespacesAndNewlines)
    }
}
private let wordNamespaces: Set<String> = ["http://schemas.openxmlformats.org/wordprocessingml/2006/main","http://purl.oclc.org/ooxml/wordprocessingml/main"]
private func readWordDocument(_ package:ReadingPackage) throws -> String {
    guard package.has("[Content_Types].xml"),package.has("word/document.xml") else {throw invalidReadingPackage()}
    let output=PackageText()
    var body=0,capture=0,skipped=0
    try parsePackageXML(package.read("word/document.xml"),start:{name,namespace,_,depth in
        guard wordNamespaces.contains(namespace) else {return}
        if name=="body"{body=depth}
        else if body>0 {
            if skipped==0 && ["del","moveFrom","instrText","drawing","pict","object"].contains(name){skipped=depth}
            if skipped==0 {
                switch name {
                case "t":capture=depth
                case "tab":output.append("\t")
                case "br","cr":output.append("\n")
                default:break
                }
            }
        }
    },end:{name,namespace,depth in
        if capture==depth{capture=0}
        if skipped==depth{skipped=0}
        if body>0 && skipped==0 && wordNamespaces.contains(namespace) && name=="p"{output.paragraph()}
        if body==depth{body=0}
    },text:{if body>0 && skipped==0 && capture>0{output.append($0)}})
    return try output.result()
}
private func readEpubDocument(_ package:ReadingPackage) throws -> String {
    guard let mime=String(data:try package.read("mimetype",limit:128),encoding:.ascii),
        mime.trimmingCharacters(in:.whitespacesAndNewlines)=="application/epub+zip" else {throw invalidReadingPackage()}
    if package.has("META-INF/encryption.xml"){throw ReadingImportFailure(message:"EPUB files with encrypted or obfuscated resources are not supported.")}
    var root:String?
    try parsePackageXML(package.read("META-INF/container.xml"),start:{name,_,attributes,_ in
        if name=="rootfile" && root==nil && attributes["media-type"]=="application/oebps-package+xml"{root=attributes["full-path"]}
    },end:{_,_,_ in})
    guard let root else {throw invalidReadingPackage()}
    let opf=try safePackagePath("",root)
    var manifest:[String:(String,String)]=[:],spine:[String]=[]
    var manifestDepth=0,spineDepth=0,invalid=false
    try parsePackageXML(package.read(opf),start:{name,_,attributes,depth in
        if name=="manifest"{manifestDepth=depth}
        if name=="spine"{spineDepth=depth}
        if manifestDepth>0 && name=="item"{
            guard manifest.count<4096,let id=attributes["id"],let href=attributes["href"],manifest[id]==nil else {invalid=true;return}
            manifest[id]=(href,attributes["media-type"] ?? "")
        }
        if spineDepth>0 && name=="itemref" && attributes["linear"] != "no"{
            guard spine.count<128,let id=attributes["idref"] else {invalid=true;return}
            spine.append(id)
        }
    },end:{_,_,depth in
        if manifestDepth==depth{manifestDepth=0}
        if spineDepth==depth{spineDepth=0}
    })
    guard !invalid,!spine.isEmpty else {throw invalidReadingPackage()}
    let output=PackageText()
    let blocks: Set<String> = ["p","div","section","article","li","blockquote","h1","h2","h3","h4","h5","h6","tr","pre","dt","dd"]
    for id in spine {
        guard let item=manifest[id],item.1=="application/xhtml+xml" || item.1=="text/html" else {throw invalidReadingPackage()}
        var body=0,skip=0
        try parsePackageXML(package.read(safePackagePath(opf,item.0)),start:{name,_,_,depth in
            let tag=name.lowercased()
            if tag=="body" && body==0{body=depth}
            else if body>0 && skip==0{
                if ["script","style","svg","math","audio","video","iframe","object"].contains(tag){skip=depth}
                else if tag=="br" || blocks.contains(tag){output.paragraph()}
            }
        },end:{name,_,depth in
            if skip==depth{skip=0}
            if body>0 && skip==0 && blocks.contains(name.lowercased()){output.paragraph()}
            if body==depth{body=0}
        },text:{if body>0 && skip==0{output.append($0)}})
        output.paragraph()
        if output.exceeded{throw invalidReadingPackage()}
    }
    return try output.result()
}
private func extractReadingPackage(_ bytes:Data,epub:Bool) throws -> ImportedReadingText {
    do {
        let package=try ReadingPackage(bytes)
        let text=try (epub ? readEpubDocument(package) : readWordDocument(package))
        return ImportedReadingText(text:text,description:epub ? "EPUB · linear spine text · review reading order" : "DOCX · main document text · formatting and revisions omitted")
    } catch let error as ReadingImportFailure { throw error }
    catch { throw invalidReadingPackage() }
}


/// Explicit local language identification; results never change the manuscript automatically.
struct LocalLanguageSuggestions:View {
    let text:String
    let languages:[StudioLanguage]
    var enabled=true
    let onSelect:(String)->Void
    @State private var request=0
    @State private var suggestions:[ReadingLanguageHypothesis]?
    @State private var busy=false
    private var eligible:Bool {
        boundedEditorText(text,limit:4000).unicodeScalars.filter{CharacterSet.letters.contains($0)}.count>=40
    }
    var body:some View {
        VStack(alignment:.leading,spacing:6) {
            if eligible {
                Button("Suggest source language on this device"){request+=1}.disabled(!enabled || busy)
                if busy{ProgressView("Reading language…")}
                if let suggestions {
                    if suggestions.isEmpty{Text("No reliable language suggestion. Choose manually.").font(.lexiconLong(14))}
                    else {
                        Text("Model estimates from up to 4,000 text units. Confirm the language yourself.").font(.lexiconLong(14))
                        ForEach(suggestions){row in
                            let choice=languages.first{$0.code.caseInsensitiveCompare(row.code) == .orderedSame}
                            let label=choice?.name ?? Locale.current.localizedString(forLanguageCode:row.code) ?? row.code
                            Button(label+" · \(Int(row.confidence*100))% model confidence"+(choice == nil ? " · Not listed" : "")){
                                if let choice{onSelect(choice.code)}
                                self.suggestions=nil;request=0
                            }.disabled(!enabled || choice == nil)
                        }
                    }
                }
            }
        }.onChange(of:text){_ in request=0;suggestions=nil;busy=false}
            .task(id:request){
                guard request>0,enabled else{return}
                let sample=text
                busy=true;suggestions=nil
                let result=await Task.detached(priority:.userInitiated){readingLanguageHypotheses(sample)}.value
                guard !Task.isCancelled else{return}
                busy=false;suggestions=result
            }
    }
}

struct ManuscriptTextSearch:View {
    let original:[String]
    let translations:[Int:String]
    let leafName:String
    let onOpen:(Int)->Void
    @Environment(\.colorScheme) private var scheme
    @State private var query=""
    @State private var scope="Original"
    @State private var limit=25
    private struct Match:Identifiable {
        let id:Int
        let excerpt:String
    }
    private func excerpt(_ value:String,_ needle:String)->String?{
        guard let range=value.range(of:needle,options:.caseInsensitive) else{return nil}
        let start=value.index(range.lowerBound,offsetBy:-55,limitedBy:value.startIndex) ?? value.startIndex
        let end=value.index(range.upperBound,offsetBy:100,limitedBy:value.endIndex) ?? value.endIndex
        return (start>value.startIndex ? "…" : "")+String(value[start..<end])+(end<value.endIndex ? "…" : "")
    }
    private var matches:[Match] {
        let needle=query.trimmingCharacters(in:.whitespacesAndNewlines)
        guard !needle.isEmpty else{return []}
        return original.indices.compactMap{index in
            if scope != "Translation",let text=excerpt(original[index],needle){return Match(id:index,excerpt:text)}
            if scope != "Original",let translation=translations[index],let text=excerpt(translation,needle){return Match(id:index,excerpt:text)}
            return nil
        }
    }
    var body:some View {
        let p=lexiconPalette(scheme)
        VStack(alignment:.leading,spacing:8){
            Text("An index of the leaves").font(.lexiconDisplay(24))
            Text("Search the stored text within each reading section. Select a result to open that exact section.").font(.lexiconLong(15))
            TextField("Find a word or passage",text:Binding(get:{query},set:{query=boundedEditorText($0,limit:160);limit=25})).textFieldStyle(.roundedBorder)
            if !translations.isEmpty{
                Picker("Search in",selection:Binding(get:{scope},set:{scope=$0;limit=25})){
                    ForEach(["Original","Translation","Both"],id:\.self){Text($0).tag($0)}
                }.pickerStyle(.menu)
            }
            if !query.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty{
                let rows=matches
                Text("\(rows.count) matching \(leafName.lowercased())s").font(.lexiconLong(15))
                ForEach(Array(rows.prefix(limit))){row in
                    Button{onOpen(row.id)}label:{
                        VStack(alignment:.leading,spacing:4){
                            Text("\(leafName) \(row.id+1)").font(.lexiconDisplay(18)).foregroundStyle(p.accent)
                            Text(row.excerpt).font(.lexiconLong(15)).foregroundStyle(p.foreground)
                        }.frame(maxWidth:.infinity,alignment:.leading)
                    }.buttonStyle(.bordered)
                }
                if rows.count>limit{Button("Show more results"){limit+=25}}
                if rows.isEmpty{Text("No matching text in the chosen leaves.").font(.lexiconLong(15))}
            }
        }.foregroundStyle(p.foreground).tint(p.primary)
    }
}


private let readingArchiveBytes=8*1024*1024
private func archiveReadingSections(_ text:String)->[String]{
    text.components(separatedBy:.newlines).flatMap{line->[String] in
        var remaining=line[...],parts:[String]=[]
        while !remaining.isEmpty{parts.append(String(remaining.prefix(1800)));remaining=remaining.dropFirst(1800)}
        return parts
    }.filter{!$0.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty}
}
private func readingSectionDigest(_ sections:[String])->String{
    var digest=SHA256()
    for part in sections{
        let bytes=Data(part.utf8)
        digest.update(data:Data((String(bytes.count)+":").utf8));digest.update(data:bytes)
    }
    return digest.finalize().map{String(format:"%02x",$0)}.joined()
}
struct PortableReadingNote:Codable{
    let section:Int
    let text:String
}
struct PortableReadingMark:Codable{
    let id:String
    let section:Int
    let start:Int
    let end:Int
    let quote:String
    let note:String
}
struct PortableReadingVolume:Codable{
    let format:String
    let id:String
    let title:String
    let author:String
    let language:String
    let sourceDescription:String
    let text:String
    let sectionDigest:String
    let position:Int
    let bookmarks:[Int]
    let notes:[PortableReadingNote]
    let highlights:[PortableReadingMark]
    let imported:Int64
    let opened:Int64
    func validate()throws{
        guard format=="lexora-reading-volume-v1",UUID(uuidString:id) != nil,
              !title.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty,title.utf16.count<=240,author.utf16.count<=160,
              language.utf16.count<=64,language.range(of:"^[A-Za-z0-9-]*$",options:.regularExpression) != nil,
              sourceDescription.utf16.count<=1024,
              ![title,author,text,sourceDescription].contains(where:{$0.contains("\u{0}")}),
              (1...262144).contains(text.utf8.count),(0...253402300799999).contains(imported),(0...253402300799999).contains(opened)
        else{throw CocoaError(.fileReadCorruptFile)}
        let sections=archiveReadingSections(text)
        guard sections.indices.contains(position),readingSectionDigest(sections)==sectionDigest,
              bookmarks.allSatisfy({sections.indices.contains($0)}),notes.count<=4096,
              Set(notes.map(\.section)).count==notes.count,
              notes.allSatisfy({sections.indices.contains($0.section) && $0.text.utf16.count<=4096 && !$0.text.contains("\u{0}")}),
              highlights.count<=200,Set(highlights.map{$0.id.lowercased()}).count==highlights.count else{throw CocoaError(.fileReadCorruptFile)}
        for mark in highlights{
            guard UUID(uuidString:mark.id) != nil,sections.indices.contains(mark.section),mark.note.utf16.count<=4096,
                  !mark.note.contains("\u{0}") else{throw CocoaError(.fileReadCorruptFile)}
            let value=sections[mark.section] as NSString
            guard mark.start>=0,mark.end>mark.start,mark.end<=value.length,
                  value.substring(with:NSRange(location:mark.start,length:mark.end-mark.start))==mark.quote else{throw CocoaError(.fileReadCorruptFile)}
        }
    }
}
private struct ReadingArchiveDocument:FileDocument{
    static var readableContentTypes:[UTType]{[.json]}
    var data:Data
    init(data:Data){self.data=data}
    init(configuration:ReadConfiguration)throws{
        guard let data=configuration.file.regularFileContents,data.count<=readingArchiveBytes else{throw CocoaError(.fileReadTooLarge)}
        self.data=data
    }
    func fileWrapper(configuration:WriteConfiguration)throws->FileWrapper{FileWrapper(regularFileWithContents:data)}
}
struct ReadingBackupForm:View{
    @EnvironmentObject private var vm:LexiconViewModel
    let preferred:String
    @State private var rows=try? ReadingLibraryForm.backupVolumes()
    @State private var selected=""
    @State private var pending:PortableReadingVolume?
    @State private var busy=false
    @State private var importing=false
    @State private var exporting=false
    @State private var document=ReadingArchiveDocument(data:Data())
    @State private var status=""
    var body:some View{
        VStack(alignment:.leading,spacing:12){
            Text("Carry a volume and its margins").font(.lexiconDisplay(25))
            Text("Back up one saved reading volume at a time, including extracted text, title, author, language, position, bookmarks, highlights and reading notes. Original document layout and translation-desk associations are excluded. Keep the unencrypted file private.").font(.lexiconLong(16))
            if let rows{
                ForEach(rows){row in
                    Button((selected==row.id ? "✓ " : "")+row.title){selected=row.id}.buttonStyle(.bordered).disabled(busy)
                }
                Button("Export selected volume"){
                    do{document=ReadingArchiveDocument(data:try ReadingLibraryForm.exportVolume(selected));exporting=true}
                    catch{status="This volume could not be exported with all its exact reading anchors."}
                }.buttonStyle(.borderedProminent).disabled(busy || !rows.contains{$0.id==selected})
                Button("Choose reading volume backup"){importing=true}.buttonStyle(.bordered).disabled(busy)
                if let pending{
                    Text("\(pending.title) · \(pending.bookmarks.count) bookmarks · \(pending.highlights.count) highlights · \(pending.notes.count) reading notes").font(.lexiconLong(15))
                    Text("Reading position: section \(pending.position+1). Existing volumes are never overwritten.").font(.lexiconLong(15))
                    let exists=rows.contains{$0.id.caseInsensitiveCompare(pending.id) == .orderedSame}
                    if exists{Text("This volume ID is already on the shelf.").font(.lexiconLong(15))}
                    Button("Restore volume"){
                        do{selected=try ReadingLibraryForm.restoreVolume(pending);self.rows=try ReadingLibraryForm.backupVolumes();self.pending=nil;status="Volume restored with its reading anchors."}
                        catch{status="Unable to restore the volume. Existing volumes are unchanged."}
                    }.buttonStyle(.borderedProminent).disabled(busy || exists || rows.count>=100)
                    Button("Discard backup preview"){self.pending=nil}
                }
                if rows.contains(where:{$0.id==selected}){Button("Open selected volume"){vm.openChild(ChildPage(kind:.readingLibrary,key:selected,index:2))}}
            }else{Text("The reading shelf metadata is unreadable. Nothing has been overwritten.").font(.lexiconLong(15))}
            if busy{ProgressView("Reading archive…")}
            if !status.isEmpty{Text(status).font(.lexiconLong(14))}
        }
        .onAppear{if selected.isEmpty,let rows,rows.contains(where:{$0.id==preferred}){selected=preferred}}
        .fileExporter(isPresented:$exporting,document:document,contentType:.json,defaultFilename:"lexora-reading-volume.json"){result in
            document=ReadingArchiveDocument(data:Data())
            switch result{case .success:status="Reading volume backup saved.";case .failure:status="Unable to write the backup."}
        }
        .fileImporter(isPresented:$importing,allowedContentTypes:[.json,.plainText]){result in
            guard case .success(let url)=result else{return}
            pending=nil;busy=true;status=""
            DispatchQueue.global(qos:.userInitiated).async{
                let access=url.startAccessingSecurityScopedResource();defer{if access{url.stopAccessingSecurityScopedResource()}}
                let loaded=try? {()->PortableReadingVolume in
                    let handle=try FileHandle(forReadingFrom:url);defer{try? handle.close()}
                    var data=Data()
                    while let chunk=try handle.read(upToCount:8192),!chunk.isEmpty{
                        guard chunk.count<=readingArchiveBytes-data.count else{throw CocoaError(.fileReadTooLarge)}
                        data.append(chunk)
                    }
                    let row=try JSONDecoder().decode(PortableReadingVolume.self,from:data)
                    try row.validate();return row
                }()
                DispatchQueue.main.async{busy=false;pending=loaded;if loaded==nil{status="The archive is invalid, exceeds its limits, or its section boundaries differ on this device. Nothing was restored."}}
            }
        }
    }
}


#if canImport(Translation)
private struct ParallelTranslationInput:Hashable {
    let original:String
    let existing:String
    let source:String
    let target:String
    let volumeId:String
    var lines:[String] { original.components(separatedBy:.newlines).filter{!$0.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty} }
    var valid:Bool { !source.isEmpty && !target.isEmpty && source != target && (1...32).contains(lines.count) && lines.allSatisfy{$0.utf16.count<=4096} }
}
@available(iOS 18.0, *)
private struct ParallelDeviceTranslation:View {
    @Environment(\.colorScheme) private var scheme
    let input:ParallelTranslationInput
    let onApply:(String)->Void
    @State private var availability:LanguageAvailability.Status?
    @State private var configuration:TranslationSession.Configuration?
    @State private var operation:UUID?
    @State private var preparing=false
    @State private var completed=0
    @State private var refresh=0
    @State private var preview:[String]?
    @State private var status=""
    private var installed:Bool { if case .installed = availability{return true};return false }
    private var downloadable:Bool { if case .supported = availability{return true};return false }
    private func begin(prepare:Bool) {
        guard input.valid,operation==nil else{return}
        operation=UUID();preparing=prepare;completed=0;preview=nil;status=""
        configuration=TranslationSession.Configuration(source:Locale.Language(identifier:input.source),target:Locale.Language(identifier:input.target))
    }
    var body:some View {
        let p=lexiconPalette(scheme)
        VStack(alignment:.leading,spacing:8){
            TranslationWorkshopArtwork(motif:.pairedLetters)
            Text("Prepare the facing leaf").font(.lexiconDisplay(22))
            Text("Optional local machine translation: up to 32 lines, 4,096 text units per line and 16,000 in the resulting text. Each original line remains paired with its own translation.").font(.lexiconLong(15))
            Text(!input.valid ? "Choose two different languages and a passage within the limits." : installed ? "Installed on-device translation pair is available." : downloadable ? "Prepare the pair using Apple's system download prompt." : availability==nil ? "Checking translation resources…" : "This device does not support this pair. Supply your own translation instead.").font(.lexiconLong(14))
            if operation != nil {
                if preparing {ProgressView("Preparing language resources…")}
                else {ProgressView(value:Double(completed),total:Double(max(1,input.lines.count)));Text("\(completed) of \(input.lines.count) lines translated").font(.lexiconLong(14))}
                Button("Cancel preparation"){operation=nil;configuration=nil;status="Preparation cancelled. Existing text is unchanged."}.buttonStyle(.bordered)
            }else{
                if downloadable {Button("Prepare language pair"){begin(prepare:true)}.buttonStyle(.bordered)}
                Button("Prepare aligned machine translation"){begin(prepare:false)}.buttonStyle(.borderedProminent).disabled(!input.valid || !installed)
                if input.valid && !installed {Button("Check resources again"){refresh+=1}}
            }
            if let preview {
                Text("Review each proposed pair").font(.lexiconDisplay(20))
                ForEach(Array(preview.enumerated()),id:\.offset){index,translated in
                    VStack(alignment:.leading,spacing:5){
                        Text("Leaf \(index+1)").font(.lexiconBody(12)).foregroundStyle(p.accent)
                        Text(input.lines[index]).font(.lexiconLong(16)).textSelection(.enabled)
                        Text(translated).font(.lexiconLong(16)).textSelection(.enabled)
                    }.padding(10).frame(maxWidth:.infinity,alignment:.leading).background(p.card,in:RoundedRectangle(cornerRadius:10))
                }
                Text(input.existing.isEmpty ? "Machine translations may contain errors. Review all pairs before applying." : "Applying replaces only the current translated draft. Saved volumes remain unchanged until explicitly saved.").font(.lexiconLong(14))
                Button(input.existing.isEmpty ? "Use reviewed draft" : "Replace translated draft"){onApply(preview.joined(separator:"\n"));self.preview=nil}.buttonStyle(.borderedProminent)
                Button("Discard proposed translation"){self.preview=nil}.buttonStyle(.bordered)
            }
            if !status.isEmpty{Text(status).font(.lexiconLong(14))}
        }
        .task(id:refresh){
            availability=nil
            if input.valid {
                let value=await LanguageAvailability().status(from:Locale.Language(identifier:input.source),to:Locale.Language(identifier:input.target))
                if !Task.isCancelled {availability=value}
            }
        }
        .translationTask(configuration){session in
            guard let id=operation else{return}
            defer{if operation==id{operation=nil;configuration=nil;refresh+=1}}
            do {
                if preparing {
                    try await session.prepareTranslation()
                    if operation==id,!Task.isCancelled{status="Language preparation finished."}
                }else{
                    let available=await LanguageAvailability().status(from:Locale.Language(identifier:input.source),to:Locale.Language(identifier:input.target))
                    guard operation==id,!Task.isCancelled else{return}
                    guard case .installed=available else{status="Prepare the language pair first.";return}
                    var results:[String]=[]
                    var units=0
                    for(index,line) in input.lines.enumerated(){
                        guard operation==id,!Task.isCancelled else{return}
                        let response=try await session.translate(line)
                        guard operation==id,!Task.isCancelled else{return}
                        let clean=response.targetText.components(separatedBy:.newlines).map{$0.trimmingCharacters(in:.whitespacesAndNewlines)}.filter{!$0.isEmpty}.joined(separator:" ")
                        guard !clean.isEmpty,!clean.contains("\u{0}") else{status="No usable translation for line \(index+1). Existing text is unchanged.";return}
                        units+=clean.utf16.count+(index==0 ? 0 : 1)
                        guard units<=16000 else{status="The result exceeds the reading limit. Choose a shorter passage.";return}
                        results.append(clean);completed=results.count
                    }
                    if operation==id,!Task.isCancelled{preview=results}
                }
            }catch{if operation==id,!Task.isCancelled{status="Translation could not finish. Existing text is unchanged."}}
        }.onDisappear{operation=nil;configuration=nil}
    }
}
#endif
