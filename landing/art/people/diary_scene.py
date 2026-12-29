"""The boy who writes in his diary, for puppets.js: his whole arm is one piece that bends from the elbow, the page under it is painted
clean, and his handwriting is a picture of its own that the tip of the pencil uncovers. Head, face and curtains come from puppet.py,
which has to run first: python3 puppet.py diary && python3 diary_scene.py (needs numpy and opencv-python-headless)."""
import json
from pathlib import Path

import cv2
import numpy as np

from puppet import GAP, SITE, fill, grow, round_brush, snap

picture = cv2.imread(str(SITE / 'img/paintings/diary.webp'), cv2.IMREAD_UNCHANGED)
H, W = picture.shape[:2]
alpha = picture[..., 3].astype(np.float32) / 255
colour = grow(picture[..., :3], alpha > .92)
rig = json.loads((SITE / 'people/diary.puppet.json').read_text())
old = cv2.imread(str(SITE / 'people/diary.webp'), cv2.IMREAD_UNCHANGED)
piece = {k: old[y:y + h, x:x + w] for k, (x, y, w, h, *_) in rig['layers'].items()}
place = {k: v[4:] for k, v in rig['layers'].items()}

# The arm, from the shoulder to the pencil.
HAND = [(186, 489), (188, 486), (196, 490), (210, 494.5), (225, 494), (238, 497), (250, 498.5), (256, 495.5), (258, 491.5), (266, 492.5), (275, 487), (283, 484.5), (287, 480), (293, 486),
        (300.5, 495), (301.5, 494), (298, 484), (292.5, 476), (293, 468), (289, 456), (283, 444), (277, 437.5), (262, 435), (246, 412), (229.5, 391), (224, 384), (218, 381.5), (213, 386), (214, 392), (220, 400), (232, 417),
        (241, 431), (230, 431), (215, 437), (200, 443), (197, 443)]
SLEEVE = [(189, 489), (187.5, 474), (188, 462), (191, 451), (199, 443.5), (184, 440), (172, 437), (160, 430), (145, 428), (131, 424), (122, 412), (112, 396), (98, 384), (70, 380), (52, 384), (46, 405), (41, 440), (42, 455), (46, 468), (55, 478), (68, 486), (90, 492), (120, 496.5), (150, 497.5), (165, 494.5), (178, 495)]
arm = np.maximum(snap(fill([HAND], (H, W)), colour, alpha, 3), fill([SLEEVE], (H, W)))
pencil = fill([[(287, 480), (300.8, 495.5), (302, 494.3), (298, 484), (292.5, 476)], [(262, 435), (246, 412), (229.5, 391), (224, 383.5), (218, 381.5), (213, 386), (214, 392), (220, 400), (232, 417), (243, 432)]], (H, W))
arm = np.maximum(arm, pencil)

# What is behind it, as flat fields with the grain of the paint.
yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
flat = lambda x, y, r=5: np.median(colour[y - r:y + r + 1, x - r:x + r + 1].reshape(-1, 3), axis=0).astype(np.float32)
behind = colour.astype(np.float32).copy()
def lay(shade, polygon, much=1.):
    global behind
    on = fill([polygon], (H, W))[..., None] * much
    behind = behind * (1 - on) + np.float32(shade) * on
guess = behind.copy()
keep, behind = behind, guess
lay(flat(200, 420), [(120, 380), (300, 380), (300, 470), (120, 470)])                                # the jumper
lay(flat(200, 380), [(180, 370), (262, 370), (262, 393.5), (245, 395.8), (225, 397.8), (200, 398.5), (180, 397.8)])  # its stripe
lay(flat(300, 442, 3), [(60, 452), (180, 447), (272, 436.5), (320, 428), (320, 500), (60, 505)])       # the table in the shade
lay(flat(120, 512), [(60, 499), (190, 497), (190, 530), (60, 530)])
page = [(186, 492.5), (230, 478), (287, 459.5), (296, 464), (330, 482), (372, 502), (340, 512), (285, 534.5), (240, 516)]
lay((206, 236, 252), page)
near = np.clip(((xx - 186) * .33 + (yy - 492)) / 60, 0, 1)[..., None]
lay(flat(270, 527, 3), page, .35)
grain = cv2.GaussianBlur(np.random.default_rng(4).normal(0, 7, (H, W)).astype(np.float32), (0, 0), .7)[..., None]
guess, behind = np.clip(cv2.GaussianBlur(behind, (0, 0), .7) + grain, 0, 255), keep
hole = cv2.dilate((arm > .02).astype(np.uint8), round_brush(6)).astype(np.float32) * np.clip((xx - 150) / 14, 0, 1)
hole = np.maximum(hole, fill([[(198, 484), (262, 488), (296, 474), (304, 497), (292, 503), (262, 507), (205, 506), (187, 497)]], (H, W)))    # the shadow of the hand
hole = np.maximum(hole, fill([[(270, 508), (290, 488), (318, 484), (346, 492), (346, 503), (292, 527), (268, 524)]], (H, W)))   # the old lines
hole = cv2.GaussianBlur(hole, (0, 0), 1.2)[..., None]
painted = behind * (1 - hole) + guess * hole

# The room, without the head, the curtains' lower halves and the arm.
room = old_room = piece['room'].astype(np.float32)
free = np.ones((H, W), np.float32)
for k in ('head', 'curtain1', 'curtain2'):
    x, y = place[k]
    h, w = piece[k].shape[:2]
    free[y:y + h, x:x + w] = np.minimum(free[y:y + h, x:x + w], 1 - (cv2.dilate(piece[k][..., 3], round_brush(5)) > 4))
own = np.maximum(free, (yy > 392) * (xx < 480) * 1.)[..., None]
room = np.dstack([painted * own + old_room[..., :3] * (1 - own), (np.where(own > .5, alpha[..., None] * 255, old_room[..., 3:]))])

def sprite(bgr, a):
    ys, xs = np.nonzero(a > .01)
    x, y, X, Y = xs.min(), ys.min(), xs.max() + 1, ys.max() + 1
    return np.dstack([bgr, np.round(np.clip(a, 0, 1) * 255)])[y:Y, x:X].clip(0, 255).astype(np.uint8), int(x), int(y)

out = {'room': (room.clip(0, 255).astype(np.uint8), 0, 0)}
for k in ('curtain2', 'curtain1', 'head', 'brow1', 'brow2', 'mouth', 'eye1', 'lid1', 'eye2', 'lid2'):
    out[k] = (piece[k], *place[k])
soft = cv2.GaussianBlur(fill([[(200, 490), (262, 486), (292, 480), (298, 494), (262, 502), (212, 502)]], (H, W)), (0, 0), 4) * .3
out['shade'] = sprite(np.full((H, W, 3), (40, 70, 120), np.float32), soft)
arm = np.clip((cv2.GaussianBlur(arm, (0, 0), 1.3) - .3) / .5, 0, 1)
inner = grow(colour, cv2.erode((arm > .97).astype(np.uint8), round_brush(1)) > 0).astype(np.float32)
lead = fill([[(295.5, 489.5), (298.5, 487.5), (301.8, 494), (300.8, 495.6)]], (H, W))[..., None]
out['arm'] = sprite(inner * (1 - lead) + np.float32((24, 28, 34)) * lead, arm)

# His handwriting. He sits behind the table, so it runs from right to left. puppets.js has the same formula.
def line(i, u):
    x, y = [(330, 505), (319, 494.5), (308, 484)][i]
    a = 2 * np.pi * (8 * u + .3 * np.sin(11 * u + i))
    high = (2 + 1.1 * np.sin(23 * u + 2 * i) + .7 * np.sin(41 * u + i)) * np.clip(np.abs(u - .36 - .13 * i) * 16 - .3, .06, 1) * np.clip(np.sin(u * np.pi) * 6, 0, 1)
    along, up = 57 * u + 1.5 * np.sin(a), high * (1 - np.cos(a)) / 2 * 1.9
    return x - .942 * along + .25 * up, y + .335 * along + .97 * up - 1
for i in range(3):
    big = np.zeros((H * 4, W * 4), np.uint8)
    q = np.stack(line(i, np.linspace(0, 1, 500)), 1)
    cv2.polylines(big, [np.round(q * 4 * 16).astype(np.int32)], False, 255, 4, cv2.LINE_AA, 4)
    a = cv2.resize(big, (W, H), interpolation=cv2.INTER_AREA).astype(np.float32) / 255
    out[f'line{i + 1}'] = sprite(np.full((H, W, 3), (84, 88, 96), np.float32), a * .9)

wide, x, y, row, places = 1024, 0, 0, 0, {}
for k, (image, px, py) in sorted(out.items(), key=lambda s: -s[1][0].shape[0]):
    h, w = image.shape[:2]
    if x + w + 2 * GAP > wide:
        x, y, row = 0, y + row, 0
    places[k] = [x + GAP, y + GAP, w, h, px, py]
    x, row = x + w + 2 * GAP, max(row, h + 2 * GAP)
sheet = np.zeros((y + row, wide, 4), np.uint8)
for k, (image, *_) in out.items():
    sx, sy, w, h = places[k][:4]
    sheet[sy:sy + h, sx:sx + w] = image
sheet[..., :3] = np.where(sheet[..., 3:] > 0, sheet[..., :3], cv2.dilate(sheet[..., :3], round_brush(2)))
cv2.imwrite(str(SITE / 'people/diary.webp'), sheet, [cv2.IMWRITE_WEBP_QUALITY, 88])
(SITE / 'people/diary.puppet.json').write_text(json.dumps({'size': [W, H], 'sheet': [wide, y + row], 'layers': {k: places[k] for k in out}}, separators=(',', ':')))
print(sheet.shape, list(out))
