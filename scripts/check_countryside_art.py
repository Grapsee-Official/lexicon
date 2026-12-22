#!/usr/bin/env python3
"""Check Android folios, iOS watercolor catalogs and shared screen coverage."""
from check_android_folio import check_android
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
check_android()
ios_dir = root / "native/ios/Lexicon/Assets.xcassets"

ios = {item.name.removesuffix(".imageset") for item in ios_dir.glob("ill-*.imageset")}
missing = set()
missing |= {
    name for name in ios
    if (name.endswith("-dark") and name[:-5] not in ios)
    or (not name.endswith("-dark") and f"{name}-dark" not in ios)
}
missing |= {
    name for name in ios
    if not (ios_dir / (name + ".imageset") / "Contents.json").is_file()
}

# These screen families correspond to the 10 original approved UI concepts.
screens = (
    ("Dictionary Home", "DictionaryHomeScreen"),
    ("Word of the Day", "WordOfTheDayScreen"),
    ("Word Detail", "WordDetailProfileScreen"),
    ("Collections", "CollectionsHubScreen"),
    ("My Notes", "MyNotesScreen"),
    ("Study Lists", "StudyListsScreen"),
    ("Quick Templates", "QuickTemplatesScreen"),
    ("Search & Discovery", "SearchDiscoveryScreen"),
    ("Search Results", "SearchResultsScreen"),
    ("Expanded Word Exploration", "ExpandedExplorationScreen"),
)
android_screens = [
    root / "native/android/app/src/main/java/com/lexicon/ui/screens/Folio.kt",
    root / "native/android/app/src/main/java/com/lexicon/ui/screens/DictionaryHomeScreen.kt",
    root / "native/android/app/src/main/java/com/lexicon/ui/screens/CountrysideScreens.kt",
    root / "native/android/app/src/main/java/com/lexicon/ui/screens/WordEntryScreens.kt",
]
ios_screens = [
    root / "native/ios/Lexicon/Screens/DictionaryHomeScreen.swift",
    root / "native/ios/Lexicon/Screens/CountrysideScreens.swift",
    root / "native/ios/Lexicon/Screens/WordEntryScreens.swift",
]
android_text = "\n".join(p.read_text(encoding="utf-8") for p in android_screens)
ios_text = "\n".join(p.read_text(encoding="utf-8") for p in ios_screens)
for title, symbol in screens:
    if f"fun {symbol}(" not in android_text:
        missing.add(f"Android {title} screen")
    if f"struct {symbol}: View" not in ios_text:
        missing.add(f"iOS {title} screen")

# Validate static illustration references across the native screen, component
# and curated-data sources. The material in these references is part of the
# design specification, so never silently substitute an unrelated stock asset.
import re

source_roots = [
    root / "native/ios/Lexicon/Screens",
    root / "native/ios/Lexicon/Components",
]
data_files = [
    root / "native/ios/Lexicon/Data/LexiconData.swift",
]
code_files = []
for directory in source_roots:
    code_files.extend(directory.glob("*.swift"))
code_files.extend(data_files)
references = set()
for source in code_files:
    contents = source.read_text(encoding="utf-8")
    for raw in re.findall(r'["\x27](ill[-_][a-zA-Z0-9_-]+)["\x27]', contents):
        base = raw.replace("_", "-")
        references.add(base)
        if base not in ios:
            missing.add(f"Unresolved image reference {raw} in {source.relative_to(root)}")

print(f"Validated {len(references)} distinct iOS illustration references.")

for base in ("hero-light", "hero-dark", "wotd-bg-light", "wotd-bg-dark"):
    if not (ios_dir / (base + ".imageset") / "Contents.json").is_file():
        missing.add("iOS " + base)

# Check the iOS image sets against their PNG masters.
import json

# Check actual catalog payloads, including the restored legacy illustrations.
for key in sorted(ios | {"hero-light", "hero-dark", "wotd-bg-light", "wotd-bg-dark"}):
    folder = ios_dir / (key + ".imageset")
    try:
        entries = json.loads((folder / "Contents.json").read_text())["images"]
        filename = next(entry["filename"] for entry in entries if entry.get("filename"))
        payload = (folder / filename).read_bytes()
        if not payload.startswith(b"\x89PNG\r\n\x1a\n"):
            missing.add(f"Native PNG mismatch for {key}")
    except (OSError, ValueError, KeyError, StopIteration) as error:
        missing.add(f"{key}: invalid native PNG or catalog entry: {error}")

for source in code_files:
    if re.search(r"R\.drawable\.home_night_(?:daily_)?reference\b", source.read_text()):
        missing.add(f"Screenshot crop used in {source.relative_to(root)}")

master_dir = root / "artwork/approved-watercolors"
scenes = """
    explore_hero explore_bridge_letters explore_dictionaries explore_writing_desk
    explore_open_book_riverside explore_study_garden companion_header profile_library_card
    search_hero search_quote daily_bridge detail_meadow detail_quote notes_hero
    notes_quote templates_hero study_hero study_quote
    dictionary_hero detail_hero result_hero collections_hero
    collections_quote result_quote templates_quote dictionary_books
    dictionary_panorama daily_bay study_books notes_books
    notes_flowers notes_quill notes_lantern study_advanced
    study_exam study_travel study_vocab template_create
    template_exam template_travel template_vocab template_writing
    collection_favorites collection_bookmarks collection_notes collection_studylist
""".split()
expected = {f"paint_{mode}_{scene}" for scene in scenes for mode in ("light", "dark")}
for platform, installed in (
    ("master", {p.stem for p in master_dir.glob("paint_*.png")}),
    ("iOS", {p.stem.replace("-", "_") for p in ios_dir.glob("paint-*.imageset")}),
):
    for stem in installed ^ expected:
        missing.add(f"{platform} {'missing' if stem in expected else 'unexpected'} {stem}")

for stem in expected:
    name = stem.replace("_", "-")
    folder = ios_dir / (name + ".imageset")
    try:
        entries = json.loads((folder / "Contents.json").read_text())["images"]
        if not any(entry.get("filename") == name + ".png" for entry in entries):
            missing.add(f"Invalid iOS filename for {name}")
        if (folder / (name + ".png")).read_bytes() != (master_dir / (stem + ".png")).read_bytes():
            missing.add(f"iOS master mismatch for {name}")
    except (OSError, ValueError, KeyError) as error:
        missing.add(f"{name}: {error}")

if missing:
    print("Lexicon visual source parity check failed:")
    for entry in sorted(missing):
        print(" - " + entry)
    sys.exit(1)

print(f"Validated {len(screens)} native screen families and {len(scenes)} iOS watercolor pairs.")
