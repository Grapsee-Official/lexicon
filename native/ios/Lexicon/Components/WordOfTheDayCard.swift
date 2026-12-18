//
//  WordOfTheDayCard.swift
//  Lexicon
//

import SwiftUI

struct WordOfTheDayCard: View {
    let word: WordEntry
    @EnvironmentObject private var vm: LexiconViewModel
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var measuredWidth: CGFloat = 390

    @Environment(\.quietArtwork) private var quietArtwork
    private var beside: Bool {
        !quietArtwork && measuredWidth >= 320 && dynamicTypeSize <= .large &&
            (word.definitions.first ?? "").count <= 72
    }
    private var landscapeHeight: CGFloat {
        beside ? 0 : (quietArtwork ? 32 : min(76, max(44, measuredWidth * 0.15)))
    }

    @ViewBuilder private func meadow(width: CGFloat, height: CGFloat) -> some View {
        if quietArtwork {
            landscape.frame(width: width, height: landscapeHeight, alignment: .bottomTrailing)
                .frame(maxHeight: .infinity, alignment: .bottom)
        } else if beside {
            landscape.frame(width: width, height: height, alignment: .bottomTrailing)
                .paperWash(0.55, 0.82)
        } else {
            landscape.frame(width: width, height: height, alignment: .bottomTrailing)
                .mask(LinearGradient(stops: [
                    .init(color: .clear, location: max(0, 1 - (landscapeHeight + 12) / height)),
                    .init(color: .black, location: 1 - landscapeHeight * 0.60 / height)
                ], startPoint: .top, endPoint: .bottom))
        }
    }
    private var landscape: some View {
        Image(isDark ? "wotd-bg-dark" : "wotd-bg-light")
            .resizable().renderingMode(.original).scaledToFit()
            .accessibilityHidden(true).allowsHitTesting(false)
    }
    private var cardHeight: CGFloat { copyHeight + landscapeHeight }
    private var copyHeight: CGFloat {
        if dynamicTypeSize.isAccessibilitySize { return 186 }
        if (word.definitions.first ?? "").count > 95 { return max(140, measuredWidth * 175 / 531 * 1.18) }
        return max(96, measuredWidth * 175 / 531)
    }

    private var isDark: Bool { scheme == .dark }
    private var stacked: Bool { dynamicTypeSize >= .xxLarge || measuredWidth < 250 || (word.definitions.first ?? "").count > 155 || word.word.count > 16 }

    private var leftBg: Color {
        isDark ? .clear : LexiconColors.primary
    }

    private var rightBg: Color {
        isDark ? .clear : LexiconColors.wotdRightLight
    }

    private var cardBorder: Color {
        isDark ? Color(hex: "B6A486").opacity(0.17) : Color(hex: "A58A61").opacity(0.28)
    }

    private var labelGold: Color {
        isDark ? Color(hex: "D0AD75") : LexiconColors.wotdGoldLight
    }

    private var wordColor: Color {
        isDark ? LexiconColors.foregroundDark : .white
    }

    private var phoneticColor: Color {
        isDark ? LexiconColors.mutedForegroundDark : .white.opacity(0.78)
    }

    private var defColor: Color {
        isDark ? LexiconColors.foregroundDark.opacity(0.90) : LexiconColors.foreground.opacity(0.88)
    }

    private var exploreColor: Color {
        isDark ? Color(hex: "D0AD75") : LexiconColors.primary
    }

    var body: some View {
        Group {
          if stacked {
            accessibleReadingCard
                .background {
                    GeometryReader { measure in
                        Color.clear.onAppear { measuredWidth = measure.size.width }
                            .onChange(of: measure.size.width) { measuredWidth = $0 }
                    }
                }
                .contentShape(RoundedRectangle(cornerRadius: isDark ? 12 : 16))
                .onTapGesture {
                    UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                    vm.navigate(to: .wordOfTheDay, word: word)
                }
                .accessibilityElement(children: .contain)
                .accessibilityLabel(Text("Word of the Day. \(word.word). \(word.phonetic). \(word.partOfSpeech.displayValue). \(word.definitions.first ?? "")"))
                .accessibilityHint(Text("Opens the dictionary entry"))
                .accessibilityAddTraits(.isButton)
          } else {
            GeometryReader { geo in
                let totalW = geo.size.width
                let height = cardHeight
                let compact = totalW < (isDark ? 328 : 360)
                let leftW = totalW * 0.39
                let rightW = totalW - leftW - 1
                let editorial = !dynamicTypeSize.isAccessibilitySize
                let shortDefinition = editorial && (word.definitions.first ?? "").count <= 72

                HStack(spacing: 0) {
                    VStack(alignment: .leading, spacing: 0) {
                        HStack(spacing: 4) {
                            Text("WORD OF THE DAY")
                                .font(.lexiconBody(8.5, weight: .medium))
                                .tracking(0.5)
                                .foregroundStyle(labelGold)
                                .lineLimit(1)
                                .minimumScaleFactor(0.78)

                            if !compact {
                                BotanicalSprig(color: labelGold)
                                    .frame(width: 13, height: 13)
                                    .lexiconDecorative()
                            }
                        }

                        Spacer(minLength: 4)

                        HStack(spacing: 4) {
                            Text(word.word)
                                .font(.lexiconDisplay(totalW < 350 ? 18.5 : 21.5, weight: .regular))
                                .foregroundStyle(wordColor)
                                .lineLimit(1)
                                .minimumScaleFactor(0.65)
                                .layoutPriority(1)

                            Button { vm.pronounce(word.word) } label: {
                                Image(systemName: "speaker.wave.2")
                                    .font(.system(size: 14, weight: .regular))
                                    .foregroundStyle(labelGold)
                                    .frame(width: isDark && !dynamicTypeSize.isAccessibilitySize ? 23 : 32,
                                           height: isDark && !dynamicTypeSize.isAccessibilitySize ? 23 : 32)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Pronounce \(word.word)")
                        }

                        Spacer(minLength: 4)

                        VStack(alignment: .leading, spacing: 2) {
                            Text(word.phonetic)
                                .font(.lexiconBody(editorial ? 9.5 : 10.5))
                                .foregroundStyle(phoneticColor)
                                .lineLimit(1)

                            Text(word.partOfSpeech.displayValue)
                                .font(.lexiconBody(editorial ? 10 : 11))
                                .foregroundStyle(labelGold)
                                .lineLimit(1)
                        }
                    }
                    .padding(.horizontal, 13)
                    .padding(.vertical, 14)
                    .frame(width: leftW, height: height, alignment: .leading)
                    .background(leftBg)

                    Rectangle()
                        .fill(isDark ? cardBorder : LexiconColors.foreground.opacity(0.08))
                        .frame(width: 1, height: height)

                    ZStack(alignment: .leading) {
                        rightBg

                        meadow(width: rightW, height: height)

                        VStack(alignment: .leading, spacing: shortDefinition ? 10 : 0) {
                            Text(word.definitions.first ?? "")
                                .font(.lexiconBody(editorial ? 9.5 : 11.5))
                                .foregroundStyle(defColor)
                                .lineSpacing(editorial ? 1.5 : 2.5)
                                .lineLimit(6)
                                .frame(width: max(1, rightW - (beside ? totalW * 0.21 + 13 : 23)), alignment: .leading)

                            if !shortDefinition { Spacer(minLength: 4) }

                            HStack(spacing: 4) {
                                Text("Explore more")
                                Image(systemName: "arrow.right")
                                    .font(.system(size: 10, weight: .medium))
                            }
                            .font(.lexiconBody(editorial ? 9.5 : 11, weight: .medium))
                            .foregroundStyle(exploreColor)
                        }
                        .padding(.leading, 13)
                        .padding(.vertical, editorial ? 11 : 13)
                        .frame(maxHeight: .infinity, alignment: shortDefinition ? .center : .top)
                        .padding(.bottom, landscapeHeight)
                    }
                    .frame(width: rightW, height: height)
                }
                .background(isDark ? Color(hex: "08121A") : LexiconColors.wotdRightLight)
            }
            .frame(height: cardHeight)
            .frame(maxWidth: .infinity)
            .background {
                GeometryReader { measure in
                    Color.clear
                        .onAppear { measuredWidth = measure.size.width }
                        .onChange(of: measure.size.width) { measuredWidth = $0 }
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: isDark ? 12 : 16, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: isDark ? 12 : 16, style: .continuous)
                    .stroke(cardBorder, lineWidth: 1)
            )
            .shadow(
                color: isDark ? .clear : LexiconColors.foreground.opacity(0.08),
                radius: 5,
                x: 0,
                y: 2
            )
          }
        }
        .contentShape(RoundedRectangle(cornerRadius: isDark ? 12 : 16))
        .onTapGesture {
            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
            vm.navigate(to: .wordOfTheDay, word: word)
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(Text("Word of the Day. \(word.word). \(word.phonetic). \(word.partOfSpeech.displayValue). \(word.definitions.first ?? "")"))
        .accessibilityHint(Text("Opens the dictionary entry"))
        .accessibilityAddTraits(.isButton)
    }

    // Accessibility-sized text gets a real reading column, not a taller
    // version of the narrow reference spread. Never truncate the definition.
    private var accessibleReadingCard: some View {
        let p = lexiconPalette(scheme)
        let accent = isDark ? labelGold : LexiconColors.primary
        return VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 8) {
                Text("WORD OF THE DAY").font(.lexiconBody(10, weight: .medium)).foregroundStyle(accent)
                HStack {
                    Text(word.word).font(.lexiconDisplay(22)).foregroundStyle(p.foreground)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 4)
                    Button { vm.pronounce(word.word) } label: {
                        Image(systemName: "speaker.wave.2").foregroundStyle(accent)
                            .frame(width: 44, height: 44).contentShape(Rectangle())
                    }.buttonStyle(.plain).accessibilityLabel("Pronounce \(word.word)")
                }
                Text(word.phonetic).font(.lexiconBody(11)).foregroundStyle(p.mutedForeground)
                Text(word.partOfSpeech.displayValue).font(.lexiconBody(11)).foregroundStyle(accent)
                Text(word.definitions.first ?? "").font(.lexiconBody(13)).foregroundStyle(p.foreground)
                    .fixedSize(horizontal: false, vertical: true)
                Label("Explore more", systemImage: "arrow.right")
                    .font(.lexiconBody(12)).foregroundStyle(accent)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            landscape.frame(height: quietArtwork ? 76 : 128).frame(maxWidth: .infinity, alignment: .trailing)
        }
        .background(isDark ? Color(hex: "08121A") : LexiconColors.wotdRightLight)
        .clipShape(RoundedRectangle(cornerRadius: isDark ? 12 : 16))
        .overlay(RoundedRectangle(cornerRadius: isDark ? 12 : 16).stroke(cardBorder, lineWidth: 1))
    }
}
