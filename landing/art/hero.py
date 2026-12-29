"""Turns the parts that art/3d/hero.py renders into the hero's pictures in img/hero/.
   Run in art/3d: python hero.py parts/ 2400 20 --parts --jobs=scene,sky ; the same with 2400 14 --jobs=boy,gran and 1900 14 --jobs=splash ; and --tall 1500 20 --jobs=scene and --tall 1500 14 --jobs=splash; and python fall.py parts/ all 640. Then python art/hero.py parts/"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image
SRC, OUT = Path(sys.argv[1]), Path(__file__).parent.parent / 'img' / 'hero'; OUT.mkdir(exist_ok=True)
load = lambda name: Image.open(SRC / f'{name}.png').convert('RGBA')
def save(name, a, q=82):
    a.save(OUT / f'{name}.webp', quality=q, method=6, alpha_quality=92); print(name, a.size, (OUT / f'{name}.webp').stat().st_size // 1024, 'KB')
def grass(im):
    """Where a foot or the rock stands in the ground there is no light: it gets the dark green of the shadow around it."""
    import cv2
    a = np.asarray(im).copy(); dark = ((a[..., :3].astype(int).sum(-1) < 150) & (a[..., 3] > 200)).astype('u1'); dark = cv2.dilate(cv2.morphologyEx(dark, cv2.MORPH_OPEN, np.ones((3, 3))), np.ones((9, 9)))
    n, parts, sizes, _ = cv2.connectedComponentsWithStats(dark); dark = np.isin(parts, [i for i in range(1, n) if sizes[i, 4] > 400 * im.width / 2400 and sizes[i, 1] > .8 * im.height]).astype('u1')
    soft = cv2.GaussianBlur(cv2.dilate(dark, np.ones((5, 5))).astype(float), (0, 0), 3)[..., None]; a[..., :3] = a[..., :3] * (1 - soft) + np.minimum(cv2.inpaint(a[..., :3].copy(), dark, 5, cv2.INPAINT_TELEA), (74, 124, 80)) * soft; return Image.fromarray(a)
def sheet(name, takes, cols, size, q=80):
    """All takes in one picture, row by row."""
    s = Image.new('RGBA', (size[0] * cols, size[1] * -(-len(takes) // cols)))
    for i, t in enumerate(takes): s.paste(t.resize(size, Image.LANCZOS), (i % cols * size[0], i // cols * size[1]))
    save(name, s, q)
want = sys.argv[2].split(',') if len(sys.argv) > 2 else ['scene', 'boy', 'gran', 'splash', 'sky', 'tall', 'tall-splash', 'fall']
if 'scene' in want: save('meadow-wide', grass(load('scene')), 86)
if 'tall' in want: save('meadow-tall', grass(load('tall-scene')), 86)
for who, size in (('boy', (448, 630)), ('gran', (420, 630))):
    if who in want: takes = [load(f'{who}-{i}') for i in range(14)]; save(f'{who}-sits', takes[0], 88); sheet(f'{who}-takes', takes, 7, size)
def wet(prefix, box, width):
    """The splash. Where the little white waves of the still pond lie in the way, the pond itself is taken."""
    pond = load(f'{prefix}scene'); k = pond.width / width; pond = pond.crop([round(v * k) for v in box]); out = []
    for i in range(15):
        a = load(f'{prefix}splash-{i}'); p = np.asarray(pond.resize(a.size, Image.LANCZOS)); q = np.asarray(a).copy(); dark = (q[..., 3] > 200) & (q[..., 2] < 150); q[dark] = p[dark]; out.append(Image.fromarray(q))
    return out
if 'splash' in want: sheet('splash-wide', wet('', (440, 220, 1010, 610), 1440), 5, (660, 452))
if 'tall-splash' in want: sheet('splash-tall', wet('tall-', (190, 250, 570, 640), 760), 5, (440, 452))
if 'fall' in want:
    sheet('fall', [load(f'fall-{i}') for i in range(26)], 6, (560, 560), 76)
    for i, name in enumerate(('scam', 'scam.2', 'scam.3')): a = load(f'hangs-{i + 1}'); k = a.width / 990; save(name, a.crop([round(v * k) for v in (253, 5, 737, 767)]), 84)
if 'sky' in want:
    def warm(im): a = np.asarray(im).astype(float); a[..., 1] = np.minimum(a[..., 1], a[..., 0] * .8 + 4); return Image.fromarray(a.astype('u1'))
    sheet('sun', [warm(load(f'sun-{i}').crop(load('sun-0').getbbox())) for i in range(4)], 4, (300, 300))
    for c in 'ab': a = np.asarray(load(f'cloud-{c}-0')).astype(float); grey = a[..., :3] @ (.35, .35, .3); a = np.dstack([np.clip(grey * f + 4, 0, 255) for f in (1, .985, .955)] + [a[..., 3]]).astype('u1'); a = Image.fromarray(a); save(f'cloud-{c}', a.crop(a.getbbox()), 86)  # without the green of the grass below
