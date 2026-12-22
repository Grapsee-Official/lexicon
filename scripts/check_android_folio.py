"""Validate the Android source sheets and their packaged dimensions."""
from pathlib import Path
import struct
import zipfile

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "native/android/app/src/main/res"
SHEETS = {
    "night_home": (852, 1846),
    "night_haven": (1254, 1254),
    "night_study": (1254, 1254),
    "night_lessons": (1254, 1254),
    "night_voyage": (1254, 1254),
    "night_ink": (1254, 1254),
    "night_paths": (1536, 1024),
    "night_horizons": (1536, 1024),
    "folio_settings": (934, 1684),
    "folio_access": (934, 1684),
    "folio_input": (852, 1846),
    "folio_privacy": (852, 1846),
    "folio_help": (852, 1846),
    "folio_collection": (852, 1846),
    "folio_editor": (852, 1846),
    "folio_list_detail": (934, 1684),
    "folio_history": (934, 1684),
    "folio_more": (852, 1846),
    "folio_profile": (852, 1846),
    "folio_appearance": (852, 1846),

    "folio_planner": (852, 1846),
    "folio_week": (934, 1684),
    "folio_progress": (852, 1846),
    "folio_flashcards": (934, 1684),
    "folio_roots": (934, 1684),
    "folio_phrases": (852, 1846),
    "folio_packs": (852, 1846),
    "folio_italiano": (852, 1846),
    "folio_explorer": (828, 1899),
    "folio_reader": (934, 1684),
    "folio_garden": (934, 1684),
    "folio_shelf": (828, 1899),
    "lexora_daylight_atlas": (864, 1821),
    "lexora_night_atlas": (709, 1536),
    "folio_daily": (709, 1536),
    "folio_dictionary": (709, 1536),
    "folio_result": (709, 1536),
    "folio_search": (709, 1536),
    "folio_study": (711, 1536),
}


def check_png(data, name):
    if data[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", data[16:24]) != SHEETS[name]:
        raise ValueError(f"{name} does not match the source rectangle grid")


def check_books(bundle=None):
    reading = RES.parent / "assets/reading"
    for volume, count in {"113": 27, "1342": 61, "45": 38, "289": 12}.items():
        index = reading / f"{volume}.txt"
        titles = index.read_text(encoding="utf-8").splitlines()
        if len(titles) != count or not all(t.strip() for t in titles):
            raise ValueError(f"Invalid chapter index for {volume}")
        chapters = [reading / f"{volume}-{i}.txt" for i in range(count)]
        for chapter in chapters:
            if not chapter.read_text(encoding="utf-8").strip():
                raise ValueError(f"Empty chapter {chapter.name}")
        if bundle:
            for path in [index, *chapters]:
                if bundle.read("assets/reading/" + path.name) != path.read_bytes():
                    raise ValueError(f"Packaged text mismatch for {path.name}")


def check_android(apk=None):
    check_books()
    for name in SHEETS:
        check_png((RES / "drawable-nodpi" / (name + ".png")).read_bytes(), name)
    old = ("paint_", "ill_", "ref_", "heritage_nav_", "hero_", "wotd_", "cat_", "home_night_")
    legacy = [p for p in RES.glob("drawable*/*") if p.name.startswith(old)]
    if legacy:
        raise ValueError(f"Retired Android artwork found: {legacy}")
    if apk:
        with zipfile.ZipFile(apk) as bundle:
            check_books(bundle)
            entries = [p for p in bundle.namelist() if p.startswith("res/drawable")]
            for name in SHEETS:
                matches = [p for p in entries if p.endswith("/" + name + ".png")]
                if len(matches) != 1:
                    raise ValueError(f"Expected one packaged {name}, found {matches}")
                packaged = bundle.read(matches[0])
                check_png(packaged, name)
                if packaged != (RES / "drawable-nodpi" / (name + ".png")).read_bytes():
                    raise ValueError(f"Packaged sheet differs from the approved artwork: {name}")
            for path in entries:
                if Path(path).name.startswith(old):
                    raise ValueError(f"Unexpected legacy artwork {path}")
    print(f"Verified {len(SHEETS)} Android artwork sheets and 138 book chapters.")


if __name__ == "__main__":
    import sys
    check_android(*sys.argv[1:])
