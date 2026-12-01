#!/usr/bin/env python3
"""Local device interaction smoke journeys; no CI and no destructive app-data reset.
Use a fresh disposable emulator with the debug APK installed and seed data intact.
Requires adb, Android API 24+, and an unlocked device.
"""
import argparse
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("--serial")
parser.add_argument("--package", default="com.lexicon.debug")
parser.add_argument("--artifacts", default="navigation-e2e-artifacts")
args = parser.parse_args()
adb = ["adb"] + (["-s", args.serial] if args.serial else [])
artifacts = Path(args.artifacts)
artifacts.mkdir(parents=True, exist_ok=True)
remote = "/sdcard/lexicon-navigation-e2e.xml"
sequence = 0


def call(*command):
    return subprocess.check_output(adb + list(command), timeout=30)


def snapshot():
    call("shell", "uiautomator", "dump", remote)
    xml = call("shell", "cat", remote)
    return ET.fromstring(xml)


def find(root, label, click=False):
    parents = {child: parent for parent in root.iter() for child in parent}
    for element in root.iter("node"):
        values = (element.get("text", ""), element.get("content-desc", ""))
        if label.casefold() not in (v.casefold().strip() for v in values):
            continue
        if click:
            while element.get("clickable") != "true" and element in parents:
                element = parents[element]
            if element.get("clickable") != "true":
                continue
        bounds = [int(n) for n in re.findall(r"\d+", element.get("bounds", ""))]
        if len(bounds) == 4 and bounds[2] > bounds[0] and bounds[3] > bounds[1]:
            return ((bounds[0] + bounds[2]) // 2, (bounds[1] + bounds[3]) // 2)
    return None


def save(name):
    global sequence
    sequence += 1
    prefix = artifacts / f"{sequence:02d}-{name}"
    prefix.with_suffix(".png").write_bytes(call("exec-out", "screencap", "-p"))
    ET.ElementTree(snapshot()).write(prefix.with_suffix(".xml"), encoding="utf-8")


def locate(label, click=False):
    for attempt in range(8):
        root = snapshot()
        point = find(root, label, click)
        if point:
            return point
        if attempt == 0:
            time.sleep(0.4)
        elif attempt < 6:
            size = call("shell", "wm", "size").decode()
            width, height = map(int, re.findall(r"(\d+)x(\d+)", size)[-1])
            call("shell", "input", "swipe", str(width // 2), str(height * 3 // 4),
                 str(width // 2), str(height // 3), "450")
        time.sleep(0.35)
    raise AssertionError(f"Missing {'clickable ' if click else ''}label: {label!r}")


def tap(label):
    x, y = locate(label, click=True)
    call("shell", "input", "tap", str(x), str(y))
    time.sleep(0.5)


def expect(label):
    locate(label)


def back():
    call("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(0.5)


def launch(screen, theme):
    call("shell", "am", "force-stop", args.package)
    call("shell", "am", "start", "-W", "-n", args.package + "/com.lexicon.MainActivity",
         "--es", "lexicon_screen", screen, "--es", "lexora_theme", theme)
    time.sleep(1.0)


def journey(theme):
    launch("word_detail", theme)
    tap("Synonyms")
    expect("Synonyms")
    expect("Word profile")
    save(theme + "-word-section")
    back()
    expect("Serendipity")
    save(theme + "-word-return")
    launch("collections", theme)
    tap("My Notes")
    expect("My Notes")
    save(theme + "-notes")
    back()
    expect("Collections")
    launch("collections", theme)
    # The filter pill and illustrated card can share a label. Use the card's
    # full content description when present, otherwise navigate via its grid.
    expect("My Collections")
    tap("Study List")
    expect("Study Lists")
    save(theme + "-study")
    back()
    expect("Collections")
    launch("word_detail", theme)
    tap("Search history")
    expect("Search history")
    save(theme + "-history")
    back()
    expect("Serendipity")
    print(f"PASS {theme}: word section, note/study routes and history return")


try:
    call("shell", "pm", "path", args.package)
    for theme in ("light", "dark"):
        journey(theme)
except Exception:
    try:
        save("failure")
    except Exception:
        pass
    raise
print(f"Device screenshots and accessibility trees: {artifacts}")
