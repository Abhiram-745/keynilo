"""The clay name and the clay logo of the footer, rendered in Blender with clean edges.
   Run with a Python that has bpy, shapely and svgpathtools: python name.py name|logo out.png [samples]"""
import sys
import bpy
import numpy as np
from math import radians

kind, out, samples = sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 48

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = 'CYCLES'
scene.cycles.samples = samples
scene.cycles.use_denoising = True
scene.render.film_transparent = True
scene.view_settings.view_transform = 'Standard'
scene.render.image_settings.color_mode = 'RGBA'
world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True
world.node_tree.nodes['Background'].inputs[0].default_value = (1, .97, .9, 1)
world.node_tree.nodes['Background'].inputs[1].default_value = .62

def srgb(code):
    c = np.array([int(code[i:i + 2], 16) / 255 for i in (1, 3, 5)])
    return (*np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4), 1)

def clay(code, bump=.25, grain=14):
    m = bpy.data.materials.new(code); m.use_nodes = True
    n, l = m.node_tree.nodes, m.node_tree.links
    p = n['Principled BSDF']
    p.inputs['Base Color'].default_value = srgb(code)
    p.inputs['Roughness'].default_value = .62
    p.inputs['Subsurface Weight'].default_value = .08
    p.inputs['Subsurface Scale'].default_value = .05
    tex = n.new('ShaderNodeTexNoise'); tex.inputs['Scale'].default_value = grain; tex.inputs['Detail'].default_value = 5
    b = n.new('ShaderNodeBump'); b.inputs['Strength'].default_value = bump; b.inputs['Distance'].default_value = .02
    pos = n.new('ShaderNodeNewGeometry')
    l.new(pos.outputs['Position'], tex.inputs['Vector']); l.new(tex.outputs['Fac'], b.inputs['Height']); l.new(b.outputs['Normal'], p.inputs['Normal'])
    return m

def sun(rot, power, angle, colour=(1, .95, .86)):
    light = bpy.data.lights.new('sun', 'SUN'); light.energy = power; light.angle = radians(angle); light.color = colour
    o = bpy.data.objects.new('sun', light); o.rotation_euler = [radians(a) for a in rot]; scene.collection.objects.link(o)

def camera(w, h, scale, size, where=(0, 0, 20)):
    cam = bpy.data.cameras.new('c'); o = bpy.data.objects.new('c', cam); o.location = where
    scene.collection.objects.link(o); scene.camera = o
    scene.render.resolution_x, scene.render.resolution_y = round(w * scale), round(h * scale)
    if size: cam.type, cam.ortho_scale = 'ORTHO', size
    return cam

from shapely import affinity
from shapely.geometry import LineString, Point, Polygon, box
from shapely.ops import unary_union

def solid(shape, deep, back, round_, material, middle, dent=.02, grain=(.55, .17), voxel=.022):
    """A clay letter: the outline made thick, with round edges, and pressed unevenly by fingers. 100 pixels are one unit."""
    curve = bpy.data.curves.new('letter', 'CURVE'); curve.dimensions = '2D'; curve.fill_mode = 'BOTH'
    curve.extrude = deep / 2 - round_; curve.bevel_depth, curve.bevel_resolution = round_, 6
    inner = shape.buffer(-round_ * 100, 24).simplify(.4)
    for ring in [inner.exterior, *inner.interiors]:
        points = np.array(ring.coords)[:-1]
        line = curve.splines.new('POLY'); line.points.add(len(points) - 1); line.use_cyclic_u = True
        for p, (x, y) in zip(line.points, points): p.co = ((x - middle[0]) / 100, (middle[1] - y) / 100, 0, 1)
    o = bpy.data.objects.new('letter', curve); o.location.z = -back - deep / 2
    curve.materials.append(material); scene.collection.objects.link(o)
    bpy.context.view_layer.objects.active = o; o.select_set(True)
    bpy.ops.object.convert(target='MESH'); o = bpy.context.object
    m = o.modifiers.new('r', 'REMESH'); m.mode, m.voxel_size, m.use_smooth_shade = 'VOXEL', voxel, True
    m = o.modifiers.new('s', 'SMOOTH'); m.factor, m.iterations = .5, 12
    for size, strength in ((grain[0], dent * 2.4), (grain[1], dent)):
        t = bpy.data.textures.new('n', 'CLOUDS'); t.noise_scale, t.noise_depth = size, 1
        m = o.modifiers.new('d', 'DISPLACE'); m.texture, m.strength, m.mid_level, m.texture_coords = t, strength, .5, 'GLOBAL'
    o.select_set(False)
    return o

bar = lambda x0, y0, x1, y1: box(x0, y0, x1, y1)
soft = lambda parts, corner: unary_union(parts).buffer(7).buffer(-7).buffer(-corner).buffer(corner)

if kind == 'name':
    # The letters of Jyoti's clay name, measured in the picture (2000 x 667), with sides that go back into the page.
    ring = affinity.scale(Point(1800, 438).buffer(1, 48), 184, 194).difference(affinity.scale(Point(1798, 428).buffer(1, 48), 74, 84))
    letters = [
        [bar(105, 250, 208, 630), Polygon([(262, 254), (384, 254), (288, 425), (396, 630), (268, 630), (196, 478), (196, 394)])],
        [bar(392, 253, 494, 630), bar(392, 253, 622, 349), bar(392, 393, 606, 481), bar(392, 527, 646, 630)],
        [Polygon([(624, 252), (742, 252), (774, 352), (806, 252), (924, 252), (834, 470), (834, 630), (712, 630), (712, 470)])],
        [bar(925, 252, 1026, 630), bar(1120, 252, 1220, 630), Polygon([(925, 252), (1042, 252), (1220, 630), (1104, 630)])],
        [bar(1240, 248, 1345, 630)],
        [bar(1367, 248, 1480, 630), bar(1367, 516, 1646, 630)],
        [ring],
    ]
    face, side = clay('#84c01e', .2, 7), clay('#1f7034', .2, 7)
    for parts in letters:
        shape = soft(parts, 34)
        solid(shape, .62, 0, .28, face, (1000, 333.5))
        solid(shape.buffer(-3), 1.05, .42, .12, side, (1000, 333.5), .01, (.55, .17), .03)
    bpy.ops.mesh.primitive_plane_add(size=80, location=(0, (333.5 - 632) / 100, 0), rotation=(radians(-90), 0, 0))
    bpy.context.object.is_shadow_catcher = True
    sun((-38, -26, 0), 1.9, 12)
    far, up = 26, 9.5
    cam = camera(2000, 667, .85, None, (0, up, far))
    cam.sensor_width, cam.lens, cam.shift_y = 36, 36 * far / 20, -up / 20

if kind == 'logo':
    # The logo: a K whose stem ends like the tail of a speech bubble, pressed on a disc like the ones that roll. 1000 x 1000.
    from svgpathtools import parse_path
    path = parse_path(open(__file__.rsplit('/', 1)[0] + '/logo.path').read())
    outline = Polygon([(p.real * 10, p.imag * 10) for p in (path.point(t) for t in np.linspace(0, 1, 700, endpoint=False))]).buffer(0)
    outline = affinity.translate(affinity.scale(outline, .72, .72, origin=(500, 500)), 5, -8)
    disc, face = clay('#1c5a34', .2, 7), clay('#9ad62f', .2, 7)
    whole = affinity.scale(Point(500, 500).buffer(1, 90), 478, 470)
    solid(whole, 1.1, .55, .2, disc, (500, 500), .03, (1.5, .5), .035)
    solid(whole.difference(whole.buffer(-78)), 1.35, .22, .36, disc, (500, 500), .035, (1.3, .5), .035)
    solid(soft([outline], 24), .8, .1, .26, face, (500, 500), .03, (1.1, .42), .024)
    sun((-34, -30, 0), 2.1, 10)
    camera(1000, 1000, .6, 10)
scene.render.filepath = out
bpy.ops.render.render(write_still=True)
