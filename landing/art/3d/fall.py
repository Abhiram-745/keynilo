"""The scam on its hook, in clay: how it hangs, how it tumbles into the pond, and how it bobs up once more.
   Try-out: python fall.py out.png take [width]. Everything: python fall.py folder/ all [width] [samples]; then art/hero.py folder/ fall
   Places are in hundredths of a pixel of img/clay/hook.webp (484 to 734); it turns round the middle of the bubble. main.js turns the words with the same angles (spin)."""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from mathutils import Matrix
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from dough import clay, srgb
from people import arc, ball, cut, melt, rod, shape, taper

out, asked = sys.argv[1:3]; W, S = (int(sys.argv[i]) if len(sys.argv) > i else d for i, d in ((3, 600), (4, 16)))
for o in list(bpy.data.objects): bpy.data.objects.remove(o)
scene = bpy.context.scene; scene.render.engine = 'CYCLES'; scene.cycles.samples, scene.cycles.use_denoising, scene.render.film_transparent = S, True, True; scene.view_settings.view_transform = 'Standard'; scene.render.image_settings.color_mode = 'RGBA'
world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True; world.node_tree.nodes['Background'].inputs[0].default_value = (.95, .97, 1, 1); world.node_tree.nodes['Background'].inputs[1].default_value = .66
light = bpy.data.lights.new('s', 'SUN'); light.energy, light.angle, light.color = 2.75, radians(8), (1, .955, .87); o = bpy.data.objects.new('s', light); o.rotation_euler = [radians(a) for a in (48, 8, 36)]; scene.collection.objects.link(o)
SIDE = 9.9                                                # the picture is square, this wide, with the middle of the bubble in its middle
cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); eye.location, eye.rotation_euler = (0, -30, 0), (pi / 2, 0, 0); cam.sensor_width, cam.lens = 36, 36 * 30 / SIDE; scene.collection.objects.link(eye); scene.camera = eye
scene.render.resolution_x = scene.render.resolution_y = W

at = lambda u, v, y=0: ((u - 242) / 100, y, (490 - v) / 100)
c, s = cos(radians(9)), sin(radians(9))
def bubble(p):
    """A thick cake of dough with round corners, a tail, and a hole for the hook."""
    x, z = p[..., 0] * c + p[..., 2] * s, -p[..., 0] * s + p[..., 2] * c - .1
    q = np.stack([np.abs(x) - 2.24 + .85, np.abs(z) - 1.7 + .85], -1); d = np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - .85
    a, b = np.array((-.62, -1.25)), np.array((-1.36, -2.24)); v = b - a; w = np.stack([x, z], -1) - a; t = np.clip(w @ v / (v @ v), 0, 1); e = np.linalg.norm(w - t[..., None] * v, axis=-1) - (.62 - .45 * t); h = np.maximum(.35 - np.abs(d - e), 0) / .35; d = np.minimum(d, e) - h * h * .35 / 4
    k = np.stack([d + .3, np.abs(p[..., 1]) - .44 + .3], -1); return np.linalg.norm(np.maximum(k, 0), axis=-1) + np.minimum(k.max(-1), 0) - .3
bubble.box = (np.array((-2.7, -.6, -2.7)), np.array((2.7, .6, 2.2)))
hole = rod([at(229, 356, -1), at(229, 356, 1)], [.17, .17])
steel = clay('#8b9096', .5, .4); p = steel.node_tree.nodes['Principled BSDF']; p.inputs['Metallic'].default_value, p.inputs['Roughness'].default_value = .55, .36
hook = arc([at(246, 118), at(262, 185, .2), at(277, 250, .55), at(272, 312, .74), at(251, 350, .5), at(230, 357, 0), at(204, 349, -.5), at(180, 318, -.66), at(168, 270, -.62), at(171, 212, -.5)], 40)
green = clay('#1f6a45', .8, .3); pieces = [
    (shape(cut(bubble, hole, k=.16), clay('#d93f38', .8, 1.3), .035, .075, .8, 7), 0),
    (shape(melt(.05, rod(hook, np.r_[np.full(30, .105), np.linspace(.105, .025, 10)]), rod([at(171, 262, -.6), at(191, 286, -.64)], [.07, .02]), rod([(*(np.array(at(243, 97)) + (.235 * cos(a), 0, .235 * sin(a))),) for a in np.linspace(0, 2 * pi, 30)], .085)), steel, .022, .004, .3, 2), 0),
    (shape(melt(.02, *[rod([at(243 + 13 * cos(a), 69 + 5 * k + 2 * sin(a), -.12 * sin(a)) for a in np.linspace(0, 2 * pi, 20)], .055) for k in (0, 1.6)], rod(arc([at(243, 78, .05), at(242, 60, 0), at(241, 38), at(241, 20), at(240, -2)], 12), .042), rod(arc([at(243, 68, -.1), at(250, 52, -.1), at(257, 41, -.08)], 6), .045), rod(arc([at(236, 74, -.1), at(233, 90, -.16), at(243, 98, -.12)], 6), .05)), green, .014, .003, .15, 3), 0)]
things = [bpy.data.objects.new('p', me) for me, _ in pieces]; [scene.collection.objects.link(o) for o in things]

FALL = 20                                                 # takes 0 to 19 fall, 20 to 25 float, 26 and 27 are two more pictures of how it hangs
def spin(i):
    """Over backwards once and a fifth, a little sideways and round. Degrees: about the view, over, about its height."""
    if i < FALL: p = i / (FALL - 1); return -16 * p, -438 * p ** 1.12, 26 * sin(pi * p)
    if i < 26: k = i - FALL; return (24, 13, 2, -7, -1, 8)[k], (-28, -22, -18, -20, -26, -32)[k], (10, 4, -4, -8, -4, 2)[k]
    return (.7, 0, 0) if i == 26 else (-.6, 0, 1.2)
def picture(i, path):
    a, b, d = (radians(v) for v in spin(i)); m = Matrix.Rotation(a, 4, 'Y') @ Matrix.Rotation(b, 4, 'X') @ Matrix.Rotation(d, 4, 'Z')
    if i > 25: m = Matrix.Translation((0, 0, 4.9)) @ m @ Matrix.Translation((0, 0, -4.9))   # it hangs from the line
    for o in things: o.matrix_world = m
    scene.render.filepath = path; bpy.ops.render.render(write_still=True)
if asked == 'all':
    for i in range(26): picture(i, f'{out}fall-{i}.png')
    scene.render.resolution_x = scene.render.resolution_y = 1400
    for k, i in enumerate((0, 26, 27)): picture(i, f'{out}hangs-{k + 1}.png')
else: picture(int(asked), out)
