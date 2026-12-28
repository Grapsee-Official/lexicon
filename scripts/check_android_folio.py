"""Protect Home and the original night subjects. Reject retired UI artwork."""
import hashlib
import json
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

    "lexora_daylight_atlas": (864, 1821),
}


def check_png(data, name):
    if data[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", data[16:24]) != SHEETS[name]:
        raise ValueError(f"{name} dimensions changed")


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
    audit = json.loads((ROOT / "docs/restoration/artwork-provenance.json").read_text())
    banned = ("folio_", "lexora_night_atlas", "explore_brand.", "explore_leaf.")
    digests = {entry["sha256"] for entry in audit["before"]
               if Path(entry["path"]).name.startswith(banned)}
    # A withdrawn painting must not return under a different filename.
    digests.update(item["sha256"] for item in audit["withdrawnExports"])
    for entry in audit["before"]:
        if Path(entry["path"]).stem in SHEETS:
            if hashlib.sha256((ROOT / entry["path"]).read_bytes()).hexdigest() != entry["sha256"]:
                raise ValueError(f"Preserved file changed: {entry['path']}")

    reviewed = {}
    for item in audit["watercolors"]:
        master, output = ROOT / item["master"], ROOT / item["path"]
        if hashlib.sha256(master.read_bytes()).hexdigest() != item["masterSha256"]:
            raise ValueError(f"Unreviewed master {master}")
        if hashlib.sha256(output.read_bytes()).hexdigest() != item["sha256"]:
            raise ValueError(f"Unreviewed export {output}")
        reviewed[output.name] = item["sha256"]
    if not reviewed:
        raise ValueError("No reviewed watercolors")

    def reject(path, data):
        name = Path(path).name
        if name.startswith(("paint_", "wash_")) and reviewed.get(name) != hashlib.sha256(data).hexdigest():
            raise ValueError(f"Unreviewed watercolor {path}")
        if Path(path).name.startswith(banned) or hashlib.sha256(data).hexdigest() in digests:
            raise ValueError(f"Retired artwork found in {path}")

    for folder in (RES, RES.parent / "assets"):
        for path in folder.rglob("*"):
            if path.suffix.lower() in (".png", ".webp", ".jpg", ".jpeg"):
                reject(path, path.read_bytes())
    for path in (RES.parent / "java").rglob("*.kt"):
        source = path.read_text()
        if "R.drawable.folio_" in source or "R.drawable.lexora_night_atlas" in source:
            raise ValueError(f"Reference drawable in {path}")
        if path.name not in {"IllustratedHome.kt", "WordOfTheDayCard.kt"} and any(
            symbol in source for symbol in ("R.drawable.lexora_daylight_atlas", "R.drawable.night_home")
        ):
            raise ValueError(f"Home artwork used outside Home in {path}")

    check_books()
    for name in SHEETS:
        check_png((RES / "drawable-nodpi" / (name + ".png")).read_bytes(), name)
    old = ("ill_", "ref_", "heritage_nav_", "hero_", "wotd_", "cat_", "home_night_")
    legacy = [p for p in RES.glob("drawable*/*") if p.name.startswith(old)]
    if legacy:
        raise ValueError(f"Retired Android artwork found: {legacy}")
    if apk:
        with zipfile.ZipFile(apk) as bundle:
            check_books(bundle)
            for path in bundle.namelist():
                if path.lower().endswith((".png", ".webp", ".jpg", ".jpeg")):
                    reject(path, bundle.read(path))
            entries = [p for p in bundle.namelist() if p.startswith("res/drawable")]
            missing = reviewed.keys() - {Path(p).name for p in entries}
            if missing:
                raise ValueError(f"Missing packaged watercolors {missing}")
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
    print(f"Verified {len(reviewed)} watercolors, {len(SHEETS)} Android artwork sheets and 138 book chapters.")


if __name__ == "__main__":
    import sys
    check_android(*sys.argv[1:])
