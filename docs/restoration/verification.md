# Android verification, 27–28 December 2026

## Dated daily entry, 28 December 2026

Lexora 1.0.0-debug (1), com.lexicon.debug, minimum API 24, target API 34, arm64-v8a and x86_64. Local working tree based on 07ceb50e. The v2 signature verified. The APK and the installed base.apk on the API 28 x86_64 emulator both have SHA-256 `79ef2addad29cfd525545cf1561bb223c25719ea9cfab6b266872cd917a7b867`.

The final build passed 69 JVM tests in 17 suites and 29 Android instrumentation tests. The added cases cover the UTC rotation and daily archive navigation. The packaged resource check verified 10 watercolors, nine preserved sheets and 138 chapters. See daily-test-results.txt and daily-runtime-sha256.txt.

Reviewed 33 unedited Android captures in Lexora-daily-runtime.zip. Nineteen captures used the debug route selector with DICTIONARY_ONLY=1 via scripts/capture_restoration.sh. Both Dictionary and Word of the Day were checked in light and dark at 320 × 568, 360 × 800, 384 × 854 and 412 × 915 dp, plus dark at 320 dp with 1.3× font scale and an additional scrolled Dictionary view. The revised preview kept the date and heading on one line at that scale. Device settings were restored to 720 × 1600 pixels, 320 dpi and 1.0 font scale.

Fourteen captures followed controls from Home, including opening Read entry, switching from Ephemeral to Wanderlust, bookmarking and removing the previous word, returning to today's entry with Back, opening Word origins and Word tools, and returning to Dictionary. After force-stop and relaunch the Ephemeral bookmark saved on the index appeared on the full page. It was removed after the check. The emulator reported that no pronunciation voice was installed. Audible playback, physical hardware and exhaustive testing of every destination remain outstanding. No release was published.

## Dictionary without artwork, 28 December 2026

Android debug 1.0.0-debug (1), com.lexicon.debug, minimum API 24, target API 34, arm64-v8a and x86_64. Built locally against the working tree at base 07ceb50e. The APK v2 signature verified and the installed base.apk matched SHA-256 `bb6b457d84bd8f7de0992d1da6ef40cd96b7c56fe57f4a8cc43fa4c65cb8fa06`.

The final Gradle run assembled the debug and test APKs and passed 67 JVM tests in 16 suites. All 27 Android tests passed on an API 28 x86_64 emulator. The new cases cover direct bookmarking and removal, suggestion clearing independent of history, and filtering Solitude out and back in without losing the query. The packaged resource check verified 10 approved watercolor exports, nine preserved sheets and 138 chapters. See dictionary-test-results.txt and dictionary-runtime-sha256.txt.

The 26 original PNGs are in the local Dictionary delivery. Ten display checks used the debug selector through DICTIONARY_ONLY=1 with scripts/capture_restoration.sh. Both themes were inspected at 320 × 568, 360 × 800, 384 × 854 and 412 × 915 dp. The two additional 320 captures show dark mode at 1.3 font scale before and after scrolling. The emulator was restored to 720 × 1600 pixels at 320 dpi and font scale 1.0.

The 16 nav captures followed controls from the Home tab into Dictionary, the daily entry, both filter levels, applied filter, suggestions, bookmark and restart, Categories, History, query and word detail, return, Favourites, Bookmarks and pronunciation. After force-stop, normal relaunch and tapping Dictionary, Ephemeral remained bookmarked and the count stayed at one. The temporary bookmark was then removed. Selecting Solitude and backing out restored the query. Pronunciation displayed the missing-voice message. No voice playback or physical device was verified. Other destinations were not exhaustively retested for this build. No release was published.

## Midnight ink build (previous)

The preceding midnight Android debug APK has version 1.0.0-debug (1), package com.lexicon.debug, minimum API 24 and target API 34. It contains arm64-v8a and x86_64 libraries. It was built in the working tree based on 07ceb50e5631717010e0c81cf7f07fbb75b90b38. No release or upload was made.

SHA-256 `1a66c1e867391b42f1e943f0c0162d887c364a51acc79ce67eff0efc98eda5ba` matched the installed base APK on the API 28 x86_64 emulator. The v2 signature verified. The first candidate's streaming install stalled. Abandoning that install session and using adb install --no-streaming -r succeeded without clearing the test profile. The final candidate was installed using the same non-streaming method.

The three Gradle tasks documented below succeeded, with 67 tests in 16 JVM suites and no skips, failures or errors. RestorationTest, NestedNavigationTest and Phase1TextIntentTest passed 24 Android tests in 52.273 seconds. Two additions cover the featured entry opened from the dark Dictionary and the unselected Explore tab in Settings. The palette test checks the four reference surfaces, dark blue ranges, warm text, selected controls and solid-color contrast. The packaged art check passed for 12 watercolors, nine sheets and 138 book chapters. It tests the named resources and reviewed hashes, not the content of all paintings.

The first direct launches disagreed on the daily word because of two debug overrides. The final Home, Dictionary and daily entry captures agree on Ephemeral. Direct launch is still used for layout inspection. It bypasses normal navigation and can affect history. The emulator has test data, including previously saved notes, a collection and translation packs. None of these are evidence of the owner's activity.

### Emulator evidence for midnight ink

Lexora-midnight-runtime.zip contains 87 unedited Android screen captures. The archive includes 43 direct launches at 360 × 800 dp and eight views each at 384 × 854, 412 × 915 and 320 × 568 dp. The smallest display used 1.3× font scale. All originals retain the physical 720 × 1600 emulator output, including Android's letterboxing. The capture script restored the original size and 1.0 font scale. The 20 additional walkthrough captures include a light-mode comparison. These are capture counts, not counts of unique destinations.

Using the controls after opening Home, I expanded Preferences, opened Appearance & Accessibility and opened the font menu. I moved the text-size slider and used Reset, then confirmed the Default label. In Settings I chose Light, then Dark. After a force-stop and normal launcher start without a theme extra, Home retained the night palette and offered “Switch to daylight”. Opening the daily entry from Home and Dictionary produced identical captures. I opened Solitude and returned to the original Dictionary view. I opened notifications, Collections, My Notes and Study List. I followed Explore to the Board and Expedition chapters. The three pairs of identical screenshots are the two word profile debug launches, the daily entry from both origins, and Dictionary before and after navigating back.

Run `NIGHT_ONLY=1 SETTLE_SECONDS=1.75 bash scripts/capture_restoration.sh emulator-5588 OUTPUT_DIRECTORY` and `python3 scripts/check_navy_captures.py OUTPUT_DIRECTORY` on a dedicated 320 dpi emulator with a test profile. All 38 listed plain 360 dp views passed the revised check. It requires at least half the screen to be dark blue paper, at least 0.1% warm foreground pixels and at most 0.1% vivid blue pixels. No vivid blue pixels were counted in that set. The earlier saturated build failed all 38 comparisons. This check excludes paintings and does not assess text bounds, visual quality or accessibility.

The emulator checks cover visible first views and selected interactions only. Full device onboarding, live microphone and camera input, every language pack, complete Guild progression, all restart scenarios and physical-device rendering remain unverified on this build. The existing debug launch arguments can seed selected content. No pages are marked COMPLETE from these checks.

## Earlier single-hue presentation

The earlier local build was Lexora-1.0.0-debug.apk, package com.lexicon.debug, version 1.0.0-debug (1), built from the working tree on 07ceb50e5631717010e0c81cf7f07fbb75b90b38. SHA-256 `9f468d5611ebd46a6efc719f67193349e02a937180985f1e2c3fd817d293c59b` matches the installed base APK. Android verified the v2 signature. The asset check passed for 12 watercolors, nine Android sheets and 138 chapters. No release was signed or published.

The three Gradle tasks and three Android classes listed below ran successfully. Gradle reported 67 JVM tests in 16 suites with no failures, errors or skips. The API 28 x86_64 emulator passed 22 instrumentation tests. The new checks cover the following behavior.

* Each of the seven page palettes was tested with five ink colors at seven surface colors, at a threshold of 4.5 to 1. This checks solid color pairs. It does not measure text over paintings or every composited layer.
* A hue test checks the Material roles, page colors and selected-control contrast. The central palette targets a blue hue of about 218 degrees.
* The route test checks the Collections default and six nested page overrides.
* The new Compose test enters a query on Collections, switches from dark to light and back, opens Search and returns to Collections. It checks the selected tabs and retained query.

Run `NIGHT_ONLY=1 bash scripts/capture_restoration.sh emulator-5588 OUTPUT_DIRECTORY` on a dedicated emulator with the debug build and 320 dpi density to reproduce the main layout set. The script changes the screen size and font scale temporarily and restores them on exit. The debug route arguments select a theme and can populate history, so use a test profile. They do not exercise the normal paths into the pages. The older reports below describe earlier APKs, including a subsequent rollback of the Collections landing layout.

### Emulator evidence for this APK

Lexora-navy-runtime.zip holds 95 original emulator PNGs. The SHA-256 list is in navy-runtime-sha256.txt and the build and test records are in navy-test-results.txt. All captures were made with the installed APK identified above. The 43 debug launches at 360 × 800 include two ways to enter the same word profile. The 384 × 854 and 412 × 915 groups each contain eight views. The 320 × 568 group contains 12 views at 1.3× font scale. Android's black display margins are preserved. No physical device was tested.

The 24 walkthrough captures include an explicit light comparison. Using the app controls, I opened the category directory, Vocabulary, the notification popover, Explore, the Guild board, chapters, map, sea chart, journal and Explore search. I opened Preferences and the reading font menu, selected Light then Dark in Settings, stopped the process and relaunched without a theme argument. The launcher retained Dark. Collections opened Notes. Home search opened the search tab. Opening Solitude in Dictionary and returning added it to Recently Searched. I opened the filters and switched Learning Progress to All time to inspect a populated chart. This is selective coverage. The test profile contains prior activity and test records. It does not represent the owner's activity.

The first Language Explorer capture still showed the preceding reader. I replaced it with a fresh emulator capture after checking the visible page title. The capture helper now checks this title. Run `python3 scripts/check_navy_captures.py OUTPUT_DIRECTORY` after the above layout run. On the 38 listed plain 360 dp captures the whole-image test found no chromatic pixels outside its blue tolerance. It ignores near-neutral pixels with less than 15 levels of channel spread and permits rasterization variation. This check excludes artwork and the drawer over Home. It cannot establish layout quality or verify unvisited states.

## Earlier settings build

The tested artifact is Lexora-1.0.0-debug.apk, an unpublished debug build from the local changes against 07ceb50e5631717010e0c81cf7f07fbb75b90b38. Package com.lexicon.debug, version 1.0.0-debug (1), minimum API 24, compile and target API 34, arm64-v8a and x86_64. The APK is 185,449,803 bytes and passed Android apksigner verification with one v2 signer.

SHA-256 `f85f0f7ea0206b35cf8d6a71128186a26bac519fa3784b3b547049046f36b4c9`

## Executed checks

The initial NDK configuration failure was resolved. The build ran from native/android. The checkout path includes a space. The CMake correction for SentencePiece is in native/mt/CMakeLists.txt. Build warnings remain, including deprecated Compose APIs. No production signing, release or upload was performed.

```sh
bash gradlew --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest --continue
adb -s emulator-5588 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5588 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5588 shell am instrument -w -e class com.lexicon.RestorationTest,com.lexicon.NestedNavigationTest,com.lexicon.Phase1TextIntentTest com.lexicon.debug.test/androidx.test.runner.AndroidJUnitRunner
```

* 64 JVM tests passed across 15 suites. No errors, failures or skips. Test counts come from Gradle result XML.
* 21 Android tests passed on the API 28 x86_64 emulator. Three new RestorationTest cases check that only one drawer group expands at a time, selecting Notifications closes the drawer and opens the correct destination, theme selections respect explicit and system modes, closing the drawer stays on Home, and Settings preserves a filter on Back and recovers from an empty search. The other nine RestorationTest cases check search and bookmark state, filtered list actions, a populated Bookmarks shelf, translation identity, category navigation, independent template stars, changing and clearing the selected word, filtering translations and opening context and pronunciation controls, and undo and redo in a draft. Three NestedNavigationTest cases check section navigation, note saving and a bilingual note. Six Phase1TextIntentTest cases check selection, replacement permissions, share routing, whitespace and Unicode boundaries.
* From the repository root, `python3 scripts/check_android_folio.py native/android/app/build/outputs/apk/debug/app-debug.apk` passed. This compares the 12 reviewed exports, nine retained sheets and 138 chapters with the app bundle. It rejects retired filenames, identifiers and known retired image hashes, including 37 withdrawn trial exports. The two approved Home sources are explicitly preserved. This is a provenance check and cannot establish that any arbitrary new image is appropriate.
* See test-results.txt for counts, package details, signature and checksum. The emulator was updated in place. Its saved words, reading position and review counts reflect test activity.

## Persistence and regression history

On intermediate debug builds the emulator was force-stopped and relaunched after adding a word bookmark, advancing The Secret Garden to chapter 2 and bookmarking it, and rating the first study card. The saved word, chapter and bookmark remained, and review reopened at the second card, Solitude. A populated Bookmarks collection previously crashed while rows were being composed. That failure was reproduced and repaired. The final Android test run includes the populated collection regression. The earlier restart checks are separate from that automated result.

## Earlier runtime evidence and scope

Lexora-runtime.zip contains 90 captures from the preceding build (59090b9892eb406c8836cfa5c9b6df842ee44f6d7fe084f6858bb6db68ea63d4). These are original Android `screencap -p` output. The seven views repeated at 320 × 568, 360 × 800, 384 × 854 and 412 × 915 dp are Dictionary, Word Detail, Study Lists, Reading Library, Settings, Selected text and Translation Studio. The emulator runs at 320 dpi. Android scales or letterboxes the display on some sizes, including 320 × 568. The images include the system bars and any black margins. The screen inventory lists the reviewed visible portions, including eight dark examples. Check the archive after extraction with `sha256sum -c /path/to/docs/restoration/runtime-sha256.txt` from its parent folder containing runtime/.

The capture script uses the debug route selectors in MainActivity. Reproduce its main set with `CAPTURE_LARGE_TEXT=1 scripts/capture_restoration.sh emulator-5588 /path/to/runtime` from the root on a dedicated test emulator. This changes the emulator size temporarily and writes app preferences and history. The script restores the display size and font scale. It does not recreate an identical saved library, account or clock. The search and translation debug examples explicitly select a word. The scan capture only shows an expired scan. The expanded route without a section shows the collapsed word profile. The first visit to Explore runs the Guild introduction. The test emulator chose Free Traveller and subsequent visits open the feed.

The screen checks cover visible output. They do not establish every control, navigation path or scroll position. No physical device was attached. There was no full language catalogue, interrupted pack transfer, backup migration, microphone, live camera, localization, exhaustive font scaling, low-memory or exhaustive Explore and Guild walkthrough. Existing inline English and Home-specific artwork rendering remain. No screen is designated COMPLETE.

## Paths exercised through the interface on earlier builds

* From Home, selected All categories, Vocabulary and serendipity. The dictionary result displayed the selected word, definition and actions. From Dictionary, tapped Word of the Day and checked Wanderlust. The search result in the archive is the separate direct launch of the same word.
* From the Explore feed, opened Journal, went back, opened Map and returned to the feed. The journal showed the Free Traveller empty state. The map opened at South road in Alderwick. This checks two Guild destinations, not the whole storyline.
* Before the final Explore paper adjustment, returned from the category result through its parents, selected Collections, then Study Lists, then the bottom Explore tab. Skipped the opening sequence and used the Free Traveller option on the test emulator. The next build retained that choice. During this walkthrough the white backing on the small tool paintings stood out. After the adjustment the white squares were no longer visible on the feed.
* On the old Selected Text Companion, the transparent navigation bar covered part of the first translation button. The redesigned Selected text screen reserves the bottom system inset. The editor and word tools appear above the result, and further content scrolls within the usable viewport.
* Launched Translation Studio with the debug query, opened Selected text from the page and switched from definitions to translations and examples. Opened the overflow menu and chose pronunciation. On a second pass opened the target picker, dismissed it, opened the selection menu and added the context field. The first UI automation attempt lost its view tree after opening pronunciation. The second pass captured the remaining controls. The speech control was visible, but audio output was not verified.
* From Translation Studio, opened Passage on device, returned, selected Find translations and tapped the French result. The bilingual view showed the English word and the French equivalent. The device had no translation packs. No pack was downloaded for these checks.
* Tested Selected text, Translation Studio and Draft Editor at 320 × 568 with 1.3× font scaling. The language pair stacks and the dock switches to accessible icons when labels cannot fit. The lower edge of Find translations in this size and the lower edge of Open dictionary entry on some handoff views fall below the initial scroll viewport. The navigation area is reserved separately. Full visual coverage at every font scale is still open.

The earlier archive contains 90 unedited PNGs from the build preceding the settings revision. The SHA-256 of the emulator's installed base APK matched the delivered file. The screenshot pass resumed at Help after an interrupted capture. The display returned to its original 720 × 1600 pixels and font scale 1.0. The in-app guide, any new-install introduction, permissions and account history can change what appears on a different device. The source patch was prepared against the baseline above with a temporary Git index. It excludes unrelated workspace files and build products.

## Settings revision

The SHA-256 returned by the emulator for the installed base.apk matched the local APK above. The tests ran in place on emulator-5588. The package check found all 12 retained watercolors and none of the 32 retired or 37 withdrawn file hashes in 1,313 APK entries.

The current captures are in Lexora-settings-runtime.zip. Check the extracted settings-runtime directory with the settings-runtime-sha256.txt list from docs/restoration. The previous 90 images remain in their own archive. No reference images, previews or stitched screenshots are included as runtime evidence.

To repeat the 22 direct-launch views on a dedicated 320 dpi emulator, run the command below from the repository root. It restores the display size and font scale. The debug selectors change the selected theme and navigation history.

```sh
SETTINGS_ONLY=1 scripts/capture_restoration.sh emulator-5588 /path/to/settings-runtime
```

The two 320 × 568 passes include the emulator's black letterbox margins. In the 1.3× pass the Default label fit in the available space after the shared reader slider moved to a new line. Short screens require scrolling. The 360 × 800 dark views show the drawer, Settings, Appearance and Privacy. The drawer selectors open on top of the current screen. The separate menu_from_home capture starts by tapping Menu on the actual Home screen.

For comparison, before-settings/sidebar.png and before-settings/settings.png came from the pre-revision debug install at 360 × 800. Their checksums are listed in before-settings-sha256.txt. They are excluded from the current capture set.

From Home, tapped Menu, expanded each section, and selected App permissions. The foreground Android activity was com.android.settings.applications.InstalledAppDetails. Back returned to Lexora. Reopened Menu, entered Settings, opened Notifications and the system time picker, and dismissed it without changing the time. No notification delivery or permission grant was tested.

From Settings, opened Backup & Restore and visited all six categories. Notebook, Collections, Reading Volumes and Writing exposed import options and disabled export for empty source data. Vocabulary and Learning Journal enabled export. Learning Journal displayed “1 recorded word” after the plural correction. No private files were created, imported, shared or overwritten in this walkthrough.

Scrolled down the unfiltered page to Storage. Opened the destination picker, searched for Fren and chose French. The catalogue offered English to French (66 MB) and, after swapping, French to English (67 MB). Temporary Files reported zero eligible files and showed a disabled clear button. Back returned to French to English. These are catalogue sizes. No download or cache deletion was attempted.

Searched Settings for “font” with the keyboard visible, entered Appearance & Accessibility and returned. The query and matching row were still present. Cleared the filter. In a separate visit to More, tapped Learning & Practice and reached Flashcards & Review.

From Home, opened the drawer and chose Dark. Force-stopped com.lexicon.debug, started MainActivity without a theme override and opened the drawer again. Dark remained selected. Selected Light and pressed Back. The drawer closed and Home remained visible.

The settings archive contains 56 full emulator captures from this APK. Of these, 22 show initial direct launches, 28 show interaction states at 360 × 800 and six show additional scroll positions at 320 × 568 with font scale 1.3. Scrolling brought the final controls into view above the navigation area, including the vertical theme selector, Help & About, Larger touch targets and Privacy policy. Partially visible items at the scroll boundary can be brought into view. The emulator returned to 720 × 1600 pixels at font scale 1.0.

## Study and Activity History revision

The study-build delivery contains the revised, v2-signed debug APK for com.lexicon.debug, version 1.0.0-debug (1), 185,449,803 bytes. The APK installed on a fresh API 28 x86_64 emulator matched SHA-256 `15947ec46a72736032c96d40e3c293321b25ea19dd6146d8b0d67c50e1d8dac1`. The previous Settings images belong to the earlier APK.

64 JVM tests across 15 suites and 21 Android instrumentation tests passed. The APK resource check verified its 12 retained watercolors, nine artwork sheets and 138 book chapters. All 1,164 APK resource and asset entries matched the preceding Settings build by name, size and ZIP checksum. See study-test-results.txt.

* Opened More from Home, scrolled to Learning & Practice and switched between starter and personal decks. Started a session, revealed Serendipity, rated it Remembered and advanced to Solitude, card 2 of 10. Opened Learning Progress from the repetition schedule, selected Week, Month and All time, and tapped the Sunday bar. It showed one review. Reopening the session after an app restart returned to Solitude.
* Changed the week in the plan and returned to today. Marked Reading practice complete, verified 10 of 20 planned minutes, restarted the app and confirmed that the task and total persisted. Marked the task incomplete and confirmed zero. Reading practice opened the library on the fresh profile and resumed The Secret Garden after it had been opened. The imported-volume branch was inspected in source.
* Opened the French result in Translation Studio, then used Activity History through the Home menu. The Translation filter showed Serendipity, and tapping it opened the saved English and French text. Followed the link to the bilingual entry. Back restored the category filter. A nonmatching query showed the empty state. Clear filters restored the record.

Lexora-study-runtime.zip contains 43 original emulator PNGs. Its 20 direct launches show the four pages at 360 × 800, 384 × 854, 412 × 915 and 320 × 568 with 1.3× text at the smallest size, plus dark mode at 360 × 800. The other 23 captures show actual interactions and additional states. At 320 dp and 1.3× text, the selected date scrolls into view and the other days are reachable horizontally. The emulator’s physical framebuffer and logical display differ, so some images include black margins. No physical handset or complete interaction sweep was available.

## Library and language workflow revision

The delivery folder library-build contains the v2-signed debug APK for com.lexicon.debug, version 1.0.0-debug (1), tested on API 28 x86_64. Its SHA-256 is `69cd7adbe14825e0db922ad05571241ace2825beb2f0269a6800bd6d8ff3824d`. The same digest was read from the installed APK. 64 JVM tests and 21 Android tests passed. The APK audit verified 12 retained watercolors, nine artwork sheets and 138 chapters. A separate comparison matched all 300 bitmap SHA-256 hashes with the preceding study build.

The walkthrough captures came from build `0dfcd20d34ce7fdfbacea5f46bbf0f1dc8094612b37e168a12e3b14ab93fb626`. That build passed the same 64 JVM and 21 Android tests. The following build adjusted only the compact layout of the Collections shortcuts and Note Editor toolbar. Earlier comparison captures in library-before came from the preceding study build `15947ec46a72736032c96d40e3c293321b25ea19dd6146d8b0d67c50e1d8dac1`. All screenshots are original Android captures. The note and collection names in the walkthrough are test data entered through the app.

* From Home, opened Collections using the bottom tab, then Notes through its shortcut. Created Field Notebook, wrote its body, linked Serendipity and bookmarked the note. Force-stopped and reopened the app. The body and bookmark remained. Checked an unmatched search, Clear filters, and the resulting list.
* Created Garden Finds, saved it and added Serendipity from the picker. Back returned to Collections and displayed the new collection. The Collections search found the word through collection membership. The Notes filter displayed the saved note.
* Opened Quick Templates through Notes. Starred Daily Vocabulary, filtered to starred templates, opened the preview and saved a note from its draft.
* Opened Study Lists through Collections. Searched for Exam and used the list options to open Exam Preparation. Its Mastered filter showed the empty state. Revealed and rated a card in that list's review.
* Searched Language Explorer for Italian, opened the profile and bookmarked it. The dictionary pane showed Serendipità and opened its exact bilingual record. The bookmark survived navigating away and appeared under Bookmarked. From Italian, opened Offline Library with its query set to Italian, then checked Installed and Available and opened the pair confirmation.
* Downloaded and installed the catalogued English to Italian pack through the real application. It reported that the direction was ready offline. The progress and readiness screenshots came directly from that run.

On the final APK, the English to Italian pack remained installed after updating the app. Opened Passage Translation and chose English and Italian. Turned off Wi-Fi and mobile data on the test emulator, and Android reported no active default network before submitting and after displaying the result. “The garden opens at noon.” returned “Il giardino si apre a mezzogiorno.” The emulated CPU took about a minute for the first result. The emulator's network settings were restored. The timing is recorded in offline-italian-test.txt. Coverage in this run is one direction and one passage.

Lexora-library-runtime.zip holds 52 final captures, 35 walkthrough captures and 10 earlier comparison captures. The final set includes the offline progress and result, plus 50 direct launches of the ten listed layouts at 320 × 568 with 1.3× text, 360 × 800, 384 × 854 and 412 × 915 in light mode, and 360 × 800 in dark mode. The compact note editor uses two balanced rows for its six formatting tools. The compact Collections panel uses shorter shortcut rows. Small viewports scroll for later sections. Full screen PNGs can include emulator bars and letterbox margins. Verify them with library-runtime-sha256.txt. This revision did not exercise audio output, attachment transfers, a physical phone or every app route.

## Static-state repairs · Android 1.0.0-debug (1)

SHA-256 `5f2e30bddf88fc20c2251cbce7acd9e794605daaa686681b6fbad916d5043db0` matched the installed APK on API 28. APK v2 signature verified. [Test results](repair-test-results.txt) cover 71 JVM tests and 33 Android tests, including new checks for linked references, guided word selection, expression navigation and reading a second chapter without an unlock.

The first pass exposed an awkward line break in the base selector for Ephemeral. Long bases now use vertically stacked selectors. The first build also retained The Lantern Atlas on the shelf across force-stop and relaunch, then allowed removal. The runtime checks use debug shortcuts to enter the parent screens and real controls within them. No physical device, external source download or comprehensive walk of every Guild room was included.

The final dark-mode run at 360 × 800 dp produced [14 original captures](repair-runtime-sha256.txt). Confirmed both entry references, the daily word in the stacked builder, three care alternatives without an expansion link, six filtered English idioms, both moon matches and the English detail. Search history showed one search and Activity History showed nine records. Opened The Crossing directly. After a restart the automated tap landed on Letters from the Valley. From there My editions showed the saved Atlas and removing it returned to an empty shelf. Other viewport sizes and all lesson and prompt variants were not rechecked on this build.

## Expression exercises

Android 1.0.0-debug (1), SHA-256 `2c51e91a3c242fd7f981508c05ba28aab748c82f129ff9d70fc0f50e4940e43d` matched the installed API 28 emulator package. 71 JVM and 34 Android tests passed. Entered Search through the debug route, searched moon, selected Idioms and Once in a blue moon, chose a wrong meaning, retried correctly, returned and matched the example. Inspected five dark-mode screenshots. No physical-device run, exhaustive route pass or audio verification in this build. See [test results](practice-test-results.txt) and [captures](practice-runtime-sha256.txt).

## Categories · 1.0.0-debug (1)

APK SHA-256 `8cd886021efdbc19ce51c5243273252553546d027e65f5bd6cba7aef8fc6b246` matched the installed Android 9 emulator package. Signature verified. [Test results](subjects-test-results.txt) include 72 JVM and 35 Android passes. The subject test checks resolution of all 60 IDs, dictionary search, phonetic fields, definitions and examples. It does not independently validate linguistic accuracy.

Opened Dictionary through the debug selector and used Explore by Category to inspect the directory and each of ten subjects at 360 × 800 dp in dark mode. Geography also inspected at 320 × 568, 360 × 800, 384 × 854 and 412 × 915 dp in light mode. Emulator letterboxing is visible on some captures. Tested alphabetical ordering, bookmark-only filtering, direct entry navigation, Back, retained bookmark across force-stop and reopening, removal, clearing filters, definition search for tidal and directory search for peninsula. [Capture hashes](subjects-runtime-sha256.txt) include 22 final screenshots and two comparison captures from the earlier build. No physical device, audio output or exhaustive interaction pass on unrelated routes.

### Support directory and FAQ

Installed Lexora 1.0.0-debug (1) on the API 28 emulator. Signature and installed SHA-256 matched the build checks in support-test-results.txt. All 72 unit tests passed. The initial UI test matched its own search input as well as a library row. After narrowing the query the new test passed, but the selected-text French translation test timed out once at eight seconds. The unchanged full rerun passed 36 of 36. The cause of the intermittent timeout is unresolved.

Started from the debug Help route and used Android controls for FAQ search, Reading, the bookshelf, About, credits, dependency filtering and expansion. Also navigated from the sidebar. The FAQ was checked in both themes. No physical device, external link launch, clipboard readback, exhaustive interaction coverage or restart verification for the privacy switches in this pass.
FAQ and credits first views were inspected at 320×568, 360×800, 384×854 and 412×915 dp. The smaller screen required scrolling the Help list. Original capture hashes are in support-runtime-sha256.txt.

### History pass

See historypass-tests.txt and historypass-runtime.txt. Debug API 28 emulator, 72 unit and 37 Android passes including French selection, history filtering and cancelled removal. Compared three discovery timestamps before and after Italian, Once in a blue moon and careful with viewed history off after a force stop. They were identical. Restored the switch. Inspected Explore before and after reveal and history management and privacy at 320×568, 360×800, 384×854 and 412×915 dp. The emulator disconnected after capture. No physical device, exhaustive private-record fixtures, destructive removal test or full route sweep. Prior translation timeout was not reproduced and remains unexplained.
Archive pass on a new API 28 emulator. 72 unit and 37 Android tests passed. Used the French record left by instrumentation to verify saved-only filtering, reset, single-record removal and empty archive navigation. The global recording guard was inspected in source only. No physical device or exhaustive route sweep.
Retention build. 72 unit and 38 Android passes, see retention-tests.txt. Isolated preferences verified 101 saved plus one passive translation and suppression with viewed recording off. API 28 emulator confirmed the saved French record remained after force-stop. The multi-page display was not exercised with a large live archive. No physical device or exhaustive route sweep.
Ledger build. 72 unit and 39 Android tests passed. An isolated 13-item Compose test exercised pagination, expansion and translated-text filtering. Captures show the saved French translation on the API 28 emulator at 320×640 dp. Linked-note navigation and physical devices remain unverified.
Note reader build. 72 unit and 40 Android tests passed, including a linked passage using isolated archive records, case-insensitive search and original view. Runtime captures show an emulator test note at 320×640 dp. The before folder includes baseline and intermediate builds. No physical-device test or exhaustive route sweep.
Templates build. 72 unit and 41 Android tests passed. API 28 at 320×640 dp. Created Orchard notes with a repeated word, reopened after force stop, checked draft, saved category change, restarted and found via pear. The automated test saved a changed note and checked the original template. Unsaved draft recovery after process death was not tested. No physical device or exhaustive route sweep.
Study pass — API 28 emulator, 320 × 640 dp. Filtering by soli isolated Solitude. Cancelling removal left four words. After rating Serendipity Hard and force-stopping, Resume 3 words opened Solitude at 2/4. See studypass-tests.txt. No physical device verification.
Route pass — API 28 emulator. 73 JVM and 41 Android tests passed. 360 foreground captures at 160 dpi with verified logical overrides. Physical screencaps are 320 × 640 with device letterboxing. Earlier capped run excluded. Italian options → offline details → Browse Italian → system Back and expired review → Android picker → cancel checked separately. No physical camera, installed catalogue expansion, exhaustive nested action checks or physical phone verification.
