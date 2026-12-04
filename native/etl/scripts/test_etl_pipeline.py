"""Small synthetic fixtures exercise the actual parser and SQLite pack builder."""
import json
import sqlite3
import tempfile
import unittest
from pathlib import Path

import zstandard as zstd
from etl_pipeline import run_pipeline, digest, strip_diacritics, catalog_accent_key
from validate import validate_db, validate_json
from wiktextract_records import SUPPORTED_LANGUAGES, iter_entries

class PackPipelineTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.input = self.root / "words.jsonl"
        records = [
            {"word": "cafe\u0301", "lang_code": "en", "pos": "noun",
             "sounds": [{"ipa": "/kæˈfeɪ/"}],
             "senses": [{"glosses": ["A <b>small</b> coffee shop."],
                         "examples": [{"text": "A quiet café."}],
                         "synonyms": [{"word": "coffeehouse"}]}],
             "translations": [{"lang_code": "fr", "word": "café", "sense": "coffee shop"}]},
            {"word": "café", "lang_code": "en", "pos": "noun",
             "senses": [{"glosses": ["A place to read."]}],
             "translations": [{"code": "ur", "word": "کیفے"}]},
            {"word": "bók", "lang_code": "is", "pos": "noun", "senses": [{"glosses": ["book"]}]},
            {"word": "書", "lang_code": "cmn", "pos": "noun", "senses": [{"glosses": ["book"]}]},
            {"word": "test", "lang_code": "ga", "pos": "noun",
             "translations": [{"code": "en", "word": "test"}]},
            {"word": "invalid", "lang_code": "en", "pos": "noun",
             "senses": [{"glosses": ["<b>unfinished"]}]},
            {"word": "void", "lang_code": "en", "pos": "noun", "senses": [{"glosses": [""]}]},
        ]
        self.input.write_text("\n".join(json.dumps(r, ensure_ascii=False) for r in records), encoding="utf-8")

    def test_declared_languages_and_record_shape(self):
        self.assertEqual(37, len(SUPPORTED_LANGUAGES))
        self.assertTrue({"is","ga","cy","gd","ur","en"} <= set(SUPPORTED_LANGUAGES))
        entries = list(iter_entries(str(self.input)))
        self.assertEqual("café", entries[0].word)
        self.assertEqual(entries[0].id, entries[1].id)
        self.assertEqual("zh", entries[3].code)
        self.assertEqual("cmn", entries[3].source_language)

    def test_real_shape_and_merge_and_translation_only(self):
        pre = validate_json(str(self.input))
        self.assertEqual(7, pre.total)
        self.assertEqual(5, pre.valid)
        output = self.root / "packs"
        manifest = run_pipeline(str(self.input), str(output))
        self.assertFalse(manifest["coverage"]["coverage_gate_passed"])
        self.assertEqual({"missing_definition": 1, "unclosed_html": 1}, manifest["rejections"])
        entry = next(x for x in manifest["languages"] if x["language_code"] == "en")
        self.assertEqual(1, entry["word_count"])
        self.assertEqual(2, entry["translation_count"])
        self.assertEqual(entry["sha256"], digest(output / entry["file"]))
        self.assertEqual(1, validate_db(str(output / entry["file"])).valid)
        self.assertEqual(1, validate_db(str(output / "lexicon_ga.db.zst")).valid)
        raw = self.root / "en.db"
        with (output / entry["file"]).open("rb") as source, raw.open("wb") as dest:
            zstd.ZstdDecompressor().copy_stream(source, dest)
        with sqlite3.connect(raw) as db:
            definitions = json.loads(db.execute("SELECT definitions FROM words").fetchone()[0])
            self.assertEqual(["A small coffee shop.", "A place to read."], definitions)
            self.assertEqual({"fr", "ur"}, {r[0] for r in db.execute("SELECT target_language FROM translations")})
            self.assertEqual("café", db.execute("SELECT folded FROM word_lookup").fetchone()[0])
            self.assertEqual(1, db.execute("SELECT count(*) FROM word_sources").fetchone()[0])

    def test_script_preserving_accent_key(self):
        import unicodedata
        self.assertEqual("cafe", strip_diacritics("café"))
        self.assertEqual("tieng", strip_diacritics("tiếng"))
        for word in ("বাংলা", "عَرَبِيّ", "ภาษาไทย", "น้ำ", "書", "ά", "한글"):
            with self.subTest(word=word):
                self.assertEqual(unicodedata.normalize("NFC", word), strip_diacritics(word))
        self.assertNotEqual(strip_diacritics("কি"), strip_diacritics("কী"))
        self.assertNotEqual(strip_diacritics("มา"), strip_diacritics("ม้า"))

    def test_mandarin_tone_key(self):
        self.assertNotEqual(catalog_accent_key("diǎnyǎ", "zh"), catalog_accent_key("diǎnyā", "zh"))
        self.assertEqual("diǎnyǎ", catalog_accent_key("diǎnyǎ", "zh"))
        self.assertEqual("cafe", catalog_accent_key("café", "en"))

    def test_missing_language_gate_does_not_publish(self):
        output = self.root / "strict"
        with self.assertRaisesRegex(RuntimeError, "Coverage gate failed"):
            run_pipeline(str(self.input), str(output), require_all=True)
        self.assertFalse((output / "manifest.json").exists())
        self.assertEqual([], list(output.glob("*.db.zst")))

    def test_legacy_array_still_accepted(self):
        path = self.root / "legacy.json"
        path.write_text(json.dumps([{"word":"book","lang_codes":[{"lang":"en","pos":"noun","definitions":["A volume"]}]}]), encoding="utf-8")
        self.assertEqual("A volume", list(iter_entries(str(path)))[0].definitions[0])

if __name__ == "__main__":
    unittest.main()
