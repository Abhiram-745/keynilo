"""Cuts the pictures for Android's widget picker out of the screenshots, after the widgets were drawn again.

    cd android && ./gradlew :app:recordRoborazziDebug && python ../tools/widget_previews.py
"""
from pathlib import Path

from PIL import Image, ImageDraw

APP = Path(__file__).parent.parent / "android/app/src"
WHOLE = [(0, 0, 358, 150)]
# In the order of the board in ScreenshotTest: where each card is, in dp, inside its own 358 x 150.
CARDS = {"protection": WHOLE, "buttons": [(0, 0, 189, 150), (197, 0, 358, 71), (197, 79, 358, 150)], "week": WHOLE, "tip": WHOLE}

for shot, folder in (("connect 6 Widgets", "drawable-nodpi"), ("dark connect 6 Widgets", "drawable-night-nodpi")):
    board = Image.open(APP / f"test/screenshots/{shot}.png").convert("RGBA")
    (APP / "main/res" / folder).mkdir(exist_ok=True)
    for i, (name, cards) in enumerate(CARDS.items()):
        x, y = 32, 32 + i * 324
        mask = Image.new("L", (716 * 4, 300 * 4))
        for l, t, r, b in cards:
            ImageDraw.Draw(mask).rounded_rectangle((l * 8 + 3, t * 8 + 3, r * 8 - 4, b * 8 - 4), 224, 255)
        card = board.crop((x, y, x + 716, y + 300))
        card.putalpha(mask.resize((716, 300), Image.LANCZOS))
        card.save(APP / "main/res" / folder / f"widget_preview_{name}.webp", quality=88, method=6)
