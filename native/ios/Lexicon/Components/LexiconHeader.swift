//
//  LexiconHeader.swift
//  Lexicon
//

import SwiftUI

struct LexiconHeader: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme

    @State private var measuredWidth: CGFloat = 390
    private var reference: CGFloat? { homeNight ? measuredWidth : nil }
    private var pageInset: CGFloat { reference.map { min(32, max(12, $0 * 30 / 591)) } ?? 16 }
    private var crestWidth: CGFloat { reference.map { min(62, max(31, $0 * 62 / 591)) } ?? (homeEditorial ? 36 : 42) }
    private var crestHeight: CGFloat { reference.map { min(57, max(29, $0 * 57 / 591)) } ?? (homeEditorial ? 36 : 40) }
    private var avatarSize: CGFloat { reference.map { min(49, max(28, $0 * 49 / 591)) } ?? (homeEditorial ? 32 : 36) }
    private var brandSize: CGFloat { reference.map { min(29, max(16, $0 * 29 / 591)) } ?? (homeEditorial ? 19 : 21) }
    private var taglineSize: CGFloat { reference.map { min(11, max(8, $0 * 11 / 591)) } ?? (homeEditorial ? 8 : 9) }
    private var symbolSize: CGFloat { reference.map { min(25, max(15, $0 * 25 / 591)) } ?? 18 }
    private var gap: CGFloat { reference.map { min(9, max(4, $0 * 8 / 591)) } ?? 8 }
    private var isDark: Bool { scheme == .dark }
    private var homeNight: Bool { isDark && homeEditorial }
    private var homeEditorial: Bool { vm.route == .home && !vm.libraryOpen }

    private var iconTint: Color {
        homeNight ? Color(hex: "D0AD75") : (isDark ? LexiconColors.accentDark.opacity(0.90) : LexiconColors.foreground.opacity(0.72))
    }

    private var wordmarkColor: Color {
        isDark ? LexiconColors.foregroundDark : LexiconColors.primary
    }

    private var taglineColor: Color {
        homeNight ? Color(hex: "C9BDA9") : (isDark ? LexiconColors.foregroundDark.opacity(0.76) : LexiconColors.foreground.opacity(0.70))
    }

    private var dotColor: Color {
        isDark ? LexiconColors.highlightDark : LexiconColors.highlight
    }

    var body: some View {
        HStack(spacing: gap) {
            button(action: { vm.setSidebarOpen(true) }, label: LexiconAccessibilityLabels.menu) {
                Image(systemName: "line.3.horizontal")
                    .font(.system(size: symbolSize, weight: .light))
                    .foregroundStyle(iconTint)
            }

            HStack(spacing: gap) {
                Button {
                    UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                    theme.toggle()
                } label: {
                    Image(homeNight ? "ref-home-crest" : (isDark ? "lexicon-mark-dark" : "lexicon-mark"))
                        .resizable()
                        .renderingMode(.original)
                        .scaledToFit()
                        .frame(width: crestWidth, height: crestHeight)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(isDark ? LexiconAccessibilityLabels.themeToggleLight : LexiconAccessibilityLabels.themeToggleDark))

                Button {
                    UIImpactFeedbackGenerator(style: .light).impactOccurred()
                    vm.setActiveTab(.home)
                } label: {
                    VStack(alignment: .leading, spacing: 1) {
                        Text("Lexora")
                            .font(.lexiconDisplay(brandSize, weight: .regular))
                            .tracking(-0.2)
                            .foregroundStyle(wordmarkColor)

                        Text("Words. Wisdom. Worlds.")
                            .font(.lexiconBody(taglineSize))
                            .tracking(0.2)
                            .foregroundStyle(taglineColor)
                    }
                }
                .buttonStyle(.plain)
            }
            .layoutPriority(1)
            .frame(maxWidth: .infinity, alignment: .leading)

            button(action: { vm.navigate(to:.wordOfTheDay,word:LexiconData.featuredWord()) }, label: LexiconAccessibilityLabels.bell) {
                ZStack(alignment: .topTrailing) {
                    Image(systemName: "bell")
                        .font(.system(size: symbolSize, weight: .light))
                        .foregroundStyle(iconTint)
                    Circle()
                        .fill(dotColor)
                        .frame(width: 5.5, height: 5.5)
                        .offset(x: 2.5, y: -2.5)
                        .lexiconDecorative()
                }
            }

            button(action: { vm.openProfile() }, label: LexiconAccessibilityLabels.avatar) {
                Image(homeNight ? "ref-home-avatar" : (isDark ? "avatar-dark" : "avatar-default"))
                    .resizable()
                    .scaledToFill()
                    .frame(width: avatarSize, height: avatarSize)
                    .clipShape(Circle())
                    .overlay(
                        Circle().stroke(
                            isDark ? LexiconColors.accentDark.opacity(0.35) : LexiconColors.foreground.opacity(0.16),
                            lineWidth: 1
                        )
                    )
            }
        }
        .frame(minHeight: 44)
        .padding(.horizontal, pageInset)
        .background {
            GeometryReader { geo in
                Color.clear.onAppear { measuredWidth = geo.size.width }
                    .onChange(of: geo.size.width) { measuredWidth = $0 }
            }
        }
    }

    private func button(
        action: @escaping () -> Void,
        label: String,
        @ViewBuilder content: () -> some View
    ) -> some View {
        Button(action: {
            UIImpactFeedbackGenerator(style: .light).impactOccurred()
            action()
        }) {
            content()
                .frame(width: 34, height: 34)
                .lexiconMinTouchTarget()
        }
        .accessibilityLabel(Text(label))
        .accessibilityAddTraits(.isButton)
        .buttonStyle(.plain)
    }
}

// MARK: - Sidebar (application management, opened by the header hamburger)
// Language/device, privacy and preferences only: discovery lives in Explore
// and is deliberately not duplicated here. Restrained botanical ornament,
// no scenic illustration panel.
struct LexiconSidebar: View {
    @EnvironmentObject private var vm: LexiconViewModel
    @EnvironmentObject private var theme: LexiconThemeState
    @Environment(\.colorScheme) private var scheme
    @AppStorage("lexora.profile.name") private var profileName = ""

    private var isDark: Bool { scheme == .dark }
    private func go(_ page: ChildPage) { vm.setSidebarOpen(false); vm.openChild(page) }
    private func goSettings(_ index: Int) { vm.openSettingsPage(index) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 1) {
                        Text("Lexora")
                            .font(.lexiconDisplay(21, weight: .regular))
                            .foregroundStyle(lexiconPalette(scheme).foreground)
                        Text("Your quiet corners")
                            .font(.lexiconBody(9))
                            .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                    }
                    Spacer()
                    BotanicalSprig(color: lexiconPalette(scheme).highlight)
                        .frame(width: 22, height: 22)
                    Button { vm.setSidebarOpen(false) } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 15, weight: .regular))
                            .foregroundStyle(lexiconPalette(scheme).foreground)
                            .frame(width: 44, height: 44)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Text("Close menu"))
                }
                .padding(.bottom, 8)

                Button { vm.openProfile() } label: {
                    HStack(spacing: 10) {
                        Image(isDark ? "avatar-dark" : "avatar-default")
                            .resizable().scaledToFill()
                            .frame(width: 44, height: 44)
                            .clipShape(Circle())
                        VStack(alignment: .leading, spacing: 2) {
                            Text(profileName.isEmpty ? "Curious Soul" : profileName)
                                .font(.lexiconBody(14, weight: .semibold))
                                .foregroundStyle(lexiconPalette(scheme).foreground)
                            Text("\(vm.savedWordIds.count) saved words · On this device")
                                .font(.lexiconBody(9))
                                .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                        }
                        Spacer()
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)

                groupTitle("Language and device")
                row(icon: "externaldrive", label: "Offline language library") { go(ChildPage(kind: .languages, index: 2)) }
                row(icon: "externaldrive.badge.timemachine", label: "Storage & temporary files") { goSettings(3) }
                row(icon: "globe", label: "Language preferences") { goSettings(2) }
                row(icon: "arrow.left.arrow.right", label: "Preferred language pairs") { go(ChildPage(kind: .languages, index: 1)) }
                row(icon: "text.viewfinder", label: "Text selection & sharing") { go(ChildPage(kind: .onboarding, index: 4)) }

                groupTitle("Privacy and personal control")
                row(icon: "lock.shield", label: "Privacy & data controls") { goSettings(4) }
                row(icon: "clock.arrow.circlepath", label: "Activity history") { go(ChildPage(kind: .history, index: 1)) }
                row(icon: "lock", label: "App permissions") { goSettings(4) }

                groupTitle("Application preferences")
                row(icon: "gearshape", label: "Settings") { goSettings(0) }
                row(icon: isDark ? "moon" : "sun.max", label: "Switch to " + (isDark ? "Daylight" : "Moonlight")) { theme.toggle() }
                row(icon: isDark ? "moon" : "sun.max", label: "Appearance & themes") { goSettings(1) }
                row(icon: "eye", label: "Accessibility & reading controls") { goSettings(7) }
                row(icon: "bell", label: "Notifications & reminders") { goSettings(6) }
                row(icon: "questionmark.circle", label: "Help & support") { goSettings(8) }
                row(icon: "leaf", label: "Welcome & setup") { go(ChildPage(kind: .onboarding, index: 0)) }

                Text("No account needed. Your words stay on this device.")
                    .font(.lexiconBody(9))
                    .foregroundStyle(lexiconPalette(scheme).mutedForeground)
                    .padding(.top, 10)
                Spacer(minLength: 24)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 14)
        }
        .frame(width: 300)
        .frame(maxHeight: .infinity)
        .background(lexiconPalette(scheme).card)
    }

    private func groupTitle(_ title: String) -> some View {
        Text(title.uppercased())
            .font(.lexiconBody(8.5, weight: .medium))
            .tracking(1.2)
            .foregroundStyle(lexiconPalette(scheme).primary)
            .padding(.top, 14)
            .padding(.bottom, 4)
    }

    private func row(icon: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .font(.system(size: 15, weight: .regular))
                    .foregroundStyle(lexiconPalette(scheme).primary)
                    .frame(width: 19, alignment: .center)
                Text(label)
                    .font(.lexiconBody(14))
                    .foregroundStyle(lexiconPalette(scheme).foreground)
                    .lineLimit(1)
                Spacer()
            }
            .frame(minHeight: 44)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
