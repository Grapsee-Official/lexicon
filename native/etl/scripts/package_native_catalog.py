#!/usr/bin/env python3
"""Verify and copy a staged native catalog into both application bundles."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import shutil
import sqlite3
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
EXPECTED_VERSION = 2
TARGETS = (
    ROOT / "native/android/app/src/main/assets/offline_catalog",
    ROOT / "native/ios/Lexicon/OfflineCatalog",
)

def sha256(path):
    h = hashlib.sha256()
    with Path(path).open("rb") as stream:
        while data := stream.read(1024 * 1024):
            h.update(data)
    return h.hexdigest()

def validate_catalog(directory, allow_development=False):
    directory = Path(directory)
    report = directory / "catalog.json"
    info = json.loads(report.read_text(encoding="utf-8"))
    if info.get("catalog_version") != EXPECTED_VERSION or info.get("schema_version") != 2:
        raise ValueError("Expected native catalog version 2, schema 2")
    if info.get("file") != "lexicon.sqlite":
        raise ValueError("Unexpected database filename")
    if not allow_development and (info.get("development_only") or not info.get("coverage_gate_passed")):
        raise ValueError("Development or incomplete catalog is not eligible for production packaging")
    db = directory / "lexicon.sqlite"
    if db.stat().st_size != info.get("file_size_bytes") or sha256(db) != info.get("sha256"):
        raise ValueError("Catalog checksum or size does not match")
    with sqlite3.connect(db.resolve().as_uri() + "?mode=ro", uri=True) as conn:
        meta = {key: json.loads(value) for key, value in conn.execute("SELECT key,value FROM catalog_metadata")}
        for key in ("catalog_version", "schema_version", "word_count", "translation_count", "language_codes", "coverage_gate_passed", "development_only"):
            if meta.get(key) != info.get(key):
                raise ValueError(f"Manifest/database mismatch: {key}")
        if conn.execute("SELECT count(*) FROM words").fetchone()[0] != info["word_count"]:
            raise ValueError("Catalog word count mismatch")
        if conn.execute("SELECT count(*) FROM translations").fetchone()[0] != info["translation_count"]:
            raise ValueError("Catalog translation count mismatch")
        fts = conn.execute("SELECT sql FROM sqlite_master WHERE name='words_fts'").fetchone()
        if not fts or "using fts4" not in fts[0].lower():
            raise ValueError("Portable FTS4 index is missing")
        if conn.execute("PRAGMA integrity_check").fetchone() != ("ok",):
            raise ValueError("Catalog integrity check failed")
    return db, report

def package(directory, targets=TARGETS, allow_development=False):
    db, report = validate_catalog(directory, allow_development)
    prepared = []
    try:
        for target in targets:
            target = Path(target)
            target.mkdir(parents=True, exist_ok=True)
            temporary = Path(tempfile.mkdtemp(prefix=".catalog-", dir=target))
            prepared.append((temporary, target))
            for source in (db, report):
                shutil.copyfile(source, temporary / source.name)
            validate_catalog(temporary, allow_development)
        for temporary, target in prepared:
            # Manifest goes last; a mismatched pair is rejected by the installer.
            os.replace(temporary / db.name, target / db.name)
            os.replace(temporary / report.name, target / report.name)
    finally:
        for temporary, _ in prepared:
            shutil.rmtree(temporary, ignore_errors=True)

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog", required=True, type=Path)
    parser.add_argument("--allow-development", action="store_true")
    args = parser.parse_args()
    package(args.catalog, allow_development=args.allow_development)
    print("Verified catalog copied into Android and iOS bundle source directories.")
