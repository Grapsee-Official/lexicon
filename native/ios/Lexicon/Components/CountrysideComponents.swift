//
//  CountrysideComponents.swift
//  Lexicon
//

import SwiftUI
import UIKit

func countrysideImageName(_ base: String, isDark: Bool, scene: String? = nil) -> String {
    if let scene {
        if !isDark {
            let painting = "paint-light-" + scene
            if UIImage(named: painting) != nil { return painting }
        }
        let reference = "ref-" + (isDark ? "dark-" : "light-") + scene
        if UIImage(named: reference) != nil { return reference }
    }
    let clean = base.replacingOccurrences(of: "_", with: "-")
    let target = isDark ? "\(clean)-dark" : clean
    if UIImage(named: target) != nil { return target }
    return isDark ? "hero-dark" : "hero-light"
}

/// Fit the complete painting while keeping the artwork separate from the UI.
struct CountrysidePainting: View {
    let name: String
    var fadeLeft: CGFloat = 0.12
    var fadeBottom: CGFloat = 0.08
    var alignment: Alignment = .bottomTrailing
    var body: some View {
        GeometryReader { geo in
            let intrinsic = UIImage(named: name)?.size ?? CGSize(width: 1, height: 1)
            let scale = min(geo.size.width / max(1, intrinsic.width), geo.size.height / max(1, intrinsic.height))
            let w = intrinsic.width * scale
            let h = intrinsic.height * scale
            let painting = Image(name).resizable().renderingMode(.original).scaledToFit()
                .frame(width: w, height: h)
            Group {
                if name.hasPrefix("paint-light-") || (fadeLeft == 0 && fadeBottom == 0) {
                    painting
                } else {
                    painting
                        .mask(LinearGradient(stops: [.init(color: fadeLeft > 0 ? .clear : .black, location: 0),
                            .init(color: .black, location: fadeLeft), .init(color: .black, location: 1)],
                            startPoint: .leading, endPoint: .trailing))
                        .mask(LinearGradient(stops: [.init(color: .black, location: 0),
                            .init(color: .black, location: 1 - fadeBottom), .init(color: fadeBottom > 0 ? .clear : .black, location: 1)],
                            startPoint: .top, endPoint: .bottom))
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: alignment)
        }.accessibilityHidden(true).allowsHitTesting(false)
    }
}

struct CountrysideHeroHeader: View {
    let title: String
    let subtitle: String
    let illustrationBase: String
    let onHistoryClick: () -> Void
    var onLogoToggleTheme: () -> Void = {}
    var heroHeight: CGFloat = 146
    var onBack: (() -> Void)? = nil
    var showHistory: Bool = true
    var forceStacked: Bool = false
    var preserveComposition: Bool = false
    var bottomContent: (() -> AnyView)? = nil

    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    private var isDark: Bool { scheme == .dark }
    @State private var measuredWidth: CGFloat = 390
    private var stacked: Bool { forceStacked || dynamicTypeSize >= .xxLarge || measuredWidth < 280 }
    private var height: CGFloat {
        if preserveComposition {
            let size = UIImage(named: artworkName)?.size
            let ratio = size.map { $0.height / max(1, $0.width) } ?? 0.52
            return min(420, max(120, measuredWidth * ratio))
        }
        return min(275, max(112, measuredWidth * (onBack != nil ? 255 : 285) / 832))
    }
    private var overlap: CGFloat { bottomContent == nil ? 0 : min(42, max(24, measuredWidth * 0.085)) }
    private var inset: CGFloat { measuredWidth * 42 / 832 }
    private var titleSize: CGFloat { min(37, max(19, measuredWidth * (title == "Quick Templates" ? 43 : 48) / 832)) }
    private var subtitleSize: CGFloat { min(18, max(11, measuredWidth * 23 / 832)) }
    private var sprigSize: CGFloat { min(38, max(22, measuredWidth * 50 / 832)) }
    private var ink: Color { isDark ? LexiconColors.foregroundDark : Color(hex: "31462F") }

    private var copy: some View {
        VStack(alignment: .leading, spacing: 5) {
            HStack(spacing: 7) {
                if let onBack {
                    Button(action: onBack) {
                        Image(systemName: "chevron.left").font(.system(size: 22)).foregroundStyle(ink)
                            .frame(width: 44, height: 44)
                    }.buttonStyle(.plain).accessibilityLabel("Back")
                } else {
                    Button(action: onLogoToggleTheme) {
                        BotanicalSprig(color: isDark ? LexiconColors.accentDark : LexiconColors.highlight)
                            .frame(width: sprigSize, height: sprigSize)
                    }.buttonStyle(.plain).accessibilityLabel("Switch appearance")
                }
                Text(title).font(.lexiconDisplay(titleSize)).tracking(-0.4)
                    .foregroundStyle(ink).fixedSize(horizontal: false, vertical: true)
            }
            if !subtitle.isEmpty {
                Text(subtitle).font(.lexiconLong(subtitleSize)).foregroundStyle(ink.opacity(0.88))
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
    private var history: some View {
        Button(action: onHistoryClick) {
            Image(systemName: "clock.arrow.circlepath")
                .font(.system(size: min(29, max(18, measuredWidth * 37 / 832)), weight: .regular))
                .foregroundStyle(isDark ? LexiconColors.accentDark : Color(hex: "6C5738"))
                .frame(width: 44, height: 44).contentShape(Rectangle())
        }.buttonStyle(.plain).accessibilityLabel("Search history")
    }
    private var scene: String? {
        if onBack != nil && preserveComposition { return nil }
        switch title {
        case "Notes": return "notes-hero"
        case "Study List": return "study-hero"
        case "Quick Templates": return "templates-hero"
        case "Search": return "search-hero"
        case "Dictionary\nSearch": return "result-hero"
        case "Dictionary": return subtitle.isEmpty ? "detail-hero" : "dictionary-hero"
        default: return nil
        }
    }
    private var artworkName: String { countrysideImageName(illustrationBase, isDark: isDark, scene: scene) }
    private var painting: some View {
        CountrysidePainting(name: artworkName, fadeLeft: preserveComposition ? 0 : 0.14,
                            fadeBottom: preserveComposition ? 0 : 0.12,
                            alignment: preserveComposition ? .center : .bottomTrailing)
    }

    var body: some View {
        Group {
            if stacked {
                VStack(spacing: 0) {
                    copy.padding(.leading, inset).padding(.trailing, inset + (!showHistory || title == "Search" ? 0 : 44)).padding(.top, 12)
                        .overlay(alignment: .topTrailing) { if showHistory && title != "Search" { history.padding(.trailing, inset) } }
                    painting.frame(maxWidth: .infinity, alignment: .trailing).frame(height: height)
                    if let bottomContent { bottomContent() }
                }
            } else {
                VStack(spacing: 0) {
                    copy.frame(width: measuredWidth * (title == "Quick Templates" ? 0.60 : 0.50) - inset, alignment: .leading)
                        .padding(.leading, inset).padding(.top, 12).padding(.bottom, height * 0.06)
                        .frame(maxWidth: .infinity, minHeight: height, alignment: .leading)
                        .overlay(alignment: .topTrailing) { if showHistory && title != "Search" { history.padding(.trailing, inset).padding(.top, 4) } }
                    if let bottomContent { bottomContent() }
                }
                .background(alignment: .topTrailing) {
                    painting.frame(width: measuredWidth * 0.76, height: height + overlap)
                }
            }
        }
        .frame(maxWidth: .infinity)
        .background { GeometryReader { geo in
            Color.clear.onAppear { measuredWidth = geo.size.width }
                .onChange(of: geo.size.width) { measuredWidth = $0 }
        } }
    }
}

struct CountrysideSearchPill: View {
    @Binding var text: String
    let placeholder: String
    var onSubmit: () -> Void = {}
    var showCameraMic: Bool = false
    var showFilter: Bool = false
    var showMicOnly: Bool = false
    var onFilterClick: () -> Void = {}

    @Environment(\.colorScheme) private var scheme
    @FocusState private var searchFocused: Bool
    private var isDark: Bool { scheme == .dark }

    var body: some View {
        let iconTint = isDark ? LexiconColors.accentDark : LexiconColors.foreground.opacity(0.65)

        HStack(spacing: 9) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 15, weight: .regular))
                .foregroundStyle(iconTint)

            TextField(placeholder, text: $text)
                .font(.lexiconBody(13.5))
                .foregroundStyle(lexiconPalette(scheme).foreground)
                .focused($searchFocused)
                .submitLabel(.search)
                .onSubmit { onSubmit() }

            if !text.isEmpty {
                Button {
                    text = ""
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 9.5, weight: .semibold))
                        .foregroundStyle(lexiconPalette(scheme).foreground)
                        .frame(width: 19, height: 19)
                        .background(lexiconPalette(scheme).border)
                        .clipShape(Circle())
                }
                .buttonStyle(.plain)
            }

            if showCameraMic || showMicOnly {
                LexiconSearchInputButtons(iconSize: showMicOnly ? 16 : 14.5,
                                          tint: iconTint, includeCamera: showCameraMic,
                                          targetSize: showMicOnly ? 26 : nil) { captured in
                    text = captured
                }
            }

            if showFilter {
                Rectangle()
                    .fill(lexiconPalette(scheme).border)
                    .frame(width: 1, height: 15)
                Button(action: onFilterClick) {
                    Image(systemName: "slider.horizontal.3")
                        .font(.system(size: 14.5))
                        .foregroundStyle(iconTint)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 15)
        .padding(.vertical, 8)
        .frame(minHeight: 42)
        .background(isDark ? lexiconPalette(scheme).searchPill : Color(hex: "FFF4E2"))
        .clipShape(Capsule())
        .overlay(Capsule().stroke(lexiconPalette(scheme).border, lineWidth: 1))
        .shadow(color: isDark ? .clear : LexiconColors.foreground.opacity(0.09), radius: 5, x: 0, y: 2)
    }
}

struct CountrysideFilterPills: View {
    let items: [(label: String, systemIcon: String?)]
    let selected: String
    let onSelect: (String) -> Void

    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    private var compact: Bool { dynamicTypeSize <= .large }
    private var isDark: Bool { scheme == .dark }

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: compact ? 6 : 7) {
                ForEach(items, id: \.label) { item in
                    let active = item.label == selected
                    let bg: Color = active
                        ? (isDark ? LexiconColors.accentDark : LexiconColors.primary)
                        : lexiconPalette(scheme).card
                    let fg: Color = active
                        ? (isDark ? LexiconColors.backgroundDark : .white)
                        : lexiconPalette(scheme).foreground.opacity(0.86)

                    Button {
                        UIImpactFeedbackGenerator(style: .light).impactOccurred()
                        onSelect(item.label)
                    } label: {
                        HStack(spacing: compact ? 4 : 5) {
                            if let ic = item.systemIcon {
                                Image(systemName: ic)
                                    .font(.system(size: 11, weight: .regular))
                            }
                            Text(item.label)
                                .font(.lexiconBody(compact ? 10.5 : 11.5, weight: active ? .medium : .regular))
                        }
                        .foregroundStyle(fg)
                        .padding(.horizontal, compact ? 9 : 13)
                        .padding(.vertical, 6)
                        .background(bg)
                        .clipShape(Capsule())
                        .overlay(
                            Capsule().stroke(
                                active ? Color.clear : lexiconPalette(scheme).border,
                                lineWidth: 1
                            )
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 16)
        }
    }
}

struct BotanicalSectionTitle: View {
    let title: String
    var sprigAfterTitle: Bool = false
    var actionLabel: String? = "View all"
    var isClearAction: Bool = false
    var onAction: () -> Void = {}

    @Environment(\.colorScheme) private var scheme
    private var isDark: Bool { scheme == .dark }

    var body: some View {
        let sprigColor = isDark ? LexiconColors.accentDark : LexiconColors.highlight
        let actionColor = isDark ? LexiconColors.accentDark : LexiconColors.foreground.opacity(0.76)

        HStack {
            HStack(spacing: 6) {
                if !sprigAfterTitle {
                    BotanicalSprig(color: sprigColor)
                        .frame(width: 16, height: 16)
                }
                Text(title)
                    .font(.lexiconDisplay(18, weight: .regular))
                    .tracking(-0.2)
                    .foregroundStyle(lexiconPalette(scheme).foreground)
                if sprigAfterTitle {
                    BotanicalSprig(color: sprigColor)
                        .frame(width: 16, height: 16)
                }
            }

            Spacer(minLength: 6)

            if let action = actionLabel {
                Button(action: onAction) {
                    HStack(spacing: 4) {
                        Text(action)
                            .font(.lexiconBody(11))
                        Image(systemName: isClearAction ? "trash" : "arrow.right")
                            .font(.system(size: 10.5, weight: .medium))
                    }
                    .foregroundStyle(actionColor)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 16)
    }
}

struct CountrysideQuoteBanner: View {
    let quote: String
    var attribution: String = "Lexora"
    var illustrationBase: String = "ill-banner-bridge"
    private var quoteScene: String? {
        switch quote {
        case "A well-written note is a small step towards wisdom.": return "notes-quote"
        case "Knowledge is a journey, not a destination.": return "study-quote"
        case "Better words. A brighter mind.": return "templates-quote"
        case "A word is a doorway to a bigger world.": return "search-quote"
        case "Words are doors to new worlds.": return "dictionary-books"
        case "Sometimes, the best things in life are found by chance.": return "detail-quote"
        case "Discover the beauty in every word.": return "result-quote"
        default: return nil
        }
    }

    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var measuredWidth: CGFloat = 350
    private var isDark: Bool { scheme == .dark }
    private var cardBg: Color { isDark ? LexiconColors.cardDark.opacity(0.32) : .clear }
    private var ratio: CGFloat {
        switch quoteScene {
        case "search-quote": return 0.30
        case "detail-quote": return 0.203
        case "dictionary-books": return 0.27
        case "result-quote": return 0.24
        case "study-quote": return 0.232
        default: return 0.245
        }
    }
    private var bannerHeight: CGFloat { min(180, max(64, measuredWidth * ratio)) }
    private var stacked: Bool { dynamicTypeSize >= .xxLarge || measuredWidth < 260 }
    private var paintingName: String {
        countrysideImageName(illustrationBase, isDark: isDark, scene: quoteScene)
    }
    private var usesWatercolorMaster: Bool { paintingName.hasPrefix("paint-light-") }
    private var painting: some View {
        Image(paintingName)
            .resizable().renderingMode(.original).scaledToFit()
            .accessibilityHidden(true).allowsHitTesting(false)
    }
    private var copy: some View {
        VStack(spacing: 6) {
            Text("“\(quote)”")
                .font(.lexiconLong(min(20, max(12, measuredWidth * 0.037))).italic())
                .foregroundStyle(isDark ? LexiconColors.foregroundDark : Color(hex: "243B37"))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            Text("— \(attribution) —").font(.lexiconLong(11))
                .foregroundStyle(isDark ? LexiconColors.accentDark : LexiconColors.primary)
        }
    }
    var body: some View {
        Group {
            if stacked {
                VStack(spacing: 0) {
                    copy.frame(maxWidth: .infinity).padding(16)
                    painting.frame(maxWidth: .infinity, alignment: .trailing)
                        .frame(height: min(180, max(90, measuredWidth * 0.36)))
                }
            } else {
                copy.frame(width: max(1, measuredWidth * 0.55 - 20))
                    .padding(.leading, 19).padding(.trailing, 5).padding(.vertical, 6)
                    .frame(minHeight: bannerHeight)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background {
                        GeometryReader { geo in
                            CountrysidePainting(name: paintingName, fadeLeft: 0.24, fadeBottom: 0)
                                .frame(width: geo.size.width * (usesWatercolorMaster ? 1 : 0.72), height: geo.size.height)
                                .frame(maxWidth: .infinity, alignment: .trailing)
                        }.allowsHitTesting(false)
                        .overlay(alignment: .bottomLeading) {
                            if !usesWatercolorMaster {
                                BotanicalSprig(color: (isDark ? LexiconColors.accentDark : LexiconColors.primary).opacity(0.62))
                                    .frame(width: min(48, max(24, measuredWidth * 0.10)), height: min(48, max(24, measuredWidth * 0.10)))
                                    .padding(5).allowsHitTesting(false)
                            }
                        }
                    }
            }
        }
        .frame(maxWidth: .infinity)
        .background(cardBg)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
            .stroke(isDark ? lexiconPalette(scheme).border : LexiconColors.highlight.opacity(0.27), lineWidth: 1))
        .background {
            GeometryReader { geo in
                Color.clear.onAppear { measuredWidth = geo.size.width }
                    .onChange(of: geo.size.width) { measuredWidth = $0 }
            }
        }
    }
}


/// Responsive night-sky ornament, drawn as real editable SwiftUI vectors.
/// Matches the normalized star positions in Android's NocturneAtmosphere.
struct NocturneAtmosphere: View {
    private let sparks: [(CGFloat, CGFloat, CGFloat)] = [
        (0.54, 0.10, 0.90), (0.60, 0.22, 0.68),
        (0.67, 0.08, 0.58), (0.76, 0.18, 1.00),
        (0.86, 0.09, 0.70), (0.94, 0.26, 0.66),
        (0.57, 0.37, 0.52), (0.71, 0.33, 0.79),
        (0.83, 0.39, 0.55), (0.96, 0.47, 0.85),
        (0.64, 0.53, 0.74), (0.76, 0.60, 0.56),
        (0.89, 0.66, 0.88), (0.53, 0.72, 0.48),
        (0.69, 0.82, 0.75), (0.82, 0.89, 0.52)
    ]

    var body: some View {
        Canvas { context, size in
            let lantern = Color(hex: "F0D89A")
            let moonlitBlue = Color(hex: "BBD0D0")
            for (index, spark) in sparks.enumerated() {
                let center = CGPoint(x: size.width * spark.0, y: size.height * spark.1)
                let strength = Double(spark.2)
                let radius: CGFloat = index.isMultiple(of: 4) ? 1.5 : 0.85
                let glow = Path(ellipseIn: CGRect(
                    x: center.x - radius * 7, y: center.y - radius * 7,
                    width: radius * 14, height: radius * 14
                ))
                context.fill(glow, with: .color(lantern.opacity(0.045 * strength)))
                let point = Path(ellipseIn: CGRect(
                    x: center.x - radius, y: center.y - radius,
                    width: radius * 2, height: radius * 2
                ))
                let ink = index.isMultiple(of: 3) ? lantern : moonlitBlue
                context.fill(point, with: .color(ink.opacity(0.54 * strength)))
                if index.isMultiple(of: 4) {
                    let arm = 5 * spark.2
                    var glimmer = Path()
                    glimmer.move(to: CGPoint(x: center.x - arm, y: center.y))
                    glimmer.addLine(to: CGPoint(x: center.x + arm, y: center.y))
                    glimmer.move(to: CGPoint(x: center.x, y: center.y - arm))
                    glimmer.addLine(to: CGPoint(x: center.x, y: center.y + arm))
                    context.stroke(glimmer, with: .color(lantern.opacity(0.36)),
                                   style: StrokeStyle(lineWidth: 0.6, lineCap: .round))
                }
            }

            // Star positions use the same normalized mathematics as Compose.
            for index in 0..<64 {
                let x = 0.48 + CGFloat((index * 37) % 97) / 96 * 0.50
                let y = 0.04 + CGFloat((index * 41) % 89) / 88 * 0.78
                let radius = 0.32 + CGFloat(index % 4) * 0.11
                let dot = Path(ellipseIn: CGRect(
                    x: size.width * x - radius, y: size.height * y - radius,
                    width: radius * 2, height: radius * 2
                ))
                let tone = index.isMultiple(of: 5) ? lantern : moonlitBlue
                context.fill(dot, with: .color(tone.opacity(0.14 + Double(index % 3) * 0.055)))
            }
        }
        .accessibilityHidden(true)
        .allowsHitTesting(false)
    }
}


/// Cross-platform vector material: paper/ink wash, never a repeating bitmap.
struct CountrysideMaterialOverlay: View {
    let isDark: Bool

    var body: some View {
        Canvas { context, size in
            let pigment = isDark ? Color(hex: "8B99A0") : Color(hex: "B08A52")
            let wash = isDark ? Color(hex: "334A5E") : Color(hex: "E0A95D")
            let side = min(size.width, size.height)
            guard side > 0 else { return }
            func fraction(_ i: Int, _ salt: Int) -> CGFloat {
                let n = ((Int64(i + 1) * 73856093) ^ (Int64(salt) * 19349663)) & 0x7fffffff
                return CGFloat((n * 48271) % 2147483647) / 2147483647
            }
            if !isDark {
                let full = Path(CGRect(origin: .zero, size: size))
                context.fill(full, with: .radialGradient(
                    Gradient(colors: [Color(hex: "FFFAEF").opacity(0.72), .clear]),
                    center: CGPoint(x: size.width * 0.51, y: size.height * 0.46),
                    startRadius: 0, endRadius: size.height * 0.57))
                for i in 0..<46 {
                    let x = fraction(i, 4), y = fraction(i, 7)
                    let edge = min(1, abs(x - 0.5) * 2)
                    let center = CGPoint(x: size.width * x, y: size.height * y)
                    let radius = side * (0.035 + fraction(i, 19) * 0.17)
                    let field = Path(ellipseIn: CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2))
                    context.fill(field, with: .radialGradient(
                        Gradient(colors: [wash.opacity(Double(0.015 + edge * 0.08)), .clear]),
                        center: center, startRadius: 0, endRadius: radius))
                }
            }
            for i in 0..<(isDark ? 650 : 1800) {
                let x = fraction(i, 11) * size.width, y = fraction(i, 31) * size.height
                let length = 0.65 + fraction(i, 37) * 1.4
                var fiber = Path()
                fiber.move(to: CGPoint(x: x, y: y))
                fiber.addLine(to: CGPoint(x: x + length, y: y + length * (fraction(i, 43) - 0.5)))
                context.stroke(fiber, with: .color(pigment.opacity(isDark ? 0.035 : 0.065)), style: StrokeStyle(lineWidth: 0.35, lineCap: .round))
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

/// Native-vector lantern halos: consistent with the Android night scene.
struct CottageWindowGlow: View {
    var body: some View {
        Canvas { context, size in
            let points: [(CGFloat, CGFloat)] = [
                (0.80, 0.69), (0.855, 0.67), (0.88, 0.74)
            ]
            for (x, y) in points {
                let c = CGPoint(x: size.width * x, y: size.height * y)
                let rings: [(CGFloat, Color, Double)] = [
                    (15, Color(hex: "F0D89A"), 0.085),
                    (5, Color(hex: "D4A45A"), 0.23),
                    (1.25, Color(hex: "F0D89A"), 0.72)
                ]
                for (radius, pigment, alpha) in rings {
                    context.fill(
                        Path(ellipseIn: CGRect(
                            x: c.x - radius, y: c.y - radius,
                            width: radius * 2, height: radius * 2)),
                        with: .color(pigment.opacity(alpha))
                    )
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}
