"""The valley at the end of every page, modelled in Blender: hills, trees, a phone with a slide, a bucket and a pit full of round speech bubbles.
   One unit of the picture (k in site.js) is 1/1248 of its width. Python with bpy, shapely and svgpathtools: python valley.py out.png [width] [samples] [height in k], and with --parts all pieces art/foot.py needs"""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from scipy.interpolate import CubicSpline
from scipy.spatial import cKDTree
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from dough import clay, pressed, srgb

out = sys.argv[1]
plain = [a for a in sys.argv if not a.startswith('--')]
W, SAMPLES, TALL = (int(plain[i]) if len(plain) > i else d for i, d in ((2, 624), (3, 24), (4, 1000)))
rng = np.random.default_rng(3)
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = 'CYCLES'
scene.cycles.samples, scene.cycles.use_denoising = SAMPLES, True
scene.cycles.max_bounces = 5
scene.render.film_transparent = True
scene.view_settings.view_transform = 'Standard'
scene.render.image_settings.color_mode = 'RGBA'
world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True
world.node_tree.nodes['Background'].inputs[0].default_value = (.93, .97, 1, 1)
world.node_tree.nodes['Background'].inputs[1].default_value = .62

HIGH, FOCUS, HORIZON = 8, 1387, 300
cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); eye.location = (0, 0, HIGH); eye.rotation_euler = (pi / 2, 0, 0)
scene.collection.objects.link(eye); scene.camera = eye
scene.render.resolution_x, scene.render.resolution_y = W, round(W * TALL / 1248)
cam.sensor_fit = 'HORIZONTAL'; cam.sensor_width, cam.lens = 36, 36 * FOCUS / 1248
cam.shift_y = -(TALL / 2 - HORIZON) / 1248
cam.clip_end = 400
def sun(rot, power, angle, colour):
    light = bpy.data.lights.new('sun', 'SUN'); light.energy = power; light.angle = radians(angle); light.color = colour
    o = bpy.data.objects.new('sun', light); o.rotation_euler = [radians(a) for a in rot]; scene.collection.objects.link(o)
sun((46, 10, 38), 2.7, 7, (1, .96, .88))

def speckled(dark, light, lo, hi, grain):
    """Velvet: light grains on whatever looks up, fewer and fewer towards the steep sides."""
    m = bpy.data.materials.new('grass'); m.use_nodes = True
    n, l = m.node_tree.nodes, m.node_tree.links; p = n['Principled BSDF']; p.inputs['Roughness'].default_value = .9
    geo, split = n.new('ShaderNodeNewGeometry'), n.new('ShaderNodeSeparateXYZ'); l.new(geo.outputs['Normal'], split.inputs[0])
    up = n.new('ShaderNodeMapRange'); up.interpolation_type = 'SMOOTHSTEP'; l.new(split.outputs['Z'], up.inputs[0])
    for i, value in zip((1, 2, 3, 4), (lo, hi, .27, .645)): up.inputs[i].default_value = value
    tex = n.new('ShaderNodeTexNoise'); tex.inputs['Scale'].default_value = grain; tex.inputs['Detail'].default_value = 3; tex.inputs['Roughness'].default_value = .75; l.new(geo.outputs['Position'], tex.inputs['Vector'])
    less = n.new('ShaderNodeMath'); less.operation = 'SUBTRACT'; l.new(up.outputs[0], less.inputs[0]); l.new(tex.outputs['Fac'], less.inputs[1])
    edge = n.new('ShaderNodeMapRange'); l.new(less.outputs[0], edge.inputs[0]); edge.inputs[1].default_value, edge.inputs[2].default_value = -.05, .05
    mix = n.new('ShaderNodeMix'); mix.data_type = 'RGBA'; l.new(edge.outputs[0], mix.inputs['Factor']); mix.inputs[6].default_value = srgb(dark)
    fleck = n.new('ShaderNodeTexNoise'); fleck.inputs['Scale'].default_value = grain * 1.3; fleck.inputs['Detail'].default_value = 2; l.new(geo.outputs['Position'], fleck.inputs['Vector'])
    dots = n.new('ShaderNodeMapRange'); l.new(fleck.outputs['Fac'], dots.inputs[0])
    for i, value in zip((1, 2, 3, 4), (.42, .56, .62, 0)): dots.inputs[i].default_value = value
    top = n.new('ShaderNodeMix'); top.data_type = 'RGBA'; l.new(dots.outputs[0], top.inputs['Factor']); top.inputs[6].default_value, top.inputs[7].default_value = srgb(light), srgb('#3f9563'); l.new(top.outputs[2], mix.inputs[7])
    far = n.new('ShaderNodeMapRange'); place = n.new('ShaderNodeSeparateXYZ'); l.new(geo.outputs['Position'], place.inputs[0]); l.new(place.outputs['Y'], far.inputs[0])
    for i, value in zip((1, 2, 3, 4), (58, 84, 0, .5)): far.inputs[i].default_value = value
    air = n.new('ShaderNodeMix'); air.data_type = 'RGBA'; l.new(far.outputs[0], air.inputs['Factor']); l.new(mix.outputs[2], air.inputs[6]); air.inputs[7].default_value = srgb('#6fb7a2')
    l.new(air.outputs[2], p.inputs['Base Color'])
    return m

def mesh(name, points, faces, material, smooth=True):
    me = bpy.data.meshes.new(name); me.from_pydata([tuple(map(float, p)) for p in points], [], [tuple(map(int, f)) for f in faces]); me.update()
    if smooth: me.shade_smooth()
    me.materials.append(material); return me
def put(me, where=(0, 0, 0), turn=(0, 0, 0), size=1, round_=0):
    o = bpy.data.objects.new(me.name, me); o.location, o.rotation_euler = where, turn; o.scale = (size,) * 3 if np.isscalar(size) else size
    scene.collection.objects.link(o)
    if round_: m = o.modifiers.new('s', 'SUBSURF'); m.levels = m.render_levels = round_
    return o
def grid_faces(rows, cols, loop=False):
    a = np.arange(rows * cols).reshape(rows, cols)
    b = np.roll(a, -1, 1) if loop else a[:, 1:]; a = a if loop else a[:, :-1]
    return np.stack([a[:-1], b[:-1], b[1:], a[1:]], -1).reshape(-1, 4)
def lathe(profile, material, steps=48, wobble=0, seed=0):
    """Turned round an upright axis: (radius, height), from the bottom up."""
    a = np.linspace(0, 2 * pi, steps, endpoint=False); r, z = np.array(profile, float).T
    t = np.linspace(0, 1, len(r)); fine = np.linspace(0, 1, 60); r, z = np.interp(fine, t, r), np.interp(fine, t, z)
    if wobble:
        q = np.random.default_rng(seed).uniform(0, 6.3, 4)
        w = 1 + wobble * (np.sin(2 * a[None] + z[:, None] * 2.1 + q[0]) + .7 * np.sin(3 * a[None] - z[:, None] * 3.3 + q[1]))
    else: w = 1
    R = r[:, None] * w * np.ones((1, steps))
    return mesh('lathe', np.stack([R * np.cos(a), R * np.sin(a), np.repeat(z[:, None], steps, 1)], -1).reshape(-1, 3), grid_faces(60, steps, True), material)

# ---- The ground: one height for every place, with the pit cut into it ----
step = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))
hill = lambda x, y, h, cx, cy, rx, ry: h * np.exp(-(((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2))
def land(x, y):
    ridge = 56 + 1.5 * np.sin(x / 13 + .6); rise = 1.25 + 1.25 * step(46, ridge, y) + .25 * np.sin(x / 9 + 1) * step(44, 54, y)
    near = np.where(y < ridge, rise, rise - .05 * (y - ridge) ** 1.6)                              # the meadow round the pit, and its edge
    side = lambda y, crest, front, back: np.where(y < crest, np.exp(-np.abs((y - crest) / front) ** 2.4), np.exp(-((y - crest) / back) ** 2))
    left = 8.3 * np.exp(-np.abs((x + 33) / 24) ** 2.6) * side(y, 74, 11.5, 12) + 5.0 * np.exp(-((x + 7) / 9) ** 2) * side(y, 84, 12, 12)
    right = 10.0 * np.exp(-np.abs((x - 29) / 14) ** 2.2) * side(y, 74, 11.5, 12) + 3.2 * np.exp(-((x - 13) / 6) ** 2) * side(y, 72, 9, 10) + 5.5 * np.exp(-((x - 48) / 14) ** 2) * side(y, 74, 12, 12)
    return np.maximum(near, left + right - 1.2)
def lip(x, y):
    """Smaller than nothing inside the pit."""
    return (np.abs((x - 1) / np.where(x > 1, 20, 14.5)) ** 2.2 + np.abs((y - 6) / 41) ** 2.2) ** (1 / 2.2) - 1
def ground(x, y):
    d = lip(x, y) * 22; deep = step(-1.5, .2, d)
    return land(x, y) * deep - 1.9 * (1 - deep)
ys = np.concatenate([np.arange(2, 24, .3), np.arange(24, 60, .1), np.arange(60, 90, .16), np.arange(90, 120, 1)])
xs = np.concatenate([np.arange(-70, -42, .5), np.arange(-42, 42, .1), np.arange(42, 70.1, .5)])
X, Y = np.meshgrid(xs, ys)
me = mesh('land', np.stack([X, Y, ground(X, Y)], -1).reshape(-1, 3), grid_faces(len(ys), len(xs)), speckled('#068a60', '#9ac983', .80, 1.0, 11))
put(me)

# ---- The rolled edge of the pit ----
def roll(line, fat, material, *press):
    """A sausage of clay along a line, with round ends."""
    t = np.gradient(line, axis=0); t /= np.linalg.norm(t, axis=1)[:, None]; u = np.cross(t, (0, 0, 1)); u /= np.linalg.norm(u, axis=1)[:, None]; w = np.cross(u, t); b = np.linspace(0, 2 * pi, 20, endpoint=False); n = len(line)
    fat = np.ones(n) * fat; fat[[0, -1]] *= .4; fat[[1, -2]] *= .8
    points = line[:, None] + fat[:, None, None] * (np.cos(b)[None, :, None] * u[:, None] + np.sin(b)[None, :, None] * w[:, None])
    return pressed(mesh('roll', points.reshape(-1, 3), [tuple(f) for f in grid_faces(n, 20, True)] + [tuple(range(20))[::-1], tuple(range((n - 1) * 20, n * 20))], material), *press)
a = np.linspace(-.12, pi + .12, 260); bend = lambda v: np.sign(v) * np.abs(v) ** (2 / 2.2)
edge = np.stack([1 + bend(np.cos(a)) * np.where(np.cos(a) > 0, 20, 14.5) * 1.018, 6 + bend(np.sin(a)) * 41 * 1.018], 1)
put(roll(np.c_[edge, land(edge[:, 0], edge[:, 1]) + .08], .62, clay('#14926a', .6, 1.6), .07, 1.0, .09, 20))

# ---- Clouds, a path and daisies ----
def heap(blobs, material, *press):
    points, faces, n = [], [], 0
    for x, y, z, r in blobs:
        u = np.linspace(0, 2 * pi, 32, endpoint=False); v = np.linspace(-pi / 2 + .02, pi / 2 - .02, 20)
        q = np.stack([np.cos(v)[:, None] * np.cos(u), np.cos(v)[:, None] * np.sin(u), np.sin(v)[:, None] * np.ones(32)], -1).reshape(-1, 3) * r + (x, y, z)
        points.append(q); faces += [tuple(int(i) + n for i in f) for f in grid_faces(20, 32, True)] + [tuple(range(n, n + 32))[::-1], tuple(range(n + 19 * 32, n + 20 * 32))]; n += len(q)
    return pressed(mesh('heap', np.concatenate(points), faces, material), *press)
white = clay('#fffdf7', .5, 1.4)
puffs = [heap(b, white, .09, .9, .09, i) for i, b in enumerate(([(-2.2, 0, 0, 1.0), (-.9, .1, .55, 1.35), (.8, 0, .4, 1.5), (2.2, 0, -.05, 1.0), (0, -.2, -.35, 1.0)], [(-1.5, 0, 0, .85), (0, 0, .45, 1.25), (1.4, 0, .02, .95)]))]
for u_, v_, size, kind in ((66, 168, 1.1, 0), (1168, 150, 1.25, 0), (1016, 196, .8, 1)):
    put(puffs[kind], ((u_ - 624) / FOCUS * 70, 70, HIGH + (HORIZON - v_) / FOCUS * 70), (0, 0, 0), size)
def on_land(points):
    """A smooth line through places given as (k across, distance)."""
    q = np.array([((u - 624) / FOCUS * y, y) for u, y in points]); f = CubicSpline(np.arange(len(q)), q)(np.linspace(0, len(q) - 1, 90)); return f
walk = on_land([(668, 57.4), (735, 55), (800, 53.6), (862, 51.6), (884, 49.6)]); t = np.gradient(walk, axis=0); t /= np.linalg.norm(t, axis=1)[:, None]; across_ = np.stack([-t[:, 1], t[:, 0]], 1)
lines = np.linspace(-1, 1, 13); strip = walk[:, None] + across_[:, None] * lines[None, :, None] * (.62 + .07 * np.sin(np.arange(90) / 5))[:, None, None]
put(mesh('path', np.dstack([strip, ground(strip[..., 0], strip[..., 1]) + .16 * (1 - np.abs(lines) ** 4) - .05]).reshape(-1, 3), grid_faces(90, 13), clay('#f0cf8e', .9, .8)))
petals = heap([(cos(a) * .62, sin(a) * .62, 0, .34) for a in np.linspace(0, 2 * pi, 7, endpoint=False)], white, .02, .5, .05, 3); heart_ = heap([(0, 0, .12, .36)], clay('#ffc21f', .5), .02, .4, .04, 4)
for u_, y, size in ((38, 46, .3), (70, 41, .3), (168, 40.5, .32), (300, 47.6, .26), (560, 52, .24), (596, 49.6, .27), (760, 49.4, .27), (985, 46.5, .3), (1040, 44, .3), (1150, 44.6, .32), (1206, 47, .3), (1186, 40.5, .32)):
    x = (u_ - 624) / FOCUS * y; at = (x, y, float(ground(x, y)) + size * .75); turn = (rng.uniform(.75, 1.05), 0, rng.uniform(-.4, .4)); put(petals, at, turn, (size, size, size * .62)); put(heart_, at, turn, size)

# ---- Trees ----
cone = [(0, .42), (.8, .43), (1.0, .56), (1.03, .8), (.96, 1.5), (.82, 2.4), (.66, 3.3), (.5, 4.1), (.36, 4.55), (.2, 4.78), (0, 4.86)]
tiers = [(0, .42), (.8, .43), (1.04, .55), (1.04, .75), (.86, 1.3), (.6, 1.78), (.56, 1.86), (.8, 1.9), (.92, 2.05), (.88, 2.3), (.7, 2.8), (.5, 3.16), (.48, 3.24), (.66, 3.28), (.74, 3.42), (.68, 3.75), (.5, 4.3), (.3, 4.68), (0, 4.82)]
greens = [clay(c, 1, 1.5) for c in ('#2f7a60', '#287058', '#4fa58f', '#5bb09b')]
stem = [lathe([(.25, -.8), (.21, .3), (.23, .6)], g) for g in greens]
shapes = [[[pressed(lathe(p, g, wobble=.03, seed=i * 9 + j), .06, .75, .05, i * 9 + j) for j in range(3)] for g in greens] for i, p in enumerate((cone, tiers))]
def tree(u, y, size, kind):
    x = (u - 624) / FOCUS * y; at = (x, y, float(ground(x, y)) - .05); turn = (rng.normal(0, .02), rng.normal(0, .025), rng.uniform(0, 6)); shade = rng.integers(2) + (2 if y > 58 else 0)
    wide = size * rng.uniform(1.0, 1.18); put(stem[shade], at, turn, size); put(shapes[kind][shade][rng.integers(3)], at, turn, (wide, wide, size))
for t in [(104, 44, .84, 0), (30, 62, .75, 0), (146, 62, .85, 1), (60, 75, .62, 0), (82, 76, .84, 1), (106, 75, .66, 0), (372, 70, .5, 0), (408, 61, .74, 0), (430, 60, .8, 1), (455, 60, .64, 1), (452, 78, .62, 1), (472, 79, .5, 0), (490, 78, .62, 1),
          (838, 60, .92, 0), (862, 61, .72, 1), (960, 59, 1.32, 1), (996, 58, .98, 1), (1066, 48, .9, 0), (1090, 60, 1.25, 0), (1126, 49, 1.25, 0), (1214, 60, .86, 1), (1022, 74, .66, 1), (1042, 75, .7, 0), (1061, 74, .5, 1), (1160, 74, .46, 0)]: tree(*t)

marks = {'land': set(scene.objects)}; before = set(scene.objects)

# ---- The phone ----
def by_hand(ring, much):
    """The outline of a shape cut by hand: never quite straight."""
    p = np.array(ring.segmentize(.12).coords)[:-1]; g = np.random.default_rng(len(p))
    for _ in range(4):
        k, f = g.normal(size=2) * 1.5, g.uniform(0, 6, 2); p = p + much * np.stack([np.sin(p @ k + f[0]), np.sin(p @ k + f[1])], 1)
    return p
def slab(w, h, deep, corner, soft, material, inside=None):
    """A rounded board, standing up, its face towards us."""
    from shapely.geometry import box
    shape = box(-w / 2, 0, w / 2, h).buffer(-corner).buffer(corner - soft, 24)
    if inside is not None: shape = shape.difference(inside.buffer(soft, 24))
    curve = bpy.data.curves.new('slab', 'CURVE'); curve.dimensions, curve.fill_mode = '2D', 'BOTH'
    curve.extrude, curve.bevel_depth, curve.bevel_resolution = max(.001, deep / 2 - soft), soft, 6
    for ring in [shape.exterior, *shape.interiors]:
        p = by_hand(ring, .006); line = curve.splines.new('POLY'); line.points.add(len(p) - 1); line.use_cyclic_u = True
        for q, (x, z) in zip(line.points, p): q.co = (x, z, 0, 1)
    curve.materials.append(material); return curve
from shapely.geometry import LineString, Point, Polygon, box
from shapely import affinity
def bubble(w, h, tail, corner=.42):
    return box(-w / 2, 0, w / 2, h).buffer(-corner).buffer(corner, 16).union(Polygon([(tail * w * .26 - .3, .15), (tail * w * .26 + .3, .15), (tail * w * .34, -.5)])).buffer(-.09).buffer(.22).buffer(-.13)
def plate(shape, deep, soft, material):
    curve = bpy.data.curves.new('b', 'CURVE'); curve.dimensions, curve.fill_mode = '2D', 'BOTH'
    curve.extrude, curve.bevel_depth, curve.bevel_resolution = deep / 2 - soft, soft, 6
    p = by_hand(shape.buffer(-soft, 16).exterior, .014); line = curve.splines.new('POLY'); line.points.add(len(p) - 1); line.use_cyclic_u = True
    for q, (x, z) in zip(line.points, p): q.co = (x, z, 0, 1)
    curve.materials.append(material); return curve
from mathutils import Euler, Matrix
frame, glass, cream, ink = clay('#23694e', .5, 1.4), clay('#cbe58f', .5, 1.6), clay('#f8ecd6', .5, 1), clay('#0a2419', 0)
px, py = -13.75, 52; pz = float(land(px, py)) - .5
stand = Matrix.Translation((px, py, pz)) @ Matrix.Rotation(radians(-4.5), 4, 'Y') @ Matrix.Rotation(radians(43), 4, 'Z') @ Matrix.Rotation(radians(90 - 5), 4, 'X')
def on_phone(thing, x, z, forward, spin=0): # a place on the phone's face
    o = bpy.data.objects.new('p', thing); o.matrix_world = stand @ Matrix.Translation((x, z, forward)) @ Matrix.Rotation(spin, 4, 'Y'); scene.collection.objects.link(o); return o
hole = affinity.translate(Point(0, 0).buffer(1.36, 48), .1, 4.5)
opening = box(-2.42, .27, 2.42, 10.19).buffer(-.76).buffer(.76, 24).difference(box(-1.25, 9.6, 1.25, 10.5)).buffer(-.17).buffer(.34, 16).buffer(-.17)      # the notch hangs from the bezel
on_phone(pressed(slab(5.5, 10.6, .84, 1.06, .3, frame, hole.buffer(.12)), .03, 1.0, .055, 1), 0, 0, 0)
on_phone(pressed(slab(5.36, 10.46, .3, 1.0, .1, frame, opening), .014, 1.0, .04, 1), 0, .07, .43)
on_phone(pressed(slab(5.1, 10.2, .5, .9, .08, glass, affinity.translate(hole, 0, -.2)), .03, 1.3, .055, 2), 0, .2, .25)
on_phone(slab(4.6, 4.6, .1, 1.6, .02, ink), .1, 2.3, -.3)
on_phone(plate(box(-.45, -.055, .45, .055).buffer(.03, 8), .1, .04, ink), -.12, 9.96, .59); on_phone(plate(Point(0, 0).buffer(.12), .12, .05, ink), .76, 9.96, .59); on_phone(plate(Point(0, 0).buffer(.05), .12, .02, clay('#3d6f8f', 0)), .76, 9.96, .62)
for z, tall in ((8.75, .55), (7.45, 1.05), (6.1, 1.05)):                                                                                               # the buttons on its left side
    on_phone(plate(box(-.17, .02, .17, tall - .02).buffer(-.15).buffer(.15, 12), .1, .03, ink), -2.71, z, -.02, -pi / 2)
    on_phone(pressed(plate(box(-.14, .06, .14, tall - .06).buffer(-.13).buffer(.13, 12), .4, .1, frame), .01, .5, .025, 3), -2.74, z, -.02, -pi / 2)
on_phone(pressed(plate(bubble(3.1, 1.35, -1), .55, .2, cream), .03, .7, .04, 4), -.4, 7.7, .68)
on_phone(pressed(plate(bubble(2.9, 1.25, 1), .55, .2, cream), .03, .7, .04, 5), .6, 6.15, .68)

# ---- The slide: a gutter along a winding line ----
way = np.array([(-9.75, 41.0), (-9.3, 39.9), (-7.6, 39.25), (-5.3, 38.95), (-3.8, 38.2), (-3.5, 37.1), (-4.6, 36.25), (-6.8, 35.95), (-8.9, 35.55), (-9.9, 34.65), (-9.4, 33.65), (-7.8, 33.2), (-5.2, 32.85), (-3.0, 32.3), (-1.6, 31.5)])
way = np.c_[-14.0 + (way[:, 0] + 9.75) * 1.3, way[:, 1] + 11, np.interp(np.arange(15), [0, 1, 4, 7, 10, 13, 14], [6.5, 6.25, 5.35, 4.45, 3.55, 2.8, 2.72])]
s = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(way, axis=0), axis=1))]); line = CubicSpline(s, way)
q = np.linspace(0, s[-1], 220); P = line(q); T = line(q, 1); T /= np.linalg.norm(T, axis=1)[:, None]
side = np.cross(T, (0, 0, 1)); side /= np.linalg.norm(side, axis=1)[:, None]; up = np.cross(side, T)
wide, thick = .66, .12
a = np.linspace(-pi * 1.02, .02 * pi, 22); inner = np.stack([np.cos(a) * wide, np.sin(a) * wide * .82], 1); outer = np.stack([np.cos(a) * (wide + 2 * thick), np.sin(a) * (wide * .82 + 2 * thick)], 1)
cap = lambda c, start: np.stack([c[0] + thick * np.cos(np.linspace(start, start - pi, 8)[1:-1]), c[1] + thick * np.sin(np.linspace(start, start - pi, 8)[1:-1])], 1)
loop = np.concatenate([inner, cap((inner[-1] + outer[-1]) / 2, pi), outer[::-1], cap((inner[0] + outer[0]) / 2, pi)[::1]])
ring = P[:, None] + side[:, None] * loop[None, :, :1] + up[:, None] * loop[None, :, 1:]
F = [tuple(f) for f in grid_faces(len(q), len(loop), True)]; n = len(loop); F += [tuple(range(n))[::-1], tuple(range((len(q) - 1) * n, len(q) * n))]
yellow = clay('#ffc31f', .4, 2.2)
put(pressed(mesh('slide', ring.reshape(-1, 3), F, yellow), .03, .8, .05, 6))
post = clay('#ff9a2e', .6)
for i in (62, 88, 128, 158):
    x, y, z = P[i]; low = float(ground(x, y)) - .3
    if z - .9 > low: put(lathe([(.24, 0), (.2, z - .55 - low)], post), (x, y, low))

marks['phone'] = set(scene.objects) - before; before = set(scene.objects)

# ---- What lies in the pit: balls and many messages ----
def blob(material, segments=48, rings=28, lumps=0, seed=0):
    u = np.linspace(0, 2 * pi, segments, endpoint=False); v = np.linspace(-pi / 2, pi / 2, rings)
    p = np.stack([np.cos(v)[:, None] * np.cos(u), np.cos(v)[:, None] * np.sin(u), np.sin(v)[:, None] * np.ones(segments)], -1)
    g = np.random.default_rng(seed)
    for _ in range(5 if lumps else 0): p = p * (1 + lumps * np.sin(2.4 * (p @ g.normal(size=3)) + g.uniform(0, 6)))[..., None]
    return mesh('blob', p.reshape(-1, 3), grid_faces(rings, segments, True), material)
COLOURS = {'lime': '#8bd646', 'yellow': '#ffce2b', 'cyan': '#36c3ee', 'blue': '#3572f0', 'violet': '#a173f4', 'pink': '#ff80c6', 'cream': '#fff2dc', 'orange': '#ff9233', 'red': '#ee4f42'}
skin = {name: clay(code, .55, 1.1) for name, code in COLOURS.items()}
balls = {name: [blob(m, lumps=.03, seed=i) for i in range(4)] for name, m in skin.items()}
light, dark = clay('#f8eeda', .3), clay('#17452f', .3); dot = {m: blob(m) for m in (light, dark, skin['red'])}
def flat(shape, deep, soft, material): return plate(affinity.translate(shape, 0, 0), deep, soft, material)
heart = Polygon([(16 * sin(t) ** 3 / 30, (13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)) / 30) for t in np.linspace(0, 2 * pi, 60, endpoint=False)]).buffer(.05)
rod_ = lambda w: box(-w / 2, -.06, w / 2, .06).buffer(.075, 10)
signs = {m: {'heart': plate(heart, .24, .1, m), 'long': plate(rod_(1.3), .2, .09, m), 'short': plate(affinity.translate(rod_(.8), -.25, 0), .2, .09, m), 'mark': plate(Polygon([(-.3, -.07), (.3, -.12), (.3, .12), (-.3, .07)]).buffer(.06, 10), .26, .11, m)} for m in (light, dark)}
boards = {(name, way): pressed(plate(affinity.translate(bubble(2.2, 1.6, way, .62), 0, -.78), .7, .27, m), .055, .75, .055, 7 + way + 3 * i) for i, (name, m) in enumerate(skin.items()) for way in (-1, 1)}
def message(name, where, turn, size, kind='dots', way=-1):
    """A message: the board and what is pressed on it. Its face looks along -y until it is turned."""
    place = Matrix.LocRotScale(where, Euler(turn), (size,) * 3) @ Matrix.Rotation(pi / 2, 4, 'X'); ink_ = dark if name in ('cream', 'yellow', 'lime') else light
    def add(data, x=0, z=0, spin=0, r=None, out_=.33):
        o = bpy.data.objects.new('m', data); scene.collection.objects.link(o); o.matrix_world = place @ Matrix.LocRotScale((x, z, out_), Euler((0, 0, spin)), r and (r, r, r * .7))
    add(boards[name, way], out_=0)
    if kind == 'dots':
        for x in (-.55, 0, .55): add(dot[ink_], x, .02, r=.19, out_=.3)
    elif kind == 'heart': add(signs[light if name in ('pink', 'blue', 'violet') else dark if name != 'cream' else light]['heart'] if name != 'cream' else hearts, 0, 0)
    elif kind == 'lines': add(signs[ink_]['long'], 0, .24); add(signs[ink_]['short'], 0, -.2)
    else:
        add(tricks[kind])
        if kind == 'parcel': add(tape['across'], out_=.45); add(tape['down'], out_=.46)
        if kind == 'lock': add(dot[skin['red']], 0, -.16, r=.1, out_=.44)
arc_ = [(-.12 + .24 * cos(a), -.12 + .24 * sin(a)) for a in np.linspace(0, -pi, 20)]
tricks = {'hook': LineString([(.12, .46), (.12, -.12), *arc_, (-.36, .02)]).buffer(.078, 12).union(Point(.12, .52).buffer(.14)).union(Polygon([(-.54, -.02), (-.34, .26), (-.2, -.02)]).buffer(.03)),
          'pound': LineString([(.3, .3), (.2, .42), (.04, .46), (-.1, .38), (-.14, .22), (-.08, 0), (-.08, -.2), (-.2, -.42), (.32, -.42)]).buffer(.08, 12).union(LineString([(-.28, -.02), (.16, -.02)]).buffer(.07, 12)),
          'parcel': box(-.42, -.36, .42, .36).buffer(.08, 12), 'lock': box(-.32, -.44, .32, .08).buffer(.07, 12).union(LineString([(-.2, .1), *[(.2 * cos(a), .26 + .2 * sin(a)) for a in np.linspace(pi, 0, 16)], (.2, .1)]).buffer(.07, 12))}
tricks = {key: plate(shape.buffer(.02), .24, .06, light) for key, shape in tricks.items()}; tape = {'across': plate(box(-.5, -.075, .5, .075), .1, .03, skin['red']), 'down': plate(box(-.075, .02, .075, .46), .1, .03, skin['red'])}
hearts = plate(heart, .24, .1, skin['red'])
good = [c for c in COLOURS if c != 'red']
BALL, MESSAGE = .33, .47
n = 13500; near = 6.5
p = np.stack([rng.uniform(-20, 20, n), rng.uniform(near, 47, n), np.zeros(n)], 1)
p = p[(lip(p[:, 0], p[:, 1]) * 22 < -.95) & (np.abs(p[:, 0]) < p[:, 1] * .47 + 1.4)]
floor = lambda x, y: -.95 + 1.35 * np.clip(1 - ((x - 1) / 13) ** 2 - ((y - 30) / 17) ** 2, 0, 1)
is_message = rng.random(len(p)) < .2; r = np.where(is_message, MESSAGE, BALL)
p[:, 2] = floor(p[:, 0], p[:, 1]) + rng.uniform(0, 3.4, len(p)) + 1.2 * is_message
for i in range(260):
    p[:, 2] -= .035
    pairs = cKDTree(p).query_pairs(2 * MESSAGE, output_type='ndarray'); reach = (r[pairs[:, 0]] + r[pairs[:, 1]]) * .93
    d = p[pairs[:, 1]] - p[pairs[:, 0]]; L = np.linalg.norm(d, axis=1); on = L < reach; pairs, d, L, reach = pairs[on], d[on], L[on][:, None] + 1e-6, reach[on][:, None]
    push = d / L * (reach - L) * .42
    np.add.at(p, pairs[:, 0], -push); np.add.at(p, pairs[:, 1], push)
    p[:, 2] = np.maximum(p[:, 2], floor(p[:, 0], p[:, 1]))
    over = lip(p[:, 0], p[:, 1]) * 22 > -.85
    p[over, 0] = 1 + (p[over, 0] - 1) * .995; p[over, 1] = 6 + (p[over, 1] - 6) * .995
print('in the pit', len(p), 'messages', is_message.sum(), 'top', p[:, 2].max())
across, deep_ = (p[:, 0] - 1.75) * cos(radians(16)) - (p[:, 1] - 34) * sin(radians(16)), (p[:, 0] - 1.75) * sin(radians(16)) + (p[:, 1] - 34) * cos(radians(16))
clear = ~((np.abs(across) < 3.6) & (deep_ > -1.25) & (deep_ < .9)); p, is_message = p[clear], is_message[clear]   # nothing sticks through the K
neighbours = cKDTree(p).query_ball_point(p, 1.0); chosen = {}
for i, (x, y, z) in enumerate(p):
    used = [chosen.get(j) for j in neighbours[i]]; free = [c for c in good if c not in used] or good
    c = chosen[i] = free[rng.integers(len(free))]
    if is_message[i]: message(c, (x, y, z + .06), (rng.normal(-.75, .22), rng.normal(0, .3), rng.normal(0, .5)), .46, rng.choice(['dots', 'dots', 'lines', 'heart']), rng.choice([-1, 1]))
    else: put(balls[c][rng.integers(4)], (x, y, z), rng.uniform(0, 6, 3), BALL * rng.uniform(.96, 1.05))
# A few that rolled off
for u_, y, c in ((806, 49.4, 'orange'), (824, 48.6, 'blue'), (864, 50.4, 'yellow')):
    x = (u_ - 624) / FOCUS * y; put(balls[c][0], (x, y, float(ground(x, y)) + .5), (0, 1.2, 1), .55)
marks['pit'] = set(scene.objects) - before; before = set(scene.objects)

# ---- The bucket of scams ----
from mathutils import Vector
kept = set(scene.objects); by = 48.6; bx = (935 - 624) / FOCUS * by; bz = float(ground(bx, by)) - .06; tin = clay('#2f7ce0', .6, .8)
put(pressed(lathe([(0, 0), (.85, 0), (1.0, .06), (1.05, .2), (1.26, 1.9), (1.36, 1.94), (1.42, 2.05), (1.5, 2.5), (1.44, 2.62), (1.32, 2.62), (1.22, 2.45), (1.02, .5), (0, .45)], tin, 96), .05, .55, .035, 9), (bx, by, bz))
a = np.linspace(-.05, pi + .05, 60); arc = np.stack([np.cos(a) * 1.62, -.25 - np.sin(a) * 1.15, 2.28 - np.sin(a) * 1.35], 1); b = np.linspace(0, 2 * pi, 14, endpoint=False)
t = np.gradient(arc, axis=0); t /= np.linalg.norm(t, axis=1)[:, None]; u = np.cross(t, (0, .7, -.7)); u /= np.linalg.norm(u, axis=1)[:, None]; w = np.cross(t, u); fat = .1 + .035 * np.sin(np.linspace(0, pi, 60))[:, None, None]
rolled = mesh('handle', (arc[:, None] + fat * (np.cos(b)[None, :, None] * u[:, None] + np.sin(b)[None, :, None] * w[:, None])).reshape(-1, 3), [tuple(f) for f in grid_faces(60, 14, True)] + [tuple(range(14))[::-1], tuple(range(59 * 14, 60 * 14))], light)
put(pressed(rolled, .012, .3, .03, 10), (bx, by, bz))
for x in (-1.72, 1.72): put(dot[light], (bx + x, by - .25, bz + 2.3), (0, 0, 0), (.13, .19, .19))
for x, z, turn, tilt, way, forward, trick in ((.05, 4.02, -.06, -.1, -1, .5, 'hook'), (-.8, 3.3, -.24, -.14, -1, 0, 'parcel'), (.86, 3.28, .24, -.14, 1, .05, 'lock'), (.03, 2.86, .08, -.2, 1, -.75, 'pound')):
    message('red', (bx + x, by + forward, bz + z), (tilt, turn, 0), .6, trick, way)
turned = Matrix.Translation((bx, by, bz)) @ Matrix.Scale(1.35, 4) @ Matrix.Translation((-bx, -by, -bz))
bpy.context.view_layer.update()
for o in set(scene.objects) - kept: o.matrix_world = turned @ o.matrix_world
marks['bucket'] = set(scene.objects) - before; before = set(scene.objects)

# ---- The K ----
from svgpathtools import parse_path
path = parse_path(open(__file__.rsplit('/', 1)[0] + '/logo.path').read())
k = Polygon([(c.real - 50, 88 - c.imag) for c in (path.point(t) for t in np.linspace(0, 1, 700, endpoint=False))]).buffer(0)
k = affinity.scale(k, .066, .066, origin=(0, 0)).buffer(-.14).buffer(.14, 12).buffer(.18, 12).buffer(-.18, 12)
kx, ky = 1.75, 34
for shape, deep, soft, m, forward in ((k, .66, .24, clay('#a0e86a', .6, 1.8), .68), (k.buffer(.1), 1.6, .24, clay('#1c6b49', .6, 1.8), 0)):
    o = bpy.data.objects.new('K', pressed(plate(shape, deep, soft, m), .045, .9, .045, 12)); a = radians(-16); o.rotation_euler = (radians(90 - 5), 0, a)
    o.location = (kx + forward * sin(a), ky - forward * cos(a), .1); scene.collection.objects.link(o)
marks['k'] = set(scene.objects) - before

# ---- For pit.js, where messages fall as real bodies: python valley.py ../../img/footer/pit.bin --bodies ----
if '--bodies' in sys.argv:
    import gzip, json, struct
    bpy.context.view_layer.update(); deps = bpy.context.evaluated_depsgraph_get()
    def light(objects, faces, at=None, inks=None):
        """Some things as one mesh with few faces: places (three of 16 bits), ink (0 board, 1 what is pressed on it, 2 red), directions."""
        P_, N_, I_, F_, n = [], [], [], [], 0
        for i, o in enumerate(objects):
            full = bpy.data.meshes.new_from_object(o.evaluated_get(deps)); want = faces[i] if isinstance(faces, list) else faces
            t = bpy.data.objects.new('t', full); scene.collection.objects.link(t); m = t.modifiers.new('d', 'DECIMATE'); count = sum(len(p.vertices) - 2 for p in full.polygons); m.ratio = min(1, want / count); m.use_collapse_triangulate = True
            bpy.context.view_layer.update(); me = bpy.data.meshes.new_from_object(t.evaluated_get(bpy.context.evaluated_depsgraph_get())); bpy.data.objects.remove(t)
            me.transform((at or Matrix.Identity(4)).inverted() @ o.matrix_world); me.calc_loop_triangles(); me.shade_smooth()
            P_ += [tuple(v.co) for v in me.vertices]; N_ += [tuple(v.normal) for v in me.vertices]; I_ += [inks[i] if inks else 0] * len(me.vertices); F_ += [tuple(v + n for v in t.vertices) for t in me.loop_triangles]; n = len(P_)
        P_, N_ = np.array(P_), np.array(N_); size = float(np.abs(P_).max())
        v = np.zeros(n, [('p', '<i2', 3), ('i', '<i2'), ('n', 'i1', 4)]); v['p'] = np.round(P_ / size * 32767); v['i'] = I_; v['n'][:, :3] = np.round(N_ * 127); return v.tobytes(), np.array(F_, '<u2').tobytes(), n, len(F_) * 3, size
    pieces = {}
    for way_ in (-1, 1):
        for kind in ('dots', 'lines', 'heart') + (('hook', 'lock') if way_ < 0 else ('parcel', 'pound')):
            had = list(scene.objects); message('cream' if kind == 'heart' else 'red' if kind in tricks else 'lime', (0, 0, 40), (0, 0, 0), 1, kind, way_); bpy.context.view_layer.update(); new = [o for o in scene.objects if o not in had]
            place = Matrix.Translation((0, 0, 40)) @ Matrix.Rotation(pi / 2, 4, 'X')
            pieces[f'{kind}{way_}'] = light(new, [560] + [110 if kind == 'dots' else 90 if kind in ('lines', 'parcel') and i else 260 for i in range(len(new) - 1)], place, [0] + [2 if o.active_material == skin['red'] or (o.data.materials and o.data.materials[0] == skin['red']) else 1 for o in new[1:]])
            for o in new: bpy.data.objects.remove(o)
    slide_ = [o for o in marks['phone'] if o.name.startswith('slide')]; case = sorted((o for o in marks['phone'] if o not in slide_ and not o.name.startswith('lathe')), key=lambda o: -max(o.dimensions))[:3]
    pieces['slide'] = light(slide_, 2600); pieces['phone'] = light(case, [700, 500, 700])
    pieces['k'] = light(sorted(marks['k'], key=lambda o: o.name), [500, 500], Matrix.Translation((kx, ky, 0)))
    # How high everything is, seen from above: the meadow, the rim, what lies in the pit, the bucket with its scams (not its handle, not the K).
    corners, faces, n, cache = [], [], 0, {}
    for o in set(scene.objects) - marks['phone'] - marks['k']:
        if o.type not in ('MESH', 'CURVE') or o.name.startswith('handle') or (o not in marks['pit'] and o not in marks['bucket'] and o not in marks['land']) or o.name.startswith(('tree', 'lathe')) and o in marks['land']: continue
        kept_ = cache.get(o.data.name)
        if kept_ is None:
            me = o.data if o.type == 'MESH' else bpy.data.meshes.new_from_object(o.evaluated_get(deps)); me.calc_loop_triangles(); q = np.empty(len(me.vertices) * 3, 'f4'); me.vertices.foreach_get('co', q); t = np.empty(len(me.loop_triangles) * 3, 'i4'); me.loop_triangles.foreach_get('vertices', t); kept_ = cache[o.data.name] = (q.reshape(-1, 3), t.reshape(-1, 3))
        m = np.array(o.matrix_world); q = kept_[0] @ m[:3, :3].T + m[:3, 3]
        if q[:, 0].max() < -15 or q[:, 0].min() > 16 or q[:, 1].max() < 24 or q[:, 1].min() > 53: continue
        near = (q[:, 0] > -17) & (q[:, 0] < 18) & (q[:, 1] > 22) & (q[:, 1] < 55); t = kept_[1][near[kept_[1]].any(1)]
        corners.append(q); faces.append(t + n); n += len(q)
    corners, faces = np.concatenate(corners), np.concatenate(faces); print('triangles', len(faces), flush=True)
    gx, gy = np.arange(-15, 16.01, .1), np.arange(24, 53.01, .1); field = np.full((len(gy), len(gx)), -2.)
    A, B, C = (corners[faces[:, i]] for i in range(3))      # how high the highest triangle over every place is
    lo = np.ceil((np.minimum(np.minimum(A, B), C)[:, :2] - (-15, 24)) / .1).astype(int); hi = np.floor((np.maximum(np.maximum(A, B), C)[:, :2] - (-15, 24)) / .1).astype(int)
    keep = (hi >= lo).all(1); area_ = (B[:, 0] - A[:, 0]) * (C[:, 1] - A[:, 1]) - (B[:, 1] - A[:, 1]) * (C[:, 0] - A[:, 0]); keep &= np.abs(area_) > 1e-9
    for t in np.where(keep)[0]:
        x0, y0, x1, y1 = max(0, lo[t, 0]), max(0, lo[t, 1]), min(len(gx) - 1, hi[t, 0]), min(len(gy) - 1, hi[t, 1])
        if x1 < x0 or y1 < y0: continue
        X_, Y_ = np.meshgrid(gx[x0:x1 + 1], gy[y0:y1 + 1]); a_, b_, c_ = A[t], B[t], C[t]
        u_ = ((X_ - a_[0]) * (c_[1] - a_[1]) - (Y_ - a_[1]) * (c_[0] - a_[0])) / area_[t]; v_ = ((b_[0] - a_[0]) * (Y_ - a_[1]) - (b_[1] - a_[1]) * (X_ - a_[0])) / area_[t]
        z_ = np.where((u_ >= -1e-6) & (v_ >= -1e-6) & (u_ + v_ <= 1 + 1e-6), a_[2] + u_ * (b_[2] - a_[2]) + v_ * (c_[2] - a_[2]), -2); part = field[y0:y1 + 1, x0:x1 + 1]; np.maximum(part, z_, out=part)
    head = {'pieces': {}, 'field': {'x': -15, 'y': 24, 'step': .1, 'w': len(gx), 'h': len(gy), 'low': -2, 'high': 7.6}, 'bucket': [bx, by, bz], 'sun': [round(v, 4) for v in (Euler([radians(a) for a in (46, 10, 38)]).to_matrix() @ Vector((0, 0, 1)))]}; body = b''
    for name, (v, f, n, m, size) in pieces.items():
        head['pieces'][name] = [len(body), n, len(body) + len(v), m, size]; body += v + f; body += bytes(-len(body) % 4)
    head['field']['at'] = len(body); body += np.round(np.clip((field + 2) / 9.6, 0, 1) * 255).astype('u1').tobytes(); body += bytes(-len(body) % 4)
    head['way'] = [len(body), len(P)]; body += np.c_[P, side, up].astype('<f4').tobytes()
    text = json.dumps(head).encode(); text += b' ' * (-len(text) % 4)
    raw = struct.pack('<I', len(text)) + text + body; open(out, 'wb').write(gzip.compress(raw, 9)); print('bodies', len(raw) // 1024, 'KB', {k: (v[2], v[3] // 3) for k, v in pieces.items()}, head['bucket'], head['sun']); sys.exit()

# ---- The parts for the page: python valley.py folder/ width samples 1560 --parts ----
def area(l, t_, r_, b_):
    q = scene.render; q.use_border = q.use_crop_to_border = True
    q.border_min_x, q.border_max_x, q.border_min_y, q.border_max_y = l / 1248, r_ / 1248, 1 - b_ / TALL, 1 - t_ / TALL
def shot(name, seen, where=(0, 0, 1248, TALL), wide_=W, samples=SAMPLES):
    """One picture of only these things. The rest still throws its light and shadow on them."""
    for o in scene.objects:
        if o.type == 'MESH' or o.type == 'CURVE': o.visible_camera = o in seen
    area(*where); scene.render.resolution_x, scene.render.resolution_y = wide_, round(wide_ * TALL / 1248); scene.cycles.samples = samples
    scene.render.filepath = f'{out}{name}.png'; bpy.ops.render.render(write_still=True)
if '--parts' in sys.argv:
    import json
    bpy.context.view_layer.update(); things = set(scene.objects)
    on_page = lambda x, y, z: (624 + FOCUS * x / y, HORIZON + FOCUS * (HIGH - z) / y)
    # the near side of the slide, which hides the lower half of what comes down it
    aim = -P[:, :2] / np.linalg.norm(P[:, :2], axis=1)[:, None]; facing = (side[:, :2] * aim).sum(1); m = len(loop)
    near_faces = [(i * m + j, i * m + (j + 1) % m, (i + 1) * m + (j + 1) % m, (i + 1) * m + j) for i in range(len(P) - 1) for j in range(m) if abs(facing[i]) > .15 and loop[j, 0] * np.sign(facing[i]) > .12]
    wall = put(mesh('wall', ring.reshape(-1, 3), near_faces, yellow)); wall.visible_shadow = wall.visible_diffuse = False
    # single messages, up in the empty sky
    kinds = {'lime': ('lime', 'dots'), 'cyan': ('cyan', 'lines'), 'pink': ('pink', 'heart'), 'yellow': ('yellow', 'dots'), 'violet': ('violet', 'dots'), 'orange': ('orange', 'lines'), 'cream': ('cream', 'heart'), 'blue': ('blue', 'dots'), **{f'scam-{t}': ('red', t) for t in ('hook', 'parcel', 'lock', 'pound')}}
    singles = {}
    for i, (name, (c, kind)) in enumerate(kinds.items()):
        had = set(scene.objects); message(c, (0, 45, 13.2), (-.22, .05, .28), 1.35, kind, -1 if i % 2 else 1); singles[name] = set(scene.objects) - had
        for o in singles[name]: o.visible_shadow = o.visible_diffuse = False
    jobs = {'scene': lambda: shot('scene', things - marks['k'] - marks['bucket']),
            'k': lambda: shot('k', marks['k'], (580, 380, 860, 680), 2 * W), 'bucket': lambda: shot('bucket', marks['bucket'], (840, 290, 1030, 520), 2 * W),
            'front': lambda: shot('front', {o for o in marks['pit'] if (o.matrix_world.translation.x - kx) * sin(radians(16)) + (o.matrix_world.translation.y - ky) * cos(radians(16)) < -.9}, (560, 540, 860, 760)),
            'wall': lambda: shot('wall', {wall}, (120, 280, 560, 560)),
            **{name: (lambda name=name: shot(f'bubble-{name}', singles[name], (544, 60, 704, 220), 2 * W)) for name in kinds}}
    for name in next((f.split('=')[1].split(',') for f in sys.argv if f.startswith('--jobs=')), jobs): jobs[name]()
    json.dump({'way': [[round(float(v), 1) for v in on_page(*(P[i] + (0, 0, .12)))] for i in range(0, len(P), 6)]}, open(f'{out}way.json', 'w'))
    sys.exit()

# --only=phone,bucket renders just those, --without=k leaves something out, --crop=left,top,right,bottom takes a part of the picture (in k).
for flag in [f for f in sys.argv if f.startswith('--')]:
    name, value = flag[2:].split('='); shown = {key: {o.name for o in group} for key, group in marks.items()}
    if name == 'crop':
        area(*(float(v) for v in value.split(','))); continue
    named = set().union(*(shown[key] for key in value.split(',')))
    for o in scene.objects:
        if o.type == 'MESH' and (o.name in named) == (name == 'without'): o.hide_render = True
scene.render.filepath = out
bpy.ops.render.render(write_still=True)
