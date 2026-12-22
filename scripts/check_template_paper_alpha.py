#!/usr/bin/env python3
"""Reject recurring transparent cutouts in the iOS Quick Templates watercolor.

The star control is rendered by native UI. The adjacent paper area must be
fully painted; a transparent hole becomes a white circle in light mode and a
black circle in dark mode. Do not mask it with an opaque Compose/SwiftUI badge.
"""
from __future__ import annotations

from pathlib import Path
from PIL import Image

from check_android_folio import check_android

ROOT = Path(__file__).resolve().parents[1]
IOS = ROOT / "native/ios/Lexicon/Assets.xcassets"
NAMES = ("ill_tpl_daily", "ill_tpl_exam", "ill_tpl_write", "ill_tpl_travel")
Y, X = 31, 338

def main() -> None:
    check_android()
    for base in NAMES:
        for suffix in ("", "_dark"):
            key = base + suffix
            ios_key = key.replace("_", "-")
            ios = IOS / f"{ios_key}.imageset" / f"{ios_key}.png"
            image = Image.open(ios).convert("RGBA")
            if image.size != (370, 152):
                raise AssertionError(f"{key}: changed painting dimensions {image.size}")
            alpha = image.getchannel("A")
            # Pure Pillow: the screenshot QA environment installs Pillow, not
            # NumPy, so keep this source-painting gate dependency-free.
            low_alpha = min(
                alpha.getpixel((x, y))
                for y in range(max(0, Y - 33), min(image.height, Y + 34))
                for x in range(max(0, X - 33), min(image.width, X + 34))
                if (x - X) ** 2 + (y - Y) ** 2 <= 33 ** 2
            )
            if low_alpha < 250:
                raise AssertionError(f"{key}: leftover circular transparent star hole alpha={low_alpha}")
            print(f"PASS {key}: continuous watercolor paper; iOS catalog")
    print("Eight repaired original template images verified. No star cutouts.")

if __name__ == "__main__":
    main()
