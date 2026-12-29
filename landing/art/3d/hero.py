"""The hero of the landing page in clay: hills, trees, a pond under the hook, the boy and the grandmother, sun and clouds.
   One unit (k) is 1/1440 of the picture's width. Try-out: python hero.py out.png [width] [samples] [--tall]
   Everything for the page: python hero.py folder/ 2400 20 --parts [--tall] [--jobs=scene,boy,...]; art/hero.py cuts it."""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from mathutils import Matrix, Vector
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from dough import clay, pressed, srgb
from kit import blob, grid_faces, heap, lathe, mesh, put, roll, speckled
import people

out = sys.argv[1]; plain = [a for a in sys.argv if not a.startswith('--')]; TALL = '--tall' in sys.argv
W, SAMPLES = (int(plain[i]) if len(plain) > i else d for i, d in ((2, 960), (3, 12)))
WIDE, HIGH_K = (760, 700) if TALL else (1440, 690)      # the size of the picture in k; phones get their own, with everybody closer together
rng = np.random.default_rng(8)
for o in list(bpy.data.objects): bpy.data.objects.remove(o)
scene = bpy.context.scene; scene.render.engine = 'CYCLES'
scene.cycles.samples, scene.cycles.use_denoising, scene.cycles.max_bounces = SAMPLES, True, 5
scene.render.film_transparent = True; scene.view_settings.view_transform = 'Standard'; scene.render.image_settings.color_mode = 'RGBA'
world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True
world.node_tree.nodes['Background'].inputs[0].default_value = (.93, .97, 1, 1); world.node_tree.nodes['Background'].inputs[1].default_value = .66
UP, FOCUS, HORIZON = 6.5, 1700, 190                       # how high the camera is, how long its lens is, and where the horizon is in the picture
cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); eye.location = (0, 0, UP); eye.rotation_euler = (pi / 2, 0, 0); scene.collection.objects.link(eye); scene.camera = eye
scene.render.resolution_x, scene.render.resolution_y = W, round(W * HIGH_K / WIDE)
cam.sensor_fit = 'HORIZONTAL'; cam.sensor_width, cam.lens = 36, 36 * FOCUS / WIDE; cam.shift_y = -(HIGH_K / 2 - HORIZON) / WIDE; cam.clip_end = 500
def sun(rot, power, angle, colour):
    light = bpy.data.lights.new('sun', 'SUN'); light.energy, light.angle, light.color = power, radians(angle), colour; o = bpy.data.objects.new('sun', light); o.rotation_euler = [radians(a) for a in rot]; scene.collection.objects.link(o)
sun((48, 8, 36), 2.75, 8, (1, .955, .87))
at_k = lambda u, y: (u - WIDE / 2) / FOCUS * y            # where something stands that shows at u, y away

# ---- The land ----
step = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))
bump = lambda x, y, h, cx, cy, rx, ry: h * np.exp(-(((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2))
POND = (at_k(WIDE / 2 + (0 if TALL else 8), 33), 33, 5.4 if TALL else 7.4, 5.2)        # middle, half its width, half its depth
def shore(x, y): a = np.arctan2(y - POND[1], x - POND[0]); return np.sqrt(((x - POND[0]) / POND[2]) ** 2 + ((y - POND[1]) / POND[3]) ** 2) / (1 + .035 * np.sin(3 * a + 1) + .03 * np.sin(5 * a)) - 1
# The hills behind the meadow, nearest first: where they stand, how deep they are, their colour, and their tops (height, u, half its width)
HILLS = [(50, 11, '#4fa845', [(3.6, 60, 260), (3.9, 1400, 300), (1.0, 560, 160)]), (62, 11, '#74c04c', [(5.0, 330, 260), (4.6, 1090, 240), (1.2, 760, 200)]),
         (76, 12, '#93d063', [(6.3, 90, 300), (6.6, 1290, 280), (5.0, 640, 260)]), (92, 13, '#b4e08c', [(7.4, 380, 260), (7.8, 930, 280)])]
def hill(i, x, y):
    y0, deep, _, tops = HILLS[i]; u = x / y0 * FOCUS + WIDE / 2; u = 720 + (u - WIDE / 2) / (.62 if TALL else 1)
    top = np.log(sum(np.exp(3 * h * np.exp(-((u - c) / w) ** 2)) for h, c, w in tops)) / 3 + .25 * np.sin(x / 4 + i * 2)
    return (top + 2.2) * np.exp(-np.abs((y - y0) / deep) ** 2.4) - 2.2
def ground(x, y):
    z = .3 * np.sin(x / 7 + .4) * np.cos(y / 9) + bump(x, y, 1.5, at_k(110, 27), 27, 7, 6) + bump(x, y, 1.5, at_k(WIDE - 110, 27), 27, 7, 6) - .16 * np.maximum(0, y - 45)
    s = shore(x, y) * 4; return z * step(-.2, 2.2, s) - .75 * (1 - step(-1.4, .15, s))
def highest(x, y): return max([float(ground(x, y))] + [float(hill(i, x, y)) for i in range(4)])
def dough(code, light, size=1.0):
    """Grass as play dough: broad soft dents and a fine grain, a little lighter where it looks up."""
    m = clay(code, .9, size); n, l = m.node_tree.nodes, m.node_tree.links; p = n['Principled BSDF']; geo = n.new('ShaderNodeNewGeometry'); tex = n.new('ShaderNodeTexNoise')
    tex.inputs['Scale'].default_value, tex.inputs['Detail'].default_value = .32, 4; l.new(geo.outputs['Position'], tex.inputs['Vector']); ramp = n.new('ShaderNodeMapRange'); l.new(tex.outputs['Fac'], ramp.inputs[0])
    for i, v in zip((1, 2), (.34, .66)): ramp.inputs[i].default_value = v
    mix = n.new('ShaderNodeMix'); mix.data_type = 'RGBA'; l.new(ramp.outputs[0], mix.inputs['Factor']); mix.inputs[6].default_value, mix.inputs[7].default_value = srgb(code), srgb(light); l.new(mix.outputs[2], p.inputs['Base Color']); return m
def dents(x, y, much, size):
    """Thumb dents, like in a rolled out piece of dough."""
    return much * (np.sin(x * 1.9 * size + 1.3 * np.sin(y * .7 * size)) * np.sin(y * 1.3 * size + 1.1 * np.sin(x * .9 * size)) + .5 * np.sin(x * 3.7 * size + y * 1.1) * np.sin(y * 2.9 * size - x * .6))
ys = np.arange(17, 58, .16); xs = np.concatenate([np.arange(-40, -24, .4), np.arange(-24, 24, .16), np.arange(24, 40.1, .4)]); X, Y = np.meshgrid(xs, ys); wet = step(.1, .5, shore(X, Y))
put(mesh('land', np.stack([X, Y, ground(X, Y) + dents(X, Y, .035, .8) * wet], -1).reshape(-1, 3), grid_faces(len(ys), len(xs)), dough('#5cb544', '#7ccb52')))
light_of = ['#69be50', '#8cd05c', '#a9dc78', '#c6ea9f']
for i, (y0, deep, code, _) in enumerate(HILLS):
    ys = np.linspace(y0 - deep * 1.6, y0 + deep, 130); xs = np.linspace(-.62 * y0, .62 * y0, 260); X, Y = np.meshgrid(xs, ys)
    put(mesh('hill', np.stack([X, Y, hill(i, X, Y) + dents(X, Y, .09, .42)], -1).reshape(-1, 3), grid_faces(130, 260), dough(code, light_of[i])))
# The bank of grass in front, that the boy and the grandmother look over.
def bank(x, y): return 2.75 * np.exp(-((y - 15.6) / 2.1) ** 2) * (1 - .1 * np.cos(x * .8 + .5) - .13 * np.exp(-(x / 3.2) ** 2)) + .75
ys = np.linspace(11, 19.2, 90); xs = np.linspace(-9.5, 9.5, 300); X, Y = np.meshgrid(xs, ys)
nearest = put(mesh('bank', np.stack([X, Y, bank(X, Y) - 1.75 + dents(X, Y, .03, 1.3)], -1).reshape(-1, 3), grid_faces(90, 300), dough('#2f8f40', '#46a647')))
a = np.linspace(0, 2 * pi, 260); r = 1.045 + .035 * np.sin(3 * a + 1) + .03 * np.sin(5 * a); rim = np.stack([POND[0] + POND[2] * r * np.cos(a), POND[1] + POND[3] * r * np.sin(a)], 1)
put(roll(np.c_[rim, np.full(260, .16)], .34, clay('#8fd14a', .6, 1.4), .05, .8, .07, 20))
water = clay('#38a9ee', .35, 2.2); water.node_tree.nodes['Principled BSDF'].inputs['Roughness'].default_value = .38
def pool(rings=0, much=0):
    """The water, with soft rings round the middle once something has fallen in."""
    r_ = np.linspace(0, 1, 90); b = np.linspace(0, 2 * pi, 120, endpoint=False); R, B = np.meshgrid(r_, b, indexing='ij'); edge = 1.03 + .035 * np.sin(3 * B + 1) + .03 * np.sin(5 * B)
    x, y = POND[0] + POND[2] * edge * R * np.cos(B), POND[1] + POND[3] * edge * R * np.sin(B); d = np.hypot(x - POND[0], (y - POND[1]) * 1.15)
    z = -.05 + .03 * np.sin(x * 1.7 + y) * np.cos(y * 1.3) + much * np.sin((d - rings) * 3.2) * np.exp(-((d - rings) / 1.5) ** 2)
    return mesh('pool', np.stack([x, y, z], -1).reshape(-1, 3), [tuple(f) for f in grid_faces(90, 120, True)], water)
still = put(pool())
foam = clay('#c9ecff', .3, 1)
for k, (x0, y0, long) in enumerate(((-.45, .35, 1.5), (.4, .5, 1.1), (.55, -.2, 1.4), (-.5, -.35, 1.2), (.05, -.62, .9))):
    x, y = POND[0] + POND[2] * x0, POND[1] + POND[3] * y0; line = np.array([(x + long * t, y + .12 * sin(t * 5 + k), 0) for t in np.linspace(-.5, .5, 16)]); put(roll(line, .07, foam, .008, .4, .03, k)).scale[2] = .5

# ---- Trees, bushes, grass and flowers ----
bark = clay('#8a5a35', .7, .8); greens = [clay(c, 1, 1.5) for c in ('#2e8b45', '#37a04a', '#1f7a4a', '#58b44a')]
cone = [(0, .5), (.72, .5), (.95, .64), (1.0, .95), (.92, 1.7), (.76, 2.7), (.58, 3.7), (.4, 4.5), (.22, 4.95), (0, 5.05)]
stem = lathe([(.28, -.8), (.2, .3), (.24, .8)], bark, wobble=.04)
pointed = [[pressed(lathe(cone, g, wobble=.03, seed=i * 5 + j), .07, .8, .06, i * 5 + j) for j in range(2)] for i, g in enumerate(greens)]
crown = [[(0, 0, 2.6, 1.15), (-.95, .1, 2.2, .85), (.95, -.1, 2.25, .85), (.35, .1, 3.35, .85), (-.5, -.1, 3.2, .8), (0, -.55, 2.1, .8)], [(0, 0, 2.5, 1.2), (-.85, 0, 2.6, .8), (.9, .1, 2.5, .9), (.05, 0, 3.4, .95), (.1, -.6, 2.2, .85)]]
round_ = [[heap(b, g, .07, .7, .07, i * 7 + j) for j, b in enumerate(crown)] for i, g in enumerate(greens)]
trunk = lathe([(.34, -.8), (.22, .3), (.2, 1.6), (.3, 2.2)], bark, wobble=.05, seed=2)
def tree(u, y, size, kind, shade=None):
    x = at_k(u, y); where = (x, y, highest(x, y) - .05); turn = (rng.normal(0, .025), rng.normal(0, .03), rng.uniform(0, 6)); shade = rng.integers(3) if shade is None else shade
    put(trunk if kind else stem, where, turn, size); put((round_ if kind else pointed)[shade][rng.integers(2)], where, turn, size)
S = (WIDE - 1440) / 2                                     # on the tall picture everything moves in from the sides
forest = [(40, 47, 1.25, 1), (118, 50, .95, 1), (162, 49, .95, 0), (92, 73, .85, 0), (118, 74, 1.05, 0), (250, 60, .8, 1), (296, 60, .7, 0), (500, 90, .5, 0), (520, 90, .62, 0), (900, 91, .62, 1), (950, 91, .5, 0),
          (1010, 60, .7, 1), (1128, 60, .8, 0), (1156, 61, 1.0, 0), (1222, 48, .95, 0), (1258, 47.5, 1.1, 0), (1318, 47, 1.2, 1), (1404, 48, 1.05, 1), (1300, 74, .9, 1), (1352, 74, 1.05, 0), (1380, 74, .8, 0)]
for u, y, size, kind in forest:
    u = u if not TALL else 20 + (u - 28) * .52
    tree(u, y, size, kind)
bush = [heap([(-.7, 0, .3, .55), (0, 0, .5, .75), (.75, .05, .3, .6), (.2, -.4, .25, .5)], g, .05, .5, .05, 60 + i) for i, g in enumerate(greens)]
for u, y, size in ((470, 45, .8), (985, 44, .9), (300, 41, .7), (1130, 41, .8)):
    u = u if not TALL else 380 + (u - 720) * .55; x = at_k(u, y); put(bush[rng.integers(4)], (x, y, highest(x, y) - .1), (0, 0, rng.uniform(0, 6)), size)
blade = [clay(c, .3, .5) for c in ('#2f9440', '#46ad3f', '#7cc944')]
def tuft(seed, colour):
    g = np.random.default_rng(seed); parts = []
    for i in range(7):
        t = np.linspace(0, 1, 9); lean = g.uniform(-.5, .5) + (i - 3) * .16; tall = g.uniform(.6, 1.1); parts.append(people.rod([((i - 3) * .07 + lean * q * q, g.uniform(-.1, .1), tall * q) for q in t], np.maximum(.012, .06 * (1 - t))))
    return people.shape(people.melt(.03, *parts), colour, .022, 0)
tufts = [tuft(i, blade[i % 3]) for i in range(5)]
petal = {c: heap([(cos(a) * .6, sin(a) * .6, 0, .33) for a in np.linspace(0, 2 * pi, 6, endpoint=False)], clay(code, .4), .02, .5, .05, 3) for c, code in (('white', '#fffaf0'), ('yellow', '#ffcf33'), ('coral', '#ff7a5c'), ('pink', '#ff9ad0'))}
middle = {'white': heap([(0, 0, .12, .36)], clay('#ffc21f', .4), .02, .4, .04, 4), 'other': heap([(0, 0, .12, .34)], clay('#ff9f2e', .4), .02, .4, .04, 5), 'pink': heap([(0, 0, .12, .34)], clay('#fff3d8', .4), .02, .4, .04, 6)}
stalk = lathe([(.05, 0), (.045, 1)], blade[0], 12)
front = []                                                # what stands in front of the people
def flower(u, y, size, colour, tall=0, near=None):
    x = at_k(u, y); z = float(bank(x, y)) - 1.75 if near else highest(x, y); turn = (rng.uniform(.8, 1.15), 0, rng.uniform(-.45, .45)); new = []
    if tall: new.append(put(stalk, (x, y, z - .05), (0, 0, 0), (size * 1.6, size * 1.6, tall)))
    at = (x, y - .05, z + tall + size * .5); new += [put(petal[colour], at, turn, (size, size, size * .6)), put(middle['white' if colour == 'white' else 'pink' if colour == 'pink' else 'other'], at, turn, size)]
    if near: front.extend(new)
def grass_at(u, y, size, near=None):
    x = at_k(u, y); o = put(tufts[rng.integers(5)], (x, y, (float(bank(x, y)) - 1.75 if near else highest(x, y)) - .06), (0, 0, rng.uniform(-.5, .5)), size)
    if near: front.append(o)
for i in range(46): u, y = rng.uniform(0, WIDE), rng.uniform(26, 58); shore(at_k(u, y), y) > .16 and grass_at(u, y, rng.uniform(.5, .8))
for i in range(22):
    u, y = rng.uniform(0, WIDE), rng.uniform(27, 56)
    if shore(at_k(u, y), y) > .2: flower(u, y, rng.uniform(.2, .28), ('white', 'white', 'yellow', 'coral', 'pink')[i % 5], .15)
for i, u in enumerate(np.arange(14, WIDE, 30)):
    y = (15.4, 14.3, 14.9, 13.6)[i % 4]; grass_at(u + rng.uniform(-9, 9), y, rng.uniform(.4, .62), 1)
    if i % 2: flower(u + rng.uniform(-10, 10), y - .5, rng.uniform(.15, .2), ('white', 'yellow', 'coral', 'white', 'pink', 'yellow')[i // 2 % 6], rng.uniform(.16, .4), 1)

# ---- The boy and the grandmother ----
places = {'boy': (at_k(178, 20.5), 20.5, 24), 'gran': (at_k(582, 20.5), 20.5, -24)} if TALL else {'boy': (at_k(338, 19.5), 19.5, 24), 'gran': (at_k(1098, 19.5), 19.5, -24)}
def person(who, take):
    x, y, turn = places[who]; return people.stand(who, people.poses(who)[take], Matrix.Translation((x, y, float(ground(x, y)) + 1.75)) @ Matrix.Rotation(radians(turn), 4, 'Z') @ Matrix.Scale(1.18, 4))

if '--parts' not in sys.argv:
    for who in places: person(who, 0)
    scene.render.filepath = out; bpy.ops.render.render(write_still=True); sys.exit()
