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

/// Explore — curated gateway replacing More as a primary destination.
/// Five editorial sections only; settings/privacy/profile live in the Sidebar
/// and Profile, and the internal 67-entry registry is no longer exposed here.
struct ExploreScreen: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @AppStorage("lexora.profile.interests") private var interests = ""
    private var shortcuts:[SettingsRowSpec] {
        let chosen = Set(interests.split(separator:"|").map(String.init))
        let all:[(String,SettingsRowSpec)] = [("Reading",SettingsRowSpec(icon:"books.vertical",label:"Reading Library",value:"Books",action:{ vm.openChild(ChildPage(kind:.readingLibrary,index:0)) })),
            ("Writing",SettingsRowSpec(icon:"pencil.and.outline",label:"Writing Studio",value:"Drafts",action:{ vm.openChild(ChildPage(kind:.writingStudio,index:0)) })),
            ("Translation",SettingsRowSpec(icon:"character.bubble",label:"Translation Studio",value:"Local words",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:0)) })),
            ("Communication",SettingsRowSpec(icon:"bubble.left.and.bubble.right",label:"Conversation Translator",value:"Letter by letter",action:{ vm.openChild(ChildPage(kind:.conversation,index:0)) })),
            ("Study",SettingsRowSpec(icon:"list.bullet",label:"Personal Study Plan",value:"",action:{ vm.openChild(ChildPage(kind:.studyList,index:3)) }))]
        return all.filter { chosen.contains($0.0) }.map { $0.1 }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 24) {
                PaintedHeading(title: "Explore", artwork: "explore-hero", hero: true)
                if !shortcuts.isEmpty { SettingsGroup(title:"Your favourite corners",rows:shortcuts) }
                SettingsGroup(artwork: "explore-bridge-letters", title:"Language & Communication",rows:[
                    SettingsRowSpec(icon:"character.bubble",label:"Translation Studio",value:"Local words",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:0)) }),
                    SettingsRowSpec(icon:"bubble.left.and.bubble.right",label:"Conversation Translator",value:"Letter by letter",action:{ vm.openChild(ChildPage(kind:.conversation,index:0)) }),
                    SettingsRowSpec(icon:"camera",label:"Camera Translator",value:"On this device",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:1)) }),
                    SettingsRowSpec(icon:"doc.text",label:"Document Translation Import",value:"Import a file",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:3)) }),
                    SettingsRowSpec(icon:"globe",label:"Language Explorer",value:"36 languages",action:{ vm.openChild(ChildPage(kind:.languages,index:0)) }),
                    SettingsRowSpec(icon:"arrow.left.arrow.right",label:"Language Pair Manager",value:"Your directions",action:{ vm.openChild(ChildPage(kind:.languages,index:1)) }),
                    SettingsRowSpec(icon:"text.viewfinder",label:"Selected Text Companion",value:"Paste or select text",action:{ vm.openChild(ChildPage(kind:.translationStudio,index:5)) }),
                ])
                SettingsGroup(artwork: "explore-dictionaries", title:"Words & Expressions",rows:[
                    SettingsRowSpec(icon:"quote.bubble",label:"Phrase & Idiom Explorer",value:"Expressions",action:{ vm.openChild(ChildPage(kind:.idiom,index:0)) }),
                    SettingsRowSpec(icon:"character.book.closed",label:"Words in other languages",value:"Where recorded",action:{ vm.navigate(to:.expandedExploration) }),
                    SettingsRowSpec(icon:"calendar",label:"Word of the Day",value:"Daily word",action:{ vm.navigate(to:.wordOfTheDay) }),
                    SettingsRowSpec(icon:"square.grid.2x2",label:"Explore Categories",value:"Subjects",action:{ vm.navigate(to:.categoryDirectory) }),
                    SettingsRowSpec(icon:"puzzlepiece.extension",label:"Word Builder",value:"Try a word",action:{ vm.openChild(ChildPage(kind:.wordActions,index:2), word:LexiconData.featuredWord()) }),
                ])
                SettingsGroup(artwork: "explore-writing-desk", title:"Writing & Expression",rows:[
                    SettingsRowSpec(icon:"pencil.and.outline",label:"Writing Studio",value:"Your drafts",action:{ vm.openChild(ChildPage(kind:.writingStudio,index:0)) }),
                    SettingsRowSpec(icon:"pencil",label:"Draft Editor",value:"Blank manuscript",action:{ vm.openChild(ChildPage(kind:.draftEditor,index:0)) }),
                ])
                SettingsGroup(artwork: "explore-open-book-riverside", title:"Reading & Literature",rows:[
                    SettingsRowSpec(icon:"books.vertical",label:"Reading Library",value:"Books",action:{ vm.openChild(ChildPage(kind:.readingLibrary,index:0)) }),
                    SettingsRowSpec(icon:"building.columns",label:"From the Library",value:"Articles",action:{ vm.openLibrary() }),
                    SettingsRowSpec(icon:"textformat.size",label:"Reading Preferences",value:"Typography",action:{ vm.openChild(ChildPage(kind:.readingLibrary,index:7)) }),
                ])
                SettingsGroup(artwork: "explore-study-garden", title:"Learning & Practice",rows:[
                    SettingsRowSpec(icon:"rectangle.on.rectangle",label:"Flashcards & Practice",value:"Review",action:{ vm.openChild(ChildPage(kind:.practice,index:0)) }),
                    SettingsRowSpec(icon:"list.bullet",label:"Study Lists",value:"Your lists",action:{ vm.navigate(to:.studyLists) }),
                    SettingsRowSpec(icon:"chart.bar",label:"Learning Progress",value:"Progress",action:{ vm.openChild(ChildPage(kind:.studyList,index:2)) }),
                    SettingsRowSpec(icon:"calendar",label:"Personal Study Plan",value:"Goals & plan",action:{ vm.openChild(ChildPage(kind:.studyList,index:3)) }),
                    SettingsRowSpec(icon:"speaker.wave.2",label:"Pronunciation Studio",value:"Hear a word",action:{ vm.openChild(ChildPage(kind:.wordActions,index:1), word:LexiconData.featuredWord()) }),
                ])
                footer
            }
            .padding(.horizontal, 16)
            .padding(.top, 12)
            .padding(.bottom, 160)
        }
        .background(lexiconPalette(scheme).background)
    }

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

/// Legacy alias retained so any existing caller keeps resolving.
struct MoreScreen: View {
    var body: some View { ExploreScreen() }
}

/// Profile — local, offline identity (avatar destination).
/// Summary over existing ViewModel state; editing reuses WelcomeForm mode 5
/// (display name, languages, interests, discoveries) rather than duplicating it.
struct ProfileView: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @AppStorage("lexora.profile.name") private var profileName = ""
    private var isDark: Bool { scheme == .dark }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            profileHeader
            HStack(spacing: 12) {
                Text("\(vm.favoriteWordIds.count) favourites · \(vm.notes.count) notes · \(vm.studyLists.count) study lists · \(vm.todayStudiedWords)/\(vm.todayGoalWords) studied today · \(vm.dayStreak)-day streak")
                    .font(.lexiconBody(12))
                    .foregroundStyle(lexiconPalette(scheme).foreground)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Watercolor(scene: "profile-library-card", height: 66)
                    .frame(maxWidth: 126)
            }
            Text("A local profile, not an online account. Nothing leaves this device.")
                .font(.lexiconBody(12))
                .foregroundStyle(lexiconPalette(scheme).primary)
            Button("Appearance & Themes") { vm.openSettingsPage(1) }
                .buttonStyle(.bordered)
            WelcomeForm(mode: 5)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var profileHeader: some View {
        HStack(spacing: 16) {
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

}

// MARK: - SettingsGroup

private struct SettingsRowSpec: Identifiable {
    let id = UUID()
    let icon: String
    let label: String
    let value: String
    let action: () -> Void
}

struct Watercolor: View {
    let scene: String
    let height: CGFloat
    @Environment(\.quietArtwork) private var quietArtwork
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Image((scheme == .dark ? "paint-dark-" : "paint-light-") + scene)
            .resizable().renderingMode(.original).scaledToFit()
            .frame(maxWidth: .infinity).frame(height: quietArtwork ? height * 0.60 : height)
            .accessibilityHidden(true)
    }
}

private struct PaintedHeading: View {
    let title: String
    let artwork: String?
    var hero = false
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var typeSize

    private var label: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(.lexiconDisplay(hero ? 28 : 18, weight: .semibold))
                .foregroundStyle(lexiconPalette(scheme).foreground)
                .accessibilityAddTraits(.isHeader)
            if hero {
                Text("Paths worth discovering")
                    .font(.lexiconBody(12))
                    .foregroundStyle(lexiconPalette(scheme).mutedForeground)
            }
        }
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    var body: some View {
        Group {
            if let artwork {
                let art = Watercolor(scene: artwork, height: hero ? 146 : 82)
                ViewThatFits(in: .horizontal) {
                    if typeSize < .xxLarge {
                        HStack(spacing: 8) {
                            label.frame(minWidth: hero ? 112 : 145)
                            art.frame(minWidth: hero ? 154 : 112, maxWidth: hero ? 218 : 154)
                        }
                    }
                    VStack(spacing: 4) { label; art }
                }
            } else {
                label
            }
        }
        .padding(.horizontal, 4)
    }
}

private struct SettingsGroup: View {
    var artwork: String? = nil
    let title: String
    let rows: [SettingsRowSpec]
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            PaintedHeading(title: title, artwork: artwork)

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
