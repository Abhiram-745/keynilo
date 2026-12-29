"""Turns the parts that art/3d/valley.py renders into the footer's pictures in img/footer/, and prints where they stand (in k, 1/1248 of the picture's width).
   Run: python art/3d/valley.py parts/ 2200 18 1560 --parts, then python art/foot.py parts/. The messages that move are drawn by pit.js, from img/footer/pit.bin: python art/3d/valley.py img/footer/pit.bin --bodies"""
import sys
from pathlib import Path
import cv2
import numpy as np
from PIL import Image
from scipy.ndimage import binary_dilation, gaussian_filter

SRC, OUT = Path(sys.argv[1]), Path(__file__).parent.parent / 'img' / 'footer'
load = lambda name: np.asarray(Image.open(SRC / f'{name}.png').convert('RGBA')).astype(np.float32)
def save(name, a, q=84):
    Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).save(OUT / f'{name}.webp', quality=q, method=6, alpha_quality=95)
    print(name, a.shape[1::-1], (OUT / f'{name}.webp').stat().st_size // 1024, 'KB', end='  ')
def tight(a, left, top, unit):
    """Without the empty border; and its place: left, top, width, in k."""
    ys, xs = np.where(a[..., 3] > 6)
    a = a[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    print([round(float(v), 1) for v in (left + xs.min() / unit, top + ys.min() / unit, a.shape[1] / unit)])
    return a

scene = load('scene'); unit = scene.shape[1] / 1248; at = lambda v: round(v * unit)
tall = scene[at(120):at(1130), at(150):at(1010)]
save('valley-tall', tall, 82); print()
wide = scene.copy()
hidden = np.zeros(wide.shape[:2], np.float32); hidden[at(850):, at(170):at(1078)] = 1      # the card with the links stands here
wide[..., 3] *= 1 - gaussian_filter(hidden, 6); wide[hidden > 0, :3] *= 0
save('valley-wide', wide, 82); print()

# The K, and what lies in front of its feet.
k = load('k'); save('valley-k', tight(k, 580, 380, 2 * unit), 88)
front = load('front'); H, W = front.shape[:2]
feet = np.zeros((H, W), np.uint8); whole = cv2.resize(k[..., 3], None, fx=.5, fy=.5, interpolation=cv2.INTER_AREA)
x, y = at(580) - at(560), at(540) - at(380)
part = whole[y:y + H]; feet[:part.shape[0], x:x + part.shape[1]] = (part > 8)[:, :W - x]
front[..., 3] *= np.clip(gaussian_filter(binary_dilation(feet, iterations=at(24)).astype(np.float32), 2.5), 0, 1)
save('valley-front', tight(front, 560, 540, unit), 86)
save('valley-bucket', tight(load('bucket'), 840, 290, 2 * unit), 88)
