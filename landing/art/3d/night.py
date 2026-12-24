"""The guardian on the hill at night: moonlight from one side, and a lantern in its hand.

    python night.py FRAMES [first last]      24 frames, like the loops in render.py
"""
import math
import os
import sys

import bpy
import numpy as np

import studio
from guardian import Guardian, child, holder
from shapes import Space
from studio import light, linear, vinyl

wave = lambda phase, times=1, shift=0: math.sin(2 * math.pi * (phase * times + shift))


def lantern(parent):
    """Hangs from its own origin, so it can swing."""
    gold, warm = vinyl("brass", "#e09a1f", rough=.3), vinyl("flame", "#ffc24a", rough=.4, coat=0, soft=0, glow=2.4)
    top = holder("lantern", parent=parent)
    s = Space((-.4, -.4, -1.02), (.4, .4, .16), .0125)
    r = np.sqrt(s.x ** 2 + s.y ** 2)
    disc = lambda z, radius, half, soft=.03: np.sqrt(np.maximum(r - radius + soft, 0) ** 2 + np.maximum(np.abs(s.z - z) - half + soft, 0) ** 2) - soft
    bow = np.sqrt((np.sqrt(s.x ** 2 + (s.z + .17) ** 2) - .2) ** 2 + s.y ** 2) - .022
    metal = [np.maximum(bow, -(s.z + .2)), disc(-.27, .15, .05), disc(-.34, .25, .045), disc(-.9, .27, .06)]
    for a in range(4):
        t = math.pi / 4 + a * math.pi / 2
        metal.append(s.capsule((.23 * math.cos(t), .23 * math.sin(t), -.34), (.23 * math.cos(t), .23 * math.sin(t), -.9), .02))
    child(s.mesh("brass", np.minimum.reduce(metal), gold), top)
    child(s.mesh("glass", disc(-.62, .2, .25, .08), warm), top)
    lamp = bpy.data.lights.new("lamp", "POINT")
    lamp.energy, lamp.color, lamp.shadow_soft_size = 88, linear("#ffb84d")[:3], .22
    o = bpy.data.objects.new("lamp", lamp)
    o.location = (-.12, -.62, -.4)
    child(o, top)
    bpy.context.collection.objects.link(o)
    return top, lamp


def moonlight():
    for old in list(bpy.data.lights):
        bpy.data.lights.remove(old)
    back = bpy.context.scene.world.node_tree.nodes["Background"]
    back.inputs[0].default_value, back.inputs[1].default_value = linear("#4b7fc4"), .34
    look = (0, 0, 0)
    light((-5, -4, 5.5), look, 330, 2.4, "#bcd6ff")
    light((-3.5, 4, 4), look, 300, 2, "#8fc4ff")
    light((3, 4, 4), look, 110, 2, "#7de0c0")


def main(out, first=0, last=23):
    os.makedirs(out, exist_ok=True)
    studio.empty_scene()
    studio.studio(720, 730, look=(.13, 0, -.02), samples=32, far=10.5, up=.7, lens=88)
    g = Guardian()
    moonlight()
    top, lamp = lantern(g.root)
    for i in range(first, last + 1):
        t = i / 24
        reach = 52 + 2 * wave(t)
        g.pose(left=15 + 3 * wave(t, 1, .2), right=reach, turn=4 + 3 * wave(t), lean=1.2 * wave(t, 1, .1), squash=.012 * wave(t, 2), blink=1 - .95 * max(0, 1 - abs(t - .7) / .06))
        g.flow(t, blow=.1 + .06 * wave(t))
        a = math.radians(reach)
        top.location = (.96 + .78 * math.sin(a), -.1, .02 - .78 * math.cos(a) + .02)
        top.rotation_euler = (0, math.radians(5 * wave(t, 1, .25)), 0)
        lamp.energy = 88 + 7 * wave(t, 3) + 5 * wave(t, 5, .3)
        studio.shoot(f"{out}/night{i:02}.png")


if __name__ == "__main__":
    main(sys.argv[1], *map(int, sys.argv[2:4]))
