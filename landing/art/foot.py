"""Cuts Jyoti's five pictures in art/footer/ into the footer's pieces: the scene for wide and tall screens (the wide one goes on downwards, so that
   the pit runs along both sides of the links), the near wall of the slide, the bucket, nine bubbles and the K. Run: python art/foot.py"""
from pathlib import Path
import cv2
import numpy as np
from PIL import Image
from scipy.ndimage import binary_closing, binary_erosion, binary_fill_holes, gaussian_filter, label

HERE = Path(__file__).parent
SRC, OUT = HERE / 'footer', HERE.parent / 'img' / 'footer'
OUT.mkdir(exist_ok=True)
load = lambda name: np.asarray(Image.open(SRC / f'{name}.webp').convert('RGBA')).astype(np.float32)
def save(name, a, q=84):
    Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).save(OUT / f'{name}.webp', quality=q, method=6, alpha_quality=95)
    print(name, a.shape, (OUT / f'{name}.webp').stat().st_size // 1024, 'KB')
def scale(a, k):
    p = a.copy(); p[..., :3] *= p[..., 3:] / 255
    p = cv2.resize(p, None, fx=k, fy=k, interpolation=cv2.INTER_LANCZOS4 if k > 1 else cv2.INTER_AREA)
    if k > 1: p[..., :3] += .55 * (p[..., :3] - cv2.GaussianBlur(p[..., :3], (0, 0), 1.1 * k))
    p[..., 3] = np.clip(p[..., 3], 0, 255)
    p[..., :3] = np.clip(p[..., :3] / np.maximum(p[..., 3:] / 255, 1e-3), 0, 255)
    return p
def alone(a, grow=0):
    """The one big thing in a picture, without the specks around it."""
    solid = a[..., 3] > 170
    names, _ = label(solid)
    solid = binary_erosion(binary_fill_holes(binary_closing(names == np.bincount(names[names > 0]).argmax(), iterations=2)), iterations=2)
    out = a.copy(); out[..., 3] = 255 * np.clip(gaussian_filter(solid.astype(np.float32), .9) * 1.15 - .07, 0, 1)
    ys, xs = np.where(out[..., 3] > 3)
    return out[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
def shaded(a, by, soft, dark):
    """With a soft shadow under it, in a margin of 'soft' on every side."""
    m = int(soft * 1.6)
    p = np.pad(a, ((m, m), (m, m), (0, 0)))
    shade = np.roll(gaussian_filter(p[..., 3], soft * .5), by, 0) / 255 * dark
    top = p[..., 3] / 255
    alpha = top + shade * (1 - top)
    rgb = (p[..., :3] * top[..., None] + np.array([12, 32, 20]) * (shade * (1 - top))[..., None]) / np.maximum(alpha, 1e-3)[..., None]
    return np.dstack([rgb, alpha * 255])

# The bubbles, three rows of three.
sheet = load('bubbles')
names = ['lime', 'cream', 'forest', 'yellow', 'sky', 'pink', 'hook', 'alert', 'lock']
bubbles = {}
for i, name in enumerate(names):
    y, x = i // 3, i % 3
    bubbles[name] = alone(sheet[y * 324 + 40:y * 324 + 362, x * 324 + 26:x * 324 + 350])
    save(f'bubble-{name}', scale(shaded(bubbles[name], 7, 14, .55), .72), 86)
save('k', scale(alone(load('k')), .6), 88)

def seam(a, b, over):
    """b under a: where they overlap, the cut follows the line along which the two differ least."""
    x, y = a[-over:, :, :3], b[:over, :, :3]
    cost = gaussian_filter(np.abs(x - y).sum(2), 1) + 4
    best = cost.copy()
    for c in range(1, cost.shape[1]):
        before = np.pad(best[:, c - 1], 2, constant_values=1e9)
        best[:, c] += np.min([before[i:i + over] for i in range(5)], 0)
    row = int(best[:, -1].argmin()); line = [row]
    for c in range(cost.shape[1] - 1, 0, -1):
        lo = max(0, row - 2); row = lo + int(best[lo:row + 3, c - 1].argmin()); line.append(row)
    line = np.array(line[::-1])
    under = np.clip(np.arange(over)[:, None] - line + .5, 0, 1)[..., None]
    mixed = a[-over:] * (1 - under) + b[:over] * under
    return np.concatenate([a[:-over], mixed, b[over:]]), len(a) - over + line

wide = load('scene-wide'); W = wide.shape[1]
pile = scale(load('pit')[395:636], 1.12); cut = (pile.shape[1] - W) // 2; pile = pile[:, cut:cut + W]; pile[..., 3] = 255
long, lines = wide, []
for part in [pile, pile[:, ::-1], pile, pile[:, ::-1], pile]:
    long, line = seam(long, part, 84); lines.append(line)
long = long[:1720]
# Single bubbles lie over every cut, so that no line can be seen.
rng = np.random.default_rng(5)
good = names[:6]
def lay(name, x, y, w, turn):
    p = shaded(bubbles[name], 6, 12, .6)
    h0, w0 = p.shape[:2]; k = w / 272
    m = cv2.getRotationMatrix2D((w0 / 2, h0 / 2), turn, k); m[0, 2] += x - w0 / 2; m[1, 2] += y - h0 / 2
    p = p.copy(); p[..., :3] *= p[..., 3:] / 255
    q = cv2.warpAffine(p, m, (W, len(long)), flags=cv2.INTER_AREA)
    long[..., :3] = q[..., :3] + long[..., :3] * (1 - q[..., 3:] / 255)
for n, line in enumerate(lines):
    order = list(range(-10, W + 40, 74)); rng.shuffle(order)
    for i, x in enumerate(order):
        x = x + rng.integers(-12, 12); y = line[min(W - 1, max(0, x))] + rng.integers(-14, 18)
        if y < 1700: lay(good[(i * 5 + n) % 6], x, y, rng.integers(94, 116), rng.integers(-40, 40))
# The middle is behind the links.
long[880:, 190:W - 190, :3] = [248, 242, 227]
save('scene-wide', scale(long, 1.7)[..., :3], 80)
tall = load('scene-tall')
save('scene-tall', scale(tall, 1.5)[..., :3], 82)

def part(picture, name, points=None, box=None):
    if points:
        m = np.zeros(picture.shape[:2], np.uint8); cv2.fillPoly(m, [np.array(points, np.int32) * 16], 255, cv2.LINE_AA, 4)
        m = m.astype(np.float32)
    else:
        l, t, r, b = box; red, green, blue = picture[..., 0], picture[..., 1], picture[..., 2]
        on = (red > green * 1.5) | (blue > red * 1.25) & (blue > green * .86)
        here = np.zeros_like(on); here[t:b, l:r] = on[t:b, l:r]
        names_, _ = label(here); here = names_ == np.bincount(names_[names_ > 0]).argmax()
        m = 255 * np.clip(gaussian_filter(binary_closing(here, iterations=2).astype(np.float32), .7) * 1.2 - .1, 0, 1)
    out = picture.copy(); out[..., 3] = m
    ys, xs = np.where(m > 2); t, b, l, r = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1
    print(name, 'at', l, t, 'size', r - l, b - t)
    save(name, scale(out[t:b, l:r], 1.7), 86)
part(wide, 'wall-wide', [(253, 338), (262, 334), (280, 337), (295, 350), (303, 365), (310, 385), (322, 405), (335, 420), (350, 430), (380, 436), (398, 446), (412, 463), (425, 485), (437, 505), (455, 522), (480, 537), (494, 545), (499, 560), (506, 574), (512, 583), (480, 575), (445, 550), (425, 515), (405, 480), (385, 465), (350, 460), (325, 435), (305, 395), (285, 370), (265, 362)])
part(tall, 'wall-tall', [(150, 668), (160, 664), (178, 668), (192, 685), (198, 705), (205, 735), (218, 757), (235, 770), (262, 776), (280, 790), (293, 815), (303, 840), (318, 867), (338, 887), (358, 898), (365, 915), (374, 931), (382, 938), (360, 928), (320, 905), (305, 880), (290, 840), (275, 812), (240, 800), (218, 782), (200, 750), (180, 705), (160, 695)])
part(wide, 'bucket-wide', box=(888, 398, 998, 532))
part(tall, 'bucket-tall', box=(612, 734, 724, 876))
