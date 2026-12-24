"""Renders the guardian and its aeroplane, frame by frame.

    pip install bpy scikit-image scipy pillow      (Python 3.13)
    python render.py FRAMES [watch check off plane face]
    python pack.py FRAMES ../../img
"""
import math
import os
import sys

import studio
from guardian import Guardian

COUNT = 24  # frames in a loop, 12 a second
wave = lambda phase, times=1, shift=0: math.sin(2 * math.pi * (phase * times + shift))
wink = lambda phase, at: 1 - .95 * max(0, 1 - abs(phase - at) / .06)


def watch(t):
    return dict(right=140 + 17 * wave(t, 2), left=16 + 3 * wave(t), turn=-7 + 5 * wave(t), lean=2 * wave(t, 1, .1), squash=.012 * wave(t, 2), blink=wink(t, .7))


def check(t):
    dx, dz = .13 * wave(t), .05 * wave(t, 2)
    return dict(mood="keen", left=14 + 2 * wave(t), right=8 + 8 * wave(t), forward=(0, -62 - 4 * wave(t, 2)), lens=(dx, dz), big=1.27, turn=5 + 7 * wave(t), lean=2.5 * wave(t))


def off(t):
    return dict(mood="worried", left=60 + 5 * wave(t, 2), right=124 + 5 * wave(t, 2, .2), alert=1 + .07 * wave(t, 2), turn=4 * wave(t), squash=.01 * wave(t, 2), blink=wink(t, .4))


def main(out, names):
    os.makedirs(out, exist_ok=True)
    for name in names:
        studio.empty_scene()
        if name == "plane":
            from plane import Plane
            plane = Plane()
            studio.studio(800, 640, look=(-.2, 0, .3), samples=32, far=12.5, up=1.2)
            for i in range(COUNT):
                plane.fly(i / COUNT, i * 52.5)
                studio.shoot(f"{out}/{name}{i:02}.png")
            continue
        g = Guardian(legs=name != "face")
        if name == "face":
            studio.studio(300, 300, look=(0, 0, .06), samples=64, far=10.5, up=.2, lens=128)
            g.pose(left=-60, right=-60)
            for arm in g.arms:
                arm.hide_render = True
            studio.shoot(f"{out}/face00.png")
            continue
        studio.studio(660, 730, look=(0, 0, -.02), samples=32, far=10.5, up=.7, lens=88)
        for i in range(COUNT):
            g.pose(**globals()[name](i / COUNT))
            g.flow(i / COUNT, blow=.06 * wave(i / COUNT))
            studio.shoot(f"{out}/{name}{i:02}.png")


main(sys.argv[1], sys.argv[2:] or ["face", "watch", "check", "off", "plane"])
