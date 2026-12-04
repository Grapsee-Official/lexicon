#!/usr/bin/env python3
"""Build source-attributed offline SQLite language packs from Wiktextract JSONL.

The production path streams records, uses bounded memory and merges duplicate
word/language/POS records without dropping genuine glosses or translations.
No synthetic words, translation guesses or corpus-completeness claims.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import sqlite3
import tempfile
import unicodedata
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import quote

import zstandard as zstd
from wiktextract_records import (
    SUPPORTED_LANGUAGES, WordEntry, clean_entry, iter_entries, normalize_nfc, unique,
)

SCHEMA_VERSION = 2
SCHEMA = Path(__file__).resolve().parents[2] / "cloud" / "schema" / "lexicon_sqlite.sql"

def strip_diacritics(text: str) -> str:
    """Legacy accent fallback: same Latin-base policy as C++ unicode.cpp.

    Never remove Arabic/Indic/Thai combining marks. This is a search key,
    not an identity or a language-independent equivalence relation.
    """
    out = []
    latin = False
    for c in unicodedata.normalize("NFD", text):
        mark = unicodedata.category(c) in ("Mn", "Mc", "Me")
        if not mark:
            cp = ord(c)
            latin = (ord("A") <= cp <= ord("Z") or ord("a") <= cp <= ord("z")
                     or 0x00C0 <= cp <= 0x024F or 0x1E00 <= cp <= 0x1EFF)
        if not (latin and mark):
            out.append(c)
    return unicodedata.normalize("NFC", "".join(out))

def catalog_accent_key(text: str, language_code: str) -> str:
    """Language-scoped optional fallback; Mandarin romanization carries tones.
    Preserve all marks for zh, including cmn records grouped into that pack.
    This field must never be used for unique identity or automatic replacement.
    """
    return unicodedata.normalize("NFC", text) if language_code == "zh" else strip_diacritics(text)


def parse_wiktextract_json(input_path: str) -> dict[str, list[WordEntry]]:
    """Compatibility helper for small test fixtures. Production uses iter_entries."""
    result = {}
    for entry in iter_entries(input_path):
        result.setdefault(entry.code, []).append(entry)
    return result

def validate_entries(words: list[WordEntry]) -> list[WordEntry]:
    result = []
    for entry in words:
        try:
            result.append(clean_entry(entry))
        except ValueError:
            pass
    return result

def merge_entries(old: WordEntry, new: WordEntry) -> WordEntry:
    for name in ("definitions", "synonyms", "antonyms", "examples", "translations"):
        setattr(old, name, unique(getattr(old, name) + getattr(new, name)))
    old.etymology = "\n\n".join(unique(t for t in [old.etymology, new.etymology] if t))
    old.phonetic = " · ".join(unique(t for t in [old.phonetic, new.phonetic] if t))
    return old

def deduplicate(words: list[WordEntry]) -> list[WordEntry]:
    merged = {}
    for entry in words:
        if entry.id in merged:
            merge_entries(merged[entry.id], entry)
        else:
            merged[entry.id] = entry
    return list(merged.values())

def encode(value) -> str:
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"))

def open_pack(path: Path, code: str) -> sqlite3.Connection:
    conn = sqlite3.connect(path)
    conn.executescript(SCHEMA.read_text(encoding="utf-8"))
    # Staging packs must be self-contained single files before compression.
    conn.execute("PRAGMA journal_mode=DELETE")
    conn.execute("PRAGMA synchronous=NORMAL")
    conn.executemany("INSERT OR REPLACE INTO manifest(key,value) VALUES(?,?)",
                     [("language_code", code), ("schema_version", str(SCHEMA_VERSION))])
    return conn

def store(conn: sqlite3.Connection, word: WordEntry) -> None:
    previous = conn.execute(
        "SELECT definitions, synonyms, antonyms, examples, etymology, phonetic FROM words WHERE id=?",
        (word.id,)).fetchone()
    lists = [word.definitions, word.synonyms, word.antonyms, word.examples]
    if previous:
        lists = [unique(json.loads(previous[n]) + value) for n, value in enumerate(lists)]
        etymology = "\n\n".join(unique(t for t in [previous[4], word.etymology] if t))
        phonetic = " · ".join(unique(t for t in [previous[5], word.phonetic] if t))
    else:
        etymology, phonetic = word.etymology, word.phonetic
    definitions, synonyms, antonyms, examples = map(encode, lists)
    conn.execute("""
        INSERT INTO words(id,word,phonetic,part_of_speech,definitions,etymology,
                          synonyms,antonyms,examples,language,word_nfc,word_no_diacritics)
        VALUES(?,?,?,?,?,?,?,?,?,?,?,?)
        ON CONFLICT(id) DO UPDATE SET
            phonetic=excluded.phonetic, definitions=excluded.definitions,
            etymology=excluded.etymology, synonyms=excluded.synonyms,
            antonyms=excluded.antonyms, examples=excluded.examples
    """, (word.id, word.word, phonetic, word.part_of_speech, definitions,
          etymology, synonyms, antonyms, examples, word.language,
          normalize_nfc(word.word), catalog_accent_key(word.word, word.code)))
    conn.execute("INSERT OR REPLACE INTO word_lookup(id,folded) VALUES(?,?)",
                 (word.id, unicodedata.normalize("NFC", word.word.casefold())))
    conn.execute("INSERT OR IGNORE INTO word_sources(word_id,source_language,page_title,page_url) VALUES(?,?,?,?)",
                 (word.id, word.source_language, word.source_title,
                  "https://en.wiktionary.org/wiki/" + quote(word.source_title.replace(" ", "_"), safe="")))
    conn.executemany("""
        INSERT OR IGNORE INTO translations(word_id,target_language,source_language,translated,transliteration,sense)
        VALUES(?,?,?,?,?,?)
    """, [(word.id, t.code, t.source_language, t.word, t.roman, t.sense) for t in word.translations])

def finish_pack(conn: sqlite3.Connection) -> tuple[int, int]:
    counts = (conn.execute("SELECT count(*) FROM words").fetchone()[0],
              conn.execute("SELECT count(*) FROM translations").fetchone()[0])
    conn.executemany("INSERT OR REPLACE INTO manifest(key,value) VALUES(?,?)",
                     [("word_count", str(counts[0])), ("translation_count", str(counts[1]))])
    conn.commit()
    if conn.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
        raise RuntimeError("SQLite integrity_check failed")
    if conn.execute("PRAGMA foreign_key_check").fetchone():
        raise RuntimeError("Dangling translation or source row")
    conn.execute("INSERT INTO words_fts(words_fts,rank) VALUES('integrity-check',1)")
    conn.commit()
    return counts

def create_sqlite_db(db_path: str, words: list[WordEntry], lang_code: str):
    conn = open_pack(Path(db_path), lang_code)
    try:
        for word in words:
            store(conn, word)
        finish_pack(conn)
    finally:
        conn.close()

def compress_zstd(input_path, output_path):
    compressor = zstd.ZstdCompressor(level=19, threads=-1)
    with open(input_path, "rb") as source, open(output_path, "wb") as output:
        compressor.copy_stream(source, output)

def digest(path) -> str:
    result = hashlib.sha256()
    with open(path, "rb") as source:
        while chunk := source.read(1024 * 1024):
            result.update(chunk)
    return result.hexdigest()

def run_pipeline(input_path: str, output_dir: str, *, require_all=False, minimum_words=1,
                 source_url="", source_date=""):
    if minimum_words < 1:
        raise ValueError("minimum_words must be positive")
    destination = Path(output_dir)
    destination.mkdir(parents=True, exist_ok=True)
    # Files are published only after all integrity and coverage gates pass.
    with tempfile.TemporaryDirectory(prefix=".lexicon-etl-", dir=destination) as temporary:
        stage = Path(temporary)
        connections = {}
        seen = 0
        rejects = Counter()
        counts = {}
        try:
            for entry in iter_entries(input_path):
                seen += 1
                try:
                    clean_entry(entry)
                except ValueError as error:
                    rejects[str(error)] += 1
                    continue
                if entry.code not in connections:
                    connections[entry.code] = open_pack(stage / f"lexicon_{entry.code}.db", entry.code)
                store(connections[entry.code], entry)
                if seen % 5000 == 0:
                    for conn in connections.values():
                        conn.commit()
                if seen % 100000 == 0:
                    print(f"Processed {seen:,} records", flush=True)
            for code, conn in connections.items():
                counts[code] = finish_pack(conn)
        finally:
            for conn in connections.values():
                conn.close()
        if not counts:
            raise RuntimeError("No valid dictionary entries were extracted")
        missing = sorted(set(SUPPORTED_LANGUAGES) - set(counts))
        below_minimum = sorted(code for code, (words, _) in counts.items() if words < minimum_words)
        if require_all and (missing or below_minimum):
            raise RuntimeError(f"Coverage gate failed. Missing: {missing}; below {minimum_words} words: {below_minimum}")
        manifest = {
            "version": SCHEMA_VERSION,
            "generated_at": datetime.now(timezone.utc).isoformat(),
            "source": {
                "input_sha256": digest(input_path), "url": source_url, "snapshot_date": source_date,
                "edition": "enwiktionary",
                "attribution": "Wiktionary contributors; see each entry's word_sources page.",
                "license_reference": "https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use",
            },
            "coverage": {
                "expected_language_codes": list(SUPPORTED_LANGUAGES),
                "missing_language_codes": missing,
                "minimum_words_per_language": minimum_words,
                "below_minimum": below_minimum,
                "coverage_gate_passed": not missing and not below_minimum,
                "meaning": "Counts and presence only; not proof of linguistic completeness.",
            },
            "records_seen": seen,
            "rejections": dict(rejects),
            "languages": [],
        }
        for code, (words, translations) in sorted(counts.items()):
            db = stage / f"lexicon_{code}.db"
            packed = db.with_suffix(".db.zst")
            compress_zstd(db, packed)
            manifest["languages"].append({
                "language_code": code, "language_name": SUPPORTED_LANGUAGES[code],
                "file": packed.name, "sha256": digest(packed), "file_size_bytes": packed.stat().st_size,
                "uncompressed_size_bytes": db.stat().st_size,
                "word_count": words, "translation_count": translations, "schema_version": SCHEMA_VERSION,
            })
        manifest_path = stage / "manifest.json"
        manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        for item in manifest["languages"]:
            os.replace(stage / item["file"], destination / item["file"])
        os.replace(manifest_path, destination / "manifest.json")
        print(f"Built {len(counts)} language packs from {seen:,} records; rejected {sum(rejects.values()):,}.")
        print(f"Coverage: {len(counts)}/{len(SUPPORTED_LANGUAGES)}; missing {missing}")
        return manifest

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", required=True, help="Wiktextract JSONL, JSONL.gz or small legacy JSON array")
    parser.add_argument("--output", required=True)
    parser.add_argument("--require-all", action="store_true", help="Fail without every declared source/target language")
    parser.add_argument("--minimum-words", type=int, default=1, help="Minimum per language for coverage gate")
    parser.add_argument("--source-url", default="", help="Pinned upstream dump URL")
    parser.add_argument("--source-date", default="", help="Upstream snapshot date (YYYY-MM-DD)")
    args = parser.parse_args()
    run_pipeline(args.input, args.output, require_all=args.require_all,
                 minimum_words=args.minimum_words, source_url=args.source_url, source_date=args.source_date)
