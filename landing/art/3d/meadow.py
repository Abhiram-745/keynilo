"""Landscapes and props for the feature films. Run from landing/ as for cards.py:
python art/3d/meadow.py frames/ park 0 940 20
The second argument selects a set or a moving prop, the third is a frame list or all.
"""

from math import cos, pi, sin

import bpy
import numpy as np
from cards import (
    UP,
    M,
    add,
    asked,
    board,
    bubble,
    camera,
    daisy,
    dough,
    ease,
    many,
    move,
    out,
    scene,
    spin,
    what,
)
from dough import clay, pressed
from kit import blob, grid_faces, lathe, mesh, plate, put, speckled
from mathutils import Matrix
from shapely.geometry import LineString, Point, Polygon, box


# Keep the camera locked. All the hills are rendered once, including their
# contact shadows. Only the actors are exposed again for each pose.
def meadow(wide=False):
    width = 24 if wide else 12
    camera(width, 12, (0, 0, 3.9), 13, 34)
    lawn = speckled("#068a60", "#9ac983", 0.8, 1, 14, (4, 19, 0.65, "#7cc3ab"))
    rng = np.random.default_rng(11)

    def level(x, y):
        slope = 0.14 * np.sin(x * 0.8 + y * 0.4) + 0.08 * np.cos(x * 0.76 - y * 0.77)
        if wide:
            slope = slope - np.maximum(0.78, 1.08 + y * 0.414) / (1 + np.exp((x - 1.05) * 1.03))
        return slope

    def ground(x, y):
        return level(x, y) + 0.012 * np.sin(2 * x + np.sin(y)) * np.sin(1.4 * y)

    def hill(x, y, center, peak, h, breadth):
        return (
            level(x, y) + (h + 2) * np.exp(-(((x - center) / breadth) ** 2) - ((y - peak) / 4.6) ** 2) - 2
        )

    heights = [ground]

    def terrain(fn, a, b):
        X, Y = np.meshgrid(np.linspace(-22, 22, 228), np.linspace(a, b, 96))
        vertices = np.stack([X, Y, fn(X, Y)], -1).reshape(-1, 3)
        put(mesh("meadow", vertices, grid_faces(*X.shape), lawn))

    terrain(ground, -11, 24)
    for center, peak, h, breadth in [
        (-8, 16, 2.9, 9),
        (2, 19, 2.1, 9),
        (11, 16, 3.1, 9),
        (-5, 7, 1.4, 5.5),
        (1, 10, 1.55, 5.5),
        (7, 7.6, 1.7, 5.2),
        (16, 10, 2.1, 8),
    ]:
        if wide and center < 5:
            continue

        def fn(x, y, c=center, p=peak, high=h, r=breadth):
            return hill(x, y, c, p, high, r)

        heights.append(fn)
        terrain(fn, peak - 6, peak + 6)

    def surface(x, y):
        return max(float(f(x, y)) for f in heights)

    # Same tree silhouettes and clay colours as the hero.
    cone = [
        (0, 0.42),
        (0.8, 0.43),
        (1.0, 0.56),
        (1.03, 0.8),
        (0.96, 1.5),
        (0.82, 2.4),
        (0.66, 3.3),
        (0.5, 4.1),
        (0.36, 4.55),
        (0.2, 4.78),
        (0, 4.86),
    ]
    tiers = [
        (0, 0.42),
        (0.8, 0.43),
        (1.04, 0.55),
        (1.04, 0.75),
        (0.86, 1.3),
        (0.6, 1.78),
        (0.56, 1.86),
        (0.8, 1.9),
        (0.92, 2.05),
        (0.88, 2.3),
        (0.7, 2.8),
        (0.5, 3.16),
        (0.48, 3.24),
        (0.66, 3.28),
        (0.74, 3.42),
        (0.68, 3.75),
        (0.5, 4.3),
        (0.3, 4.68),
        (0, 4.82),
    ]
    pine = [clay(c, 1, 1.5) for c in ("#2f7a60", "#287058", "#4fa58f", "#5bb09b")]
    for i, (x, y, size) in enumerate(
        [
            (-6.7, 7, 0.56),
            (-5.9, 7.3, 0.39),
            (-8.4, 16, 0.34),
            (-7.7, 16, 0.4),
            (-0.3, 10, 0.39),
            (0.35, 10, 0.48),
            (1, 10, 0.34),
            (6.1, 8, 0.48),
            (6.8, 7.6, 0.63),
            (7.5, 8, 0.39),
            (10, 16, 0.5),
            (11, 16, 0.31),
            (12.3, 7, 0.58),
            (13.1, 7, 0.43),
        ]
    ):
        if wide and x < 9:
            continue
        if wide and y == 16:
            x += 3
        mat = pine[i % 2 + 2 * (y > 9)]
        at = (x, y, surface(x, y) - 0.03)
        turn = (0, rng.uniform(-0.05, 0.05), rng.uniform(0, 6))
        put(lathe([(0.25, -0.8), (0.21, 0.3), (0.23, 0.6)], mat), at, turn, size)
        tree = lathe(tiers if i % 3 == 1 else cone, mat, wobble=0.03, seed=i)
        put(pressed(tree, 0.055, 0.75, 0.05, i), at, turn, size)
    for x, y, r in [
        (-4.9, -1.7, 0.24),
        (-4.15, -1.2, 0.17),
        (-4.8, 2.5, 0.17),
        (-2, -2.8, 0.16),
        (0.28, 2, 0.17),
        (1.9, -2.1, 0.24),
        (2.4, -1.72, 0.15),
        (4.1, 2, 0.15),
        (4.6, 0.65, 0.27),
        (8.1, -2, 0.18),
        (8.9, 0.2, 0.26),
        (1.1, -2.2, 0.22),
        (1.6, -1.7, 0.14),
    ]:
        if wide and x < 1 or not wide and (x > 5 or x in (1.1, 1.6)):
            continue
        if what == "cottages" and x in (1.9, 2.4) or what == "park" and x == -2:
            continue
        daisy(x, y, surface(x, y) + 0.7 * r, r, 0.1)


def park():
    meadow()
    return lambda i: None, 1


def cottages():
    meadow()
    # Opposite turns keep the two front doors facing each other.
    tile = clay("#fa6955", 0.8, 1)
    ivy = clay("#158956", 0.7, 1)
    pane = clay("#523333", 0.7, 1)
    roof = LineString([(-2, 2.12), (0, 3.76), (2, 2.12)]).buffer(0.22)
    walls = Polygon([(-1.64, 0), (-1.64, 2.38), (0, 3.65), (1.64, 2.38), (1.64, 0)])
    chimney = board(box(-0.27, 0, 0.27, 1.28), 0.58, 0.11, "red")
    chimney_top = board(box(-0.37, -0.12, 0.37, 0.16), 0.75, 0.1, "orange")
    glass = plate(Point(0, 0).buffer(0.36), 0.16, 0.07, pane)
    trim = plate(Point(0, 0).buffer(0.46), 0.16, 0.07, M["yellow"])
    mullion = plate(box(-0.05, -0.37, 0.05, 0.37), 0.1, 0.04, M["cream"])
    path = blob(clay("#ffe3ae", 0.75, 1))
    house = board(walls, 2.66, 0.22, "cream")
    for x, y, z, turn, scale, c, d in [
        (-2.02, -0.48, -0.22, 18, 0.97, ivy, tile),
        (3.12, 0.82, -0.08, -22, 0.84, tile, ivy),
    ]:
        at = move(x, y, z) @ spin(turn, "Z") @ Matrix.Scale(scale, 4)
        side = -1 if x < 0 else 1
        door = box(-0.45, 0, 0.45, 1.16).union(Point(0, 1.16).buffer(0.45))
        many(
            [
                (house, UP),
                (board(roof, 3.24, 0.19, c), UP),
                (chimney, move(side * 1.07, 0.32, 2.72) @ UP),
                (chimney_top, move(side * 1.07, 0.32, 4) @ UP),
                (board(door, 0.24, 0.10, d), move(0, -1.37, 0) @ UP),
                (blob(M["yellow"]), move(0.24, -1.52, 0.89) @ Matrix.Scale(0.092, 4)),
            ],
            at,
        )
        for u, v in [(1, 1.17), (-1, 1.17), (0, 2.43)]:
            window = at @ move(u, -1.34, v) @ UP
            many(
                [
                    (trim, Matrix.Identity(4)),
                    (glass, move(0, 0, 0.08)),
                    (mullion, move(0, 0, 0.16)),
                    (mullion, move(0, 0, 0.16) @ spin(90, "Z")),
                ],
                window,
            )
    for i in range(8):
        t = i / 7
        x = -1.3 + t * 3.61
        y = -2.07 + 1.3 * t - 0.68 * sin(t * pi)
        z = 0.14 * sin(0.8 * x + 0.4 * y) + 0.08 * cos(0.76 * x - 0.77 * y)
        put(path, (x, y, z + 0.01), (0, 0, 0.23 * cos(i)), (0.32, 0.23, 0.094))
    return lambda i: None, 1


def grove():
    meadow(True)
    return lambda i: None, 1


def signal():
    """A green chat turns on its vertical axis to reveal a red warning."""
    camera(3.05, 3.05, (0, 0, -0.12), 7, 11)
    from shapely.affinity import translate

    shape = translate(bubble(2.34, 1.76, -1, 0.68), yoff=-0.86)
    front = board(shape, 0.39, 0.17, "green")
    back = board(shape, 0.39, 0.17, "red")
    dot = blob(M["cream"])
    bang = board(box(-0.125, -0.12, 0.125, 0.60).buffer(0.022), 0.19, 0.09, "cream", 0.009)

    def expose(i):
        at = spin(-11 + 18 * i / 11, "Y") @ spin(15 + 149 * ease(i / 11), "Z") @ UP
        parts = [
            (front, move(0, 0, 0.11)),
            (back, move(0, 0, -0.11)),
            (bang, move(0, 0.01, -0.33)),
            (dot, move(0, -0.38, -0.32) @ Matrix.Scale(0.145, 4)),
        ]
        for j in range(3):
            parts.append((dot, move((j - 1) * 0.55, 0.01, 0.31) @ Matrix.Scale(0.16, 4)))
        return many(parts, at)

    return expose, 12


def chime():
    """A ceramic bell pivoting around its hook, with a free clapper."""
    camera(3.32, 3.32, (0, 0, 0), -10, 11)
    skirt = lathe(
        [
            (0, 0.71),
            (0.3, 0.68),
            (0.53, 0.51),
            (0.62, 0.3),
            (0.68, -0.14),
            (0.72, -0.36),
            (0.91, -0.56),
            (0.98, -0.62),
            (0.98, -0.74),
            (0.93, -0.81),
            (0.8, -0.81),
            (0.69, -0.56),
            (0.55, -0.3),
            (0.5, 0.06),
            (0, 0.22),
        ],
        M["yellow"],
    )
    bell = dough(skirt, 0.018, 0.54, 0.028)
    crown = board(
        Point(0, 0).buffer(0.32).difference(Point(0, 0).buffer(0.155)), 0.24, 0.064, "orange", 0.01
    )
    clapper = blob(M["orange"])

    def expose(i):
        theta = i * pi / 8
        at = move(0, 0, 0.85) @ spin(24 * sin(theta), "Y") @ move(0, 0, -0.85)
        return many(
            [
                (bell, Matrix.Identity(4)),
                (crown, move(0, 0, 0.82) @ UP),
                (clapper, spin(-25 * sin(theta - 0.87), "Y") @ move(0, 0, -0.79) @ Matrix.Scale(0.27, 4)),
            ],
            at,
        )

    return expose, 16


def lock():
    """The free end swings forward over the socket, then the arch clicks down."""
    camera(9.4, 9.4, (0, 0, 4.52), 11, 30)
    metal = clay("#14664f", 0.67, 1)
    key = (
        Point(0, 0.29)
        .buffer(0.65)
        .union(Polygon([(-0.29, 0.14), (0.29, 0.14), (0.56, -0.87), (-0.56, -0.87)]))
    )
    outline = box(-3.1, -2.05, 3.1, 2.05).buffer(-0.83).buffer(0.83, 20)
    body = board(outline.difference(key), 2.48, 0.32, "yellow", 0.026)
    insert = board(key.buffer(0.12), 0.42, 0.16, "dark", 0.01)
    base = move(0, 0, 0.25) @ spin(-18, "Z")
    many([(body, move(0, 0, 2.05) @ UP), (insert, move(0, -0.71, 2.05) @ UP)], base)
    for x in (-1.76, 1.76):
        putter = lathe([(0, -0.14), (0.67, -0.1), (0.66, 0.015), (0.57, 0.042), (0, 0.042)], M["dark"])
        add(putter, base @ move(x, 0, 4.1))
    # The left anchor extends into the housing even when the other tip is raised.
    hoop = LineString(
        [
            (-1.76, -1.65),
            *[(1.76 * cos(t), 1.35 + 1.76 * sin(t)) for t in np.linspace(pi, 0, 73)],
            (1.76, -0.12),
        ]
    )
    arch = board(hoop.buffer(0.49), 0.99, 0.47, metal, 0.025)

    def expose(i):
        turn = ease(i / 10)
        height = 0.78 if i < 10 else [0.78, 0.71, 0.54, 0.23, -0.06, 0.02, 0, 0][i - 10]
        pivot = base @ move(-1.76, 0, 4.1 + height) @ spin(46 * (1 - turn), "Z") @ move(1.76, 0, 0)
        return [add(arch, pivot @ UP)]

    return expose, 18


def render():
    take, count = sets[what]()
    for i in range(count) if asked == "all" else map(int, asked.split(",")):
        actors = take(i)
        scene.render.filepath = f"{out}{what}-{i}.png"
        bpy.ops.render.render(write_still=True)
        for obj in actors or []:
            bpy.data.objects.remove(obj)


sets = {"lock": lock, "signal": signal, "chime": chime, "park": park, "cottages": cottages, "grove": grove}
if __name__ == "__main__":
    render()
