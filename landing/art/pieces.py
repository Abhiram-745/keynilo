"""Turns what art/3d/name.py renders into the page's pictures in img/clay/: the letters of the footer's name, the buttons and the plane's smoke.
   Run: python art/3d/name.py letters pieces/ (and buttons, and smoke), then python art/pieces.py pieces/ [--letters-only]"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image
from scipy.ndimage import binary_dilation, gaussian_filter, label

SRC, OUT = Path(sys.argv[1]), Path(__file__).parent.parent / 'img' / 'clay'
def save(name, a, q=86):
    a.save(OUT / f'{name}.webp', quality=q, method=6, alpha_quality=95); print(name, a.size, (OUT / f'{name}.webp').stat().st_size // 1024, 'KB')
for name in 'kaution':
    a = Image.open(SRC / f'name-{name}.png').convert('RGBA'); W, H = a.size; alpha = np.asarray(a)[..., 3]; mask, count = label(alpha > 90); mask = mask == 1 + np.argmax(np.bincount(mask.ravel())[1:])
    if name == 'i': mask = alpha > 90
    ys, xs = np.where(binary_dilation(mask, iterations=2))
    mask = binary_dilation(mask, iterations=2); a.putalpha(Image.fromarray(np.where(mask, alpha, 0).astype('uint8')))
    left, top, right, bottom = xs.min(), ys.min(), xs.max() + 1, ys.max() + 1
    save(f'letter-{name}', a.crop((left, top, right, bottom)))
    print(f'   .l-{name} {{ left: {left / W * 100:.2f}%; top: {top / H * 100:.2f}%; width: {(right - left) / W * 100:.2f}% }}')
floor = Image.open(SRC / 'name-floor.png').convert('RGBA').resize((867, 283), Image.LANCZOS); shade = np.asarray(floor)[..., 3].astype(float)
y, x = np.mgrid[0:283, 0:867]; edge = np.clip(np.minimum(np.minimum(x, 866 - x) / 40, (282 - y) / 26), 0, 1)
dark = np.zeros((283, 867, 4), 'uint8'); dark[..., :3] = (18, 38, 10); dark[..., 3] = np.clip(shade - np.percentile(shade, 40), 0, 255) * edge * .8
a = Image.open(OUT / 'letter-k.webp'); save('logo', a.resize((96, round(96 * a.height / a.width)), Image.LANCZOS), 92)
save('letter-floor', Image.fromarray(dark), 70)
if '--letters-only' in sys.argv: sys.exit(0)
for colour in ('dark', 'lime', 'cream'):
    for take in (1, 2, 3):
        # A little more light on the upper edge and shade on the lower one, so that it still looks thick when it is small.
        a = np.asarray(Image.open(SRC / f'button-{colour}-{take}.png').convert('RGBA')).astype(float); soft = gaussian_filter(a[..., 3] / 255, 15)
        slope = np.gradient(soft, axis=0)[..., None] * 30; a[..., :3] = np.where(slope > 0, a[..., :3] + (255 - a[..., :3]) * np.minimum(slope, 1) * (.34 if colour == 'dark' else .5), a[..., :3] * (1 + np.maximum(slope, -1) * .42))
        save(f'button-{colour}-{take}', Image.fromarray(a.clip(0, 255).astype('uint8')), 86)
sheet = Image.new('RGBA', (9 * 200, 400))
for kind in (1, 2):
    for take in range(9): sheet.paste(Image.open(SRC / f'smoke-{kind}-{take + 1}.png').convert('RGBA').resize((200, 200), Image.LANCZOS), (take * 200, (kind - 1) * 200))
save('smoke', sheet)
