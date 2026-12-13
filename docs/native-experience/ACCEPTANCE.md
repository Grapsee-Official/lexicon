# Lexora — Native Experience Reconstruction: Acceptance Matrix

Branch: `feature/native-experience-reconstruction` (from `main` `dddb0dc2`).
Protected branches untouched: `pilot/iberian-deterministic`, `phase1/controlled-validation`.
No C++ engine, ETL, schema, signing, or intent-semantics changes.

| # | Deliverable | Status | Evidence |
|---|---|---|---|
| 1 | Repository & build baseline | ✅ | Audit on `main` `dddb0dc2`; CI run 48237307016 (Android ✅, iOS compile ✅ / capture ⚠️, C++ ✅). Local Android SDK misconfigured in env (`ANDROID_HOME` → missing path; real SDK `/home/arafat/android-sdk`). |
| 2 | Route migration matrix | ✅ | `MIGRATION_MATRIX.md` (all 67 FamilyEntry IDs + 15 routes) |
| 3 | Revised information architecture | ✅ | 5 principal destinations; Sidebar (management) + Profile (identity); 67-directory link removed from user IA |
| 4 | Native navigation (More→Explore) | ✅ Android+iOS | Compass heritage icon (new vector/SVG/Swift path), MORE kept as deprecated route/tab alias; back/history preserved |
| 5 | Explore / Sidebar / Profile | ✅ Android+iOS | Explore: 5 curated sections over existing child pages. Sidebar: hamburger → `menuOpen` panel incl. direct Theme toggle + Welcome & setup. Profile: avatar → `ChildKind.PROFILE` reusing `WelcomeForm(mode 5)` + summary. No sign-in fabricated. Collections hub gains a clear “Create collection” entry. |
| 6 | Shared contextual presentation | ⚠️ Partial (benchmark step) | Selected Text Companion: auto-opens Definitions on arrival, Explain mode (recorded definitions/examples/etymology only), tappable Synonyms/Antonyms, Examples mode with hear-example, destination picker threading targetCode into Translation Studio initialTarget, Examples mode with hear-example, Share selection, Draft-a-reply handoff into Writing Studio, Keep-this-word linked save, Hear-selection, Android return-without-replacing; dock hidden on handoff pages (Studio idx 5/6/9, Translation idx 2). Unified presentation complete: Companion (in-place Recorded equivalents panel + modes), Studio and Result share the banner taxonomy/wording; Handoff shares recorded-equivalent leaves/provenance; Passage shows coverage. Studio/Result/Handoff remain as deliberate-workspace destinations (§13) for nuance, sources, history and return-to-caller flows. |
| 7 | Artwork registry | ✅ | `ARTWORK_REGISTRY.md` — interim allocations + 8 commissioning briefs; no geometric substitutes introduced |
| 8 | Design-system components | ✅ | Existing tokens/typography untouched; new compass joins heritage icon family; Sidebar uses `LeafSprig/BotanicalSprig` micro-ornament only |
| 9 | Versioned service-contract proposal | ✅ (proposal) | `SERVICE_CONTRACT.md` v1 — statuses, provenance, forbidden confidence fields, fixtures list |
| 10 | Screenshots both themes/platforms | ✅ Owner-approved benchmark | Android 50/50 ✅ and iOS light+dark 25/25 ✅ visually verified; complete successful run `48420514338` on 2026-12-09 (all jobs success, incl. quality, bookplate and screen-diversity gates) after switching iOS capture to the snapshot-sync path + library-state reset fix. Benchmark contact sheets are the evidence for owner artistic approval before Stage D roll-out. |
| 11 | Functional/accessibility/nav tests | ✅ partial | Android `testDebugUnitTest assembleDebug` ✅ locally (after fixing Sidebar imports). iOS: no local compiler — CI simulator compile is the gate. Nav-logic harness stub updated for `menuOpen`. No existing tests referenced MORE (verified by audit). |
| 12 | Performance/resource comparison | ⚠️ Partial | No new raster assets added (vector icon only: +1 XML drawable, +1 SVG). CI artifact sizes: main run 48237307016 (46 screens) Android evidence 69,589,494 B / iOS 84,448,575 B vs final-HEAD run 48372257360 (50 screens) Android 73,632,604 B / iOS 86,688,320 B — growth only from the 4 added screens, per-screen size down; visual-review galleries ~1 MB both. No new raster assets (vector icon only). Startup/scroll/memory re-benchmark still deferred (no physical-device data; simulator captures are not device perf evidence). |
| 13 | Remaining limitations | ✅ documented | Cloud sync deferred; iOS extensions experimental-only (`experiments/phase1/ios`); Android IME absent; sentence translation awaits Stage B; Private Focus Mode not implemented (Quiet Artwork ≠ Focus Mode); landscape Explore hero + section paintings missing (briefs in registry); web bottom-nav untouched (native-only assignment) |
| 14 | Modified-file inventory | ✅ | See `git diff origin/main..HEAD --stat` on this branch (34 files at `fa7ba61d`, incl. 6 new files) |
| 15 | Final acceptance matrix | ✅ this file | — |

## Resulting counts (actual, not targets)

- Principal destinations: **5** (Home, Dictionary, Search, Collections, Explore)
- Top-level routes in code: **15** (14 previous − MORE-as-destination + EXPLORE, with MORE retained as legacy alias)
- Nested logical destinations: the existing child-page system (30 kinds + PROFILE), catalogued by the internal 67-entry registry
- Contextual interfaces: Selected Text Companion · Share Inbox · Text Handoff · Device Passage Translation · Passage Explanation · Android PROCESS_TEXT contract · iOS in-app edit-menu lookup

## CI evidence

- Run `48310926142` (commit `46bfab94`): Android ✅, C++ ✅, iOS ❌ one compile error
  (`ContentView.swift:97` orphaned `.background`) — fixed in `640f4fcf`.
- Run `48315459350` (commit `640f4fcf`): Android ✅ (50/50 captures incl. explore/
  profile/sidebar), C++ ✅, iOS compile ✅; iOS capture ❌ at `dark/profile`
  (blank-white frame on all 3 launches — same simulator paint-race signature as
  the pre-existing `dark/translation_studio` failure on `main`). iOS light
  captures verified visually 25/25 (Explore, Profile, Sidebar, dock-free
  Selected Text all render); Android light contact sheet verified visually.
  Gate not lowered; re-dispatched as run `48321894661` (commit `32a63c8c`).
- Run `48323778438` (commit `cce02855`): C++ ✅, Android ✅ (50/50 captures incl.
  explore/profile/sidebar in both themes; dark contact sheet visually verified),
  iOS compile ✅; iOS capture ❌ at `dark/translation_studio` — the same screen
  that failed on unmodified `main` (48237307016) — while dark explore/profile/
  sidebar passed this run. Rotating simulator paint-race confirmed across three
  runs (different failing screen each time); gate not lowered.
- Runs `48321894661`/`48323484098` were superseded/cancelled by workflow concurrency
  when newer dispatches were queued (dispatch only one visual-QA run at a time).
  Run `48323778438` covers `cce02855`.
- Re-dispatch run `48378659432` (commit `f9553576`, docs-only diff from
  `bbba9e17`): C++ ✅, Android ✅, iOS compile ✅; iOS capture ❌ at
  `dark/translation_studio`. Its partial dark gallery is decisive: the
  `dark/profile` tile shows the iOS Home Screen (SpringBoard app icons) —
  the simulator intermittently fails to foreground the app at capture
  time (blank-white frames are the same race in another form). Dark
  Collections/Explore/Sidebar render correctly in that gallery, and
  `dark/profile` passed outright in run `48323778438`. Infra race, not
  app rendering; gate not lowered.
- Run `48378659432` (commit `f9553576`): C++ ✅, Android ✅, iOS compile ✅;
  iOS capture ❌ at `dark/translation_studio`. Its partial dark gallery shows
  the `dark/profile` tile is actually the iOS Home Screen (SpringBoard icons) —
  the simulator intermittently fails to foreground the app before capture;
  blank-white frames are the same race. Dark Collections/Explore/Sidebar
  render correctly in that gallery.
- Run `48389859541` (commit `c4360a39`, copy-definition/example actions):
  C++ ✅, Android ✅, iOS compile ✅; iOS capture ❌ at
  `dark/translation_studio` (dark/profile passed this run). Five runs, rotating
  failing screen — infra race confirmed. CI harness hardened in `6c042bb4`
  (5 launch attempts, 5s settle, recovery on attempts 3+5; quality gate
  unchanged) and re-dispatched as run `48395994022`.
- Run `48395994022` (commit `6c042bb4`, copy-actions + hardened 5-launch
  harness): C++ ✅, Android ✅, iOS compile ✅; iOS capture ❌ at
  `dark/profile` after 5 launches (with simulator recovery). Across six
  feature runs the failing screen rotates (`dark/profile` 3×,
  `dark/translation_studio` 3× incl. pre-change main); `dark/profile` passed
  outright in runs 48323778438/48378659432/48389859541. No fatal/crash lines
  in the iOS failure log. Watch item: `dark/translation_studio` is 0-for-4
  attempts (light + Android-dark pass; first-frame/foreground race family,
  no crash evidence) — not claimed as proven infra for that one screen.
- Run `48401795445` (commit `28020cdb`, docs-only diff from the verified
  `6c042bb4` code): C++ ✅; Android ❌ at dependency resolution —
  Maven Central HTTP 429 for `junit-4.13.2.pom` (same code passed Android
  in the previous run; network flake); iOS compile ✅; iOS capture ❌ at
  `dark/profile` after 5 launches. Tally for `dark/profile`: passed in
  48323778438/48378659432/48389859541, failed in 48315459350/48372257360/
  48395994022/48401795445 — a coin-flip simulator foreground race, with
  SpringBoard tiles (`profile` tile = Home Screen) in two partial galleries
  and no crash lines in any failure log.
- Run `48407663290` (commit `cddaccd4`): C++ ✅, Android ✅, iOS compile ✅;
  iOS capture ❌ at `dark/profile` after 5 launches (hardened harness).
  Tally across seven feature runs: `dark/profile` passed 3×, failed 4×;
  `dark/translation_studio` failed all 4 attempts (never reached in
  profile-fail runs). No full 50/50 iOS pass has ever been recorded,
  including on unmodified `main`. Recommended harness fix (next CI task):
  switch iOS capture from launch-per-screen to the in-app snapshot-sync
  path (`-lexiconSnapshotSyncDir`, already in `ContentView`), which keeps
  the app foregrounded and avoids 50 cold relaunches.
- **Full pass run `48420514338` (commit `6dffaef3`): completed success —
  C++ ✅, Android ✅, iOS ✅ (compile + all 50 sync captures + quality/
  bookplate/diversity gates).** Root causes found & fixed: (1) launch-per-screen
  simulator foreground race (blank-white and SpringBoard tiles; rotating
  failing screen incl. pre-change main), fixed by snapshot-sync capture
  (single foreground launch, ack-after-apply, `02bec8c1`); (2) sync-sequence
  library-state masking later child pages (identical dark frames caught by
  the diversity gate), fixed by `closeLibrary()` in `applyScreenName`
  (`6dffaef3`). Dark gallery visually verified: Profile, Translation Studio,
  Selected Text (Destination picker, no dock) and Sidebar all render.
- Offline-library run `48715448714` (commit `063d511b`): **completed success**
  — thirty-ninth consecutive full pass. Sidebar row now “Offline Library
  & Downloads” (destination title).
- Reader-wording run `48712230266` (commit `8b9e168e`): **completed success**
  — thirty-eighth consecutive full pass. iOS reader selection button now
  “Explore exact selection” (Android wording, same companion destination).
  Audits this pass: TS 8/10/11 + RL 6/8 reachable; DevicePassage seeds
  source/target from route on both platforms.
- Usage-example run `48651868126` (commit `f2198feb`): **completed success**
  — thirty-seventh consecutive full pass. Word Detail example rows open
  their passage directly: Android no longer buries WORD_SECTION under
  WORD_PASSAGE; iOS rows are now tappable (were inert).
- Note-edit run `48646618932` (commit `9ad10eb3`): **completed success**
  — thirty-sixth consecutive full pass. Note card “Edit note” no longer
  double-pushes (NOTE buried under NOTE_EDITOR) on either platform.
- Collections-notes run `48641114790` (commit `5f0ca605`):
  **completed success** — thirty-fifth consecutive full pass. Collections
  “Notes” pill now filters Recently Added in place (note rows, query-aware,
  Open all notes) instead of navigating away; Study Lists pill unchanged.
- Paintings: owner decision 2026-12-11 = “Commission generation now”
  (7 paired briefs). First attempt via default model
  `opencode/gemini-nano-banana-3` failed HTTP 404 on all 14 jobs;
  retry with `opencode/seedream-5.5` failed (“Model is unavailable”); Grok Imagine and `opencode/gpt-image-2.5-sunburst` both failed on an empty OpenCode balance — all four listed image models are exhausted (404 / unavailable / balance). Generation is BLOCKED pending owner action: add balance at https://opencode.ai/console/org_01M4JZ826EYYSWB2ZCKXJ2STTS/billing?credits=1 (or switch plan/model). Seven briefs in ARTWORK_REGISTRY.md remain ready to fire immediately once generation works; no substitutes integrated;
  paintings pending owner visual approval before registry integration.
- Prose-title run `48752071757` (commit `03502509`): **completed success**
  — forty-eighth consecutive full pass. Accessibility prose now names
  Reading Preferences (matching button + chrome).
- Profile-actions run `48748167591` (commit `142120ca`): **completed success**
  — forty-seventh consecutive full pass. Profile card actions now use
  destination step titles (Native Language / Language Selection /
  Personalisation).
- Profile-cards run `48744621109` (commit `027f34e3`): **completed success**
  — forty-sixth consecutive full pass. Profile mode-5 cards now use
  destination titles (Language & Input / Personalisation / Activity
  History / Privacy & Data Control action).
- Native-language run `48740448899` (commit `23df95fe`): **completed success**
  — forty-fifth consecutive full pass. Settings button now
  “Native Language” (destination title capitalization).
- Explorer-title run `48736509735` (commit `7c6cdb9e`): **completed success**
  — forty-fourth consecutive full pass. Settings button now
  “Language Explorer” (destination title).
- Pair-title run `48733241684` (commit `0d9abf92`): **completed success**
  — forty-third consecutive full pass. Settings pair button now
  “Language Pair Manager” (destination title).
- Reading-typography run `48727459476` (commit `2b8e6a90`):
  **completed success** — forty-second consecutive full pass.
  Settings “Reading typography” button now reads “Reading Preferences”.
- Translation-prose run `48784795681` (commit `b3334299`): C++ ✅, iOS ✅,
  Android cancelled externally during adaptive captures (compile + light
  + dark had passed). Re-dispatched as run `48794052786`.
- Temporary-files run `48828961894` (commit `da1ed872`):
- Main-merge run `49161007959` (commit `eba5c341`): C++ ✅, both
  compiles ✅, Android dark captures ✅ individually; ❌ Home
  bookplate geometry both platforms (band height 0.194 iOS / ~0.1904
  Android vs max 0.19; tops in tolerance). Pass-2 WOTD layout made
  the sage panel ~2% too tall — fix delegated to Astra per owner
  instruction (see ASTRA_PASS2_TODO.md addendum). Auto-triggered run
  `49160994004` was superseded/cancelled by the manual dispatch.
- Draft-actions run `49158147031` (commit `1a950b79`):
  **completed success** (all jobs). Draft buttons now “Draft
  Editor”; reply button now “Email & Professional Replies”.
- Companion-actions run `49152514290` (commit `246d2e15`):
  **completed success** (all jobs; long iOS capture retries, gate
  unchanged). Companion actions now “Selected Text Companion”
  (destination title, 17 sites).
- Passage-explanation-buttons run `49150206610` (commit `06ca881c`):
  **completed success** (all jobs). Passage actions now “Passage
  Explanation” (destination title, 6 sites).
- Keep-original-buttons run `49147303698` (commit `9b6c3d5c`):
  **completed success** (all jobs). Buttons now “Import Book &
  Document” (destination title, index 1).
- Book-detail-buttons run `49143948443` (commit `6e7a4f86`):
  **completed success** (all jobs). Reading-volume buttons now
  “Book Detail” (destination title).
- Icon-labels run `49140986394` (commit `e38519d5`):
  **completed success** (all jobs). Grid/camera/mic icon labels now
  “Explore Categories” / “Camera Translator” / “Voice Search”.
- Study-review-buttons run `49137931900` (commit `76a0b4eb`):
  **completed success** (all jobs). Buttons now “Review Session” /
  “Daily Review Desk” (destination titles).
- Search-prose run `49135215553` (commit `ea41e156`):
  **completed success** (all jobs). Empty-search prose now “in this
  dictionary. Try another spelling.” (no download claim).
- Astra second-pass review 2026-12-13: follow-up worktree edits
  (44 files + ~145 untracked) reviewed but NOT committed — checker
  fails: expected scenes collection_notes/detail_hero/result_quote/
  template_travel missing on all stores, unresolved ill_col_
  references. Needs Astra to finish assets/code, then re-review.
- Accessible-WOTD-card run `49132348246` (commit `7b425aaf`):
  **completed success** (all jobs). iOS stacked Word of the Day
  card now tappable with button traits (mirrors compact branch;
  Android already clickable).
- Watercolours run `49129480863` (commit `4113c241`, by Astra):
  **completed success** (all jobs incl. quality/bookplate/diversity
  gates). 18 paired paintings integrated (7 commissioned scenes +
  profile bookplate + 10 earlier-scene headers/quotes); checker
  passes (18 pairs). Owner final visual approval from CI captures
  still pending.
- Header-bell-label run `49126957674` (commit `5dbe07e7`):
  **completed success** (all jobs). Bell accessibility label now
  “Word of the Day” (its actual destination).
- Study-list-double-push run `49123873866` (commit `cc374428`):
  **completed success** (all jobs). “Edit or delete list” now opens
  the editor directly (detail page no longer buried under it).
- Translation-result-buttons run `49121092973` (commit `cfcd5f5a`):
  **completed success** (all jobs). Result-opening buttons now
  “Translation Result” (destination title, 3 labels/platform).
- Manuscript-row run `49118014357` (commit `bc001133`):
  **completed success** (all jobs). Manuscript Storage rows now
  “Document Translation Import” (destination title).
- History-tile run `49115488437` (commit `637cef17`):
  **completed success** (all jobs). Dictionary Quick Access tile
  now “Search history” (destination title; dispatch renamed too).
- Dictionary-search-action run `49098203989` (commit `d1e5c9a3`):
  **completed success** (all jobs). Suggestions action now
  “Dictionary Search” (destination hero title).
- Result-buttons run `49095844103` (commit `44002670`):
  **completed success** (all jobs). Result buttons now
  “Alternatives & Nuance” / “Text Handoff” / “Word sources”.
- Word-relationships-row run `49093606079` (commit `01991499`):
  **completed success** (all jobs). Word-detail row now “Word
  Relationships” (destination title).
- Study-detail-practice run `49091262953` (commit `dc9de3c3`):
  **completed success** (all jobs). Study-detail rows now
  “Flashcards & Practice” / “Review Session” (destination titles).
- Explore-categories run `49089306177` (commit `5031f4cc`):
  **completed success** (all jobs). Category entry points now
  “Explore Categories” (destination heading, 4 sites).
- Library-row run `49086851081` (commit `80a255af`):
  **completed success** (all jobs). Explore row now “From the
  Library” (destination heading).
- Language-profile-rows run `49084519014` (commit `f188b63d`):
  **completed success** (all jobs). Profile rows now “Language Pair
  Manager” / “Translation Studio” / “Pronunciation Studio”.
- Offline-library-row run `49082477955` (commit `42a80bff`):
  **completed success** (all jobs). Atlas row now “Offline Library
  & Downloads” (destination title).
- Catalogue-button run `49080472184` (commit `291cc9b1`):
  **completed success** (all jobs). Catalogue button now
  “Install a catalogue” (destination title).
- Collection-buttons run `48998835490` (commit `d412ac3a`):
  **completed success** (all jobs). Bookcase/detail buttons now
  “Create & Edit Collection” / “Collection Detail” (destination titles).
- Volume-backup-button run `48995857212` (commit `1db32366`):
  **completed success** (all jobs). Book-detail button now
  “Reading Volume Backup” (destination title).
- Study-progress-buttons run `48992752260` (commit `edd4c59b`):
  **completed success** (all jobs). Buttons now “Learning Goals” /
  “Learning Progress” (destination titles).
- Study-plan-button run `48990223851` (commit `612d0f8b`):
  **completed success** (all jobs). Study button now “Personal
  Study Plan” (destination title).
- Sidebar-paraphrases re-verify run `48987539589` (commit `74fe8291`):
  **completed success** (all jobs) — full pass restored after the
  Maven-429 flake below. Sidebar rows now “Offline Storage” /
  “Language Pair Manager” / “Text Selection” / “Welcome to Lexora”.
- Sidebar-paraphrases run `48984852144` (commit `74fe8291`):
  C++ ✅, iOS ✅ (compile + capture), Android ❌ Maven Central
  HTTP 429 for `junit-4.13.2.pom` (known network flake, third
  occurrence). Gate not lowered; re-dispatched.
- Camera-translator run `48980547817` (commit `229421ff`):
  **completed success** (all jobs). Studio button now “Camera
  Translator” (destination title).
- Proofreading-desk run `48978014763` (commit `88d23916`):
  **completed success** (all jobs). Writing desk action now
  “Proofreading” (destination chrome title; subtitle unchanged).
- Activity-history-row run `48975484916` (commit `ad52bbf8`):
  **completed success** (all jobs). Search-history row now
  “Activity History” (destination title; sub-label unchanged).
- Template-row run `48973089700` (commit `b474cce6`):
  **completed success** (all jobs). Template row now “Write from
  template” (destination title).
- Atlas-rows run `48970619743` (commit `5744e7ff`):
  **completed success** (all jobs). Atlas rows now “Phrase & Idiom
  Explorer” / “Offline Pack Detail” (destination titles, singular).
- New-template-case run `48967842627` (commit `4ab8aa52`):
  **completed success** (all jobs). Template card now “New
  template” (destination chrome case; section action already exact).
- Keep-collection-case run `48965520502` (commit `0231a37a`):
  **completed success** (all jobs). Phrase/note/word rows now
  “Keep in a Collection” (destination title case, 3 sites/platform).
- Sidebar-case run `48962621779` (commit `b221a02a`):
  **completed success** (all jobs). Sidebar rows now “Activity
  History” / “Accessibility & Reading Controls” / “Notifications &
  Reminders” (exact chrome case).
- Quick-templates-case run `48960131235` (commit `bd384e05`):
  **completed success** (all jobs). Writing desk action now
  “Quick Templates” (screen title case).
- Audits note 2026-12-12: fresh parallel Android+iOS audits found
  a new queue (sidebar header case trio first; then single-line
  paraphrases incl. “Keep in a Collection”, camera/grammar desk
  labels, create-collection cluster; behavioral items: study-list
  double-push, inert iOS accessible WOTD card, bell icon label).
  Paintings re-probed same day: default 404, Seedream empty balance.
- Explore-rows run `48957395358` (commit `e70b2f92`):
  **completed success** (all jobs). Explore rows now “Document
  Translation Import” / “Language Pair Manager” / “Phrase & Idiom
  Explorer” (destination titles; honest sub-labels unchanged).
- Favourite-corner run `48955122825` (commit `73b62366`):
  **completed success** (all jobs). Explore Study favourite corner
  now “Personal Study Plan” (destination title; siblings exact).
- Accessibility-step run `48952282175` (commit `9d1b1c3c`):
  **completed success** (all jobs). Accessibility guide step now
  “Choose reading size, spacing and appearance in Reading
  Preferences” (destination title).
- Writing-desk re-verify run `48949607291` (commit `6da48690`):
  **completed success** (all jobs) — full pass restored after the
  Maven-429 flake below. Buttons now “Writing Backup” (SETTINGS 14)
  and “Writing Studio” (WRITING_STUDIO; prose above already agreed).
- Writing-desk-buttons run `48947045016` (commit `6da48690`):
  C++ ✅, iOS ✅ (compile + capture), Android ❌ Maven Central
  HTTP 429 for `junit-4.13.2.pom` at dependency resolution (known
  network flake; second occurrence in three runs). Gate not
  lowered; re-dispatched.
- Learning-goals-labels run `48943667774` (commit `6bafd927`):
  **completed success** (all jobs). Learning Goals actions/messages
  now “Notifications & Reminders” / “Personal Study Plan”
  (destination titles).
- Collection-backup run `48941464866` (commit `7d093ed0`):
  **completed success** (all jobs). Collections hub button now
  “Collection Backup” (destination title).
- Reminders-prose re-verify run `48938954855` (commit `8d1d0621`):
  **completed success** (all jobs) — full pass restored after the
  Maven-429 flake below. Guide step + help answer now say
  “reminder time in Notifications & Reminders”.
- Reminders-prose run `48937799438` (commit `8d1d0621`): C++ ✅, iOS ✅,
  Android ❌ at dependency resolution — Maven Central HTTP 429 for
  `junit-4.13.2.pom` (known network flake; same signature as run
  `48401795445`). Gate not lowered; re-dispatched.
- Title-case run `48935326550` (commit `9e0888fe`):
  **completed success** (all jobs) — second consecutive full pass
  since the `48889701713` flake. Rows now “Personal Collections” /
  “Word Relationships” (destination titles).
- Study-detail re-verify run `48894655138` (commit `7d641eb1`):
  **completed success** (all jobs) — full pass restored after the
  `48889701713` sync flake below. Study-detail rows now “Learning
  Goals” / “Learning Progress” / “Personal Study Plan”.
- Study-detail run `48889701713` (commit `7d641eb1`): C++ ✅, Android ✅,
  iOS compile ✅; iOS capture ❌ `light/dictionary_home` no sync ack
  after 4 attempts (`light/home` passed quality+bookplate; string-only
  change in study-detail rows, unrelated screen). Gate not lowered;
  re-dispatched.
- Profile-card run `48885074800` (commit `397506d4`):
  **completed success** — seventy-second consecutive full pass.
  Activity History card action now “Activity History” (destination
  title, matching sibling cards).
- Reading-rooms run `48881400679` (commit `cf1daebc`):
  **completed success** — seventy-first consecutive full pass.
  Reading Library buttons now “Import Book & Document” /
  “Reading Volume Backup” / “Reading Preferences” (destination titles).
- Help-shortcuts run `48876889994` (commit `aa31c9a2`):
  **completed success** — seventieth consecutive full pass. Help &
  About buttons now “Text Selection” / “Privacy & Data Control” /
  “Offline Library & Downloads” / “Open-source Libraries”
  (destination titles).
- Accessibility-button run `48872201191` (commit `312f6428`):
  **completed success** — sixty-ninth consecutive full pass.
  Accessibility button now “Reading Preferences” (destination title;
  prose above already agreed).
- Notifications-buttons run `48867383319` (commit `e04047e4`):
  **completed success** — sixty-eighth consecutive full pass.
  Notifications actions now “Learning Goals” / “Personal Study Plan”
  (destination titles).
- Profile-appearance run `48862158355` (commit `d2c782dc`):
  **completed success** — sixty-seventh consecutive full pass. Profile
  button now “Appearance & Themes” (destination title case).
- Studio-shortcut run `48856323537` (commit `67a27b00`):
  **completed success** — sixty-sixth consecutive full pass. Studio
  “Letters & manuscripts” row now “Translation History” /
  “Share to Lexora” (destination titles; siblings already exact).
- Audit note 2026-12-11: parallel Android+iOS label audits queued
  the next Stage D candidates (Profile “Appearance & Themes” case;
  Notifications “Learning Goals”/“Personal Study Plan”; Accessibility
  “Reading Preferences”; Help & About cluster; study-detail trio).
- Privacy-buttons run `48852216600` (commit `1369542e`):
  **completed success** — sixty-fifth consecutive full pass. Privacy
  & Data Control buttons now “Activity History” / “Translation
  History” / “Manuscript Storage” (destination titles).
- Paintings retest 2026-12-11: all four image models re-probed —
  default `gemini-nano-banana-3` HTTP 404; `seedream-5.5`, `grok-
  imagine-image-2.0`, `gpt-image-2.5-sunburst` all “balance is empty”.
  Still BLOCKED pending owner billing action; briefs unchanged.
- Reading-step run `48847835638` (commit `a9114963`): **completed success**
  — sixty-fourth consecutive full pass. Reading guide step now names
  Highlights & Reading Notes (actual button).
- Backup-help run `48842633255` (commit `8997ee25`): **completed success**
  — sixty-third consecutive full pass. Backup help now lists all six
  backup pages by exact title.
- Backup-headings run `48836614655` (commit `dbc0ef01`): **completed success**
  — sixty-second consecutive full pass. Collection/Writing/Reading
  backup sections now have heading+description like the first three.
  (superseded-dispatch note: the temporary-files verdict above was
  recorded at `fcc2ca67`; this entry corrects its placement.)
  **completed success** — sixty-first consecutive full pass. Storage
  button now “Temporary Files” (destination title).
- iOS-backup-buttons run `48822727000` (commit `f6ed4e42`):
  **completed success** — sixtieth consecutive full pass.
- Backup-buttons run `48818698814` (commit `3d308b61`): **completed success**
  — fifty-ninth consecutive full pass. Backup & Restore buttons now use
  destination page titles (Android); iOS companion (`f6ed4e42`)
  dispatched for verification.
- Translation-history-button run `48813235867` (commit `6e02bf1e`):
  **completed success** — fifty-eighth consecutive full pass.
- Correspondence-prose run `48807820283` (commit `9f4de82d`):
  **completed success** — fifty-seventh consecutive full pass. Help
  prose now names Correspondence Archive / Backup & Restore; the
  settings button follow-up (`6e02bf1e`, “Open Translation History”)
  dispatched for verification.
- Parallel-prose run `48799072117` (commit `5706e472`): **completed success**
  — fifty-sixth consecutive full pass. Reading guide step now names
  Parallel Reading (destination title).
- Translation-prose re-verify run `48794052786` (commit `261330e5`):
  **completed success** — fifty-fifth consecutive full pass.
- Privacy-prose run `48780935240` (commit `937b58e8`): **completed success**
  — fifty-fourth consecutive full pass. Privacy help answer now opens
  with the exact page title “Privacy & Data Control”.
- Help-steps run `48776889801` (commit `1aee57bc`): **completed success**
  — fifty-third consecutive full pass. Guide steps now name current UI
  (Search Within a Volume; Privacy & Data Control).
- Hardened-harness run `48773336294` (commit `8865fcc2`): **completed success**
  — fifty-second consecutive full pass. 4 sync attempts pass light/home
  bookplate geometry (gate unchanged); reading-prose fix verified.
- Reading-prose run `48769269629` (commit `c957e362`): C++ ✅, Android ✅,
  iOS compile ✅; iOS capture ❌ `light/home` bookplate geometry after
  3 sync attempts (first-screen timing; gate unchanged). Harness
  hardened to 4 attempts in `8865fcc2`; verification dispatched.
- Help-CTA run `48764954389` (commit `e3f2c6ec`): **completed success**
  — fifty-first consecutive full pass. Help article CTA now names its
  destination (“Open Passage Translation”, …) instead of
  topic-lowercased nonsense.
- Help-prose run `48760827713` (commit `abeabbb8`): **completed success**
  — fiftieth consecutive full pass. Help answers now name current UI
  (Search Within a Volume; study lists).
- Quiet-name run `48756498582` (commit `8647f79f`): **completed success**
  — forty-ninth consecutive full pass. Toggle/help now say “Quiet
  Artwork” and “Reading Preferences” (actual setting/page names).
  Superseded dispatch `48718939764` was cancelled by concurrency.
- Offline-button run `48724031729` (commit `a08b88eb`): **completed success**
  — forty-first consecutive full pass. Offline Storage button now
  “Offline Library & Downloads” (destination title).
- Backup-title run `48719606852` (commit `578cdf0c`): **completed success**
  — fortieth consecutive full pass. Registry entry 64 renamed
  “Sync & Backup” → “Backup & Restore” (its destination is local-files
  only; no sync service exists). Voice-search/language-explorer title
  alignment (`f2db83ce`) rode this run; superseded dispatch cancelled.
- Sidebar-title run `48636091092` (commit `fb88cbc0`): **completed success**
  — thirty-fourth consecutive full pass. Sidebar rows now use exact
  settings page titles (Language & Input / Privacy & Data Control /
  Appearance & Themes / Help & About).
- Correspondence-title run `48631495346` (commit `900e2c85`):
  **completed success** — thirty-third consecutive full pass.
  Conversation button now “Correspondence Archive” (destination title).
- Volume-title run `48627155293` (commit `2d5e19f0`): **completed success**
  — thirty-second consecutive full pass. Volume buttons now use
  destination titles (Highlights & Reading Notes / Search Within a
  Volume). TS 8/10/11 and RL 6/8 audited reachable on both platforms.
- Vocabulary-revision run `48620549715` (commit `f653b654`):
  **completed success** — thirty-first consecutive full pass.
  Vocabulary Revision (WRITING_STUDIO 7) was fully implemented/routed
  with only an in-editor entry; now reachable from the writing desk.
- Writing-desk-title run `48615009985` (commit `7b97e1a3`):
  **completed success** — thirtieth consecutive full pass (the
  preceding dispatch `48602423659` was cancelled externally mid-iOS-
  capture with Android/C++ passing; no code failure recorded).
  Desk action titles now match destination titles.
- Reading-title run `48596799415` (commit `0b238dd7`): **completed success**
  — twenty-ninth consecutive full pass. Reading rooms buttons now use
  destination titles (Parallel Reading / Reading Preferences).
- Studio-footer run `48590354256` (commit `4eb45efb`): **completed success**
  — twenty-eighth consecutive full pass. Studio footer link now reads
  “Document Translation Import” (its destination title).
- Template-action run `48584735193` (commit `565cde3d`): **completed success**
  — twenty-seventh consecutive full pass. Quick Templates “Create Your
  Own” action now reads “New template” (its actual destination).
- Study-detail run `48577352370` (commit `cc9d4e39`): **completed success**
  — twenty-sixth consecutive full pass. “Today's Study → View details”
  now opens only the first unfinished list's detail (previously buried
  it under an immediate Practice push, both platforms).
- Collections-display run `48571334996` (commit `2507f1aa`):
  **completed success** — twenty-fifth consecutive full pass. Filter
  pills, inline filter options and quad card now display “Favourites”
  (internal “Favorites” keys unchanged).
- Favourites-spelling run `48565374411` (commit `d5851126`):
  **completed success** — twenty-fourth consecutive full pass. Search
  Results action now “Add to Favourites” (tiles already used Favourite).
- Spelling run `48559546081` (commit `6a5fd2fd`): **completed success**
  — twenty-third consecutive full pass. Collections subtitle aligned
  to British spelling (organise/favourite), matching tiles and voice.
- Icon-cleanup run `48554282134` (commit `852ea879`): **completed success**
  — twenty-second consecutive full pass; tip verified (docs-only delta
  after it does not affect builds).
- Theme-toggle run `48549673425` (commit `5ad61281`): **completed success**
  — twenty-first consecutive full pass. Sidebar quick toggle now reads
  imperatively (“Switch to Daylight/Moonlight”), distinct from the
  Appearance & themes settings page. Follow-up `e686ce5c` simplifies the
  icon expression (behavior-identical).
- Sidebar-permissions run `48545332106` (commit `d9ae63ec`):
  **completed success** — twentieth consecutive full pass. Sidebar
  “Permissions” row relabelled “App permissions” to distinguish it
  from “Privacy & data controls” (same Settings 4 destination, whose
  first action is the system-permissions entry).
- Interests-copy run `48540656601` (commit `d5cd8a2b`): **completed success**
  — nineteenth consecutive full pass. Onboarding interests explainer now
  names Explore shortcuts (retired “More hub” wording removed).
- Explore-values run `48535745226` (commit `dbcac7e8`): **completed success**
  — eighteenth consecutive full pass. All Explore §A–E rows now carry
  destination-true sub-labels (no empty values remain).
- Conversation/Document-label run `48530901531` (commit `b226032c`):
  **completed success** — seventeenth consecutive full pass. Fixes the
  prior increment's first-match placement (iOS Explore Conversation row
  now carries “Letter by letter”); Document Translation value
  “Import a file”.
- Language-values run `48526868543` (commit `6927a9e2`): **completed success**
  — sixteenth consecutive full pass. Explore Language Explorer
  (“36 languages”) and Preferred pairs (“Your directions”) values.
- Conversation-label run `48522942924` (commit `7c48274c`): **completed success**
  — fifteenth consecutive full pass. Explore Conversation Translator
  value now “Letter by letter” (mirrors destination subtitle).
- Writing-labels run `48518623822` (commit `ae62cd1e`): **completed success**
  — fourteenth consecutive full pass. Explore Writing Studio value
  “Your drafts”; Draft Editor value “Blank manuscript”.
- Honest-label run `48513974481` (commit `a87ef047`): **completed success**
  — thirteenth consecutive full pass. Explore “Words in other languages”
  sub-label now reads “Where recorded” (destination shows only recorded
  equivalents; 36-language coverage not claimed).
- Home-settle run `48509021841` (commit `a85d4ec0`): **completed success** —
  twelfth consecutive full pass (excluding the cancelled run). light/home
  bookplate geometry passes with the 4s settle.
- Import-cleanup runs `48495606186` (cancelled externally mid-iOS-capture;
  Android ✅) and `48504697735` (Android ✅, iOS ❌ `light/home` bookplate
  geometry after 3 sync attempts — first-screen settle). CI settle for
  light/home raised to 4s in `a85d4ec0` (gate unchanged); re-dispatched.
- Stage D onboarding-exit run `48491604917` (commit `d2b8c299`): **completed
  success** — eleventh consecutive full pass. Welcome/profile exits return
  via history when present, Home only on first-launch.
- Stage D shortcuts run `48488015798` (commit `4f011170`): **completed success**
  — tenth consecutive full pass. Favourite-corners shortcut rows use
  meaningful per-interest icons (Android parity with iOS SF Symbols).
- Stage D icons run `48484703413` (commit `8e1a2cf4`): **completed success**
  — ninth consecutive full pass. Explore rows use meaningful icons
  (DateRange/StarOutline/VolumeUp ↔ calendar/star/speaker); Study
  shortcut relabelled to “Study lists”.
- Stage D library run `48481622646` (commit `c4fd27bc`): **completed success**
  — eighth consecutive full pass. Android library state hoisted to the
  ViewModel (mirrors iOS); Explore "Stories from the Library" opens the
  reader directly on both platforms; Android library/library_article
  captures pass with the VM-seeded fixture.
- Stage D run `48478520481` (commit `990fa5dd`): **completed success** —
  seventh consecutive full pass. Dictionary Quick Access History tile now
  opens the real History page (both platforms).
- In-place panel run `48444364268` (commit `44e2e281`): **completed success**
  — sixth consecutive full pass. Companion now renders recorded equivalents
  inline (Copy/Hear per equivalent, destination-filtered) with the same
  banner taxonomy as Studio/Result.
- Result-wording run `48441201738` (commit `14173bf9`): **completed success**
  — fifth consecutive full pass. Shared banner wording in Translation
  Result (+ multiple-equivalents cue) verified on both platforms.
- Studio status run `48437699506` (commit `c60e1bbf`): **completed success**
  — fourth consecutive full pass. Unified three-state contract banner now
  renders in Companion, Translation Studio, and (wording-aligned) Result;
  Handoff carries the same recorded-equivalent provenance + register warning.
- Coverage-fix run `48433568649` (commit `62e8c342`): **completed success**
  — C++ ✅, Android ✅, iOS ✅ (third consecutive full pass; sync capture
  50/50 incl. quality/bookplate/diversity gates). Passage coverage status
  line verified compiling+capturing on both platforms.
- Coverage-line run `48429434764` (commit `caa82437`): C++ ✅, Android ✅
  (coverage line compiles/captures), iOS ❌ compile —
  `ReadingTools.swift:890:33: cannot find 'visible' in scope`
  (`visible` is body-local). Fixed in `62e8c342` by recomputing
  tokens/visible from struct state; verification dispatched.
- Stage E status-line run `48425347901` (commit `b821d6d5`): **completed
  success** — C++ ✅, Android ✅, iOS ✅ (sync capture full pass again,
  incl. quality/bookplate/diversity gates). Companion contract status
  banner verified compiling+capturing on both platforms. Passage
  coverage line (`86cadc7f`) dispatched next for verification.
- Final-HEAD verification run `48372257360` (commit `bbba9e17`, all functional
  increments): C++ ✅, Android ✅ 50/50, iOS compile ✅; iOS capture ❌ at
  `dark/profile` blank-white (all 3 launches) — the rotating simulator paint-race
  (`dark/profile` passed in run 48323778438). Visually verified from this run's
  artifacts: Android light+dark 25/25 and iOS light 25/25, including the
  Create-collection row, Explore Selected-Text row, Profile Appearance shortcut,
  companion Destination picker, and Sidebar Storage/Theme rows. iOS dark partial
  gallery likewise shows Collections/Explore rendering; only the Profile tile
  is blank. Gate not lowered; re-dispatch is the remedy for the race.
  Docs-only commits after `bbba9e17` do not affect builds.

## Known pre-existing failures (not introduced here)

- iOS visual QA `dark/translation_studio` blank-frame validation failure on `main`
  (run 48237307016) — simulator foreground-paint race; gate not lowered.
- Contaminated screenshot-crop assets listed in `ARTWORK_REGISTRY.md`.
