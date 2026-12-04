# Lexora deterministic Iberian engine — Stage A (experimental)
Baseline: f8f86a93e70c87aa994012392e314c777a3330ff. Dedicated branch: pilot/iberian-deterministic. No release, main changes or Phase 1 closure.

Actual isolated native C++17 runtime, strict length-delimited C ABI v1, NFC/casefold with original byte offsets, resource loading, typed clause representation, bounded lexical lattice, grammatical constraints, explicit sense transfer, target agreement, multiword surface recognition, punctuation reconstruction and fail-closed diagnostics. No network, models, probability scores, external taggers or new runtime dependencies. Existing vendored utf8proc 2.9.0 (Unicode 15.1, MIT; native/cpp/third_party/utf8proc/LICENSE.md) and existing Unicode code are reused without edits.

**Stage A only.** The original engineering smoke forms are deliberately tiny and explicitly development-only. The runtime is not a general translator, a complete morphological analyzer, a full syntactic parser or a validated lexical-sense resolver. No third-party bilingual data is imported; licensing qualification and real morphology/grammar resource compilation are Stage B. The loader rejects non-fixture scopes to prevent accidental production use. No human quality claim. No frozen acceptance data changed or used for fixture tuning. Portuguese is Brazilian Portuguese; Spanish locale selection pending broader linguistic evaluation. Current grammar: explicit subject pronoun, optional negative, finite verb, optionally determiner+noun+postnominal adjective, one sentence, limited punctuation. Inflected surfaces are indexed rather than automatically deriving paradigms. No subordinate clauses, arbitrary named entities, numerals, free subject omission, clitics, contractions, general idiom transfer or semantic context. Candidate outputs are not accepted translations. Unknowns, unresolved source parses and target realizations abstain; no source-copy fallback.

Build from repository root:
```sh
cmake -S experiments/translation-engine -B /tmp/lexora-stage-a -DCMAKE_BUILD_TYPE=Release
cmake --build /tmp/lexora-stage-a --parallel
ctest --test-dir /tmp/lexora-stage-a -V
/tmp/lexora-stage-a/lexora_translate experiments/translation-engine/fixtures/smoke es pt-BR 'Yo leo el libro nuevo.'
/tmp/lexora-stage-a/lexora_translate experiments/translation-engine/fixtures/smoke pt-BR es 'Eu leio o livro novo.'
```
CLI emits JSON, exit 0 candidate, 3 abstention, 2 input/resource/internal error. C ABI owns immutable engine and individually allocated results, and returns no exception through C. No runtime file downloads. Result offsets refer to original UTF-8 input, features enums use the order in engine.hpp. Resource rows are UTF-8 tab-separated: language, sense ID, POS, person, number, gender, tense, surface. Manifest fields are exact; labels are not a cryptographic authenticity guarantee. Target generation resolves by sense ID and grammatical features, not word string replacement. Rules are hard-coded Stage A grammar, not yet a separately compiled grammar language. All future packs require a signed manifest, version/hash/provenance validation and licensing review before release. CI evidence is development-only.

## Validation boundaries
The frozen evaluator consumes all 4,024 Iberian v4 rows from Phase 1 run 47303376564, artifact 15825471480, without filtering any input. It invokes the native CLI twice per row and reports candidate coverage, abstentions, invalid inputs and exact-reference diagnostics. No rule development uses these historical rows. Their Portuguese locale is not independently certified pt-BR. New evaluator-controlled locked data and actual bilingual ratings are still pending; historical rows are not a fresh acceptance holdout.
CI also cross-compiles static C ABI archives for Android API 24 arm64 and iOS 16 arm64. Compilation does not prove application integration, device execution or Swift/JNI behaviour. Both native app codebases are unchanged.
