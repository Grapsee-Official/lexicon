#!/usr/bin/env python3
"""Verify ETL packs and assemble a read-only SQLite catalog for native clients.

The catalog contains no invented entries and never silently treats a partial
development corpus as complete. All source attribution and senses survive.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import sqlite3
import tempfile
from pathlib import Path

import zstandard as zstd
from etl_pipeline import SCHEMA, SCHEMA_VERSION, digest
from wiktextract_records import SUPPORTED_LANGUAGES

CATALOG_VERSION = 2
CATALOG_SCHEMA = """
CREATE TABLE catalog_languages (
    code TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    word_count INTEGER NOT NULL CHECK(word_count > 0),
    translation_count INTEGER NOT NULL CHECK(translation_count >= 0)
);
CREATE TABLE catalog_word_languages (
    id TEXT PRIMARY KEY REFERENCES words(id) ON DELETE CASCADE,
    code TEXT NOT NULL REFERENCES catalog_languages(code),
    sort_key TEXT NOT NULL
);
CREATE INDEX idx_catalog_word_lang ON catalog_word_languages(code,sort_key,id);
CREATE TABLE catalog_language_registry (
    code TEXT PRIMARY KEY,
    name TEXT NOT NULL
);
CREATE TABLE catalog_metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL);
"""
WORD_COLUMNS = ("id,word,phonetic,part_of_speech,definitions,etymology,"
                "synonyms,antonyms,examples,language,word_nfc,word_no_diacritics,"
                "created_at,updated_at")
TABLE_COLUMNS = {
    "word_lookup": "id,folded",
    "word_sources": "word_id,source_language,page_title,page_url",
    "translations": "word_id,target_language,source_language,translated,transliteration,sense",
}

def validate_manifest(manifest, allow_partial):
    if manifest.get("version") != SCHEMA_VERSION:
        raise ValueError("Unsupported ETL manifest version")
    items = manifest.get("languages", [])
    if not isinstance(items, list) or not items:
        raise ValueError("No language packs declared")
    seen = set()
    for item in items:
        code = item.get("language_code")
        if code not in SUPPORTED_LANGUAGES or code in seen:
            raise ValueError(f"Unknown or duplicate language: {code}")
        seen.add(code)
        if item.get("file") != f"lexicon_{code}.db.zst":
            raise ValueError(f"Unexpected pack filename for {code}")
        if item.get("schema_version") != SCHEMA_VERSION:
            raise ValueError(f"Unsupported pack schema for {code}")
        for key in ("word_count", "file_size_bytes", "uncompressed_size_bytes"):
            if type(item.get(key)) is not int or item[key] <= 0:
                raise ValueError(f"Invalid {key} for {code}")
        if type(item.get("translation_count")) is not int or item["translation_count"] < 0:
            raise ValueError(f"Invalid translation count for {code}")
    missing = sorted(set(SUPPORTED_LANGUAGES) - seen)
    if not allow_partial:
        if missing or not manifest.get("coverage", {}).get("coverage_gate_passed"):
            raise ValueError(f"Coverage gate failed; missing languages: {missing}")
        source = manifest.get("source", {})
        if not source.get("url") or not source.get("snapshot_date"):
            raise ValueError("Production catalog requires pinned source URL and date")
    return items, missing

def extract(pack, raw, item):
    if pack.stat().st_size != item["file_size_bytes"] or digest(pack) != item["sha256"]:
        raise ValueError(f"Pack checksum/size mismatch: {pack.name}")
    written = 0
    with pack.open("rb") as source, raw.open("wb") as output:
        with zstd.ZstdDecompressor().stream_reader(source) as reader:
            while chunk := reader.read(1024 * 1024):
                written += len(chunk)
                if written > item["uncompressed_size_bytes"]:
                    raise ValueError(f"Pack exceeds declared size: {pack.name}")
                output.write(chunk)
    if written != item["uncompressed_size_bytes"]:
        raise ValueError(f"Decompressed size mismatch: {pack.name}")

def merge(conn, raw, item):
    code = item["language_code"]
    conn.execute("ATTACH DATABASE ? AS source_pack", (raw.resolve().as_uri() + "?mode=ro",))
    try:
        if conn.execute("PRAGMA source_pack.integrity_check").fetchone() != ("ok",):
            raise ValueError(f"Pack integrity check failed: {code}")
        if conn.execute("PRAGMA source_pack.foreign_key_check").fetchone():
            raise ValueError(f"Pack foreign keys invalid: {code}")
        metadata = dict(conn.execute("SELECT key,value FROM source_pack.manifest"))
        if metadata.get("language_code") != code or metadata.get("schema_version") != str(SCHEMA_VERSION):
            raise ValueError(f"Pack identity mismatch: {code}")
        words = conn.execute("SELECT count(*) FROM source_pack.words").fetchone()[0]
        translations = conn.execute("SELECT count(*) FROM source_pack.translations").fetchone()[0]
        if words != item["word_count"] or translations != item["translation_count"]:
            raise ValueError(f"Pack count mismatch: {code}")
        if conn.execute("SELECT count(*) FROM source_pack.word_lookup").fetchone()[0] != words:
            raise ValueError(f"Missing lookup keys: {code}")
        with conn:
            conn.execute("INSERT INTO catalog_languages VALUES(?,?,?,?)",
                         (code, SUPPORTED_LANGUAGES[code], words, translations))
            conn.execute(f"INSERT INTO words({WORD_COLUMNS}) SELECT {WORD_COLUMNS} FROM source_pack.words")
            for table, columns in TABLE_COLUMNS.items():
                conn.execute(f"INSERT INTO {table}({columns}) SELECT {columns} FROM source_pack.{table}")
            conn.execute("INSERT INTO catalog_word_languages SELECT id,?,folded FROM source_pack.word_lookup", (code,))
    finally:
        conn.execute("DETACH DATABASE source_pack")

def build_catalog(pack_dir, output_dir, *, allow_partial=False):
    pack_dir, output_dir = Path(pack_dir), Path(output_dir)
    if pack_dir.resolve() == output_dir.resolve():
        raise ValueError("Catalog output must differ from the ETL pack directory")
    manifest_path = pack_dir / "manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    items, missing = validate_manifest(manifest, allow_partial)
    output_dir.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix=".catalog-", dir=output_dir) as temp:
        temp = Path(temp)
        catalog = temp / "lexicon.sqlite"
        conn = sqlite3.connect(catalog, uri=True)
        try:
            conn.executescript(SCHEMA.read_text(encoding="utf-8"))
            conn.execute("PRAGMA journal_mode=DELETE")
            conn.executescript(CATALOG_SCHEMA)
            conn.executemany("INSERT INTO catalog_language_registry VALUES(?,?)", SUPPORTED_LANGUAGES.items())
            for item in sorted(items, key=lambda i: i["language_code"]):
                raw = temp / "pack.db"
                extract(pack_dir / item["file"], raw, item)
                merge(conn, raw, item)
                raw.unlink()
            info = {
                "catalog_version": CATALOG_VERSION,
                "schema_version": SCHEMA_VERSION,
                "source": manifest.get("source", {}),
                "source_manifest_sha256": digest(manifest_path),
                "language_codes": sorted(item["language_code"] for item in items),
                "missing_language_codes": missing,
                "coverage_gate_passed": not missing and bool(manifest.get("coverage", {}).get("coverage_gate_passed")),
                "development_only": allow_partial,
                "word_count": sum(item["word_count"] for item in items),
                "translation_count": sum(item["translation_count"] for item in items),
            }
            conn.executemany("INSERT INTO catalog_metadata VALUES(?,?)",
                             [(key, json.dumps(value, ensure_ascii=False)) for key, value in info.items()])
            conn.execute("INSERT INTO words_fts(words_fts,rank) VALUES('integrity-check',1)")
            conn.commit()
            # The per-language build uses FTS5, but Android system SQLite on
            # older supported devices does not guarantee FTS5. Publish a single
            # portable read-only FTS4 index instead, including usage examples.
            conn.executescript("""
                DROP TRIGGER IF EXISTS words_ai;
                DROP TRIGGER IF EXISTS words_ad;
                DROP TRIGGER IF EXISTS words_au;
                DROP TABLE words_fts;
                CREATE VIRTUAL TABLE words_fts USING fts4(
                    word,definitions,etymology,synonyms,examples,
                    content='words',tokenize=unicode61
                );
                INSERT INTO words_fts(words_fts) VALUES('rebuild');
                INSERT INTO words_fts(words_fts) VALUES('integrity-check');
            """)
            conn.commit()
            if conn.execute("PRAGMA integrity_check").fetchone() != ("ok",):
                raise ValueError("Merged catalog integrity check failed")
            if conn.execute("PRAGMA foreign_key_check").fetchone():
                raise ValueError("Merged catalog has dangling foreign keys")
            conn.execute("PRAGMA optimize")
            conn.commit()
        finally:
            conn.close()
        info.update(file="lexicon.sqlite", sha256=digest(catalog), file_size_bytes=catalog.stat().st_size)
        report = temp / "catalog.json"
        report.write_text(json.dumps(info, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        os.replace(catalog, output_dir / catalog.name)
        os.replace(report, output_dir / report.name)
        return info

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--packs", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--allow-partial", action="store_true",
                        help="Development only; mark output incomplete rather than bypassing release coverage")
    args = parser.parse_args()
    print(json.dumps(build_catalog(args.packs, args.output, allow_partial=args.allow_partial),
                     ensure_ascii=False, indent=2))
