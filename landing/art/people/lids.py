"""Draws closed eyes for the painted people, as see-through pictures that lie over the painting for a blink.

    python3 landing/art/people/lids.py      needs Pillow and numpy, writes img/lids/

Each eye is x, y, width, height in the painting. Lists that share a painting blink at different times.
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

SITE = Path(__file__).resolve().parents[2]
EYES = {
    "teen": ("img/art-teen", [(459, 322, 30, 39), (568, 351, 28, 35)]),
    "gran": ("img/art-gran", [(375, 243, 26, 32), (274, 266, 25, 32)]),
    "lens": ("img/art-lens", [(401, 215, 24, 34), (297, 226, 22, 33)]),
    "chat": ("img/art-chat", [(399, 208, 18, 24), (315, 219, 17, 23)]),
    "mail": ("art/people/paintings/mail", [(286, 160, 16, 23), (353, 164, 15, 22)]),
    "help-a": ("art/people/paintings/help", [(277, 116, 10, 15), (312, 117, 8, 14)]),
    "help-b": ("art/people/paintings/help", [(598, 113, 8, 12), (560, 119, 8, 12)]),
    "everyone-a": ("img/art-everyone", [(487, 186, 14, 21), (551, 195, 14, 21), (711, 231, 13, 19), (650, 240, 13, 18)]),
    "everyone-b": ("img/art-everyone", [(284, 228, 14, 21), (349, 238, 14, 21), (924, 165, 14, 20), (859, 172, 13, 20)]),
    "press": ("img/art-press", [(436, 315, 21, 30), (347, 330, 20, 29)]),
    "nan-a": ("img/art-nan", [(556, 139, 12, 18), (496, 146, 12, 17)]),
    "nan-b": ("img/art-nan", [(404, 232, 13, 18), (331, 241, 13, 18)]),
    "commute": ("img/art-train", [(450, 183, 14, 22), (377, 187, 13, 22)]),
    "scan": ("img/art-letter", [(666, 194, 14, 19), (596, 206, 12, 18)]),
    "invite": ("art/people/paintings/invite", [(235, 190, 17, 25), (305, 200, 16, 23)]),
    "train": ("art/people/paintings/train", [(312, 225, 11, 17), (358, 226, 9, 17)]),
    "home": ("img/art-home", [(681, 164, 17, 25), (602, 178, 16, 24), (257, 218, 16, 24), (331, 233, 15, 23), (431, 384, 15, 22), (509, 384, 16, 22)]),
}
FINE = 4  # the lid is drawn this much larger, for smooth edges


def lid(painting, eye):
    """The skin around the eye, carried on over it, with a closed eyelid on top."""
    x, y, w, h = eye
    pad = 14
    box = (x - pad, y - pad, x + w + pad, y + h + pad)
    skin = np.asarray(painting.crop(box).convert("RGB")).astype(float)
    grow = 3 + w / 12
    yy, xx = np.mgrid[box[1]:box[3], box[0]:box[2]] + .5
    hole = ((xx - x - w / 2) / (w / 2 + grow)) ** 2 + ((yy - y - h / 2) / (h / 2 + grow)) ** 2 < 1
    # Glasses and eyebrows near the eye are not skin.
    middle = np.median(skin[~hole], axis=0)
    known = ~hole & (np.abs(skin - middle).max(-1) < 34)
    fill = np.where(known[..., None], skin, middle)
    for _ in range(400):
        around = sum(np.roll(fill, s, a) for s, a in ((1, 0), (-1, 0), (1, 1), (-1, 1))) / 4
        fill = np.where(known[..., None], skin, around)
    fill += np.random.default_rng(x).normal(0, 1.6, hole.shape)[..., None]
    patch = Image.fromarray(fill.clip(0, 255).astype("uint8")).convert("RGBA")
    patch.putalpha(Image.fromarray((hole * 255).astype("uint8")).filter(ImageFilter.GaussianBlur(.8)))

    size = patch.size
    line = Image.new("RGBA", (size[0] * FINE, size[1] * FINE), (43, 20, 12, 0))
    pen, thick = ImageDraw.Draw(line), max(2, w * .19) * FINE
    dots = []
    for k in range(61):
        t = k / 30 - 1
        dots.append(((pad + w / 2 + t * w * .66) * FINE, (pad + h * .56 + (1 - t * t) * h * .2) * FINE))
    for cx, cy in dots:
        pen.ellipse((cx - thick / 2, cy - thick / 2, cx + thick / 2, cy + thick / 2), fill=(43, 20, 12, 255))
    patch.alpha_composite(line.resize(size, Image.LANCZOS))
    return patch, box[:2]


(SITE / "img/lids").mkdir(exist_ok=True)
for name, (file, eyes) in EYES.items():
    painting = Image.open(SITE / f"{file}.webp").convert("RGBA")
    lids = Image.new("RGBA", painting.size)
    for eye in eyes:
        lids.alpha_composite(*lid(painting, eye))
    lids.save(SITE / f"img/lids/{name}.webp", quality=92)
