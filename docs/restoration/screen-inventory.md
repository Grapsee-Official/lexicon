# Android destination inventory

Baseline 07ceb50e. AUDITED means identified in source. Parameterized routes stand for any valid item key. Route presence does not establish reachability or runtime quality.

## RootScreen and nested pages

| Destination | Owner or index | State |
|---|---|---|
| HOME | HomeScreen | AUDITED |
| DICTIONARY_HOME | DictionaryHomeScreen in DictionaryIndex.kt | RUNTIME VISUALLY VERIFIED |
| CATEGORY_DIRECTORY | CategoryDirectoryScreen | RUNTIME VISUALLY VERIFIED |
| CATEGORY_DETAIL | CategoryDetailScreen | RUNTIME VISUALLY VERIFIED |
| WORD_OF_THE_DAY | WordOfTheDayScreen in DailyWord.kt | RUNTIME VISUALLY VERIFIED |
| WORD_DETAIL | WordDetailProfileScreen | AUDITED |
| COLLECTIONS | CollectionsHubScreen | AUDITED |
| MY_NOTES | MyNotesScreen | AUDITED |
| STUDY_LISTS | StudyListsScreen | AUDITED |
| QUICK_TEMPLATES | QuickTemplatesScreen | AUDITED |
| SEARCH_DISCOVERY | SearchDiscoveryScreen | AUDITED |
| SEARCH_RESULTS | SearchResultsScreen | AUDITED |
| EXPANDED_EXPLORATION | ExpandedExplorationScreen | AUDITED |
| MORE | GardenPage | AUDITED |
| EXPLORE | ExploreScreen | AUDITED |
| WORD_SECTION | section name | AUDITED |
| WORD_PASSAGE | section name and item index | AUDITED |
| NOTE | 0 Note, 1 Attachment | AUDITED |
| NOTE_EDITOR | ChildReadingScreen / GardenPage | AUDITED |
| STUDY_LIST | 1 Learning Goals, 2 Learning Progress, 3 Personal Study Plan | AUDITED |
| PRACTICE | 0 Flashcards or list session, 1–2 Review, 3 Daily Review Desk, 4 StudySession | AUDITED |
| TEMPLATE | ChildReadingScreen / GardenPage | AUDITED |
| TEMPLATE_DRAFT | ChildReadingScreen / GardenPage | AUDITED |
| HISTORY | 0 Search, 1 Activity | AUDITED |
| TRANSLATION_STUDIO | 1 Camera Translator, 2 Scan Review, 3 Import document, 7 Bilingual Document Reader, 8 Manuscript Annotations, 9 Passage Translation, 10 Search Bilingual Manuscript, 11 Voice Search, 4 Translation History, 5 Selected text (companion), 6 Share to Lexora, default Translation Studio | AUDITED |
| CONVERSATION | 1 Voice interpreter, 2 Correspondence Archive, 3 Kept Correspondence, default Conversation | AUDITED |
| SETTINGS | 0 Settings, 1 Appearance & Themes, 2 Language & Input, 3 Offline Storage, 4 Privacy & Data Control, 5 Backup & Restore, 6 Notifications & Reminders, 7 Accessibility & Reading Controls, 8 Help & About, 9 Notebook Backup, 10 Vocabulary Backup, 11 Manuscript Storage, 12 Learning Journal Backup, 13 Collection Backup, 14 Writing Backup, 15 Reading Volume Backup, 16 Help Article, 17 Complete Library Directory, 18 Choose a Source Word, 19 Temporary Files, 20 Open-source Libraries, 21 Theme picker | AUDITED |
| ONBOARDING | 1 Native Language, 2 Language Selection, 3 Personalisation, 4 Text Selection, 5 Profile, default Welcome to Lexora | AUDITED |
| READING_LIBRARY | 1 Import Book & Document, 2 Book Detail, 3 Immersive Reader, 4 Passage Explanation, 5 Parallel Reading, 6 Highlights & Reading Notes, 7 Reading Preferences, 8 Search Within a Volume, default Reading Library | AUDITED |
| WRITING_STUDIO | 1 Rewrite & Tone, 2 Proofreading, 3 Paraphrase & Clarity, 4 Email & Professional Replies, 5 Social & Message Composer, 6 Creative Writing Desk, 7 Vocabulary Revision, default Writing Studio | AUDITED |
| DRAFT_EDITOR | ChildReadingScreen / GardenPage | AUDITED |
| TRANSLATION | 1 Alternatives & Nuance, 2 Text Handoff, default Translation Result | AUDITED |
| LANGUAGES | 1 Language Pair Manager, 2 Offline Library & Downloads, 4 Offline dictionary catalogue, 3 Install a catalogue, default Language Explorer | AUDITED |
| LANGUAGE | negative pack detail, 0 profile, positive catalogue offset | AUDITED |
| COLLECTION | 0 Favorites or Bookmarks, 1 Personal collections, 2 Create or edit, 3 Detail, 4 Add item | AUDITED |
| IDIOM | empty key Explorer, id expression | AUDITED |
| IDIOM_PASSAGE | 0 Meaning, 1 Usage | AUDITED |
| NEW_NOTE | ChildReadingScreen / GardenPage | AUDITED |
| NEW_STUDY_LIST | ChildReadingScreen / GardenPage | AUDITED |
| NEW_TEMPLATE | ChildReadingScreen / GardenPage | AUDITED |
| WORD_ACTIONS | 1 Pronunciation Studio, 2 Word Builder, 3 Word Relationships, 4 Etymology Journey, 5 Usage & Context, default Keep this word | AUDITED |
| ADD_TO_STUDY | ChildReadingScreen / GardenPage | AUDITED |
| EDIT_STUDY_LIST | ChildReadingScreen / GardenPage | AUDITED |
| EDIT_TEMPLATE | ChildReadingScreen / GardenPage | AUDITED |
| SOURCES | ChildReadingScreen / GardenPage | AUDITED |
| PROFILE | ChildReadingScreen / GardenPage | AUDITED |
| EXPLORE | see directory below | AUDITED |

## Explore and Guild

| Destination | Owner or key | State |
|---|---|---|
| "" | Feed | AUDITED |
| "allTools" | NativeTools | AUDITED |
| "tools", "more", "stories", "curios", "words", "search", "saved" | Directory | AUDITED |
| "shop" | Shop | AUDITED |
| "lesson", "travel" | Lesson | AUDITED |
| "phrasebook" | Phrasebook | AUDITED |
| "progress" | TrailProgress | AUDITED |
| "notebook" | Notebook | AUDITED |
| "sources" | Archive | AUDITED |
| "owned" | EditionShelf | AUDITED |
| "note" | FieldNote | AUDITED |
| "roots" | RootShelf | AUDITED |
| "compare" | Language | AUDITED |
| "review" | Review | AUDITED |
| "journal" | Journal | AUDITED |
| Languages | tools0 | AUDITED |
| Word Builder | tools1 | AUDITED |
| Phrases & Idioms | tools2 | AUDITED |
| Flashcards | tools3 | AUDITED |
| Reading Library | tools4 | AUDITED |
| Writing Studio | tools5 | AUDITED |
| Word trails | tools6 | AUDITED |
| Study plan | tools7 | AUDITED |
| History | tools8 | AUDITED |
| Hearth Tales | stories0 | AUDITED |
| Market Square | stories1 | AUDITED |
| Tower Lore | stories2 | AUDITED |
| The White Hart | stories3 | AUDITED |
| Salt & Sail | stories4 | AUDITED |
| Winter Pass | stories5 | AUDITED |
| The Last Gate | stories6 | AUDITED |
| Hidden Waters | stories7 | AUDITED |
| Lantern Lane | stories8 | AUDITED |
| The Mirror Book | curios0 | AUDITED |
| A World in Cork | curios1 | AUDITED |
| The Paper Sky | curios2 | AUDITED |
| A Floral Letter | curios3 | AUDITED |
| The Hidden City | curios4 | AUDITED |
| The Cunning Fox | curios5 | AUDITED |
| Wayfarer | words0 | AUDITED |
| Verdant | words1 | AUDITED |
| Missive | words2 | AUDITED |
| Folio | words3 | AUDITED |
| Lore | words4 | AUDITED |
| Quill | words5 | AUDITED |
| Glimpse | words6 | AUDITED |
| Solstice | words7 | AUDITED |
| Twilight | words8 | AUDITED |
| Beyond the Old Bridge | trails0 | AUDITED |
| Where the forest sings | trails1 | AUDITED |
| A light on the coast | trails2 | AUDITED |
| A Pocket of Winter | readings0 | AUDITED |
| The Weight of a Secret | readings1 | AUDITED |
| The Unwritten Book | readings2 | AUDITED |
| The Path of Flowers | readings3 | AUDITED |
| Two Lamps | readings4 | AUDITED |
| Finding the Village | readings5 | AUDITED |
| The Empty Arch | readings6 | AUDITED |
| A Sky Below | readings7 | AUDITED |
| The Ferryman’s Wish | readings8 | AUDITED |
| The Orchard Bell | companion0 | AUDITED |
| A Measure of Rain | companion1 | AUDITED |
| The Spare Moon | companion2 | AUDITED |
| A Borrowed Coat | companion3 | AUDITED |
| The Smallest Harbour | companion4 | AUDITED |
| Bread for the Pass | companion5 | AUDITED |
| The Door in the Grass | companion6 | AUDITED |
| A Cup of Stars | companion7 | AUDITED |
| A Window Left Alight | companion8 | AUDITED |
| Cross that bridge when we come to it | expressions0 | AUDITED |
| Turn over a new leaf | expressions1 | AUDITED |
| A breath of fresh air | expressions2 | AUDITED |
| Once in a blue moon | expressions3 | AUDITED |
| Break the ice | expressions4 | AUDITED |
| Off the beaten track | expressions5 | AUDITED |
| unhelpful | roots0 | AUDITED |
| reusable | roots1 | AUDITED |
| unkindness | roots2 | AUDITED |
| careless | roots3 | AUDITED |
| hopeful | roots4 | AUDITED |
| English | locales0 | AUDITED |
| Italian | locales1 | AUDITED |
| Bengali | locales2 | AUDITED |
| Spanish | locales3 | AUDITED |
| French | locales4 | AUDITED |
| The Lantern Atlas | editions0 | AUDITED |
| Letters from the Valley | editions1 | AUDITED |
| The Traveller’s Pocketbook | editions2 | AUDITED |
| The Wick | bonus0 | AUDITED |
| The Crossing | bonus1 | AUDITED |
| One Last Window | bonus2 | AUDITED |
| The Star Keeper | featured | AUDITED |
| The Lantern Shop | shop | AUDITED |
| Beyond the Old Bridge | walk-bridge | AUDITED |
| Where the forest sings | walk-forest | AUDITED |
| A light on the coast | walk-coast | AUDITED |
| Take the last ferry | ferry | AUDITED |
| Pass through the arch | arch | AUDITED |
| Wait in the orchard | orchard | AUDITED |
| Follow the wren | cave | AUDITED |
| Walk the tideline | tideline | AUDITED |
| Climb the tower | stairs | AUDITED |
| Words for the road | deck-road | AUDITED |
| Saved words | deck-saved | AUDITED |
| Still learning | deck-learning | AUDITED |
| Due for review | deck-due | AUDITED |
| Field notes | notebook | AUDITED |
| Trail progress | progress | AUDITED |
| My editions | owned | AUDITED |
| Original sources | sources | AUDITED |
| Phrasebook | phrasebook | AUDITED |
| Phrasebook cards | phrase-{0..4}-{0..4} by language and use | AUDITED |
| Guild / PORTRAIT | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / WORLD | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / ROAD | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / INVITATION | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / DESK | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / LETTER | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / REGISTER | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / OUTFIT | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / EXAM | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / CHARTER | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / SEAL | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / BOARD | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / ROUTE | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / TASK | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / JOURNAL | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / ENTRY | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / LICENCE | guild, guild/map, guild/journal, guild/continue | AUDITED |
| Guild / END | guild, guild/map, guild/journal, guild/continue | AUDITED |

GuildWalk adds place and log sheets, travel and encounters. GuildFolio, GuildPortrait, GuildMap and HeronReach own the journal, portrait and crossing views. The bundled valley renderer uses the existing local Three.js scene.

## UI source and overlay index

Call sites below include conditionally rendered and legacy branches. Numbers refer to the baseline.

| File under ui | Dialog, menu, sheet and popup calls |
|---|---|
| AccessibilityAudit.kt | — |
| TouchTargetEnforcer.kt | — |
| components/BottomNav.kt | — |
| components/CategoryCard.kt | — |
| components/CountrysideComponents.kt | — |
| components/FloatingSearchBar.kt | — |
| components/HeritageFrontispiece.kt | — |
| components/LeafSprig.kt | — |
| components/LexiconHeader.kt | 178 NotificationPopover |
| components/NotificationPopover.kt | 65 NotificationPopover, 90 Popup |
| components/SearchInputActions.kt | — |
| components/SectionHeader.kt | — |
| components/TrendingTagRow.kt | — |
| components/Watercolor.kt | — |
| components/WordOfTheDayCard.kt | 31 artSheet |
| screens/Argos.kt | 186 AlertDialog |
| screens/Classics.kt | 128 artSheet, 288 Sheet, 427 Sheet, 719 Sheet |
| screens/CountrysideScreens.kt | 670 DropdownMenu |
| screens/DevicePassageTranslation.kt | — |
| screens/DictionaryHomeScreen.kt | — |
| screens/DictionaryScreen.kt | — |
| screens/Discovery.kt | 73 artSheet, 241 Sheet, 465 Sheet, 696 Sheet, 717 Sheet |
| screens/ExploreCatalog.kt | — |
| screens/ExploreDirectory.kt | — |
| screens/ExploreJourneys.kt | — |
| screens/ExploreNotebook.kt | — |
| screens/ExplorePractice.kt | — |
| screens/ExploreReading.kt | 56 ListPanel |
| screens/ExploreScreen.kt | — |
| screens/ExploreTools.kt | — |
| screens/Folio.kt | 48 artSheet, 83 artSheet, 201 artSheet, 207 artSheet, 212 artSheet, 244 Sheet, 245 Dialog, 264 VoicePanel, 265 Sheet, 283 VoicePanel, 294 Sheet, 447 Sheet, 452 Sheet, 459 Sheet, 534 VoicePanel, 549 Sheet |
| screens/GardenPages.kt | 110 artSheet, 431 artSheet |
| screens/GuildAssessment.kt | — |
| screens/GuildAtlas.kt | — |
| screens/GuildEncounters.kt | — |
| screens/GuildFolio.kt | — |
| screens/GuildJourney.kt | — |
| screens/GuildLedger.kt | — |
| screens/GuildMap.kt | — |
| screens/GuildPortrait.kt | — |
| screens/GuildScreen.kt | 151 AlertDialog |
| screens/GuildStage.kt | — |
| screens/GuildTraveller.kt | — |
| screens/GuildWalk.kt | 275 WalkSheet, 290 WalkSheet, 295 ModalBottomSheet |
| screens/HeronReach.kt | — |
| screens/HomeScreen.kt | — |
| screens/IllustratedHome.kt | 82 artSheet, 87 VoicePanel, 110 NotificationPopover |
| screens/LanguageAndStudyTools.kt | 134 DropdownMenu, 1360 TimePickerDialog |
| screens/LearningPages.kt | 108 CalendarMenu, 124 DropdownMenu, 140 Sheet, 409 Sheet, 624 artSheet, 659 CalendarMenu, 837 Sheet, 925 CalendarMenu, 1021 DropdownMenu, 1189 Sheet, 1202 Sheet, 1275 Sheet |
| screens/LibraryReaderSheet.kt | — |
| screens/MoreScreen.kt | — |
| screens/NightArt.kt | 89 artSheet |
| screens/NightLandscape.kt | — |
| screens/NoteDesk.kt | 163 FolioMenu, 292 FolioMenu, 337 Sheet, 339 Sheet |
| screens/PersonalHub.kt | 199 FolioMenu, 205 FolioMenu, 210 DropdownMenu, 251 Panel, 506 Sheet, 811 artSheet, 964 FolioMenu |
| screens/PersonalLibrary.kt | 70 FolioMenu, 126 Sheet, 266 FolioMenu |
| screens/ReadingTools.kt | — |
| screens/RootScreen.kt | — |
| screens/SettingsPages.kt | 82 FolioMenu, 452 FolioMenu, 489 FolioMenu, 513 FolioMenu, 638 FolioMenu, 674 Sheet, 805 Sheet, 957 Sheet |
| screens/StudyData.kt | — |
| screens/TranslationTools.kt | — |
| screens/WordEntryScreens.kt | — |
| screens/WordGarden.kt | 264 Sheet, 304 Sheet, 488 DropdownMenu, 607 Sheet |
| screens/WritingTools.kt | — |
| theme/Color.kt | — |
| theme/LexiconTheme.kt | — |
| theme/Type.kt | — |

## Revised language and writing controls

| Source | New or changed interaction |
|---|---|
| LanguageWorkbench.kt | Menu for six or fewer choices, searchable language sheet for larger sets, overflow menu for word sections, adaptable language direction and editable input |
| TranslationTools.kt | Selected text menu, context editor, pronunciation and copy controls, bilingual results, conversation speaker switch and file selection |
| DevicePassageTranslation.kt | Source and target menus, direction switch and passage editor, existing language-pack controls |
| WritingTools.kt | Draft title, body, undo, redo, clipboard and conditional selection, review and sharing actions |
| RootScreen.kt | Navigation and keyboard insets for text handoffs |
| BottomNav.kt | Measured captions with an accessible icon layout for constrained widths |

## Android runtime coverage before the drawer revision

These 90 captures in Lexora-runtime.zip belong to the earlier APK with digest 59090b9892eb406c8836cfa5c9b6df842ee44f6d7fe084f6858bb6db68ea63d4. Each row below reports the visible viewport of the given example. An entry in this table supersedes the source-only state for that specific example. The rest of the route, its subpages, unseen overlays and untried parameters retain AUDITED status. Files are original PNGs in the runtime folder of the delivery. The width is in dp. Dark captures use 360 × 800. The 320-large captures use 320 × 568 with a font scale of 1.3.

| Area | View | State | Capture | Other widths or themes |
|---|---|---|---|---|
| Dictionary and reference | Dictionary home | RUNTIME VISUALLY VERIFIED (visible area) | 360-dictionary_home.png | 320, 384, 412, dark |
| Dictionary and reference | Word detail | RUNTIME VISUALLY VERIFIED (visible area) | 360-word_detail.png | 320, 384, 412, dark |
| Dictionary and reference | Word of the day | RUNTIME VISUALLY VERIFIED (visible area) | 360-word_of_the_day.png | — |
| Dictionary and reference | Category directory | RUNTIME VISUALLY VERIFIED (visible area) | 360-category_directory.png | — |
| Dictionary and reference | Vocabulary category | RUNTIME VISUALLY VERIFIED (visible area) | 360-category_detail.png | — |
| Dictionary and reference | Search discovery | RUNTIME VISUALLY VERIFIED (visible area) | 360-search_discovery.png | — |
| Dictionary and reference | Search results | RUNTIME VISUALLY VERIFIED (visible area) | 360-search_results.png | — |
| Dictionary and reference | Expanded route, collapsed word profile | RUNTIME VISUALLY VERIFIED (visible area) | 360-expanded_exploration.png | — |
| Dictionary and reference | Translation directory | RUNTIME VISUALLY VERIFIED (visible area) | 360-translations.png | — |
| Collections and creation | Collections | RUNTIME VISUALLY VERIFIED (visible area) | 360-collections.png | — |
| Collections and creation | Notes | RUNTIME VISUALLY VERIFIED (visible area) | 360-my_notes.png | — |
| Collections and creation | Quick templates | RUNTIME VISUALLY VERIFIED (visible area) | 360-quick_templates.png | — |
| Collections and creation | Bookmarks, populated | RUNTIME VISUALLY VERIFIED (visible area) | 360-shelf.png | — |
| Collections and creation | Note editor | RUNTIME VISUALLY VERIFIED (visible area) | 360-editor.png | — |
| Collections and creation | History | RUNTIME VISUALLY VERIFIED (visible area) | 360-history.png | — |
| Collections and creation | Draft editor | RUNTIME VISUALLY VERIFIED (visible area) | 360-draft_editor.png | 320-large |
| Learning | Study lists | RUNTIME VISUALLY VERIFIED (visible area) | 360-study_lists.png | 320, 384, 412, dark |
| Learning | Study list detail | RUNTIME VISUALLY VERIFIED (visible area) | 360-list_detail.png | — |
| Learning | Flashcards and review | RUNTIME VISUALLY VERIFIED (visible area) | 360-flashcards.png | — |
| Learning | Learning progress | RUNTIME VISUALLY VERIFIED (visible area) | 360-progress.png | — |
| Learning | Personal study plan | RUNTIME VISUALLY VERIFIED (visible area) | 360-plan.png | — |
| Reading | Reading library | RUNTIME VISUALLY VERIFIED (visible area) | 360-reading.png | 320, 384, 412, dark |
| Reading | Book detail | RUNTIME VISUALLY VERIFIED (visible area) | 360-book.png | — |
| Reading | Reader | RUNTIME VISUALLY VERIFIED (visible area) | 360-reader.png | — |
| Languages and words | Languages | RUNTIME VISUALLY VERIFIED (visible area) | 360-languages.png | dark |
| Languages and words | Language profile (Italian) | RUNTIME VISUALLY VERIFIED (visible area) | 360-italian.png | — |
| Languages and words | Offline library | RUNTIME VISUALLY VERIFIED (visible area) | 360-downloads.png | — |
| Languages and words | Phrases and idioms | RUNTIME VISUALLY VERIFIED (visible area) | 360-phrases.png | — |
| Languages and words | Word builder | RUNTIME VISUALLY VERIFIED (visible area) | 360-builder.png | — |
| Translation | Translation studio | RUNTIME VISUALLY VERIFIED (visible area) | 360-translation_studio.png | 320, 384, 412, dark, 320-large |
| Translation | Conversation | RUNTIME VISUALLY VERIFIED (visible area) | 360-conversation.png | — |
| Translation | Voice interpreter | RUNTIME VISUALLY VERIFIED (visible area) | 360-voice_interpreter.png | — |
| Translation | Document import | RUNTIME VISUALLY VERIFIED (visible area) | 360-document_translation.png | — |
| Translation | Selected text | RUNTIME VISUALLY VERIFIED (visible area) | 360-selected_text.png | 320, 384, 412, dark, 320-large |
| Translation | Scan review (expired session) | RUNTIME VISUALLY VERIFIED (visible area) | 360-scan_review.png | — |
| Preferences and account | Welcome | RUNTIME VISUALLY VERIFIED (visible area) | 360-welcome.png | — |
| Preferences and account | More | RUNTIME VISUALLY VERIFIED (visible area) | 360-more.png | — |
| Preferences and account | Profile and account | RUNTIME VISUALLY VERIFIED (visible area) | 360-profile.png | — |
| Preferences and account | Settings | RUNTIME VISUALLY VERIFIED (visible area) | 360-settings.png | 320, 384, 412, dark |
| Preferences and account | Appearance and accessibility | RUNTIME VISUALLY VERIFIED (visible area) | 360-appearance.png | — |
| Preferences and account | Language and input | RUNTIME VISUALLY VERIFIED (visible area) | 360-input.png | — |
| Preferences and account | Privacy | RUNTIME VISUALLY VERIFIED (visible area) | 360-privacy.png | — |
| Preferences and account | Help | RUNTIME VISUALLY VERIFIED (visible area) | 360-help.png | — |
| Language tools in use | Selection from studio | RUNTIME VISUALLY VERIFIED (visible area) | 360-selection_from_studio.png | — |
| Language tools in use | Selection translations | RUNTIME VISUALLY VERIFIED (visible area) | 360-selection_translations.png | — |
| Language tools in use | Selection examples | RUNTIME VISUALLY VERIFIED (visible area) | 360-selection_examples.png | — |
| Language tools in use | Selection tools | RUNTIME VISUALLY VERIFIED (visible area) | 360-selection_tools.png | — |
| Language tools in use | Selection pronunciation | RUNTIME VISUALLY VERIFIED (visible area) | 360-selection_pronunciation.png | — |
| Language tools in use | Language picker | RUNTIME VISUALLY VERIFIED (visible area) | 360-language_picker.png | — |
| Language tools in use | Selection menu | RUNTIME VISUALLY VERIFIED (visible area) | 360-selection_menu.png | — |
| Language tools in use | Selection context | RUNTIME VISUALLY VERIFIED (visible area) | 360-selection_context.png | — |
| Language tools in use | Passage translation | RUNTIME VISUALLY VERIFIED (visible area) | 360-passage_translation.png | — |
| Language tools in use | Studio results | RUNTIME VISUALLY VERIFIED (visible area) | 360-studio_results.png | — |
| Language tools in use | Bilingual result | RUNTIME VISUALLY VERIFIED (visible area) | 360-bilingual_result.png | — |
| Discovery | Home, preserved artwork | RUNTIME VISUALLY VERIFIED (visible area) | 360-home.png | — |
| Discovery | Explore feed | RUNTIME VISUALLY VERIFIED (visible area) | 360-explore.png | — |
| Discovery | Field journal, Free Traveller | RUNTIME VISUALLY VERIFIED (visible area) | 360-guild_journal.png | — |
| Discovery | Guild map, Free Traveller | RUNTIME VISUALLY VERIFIED (visible area) | 360-guild_map.png | — |

## Settings revision on 27 December

The current screenshots belong to the settings-runtime folder. The earlier overlay line numbers document the baseline. SettingsControls.kt now owns the menu, theme controls, profile link, filter field, shared preference rows and backup directory.

| View | Evidence | State |
|---|---|---|
| Drawer and Settings | 320, 360, 384 and 412, plus dark and 320-large | RUNTIME VISUALLY VERIFIED for visible portions |
| Drawer groups | 360-menu_from_home, menu_languages, menu_preferences, menu_privacy | FUNCTIONALITY VERIFIED for section selection, closing the drawer, opening Settings and routing to Android app details |
| Theme | Light, System and Dark in the drawer | FUNCTIONALITY VERIFIED for switching and following system mode in the view model |
| Appearance and Privacy | 360, dark and 320-large | RUNTIME VISUALLY VERIFIED for visible portions |
| More, Profile, Language & Input and Help | 360-more, profile, input, help | RUNTIME VISUALLY VERIFIED for visible portions |
| Settings filter | 360-filtered, filtered_access, restored_search | FUNCTIONALITY VERIFIED for opening Appearance, returning and clearing |
| Notifications & Reminders | 360-reminders, time_picker | RUNTIME VISUALLY VERIFIED and opened the time dialog |
| Backup & Restore | 360-backup | RUNTIME VISUALLY VERIFIED for the six-category directory |
| Backup pages | 360-notebook, 360-backup_Vocabulary, 360-backup_Collections, 360-backup_Learning_journal, 360-backup_Reading_volumes, 360-backup_Writing | RUNTIME VISUALLY VERIFIED for current data and empty states. No file transfer or restore tested. |
| Storage and Temporary Files | 360-settings_lower, storage, storage_picker, storage_pair, storage_swap, cache, storage_return | FUNCTIONALITY VERIFIED for selecting French, swapping direction and retaining the pair on Back. No pack transfer or deletion. |
| More → Learning & Practice | 360-practice | FUNCTIONALITY VERIFIED for opening Flashcards & Review |
| Theme persistence | 360-choose_dark, restart_theme, back_home | FUNCTIONALITY VERIFIED for Dark after force-stop and relaunch, selecting Light and closing the menu on Home |
| Small-screen scrolling at 1.3× | 320-large-sidebar-end, settings-middle, settings-end, appearance-end, privacy-middle, privacy-end | RUNTIME VISUALLY VERIFIED through the last visible control of each list |

## Study and Activity History revision

| View | Evidence in Lexora-study-runtime.zip | State |
|---|---|---|
| Flashcards & Review and deck browser | Four sizes, dark mode, walk-flashcards, walk-decks | RUNTIME VISUALLY VERIFIED. Opened from More and switched deck filters. |
| Flashcard session | walk-question, walk-answer, walk-next-card, walk-queue-resumed | FUNCTIONALITY VERIFIED for reveal, rating, queue advance and restart |
| Learning Progress | Four sizes, dark mode, walk-progress, walk-month, walk-all-time, walk-chart-selected | FUNCTIONALITY VERIFIED for period controls and selecting a chart day |
| Personal Study Plan | Four sizes, dark mode, walk-next-week, walk-plan-reopened, walk-plan-undo, 320-light-plan-calendar-scroll | FUNCTIONALITY VERIFIED for week navigation, task completion, restart and undo |
| Reading practice | walk-plan-reading, walk-plan-resumes-book | FUNCTIONALITY VERIFIED for starting from the library and resuming a bundled book. Imported volume resume remains untested on a device. |
| Activity History | Four sizes, dark mode, walk-translation-record, walk-linked-entry, walk-history-empty, walk-history-reset | FUNCTIONALITY VERIFIED for filtering, opening a translation, following its link and clearing filters |

## Library and language workflow revision

| View | Runtime evidence | Checked behavior |
|---|---|---|
| Collections | walk-collections-entry, walk-collection-search, walk-collection-note-filter | Opened from bottom navigation. Search finds a word saved only in a custom collection. Notes filter displays the saved note. |
| New collection and detail | walk-collection-form, walk-collection-created, walk-collection-word, walk-collection-return | Created a collection, added Serendipity from the dictionary picker and returned to the populated Collections page. |
| Notes and Note Editor | walk-notes-entry, walk-note-typing, walk-note-link, walk-note-bookmarked, walk-note-restart, walk-note-search-no-results, walk-note-filters-cleared | Opened from Collections. Created and bookmarked a note, linked a dictionary word, restarted and checked the saved body, and recovered from an empty search. |
| Quick Templates and template preview | walk-starred-template, walk-template-preview, walk-template-draft, walk-template-saved-note | Starred one template, applied the Starred filter, opened the preview, and saved a note from the template draft. |
| Study Lists and list detail | walk-study-lists, walk-study-search, walk-list-detail, walk-list-mastered, walk-list-review, walk-list-next-card | Opened from Collections, filtered to Exam Preparation, checked the Mastered empty state and rated a review card. |
| Language Explorer and language profile | walk-language-search, walk-italian-profile, walk-italian-dictionary, walk-italian-entry, walk-language-bookmark | Searched for Italian, opened and bookmarked the profile, browsed local records and opened the recorded bilingual result. The bookmark appeared in the explorer filter. |
| Offline Library | walk-pack-profile-filter, walk-pack-confirmation, walk-pack-installed, walk-pack-available | Opened from Italian, checked the query and language direction, opened the download confirmation, and switched between Installed and Available. |
| Passage Translation with an installed pack | walk-offline-translation | FUNCTIONALITY VERIFIED for one English to Italian passage with the emulator disconnected |

## Earlier single-hue presentation review

The Collections redesign in the preceding table was subsequently reverted on the landing page only. The dark build retains the earlier shelf cards. The list below tracks the visible first view on the debug build identified in verification.md. A direct launch does not check the path into the screen, content below the fold or the full feature.

| Screen group | Captured states at 360 × 800 dp | Status for the visible layout |
|---|---|---|
| Reference | Dictionary, Word Detail, Word of the Day, Search, Search Results, translations, expanded entry | RUNTIME VISUALLY VERIFIED |
| Personal library | Collections, Bookmarks, Notes, Note Editor, Quick Templates, Draft Editor | RUNTIME VISUALLY VERIFIED |
| Study and activity | Study Lists, Daily Vocabulary, Flashcards, Learning Progress, Personal Study Plan, Activity History | RUNTIME VISUALLY VERIFIED |
| Reading | Library, The Secret Garden detail, reader | RUNTIME VISUALLY VERIFIED |
| Discovery | Language Explorer, Italian, Offline Library, Phrases & Idioms, Word Builder | RUNTIME VISUALLY VERIFIED |
| Language tools | Selected text, Translation Studio, Conversation, Voice interpreter, Import document, expired Scan Review | RUNTIME VISUALLY VERIFIED for the displayed states only |
| Personal and settings | More, Profile, Settings, Appearance, Language & Input, Privacy, Help, Welcome, drawer | RUNTIME VISUALLY VERIFIED |
| Home | Preserved night artwork, native search, daily card, category icon and dock | RUNTIME VISUALLY VERIFIED |
| Explore and Guild | Explore feed, search, board, expedition chapters, Alderwick map, Heron Reach chart and journal | RUNTIME VISUALLY VERIFIED for the shown states |
| Overlays and navigation | Preferences drawer, font menu, notifications, search filters and theme restart | RUNTIME VISUALLY VERIFIED for the shown states |

The expanded entry with translation expansion off reuses the Word Detail profile. The two captures do not represent separate implementations. The all-time progress view uses the existing emulator history. The camera, microphone, Guild progression and complete reader journeys were not covered by the navy walkthrough.

## Midnight ink review

The 360 × 800 first views for Reference, Personal library, Study and activity, Reading, Discovery, Language tools, Personal and settings, and Home in the preceding table were captured again on the midnight APK. These 43 launches are RUNTIME VISUALLY VERIFIED for the visible area. The direct Word Detail and expanded entry launches showed the same Serendipity profile. The daily word route now displays the same rotating selection as the two landing pages. The scan review was the expired-session message, and the review activity view was empty for the selected week.

The new test for Settings verifies the theme selection and checks that Explore is not announced as selected. The Dictionary test opens the correct daily word. These checks cover those actions only. The older Guild evidence has its own build provenance.

Dictionary, Word Detail, Search Results, Collections, Study Lists, Language Explorer, Settings and the drawer were also visually reviewed at 384 × 854, 412 × 915 and 320 × 568 dp. Font scale was 1.3 for the 320 dp set. Study and language filters wrap, and the dock uses its icon-only fallback on that display. The visible area does not contain every option on long pages.

For this build the following walkthrough states are RUNTIME VISUALLY VERIFIED. They include the expanded Preferences drawer, font menu, size adjustment and reset, Light and Dark in Settings, restart, daily entry from both Home and Dictionary, the Solitude result and return, notifications, Collections links to Notes and Study Lists, Explore, Guild board and the expedition map. Only the corresponding control paths were exercised.

## Dictionary without artwork

The DICTIONARY_HOME route uses DictionaryIndex.kt. RUNTIME VISUALLY VERIFIED in both themes at the four requested widths. The index, daily action, filters, suggestions, saved links, queried results and return were inspected on the API 28 emulator. Filter and suggestion actions open at their controls. Large option sets retain a searchable chooser. See verification.md for tested paths and voice limitations. Earlier Dictionary images document earlier layouts.

## Dated daily entry, 28 December 2026

DICTIONARY_HOME and WORD_OF_THE_DAY were visually inspected in both themes on the API 28 emulator at all four requested sizes and at enlarged text in dark mode on the narrowest screen. The date selector is an anchored menu within WORD_OF_THE_DAY. The archive uses the existing four scheduled UTC selections. See verification.md for navigation, persistence and remaining limits.

## Follow-up on existing destinations

SOURCES now supports linked notes and copying. WORD_ACTIONS index 2 accepts an initial spelling or root. HISTORY index 0 shows dictionary searches, 1 shows the activity log and 2 retains management. EXPLORE edition routes open content directly. No new top-level route was introduced.

### Support routes

| Route | State | Scope |
|---|---|---|
| Sidebar → Privacy & support → Help & about | RUNTIME VISUALLY VERIFIED | Group expansion and page opening |
| Help → Frequently asked questions → Reading | FUNCTIONALITY VERIFIED | Step search, article and bookshelf link |
| About Lexora → Libraries & credits | RUNTIME VISUALLY VERIFIED | Filter, expand and display module coordinates. Copy tapped without inspecting clipboard contents |
| Language profile, phrases, builder and Explore review | AUDITED | Recording guards and reveal callback changed. Targeted device checks pending |

### History follow-up

Privacy & Data and Manage history — RUNTIME VISUALLY VERIFIED at four widths. Explore Flashcards — RUNTIME VISUALLY VERIFIED through reveal only.
Translation History — RUNTIME VISUALLY VERIFIED at 320×640 dp for the populated archive, no matches, reset, settings, empty archive and return to Translation Studio.
Translation History — FUNCTIONALITY VERIFIED for explicit save, force-stop, saved-only filtering, suppression of passive records and retention above 100 saved items.
Translation History — FUNCTIONALITY VERIFIED for loading and finding record 13. Manage history → Translations — AUDITED, notebook links awaiting device checks.
Manage history → Translations → Note — FUNCTIONALITY VERIFIED for a linked passage. Notes list and note reader — RUNTIME VISUALLY VERIFIED on API 28.
Quick Templates → New, Edit, Preview, Detail and Write from template — FUNCTIONALITY VERIFIED for the Orchard notes scenario.
Study list detail, Edit study list and Daily Vocabulary review — RUNTIME VISUALLY VERIFIED for dark mode at 320 × 640 dp. Other sizes remain unchecked in this pass.
Route sweep — routepass-captures.txt records debug shortcuts only. Camera Translator, expired Scan Review, Italian profile, Language options and starter Offline Pack Detail received visual inspection. No blanket completion status applies.
