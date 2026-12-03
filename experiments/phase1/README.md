# Lexora Phase 1 (isolated branch only)

Baseline: 399172c9d870c8c0b79416a1a97829f99cfe7c0d.
No production release, merge, overlay, or external translation API.

- Android instrumentation: controlled ActivityScenario host for public PROCESS_TEXT and SEND, including writable/read-only results, clipping and Share; not third-party or physical-device compatibility.
- Corpus: run from repository root after installing native/etl/scripts/requirements.txt:
  python experiments/phase1/corpus_probe.py --out /tmp/lexora-phase1 --raw /tmp/enwiktionary.jsonl.gz
  Downloads the current upstream raw dump (several GB), samples 3,000 source records per language across the full stream, runs the unchanged ETL, verifies at least 1,000 entries per pack, builds a development-only native catalog, and records data/latency reports. Upstream date, URL and checksum are preserved. Source sample is CC BY-SA/GFDL, with per-entry contributor provenance; do not redistribute as a production catalog until attribution and license review.
- Unicode: compile and run unicode_probe.cpp with native/cpp/src/unicode.cpp and official Unicode NormalizationTest.txt. Nonzero exit indicates conformance defects, not runner failure if a summary is present.
- CI CPU, memory, SQLite timings and emulator tests do not substitute for Moto G or physical iPhone tests.
- Human translation-quality and real host/device acceptance remain pending until independently evidenced.
