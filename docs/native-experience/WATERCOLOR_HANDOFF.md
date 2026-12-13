# Lexora watercolor handoff

The working tree is `/tmp/opencode/lexora-frontend`, based on `5dbe07e7` on `feature/native-experience-reconstruction`. Changes are uncommitted. The matching local registry and approved PNG masters guided this work. The ten chat attachments could not be downloaded separately.

[Compare the paintings on paper and midnight backgrounds](Lexora-watercolors.jpg). Read the two light columns from left to right, then compare each row with the two dark columns. This is an asset proof. Device rendering still needs review in GitHub Actions.

## Integration notes

- Explore uses a 180 dp/pt header and five 100 dp/pt section illustrations. Profile uses an 88 dp/pt bookplate above the existing identity card. The sidebar stays unchanged.
- The 84 dp/pt Selected Text Companion replaces only the selection header. Incoming shares retain their inbox artwork.
- The ten earlier scenes use both appearances. Painted headers and quote banners stack text and artwork. Word detail and daily art stay beside the copy. Keep the full silhouette, original colors and fit scaling.
- The Explore heroes were generated individually at 1536 × 1024. Other scenes were painted in day/night pairs, separated through the transparent gaps, then fitted to the export canvases. Some exports use resampling and transparent padding. The pixel sizes below describe the delivered files.
- Review both themes at compact widths and large text sizes in CI. Check the new vertical spacing, scroll performance and how clearly the Companion ribbon and study cards read. Keep the existing artwork fallbacks and avoid adding masks or recoloring the nighttime paintings.

## Checks

The raster audit decoded all 108 images, checked transparency and visible content, compared alpha channels and confirmed dimensions across platforms. The checker also validates image set filenames and iOS master equality. No native builds or SDKs ran.

```
Validated 33 distinct curated illustration references.
Lexicon source parity passed: 10 native screen families, 68 matched countryside illustration variants, both day/night heroes.
Validated 18 watercolor pairs across PNG masters, Android and iOS.
```

## Source and documentation

The two new review files are `docs/native-experience/WATERCOLOR_HANDOFF.md` and `docs/native-experience/Lexora-watercolors.jpg` (1064 × 1404). The following tracked files changed.

- artwork/approved-watercolors/README.md
- docs/native-experience/ARTWORK_REGISTRY.md
- native/android/app/src/main/java/com/lexicon/ui/components/CountrysideComponents.kt
- native/android/app/src/main/java/com/lexicon/ui/screens/MoreScreen.kt
- native/android/app/src/main/java/com/lexicon/ui/screens/TranslationTools.kt
- native/android/app/src/main/java/com/lexicon/ui/screens/WordEntryScreens.kt
- native/ios/Lexicon/Components/CountrysideComponents.swift
- native/ios/Lexicon/Screens/MoreScreen.swift
- native/ios/Lexicon/Screens/WordEntryScreens.swift
- native/ios/Lexicon/TranslationTools.swift
- scripts/check_countryside_art.py

## New asset files

| Screen | Theme | Pixels | Repository path |
|---|---|---|---|
| Explore hero | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_explore_hero.png` |
| Explore hero | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_explore_hero.webp` |
| Explore hero | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-hero.imageset/paint-light-explore-hero.png` |
| Explore hero | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-hero.imageset/Contents.json` |
| Explore hero | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_explore_hero.png` |
| Explore hero | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_explore_hero.webp` |
| Explore hero | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-hero.imageset/paint-dark-explore-hero.png` |
| Explore hero | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-hero.imageset/Contents.json` |
| A · Language & Communication | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_explore_bridge_letters.png` |
| A · Language & Communication | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_explore_bridge_letters.webp` |
| A · Language & Communication | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-bridge-letters.imageset/paint-light-explore-bridge-letters.png` |
| A · Language & Communication | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-bridge-letters.imageset/Contents.json` |
| A · Language & Communication | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_explore_bridge_letters.png` |
| A · Language & Communication | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_explore_bridge_letters.webp` |
| A · Language & Communication | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-bridge-letters.imageset/paint-dark-explore-bridge-letters.png` |
| A · Language & Communication | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-bridge-letters.imageset/Contents.json` |
| B · Words & Expressions | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_explore_dictionaries.png` |
| B · Words & Expressions | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_explore_dictionaries.webp` |
| B · Words & Expressions | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-dictionaries.imageset/paint-light-explore-dictionaries.png` |
| B · Words & Expressions | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-dictionaries.imageset/Contents.json` |
| B · Words & Expressions | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_explore_dictionaries.png` |
| B · Words & Expressions | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_explore_dictionaries.webp` |
| B · Words & Expressions | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-dictionaries.imageset/paint-dark-explore-dictionaries.png` |
| B · Words & Expressions | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-dictionaries.imageset/Contents.json` |
| C · Writing & Expression | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_explore_writing_desk.png` |
| C · Writing & Expression | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_explore_writing_desk.webp` |
| C · Writing & Expression | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-writing-desk.imageset/paint-light-explore-writing-desk.png` |
| C · Writing & Expression | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-writing-desk.imageset/Contents.json` |
| C · Writing & Expression | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_explore_writing_desk.png` |
| C · Writing & Expression | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_explore_writing_desk.webp` |
| C · Writing & Expression | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-writing-desk.imageset/paint-dark-explore-writing-desk.png` |
| C · Writing & Expression | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-writing-desk.imageset/Contents.json` |
| D · Reading & Literature | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_explore_open_book_riverside.png` |
| D · Reading & Literature | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_explore_open_book_riverside.webp` |
| D · Reading & Literature | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-open-book-riverside.imageset/paint-light-explore-open-book-riverside.png` |
| D · Reading & Literature | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-open-book-riverside.imageset/Contents.json` |
| D · Reading & Literature | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_explore_open_book_riverside.png` |
| D · Reading & Literature | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_explore_open_book_riverside.webp` |
| D · Reading & Literature | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-open-book-riverside.imageset/paint-dark-explore-open-book-riverside.png` |
| D · Reading & Literature | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-open-book-riverside.imageset/Contents.json` |
| E · Learning & Practice | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_explore_study_garden.png` |
| E · Learning & Practice | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_explore_study_garden.webp` |
| E · Learning & Practice | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-study-garden.imageset/paint-light-explore-study-garden.png` |
| E · Learning & Practice | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-explore-study-garden.imageset/Contents.json` |
| E · Learning & Practice | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_explore_study_garden.png` |
| E · Learning & Practice | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_explore_study_garden.webp` |
| E · Learning & Practice | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-study-garden.imageset/paint-dark-explore-study-garden.png` |
| E · Learning & Practice | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-explore-study-garden.imageset/Contents.json` |
| Selected Text Companion | light | 1400 × 420 | `artwork/approved-watercolors/paint_light_companion_header.png` |
| Selected Text Companion | light | 1400 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_companion_header.webp` |
| Selected Text Companion | light | 1400 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-companion-header.imageset/paint-light-companion-header.png` |
| Selected Text Companion | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-companion-header.imageset/Contents.json` |
| Selected Text Companion | dark | 1400 × 420 | `artwork/approved-watercolors/paint_dark_companion_header.png` |
| Selected Text Companion | dark | 1400 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_companion_header.webp` |
| Selected Text Companion | dark | 1400 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-companion-header.imageset/paint-dark-companion-header.png` |
| Selected Text Companion | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-companion-header.imageset/Contents.json` |
| Profile bookplate | light | 1000 × 500 | `artwork/approved-watercolors/paint_light_profile_library_card.png` |
| Profile bookplate | light | 1000 × 500 | `native/android/app/src/main/res/drawable-nodpi/paint_light_profile_library_card.webp` |
| Profile bookplate | light | 1000 × 500 | `native/ios/Lexicon/Assets.xcassets/paint-light-profile-library-card.imageset/paint-light-profile-library-card.png` |
| Profile bookplate | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-profile-library-card.imageset/Contents.json` |
| Profile bookplate | dark | 1000 × 500 | `artwork/approved-watercolors/paint_dark_profile_library_card.png` |
| Profile bookplate | dark | 1000 × 500 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_profile_library_card.webp` |
| Profile bookplate | dark | 1000 × 500 | `native/ios/Lexicon/Assets.xcassets/paint-dark-profile-library-card.imageset/paint-dark-profile-library-card.png` |
| Profile bookplate | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-profile-library-card.imageset/Contents.json` |
| Search header | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_search_hero.png` |
| Search header | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_search_hero.webp` |
| Search header | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-search-hero.imageset/paint-light-search-hero.png` |
| Search header | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-search-hero.imageset/Contents.json` |
| Search header | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_search_hero.png` |
| Search header | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_search_hero.webp` |
| Search header | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-search-hero.imageset/paint-dark-search-hero.png` |
| Search header | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-search-hero.imageset/Contents.json` |
| Word of the Day | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_daily_bridge.png` |
| Word of the Day | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_daily_bridge.webp` |
| Word of the Day | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-daily-bridge.imageset/paint-light-daily-bridge.png` |
| Word of the Day | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-daily-bridge.imageset/Contents.json` |
| Word of the Day | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_daily_bridge.png` |
| Word of the Day | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_daily_bridge.webp` |
| Word of the Day | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-daily-bridge.imageset/paint-dark-daily-bridge.png` |
| Word of the Day | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-daily-bridge.imageset/Contents.json` |
| Dictionary entry | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_detail_meadow.png` |
| Dictionary entry | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_detail_meadow.webp` |
| Dictionary entry | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-detail-meadow.imageset/paint-light-detail-meadow.png` |
| Dictionary entry | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-detail-meadow.imageset/Contents.json` |
| Dictionary entry | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_detail_meadow.png` |
| Dictionary entry | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_detail_meadow.webp` |
| Dictionary entry | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-detail-meadow.imageset/paint-dark-detail-meadow.png` |
| Dictionary entry | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-detail-meadow.imageset/Contents.json` |
| Dictionary quote | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_detail_quote.png` |
| Dictionary quote | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_detail_quote.webp` |
| Dictionary quote | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-detail-quote.imageset/paint-light-detail-quote.png` |
| Dictionary quote | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-detail-quote.imageset/Contents.json` |
| Dictionary quote | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_detail_quote.png` |
| Dictionary quote | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_detail_quote.webp` |
| Dictionary quote | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-detail-quote.imageset/paint-dark-detail-quote.png` |
| Dictionary quote | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-detail-quote.imageset/Contents.json` |
| Notes header | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_notes_hero.png` |
| Notes header | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_notes_hero.webp` |
| Notes header | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-hero.imageset/paint-light-notes-hero.png` |
| Notes header | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-hero.imageset/Contents.json` |
| Notes header | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_notes_hero.png` |
| Notes header | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_notes_hero.webp` |
| Notes header | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-hero.imageset/paint-dark-notes-hero.png` |
| Notes header | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-hero.imageset/Contents.json` |
| Notes quote | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_notes_quote.png` |
| Notes quote | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_notes_quote.webp` |
| Notes quote | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-quote.imageset/paint-light-notes-quote.png` |
| Notes quote | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-quote.imageset/Contents.json` |
| Notes quote | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_notes_quote.png` |
| Notes quote | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_notes_quote.webp` |
| Notes quote | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-quote.imageset/paint-dark-notes-quote.png` |
| Notes quote | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-quote.imageset/Contents.json` |
| Quick Templates | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_templates_hero.png` |
| Quick Templates | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_templates_hero.webp` |
| Quick Templates | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-templates-hero.imageset/paint-light-templates-hero.png` |
| Quick Templates | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-templates-hero.imageset/Contents.json` |
| Quick Templates | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_templates_hero.png` |
| Quick Templates | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_templates_hero.webp` |
| Quick Templates | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-templates-hero.imageset/paint-dark-templates-hero.png` |
| Quick Templates | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-templates-hero.imageset/Contents.json` |
| Study List quote | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_study_quote.png` |
| Study List quote | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_study_quote.webp` |
| Study List quote | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-study-quote.imageset/paint-light-study-quote.png` |
| Study List quote | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-study-quote.imageset/Contents.json` |
| Study List quote | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_study_quote.png` |
| Study List quote | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_study_quote.webp` |
| Study List quote | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-quote.imageset/paint-dark-study-quote.png` |
| Study List quote | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-quote.imageset/Contents.json` |
| Search quote | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_search_quote.png` |
| Search quote | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_search_quote.webp` |
| Search quote | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-search-quote.imageset/paint-light-search-quote.png` |
| Search quote | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-search-quote.imageset/Contents.json` |
| Search quote | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_search_quote.png` |
| Search quote | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_search_quote.webp` |
| Search quote | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-search-quote.imageset/paint-dark-search-quote.png` |
| Search quote | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-search-quote.imageset/Contents.json` |
| Study List header | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_study_hero.png` |
| Study List header | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_study_hero.webp` |
| Study List header | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-study-hero.imageset/paint-light-study-hero.png` |
| Study List header | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-study-hero.imageset/Contents.json` |
| Study List header | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_study_hero.png` |
| Study List header | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_study_hero.webp` |
| Study List header | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-hero.imageset/paint-dark-study-hero.png` |
| Study List header | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-hero.imageset/Contents.json` |
