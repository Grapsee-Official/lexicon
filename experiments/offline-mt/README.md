# Multilingual offline MT evaluation

This isolated benchmark leaves the deterministic research pilot and production apps unchanged.
Run the Offline MT comparison workflow from the benchmark branch. Only GitHub Actions
results count as validation. Test data never goes to a translation API.

## Coverage and quality

* The SDK supplies the Android language inventory. Argos uses the pinned
  [package index](https://github.com/argosopentech/argospm-index/tree/ff90de60728f7c1338ff6b75974e4c89b2442d22).
  Test every ordered pair of distinct codes. Prefer direct Argos packs and
  otherwise use English, reusing the first translation of each identical input.
  These are Argos-distributed CTranslate2 weights. Do not infer OPUS-MT provenance.
* Use [FLORES-200](https://github.com/facebookresearch/flores) devtest rows
  18, 252, 488, 739 and 990 (one-based) in every direction. This deliberately
  small screen detects failures and gives directional quality signals. It cannot
  certify a language. Keep empty outputs and failures visible. An identical
  translation is flagged as a copy because some legitimate outputs are identical.
  Compare mean chrF2 only on the intersection of successful routes. Higher is better.
* Norwegian Bokmål maps to Norwegian for matching. Brazilian Portuguese and generic
  Portuguese share one FLORES reference, so this test cannot assess regional
  differences. Simplified and traditional Chinese use separate references.
  All mappings are in matrix.py. Additional language codes require explicit mapping.
* The separate SHA-locked frozen fixture contains 4,024 Spanish/Portuguese examples.
  It has 2,024 FLORES rows. Do not pool these into the multilingual mean.
  The frozen report includes chrF2 and case-sensitive BLEU with default 13a tokenization.
  Inspect outputs as plain text, as corpus text may resemble spreadsheet formulas.

## Interpretation

ML Kit runs on an Android emulator after provisioning, force-stop, disabling network
and checking active connectivity. Its size is the change in app data after provisioning
the inventory. Its frozen run samples process PSS every 50 rows. Argos runs
in a Linux network namespace without network access. Its model sizes are compressed
archives. Its memory is peak process RSS. The Argos adapter uses the Argos tokenizer
and CTranslate2 int8 with two CPU threads and beam size four, one corpus row per
translation, without the full Python sentence segmentation pipeline. Matrix timing
sums both legs and excludes loading Argos weights. ML Kit may lazily load weights.
Do not rank phone performance from these different environments.

## Release gates

Before shipping, verify the [ML Kit terms](https://developers.google.com/ml-kit/language/translation/translation-terms)
and attribution requirements or obtain redistribution clearance for every selected
Argos pack and dependency. Index or runtime licenses alone do not clear weights.
Record blinded independent bilingual review and physical Android and iOS results
including download/delete, cold restart in airplane mode, missing packs, low storage,
latency percentiles, peak memory and thermal behavior. None is implied by a CI pass.
