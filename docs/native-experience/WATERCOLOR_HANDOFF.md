# Lexora watercolor handoff

The first 18 pairs are in commit `4113c241`. The follow-up changes are in `/tmp/opencode/lexora-frontend` on `feature/native-experience-reconstruction` at `1a950b79`. The approved local masters and screen code guided the artwork.

[First 18 scenes](Lexora-watercolors.jpg) · [Six restored pairs](Lexora-restored.jpg) · [28 interior pairs](Lexora-interiors.jpg)

These proofs show exported assets on paper and midnight backgrounds. They are not device screenshots.

## Interior coverage

The 46 paired scenes in the main pack cover every non-Home scene from the light reference SVG inventory, plus Explore, Companion, Profile and Collections. The other six pairs use existing native names. Category and article cards retain their existing artwork. The sidebar remains unillustrated by design.

Collections now uses dedicated art for its header, quotation and four destinations. The Notes illustrations share space with live text and reserve the controls. Template stars have a separate touch area. The dictionary panorama sits directly on the page. The Word of the Day bay moves below the fact on narrow layouts. The Notes flowers were repainted to remove a pale rectangle and the night Companion was re-exported with its full silhouette.

## Page integration

- Explore shares one heading and subtitle with the cottage. Its five sections pair a serif heading with the illustration in the same row. Compact layouts can stack them.
- The Profile bookplate sits beside reading statistics. Profile and Selected Text Companion omit the redundant generic frontispiece. The selection painting remains above its native passage controls.
- Header and quote text have their own space beside fitted illustrations. Home uses the approved night cottage and a new daylight twin. The daily card keeps the meadow below its definition. Both Android screenshot crops are out of the rendering path.
- Four legacy illustration pairs now have new transparent paintings under their original resource names. The home night pair uses the existing cottage and meadow masters. The full set now contains 52 day and night pairs.
- No native builds ran locally. Review the current changes in GitHub Actions on both platforms at compact widths, enlarged text and Quiet Artwork settings. Check scroll position, heading wraps, search clearance, profile stats and the daily card tap and speech controls. CI for an older commit does not verify these edits.
- The Explore hero was painted at 1536 × 1024. The paired sheets were separated at transparent gutters and fitted to export sizes. The inventory lists delivered dimensions, including any transparent padding and resampling.

## Restored resources

The additional proof is `docs/native-experience/Lexora-restored.jpg` (1316 × 561). The following files replace existing resources. The approved `hero_dark` remains unchanged.

| Placement | Pixels | Repository path |
|---|---|---|
| Home cottage | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/hero_light.png` |
| Books | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/ill_hero_books.png` |
| Books | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/ill_hero_books_dark.png` |
| Notes | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/ill_hero_notes.png` |
| Notes | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/ill_hero_notes_dark.png` |
| Lantern | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/ill_note_lantern.png` |
| Lantern | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/ill_note_lantern_dark.png` |
| Solitude | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/ill_wotd_solitude.png` |
| Solitude | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/ill_wotd_solitude_dark.png` |
| Daily meadow | 1774 × 887 | `native/android/app/src/main/res/drawable-nodpi/wotd_bg_dark.png` |
| Daily meadow | 1774 × 887 | `native/android/app/src/main/res/drawable-nodpi/wotd_bg_light.png` |
| Home cottage | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/hero-light.imageset/hero-light.png` |
| Books | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/ill-hero-books-dark.imageset/ill-hero-books-dark.png` |
| Books | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/ill-hero-books.imageset/ill-hero-books.png` |
| Notes | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/ill-hero-notes-dark.imageset/ill-hero-notes-dark.png` |
| Notes | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/ill-hero-notes.imageset/ill-hero-notes.png` |
| Lantern | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/ill-note-lantern-dark.imageset/ill-note-lantern-dark.png` |
| Lantern | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/ill-note-lantern.imageset/ill-note-lantern.png` |
| Solitude | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/ill-wotd-solitude-dark.imageset/ill-wotd-solitude-dark.png` |
| Solitude | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/ill-wotd-solitude.imageset/ill-wotd-solitude.png` |
| Daily meadow | 1774 × 887 | `native/ios/Lexicon/Assets.xcassets/wotd-bg-dark.imageset/wotd-bg-dark.png` |
| Daily meadow | 1774 × 887 | `native/ios/Lexicon/Assets.xcassets/wotd-bg-light.imageset/wotd-bg-light.png` |
| Home cottage | 1536 × 1024 | `native/ios/Lexicon/Resources/hero-light.png` |
| Daily meadow | 1774 × 887 | `native/ios/Lexicon/Resources/wotd-bg-dark.png` |
| Daily meadow | 1774 × 887 | `native/ios/Lexicon/Resources/wotd-bg-light.png` |

## Checks

The raster audit decoded all 276 main-pack images, checked transparency and visible content, compared alpha channels and confirmed dimensions across platforms. The checker also validates image set filenames and iOS master equality. No native builds or SDKs ran.

```
Validated 33 distinct curated illustration references.
Lexicon source parity passed: 10 native screen families, 68 matched countryside illustration variants, both day/night heroes.
Validated 46 watercolor pairs across PNG masters, Android and iOS.
```

## First-pass source and documentation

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

## First 18 pairs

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

## Interior additions

`docs/native-experience/Lexora-interiors.jpg` (968 × 1862) shows the pairs in table order. Within each row, the left two paintings are day versions and the right two are their night counterparts. Additional layout changes are in both platforms’ CountrysideScreens and DictionaryHomeScreen files.

| Screen | Theme | Pixels | Repository path |
|---|---|---|---|
| Dictionary header | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_dictionary_hero.png` |
| Dictionary header | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_dictionary_hero.webp` |
| Dictionary header | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-dictionary-hero.imageset/paint-light-dictionary-hero.png` |
| Dictionary header | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-dictionary-hero.imageset/Contents.json` |
| Dictionary header | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_dictionary_hero.png` |
| Dictionary header | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_dictionary_hero.webp` |
| Dictionary header | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-dictionary-hero.imageset/paint-dark-dictionary-hero.png` |
| Dictionary header | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-dictionary-hero.imageset/Contents.json` |
| Word detail header | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_detail_hero.png` |
| Word detail header | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_detail_hero.webp` |
| Word detail header | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-detail-hero.imageset/paint-light-detail-hero.png` |
| Word detail header | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-detail-hero.imageset/Contents.json` |
| Word detail header | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_detail_hero.png` |
| Word detail header | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_detail_hero.webp` |
| Word detail header | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-detail-hero.imageset/paint-dark-detail-hero.png` |
| Word detail header | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-detail-hero.imageset/Contents.json` |
| Search results header | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_result_hero.png` |
| Search results header | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_result_hero.webp` |
| Search results header | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-result-hero.imageset/paint-light-result-hero.png` |
| Search results header | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-result-hero.imageset/Contents.json` |
| Search results header | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_result_hero.png` |
| Search results header | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_result_hero.webp` |
| Search results header | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-result-hero.imageset/paint-dark-result-hero.png` |
| Search results header | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-result-hero.imageset/Contents.json` |
| Collections header | light | 1536 × 1024 | `artwork/approved-watercolors/paint_light_collections_hero.png` |
| Collections header | light | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_light_collections_hero.webp` |
| Collections header | light | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-light-collections-hero.imageset/paint-light-collections-hero.png` |
| Collections header | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-collections-hero.imageset/Contents.json` |
| Collections header | dark | 1536 × 1024 | `artwork/approved-watercolors/paint_dark_collections_hero.png` |
| Collections header | dark | 1536 × 1024 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_collections_hero.webp` |
| Collections header | dark | 1536 × 1024 | `native/ios/Lexicon/Assets.xcassets/paint-dark-collections-hero.imageset/paint-dark-collections-hero.png` |
| Collections header | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-collections-hero.imageset/Contents.json` |
| Collections quotation | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_collections_quote.png` |
| Collections quotation | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_collections_quote.webp` |
| Collections quotation | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-collections-quote.imageset/paint-light-collections-quote.png` |
| Collections quotation | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-collections-quote.imageset/Contents.json` |
| Collections quotation | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_collections_quote.png` |
| Collections quotation | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_collections_quote.webp` |
| Collections quotation | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-collections-quote.imageset/paint-dark-collections-quote.png` |
| Collections quotation | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-collections-quote.imageset/Contents.json` |
| Search results quotation | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_result_quote.png` |
| Search results quotation | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_result_quote.webp` |
| Search results quotation | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-result-quote.imageset/paint-light-result-quote.png` |
| Search results quotation | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-result-quote.imageset/Contents.json` |
| Search results quotation | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_result_quote.png` |
| Search results quotation | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_result_quote.webp` |
| Search results quotation | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-result-quote.imageset/paint-dark-result-quote.png` |
| Search results quotation | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-result-quote.imageset/Contents.json` |
| Quick Templates quotation | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_templates_quote.png` |
| Quick Templates quotation | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_templates_quote.webp` |
| Quick Templates quotation | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-templates-quote.imageset/paint-light-templates-quote.png` |
| Quick Templates quotation | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-templates-quote.imageset/Contents.json` |
| Quick Templates quotation | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_templates_quote.png` |
| Quick Templates quotation | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_templates_quote.webp` |
| Quick Templates quotation | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-templates-quote.imageset/paint-dark-templates-quote.png` |
| Quick Templates quotation | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-templates-quote.imageset/Contents.json` |
| Dictionary quotation | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_dictionary_books.png` |
| Dictionary quotation | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_dictionary_books.webp` |
| Dictionary quotation | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-dictionary-books.imageset/paint-light-dictionary-books.png` |
| Dictionary quotation | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-dictionary-books.imageset/Contents.json` |
| Dictionary quotation | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_dictionary_books.png` |
| Dictionary quotation | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_dictionary_books.webp` |
| Dictionary quotation | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-dictionary-books.imageset/paint-dark-dictionary-books.png` |
| Dictionary quotation | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-dictionary-books.imageset/Contents.json` |
| Dictionary and Expanded Exploration footer | light | 1440 × 450 | `artwork/approved-watercolors/paint_light_dictionary_panorama.png` |
| Dictionary and Expanded Exploration footer | light | 1440 × 450 | `native/android/app/src/main/res/drawable-nodpi/paint_light_dictionary_panorama.webp` |
| Dictionary and Expanded Exploration footer | light | 1440 × 450 | `native/ios/Lexicon/Assets.xcassets/paint-light-dictionary-panorama.imageset/paint-light-dictionary-panorama.png` |
| Dictionary and Expanded Exploration footer | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-dictionary-panorama.imageset/Contents.json` |
| Dictionary and Expanded Exploration footer | dark | 1440 × 450 | `artwork/approved-watercolors/paint_dark_dictionary_panorama.png` |
| Dictionary and Expanded Exploration footer | dark | 1440 × 450 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_dictionary_panorama.webp` |
| Dictionary and Expanded Exploration footer | dark | 1440 × 450 | `native/ios/Lexicon/Assets.xcassets/paint-dark-dictionary-panorama.imageset/paint-dark-dictionary-panorama.png` |
| Dictionary and Expanded Exploration footer | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-dictionary-panorama.imageset/Contents.json` |
| Word of the Day fact | light | 1200 × 640 | `artwork/approved-watercolors/paint_light_daily_bay.png` |
| Word of the Day fact | light | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_light_daily_bay.webp` |
| Word of the Day fact | light | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-light-daily-bay.imageset/paint-light-daily-bay.png` |
| Word of the Day fact | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-daily-bay.imageset/Contents.json` |
| Word of the Day fact | dark | 1200 × 640 | `artwork/approved-watercolors/paint_dark_daily_bay.png` |
| Word of the Day fact | dark | 1200 × 640 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_daily_bay.webp` |
| Word of the Day fact | dark | 1200 × 640 | `native/ios/Lexicon/Assets.xcassets/paint-dark-daily-bay.imageset/paint-dark-daily-bay.png` |
| Word of the Day fact | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-daily-bay.imageset/Contents.json` |
| Usage examples, etymology and Study List | light | 720 × 420 | `artwork/approved-watercolors/paint_light_study_books.png` |
| Usage examples, etymology and Study List | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_study_books.webp` |
| Usage examples, etymology and Study List | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-study-books.imageset/paint-light-study-books.png` |
| Usage examples, etymology and Study List | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-study-books.imageset/Contents.json` |
| Usage examples, etymology and Study List | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_study_books.png` |
| Usage examples, etymology and Study List | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_study_books.webp` |
| Usage examples, etymology and Study List | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-books.imageset/paint-dark-study-books.png` |
| Usage examples, etymology and Study List | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-books.imageset/Contents.json` |
| Study note | light | 720 × 420 | `artwork/approved-watercolors/paint_light_notes_books.png` |
| Study note | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_notes_books.webp` |
| Study note | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-books.imageset/paint-light-notes-books.png` |
| Study note | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-books.imageset/Contents.json` |
| Study note | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_notes_books.png` |
| Study note | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_notes_books.webp` |
| Study note | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-books.imageset/paint-dark-notes-books.png` |
| Study note | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-books.imageset/Contents.json` |
| Word note | light | 720 × 420 | `artwork/approved-watercolors/paint_light_notes_flowers.png` |
| Word note | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_notes_flowers.webp` |
| Word note | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-flowers.imageset/paint-light-notes-flowers.png` |
| Word note | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-flowers.imageset/Contents.json` |
| Word note | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_notes_flowers.png` |
| Word note | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_notes_flowers.webp` |
| Word note | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-flowers.imageset/paint-dark-notes-flowers.png` |
| Word note | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-flowers.imageset/Contents.json` |
| Personal note | light | 720 × 420 | `artwork/approved-watercolors/paint_light_notes_quill.png` |
| Personal note | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_notes_quill.webp` |
| Personal note | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-quill.imageset/paint-light-notes-quill.png` |
| Personal note | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-quill.imageset/Contents.json` |
| Personal note | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_notes_quill.png` |
| Personal note | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_notes_quill.webp` |
| Personal note | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-quill.imageset/paint-dark-notes-quill.png` |
| Personal note | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-quill.imageset/Contents.json` |
| Idea note | light | 720 × 420 | `artwork/approved-watercolors/paint_light_notes_lantern.png` |
| Idea note | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_notes_lantern.webp` |
| Idea note | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-lantern.imageset/paint-light-notes-lantern.png` |
| Idea note | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-notes-lantern.imageset/Contents.json` |
| Idea note | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_notes_lantern.png` |
| Idea note | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_notes_lantern.webp` |
| Idea note | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-lantern.imageset/paint-dark-notes-lantern.png` |
| Idea note | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-notes-lantern.imageset/Contents.json` |
| Advanced Words | light | 720 × 420 | `artwork/approved-watercolors/paint_light_study_advanced.png` |
| Advanced Words | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_study_advanced.webp` |
| Advanced Words | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-study-advanced.imageset/paint-light-study-advanced.png` |
| Advanced Words | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-study-advanced.imageset/Contents.json` |
| Advanced Words | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_study_advanced.png` |
| Advanced Words | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_study_advanced.webp` |
| Advanced Words | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-advanced.imageset/paint-dark-study-advanced.png` |
| Advanced Words | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-advanced.imageset/Contents.json` |
| Exam Preparation list | light | 720 × 420 | `artwork/approved-watercolors/paint_light_study_exam.png` |
| Exam Preparation list | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_study_exam.webp` |
| Exam Preparation list | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-study-exam.imageset/paint-light-study-exam.png` |
| Exam Preparation list | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-study-exam.imageset/Contents.json` |
| Exam Preparation list | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_study_exam.png` |
| Exam Preparation list | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_study_exam.webp` |
| Exam Preparation list | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-exam.imageset/paint-dark-study-exam.png` |
| Exam Preparation list | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-exam.imageset/Contents.json` |
| Travel and Nature list | light | 720 × 420 | `artwork/approved-watercolors/paint_light_study_travel.png` |
| Travel and Nature list | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_study_travel.webp` |
| Travel and Nature list | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-study-travel.imageset/paint-light-study-travel.png` |
| Travel and Nature list | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-study-travel.imageset/Contents.json` |
| Travel and Nature list | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_study_travel.png` |
| Travel and Nature list | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_study_travel.webp` |
| Travel and Nature list | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-travel.imageset/paint-dark-study-travel.png` |
| Travel and Nature list | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-travel.imageset/Contents.json` |
| Daily Vocabulary list | light | 720 × 420 | `artwork/approved-watercolors/paint_light_study_vocab.png` |
| Daily Vocabulary list | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_study_vocab.webp` |
| Daily Vocabulary list | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-study-vocab.imageset/paint-light-study-vocab.png` |
| Daily Vocabulary list | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-study-vocab.imageset/Contents.json` |
| Daily Vocabulary list | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_study_vocab.png` |
| Daily Vocabulary list | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_study_vocab.webp` |
| Daily Vocabulary list | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-vocab.imageset/paint-dark-study-vocab.png` |
| Daily Vocabulary list | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-study-vocab.imageset/Contents.json` |
| New template | light | 960 × 480 | `artwork/approved-watercolors/paint_light_template_create.png` |
| New template | light | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_light_template_create.webp` |
| New template | light | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-light-template-create.imageset/paint-light-template-create.png` |
| New template | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-template-create.imageset/Contents.json` |
| New template | dark | 960 × 480 | `artwork/approved-watercolors/paint_dark_template_create.png` |
| New template | dark | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_template_create.webp` |
| New template | dark | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-create.imageset/paint-dark-template-create.png` |
| New template | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-create.imageset/Contents.json` |
| Exam Preparation template | light | 960 × 480 | `artwork/approved-watercolors/paint_light_template_exam.png` |
| Exam Preparation template | light | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_light_template_exam.webp` |
| Exam Preparation template | light | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-light-template-exam.imageset/paint-light-template-exam.png` |
| Exam Preparation template | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-template-exam.imageset/Contents.json` |
| Exam Preparation template | dark | 960 × 480 | `artwork/approved-watercolors/paint_dark_template_exam.png` |
| Exam Preparation template | dark | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_template_exam.webp` |
| Exam Preparation template | dark | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-exam.imageset/paint-dark-template-exam.png` |
| Exam Preparation template | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-exam.imageset/Contents.json` |
| Travel and Nature template | light | 960 × 480 | `artwork/approved-watercolors/paint_light_template_travel.png` |
| Travel and Nature template | light | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_light_template_travel.webp` |
| Travel and Nature template | light | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-light-template-travel.imageset/paint-light-template-travel.png` |
| Travel and Nature template | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-template-travel.imageset/Contents.json` |
| Travel and Nature template | dark | 960 × 480 | `artwork/approved-watercolors/paint_dark_template_travel.png` |
| Travel and Nature template | dark | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_template_travel.webp` |
| Travel and Nature template | dark | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-travel.imageset/paint-dark-template-travel.png` |
| Travel and Nature template | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-travel.imageset/Contents.json` |
| Daily Vocabulary template | light | 960 × 480 | `artwork/approved-watercolors/paint_light_template_vocab.png` |
| Daily Vocabulary template | light | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_light_template_vocab.webp` |
| Daily Vocabulary template | light | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-light-template-vocab.imageset/paint-light-template-vocab.png` |
| Daily Vocabulary template | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-template-vocab.imageset/Contents.json` |
| Daily Vocabulary template | dark | 960 × 480 | `artwork/approved-watercolors/paint_dark_template_vocab.png` |
| Daily Vocabulary template | dark | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_template_vocab.webp` |
| Daily Vocabulary template | dark | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-vocab.imageset/paint-dark-template-vocab.png` |
| Daily Vocabulary template | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-vocab.imageset/Contents.json` |
| Writing Assistant template | light | 960 × 480 | `artwork/approved-watercolors/paint_light_template_writing.png` |
| Writing Assistant template | light | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_light_template_writing.webp` |
| Writing Assistant template | light | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-light-template-writing.imageset/paint-light-template-writing.png` |
| Writing Assistant template | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-template-writing.imageset/Contents.json` |
| Writing Assistant template | dark | 960 × 480 | `artwork/approved-watercolors/paint_dark_template_writing.png` |
| Writing Assistant template | dark | 960 × 480 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_template_writing.webp` |
| Writing Assistant template | dark | 960 × 480 | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-writing.imageset/paint-dark-template-writing.png` |
| Writing Assistant template | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-template-writing.imageset/Contents.json` |
| Favourites card | light | 720 × 420 | `artwork/approved-watercolors/paint_light_collection_favorites.png` |
| Favourites card | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_collection_favorites.webp` |
| Favourites card | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-collection-favorites.imageset/paint-light-collection-favorites.png` |
| Favourites card | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-collection-favorites.imageset/Contents.json` |
| Favourites card | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_collection_favorites.png` |
| Favourites card | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_collection_favorites.webp` |
| Favourites card | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-collection-favorites.imageset/paint-dark-collection-favorites.png` |
| Favourites card | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-collection-favorites.imageset/Contents.json` |
| Bookmarks card | light | 720 × 420 | `artwork/approved-watercolors/paint_light_collection_bookmarks.png` |
| Bookmarks card | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_collection_bookmarks.webp` |
| Bookmarks card | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-collection-bookmarks.imageset/paint-light-collection-bookmarks.png` |
| Bookmarks card | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-collection-bookmarks.imageset/Contents.json` |
| Bookmarks card | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_collection_bookmarks.png` |
| Bookmarks card | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_collection_bookmarks.webp` |
| Bookmarks card | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-collection-bookmarks.imageset/paint-dark-collection-bookmarks.png` |
| Bookmarks card | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-collection-bookmarks.imageset/Contents.json` |
| My Notes card | light | 720 × 420 | `artwork/approved-watercolors/paint_light_collection_notes.png` |
| My Notes card | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_collection_notes.webp` |
| My Notes card | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-collection-notes.imageset/paint-light-collection-notes.png` |
| My Notes card | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-collection-notes.imageset/Contents.json` |
| My Notes card | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_collection_notes.png` |
| My Notes card | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_collection_notes.webp` |
| My Notes card | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-collection-notes.imageset/paint-dark-collection-notes.png` |
| My Notes card | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-collection-notes.imageset/Contents.json` |
| Study List card | light | 720 × 420 | `artwork/approved-watercolors/paint_light_collection_studylist.png` |
| Study List card | light | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_light_collection_studylist.webp` |
| Study List card | light | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-light-collection-studylist.imageset/paint-light-collection-studylist.png` |
| Study List card | light | metadata | `native/ios/Lexicon/Assets.xcassets/paint-light-collection-studylist.imageset/Contents.json` |
| Study List card | dark | 720 × 420 | `artwork/approved-watercolors/paint_dark_collection_studylist.png` |
| Study List card | dark | 720 × 420 | `native/android/app/src/main/res/drawable-nodpi/paint_dark_collection_studylist.webp` |
| Study List card | dark | 720 × 420 | `native/ios/Lexicon/Assets.xcassets/paint-dark-collection-studylist.imageset/paint-dark-collection-studylist.png` |
| Study List card | dark | metadata | `native/ios/Lexicon/Assets.xcassets/paint-dark-collection-studylist.imageset/Contents.json` |
