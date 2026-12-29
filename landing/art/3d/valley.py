"""The valley at the end of every page, modelled in Blender: hills, trees, a phone with a slide, a bucket and a pit full of round speech bubbles.
   One unit of the picture (k in site.js) is 1/1248 of its width. Python with bpy, shapely and svgpathtools: python valley.py out.png [width] [samples] [height in k], and with --parts all pieces art/foot.py needs"""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from scipy.interpolate import CubicSpline
from scipy.spatial import cKDTree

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

def srgb(code):
    c = np.array([int(code[i:i + 2], 16) / 255 for i in (1, 3, 5)])
    return (*np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4), 1)
def clay(code, bump=1, size=1):
    """Play dough: dull and pressed into shape by thumbs. No lines or prints. 'size' is how big the presses are."""
    m = bpy.data.materials.new(code); m.use_nodes = True
    n, l = m.node_tree.nodes, m.node_tree.links; p = n['Principled BSDF']
    p.inputs['Base Color'].default_value = srgb(code); p.inputs['Roughness'].default_value = .7; p.inputs['Specular IOR Level'].default_value = .25
    p.inputs['Sheen Weight'].default_value = .12; p.inputs['Sheen Roughness'].default_value = .5
    if not bump: return m
    where = n.new('ShaderNodeTexCoord'); info = n.new('ShaderNodeObjectInfo'); move = n.new('ShaderNodeVectorMath'); move.operation = 'ADD'
    shift = n.new('ShaderNodeVectorMath'); shift.operation = 'SCALE'; shift.inputs['Scale'].default_value = 40
    l.new(info.outputs['Random'], shift.inputs[0]); l.new(where.outputs['Object'], move.inputs[0]); l.new(shift.outputs[0], move.inputs[1])
    def noise(scale, detail=1, bend=0):
        t = n.new('ShaderNodeTexNoise'); t.inputs['Scale'].default_value = scale / size; t.inputs['Detail'].default_value = detail; t.inputs['Distortion'].default_value = bend
        l.new(move.outputs[0], t.inputs['Vector']); return t.outputs['Fac']
    def maths(kind, a, b):
        t = n.new('ShaderNodeMath'); t.operation = kind
        for i, value in enumerate((a, b)):
            if isinstance(value, (int, float)): t.inputs[i].default_value = value
            else: l.new(value, t.inputs[i])
        return t.outputs[0]
    high = maths('ADD', maths('ADD', maths('MULTIPLY', noise(1.6, 1), .55), maths('MULTIPLY', noise(5, 2, .8), .075)), maths('MULTIPLY', noise(34, 3), .03))
    b = n.new('ShaderNodeBump'); b.inputs['Strength'].default_value = min(1, .75 * bump); b.inputs['Distance'].default_value = .3 * size
    l.new(high, b.inputs['Height']); l.new(b.outputs['Normal'], p.inputs['Normal'])
    return m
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

def pressed(data, amount, spread, voxel, seed=0):
    """The same thing shaped by hand: soft flat dabs of a thumb all over it, about 'spread' wide and 'amount' deep."""
    def baked(data, *modifiers):
        o = bpy.data.objects.new('t', data); scene.collection.objects.link(o)
        for kind, values in modifiers:
            m = o.modifiers.new('m', kind)
            for key, value in values.items(): setattr(m, key, value)
        me = bpy.data.meshes.new_from_object(o.evaluated_get(bpy.context.evaluated_depsgraph_get())); bpy.data.objects.remove(o); return me
    material = data.materials[0]
    me = baked(baked(data), ('REMESH', {'mode': 'VOXEL', 'voxel_size': voxel, 'use_smooth_shade': True}), ('SMOOTH', {'iterations': 4, 'factor': .5}))
    n = len(me.vertices); p, face = np.empty(n * 3), np.empty(n * 3); me.vertices.foreach_get('co', p); me.vertices.foreach_get('normal', face); p, face = p.reshape(-1, 3), face.reshape(-1, 3)
    g = np.random.default_rng(seed); lo, hi = p.min(0) - spread, p.max(0) + spread
    at = np.stack(np.meshgrid(*[np.arange(a, b, spread) for a, b in zip(lo, hi)], indexing='ij'), -1).reshape(-1, 3); at = at + g.uniform(-.42, .42, at.shape) * spread
    far, _ = cKDTree(at).query(p, k=6); soft = .11 * spread; near = -soft * np.log(np.exp(-far / soft).sum(1))
    sway = sum(np.sin(p @ (g.normal(size=3) * 1.1 / spread) + g.uniform(0, 6)) for _ in range(4)) / 4
    p = p + face * (amount * (1.5 * (near / spread - .42) + .7 * sway))[:, None]
    me.vertices.foreach_set('co', p.ravel()); me.update(); me.materials.clear(); me.materials.append(material); me.shade_smooth(); return me

# ---- The ground: one height for every place, with the pit cut into it ----
step = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))
hill = lambda x, y, h, cx, cy, rx, ry: h * np.exp(-(((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2))
def land(x, y):
    ridge = 56 + 1.5 * np.sin(x / 13 + .6); rise = 1.25 + 1.25 * step(46, ridge, y) + .25 * np.sin(x / 9 + 1) * step(44, 54, y)
    near = np.where(y < ridge, rise, rise - .05 * (y - ridge) ** 1.6)                              # the meadow round the pit, and its edge
    side = lambda y, crest, front, back: np.where(y < crest, np.exp(-np.abs((y - crest) / front) ** 2.4), np.exp(-((y - crest) / back) ** 2))
    left = 9.6 * np.exp(-np.abs((x + 30) / 24) ** 2.6) * side(y, 74, 11.5, 12) + 3.4 * np.exp(-((x + 9) / 11) ** 2) * side(y, 80, 12, 12)
    right = 9.0 * np.exp(-np.abs((x - 27) / 14) ** 2.2) * side(y, 74, 11.5, 12) + 2.6 * np.exp(-((x - 11) / 6) ** 2) * side(y, 70, 9, 10) + 5.5 * np.exp(-((x - 48) / 14) ** 2) * side(y, 74, 12, 12)
    return np.maximum(near, left + right - 1.2)
def lip(x, y):
    """Smaller than nothing inside the pit."""
    return (np.abs((x - 1) / np.where(x > 1, 20, 14.5)) ** 2.2 + np.abs((y - 6) / 41) ** 2.2) ** (1 / 2.2) - 1
def ground(x, y):
    d = lip(x, y) * 22; deep = step(-3.4, .5, d)
    return land(x, y) * deep - 1.9 * (1 - deep)
ys = np.concatenate([np.arange(2, 24, .3), np.arange(24, 60, .1), np.arange(60, 90, .16), np.arange(90, 120, 1)])
xs = np.concatenate([np.arange(-70, -42, .5), np.arange(-42, 42, .1), np.arange(42, 70.1, .5)])
X, Y = np.meshgrid(xs, ys)
me = mesh('land', np.stack([X, Y, ground(X, Y)], -1).reshape(-1, 3), grid_faces(len(ys), len(xs)), speckled('#068a60', '#9ac983', .80, 1.0, 11))
put(me)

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
from shapely.geometry import Point, Polygon, box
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
opening = box(-2.36, .4, 2.36, 10.2).buffer(-.7).buffer(.7, 24).difference(box(-1.32, 9.55, 1.32, 10.4)).buffer(-.17).buffer(.34, 16).buffer(-.17)      # the notch hangs from the bezel
on_phone(pressed(slab(5.6, 10.7, 1.7, 1.12, .36, frame, hole.buffer(.12)), .03, 1.0, .055, 1), 0, -.05, 0)
on_phone(pressed(slab(5.4, 10.5, .5, 1.02, .13, frame, opening), .02, 1.0, .045, 1), 0, .05, .78)
on_phone(pressed(slab(5.1, 10.2, 1.2, .9, .1, glass, affinity.translate(hole, 0, -.2)), .03, 1.3, .055, 2), 0, .2, .3)
on_phone(slab(4.6, 4.6, .1, 1.6, .02, ink), .1, 2.3, -.4)
on_phone(plate(box(-.45, -.055, .45, .055).buffer(.03, 8), .1, .04, ink), -.12, 9.92, 1.03); on_phone(plate(Point(0, 0).buffer(.12), .12, .05, ink), .76, 9.92, 1.03); on_phone(plate(Point(0, 0).buffer(.05), .12, .02, clay('#3d6f8f', 0)), .76, 9.92, 1.06)
for z, tall in ((8.75, .55), (7.45, 1.05), (6.1, 1.05)):                                                                                               # the buttons on its left side
    on_phone(plate(box(-.25, .02, .25, tall - .02).buffer(-.22).buffer(.22, 12), .1, .03, ink), -2.76, z, .05, -pi / 2)
    on_phone(pressed(plate(box(-.21, .06, .21, tall - .06).buffer(-.19).buffer(.19, 12), .5, .14, frame), .015, .5, .03, 3), -2.8, z, .05, -pi / 2)
on_phone(pressed(plate(bubble(3.1, 1.35, -1), .55, .2, cream), .03, .7, .04, 4), -.4, 7.7, 1.08)
on_phone(pressed(plate(bubble(2.9, 1.25, 1), .55, .2, cream), .03, .7, .04, 5), .6, 6.15, 1.08)

# ---- The slide: a gutter along a winding line ----
way = np.array([(-9.75, 41.0), (-9.3, 39.9), (-7.6, 39.25), (-5.3, 38.95), (-3.8, 38.2), (-3.5, 37.1), (-4.6, 36.25), (-6.8, 35.95), (-8.9, 35.55), (-9.9, 34.65), (-9.4, 33.65), (-7.8, 33.2), (-5.2, 32.85), (-3.0, 32.3), (-1.6, 31.5)])
way = np.c_[-14.0 + (way[:, 0] + 9.75) * 1.3, way[:, 1] + 11, np.interp(np.arange(15), [0, 1, 4, 7, 10, 13, 14], [6.5, 6.25, 5.3, 4.35, 3.35, 2.45, 2.4])]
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
COLOURS = {'lime': '#8bd646', 'yellow': '#ffce2b', 'cyan': '#36c3ee', 'blue': '#3572f0', 'violet': '#a173f4', 'pink': '#ff80c6', 'cream': '#fff2dc', 'orange': '#ff9233', 'red': '#ee443d'}
skin = {name: clay(code, .55, 1.1) for name, code in COLOURS.items()}
balls = {name: [blob(m, lumps=.03, seed=i) for i in range(4)] for name, m in skin.items()}
light, dark = clay('#f8eeda', .3), clay('#17452f', .3); dot = {m: blob(m) for m in (light, dark)}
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
    else: add(signs[light]['mark'], 0, .26, pi / 2); add(dot[light], 0, -.36, r=.2, out_=.34)
hearts = plate(heart, .24, .1, skin['red'])
good = [c for c in COLOURS if c != 'red']
BALL, MESSAGE = .33, .47
n = 11500; near = 6.5
p = np.stack([rng.uniform(-20, 20, n), rng.uniform(near, 47, n), np.zeros(n)], 1)
p = p[(lip(p[:, 0], p[:, 1]) * 22 < -2.6) & (np.abs(p[:, 0]) < p[:, 1] * .47 + 1.4)]
floor = lambda x, y: -1.3 + 1.7 * np.clip(1 - ((x - 1) / 13) ** 2 - ((y - 30) / 17) ** 2, 0, 1)
is_message = rng.random(len(p)) < .2; r = np.where(is_message, MESSAGE, BALL)
p[:, 2] = floor(p[:, 0], p[:, 1]) + rng.uniform(0, 3.4, len(p)) + 1.2 * is_message
for i in range(260):
    p[:, 2] -= .035
    pairs = cKDTree(p).query_pairs(2 * MESSAGE, output_type='ndarray'); reach = (r[pairs[:, 0]] + r[pairs[:, 1]]) * .93
    d = p[pairs[:, 1]] - p[pairs[:, 0]]; L = np.linalg.norm(d, axis=1); on = L < reach; pairs, d, L, reach = pairs[on], d[on], L[on][:, None] + 1e-6, reach[on][:, None]
    push = d / L * (reach - L) * .42
    np.add.at(p, pairs[:, 0], -push); np.add.at(p, pairs[:, 1], push)
    p[:, 2] = np.maximum(p[:, 2], floor(p[:, 0], p[:, 1]))
    over = lip(p[:, 0], p[:, 1]) * 22 > -2.3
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
for u_, y, c in ((800, 46.5, 'orange'), (822, 45.6, 'blue'), (868, 47, 'yellow')):
    x = (u_ - 624) / FOCUS * y; put(balls[c][0], (x, y, float(ground(x, y)) + .5), (0, 1.2, 1), .55)
marks['pit'] = set(scene.objects) - before; before = set(scene.objects)

# ---- The bucket of scams ----
from mathutils import Vector
kept = set(scene.objects); by = 47.5; bx = (935 - 624) / FOCUS * by; bz = float(ground(bx, by)) - .06; tin = clay('#2f7ce0', .6, .8)
put(pressed(lathe([(0, 0), (.85, 0), (1.0, .06), (1.05, .2), (1.26, 1.9), (1.36, 1.94), (1.42, 2.05), (1.5, 2.5), (1.44, 2.62), (1.32, 2.62), (1.22, 2.45), (1.02, .5), (0, .45)], tin, 96), .05, .55, .035, 9), (bx, by, bz))
a = np.linspace(-.05, pi + .05, 60); arc = np.stack([np.cos(a) * 1.62, -.25 - np.sin(a) * 1.15, 2.28 - np.sin(a) * 1.35], 1); b = np.linspace(0, 2 * pi, 14, endpoint=False)
t = np.gradient(arc, axis=0); t /= np.linalg.norm(t, axis=1)[:, None]; u = np.cross(t, (0, .7, -.7)); u /= np.linalg.norm(u, axis=1)[:, None]; w = np.cross(t, u); fat = .1 + .035 * np.sin(np.linspace(0, pi, 60))[:, None, None]
rolled = mesh('handle', (arc[:, None] + fat * (np.cos(b)[None, :, None] * u[:, None] + np.sin(b)[None, :, None] * w[:, None])).reshape(-1, 3), [tuple(f) for f in grid_faces(60, 14, True)] + [tuple(range(14))[::-1], tuple(range(59 * 14, 60 * 14))], light)
put(pressed(rolled, .012, .3, .03, 10), (bx, by, bz))
for x in (-1.72, 1.72): put(dot[light], (bx + x, by - .25, bz + 2.3), (0, 0, 0), (.13, .19, .19))
for x, z, turn, tilt, way, forward in ((.05, 3.98, -.06, -.1, -1, .5), (-.8, 3.3, -.24, -.14, -1, 0), (.86, 3.28, .24, -.14, 1, .05), (.03, 2.72, .08, -.2, 1, -.75)):
    message('red', (bx + x, by + forward, bz + z), (tilt, turn, 0), .6, 'mark', way)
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
    kinds = {'lime': ('lime', 'dots'), 'cyan': ('cyan', 'lines'), 'pink': ('pink', 'heart'), 'yellow': ('yellow', 'dots'), 'violet': ('violet', 'dots'), 'orange': ('orange', 'lines'), 'cream': ('cream', 'heart'), 'blue': ('blue', 'dots'), 'scam': ('red', 'mark')}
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
