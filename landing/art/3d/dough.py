"""Play dough for Blender: the material, and shapes that look pressed by thumbs. Used by valley.py and name.py."""
from math import pi
import bpy
import numpy as np
from scipy.spatial import cKDTree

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

def pressed(data, amount, spread, voxel, seed=0):
    """The same thing shaped by hand: soft flat dabs of a thumb all over it, about 'spread' wide and 'amount' deep."""
    def baked(data, *modifiers):
        o = bpy.data.objects.new('t', data); bpy.context.scene.collection.objects.link(o)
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
