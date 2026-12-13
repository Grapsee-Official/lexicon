# Astra — pass-2 finish list (from engineering review, 2026-12-13)

Your first 18 pairs are committed (`4113c241`) and CI-verified. The follow-up
pass in this worktree is **not committed yet** because
`python3 scripts/check_countryside_art.py` currently fails. Finish these
items, re-run the checker until it passes, then leave the tree for a
review/commit/CI round. Do not commit yourself.

## 1. Generate/install 4 missing scenes (light + dark twins, all 3 stores)

Same conventions as pass 1: PNG master in `artwork/approved-watercolors/`,
WebP twin in `native/android/.../drawable-nodpi/`, PNG image set in
`native/ios/Lexicon/Assets.xcassets/`. Section-art size 1200×640 unless the
slot says otherwise. No text, feathered transparent edges, dark = separately
painted night twin.

| Scene (paint_light_* / paint_dark_*) | Used by | Subject guidance |
|---|---|---|
| `collection_notes` | Collections quad "My Notes" (`ill_col_notes` → `collection-notes`) | Notes/books still life matching the other quad cards: open notebook, pencil, reading glasses, soft daylight / lamplight |
| `detail_hero` | `CountrysideComponents` Dictionary header when subtitle blank (`detail-hero`) | Dictionary-entry hero: open dictionary on a wooden desk with flowers/window light (match dictionary_hero family) |
| `result_quote` | Quote banner "Discover the beauty in every word." (`result-quote`) | Wide quiet quote banner art: open book among wildflowers, no text |
| `template_travel` | Quick Templates travel card (`template-travel`) | Travel-journal still life: map-less journal, compass, satchel — no text |

All other checker-expected scenes already have assets from your pass.

## 2. Fix unresolved `ill_col_` image references

The checker flags these literals:
- Android `native/android/.../CountrysideScreens.kt:253` —
  `"collection-" + spec.art.removePrefix("ill_col_")`
- iOS `native/ios/Lexicon/Screens/CountrysideScreens.swift:284` —
  `art.replacingOccurrences(of: "ill-col-", with: "collection-")`

Rework the mapping so no bare `ill_col_`/`ill-col-` literal remains as a
"reference" (e.g. build the prefix without the literal, or map via an
explicit table), while keeping the same runtime behaviour.

## 3. Verify

```
python3 scripts/check_countryside_art.py
```
Must end with both parity lines, including
`Validated N watercolor pairs across PNG masters, Android and iOS.`
Also visually check the 4 new pairs (no text, no hard edges, night twins are
repainted, not filters) and add them to `Lexora-restored.jpg` if convenient.

## Notes from review (no action needed)

- Your WOTD changes sit cleanly on top of the accessibility tap fix — keep it.
- Keep existing fallbacks; no masks/recoloring of night paintings.
- Engineering dependencies waiting on this pass: Explore Flashcards
  dead-end fix and "View details" fallback (both in files you touched).
