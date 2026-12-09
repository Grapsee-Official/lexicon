# Lexora — Existing-Route Migration Matrix

Baseline: `main` `dddb0dc268a4561df0238b461cd9e70fb26197ba` → branch `feature/native-experience-reconstruction`.

Dispositions: **Principal** = one of 5 dock positions · **Nested** = inside a principal/parent feature · **Contextual** = external-app handoff surface · **Component/section** = no page of its own · **Relocate** = Sidebar/Settings/Profile · **Deferred** = capability not yet available (shown honestly, not faked).

## Top-level routes (ScreenRoute, 14 → 15 with EXPLORE; MORE kept as deprecated alias)

| Route | Disposition | New home |
|---|---|---|
| HOME | Principal — Home | — |
| DICTIONARY_HOME | Principal — Dictionary | — |
| CATEGORY_DIRECTORY | Nested in Dictionary | — |
| CATEGORY_DETAIL | Nested in Dictionary | — |
| WORD_OF_THE_DAY | Nested in Dictionary (also Home card) | — |
| WORD_DETAIL | Nested in Dictionary | — |
| COLLECTIONS | Principal — Collections | — |
| MY_NOTES | Nested in Collections | — |
| STUDY_LISTS | Nested in Collections (linked from Explore §E) | — |
| QUICK_TEMPLATES | Nested in Collections | — |
| SEARCH_DISCOVERY | Principal — Search (centre seal) | — |
| SEARCH_RESULTS | Nested in Search | — |
| EXPANDED_EXPLORATION | Nested in Dictionary/Search (Explore §B link) | — |
| MORE | **Replaced by EXPLORE** (alias retained for history/persisted values) | — |
| EXPLORE | **Principal — Explore (new)** | — |

## The 67-entry registry (FamilyEntry) — internal inventory, no longer user-facing as a directory

| ID | Title | Disposition | Destination |
|---|---|---|---|
| 1 | Translation Studio | Nested destination | Explore §A → Translation Studio (TRANSLATION_STUDIO 0) |
| 2 | Translation Result | Nested / contextual component | Translation Result leaf; shared result presentation (§12) |
| 3 | Translation Alternatives & Nuance | Reusable component | Alternatives & Nuance section inside the result presentation |
| 4 | Conversation Translator | Nested destination | Explore §A → Conversation Translator workspace |
| 5 | Live Voice Interpreter | Nested destination | Explore §A (voice mode of Conversation Translator) |
| 6 | Camera Translator | Nested destination | Explore §A → Camera Translator; OCR on-device, review required |
| 7 | Scan Review & OCR | Nested destination | Scan Review & OCR inside Translation Studio |
| 8 | Document Translation Import | Nested destination | Document Translation Import inside Translation Studio |
| 9 | Bilingual Document Reader | Nested destination | Bilingual Document Reader (reading/translation) |
| 10 | Translation History | Nested destination | Translation History inside Translation Studio |
| 11 | Selected Text Companion | Contextual interaction; linked from Explore §A | Selected Text Companion — benchmark; no dock in handoff |
| 12 | Share to Lexora | Contextual interaction | Share to Lexora inbox (share/open-in) |
| 13 | Text Handoff & Return | Contextual interaction | Text Handoff & Return (copy/share/replace-return) |
| 14 | Writing Studio | Nested destination | Explore §C → Writing Studio workspace |
| 15 | Draft Editor | Component of Writing Studio | Draft Editor |
| 16 | Rewrite & Tone Studio | Component of Writing Studio | Rewrite & Tone |
| 17 | Grammar & Proofreading | Component of Writing Studio | Grammar & Proofreading |
| 18 | Paraphrase & Clarity | Component of Writing Studio | Paraphrase & Clarity |
| 19 | Email & Professional Reply Assistant | Component of Writing Studio | Email & Professional Replies (form; no generated reply claimed) |
| 20 | Social & Message Composer | Component of Writing Studio | Social & Message Composer (form) |
| 21 | Creative Writing & Story Desk | Component of Writing Studio | Creative Writing Desk |
| 22 | Reading Library | Nested destination | Explore §D → Reading Library |
| 23 | Import Book & Document | Nested destination | Import Book & Document inside Reading Library |
| 24 | Book Detail | Nested destination | Book Detail inside Reading Library |
| 25 | Immersive Reader | Nested destination | Immersive Reader inside Reading Library |
| 26 | Passage Explanation | Contextual/component | Passage Explanation (PassageForm) |
| 27 | Parallel Reading | Nested destination | Parallel Reading inside Reading Library |
| 28 | Highlights & Reading Notes | Component | Highlights & Reading Notes inside Reading Library |
| 29 | Reading Preferences | Nested (reading prefs) | Reading Preferences |
| 30 | Language Explorer | Nested destination | Explore §A → Language Explorer |
| 31 | Language Profile | Nested destination | Language Profile (per-language) |
| 32 | Language Pair Manager | Relocate: Sidebar → Language preferences | Language Pair Manager (LANGUAGES 1) |
| 33 | Offline Language Pack Detail | Relocate: Sidebar → Language and device | Offline Pack Detail |
| 34 | Download Manager | Relocate: Sidebar → Offline language library | Offline Library & Downloads (LANGUAGES 2) |
| 35 | Pronunciation Studio | Component of Word Detail; linked from Explore §E | Pronunciation Studio (WORD_ACTIONS 1, featured-word seed) |
| 36 | Phrase & Idiom Explorer | Nested destination | Explore §B → Phrase & Idiom Explorer |
| 37 | Phrase & Idiom Detail | Nested destination | Phrase & Idiom Detail |
| 38 | Word Builder | Component of Word Detail; linked from Explore §B | Word Builder (WORD_ACTIONS 2, featured-word seed) |
| 39 | Word Relationships Explorer | Component/section of Word Detail | Word Relationships (WORD_ACTIONS 3) |
| 40 | Etymology Journey | Expandable section of Word Detail | Etymology Journey (WORD_ACTIONS 4) |
| 41 | Usage & Context Explorer | Section of Word Detail | Usage & Context (WORD_ACTIONS 5) |
| 42 | Flashcards & Practice | Nested destination | Explore §E → Flashcards & Practice (PRACTICE 0) |
| 43 | Review Session | Nested in Study Lists | Review Session |
| 44 | Learning Goals | Nested in Study List detail | Learning Goals |
| 45 | Learning Progress | Component of Study List | Learning Progress |
| 46 | Personal Study Plan | Nested in Study List detail | Personal Study Plan |
| 47 | Collection Detail | Nested in Collections | Collection Detail |
| 48 | Create & Edit Collection | Nested in Collections | Create & Edit Collection |
| 49 | Note Editor | Nested in Collections/Notes | Note Editor |
| 50 | Study List Detail | Nested in Collections | Study List Detail |
| 51 | Full Activity History | Relocate: Sidebar → Privacy | Activity History (HISTORY 1) |
| 52 | Welcome & Onboarding | Relocate: Sidebar | Welcome & Onboarding (first-launch + on demand) |
| 53 | Native Language Setup | Relocate: Sidebar → Language preferences | Native Language Setup (onboarding step) |
| 54 | Language Selection | Relocate: Sidebar → Language preferences | Language Selection (onboarding step) |
| 55 | Personalisation | Relocate: Sidebar | Personalisation (onboarding step; interests feed Explore shortcuts) |
| 56 | System Integration Introduction | Contextual intro: Sidebar → Text selection & sharing | System Integration Introduction (onboarding 4) |
| 57 | Profile & Account | Profile (avatar) | Profile & Account → local Profile; no account/sign-in fabricated |
| 58 | Explore Hub | Principal destination (replaced) | More Hub → EXPLORE (new fifth tab) |
| 59 | Settings Home | Relocate: Sidebar → Settings | Settings Home |
| 60 | Appearance & Themes | Relocate: Sidebar → Appearance & themes | Appearance & Themes |
| 61 | Language & Input Preferences | Relocate: Sidebar → Language preferences | Language & Input Preferences |
| 62 | Offline Storage & Data | Relocate: Sidebar → Offline storage | Offline Storage & Data |
| 63 | Privacy & Data Control | Relocate: Sidebar → Privacy & data controls | Privacy & Data Control |
| 64 | Sync & Backup | Relocate: Sidebar → Settings (local backup only) | Sync & Backup — cloud sync DEFERRED (no service configured) |
| 65 | Notifications & Reminders | Relocate: Sidebar → Notifications | Notifications & Reminders |
| 66 | Accessibility & Reading Controls | Relocate: Sidebar → Accessibility | Accessibility & Reading Controls |
| 67 | Help & About | Relocate: Sidebar → Help & support | Help & About |

Entries parsed from `LanguageAndStudyTools.kt`: 67 (IDs 1–67). The registry code remains for Help/source-word selection; the user-facing “Complete Library Directory / 67 rooms” link was removed from Explore.

## Resulting architecture

- **Principal destinations (5):** Home · Dictionary · Search (centre seal) · Collections · Explore
- **Overlays/entry points:** Sidebar (hamburger, application management) · Profile (avatar) · SearchModal · WordDetailSheet
- **Contextual interfaces:** Selected Text Companion, Share Inbox, Text Handoff, Device Passage Translation, Passage Explanation, in-app iOS edit-menu lookup, Android PROCESS_TEXT result contract
- **Deferred (honest):** cloud sync/backup service, production iOS Share/Action/Keyboard extensions, Android IME, sentence translation until Stage B contract integration, Private Focus Mode (distinct from Quiet Artwork; not yet implemented)

