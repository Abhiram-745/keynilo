"""Turns the parts that art/3d/hero.py renders into the hero's pictures in img/hero/.
   Run in art/3d: python hero.py parts/ 2400 18 --parts --jobs=sky,scene ; 2400 14 --jobs=boy,gran ; 1520 9 --jobs=splash,calm ; the same for phones with --tall: 1500 18 --jobs=scene
   and 920 9 --jobs=splash,calm ; and python fall.py parts/ all 0 640 12 (and 1, 2, 3). Then python art/hero.py parts/"""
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
want = sys.argv[2].split(',') if len(sys.argv) > 2 else ['scene', 'boy', 'gran', 'calm', 'splash', 'sky', 'tall', 'tall-calm', 'tall-splash', 'fall']
if 'scene' in want: save('valley-wide', grass(load('scene')), 86)
if 'tall' in want: save('valley-tall', grass(load('tall-scene')), 86)
for who, size in (('boy', (448, 630)), ('gran', (420, 630))):
    if who in want: takes = [load(f'{who}-{i}') for i in range(14)]; save(f'{who}-sits', takes[0], 88); sheet(f'{who}-takes', takes, 7, size)
def pond(name, takes, cols, size, q):
    """Takes of the water. What is quite see-through is left empty, so that the file stays small."""
    out = []
    for t in takes: a = np.asarray(t).copy(); a[a[..., 3] < 6] = 0; out.append(Image.fromarray(a))
    sheet(name, out, cols, size, q)
count = lambda name: len(list(SRC.glob(f'{name}-*.png')))
for way, small, big in (('', (660, 208), (600, 411)), ('tall-', (460, 235), (460, 472))):
    kind = 'tall' if way else 'wide'
    if f'{way}calm' in want: pond(f'calm-{kind}', [load(f'{way}calm-{i}') for i in range(count(f'{way}calm'))], 4, small, 80)
    if f'{way}splash' in want: pond(f'plunge-{kind}', [load(f'{way}splash-{i}') for i in range(count(f'{way}splash'))], 6, big, 74)
if 'fall' in want:
    for n in range(4):
        sheet(f'fall-{n}', [load(f'fall{n}-{i}') for i in range(20)], 5, (560, 560), 74)
        for i in range(3): a = load(f'hangs{n}-{i + 1}'); k = a.width / 990; save(f'bait-{n}' + (f'.{i + 1}' if i else ''), a.crop([round(v * k) for v in (253, 5, 737, 767)]), 84)
if 'sky' in want:
    def warm(im): a = np.asarray(im).astype(float); a[..., 1] = np.minimum(a[..., 1], a[..., 0] * .8 + 4); return Image.fromarray(a.astype('u1'))
    sheet('sun', [warm(load(f'sun-{i}').crop(load('sun-0').getbbox())) for i in range(4)], 4, (300, 300))
    for c in 'abc':                                         # pale blue in the shade, like a sky, and without the green of the grass below
        takes = [load(f'cloud-{c}-{i}') for i in range(3)]; box = np.array([a.getbbox() for a in takes]); box = (*box[:, :2].min(0), *box[:, 2:].max(0)); out = []
        for a in takes: a = np.asarray(a.crop(box)).astype(float); g = np.clip((a[..., :3] @ (.35, .35, .3) - 120) / 125, 0, 1)[..., None]; out.append(Image.fromarray(np.dstack([np.array((146, 197, 224)) * (1 - g) + np.array((246, 251, 253)) * g, a[..., 3]]).astype('u1')))
        sheet(f'sky-{c}', out, 3, (round(300 * out[0].width / out[0].height), 300), 84)
