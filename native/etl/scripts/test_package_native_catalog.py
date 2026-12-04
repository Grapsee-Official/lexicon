"""Exercise actual packaging using small explicitly development-only catalogs."""
import json
import tempfile
import unittest
from pathlib import Path

from etl_pipeline import run_pipeline
from stage_native_packs import build_catalog
from package_native_catalog import package, validate_catalog

class NativePackageTests(unittest.TestCase):
    def test_partial_catalog_requires_explicit_development_and_copies_both(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            source = root / "fixture.jsonl"
            source.write_text(json.dumps({"word":"library","lang_code":"en","pos":"noun",
                "senses":[{"glosses":["a collection of books"],"examples":[{"text":"A village library."}]}]}))
            packs, catalog = root / "packs", root / "catalog"
            run_pipeline(str(source), str(packs))
            build_catalog(packs, catalog, allow_partial=True)
            targets = [root / "android", root / "ios"]
            with self.assertRaisesRegex(ValueError, "Development"):
                package(catalog, targets)
            self.assertFalse(targets[0].exists())
            package(catalog, targets, allow_development=True)
            for target in targets:
                validate_catalog(target, allow_development=True)
                self.assertEqual((catalog / "lexicon.sqlite").read_bytes(), (target / "lexicon.sqlite").read_bytes())
            with (catalog / "lexicon.sqlite").open("ab") as stream:
                stream.write(b"tamper")
            with self.assertRaisesRegex(ValueError, "checksum"):
                package(catalog, targets, allow_development=True)
            for target in targets:
                validate_catalog(target, allow_development=True)

if __name__ == "__main__":
    unittest.main()
