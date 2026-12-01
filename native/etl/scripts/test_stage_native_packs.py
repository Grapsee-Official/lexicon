"""Catalog construction tests; fixture entries are not production dictionary data."""
import json
import sqlite3
import tempfile
import unittest
from pathlib import Path

from etl_pipeline import run_pipeline, digest
from stage_native_packs import build_catalog

class CatalogTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.packs = self.root / "packs"
        self.output = self.root / "catalog"
        source = self.root / "input.jsonl"
        source.write_text("\n".join(json.dumps(entry) for entry in [
            {"word":"café","lang_code":"en","pos":"noun","senses":[{"glosses":["coffee shop"],"examples":[{"text":"A quiet café."}]}],
             "translations":[{"code":"fr","word":"café","sense":"establishment"}]},
            {"word":"café","lang_code":"fr","pos":"noun","senses":[{"glosses":["coffee"]}]},
        ]), encoding="utf-8")
        run_pipeline(str(source), str(self.packs))

    def test_catalog_retains_languages_senses_and_sources(self):
        info = build_catalog(self.packs, self.output, allow_partial=True)
        self.assertEqual(2, info["word_count"])
        self.assertEqual(1, info["translation_count"])
        self.assertFalse(info["coverage_gate_passed"])
        self.assertTrue(info["development_only"])
        db = self.output / info["file"]
        self.assertEqual(digest(db), info["sha256"])
        with sqlite3.connect(db) as conn:
            rows = conn.execute("SELECT code FROM catalog_word_languages JOIN word_lookup USING(id) WHERE folded=? ORDER BY code", ("café",)).fetchall()
            self.assertEqual([("en",), ("fr",)], rows)
            self.assertEqual(("café","establishment"), conn.execute("SELECT translated,sense FROM translations").fetchone())
            self.assertEqual(2, conn.execute("SELECT count(*) FROM word_sources").fetchone()[0])
            self.assertEqual(1, conn.execute("SELECT count(*) FROM words_fts WHERE words_fts MATCH ?", ("shop",)).fetchone()[0])
            self.assertEqual(2, info["catalog_version"])
            self.assertEqual(1, conn.execute("SELECT count(*) FROM words_fts WHERE examples MATCH ?", ('"quiet café"',)).fetchone()[0])
            self.assertEqual(1, conn.execute("SELECT count(*) FROM words_fts WHERE definitions MATCH ?", ('"coffee shop"',)).fetchone()[0])
            self.assertEqual(0, conn.execute("SELECT count(*) FROM words_fts WHERE examples MATCH ?", ('"coffee shop"',)).fetchone()[0])
            self.assertEqual(37, conn.execute("SELECT count(*) FROM catalog_language_registry").fetchone()[0])
            self.assertEqual(1, conn.execute("SELECT count(*) FROM catalog_word_languages WHERE code=? AND sort_key>=?", ("en","caf")).fetchone()[0])

    def test_production_refuses_partial(self):
        with self.assertRaisesRegex(ValueError, "Coverage gate"):
            build_catalog(self.packs, self.output)
        self.assertFalse((self.output / "lexicon.sqlite").exists())

    def test_tampered_pack_does_not_replace_existing_catalog(self):
        info = build_catalog(self.packs, self.output, allow_partial=True)
        with (self.packs / "lexicon_en.db.zst").open("ab") as file:
            file.write(b"tamper")
        with self.assertRaisesRegex(ValueError, "checksum/size"):
            build_catalog(self.packs, self.output, allow_partial=True)
        self.assertEqual(info["sha256"], digest(self.output / "lexicon.sqlite"))

    def test_manifest_cannot_escape_pack_directory(self):
        path = self.packs / "manifest.json"
        manifest = json.loads(path.read_text())
        manifest["languages"][0]["file"] = "../external.db.zst"
        path.write_text(json.dumps(manifest))
        with self.assertRaisesRegex(ValueError, "Unexpected pack filename"):
            build_catalog(self.packs, self.output, allow_partial=True)

if __name__ == "__main__":
    unittest.main()
