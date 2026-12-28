# Android artwork audit

Baseline 07ceb50e on main. The untracked workspace archive and .workbuddy-ai directory were excluded from changes. See artwork-provenance.json for all 91 baseline Android raster resources, hashes, dimensions and direct source references. The full-image inspection used scaled whole images. No design images were cut up.

## How this happened

Commit 59650b40 replaced the previous Android watercolor bindings with a grid of full UI references. scripts/check_android_folio.py even required the originals in packaged APKs and rejected the previous paint resources. No tracked importer for this specific grid was found. scripts/import_light_reference_art.py imports older board vectors, scripts/restore_native_watercolors.py inpaints orphaned labels on older ill assets, and restore_template_watercolors.py repairs older templates. Those are unsuitable sources. trace_home_artwork.py and install_moonlit_home_hero.py concern Home. heron-hall.mjs and heron-reach.mjs concern the independent world.

| Source under ui/screens | Before | Required correction |
|---|---|---|
| Folio.kt | Dictionary, search, result, study and daily use Picture/Art, including a special Serendipity screen with invisible controls and baked definitions. Sprig and folioPainter leak UI into shared components. | Replace headers, controls, quotes, study art, entry sections and painter lookup. |
| GardenPages.kt | Routes identified by drawable ID, masked status strips, saturation filter, Front and Banner regions. | Use page identity, insets, live fields and native actions. |
| LearningPages.kt | Review, deck icons, study session, progress and two plan layouts. | Native study headers, illustrations, data and charts. |
| PersonalHub.kt, PersonalLibrary.kt, NoteDesk.kt | More, profile, onboarding, themes, collection, list, editor and history use painted headings, masks or controls. | Separate title, toolbar, artwork, previews and dynamic text. |
| SettingsPages.kt | Settings, accessibility, language input, privacy and help extract icons by row position. | Use the provided vectors and accessible switch state. |
| Classics.kt | Shelf, detail, reader ornaments and covers come from UI. | Replace illustrations, set titles in Compose and keep actual books and reader. |
| Discovery.kt, WordGarden.kt | Language, Italian profile, packs, expressions and builder sample the screens. | Fit appropriate traveling, botanical and writing art to live fields. |
| CountrysideScreens.kt, DictionaryHomeScreen.kt, MoreScreen.kt, LibraryReaderSheet.kt, TranslationTools.kt, RootScreen.kt and ui/components | Secondary children, categories, collections, notes, templates, articles, writing and translation depend indirectly on folioPainter. | Restore semantic day/night bindings. Camera OCR ImageBitmap is user data. |
| ExploreScreen.kt | Night brand reaches Home and two paper-backed ornaments lack independent provenance. | Use independent ornaments. Keep world, portraits and route logic. |
| NightArt.kt and NightLandscape.kt | Seven sheets contain individual paintings, including moonlit environments and objects. The masks blend original night art. | Keep independent night art. Remove coupling to daytime screenshot IDs. |
| IllustratedHome.kt and WordOfTheDayCard.kt | Approved Home itself uses a flattened reference, fixed labels and tap regions. | Preserve the two displayed art sources exactly under the explicit Home exception. Isolate any Home-only rendering. |

The Home exception conflicts with a literal APK-wide ban on flattened reference screens. No assertion of an entirely screenshot-free APK is made. The third atlas is an older night Home rendition used for extracted icons. The two active originals are night_home and lexora_daylight_atlas. The 46 paired RGBA masters under artwork/approved-watercolors were inspected against docs/native-experience/WATERCOLOR_HANDOFF.md and history 4113c241 and eba5c341. They are standalone illustration candidates, distinct from the legacy board vectors. The seven world WebPs are preserved under art/README.md and the Guild sources. Explore stills are standalone visual subjects by inspection and git history, with no assertion of individual artist attribution.

## Changes in this working tree

Removed all 29 folio PNGs, the obsolete night Home atlas formerly sampled for interior icons, and two unverified Explore ornaments. Kept the two active Home sheets, seven original night sheets, all 33 retained Explore illustrations, seven Guild world resources and ten launcher assets. No change to character production. The before list in artwork-provenance.json records the disposition of every baseline raster.

## Final layout decision

After the first runtime review the owner narrowed the use of illustrations. A page should open directly on its content unless the artwork belongs to the experience. The production list is now the 10 files under `watercolors` in the manifest. The 39 exports under `withdrawnExports` are excluded from resources and from the packaging script. Their source paintings remain outside the APK.

| Area | Result |
|---|---|
| Home | Existing day and night originals preserved byte for byte. The category and article subjects are kept. |
| Dictionary | Removed both the cottage and the daily illustration in light and dark mode. DictionaryIndex.kt uses a native title, search field and typographic daily entry. The two day exports are now excluded by digest. The shared night plates stay unchanged for other routes. |
| Explore and Guild | Existing scenes, portraits and character production preserved. The globe replaces an ornament of uncertain origin. |
| Reading Library | Retains a painted window at the top and book covers with native titles. Continue reading now uses the whole available width next to the book. Book details retain the book itself. Reader and reading tools have no landscape header. |
| Word Detail, daily word, search, results and translations | Compact title bar with contextual details and native actions. No introductory landscape. |
| Study, review, progress and plan | Live numerical goals, progress rings, deck names and native actions. Removed the unrelated scenery and repeated thumbnail illustrations. |
| Collections, notes, templates, personal library | Removed landscape headers, quote panels, thumbnail rotation, note decorations and template artwork. Lists use the available width for names, counts, previews, menu buttons and stars. |
| Language, expressions, writing, translation and settings | The title, search, current values and tools appear directly. Removed the repeated secondary paintings, ornamental banners and profile thumbnail. |

FolioPaper.kt draws the warm page background. IndexBar in Folio.kt and LibraryToolbar in CountrysideComponents.kt carry the new compact heading. Watercolor.kt uses native alpha compositing for the remaining light headings. The small vector foliole.xml is a botanical ornament. The seven original night sheets still use indexed BitmapPainter rendering for painted scenes. No daylight filter is used to create night scenes.

The first export used 46 existing standalone masters and three new transparent ImageGen originals, a window, a globe and a mill. Ten existing masters and the window and globe remain in this build. The mill was removed from Settings. This combines native layouts and whole raster paintings. The earlier geometric landscape was rejected and was never an input to the export.

The package script reads only hash-pinned masters and fits the full artwork to 470 or 960 pixels with alpha preserved. The check script compares digests, protected sheets, forbidden basenames, Home references, 138 chapters and APK contents. Hash checks cannot establish aesthetic quality or detect every possible transformation of a source.

The Explore feed check revealed white squares around the telescope and tool miniatures. Those existing standalone paintings have opaque paper ranging from RGB 254 to 255 at the corners. The day view now composites the miniature pigments against the card paper. This is restricted to original miniature paintings. The full landscapes, Guild artwork files, moonlit scenes and characters are unchanged.

## Settings and drawer revision

The previous drawer in components/LexiconHeader.kt reused a flower avatar and a sprig and put a fixed column behind both system bars. The Settings group headings used the same ornament. screens/SettingsControls.kt now uses the local profile name and an initial, native vector icons and text. SettingsPages.kt and PersonalHub.kt share the selection and preference controls. No painting, avatar bitmap, screenshot or new drawable is needed for these controls. Home, the Explore world and the Guild characters were unchanged in this revision.

## Study and Activity History revision

The learning dashboard, review session, progress page, study calendar and activity log use Compose type, colour, icons and live indicators. The calendar and chart are interactive controls. This pass removes the botanical ornaments from the rebuilt Study pages. It introduces no bitmap resources.

## Library and language workflow revision

Collections, Notes, Quick Templates, collection and study list details, the note editor, Language Explorer, language profiles and Offline Library now use typography, responsive controls and native icons. The green shelf groups the four live library counts. The note editor has a separate paper surface and a wrapping toolbar. Each redesigned route uses the existing day and night paper colors. No artwork resources were added for these views.

## Earlier single-hue revision

The two approved Home resources and the existing Guild images are unchanged. Changes to IllustratedHome and WordOfTheDayCard concern controls and colors. Dark Home uses the shared bottom navigation, a native category icon, a native search row and the rotating word component. The approved Home header still contains flattened imagery with its original colors. The night scenes in Dictionary, Reading and Explore retain their own lighting. The single-hue requirement applies to native interface colors. The photographs or paintings themselves are outside the color test.

## Midnight ink revision

The owner clarified the intended blue with the dark Home reference. Its large fields use near-black ink (#071119), the quieter card surface (#0B151B), the dock (#0F171D) and the cool outline (#26313A). The new interface uses those values with ivory lettering and small brass accents. No pixels from the reference were incorporated into application files.

This revision adds no illustration, bitmap, typeface or atlas. Compose uses the bundled Playfair Display and Lora fonts and the existing foliole vector for chapter dividers. The word entry and preferences group their content between fine rules. The pale paper style and the restored Collections layout are retained. The approved Home images and Guild assets are unchanged.

## Daily word revision

The Dictionary preview and the daily reading page have separate native layouts in DailyWord.kt. The preview uses a thin double rule with inset corners around a measured, left-aligned entry. The header, date, headword, definition and controls are Compose elements. The only custom drawing is the bookplate border, page surface and quotation rule. There is no landscape, bitmap or reference image in either layout. The existing Home preview still uses its original resources. This revision adds no artwork to the manifest.
