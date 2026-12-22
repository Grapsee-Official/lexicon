# Lexora Preview 11 · Night mode

Install the debug APK over Preview 10. Open **Lexora Preview 11** and tap the book-and-globe logo on Home to switch themes. On a new installation, complete or skip Welcome first.

## How the artwork blends

This revision uses the existing night paintings. Compose draws a continuous sky on the page and uses a soft, irregular transparency mask shaped around the live title and subtitle. The mask reaches farther left at the skyline and foreground. Some landscapes face the other way so the open book, globe, or satchel stays clear of the text. The artwork extends beneath the top inset, with a separate shade behind the system icons during scrolling. Banners share their background with their labels.

## Screenshots

- Headers.jpg shows the header region in light mode, Preview 10 and Preview 11, from left to right.
- Before-and-after.jpg compares Preview 10 on the left with Preview 11 on the right.
- All-34.jpg contains the opening view of each page. The Screens folder contains the individual PNGs.
- Subpages.jpg covers six additional tools and the notification popover.
- Compact.jpg shows five shorter viewports with emulator letterboxing.
- Switching.jpg shows the Home theme toggle, the bell and a normal relaunch.

## Verification

The debug package is `com.lexicon.debug.home`. It uses the same signing certificate as Preview 10. The staged Gradle build uses the workspace Android code and resources with the existing Preview 8 arm64-v8a and x86_64 native engines and local JUnit 4.13.2. All 23 JVM tests passed. The packaged asset check verified 39 artwork sheets and 138 book chapters.

The screenshots come from the installed debug build on an Android 9 emulator at 720 × 1600 and 720 × 1320. The main screens were opened with debug shortcuts. The visual checks do not cover every interaction, device size or physical phone.

# Lexora Preview 10 · Night artwork

Install the debug update over Preview 9 and open **Lexora Preview 10**. If Welcome appears, finish or skip setup. Tap the book-and-globe logo on Home to switch themes. More → Appearance → Theme also offers Light, Dark and System.

## Artwork

The Home scene comes from the supplied 852 × 1846 night design. The other screens draw from 50 new night illustrations on seven sheets. These include moonlit countryside scenes, four panoramic footers, flashcard and study illustrations, and four novel covers. Related pages reuse some illustrations. The immersive reader keeps its plain reading surface.

The fitted bounds of each painting determine its edge fade. This keeps letterboxing outside the mask, so a narrow or wide painting blends into the page. The background behind the headings continues the sky. Light illustrations retain their original rendering. The flags and theme samples still represent their actual colours.

## Verification

The staged Gradle build used the workspace Android sources and resources, local JUnit 4.13.2, and the arm64-v8a and x86_64 native libraries from Preview 8 that were also used in Preview 9. The package is `com.lexicon.debug.home`. Its debug signing certificate matches Preview 9. All 21 JVM tests passed. The packaged asset check verified 39 artwork sheets and 138 book chapters.

The screenshots show the installed APK on an Android 9 emulator at 720 × 1600 with the Android font scale set to 1.2. Debug shortcuts opened the individual routes. The checks also covered the Home theme control, restart persistence, the bell popover and five shorter 720 × 1320 layouts. These are visual checks of the main states. They do not cover every interaction, device, translation language, or physical phone.

## Screenshot guide

- All-34.jpg follows the page order in Screens. Each PNG shows the visible viewport before scrolling.
- Before-and-after.jpg pairs Preview 9 on the left with Preview 10 on the right.
- Subpages.jpg includes six secondary screens and the notification popover.
- Switching.jpg shows light Home, dark Home, the bell popover and a normal relaunch.
- Compact.jpg shows the shorter viewport with emulator letterboxing.

# Lexora Preview 9 · Settings & Preferences

Open More → Settings beside Preferences, or use Settings from the sidebar. Settings Home links to Appearance & Accessibility, Language & Input, Privacy & Data and Help & About. The theme picker remains under Theme. The menus beside Reading comfort and Privacy contain the additional reader and history controls.

## Artwork and controls

The five supplied day PNGs provide the countryside scenes, daylight header lettering, hand-drawn icons and book illustrations. Compose lays out the forms, search results, switch states and navigation. Night mode uses filtered artwork and live headings. The edges near Android’s system indicators blend into paper. The illustrated pages keep their existing fixed type scale. Reading size controls the reader, high contrast adjusts folio colours and larger targets expand settings rows and shared icon controls. The interface remains English. Keyboard configuration belongs to Android. Available speech voices depend on the device.

## Verification

The preview updates the same com.lexicon.debug.home package used in Preview 8. The staged Gradle build used the workspace sources and resources with the Preview 8 arm64-v8a and x86_64 native engines and local JUnit 4.13.2. All 19 JVM tests passed. The packaged content check covered 31 artwork sheets and 138 book chapters.

Day.jpg and Night.jpg show captures from the installed debug APK on an Android 9 emulator at 720 × 1600. Comparison.jpg pairs each supplied design on the left with the Android capture on the right. Compact.jpg shows the 720 × 1320 viewport inside the emulator’s display. Short screens scroll. The test session covered the More → Settings route, theme picker, settings and help search, private focus across restart, history-clear cancellation, pronunciation menu, high contrast and larger controls. No physical phone was used.

# Lexora Preview 8 · Personal Library and Personal Experience

This debug build updates Lexora Preview 7 in place. The package is `com.lexicon.debug.home`. The Android build uses repository Kotlin sources and resources, with the same staged arm64-v8a and x86_64 native engine libraries as Preview 7. No production release or physical device test was performed.

## Finding the pages

* Collections → Favourites, Bookmarks or a named collection. A named collection has separate Words, Phrases and Notes views.
* Collections → My Notes → edit a note, or start a note. Text formatting uses portable text markers. Attachments use the existing extracted text importer.
* Collections → Study List → choose a list. Mastery uses the recall journal's seven-day interval. The review button starts a deck from this list.
* More → scroll below Help & about for Activity History, Learning & Practice, the tools directory and Welcome & Onboarding.
* More → profile card, or the Home avatar → Profile & Account. Names, languages and interests are local preferences. Backup and export lead to local file tools. Cloud sync is unavailable.
* More → Appearance. The size slider controls the classic reader. The artwork preference softens illustrations in the personal pages. Reduced motion shortens the Explore entrance and skips animated dictionary jumps.

## Design review

The supplied set contains seven day designs, including Appearance & Themes. Welcome is an original five-step flow using the same garden and meadow artwork. Content, forms, filters, menus, lists and review controls run in Compose. The day headers use the supplied art and static lettering where possible. Live titles replace personal text. Night mode uses the app palette and filtered paintings. The native dock and type differ slightly from the mockups. Record counts and dates reflect local activity.

Day.jpg and Night.jpg each contain all eight emulator screens. In Comparison.jpg the supplied reference sits on the left of each pair with the emulator capture on the right. The last pair shows Welcome in both themes. Compact captures include the emulator's black letterbox area.

Checked on an Android 9 emulator at 320 dpi with 720 × 1600 and 720 × 1320 viewports. The 120% system font setting was retained. These pages inherit the app's fixed folio scale. The first visual review exposed square dark masks around the headings and a faint light back arrow. The revised headers use radial fades and redraw the arrow for dynamic text. The appearance slider uses a round thumb and a finer track. Shorter phones scroll above the dock.

## Checks

The debug build and 16 JVM tests passed, including local midnight grouping and note selections. The APK content check verified the 26 source sheets and 138 book chapters. Tested the Preview 7 update, native and learning language steps, More to Appearance, daylight and dark theme selection, the corner menu, collection and study list review, the reading filter, profile editing entry and note links. A linked word remained after a force-stop and relaunch. Attachment import and backup restoration were not exercised in this pass.
# Lexora Preview 7 · Learning & Practice

The source PNGs in `native/android/app/src/main/res/drawable-nodpi/` are the four supplied reference sheets. Raw captures and comparison panels are in `/home/arafat/Downloads/Lexora-Preview-7/`.

| Source | Pixels | Installed app |
| --- | --- | --- |
| folio_flashcards.png | 934 × 1684 | flashcards.png |
| folio_progress.png | 852 × 1846 | progress.png |
| folio_week.png | 934 × 1684 | compact.png |
| folio_planner.png | 852 × 1846 | plan.png |

## Visual checks

Android 9 emulator at 320 dpi and 120% system font size. The main viewport is 720 × 1600 pixels (360 × 800 dp). The shorter viewport is 720 × 1320 pixels (360 × 660 dp) with letterboxing in the emulator's 720 × 1600 capture. The native Compose pages follow the existing fixed-scale folio type. CSS units do not apply. The comparison normalizes full views to 287 pixels wide with aspect ratio preserved.

In Comparison.jpg the reference is on the left of each pair. Day.jpg and Night.jpg show all three pages. The references specify daylight, so night mode uses the existing ink-blue and gold palette with filtered artwork. The illustrations and static lettering come from measured regions of the supplied art. Controls, list content, dates, statistics, charts and review sessions use native Android components. The illustrative card counts, streak and bar heights vary with the local journal.

1. The first comparison showed the compact plan on the taller device, the bridge below the fold on shorter screens and too much space below the flashcards panorama. Adjusted the viewport threshold, reduced vertical spacing on the shorter layout and spread flashcard sections down the taller page. The second pair of plan comparisons shows both distinct headings and full footers.
2. Secondary language rows pushed the progress banner out of view. The two largest groups are visible initially, with View all to disclose the rest. The complete progress banner clears the dock. A focused check of the status bar showed a faint second signal indicator. Widening the paper mask removed it, as shown in status-bar.png.
3. Rechecked the final comparisons and all four dark captures. No remaining high or medium priority visual issues were observed in these viewports. The standard app dock and native fonts have small spacing and weight differences from the mockups.

## Interaction checks

Interactions.jpg shows the app opened from More, the Italian deck resumed on card 2 of 12, a vocabulary session, the rolling 30-day view, a different weekday and the menu at the task button. Verified answers, rating persistence, activity updates, the goal editor, five scheduled weekdays and one manually completed five-minute task against a twenty-minute target. Minutes are the planned duration of completed tasks. The weekly chart counts review attempts and the journal retains 30 days of daily totals. Mastery means a review interval of at least seven days. The four starter topic decks have four cards each.

All 13 JVM tests passed. The APK's 19 artwork sheets and 138 book chapters matched the local sources. The installed package and delivery file had the same SHA-256 digest. The debug build reused the existing arm64-v8a and x86_64 native libraries. No AndroidRuntime crash appeared during the final capture. Physical phone and screen reader testing remain unverified.

final result: passed

---

# Lexora Preview 6 · Reading and discovery

The reference directory is `native/android/app/src/main/res/drawable-nodpi/`. The eight PNGs are the supplied reference sheets. The screenshot directory is `/home/arafat/Downloads/Lexora-Preview-6/`. Each name below refers to a raw Android screen capture. The Night directory contains the same screens in dark mode.

| Source sheet | Pixels | Capture |
| --- | --- | --- |
| folio_shelf.png | 828 × 1899 | reading.png |
| folio_garden.png | 934 × 1684 | book.png |
| folio_reader.png | 934 × 1684 | reader.png |
| folio_explorer.png | 828 × 1899 | languages.png |
| folio_italiano.png | 852 × 1846 | italian.png |
| folio_packs.png | 852 × 1846 | downloads.png |
| folio_phrases.png | 852 × 1846 | phrases.png |
| folio_roots.png | 934 × 1684 | builder.png |

## Method and state

Android 9 emulator, 720 × 1600 pixels, 320 dpi, 360 × 800 dp, three-button navigation, 1.2 system font scale. These are native Compose screens. CSS sizing does not apply. The reference artwork has no declared device density. The comparisons normalize each image to 279 pixels wide, preserving its own aspect ratio and system bars. The layout follows the existing fixed-scale folio typography. The reader offers a separate size control.

The first image in each pair in `check0.jpg` and `check4.jpg` is the source and the second is the installed app. `Day.jpg` and `Night.jpg` show all eight captures. The reference set contains daylight designs. The night pass checks contrast and legibility using the existing app palette. Decorative headings and banners use the original lettering where static. Editable fields, chapter text, lists and actions are native. Daylight artwork is slightly desaturated by request.

## Comparison history

1. The first pass showed footer paintings extending below the first viewport on the library, explorer, downloads and phrases screens. The detail screen had excessive whitespace below its path. The English profile also displayed the Italian book. Reduced the vertical gaps on long screens, enlarged the detail typography and chapter rows, and switched other profiles to the globe illustration. The next comparison showed the complete bridges and removed the Italian label from English.
2. A focused comparison still showed the library river cut off at the dock. Removed excess blank sky and reduced the shelf cover widths by five percent while preserving aspect ratio. The revised `reading.png` and the focused `river.jpg` show the full boat, flowers and water fading into the paper above the dock. The reference has a different screen ratio. Native bars, reading controls, line wrapping, letter weight and spacing vary from the illustrative source.
3. Rechecked both comparison sheets and the day and night overviews. The reader uses the actual chapter text and computes progress from chapter position, so the first line of chapter 10 starts at 33%. The downloads view reflects one English-to-Italian direction on the test device. Fresh installations have no downloaded translation packs. The app retains scrolling for longer results and smaller windows.

## Verification

Opened the library through More, selected the current book and opened the reader. Confirmed return to the saved scroll position, chapter bookmarking, paragraph highlighting and the notes list. Opened Italian from the explorer, entered Italian expressions and changed the Word Builder base from help to care using the anchored menu. Downloaded an English-to-Italian pack on the emulator and checked installation and storage. No AndroidRuntime crash appeared in the capture run. All eight JVM tests passed. The packaging check verified 15 art sheets and 138 chapters. The debug build reused prebuilt native libraries for arm64-v8a and x86_64. No physical phone, exhaustive language coverage or assistive-technology testing was performed.

final result: passed
