"""Turns the parts that art/3d/hero.py renders into the hero's pictures in img/hero/.
   Run in art/3d: python hero.py parts/ 2400 20 --parts --jobs=scene,sky ; the same with 2400 14 --jobs=boy,gran and 1900 14 --jobs=splash ; and --tall 1500 20 --jobs=scene and --tall 1500 14 --jobs=splash. Then python art/hero.py parts/"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image
SRC, OUT = Path(sys.argv[1]), Path(__file__).parent.parent / 'img' / 'hero'; OUT.mkdir(exist_ok=True)
load = lambda name: Image.open(SRC / f'{name}.png').convert('RGBA')
def save(name, a, q=82):
    a.save(OUT / f'{name}.webp', quality=q, method=6, alpha_quality=92); print(name, a.size, (OUT / f'{name}.webp').stat().st_size // 1024, 'KB')
def sheet(name, takes, cols, size, q=80):
    """All takes in one picture, row by row."""
    s = Image.new('RGBA', (size[0] * cols, size[1] * -(-len(takes) // cols)))
    for i, t in enumerate(takes): s.paste(t.resize(size, Image.LANCZOS), (i % cols * size[0], i // cols * size[1]))
    save(name, s, q)
want = sys.argv[2].split(',') if len(sys.argv) > 2 else ['scene', 'boy', 'gran', 'splash', 'sky', 'tall', 'tall-splash']
if 'scene' in want: save('wide', load('scene')); save('wide-ahead', load('front'))
if 'tall' in want: save('tall', load('tall-scene')); save('tall-ahead', load('tall-front'))
for who, size in (('boy', (434, 588)), ('gran', (462, 560))):
    if who in want: takes = [load(f'{who}-{i}') for i in range(14)]; save(f'{who}-still', takes[0].resize(size, Image.LANCZOS), 84); sheet(who, takes, 7, size)
def wet(prefix, box, width):
    """The splash. Where the little white waves of the still pond lie in the way, the pond itself is taken."""
    pond = load(f'{prefix}scene'); k = pond.width / width; pond = pond.crop([round(v * k) for v in box]); out = []
    for i in range(15):
        a = load(f'{prefix}splash-{i}'); p = np.asarray(pond.resize(a.size, Image.LANCZOS)); q = np.asarray(a).copy(); dark = (q[..., 3] > 200) & (q[..., 2] < 150); q[dark] = p[dark]; out.append(Image.fromarray(q))
    return out
if 'splash' in want: sheet('splash', wet('', (440, 220, 1010, 610), 1440), 5, (660, 452))
if 'tall-splash' in want: sheet('tall-splash', wet('tall-', (190, 250, 570, 640), 760), 5, (440, 452))
if 'sky' in want:
    def warm(im): a = np.asarray(im).astype(float); a[..., 1] = np.minimum(a[..., 1], a[..., 0] * .8 + 4); return Image.fromarray(a.astype('u1'))
    sheet('sun', [warm(load(f'sun-{i}').crop(load('sun-0').getbbox())) for i in range(4)], 4, (300, 300))
    for c in 'ab': a = np.asarray(load(f'cloud-{c}-0')).astype(float); grey = a[..., :3] @ (.35, .35, .3); a = np.dstack([np.clip(grey * f + 4, 0, 255) for f in (1, .985, .955)] + [a[..., 3]]).astype('u1'); a = Image.fromarray(a); save(f'cloud-{c}', a.crop(a.getbbox()), 86)  # without the green of the grass below
