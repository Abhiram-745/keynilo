"""The phone: a dark metal frame around a hole for the screen. It is used on the page and in the walkthrough video.

    python phone.py FOLDER [front turned]

One unit is 300 px of a 1170 x 2532 screen. FOLDER gets phone-front.png and phone-turned.png, both see-through where the
screen goes, camera.png and glare.png to lay over a screen, and phone.json with where the screen's corners are.
"""
import json
import math
import os
import sys

import bpy
import numpy as np
from bpy_extras.object_utils import world_to_camera_view
from mathutils import Vector
from PIL import Image

import studio
from studio import light, linear

W, H, R = 3.9, 8.44, .54  # the screen and its corners
BORDER, RIM, THICK = .07, .062, .5
SCALE, PAD = 300, 90


def outline(grow, n=28):
    """The screen's outline, [grow] larger on every side."""
    w, h, r = W / 2 + grow, H / 2 + grow, R + grow
    at = [(w - r, h - r, 0), (r - w, h - r, 90), (r - w, r - h, 180), (w - r, r - h, 270)]
    return np.array([(x + r * math.cos(math.radians(a + t)), z + r * math.sin(math.radians(a + t))) for x, z, a in at for t in np.linspace(0, 90, n)])


def loft(name, rings, material, close=True):
    """A skin through outlines: each ring is (grow, y)."""
    pts = [outline(g) for g, _ in rings]
    n = len(pts[0])
    v = [(x, y, z) for p, (_, y) in zip(pts, rings) for x, z in p]
    f = [(i * n + j, i * n + (j + 1) % n, (i + 1) * n + (j + 1) % n, (i + 1) * n + j) for i in range(len(rings) - 1) for j in range(n)]
    if close:
        f += [tuple(range((len(rings) - 1) * n, len(rings) * n))]
    m = bpy.data.meshes.new(name)
    m.from_pydata(v, [], f)
    m.polygons.foreach_set("use_smooth", np.array([len(p) == 4 for p in f]))
    m.materials.append(material)
    o = bpy.data.objects.new(name, m)
    bpy.context.collection.objects.link(o)
    return o


def surface(name, colour, metal=0.0, rough=.3, coat=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    for k, v in {"Base Color": linear(colour), "Metallic": metal, "Roughness": rough, "Coat Weight": coat, "Coat Roughness": .03}.items():
        b.inputs[k].default_value = v
    return m


def hole():
    m = bpy.data.materials.new("hole")
    m.use_nodes = True
    n = m.node_tree.nodes
    m.node_tree.links.new(n.new("ShaderNodeHoldout").outputs[0], n["Material Output"].inputs["Surface"])
    return m


def bend(y, r, out, ways, n=10):
    """A quarter circle on the edge, from the front ([ways] 1) or towards the back (-1)."""
    t = np.linspace(0, math.pi / 2, n)
    ring = [(out - r + r * math.sin(a), y + (r - r * math.cos(a))) for a in t]
    return ring if ways == 1 else [(g, -b) for g, b in reversed(ring)]


def build():
    metal = surface("metal", "#b3b1ab", 1, .36)  # satin titanium
    dark = surface("dark", "#010201", 0, .35)
    dark.node_tree.nodes["Principled BSDF"].inputs["Specular IOR Level"].default_value = .12
    line = surface("line", "#2a2e2b", .2, .5)
    out, f = BORDER + RIM, -THICK / 2
    loft("rail", [(BORDER - .01, f + .012), (BORDER + .008, f)] + bend(f, .035, out, 1) + bend(f, .09, out, -1) + [(BORDER, -f)], metal)
    loft("border", [(BORDER - .002, f + .02), (BORDER - .002, f + .004), (BORDER - .012, f - .004), (BORDER - .03, f - .006)], dark)
    loft("screen", [(0, f - .0065), (-.2, f - .0065)], hole())
    # Buttons on the right, and the thin breaks that let the aerials work.
    from shapes import Space
    side = W / 2 + out
    for z, long in ((1.75, .62), (.72, .36)):
        s = Space((-.08, -.12, -long - .06), (.08, .12, long + .06), .008)
        s.mesh("button", s.box((0, 0, 0), (.032, .062, long), .03), metal).location = (side, .02, z)
    for x, z, half in ((1.35, 1, 0), (-1.35, -1, 0), (-1, 3.45, 1), (1, -3.45, 1)):
        bpy.ops.mesh.primitive_cube_add(size=1, location=(x * side, -.018, z) if half else (x, -.018, z * (H / 2 + out)))
        o = bpy.context.object
        o.scale = (.003, .33, .035) if half else (.035, .33, .003)
        o.data.materials.append(line)


def shine(right=120, look=(0, 0, 0)):
    """Long soft lamps: the metal shows them as clean lines of light. [right] is the one that a turned phone reflects most."""
    for lamp in list(bpy.data.lights):
        bpy.data.lights.remove(lamp)
    back = bpy.context.scene.world.node_tree.nodes["Background"]
    back.inputs[0].default_value, back.inputs[1].default_value = linear("#dfe9e2"), .35
    for at, power, wide, tall in (((-7, -6, 3), 520, 5, 10), ((8, -6, -1), right * 2.4, 5, 10), ((0, -6, 10), 620, 8, 5), ((5, 5, 3), 500, 3, 6), ((-1, -4, -10), 160, 6, 1.5)):
        o = light(at, look, power, wide)
        o.data.shape, o.data.size_y = "RECTANGLE", tall


def corners():
    s = bpy.context.scene
    bpy.context.view_layer.update()
    at = []
    for x, z in ((-1, 1), (1, 1), (1, -1), (-1, -1)):
        p = world_to_camera_view(s, s.camera, Vector((x * W / 2, -THICK / 2 - .0065, z * H / 2)))
        at.append([round(p.x * s.render.resolution_x, 2), round((1 - p.y) * s.render.resolution_y, 2)])
    return at


def camera(size=60):
    """The lens in the top of the screen, drawn four times as large and made smaller."""
    n = size * 4
    y, x = np.mgrid[0:n, 0:n] / (n / 2) - 1 + 1 / n
    r = np.hypot(x, y)
    c = np.zeros((n, n, 3))
    c[:] = (4, 5, 6)
    ring = np.exp(-((r - .8) / .05) ** 2)[..., None] * (.5 + .5 * np.clip(-(x + y), -1, 1))[..., None]
    c += ring * np.array([52, 58, 66])
    glass = np.clip(1 - r / .56, 0, 1)[..., None] ** .6
    c += glass * np.array([16, 30, 62])
    c += np.exp(-(((x - .12) ** 2 + (y - .16) ** 2) / .035))[..., None] * np.array([44, 28, 96])
    c += np.exp(-(((x + .2) ** 2 + (y + .22) ** 2) / .012))[..., None] * np.array([170, 200, 235])
    a = np.clip((1 - r) * n / 2, 0, 1) * 255
    return Image.fromarray(np.dstack([np.clip(c, 0, 255), a]).astype(np.uint8), "RGBA").resize((size, size), Image.LANCZOS)


def glare(w=1170, h=2532):
    """Light that falls over the glass from the top right: two soft bands, hardly there."""
    y, x = np.mgrid[0:h // 3, 0:w // 3] * 3.0
    d = (x - w) * .82 + y * .57 + 420  # across the bands
    soft = lambda v, k: 1 / (1 + np.exp(-v / k))
    band = soft(d + 420, 7) * soft(250 - d, 7) * .075 + soft(d - 330, 5) * soft(430 - d, 5) * .05
    band = band * np.clip(1.1 - y / (h * .62), 0, 1)
    a = Image.fromarray((band * 255 * 16).clip(0, 4095).astype(np.float32)).resize((w, h), Image.BICUBIC)
    a = np.asarray(a) / 16 + np.random.default_rng(3).uniform(-.5, .5, (h, w))  # no steps in the faint light
    return Image.fromarray(np.dstack([np.full((h, w, 3), 255, np.uint8), a.clip(0, 255).round().astype(np.uint8)]), "RGBA")


def main(out, names):
    os.makedirs(out, exist_ok=True)
    camera().save(f"{out}/camera.png")
    glare().save(f"{out}/glare.png")
    studio.empty_scene()
    w, h = 1170 + 2 * PAD, 2532 + 2 * PAD
    studio.studio(w, h, samples=48, far=20, up=0)
    build()
    shine()
    s, where = bpy.context.scene, {}
    c = s.camera
    c.data.type, c.data.ortho_scale = "ORTHO", h / SCALE
    where["phone-front.png"] = corners()
    if "front" in names:
        studio.shoot(f"{out}/phone-front.png")
    turn = math.radians(25)
    c.data.type, c.data.lens, c.data.clip_end = "PERSP", 105, 200
    c.location = (30 * math.sin(turn), -30 * math.cos(turn), 1.2)
    studio.aim(c, (0, 0, 0))
    s.render.resolution_x, s.render.resolution_y = 1500, 2700
    where["phone-turned.png"] = corners()
    json.dump({"screen": [1170, 2532], "radius": 138, "camera": {"middle": [585, 75], "size": 60}, "corners, clockwise from top left": where}, open(f"{out}/phone.json", "w"), indent=2)
    if "turned" in names:
        shine(35)
        studio.shoot(f"{out}/phone-turned.png")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:] or ["front", "turned"])
