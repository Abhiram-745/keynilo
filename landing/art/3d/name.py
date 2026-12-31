"""Clay for the page, rendered in Blender with clean edges: the name in the footer letter by letter, the buttons, and the smoke of the plane.
   Run with a Python that has bpy, shapely, scipy and svgpathtools: python name.py letters|buttons|smoke folder/ [samples] [names of the pictures]"""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from dough import clay, pressed

kind, out, samples = sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 32
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = 'CYCLES'
scene.cycles.samples, scene.cycles.use_denoising, scene.cycles.max_bounces = samples, True, 5
scene.render.film_transparent = True
scene.view_settings.view_transform = 'Standard'
scene.render.image_settings.color_mode = 'RGBA'
world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True
world.node_tree.nodes['Background'].inputs[0].default_value = (.95, .97, 1, 1)
world.node_tree.nodes['Background'].inputs[1].default_value = .62

def sun(rot, power, angle, colour=(1, .96, .88)):
    light = bpy.data.lights.new('sun', 'SUN'); light.energy = power; light.angle = radians(angle); light.color = colour
    o = bpy.data.objects.new('sun', light); o.rotation_euler = [radians(a) for a in rot]; scene.collection.objects.link(o)
def camera(w, h, scale, size, where=(0, 0, 20)):
    cam = bpy.data.cameras.new('c'); o = bpy.data.objects.new('c', cam); o.location = where
    scene.collection.objects.link(o); scene.camera = o
    scene.render.resolution_x, scene.render.resolution_y = round(w * scale), round(h * scale)
    if size: cam.type, cam.ortho_scale = 'ORTHO', size
    return cam
only = sys.argv[4].split(',') if len(sys.argv) > 4 else None
def shot(name, seen):
    if only and name not in only: return
    for o in scene.objects:
        if o.type == 'MESH': o.visible_camera = o in seen
    scene.render.filepath = f'{out}{name}.png'; bpy.ops.render.render(write_still=True)

from shapely import affinity
from shapely.geometry import Point, Polygon, box
from shapely.ops import unary_union

def solid(shape, deep, back, round_, material, middle, *press):
    """A flat shape made thick, with round edges, and pressed by hand. 100 pixels are one unit."""
    curve = bpy.data.curves.new('letter', 'CURVE'); curve.dimensions, curve.fill_mode = '2D', 'BOTH'
    curve.extrude = deep / 2 - round_; curve.bevel_depth, curve.bevel_resolution = round_, 6
    inner = shape.buffer(-round_ * 100, 24).simplify(.4)
    for ring in [inner.exterior, *inner.interiors]:
        points = np.array(ring.coords)[:-1]
        line = curve.splines.new('POLY'); line.points.add(len(points) - 1); line.use_cyclic_u = True
        for p, (x, y) in zip(line.points, points): p.co = ((x - middle[0]) / 100, (middle[1] - y) / 100, 0, 1)
    curve.materials.append(material)
    o = bpy.data.objects.new('letter', pressed(curve, *press)); o.location.z = -back - deep / 2; scene.collection.objects.link(o); return o

bar = lambda x0, y0, x1, y1: box(x0, y0, x1, y1)
soft = lambda parts, corner: unary_union(parts).buffer(7).buffer(-7).buffer(-corner).buffer(corner)

if kind == 'letters':
    # Kaution on the 2040 x 667 footer canvas. The K is the logo: its stem ends like the tail of a speech bubble.
    from svgpathtools import parse_path
    path = parse_path(open(__file__.rsplit('/', 1)[0] + '/logo.path').read())
    logo = Polygon([(p.real, p.imag) for p in (path.point(t) for t in np.linspace(0, 1, 700, endpoint=False))]).buffer(0)
    logo = affinity.translate(affinity.scale(logo, 5.55, 5.7, origin=(22, 16)), 8, 234)
    ring = affinity.scale(Point(1530, 438).buffer(1, 48), 156, 194).difference(affinity.scale(Point(1530, 436).buffer(1, 48), 62, 98))
    arch = Polygon([(391, 630), (483, 252), (609, 252), (701, 630), (598, 630), (581, 556), (507, 556), (491, 630)])
    arch = arch.difference(Polygon([(544, 349), (569, 473), (520, 473)])).buffer(-19).buffer(19)
    bowl = bar(699, 252, 982, 630).buffer(-140).buffer(140).union(bar(699, 252, 982, 480))
    bowl = bowl.difference(bar(799, 100, 882, 529).buffer(-41).buffer(41))
    letters = {
        'k': [logo],
        'a': [arch],
        'u': [bowl],
        't': [bar(990, 252, 1253, 353), bar(1069, 252, 1174, 630)],
        'i': [bar(1261, 248, 1361, 630)],
        'o': [ring],
        'n': [bar(1692, 252, 1793, 630), bar(1887, 252, 1987, 630), Polygon([(1692, 252), (1809, 252), (1987, 630), (1871, 630)])],
    }
    face, side = clay('#84be57', .6, 1.4), clay('#1c6542', .6, 1.4); middle = (980, 333.5); made = {}
    for i, (name, parts) in enumerate(letters.items()):
        shape = parts[0].buffer(6) if name == 'k' else soft(parts, 18 if name == 'a' else 34)
        made[name] = {solid(shape, .62, 0, .27, face, middle, .05, .85, .035, i), solid(shape.buffer(-3), 1.05, .42, .12, side, middle, .03, .85, .04, i + 20)}
    bpy.ops.mesh.primitive_plane_add(size=80, location=(0, (333.5 - 632) / 100, 0), rotation=(radians(-90), 0, 0))
    floor = bpy.context.object; floor.is_shadow_catcher = True
    sun((-38, -26, 0), 2.3, 12)
    far, up = 26, 9.5
    cam = camera(2040, 667, .85, None, (0, up, far))
    cam.sensor_width, cam.lens, cam.shift_y = 36, 36 * far / 20.4, -up / 20.4
    floor.hide_render = True
    for name in made: shot(f'name-{name}', made[name])
    floor.hide_render = False; shot('name-floor', {floor})

if kind == 'buttons':
    # Long pills, three takes each: css stretches only their middle. Dark, cream with a rim, and lime, 900 x 280.
    pill = lambda by: unary_union([Point(140, 140).buffer(118 - by, 48), Point(760, 140).buffer(118 - by, 48), box(140, 22 + by, 760, 258 - by)])
    sun((-44, -26, 0), 2.1, 9); camera(900, 280, 1, 9)
    dark, lime, cream = clay('#174a22', .6, 1.6), clay('#97e263', .6, 1.6), clay('#f8eeda', .6, 1.2)
    for take in range(3):
        for name, make in {'dark': lambda: {solid(pill(0), .9, 0, .42, dark, (450, 140), .1, 1.5, .035, 3 + take)}, 'lime': lambda: {solid(pill(0), .9, 0, .42, lime, (450, 140), .1, 1.5, .035, 11 + take)},
                           'cream': lambda: {solid(pill(0), .8, .16, .22, dark, (450, 140), .02, .9, .03, 21 + take), solid(pill(16), .8, 0, .3, cream, (450, 140), .08, 1.5, .03, 31 + take)}}.items():
            made = make(); shot(f'button-{name}-{take + 1}', made)
            for o in made: bpy.data.objects.remove(o)

if kind == 'smoke':
    # One puff in nine pictures: a ball, a little cloud that is kneaded on, and crumbs. Two kinds, 220 x 220.
    white = clay('#fffaf0', .5, 1); sun((-46, -28, 0), 2.1, 9); camera(220, 220, 1, 4.4)
    for take in range(2):
        g = np.random.default_rng(5 + take); n = 7; a = np.sort(g.uniform(0, 2 * pi, n)) ; far = g.uniform(.55, .85, n); size = g.uniform(.5, .74, n)
        #        how far apart, how big, how many
        for i, (open_, big, many) in enumerate([(.0, .62, 1), (.45, .85, 4), (.85, 1.0, 7), (1.0, 1.06, 7), (1.08, 1.02, 7), (1.25, .8, 7), (1.55, .55, 6), (1.85, .36, 5), (2.05, .2, 3)]):
            points, faces, k = [], [], 0; u, v = np.linspace(0, 2 * pi, 28, endpoint=False), np.linspace(-pi / 2 + .02, pi / 2 - .02, 16)
            ball = np.stack([np.cos(v)[:, None] * np.cos(u), np.cos(v)[:, None] * np.sin(u), np.sin(v)[:, None] * np.ones(28)], -1).reshape(-1, 3)
            for j in range(many + (1 if many > 1 and i < 6 else 0)):
                middle = j == many
                at = (0, 0, .1) if middle or many == 1 else (cos(a[j]) * far[j] * open_ * 1.15 + g.normal(0, .04), sin(a[j]) * far[j] * open_ * .8 + g.normal(0, .04), g.normal(0, .1))
                points.append(ball * big * (.78 if middle else 1 if many == 1 else size[j]) + at)
                faces += [(k + r * 28 + c, k + r * 28 + (c + 1) % 28, k + (r + 1) * 28 + (c + 1) % 28, k + (r + 1) * 28 + c) for r in range(15) for c in range(28)] + [tuple(range(k, k + 28))[::-1], tuple(range(k + 15 * 28, k + 16 * 28))]; k += 16 * 28
            me = bpy.data.meshes.new('puff'); me.from_pydata([tuple(map(float, p)) for p in np.concatenate(points)], [], faces); me.materials.append(white)
            o = bpy.data.objects.new('puff', pressed(me, .05, .55, .05, take * 20 + i)); scene.collection.objects.link(o); shot(f'smoke-{take + 1}-{i + 1}', {o}); bpy.data.objects.remove(o)
