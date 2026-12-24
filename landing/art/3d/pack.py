"""Turns rendered frames into the files that the page uses: a loop and a still for each."""
import glob
import sys

from PIL import Image

frames, out = sys.argv[1:3]
SIZES = {"watch": [("guardian-watch", 660)], "check": [("guardian-check", 660)], "off": [("guardian-off", 660)], "night": [("guardian-night", 560)], "plane": [("plane", 800)], "face": [("guardian-face", 160)]}
for name, files in SIZES.items():
    shots = [Image.open(f) for f in sorted(glob.glob(f"{frames}/{name}[0-9][0-9].png"))]
    for file, width in files if shots else []:
        s = [i.resize((width, round(i.height * width / i.width)), Image.LANCZOS) for i in shots]
        s[0].save(f"{out}/{file}-still.webp" if len(s) > 1 else f"{out}/{file}.webp", quality=88, method=6)
        if len(s) > 1:
            s[0].save(f"{out}/{file}.webp", save_all=True, append_images=s[1:], duration=1000 // 12, loop=0, quality=70, method=4, minimize_size=True)
