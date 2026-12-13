# Lexora — Artwork Registry (Stage A baseline)

> **Current installation** — [18 paired watercolor scenes and file inventory](WATERCOLOR_HANDOFF.md). The tables below preserve the pre-installation audit. The checker now validates both paint and ill assets.

Source audit: existing directories inspected 2026-12-09. Guardrail:
`python3 scripts/check_countryside_art.py` → *“10 native screen families, 68 matched
countryside illustration variants, both day/night heroes”* (validates `ill_*` twins only).

## Inventory

| Directory | Files | Installed | Notes |
|---|---:|---:|---|
| `artwork/approved-watercolors/` | 1 (README) | ~0 MB | **No paintings installed.** The 10 planned `paint_light_<scene>` masters listed there are absent everywhere; loaders fall back to traced `ref_*` vectors, then `ill_*` rasters. |
| `All real art/` | 12 PNG + README | 29.5 MB | Masters incl. `Moonlit Cottage Storybook Vignette.png` (1536×1024) = installed `hero_dark`. |
| `artwork/reference-svg-light/` / `-dark/` | 48 / 33 | 19.4 / 15.6 MB | Traced vectors (dark set is inferred treatments, not approved dark paintings). |
| `artwork/vector/` | 8 | 0.3 MB | Heritage frontispiece JSON (85 scenes), sprigs, nocturne fireflies. |
| Android `res/drawable-nodpi/` | 105 | 49.5 MB | 103 PNG + 2 WebP; decoded est. ~124 MB if all resident. |
| Android `res/drawable/` | 102 XML | 40.1 MB | 96 `ref_*` vectors + `heritage_nav_*` icons (+ new `heritage_nav_explore`). |
| iOS `Assets.xcassets/` | 410 files / 199 imagesets | 89.6 MB | 103 PNG sets + 96 SVG `ref-*` sets. |
| iOS `Resources/` | 35 | 14.3 MB | Hardlinked duplicates of a subset + 5 font files. |

Known duplication (shipped-size risk, pre-existing): `hero_dark.png` ×4 copies,
`cat_home_*` masters ×3. No action in this assignment (asset-size stage only).

## Slot allocations (benchmark screens)

| Slot | Light | Dark | Verdict |
|---|---|---|---|
| Explore hero (interim) | `HeritageFrontispiece(58)` coded scene over paper (existing More header) | same, night palette | ⚠️ Interim. Landscape stone-bridge/crossroads master **missing** — see brief 4.1. Closest rasters: `ill_hero_bridge` (portrait 418×670), `ill_banner_bridge` (420×182). |
| Explore hero (moonlit candidate) | — | `hero_dark` (1536×1024, approved `Moonlit Cottage Storybook Vignette`) | ✅ Exact emotional match for the night brief when the landscape master arrives. |
| §A Bridge/letters | `ill_banner_bridge` / `ill_hero_bridge` | `-dark` twins (blue duotone) | ⚠️ Partial — no bridge+letters painting. Brief 4.2. |
| §B Dictionaries/pressed flowers | `ill_books_daisies` (380×222) | `ill_books_daisies_dark` | ⚠️ Interim. Brief 4.3. |
| §C Writing desk/window | `ill_tpl_write` (370×152, opaque rect) | `ill_tpl_write_dark` | ⚠️ Partial — no desk/window. Brief 4.4. |
| §D Open book/riverside | `ill_open_book_meadow` (308×220) | `-dark` twin | ⚠️ Partial — no river. Brief 4.5. |
| §E Study garden/cards | `ill_col_studylist` (280×220) | `-dark` twin | ⚠️ Partial — no flashcards motif. Brief 4.6. |
| Sidebar | *none allocated* — `lexicon_mark` + coded `LeafSprig/BotanicalSprig` only | `lexicon_mark_dark` | ✅ By design (restraint). Optional vignette 4.7 — recommended skip. |
| Profile avatar | `avatar_default` 256² | `avatar_dark` 256² | ✅ Approved pair, already used. Library-card art optional/missing (4.8) — card stays typographic. |
| Selected Text Companion | coded `TranslationWorkshopArtwork(.selection)` 84dp | night palette | ⚠️ Placeholder strokes, not a painting. Brief 4.9. |

Important: `ill_*_dark` twins are blue duotones, **not** authored night paintings.
Dark-mode signature slots must use `hero_dark`-class art or new commissions.

## Missing-asset commissioning briefs (approved-watercolors convention)

New pairs: Android `paint_light_<scene>.webp` in `drawable-nodpi`, iOS
`paint-light-<scene>.imageset`, each with a **separately painted** dark twin
(≥1536×1024 master for heroes, ~1200×640 for section art, transparent RGBA,
naturally feathered edges, no text/UI/chrome). Extend `check_countryside_art.py`
or name new pairs `ill_<scene>[_dark]` so existing twin validation covers them.

1. `explore_hero` — landscape crossroads: honey-stone cottage, single-arch stone
   bridge over stream, forking lane, wildflowers, distant church spire; night twin
   with moon, golden windows, reflections, fireflies.
2. `explore_bridge_letters` — bridge parapet with sealed letters/wax packet.
3. `explore_dictionaries` — clothbound dictionaries, pressed flower between pages.
4. `explore_writing_desk` — desk under cottage window, quill/inkwell/manuscript.
5. `explore_open_book_riverside` — open book on stone bank, slow river, bridge upstream.
6. `explore_study_garden` — garden study corner, legible fanned flashcards (no text needed).
7. `companion_header` — wide strip (~1400×420): open book, highlighted passage
   ribbon, quill; lamplit night twin.
8. Optional: `profile_library_card` bookplate (~1000×500); sidebar interior — skip recommended.

Also backfill the 10 already-specified `paint_light_*` scenes whose pack folder is empty.

## Contaminated crops — do not reuse as-is

`ill_hero_books(+_dark)`, `ill_hero_notes` (status/tab-bar chrome baked in),
`ill_wotd_solitude` (bookmark UI icon), Android-only `home_night_reference.webp`
(black tab-bar remnant), `home_night_daily_reference.webp` (left ~45% black void),
`ill_note_lantern` (opaque black corner discs).

## Cropping rules

Render `ill_*` with `ContentScale.Fit`; feathered alpha reaches the frame edges —
never hard-crop further. `paint_light_*` masters must never receive gradient masks
(loaders already bypass masking for them). `paper_texture` (512², fully opaque)
is light-mode only, used full-bleed at low opacity.
