#!/usr/bin/env python3
"""Puts every app screenshot next to its design, with a third picture of what differs.

    pip install opencv-python-headless
    python3 tools/compare_screens.py [out folder]

Differences on purpose: the clock and battery (drawn by Android), the mascot, and the redrawn illustrations.
"""
import sys
from pathlib import Path

import cv2
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
DESIGN = ROOT / "design/claude-design/png-Screens"
APP = ROOT / "android/app/src/test/screenshots"


def main():
    out = Path(sys.argv[1] if len(sys.argv) > 1 else ROOT / "build/compare")
    out.mkdir(parents=True, exist_ok=True)
    for shot in sorted(APP.glob("*.png")):
        design = DESIGN / shot.name
        if not design.exists():
            continue
        want, got = cv2.imread(str(design)), cv2.imread(str(shot))
        if want.shape != got.shape:
            print(f"{shot.stem}: size {got.shape[1]}x{got.shape[0]}, design {want.shape[1]}x{want.shape[0]}")
            continue
        difference = cv2.absdiff(want, got).max(axis=2)
        # Text is anti-aliased differently in a browser, so only count what still differs after a little blur.
        soft = cv2.absdiff(cv2.GaussianBlur(want, (0, 0), 2), cv2.GaussianBlur(got, (0, 0), 2)).max(axis=2)
        print(f"{shot.stem}: {100 * (soft > 40).mean():.2f}% differs")
        ink = 255 - np.repeat(difference[:, :, None], 3, axis=2)
        cv2.imwrite(str(out / shot.name), np.hstack([want, got, ink]))


if __name__ == "__main__":
    main()
