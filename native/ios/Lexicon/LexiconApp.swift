//
//  LexiconApp.swift
//  Lexicon
//

import SwiftUI
import UserNotifications
import UniformTypeIdentifiers

@main
struct LexiconApp: App {
    @UIApplicationDelegateAdaptor(LexiconNotificationDelegate.self) private var notifications
    @StateObject private var viewModel = LexiconViewModel()
    @StateObject private var themeState = LexiconThemeState()

    init() {
        AppCaretHeight.install()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // IMPORTANT: Modifier order in SwiftUI goes bottom-up (outside-in).
                // `.lexiconTheme()` MUST sit INSIDE `.environmentObject(themeState)`
                // so `LexiconThemeModifier` receives `themeState` from the outer environment!
                .lexiconTheme()
                .environmentObject(viewModel)
                .environmentObject(themeState)
                .onOpenURL { url in
                    guard url.isFileURL else { return }
                    let accessed = url.startAccessingSecurityScopedResource()
                    defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                    let type = (try? url.resourceValues(forKeys: [.contentTypeKey]))?.contentType
                        ?? UTType(filenameExtension: url.pathExtension)
                    let kind = (type?.conforms(to: .plainText) == true || type?.conforms(to: .pdf) == true || ["md","epub","docx"].contains(url.pathExtension.lowercased())) ? "document"
                        : type?.conforms(to: .image) == true ? "image" : "unsupported"
                    viewModel.openChild(ChildPage(kind: .translationStudio,
                        key: kind == "unsupported" ? "" : url.absoluteString, index: 6, shareKind: kind))
                }
                .onReceive(notifications.$openStudyPlan) { open in
                    if open {
                        viewModel.openChild(ChildPage(kind: .studyList, index: 3))
                        notifications.openStudyPlan = false
                    }
                }
                .onReceive(notifications.$openDailyWord) { open in
                    if open {
                        viewModel.navigate(to: .wordOfTheDay)
                        notifications.openDailyWord = false
                    }
                }
        }
    }
}


/// A notification is a local navigation action, not a background lookup or network request.
final class LexiconNotificationDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate, ObservableObject {
    @Published var openDailyWord = false
    @Published var openStudyPlan = false

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter,
                                didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        let route = response.notification.request.content.userInfo["lexoraRoute"] as? String
        if route == "dailyWord" || response.notification.request.identifier == "lexora.daily-word" {
            DispatchQueue.main.async { self.openDailyWord = true }
        } else if route == "studyPlan" || response.notification.request.identifier.hasPrefix("lexora.study-reminder") {
            DispatchQueue.main.async { self.openStudyPlan = true }
        }
        completionHandler()
    }
}

import UIKit
import ObjectiveC.runtime

// Centralized native insertion-caret geometry; keep width, tint and blink unchanged.
@MainActor
private enum AppCaretHeight {
    private static var installed = false
    static func install() {
        guard !installed else { return }
        installed = true
        exchange(UITextField.self, #selector(UITextField.caretRect(for:)), #selector(UITextField.appTallCaretRect(for:)))
        exchange(UITextView.self, #selector(UITextView.caretRect(for:)), #selector(UITextView.appTallCaretRect(for:)))
    }
    private static func exchange(_ type: AnyClass, _ original: Selector, _ replacement: Selector) {
        guard let old = class_getInstanceMethod(type, original),
              let new = class_getInstanceMethod(type, replacement) else { return }
        if class_addMethod(type, original, method_getImplementation(new), method_getTypeEncoding(new)) {
            class_replaceMethod(type, replacement, method_getImplementation(old), method_getTypeEncoding(old))
        } else {
            method_exchangeImplementations(old, new)
        }
    }
    static func taller(_ rect: CGRect) -> CGRect {
        guard !rect.isNull, !rect.isInfinite, rect.height > 0 else { return rect }
        return rect.insetBy(dx: 0, dy: -rect.height * 0.125)
    }
}
extension UITextField {
    @objc fileprivate dynamic func appTallCaretRect(for position: UITextPosition) -> CGRect {
        let rect = appTallCaretRect(for: position)
        return isFirstResponder && window != nil ? AppCaretHeight.taller(rect) : rect
    }
}
extension UITextView {
    @objc fileprivate dynamic func appTallCaretRect(for position: UITextPosition) -> CGRect {
        let rect = appTallCaretRect(for: position)
        return isEditable && isFirstResponder && window != nil ? AppCaretHeight.taller(rect) : rect
    }
}
