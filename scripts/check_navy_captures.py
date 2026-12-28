"""Check whole, unedited Android screenshots from NIGHT_ONLY captures using Pillow.

The check is limited to pages without paintings. It does not infer usability,
contrast or functional coverage from a histogram.
"""

import argparse
from pathlib import Path

from PIL import Image


def check_capture(path: Path) -> tuple[int, int, int, int]:
    with Image.open(path) as source:
        image = source.convert("RGB")
        pixels = image.width * image.height
        colors = image.getcolors(pixels)
    ink = warm = saturated = 0
    for count, (red, green, blue) in colors:
        # Count deep blue paper separately from the brighter previous theme.
        # Exclude neutral Android controls and antialiasing from the type count.
        if red < 32 and green < 44 and blue < 56 and blue > green > red and blue - red < 32:
            ink += count
        elif red >= 155 and red > green > blue and red - blue > 15:
            warm += count
        elif blue > green and blue - red > 48:
            saturated += count
    return pixels, ink, warm, saturated


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="Folder with 360-*.png or 360/*.png")
    args = parser.parse_args()
    pages = (
        "search_discovery", "word_detail", "word_of_the_day", "translations",
        "expanded_exploration", "reader", "shelf", "search_results", "collections", "my_notes", "editor", "quick_templates",
        "study_lists", "list_detail", "flashcards", "progress", "plan", "history",
        "languages", "italian", "downloads", "phrases", "builder", "selected_text",
        "translation_studio", "draft_editor", "conversation", "voice_interpreter",
        "document_translation", "scan_review", "settings", "appearance", "privacy",
        "help", "profile", "input", "more", "welcome",
    )
    failures = []
    for name in pages:
        path = args.directory / f"360-{name}.png"
        if not path.is_file():
            path = args.directory / "360" / f"{name}.png"
        total, ink, warm, saturated = check_capture(path)
        print(f"{name}   {ink} midnight, {warm} ivory or brass, {saturated} vivid blue of {total}")
        if ink < total * .5 or warm < total * .001 or saturated > total * .001:
            failures.append(name)
    if failures:
        raise SystemExit("Inspect unexpected colors on " + ", ".join(failures))
    print(f"Passed midnight surface and warm foreground checks on {len(pages)} whole-screen captures")


if __name__ == "__main__":
    main()
