"""Gran on the sofa, for puppets.js: her arms, her hands and the mug are one piece that bends from the elbows, over a clean cardigan.
puppet.py has to run first: python3 puppet.py help && python3 help_scene.py (needs numpy and opencv-python-headless)."""
import json

import cv2
import numpy as np

from puppet import GAP, HERE, SITE, fill, grow, round_brush, snap

picture = cv2.imread(str(SITE / 'img/paintings/help.webp'), cv2.IMREAD_UNCHANGED)
if picture.shape[1] != 880:
    picture = cv2.imread(str(HERE / 'paintings/help.webp'), cv2.IMREAD_UNCHANGED)
H, W = picture.shape[:2]
alpha = picture[..., 3].astype(np.float32) / 255
colour = grow(picture[..., :3], alpha > .92)
rig = json.loads((SITE / 'people/help.puppet.json').read_text())
old = cv2.imread(str(SITE / 'people/help.webp'), cv2.IMREAD_UNCHANGED)
out = {k: (old[y:y + h, x:x + w], px, py) for k, (x, y, w, h, px, py) in rig['layers'].items() if k not in ('cuffl', 'cuffr', 'mug', 'drop1', 'drop2', 'drop3')}

HANDS = [(521, 307), (522, 301), (529, 294), (540, 291), (547, 291), (547, 276.5), (556, 273.4), (580, 273), (598, 274), (604.5, 277.5), (605, 286), (612, 288), (617, 292.5), (627, 294), (640, 303), (652.5, 318), (656, 330), (652, 346),
         (645, 357), (638, 360), (634, 352), (622, 348.5), (606, 344.5), (596, 339), (580, 340), (562, 338), (556, 337), (545, 344), (544, 349), (538, 352), (530, 350), (523, 340), (520, 325)]
SLEEVES = [[(478, 344), (481, 332), (488, 319), (500, 308), (512, 303.5), (523, 301), (530, 320), (536, 352), (520, 366), (478, 366)],
           [(640, 312), (651, 312), (668, 313), (688, 317), (707, 326), (724, 343), (730, 356), (716, 372), (690, 376), (640, 364), (634, 356), (645, 340)]]
hands = snap(fill([HANDS], (H, W)), colour, alpha, 2)
sleeves = cv2.GaussianBlur(fill(SLEEVES, (H, W)), (0, 0), 1.2)
arms = np.maximum(np.clip((cv2.GaussianBlur(hands, (0, 0), 1) - .3) / .5, 0, 1), sleeves)
inner = grow(colour, cv2.erode((arms > .97).astype(np.uint8), round_brush(1)) > 0)

# Her cardigan and top, where the arms were.
room, rx, ry = out['room']
room = room.astype(np.float32)
h, w = room.shape[:2]
full = np.zeros((H, W, 4), np.float32)
full[ry:ry + h, rx:rx + w] = room
flat = lambda x, y, r=4: np.median(colour[y - r:y + r + 1, x - r:x + r + 1].reshape(-1, 3), axis=0).astype(np.float32)
grain = cv2.GaussianBlur(np.random.default_rng(4).normal(0, 3.5, (H, W)).astype(np.float32), (0, 0), .7)[..., None]
def lay(shade, polygon, much=1.):
    on = fill([polygon], (H, W))[..., None] * much
    full[..., :3] = full[..., :3] * (1 - on) + (np.float32(shade) + grain) * on
lay(flat(560, 215), [(545, 258), (590, 258), (590, 372), (530, 372), (530, 300)])
lay(flat(660, 290), [(616, 250), (636, 250), (633, 278), (660, 300), (660, 372), (610, 372)])
lay(flat(545, 280, 3), [(518, 287), (546, 287), (546, 306), (518, 306)])      # the end of a crease that her hand covers at rest
top = [(586.5, 212), (584, 235), (579, 270), (568, 315), (553, 372), (623, 372), (620, 330), (622, 292), (628, 264), (640, 236), (650, 214)]
lay(flat(605, 250), top)
lay(flat(550, 352, 2), [(566, 324), (556, 340), (541, 372), (553, 372)], .8)
full[..., 3] *= 1 - fill([[(560, 170), (601, 170), (601, 184), (590, 186.5), (572, 192)], [(655, 170), (690, 170), (690, 186), (668, 182), (660, 182)]], (H, W))   # splinters by her collar
out['room'] = (np.clip(full[ry:ry + h, rx:rx + w], 0, 255).astype(np.uint8), rx, ry)

ys, xs = np.nonzero(arms > .01)
x, y, X, Y = xs.min(), ys.min(), xs.max() + 1, ys.max() + 1
out['mug'] = (np.dstack([inner, np.round(arms * 255)])[y:Y, x:X].clip(0, 255).astype(np.uint8), int(x), int(y))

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
cv2.imwrite(str(SITE / 'people/help.webp'), sheet, [cv2.IMWRITE_WEBP_QUALITY, 86])
(SITE / 'people/help.puppet.json').write_text(json.dumps({'size': [W, H], 'sheet': [wide, y + row], 'layers': {k: places[k] for k in out}}, separators=(',', ':')))
print(sheet.shape, list(out))
