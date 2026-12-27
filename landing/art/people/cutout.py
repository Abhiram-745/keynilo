"""Cuts one of the card pictures into parts that can move, and keeps every brush mark.

    python3 landing/art/people/cutout.py nan      (needs numpy and opencv-python-headless)

cutouts/<name>.json says where to cut, in the pixels of img/art-<picture>.webp. Parts go from the back to the front:
    area   polygons around it. What a later part covers belongs to that later part.
    under  polygons in which it goes on far behind the parts before it, filled with what is next to them
    only   take just what is skin or hair from the area
    eye    [x, y, rx, ry]: the dark dot in there; the face goes on behind it
The parts go to cutouts/<name>/, and cutouts/<name>/places.json says where they belong.
"""
import json
import sys
from pathlib import Path

import cv2
import numpy as np

HERE = Path(__file__).parent


def area(polygons, shape):
    """1 inside, with a soft edge."""
    big = np.zeros((shape[0] * 4, shape[1] * 4), np.uint8)
    for polygon in polygons:
        cv2.fillPoly(big, [np.round(np.array(polygon, np.float32) * 4).astype(np.int32)], 255)
    return cv2.resize(big, shape[::-1], interpolation=cv2.INTER_AREA).astype(np.float32) / 255


def grow(colour, known):
    """Every unknown pixel looks like the nearest known one."""
    _, label = cv2.distanceTransformWithLabels((~known).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    table = np.zeros((label.max() + 1, 3), colour.dtype)
    table[label[known]] = colour[known]
    out = table[label]
    soft = cv2.GaussianBlur(out, (0, 0), 1.6)
    return np.where(known[..., None], out, soft)


def cut(name):
    plan = json.loads((HERE / f'cutouts/{name}.json').read_text())
    picture = cv2.imread(str(HERE / f'../../img/art-{plan["picture"]}.webp'), cv2.IMREAD_UNCHANGED)
    colour, alpha = picture[..., :3], picture[..., 3].astype(np.float32) / 255
    colour = grow(colour, alpha > .9)
    shape, parts = alpha.shape, plan['parts']
    bodies = [p for p in parts if 'eye' not in p]
    masks = [area(p['area'], shape) if 'area' in p else np.ones(shape, np.float32) for p in bodies]
    hsv = cv2.cvtColor(cv2.GaussianBlur(colour, (0, 0), .8), cv2.COLOR_BGR2HSV)
    for p, m in zip(bodies, masks):
        if 'only' in p:
            h, s, v = hsv[..., 0], hsv[..., 1], hsv[..., 2]
            kind = (h < 14) & (s > 110) & (v > 90) if p['only'] == ['skin'] else v < 105
            kind = cv2.morphologyEx(kind.astype(np.uint8), cv2.MORPH_CLOSE, np.ones((5, 5)))
            m *= cv2.GaussianBlur(cv2.dilate(kind, np.ones((3, 3))).astype(np.float32), (0, 0), .7)
    out, places = HERE / 'cutouts' / name, {}
    out.mkdir(exist_ok=True)

    def save(part, bgr, a):
        ys, xs = np.nonzero(a > .004)
        x, y, X, Y = int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1
        file = part.replace(', ', '-').replace(' ', '-') + '.webp'
        cv2.imwrite(str(out / file), np.dstack([bgr, np.round(a * 255).astype(np.uint8)])[y:Y, x:X], [cv2.IMWRITE_WEBP_QUALITY, 88])
        places[part] = [file, x, y, X - x, Y - y]

    behind = colour.copy()   # the picture with closed eyes, so to say
    for p in parts:
        if 'eye' in p:
            x, y, rx, ry = p['eye']
            spot = np.zeros(shape, np.uint8)
            cv2.ellipse(spot, ((x, y), (rx * 2, ry * 2), 0), 1, -1)
            dark = (cv2.cvtColor(colour, cv2.COLOR_BGR2GRAY) < 92) & (spot > 0)
            hole = cv2.dilate(dark.astype(np.uint8), np.ones((5, 5)))
            behind = cv2.inpaint(behind, hole, 4, cv2.INPAINT_TELEA)
            save(p['name'], grow(colour, cv2.erode(dark.astype(np.uint8), np.ones((3, 3))).astype(bool)), cv2.GaussianBlur(dark.astype(np.float32), (0, 0), .6))
    above = np.zeros(shape, np.float32)
    done = []
    for p, m in reversed(list(zip(bodies, masks))):
        own = m * (1 - above) if 'area' not in p else m
        sure = (m * (1 - above) > .98) & (alpha > .9)
        sure = cv2.erode(sure.astype(np.uint8), np.ones((3, 3))).astype(bool)
        a = np.minimum(own * (1 - above), alpha)
        # It goes on for a bit behind whatever covers it, so that no gap opens when that moves.
        hidden = above > .02
        more = cv2.dilate((a > .5).astype(np.uint8), cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (19, 19))) * hidden
        more[cv2.erode((alpha > .5).astype(np.uint8), cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (11, 11))) == 0] = 0   # nothing sticks out at the edge
        more = np.maximum(more, area(p.get('under', []), shape))
        whole = cv2.GaussianBlur(np.maximum(more, a > .5).astype(np.float32), (0, 0), .8)
        a = np.maximum(a, np.where(hidden, whole, np.minimum(whole, alpha)))
        bgr = np.where(hidden[..., None], grow(behind, sure), behind)
        done.append((p['name'], bgr, a))
        above = np.maximum(above, m)
    for part in reversed(done):
        save(*part)
    (out / 'places.json').write_text(json.dumps({'size': [shape[1], shape[0]], 'parts': places}))
    print(name, {k: v[1:] for k, v in places.items()}, sum(f.stat().st_size for f in out.iterdir()) // 1024, 'KB')


for name in sys.argv[1:]:
    cut(name)
