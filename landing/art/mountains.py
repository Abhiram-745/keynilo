"""Draws img/night-range.webp: a mountain range at night, lit by the northern lights from the left.

The land is a height map seen from the lake, column by column. Its light is laid on in a few flat tones with grain,
like the other pictures. Needs numpy and Pillow: python mountains.py
"""
import numpy as np
from PIL import Image

W, H, SHORE = 2400, 620, 600
SCALE, SNOW, LIFT, SEED = 1.0, .62, 800, 14.2
rng = np.random.default_rng(12)
grid = rng.uniform(0, 1, (512, 512))


def noise(x, y):
    i, j = np.floor(x).astype(int), np.floor(y).astype(int)
    u, v = x - i, y - j
    u, v = u * u * u * (u * (6 * u - 15) + 10), v * v * v * (v * (6 * v - 15) + 10)
    at = lambda a, b: grid[a % 512, b % 512]
    return (at(i, j) * (1 - u) + at(i + 1, j) * u) * (1 - v) + (at(i, j + 1) * (1 - u) + at(i + 1, j + 1) * u) * v


def height(x, z):
    """Sharp ridges with smaller ridges on their sides, high to the left and right, low in the middle."""
    bend = noise(x * 1.1 + 7, z * 1.1) - .5
    px, pz = x + bend * .5, z + bend * .35
    total, size, keep, scale = 0, 1, 1, SCALE
    for _ in range(7):
        ridge = (1 - np.abs(2 * noise(px * scale, pz * scale) - 1)) ** 1.35
        total = total + ridge * size * keep
        keep = np.clip(ridge * 1.5, 0, 1)
        size *= .36
        px, pz = px * .8 - pz * .6, px * .6 + pz * .8
        scale *= 2.03
    return total


def peaks(x):
    """How high the land may rise at [x], from -1 at the left edge to 1 at the right."""
    return .5 + .62 * np.exp(-((x + .78) / .3) ** 2) + .7 * np.exp(-((x - .8) / .27) ** 2) + .16 * np.exp(-((x - .12) / .2) ** 2)


def draw(near, far, steps, lift, seed):
    """The land between [near] and [far]. Returns light, snow and distance for every pixel, and where there is land."""
    sx = (np.arange(W) + .5) / W * 2 - 1
    top = np.full(W, float(SHORE))
    light, snow, away = (np.zeros((H, W)) for _ in range(3))
    land = np.zeros((H, W), bool)
    rows = np.arange(H)[:, None]
    e = .004
    for z in np.geomspace(near, far, steps):
        x = sx * z * .85
        rise = peaks(sx) * np.clip((z - near) / (far - near) * 3.2, 0, 1) ** .8
        h = height(x + seed, z + seed) * rise
        y = SHORE - h * lift / z
        hit = y < top
        if not hit.any():
            continue
        dx = (height(x + seed + e, z + seed) - height(x + seed - e, z + seed)) * rise / (2 * e)
        dz = (height(x + seed, z + seed + e) - height(x + seed, z + seed - e)) * rise / (2 * e)
        n = np.sqrt(dx * dx + dz * dz + 1)
        lit = .5 + (.85 * dx + .25 * dz) / n   # from the left, over the viewer's shoulder
        flat = 1 / n
        fill = (rows >= y) & (rows < top) & hit
        for layer, value in ((light, lit), (snow, h * (.35 + 1.1 * flat)), (away, np.full(W, z))):
            layer[fill] = np.broadcast_to(value, (H, W))[fill]
        land |= fill
        top = np.minimum(top, y)
    return light, snow, away, land


def colour(value, stops):
    """Flat tones: every value falls in one of [stops], (upper limit, colour)."""
    out = np.zeros((*value.shape, 3))
    left = np.ones(value.shape, bool)
    for limit, tone in stops:
        here = left & (value < limit)
        out[here] = [int(tone[i:i + 2], 16) for i in (1, 3, 5)]
        left &= ~here
    return out


light, snow, away, land = draw(1.9, 6.5, 1500, LIFT, SEED)
grain = rng.normal(0, 1, (H, W))
shade = light + grain * .06
rock = colour(shade, [(.12, '#132f5e'), (.38, '#1a3d70'), (.62, '#235083'), (.85, '#2f6b98'), (9, '#4590ac')])
ice = colour(shade, [(.12, '#3f6b9b'), (.38, '#6397b9'), (.62, '#93c6cf'), (.85, '#bfe8d8'), (9, '#e2faea')])
white = snow + grain * .02 > SNOW
paint = np.where(white[..., None], ice, rock)
# Air: what is far away and what lies low goes towards the colour of the sky.
air = np.clip((away - 2.2) / 7, 0, .45) + np.clip((np.arange(H)[:, None] - 380) / 260, 0, 1) * .45
air = np.clip(air + grain * .02, 0, .85)[..., None]
paint = paint * (1 - air) + np.array([38, 104, 140]) * air
alpha = land * 255
picture = Image.fromarray(np.dstack([paint, alpha]).clip(0, 255).astype(np.uint8), 'RGBA')
picture.save('../img/night-range.webp', quality=82, method=6, alpha_quality=90)
