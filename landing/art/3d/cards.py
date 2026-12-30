"""The clay scenes on the cards of the landing page: the postbox (Live checks), the two houses (Family alerts), the diary (Never shared), and the
   frame of the phone and the small clay marks (Scams, explained).
   Try-out: python cards.py out.png post|houses|diary|phone|marks|slab take [width] [samples]. All takes: python cards.py folder/ post all 760 16; then python art/cards.py folder/"""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from mathutils import Euler, Matrix, Vector
from shapely import affinity
from shapely.geometry import LineString, Point, Polygon, box
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from dough import clay, pressed, srgb
from kit import blob, by_hand, grid_faces, heap, lathe, mesh, plate, put, roll
import people

out, what, asked = sys.argv[1:4]; W, SAMPLES = (int(sys.argv[i]) if len(sys.argv) > i else d for i, d in ((4, 700), (5, 12)))
for o in list(bpy.data.objects): bpy.data.objects.remove(o)
scene = bpy.context.scene; scene.render.engine = 'CYCLES'
scene.cycles.samples, scene.cycles.use_denoising, scene.cycles.max_bounces = SAMPLES, True, 5
scene.render.film_transparent = True; scene.view_settings.view_transform = 'Standard'; scene.render.image_settings.color_mode = 'RGBA'
world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True
world.node_tree.nodes['Background'].inputs[0].default_value = (.95, .96, 1, 1); world.node_tree.nodes['Background'].inputs[1].default_value = .72
light = bpy.data.lights.new('sun', 'SUN'); light.energy, light.angle, light.color = 2.6, radians(9), (1, .96, .89)
lamp = bpy.data.objects.new('sun', light); lamp.rotation_euler = [radians(a) for a in (44, 6, 34)]; scene.collection.objects.link(lamp)
def camera(wide, high, middle, look=8, far=30):
    """So many units across and up, with this place in the middle, seen from a little above."""
    cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); a = radians(look); eye.rotation_euler = (pi / 2 - a, 0, 0)
    eye.location = (middle[0], middle[1] - far * cos(a), middle[2] + far * sin(a)); cam.sensor_width, cam.sensor_fit = 36, 'HORIZONTAL'; cam.lens = 36 * far / wide
    scene.collection.objects.link(eye); scene.camera = eye; scene.render.resolution_x, scene.render.resolution_y = W, round(W * high / wide)

C = {'lime': '#8bd646', 'green': '#23804b', 'dark': '#17452f', 'cream': '#fff2dc', 'red': '#ee4f42', 'yellow': '#ffc62b', 'orange': '#ff9233', 'cyan': '#36c3ee', 'blue': '#3572f0', 'violet': '#9a6cf0', 'pink': '#ff80c6', 'black': '#0c2217'}
M = {name: clay(code, .6, 1.2) for name, code in C.items()}
seeds = iter(range(1000))
def dough(data, much=.03, spread=.8, voxel=.045): return pressed(data, much, spread, voxel, next(seeds))
def cut_out(shape, deep, soft, material):
    """A plate with holes."""
    curve = bpy.data.curves.new('b', 'CURVE'); curve.dimensions, curve.fill_mode = '2D', 'BOTH'; curve.extrude, curve.bevel_depth, curve.bevel_resolution = deep / 2 - soft, soft, 6; shape = shape.buffer(-soft, 16)
    for ring in (shape.exterior, *shape.interiors):
        p = by_hand(ring, .014); line = curve.splines.new('POLY'); line.points.add(len(p) - 1); line.use_cyclic_u = True
        for q, (x, y) in zip(line.points, p): q.co = (x, y, 0, 1)
    curve.materials.append(material); return curve
def board(shape, deep, soft, colour, much=.03): return dough((cut_out if shape.interiors else plate)(shape, deep, soft, M[colour] if isinstance(colour, str) else colour), much)
UP = Matrix.Rotation(pi / 2, 4, 'X')                        # a plate that stands and looks at us
def add(data, at): o = bpy.data.objects.new('o', data); o.matrix_world = at; scene.collection.objects.link(o); return o
move = lambda x, y, z: Matrix.Translation((x, y, z)); spin = lambda a, axis: Matrix.Rotation(radians(a), 4, axis)
def many(things, at): return [add(data, at @ local) for data, local in things]

# ---- Messages, the same as in the footer ----
def bubble(w, h, tail, corner=.42): return box(-w / 2, 0, w / 2, h).buffer(-corner).buffer(corner, 16).union(Polygon([(tail * w * .26 - .3, .15), (tail * w * .26 + .3, .15), (tail * w * .34, -.5)])).buffer(-.09).buffer(.22).buffer(-.13)
heart = Polygon([(16 * sin(t) ** 3 / 30, (13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)) / 30) for t in np.linspace(0, 2 * pi, 60, endpoint=False)]).buffer(.05)
rod_ = lambda w: box(-w / 2, -.06, w / 2, .06).buffer(.075, 10)
arc_ = [(-.12 + .24 * cos(a), -.12 + .24 * sin(a)) for a in np.linspace(0, -pi, 20)]
hook = LineString([(.12, .46), (.12, -.12), *arc_, (-.36, .02)]).buffer(.078, 12).union(Point(.12, .52).buffer(.14)).union(Polygon([(-.54, -.02), (-.34, .26), (-.2, -.02)]).buffer(.03))
boards, inks = {}, {}
def message(colour, kind, at, size=1, way=-1):
    key = colour, way
    if key not in boards: boards[key] = dough(plate(affinity.translate(bubble(2.2, 1.6, way, .62), 0, -.78), .7, .27, M[colour]), .055, .75, .055)
    ink = 'dark' if colour in ('cream', 'yellow', 'lime') else 'cream'
    if colour == 'cream' and kind == 'heart': ink = 'red'
    if (kind, ink) not in inks: inks[kind, ink] = {'heart': lambda: plate(heart, .24, .1, M[ink]), 'hook': lambda: plate(hook, .24, .06, M[ink]), 'dots': lambda: blob(M[ink]), 'lines': lambda: plate(rod_(1.2), .2, .09, M[ink])}[kind]()
    at = at @ Matrix.Scale(size, 4) @ UP; sign = inks[kind, ink]; new = [add(boards[key], at)]
    if kind == 'dots': new += [add(sign, at @ move(x, .02, .3) @ Matrix.Diagonal((.19, .19, .13, 1))) for x in (-.55, 0, .55)]
    elif kind == 'lines': new += [add(sign, at @ move(0, .24, .33)), add(sign, at @ move(-.22, -.2, .33) @ Matrix.Diagonal((.62, 1, 1, 1)))]
    else: new.append(add(sign, at @ move(0, 0, .33)))
    return new

def mound(colour, light, at, size, dent=.05):
    """A hill of rolled dough."""
    m = clay(colour, .9, 1.2); n, l = m.node_tree.nodes, m.node_tree.links; tex = n.new('ShaderNodeTexNoise'); geo = n.new('ShaderNodeNewGeometry'); l.new(geo.outputs['Position'], tex.inputs['Vector']); tex.inputs['Scale'].default_value = .6
    mix = n.new('ShaderNodeMix'); mix.data_type = 'RGBA'; l.new(tex.outputs['Fac'], mix.inputs['Factor']); mix.inputs[6].default_value, mix.inputs[7].default_value = srgb(colour), srgb(light); l.new(mix.outputs[2], n['Principled BSDF'].inputs['Base Color'])
    u = np.linspace(0, 2 * pi, 220, endpoint=False); v = np.linspace(-.3, pi / 2 - .0004, 110); g = np.random.default_rng(next(seeds)); k = g.normal(size=(6, 3)) * 1.1; f = g.uniform(0, 6, 6)
    p = np.stack([np.cos(v)[:, None] * np.cos(u), np.cos(v)[:, None] * np.sin(u), np.sin(v)[:, None] * np.ones(220)], -1).reshape(-1, 3) * size + at; d = sum(np.sin(p @ a + b) for a, b in zip(k, f)) / 3
    return put(mesh('mound', p + dent * d[:, None] * np.array([.3, .3, 1]), [tuple(q) for q in grid_faces(110, 220, True)], m))
petals = heap([(cos(a) * .62, sin(a) * .62, 0, .34) for a in np.linspace(0, 2 * pi, 7, endpoint=False)], M['cream'], .02, .5, .05, 3); core = heap([(0, 0, .12, .36)], M['yellow'], .02, .4, .04, 4)
def daisy(x, y, z, size, turn=0): at = (x, y, z); put(petals, at, (1.0, 0, turn), (size, size, size * .62)); put(core, at, (1.0, 0, turn), size)
leaf = lambda colour: people.shape(people.rod([(0, 0, 0), (.05, 0, .5), (0, 0, 1.0)], [.05, .24, .03]), M[colour], .03, .012, .4, 5)
def cone_tree(x, y, z, size, colour='green'):
    put(lathe([(.25, -.8), (.21, .3), (.23, .6)], M['dark']), (x, y, z), (0, 0, 0), size); put(dough(lathe([(0, .42), (.8, .43), (1.0, .56), (1.03, .8), (.96, 1.5), (.82, 2.4), (.66, 3.3), (.5, 4.1), (.36, 4.55), (.2, 4.78), (0, 4.86)], M[colour], wobble=.03), .06, .75, .05), (x, y, z), (0, .03, 1), size)
def round_tree(x, y, z, size, colour='green'):
    put(lathe([(.3, -.8), (.2, .5), (.22, 2)], clay('#8a5a35', .7, .8)), (x, y, z), (0, 0, 0), size); put(heap([(0, 0, 2.6, 1.15), (-.95, .1, 2.2, .85), (.95, -.1, 2.25, .85), (.35, .1, 3.35, .85), (-.5, -.1, 3.2, .8), (0, -.55, 2.1, .8)], M[colour], .07, .7, .07, next(seeds)), (x, y, z), (0, 0, 0), size)
ease = lambda t: (lambda t: t * t * (3 - 2 * t))(min(1, max(0, t)))
def person(who, pose, x, y, z, turn, size): return people.stand(who, {**people.poses(who)[0], **pose}, move(x, y, z) @ spin(turn, 'Z') @ Matrix.Scale(size, 4) @ move(0, 0, {'boy': -2.14, 'gran': -3.04}[who]), seat=False)
def logo(size, deep, colour):
    from svgpathtools import parse_path
    path = parse_path(open(__file__.rsplit('/', 1)[0] + '/logo.path').read()); k = Polygon([(c.real - 50, 50 - c.imag) for c in (path.point(t) for t in np.linspace(0, 1, 500, endpoint=False))]).buffer(0)
    return board(affinity.scale(k, size / 88, size / 88, origin=(0, 0)).buffer(.01), deep, min(.06, deep / 2.5), colour, .008)

def post():
    """Messages fly into a postbox. When a scam comes, the flag goes up."""
    camera(10.6, 9, (0, 0, 3.75), 7); TAKES = 26
    mound('#f0ab1d', '#ffc437', (0, 4, -5.4), (15, 9, 6.1)); mound('#e79a12', '#fbb727', (-3.2, -1.8, -2.6), (6.0, 2.6, 3.85)); mound('#e79a12', '#fbb727', (5.2, -1.2, -2.9), (5, 2.4, 3.4))
    for x, y, z, s in ((-5.1, -3.4, .75, .3), (.7, -1.4, .62, .27), (5.3, -3.0, .35, .28)): daisy(x, y, z, s, .2)
    for x in (.35, .95): put(leaf('green'), (x, -1.2, .35), (0, .5 if x > .6 else -.5, 0), .6)
    at = move(2.75, .6, 0) @ spin(36, 'Z')                  # the postbox: its mouth looks to the left and at us
    put(dough(lathe([(0, -.5), (.42, -.48), (.44, 0), (.4, 3.2), (.36, 3.38), (0, 3.4)], M['dark'], wobble=.02)), (2.75, .6, 0))
    arch = box(-1.05, 0, 1.05, 1.2).union(Point(0, 1.2).buffer(1.05, 40)); lying = at @ move(0, 0, 3.1) @ spin(-90, 'Z') @ UP
    many([(board(arch.difference(arch.buffer(-.24)), 3.3, .08, 'lime', .03), move(0, 0, 0)), (board(arch.buffer(-.02), .3, .1, 'lime'), move(0, 0, -1.6)), (board(arch.buffer(-.16), .1, .03, 'black', .004), move(0, 0, -.6)), (board(arch.buffer(.1).difference(arch.buffer(-.18)), .32, .1, 'green', .02), move(0, 0, 1.55))], lying)
    many([(board(arch.buffer(.02), .26, .11, 'green'), Matrix.Identity(4))], lying @ move(0, .02, 1.78) @ spin(98, 'X'))       # its door hangs open
    side = lying @ spin(90, 'Y')                            # its long side, towards us
    many([(logo(1.05, .16, 'cream'), move(.98, 1.32, 1.12))], side)
    pole, cloth = board(box(-.07, -.1, .07, 2.3).buffer(.05), .16, .06, 'cream', .008), board(box(.02, 1.45, 1.1, 2.26).buffer(.05), .2, .08, 'red', .012); knob = board(Point(0, 0).buffer(.2), .3, .1, 'cream', .01)
    many([(knob, move(-1.25, .75, 1.22))], side)
    way = lambda t: (lambda a, b, c, d: Vector(a) * (1 - t) ** 3 + Vector(b) * 3 * t * (1 - t) ** 2 + Vector(c) * 3 * t * t * (1 - t) + Vector(d) * t ** 3)((-6.6, -.4, 5.6), (-4.6, -.6, 9.2), (-1.6, -2.4, 9.0), (1.0, -1.15, 4.35))
    def take(i):
        new = []
        for start, colour, kind in ((-1, 'lime', 'dots'), (6, 'cyan', 'heart'), (12, 'red', 'hook')):
            t = (i - start) / 10
            if 0 < t < 1.22: q = way(min(1, t)) + Vector((1.3, .95, -.1)) * max(0, t - 1) / .22; new += message(colour, kind, move(*q) @ spin(30 * max(0, t - .55) / .45, 'Z') @ spin(26 - 62 * t, 'Y'), .74 * (1 if t < .85 else 1 - .3 * (t - .85) / .37))
        up = [0, 0, .5, 1.12, .93, 1.03, 1][min(6, max(0, i - 20))] if i >= 20 else [1, .55, .15, 0][min(3, i)]
        new += many([(pole, Matrix.Identity(4)), (cloth, Matrix.Identity(4))], side @ move(-1.25, .75, 1.36) @ spin(-88 * (1 - up), 'Z'))
        far = (i - 6) / 10 if i < 12 else (i - 12) / 10
        glad = i >= 21; blink = i in (3, 4)
        new += person('gran', dict(wink=glad and i < 25, eyes=0 if blink else 1.15 if glad else .95, look=(.8, .1) if glad else (.3 + .5 * min(1, max(0, far)), .5), smile=1.35 if glad else 1.1, laugh=0, brows=1.2 if glad else .5, tap=i % 2 if i < 18 else 0, head=(-3 if glad else 1, 3, 16 if glad else 6 + 8 * min(1, max(0, far))), bob=.05 if i in (21, 22) else 0), -2.35, .5, 2.95, 14, 1.36)
        return new
    return take, TAKES

def houses():
    """Two houses with a line between them. A warning runs along the line, the bell rings, and the light goes on in the other house."""
    camera(13.3, 9.2, (.05, 0, 3.6), 9); TAKES = 24
    mound('#f7709f', '#ff93ba', (0, 5, -5.6), (15, 10, 6.4)); mound('#ee5c90', '#fb80ac', (-4.2, -2.4, -2.9), (6.4, 3, 3.5)); mound('#ee5c90', '#fb80ac', (4.8, -2.6, -3.2), (6, 3, 3.6))
    cone_tree(-5.6, 3.4, .5, .74); cone_tree(-.95, 3.8, .7, .62); round_tree(5.65, 3, .5, .8); round_tree(1.0, 4.2, .7, .52, 'lime')
    glow = {}
    for name in ('dark', 'yellow'): glow[name] = clay('#ffd84a', .2, 1) if name == 'yellow' else M['dark']
    glow['yellow'].node_tree.nodes['Principled BSDF'].inputs['Emission Color'].default_value = srgb('#ffcf3a'); glow['yellow'].node_tree.nodes['Principled BSDF'].inputs['Emission Strength'].default_value = .55
    panes = {}
    def house(x, y, turn, walls, roof, door, size):
        at = move(x, y, .02) @ spin(turn, 'Z') @ Matrix.Scale(size, 4); front = box(-1.5, 0, 1.5, 2.5).union(Polygon([(-1.5, 2.4), (1.5, 2.4), (0, 3.75)]))
        many([(board(front, 2.6, .18, walls, .05), UP), (board(box(.75, 3.0, 1.25, 4.6), .55, .12, 'red'), move(0, .3, 0) @ UP), (board(box(.65, 4.5, 1.35, 4.78).buffer(.03), .72, .12, 'cream'), move(0, .3, 0) @ UP)], at)
        slope = np.degrees(np.arctan2(1.35, 1.5)); long = 2.5
        for s in (-1, 1): many([(board(box(-.15, -1.62, long, 1.62).buffer(.02), .34, .15, roof, .04), Matrix.Identity(4))], at @ move(0, 0, 3.86) @ (Matrix.Identity(4) if s > 0 else spin(180, 'Z')) @ spin(slope, 'Y'))
        many([(board(box(-.42, 0, .42, 1.25).union(Point(0, 1.25).buffer(.42, 24)), .22, .09, door, .012), move(-.68, -1.36, 0) @ UP), (blob(M['yellow']), move(-.42, -1.52, .8) @ Matrix.Scale(.08, 4))], at)
        many([(board(box(-.56, -.5, .56, .5).buffer(.12), .2, .08, 'cream' if walls != 'cream' else 'green', .012), move(.72, -1.36, 1.35) @ UP), (board(rod_(1.35), .26, .1, 'cream' if walls != 'cream' else 'green', .01), move(.72, -1.44, .68) @ UP)], at)
        panes[x] = at @ move(.72, -1.44, 1.35) @ UP; return at @ Vector((1.0, .3, 4.7))
    a = house(-3.6, 0, 16, 'cream', 'green', 'red', 1.12); b = house(3.85, .4, -20, 'lime', 'orange', 'dark', 1.0)
    for x, y, z, s in ((-.7, -2.6, .55, .3), (.35, -3.0, .4, .24), (5.6, -3.6, .5, .28), (-5.5, -3.8, .6, .27)): daisy(x, y, z, s, .1)
    for x, t in ((-1.15, -.6), (-.3, .6)): put(leaf('green'), (x, -2.4, .2), (0, t, 0), .7)
    sag = lambda t: a.lerp(b, t) + Vector((0, -.35, -.8 * 4 * t * (1 - t))); line = np.array([sag(t) for t in np.linspace(0, 1, 60)]); put(roll(line, .06, M['cream'], .008, .5, .03, 3))
    for q in (a, b): put(blob(M['cream']), q + Vector((0, -.2, 0)), (0, 0, 0), .15)
    bell = [(dough(lathe([(0, -.1), (.3, -.13), (.42, -.35), (.5, -.9), (.66, -1.25), (.86, -1.42), (.86, -1.56), (.7, -1.58), (.5, -1.4), (0, -1.3)], M['yellow']), .02, .5, .035), move(0, 0, -.2)), (blob(M['orange']), move(0, 0, -1.78) @ Matrix.Scale(.24, 4))]
    ring_ = put(roll(np.array([(.2 * cos(t), 0, -.12 + .22 * sin(t)) for t in np.linspace(-.4, 2 * pi - .4, 30)]), .06, M['orange'], .005, .4, .03, 1)); hoop = ring_.data; bpy.data.objects.remove(ring_)
    token = [(board(Point(0, 0).buffer(.62, 40), .34, .14, 'red', .02), Matrix.Identity(4)), (logo(.72, .14, 'cream'), move(0, 0, .2))]
    pane = {k: plate(box(-.22, -.2, .22, .2).buffer(.03), .12, .05, m) for k, m in glow.items()}
    def take(i):
        new = []; t = (i - 2) / 11
        swing = 0 if i < 7 else 34 * sin((i - 7) * 1.25) * np.exp(-(i - 7) * .13); mid = sag(.5)
        new += many([(hoop, Matrix.Identity(4))] + bell, move(*mid) @ spin(swing, 'Y') @ Matrix.Scale(.8, 4))
        if 0 <= t <= 1: q = sag(t); lean = 14 * sin(t * 9); new += many(token, move(q.x, q.y - .5, q.z - .42 - .08 * abs(sin(t * 12))) @ spin(lean, 'Y') @ UP @ Matrix.Scale(min(1, .4 + t * 4, .4 + (1 - t) * 5), 4))
        lit = {-3.6: i < 8 or i > 21, 3.85: i >= 14}
        for x, on in lit.items():
            for u in (-.29, .29):
                for v in (-.26, .26): new.append(add(pane['yellow' if on else 'dark'], panes[x] @ move(u, v, .06)))
        if i >= 15:                                         # somebody there answers
            s = [.3, .8, 1.12, .95, 1.02, 1, 1, .98, 1][min(8, i - 15)]; new += message('cream', 'heart', move(2.2, -.7, 5.75 + .08 * sin(i)) @ spin(-8, 'Y'), .62 * s, 1)
        return new
    return take, TAKES

def diary():
    """The boy's diary: messages hop in, it shuts, and the lock snaps."""
    camera(22.6, 9.6, (-4.4, 0, 3.5), 15); TAKES = 28
    mound('#8f6be6', '#ab8bf4', (-1, 5, -5.6), (24, 10, 6.4)); mound('#8763e0', '#a383f0', (-12.5, -2.6, -3.4), (9, 3.4, 4.5)); mound('#8763e0', '#a383f0', (4.6, .9, -2.2), (4.6, 1.5, 3.1)); mound('#8059db', '#9d7bee', (.6, -3.6, -3.3), (10, 4, 3.75))
    person('boy', dict(look=(-.5, -.9), head=(7, 0, -10)), 3.3, 2.0, 2.75, -14, 1.3)
    for x, y, z, s in ((-5.2, -2.0, .75, .3), (-8.6, -3.4, .85, .3), (-13.6, -4.2, .95, .34), (5.4, -2.6, .75, .28), (2.3, -3.2, .72, .24)): daisy(x, y, z, s, .1)
    at = move(-1.1, -1.2, 1.1) @ spin(-9, 'Z') @ spin(27, 'X') @ Matrix.Scale(.98, 4); w, h = 4.6, 3.5                   # it leans towards us
    leafs = box(.12, -h / 2 + .16, w - .2, h / 2 - .16); cover = box(0, -h / 2, w, h / 2).buffer(-.3).buffer(.3, 12); at = at @ move(-w / 2, 0, 0)
    many([(board(cover, .3, .13, 'yellow'), Matrix.Identity(4)), (board(leafs, .62, .1, 'cream', .025), move(0, 0, .46)), (board(leafs.buffer(-.09), .12, .04, 'cream', .02), move(0, 0, .82))], at)
    for y in np.linspace(-1.05, 1.05, 5): many([(plate(rod_(3.1), .06, .025, clay('#c9b7f0', .2)), move(2.3, y, .89))], at)
    back = roll(np.array([(0, y, .45) for y in np.linspace(-h / 2 + .1, h / 2 - .1, 40)]), .5, M['yellow'], .03, .7, .05, 8); add(back, at)
    front = [(board(cover, .3, .13, 'yellow'), Matrix.Identity(4)), (board(box(.75, -1.15, w - .75, 1.15).buffer(-.3).buffer(.3), .16, .07, 'cream', .015), move(0, 0, .18)), (logo(1.5, .2, 'green'), move(w / 2 - .05, 0, .3))]
    strap = [(board(box(w - .1, -.42, w + .35, .42).buffer(-.1).buffer(.1), .26, .1, 'orange', .012), move(0, 0, .02))]
    body = board(box(-.62, -.55, .62, .5).buffer(-.18).buffer(.18), .5, .16, 'red', .02); hole = plate(Point(0, .04).buffer(.13).union(Polygon([(-.06, 0), (.06, 0), (.12, -.28), (-.12, -.28)])), .1, .03, M['black'])
    shackle = roll(np.array([(-.36, -.25, 0), (-.36, .05, 0), *[(.36 * cos(a), .08 + .42 * sin(a), 0) for a in np.linspace(pi, 0, 24)], (.36, .05, 0), (.36, -.25, 0)]) @ np.array([[1, 0, 0], [0, 1, 0], [0, 0, 1.]]), .12, M['cream'], .008, .4, .03, 2)
    seats = [(1.25, .45), (2.45, -.45), (3.4, .5)]
    def take(i):
        new = []
        shut = ease((i - 13) / 4) if i < 24 else 1 - ease((i - 23.5) / 4)
        if 16 <= i <= 18: shut *= [1, 1, 1][i - 16]
        new += many(front, at @ move(-.02, 0, .47 + .47 * shut) @ spin(-112 * (1 - shut), 'Y'))
        gone = i >= 17
        for k, (colour, kind) in enumerate((('lime', 'dots'), ('cyan', 'heart'), ('pink', 'lines'))):
            t = (i - 1 - k * 3) / 5
            if gone or t <= 0: continue
            seat = at @ Vector((*seats[k], 1.12)); start = Vector((3.0, .1, 2.9)); u = min(1, t); q = start.lerp(seat, u) + Vector((0, -.2 * u, 2.9 * 4 * u * (1 - u) * .62))
            flat = 1 - .3 * (t > 1 and t < 1.3); lie = at.to_3x3().to_4x4() @ spin(-90 , 'X'); new += message(colour, kind, move(*q) @ (Euler((-.1 * (1 - u) + 0, 0, 0)).to_matrix().to_4x4()) @ (lie if t >= 1 else lie.lerp(spin(30 * (1 - u), 'Y'), 1 - u)) @ Matrix.Diagonal((1, flat, 1, 1)), .54 * min(1, .35 + 1.4 * u), -1 if k % 2 else 1)
        lock = at @ move(w + .12, -.15, .95); drop = 0 if i >= 20 and i < 23 else .42
        if 17 <= i < 24:
            down = {17: 2.2, 18: .7, 19: 0}.get(i, 0); q = lock @ move(.0, 0, .35 + down) @ spin(-14 if i == 19 else 0, 'Z'); new += many([(body, Matrix.Identity(4)), (hole, move(0, -.05, .26))], q); new.append(add(shackle, q @ move(0, .55 + drop, 0)))
        if shut > .9: new += many(strap, at @ move(0, 0, .72))
        return new
    return take, TAKES

def phone():
    """Only the frame, seen from the front: the screen is part of the page. The same size as img/phone.webp: 720 to 1446, the hole from 47 to 672 and 47 to 1398."""
    k = 1 / 100; cam = bpy.data.cameras.new('c'); cam.type = 'ORTHO'; cam.ortho_scale = 14.46; eye = bpy.data.objects.new('c', cam); eye.location = (0, 0, 20); scene.collection.objects.link(eye); scene.camera = eye
    scene.render.resolution_x, scene.render.resolution_y = W, round(W * 1446 / 720); lamp.rotation_euler = [radians(a) for a in (30, 24, 0)]
    outer = box(-3.31, -6.95, 3.31, 6.95).buffer(-1.05).buffer(1.05, 32); inner = box(-3.17, -6.80, 3.17, 6.80).buffer(-.82).buffer(.82, 32)
    add(pressed(cut_out(outer.buffer(.1).difference(inner.buffer(-.1)), .5, .09, clay('#ffbf1f', .8, 1.4)), .012, .6, .014, 4), Matrix.Identity(4))
    for y0, y1, s in ((2.1, 3.6, 1), (3.2, 3.9, -1), (1.5, 2.8, -1)): add(board(box(-.1, y0, .1, y1).buffer(.03), .3, .09, 'red', .01), move(s * 3.42, 0, -.12))
    return (lambda i: []), 1

def marks():
    """Three short rolls, and two sparks."""
    camera(6, 2, (0, 0, 0), 0)
    for a, l in ((-34, .62), (0, .8), (34, .62)): put(roll(np.array([(-2 + sin(radians(a + .5)) * q, 0, -.75 + cos(radians(a)) * q) for q in np.linspace(.55, .55 + l, 12)]), .11, M['dark'], .012, .3, .03, int(a) + 50))
    star = Polygon([((.85 if i % 2 == 0 else .26) * cos(i * pi / 4 + pi / 2), (.85 if i % 2 == 0 else .26) * sin(i * pi / 4 + pi / 2)) for i in range(8)]).buffer(-.05).buffer(.1, 8)
    add(board(star, .34, .13, 'cream', .015), move(0, 0, 0) @ UP); add(board(star, .34, .13, 'yellow', .015), move(2, 0, 0) @ UP)
    return (lambda i: []), 1

def slab():
    """The cream piece of clay that a warning is written on."""
    camera(10, 4, (0, 0, 0), 4); shape = box(-4.6, -1.35, 4.6, 1.45).buffer(-.7).buffer(.7, 20).union(box(-4.6, -1.35, -3, .4).buffer(-.25).buffer(.25))
    add(board(shape, .7, .3, clay('#fff6e2', .7, 1.4), .035), UP); return (lambda i: []), 1

if __name__ == '__main__':
    take, count = {'post': post, 'houses': houses, 'diary': diary, 'phone': phone, 'marks': marks, 'slab': slab}[what]()
    for i in (range(count) if asked == 'all' else [int(a) for a in asked.split(',')]):
        new = take(i); scene.render.filepath = f'{out}{what}-{i}.png' if out.endswith('/') else out; bpy.ops.render.render(write_still=True); [bpy.data.objects.remove(o) for o in new]
