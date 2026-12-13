#!/usr/bin/env python3
"""Native Lexicon screenshot-reference guardrails (no screenshots are captured).

Checks that every illustrated light/dark asset has an Android and iOS twin and
that all ten already-designed countryside screen families still exist on both
platforms. This is a source inventory check, not a pixel-fidelity assertion.
"""
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
android_dir = root / "native/android/app/src/main/res/drawable-nodpi"
ios_dir = root / "native/ios/Lexicon/Assets.xcassets"

android = {item.stem.replace("_", "-") for item in android_dir.glob("ill_*.png")}
ios = {item.name.removesuffix(".imageset") for item in ios_dir.glob("ill-*.imageset")}
missing = android ^ ios
missing |= {
    name for name in android
    if (name.endswith("-dark") and name[:-5] not in android)
    or (not name.endswith("-dark") and f"{name}-dark" not in android)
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
    root / "native/android/app/src/main/java/com/lexicon/ui/screens",
    root / "native/android/app/src/main/java/com/lexicon/ui/components",
    root / "native/ios/Lexicon/Screens",
    root / "native/ios/Lexicon/Components",
]
data_files = [
    root / "native/android/app/src/main/java/com/lexicon/data/LexiconData.kt",
    root / "native/ios/Lexicon/Data/LexiconData.swift",
]
code_files = []
for directory in source_roots:
    code_files.extend(directory.glob("*.kt"))
    code_files.extend(directory.glob("*.swift"))
code_files.extend(data_files)
references = set()
for source in code_files:
    contents = source.read_text(encoding="utf-8")
    for raw in re.findall(r'["\x27](ill[-_][a-zA-Z0-9_-]+)["\x27]', contents):
        base = raw.replace("_", "-")
        references.add(base)
        if base not in ios or base not in android:
            missing.add(f"Unresolved image reference {raw} in {source.relative_to(root)}")

print(f"Validated {len(references)} distinct curated illustration references.")

# Require the actual two application heroes, not merely thematic headers.
for base in ("hero_light", "hero_dark", "wotd_bg_light", "wotd_bg_dark"):
    if not (android_dir / (base + ".png")).is_file():
        missing.add("Android " + base)
for base in ("hero-light", "hero-dark", "wotd-bg-light", "wotd-bg-dark"):
    if not (ios_dir / (base + ".imageset") / "Contents.json").is_file():
        missing.add("iOS " + base)

# Paintings ship as transparent PNG masters, WebP drawables and PNG image sets.
import json

# Check actual catalog payloads, including the restored legacy illustrations.
for key in sorted(ios | {"hero-light", "hero-dark", "wotd-bg-light", "wotd-bg-dark"}):
    folder = ios_dir / (key + ".imageset")
    try:
        entries = json.loads((folder / "Contents.json").read_text())["images"]
        filename = next(entry["filename"] for entry in entries if entry.get("filename"))
        payload = (folder / filename).read_bytes()
        drawable = android_dir / (key.replace("-", "_") + ".png")
        if not payload.startswith(b"\x89PNG\r\n\x1a\n") or payload != drawable.read_bytes():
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
    ("Android", {p.stem for p in android_dir.glob("paint_*.webp")}),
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
        with (android_dir / (stem + ".webp")).open("rb") as stream:
            if stream.read(12)[8:] != b"WEBP":
                missing.add(f"Invalid WebP for {stem}")
    except (OSError, ValueError, KeyError) as error:
        missing.add(f"{name}: {error}")

if missing:
    print("Lexicon visual source parity check failed:")
    for entry in sorted(missing):
        print(" - " + entry)
    sys.exit(1)

print(
    f"Lexicon source parity passed: {len(screens)} native screen families, "
    f"{len(android)} matched countryside illustration variants, both day/night heroes."
)
print(f"Validated {len(scenes)} watercolor pairs across PNG masters, Android and iOS.")
