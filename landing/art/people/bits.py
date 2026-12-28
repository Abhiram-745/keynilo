"""Small painted things that leave a hand, cut from the paintings or painted to match: puppets/<thing>.png. Run it before puppet.py.

    python3 landing/art/people/bits.py      (needs numpy and opencv-python-headless)
"""
import cv2
import numpy as np

from puppet import HERE, SITE, fill, grow, ink, skin

OUT = HERE / 'puppets'
paint = lambda hexa: np.float32([int(hexa[k:k + 2], 16) for k in (5, 3, 1)])


def picture(name):
    p = cv2.imread(str(SITE / f'img/paintings/{name}.webp'), cv2.IMREAD_UNCHANGED)
    alpha = p[..., 3].astype(np.float32) / 255
    return grow(p[..., :3], alpha > .92), alpha


def save(name, colour, alpha):
    ys, xs = np.nonzero(alpha > .01)
    at = np.s_[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    cv2.imwrite(str(OUT / f'{name}.png'), np.dstack([np.clip(colour, 0, 255).astype(np.uint8), np.round(alpha * 255).astype(np.uint8)])[at])


def grain(shape, much=5):
    return cv2.GaussianBlur(np.random.default_rng(7).normal(0, much * 1.5, shape).astype(np.float32), (0, 0), .7)[..., None]


def letter():
    """The envelope from "mail", straight. The thumb lies on its left half, so that half is the right one, mirrored."""
    colour, _ = picture('mail')
    w, h, S = 166, 111, 2
    corners = np.float32([[574, 274], [735.5, 228.5], [765, 335], [606, 382]])
    flat = cv2.warpPerspective(colour, cv2.getPerspectiveTransform(corners, np.float32([[0, 0], [w, 0], [w, h], [0, h]]) * S), (w * S, h * S), flags=cv2.INTER_CUBIC)
    flat[:, :w] = flat[:, :w - 1:-1]
    alpha = np.zeros((h * S, w * S), np.uint8)
    r = 12
    cv2.rectangle(alpha, (r + 3, 3), (w * S - r - 4, h * S - 4), 255, -1)
    cv2.rectangle(alpha, (3, r + 3), (w * S - 4, h * S - r - 4), 255, -1)
    for x in (r + 3, w * S - r - 4):
        for y in (r + 3, h * S - r - 4):
            cv2.circle(alpha, (x, y), r, 255, -1, cv2.LINE_AA)
    alpha = cv2.GaussianBlur(alpha.astype(np.float32) / 255, (0, 0), 1)
    save('letter', flat.astype(np.float32), alpha)
    # Its other side: an address and a stamp.
    paper = np.median(flat[30:60, w - 40:w + 40].reshape(-1, 3), axis=0)
    front = np.ones_like(flat, np.float32) * paper + grain(flat.shape[:2])
    line = paint('#cdaa7b')
    for y, x0, x1 in ((112, 96, 236), (138, 96, 214), (164, 96, 178)):
        on = np.zeros(flat.shape[:2], np.float32)
        cv2.line(on, (x0, y), (x1, y + 1), 1, 7, cv2.LINE_AA)
        front = front * (1 - on[..., None]) + line * on[..., None]
    stamp = fill([[[262, 26], [306, 26], [306, 78], [262, 78]]], flat.shape[:2])[..., None]
    front = front * (1 - stamp) + (paint('#a8cf3c') + grain(flat.shape[:2])) * stamp
    leaf = np.zeros(flat.shape[:2], np.float32)
    cv2.ellipse(leaf, (284, 52), (7, 16), 28, 0, 360, 1, -1, cv2.LINE_AA)
    front = front * (1 - leaf[..., None]) + paint('#1d4a26') * leaf[..., None]
    save('letter-front', front, alpha)


def palm():
    """An open hand, from the boy on the sofa, in the skin of the grandmother at her postbox."""
    colour, alpha = picture('help')
    hers, _ = picture('mail')
    area = [[[376, 188], [396, 188], [398, 212], [392, 220], [433, 208], [455, 230], [448, 252], [420, 266], [384, 274], [378, 296], [340, 296], [340, 270], [350, 240]]]
    a = skin(colour) * fill(area, alpha.shape) * alpha
    box = np.s_[180:300, 335:460]
    tone = np.median(hers[370:395, 560:580].reshape(-1, 3), axis=0) / np.median(colour[235:250, 372:390].reshape(-1, 3), axis=0)
    guess = grow(colour, a > .95)[box].astype(np.float32) * tone
    big = lambda im: cv2.resize(im, None, fx=3, fy=3, interpolation=cv2.INTER_CUBIC)
    save('palm', big(guess), np.clip(big(a[box]), 0, 1))


def pupil():
    """What the magnifying glass shows of a face: skin, a very big eye, and the shine of the glass over it."""
    p = cv2.imread(str(SITE / 'img/art-lens.webp'), cv2.IMREAD_UNCHANGED)
    colour, S = p[..., :3].astype(np.float32), 2
    face = np.median(colour[100:120, 330:440].reshape(-1, 3), axis=0)
    glass = np.zeros(p.shape[:2], np.float32)
    cv2.fillPoly(glass, [cv2.ellipse2Poly((109, 282), (79, 104), -12, 0, 360, 4)], 1)
    calm = np.median(colour[glass > 0], axis=0)
    shine = np.clip((colour - calm).mean(axis=2) / 38, 0, 1)
    shine = cv2.GaussianBlur(shine, (0, 0), 1.2)[..., None] * .8
    yy, xx = np.mgrid[:p.shape[0], :p.shape[1]].astype(np.float32)
    edge = np.clip(np.hypot((xx - 109) / 80, (yy - 282) / 105) - .62, 0, .4)[..., None] * .55
    skin_ = (face + grain(p.shape[:2], 6)) * (1 - edge)
    out = skin_ * (1 - shine) + np.float32([215, 236, 250]) * shine
    save('looking-glass', out, cv2.GaussianBlur(glass, (0, 0), .8))
    a = np.zeros((120 * S, 90 * S), np.float32)
    cv2.ellipse(a, (45 * S, 60 * S), (29 * S, 42 * S), 0, 0, 360, 1, -1, cv2.LINE_AA)
    save('big-eye', np.ones((*a.shape, 3), np.float32) * np.float32([14, 24, 36]) + grain(a.shape, 3), a)


def biscuit():
    S = 160
    yy, xx = np.mgrid[:S, :S].astype(np.float32)
    x, y = xx - S / 2, yy - S / 2
    turn = np.arctan2(y, x)
    edge = 68 + 2.2 * np.sin(turn * 5 + .6) + 1.6 * np.sin(turn * 9)
    r = np.hypot(x, y)
    alpha = np.clip(edge - r + .5, 0, 1)
    col = np.ones((S, S, 3), np.float32) * paint('#d9964a')
    rim = np.clip((r - edge + 12) / 5, 0, 1)[..., None]
    col = col * (1 - rim) + paint('#b9722f') * rim
    light = np.clip(1 - np.hypot(x + 20, y + 22) / 46, 0, 1)[..., None] * .55
    col = col * (1 - light) + paint('#f0bd72') * light
    for cx, cy, a, b, t in ((-28, -20, 11, 8, 20), (12, -34, 9, 11, 0), (34, -2, 11, 8, 50), (2, 4, 10, 9, 0), (-24, 26, 9, 11, 30), (18, 34, 11, 8, -20), (-46, 2, 6, 7, 0)):
        on = np.zeros((S, S), np.float32)
        cv2.ellipse(on, (S // 2 + cx, S // 2 + cy), (a, b), t, 0, 360, 1, -1, cv2.LINE_AA)
        col = col * (1 - on[..., None]) + paint('#4a2412') * on[..., None]
    save('biscuit', col + grain((S, S), 7), alpha)


def drop():
    a = np.zeros((60, 60), np.float32)
    cv2.circle(a, (30, 36), 17, 1, -1, cv2.LINE_AA)
    a = np.maximum(a, fill([[[30, 4], [45, 28], [15, 28]]], a.shape))
    save('drop', np.ones((60, 60, 3), np.float32) * paint('#7a4320') + grain((60, 60)), a)


def awake():
    """Grandad's open eyes from the selfie, for when he starts up in his armchair."""
    p = cv2.imread(str(SITE / 'img/art-everyone.webp'), cv2.IMREAD_UNCHANGED)[..., :3]
    for k, (x, y, w, h) in enumerate([(859, 172, 13, 20), (924, 165, 14, 20)], 1):
        spot = np.zeros(p.shape[:2], np.uint8)
        cv2.ellipse(spot, ((x + w / 2, y + h / 2), (w + 5, h + 5), 0), 1, -1)
        a = ink(spot.astype(np.float32), p, 'dark')
        save(f'awake-{k}', grow(p, a > .85), a)


if __name__ == '__main__':
    for make in (letter, palm, pupil, biscuit, drop, awake):
        make()
