"""Individual exposures for the flight and lock. See landing/README.md."""

from math import cos, pi, sin

import bpy  # noqa: F401  Loads Blender's mathutils.
import numpy as np
from cards import lamp, logo
from films import (
    UP,
    add,
    blob,
    board,
    bubble,
    camera,
    clay,
    ease,
    heart,
    land,
    many,
    move,
    scene,
    shoot,
    spin,
)
from flight import airliner
from mathutils import Matrix
from shapely.affinity import translate
from shapely.geometry import LineString, Point, Polygon, box


def flight():
    """A tracking shot. Bank towards the viewer, dip, then climb out of the clouds."""
    camera(11.5, 8.05, (0, 0, 0.45), 7, 36)
    body, rotor = airliner()
    # Keep the same mesh and noise coordinates throughout the shot.
    fuselage = many(body, Matrix.Identity(4))
    engines = [many(rotor, Matrix.Identity(4)) for _ in range(2)]

    def take(i):
        w = 2 * pi * i / 72
        yaw = -30 + 10 * cos(w + 0.6)
        pitch = -12 - 9 * cos(w - 0.4) - 2 * sin(2 * w)
        roll = -3 + 10 * sin(w + 0.65)
        pose = spin(yaw, "Z") @ spin(pitch, "Y") @ spin(roll, "X")
        for obj, (_, basis) in zip(fuselage, body):
            obj.matrix_world = pose @ basis
        for side, engine in zip((-1, 1), engines):
            hub = (
                pose
                @ move(1.10, side * 2.35, -1.02)
                @ spin(90, "Y")
                @ spin(720 * i / 72 + side * 11, "Z")
            )
            for obj, (_, basis) in zip(engine, rotor):
                obj.matrix_world = hub @ basis
        return []

    return take, 72


def lavender():
    camera(24, 11, (0, 0, 3.95), 10, 40)

    def turf(x, y):
        return (
            0.11 * np.sin(x * 0.7 + y * 0.4)
            + 0.08 * np.cos(x * 0.6 - y * 0.7)
            - (1.95 + 0.17 * np.maximum(0, y - 3)) / (1 + np.exp(np.clip((x + 0.3) * 0.85, -30, 30)))
        )

    land(
        "lilac",
        turf,
        [(10.5, 16, 3.4, 9), (4, 12, 1.7, 5), (11.4, 8, 2.1, 4.8)],
        [
            (9.9, 8, 0.66),
            (10.85, 8.2, 0.46),
            (11.9, 7.8, 0.68),
            (0.7, 12, 0.44),
            (1.52, 12.2, 0.32),
        ],
        [
            (0.2, -1.9, 0.24),
            (0.95, -2.3, 0.17),
            (9.8, -2.9, 0.22),
            (10.5, -2.5, 0.16),
            (8.9, 1.6, 0.2),
            (-3.4, -3.6, 0.22),
            (-9.2, -3.4, 0.2),
        ],
    )
    return lambda _: [], 1


def padlock():
    # All key coordinates are in the lock's frame. Its tip travels down the
    # Y axis into a real recess, so the teeth disappear behind the front plate.
    camera(12, 11, (0, 0, 4.45), 7, 37)
    lamp.data.energy = 2.23
    scene.world.node_tree.nodes["Background"].inputs[1].default_value = 0.57
    rig = add(None, Matrix.Identity(4))

    def part(mesh, at):
        obj = add(mesh, at)
        obj.parent = rig
        return obj

    base = spin(-21, "Z")
    yellow = clay("#ffbf24", 1.0, 1.2)
    green = clay("#78bd32", 1.1, 0.83)
    ivory = clay("#fff4da", 0.7, 0.9)
    bronze = clay("#f18222", 0.8, 1.1)
    cocoa = clay("#382025", 0.45, 0.94)
    rouge = clay("#f87163", 0.7, 0.6)
    purple = clay("#a368d1", 0.85, 0.63)
    blue = clay("#29afe2", 0.87, 0.8)
    face = box(-2.85, 0, 2.85, 5.27).buffer(-0.85).buffer(0.85, 32)
    socket = (
        Point(0, 1.54)
        .buffer(0.455, 32)
        .union(Polygon([(-0.21, 1.45), (0.21, 1.45), (0.35, 0.66), (-0.35, 0.66)]).buffer(0.04))
    )
    rim = socket.buffer(0.185).difference(socket)
    part(board(face.difference(socket), 2.08, 0.27, yellow, 0.026), base @ UP)
    part(board(face.buffer(0.115).difference(face.buffer(-0.34)), 1.18, 0.19, bronze, 0.022), base @ UP)
    part(board(rim, 0.29, 0.083, ivory, 0.01), base @ move(0, -1.08, 0) @ UP)
    part(board(socket.buffer(0.35), 0.24, 0.09, cocoa, 0.012), base @ move(0, 0.89, 0) @ UP)

    def bead(mat, x, y, z, w, d, h):
        return part(blob(mat), base @ move(x, y, z) @ Matrix.Diagonal((w, d, h, 1)))

    for side in (-1, 1):
        bead(green, side * 1.59, 0, 5.26, 0.65, 0.65, 0.115)
        bead(cocoa, side * 1.59, 0, 5.32, 0.43, 0.43, 0.058)
    # The badge and heart are attached to the case, not to the moving arch.
    mark = base @ move(-2.35, -1.17, 4.87) @ spin(-15, "Y") @ UP
    part(board(Point(0, 0).buffer(0.89, 32), 0.53, 0.2, green, 0.015), mark)
    part(logo(0.98, 0.24, clay("#17743f", 0.83, 0.7)), mark @ move(0, 0, 0.29))
    note = base @ move(2.32, -1.17, 4.94) @ spin(10, "Y") @ UP
    part(board(translate(bubble(1.91, 1.52, -1, 0.48), yoff=-0.74), 0.58, 0.24, blue, 0.021), note)
    part(board(heart, 0.25, 0.11, ivory, 0.011), note @ move(0, 0.08, 0.30))
    arch = LineString(
        [
            (-1.59, -1.62),
            *[(1.59 * cos(t), 0.82 + 1.59 * sin(t)) for t in np.linspace(pi, 0, 72)],
            (1.59, 0.07),
        ]
    )
    shackle = part(board(arch.buffer(0.423), 0.86, 0.405, green, 0.023), base)
    # Round bow, ferrule, metal stem and two wards. Tip at the origin.
    key = [
        (
            board(
                Point(0, 0).buffer(0.81, 36).difference(Point(0, 0).buffer(0.42, 36)),
                0.34,
                0.148,
                purple,
                0.013,
            ),
            move(0, -3.16, 0) @ spin(90, "Z") @ UP,
        ),
        (board(box(-2.78, -0.16, 0.01, 0.16), 0.3, 0.115, ivory, 0.006), spin(90, "Z") @ UP),
        (blob(purple), move(0, -2.51, 0) @ Matrix.Diagonal((0.225, 0.25, 0.24, 1))),
    ]
    for p, h in [(-0.26, 0.46), (-0.71, 0.59)]:
        key.append(
            (board(box(p - 0.12, -h, p + 0.12, 0), 0.25, 0.091, ivory, 0.006), spin(90, "Z") @ UP)
        )
    keys = [part(mesh, base @ local) for mesh, local in key]
    eyes = []
    for side in (-1, 1):
        eyes.append(
            (
                side,
                bead(ivory, side * 0.95, -1.06, 3.49, 0.48, 0.28, 0.50),
                bead(cocoa, 0, 0, 0, 0.298, 0.16, 0.31),
                bead(ivory, 0, 0, 0, 0.088, 0.063, 0.089),
                bead(rouge, 0, 0, 0, 0.34, 0.14, 0.2),
            )
        )

    def curve(points, r):
        return board(LineString(points).buffer(r), 2 * r, r * 0.86, cocoa, 0.004)

    brow = curve([(u, 0.091 * (1 - (u / 0.34) ** 2)) for u in np.linspace(-0.34, 0.34, 14)], 0.094)
    grin = curve([(u, 0.185 * (u / 0.42) ** 2) for u in np.linspace(-0.42, 0.42, 20)], 0.077)
    open_mouth = board(
        Point(0, 0).buffer(0.397).intersection(box(-1, -1, 1, 0.04)).buffer(0.045),
        0.13,
        0.052,
        cocoa,
        0.004,
    )
    tongue = blob(rouge)

    ooh = blob(cocoa)
    lid = curve([(u, 0.21 * (1 - (u / 0.365) ** 2)) for u in np.linspace(-0.365, 0.365, 20)], 0.097)
    squint = curve([(-0.218, 0.31), (0, -0.184), (0.218, 0.31)], 0.09)

    def take(i):
        # Approach, align, insert, turn, click, return, withdraw, then reset.
        def step(start, end):
            return ease((i - start) / (end - start))

        arrive = step(0, 14)
        insert = step(14, 25)
        leave = step(49, 61)
        in_hole = insert - step(42, 49)
        approach = arrive - leave
        turn = step(26, 33) - step(38, 42)
        # Notice the key, watch it slide home, brace for the click, then beam.
        notice = step(1, 6) - step(11, 18)
        curiosity = step(2, 10) - step(14, 23)
        focus = step(5, 17) - step(33, 39)
        effort = step(20, 31) - step(35, 40)
        squeeze = step(31, 34) - step(36, 39)
        surprise = step(36, 39) - step(41, 45)
        joy = step(41, 48) - step(57, 65)
        chuckle = step(44, 47) - step(52, 55)
        wink = step(56, 58) - step(61, 63)
        close = step(30, 35) - step(64, 72)

        # Shift weight towards the key. The case, face, key and arch share
        # the same pivot so the key stays in its socket through the click.
        lean = -3.3 * curiosity + 1.7 * effort - 2.8 * joy + 1.1 * wink
        press = step(32, 35) - step(35, 38)
        spring = step(35, 38) - step(38, 42)
        height = 1 - 0.067 * press + 0.033 * spring - 0.022 * effort + 0.017 * chuckle
        rig.matrix_world = (
            move(0.62, 0, 0.035 * abs(lean))
            @ spin(lean, "Y")
            @ Matrix.Diagonal((height**-0.5, 1, height, 1))
        )
        y = -1.37 + 1.90 * in_hole
        lift = 1.37 * (1 - close) + (0.055 if i == 36 else 0)
        shackle.matrix_basis = base @ move(0, 0, 5.27 + lift) @ UP
        # Pivot about the stem, maintaining the same pin registration.
        tilt = 1 - approach
        key_pose = (
            base
            @ move(-1.46 * tilt, y - 0.36 * tilt, 1.54 + 0.35 * tilt)
            @ spin(-34 * tilt, "Z")
            @ spin(93 * turn, "Y")
        )
        size = max(0.01, step(0, 5) - step(56, 61))
        for obj, (_, basis) in zip(keys, key):
            obj.hide_render = size < 0.02
            obj.matrix_basis = (
                key_pose @ move(0, -3.16, 0) @ Matrix.Scale(size, 4) @ move(0, 3.16, 0) @ basis
            )
        extra = []
        for side, white, pupil, glint, cheek in eyes:
            shut = max(squeeze, chuckle, wink if side == 1 else 0)
            cheek.matrix_basis = (
                base
                @ move(1.71 * side, -1.105, 2.98 + 0.14 * joy)
                @ Matrix.Diagonal((0.34 + 0.068 * joy, 0.14, 0.2 + 0.042 * effort, 1))
            )
            # Follow the bow from the left to the socket, then look up at the viewer.
            at = base @ move(0.95 * side, -1.06, 3.49 + 0.065 * notice + 0.055 * joy)
            wide = 1 + 0.13 * (notice + surprise)
            aperture = wide - 0.34 * effort - 0.57 * shut
            eye = at @ Matrix.Diagonal((wide, 1, max(0.1, aperture), 1))
            gaze = eye @ move(
                -0.175 * notice - 0.046 * side - 0.035 * focus,
                -0.222,
                -0.061 * notice - 0.128 * focus + 0.05 * surprise,
            )
            white.matrix_basis = eye @ Matrix.Diagonal((0.5, 0.28, 0.52, 1))
            pupil.matrix_basis = gaze @ Matrix.Diagonal((0.32, 0.16, 0.35, 1))
            glint.matrix_basis = gaze @ move(-0.1, -0.132, 0.123) @ Matrix.Scale(0.088, 4)
            for obj in (white, pupil, glint):
                obj.hide_render = shut >= 0.7
            if shut >= 0.7:
                if squeeze > 0.7:
                    extra.append(part(squint, at @ move(0, -0.09, 0) @ spin(90 * side, "Y") @ UP))
                else:
                    extra.append(part(lid, at @ move(0, -0.09, -0.09) @ UP))
            raise_brow = (0.08 - 0.095 * side) * curiosity + 0.21 * surprise + 0.06 * joy
            angle = side * (9 - 36 * effort + 8 * surprise) - 12 * curiosity
            extra.append(
                part(
                    brow,
                    base
                    @ move(side * 0.87, -1.114, 4.23 + raise_brow - 0.17 * effort)
                    @ spin(angle, "Y")
                    @ UP,
                )
            )

        mouth = base @ move(0, -1.114, 2.84)
        if 5 <= i < 14 or 38 <= i < 43:
            radius = 0.15 + 0.089 * max(notice, surprise)
            extra.append(
                part(ooh, mouth @ move(0, 0, -0.083) @ Matrix.Diagonal((radius, 0.082, radius * 1.2, 1)))
            )
        elif 14 <= i < 27:
            extra.append(part(grin, mouth @ move(0, 0, -0.12) @ spin(9 * (1 - effort), "Y") @ UP))
        elif 27 <= i < 38:
            extra.append(part(grin, mouth @ move(0, 0, -0.052) @ spin(180, "Y") @ UP))
        else:
            happy = mouth @ Matrix.Diagonal((1 + 0.38 * joy, 1, 1 + 0.23 * joy, 1))
            extra.append(part(open_mouth, happy @ UP))
            extra.append(
                part(tongue, happy @ move(0, -0.07, -0.274) @ Matrix.Diagonal((0.245, 0.068, 0.103, 1)))
            )
        return extra

    return take, 73


if __name__ == "__main__":
    scene.render.use_persistent_data = True
    shoot({"jet": flight, "guard": padlock, "violet": lavender})
