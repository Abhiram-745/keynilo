"""Cuts a painting into layers that puppets.js can bend, and keeps every brush mark. Nothing is drawn again.

    python3 landing/art/people/puppet.py teen      (needs numpy and opencv-python-headless)

puppets/<name>.json says where to cut, in the pixels of "picture". Layers go from the back to the front:
    area   polygons around it, a few pixels off is fine: the edge moves to the nearest edge in the paint, "snap" pixels away at most.
           A layer without one is what the others leave over.
    skin   true: only the skin in the area, for a hand in front of something else
    reach  how many pixels the others go on behind this layer (5): more for what moves far
    under  polygons in which it goes on behind the layers before it, further than that
    paint  [colour, or a place in the picture that has it, polygon] for what is behind another layer and cannot be guessed from what is next to it
    ink    "dark" or "light": take only the line in the area, such as an eyebrow, and close the skin behind it
    gone   take it out of the painting and keep nothing of it: "file" or "paint" puts something better there. wider: this many
           pixels more on all sides, so that no edge of it stays behind (0)
    file   a small picture of its own, at [x, y, width]
"eyes" are [x, y, width, height]. Each becomes the layer eye1, eye2, ... and gets a closed lid: lid1, lid2, ...
Writes people/<name>.webp with all layers and people/<name>.json with their places.
"""
import json
import sys
from pathlib import Path

import cv2
import numpy as np

HERE = Path(__file__).parent
SITE = HERE.parent.parent
GAP = 3
round_brush = lambda n: cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * n + 1, 2 * n + 1))


def fill(polygons, shape):
    """1 inside, with a soft edge."""
    big = np.zeros((shape[0] * 4, shape[1] * 4), np.uint8)
    for polygon in polygons:
        cv2.fillPoly(big, [np.round(np.array(polygon, np.float32) * 4).astype(np.int32)], 255)
    return cv2.resize(big, shape[::-1], interpolation=cv2.INTER_AREA).astype(np.float32) / 255


def snap(mask, colour, alpha, band):
    """Moves the edge of a rough mask to the edge in the paint."""
    inside = (mask > .5).astype(np.uint8)
    solid = alpha > .5
    sure, maybe = cv2.erode(inside, round_brush(band)), cv2.dilate(inside, round_brush(band))
    plan = np.where(inside > 0, cv2.GC_PR_FGD, cv2.GC_PR_BGD).astype(np.uint8)
    plan[sure > 0] = cv2.GC_FGD
    plan[(maybe == 0) | ~solid] = cv2.GC_BGD
    ys, xs = np.nonzero(maybe)
    box = np.s_[max(0, ys.min() - 40):ys.max() + 40, max(0, xs.min() - 40):xs.max() + 40]
    view = np.where(solid[..., None], cv2.bilateralFilter(colour, 7, 30, 5), np.uint8([255, 0, 255]))[box].copy()
    part = plan[box].copy()
    cv2.grabCut(view, part, None, np.zeros((1, 65)), np.zeros((1, 65)), 6, cv2.GC_INIT_WITH_MASK)
    out = np.zeros_like(inside)
    out[box] = (part == cv2.GC_FGD) | (part == cv2.GC_PR_FGD)
    # No islands and no pinholes.
    out = cv2.morphologyEx(cv2.morphologyEx(out, cv2.MORPH_OPEN, round_brush(2)), cv2.MORPH_CLOSE, round_brush(2))
    count, label, stats, _ = cv2.connectedComponentsWithStats(out)
    for k in range(1, count):
        if stats[k, cv2.CC_STAT_AREA] < 160:
            out[label == k] = 0
    # Where the picture itself ends, its own edge counts.
    out = np.maximum(out, cv2.dilate(out, round_brush(3)) * ~solid)
    return cv2.GaussianBlur(out.astype(np.float32), (0, 0), .8)


def grow(colour, known):
    """Every unknown pixel looks like the nearest known one, softly, with the grain of the paint."""
    _, label = cv2.distanceTransformWithLabels((~known).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    calm = cv2.medianBlur(colour, 5)
    table = np.zeros((label.max() + 1, 3), np.float32)
    table[label[known]] = calm[known]
    out = cv2.GaussianBlur(table[label], (0, 0), 2.5)
    grain = cv2.GaussianBlur(np.random.default_rng(4).normal(0, 7, known.shape).astype(np.float32), (0, 0), .7)
    out = np.clip(out + grain[..., None], 0, 255)
    return np.where(known[..., None], colour, out.astype(np.uint8))


def skin(colour):
    """How sure it is that a pixel is skin and not green, grey or cream. The dark lines between fingers belong to it."""
    red = colour[..., 2].astype(np.float32)
    red = np.clip(((red - colour[..., 1]) / np.maximum(red, 1) - .28) / .12, 0, 1)
    red = cv2.morphologyEx(red, cv2.MORPH_CLOSE, round_brush(4))
    count, label, stats, _ = cv2.connectedComponentsWithStats((red < .9).astype(np.uint8))
    for k in range(1, count):
        if stats[k, cv2.CC_STAT_AREA] < 150:
            red[label == k] = 1
    return cv2.GaussianBlur(cv2.erode(red, np.ones((2, 2))), (0, 0), .7)


def sweep(a):
    """Crumbs that the layers before it left behind belong to nobody."""
    count, label, stats, _ = cv2.connectedComponentsWithStats((a > .02).astype(np.uint8))
    for k in range(1, count):
        if stats[k, cv2.CC_STAT_AREA] < 420:
            a[label == k] = 0


def ink(area, colour, kind):
    """How much of a dark or light line lies on each pixel."""
    light = cv2.cvtColor(colour, cv2.COLOR_BGR2LAB)[..., 0].astype(np.float32)
    here = light[area > .5]
    middle = cv2.threshold(here.astype(np.uint8).reshape(1, -1), 0, 255, cv2.THRESH_OTSU)[0]
    low, high = np.median(here[here <= middle]), np.median(here[here > middle])
    skin, line = (high, low) if kind == 'dark' else (low, high)
    return np.clip((light - skin) / (line - skin) * 1.5 - .25, 0, 1) * area


def cut(name):
    plan = json.loads((HERE / f'puppets/{name}.json').read_text())
    picture = cv2.imread(str(SITE / f'{plan["picture"]}.webp'), cv2.IMREAD_UNCHANGED)
    alpha = picture[..., 3].astype(np.float32) / 255
    colour, shape = grow(picture[..., :3], alpha > .92), alpha.shape
    reach, sprites, behind = plan.get('reach', 5), [], colour.copy()

    def keep(key, bgr, a, at=(0, 0)):
        ys, xs = np.nonzero(a > .01)
        x, y, X, Y = xs.min(), ys.min(), xs.max() + 1, ys.max() + 1
        sprites.append([key, np.dstack([bgr, np.round(np.clip(a, 0, 1) * 255).astype(np.uint8)])[y:Y, x:X], int(x + at[0]), int(y + at[1])])

    face = []
    for p in plan['layers']:
        if 'ink' in p:
            rough = fill(p['area'], shape)
            a = ink(rough, colour, p['ink'])
            core = a > .85
            face.append((p['name'], grow(colour, core), a))
            hole = cv2.dilate((a > .06).astype(np.uint8), round_brush(3)) > 0
            behind = np.where(hole[..., None], grow(behind, ~hole), behind)
    for k, (x, y, w, h) in enumerate(plan.get('eyes', []), 1):
        spot = np.zeros(shape, np.uint8)
        cv2.ellipse(spot, ((x + w / 2, y + h / 2), (w + min(9, w * .45), h + min(9, w * .45)), 0), 1, -1)
        a = ink(spot.astype(np.float32), colour, 'dark')
        face.append((f'eye{k}', grow(colour, a > .85), a))
        hole = cv2.dilate(spot, round_brush(1)) > 0
        behind = np.where(hole[..., None], grow(behind, ~hole), behind)
        lid = np.zeros((shape[0] * 4, shape[1] * 4), np.uint8)
        arc = [((x + w / 2 + t * w * .62) * 4, (y + h * .55 + (1 - t * t) * h * .17) * 4) for t in np.linspace(-1, 1, 41)]
        for q in arc:
            cv2.circle(lid, (round(q[0]), round(q[1])), max(3, round(w * .36)), 255, -1)
        lid = cv2.resize(lid, shape[::-1], interpolation=cv2.INTER_AREA).astype(np.float32) / 255
        face.append((f'lid{k}', np.full_like(colour, (14, 22, 36)), lid))

    layers = [p for p in plan['layers'] if 'ink' not in p and 'file' not in p]
    above, done, front = np.zeros(shape, np.float32), [], []
    for p in reversed(layers):
        if 'area' in p:
            rough = fill(p['area'], shape)
            own = snap(rough, colour, alpha, p.get('snap', 7)) if p.get('snap', 7) else rough
        else:
            own = np.ones(shape, np.float32)
        if p.get('skin'):
            own = fill(p['area'], shape) * skin(colour)
        if p.get('gone'):
            own = cv2.dilate(own, round_brush(p.get('wider', 0)))
        seen = np.minimum(own * (1 - above), alpha)
        sweep(seen)
        sure = cv2.erode(((own > .97) & (above < .02) & (alpha > .95)).astype(np.uint8), round_brush(2)) > 0
        hidden = above > .02
        body = (seen > .5).astype(np.uint8)
        more = np.zeros(shape, np.uint8)
        for cover, far in front:
            more |= cv2.dilate(body, round_brush(far)) * (cover > .02)
        more = np.maximum(more, fill(p.get('under', []), shape) * hidden)
        whole = cv2.GaussianBlur(np.maximum(more, seen > .5).astype(np.float32), (0, 0), .8)
        a = np.where(hidden, np.maximum(seen, np.minimum(whole, np.where(alpha > .5, 1, whole))), seen)
        sweep(a)
        guess = grow(behind, sure)
        for shade, polygon in p.get('paint', []):
            on = fill([polygon], shape)[..., None]
            if isinstance(shade, list):
                x, y = shade
                flat = np.median(colour[y - 4:y + 5, x - 4:x + 5].reshape(-1, 3), axis=0)
            else:
                flat = np.float32([int(shade[k:k + 2], 16) for k in (5, 3, 1)])
            guess = (guess * (1 - on) + flat * on).astype(np.uint8)
        if not p.get('gone'):
            done.append((p['name'], np.where((hidden | (own < .9))[..., None], guess, behind), a))
        above = np.maximum(above, own * (alpha > 0))
        front.append((own * (alpha > 0), p.get('reach', reach)))
    for part in reversed(done):
        keep(*part)
    for part in face:
        keep(*part)
    for p in plan['layers']:
        if 'file' in p:
            x, y, width = p['at']
            own = cv2.imread(str(SITE / p['file']), cv2.IMREAD_UNCHANGED)
            own = cv2.resize(own, (width, round(own.shape[0] * width / own.shape[1])), interpolation=cv2.INTER_AREA)
            keep(p['name'], own[..., :3], own[..., 3] / 255, (x, y))

    # All layers on one sheet, the tallest first.
    wide = max(1024, max(s[1].shape[1] for s in sprites) + 2 * GAP)
    x = y = row = 0
    places = {}
    for key, image, px, py in sorted(sprites, key=lambda s: -s[1].shape[0]):
        h, w = image.shape[:2]
        if x + w + 2 * GAP > wide:
            x, y, row = 0, y + row, 0
        places[key] = [x + GAP, y + GAP, w, h, px, py]
        x, row = x + w + 2 * GAP, max(row, h + 2 * GAP)
    sheet = np.zeros((y + row, wide, 4), np.uint8)
    for key, image, *_ in sprites:
        sx, sy, w, h = places[key][:4]
        # The colour goes on past the edge, so that no fringe shows when the layer is drawn smaller.
        sheet[sy:sy + h, sx:sx + w] = image
    sheet[..., :3] = np.where(sheet[..., 3:] > 0, sheet[..., :3], cv2.dilate(sheet[..., :3], round_brush(2)))
    cv2.imwrite(str(SITE / f'people/{name}.webp'), sheet, [cv2.IMWRITE_WEBP_QUALITY, plan.get('quality', 86)])
    order = {key: places[key] for key, *_ in sprites}
    (SITE / f'people/{name}.puppet.json').write_text(json.dumps({'size': [shape[1], shape[0]], 'sheet': [wide, y + row], 'layers': order}, separators=(',', ':')))
    print(name, sheet.shape, (SITE / f'people/{name}.webp').stat().st_size // 1024, 'KB', list(order))


if __name__ == '__main__':
    for name in sys.argv[1:] or sorted(p.stem for p in (HERE / 'puppets').glob('*.json')):
        cut(name)
