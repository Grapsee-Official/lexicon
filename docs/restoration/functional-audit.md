# Android functional audit

Baseline 07ceb50e. Source findings only unless recorded in verification.md.

* LexiconUiState initializes favorites, saved words and dated personal notes with example data. LexiconPrefs has presence checks and stored values must take precedence. The four zero-progress starter decks contain real word IDs. They should be labelled as supplied content.
* Folio uses a static Serendipity variant, invisible actions, a fixed font scale, fixed-height statistic cards and labels from screenshots. The meaning detail indexing skips the first meaning while starting the examples at zero. Study list actions all route through a generic dialog.
* RootScreen uses a SaveableStateHolder per page. Its two back handlers can compete while the sidebar is open. The disabled sidebar click handler is not a user action.
* SettingsPages has toggleable semantics but painted icons. PersonalHub mixes native and painted theme cards. Search fields in GardenPages filter on change and often have an empty default submit callback.
* Real stores include LexiconPrefs, reader_library, learning, personal_profile, explore, GuildLedger and the existing catalogue and Argos stores. The checked-out offline_catalog contains only a README. Do not claim that the full dictionary is staged.
* Production keyword scan across Android Kotlin found input hints, optional template examples, reading samples, shop previews, speech examples, image sampling and engine telemetry. No TODO, FIXME, NotImplementedError, Coming soon or explicit empty onClick assignment surfaced in that scan. These checks miss indirect and conditional no-ops.
* Explore has its own discovery, editions, reading, notes and practice state. Guild includes a local world renderer and persistent journey. No character changes are intended.

## Changes and evidence boundaries

* Removed the hard-wired word profile. A selected entry supplies meanings, phonetics, origin, related words, examples, share content, bookmarks and study actions. Fixed meaning indexing. Search history and suggested lookup terms are distinct. Clearing suggestions and clearing searches are separate operations.
* A fresh state starts with empty saved IDs, favorites and notes. Stored values still win. Template favorites and language pins no longer imply user choices at first launch. Four built-in vocabulary lists are identified as starter material. Their completion comes from study records. The study menu is anchored to its own row. Results and study list searches retain their drafts.
* Reading uses the existing content and reader_library preferences. Removed a default jump into chapter ten and the initial continue-reading card for an unopened book. The cover title and reading progress are live text. No books or reader data were removed.
* Settings and profile use native headings, menus, accessibility semantics, text entry and switches. Personal history recording for language and word exploration respects the history setting and private focus. Clearing activity preserves saved content. The plan labels completed task duration as planned time. Reader, learning, language, catalog, Explore and Guild stores retain their existing schemas. No destructive migration was introduced.
* RootScreen keeps per-page state and gives the open menu priority on Back. Secondary reading, writing and translation tools open with a compact native toolbar. Explore remains a bottom destination. No edits to the Guild characters, environment or ledger.
* The one native build change quotes the SentencePiece prefix-map argument in a checkout with spaces. It does not change model selection, pack conversion, inference or storage.
* The source scan and the tests in verification.md cover different things. Full validation is still needed for large language catalogs, pack installation and interruption, speech, microphone and camera behavior, file grants, restoration of existing backups, locale coverage, very large text, every menu and every Guild room. Production strings still include inline English. No assertion of complete localization or end-to-end feature parity is made.

## Follow-up findings

* A populated Bookmarks page crashed during asynchronous list insertion. Reproduced twice through the debug route and again in the new Compose test. A first attempt to isolate the rows alone still failed. The follow-up builds the rows outside composition and waits for the initial query before displaying the collection. The test exercises the populated state, a miss, a match, opening the selected word and returning to the filtered collection.
* The expanded translation view previously duplicated the dictionary landing page. It now queries the selected entry, filters by language, language code, text or sense, carries the translation identity to its detail and restores the filter on Back.
* A template star, note options, note bookmark and saved-word favourite now have independent touch targets. Collapsing the header leaves these controls and the search fields native. Search, daily study, recall, note and bookmark checks are enumerated separately in verification.md.
* The category directory opens a text list with native controls. A category shows its available words immediately. The Home category strip keeps its original artwork. A template star saves the preference independently of opening the template. A draft with no saved text no longer implies that it was saved.

## Selected text and language tools

* The original Selected Text Companion put an introduction, an editor, two separate pickers and a long stack of commands before the result. The system navigation bar could cover the first action. RootScreen now reserves navigation and keyboard insets on focused handoffs. The editor and language direction appear first. A query uses the selected span or the whole field. A change cancels the previous lookup and discards its visible result. Exact matches and recorded translations load off the main thread. There is no generated fallback.
* LanguageWorkbench.kt measures the section names at the user's current font size and places any that would overflow in a menu. The current section stays visible. Large language lists use a searchable sheet. Short lists use an anchored menu. TranslationTools.kt keeps context, note creation, sharing, replies and clearing in a menu anchored to the editor. Word actions and the bookmark act on the specific result. Speech, copy and the full entry remain available.
* Translation Studio shows up to eight dictionary matches at a time. Each result retains its entry and translation identity. The bilingual detail groups pronunciation and copying by language. Sharing and saving both languages use the existing bilingual note formatter. DevicePassageTranslation.kt continues to use Argos and the installed language packs. The conversation direction switch changes the active speaker. Voice and text conversation reuse the existing session and go back to the other mode when it is the immediate parent.
* WritingTools.kt now separates the editable title, manuscript and undo history. Selection commands appear with a real selection. Review, export and sharing appear once the manuscript has text. Draft persistence still uses WritingDeskStore. These changes do not imply cloud sync or automatic saving.
* These editors use native type, colour, rules and accessible icons. They contain no hero illustration or pasted page image. At widths where the bottom captions cannot fit at the requested font size, the dock displays icons with full accessibility labels. Screen reader output needs a separate device check.

## Settings and navigation

* The earlier menu placed Settings below ten other actions. It also sent App permissions to Privacy and linked two labels to the same accessibility screen. RootScreen now places the scrim beside the drawer in the composable tree and hides background content from accessibility while open. NavigationDrawer uses the display insets, limits its width, scrolls and exposes the sections one at a time. Appearance and accessibility share one entry. App permissions requests the Android application details screen.
* Settings previously omitted Storage, Backup and Notifications until the user entered a search term. All three are now present in the unfiltered list. Search uses all query terms, has a clear action and keeps its filter when the user returns. Notification and history descriptions read preferences. The theme selector calls the existing explicit light, dark and follow-system paths.
* Profile, More, appearance, language, privacy and help share flexible rows. The profile displays the saved-word count, with a singular form for one word. More previously sent Learning & Practice and Explore all tools to the same feed. Learning & Practice now opens the flashcards page.
* The reading text controls share one slider and reset action and write to the existing reader preferences. The backup directory opens the existing six local export and restore flows. The reminders page keeps the scheduling, permission prompts and time picker. It shows the device's time format and uses Android app details on API 24–25. No migrations, reminder schedules, user files or personal data were changed by the source edits.
* On the next walkthrough, Offline Storage and Notebook Backup put controls against the screen edges. The revised device pages use consistent insets. Backup and temporary-file descriptions remain selectable. The offline pack manager preserves both language choices on Back and reports missing language choices, identical languages and unavailable routes. It continues to use the existing Argos catalogue and installer. Nested Settings pages now keep the same bottom tab selected as Settings.

## Study and Activity History revision

* Flashcards groups the current deck, the due queue and the deck directory into separate actions. Starter material and personal lists are browsed independently. Pinning a deck updates My Decks. The review schedule still provides access to both due and enrolled cards.
* The flashcard answer is revealed by an explicit control. Ratings use the existing recall journal and session queue. Flashcards, Progress and the Plan observe the persisted recall and plan preferences, so ratings, pins and manually logged tasks update the relevant views.
* Progress uses one period control. The chart can select a day or a five-day interval and shows its review count. The 30-day journal limit is visible in the all-time view. Mastery and streak have separate labels from review totals.
* The plan shows one selected date, real scheduled tasks and the actual planned minutes logged for that date. Upcoming dates no longer display alternating suggested tasks. The reading task resumes the most recently opened classic or imported volume and opens the library when there is no previous volume. Plan target and reminder changes still use the existing preferences.
* Activity History groups dated records and preserves the search, category and date filters when returning from a page. Filtering has an explicit reset. A translation record opens its own stored text with copy and links to an available original entry or note. Privacy controls still determine which entries appear.

## Library and language workflow revision

* Collections replaced repeating shortcut cards in filtered views with matching words, notes, expressions and custom collections. A search includes words referenced by personal collections. The browsing screen keeps its four shortcuts and opens saved Explore items through the existing route.
* Notes has direct creation, category and bookmarked filters, and a date-ordered list. Its editor puts the title, formatting and writing area before word links, attachments and collection membership. Every change still uses the existing notebook store. New notes now carry an activity timestamp. Collection membership listens to the existing shelf preferences.
* Templates can be filtered by category, search text and stars. Each star is an independent action. The template preview opens the existing draft editor. Personal note types remain available from the Notes page.
* Saved collection search and sort use the visible content. Empty collections lead to the word picker or note editor. Collection creation exposes the save action before the optional content selector. After saving a new collection, Back returns to the page that opened the form.
* Study Lists and List Detail distinguish ordered study from recall mastery. Filters and search replace the visible list, and adding words uses the existing dictionary picker. A list with no words opens the picker.
* Language Explorer uses a saved-language filter and installed translation pack filter. Profiles show the dictionary results directly. Starter translations open their recorded bilingual entry. The sample greeting uses existing text-to-speech. Download browsing lists each translation direction and its catalogued file size, with separate installed and available lists. The existing Argos engine and package store still own transfers and installation.

## Collections rollback and dark presentation

The earlier library redesign above describes a superseded landing page. Collections again has its original search, filter strip, Explore shortcut, four shelf cards, custom shelf links and Recently Added section. Its query filters shelf names and recent words or notes. Searching the contents of arbitrary personal shelves from the landing page belonged to the reverted version. Each shelf still has its own detail search.

Night mode uses the existing navigation and storage. The drawer and Settings share a theme selector. The bottom bar exposes selected tab semantics, and active search has a filled navy button with a pale blue outline. The compact icon-only mode retains accessible names. Both themes share the fit checks for collection labels and Word Builder, and setup now reserves the space occupied by system controls. The dark calendar remains horizontally scrollable at small sizes to keep the day targets large.

The dedicated night illustrations already in the app supply the globe, dictionary scenes, reading room and other compatible Explore subjects. No new raster art was made for this change. The native expedition chart, map controls and labels have dark variants. Guild landscape and story paintings preserve their original lighting.

## Earlier single-hue controls

The night theme now uses the same blue hue across the seven page families. Elevation, stroke, text brightness and selection indicators separate controls. Explicit blue roles cover Material error, inverse, menu and modal surfaces. Destructive actions still have their action labels. The separate Moonlight reader palette follows the same colors. An explicit Daylight reader override remains available.

The dark Home search, category shortcut, daily word and bottom navigation use native controls. The shared dock exposes selection semantics and the existing tab actions. The Home illustration, including its embedded title, header symbols and original colors, remains an exception. Neither the original Home files nor the Guild paintings were recolored. No global image filter was applied. Light Collections retains the restored layout.

## Midnight ink revision

The clarified reference supersedes the single-hue presentation above. The seven page families share near-black blue backgrounds with warm type. Word Detail and the daily entry flow from pronunciation into numbered definitions and a ruled list of facts. The facts use one column when font scale exceeds 1.15. Settings and the drawer retain the same theme actions, selection semantics, search and expandable groups. Selected night themes have an underline. The dock marks the active destination with a filled icon and, when captions fit, a small dot. The language pair controls keep the swap action and their stacked narrow-screen layout. No storage change or data migration was needed.

The first midnight emulator run exposed a discrepancy specific to direct debug launches. Home requested Wanderlust when the activity included a screen argument, and the daily entry shortcut requested Serendipity. Dictionary used the rotating daily selection. Removed both overrides. Home and Dictionary call the same selection function and the daily shortcut lets the ViewModel resolve today's word. This does not expand the four-entry UTC rotation in LexiconData. Other debug routes can still request a specific example entry, such as Serendipity for Word Detail.

Settings, profile, history, onboarding and More no longer select the Explore tab just because they are not in the bottom bar. The separate page dispatcher still owns their routing. Night filters for study, language and shelf detail pages use a baseline for selection. The reading-size control keeps the existing 28–46 range, accessibility semantics and reader preferences with a narrower track and round handle in the dark theme.

## Dictionary index, 28 December

The landing page now has a dedicated Compose implementation in DictionaryIndex.kt. Search, the IME action and physical Enter share the existing lookup field. The book at the left opens Categories. History opens from the right. Direct lookup and daily pronunciation use the existing ViewModel. The daily text, its full entry and its bookmark share the featured word ID. Favourites and Bookmarks use the saved ID lists. When history is empty, the heading changes to Browse words and the list comes from the dictionary.

The suggestions menu offers the words that do not fit and a separate clear action. Restoring suggestions uses the existing set. The clear action affects neither search history nor saved words. This preference remains session-scoped. Search filters have a visible summary and a reset action. Large lists keep a searchable chooser. The existing daily rotation remains limited to four entries. The short viewport omits the example preview, with examples available in the full entry.

## Daily word revision

The Dictionary preview now shows the first sense with the date, speech, bookmark and entry link. Full quotations have moved to the dedicated reading page at every size. Ordinary word detail retains its previous layout. The separate daily page preserves the meanings, word sections and passage actions, pronunciation, sharing, bookmarking, facts, translations, sources and study actions. Related terms flow to new lines. Examples now precede word origins and the supporting notes.

The date menu uses the same four-word sequence that Home and notifications use. The date is formatted from the UTC day of the entry with the system locale. The index refreshes on the next UTC day. The menu shows one cycle ending today. It describes the scheduled selections, not user activity. Choosing another date opens its word through the existing route history and uses that word’s ID for saving and related pages. No database changes or new permissions were needed.

## Remaining static states, 28 December 2026

See [the targeted follow-up](static-page-audit.md) for two empty Sources results, a Word Builder context reset, two ineffective expansion controls, split idiom catalogues, history routing and the scope of demo access in Explore. These remain open.

## Remaining static states

See [repair and retest](static-page-audit.md#repair-and-retest) for the source reference, contextual word building, shared expression catalogue, distinct search log and offline editions. The changes use existing storage keys without a database reset.

## Expression practice

IDIOM detail now offers the shared expression bookmark and compact playback controls. IDIOM_PASSAGE 0 and 1 use three choices in the selected language. Wrong answers identify the matching expression, and correct answers reveal the complementary passage. Copy and note actions remain available. These are unscored practice questions and do not change spaced review records.

## Subject index

The earlier category pages contained 60 fixed search prompts. Only seven of those headwords were in the built-in list. On the previous APK, Geography → archipelago led to an empty search. SubjectIndex now supplies 53 short English entries with phonetic transcriptions, definitions and original usage examples. The other seven retain their original IDs. Entries without recorded etymologies do not enter the daily rotation. This is a curated index and its transcriptions have not had independent editorial review.

The directory matches subjects, headwords and definitions, with a separate action for wider dictionary search. Each subject has live count, sort, query, bookmark toggle and saved-only filter. Opening a row now records a view under normal history settings, rather than a submitted search. The Recently viewed link on expanded translations now points to Activity History.

## Help, credits and activity recording

Help search now includes step text and destination names. The FAQ opens its own searchable page and keeps the article links. About used to credit PDFBox Android even though ReadingTextImport uses Android PdfRenderer. The new list comes from resolved runtime modules for each build variant. The index omits local project components, native libraries and downloaded packs. It does not certify licence compliance.

Discovery and WordGarden now check recordsViewedHistory before writing seen, phrase and built timestamps, in addition to activity and private focus settings. Existing timestamps remain intact. ExplorePractice removes the card tap action after reveal while keeping grading available. These are source findings pending targeted interaction checks.

### History management

The management index now applies the main timeline's visibility window to notes, manuscripts, translations and books. It searches bundled books by displayed title and shows the recorded section instead of a later private reading position. Forgetting a book removes both history markers while keeping its place. Search and view switches moved out of the overflow menu. The date and activity selectors adapt to available space and omit empty menus.
Translation History now checks the viewed-word preference before passive recording. Explicit saves are exempt. The archive has a labelled saved filter, record tabs, reset action and empty-state link.
The previous shared cap could discard a saved item on save 101. Recent lookups now have their own 100-record allowance. The archive shows 12 at a time and resets obsolete language-pair filters. Previously discarded items cannot be recovered by this change. Storage still uses one preferences document.
Translation History uses compact rows with direct bookmarks, selectable full text and inline actions on expansion. Manage history limits displayed translations to groups of 12 and opens linked notebook records when present. Both views still read the underlying preferences document in full.
The reader and Notes list now render the notebook toolbar’s single-line bold, italic and underline spans. Original text remains available for editing, copying and inspection. Find filters and highlights matching lines. Nested formatting and full Markdown are outside this renderer.
Templates accept words at creation. The description is the writing prompt. Drafts include both the prompt and distinct words. Creating a note leaves the template untouched. Search also checks the word list. Existing saved notes are unchanged.
Study Lists — A fixed prefix could keep later cards out of limited sessions. Fresh batches now prioritise unseen cards, then earliest due dates. Detail and review share pending card filtering. Editor search narrows removal choices and cancellation preserves membership.
Offline Pack Detail now shows local coverage with profile and installer links. File details expand for installed catalogues. Option panels keep Close above scrolling content. Camera controls precede tips. Expired scans offer fresh acquisition. Changing script invalidates the prior candidate.
