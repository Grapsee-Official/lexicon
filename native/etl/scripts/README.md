# Lexicon offline language-pack ETL

The canonical corpus source is Wiktionary, extracted with [Wiktextract](https://github.com/tatuylonen/wiktextract). The native app currently declares 36 translation targets plus English. The ETL language registry matches that exact list, including Icelandic, Irish, Welsh, Scottish Gaelic and Urdu. Norwegian Bokmål/Nynorsk and Mandarin source codes are retained within their respective grouped packs.

## Build from a pinned extract

1. Obtain a dated English Wiktionary dump or a corresponding complete JSONL extract. Record the upstream snapshot URL and date; preserve Wiktionary attribution and applicable license terms. Do not use generated placeholder dictionaries.
2. Follow the upstream Wiktextract instructions to extract the chosen dump into JSONL (for current versions the CLI is `wiktwords`). The English edition produces glosses in English even for non-English headwords.
3. Install the pinned project's Python dependencies, then run:

```sh
python3 -m pip install -r native/etl/scripts/requirements.txt
python3 native/etl/scripts/etl_pipeline.py \
  --input /path/to/words.jsonl.gz \
  --output /path/to/pack-output \
  --source-url 'PINNED_UPSTREAM_DUMP_URL' \
  --source-date YYYY-MM-DD \
  --require-all --minimum-words 1
python3 native/etl/scripts/validate.py --db-dir /path/to/pack-output
```

The minimum above is a presence gate, not a meaningful release-quality threshold. Set per-release word-count thresholds after reviewing the actual licensed corpus. Omit `--require-all` only for partial development fixtures. The manifest always records missing languages and actual counts.

## What the builder produces

- Per-language SQLite FTS5 databases compressed with Zstandard level 19.
- Source-faithful definitions, phonetics, examples, synonyms, antonyms, etymology and sense-labelled translations. Duplicate word/POS records merge their content instead of dropping later senses.
- Each word's source title, source language code and Wiktionary page URL; input SHA-256 and snapshot metadata in the manifest.
- Unicode NFC keys, casefolded lookup keys and checksums; SQLite, FTS and foreign-key integrity validation before publishing.
- JSONL and gzip streams are processed incrementally rather than loading a multi-gigabyte corpus into memory. Legacy JSON arrays remain supported for small fixtures.

## Limits and packaging

These are dictionary databases, not an arbitrary-sentence translation engine. No inferred pivot translation is manufactured. A manifest can show 37 nonempty language files without proving comprehensive linguistic coverage. The apps still need a verified pack installation/query integration; the C++ engine currently expects its separate hash/DAWG files. No production corpus is included by this change.

See Wikimedia's [Terms of Use](https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use) for attribution and licensing obligations before bundling the real dataset.

## Native catalog staging

```sh
python3 native/etl/scripts/stage_native_packs.py --packs /path/to/pack-output --output /path/to/native-catalog
```

The staging tool checks each pack's declared identity, compressed hash, exact decompressed size, row counts and database integrity before assembling a single indexed `lexicon.sqlite` and `catalog.json`. It preserves translations, source URLs and distinct language membership for identically spelled words. Production staging requires the full coverage gate and pinned source metadata; `--allow-partial` creates an explicitly development-only catalog. The tool stages data only, not native app assets. Native readers and actual corpus bundling are separate integration work.

## Tests

```sh
python3 -m unittest discover -s native/etl/scripts -p 'test_*.py' -v
```

Tests use a small synthetic fixture only to validate the extraction and packaging contracts; they are not dictionary content.

## Local application packaging

Native catalog v2 replaces the staging FTS5 index with a single FTS4 Unicode index (including usage examples), compatible with older Android system SQLite. Language browsing uses indexed normalized spelling. Install the verified catalog into both application source trees before a native build:

```sh
python3 native/etl/scripts/package_native_catalog.py --catalog /path/to/native-catalog
```

The command validates the manifest, checksums, schema and coverage. Generated databases and manifests are ignored by Git; the packaged application must be built after staging. Partial catalogs require explicit `--allow-development` and are not production dictionaries. No corpus is downloaded by this command.
