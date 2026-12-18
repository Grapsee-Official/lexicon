//
//  CountrysideComponents.swift
//  Lexicon
//

import SwiftUI
import UIKit

func countrysideImageName(_ base: String, isDark: Bool, scene: String? = nil) -> String {
    if let scene {
        let painting = (isDark ? "paint-dark-" : "paint-light-") + scene
        if UIImage(named: painting) != nil { return painting }
        let reference = "ref-" + (isDark ? "dark-" : "light-") + scene
        if UIImage(named: reference) != nil { return reference }
    }
    let clean = base.replacingOccurrences(of: "_", with: "-")
    let target = isDark ? "\(clean)-dark" : clean
    if UIImage(named: target) != nil { return target }
    return isDark ? "hero-dark" : "hero-light"
}

extension View {
    func paperWash(_ clearUntil: CGFloat, _ fullAt: CGFloat) -> some View {
        mask(LinearGradient(stops: [
            .init(color: .clear, location: clearUntil),
            .init(color: .black.opacity(0.24), location: (clearUntil + fullAt) / 2),
            .init(color: .black, location: fullAt)
        ], startPoint: .leading, endPoint: .trailing))
    }
}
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
                if fadeLeft == 0 && fadeBottom == 0 {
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
    var frontispiece: Int? = nil
    var showPainting = true
    var bottomContent: (() -> AnyView)? = nil

    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.quietArtwork) private var quietArtwork
    private var isDark: Bool { scheme == .dark }
    @State private var measuredWidth: CGFloat = 390
    private var stacked: Bool { !showPainting || (artworkName.hasPrefix("paint-") && measuredWidth < 320) || quietArtwork || forceStacked || dynamicTypeSize >= .xxLarge || measuredWidth < 280 }
    private var height:CGFloat { quietArtwork ? min(180,max(66,fullHeight*0.55)) : fullHeight }
    private var fullHeight: CGFloat {
        if frontispiece != nil { return min(360,max(120,measuredWidth*280/640)) }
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
                .frame(width: 44, height: 44)
                .background(Circle().fill(Color(hex: isDark ? "0F1622" : "FFF6E6").opacity(0.8)))
                .contentShape(Rectangle())
        }.buttonStyle(.plain).accessibilityLabel("Search history")
    }
    private var scene: String? {
        if onBack != nil && preserveComposition { return nil }
        switch title {
        case "Collections": return "collections-hero"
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
    @ViewBuilder private var painting: some View {
        if let frontispiece { HeritageFrontispiece(scene:frontispiece) }
        else { CountrysidePainting(name: artworkName, fadeLeft: preserveComposition || artworkName.hasPrefix("paint-") ? 0 : 0.14,
                            fadeBottom: preserveComposition || artworkName.hasPrefix("paint-") ? 0 : 0.12,
                            alignment: preserveComposition ? .center : .bottomTrailing) }
    }

    var body: some View {
        Group {
            if stacked {
                VStack(spacing: 0) {
                    copy.padding(.leading, inset).padding(.trailing, inset + (!showHistory || title == "Search" ? 0 : 44)).padding(.top, 12)
                        .overlay(alignment: .topTrailing) { if showHistory && title != "Search" { history.padding(.trailing, inset) } }
                    if showPainting { painting.frame(maxWidth: .infinity, alignment: .trailing).frame(height: height) }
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
                    painting.frame(width: measuredWidth * 0.73, height: height + overlap)
                        .paperWash(title == "Quick Templates" ? 0.39 : 0.25,
                                   title == "Quick Templates" ? 0.62 : 0.49)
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
                            Text(item.label == "Favorites" ? "Favourites" : item.label)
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
        case "A collection of words is a collection of worlds.": return "collections-quote"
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
    private var usesWatercolorMaster: Bool { paintingName.hasPrefix("paint-") }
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
                            CountrysidePainting(name: paintingName, fadeLeft: usesWatercolorMaster ? 0 : 0.24, fadeBottom: 0)
                                .frame(width: geo.size.width * 0.67, height: geo.size.height)
                                .paperWash(0.25, 0.52)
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


// MARK: Original editable vector engravings, master artwork/vector/heritage-frontispieces.json
private struct EngravingShape { let path:String; let fill:String; let stroke:String; let width:CGFloat }
private struct EngravingPlacement { let object:String; let x:CGFloat; let y:CGFloat; let w:CGFloat; let h:CGFloat }
private struct EngravingScene { let setting:String; let items:[EngravingPlacement] }
private struct EngravingLayer { let path:Path; let fill:String; let stroke:String; let width:CGFloat; let background:Bool }
private let engravingObjects:[String:[EngravingShape]] = [
    "bookIndex": [
        EngravingShape(path:"M 10 18 L 78 18 Q 87 18 87 26 L 87 85 L 14 88 Q 8 86 8 80 Z",fill:"leather",stroke:"ink",width:0.9),
        EngravingShape(path:"M 15 20 L 74 20 L 74 80 L 15 84 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 19 25 L 68 25 L 68 76 L 19 79 Z",fill:"light",stroke:"gold",width:0.6),
        EngravingShape(path:"M 74 26 L 91 25 L 91 34 L 74 34 Z",fill:"rose",stroke:"ink",width:0.6),
        EngravingShape(path:"M 74 40 L 96 40 L 96 49 L 74 49 Z",fill:"sage",stroke:"ink",width:0.6),
        EngravingShape(path:"M 74 55 L 89 55 L 89 65 L 74 65 Z",fill:"gold",stroke:"ink",width:0.6),
        EngravingShape(path:"M 24 32 L 62 32 M 24 40 L 55 40 M 24 48 L 62 48 M 24 56 L 58 56 M 24 64 L 61 64",fill:"",stroke:"muted",width:0.9),
        EngravingShape(path:"M 9 18 L 14 20 L 14 83 M 12 90 L 88 87",fill:"",stroke:"gold",width:0.9)
    ],
    "botanicalTwin": [
        EngravingShape(path:"M 48 94 Q 38 60 17 15 M 49 94 Q 57 57 83 13",fill:"",stroke:"leaf",width:1.4),
        EngravingShape(path:"M 35 60 Q 14 62 12 41 Q 28 42 35 60 Z",fill:"sage",stroke:"ink",width:0.7),
        EngravingShape(path:"M 28 44 Q 28 20 10 15 Q 9 34 28 44 Z",fill:"leaf",stroke:"ink",width:0.7),
        EngravingShape(path:"M 39 76 Q 18 81 11 64 Q 31 60 39 76 Z",fill:"sage",stroke:"ink",width:0.7),
        EngravingShape(path:"M 65 54 Q 81 56 93 35 Q 72 37 65 54 Z",fill:"sage",stroke:"ink",width:0.7),
        EngravingShape(path:"M 72 37 Q 73 16 91 8 Q 94 25 72 37 Z",fill:"leaf",stroke:"ink",width:0.7),
        EngravingShape(path:"M 56 78 Q 78 80 87 62 Q 67 59 56 78 Z",fill:"sage",stroke:"ink",width:0.7),
        EngravingShape(path:"M 30 82 Q 52 89 72 81 L 65 88 Q 48 94 33 89 Z",fill:"gold",stroke:"ink",width:0.6),
        EngravingShape(path:"M 21 45 L 34 59 M 19 22 L 28 42 M 79 45 L 66 53 M 83 18 L 73 35 M 17 67 L 38 75 M 80 65 L 57 77",fill:"",stroke:"gold",width:0.55)
    ],
    "balance": [
        EngravingShape(path:"M 46 13 L 54 13 L 54 85 L 46 85 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 31 85 Q 50 77 69 85 L 74 93 L 26 93 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 9 30 Q 30 23 50 30 Q 70 35 91 30",fill:"",stroke:"gold",width:2.1),
        EngravingShape(path:"M 18 28 L 5 63 M 18 28 L 31 63 M 81 31 L 67 66 M 81 31 L 95 66",fill:"",stroke:"ink",width:0.8),
        EngravingShape(path:"M 3 63 Q 18 77 33 63 Z",fill:"gold",stroke:"ink",width:0.9),
        EngravingShape(path:"M 65 66 Q 81 80 97 66 Z",fill:"gold",stroke:"ink",width:0.9),
        EngravingShape(path:"M 44 11 Q 50 2 56 11 L 54 18 L 46 18 Z",fill:"gold",stroke:"ink",width:0.7),
        EngravingShape(path:"M 39 89 L 62 89 M 48 23 L 48 78",fill:"",stroke:"gold",width:0.6)
    ],
    "rootChart": [
        EngravingShape(path:"M 9 7 L 91 7 L 91 93 L 9 93 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 15 13 L 85 13 L 85 87 L 15 87 Z",fill:"light",stroke:"gold",width:0.6),
        EngravingShape(path:"M 50 83 C 49 66 49 51 50 22 M 50 63 Q 34 55 24 35 M 50 53 Q 67 45 76 27 M 50 41 Q 39 34 35 21",fill:"",stroke:"wood",width:1.5),
        EngravingShape(path:"M 50 22 Q 38 12 50 15 Q 62 12 50 22 Z",fill:"sage",stroke:"ink",width:0.6),
        EngravingShape(path:"M 24 35 Q 12 31 20 23 Q 33 23 24 35 Z",fill:"sage",stroke:"ink",width:0.6),
        EngravingShape(path:"M 76 27 Q 70 18 82 17 Q 88 25 76 27 Z",fill:"sage",stroke:"ink",width:0.6),
        EngravingShape(path:"M 35 21 Q 25 18 29 13 Q 39 11 35 21 Z",fill:"leaf",stroke:"ink",width:0.6),
        EngravingShape(path:"M 50 72 L 35 82 M 50 72 L 64 82 M 50 76 L 45 85 M 50 76 L 56 85",fill:"",stroke:"wood",width:1),
        EngravingShape(path:"M 18 69 L 34 69 M 65 65 L 82 65 M 18 75 L 28 75 M 70 71 L 82 71",fill:"",stroke:"muted",width:0.65)
    ],
    "quotationSlip": [
        EngravingShape(path:"M 12 20 L 88 12 L 91 81 L 15 89 Z",fill:"paper",stroke:"ink",width:0.9),
        EngravingShape(path:"M 20 27 L 80 21 L 83 74 L 23 80 Z",fill:"light",stroke:"gold",width:0.6),
        EngravingShape(path:"M 28 40 Q 21 32 29 29 L 33 31 Q 27 34 31 37 L 34 37 L 34 43 L 28 43 Z",fill:"ink",stroke:"",width:0),
        EngravingShape(path:"M 39 39 Q 32 31 40 28 L 44 30 Q 38 33 42 36 L 45 36 L 45 42 L 39 42 Z",fill:"ink",stroke:"",width:0),
        EngravingShape(path:"M 29 52 L 74 48 M 29 59 L 70 55 M 30 66 L 74 62",fill:"",stroke:"muted",width:0.8),
        EngravingShape(path:"M 70 69 L 75 69 Q 80 78 72 80 L 69 78 Q 74 75 70 73 Z",fill:"ink",stroke:"",width:0),
        EngravingShape(path:"M 14 22 L 89 14 M 17 85 L 89 78",fill:"",stroke:"gold",width:0.8)
    ],
    "libraryStamp": [
        EngravingShape(path:"M 27 65 L 73 65 L 80 82 L 80 91 L 20 91 L 20 82 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 31 65 Q 31 50 40 43 L 40 31 Q 27 24 36 13 Q 50 3 64 13 Q 73 24 60 31 L 60 43 Q 69 50 69 65 Z",fill:"leather",stroke:"ink",width:0.9),
        EngravingShape(path:"M 23 82 L 77 82 L 77 88 L 23 88 Z",fill:"gold",stroke:"ink",width:0.6),
        EngravingShape(path:"M 37 19 Q 50 11 63 19 M 44 38 L 56 38 M 35 60 L 65 60",fill:"",stroke:"gold",width:0.8),
        EngravingShape(path:"M 7 93 L 93 93 L 93 97 L 7 97 Z",fill:"ink",stroke:"ink",width:0.6)
    ],
    "bookmarkRibbon": [
        EngravingShape(path:"M 27 7 L 73 7 L 73 94 L 50 76 L 27 94 Z",fill:"rose",stroke:"ink",width:0.9),
        EngravingShape(path:"M 33 13 L 67 13 L 67 83 L 50 70 L 33 83 Z",fill:"",stroke:"gold",width:0.8),
        EngravingShape(path:"M 50 26 Q 39 37 50 48 Q 61 37 50 26 Z",fill:"gold",stroke:"ink",width:0.6),
        EngravingShape(path:"M 50 48 L 50 65 M 50 59 Q 39 51 37 58 Q 43 64 50 64 M 50 57 Q 61 49 63 56 Q 57 62 50 62",fill:"",stroke:"gold",width:0.8),
        EngravingShape(path:"M 31 8 L 69 8 M 29 91 L 50 74 L 71 91",fill:"",stroke:"light",width:0.55)
    ],
    "cardPacket": [
        EngravingShape(path:"M 16 16 L 80 12 L 88 80 L 24 88 Z",fill:"shade",stroke:"ink",width:0.8),
        EngravingShape(path:"M 10 27 L 75 18 L 84 86 L 20 95 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 19 9 L 89 21 L 79 87 L 9 75 Z",fill:"light",stroke:"ink",width:0.8),
        EngravingShape(path:"M 24 16 L 83 26 L 74 80 L 15 70 Z",fill:"",stroke:"gold",width:0.7),
        EngravingShape(path:"M 30 30 L 73 37 M 28 39 L 67 46 M 26 48 L 70 55 M 24 57 L 58 63",fill:"",stroke:"muted",width:0.9),
        EngravingShape(path:"M 17 45 L 84 56 L 81 65 L 15 54 Z",fill:"sage",stroke:"ink",width:0.7),
        EngravingShape(path:"M 46 49 Q 53 45 59 52 Q 59 59 53 61 Q 46 60 46 49 Z",fill:"gold",stroke:"ink",width:0.7)
    ],
    "openBook": [
        EngravingShape(path:"M 4 31 Q 28 21 50 34 Q 75 21 96 31 L 97 85 Q 74 78 50 91 Q 28 80 3 85 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 8 25 Q 29 16 50 28 Q 72 16 92 25 L 92 80 Q 71 73 50 86 Q 28 74 8 80 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 50 28 Q 46 56 50 86 Q 54 56 50 28 Z",fill:"shade",stroke:"ink",width:0.8),
        EngravingShape(path:"M 13 34 Q 28 28 44 36 M 56 36 Q 73 28 86 34",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 13 41 Q 28 35 44 43 M 56 43 Q 73 35 86 41",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 13 48 Q 28 42 44 50 M 56 50 Q 73 42 86 48",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 13 55 Q 28 49 44 57 M 56 57 Q 73 49 86 55",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 13 62 Q 28 56 44 64 M 56 64 Q 73 56 86 62",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 13 69 Q 28 63 36 71 M 56 71 Q 73 63 77 69",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 4 81 Q 28 77 50 88 Q 75 77 96 81",fill:"",stroke:"gold",width:1.2),
        EngravingShape(path:"M 48 30 L 53 30 L 53 83 L 58 94 L 52 90 L 48 95 Z",fill:"rose",stroke:"gold",width:0.4)
    ],
    "letter": [
        EngravingShape(path:"M 5 29 L 95 31 L 92 83 L 8 81 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 7 32 L 50 62 L 93 34 M 8 80 L 36 53 M 92 83 L 64 54",fill:"",stroke:"muted",width:1),
        EngravingShape(path:"M 42 61 C 42 57.136 45.584 54 50 54 C 54.416 54 58 57.136 58 61 C 58 64.864 54.416 68 50 68 C 45.584 68 42 64.864 42 61 Z",fill:"rose",stroke:"gold",width:0.65),
        EngravingShape(path:"M 46 61 L 49 56 L 54 60 L 50 66 Z",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 12 29 L 88 32 M 12 76 L 20 69 M 85 77 L 76 70",fill:"",stroke:"gold",width:0.65)
    ],
    "scroll": [
        EngravingShape(path:"M 19 12 L 80 12 Q 91 15 88 27 Q 84 35 73 31 L 73 80 Q 84 77 89 85 Q 91 96 77 96 L 21 96 Q 11 94 12 82 Q 13 76 22 77 L 22 29 Q 8 31 8 20 Q 8 12 19 12 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 19 12 Q 30 16 23 29 M 73 31 Q 66 24 78 17 M 22 77 Q 30 85 20 96 M 73 80 Q 69 88 77 96",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 35 L 65 35",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 43 L 60 43",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 51 L 65 51",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 59 L 60 59",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 67 L 65 67",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 75 L 60 75",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 48 82 L 55 77 L 62 81 L 58 87 L 52 88 Z",fill:"gold",stroke:"ink",width:0.8)
    ],
    "quill": [
        EngravingShape(path:"M 11 93 C 32 63 42 24 92 5 C 87 29 77 51 48 62 L 36 77 L 32 67 Z",fill:"light",stroke:"ink",width:0.8),
        EngravingShape(path:"M 11 93 C 31 71 49 43 90 7",fill:"",stroke:"ink",width:1.2),
        EngravingShape(path:"M 29 70 Q 36 51 35 44 M 39 60 Q 49 40 48 31 M 47 49 Q 57 29 61 20 M 54 39 L 76 17 M 33 66 Q 55 64 65 54 M 47 49 Q 70 46 78 35 M 58 36 Q 80 30 86 20",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 11 93 L 17 84 L 21 87 Z",fill:"ink",stroke:"ink",width:0.8)
    ],
    "inkwell": [
        EngravingShape(path:"M 19 91 C 19 88.792 32.888 87 50 87 C 67.112 87 81 88.792 81 91 C 81 93.208 67.112 95 50 95 C 32.888 95 19 93.208 19 91 Z",fill:"shade",stroke:"",width:0),
        EngravingShape(path:"M 26 43 Q 15 55 16 83 Q 50 96 84 83 Q 86 55 74 43 L 66 35 L 66 23 L 34 23 L 34 35 Z",fill:"sky",stroke:"ink",width:0.8),
        EngravingShape(path:"M 23 58 Q 50 51 78 58 L 78 79 Q 50 88 22 79 Z",fill:"ink",stroke:"ink",width:0.8),
        EngravingShape(path:"M 30 45 L 36 36 L 36 27 L 45 27 L 45 37 L 39 47 Q 26 59 26 76 L 21 76 Q 21 57 30 45 Z",fill:"light",stroke:"",width:0),
        EngravingShape(path:"M 31 23 C 31 19.688 39.512 17 50 17 C 60.488 17 69 19.688 69 23 C 69 26.312 60.488 29 50 29 C 39.512 29 31 26.312 31 23 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 38 23 C 38 21.344 43.376 20 50 20 C 56.624 20 62 21.344 62 23 C 62 24.656 56.624 26 50 26 C 43.376 26 38 24.656 38 23 Z",fill:"ink",stroke:"ink",width:0.65),
        EngravingShape(path:"M 31 68 L 31 79 M 70 62 L 74 77 M 29 87 Q 50 91 71 86",fill:"",stroke:"gold",width:0.65)
    ],
    "books": [
        EngravingShape(path:"M 8 72 L 82 66 L 94 72 L 92 89 L 18 94 L 7 88 Z",fill:"rose",stroke:"ink",width:0.8),
        EngravingShape(path:"M 20 76 L 91 74 L 90 86 L 20 90 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 22 80 L 88 78 M 22 85 L 88 83",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 10 77 L 18 80 M 10 84 L 18 87",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 13 50 L 77 44 L 89 50 L 87 67 L 23 72 L 12 66 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 25 54 L 86 52 L 85 64 L 25 68 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 27 58 L 83 56 M 27 63 L 83 61",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 15 55 L 23 58 M 15 62 L 23 65",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 18 28 L 72 22 L 84 28 L 82 45 L 28 50 L 17 44 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 30 32 L 81 30 L 80 42 L 30 46 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 32 36 L 78 34 M 32 41 L 78 39",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 20 33 L 28 36 M 20 40 L 28 43",fill:"",stroke:"gold",width:1.5)
    ],
    "boundBook": [
        EngravingShape(path:"M 15 11 L 78 9 L 86 17 L 87 89 L 24 93 L 15 86 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 24 17 L 80 16 L 81 86 L 24 89 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 25 13 L 82 12 L 82 83 L 25 87 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 29 18 L 77 17 L 77 78 L 30 82 Z",fill:"",stroke:"gold",width:1.2),
        EngravingShape(path:"M 15 11 L 25 13 L 25 87 L 15 86 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 15 24 L 25 25 M 15 38 L 25 39 M 15 66 L 25 67 M 15 79 L 25 80",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 40 45 Q 52 32 66 44 Q 53 61 40 45 Z M 52 37 L 52 55 M 47 44 L 57 44",fill:"",stroke:"gold",width:1.1)
    ],
    "spectacles": [
        EngravingShape(path:"M 5 54 C 5 44.616 14.408 37 26 37 C 37.592 37 47 44.616 47 54 C 47 63.384 37.592 71 26 71 C 14.408 71 5 63.384 5 54 Z",fill:"light",stroke:"ink",width:0.65),
        EngravingShape(path:"M 54 54 C 54 44.616 63.408 37 75 37 C 86.592 37 96 44.616 96 54 C 96 63.384 86.592 71 75 71 C 63.408 71 54 63.384 54 54 Z",fill:"light",stroke:"ink",width:0.65),
        EngravingShape(path:"M 8 54 C 8 46.272 16.064 40 26 40 C 35.936 40 44 46.272 44 54 C 44 61.728 35.936 68 26 68 C 16.064 68 8 61.728 8 54 Z",fill:"",stroke:"gold",width:1.6),
        EngravingShape(path:"M 57 54 C 57 46.272 65.064 40 75 40 C 84.936 40 93 46.272 93 54 C 93 61.728 84.936 68 75 68 C 65.064 68 57 61.728 57 54 Z",fill:"",stroke:"gold",width:1.6),
        EngravingShape(path:"M 47 51 Q 50 43 54 51 M 5 48 L 1 30 Q 1 26 9 22 M 95 48 L 99 29 Q 98 25 92 22",fill:"",stroke:"gold",width:2),
        EngravingShape(path:"M 13 53 Q 15 42 25 43 M 63 53 Q 65 42 75 43",fill:"",stroke:"paper",width:1.5)
    ],
    "lantern": [
        EngravingShape(path:"M 36 19 Q 26 0 50 2 Q 74 0 64 19",fill:"",stroke:"gold",width:2),
        EngravingShape(path:"M 37 18 L 63 18 L 70 29 L 30 29 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 28 30 L 72 30 L 82 43 L 18 43 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 25 43 L 75 43 L 69 85 L 31 85 Z",fill:"light",stroke:"gold",width:1.4),
        EngravingShape(path:"M 49 54 C 41 68 41 74 50 78 C 62 71 56 62 49 54 Z",fill:"flame",stroke:"",width:0),
        EngravingShape(path:"M 35 43 L 39 85 M 65 43 L 61 85 M 25 62 L 75 62",fill:"",stroke:"gold",width:1.6),
        EngravingShape(path:"M 28 85 L 72 85 L 81 94 L 19 94 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 32 90 L 68 90",fill:"",stroke:"gold",width:1.3)
    ],
    "candle": [
        EngravingShape(path:"M 16 91 C 16 87.688 31.232 85 50 85 C 68.768 85 84 87.688 84 91 C 84 94.312 68.768 97 50 97 C 31.232 97 16 94.312 16 91 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 21 87 L 79 87 L 80 91 Q 50 99 20 91 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 39 37 L 62 37 L 62 86 Q 50 90 39 86 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 39 38 Q 44 33 48 39 Q 54 45 62 37 L 61 53 Q 55 46 51 58 L 47 47 L 43 48 Z",fill:"light",stroke:"ink",width:0.8),
        EngravingShape(path:"M 50 33 L 50 41",fill:"",stroke:"ink",width:1),
        EngravingShape(path:"M 50 6 C 58 19 61 26 50 33 C 39 26 44 17 50 6 Z",fill:"flame",stroke:"gold",width:0.6),
        EngravingShape(path:"M 50 17 Q 54 27 50 31 Q 46 27 50 17 Z",fill:"light",stroke:"",width:0)
    ],
    "fern": [
        EngravingShape(path:"M 48 96 Q 56 61 48 11",fill:"",stroke:"leaf",width:1.4),
        EngravingShape(path:"M 49 26 Q 38 13 31 10 Q 34 23 49 26 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 49 23 Q 59 9 67 8 Q 64 21 49 23 Z",fill:"leaf",stroke:"sage",width:0.5),
        EngravingShape(path:"M 51.524 36 Q 40.524 23 32.524 20 Q 36.524 33 51.524 36 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 51.524 33 Q 61.524 19 70.524 18 Q 66.524 31 51.524 33 Z",fill:"leaf",stroke:"sage",width:0.5),
        EngravingShape(path:"M 51.728 46 Q 40.728 33 31.728 30 Q 36.728 43 51.728 46 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 51.728 43 Q 61.728 29 71.728 28 Q 66.728 41 51.728 43 Z",fill:"leaf",stroke:"sage",width:0.5),
        EngravingShape(path:"M 49.423 56 Q 38.423 43 28.423 40 Q 34.423 53 49.423 56 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 49.423 53 Q 59.423 39 70.423 38 Q 64.423 51 49.423 53 Z",fill:"leaf",stroke:"sage",width:0.5),
        EngravingShape(path:"M 46.73 66 Q 35.73 53 24.73 50 Q 31.73 63 46.73 66 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 46.73 63 Q 56.73 49 68.73 48 Q 61.73 61 46.73 63 Z",fill:"leaf",stroke:"sage",width:0.5),
        EngravingShape(path:"M 46.123 76 Q 35.123 63 23.123 60 Q 31.123 73 46.123 76 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 46.123 73 Q 56.123 59 69.123 58 Q 61.123 71 46.123 73 Z",fill:"leaf",stroke:"sage",width:0.5),
        EngravingShape(path:"M 48.162 86 Q 37.162 73 24.162 70 Q 33.162 83 48.162 86 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 48.162 83 Q 58.162 69 72.162 68 Q 63.162 81 48.162 83 Z",fill:"leaf",stroke:"sage",width:0.5)
    ],
    "flowers": [
        EngravingShape(path:"M 49 97 Q 47 61 26 23 M 49 97 Q 57 54 70 12 M 49 97 Q 30 78 11 57 M 49 97 Q 65 78 91 48 M 49 97 Q 50 56 48 37",fill:"",stroke:"leaf",width:1.4),
        EngravingShape(path:"M 43 76 Q 26 65 17 68 Q 23 81 43 76 Z M 53 70 Q 74 57 84 62 Q 76 75 53 70 Z M 43 55 Q 28 42 22 47 Q 27 60 43 55 Z M 56 53 Q 71 42 80 44 Q 72 56 56 53 Z",fill:"sage",stroke:"leaf",width:0.8),
        EngravingShape(path:"M 28.4 23 C 28.4 20.847 29.789 19.1 31.5 19.1 C 33.211 19.1 34.6 20.847 34.6 23 C 34.6 25.153 33.211 26.9 31.5 26.9 C 29.789 26.9 28.4 25.153 28.4 23 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 26.329 27.3 C 26.329 25.147 27.718 23.4 29.429 23.4 C 31.14 23.4 32.529 25.147 32.529 27.3 C 32.529 29.453 31.14 31.2 29.429 31.2 C 27.718 31.2 26.329 29.453 26.329 27.3 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 21.676 28.362 C 21.676 26.209 23.065 24.462 24.776 24.462 C 26.487 24.462 27.876 26.209 27.876 28.362 C 27.876 30.515 26.487 32.262 24.776 32.262 C 23.065 32.262 21.676 30.515 21.676 28.362 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 17.945 25.386 C 17.945 23.234 19.333 21.486 21.045 21.486 C 22.756 21.486 24.145 23.234 24.145 25.386 C 24.145 27.539 22.756 29.286 21.045 29.286 C 19.333 29.286 17.945 27.539 17.945 25.386 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 17.945 20.614 C 17.945 18.461 19.333 16.714 21.045 16.714 C 22.756 16.714 24.145 18.461 24.145 20.614 C 24.145 22.766 22.756 24.514 21.045 24.514 C 19.333 24.514 17.945 22.766 17.945 20.614 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 21.676 17.638 C 21.676 15.485 23.065 13.738 24.776 13.738 C 26.487 13.738 27.876 15.485 27.876 17.638 C 27.876 19.791 26.487 21.538 24.776 21.538 C 23.065 21.538 21.676 19.791 21.676 17.638 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 26.329 18.7 C 26.329 16.547 27.718 14.8 29.429 14.8 C 31.14 14.8 32.529 16.547 32.529 18.7 C 32.529 20.853 31.14 22.6 29.429 22.6 C 27.718 22.6 26.329 20.853 26.329 18.7 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 22.5 23 C 22.5 21.068 24.068 19.5 26 19.5 C 27.932 19.5 29.5 21.068 29.5 23 C 29.5 24.932 27.932 26.5 26 26.5 C 24.068 26.5 22.5 24.932 22.5 23 Z",fill:"gold",stroke:"wood",width:0.5),
        EngravingShape(path:"M 72.4 12 C 72.4 9.847 73.789 8.1 75.5 8.1 C 77.211 8.1 78.6 9.847 78.6 12 C 78.6 14.153 77.211 15.9 75.5 15.9 C 73.789 15.9 72.4 14.153 72.4 12 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 70.329 16.3 C 70.329 14.147 71.718 12.4 73.429 12.4 C 75.14 12.4 76.529 14.147 76.529 16.3 C 76.529 18.453 75.14 20.2 73.429 20.2 C 71.718 20.2 70.329 18.453 70.329 16.3 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 65.676 17.362 C 65.676 15.209 67.065 13.462 68.776 13.462 C 70.487 13.462 71.876 15.209 71.876 17.362 C 71.876 19.515 70.487 21.262 68.776 21.262 C 67.065 21.262 65.676 19.515 65.676 17.362 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 61.945 14.386 C 61.945 12.234 63.333 10.486 65.045 10.486 C 66.756 10.486 68.145 12.234 68.145 14.386 C 68.145 16.539 66.756 18.286 65.045 18.286 C 63.333 18.286 61.945 16.539 61.945 14.386 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 61.945 9.614 C 61.945 7.461 63.333 5.714 65.045 5.714 C 66.756 5.714 68.145 7.461 68.145 9.614 C 68.145 11.766 66.756 13.514 65.045 13.514 C 63.333 13.514 61.945 11.766 61.945 9.614 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 65.676 6.638 C 65.676 4.485 67.065 2.738 68.776 2.738 C 70.487 2.738 71.876 4.485 71.876 6.638 C 71.876 8.791 70.487 10.538 68.776 10.538 C 67.065 10.538 65.676 8.791 65.676 6.638 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 70.329 7.7 C 70.329 5.547 71.718 3.8 73.429 3.8 C 75.14 3.8 76.529 5.547 76.529 7.7 C 76.529 9.853 75.14 11.6 73.429 11.6 C 71.718 11.6 70.329 9.853 70.329 7.7 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 66.5 12 C 66.5 10.068 68.068 8.5 70 8.5 C 71.932 8.5 73.5 10.068 73.5 12 C 73.5 13.932 71.932 15.5 70 15.5 C 68.068 15.5 66.5 13.932 66.5 12 Z",fill:"gold",stroke:"wood",width:0.5),
        EngravingShape(path:"M 13.4 57 C 13.4 54.847 14.789 53.1 16.5 53.1 C 18.211 53.1 19.6 54.847 19.6 57 C 19.6 59.153 18.211 60.9 16.5 60.9 C 14.789 60.9 13.4 59.153 13.4 57 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 11.329 61.3 C 11.329 59.147 12.718 57.4 14.429 57.4 C 16.14 57.4 17.529 59.147 17.529 61.3 C 17.529 63.453 16.14 65.2 14.429 65.2 C 12.718 65.2 11.329 63.453 11.329 61.3 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 6.676 62.362 C 6.676 60.209 8.065 58.462 9.776 58.462 C 11.487 58.462 12.876 60.209 12.876 62.362 C 12.876 64.515 11.487 66.262 9.776 66.262 C 8.065 66.262 6.676 64.515 6.676 62.362 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 2.945 59.386 C 2.945 57.234 4.333 55.486 6.045 55.486 C 7.756 55.486 9.145 57.234 9.145 59.386 C 9.145 61.539 7.756 63.286 6.045 63.286 C 4.333 63.286 2.945 61.539 2.945 59.386 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 2.945 54.614 C 2.945 52.461 4.333 50.714 6.045 50.714 C 7.756 50.714 9.145 52.461 9.145 54.614 C 9.145 56.766 7.756 58.514 6.045 58.514 C 4.333 58.514 2.945 56.766 2.945 54.614 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 6.676 51.638 C 6.676 49.485 8.065 47.738 9.776 47.738 C 11.487 47.738 12.876 49.485 12.876 51.638 C 12.876 53.791 11.487 55.538 9.776 55.538 C 8.065 55.538 6.676 53.791 6.676 51.638 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 11.329 52.7 C 11.329 50.547 12.718 48.8 14.429 48.8 C 16.14 48.8 17.529 50.547 17.529 52.7 C 17.529 54.853 16.14 56.6 14.429 56.6 C 12.718 56.6 11.329 54.853 11.329 52.7 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 7.5 57 C 7.5 55.068 9.068 53.5 11 53.5 C 12.932 53.5 14.5 55.068 14.5 57 C 14.5 58.932 12.932 60.5 11 60.5 C 9.068 60.5 7.5 58.932 7.5 57 Z",fill:"gold",stroke:"wood",width:0.5),
        EngravingShape(path:"M 93.4 48 C 93.4 45.847 94.789 44.1 96.5 44.1 C 98.211 44.1 99.6 45.847 99.6 48 C 99.6 50.153 98.211 51.9 96.5 51.9 C 94.789 51.9 93.4 50.153 93.4 48 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 91.329 52.3 C 91.329 50.147 92.718 48.4 94.429 48.4 C 96.14 48.4 97.529 50.147 97.529 52.3 C 97.529 54.453 96.14 56.2 94.429 56.2 C 92.718 56.2 91.329 54.453 91.329 52.3 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 86.676 53.362 C 86.676 51.209 88.065 49.462 89.776 49.462 C 91.487 49.462 92.876 51.209 92.876 53.362 C 92.876 55.515 91.487 57.262 89.776 57.262 C 88.065 57.262 86.676 55.515 86.676 53.362 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 82.945 50.386 C 82.945 48.234 84.333 46.486 86.045 46.486 C 87.756 46.486 89.145 48.234 89.145 50.386 C 89.145 52.539 87.756 54.286 86.045 54.286 C 84.333 54.286 82.945 52.539 82.945 50.386 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 82.945 45.614 C 82.945 43.461 84.333 41.714 86.045 41.714 C 87.756 41.714 89.145 43.461 89.145 45.614 C 89.145 47.766 87.756 49.514 86.045 49.514 C 84.333 49.514 82.945 47.766 82.945 45.614 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 86.676 42.638 C 86.676 40.485 88.065 38.738 89.776 38.738 C 91.487 38.738 92.876 40.485 92.876 42.638 C 92.876 44.791 91.487 46.538 89.776 46.538 C 88.065 46.538 86.676 44.791 86.676 42.638 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 91.329 43.7 C 91.329 41.547 92.718 39.8 94.429 39.8 C 96.14 39.8 97.529 41.547 97.529 43.7 C 97.529 45.853 96.14 47.6 94.429 47.6 C 92.718 47.6 91.329 45.853 91.329 43.7 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 87.5 48 C 87.5 46.068 89.068 44.5 91 44.5 C 92.932 44.5 94.5 46.068 94.5 48 C 94.5 49.932 92.932 51.5 91 51.5 C 89.068 51.5 87.5 49.932 87.5 48 Z",fill:"gold",stroke:"wood",width:0.5),
        EngravingShape(path:"M 50.4 37 C 50.4 34.847 51.789 33.1 53.5 33.1 C 55.211 33.1 56.6 34.847 56.6 37 C 56.6 39.153 55.211 40.9 53.5 40.9 C 51.789 40.9 50.4 39.153 50.4 37 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 48.329 41.3 C 48.329 39.147 49.718 37.4 51.429 37.4 C 53.14 37.4 54.529 39.147 54.529 41.3 C 54.529 43.453 53.14 45.2 51.429 45.2 C 49.718 45.2 48.329 43.453 48.329 41.3 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 43.676 42.362 C 43.676 40.209 45.065 38.462 46.776 38.462 C 48.487 38.462 49.876 40.209 49.876 42.362 C 49.876 44.515 48.487 46.262 46.776 46.262 C 45.065 46.262 43.676 44.515 43.676 42.362 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 39.945 39.386 C 39.945 37.234 41.333 35.486 43.045 35.486 C 44.756 35.486 46.145 37.234 46.145 39.386 C 46.145 41.539 44.756 43.286 43.045 43.286 C 41.333 43.286 39.945 41.539 39.945 39.386 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 39.945 34.614 C 39.945 32.461 41.333 30.714 43.045 30.714 C 44.756 30.714 46.145 32.461 46.145 34.614 C 46.145 36.766 44.756 38.514 43.045 38.514 C 41.333 38.514 39.945 36.766 39.945 34.614 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 43.676 31.638 C 43.676 29.485 45.065 27.738 46.776 27.738 C 48.487 27.738 49.876 29.485 49.876 31.638 C 49.876 33.791 48.487 35.538 46.776 35.538 C 45.065 35.538 43.676 33.791 43.676 31.638 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 48.329 32.7 C 48.329 30.547 49.718 28.8 51.429 28.8 C 53.14 28.8 54.529 30.547 54.529 32.7 C 54.529 34.853 53.14 36.6 51.429 36.6 C 49.718 36.6 48.329 34.853 48.329 32.7 Z",fill:"light",stroke:"gold",width:0.3),
        EngravingShape(path:"M 44.5 37 C 44.5 35.068 46.068 33.5 48 33.5 C 49.932 33.5 51.5 35.068 51.5 37 C 51.5 38.932 49.932 40.5 48 40.5 C 46.068 40.5 44.5 38.932 44.5 37 Z",fill:"gold",stroke:"wood",width:0.5)
    ],
    "vase": [
        EngravingShape(path:"M 35 46 L 65 46 L 63 57 Q 82 68 73 86 Q 65 97 50 97 Q 35 97 27 86 Q 18 68 37 57 Z",fill:"sky",stroke:"ink",width:0.8),
        EngravingShape(path:"M 34 46 C 34 43.792 41.168 42 50 42 C 58.832 42 66 43.792 66 46 C 66 48.208 58.832 50 50 50 C 41.168 50 34 48.208 34 46 Z",fill:"paper",stroke:"ink",width:0.65),
        EngravingShape(path:"M 32 70 Q 49 82 70 69 M 29 79 Q 50 91 73 78",fill:"",stroke:"gold",width:1),
        EngravingShape(path:"M 50 46 Q 43 25 27 10 M 50 46 Q 58 25 73 7 M 48 42 L 47 3",fill:"",stroke:"leaf",width:1.5),
        EngravingShape(path:"M 41 29 Q 25 20 18 24 Q 26 36 41 29 Z M 57 28 Q 75 17 82 22 Q 77 35 57 28 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 20 10 C 20 6.688 23.136 4 27 4 C 30.864 4 34 6.688 34 10 C 34 13.312 30.864 16 27 16 C 23.136 16 20 13.312 20 10 Z",fill:"rose",stroke:"gold",width:0.65),
        EngravingShape(path:"M 66 7 C 66 3.688 69.136 1 73 1 C 76.864 1 80 3.688 80 7 C 80 10.312 76.864 13 73 13 C 69.136 13 66 10.312 66 7 Z",fill:"light",stroke:"gold",width:0.65),
        EngravingShape(path:"M 42 3 C 42 0.24 44.24 -2 47 -2 C 49.76 -2 52 0.24 52 3 C 52 5.76 49.76 8 47 8 C 44.24 8 42 5.76 42 3 Z",fill:"light",stroke:"gold",width:0.65)
    ],
    "compass": [
        EngravingShape(path:"M 11 54 C 11 32.472 28.472 15 50 15 C 71.528 15 89 32.472 89 54 C 89 75.528 71.528 93 50 93 C 28.472 93 11 75.528 11 54 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 16 54 C 16 35.232 31.232 20 50 20 C 68.768 20 84 35.232 84 54 C 84 72.768 68.768 88 50 88 C 31.232 88 16 72.768 16 54 Z",fill:"paper",stroke:"ink",width:0.65),
        EngravingShape(path:"M 21 54 C 21 37.992 33.992 25 50 25 C 66.008 25 79 37.992 79 54 C 79 70.008 66.008 83 50 83 C 33.992 83 21 70.008 21 54 Z",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 50 22 L 58 46 L 82 54 L 58 62 L 50 86 L 42 62 L 18 54 L 42 46 Z",fill:"sky",stroke:"ink",width:0.8),
        EngravingShape(path:"M 50 22 L 58 46 L 50 54 L 42 46 Z",fill:"rose",stroke:"ink",width:0.8),
        EngravingShape(path:"M 50 86 L 42 62 L 50 54 L 58 62 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 46 54 C 46 51.792 47.792 50 50 50 C 52.208 50 54 51.792 54 54 C 54 56.208 52.208 58 50 58 C 47.792 58 46 56.208 46 54 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 42 16 L 42 7 Q 50 0 58 7 L 58 16",fill:"",stroke:"gold",width:2),
        EngravingShape(path:"M 50 29 L 50 25",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 62.5 32.349 L 64.5 28.885",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 71.651 41.5 L 75.115 39.5",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 75 54 L 79 54",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 71.651 66.5 L 75.115 68.5",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 62.5 75.651 L 64.5 79.115",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 50 79 L 50 83",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 37.5 75.651 L 35.5 79.115",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 28.349 66.5 L 24.885 68.5",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 25 54 L 21 54",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 28.349 41.5 L 24.885 39.5",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 37.5 32.349 L 35.5 28.885",fill:"",stroke:"ink",width:0.65)
    ],
    "globe": [
        EngravingShape(path:"M 16 43 C 16 23.68 31.232 8 50 8 C 68.768 8 84 23.68 84 43 C 84 62.32 68.768 78 50 78 C 31.232 78 16 62.32 16 43 Z",fill:"sky",stroke:"ink",width:0.65),
        EngravingShape(path:"M 20 27 Q 39 15 45 26 L 41 37 L 28 39 L 32 49 L 19 48 Z M 56 18 L 71 23 L 77 35 L 65 42 L 73 53 L 67 69 L 53 70 L 51 56 L 58 48 L 49 37 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 50 8 C 26 22 26 65 50 78 C 74 65 74 22 50 8 Z M 16 43 L 84 43 M 20 29 Q 50 42 80 29 M 20 57 Q 50 45 80 57 M 50 8 L 50 78",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 78 8 Q 110 58 61 82 Q 35 93 19 74",fill:"",stroke:"gold",width:2.5),
        EngravingShape(path:"M 50 82 L 50 93 M 27 97 L 74 97",fill:"",stroke:"wood",width:3),
        EngravingShape(path:"M 27 95 C 27 93.344 37.304 92 50 92 C 62.696 92 73 93.344 73 95 C 73 96.656 62.696 98 50 98 C 37.304 98 27 96.656 27 95 Z",fill:"wood",stroke:"ink",width:0.65)
    ],
    "map": [
        EngravingShape(path:"M 5 20 L 31 10 L 64 20 L 95 8 L 95 79 L 64 91 L 31 81 L 5 92 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 31 10 L 31 81 M 64 20 L 64 91",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 8 47 Q 25 32 40 46 Q 53 58 65 42 Q 80 33 92 52",fill:"",stroke:"sky",width:3),
        EngravingShape(path:"M 10 25 L 23 18 L 29 33 L 17 39 Z M 49 54 L 58 45 L 70 56 L 63 68 L 51 66 Z M 76 17 L 90 12 L 90 28 L 80 32 Z",fill:"sage",stroke:"leaf",width:0.5),
        EngravingShape(path:"M 12 77 L 25 66 L 45 71 L 58 37 L 80 45 L 87 31",fill:"",stroke:"rose",width:1.2),
        EngravingShape(path:"M 9.5 77 C 9.5 75.62 10.62 74.5 12 74.5 C 13.38 74.5 14.5 75.62 14.5 77 C 14.5 78.38 13.38 79.5 12 79.5 C 10.62 79.5 9.5 78.38 9.5 77 Z",fill:"rose",stroke:"ink",width:0.65),
        EngravingShape(path:"M 84.5 31 C 84.5 29.62 85.62 28.5 87 28.5 C 88.38 28.5 89.5 29.62 89.5 31 C 89.5 32.38 88.38 33.5 87 33.5 C 85.62 33.5 84.5 32.38 84.5 31 Z",fill:"rose",stroke:"ink",width:0.65)
    ],
    "clock": [
        EngravingShape(path:"M 25 5 L 75 5 L 79 11 L 78 86 L 89 91 L 89 97 L 11 97 L 11 91 L 22 86 L 21 11 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 30 13 L 70 13 L 73 49 L 28 49 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 31 31 C 31 20.512 39.512 12 50 12 C 60.488 12 69 20.512 69 31 C 69 41.488 60.488 50 50 50 C 39.512 50 31 41.488 31 31 Z",fill:"paper",stroke:"ink",width:0.65),
        EngravingShape(path:"M 50 16 L 50 13",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 57.5 18.01 L 59 15.412",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 62.99 23.5 L 65.588 22",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 65 31 L 68 31",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 62.99 38.5 L 65.588 40",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 57.5 43.99 L 59 46.588",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 50 46 L 50 49",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 42.5 43.99 L 41 46.588",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 37.01 38.5 L 34.412 40",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 35 31 L 32 31",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 37.01 23.5 L 34.412 22",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 42.5 18.01 L 41 15.412",fill:"",stroke:"ink",width:0.65),
        EngravingShape(path:"M 50 31 L 50 19 M 50 31 L 61 35",fill:"",stroke:"ink",width:1.7),
        EngravingShape(path:"M 48 31 C 48 29.896 48.896 29 50 29 C 51.104 29 52 29.896 52 31 C 52 32.104 51.104 33 50 33 C 48.896 33 48 32.104 48 31 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 32 54 L 68 54 L 68 85 L 32 85 Z",fill:"sky",stroke:"ink",width:0.8),
        EngravingShape(path:"M 50 55 L 50 75",fill:"",stroke:"gold",width:1.4),
        EngravingShape(path:"M 41 76 C 41 72.136 45.032 69 50 69 C 54.968 69 59 72.136 59 76 C 59 79.864 54.968 83 50 83 C 45.032 83 41 79.864 41 76 Z",fill:"gold",stroke:"ink",width:0.65)
    ],
    "hourglass": [
        EngravingShape(path:"M 14 9 L 86 9 L 86 18 L 14 18 Z M 14 83 L 86 83 L 86 93 L 14 93 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 24 19 L 24 82 M 76 19 L 76 82",fill:"",stroke:"gold",width:2),
        EngravingShape(path:"M 31 19 C 31 34 35 44 48 50 C 35 58 31 68 31 82 L 69 82 C 69 68 65 58 52 50 C 65 44 69 34 69 19 Z",fill:"light",stroke:"gold",width:1.4),
        EngravingShape(path:"M 34 29 L 66 29 Q 64 41 50 48 Q 36 41 34 29 Z M 34 80 Q 50 59 66 80 Z",fill:"gold",stroke:"",width:0),
        EngravingShape(path:"M 50 51 L 50 64 M 35 22 L 38 35 M 34 67 L 37 78",fill:"",stroke:"gold",width:0.65)
    ],
    "calendar": [
        EngravingShape(path:"M 12 14 L 87 14 L 92 87 L 8 87 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 14 20 L 83 20 L 86 81 L 13 81 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 14 20 L 83 20 L 84 35 L 13 35 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 29 20 L 29 10 Q 35 5 40 10 L 40 20 M 60 20 L 60 10 Q 66 5 71 10 L 71 20",fill:"",stroke:"gold",width:2),
        EngravingShape(path:"M 18 41 L 81 41",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 18 49 L 81 49",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 18 57 L 81 57",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 18 65 L 81 65",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 18 73 L 81 73",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 18 41 L 18 73",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 28.4 41 L 28.4 73",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 38.8 41 L 38.8 73",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 49.2 41 L 49.2 73",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 59.6 41 L 59.6 73",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 70 41 L 70 73",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 80.4 41 L 80.4 73",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 40 57 C 40 54.792 41.792 53 44 53 C 46.208 53 48 54.792 48 57 C 48 59.208 46.208 61 44 61 C 41.792 61 40 59.208 40 57 Z",fill:"rose",stroke:"gold",width:0.65),
        EngravingShape(path:"M 61.5 65 C 61.5 63.068 63.068 61.5 65 61.5 C 66.932 61.5 68.5 63.068 68.5 65 C 68.5 66.932 66.932 68.5 65 68.5 C 63.068 68.5 61.5 66.932 61.5 65 Z",fill:"sage",stroke:"leaf",width:0.65)
    ],
    "cabinet": [
        EngravingShape(path:"M 12 6 L 87 6 L 87 91 L 12 91 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 8 3 L 92 3 L 92 11 L 8 11 Z M 12 91 L 23 91 L 21 97 L 12 97 Z M 76 91 L 87 91 L 87 97 L 78 97 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 18 15 L 48 15 L 48 34 L 18 34 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 26 19 L 40 19 L 40 25 L 26 25 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 30 29 C 30 28.117 31.344 27.4 33 27.4 C 34.656 27.4 36 28.117 36 29 C 36 29.883 34.656 30.6 33 30.6 C 31.344 30.6 30 29.883 30 29 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 53 15 L 83 15 L 83 34 L 53 34 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 61 19 L 75 19 L 75 25 L 61 25 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 65 29 C 65 28.117 66.344 27.4 68 27.4 C 69.656 27.4 71 28.117 71 29 C 71 29.883 69.656 30.6 68 30.6 C 66.344 30.6 65 29.883 65 29 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 18 37 L 48 37 L 48 56 L 18 56 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 26 41 L 40 41 L 40 47 L 26 47 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 30 51 C 30 50.117 31.344 49.4 33 49.4 C 34.656 49.4 36 50.117 36 51 C 36 51.883 34.656 52.6 33 52.6 C 31.344 52.6 30 51.883 30 51 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 53 37 L 83 37 L 83 56 L 53 56 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 61 41 L 75 41 L 75 47 L 61 47 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 65 51 C 65 50.117 66.344 49.4 68 49.4 C 69.656 49.4 71 50.117 71 51 C 71 51.883 69.656 52.6 68 52.6 C 66.344 52.6 65 51.883 65 51 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 18 59 L 48 59 L 48 78 L 18 78 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 26 63 L 40 63 L 40 69 L 26 69 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 30 73 C 30 72.117 31.344 71.4 33 71.4 C 34.656 71.4 36 72.117 36 73 C 36 73.883 34.656 74.6 33 74.6 C 31.344 74.6 30 73.883 30 73 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 53 59 L 83 59 L 83 78 L 53 78 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 61 63 L 75 63 L 75 69 L 61 69 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 65 73 C 65 72.117 66.344 71.4 68 71.4 C 69.656 71.4 71 72.117 71 73 C 71 73.883 69.656 74.6 68 74.6 C 66.344 74.6 65 73.883 65 73 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 18 81 L 48 81 L 48 100 L 18 100 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 26 85 L 40 85 L 40 91 L 26 91 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 30 95 C 30 94.117 31.344 93.4 33 93.4 C 34.656 93.4 36 94.117 36 95 C 36 95.883 34.656 96.6 33 96.6 C 31.344 96.6 30 95.883 30 95 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 53 81 L 83 81 L 83 100 L 53 100 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 61 85 L 75 85 L 75 91 L 61 91 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 65 95 C 65 94.117 66.344 93.4 68 93.4 C 69.656 93.4 71 94.117 71 95 C 71 95.883 69.656 96.6 68 96.6 C 66.344 96.6 65 95.883 65 95 Z",fill:"gold",stroke:"ink",width:0.65)
    ],
    "chest": [
        EngravingShape(path:"M 8 38 Q 16 11 50 11 Q 84 11 92 38 L 92 82 Q 51 96 8 82 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 8 38 Q 50 48 92 38 L 92 82 Q 50 96 8 82 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 8 38 Q 50 48 92 38 L 92 48 Q 50 58 8 48 Z M 22 15 L 30 13 L 30 88 L 22 86 Z M 71 13 L 79 15 L 79 86 L 71 88 Z M 44 43 L 58 43 L 60 63 L 43 63 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 48 52 C 48 50.344 49.344 49 51 49 C 52.656 49 54 50.344 54 52 C 54 53.656 52.656 55 51 55 C 49.344 55 48 53.656 48 52 Z",fill:"ink",stroke:"ink",width:0.65),
        EngravingShape(path:"M 51 53 L 49 59 L 53 59 Z",fill:"ink",stroke:"ink",width:0.8),
        EngravingShape(path:"M 34 73 L 66 73 M 35 20 Q 50 14 66 20",fill:"",stroke:"muted",width:0.65)
    ],
    "key": [
        EngravingShape(path:"M 4 26 C 4 14.96 13.856 6 26 6 C 38.144 6 48 14.96 48 26 C 48 37.04 38.144 46 26 46 C 13.856 46 4 37.04 4 26 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 14 26 C 14 19.928 19.376 15 26 15 C 32.624 15 38 19.928 38 26 C 38 32.072 32.624 37 26 37 C 19.376 37 14 32.072 14 26 Z",fill:"shade",stroke:"ink",width:0.65),
        EngravingShape(path:"M 39 39 L 91 84 L 86 91 L 76 82 L 69 89 L 60 82 L 66 75 L 57 67 L 50 74 L 44 67 L 51 61 L 33 45 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 40 45 L 84 84",fill:"",stroke:"light",width:1.2),
        EngravingShape(path:"M 9 26 C 9 17.72 16.616 11 26 11 C 35.384 11 43 17.72 43 26 C 43 34.28 35.384 41 26 41 C 16.616 41 9 34.28 9 26 Z",fill:"",stroke:"wood",width:0.65)
    ],
    "bell": [
        EngravingShape(path:"M 44 14 Q 37 2 50 2 Q 63 2 56 14 Z M 50 12 C 22 14 26 42 21 62 Q 15 76 8 81 Q 50 91 92 81 Q 85 76 79 62 C 74 42 78 14 50 12 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 15 76 Q 50 84 85 76 L 92 81 Q 50 91 8 81 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 41 88 C 41 84.136 45.032 81 50 81 C 54.968 81 59 84.136 59 88 C 59 91.864 54.968 95 50 95 C 45.032 95 41 91.864 41 88 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 33 28 Q 26 56 23 66 M 39 20 Q 33 38 33 48",fill:"",stroke:"light",width:1.7)
    ],
    "lock": [
        EngravingShape(path:"M 25 39 L 25 22 Q 25 5 50 5 Q 75 5 75 22 L 75 39 L 66 39 L 66 22 Q 65 14 50 14 Q 35 14 34 22 L 34 39 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 18 37 Q 50 31 82 37 L 82 88 Q 50 97 18 88 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 24 43 Q 50 39 76 43 L 76 82 Q 50 88 24 82 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 44 58 C 44 54.688 46.688 52 50 52 C 53.312 52 56 54.688 56 58 C 56 61.312 53.312 64 50 64 C 46.688 64 44 61.312 44 58 Z",fill:"ink",stroke:"ink",width:0.65),
        EngravingShape(path:"M 48 60 L 45 73 L 55 73 L 52 60 Z",fill:"ink",stroke:"ink",width:0.8),
        EngravingShape(path:"M 29 47 L 29 77 M 71 47 L 71 77",fill:"",stroke:"light",width:1.2)
    ],
    "window": [
        EngravingShape(path:"M 12 96 L 12 29 Q 12 5 50 5 Q 88 5 88 29 L 88 96 Z",fill:"stone",stroke:"ink",width:0.8),
        EngravingShape(path:"M 20 87 L 20 30 Q 20 13 50 13 Q 80 13 80 30 L 80 87 Z",fill:"sky",stroke:"ink",width:0.8),
        EngravingShape(path:"M 20 60 Q 35 41 48 56 Q 62 37 80 56 L 80 87 L 20 87 Z",fill:"sage",stroke:"",width:0),
        EngravingShape(path:"M 20 71 Q 41 65 50 73 Q 65 60 80 70 L 80 87 L 20 87 Z",fill:"leaf",stroke:"",width:0),
        EngravingShape(path:"M 55 31 C 55 26.584 58.584 23 63 23 C 67.416 23 71 26.584 71 31 C 71 35.416 67.416 39 63 39 C 58.584 39 55 35.416 55 31 Z",fill:"flame",stroke:"",width:0),
        EngravingShape(path:"M 50 13 L 50 87 M 20 44 L 80 44 M 20 65 L 80 65",fill:"",stroke:"wood",width:2),
        EngravingShape(path:"M 8 87 L 92 87 L 96 96 L 4 96 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 12 30 L 20 30 M 12 50 L 20 50 M 12 70 L 20 70 M 80 30 L 88 30 M 80 50 L 88 50 M 80 70 L 88 70",fill:"",stroke:"muted",width:0.65)
    ],
    "cottage": [
        EngravingShape(path:"M 13 40 L 13 88 L 86 88 L 86 38 Z",fill:"stone",stroke:"ink",width:0.8),
        EngravingShape(path:"M 4 42 L 48 9 L 97 41 L 91 48 L 48 20 L 11 49 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 73 23 L 73 9 L 83 9 L 83 30 Z",fill:"stone",stroke:"ink",width:0.8),
        EngravingShape(path:"M 41 58 Q 50 51 59 58 L 59 88 L 41 88 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 20 51 L 35 51 L 35 66 L 20 66 Z M 66 51 L 80 51 L 80 66 L 66 66 Z",fill:"light",stroke:"ink",width:0.8),
        EngravingShape(path:"M 27.5 51 L 27.5 66 M 20 58.5 L 35 58.5 M 73 51 L 73 66 M 66 58.5 L 80 58.5",fill:"",stroke:"wood",width:1.1),
        EngravingShape(path:"M 17 74 L 29 74 M 67 76 L 79 76 M 19 82 L 38 82 M 61 82 L 83 82 M 22 43 L 33 43 M 63 43 L 77 43 M 28 34 L 48 19 L 68 33 M 15 42 L 33 29 M 65 29 L 84 42",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 7 88 Q 15 76 22 88 L 41 91 L 60 91 L 85 88 Q 94 76 99 89 Z",fill:"sage",stroke:"leaf",width:0.5)
    ],
    "bridge": [
        EngravingShape(path:"M 2 44 Q 49 9 98 44 L 98 56 L 82 56 L 82 91 L 68 91 L 68 69 Q 50 38 32 69 L 32 91 L 18 91 L 18 56 L 2 56 Z",fill:"stone",stroke:"ink",width:0.8),
        EngravingShape(path:"M 2 44 Q 49 9 98 44 L 98 50 Q 49 17 2 50 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 32 69 Q 50 38 68 69",fill:"",stroke:"ink",width:2),
        EngravingShape(path:"M 9 48 L 9 55 M 20 40 L 20 47 M 34 34 L 34 41 M 50 29 L 50 37 M 66 34 L 66 41 M 80 40 L 80 47 M 91 48 L 91 55 M 18 70 L 32 70 M 18 80 L 32 80 M 68 70 L 82 70 M 68 80 L 82 80",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 5 94 Q 20 88 38 94 Q 55 99 72 94 Q 85 88 97 94",fill:"",stroke:"sky",width:1.5)
    ],
    "tree": [
        EngravingShape(path:"M 47 96 L 48 46 L 35 27 L 39 25 L 51 39 L 62 20 L 65 22 L 54 46 L 55 96 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 51 47 Q 30 46 26 27 Q 11 22 18 12 Q 31 1 43 10 Q 49 0 65 6 Q 82 2 86 18 Q 100 27 87 38 Q 88 53 69 52 Q 60 60 51 47 Z",fill:"sage",stroke:"leaf",width:0.8),
        EngravingShape(path:"M 48 40 Q 40 27 29 20 M 54 42 Q 66 28 75 20 M 50 34 L 52 12 M 46 49 L 40 33 M 57 46 L 76 36",fill:"",stroke:"leaf",width:0.65),
        EngravingShape(path:"M 27 94 Q 44 87 51 91 Q 61 87 76 94 Z",fill:"sage",stroke:"",width:0)
    ],
    "gate": [
        EngravingShape(path:"M 12 15 L 25 15 L 25 96 L 12 96 Z M 75 15 L 88 15 L 88 96 L 75 96 Z",fill:"stone",stroke:"ink",width:0.8),
        EngravingShape(path:"M 8 12 L 29 12 L 29 18 L 8 18 Z M 71 12 L 92 12 L 92 18 L 71 18 Z M 25 42 Q 50 19 75 42 L 75 85 L 25 85 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 29 42 L 29 85",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 37.4 40 L 37.4 85",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 45.8 38 L 45.8 85",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 54.2 38 L 54.2 85",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 62.6 40 L 62.6 85",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 71 42 L 71 85",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 25 55 L 75 55 M 25 77 L 75 77 M 50 32 L 50 85",fill:"",stroke:"ink",width:1.3),
        EngravingShape(path:"M 45.5 61 C 45.5 60.172 46.172 59.5 47 59.5 C 47.828 59.5 48.5 60.172 48.5 61 C 48.5 61.828 47.828 62.5 47 62.5 C 46.172 62.5 45.5 61.828 45.5 61 Z",fill:"gold",stroke:"ink",width:0.65)
    ],
    "camera": [
        EngravingShape(path:"M 13 29 L 29 29 L 36 19 L 64 19 L 71 29 L 87 29 L 87 75 L 13 75 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 18 35 L 82 35 L 82 69 L 18 69 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 32 52 C 32 40.96 40.96 32 52 32 C 63.04 32 72 40.96 72 52 C 72 63.04 63.04 72 52 72 C 40.96 72 32 63.04 32 52 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 37 52 C 37 43.72 43.72 37 52 37 C 60.28 37 67 43.72 67 52 C 67 60.28 60.28 67 52 67 C 43.72 67 37 60.28 37 52 Z",fill:"ink",stroke:"ink",width:0.65),
        EngravingShape(path:"M 42 52 C 42 46.48 46.48 42 52 42 C 57.52 42 62 46.48 62 52 C 62 57.52 57.52 62 52 62 C 46.48 62 42 57.52 42 52 Z",fill:"sky",stroke:"ink",width:0.65),
        EngravingShape(path:"M 44 48 C 44 45.792 45.792 44 48 44 C 50.208 44 52 45.792 52 48 C 52 50.208 50.208 52 48 52 C 45.792 52 44 50.208 44 48 Z",fill:"light",stroke:"",width:0),
        EngravingShape(path:"M 21 38 L 34 38 L 34 44 L 21 44 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 50 80 L 50 96 M 50 80 L 32 96 M 50 80 L 68 96",fill:"",stroke:"wood",width:2.4),
        EngravingShape(path:"M 15 75 L 85 75 L 85 80 L 15 80 Z",fill:"gold",stroke:"ink",width:0.8)
    ],
    "horn": [
        EngravingShape(path:"M 29 59 Q 18 45 25 34 Q 37 22 47 38 L 61 29 L 77 13 L 95 9 L 95 49 L 77 45 L 61 42 L 45 49 L 41 68 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 77 13 Q 85 29 77 45 M 61 29 Q 67 36 61 42",fill:"",stroke:"wood",width:1.4),
        EngravingShape(path:"M 89 29 C 89 17.408 91.24 8 94 8 C 96.76 8 99 17.408 99 29 C 99 40.592 96.76 50 94 50 C 91.24 50 89 40.592 89 29 Z",fill:"leather",stroke:"ink",width:0.65),
        EngravingShape(path:"M 29 59 L 42 68 L 42 81 L 27 81 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 10 79 L 60 79 L 66 91 L 4 91 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 35 38 Q 31 43 36 49 M 81 18 L 90 13 M 84 40 L 91 45 M 13 86 L 57 86",fill:"",stroke:"light",width:0.65)
    ],
    "tea": [
        EngravingShape(path:"M 16 38 L 67 38 Q 68 69 45 77 Q 22 69 16 38 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 67 43 Q 93 36 89 54 Q 86 65 63 63",fill:"",stroke:"gold",width:2.7),
        EngravingShape(path:"M 17 38 C 17 34.688 28.2 32 42 32 C 55.8 32 67 34.688 67 38 C 67 41.312 55.8 44 42 44 C 28.2 44 17 41.312 17 38 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 21 38 C 21 36.344 30.408 35 42 35 C 53.592 35 63 36.344 63 38 C 63 39.656 53.592 41 42 41 C 30.408 41 21 39.656 21 38 Z",fill:"wood",stroke:"ink",width:0.65),
        EngravingShape(path:"M 10 78 Q 43 86 85 77 Q 79 92 47 93 Q 15 91 10 78 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 12 80 Q 45 88 81 80",fill:"",stroke:"gold",width:1.2),
        EngravingShape(path:"M 32 26 Q 20 17 33 8 M 49 27 Q 62 17 47 6",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 26 48 Q 42 57 57 47 M 29 54 Q 42 62 54 53",fill:"",stroke:"rose",width:0.65)
    ],
    "desk": [
        EngravingShape(path:"M 8 46 L 92 46 L 92 53 L 8 53 Z M 22 53 L 78 53 L 78 72 L 22 72 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 15 53 L 20 53 L 18 96 L 12 96 Z M 80 53 L 85 53 L 88 96 L 82 96 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 25 56 L 48 56 L 48 68 L 25 68 Z M 52 56 L 75 56 L 75 68 L 52 68 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 33 62 C 33 61.062 34.344 60.3 36 60.3 C 37.656 60.3 39 61.062 39 62 C 39 62.938 37.656 63.7 36 63.7 C 34.344 63.7 33 62.938 33 62 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 61 62 C 61 61.062 62.344 60.3 64 60.3 C 65.656 60.3 67 61.062 67 62 C 67 62.938 65.656 63.7 64 63.7 C 62.344 63.7 61 62.938 61 62 Z",fill:"gold",stroke:"ink",width:0.65),
        EngravingShape(path:"M 29 26 L 72 22 L 77 44 L 34 46 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 34 30 L 69 27 M 36 35 L 70 32 M 37 39 L 65 37",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 47 42 Q 63 17 80 5 Q 77 21 61 29 Z",fill:"light",stroke:"gold",width:0.8),
        EngravingShape(path:"M 47 42 L 78 7",fill:"",stroke:"ink",width:0.65)
    ],
    "ledger": [
        EngravingShape(path:"M 13 9 L 84 9 L 84 92 L 13 92 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 18 12 L 80 12 L 80 87 L 18 87 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 18 12 L 27 12 L 27 87 L 18 87 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 31 20 L 75 20 L 75 30 L 31 30 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 31 35 L 75 35",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 42 L 75 42",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 49 L 75 49",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 56 L 75 56",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 63 L 75 63",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 70 L 75 70",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 31 77 L 75 77",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 42 35 L 42 77 M 62 35 L 62 77",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 33 38 L 36 41 L 40 36 M 33 52 L 36 55 L 40 50 M 33 66 L 36 69 L 40 64",fill:"",stroke:"leaf",width:1.1)
    ],
    "paperFan": [
        EngravingShape(path:"M 11 28 L 70 12 L 83 76 L 26 91 Z",fill:"shade",stroke:"ink",width:0.8),
        EngravingShape(path:"M 25 17 L 81 17 L 81 86 L 25 86 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 39 10 L 93 25 L 77 91 L 23 77 Z",fill:"light",stroke:"ink",width:0.8),
        EngravingShape(path:"M 42 23 L 85 35",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 40 30 L 83 42",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 38 37 L 81 49",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 36 44 L 79 56",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 34 51 L 77 63",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 32 58 L 75 70",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 58 73 L 67 71 L 70 79 L 61 83 Z",fill:"rose",stroke:"gold",width:0.6)
    ],
    "specimen": [
        EngravingShape(path:"M 11 7 L 89 7 L 89 93 L 11 93 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 15 12 L 85 12 L 85 88 L 15 88 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 49 78 Q 55 48 48 19 M 50 59 Q 27 46 20 33 M 51 49 Q 70 36 79 27",fill:"",stroke:"leaf",width:1.4),
        EngravingShape(path:"M 48 40 Q 35 23 31 20 Q 27 36 48 40 Z M 51 49 Q 64 24 73 25 Q 73 42 51 49 Z M 50 59 Q 31 46 21 47 Q 26 63 50 59 Z M 51 66 Q 73 52 79 56 Q 69 72 51 66 Z",fill:"sage",stroke:"leaf",width:0.6),
        EngravingShape(path:"M 40 80 L 60 80 L 60 84 L 40 84 Z",fill:"gold",stroke:"",width:0),
        EngravingShape(path:"M 43 19 C 43 16.24 45.24 14 48 14 C 50.76 14 53 16.24 53 19 C 53 21.76 50.76 24 48 24 C 45.24 24 43 21.76 43 19 Z",fill:"rose",stroke:"gold",width:0.65)
    ],
    "magnifier": [
        EngravingShape(path:"M 11 37 C 11 20.44 24.44 7 41 7 C 57.56 7 71 20.44 71 37 C 71 53.56 57.56 67 41 67 C 24.44 67 11 53.56 11 37 Z",fill:"light",stroke:"ink",width:0.65),
        EngravingShape(path:"M 14 37 C 14 22.096 26.096 10 41 10 C 55.904 10 68 22.096 68 37 C 68 51.904 55.904 64 41 64 C 26.096 64 14 51.904 14 37 Z",fill:"",stroke:"gold",width:2.6),
        EngravingShape(path:"M 60 58 L 67 53 L 95 84 L 85 94 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 65 59 L 87 84",fill:"",stroke:"gold",width:1.4),
        EngravingShape(path:"M 21 38 Q 21 20 42 16",fill:"",stroke:"paper",width:1.8),
        EngravingShape(path:"M 30 43 Q 45 31 52 39 M 30 49 L 51 49",fill:"",stroke:"muted",width:0.65)
    ],
    "crest": [
        EngravingShape(path:"M 20 14 L 80 14 L 80 57 Q 80 78 50 95 Q 20 78 20 57 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 26 20 L 74 20 L 74 57 Q 74 73 50 87 Q 26 73 26 57 Z",fill:"",stroke:"gold",width:1.3),
        EngravingShape(path:"M 50 77 Q 50 44 50 31 M 50 58 Q 38 44 32 43 M 50 50 Q 61 36 69 35",fill:"",stroke:"leaf",width:1.2),
        EngravingShape(path:"M 50 50 Q 33 30 31 35 Q 29 48 50 50 Z M 50 58 Q 67 44 72 46 Q 69 60 50 58 Z",fill:"paper",stroke:"gold",width:0.6),
        EngravingShape(path:"M 36 24 L 50 16 L 64 24 L 50 29 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 46.5 31 C 46.5 29.068 48.068 27.5 50 27.5 C 51.932 27.5 53.5 29.068 53.5 31 C 53.5 32.932 51.932 34.5 50 34.5 C 48.068 34.5 46.5 32.932 46.5 31 Z",fill:"rose",stroke:"ink",width:0.65)
    ],
    "ruler": [
        EngravingShape(path:"M 12 80 L 79 7 L 91 18 L 24 91 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 18 74 L 23 79",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 24.2 67.3 L 29.2 72.3",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 30.4 60.6 L 35.4 65.6",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 36.6 53.9 L 41.6 58.9",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 42.8 47.2 L 47.8 52.2",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 49 40.5 L 54 45.5",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 55.2 33.8 L 60.2 38.8",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 61.4 27.1 L 66.4 32.1",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 67.6 20.4 L 72.6 25.4",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 73.8 13.7 L 78.8 18.7",fill:"",stroke:"wood",width:0.65),
        EngravingShape(path:"M 24 91 L 91 18",fill:"",stroke:"light",width:1.2)
    ],
    "wax": [
        EngravingShape(path:"M 16 53 C 16 35.888 30.784 22 49 22 C 67.216 22 82 35.888 82 53 C 82 70.112 67.216 84 49 84 C 30.784 84 16 70.112 16 53 Z",fill:"rose",stroke:"ink",width:0.65),
        EngravingShape(path:"M 24 53 C 24 39.752 35.2 29 49 29 C 62.8 29 74 39.752 74 53 C 74 66.248 62.8 77 49 77 C 35.2 77 24 66.248 24 53 Z",fill:"",stroke:"gold",width:1.1),
        EngravingShape(path:"M 49 75 Q 37 53 49 31 Q 62 54 49 75 Z",fill:"",stroke:"gold",width:1.3),
        EngravingShape(path:"M 49 58 Q 29 52 30 43 Q 43 42 49 58 Z M 49 62 Q 66 44 72 49 Q 67 61 49 62 Z",fill:"gold",stroke:"",width:0),
        EngravingShape(path:"M 40 79 L 31 91 L 47 86 L 57 94 L 58 80 Z",fill:"rose",stroke:"gold",width:0.8)
    ],
    "moon": [
        EngravingShape(path:"M 68 7 C 21 1 4 44 25 74 C 46 102 86 90 94 65 C 69 79 42 62 43 35 Q 43 19 68 7 Z",fill:"flame",stroke:"gold",width:0.6),
        EngravingShape(path:"M 18 22 L 21 29 L 28 32 L 21 35 L 18 42 L 15 35 L 8 32 L 15 29 Z M 79 23 L 82 30 L 89 33 L 82 36 L 79 43 L 76 36 L 69 33 L 76 30 Z",fill:"light",stroke:"",width:0)
    ],
    "sun": [
        EngravingShape(path:"M 22 50 C 22 34.544 34.544 22 50 22 C 65.456 22 78 34.544 78 50 C 78 65.456 65.456 78 50 78 C 34.544 78 22 65.456 22 50 Z",fill:"flame",stroke:"gold",width:1.2),
        EngravingShape(path:"M 50 84 L 50 95",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 67 79.445 L 72.5 88.971",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 79.445 67 L 88.971 72.5",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 84 50 L 95 50",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 79.445 33 L 88.971 27.5",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 67 20.555 L 72.5 11.029",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 50 16 L 50 5",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 33 20.555 L 27.5 11.029",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 20.555 33 L 11.029 27.5",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 16 50 L 5 50",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 20.555 67 L 11.029 72.5",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 33 79.445 L 27.5 88.971",fill:"",stroke:"gold",width:1.5),
        EngravingShape(path:"M 29 50 C 29 38.408 38.408 29 50 29 C 61.592 29 71 38.408 71 50 C 71 61.592 61.592 71 50 71 C 38.408 71 29 61.592 29 50 Z",fill:"light",stroke:"",width:0)
    ],
    "shelf": [
        EngravingShape(path:"M 8 7 L 92 7 L 92 96 L 8 96 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 14 12 L 86 12 L 86 90 L 14 90 Z",fill:"shade",stroke:"ink",width:0.8),
        EngravingShape(path:"M 14 47 L 86 47 L 86 52 L 14 52 Z M 14 88 L 86 88 L 86 93 L 14 93 Z",fill:"gold",stroke:"ink",width:0.8),
        EngravingShape(path:"M 16 16 L 26 16 L 26 46 L 16 46 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 18 40 L 24 40",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 29.5 19 L 39.5 19 L 39.5 46 L 29.5 46 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 31.5 40 L 37.5 40",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 43 22 L 53 22 L 53 46 L 43 46 Z",fill:"sky",stroke:"ink",width:0.8),
        EngravingShape(path:"M 45 40 L 51 40",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 56.5 16 L 66.5 16 L 66.5 46 L 56.5 46 Z",fill:"rose",stroke:"ink",width:0.8),
        EngravingShape(path:"M 58.5 40 L 64.5 40",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 70 19 L 80 19 L 80 46 L 70 46 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 72 40 L 78 40",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 16 63 L 26 63 L 26 87 L 16 87 Z",fill:"sage",stroke:"ink",width:0.8),
        EngravingShape(path:"M 18 81 L 24 81",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 29.5 57 L 39.5 57 L 39.5 87 L 29.5 87 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 31.5 81 L 37.5 81",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 43 60 L 53 60 L 53 87 L 43 87 Z",fill:"sky",stroke:"ink",width:0.8),
        EngravingShape(path:"M 45 81 L 51 81",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 56.5 63 L 66.5 63 L 66.5 87 L 56.5 87 Z",fill:"rose",stroke:"ink",width:0.8),
        EngravingShape(path:"M 58.5 81 L 64.5 81",fill:"",stroke:"gold",width:0.9),
        EngravingShape(path:"M 70 57 L 80 57 L 80 87 L 70 87 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 72 81 L 78 81",fill:"",stroke:"gold",width:0.9)
    ],
    "folio": [
        EngravingShape(path:"M 13 20 L 45 12 L 85 17 L 88 83 L 51 91 L 12 85 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 15 17 L 50 14 L 83 17 L 83 78 L 50 84 L 15 79 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 50 14 L 50 84",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 22 24 L 42 24 L 42 43 L 22 43 Z M 58 25 L 75 25 L 75 43 L 58 43 Z",fill:"sky",stroke:"gold",width:0.5),
        EngravingShape(path:"M 23 42 L 30 32 L 36 38 L 41 31 L 42 43 Z M 58 43 L 65 33 L 70 38 L 75 30 L 75 43 Z",fill:"sage",stroke:"",width:0),
        EngravingShape(path:"M 22 50 L 43 50 M 22 57 L 40 57 M 22 65 L 43 65 M 58 50 L 75 50 M 58 57 L 73 57 M 58 65 L 75 65",fill:"",stroke:"muted",width:0.65)
    ],
    "letterBox": [
        EngravingShape(path:"M 15 37 L 84 37 L 84 90 L 15 90 Z",fill:"leather",stroke:"ink",width:0.8),
        EngravingShape(path:"M 15 37 Q 17 8 50 8 Q 83 8 84 37 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 23 40 L 77 40 L 77 83 L 23 83 Z",fill:"paper",stroke:"ink",width:0.8),
        EngravingShape(path:"M 24 40 L 50 61 L 76 40 M 24 83 L 42 64 M 76 83 L 58 64",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 40 25 L 60 25 L 60 29 L 40 29 Z",fill:"ink",stroke:"ink",width:0.8),
        EngravingShape(path:"M 45 64 C 45 61.24 47.24 59 50 59 C 52.76 59 55 61.24 55 64 C 55 66.76 52.76 69 50 69 C 47.24 69 45 66.76 45 64 Z",fill:"rose",stroke:"gold",width:0.65),
        EngravingShape(path:"M 13 90 L 86 90",fill:"",stroke:"gold",width:1.4)
    ],
    "harvest": [
        EngravingShape(path:"M 8 57 Q 49 45 92 57 L 82 88 Q 50 98 18 88 Z",fill:"wood",stroke:"ink",width:0.8),
        EngravingShape(path:"M 17 56 Q 15 10 50 7 Q 85 10 83 56",fill:"",stroke:"gold",width:2),
        EngravingShape(path:"M 16 57 Q 20 76 24 90",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 26 57 Q 29 76 32 90",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 36 57 Q 38 76 40 90",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 46 57 Q 47 76 48 90",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 56 57 Q 56 76 56 90",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 66 57 Q 65 76 64 90",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 76 57 Q 74 76 72 90",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 13 65 Q 50 76 87 65 M 16 75 Q 50 86 84 75 M 18 84 Q 50 93 82 84",fill:"",stroke:"gold",width:0.65),
        EngravingShape(path:"M 31 56 Q 25 33 16 20 M 43 53 Q 40 20 40 9 M 54 52 Q 69 21 82 15 M 68 53 Q 85 38 93 28",fill:"",stroke:"leaf",width:1.3),
        EngravingShape(path:"M 28 43 Q 11 40 12 30 Q 25 29 28 43 Z M 41 31 Q 51 18 55 20 Q 55 32 41 31 Z M 61 39 Q 76 32 78 37 Q 74 47 61 39 Z M 76 46 Q 93 41 95 47 Q 87 53 76 46 Z",fill:"sage",stroke:"leaf",width:0.5)
    ]
]
private let engravingAtmosphere:[String:[EngravingShape]] = [
    "d": [
        EngravingShape(path:"M 65 190 L 65 64 Q 65 47 81 47 L 559 47 Q 575 47 575 64 L 575 190",fill:"",stroke:"muted",width:0.7),
        EngravingShape(path:"M 80 189 L 80 72 Q 80 62 91 62 L 549 62 Q 560 62 560 72 L 560 189",fill:"",stroke:"gold",width:0.55),
        EngravingShape(path:"M 53 192 L 587 192 M 47 199 L 593 199 M 89 201 L 55 226 M 218 201 L 207 228 M 421 201 L 432 228 M 550 201 L 585 226",fill:"",stroke:"muted",width:0.55)
    ],
    "a": [
        EngravingShape(path:"M 48 193 L 48 43 Q 48 35 58 35 L 582 35 Q 592 35 592 43 L 592 193",fill:"",stroke:"muted",width:0.8),
        EngravingShape(path:"M 66 188 L 66 51 L 574 51 L 574 188 M 66 111 L 574 111 M 66 176 L 574 176 M 237 51 L 237 188 M 405 51 L 405 188",fill:"",stroke:"muted",width:0.8),
        EngravingShape(path:"M 79 57 L 93 57 L 93 106 L 79 106 Z M 98 67 L 114 67 L 114 106 L 98 106 Z M 121 59 L 132 59 L 132 106 L 121 106 Z M 510 61 L 525 61 L 525 106 L 510 106 Z M 531 55 L 545 55 L 545 106 L 531 106 Z M 550 71 L 565 71 L 565 106 L 550 106 Z",fill:"sage",stroke:"muted",width:0.5),
        EngravingShape(path:"M 83 124 L 102 124 L 102 171 L 83 171 Z M 109 118 L 119 118 L 119 171 L 109 171 Z M 523 122 L 538 122 L 538 171 L 523 171 Z M 544 128 L 562 128 L 562 171 L 544 171 Z",fill:"paper",stroke:"muted",width:0.5)
    ],
    "w": [
        EngravingShape(path:"M 186 180 L 186 78 Q 186 25 320 25 Q 454 25 454 78 L 454 180 Z",fill:"sky",stroke:"muted",width:0.85),
        EngravingShape(path:"M 197 176 L 197 81 Q 197 36 320 36 Q 443 36 443 81 L 443 176 M 320 36 L 320 176 M 197 101 L 443 101 M 183 182 L 457 182",fill:"",stroke:"gold",width:0.8),
        EngravingShape(path:"M 201 154 Q 250 121 293 150 Q 348 113 439 150 L 439 174 L 201 174 Z",fill:"sage",stroke:"",width:0),
        EngravingShape(path:"M 203 163 Q 271 148 319 166 Q 370 147 437 162",fill:"",stroke:"muted",width:0.6),
        EngravingShape(path:"M 173 187 L 467 187 L 475 192 L 165 192 Z",fill:"shade",stroke:"muted",width:0.7)
    ],
    "g": [
        EngravingShape(path:"M 35 207 Q 53 147 43 86 M 43 113 Q 18 99 24 84 Q 42 89 43 113 Z M 45 130 Q 73 110 81 120 Q 70 139 45 130 Z M 44 160 Q 17 142 22 129 Q 43 134 44 160 Z M 39 179 Q 65 161 70 169 Q 61 187 39 179 Z",fill:"sage",stroke:"leaf",width:0.7),
        EngravingShape(path:"M 603 207 Q 579 152 595 86 M 590 112 Q 615 98 618 85 Q 592 88 590 112 Z M 589 137 Q 564 116 554 126 Q 568 143 589 137 Z M 591 160 Q 617 141 620 150 Q 616 170 591 160 Z M 600 182 Q 574 169 566 176 Q 577 191 600 182 Z",fill:"sage",stroke:"leaf",width:0.7),
        EngravingShape(path:"M 62 205 Q 130 171 213 192 Q 291 157 371 194 Q 473 168 578 205",fill:"",stroke:"leaf",width:0.7)
    ],
    "l": [
        EngravingShape(path:"M 42 167 Q 103 122 164 146 Q 227 91 312 129 Q 388 100 452 138 Q 533 114 596 163",fill:"",stroke:"muted",width:0.65),
        EngravingShape(path:"M 56 178 Q 130 147 186 175 M 465 170 Q 522 147 589 178",fill:"",stroke:"leaf",width:0.65),
        EngravingShape(path:"M 80 171 L 80 154 L 94 143 L 109 154 L 109 171 Z M 106 171 L 106 160 L 117 151 L 129 160 L 129 171 Z",fill:"paper",stroke:"muted",width:0.6),
        EngravingShape(path:"M 92 157 L 97 157 L 97 163 L 92 163 Z M 112 163 L 118 163 L 118 168 L 112 168 Z",fill:"flame",stroke:"",width:0),
        EngravingShape(path:"M 530 169 L 530 139 Q 515 135 520 120 Q 528 108 540 120 Q 554 136 535 139 L 535 169 M 562 171 L 562 152 Q 548 144 558 131 Q 571 124 579 140 Q 580 153 567 153 L 567 171",fill:"sage",stroke:"leaf",width:0.6)
    ]
]
private let engravingBackdrops:[String:[EngravingShape]] = [
    "d": [
        EngravingShape(path:"M 70 221 Q 320 180 570 221 Q 606 231 566 246 Q 320 264 74 246 Q 32 235 70 221 Z",fill:"shade",stroke:"",width:0),
        EngravingShape(path:"M 95 236 Q 265 224 454 236 M 163 247 Q 348 235 555 246 M 77 222 Q 142 216 208 223 M 410 220 Q 489 216 565 226",fill:"",stroke:"muted",width:0.65)
    ],
    "a": [
        EngravingShape(path:"M 63 218 Q 325 194 578 218 Q 607 231 577 247 Q 322 263 63 247 Q 34 232 63 218 Z",fill:"shade",stroke:"",width:0),
        EngravingShape(path:"M 88 230 L 554 230 M 126 242 L 521 242 M 178 249 L 464 249",fill:"",stroke:"muted",width:0.65)
    ],
    "w": [
        EngravingShape(path:"M 61 221 Q 322 191 580 221 Q 610 232 576 249 Q 320 262 62 249 Q 30 234 61 221 Z",fill:"shade",stroke:"",width:0),
        EngravingShape(path:"M 75 215 Q 319 206 565 215",fill:"",stroke:"gold",width:1.1)
    ],
    "g": [
        EngravingShape(path:"M 52 222 Q 121 205 193 218 Q 262 203 335 218 Q 417 203 494 218 Q 550 205 593 225 Q 572 251 320 253 Q 77 252 52 222 Z",fill:"shade",stroke:"",width:0),
        EngravingShape(path:"M 75 238 Q 86 225 92 236 M 93 239 Q 108 224 110 238 M 480 241 Q 491 225 497 240 M 509 241 Q 520 225 527 241 M 212 246 Q 224 232 230 244",fill:"",stroke:"leaf",width:0.8)
    ],
    "l": [
        EngravingShape(path:"M 36 195 Q 111 126 196 163 Q 269 95 356 162 Q 443 100 604 194 L 604 216 Q 322 256 36 216 Z",fill:"sky",stroke:"",width:0),
        EngravingShape(path:"M 39 207 Q 126 177 195 199 Q 274 167 347 200 Q 443 160 602 203 L 600 223 Q 324 261 40 224 Z",fill:"sage",stroke:"",width:0),
        EngravingShape(path:"M 39 221 Q 145 210 224 231 Q 323 209 403 231 Q 504 203 600 223 Q 574 251 320 255 Q 83 250 39 221 Z",fill:"shade",stroke:"",width:0),
        EngravingShape(path:"M 67 229 Q 124 221 193 231 M 425 236 Q 484 225 565 234",fill:"",stroke:"muted",width:0.65)
    ]
]
private let engravingScenes:[Int:EngravingScene] = [
    1: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:62,y:65,w:222,h:171), EngravingPlacement(object:"inkwell",x:396,y:108,w:115,h:116), EngravingPlacement(object:"quill",x:262,y:20,w:211,h:201), EngravingPlacement(object:"flowers",x:510,y:109,w:75,h:132)]),
    2: EngravingScene(setting:"d",items:[EngravingPlacement(object:"openBook",x:91,y:25,w:442,h:236), EngravingPlacement(object:"spectacles",x:415,y:150,w:133,h:86), EngravingPlacement(object:"fern",x:38,y:97,w:91,h:148)]),
    3: EngravingScene(setting:"d",items:[EngravingPlacement(object:"paperFan",x:78,y:36,w:255,h:212), EngravingPlacement(object:"scroll",x:298,y:47,w:183,h:198), EngravingPlacement(object:"quill",x:458,y:45,w:106,h:168)]),
    4: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:55,y:53,w:232,h:156), EngravingPlacement(object:"letter",x:341,y:74,w:241,h:165), EngravingPlacement(object:"wax",x:256,y:110,w:119,h:104)]),
    5: EngravingScene(setting:"w",items:[EngravingPlacement(object:"lantern",x:248,y:20,w:156,h:220), EngravingPlacement(object:"horn",x:61,y:86,w:184,h:151), EngravingPlacement(object:"moon",x:454,y:20,w:105,h:111), EngravingPlacement(object:"fern",x:462,y:123,w:109,h:127)]),
    6: EngravingScene(setting:"g",items:[EngravingPlacement(object:"camera",x:222,y:13,w:205,h:231), EngravingPlacement(object:"specimen",x:72,y:63,w:133,h:158), EngravingPlacement(object:"flowers",x:456,y:74,w:114,h:171)]),
    7: EngravingScene(setting:"d",items:[EngravingPlacement(object:"paperFan",x:73,y:37,w:276,h:207), EngravingPlacement(object:"magnifier",x:339,y:48,w:206,h:184), EngravingPlacement(object:"quill",x:492,y:35,w:86,h:131)]),
    8: EngravingScene(setting:"a",items:[EngravingPlacement(object:"chest",x:65,y:37,w:228,h:203), EngravingPlacement(object:"books",x:290,y:77,w:237,h:164), EngravingPlacement(object:"letter",x:445,y:38,w:111,h:82)]),
    9: EngravingScene(setting:"w",items:[EngravingPlacement(object:"window",x:429,y:5,w:164,h:201), EngravingPlacement(object:"openBook",x:68,y:41,w:355,h:222), EngravingPlacement(object:"candle",x:418,y:100,w:103,h:148)]),
    10: EngravingScene(setting:"a",items:[EngravingPlacement(object:"ledger",x:78,y:25,w:187,h:218), EngravingPlacement(object:"letterBox",x:300,y:38,w:185,h:206), EngravingPlacement(object:"letter",x:480,y:136,w:116,h:88)]),
    11: EngravingScene(setting:"d",items:[EngravingPlacement(object:"folio",x:74,y:39,w:264,h:197), EngravingPlacement(object:"magnifier",x:355,y:52,w:163,h:172), EngravingPlacement(object:"fern",x:503,y:106,w:84,h:132)]),
    12: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letterBox",x:210,y:21,w:212,h:215), EngravingPlacement(object:"paperFan",x:52,y:105,w:160,h:130), EngravingPlacement(object:"flowers",x:447,y:87,w:129,h:151)]),
    13: EngravingScene(setting:"l",items:[EngravingPlacement(object:"bridge",x:204,y:77,w:271,h:156), EngravingPlacement(object:"letter",x:40,y:53,w:206,h:143), EngravingPlacement(object:"wax",x:473,y:132,w:101,h:92)]),
    14: EngravingScene(setting:"d",items:[EngravingPlacement(object:"desk",x:174,y:19,w:291,h:222), EngravingPlacement(object:"books",x:45,y:130,w:145,h:101), EngravingPlacement(object:"vase",x:475,y:72,w:98,h:162)]),
    15: EngravingScene(setting:"d",items:[EngravingPlacement(object:"paperFan",x:80,y:15,w:298,h:227), EngravingPlacement(object:"inkwell",x:429,y:112,w:126,h:131), EngravingPlacement(object:"quill",x:351,y:18,w:172,h:185)]),
    16: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:87,y:57,w:238,h:166), EngravingPlacement(object:"quill",x:283,y:19,w:206,h:212), EngravingPlacement(object:"candle",x:478,y:74,w:101,h:170)]),
    17: EngravingScene(setting:"d",items:[EngravingPlacement(object:"ledger",x:113,y:14,w:227,h:235), EngravingPlacement(object:"spectacles",x:329,y:111,w:193,h:109), EngravingPlacement(object:"ruler",x:478,y:43,w:96,h:189)]),
    18: EngravingScene(setting:"g",items:[EngravingPlacement(object:"scroll",x:77,y:13,w:205,h:230), EngravingPlacement(object:"fern",x:299,y:9,w:116,h:230), EngravingPlacement(object:"paperFan",x:414,y:80,w:144,h:164)]),
    19: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:99,y:59,w:247,h:179), EngravingPlacement(object:"wax",x:341,y:129,w:108,h:113), EngravingPlacement(object:"letterBox",x:462,y:29,w:137,h:213)]),
    20: EngravingScene(setting:"g",items:[EngravingPlacement(object:"letter",x:76,y:61,w:204,h:153), EngravingPlacement(object:"paperFan",x:301,y:44,w:204,h:193), EngravingPlacement(object:"flowers",x:501,y:44,w:80,h:190)]),
    21: EngravingScene(setting:"w",items:[EngravingPlacement(object:"cottage",x:39,y:66,w:214,h:160), EngravingPlacement(object:"openBook",x:250,y:57,w:300,h:191), EngravingPlacement(object:"candle",x:538,y:78,w:67,h:155)]),
    22: EngravingScene(setting:"a",items:[EngravingPlacement(object:"shelf",x:75,y:6,w:187,h:237), EngravingPlacement(object:"books",x:286,y:86,w:213,h:160), EngravingPlacement(object:"tea",x:473,y:116,w:116,h:118)]),
    23: EngravingScene(setting:"a",items:[EngravingPlacement(object:"chest",x:97,y:63,w:230,h:178), EngravingPlacement(object:"folio",x:333,y:25,w:198,h:214), EngravingPlacement(object:"key",x:483,y:25,w:88,h:104)]),
    24: EngravingScene(setting:"d",items:[EngravingPlacement(object:"boundBook",x:189,y:4,w:244,h:248), EngravingPlacement(object:"magnifier",x:430,y:97,w:151,h:147), EngravingPlacement(object:"flowers",x:50,y:77,w:107,h:156)]),
    25: EngravingScene(setting:"w",items:[EngravingPlacement(object:"window",x:76,y:9,w:185,h:215), EngravingPlacement(object:"openBook",x:260,y:48,w:322,h:200), EngravingPlacement(object:"tea",x:33,y:143,w:110,h:100)]),
    26: EngravingScene(setting:"d",items:[EngravingPlacement(object:"folio",x:54,y:20,w:252,h:224), EngravingPlacement(object:"scroll",x:319,y:47,w:163,h:198), EngravingPlacement(object:"magnifier",x:470,y:120,w:103,h:119)]),
    27: EngravingScene(setting:"d",items:[EngravingPlacement(object:"openBook",x:68,y:34,w:490,h:222), EngravingPlacement(object:"quill",x:35,y:15,w:99,h:150), EngravingPlacement(object:"quill",x:505,y:15,w:99,h:150)]),
    28: EngravingScene(setting:"g",items:[EngravingPlacement(object:"boundBook",x:89,y:15,w:189,h:229), EngravingPlacement(object:"paperFan",x:298,y:30,w:219,h:207), EngravingPlacement(object:"fern",x:520,y:78,w:67,h:167)]),
    29: EngravingScene(setting:"w",items:[EngravingPlacement(object:"spectacles",x:73,y:84,w:221,h:142), EngravingPlacement(object:"candle",x:310,y:20,w:133,h:219), EngravingPlacement(object:"ruler",x:480,y:52,w:92,h:187)]),
    30: EngravingScene(setting:"l",items:[EngravingPlacement(object:"globe",x:204,y:10,w:217,h:224), EngravingPlacement(object:"map",x:36,y:87,w:230,h:150), EngravingPlacement(object:"compass",x:445,y:90,w:135,h:151)]),
    31: EngravingScene(setting:"g",items:[EngravingPlacement(object:"map",x:73,y:35,w:264,h:202), EngravingPlacement(object:"globe",x:365,y:14,w:190,h:230), EngravingPlacement(object:"flowers",x:521,y:113,w:72,h:121)]),
    32: EngravingScene(setting:"l",items:[EngravingPlacement(object:"map",x:54,y:42,w:260,h:188), EngravingPlacement(object:"compass",x:330,y:14,w:211,h:226), EngravingPlacement(object:"letter",x:460,y:131,w:140,h:99)]),
    33: EngravingScene(setting:"a",items:[EngravingPlacement(object:"boundBook",x:96,y:11,w:210,h:233), EngravingPlacement(object:"cabinet",x:330,y:10,w:215,h:233), EngravingPlacement(object:"key",x:491,y:133,w:104,h:105)]),
    34: EngravingScene(setting:"a",items:[EngravingPlacement(object:"cabinet",x:72,y:2,w:224,h:247), EngravingPlacement(object:"chest",x:338,y:49,w:229,h:197), EngravingPlacement(object:"hourglass",x:512,y:81,w:87,h:164)]),
    35: EngravingScene(setting:"d",items:[EngravingPlacement(object:"horn",x:81,y:31,w:241,h:211), EngravingPlacement(object:"quill",x:325,y:24,w:167,h:209), EngravingPlacement(object:"bell",x:501,y:96,w:105,h:144)]),
    36: EngravingScene(setting:"g",items:[EngravingPlacement(object:"scroll",x:64,y:19,w:210,h:221), EngravingPlacement(object:"flowers",x:300,y:19,w:157,h:220), EngravingPlacement(object:"boundBook",x:474,y:50,w:114,h:190)]),
    37: EngravingScene(setting:"d",items:[EngravingPlacement(object:"openBook",x:83,y:30,w:363,h:215), EngravingPlacement(object:"wax",x:452,y:83,w:126,h:126), EngravingPlacement(object:"quill",x:469,y:20,w:101,h:112)]),
    38: EngravingScene(setting:"g",items:[EngravingPlacement(object:"specimen",x:203,y:9,w:204,h:231), EngravingPlacement(object:"fern",x:44,y:20,w:137,h:223), EngravingPlacement(object:"quill",x:443,y:9,w:156,h:216)]),
    39: EngravingScene(setting:"g",items:[EngravingPlacement(object:"tree",x:210,y:4,w:220,h:238), EngravingPlacement(object:"specimen",x:54,y:58,w:137,h:179), EngravingPlacement(object:"flowers",x:454,y:43,w:137,h:194)]),
    40: EngravingScene(setting:"a",items:[EngravingPlacement(object:"scroll",x:74,y:18,w:215,h:224), EngravingPlacement(object:"hourglass",x:310,y:14,w:167,h:228), EngravingPlacement(object:"books",x:476,y:113,w:129,h:129)]),
    41: EngravingScene(setting:"l",items:[EngravingPlacement(object:"folio",x:61,y:38,w:242,h:207), EngravingPlacement(object:"cottage",x:329,y:67,w:232,h:173), EngravingPlacement(object:"fern",x:523,y:98,w:84,h:146)]),
    42: EngravingScene(setting:"d",items:[EngravingPlacement(object:"paperFan",x:90,y:30,w:265,h:214), EngravingPlacement(object:"specimen",x:380,y:43,w:177,h:197), EngravingPlacement(object:"flowers",x:516,y:101,w:83,h:135)]),
    43: EngravingScene(setting:"d",items:[EngravingPlacement(object:"hourglass",x:96,y:10,w:176,h:233), EngravingPlacement(object:"folio",x:291,y:30,w:245,h:212), EngravingPlacement(object:"inkwell",x:493,y:143,w:92,h:100)]),
    44: EngravingScene(setting:"g",items:[EngravingPlacement(object:"calendar",x:88,y:21,w:235,h:220), EngravingPlacement(object:"flowers",x:355,y:25,w:154,h:216), EngravingPlacement(object:"tea",x:505,y:139,w:100,h:103)]),
    45: EngravingScene(setting:"g",items:[EngravingPlacement(object:"ledger",x:83,y:17,w:199,h:227), EngravingPlacement(object:"tree",x:314,y:6,w:221,h:235), EngravingPlacement(object:"fern",x:529,y:86,w:77,h:156)]),
    46: EngravingScene(setting:"w",items:[EngravingPlacement(object:"calendar",x:91,y:18,w:213,h:226), EngravingPlacement(object:"clock",x:343,y:6,w:159,h:238), EngravingPlacement(object:"tea",x:493,y:142,w:111,h:102)]),
    47: EngravingScene(setting:"a",items:[EngravingPlacement(object:"shelf",x:187,y:3,w:244,h:243), EngravingPlacement(object:"boundBook",x:34,y:68,w:125,h:173), EngravingPlacement(object:"harvest",x:461,y:94,w:152,h:148)]),
    48: EngravingScene(setting:"d",items:[EngravingPlacement(object:"boundBook",x:85,y:11,w:205,h:232), EngravingPlacement(object:"wax",x:302,y:108,w:123,h:127), EngravingPlacement(object:"vase",x:446,y:45,w:131,h:195)]),
    49: EngravingScene(setting:"d",items:[EngravingPlacement(object:"paperFan",x:92,y:18,w:286,h:222), EngravingPlacement(object:"quill",x:387,y:20,w:169,h:211), EngravingPlacement(object:"inkwell",x:514,y:142,w:89,h:102)]),
    50: EngravingScene(setting:"a",items:[EngravingPlacement(object:"books",x:67,y:69,w:256,h:175), EngravingPlacement(object:"ledger",x:350,y:7,w:198,h:237), EngravingPlacement(object:"hourglass",x:516,y:30,w:85,h:150)]),
    51: EngravingScene(setting:"a",items:[EngravingPlacement(object:"ledger",x:69,y:12,w:196,h:230), EngravingPlacement(object:"clock",x:302,y:0,w:174,h:242), EngravingPlacement(object:"letterBox",x:479,y:92,w:125,h:151)]),
    52: EngravingScene(setting:"l",items:[EngravingPlacement(object:"gate",x:215,y:20,w:206,h:221), EngravingPlacement(object:"cottage",x:44,y:66,w:184,h:168), EngravingPlacement(object:"flowers",x:456,y:31,w:134,h:205)]),
    53: EngravingScene(setting:"g",items:[EngravingPlacement(object:"globe",x:110,y:11,w:202,h:232), EngravingPlacement(object:"openBook",x:307,y:80,w:288,h:157), EngravingPlacement(object:"fern",x:39,y:85,w:90,h:154)]),
    54: EngravingScene(setting:"l",items:[EngravingPlacement(object:"map",x:76,y:16,w:345,h:221), EngravingPlacement(object:"compass",x:426,y:39,w:164,h:200), EngravingPlacement(object:"flowers",x:44,y:110,w:68,h:130)]),
    55: EngravingScene(setting:"g",items:[EngravingPlacement(object:"harvest",x:226,y:17,w:200,h:224), EngravingPlacement(object:"specimen",x:69,y:43,w:148,h:199), EngravingPlacement(object:"vase",x:463,y:40,w:129,h:201)]),
    56: EngravingScene(setting:"l",items:[EngravingPlacement(object:"bridge",x:202,y:62,w:282,h:175), EngravingPlacement(object:"letter",x:47,y:57,w:195,h:132), EngravingPlacement(object:"key",x:487,y:68,w:119,h:138)]),
    57: EngravingScene(setting:"d",items:[EngravingPlacement(object:"crest",x:198,y:4,w:238,h:239), EngravingPlacement(object:"boundBook",x:54,y:74,w:141,h:166), EngravingPlacement(object:"quill",x:475,y:12,w:123,h:218)]),
    58: EngravingScene(setting:"l",items:[EngravingPlacement(object:"cottage",x:89,y:57,w:245,h:184), EngravingPlacement(object:"gate",x:353,y:39,w:148,h:203), EngravingPlacement(object:"tree",x:511,y:15,w:103,h:220)]),
    59: EngravingScene(setting:"d",items:[EngravingPlacement(object:"desk",x:208,y:12,w:269,h:231), EngravingPlacement(object:"key",x:42,y:64,w:145,h:153), EngravingPlacement(object:"clock",x:499,y:23,w:105,h:211)]),
    60: EngravingScene(setting:"w",items:[EngravingPlacement(object:"sun",x:68,y:27,w:156,h:157), EngravingPlacement(object:"window",x:239,y:8,w:166,h:236), EngravingPlacement(object:"moon",x:433,y:32,w:155,h:172)]),
    61: EngravingScene(setting:"d",items:[EngravingPlacement(object:"globe",x:75,y:8,w:192,h:235), EngravingPlacement(object:"letter",x:298,y:62,w:242,h:175), EngravingPlacement(object:"quill",x:486,y:17,w:119,h:204)]),
    62: EngravingScene(setting:"a",items:[EngravingPlacement(object:"cabinet",x:77,y:8,w:206,h:236), EngravingPlacement(object:"shelf",x:321,y:9,w:213,h:234), EngravingPlacement(object:"key",x:524,y:120,w:81,h:118)]),
    63: EngravingScene(setting:"d",items:[EngravingPlacement(object:"lock",x:211,y:8,w:216,h:234), EngravingPlacement(object:"key",x:53,y:54,w:167,h:161), EngravingPlacement(object:"letter",x:431,y:94,w:177,h:145)]),
    64: EngravingScene(setting:"a",items:[EngravingPlacement(object:"chest",x:204,y:34,w:258,h:207), EngravingPlacement(object:"wax",x:61,y:81,w:135,h:150), EngravingPlacement(object:"boundBook",x:478,y:38,w:120,h:203)]),
    65: EngravingScene(setting:"w",items:[EngravingPlacement(object:"bell",x:75,y:35,w:178,h:206), EngravingPlacement(object:"calendar",x:267,y:14,w:209,h:226), EngravingPlacement(object:"lantern",x:494,y:40,w:108,h:199)]),
    66: EngravingScene(setting:"d",items:[EngravingPlacement(object:"spectacles",x:66,y:72,w:237,h:143), EngravingPlacement(object:"openBook",x:288,y:46,w:278,h:193), EngravingPlacement(object:"candle",x:539,y:66,w:67,h:174)]),
    67: EngravingScene(setting:"d",items:[EngravingPlacement(object:"openBook",x:70,y:31,w:351,h:212), EngravingPlacement(object:"compass",x:444,y:43,w:151,h:193), EngravingPlacement(object:"flowers",x:32,y:89,w:70,h:152)]),
    68: EngravingScene(setting:"d",items:[EngravingPlacement(object:"folio",x:71,y:18,w:279,h:226), EngravingPlacement(object:"inkwell",x:386,y:111,w:135,h:132), EngravingPlacement(object:"quill",x:504,y:15,w:96,h:174)]),
    69: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:80,y:53,w:223,h:175), EngravingPlacement(object:"openBook",x:306,y:54,w:277,h:184), EngravingPlacement(object:"fern",x:548,y:30,w:68,h:160)]),
    70: EngravingScene(setting:"g",items:[EngravingPlacement(object:"boundBook",x:92,y:12,w:202,h:231), EngravingPlacement(object:"flowers",x:340,y:15,w:169,h:224), EngravingPlacement(object:"inkwell",x:513,y:128,w:90,h:110)]),
    71: EngravingScene(setting:"d",items:[EngravingPlacement(object:"paperFan",x:100,y:10,w:293,h:236), EngravingPlacement(object:"inkwell",x:399,y:119,w:115,h:124), EngravingPlacement(object:"quill",x:502,y:23,w:101,h:191)]),
    72: EngravingScene(setting:"a",items:[EngravingPlacement(object:"ledger",x:75,y:8,w:202,h:234), EngravingPlacement(object:"books",x:316,y:90,w:255,h:153), EngravingPlacement(object:"calendar",x:523,y:14,w:88,h:128)]),
    73: EngravingScene(setting:"d",items:[EngravingPlacement(object:"paperFan",x:89,y:30,w:260,h:212), EngravingPlacement(object:"wax",x:370,y:110,w:118,h:121), EngravingPlacement(object:"quill",x:490,y:16,w:114,h:217)]),
    74: EngravingScene(setting:"d",items:[EngravingPlacement(object:"openBook",x:86,y:18,w:385,h:228), EngravingPlacement(object:"magnifier",x:464,y:68,w:135,h:163), EngravingPlacement(object:"fern",x:35,y:82,w:76,h:162)]),
    75: EngravingScene(setting:"g",items:[EngravingPlacement(object:"boundBook",x:77,y:15,w:223,h:230), EngravingPlacement(object:"specimen",x:322,y:33,w:189,h:208), EngravingPlacement(object:"flowers",x:535,y:78,w:73,h:165)]),
    76: EngravingScene(setting:"a",items:[EngravingPlacement(object:"ledger",x:92,y:12,w:231,h:232), EngravingPlacement(object:"quill",x:344,y:16,w:175,h:214), EngravingPlacement(object:"wax",x:495,y:124,w:111,h:119)]),
    77: EngravingScene(setting:"g",items:[EngravingPlacement(object:"scroll",x:78,y:26,w:203,h:217), EngravingPlacement(object:"tree",x:312,y:8,w:213,h:230), EngravingPlacement(object:"flowers",x:535,y:96,w:80,h:145)]),
    78: EngravingScene(setting:"d",items:[EngravingPlacement(object:"scroll",x:73,y:20,w:207,h:222), EngravingPlacement(object:"magnifier",x:306,y:40,w:196,h:196), EngravingPlacement(object:"quill",x:520,y:30,w:81,h:174)]),
    79: EngravingScene(setting:"d",items:[EngravingPlacement(object:"boundBook",x:88,y:17,w:220,h:227), EngravingPlacement(object:"letter",x:330,y:76,w:250,h:163), EngravingPlacement(object:"wax",x:497,y:28,w:101,h:104)]),
    80: EngravingScene(setting:"a",items:[EngravingPlacement(object:"chest",x:86,y:39,w:232,h:201), EngravingPlacement(object:"books",x:331,y:66,w:231,h:177), EngravingPlacement(object:"lock",x:526,y:19,w:77,h:140)]),
    81: EngravingScene(setting:"a",items:[EngravingPlacement(object:"boundBook",x:87,y:13,w:204,h:229), EngravingPlacement(object:"specimen",x:326,y:13,w:205,h:231), EngravingPlacement(object:"key",x:520,y:118,w:86,h:120)]),
    82: EngravingScene(setting:"a",items:[EngravingPlacement(object:"cabinet",x:75,y:7,w:223,h:237), EngravingPlacement(object:"lock",x:324,y:27,w:171,h:214), EngravingPlacement(object:"scroll",x:511,y:67,w:97,h:174)]),
    83: EngravingScene(setting:"g",items:[EngravingPlacement(object:"specimen",x:86,y:13,w:219,h:229), EngravingPlacement(object:"books",x:350,y:80,w:230,h:164)]),
    84: EngravingScene(setting:"d",items:[EngravingPlacement(object:"folio",x:88,y:22,w:265,h:219), EngravingPlacement(object:"letter",x:366,y:71,w:210,h:167), EngravingPlacement(object:"wax",x:491,y:9,w:109,h:108)]),
    85: EngravingScene(setting:"l",items:[EngravingPlacement(object:"gate",x:218,y:17,w:212,h:227), EngravingPlacement(object:"books",x:35,y:105,w:164,h:139), EngravingPlacement(object:"tree",x:470,y:17,w:137,h:221)]),
    86: EngravingScene(setting:"d",items:[EngravingPlacement(object:"folio",x:91,y:29,w:283,h:210), EngravingPlacement(object:"specimen",x:365,y:10,w:177,h:232), EngravingPlacement(object:"quill",x:529,y:19,w:75,h:181)]),
    87: EngravingScene(setting:"d",items:[EngravingPlacement(object:"books",x:58,y:54,w:253,h:190), EngravingPlacement(object:"letter",x:336,y:52,w:239,h:185), EngravingPlacement(object:"wax",x:450,y:8,w:125,h:102)]),
    88: EngravingScene(setting:"d",items:[EngravingPlacement(object:"chest",x:65,y:50,w:260,h:194),EngravingPlacement(object:"letter",x:330,y:71,w:251,h:168),EngravingPlacement(object:"key",x:497,y:12,w:101,h:110)]),
    89: EngravingScene(setting:"d",items:[EngravingPlacement(object:"bookIndex",x:65,y:7,w:250,h:237),EngravingPlacement(object:"spectacles",x:330,y:94,w:245,h:123),EngravingPlacement(object:"quill",x:522,y:10,w:84,h:177)]),
    90: EngravingScene(setting:"d",items:[EngravingPlacement(object:"quotationSlip",x:76,y:28,w:272,h:216),EngravingPlacement(object:"magnifier",x:368,y:37,w:190,h:190),EngravingPlacement(object:"inkwell",x:538,y:153,w:76,h:88)]),
    91: EngravingScene(setting:"g",items:[EngravingPlacement(object:"botanicalTwin",x:83,y:10,w:256,h:231),EngravingPlacement(object:"openBook",x:352,y:58,w:244,h:184)]),
    92: EngravingScene(setting:"d",items:[EngravingPlacement(object:"botanicalTwin",x:366,y:11,w:222,h:231),EngravingPlacement(object:"quotationSlip",x:66,y:44,w:272,h:190),EngravingPlacement(object:"wax",x:243,y:131,w:102,h:102)]),
    93: EngravingScene(setting:"d",items:[EngravingPlacement(object:"balance",x:203,y:12,w:244,h:232),EngravingPlacement(object:"boundBook",x:30,y:91,w:173,h:150),EngravingPlacement(object:"scroll",x:478,y:51,w:125,h:190)]),
    94: EngravingScene(setting:"d",items:[EngravingPlacement(object:"balance",x:70,y:15,w:216,h:224),EngravingPlacement(object:"quotationSlip",x:330,y:42,w:265,h:194)]),
    95: EngravingScene(setting:"w",items:[EngravingPlacement(object:"rootChart",x:82,y:6,w:231,h:239),EngravingPlacement(object:"scroll",x:357,y:27,w:180,h:213),EngravingPlacement(object:"fern",x:523,y:41,w:86,h:193)]),
    96: EngravingScene(setting:"d",items:[EngravingPlacement(object:"rootChart",x:344,y:8,w:220,h:233),EngravingPlacement(object:"openBook",x:56,y:64,w:266,h:177),EngravingPlacement(object:"quill",x:570,y:10,w:54,h:170)]),
    97: EngravingScene(setting:"d",items:[EngravingPlacement(object:"quotationSlip",x:52,y:24,w:290,h:220),EngravingPlacement(object:"quill",x:370,y:9,w:132,h:218),EngravingPlacement(object:"inkwell",x:488,y:150,w:105,h:94)]),
    98: EngravingScene(setting:"d",items:[EngravingPlacement(object:"quotationSlip",x:203,y:19,w:283,h:220),EngravingPlacement(object:"spectacles",x:28,y:119,w:187,h:96),EngravingPlacement(object:"flowers",x:505,y:26,w:112,h:206)]),
    99: EngravingScene(setting:"g",items:[EngravingPlacement(object:"botanicalTwin",x:187,y:7,w:261,h:237),EngravingPlacement(object:"rootChart",x:32,y:63,w:154,h:176),EngravingPlacement(object:"bookIndex",x:464,y:34,w:137,h:206)]),
    100: EngravingScene(setting:"d",items:[EngravingPlacement(object:"botanicalTwin",x:383,y:4,w:213,h:238),EngravingPlacement(object:"bookIndex",x:69,y:25,w:230,h:214),EngravingPlacement(object:"bookmarkRibbon",x:270,y:55,w:73,h:171)]),
    101: EngravingScene(setting:"a",items:[EngravingPlacement(object:"ledger",x:65,y:14,w:259,h:227),EngravingPlacement(object:"libraryStamp",x:356,y:48,w:151,h:191),EngravingPlacement(object:"scroll",x:525,y:45,w:96,h:188)]),
    102: EngravingScene(setting:"d",items:[EngravingPlacement(object:"cardPacket",x:72,y:22,w:256,h:221),EngravingPlacement(object:"hourglass",x:355,y:20,w:126,h:219),EngravingPlacement(object:"quill",x:510,y:29,w:91,h:184)]),
    103: EngravingScene(setting:"d",items:[EngravingPlacement(object:"bookmarkRibbon",x:83,y:15,w:125,h:225),EngravingPlacement(object:"boundBook",x:237,y:11,w:220,h:230),EngravingPlacement(object:"fern",x:497,y:16,w:117,h:224)]),
    104: EngravingScene(setting:"a",items:[EngravingPlacement(object:"bookIndex",x:343,y:9,w:218,h:231),EngravingPlacement(object:"shelf",x:46,y:31,w:262,h:207),EngravingPlacement(object:"key",x:526,y:128,w:85,h:112)]),
    105: EngravingScene(setting:"d",items:[EngravingPlacement(object:"ledger",x:71,y:24,w:264,h:212),EngravingPlacement(object:"clock",x:372,y:33,w:175,h:175),EngravingPlacement(object:"bookmarkRibbon",x:544,y:14,w:77,h:202)]),
    106: EngravingScene(setting:"d",items:[EngravingPlacement(object:"cardPacket",x:343,y:18,w:234,h:219),EngravingPlacement(object:"calendar",x:70,y:17,w:229,h:225)]),
    107: EngravingScene(setting:"d",items:[EngravingPlacement(object:"folio",x:78,y:28,w:266,h:211),EngravingPlacement(object:"quill",x:360,y:8,w:121,h:222),EngravingPlacement(object:"bookmarkRibbon",x:493,y:25,w:100,h:202)]),
    108: EngravingScene(setting:"w",items:[EngravingPlacement(object:"bookIndex",x:78,y:18,w:243,h:224),EngravingPlacement(object:"globe",x:351,y:19,w:208,h:218),EngravingPlacement(object:"compass",x:534,y:121,w:88,h:88)]),
    109: EngravingScene(setting:"d",items:[EngravingPlacement(object:"quotationSlip",x:57,y:35,w:259,h:208),EngravingPlacement(object:"botanicalTwin",x:344,y:7,w:193,h:235),EngravingPlacement(object:"quill",x:527,y:10,w:86,h:191)]),
    110: EngravingScene(setting:"d",items:[EngravingPlacement(object:"bookIndex",x:65,y:13,w:233,h:229),EngravingPlacement(object:"ledger",x:307,y:30,w:217,h:211),EngravingPlacement(object:"libraryStamp",x:512,y:132,w:102,h:106)]),
    111: EngravingScene(setting:"d",items:[EngravingPlacement(object:"cardPacket",x:74,y:27,w:230,h:213),EngravingPlacement(object:"hourglass",x:325,y:12,w:140,h:228),EngravingPlacement(object:"bookmarkRibbon",x:504,y:12,w:89,h:221)]),
    112: EngravingScene(setting:"d",items:[EngravingPlacement(object:"ledger",x:65,y:15,w:270,h:227),EngravingPlacement(object:"botanicalTwin",x:353,y:5,w:163,h:237),EngravingPlacement(object:"libraryStamp",x:523,y:132,w:95,h:105)]),
    113: EngravingScene(setting:"d",items:[EngravingPlacement(object:"books",x:53,y:40,w:252,h:202),EngravingPlacement(object:"boundBook",x:330,y:8,w:196,h:232),EngravingPlacement(object:"wax",x:520,y:130,w:94,h:106)]),
    114: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:50,y:30,w:260,h:212),EngravingPlacement(object:"quotationSlip",x:322,y:18,w:239,h:223),EngravingPlacement(object:"bookmarkRibbon",x:537,y:12,w:70,h:180)]),
    115: EngravingScene(setting:"d",items:[EngravingPlacement(object:"openBook",x:53,y:50,w:298,h:189),EngravingPlacement(object:"magnifier",x:360,y:18,w:190,h:204),EngravingPlacement(object:"bookmarkRibbon",x:541,y:6,w:72,h:177)]),
    116: EngravingScene(setting:"d",items:[EngravingPlacement(object:"quotationSlip",x:60,y:30,w:230,h:207),EngravingPlacement(object:"letter",x:324,y:39,w:246,h:200),EngravingPlacement(object:"magnifier",x:235,y:9,w:151,h:161)]),
        117: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:78,y:25,w:230,h:208),EngravingPlacement(object:"quotationSlip",x:300,y:18,w:215,h:220),EngravingPlacement(object:"quill",x:490,y:16,w:105,h:212)]),
        118: EngravingScene(setting:"d",items:[EngravingPlacement(object:"openBook",x:62,y:42,w:326,h:196),EngravingPlacement(object:"bookmarkRibbon",x:410,y:5,w:83,h:211),EngravingPlacement(object:"quotationSlip",x:480,y:65,w:121,h:173)]),
        119: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:62,y:36,w:276,h:205),EngravingPlacement(object:"quill",x:350,y:15,w:142,h:225),EngravingPlacement(object:"bookIndex",x:488,y:73,w:119,h:164)]),
        120: EngravingScene(setting:"w",items:[EngravingPlacement(object:"letterBox",x:62,y:36,w:276,h:205),EngravingPlacement(object:"paperFan",x:350,y:15,w:142,h:225),EngravingPlacement(object:"wax",x:488,y:73,w:119,h:164)]),
        121: EngravingScene(setting:"d",items:[EngravingPlacement(object:"camera",x:62,y:36,w:276,h:205),EngravingPlacement(object:"folio",x:350,y:15,w:142,h:225),EngravingPlacement(object:"magnifier",x:488,y:73,w:119,h:164)]),
        122: EngravingScene(setting:"d",items:[EngravingPlacement(object:"quotationSlip",x:62,y:36,w:276,h:205),EngravingPlacement(object:"spectacles",x:350,y:15,w:142,h:225),EngravingPlacement(object:"bookmarkRibbon",x:488,y:73,w:119,h:164)]),
        123: EngravingScene(setting:"w",items:[EngravingPlacement(object:"inkwell",x:62,y:36,w:276,h:205),EngravingPlacement(object:"quill",x:350,y:15,w:142,h:225),EngravingPlacement(object:"paperFan",x:488,y:73,w:119,h:164)]),
        124: EngravingScene(setting:"w",items:[EngravingPlacement(object:"openBook",x:62,y:36,w:276,h:205),EngravingPlacement(object:"tea",x:350,y:15,w:142,h:225),EngravingPlacement(object:"spectacles",x:488,y:73,w:119,h:164)]),
        125: EngravingScene(setting:"a",items:[EngravingPlacement(object:"globe",x:62,y:36,w:276,h:205),EngravingPlacement(object:"map",x:350,y:15,w:142,h:225),EngravingPlacement(object:"bookIndex",x:488,y:73,w:119,h:164)]),
        126: EngravingScene(setting:"a",items:[EngravingPlacement(object:"cabinet",x:62,y:36,w:276,h:205),EngravingPlacement(object:"boundBook",x:350,y:15,w:142,h:225),EngravingPlacement(object:"key",x:488,y:73,w:119,h:164)]),
        127: EngravingScene(setting:"d",items:[EngravingPlacement(object:"cardPacket",x:62,y:36,w:276,h:205),EngravingPlacement(object:"hourglass",x:350,y:15,w:142,h:225),EngravingPlacement(object:"ledger",x:488,y:73,w:119,h:164)]),
        128: EngravingScene(setting:"a",items:[EngravingPlacement(object:"shelf",x:62,y:36,w:276,h:205),EngravingPlacement(object:"bookmarkRibbon",x:350,y:15,w:142,h:225),EngravingPlacement(object:"flowers",x:488,y:73,w:119,h:164)]),
        129: EngravingScene(setting:"g",items:[EngravingPlacement(object:"crest",x:62,y:36,w:276,h:205),EngravingPlacement(object:"fern",x:350,y:15,w:142,h:225),EngravingPlacement(object:"letter",x:488,y:73,w:119,h:164)]),
        130: EngravingScene(setting:"a",items:[EngravingPlacement(object:"lock",x:62,y:36,w:276,h:205),EngravingPlacement(object:"key",x:350,y:15,w:142,h:225),EngravingPlacement(object:"folio",x:488,y:73,w:119,h:164)]),
        131: EngravingScene(setting:"a",items:[EngravingPlacement(object:"chest",x:62,y:36,w:276,h:205),EngravingPlacement(object:"libraryStamp",x:350,y:15,w:142,h:225),EngravingPlacement(object:"ledger",x:488,y:73,w:119,h:164)]),
        132: EngravingScene(setting:"w",items:[EngravingPlacement(object:"spectacles",x:62,y:36,w:276,h:205),EngravingPlacement(object:"openBook",x:350,y:15,w:142,h:225),EngravingPlacement(object:"lantern",x:488,y:73,w:119,h:164)]),
        133: EngravingScene(setting:"g",items:[EngravingPlacement(object:"calendar",x:62,y:36,w:276,h:205),EngravingPlacement(object:"bell",x:350,y:15,w:142,h:225),EngravingPlacement(object:"botanicalTwin",x:488,y:73,w:119,h:164)]),
    134: EngravingScene(setting:"a",items:[EngravingPlacement(object:"bookIndex",x:76,y:8,w:209,h:235),EngravingPlacement(object:"globe",x:303,y:24,w:214,h:215),EngravingPlacement(object:"key",x:524,y:119,w:86,h:119)]),
    135: EngravingScene(setting:"d",items:[EngravingPlacement(object:"openBook",x:62,y:49,w:298,h:193),EngravingPlacement(object:"magnifier",x:361,y:18,w:218,h:222)]),
    136: EngravingScene(setting:"d",items:[EngravingPlacement(object:"letter",x:64,y:27,w:238,h:215),EngravingPlacement(object:"openBook",x:327,y:15,w:205,h:227),EngravingPlacement(object:"spectacles",x:535,y:68,w:84,h:174)]),
    137: EngravingScene(setting:"d",items:[EngravingPlacement(object:"balance",x:64,y:27,w:238,h:215),EngravingPlacement(object:"paperFan",x:327,y:15,w:205,h:227),EngravingPlacement(object:"quill",x:535,y:68,w:84,h:174)]),
    138: EngravingScene(setting:"w",items:[EngravingPlacement(object:"letterBox",x:64,y:27,w:238,h:215),EngravingPlacement(object:"letter",x:327,y:15,w:205,h:227),EngravingPlacement(object:"key",x:535,y:68,w:84,h:174)]),
    139: EngravingScene(setting:"d",items:[EngravingPlacement(object:"bell",x:64,y:27,w:238,h:215),EngravingPlacement(object:"openBook",x:327,y:15,w:205,h:227),EngravingPlacement(object:"quill",x:535,y:68,w:84,h:174)]),
    140: EngravingScene(setting:"g",items:[EngravingPlacement(object:"rootChart",x:64,y:27,w:238,h:215),EngravingPlacement(object:"fern",x:327,y:15,w:205,h:227),EngravingPlacement(object:"bookIndex",x:535,y:68,w:84,h:174)]),
    141: EngravingScene(setting:"g",items:[EngravingPlacement(object:"botanicalTwin",x:64,y:27,w:238,h:215),EngravingPlacement(object:"openBook",x:327,y:15,w:205,h:227),EngravingPlacement(object:"magnifier",x:535,y:68,w:84,h:174)]),
    142: EngravingScene(setting:"a",items:[EngravingPlacement(object:"scroll",x:64,y:27,w:238,h:215),EngravingPlacement(object:"ledger",x:327,y:15,w:205,h:227),EngravingPlacement(object:"hourglass",x:535,y:68,w:84,h:174)]),
    143: EngravingScene(setting:"d",items:[EngravingPlacement(object:"quotationSlip",x:64,y:27,w:238,h:215),EngravingPlacement(object:"spectacles",x:327,y:15,w:205,h:227),EngravingPlacement(object:"inkwell",x:535,y:68,w:84,h:174)]),
    144: EngravingScene(setting:"a",items:[EngravingPlacement(object:"folio",x:64,y:27,w:238,h:215),EngravingPlacement(object:"paperFan",x:327,y:15,w:205,h:227),EngravingPlacement(object:"bookmarkRibbon",x:535,y:68,w:84,h:174)]),
    145: EngravingScene(setting:"a",items:[EngravingPlacement(object:"boundBook",x:64,y:27,w:238,h:215),EngravingPlacement(object:"bookIndex",x:327,y:15,w:205,h:227),EngravingPlacement(object:"flowers",x:535,y:68,w:84,h:174)]),
    146: EngravingScene(setting:"w",items:[EngravingPlacement(object:"openBook",x:64,y:27,w:238,h:215),EngravingPlacement(object:"spectacles",x:327,y:15,w:205,h:227),EngravingPlacement(object:"candle",x:535,y:68,w:84,h:174)]),
    147: EngravingScene(setting:"d",items:[EngravingPlacement(object:"bookmarkRibbon",x:64,y:27,w:238,h:215),EngravingPlacement(object:"ledger",x:327,y:15,w:205,h:227),EngravingPlacement(object:"quill",x:535,y:68,w:84,h:174)]),
    148: EngravingScene(setting:"w",items:[EngravingPlacement(object:"globe",x:64,y:27,w:238,h:215),EngravingPlacement(object:"compass",x:327,y:15,w:205,h:227),EngravingPlacement(object:"bookIndex",x:535,y:68,w:84,h:174)]),
    149: EngravingScene(setting:"a",items:[EngravingPlacement(object:"cabinet",x:64,y:27,w:238,h:215),EngravingPlacement(object:"ledger",x:327,y:15,w:205,h:227),EngravingPlacement(object:"key",x:535,y:68,w:84,h:174)]),
    150: EngravingScene(setting:"g",items:[EngravingPlacement(object:"scroll",x:64,y:27,w:238,h:215),EngravingPlacement(object:"flowers",x:327,y:15,w:205,h:227),EngravingPlacement(object:"quotationSlip",x:535,y:68,w:84,h:174)]),
    151: EngravingScene(setting:"a",items:[EngravingPlacement(object:"shelf",x:64,y:27,w:238,h:215),EngravingPlacement(object:"boundBook",x:327,y:15,w:205,h:227),EngravingPlacement(object:"wax",x:535,y:68,w:84,h:174)]),
    152: EngravingScene(setting:"d",items:[EngravingPlacement(object:"boundBook",x:64,y:27,w:238,h:215),EngravingPlacement(object:"paperFan",x:327,y:15,w:205,h:227),EngravingPlacement(object:"libraryStamp",x:535,y:68,w:84,h:174)]),
    153: EngravingScene(setting:"d",items:[EngravingPlacement(object:"ledger",x:64,y:27,w:238,h:215),EngravingPlacement(object:"quill",x:327,y:15,w:205,h:227),EngravingPlacement(object:"inkwell",x:535,y:68,w:84,h:174)]),
    154: EngravingScene(setting:"d",items:[EngravingPlacement(object:"cardPacket",x:64,y:27,w:238,h:215),EngravingPlacement(object:"calendar",x:327,y:15,w:205,h:227),EngravingPlacement(object:"hourglass",x:535,y:68,w:84,h:174)]),
    155: EngravingScene(setting:"d",items:[EngravingPlacement(object:"desk",x:60,y:49,w:295,h:190),EngravingPlacement(object:"paperFan",x:385,y:19,w:207,h:223)]),
    156: EngravingScene(setting:"a",items:[EngravingPlacement(object:"ledger",x:69,y:12,w:244,h:230),EngravingPlacement(object:"key",x:350,y:35,w:152,h:207),EngravingPlacement(object:"libraryStamp",x:513,y:110,w:100,h:128)]),
    157: EngravingScene(setting:"d",items:[EngravingPlacement(object:"bell",x:78,y:28,w:176,h:204),EngravingPlacement(object:"quotationSlip",x:248,y:70,w:250,h:167),EngravingPlacement(object:"openBook",x:460,y:111,w:151,h:126)])
]
private let engravingDay:[String:Color] = ["ink":Color(red:0.33333,green:0.28627,blue:0.21569), "paper":Color(red:0.90980,green:0.85098,blue:0.71765), "light":Color(red:0.96471,green:0.92941,blue:0.83137), "shade":Color(red:0.82353,green:0.77255,blue:0.65882), "leather":Color(red:0.49020,green:0.36471,blue:0.29412), "wood":Color(red:0.66667,green:0.50980,blue:0.34902), "sage":Color(red:0.52941,green:0.59216,blue:0.47843), "leaf":Color(red:0.32549,green:0.42353,blue:0.31765), "gold":Color(red:0.72549,green:0.60392,blue:0.39608), "rose":Color(red:0.72157,green:0.45882,blue:0.40392), "sky":Color(red:0.65098,green:0.72549,blue:0.71765), "stone":Color(red:0.76078,green:0.67451,blue:0.53333), "muted":Color(red:0.55294,green:0.50196,blue:0.41569), "flame":Color(red:0.88235,green:0.74118,blue:0.46667)]
private let engravingNight:[String:Color] = ["ink":Color(red:0.59216,green:0.55294,blue:0.48235), "paper":Color(red:0.44706,green:0.42353,blue:0.38039), "light":Color(red:0.83529,green:0.77647,blue:0.61569), "shade":Color(red:0.14510,green:0.20392,blue:0.26275), "leather":Color(red:0.31765,green:0.24706,blue:0.26275), "wood":Color(red:0.40000,green:0.32549,blue:0.27059), "sage":Color(red:0.26667,green:0.36471,blue:0.32549), "leaf":Color(red:0.43529,green:0.54902,blue:0.46275), "gold":Color(red:0.74510,green:0.60392,blue:0.35686), "rose":Color(red:0.54510,green:0.36863,blue:0.34902), "sky":Color(red:0.21961,green:0.30588,blue:0.38431), "stone":Color(red:0.45490,green:0.43137,blue:0.40392), "muted":Color(red:0.43529,green:0.46667,blue:0.45490), "flame":Color(red:0.91373,green:0.74902,blue:0.46275)]

func heritageScene(_ page: ChildPage) -> Int {
    switch page.kind {
    case .translationStudio:
        switch page.index { case 0:return 1; case 1:return 6; case 2:return 7; case 3:return 8; case 4:return 10; case 5:return 11; case 6:return 12; case 7:return 9; case 8:return 68; case 9:return 69; case 10:return 116; case 11:return 157; default:return 1 }
    case .translation:return page.index == 1 ? 3 : page.index == 2 ? 13 : 2
    case .conversation:return page.index == 3 ? 114 : page.index == 2 ? 88 : page.index == 1 ? 5 : 4
    case .writingStudio:
        switch page.index { case 1:return 16; case 2:return 17; case 3:return 18; case 4:return 19; case 5:return 20; case 6:return 21; case 7:return 109; default:return 14 }
    case .draftEditor:return page.index == 1 ? 107 : 15
    case .readingLibrary:
        switch page.index { case 1:return 23; case 2:return 24; case 3:return 25; case 4:return 26; case 5:return 27; case 6:return 28; case 7:return 29; case 8:return 115; default:return 22 }
    case .languages:return page.index == 1 ? 32 : page.index == 2 ? 34 : page.index == 3 ? 110 : 30
    case .language:return page.index < 0 ? 33 : page.index > 0 ? 108 : 31
    case .wordActions:
        switch page.index { case 1:return 35; case 2:return 38; case 3:return 39; case 4:return 40; case 5:return 41; default:return 74 }
    case .idiom:return page.key.isEmpty ? 36 : 37
    case .idiomPassage:return page.index == 0 ? 77 : 78
    case .wordSection,.wordPassage:
        let first:Int
        switch page.key {
        case "Meanings": first=89
        case "Synonyms": first=91
        case "Antonyms": first=93
        case "Etymology": first=95
        case "Usage Examples": first=97
        case "Related Words": first=99
        default: first=89
        }
        return first + (page.kind == .wordPassage ? 1 : 0)
    case .sources:return 101
    case .profile:return 57
    case .practice:return page.index == 3 ? 111 : page.index == 2 ? 102 : page.index == 1 ? 43 : 42
    case .studyList:
        switch page.index { case 1:return 44; case 2:return 45; case 3:return 46; default:return 50 }
    case .collection:return page.index == 2 ? 48 : page.index == 1 ? 75 : page.index == 4 ? 87 : page.index == 3 ? 104 : page.key == "Favorites" ? 103 : 47
    case .noteEditor:return 49
    case .note:return page.index == 1 ? 86 : 70
    case .newNote:return 71
    case .newStudyList:return page.index == 1 ? 106 : 72
    case .addToStudy:return 83
    case .editStudyList:return 76
    case .newTemplate:return 73
    case .editTemplate:return 79
    case .template:return 84
    case .templateDraft:return 85
    case .history:return page.index == 1 ? 51 : 105
    case .onboarding:
        switch page.index { case 1:return 53; case 2:return 54; case 3:return 55; case 4:return 56; case 5:return 57; default:return 52 }
    case .settings:
        switch page.index { case 1:return 60; case 2:return 61; case 3:return 62; case 4:return 63; case 5:return 64; case 6:return 65; case 7:return 66; case 8:return 67; case 9:return 80; case 10:return 81; case 11:return 82; case 12:return 112; case 13:return 113; case 14:return 117; case 15:return 118; case 17:return 134; case 19:return 155; case 20:return 156; case 18: switch page.key {case "2":return 136; case "3":return 137; case "13":return 138; case "35":return 139; case "38":return 140; case "39":return 141; case "40":return 142; case "41":return 143; case "9":return 144; case "24":return 145; case "25":return 146; case "28":return 147; case "31":return 148; case "33":return 149; case "37":return 150; case "47":return 151; case "48":return 152; case "49":return 153; case "50":return 154;default:return 135}; case 16: switch page.key {case "translation":return 119; case "communication":return 120; case "documents":return 121; case "text-selection":return 122; case "writing":return 123; case "reading":return 124; case "languages":return 125; case "offline-storage":return 126; case "study":return 127; case "personal-library":return 128; case "profile":return 129; case "privacy":return 130; case "backup":return 131; case "accessibility":return 132; case "reminders":return 133; default:return 67}; default:return 59 }
    }
}

private func engravingPath(_ text:String,placement:EngravingPlacement?) -> Path {
    let tokens = text.split(separator:" ")
    var index = 0
    func number() -> CGFloat {
        guard index < tokens.count else { return 0 }
        let value = Double(tokens[index]) ?? 0; index += 1
        return CGFloat(value)
    }
    func point() -> CGPoint {
        let x = number(), y = number()
        if let p = placement { return CGPoint(x:p.x+x*p.w/100,y:p.y+y*p.h/100) }
        return CGPoint(x:x,y:y)
    }
    var path = Path()
    while index < tokens.count {
        let command = tokens[index]; index += 1
        switch command {
        case "M": path.move(to:point())
        case "L": path.addLine(to:point())
        case "Q": let control = point(); let end = point(); path.addQuadCurve(to:end,control:control)
        case "C": let first = point(); let second = point(); let end = point(); path.addCurve(to:end,control1:first,control2:second)
        case "Z": path.closeSubpath()
        default: break
        }
    }
    return path
}
private func engravingLayers(_ id:Int) -> [EngravingLayer] {
    guard let scene = engravingScenes[id] else { return [] }
    var output:[EngravingLayer] = []
    func append(_ shape:EngravingShape,_ placement:EngravingPlacement?) {
        output.append(EngravingLayer(path:engravingPath(shape.path,placement:placement),fill:shape.fill,stroke:shape.stroke,
            width:shape.width*(placement.map{min($0.w,$0.h)/100} ?? 1),background:placement == nil))
    }
    for shape in engravingAtmosphere[scene.setting] ?? [] { append(shape,nil) }
    for shape in engravingBackdrops[scene.setting] ?? [] { append(shape,nil) }
    for placement in scene.items { for shape in engravingObjects[placement.object] ?? [] { append(shape,placement) } }
    return output
}
struct HeritageFrontispiece:View {
    let scene:Int
    @Environment(\.colorScheme) private var scheme
    @Environment(\.quietArtwork) private var quietArtwork
    private var vista: String {
        switch engravingScenes[scene]?.setting {
        case "g": return "detail-meadow"
        case "l": return "daily-bridge"
        case "w": return "search-quote"
        case "a": return "study-quote"
        default: return "notes-quote"
        }
    }
    var body: some View {
        if quietArtwork {
            engraving
        } else {
            GeometryReader { geo in
                ZStack(alignment: .bottomLeading) {
                    CountrysidePainting(name: countrysideImageName("ill-hero-cottage",
                        isDark: scheme == .dark, scene: vista), fadeLeft: 0, fadeBottom: 0.10)
                        .frame(width: geo.size.width * 0.79, height: geo.size.height)
                        .paperWash(0.12, 0.59)
                        .frame(maxWidth: .infinity, alignment: .trailing)
                    if scheme == .dark { NocturneAtmosphere() }
                    engraving.frame(width: geo.size.width * 0.61, height: geo.size.height * 0.78)
                }
            }.allowsHitTesting(false).accessibilityHidden(true)
        }
    }

    private var engraving: some View {
        let layers = engravingLayers(scene)
        let dark = scheme == .dark
        let palette = dark ? engravingNight : engravingDay
        return Canvas { context,size in
            let scale = min(size.width/640,size.height/280)
            var local = context
            local.translateBy(x:(size.width-640*scale)/2,y:(size.height-280*scale)/2)
            local.scaleBy(x:scale,y:scale)
            let wash = palette["sky"] ?? .clear
            local.fill(Path(ellipseIn:CGRect(x:28,y:15,width:584,height:252)),
                with:.radialGradient(Gradient(colors:[wash.opacity(dark ? 0.22 : 0.21),.clear]),center:CGPoint(x:320,y:147),startRadius:0,endRadius:275))
            let setting = engravingScenes[scene]?.setting
            if dark && (setting == "g" || setting == "l") {
                let light = palette["flame"] ?? .clear
                for (index,point) in [CGPoint(x:103,y:30),CGPoint(x:179,y:19),CGPoint(x:438,y:24),CGPoint(x:537,y:35),CGPoint(x:576,y:64)].enumerated() {
                    let radius:CGFloat = index % 2 == 0 ? 1.7 : 1.1
                    local.fill(Path(ellipseIn:CGRect(x:point.x-radius,y:point.y-radius,width:radius*2,height:radius*2)),with:.color(light.opacity(0.32)))
                }
            }
            for layer in layers {
                if let fill = palette[layer.fill] { local.fill(layer.path,with:.color(fill.opacity(layer.background ? 0.32 : 0.94))) }
                if let stroke = palette[layer.stroke],layer.width > 0 { local.stroke(layer.path,with:.color(stroke.opacity(layer.background ? 0.40 : 0.80)),style:StrokeStyle(lineWidth:layer.width,lineCap:.round,lineJoin:.round)) }
            }
        }.accessibilityHidden(true).allowsHitTesting(false)
    }
}
