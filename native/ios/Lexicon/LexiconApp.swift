//
//  LexiconApp.swift
//  Lexicon
//

import SwiftUI
import UserNotifications

@main
struct LexiconApp: App {
    @UIApplicationDelegateAdaptor(LexiconNotificationDelegate.self) private var notifications
    @StateObject private var viewModel = LexiconViewModel()
    @StateObject private var themeState = LexiconThemeState()

    var body: some Scene {
        WindowGroup {
            ContentView()
                // IMPORTANT: Modifier order in SwiftUI goes bottom-up (outside-in).
                // `.lexiconTheme()` MUST sit INSIDE `.environmentObject(themeState)`
                // so `LexiconThemeModifier` receives `themeState` from the outer environment!
                .lexiconTheme()
                .environmentObject(viewModel)
                .environmentObject(themeState)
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

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter,
                                didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        if response.notification.request.content.userInfo["lexoraRoute"] as? String == "dailyWord" {
            DispatchQueue.main.async { self.openDailyWord = true }
        }
        completionHandler()
    }
}
