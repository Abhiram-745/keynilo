"""Turns rendered frames into the files that the page uses: a loop and a still for each."""
import glob
import sys

from PIL import Image

frames, out = sys.argv[1:3]
SIZES = {"watch": 660, "check": 660, "off": 660, "night": 560, "face": 160}
for name, width in SIZES.items():
    shots = [Image.open(f) for f in sorted(glob.glob(f"{frames}/{name}[0-9][0-9].png"))]
    if shots:
        s = [i.resize((width, round(i.height * width / i.width)), Image.LANCZOS) for i in shots]
        s[0].save(f"{out}/{name}-still.webp" if len(s) > 1 else f"{out}/{name}.webp", quality=88, method=6)
        if len(s) > 1:
            s[0].save(f"{out}/{name}.webp", save_all=True, append_images=s[1:], duration=1000 // 12, loop=0, quality=70, method=4, minimize_size=True)
