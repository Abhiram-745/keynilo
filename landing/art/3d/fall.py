"""The scam on its hook, in clay: how it hangs, and how it tumbles into the pond (from there on it is in hero.py's film of the pond).
   Try-out: python fall.py out.png take words [width]. Everything: python fall.py folder/ all words [width] [samples], for the words 0 to 3; then art/hero.py folder/ fall"""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from mathutils import Matrix
sys.path.insert(0, __file__.rsplit('/', 1)[0])
import scam

out, asked, words = sys.argv[1:4]; W, S = (int(sys.argv[i]) if len(sys.argv) > i else d for i, d in ((4, 600), (5, 16)))
for o in list(bpy.data.objects): bpy.data.objects.remove(o)
scene = bpy.context.scene; scene.render.engine = 'CYCLES'; scene.cycles.samples, scene.cycles.use_denoising, scene.render.film_transparent = S, True, True; scene.view_settings.view_transform = 'Standard'; scene.render.image_settings.color_mode = 'RGBA'
world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True; world.node_tree.nodes['Background'].inputs[0].default_value = (.95, .97, 1, 1); world.node_tree.nodes['Background'].inputs[1].default_value = .66
light = bpy.data.lights.new('s', 'SUN'); light.energy, light.angle, light.color = 2.75, radians(8), (1, .955, .87); o = bpy.data.objects.new('s', light); o.rotation_euler = [radians(a) for a in (48, 8, 36)]; scene.collection.objects.link(o)
SIDE = 9.9                                                # the picture is square, this wide, with the middle of the bubble in its middle
cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); eye.location, eye.rotation_euler = (0, -30, 0), (pi / 2, 0, 0); cam.sensor_width, cam.lens = 36, 36 * 30 / SIDE; scene.collection.objects.link(eye); scene.camera = eye
scene.render.resolution_x = scene.render.resolution_y = W

scene.render.use_persistent_data = True
things = scam.build(int(words))

FALL = 20                                                 # takes 0 to 19 fall, 26 and 27 are two more pictures of how it hangs
def spin(i):
    """Over backwards until the heavy hook is below, a little sideways and round. Degrees: about the view, over, about its height."""
    if i < FALL: p = i / (FALL - 1); return -24 * p, -208 * p ** 1.12, 22 * sin(pi * p)
    return (.7, 0, 0) if i == 26 else (-.6, 0, 1.2)
def picture(i, path):
    a, b, d = (radians(v) for v in spin(i)); m = Matrix.Rotation(a, 4, 'Y') @ Matrix.Rotation(b, 4, 'X') @ Matrix.Rotation(d, 4, 'Z')
    if i >= FALL: m = Matrix.Translation((0, 0, 4.9)) @ m @ Matrix.Translation((0, 0, -4.9))   # it hangs from the line
    for o in things: o.matrix_world = m
    scene.render.filepath = path; bpy.ops.render.render(write_still=True)
if asked == 'all':
    for i in range(FALL): picture(i, f'{out}fall{words}-{i}.png')
    scene.render.resolution_x = scene.render.resolution_y = 1400
    for k, i in enumerate((0, 26, 27)): picture(i, f'{out}hangs{words}-{k + 1}.png')
else: picture(int(asked), out)
