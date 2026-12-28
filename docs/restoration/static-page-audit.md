> Historical findings for build 79ef2add. See the [repair and retest](#repair-and-retest) below for the later build.

# Remaining static screens and controls · 28 December 2026

This was an audit of the installed Android debug build. No app code was changed. The APK on the API 28 emulator matched SHA-256 `79ef2addad29cfd525545cf1561bb223c25719ea9cfab6b266872cd917a7b867`. Runtime checks used selected debug entry points and then the named controls. The captures are from the running app. No physical device or exhaustive traversal of every combination of content, permissions and Guild rooms was performed.

## Reproduced findings

| Area | What happened | Cause and suggested correction | Original PNGs in the evidence archive |
|---|---|---|---|
| Word sources | Opened Sources from Ephemeral on Word of the Day and Serendipity on Word Detail. Both led to a page whose only body content was a missing-source notice. | DailyWord.kt:303 and Folio.kt:732 offer the action regardless of availability. LexiconViewModel.kt:535 only queries the optional catalogue. RootScreen.kt:940–945 can display real links if supplied. Show availability inline for entries with no recorded URL and keep the page for real citations. | daily-bottom, daily-sources, detail-bottom, detail-sources |
| Word Builder from a word | Ephemeral → Word tools → Word Builder opened unhelpful. The tool does respond to changing the base. | GardenPages.kt calls Builder() without the word. WordGarden.kt:372–386 always initializes the same example. Use the selected word when supported and offer an explicit free-form lookup or clearly labelled examples otherwise. | from-ephemeral, choose-base, care-before |
| Word family | With care as the base and careful selected, View all changed to Show less. Both states contained only carer, careless and care. | WordGarden.kt:562–568 always offers expansion even when the number of other forms is at most three. Only render the action when there are hidden rows. | care-before, care-after |
| Phrases & Idioms | English → Idioms → Expressions → View all / Show less. All six entries remained visible in both states. | WordGarden.kt:209–231 uses the limit only in the unfiltered browse state but keeps the link in filtered results. Tie the link to the filtered count and apply the same limit. | idioms-collapsed-end, idioms-expanded-end |
| Search → Idioms | Entering moon returned no matches. The dedicated phrase explorer found Once in a blue moon. | Folio.kt:431–436 only searches the four entries in LexiconData.kt:430–435. WordGarden.kt:23–88 adds five more English expressions and five Italian expressions. Share one language-aware catalogue and an ID resolver across both routes. | global-idiom-moon, local-idiom-moon |
| History destinations | The Dictionary history button and the Activity History selector both opened the same unfiltered Activity History with the same nine records. This is a duplicate destination with live data. | GardenPages.kt routes HISTORY indices 0 and 1 to ActivityLog(), which starts on All. Preserve a search-specific view for Search history links or label both entry points consistently. | dictionary-history, history-direct |

For the two expansion issues, the emulator's complete visible text and accessibility labels matched before and after apart from the action label. The History comparison matched exactly. These checks do not establish that all app views are static.

## Fixed content and scope limits

* Explore → The Lantern Shop → The Lantern Atlas explicitly describes demo access. ExploreTools.kt:318–370 implements local access and saving. This is not a payment system. No purchase or edition unlock was attempted.
* Word of the Day rotates four bundled words on UTC days. The guided Word Builder contains three English bases, help, care and hope. Its free-form editor and root list are separate. Both pages have working actions despite the small catalogues.
* Help → About → Open-source credits shows a fixed description with two outbound actions. It is an informational page. External links were not followed.
* A source scan covered 102 production Kotlin files in com/lexicon, including 57 screen files. All 15 ScreenRoute values and 32 ChildKind values appear in RootScreen. That is dispatch coverage only. No explicit empty onClick assignment, TODO, FIXME, NotImplementedError, Coming soon, dummy, mock or fake marker was found in those files. Conditional no-ops above were discovered by tracing the logic and exercising it.
* Previously verified study, reading, notes and collection workflows are recorded separately in verification.md. Their earlier results do not establish a fresh pass on every route of this build.

## Repair and retest

The follow-up debug build replaces the following behaviours. See verification.md for the scope of runtime testing.

| Earlier issue | Change |
|---|---|
| Sources ended at a missing-link message | A selectable local record includes the headword, language, edition and entry ID. Recorded links remain available. Readers can copy the reference, save a linked note or read the origin when supplied. A local reference does not establish external authorship. |
| The builder opened an unrelated example | Word tools and Explore pass the spelling. Ten English families have reviewed combinations. Other spellings open in the editable dictionary checker. Root selections open the root notebook. |
| Care offered expansion with no extra row | Only families with more than three alternatives offer expansion. Fixed parts have no dropdown. |
| Filtered idioms offered ineffective expansion | Only a truncated list offers expansion. Filtered matches are shown in full. |
| Global search missed moon | Both views use the same 14 English and Italian records. Language, pronunciation, saved IDs and links to the expression follow the selected record. |
| Search history opened all activity | Dictionary history lists searches only. A separate link opens all activity with category filters. Both retain date filtering and privacy controls. |
| Demo editions | All chapters, prompts and train lessons are available offline. Adding or removing an edition only changes shelf membership. Existing bookmarks are preserved. |
| Short daily cycle | Daily issues rotate through distinct bundled entries with definitions, examples and origins. The sequence preserves 25–28 December 2026. Earlier dates can differ from the previous four-day cycle. |

The books and exercises are curated offline content. There is no payment service or live publishing feed. Open-source credits remain informational.

## Categories follow-up

The 1.0.0-debug build beginning 2c51e91a returned no result for Geography → archipelago. The follow-up replaces all ten sets of lookup prompts with directly accessible entries. See functional-audit.md and verification.md. The two PNGs under before/ in the subject archive belong to the earlier build.

## Help and credits follow-up

The former informational credits paragraph is now a searchable module directory. Verified 135 distinct sorted module coordinates in the packaged debug asset. FAQ search for “aligned” found the reading guide through its steps and Open Reading Library reached the bookshelf. The sidebar path Privacy & support → Help & about also opened the intended page. Earlier captures in the support archive are under before/. No exhaustive claim about all routes follows from these checks.
