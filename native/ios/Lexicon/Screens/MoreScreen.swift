//
//  MoreScreen.swift
//  Lexicon
//
//  Translation of `src/components/lexicon/screens/more-screen.tsx`.
//
//  Profile header card + 4 settings groups (Appearance, Dictionary,
//  Privacy & Data, About) + footer credit. Each group is an uppercase muted
//  header above a card of rows. Each row has an icon in a rounded square
//  (primary @ 10% opacity), a label, a value (optional), and a chevron right.
//
//  Theme toggle reads the shared LexiconThemeState (the next-themes
//  equivalent) and calls theme.toggle(). The isDark resolution mirrors the
//  web `(resolvedTheme ?? theme) === "dark"` logic by combining the stored
//  preference with the current UITraitCollection color scheme when "system".
//

import SwiftUI
import UserNotifications

struct MoreScreen: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @AppStorage("lexora.profile.name") private var profileName = ""
    @AppStorage("lexora.profile.interests") private var interests = ""
    private var shortcuts:[SettingsRowSpec] {
        let chosen = Set(interests.split(separator:"|").map(String.init))
        let all:[(String,SettingsRowSpec)] = [("Reading",SettingsRowSpec(icon:"books.vertical",label:"Reading Library",value:"Books",action:{ vm.openChild(ChildPage(kind:.readingLibrary,index:0)) })),
            ("Writing",SettingsRowSpec(icon:"pencil.and.outline",label:"Writing Studio",value:"Drafts",action:{ vm.openChild(ChildPage(kind:.writingStudio,index:0)) })),
            ("Translation",SettingsRowSpec(icon:"character.bubble",label:"Translation Studio",value:"Local words",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:0)) })),
            ("Communication",SettingsRowSpec(icon:"bubble.left.and.bubble.right",label:"Conversation Translator",value:"",action:{ vm.openChild(ChildPage(kind:.conversation,index:0)) })),
            ("Study",SettingsRowSpec(icon:"list.bullet",label:"Personal study plan",value:"",action:{ vm.openChild(ChildPage(kind:.studyList,index:3)) }))]
        return all.filter { chosen.contains($0.0) }.map { $0.1 }
    }
    @State private var infoKey: String? = nil
    @State private var reminderScheduled = false
    @State private var reminderAllowed = false
    private let reminderID = "lexora.daily-word"

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                HeritageFrontispiece(scene:58).frame(height:148)
                profileHeader
                SettingsGroup(title:"Explore the whole library",rows:[SettingsRowSpec(icon:"books.vertical",label:"Complete Library Directory",value:"67 rooms",action:{vm.openChild(ChildPage(kind:.settings,index:17))})])

                SettingsGroup(title: "Your Lexora", rows: [
                    SettingsRowSpec(icon: "gearshape", label: "Settings", value: "",
                                    action: { vm.openChild(ChildPage(kind: .settings)) }),
                    SettingsRowSpec(icon: "leaf", label: "Welcome & setup", value: "",
                                    action: { vm.openChild(ChildPage(kind: .onboarding)) }),
                    SettingsRowSpec(icon: "person.crop.circle", label: "Profile", value: "On device",
                                    action: { vm.openChild(ChildPage(kind: .onboarding, index: 5)) }),
                ])
                if !shortcuts.isEmpty { SettingsGroup(title:"Your favourite corners",rows:shortcuts) }
                SettingsGroup(title: "Appearance", rows: [
                    SettingsRowSpec(
                        icon: isDark ? "moon" : "sun.max",
                        label: "Theme",
                        value: themeValueText,
                        action: {
                            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                            theme.toggle()
                        }
                    ),
                    SettingsRowSpec(
                        icon: "eye",
                        label: "Text size",
                        value: "Device",
                        action: { vm.openChild(ChildPage(kind: .settings, index: 7)) }
                    ),
                    SettingsRowSpec(
                        icon: "bell",
                        label: "Notifications",
                        value: !reminderScheduled ? "Not scheduled" : (reminderAllowed ? "Daily · 9 AM" : "Blocked"),
                        action: { vm.openChild(ChildPage(kind: .settings, index: 6)) }
                    ),
                ])

                SettingsGroup(title:"The reading room",rows:[
                    SettingsRowSpec(icon:"books.vertical",label:"Reading Library",value:"Books",action:{ vm.openChild(ChildPage(kind:.readingLibrary,index:0)) }),
                    SettingsRowSpec(icon:"textformat.size",label:"Reading preferences",value:"Typography",action:{ vm.openChild(ChildPage(kind:.readingLibrary,index:7)) })
                ])

                SettingsGroup(title:"The writing desk",rows:[
                    SettingsRowSpec(icon:"pencil.and.outline",label:"Writing Studio",value:"Drafts",action:{ vm.openChild(ChildPage(kind:.writingStudio,index:0)) })
                ])

                SettingsGroup(title:"The correspondence room",rows:[
                    SettingsRowSpec(icon:"character.bubble",label:"Translation Studio",value:"Local words",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:0)) }),
                    SettingsRowSpec(icon:"bubble.left.and.bubble.right",label:"Conversation Translator",value:"",action:{ vm.openChild(ChildPage(kind:.conversation,index:0)) }),
                    SettingsRowSpec(icon:"mic",label:"Voice interpreter",value:"",action:{ vm.openChild(ChildPage(kind:.conversation,index:1)) }),
                    SettingsRowSpec(icon:"text.viewfinder",label:"Selected Text Companion",value:"",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:5)) }),
                    SettingsRowSpec(icon:"camera",label:"Camera & scan",value:"",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:1)) })
                ])

                SettingsGroup(title:"The language atlas",rows:[
                    SettingsRowSpec(icon:"globe",label:"Language Explorer",value:"",action:{ vm.openChild(ChildPage(kind:.languages,index:0)) }),
                    SettingsRowSpec(icon:"arrow.left.arrow.right",label:"Preferred pairs",value:"",action:{ vm.openChild(ChildPage(kind:.languages,index:1)) }),
                    SettingsRowSpec(icon:"quote.bubble",label:"Phrases & idioms",value:"",action:{ vm.openChild(ChildPage(kind:.idiom,index:0)) }),
                    SettingsRowSpec(icon:"arrow.down.circle",label:"Offline library",value:"",action:{ vm.openChild(ChildPage(kind:.languages,index:2)) })
                ])

                SettingsGroup(title:"The scholar's study",rows:[
                    SettingsRowSpec(icon:"calendar",label:"Learning goals",value:"",action:{ vm.openChild(ChildPage(kind:.studyList,index:1)) }),
                    SettingsRowSpec(icon:"chart.bar",label:"Learning progress",value:"",action:{ vm.openChild(ChildPage(kind:.studyList,index:2)) }),
                    SettingsRowSpec(icon:"list.bullet",label:"Personal study plan",value:"",action:{ vm.openChild(ChildPage(kind:.studyList,index:3)) })
                ])

                SettingsGroup(title:"Your personal shelves",rows:[
                    SettingsRowSpec(icon:"books.vertical",label:"Personal collections",value:"",action:{ vm.openChild(ChildPage(kind:.collection,index:1)) }),
                    SettingsRowSpec(icon:"clock",label:"Activity journal",value:"",action:{ vm.openChild(ChildPage(kind:.history,index:1)) })
                ])
                SettingsGroup(title: "Privacy & Data", rows: [
                    SettingsRowSpec(
                        icon: "doc.text",
                        label: "Clear recent searches",
                        value: vm.recentSearches.count > 0 ? "\(vm.recentSearches.count) items" : "Empty",
                        action: { infoKey = "recent" }
                    ),
                    SettingsRowSpec(
                        icon: "externaldrive",
                        label: "Clear cache",
                        value: "Temporary files",
                        action: { infoKey = "cache" }
                    ),
                ])

                SettingsGroup(title: "About", rows: [
                    SettingsRowSpec(
                        icon: "info.circle",
                        label: "About Lexora",
                        value: "",
                        action: { vm.openChild(ChildPage(kind:.settings,index:8)) }
                    ),
                    SettingsRowSpec(
                        icon: "doc.text",
                        label: "Privacy & storage",
                        value: "",
                        action: { vm.openChild(ChildPage(kind: .settings, index: 4)) }
                    ),
                    SettingsRowSpec(
                        icon: "chevron.left.slash.chevron.right",
                        label: "Open source licences",
                        value: "",
                        action: { infoKey = "licenses" }
                    ),
                ])

                footer
            }
            .padding(.horizontal, 16)
            .padding(.top, 12)
            .padding(.bottom, 160) // reveal content above floating bottom nav
        }
        .background(lexiconPalette(scheme).background)
        .task { await refreshReminder() }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) { _ in
            Task { await refreshReminder() }
        }
        .alert(infoTitle, isPresented: Binding(
            get: { infoKey != nil },
            set: { if !$0 { infoKey = nil } }
        )) {
            if infoKey == "notifications" {
                Button("Cancel", role: .cancel) { infoKey = nil }
                Button(reminderScheduled ? "Turn off" : "Enable daily reminder") {
                    infoKey = nil
                    Task { await toggleReminder() }
                }
            } else if infoKey == "reminder_permission" {
                Button("Cancel", role: .cancel) { infoKey = nil }
                Button("Open Settings") {
                    if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    infoKey = nil
                }
            } else if infoKey == "recent" || infoKey == "cache" {
                Button("Cancel", role: .cancel) { infoKey = nil }
                Button(infoKey == "recent" ? "Clear history" : "Clear cache", role: .destructive) {
                    if infoKey == "recent" {
                        vm.clearRecentSearches()
                    } else {
                        clearTemporaryCache()
                    }
                    infoKey = nil
                }
            } else {
                Button("Done", role: .cancel) { infoKey = nil }
            }
        } message: {
            Text(infoMessage)
        }
    }

    private var infoTitle: String {
        switch infoKey {
        case "text": return "Comfortable reading"
        case "notifications": return "Daily-word reminders"
        case "reminder_permission": return "Allow notifications"
        case "reminder_failed": return "Reminder not scheduled"
        case "storage": return "Your offline library"
        case "packs": return "Language packs"
        case "recent": return "Clear search history?"
        case "cache": return "Clear temporary cache?"
        case "about": return "About Lexora"
        case "privacy": return "Privacy & local storage"
        default: return "Open-source libraries"
        }
    }

    private var infoMessage: String {
        switch infoKey {
        case "text": return "Lexora follows Dynamic Type. To change reading size, open iOS Settings → Accessibility → Display & Text Size."
        case "notifications": return reminderScheduled ? "Your daily letter is scheduled for 9 AM, local time. Turn it off whenever you wish." : "Receive one quiet reminder at 9 AM, local time. It opens your Word of the Day and works offline."
        case "reminder_permission": return "Notifications are blocked by your device. You can enable them in app settings."
        case "reminder_failed": return "The device could not schedule your daily letter. No reminder was enabled."
        case "storage": return "Saved words, notes, study lists and templates are stored on this device. The bundled dictionary works offline."
        case "packs": return "The English dictionary is bundled. Additional downloadable language packs are not yet supported. The translation view shows only curated available translations."
        case "recent": return "Remove recent searches on this device? Saved words and notes will be kept."
        case "cache": return "Remove temporary files? Saved words, notes and study progress will remain."
        case "about": return "Lexora · Words. Wisdom. Worlds. A quiet offline-first language companion inspired by the English countryside."
        case "privacy": return "Word collections, notes, settings and study progress are kept in local app storage. Search history and temporary files can be cleared separately."
        default: return "Lexora uses SwiftUI, SQLite and a shared C++17 dictionary engine. See the license notices of each external dependency before redistribution."
        }
    }

    @MainActor
    private func refreshReminder() async {
        let center = UNUserNotificationCenter.current()
        let settings = await center.notificationSettings()
        reminderAllowed = [.authorized, .provisional, .ephemeral].contains(settings.authorizationStatus)
        reminderScheduled = await center.pendingNotificationRequests().contains { $0.identifier == reminderID }
    }

    @MainActor
    private func toggleReminder() async {
        let center = UNUserNotificationCenter.current()
        if reminderScheduled {
            center.removePendingNotificationRequests(withIdentifiers: [reminderID])
            center.removeDeliveredNotifications(withIdentifiers: [reminderID])
            reminderScheduled = false
            return
        }
        do {
            let settings = await center.notificationSettings()
            if settings.authorizationStatus == .denied {
                infoKey = "reminder_permission"
                return
            }
            guard try await center.requestAuthorization(options: [.alert, .sound]) else {
                infoKey = "reminder_permission"
                return
            }
            let content = UNMutableNotificationContent()
            content.title = "A little letter from Lexora"
            content.body = "A new word awaits in your library."
            content.sound = .default
            content.userInfo = ["lexoraRoute": "dailyWord"]
            let trigger = UNCalendarNotificationTrigger(dateMatching: DateComponents(hour: 9, minute: 0), repeats: true)
            try await center.add(UNNotificationRequest(identifier: reminderID, content: content, trigger: trigger))
            await refreshReminder()
        } catch { infoKey = "reminder_failed" }
    }

    private func clearTemporaryCache() {
        let manager = FileManager.default
        guard let cache = manager.urls(for: .cachesDirectory, in: .userDomainMask).first,
              let children = try? manager.contentsOfDirectory(at: cache, includingPropertiesForKeys: nil)
        else { return }
        for file in children { try? manager.removeItem(at: file) }
    }

    // MARK: - Theme resolution

    /// Mirror of the web `(resolvedTheme ?? theme) === "dark"` check.
    private var isDark: Bool {
        switch theme.theme {
        case "dark":  return true
        case "light": return false
        default:      return scheme == .dark
        }
    }

    private var themeValueText: String {
        // Web shows "Dark"/"Light" once mounted; SwiftUI has no hydration mismatch
        // so we always show the resolved value.
        isDark ? "Dark" : "Light"
    }

    // MARK: - Profile header

    private var profileHeader: some View {
        HStack(spacing: 16) {
            // Avatar (circular, 64pt, primary ring)
            Image(isDark ? "avatar-dark" : "avatar-default")
                .resizable()
                .scaledToFill()
                .frame(width: 64, height: 64)
                .clipShape(Circle())
                .overlay(
                    Circle().stroke(lexiconPalette(scheme).primary.opacity(0.30), lineWidth: 2)
                )
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 4) {
                Text(profileName.isEmpty ? "Curious Soul" : profileName)
                    .font(.lexiconDisplay(18, weight: .semibold))
                    .foregroundStyle(lexiconPalette(scheme).foreground)
                Text("Your private literary companion")
                    .font(.lexiconBody(12))
                    .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                HStack(spacing: 16) {
                    statLabel(value: vm.savedWordIds.count, label: "saved")
                    statLabel(value: vm.recentSearches.count, label: "recent")
                }
                .padding(.top, 2)
            }
            Spacer(minLength: 0)
        }
        .padding(16)
        .background(lexiconPalette(scheme).card)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(lexiconPalette(scheme).border, lineWidth: 1)
        )
        .shadow(color: Color.black.opacity(0.04), radius: 4, x: 0, y: 2)
    }

    private func statLabel(value: Int, label: String) -> some View {
        HStack(spacing: 4) {
            Text("\(value)")
                .font(.lexiconBody(11, weight: .semibold))
                .foregroundStyle(lexiconPalette(scheme).foreground)
            Text(label)
                .font(.lexiconBody(11))
                .foregroundStyle(lexiconPalette(scheme).mutedForeground)
        }
    }

    // MARK: - Footer

    private var footer: some View {
        VStack(spacing: 4) {
            HStack(spacing: 6) {
                Image(systemName: "heart.fill")
                    .font(.system(size: 11, weight: .regular))
                    .foregroundStyle(lexiconPalette(scheme).accent)
                Text("Crafted in the spirit of the Cotswolds")
                    .font(.lexiconBody(11))
                    .foregroundStyle(lexiconPalette(scheme).mutedForeground)
            }
            Text("Lexora · Words. Wisdom. Worlds.")
                .font(.lexiconBody(10))
                .foregroundStyle(lexiconPalette(scheme).mutedForeground.opacity(0.6))
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 24)
        .padding(.bottom, 16)
    }
}

// MARK: - SettingsGroup

private struct SettingsRowSpec: Identifiable {
    let id = UUID()
    let icon: String
    let label: String
    let value: String
    let action: () -> Void
}

private struct SettingsGroup: View {
    let title: String
    let rows: [SettingsRowSpec]
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title.uppercased())
                .font(.lexiconBody(11, weight: .semibold))
                .tracking(1.4)
                .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                .padding(.horizontal, 4)

            VStack(spacing: 0) {
                ForEach(Array(rows.enumerated()), id: \.element.id) { idx, row in
                    SettingsRow(
                        icon: row.icon,
                        label: row.label,
                        value: row.value,
                        isFirst: idx == 0,
                        onClick: row.action
                    )
                }
            }
            .background(lexiconPalette(scheme).card)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .stroke(lexiconPalette(scheme).border, lineWidth: 1)
            )
            .shadow(color: Color.black.opacity(0.04), radius: 4, x: 0, y: 2)
        }
    }
}

// MARK: - SettingsRow

private struct SettingsRow: View {
    let icon: String
    let label: String
    let value: String
    let isFirst: Bool
    let onClick: () -> Void
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Button {
            onClick()
        } label: {
            HStack(spacing: 12) {
                // Icon in a rounded square (primary @ 10% opacity)
                Image(systemName: icon)
                    .font(.system(size: 14, weight: .regular))
                    .foregroundStyle(lexiconPalette(scheme).primary)
                    .frame(width: 32, height: 32)
                    .background(lexiconPalette(scheme).primary.opacity(0.10))
                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))

                Text(label)
                    .font(.lexiconBody(14))
                    .foregroundStyle(lexiconPalette(scheme).foreground)

                Spacer()

                if !value.isEmpty {
                    Text(value)
                        .font(.lexiconBody(12))
                        .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                }

                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .regular))
                    .foregroundStyle(lexiconPalette(scheme).mutedForeground.opacity(0.6))
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .overlay(alignment: .top) {
            if !isFirst {
                Rectangle()
                    .fill(lexiconPalette(scheme).border)
                    .frame(height: 1)
                    .padding(.horizontal, 16)
            }
        }
    }
}

#Preview {
    MoreScreen()
        .environmentObject(LexiconViewModel())
        .environmentObject(LexiconThemeState())
}
