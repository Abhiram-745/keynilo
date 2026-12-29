"""Cuts Jyoti's pictures in art/clay-footer/ into the pieces of the footer: the hills without the sky, the front of the pit, the slide and its
   near rail (things roll between the two), and the round discs. Run: python art/clayfoot.py [folder with name.png and logo.png from art/3d/name.py]"""
import sys
from pathlib import Path
import cv2
import numpy as np
from PIL import Image
from scipy.interpolate import PchipInterpolator
from scipy.ndimage import gaussian_filter, gaussian_filter1d

HERE = Path(__file__).parent
SRC, OUT = HERE / 'clay-footer', HERE.parent / 'img' / 'clay'
load = lambda name: np.asarray(Image.open(SRC / f'{name}.webp').convert('RGBA')).astype(np.float32)
def save(name, a, q=84):
    Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).save(OUT / f'{name}.webp', quality=q, method=6, alpha_quality=95)
    print(name, a.shape, (OUT / f'{name}.webp').stat().st_size // 1024, 'KB')
def bigger(a, k):
    p = a.copy(); p[..., :3] *= p[..., 3:] / 255
    p = cv2.resize(p, None, fx=k, fy=k, interpolation=cv2.INTER_CUBIC if k > 1 else cv2.INTER_AREA)
    p[..., :3] /= np.maximum(p[..., 3:] / 255, 1e-3)
    return p

# The landscape. The front meadow's edge is found column by column near a line drawn by hand: there the green turns darker and bluer.
land = load('landscape'); h, w = land.shape[:2]; x = np.arange(w)
near = PchipInterpolator([0, 100, 230, 330, 450, 560, 660, 760, 860, 960, 1100, 1248], [450, 440, 434, 437, 451, 452, 441, 428, 421, 428, 444, 457])(x)
warm = gaussian_filter(land[..., 0] - land[..., 2], (1.2, 3))
fall = -np.gradient(warm, axis=0)
rows = np.arange(h)[:, None]
score = np.where(abs(rows - near) < 9, fall, -99) - .12 * abs(rows - near)
edge = gaussian_filter1d(np.clip(score.argmax(0), near - 9, near + 9), 5)
K = 1.6
front = land.copy(); front[..., 3] = 255 * np.clip(rows - edge - 1, 0, 1)
top = int(edge.min()) - 4
front = front[top:, ::-1]  # turned round, so that its dip lies where the pit is
print('front starts at', top, 'edge', [round(float(edge[i])) for i in range(0, w, 104)])
# The meadow goes on for as long as the footer needs: the lower part once more, upside down, blended in.
low = land[620:, ::-1]; tail = low[::-1]
long = np.concatenate([front, tail, low, tail, low, tail], 0)
save('pit', bigger(long[:1460], K), 78)
# The sky goes: hills are greener than the cream behind them.
green = land[..., 1] - (land[..., 0] * .55 + land[..., 2] * .45)
sky = np.zeros((h, w), np.float32)
line = PchipInterpolator([0, 90, 200, 275, 330, 420, 470, 570, 650, 748, 862, 960, 1040, 1110, 1200, 1248], [187, 181, 184, 194, 228, 286, 272, 261, 266, 285, 316, 305, 299, 299, 312, 328])(x)
grad = np.gradient(gaussian_filter(land[..., 2], (1, 2.5)), axis=0)
found = np.where(abs(rows - line) < np.where((x > 660) & (x < 850), 4, 14), -grad, -99) - .05 * abs(rows - line)
rim = gaussian_filter1d(found.argmax(0).astype(float), 3)
alpha = np.clip(rows - rim + .2, 0, 1)
# The one tree that stands in front of the sky keeps its own outline.
tree = (land[..., 1] > land[..., 0] + 14) & (abs(x[None] - 1033) < 30) & (rows > 284)
alpha = np.maximum(alpha, gaussian_filter(tree.astype(np.float32), .6))
hills = land.copy(); hills[..., 3] = 255 * alpha
hills = hills[170:680]
save('hills', bigger(hills, K), 82)

# The slide, and once more only what is in front of whatever rolls in it.
slide = load('slide')
box = (166, 80, 1092, 808)
def cut(points):
    m = np.zeros(slide.shape[:2], np.uint8)
    cv2.fillPoly(m, [np.array(points, np.int32)], 255, cv2.LINE_AA)
    return cv2.GaussianBlur(m.astype(np.float32), (0, 0), 1)
rails = cut([(160, 134), (178, 137), (200, 139), (240, 147), (300, 158), (400, 178), (450, 193), (500, 201), (560, 207), (610, 221), (680, 228), (740, 243), (800, 254), (822, 268), (832, 288), (826, 306), (800, 316), (780, 340), (160, 240)])
rails = np.maximum(rails, cut([(960, 330), (948, 340), (920, 355), (880, 362), (850, 378), (800, 395), (740, 402), (700, 411), (640, 421), (590, 430), (540, 446), (480, 452), (440, 463), (416, 480), (406, 497), (416, 516), (440, 528), (480, 510), (700, 480), (860, 450), (960, 400)]))
rails = np.maximum(rails, cut([(270, 520), (288, 545), (310, 565), (350, 585), (400, 607), (450, 612), (500, 618), (560, 632), (640, 642), (720, 658), (800, 672), (850, 686), (900, 700), (950, 700), (985, 688), (1010, 660), (1030, 640), (1040, 638), (1062, 654), (1078, 648), (1092, 660), (1092, 820), (240, 820), (240, 520)]))
rail = slide.copy(); rail[..., 3] *= rails / 255
x0, y0, x1, y1 = box
save('slide', slide[y0:y1, x0:x1], 84)
save('slide-rail', rail[y0:y1, x0:x1], 84)

for name in ('message', 'email', 'photo', 'website', 'family', 'hook', 'prize', 'bank'):
    a = load(name)
    solid = cv2.morphologyEx((a[..., 3] > 128).astype(np.uint8), cv2.MORPH_OPEN, np.ones((9, 9)))
    n, lab, stats, _ = cv2.connectedComponentsWithStats(solid)
    i = 1 + stats[1:, 4].argmax()
    a[..., 3] *= cv2.dilate((lab == i).astype(np.uint8), np.ones((5, 5)))
    X, Y, W, H = stats[i, :4]
    a = np.pad(a[max(0, Y - 2):Y + H + 2, max(0, X - 2):X + W + 2], ((0, 0), (0, 0), (0, 0)))
    save(f'disc-{name}', cv2.resize(bigger(a, 220 / max(a.shape[:2])), (220, 220)), 84)

# The bubble and the phone that sit on the name, from the picture of it, and a piece of a yellow leg as the post of the sign.
name = np.asarray(Image.open(OUT / 'keynilo.webp').convert('RGBA')).astype(np.float32)
def piece(out, box_, mask):
    x0, y0, x1, y1 = box_
    a = name[y0:y1, x0:x1].copy(); r, g, b = a[..., 0], a[..., 1], a[..., 2]
    m = cv2.morphologyEx(mask(r, g, b).astype(np.uint8), cv2.MORPH_OPEN, np.ones((3, 3)))
    n, lab, stats, _ = cv2.connectedComponentsWithStats(m)
    m = (lab == 1 + stats[1:, 4].argmax()).astype(np.uint8)
    line = max(cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)[0], key=cv2.contourArea)
    if out == 'name-bubble':
        # The upper half is an oval with shine on it: its hull.
        up = m.copy(); up[110:] = 0
        hull = cv2.fillPoly(np.zeros_like(m), [cv2.convexHull(cv2.findNonZero(up))], 1)
        line = max(cv2.findContours(hull | m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)[0], key=cv2.contourArea)
    if out == 'name-phone': line = cv2.convexHull(line)
    m = np.zeros((m.shape[0] * 8, m.shape[1] * 8), np.uint8)
    pts = np.stack([gaussian_filter1d(line[:, 0, i].astype(float) if len(line) > 200 else np.interp(np.linspace(0, len(line), 400), np.arange(len(line) + 1), np.r_[line[:, 0, i], line[0, 0, i]]), 1.5, mode='wrap') for i in (0, 1)], 1)
    cv2.fillPoly(m, [np.int32(pts * 8 + 4)], 255)
    if out == 'name-bubble':
        # Its three dots are pieces of their own, which hop.
        hole = cv2.dilate(((g > 130) & (cv2.erode((m > 0).astype(np.uint8), np.ones((90, 90)))[4::8, 4::8] > 0)).astype(np.uint8), np.ones((13, 13)))
        hole[:58] = 0; hole[124:] = 0
        a[..., :3] = cv2.inpaint(np.clip(a[..., :3], 0, 255).astype(np.uint8), hole, 9, cv2.INPAINT_TELEA)
    m = cv2.erode(m, np.ones((15, 15)))
    a[..., 3] = cv2.resize(m, (a.shape[1], a.shape[0]), interpolation=cv2.INTER_AREA)
    print(out, 'left %.2f%% top %.2f%% width %.2f%%' % (x0 / 20, y0 / 6.67, (x1 - x0) / 20)); save(out, a, 90)
piece('name-bubble', (672, 142, 928, 372), lambda r, g, b: (r > 70) & (r > g + 34) & (g < 175) & (r - g > .3 * r))
piece('name-heart', (1700, 355, 1896, 520), lambda r, g, b: (r > 90) & (r > g + 40))
piece('name-phone', (1474, 296, 1648, 532), lambda r, g, b: (r > 150) & (g > 90) & (b < 110) & (r > g + 20))
# The sleeping cat without the letters under it, in its eight breaths. The right tip of its ear was cut off in those photos and comes from the picture.
for n in range(1, 9):
    nap = np.asarray(Image.open(OUT / f'nap-{n}.webp').convert('RGBA')).astype(np.float32)
    H = round(nap.shape[0] * 704 / nap.shape[1])
    nap = bigger(nap, 704 / nap.shape[1])[:H, :704]
    a = np.zeros((H, 734, 4), np.float32); a[:, :704] = nap
    a[10:H, 703:] = name[:H - 10, 683:714]
    a[190:, 700:] = 0
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    m = ((a[..., 3] > 120) & (r > 78) & (r > g * 1.05) & (r > b * 1.12)).astype(np.uint8)
    m = cv2.morphologyEx(cv2.morphologyEx(m, cv2.MORPH_OPEN, np.ones((3, 3))), cv2.MORPH_CLOSE, np.ones((5, 5)))
    _, lab, stats, _ = cv2.connectedComponentsWithStats(m)
    m = (lab == 1 + stats[1:, 4].argmax()).astype(np.uint8)
    lines, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    full = cv2.fillPoly(np.zeros_like(m), lines, 1).astype(np.float32)
    a[..., 3] = 255 * np.clip((cv2.GaussianBlur(full, (0, 0), 1.6) - .5) * 1.7 + .35, 0, 1)
    save(f'doze-{n}', bigger(a, .8), 86)
save('post', slide[222:262, 291:340], 88)

if len(sys.argv) > 1:
    done = Path(sys.argv[1])
    name = np.asarray(Image.open(done / 'name.png').convert('RGBA')).astype(np.float32)
    # The shadow on the ground fades out before the picture ends.
    H, W = name.shape[:2]; yy, xx = np.mgrid[:H, :W]
    fade = np.clip(np.minimum(xx, W - 1 - xx) / 150, 0, 1) * np.clip((H - 1 - yy) / 38, 0, 1)
    dark = name[..., :3].max(-1) < 40
    name[..., 3] *= np.where(dark, fade * .8, 1)
    save('name-3d', name, 86)
    logo = Image.open(done / 'logo.png').convert('RGBA'); logo.crop(logo.getbbox()).resize((420, 414)).save(OUT / 'logo.webp', quality=88)
