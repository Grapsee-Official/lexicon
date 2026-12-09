# Lexora — Native Experience Reconstruction

Branch: `feature/native-experience-reconstruction` (from `main` `dddb0dc2`).
Protected: `pilot/iberian-deterministic`, `phase1/controlled-validation`,
`experiments/translation-engine/`, C++ engine, ETL, schemas, signing.

## Documents

- `MIGRATION_MATRIX.md` — every existing route and all 67 registry entries → disposition
- `ARTWORK_REGISTRY.md` — asset inventory, slot allocations, commissioning briefs
- `SERVICE_CONTRACT.md` — versioned translation/application-service contract proposal
- `fixtures/translation-contract-v1.json` — 10 UI-validation fixtures (never production results)
- `ACCEPTANCE.md` — deliverable matrix, CI evidence, resulting counts, limitations

## Information architecture (result)

```
Principal (floating capsule dock, 5 positions):
  Home · Dictionary · Search (raised centre seal) · Collections · Explore (compass)

Entry points outside the dock:
  Hamburger (top-left)  → Sidebar: language/device, privacy, preferences
  Avatar (top-right)    → Profile: local identity, languages, activity summary

Contextual (no dock): Selected Text Companion, Share Inbox,
  Device Passage Translation, Text Handoff & Return
```

- `MORE` remains only as a deprecated route/tab alias (history, launch extras,
  persisted values keep resolving) → routes to Explore.
- The internal 67-entry `FamilyEntry` registry remains for Help/source-word
  selection; its user-facing directory link was removed from Explore.
- Nested destinations stay nested (word sections/actions, study-list detail,
  reader/writing sub-flows); linguistic properties are sections/components of
  Word Detail, not pages.

## Validation (GitHub Actions only)

This assignment deliberately uses CI for all builds — no local SDK/Gradle/Xcode.

```bash
# Full native visual QA (Android+iOS compiles, 50 captures/theme-set, artwork checks)
gh workflow run native-visual-qa.yml --ref feature/native-experience-reconstruction
gh run watch <run-id>            # or: gh run view <run-id>
# Artwork/source parity (fast, no build):
python3 scripts/check_countryside_art.py
```

Notes:
- Dispatch **one** visual-QA run at a time: the workflow concurrency group cancels
  superseded runs.
- iOS capture failures `blank white app canvas` are a known simulator paint race
  (also affects unmodified screens on `main`); the quality gate is never lowered —
  re-dispatch instead.
- CI compilation + simulator captures are **not** physical-device testing.
  Android branded/`lexicon_screen` extras: `explore`, `profile`, `sidebar`,
  `selected_text` (plus legacy `more` alias).
