"""Shapes for the clay scenes (valley.py, hero.py): turned things, sausages, heaps of balls, flat plates, the velvet of the grass."""
from math import cos, pi, sin
import bpy
import numpy as np
from dough import clay, pressed, srgb

def mesh(name, points, faces, material, smooth=True):
    me = bpy.data.meshes.new(name); me.from_pydata([tuple(map(float, p)) for p in points], [], [tuple(map(int, f)) for f in faces]); me.update()
    if smooth: me.shade_smooth()
    me.materials.append(material); return me
def put(me, where=(0, 0, 0), turn=(0, 0, 0), size=1, round_=0):
    o = bpy.data.objects.new(me.name, me); o.location, o.rotation_euler = where, turn; o.scale = (size,) * 3 if np.isscalar(size) else size
    bpy.context.scene.collection.objects.link(o)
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

def roll(line, fat, material, *press):
    """A sausage of clay along a line, with round ends."""
    t = np.gradient(line, axis=0); t /= np.linalg.norm(t, axis=1)[:, None]; u = np.cross(t, (0, 0, 1)); u /= np.linalg.norm(u, axis=1)[:, None]; w = np.cross(u, t); b = np.linspace(0, 2 * pi, 20, endpoint=False); n = len(line)
    fat = np.ones(n) * fat; fat[[0, -1]] *= .4; fat[[1, -2]] *= .8
    points = line[:, None] + fat[:, None, None] * (np.cos(b)[None, :, None] * u[:, None] + np.sin(b)[None, :, None] * w[:, None])
    return pressed(mesh('roll', points.reshape(-1, 3), [tuple(f) for f in grid_faces(n, 20, True)] + [tuple(range(20))[::-1], tuple(range((n - 1) * 20, n * 20))], material), *press)
def heap(blobs, material, *press):
    points, faces, n = [], [], 0
    for x, y, z, r in blobs:
        u = np.linspace(0, 2 * pi, 32, endpoint=False); v = np.linspace(-pi / 2 + .02, pi / 2 - .02, 20)
        q = np.stack([np.cos(v)[:, None] * np.cos(u), np.cos(v)[:, None] * np.sin(u), np.sin(v)[:, None] * np.ones(32)], -1).reshape(-1, 3) * r + (x, y, z)
        points.append(q); faces += [tuple(int(i) + n for i in f) for f in grid_faces(20, 32, True)] + [tuple(range(n, n + 32))[::-1], tuple(range(n + 19 * 32, n + 20 * 32))]; n += len(q)
    return pressed(mesh('heap', np.concatenate(points), faces, material), *press)
def by_hand(ring, much):
    """The outline of a shape cut by hand: never quite straight."""
    p = np.array(ring.segmentize(.12).coords)[:-1]; g = np.random.default_rng(len(p))
    for _ in range(4):
        k, f = g.normal(size=2) * 1.5, g.uniform(0, 6, 2); p = p + much * np.stack([np.sin(p @ k + f[0]), np.sin(p @ k + f[1])], 1)
    return p
def plate(shape, deep, soft, material):
    curve = bpy.data.curves.new('b', 'CURVE'); curve.dimensions, curve.fill_mode = '2D', 'BOTH'
    curve.extrude, curve.bevel_depth, curve.bevel_resolution = deep / 2 - soft, soft, 6
    p = by_hand(shape.buffer(-soft, 16).exterior, .014); line = curve.splines.new('POLY'); line.points.add(len(p) - 1); line.use_cyclic_u = True
    for q, (x, z) in zip(line.points, p): q.co = (x, z, 0, 1)
    curve.materials.append(material); return curve
def blob(material, segments=48, rings=28, lumps=0, seed=0):
    u = np.linspace(0, 2 * pi, segments, endpoint=False); v = np.linspace(-pi / 2, pi / 2, rings)
    p = np.stack([np.cos(v)[:, None] * np.cos(u), np.cos(v)[:, None] * np.sin(u), np.sin(v)[:, None] * np.ones(segments)], -1)
    g = np.random.default_rng(seed)
    for _ in range(5 if lumps else 0): p = p * (1 + lumps * np.sin(2.4 * (p @ g.normal(size=3)) + g.uniform(0, 6)))[..., None]
    return mesh('blob', p.reshape(-1, 3), grid_faces(rings, segments, True), material)
def speckled(dark, light, lo, hi, grain, mist=(58, 84, .5, '#6fb7a2'), fleck_='#3f9563'):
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
    top = n.new('ShaderNodeMix'); top.data_type = 'RGBA'; l.new(dots.outputs[0], top.inputs['Factor']); top.inputs[6].default_value, top.inputs[7].default_value = srgb(light), srgb(fleck_); l.new(top.outputs[2], mix.inputs[7])
    far = n.new('ShaderNodeMapRange'); place = n.new('ShaderNodeSeparateXYZ'); l.new(geo.outputs['Position'], place.inputs[0]); l.new(place.outputs['Y'], far.inputs[0])
    for i, value in zip((1, 2, 3, 4), (mist[0], mist[1], 0, mist[2])): far.inputs[i].default_value = value
    air = n.new('ShaderNodeMix'); air.data_type = 'RGBA'; l.new(far.outputs[0], air.inputs['Factor']); l.new(mix.outputs[2], air.inputs[6]); air.inputs[7].default_value = srgb(mist[3])
    l.new(air.outputs[2], p.inputs['Base Color'])
    return m

