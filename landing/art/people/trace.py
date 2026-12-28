"""Turns a painting into parts made of clean shapes, for the Lottie files.

    python3 landing/art/people/trace.py clock      (needs numpy, opencv-python-headless and scikit-image)

paintings/<name>.webp is the picture, and cuts/<name>.json says where it is cut:
    size: how large the picture is in the app's file. All places are in these pixels.
    parts: from the back to the front. Each has a name and
        area   polygons around it, in the picture's pixels. What a later part covers belongs to that later part.
        under  polygons that it goes on in, hidden behind the parts before it. They are filled with what is next to them.
        hole   polygons inside the area that do not belong to it
        only   take just these kinds of colours from the area (see KINDS), such as a hand in front of a jumper;
               'line' is whatever is clearly darker than the rest
        on     the part that it lies on, such as an eye on a face: that part goes on behind it
        never  polygons in which nothing belongs to it: they are filled from round about, such as the bus behind somebody's hair
        fine   true if it is thin or in many pieces, such as a curl or a plant
        reach  polygons: the part that it goes on in behind others is only there (for a part without an area, or with `only`)
        keep   how many colours it may have (8)
    soft: [x, y, rx, ry, colour] a blush that is drawn as a fade, so it is taken out of the picture
The result is shapes/<name>.json: for every part a list of {c: colour, p: paths}.
"""
import json
import sys
from pathlib import Path

import cv2
import numpy as np
from skimage.measure import find_contours

HERE = Path(__file__).parent
S = 3  # how much larger we work

# The colours that the family and their things are painted in.
KINDS = {
    'skin': ['#d06a34', '#dc7032', '#b4532a', '#8a3a1c', '#7a2f10', '#e58a48', '#df5a2f'],
    'green': ['#1f4427', '#17381f', '#0f2c1c', '#2c5a35', '#0a1f12', '#3f5f28'],
    'lime': ['#a9cc3e', '#b6d84a', '#7fa02c', '#94b83a', '#dfe04c'],
    'cream': ['#f6e7c6', '#fff3dc', '#e6d2a8', '#c9ab7c', '#b7a794', '#d9c8a4'],
    'hair': ['#2a1a12', '#1a110a', '#5a2e18'],
    'grey': ['#c9b8b6', '#d6c8c6', '#a99a9c', '#8b7d80'],
    'wood': ['#d2904c', '#a8652f', '#7d4220', '#5b2d17'],
    'coral': ['#f0744c', '#dd5530', '#7c3018', '#f49a7c'],
    'gold': ['#f5ac22', '#fcd13a', '#c98a1c', '#ffd978'],
    'leaf': ['#2f6b35', '#4c8034', '#6f9238', '#23502c', '#1f4a2a', '#5d8a3a'],
}


def load(name, size):
    image = cv2.imread(str(HERE / f'paintings/{name}.webp'), cv2.IMREAD_UNCHANGED).astype(np.float32)
    if image.shape[2] == 3:
        image = np.dstack([image, np.full(image.shape[:2], 255, np.float32)])
    alpha = image[..., 3:] / 255
    size = ((size[0] if size else image.shape[1]) * S, (size[1] if size else image.shape[0]) * S)
    # Colours run on past the edge, so that an edge pixel is never mixed with nothing.
    solid = alpha[..., 0] > .92
    colour = grow(image[..., :3], solid)
    colour = cv2.resize(colour, size, interpolation=cv2.INTER_CUBIC).clip(0, 255).astype(np.uint8)
    alpha = cv2.GaussianBlur(cv2.resize(alpha[..., 0], size, interpolation=cv2.INTER_CUBIC), (0, 0), S * .55) > .5
    return colour, alpha


def grow(values, known):
    """Every unknown pixel gets the value of the nearest known one."""
    _, label = cv2.distanceTransformWithLabels((~known).astype(np.uint8), cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    table = np.zeros((label.max() + 1, *values.shape[2:]), values.dtype)
    table[label[known]] = values[known]
    return table[label]


def calm(colour):
    """Takes the paper grain out and leaves the edges."""
    out = cv2.fastNlMeansDenoisingColored(colour, None, 5, 7, 7, 25)
    return cv2.bilateralFilter(cv2.bilateralFilter(out, 0, 18, 1.1 * S), 0, 14, 1.1 * S)


def area(polygons, shape):
    mask = np.zeros(shape, np.uint8)
    for polygon in polygons:
        cv2.fillPoly(mask, [np.round(np.array(polygon, np.float32) * S).astype(np.int32)], 1)
    return mask.astype(bool)


def pick(colour, mask, kinds, fine=False):
    """The pixels in the mask that look like one of these kinds, with the lines and gaps inside them."""
    names = [k for k in KINDS if k != 'leaf' or k in kinds]
    table = [(names.index(k), h) for k in names for h in KINDS[k]] + [(-1, '#ffffff')]
    lab = cv2.cvtColor(colour, cv2.COLOR_BGR2LAB).astype(np.float32)
    rgb = np.uint8([[[int(h[i:i + 2], 16) for i in (5, 3, 1)] for _, h in table]])
    want = cv2.cvtColor(rgb, cv2.COLOR_BGR2LAB)[0].astype(np.float32)
    ys, xs = np.nonzero(mask)
    near = np.argmin(np.linalg.norm(lab[ys, xs][:, None] - want[None], axis=2), 1)
    good = np.isin(np.array([k for k, _ in table])[near], [names.index(k) for k in kinds if k != 'line'])
    if 'line' in kinds:
        good |= lab[ys, xs, 0] < np.median(lab[ys, xs, 0]) - 26
    out = np.zeros(mask.shape, np.uint8)
    out[ys[good], xs[good]] = 1
    ball = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * S + 1, 2 * S + 1))
    out = cv2.morphologyEx(out if fine else cv2.morphologyEx(out, cv2.MORPH_OPEN, ball), cv2.MORPH_CLOSE, ball)
    lines, _ = cv2.findContours(out, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    big = max((cv2.contourArea(c) for c in lines), default=0)
    out[:] = 0
    cv2.drawContours(out, [c for c in lines if cv2.contourArea(c) > (.01 if fine else .06) * big], -1, 1, -1)
    return out.astype(bool) & mask


def tidy(lab, areas):
    """A cut is never exactly on the line: thin strips go to the neighbour whose colour they have."""
    ball = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5 * S, 5 * S))
    near = np.ones((2 * S + 1, 2 * S + 1), np.uint8)
    core = [cv2.erode(a.astype(np.uint8), np.ones((3, 3))).astype(bool) for a in areas]
    moves = []
    for k, mine in enumerate(areas):
        strips = mine & ~cv2.morphologyEx(mine.astype(np.uint8), cv2.MORPH_OPEN, ball).astype(bool)
        count, label, stats, _ = cv2.connectedComponentsWithStats(strips.astype(np.uint8), connectivity=4)
        for n in range(1, count):
            x, y, w, h, size = stats[n]
            box = np.s_[max(0, y - 4 * S):y + h + 4 * S, max(0, x - 4 * S):x + w + 4 * S]
            here = label[box] == n
            around = cv2.dilate(here.astype(np.uint8), near, iterations=2).astype(bool)
            colour = np.median(lab[box][here], 0)
            def off(j):
                them = core[j][box] & around & ~here
                return np.linalg.norm(np.median(lab[box][them], 0) - colour) if them.sum() > 12 else 1e6
            others = sorted((off(j), j) for j in range(len(areas)) if j != k)
            if others and others[0][0] < 22 and others[0][0] + 4 < off(k):
                moves.append((k, others[0][1], box, here))
    for a, b, box, here in moves:
        areas[a][box] &= ~here
        areas[b][box] |= here
    return areas


def palette(pixels, count):
    """The main colours, without two that nobody could tell apart."""
    rng = np.random.default_rng(1)
    some = pixels[rng.integers(0, len(pixels), min(len(pixels), 40000))].astype(np.float32)
    cv2.setRNGSeed(1)
    k = min(count * 2, len(some))
    _, label, centre = cv2.kmeans(some, k, None, (3, 40, .5), 3, cv2.KMEANS_PP_CENTERS)
    weight = np.bincount(label.ravel(), minlength=k).astype(np.float32)
    centre = list(centre)
    weight = list(weight)
    while len(centre) > 1:
        c = np.array(centre)
        far = np.linalg.norm(c[:, None] - c[None], axis=2) + np.eye(len(c)) * 1e6
        # A colour with few pixels is only worth keeping if it is really different, such as a line.
        w = np.array(weight) / sum(weight)
        cost = far * np.minimum(w[:, None], w[None]) ** .22
        i, j = np.unravel_index(np.argmin(cost if len(c) > count else far), far.shape)
        if len(c) <= count and far[i, j] > 11:
            break
        a, b = (i, j) if weight[i] > weight[j] else (j, i)
        if weight[b] > .25 * weight[a]:
            centre[a] = (centre[a] * weight[a] + centre[b] * weight[b]) / (weight[a] + weight[b])
        weight[a] += weight[b]
        del centre[b], weight[b]
    return np.array(centre, np.float32)


def regions(lab, mask, count, least):
    """Which of the main colours each pixel has, without crumbs."""
    colours = palette(lab[mask], count)
    # A pixel between two colours votes a little for both, so that an edge is where it was painted, and a thin line stays whole.
    near = np.stack([((lab.astype(np.float32) - c) ** 2).sum(2) for c in colours])
    votes = np.exp(-(near - near.min(0)) / 160)
    votes *= mask / votes.sum(0)
    label = np.argmax([cv2.GaussianBlur(v, (0, 0), S * .5) for v in votes], 0)
    crumbs = np.zeros(mask.shape, bool)
    for k in range(len(colours)):
        n, comp, stats, _ = cv2.connectedComponentsWithStats(((label == k) & mask).astype(np.uint8), connectivity=4)
        for i in range(1, n):
            if stats[i, cv2.CC_STAT_AREA] < least * S * S:
                crumbs |= comp == i
    if crumbs.any() and (mask & ~crumbs).any():
        label = np.where(crumbs, grow(label.astype(np.int32), mask & ~crumbs), label)
    return label, colours


# Curves -------------------------------------------------------------------------------------------------------------
def fit(points, error):
    """Bezier curves through a closed line. Corners stay corners."""
    points = points[:-1] if np.allclose(points[0], points[-1]) else points
    n = len(points)
    if n < 8:
        return None
    step = max(2, int(2.2 * S))
    a = points - np.roll(points, step, 0)
    b = np.roll(points, -step, 0) - points
    turn = np.degrees(np.abs(np.arctan2(a[:, 0] * b[:, 1] - a[:, 1] * b[:, 0], (a * b).sum(1))))
    corners = [i for i in range(n) if turn[i] > 52 and turn[i] == max(turn[(i + k) % n] for k in range(-step, step + 1))]
    corners = [c for k, c in enumerate(corners) if k == 0 or c - corners[k - 1] > step]
    if len(corners) < 2:
        first = corners[0] if corners else 0
        corners = [first, (first + n // 2) % n]
        smooth = {corners[1]} | (set() if turn[first] > 52 else {first})
    else:
        smooth = set()
    corners.sort()
    curves = []
    for k, c in enumerate(corners):
        d = corners[(k + 1) % len(corners)]
        run = np.vstack([points[c:], points[:d + 1]]) if d <= c else points[c:d + 1]
        t0 = tangent(points, c, step) if c in smooth else unit(run[min(step, len(run) - 1)] - run[0])
        t1 = -tangent(points, d, step) if d in smooth else unit(run[max(-step - 1, -len(run))] - run[-1])
        curves += cubic(run, t0, t1, error)
    return curves


def unit(v):
    return v / (np.linalg.norm(v) or 1)


def tangent(points, i, step):
    n = len(points)
    return unit(points[(i + step) % n] - points[(i - step) % n])


def cubic(p, t0, t1, error):
    if len(p) == 2:
        d = np.linalg.norm(p[1] - p[0]) / 3
        return [(p[0], p[0] + t0 * d, p[1] + t1 * d, p[1])]
    u = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(p, axis=0), axis=1))])
    u /= u[-1] or 1
    for _ in range(5):
        c = solve(p, u, t0, t1)
        q = at(c, u)
        off = ((q - p) ** 2).sum(1)
        worst = int(np.argmax(off))
        if off[worst] < error ** 2:
            return [c]
        if off[worst] > (error * 5) ** 2:
            break
        d1 = 3 * ((1 - u) ** 2)[:, None] * (c[1] - c[0]) + 6 * ((1 - u) * u)[:, None] * (c[2] - c[1]) + 3 * (u ** 2)[:, None] * (c[3] - c[2])
        d2 = 6 * (1 - u)[:, None] * (c[2] - 2 * c[1] + c[0]) + 6 * u[:, None] * (c[3] - 2 * c[2] + c[1])
        low = (d1 ** 2).sum(1) + ((q - p) * d2).sum(1)
        u = np.clip(np.where(np.abs(low) > 1e-9, u - ((q - p) * d1).sum(1) / np.where(np.abs(low) > 1e-9, low, 1), u), 0, 1)
    worst = min(max(worst, 1), len(p) - 2)
    r = max(2, int(1.2 * S))
    t = unit(p[max(0, worst - r)] - p[min(len(p) - 1, worst + r)])
    return cubic(p[:worst + 1], t0, t, error) + cubic(p[worst:], -t, t1, error)


def solve(p, u, t0, t1):
    b0, b1, b2, b3 = (1 - u) ** 3, 3 * u * (1 - u) ** 2, 3 * u * u * (1 - u), u ** 3
    a0, a1 = b1[:, None] * t0, b2[:, None] * t1
    c = np.array([[(a0 * a0).sum(), (a0 * a1).sum()], [(a0 * a1).sum(), (a1 * a1).sum()]])
    rest = p - (b0 + b1)[:, None] * p[0] - (b2 + b3)[:, None] * p[-1]
    x = np.array([(a0 * rest).sum(), (a1 * rest).sum()])
    long = np.linalg.norm(p[-1] - p[0])
    det = np.linalg.det(c)
    l, r = np.linalg.solve(c, x) if abs(det) > 1e-9 else (0, 0)
    if l < long * 1e-3 or r < long * 1e-3 or max(l, r) > 4 * long + 1:
        l = r = long / 3
    return p[0], p[0] + t0 * l, p[-1] + t1 * r, p[-1]


def at(c, u):
    return ((1 - u) ** 3)[:, None] * c[0] + (3 * u * (1 - u) ** 2)[:, None] * c[1] + (3 * u * u * (1 - u))[:, None] * c[2] + (u ** 3)[:, None] * c[3]


def outline(mask, error):
    # The painted edge of something large is a bit ragged. A thin line would melt if it was smoothed as much.
    lines, _ = cv2.findContours(mask.astype(np.uint8), cv2.RETR_LIST, cv2.CHAIN_APPROX_NONE)
    thick = mask.sum() / max(1, sum(len(c) for c in lines)) / S
    soft = min(1.5, max(.45, thick * .22))
    field = cv2.GaussianBlur(np.pad(mask, 4).astype(np.float32), (0, 0), S * soft)
    paths = []
    for line in find_contours(field, .5):
        line = (line[:, ::-1] - 4 + .5) / S
        x, y = line[:, 0], line[:, 1]
        if abs(np.dot(x, np.roll(y, 1)) - np.dot(y, np.roll(x, 1))) / 2 < 2.5:
            continue
        curves = fit(line, error)
        if not curves:
            continue
        r = lambda v: [round(float(n), 1) for n in v]
        paths.append({'c': True, 'v': [r(c[0]) for c in curves], 'o': [r(c[1] - c[0]) for c in curves], 'i': [r(curves[k - 1][2] - curves[k - 1][3]) for k in range(len(curves))]})
    return paths


def trace(name):
    cut = json.loads((HERE / f'cuts/{name}.json').read_text())
    colour, alpha = load(name, cut.get('size'))
    colour = calm(colour)
    shape = alpha.shape
    for x, y, rx, ry, *_ in cut.get('soft', []):
        spot = np.zeros(shape, np.uint8)
        cv2.ellipse(spot, (int(x * S), int(y * S)), (int(rx * S), int(ry * S)), 0, 0, 360, 1, -1)
        spot = spot.astype(bool)
        skin = colour[..., 2].astype(int) - colour[..., 0] > 70   # not the hair or the scarf beside a cheek
        spot &= skin
        rim = (cv2.dilate(spot.astype(np.uint8), np.ones((5 * S, 5 * S))) > 0) & ~spot & alpha & skin
        lab = cv2.cvtColor(colour, cv2.COLOR_BGR2LAB).astype(np.float32)
        base = np.median(lab[rim], 0)
        light = lab[..., 0] > base[0] - 38   # not the lines that go through it
        colour[spot & light] = np.median(colour[rim], 0)
    lab = cv2.cvtColor(colour, cv2.COLOR_BGR2LAB)
    parts = cut['parts']
    areas = [area(p['area'], shape) & alpha if 'area' in p else alpha.copy() for p in parts]
    areas = [a & ~area(p['hole'], shape) if 'hole' in p else a for a, p in zip(areas, parts)]
    areas = [pick(colour, a, p['only'], p.get('fine') or 'leaf' in p['only']) if 'only' in p else a for a, p in zip(areas, parts)]
    out = {}
    hidden = {}
    taken = np.zeros(shape, bool)
    for k in range(len(parts) - 1, -1, -1):
        areas[k] &= ~taken
        taken |= areas[k]
    areas = tidy(lab.astype(np.float32), areas)
    for part, mine in zip(parts, areas):
        # A part goes on behind another one only as far as it reaches itself, so that nothing sticks out when that one moves.
        reach = cv2.dilate(area(part['area'] + part.get('under', []), shape).astype(np.uint8), np.ones((S, S))).astype(bool) if 'area' in part and 'only' not in part and 'reach' not in part else area(part['reach'], shape) if 'reach' in part else True
        for other, theirs in zip(parts, areas):
            if other.get('on') == part['name'] or part['name'] in (other.get('on') or []):
                part.setdefault('under', [])
                behind = cv2.dilate(theirs.astype(np.uint8), np.ones((3 * S, 3 * S))).astype(bool)
                hidden[part['name']] = hidden.get(part['name'], np.zeros(shape, bool)) | behind & reach
        if not mine.any():
            print('  nothing in', part['name'])
            continue
        # Edges that were cut are mixed colours of both sides: look only at what is well inside.
        whole = mine | area(part['under'], shape) | hidden.get(part['name'], False) if 'under' in part else mine
        whole = whole if 'under' not in part else cv2.morphologyEx(whole.astype(np.uint8), cv2.MORPH_CLOSE, np.ones((2 * S, 2 * S))).astype(bool)
        sure = cv2.erode(mine.astype(np.uint8), np.ones((2 * S + 1, 2 * S + 1))).astype(bool) if 'under' in part else mine
        sure &= ~area(part.get('never', []), shape)
        filled = grow(lab, sure) if 'under' in part else lab
        label, colours = regions(filled, whole, part.get('keep', 8), part.get('least', 16))
        size = [((label == i) & whole).sum() for i in range(len(colours))]
        order = [int(i) for i in np.argsort(size)[::-1] if size[i]]
        shapes = []
        for n, i in enumerate(order):
            here = (label == i) & whole
            if n == 0:
                here = whole
            else:
                later = np.isin(label, order[n + 1:]) & whole
                here = here | (cv2.dilate(here.astype(np.uint8), cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * S + 1, 2 * S + 1))).astype(bool) & later)
            paths = outline(here, .34 if n else .4)
            if paths:
                b, g, r = cv2.cvtColor(np.uint8([[colours[i]]]), cv2.COLOR_LAB2BGR)[0, 0]
                shapes.append({'c': f'#{r:02x}{g:02x}{b:02x}', 'p': paths})
        out[part['name']] = shapes
    (HERE / 'shapes').mkdir(exist_ok=True)
    text = json.dumps(out, separators=(',', ':'))
    (HERE / f'shapes/{name}.json').write_text(text)
    print(name, f'{len(text) // 1024} KB', {k: sum(len(s['p']) for s in v) for k, v in out.items()})


if __name__ == '__main__':
    for name in sys.argv[1:]:
        trace(name)
