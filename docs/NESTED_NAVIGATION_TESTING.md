# Nested native navigation

The existing countryside artwork, fonts, color system and bottom navigation are retained. Child routes use the real selected word, note, study list, template, translation, collection or idiom. Back restores the originating tab, parent, query, filters and browsing controls. The original root routes remain available; no artificial child is added to purely decorative elements.

## Local verification (no CI)

- Portable compiled Swift navigation regression: `python3 scripts/test_native_navigation_logic.py`. It compiles the production model definitions and extracted navigation methods with stubs for platform services. It is a logic regression, not an iOS simulator test.
- Android screen smoke test: build and install the debug APK from `native/android` with `./gradlew installDebug`, then use an unlocked disposable emulator with seeded data and run `python3 scripts/test_android_navigation.py`. The script uses actual taps and back events, verifies visible text, and saves screenshots plus accessibility trees in both themes. It does not reset device data.
- On iOS, build and launch the app on an iPhone simulator from Xcode. Check the same paths in light and dark mode, including dynamic text sizes and small-screen widths.

## Manual device acceptance matrix

1. Home → category → word → synonym/meaning → passage → another word → back to the same section and category.
2. Collections → Favorites or Bookmarks → word → section; return to the original collection.
3. Notes → note → editor → save → reader → notes. Relaunch and check persisted title/body and bookmark.
4. Study lists → list → practice → reveal → mark learned → next word. Verify progress changes once and persists on relaunch. Check completed and empty lists.
5. Templates → template → editable draft → save → note → edit. Verify note persistence and return path.
6. Search → results → etymology/related words → passage. Back must restore search draft and all filters. Search idioms → phrase → meaning/example → note.
7. Expanded exploration → available language translation → copy or bilingual note; back to the same word.
8. More → language library → language → word translation; empty language and missing-entry paths must be truthful.
9. History → previous search/word; verify back, clear confirmation and actual recent items.
10. Change tab from a deep child; verify a clean root. Rotate or resize; confirm no cropped headings or controls beneath the dock. Check existing art in both themes.

Do not mark device acceptance complete until real app interactions have been executed and recorded. The current native changes do not imply a complete multilingual corpus or pixel-perfect visual validation.

## Native Compose interaction tests

Run `cd native/android && ./gradlew connectedDebugAndroidTest` on a disposable Android device. The test opens real Compose screens, taps nested routes, creates a note through its editor, checks the resulting model and returns through the parent chain. The tests are in-memory to avoid altering an existing user's journal. No workflow changes are required.
