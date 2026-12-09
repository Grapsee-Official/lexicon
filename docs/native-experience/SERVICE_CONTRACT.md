# Lexora — Application-Service & Translation Capability Contract (proposal v1)

Status: **proposal**, for coordination with the Stage B translation-engine engineer.
Nothing here is implemented against Stage B yet; UI work uses isolated fixtures only,
and mock results must never be presented as production translations.
Existing providers keep accurate provenance (recorded dictionary vs OS device passage
translator) and must not be misrepresented as the deterministic engine.

## Request

```jsonc
{
  "contract": "lexicon.translation-request",
  "version": 1,
  "input":   { "text": "…", "sourceCode": "en", "targetCode": "bn",
               "granularity": "word|phrase|sentence|passage|document",
               "operation":   "translate|define|explain|pronounce|synonyms|rewrite|proofread|paraphrase",
               "context":     null /* { "text": "…", "provenance": "reader-supplied" } — explicit only */ },
  "origin":  { "kind": "android-process-text|android-share|ios-open-in|ios-edit-menu|in-app", "writable": false }
}
```

## Result

```jsonc
{
  "contract": "lexicon.translation-result",
  "version": 1,
  "status": "success",              // exactly one — see table
  "provenance": {
    "kind": "recorded-dictionary",  // recorded-dictionary | deterministic-engine | device-passage | passage-words | none
    "engineVersion": null,          // Stage B fills this; never invented
    "resource": { "catalogKind": "bundled-catalog|imported|starter", "schemaVersion": 2, "sha256": null },
    "entryIds": [], "translationIdentities": []
    // device-passage instead: { "provider": "android-on-device|apple-translation",
    //                           "availability": "installed|needs-prepare|unsupported" }
  },
  "candidates": [ /* { text, languageCode, languageName, sense?, variant?, transliteration?, entryId?, translationIdentity? } — catalog order, NOT a ranking */ ],
  "segments": null,                 // passage-words only: [{ token, candidateEntryIds, uncovered }]
  "diagnostics": [],                // [{ "code": "…", "messageKey": "…" }] — UI owns copy
  "handoff": { "mode": "writable-replaceable|read-only|copy-share", "originalExactMatch": false }
}
```

**Forbidden fields:** `confidence`, `score`, `probability`, `modelConfidence`.
Deterministic processing reports explicit abstention/ambiguity instead of invented scores.
OCR/language-ID confidences belong to their own surfaces and are rejected fields here.

## Statuses

| Status | Meaning | Candidates |
|---|---|---|
| `success` | Defensible result for the specified pair | ≥1 |
| `partial-ambiguous` | Results exist; unresolved ambiguity (multiple sources/senses, absent senses, passage-words coverage <100% with uncovered tokens listed). Never silently pick. | ≥1 |
| `unsupported` | Pair/type not supported by the provider | ∅ |
| `missing-resource` | Resource absent/not prepared (no coverage, device pair needs download, share grant expired) | ∅ |
| `no-defensible-translation` | Resources present, processing completed, no exact/defensible result. Never fuzzy or word-by-word substitution. | ∅ |
| `processing-failure` | Exception/timeout/provider error (`diagnostics.code:"user-cancelled"` for explicit cancel) | ∅ |

## Capability honesty (today, before Stage B integration)

- Word/phrase: **recorded dictionary equivalents only**, exact match, ambiguity preserved (`studioLookup`).
- Sentence translation from the dictionary: **does not exist** (>512 chars refused for word lookup).
- Passage machine translation: OS on-device provider only (Android API 31+ installed pair /
  iOS 18+ Translation framework), availability-gated, separate provenance.
- Passage-words: token senses/recorded equivalents, explicitly not a whole-passage interpretation.

## Layering (target)

Native presentation (Compose/SwiftUI) → presentation state (existing ViewModels; explicit
loading/success/empty/unsupported/error + capability availability) → application contracts
(dictionary, translation, writing ops, resources, collections, privacy/persistence) →
linguistic infrastructure (C++ engine, SQLite catalogues, Stage B engine when approved) →
platform adapters (PROCESS_TEXT/share intents, iOS document handling, TTS/OCR/speech).
Screens must not call experimental translation code directly; they call the contract above.

## Offline resource honesty (§16)

Language Library must distinguish per language: planned / available / installed /
dictionary coverage / word-translation coverage / sentence-translation coverage /
unavailable / import-or-update required. A directory entry is never evidence of support.
Manifest, checksum and storage contracts are unchanged.

## Fixture set (UI validation only, both platforms)

`word-exact-success`, `word-ambiguous-source`, `word-ambiguous-senses`, `word-no-defensible`,
`passage-device-success`, `passage-missing-resource`, `passage-unsupported-pair`,
`passage-processing-failure` (+cancelled), `passage-words-partial`, plus presentation fixtures:
writable+exact (replace enabled), writable+case-mismatch (replace disabled with reason),
read-only (copy/share+return only), shared-text (no caller), shared-file pre-open gate /
post-extraction panel. Fixtures assert status, provenance kind, candidate identity set,
empty-candidate rule, and absence of forbidden confidence fields.

## Private Focus Mode (distinct from Quiet Artwork)

Not implemented; do not ship a decorative toggle. Requirements to validate with the
responsible engineer before activation: no unnecessary history recording, no persistent
storage of temporary contextual input, no sensitive text in logs/analytics, explicit
save/copy actions still honoured, current privacy state clearly communicated, engine
unaffected. Quiet Artwork remains a purely visual preference.
