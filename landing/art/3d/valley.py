"""The valley at the end of every page, modelled in Blender: hills, trees, a phone with a slide, a bucket and a pit full of round speech bubbles.
   One unit of the picture (k in site.js) is 1/1248 of its width. Python with bpy, shapely and svgpathtools: python valley.py out.png [width] [samples] [height in k]"""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from scipy.interpolate import CubicSpline
from scipy.spatial import cKDTree

out = sys.argv[1]
W, SAMPLES, TALL = (int(sys.argv[i]) if len(sys.argv) > i else d for i, d in ((2, 624), (3, 24), (4, 1000)))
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
world.node_tree.nodes['Background'].inputs[1].default_value = .55

HIGH, FOCUS, HORIZON = 7, 1387, 330
cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); eye.location = (0, 0, HIGH); eye.rotation_euler = (pi / 2, 0, 0)
scene.collection.objects.link(eye); scene.camera = eye
scene.render.resolution_x, scene.render.resolution_y = W, round(W * TALL / 1248)
cam.sensor_fit = 'HORIZONTAL'; cam.sensor_width, cam.lens = 36, 36 * FOCUS / 1248
cam.shift_y = -(TALL / 2 - HORIZON) / 1248
cam.clip_end = 400
def sun(rot, power, angle, colour):
    light = bpy.data.lights.new('sun', 'SUN'); light.energy = power; light.angle = radians(angle); light.color = colour
    o = bpy.data.objects.new('sun', light); o.rotation_euler = [radians(a) for a in rot]; scene.collection.objects.link(o)
sun((50, -10, -46), 2.75, 6, (1, .95, .85))

def srgb(code):
    c = np.array([int(code[i:i + 2], 16) / 255 for i in (1, 3, 5)])
    return (*np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4), 1)
def clay(code, rough=.42, bump=.12, grain=3.5, coat=.12):
    m = bpy.data.materials.new(code); m.use_nodes = True
    n, l = m.node_tree.nodes, m.node_tree.links; p = n['Principled BSDF']
    p.inputs['Base Color'].default_value = srgb(code); p.inputs['Roughness'].default_value = rough
    p.inputs['Coat Weight'].default_value = coat; p.inputs['Coat Roughness'].default_value = .3
    if bump:
        tex = n.new('ShaderNodeTexNoise'); tex.inputs['Scale'].default_value = grain; tex.inputs['Detail'].default_value = 2
        b = n.new('ShaderNodeBump'); b.inputs['Strength'].default_value = bump; b.inputs['Distance'].default_value = .12
        pos = n.new('ShaderNodeTexCoord')
        l.new(pos.outputs['Object'], tex.inputs['Vector']); l.new(tex.outputs['Fac'], b.inputs['Height']); l.new(b.outputs['Normal'], p.inputs['Normal'])
    return m
def speckled(dark, light, lo, hi, grain):
    """Velvet: light grains on whatever looks up, fewer and fewer towards the steep sides."""
    m = bpy.data.materials.new('grass'); m.use_nodes = True
    n, l = m.node_tree.nodes, m.node_tree.links; p = n['Principled BSDF']; p.inputs['Roughness'].default_value = .9
    geo, split = n.new('ShaderNodeNewGeometry'), n.new('ShaderNodeSeparateXYZ'); l.new(geo.outputs['Normal'], split.inputs[0])
    up = n.new('ShaderNodeMapRange'); up.interpolation_type = 'SMOOTHSTEP'; l.new(split.outputs['Z'], up.inputs[0])
    for i, value in zip((1, 2, 3, 4), (lo, hi, .3, .72)): up.inputs[i].default_value = value
    tex = n.new('ShaderNodeTexNoise'); tex.inputs['Scale'].default_value = grain; tex.inputs['Detail'].default_value = 1; l.new(geo.outputs['Position'], tex.inputs['Vector'])
    less = n.new('ShaderNodeMath'); less.operation = 'SUBTRACT'; l.new(up.outputs[0], less.inputs[0]); l.new(tex.outputs['Fac'], less.inputs[1])
    edge = n.new('ShaderNodeMapRange'); l.new(less.outputs[0], edge.inputs[0]); edge.inputs[1].default_value, edge.inputs[2].default_value = -.05, .05
    mix = n.new('ShaderNodeMix'); mix.data_type = 'RGBA'; l.new(edge.outputs[0], mix.inputs['Factor']); mix.inputs[6].default_value, mix.inputs[7].default_value = srgb(dark), srgb(light)
    far = n.new('ShaderNodeMapRange'); place = n.new('ShaderNodeSeparateXYZ'); l.new(geo.outputs['Position'], place.inputs[0]); l.new(place.outputs['Y'], far.inputs[0])
    for i, value in zip((1, 2, 3, 4), (52, 116, 0, .55)): far.inputs[i].default_value = value
    air = n.new('ShaderNodeMix'); air.data_type = 'RGBA'; l.new(far.outputs[0], air.inputs['Factor']); l.new(mix.outputs[2], air.inputs[6]); air.inputs[7].default_value = srgb('#a9dcc4')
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
    z = 1.25 + .03 * np.maximum(0, y - 36)
    z = z + hill(x, y, 5.0, -15, 47, 9, 8) + hill(x, y, 4.3, 18, 49, 8.5, 7.5) - hill(x, y, .7, 3, 45, 6, 6)
    z = z + hill(x, y, 7.0, -25, 76, 16, 10) + hill(x, y, 7.4, 23, 74, 15, 9) + hill(x, y, 3.6, 2, 100, 20, 9)
    return z - .0016 * np.maximum(0, y - 94) ** 2
def lip(x, y):
    """Smaller than nothing inside the pit."""
    return (np.abs(x / 11.6) ** 2.5 + np.abs((y - 4) / 29) ** 2.5) ** (1 / 2.5) - 1
def ground(x, y):
    d = lip(x, y) * 14
    return land(x, y) * step(-.75, .1, d) - 2.6 * (1 - step(-.75, .1, d)) + .18 * np.exp(-((d - .28) / .4) ** 2)
ys = np.concatenate([np.arange(2, 18, .3), np.arange(18, 40, .07), np.arange(40, 70, .2), np.arange(70, 125, .5)])
xs = np.concatenate([np.arange(-60, -20, .5), np.arange(-20, 20, .07), np.arange(20, 60.1, .5)])
X, Y = np.meshgrid(xs, ys)
me = mesh('land', np.stack([X, Y, ground(X, Y)], -1).reshape(-1, 3), grid_faces(len(ys), len(xs)), speckled('#06855a', '#8ed565', .885, .998, 17))
put(me)

# ---- Trees ----
bark = clay('#7a4a2b', .6)
greens = [clay('#0f8462', .5, .2, 1.6), clay('#1da27a', .5, .2, 1.6), clay('#0a6d4f', .5, .2, 1.6)]
cone = [(0, .5), (.75, .52), (1.0, .72), (1.02, .95), (.93, 1.5), (.76, 2.4), (.55, 3.4), (.33, 4.3), (.17, 4.75), (0, 4.9)]
tiers = [(0, .5), (.8, .52), (1.05, .72), (1.0, .95), (.7, 1.6), (.46, 2.05), (.62, 2.1), (.84, 2.22), (.8, 2.45), (.54, 3.05), (.34, 3.42), (.48, 3.46), (.6, 3.6), (.54, 3.85), (.3, 4.5), (.14, 4.85), (0, 4.95)]
trunk = lathe([(.24, -.6), (.2, .7)], bark)
shapes = [[lathe(p, g, wobble=.022, seed=i * 3 + j) for j, g in enumerate(greens)] for i, p in enumerate((cone, tiers))]
def tree(u, y, size, kind, shade):
    x = (u - 624) / FOCUS * y; at = (x, y, float(ground(x, y)) - .05); turn = (0, 0, rng.uniform(0, 6))
    put(trunk, at, turn, size); put(shapes[kind][shade], at, turn, size)
for t in [(58, 41, .95, 1, 0), (128, 45, 1.25, 0, 1), (20, 36, .8, 0, 2), (166, 37, .85, 1, 1), (405, 45, .95, 0, 0), (462, 48, .8, 1, 1), (505, 44, .62, 0, 2),
          (1050, 40, 1.05, 1, 0), (1120, 43, 1.35, 0, 1), (1196, 39, 1.15, 1, 2), (1240, 46, 1.3, 0, 0), (985, 47, .8, 0, 1),
          (812, 66, .95, 0, 1), (850, 68, .75, 1, 0), (1000, 74, 1.1, 1, 1), (1045, 74, .85, 0, 0), (590, 92, 1.05, 0, 1), (626, 94, .8, 1, 1), (700, 95, .9, 0, 0), (330, 78, 1.0, 1, 1), (392, 76, .8, 0, 0)]: tree(*t)

# ---- The phone ----
def slab(w, h, deep, corner, soft, material, inside=None):
    """A rounded board, standing up, its face towards us."""
    from shapely.geometry import box
    shape = box(-w / 2, 0, w / 2, h).buffer(-corner).buffer(corner - soft, 24)
    if inside is not None: shape = shape.difference(inside.buffer(soft, 24))
    curve = bpy.data.curves.new('slab', 'CURVE'); curve.dimensions, curve.fill_mode = '2D', 'BOTH'
    curve.extrude, curve.bevel_depth, curve.bevel_resolution = max(.001, deep / 2 - soft), soft, 6
    for ring in [shape.exterior, *shape.interiors]:
        p = np.array(ring.coords)[:-1]; line = curve.splines.new('POLY'); line.points.add(len(p) - 1); line.use_cyclic_u = True
        for q, (x, z) in zip(line.points, p): q.co = (x, z, 0, 1)
    curve.materials.append(material); return curve
from shapely.geometry import Point, Polygon, box
from shapely import affinity
blue, cream, glass, ink = clay('#2563ff', .35), clay('#fff6e2', .5), clay('#fffdf6', .5), clay('#07140d', .9, 0)
px, py = -10.1, 41; pz = float(land(px, py)) - .5; lean = radians(6)
def on_phone(thing, x, z, forward): # a place on the phone's face
    o = bpy.data.objects.new('p', thing); o.rotation_euler = (pi / 2, 0, radians(15)); a = radians(15)
    o.location = (px + x * cos(a) + forward * sin(a), py + x * sin(a) - forward * cos(a), pz + z); scene.collection.objects.link(o); return o
hole = affinity.translate(Point(0, 0).buffer(1.12, 48), .35, 3.75)
on_phone(slab(5.4, 10.6, 1.0, .95, .2, blue, hole), 0, 0, 0)
on_phone(slab(4.7, 9.9, .2, .66, .06, glass, affinity.translate(hole, 0, -.35)), 0, .35, .5)
on_phone(slab(2.0, .42, .2, .2, .08, blue), 0, 9.75, .56)
on_phone(slab(3.2, 3.2, .1, 1.5, .02, ink), .35, 2.2, -.2)
def bubble(w, h, tail, corner=.42):
    return box(-w / 2, 0, w / 2, h).buffer(-corner).buffer(corner, 16).union(Polygon([(tail * w * .28 - .28, .15), (tail * w * .28 + .28, .15), (tail * w * .42, -.45)])).buffer(-.05).buffer(.05)
def plate(shape, deep, soft, material):
    curve = bpy.data.curves.new('b', 'CURVE'); curve.dimensions, curve.fill_mode = '2D', 'BOTH'
    curve.extrude, curve.bevel_depth, curve.bevel_resolution = deep / 2 - soft, soft, 6
    p = np.array(shape.buffer(-soft, 16).exterior.coords)[:-1]; line = curve.splines.new('POLY'); line.points.add(len(p) - 1); line.use_cyclic_u = True
    for q, (x, z) in zip(line.points, p): q.co = (x, z, 0, 1)
    curve.materials.append(material); return curve
on_phone(plate(bubble(2.8, 1.1, -1), .5, .16, clay('#8fe04a', .4)), -.55, 7.75, .7)
on_phone(plate(bubble(2.5, 1.0, 1), .5, .16, clay('#25c3f2', .4)), .75, 6.1, .7)

# ---- The slide: a gutter along a winding line ----
way = np.array([(-9.75, 41.0), (-9.3, 39.9), (-7.6, 39.25), (-5.3, 38.95), (-3.8, 38.2), (-3.5, 37.1), (-4.6, 36.25), (-6.8, 35.95), (-8.9, 35.55), (-9.9, 34.65), (-9.4, 33.65), (-7.8, 33.2), (-5.2, 32.85), (-3.0, 32.3), (-1.6, 31.5)])
way = np.c_[way, np.interp(np.arange(15), [0, 1, 4, 7, 10, 13, 14], [7.0, 6.6, 5.6, 4.6, 3.5, 2.45, 2.4])]
s = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(way, axis=0), axis=1))]); line = CubicSpline(s, way)
q = np.linspace(0, s[-1], 220); P = line(q); T = line(q, 1); T /= np.linalg.norm(T, axis=1)[:, None]
side = np.cross(T, (0, 0, 1)); side /= np.linalg.norm(side, axis=1)[:, None]; up = np.cross(side, T)
wide, thick = .66, .12
a = np.linspace(-pi * 1.02, .02 * pi, 22); inner = np.stack([np.cos(a) * wide, np.sin(a) * wide * .82], 1); outer = np.stack([np.cos(a) * (wide + 2 * thick), np.sin(a) * (wide * .82 + 2 * thick)], 1)
cap = lambda c, start: np.stack([c[0] + thick * np.cos(np.linspace(start, start - pi, 8)[1:-1]), c[1] + thick * np.sin(np.linspace(start, start - pi, 8)[1:-1])], 1)
loop = np.concatenate([inner, cap((inner[-1] + outer[-1]) / 2, pi), outer[::-1], cap((inner[0] + outer[0]) / 2, pi)[::1]])
ring = P[:, None] + side[:, None] * loop[None, :, :1] + up[:, None] * loop[None, :, 1:]
F = [tuple(f) for f in grid_faces(len(q), len(loop), True)]; n = len(loop); F += [tuple(range(n))[::-1], tuple(range((len(q) - 1) * n, len(q) * n))]
yellow = clay('#ffc414', .25, .05, 2, .4)
put(mesh('slide', ring.reshape(-1, 3), F, yellow))
post = clay('#ff9a1f', .4)
for i in (62, 88, 128, 158):
    x, y, z = P[i]; low = float(ground(x, y)) - .3
    if z - .9 > low: put(lathe([(.2, 0), (.17, z - .85 - low)], post), (x, y, low))

# ---- What lies in the pit: balls, and here and there a message with three dots ----
def blob(material, segments=48, rings=28):
    u = np.linspace(0, 2 * pi, segments, endpoint=False); v = np.linspace(-pi / 2, pi / 2, rings)
    p = np.stack([np.cos(v)[:, None] * np.cos(u), np.cos(v)[:, None] * np.sin(u), np.sin(v)[:, None] * np.ones(segments)], -1)
    return mesh('blob', p.reshape(-1, 3), grid_faces(rings, segments, True), material)
def message(colour, dots, where, turn, size, scam=False):
    """A message lying about: the board and what is on it."""
    from mathutils import Euler, Matrix
    place = Matrix.LocRotScale(where, Euler(turn), (size,) * 3) @ Matrix.Rotation(pi / 2, 4, 'X')
    o = bpy.data.objects.new('m', messages.setdefault(colour, plate(affinity.translate(bubble(2.3, 1.55, -1, .68), 0, -.75), .62, .24, clay(colour, .4, .12, 2, .15)))); scene.collection.objects.link(o); o.matrix_world = place
    for x, z, r in [(0, -.38, .15), (0, .12, .16), (0, .3, .16), (0, .02, .15)] if scam else [(-.56, 0, .2), (0, 0, .2), (.56, 0, .2)]:
        d = put(dot[dots]); d.matrix_world = place @ Matrix.LocRotScale((x, z, .3), None, (r, r, r * .7))
messages = {}
COLOURS = ['#7fdc3c', '#ffcf14', '#1fbdf0', '#2563ff', '#9a5cff', '#ff6cc0', '#fff4e0', '#ff8a14']
skins = [clay(c, .4, .12, 2.2, .15) for c in COLOURS]
balls = [blob(m) for m in skins]; red = blob(clay('#ff3029', .4, .12, 2.2, .15)); dot = {'light': blob(cream), 'dark': blob(clay('#12402a', .5, 0))}
R = .325
floor = lambda x, y: -1.1 + 1.55 * np.clip(1 - (x / 11) ** 2 - ((y - 20) / 16) ** 2, 0, 1)
n = 8200; near = 4.5
p = np.stack([rng.uniform(-11, 11, n), rng.uniform(near, 33, n), np.zeros(n)], 1)
p = p[(lip(p[:, 0], p[:, 1]) * 14 < -1.1) & (np.abs(p[:, 0]) < p[:, 1] * .5 + 1.6)]; p[:, 2] = floor(p[:, 0], p[:, 1]) + rng.uniform(0, 4, len(p))
for i in range(260):
    p[:, 2] -= .035
    pairs = cKDTree(p).query_pairs(2 * R * .93, output_type='ndarray')
    d = p[pairs[:, 1]] - p[pairs[:, 0]]; L = np.linalg.norm(d, axis=1)[:, None] + 1e-6; push = d / L * (2 * R * .93 - L) * .42
    np.add.at(p, pairs[:, 0], -push); np.add.at(p, pairs[:, 1], push)
    p[:, 2] = np.maximum(p[:, 2], floor(p[:, 0], p[:, 1]))
    over = lip(p[:, 0], p[:, 1]) * 14 > -.95
    p[over, 0] *= .995; p[over, 1] = 4 + (p[over, 1] - 4) * .995
print('bubbles', len(p), 'top', p[:, 2].max())
near_ = cKDTree(p[:, :2]).query_ball_point(p[:, :2], R * 1.3)
top = np.array([p[i, 2] >= p[j, 2].max() - 1e-9 for i, j in enumerate(near_)])
for i, (x, y, z) in enumerate(p):
    c = rng.integers(len(balls))
    put(balls[c], (x, y, z), rng.uniform(0, 6, 3), R * rng.uniform(.96, 1.05))
def lie(u, y, colour, dots, spin):
    x = (u - 624) / FOCUS * y; near = np.hypot(p[:, 0] - x, p[:, 1] - y) < .7
    message(colour, dots, (x, y, p[near, 2].max() + .42), (-.62, spin * .5, spin), .62)
for m in [(168, 22.5, 6, 'dark', .3), (330, 26, 0, 'dark', -.25), (452, 21.5, 3, 'light', .2), (905, 25.5, 5, 'light', -.3), (1010, 21, 1, 'dark', .25), (590, 28, 2, 'light', .3), (1130, 23.5, 4, 'light', -.15),
          (60, 14, 0, 'dark', .3), (1190, 15, 2, 'light', -.3), (55, 9.6, 5, 'light', -.2), (1196, 10, 6, 'dark', .25), (70, 7.6, 3, 'light', .2), (1185, 7.7, 1, 'dark', -.2)]: lie(m[0], m[1], COLOURS[m[2]], *m[3:])

# ---- The bucket of scams ----
bx, by = 8.4, 36.5; bz = float(ground(bx, by)) - .06; orange = clay('#2f6bff', .3, .05, 2, .4)
put(lathe([(0, 0), (.92, 0), (.98, .06), (1.28, 2.3), (1.42, 2.32), (1.45, 2.46), (1.4, 2.58), (1.26, 2.56), (1.2, 2.4), (1.0, .5), (0, .45)], orange), (bx, by, bz))
a = np.linspace(-.1, pi + .1, 40); arc = np.stack([np.cos(a) * 1.42, -.25 - np.sin(a) * 1.05, 2.25 - np.sin(a) * 1.15], 1); b = np.linspace(0, 2 * pi, 12, endpoint=False)
t = np.gradient(arc, axis=0); t /= np.linalg.norm(t, axis=1)[:, None]; u = np.cross(t, (0, .7, -.7)); u /= np.linalg.norm(u, axis=1)[:, None]; w = np.cross(t, u)
put(mesh('handle', (arc[:, None] + .085 * (np.cos(b)[None, :, None] * u[:, None] + np.sin(b)[None, :, None] * w[:, None])).reshape(-1, 3), grid_faces(40, 12, True), cream), (bx, by, bz))
for x, y, z in ((-.62, -.1, 2.6), (.6, .1, 2.6), (0, -.45, 2.55), (0, .5, 2.7)): put(red, (bx + x, by + y, bz + z), (0, 0, 0), .52)
message('#ff3029', 'light', (bx - .35, by - .1, bz + 3.35), (-.2, -.32, .1), .72, True)
message('#ff3029', 'light', (bx + .75, by + .3, bz + 3.05), (-.2, .5, -.25), .6, True)
# A few that rolled off
for u_, y, c in ((812, 37, 1), (842, 35.6, 5), (868, 37.5, 2), (560, 37.5, 0)):
    x = (u_ - 624) / FOCUS * y; put(balls[c], (x, y, float(ground(x, y)) + .4), (0, 1.2, rng.uniform(-1, 1)), .46)

# ---- The K ----
if '--no-k' not in sys.argv:
    from svgpathtools import parse_path
    path = parse_path(open(__file__.rsplit('/', 1)[0] + '/logo.path').read())
    k = Polygon([(c.real - 50, 88 - c.imag) for c in (path.point(t) for t in np.linspace(0, 1, 700, endpoint=False))]).buffer(0)
    k = affinity.scale(k, .05, .05, origin=(0, 0)).buffer(-.1).buffer(.1, 12).buffer(.05).buffer(-.05)
    kx, ky = 1.7, 24
    for shape, deep, soft, m, forward in ((k, .5, .14, clay('#a4f06a', .35, .1, 1.6, .25), .5), (k.buffer(.09), 1.25, .16, clay('#0f5c3a', .4, .1, 1.6), 0)):
        o = bpy.data.objects.new('K', plate(shape, deep, soft, m)); a = radians(-16); o.rotation_euler = (radians(90 - 5), 0, a)
        o.location = (kx + forward * sin(a), ky - forward * cos(a), .95); scene.collection.objects.link(o)

scene.render.filepath = out
bpy.ops.render.render(write_still=True)
