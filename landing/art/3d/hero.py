"""The hero of the landing page in clay: hills, trees, a pond under the hook, the boy and the grandmother, sun and clouds.
   One unit (k) is 1/1440 of the picture's width. Try-out: python hero.py out.png [width] [samples] [--tall]
   Everything for the page: python hero.py folder/ 2400 20 --parts [--tall] [--jobs=scene,boy,...] [--takes=0-9]; art/hero.py cuts it."""
import os
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from mathutils import Matrix, Vector
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from dough import clay, pressed, srgb
from shapely.geometry import box as board
from kit import blob, grid_faces, heap, lathe, mesh, plate, put, roll, speckled
import people
import pond
from puppet import puppet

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
POND = (at_k(WIDE / 2 + (0 if TALL else 2), 32), 32, 3.5 if TALL else 5.1, 4.1)        # middle, half its width, half its depth
def shore(x, y): a = np.arctan2(y - POND[1], x - POND[0]); return np.sqrt(((x - POND[0]) / POND[2]) ** 2 + ((y - POND[1]) / POND[3]) ** 2) / (1 + .035 * np.sin(3 * a + 1) + .03 * np.sin(5 * a)) - 1
# The hills behind the meadow, nearest first: where they stand, how deep they are, and their tops (height, u, half its width)
HILLS = [(52, 10, [(2.1, 60, 210), (2.5, 1400, 220)]), (66, 11, [(4.4, 330, 190), (5.0, 1120, 200), (.2, 720, 200)]), (84, 13, [(5.2, 40, 200), (5.6, 1400, 210), (4.2, 640, 170)]), (100, 13, [(6.4, 420, 200), (6.8, 960, 190)])]
def hill(i, x, y):
    y0, deep, tops = HILLS[i]; u = x / y0 * FOCUS + WIDE / 2; u = 720 + (u - WIDE / 2) / (.62 if TALL else 1)
    top = np.log(sum(np.exp(3 * h * np.exp(-((u - c) / w) ** 2)) for h, c, w in tops)) / 3 + .25 * np.sin(x / 4 + i * 2)
    return (top + 2.2) * np.exp(-np.abs((y - y0) / deep) ** 2.4) - 2.2
def ground(x, y):
    z = .3 * np.sin(x / 7 + .4) * np.cos(y / 9) + (0 if TALL else 1) * (bump(x, y, .9, at_k(60, 30), 30, 8, 6) + bump(x, y, .9, at_k(WIDE - 60, 30), 30, 8, 6)) - .16 * np.maximum(0, y - 45)
    s = shore(x, y) * 4; return z * step(-.2, 2.2, s) - .75 * (1 - step(-1.4, .15, s))
def highest(x, y): return max([float(ground(x, y))] + [float(hill(i, x, y)) for i in range(4)])
def dents(x, y, much, size):
    """Thumb dents, like in a rolled out piece of dough."""
    return much * (np.sin(x * 1.9 * size + 1.3 * np.sin(y * .7 * size)) * np.sin(y * 1.3 * size + 1.1 * np.sin(x * .9 * size)) + .5 * np.sin(x * 3.7 * size + y * 1.1) * np.sin(y * 2.9 * size - x * .6))
velvet = speckled('#068a60', '#9ac983', .80, 1.0, 15, (50, 96, .62, '#7cc3ab'))   # the grass of the footer: light grains on what looks up, dark steep sides, mist further away
ys = np.arange(17, 58, .16); xs = np.concatenate([np.arange(-40, -24, .4), np.arange(-24, 24, .16), np.arange(24, 40.1, .4)]); X, Y = np.meshgrid(xs, ys); wet = step(.1, .5, shore(X, Y))
put(mesh('land', np.stack([X, Y, ground(X, Y) + dents(X, Y, .012, .5) * wet], -1).reshape(-1, 3), grid_faces(len(ys), len(xs)), velvet))
for i, (y0, deep, _) in enumerate(HILLS):
    ys = np.linspace(y0 - deep * 1.6, y0 + deep, 130); xs = np.linspace(-.62 * y0, .62 * y0, 260); X, Y = np.meshgrid(xs, ys)
    put(mesh('hill', np.stack([X, Y, hill(i, X, Y) + dents(X, Y, .05, .3)], -1).reshape(-1, 3), grid_faces(130, 260), velvet))
a = np.linspace(0, 2 * pi, 260); r = 1.045 + .035 * np.sin(3 * a + 1) + .03 * np.sin(5 * a); rim = np.stack([POND[0] + POND[2] * r * np.cos(a), POND[1] + POND[3] * r * np.sin(a)], 1)
put(roll(np.c_[rim, np.full(260, .10)], .36, clay('#14926a', .6, 1.6), .06, .8, .07, 20))
# The water with its duck and leaves is in pond.py. Bulrushes stand at the shore.
water = pond.Pond(POND[0], POND[1], POND[2], POND[3], .84 if TALL else 1); still = [water.surface()] if '--parts' in sys.argv else water.calm()      # on the page the duck and the leaves are only in the films
rush, brown = clay('#3fa35f', .6, .6), clay('#8a4f2a', .7, .5)
for x0, y0, high, lean in ((-1.10, .30, 2.5, -.10), (-1.17, .12, 1.9, -.2), (-1.02, .50, 2.0, .06), (-1.22, .34, 1.5, -.3), (1.04, .62, 1.7, .12), (1.10, .48, 2.2, .2)):
    x, y = POND[0] + POND[2] * x0, POND[1] + POND[3] * y0; z = float(ground(x, y)); way_ = lambda q: (lean * high * q * q, 0, high * q)
    stalk = people.shape(people.rod([way_(q) for q in np.linspace(-.1, 1.08, 9)], np.linspace(.075, .035, 9)), rush, .025, .006, .3, 1); head = people.shape(people.rod([way_(.74), way_(.94)], .15), brown, .025, .012, .2, 2); blade = people.shape(people.rod([(.1, 0, -.1), (-lean * 1.2 + .15, 0, high * .45), (-lean * 2.5 + .3, .1, high * .78)], [.1, .085, .02]), rush, .025, .006, .3, 3)
    for me in (stalk, head, blade): put(me, (x, y, z)).name = 'jetty'

# ---- Trees, bushes, grass and flowers ----
greens = [clay(c, 1, 1.5) for c in ('#2f7a60', '#287058', '#4fa58f', '#5bb09b')]
cone = [(0, .42), (.8, .43), (1.0, .56), (1.03, .8), (.96, 1.5), (.82, 2.4), (.66, 3.3), (.5, 4.1), (.36, 4.55), (.2, 4.78), (0, 4.86)]
tiers = [(0, .42), (.8, .43), (1.04, .55), (1.04, .75), (.86, 1.3), (.6, 1.78), (.56, 1.86), (.8, 1.9), (.92, 2.05), (.88, 2.3), (.7, 2.8), (.5, 3.16), (.48, 3.24), (.66, 3.28), (.74, 3.42), (.68, 3.75), (.5, 4.3), (.3, 4.68), (0, 4.82)]
stem = [lathe([(.25, -.8), (.21, .3), (.23, .6)], g) for g in greens]
shapes = [[[pressed(lathe(p, g, wobble=.03, seed=i * 9 + j), .06, .75, .05, i * 9 + j) for j in range(3)] for g in greens] for i, p in enumerate((cone, tiers))]
def tree(u, y, size, kind):
    x = at_k(u, y); where = (x, y, highest(x, y) - .05); turn = (rng.normal(0, .02), rng.normal(0, .025), rng.uniform(0, 6)); shade = rng.integers(2) + (2 if y > 58 else 0); wide = size * rng.uniform(1, 1.18)
    put(stem[shade], where, turn, size); put(shapes[kind][shade][rng.integers(3)], where, turn, (wide, wide, size))
forest = [(24, 46, 1.16, 0), (74, 49, .92, 1), (112, 50, .7, 0), (262, 64, .86, 1), (296, 65, 1.0, 0), (332, 65, .7, 0), (398, 62, .5, 1), (430, 98, .72, 0), (458, 99, .9, 1), (482, 98, .66, 0), (640, 82, .6, 1), (664, 83, .46, 0), (905, 98, .7, 0), (932, 99, .86, 1),
          (1060, 64, .74, 0), (1094, 65, 1.05, 1), (1130, 65, .84, 0), (1196, 62, .56, 1), (1318, 50, .74, 1), (1356, 49, 1.0, 0), (1404, 46, 1.24, 1), (1300, 82, .7, 0), (1322, 83, .56, 1), (150, 82, .66, 0), (172, 83, .5, 1)]
for u, y, size, kind in forest: tree(u if not TALL else 20 + (u - 18) * .51, y, size, kind)
white = clay('#fffdf7', .5, 1.4); petals = heap([(cos(a) * .62, sin(a) * .62, 0, .34) for a in np.linspace(0, 2 * pi, 7, endpoint=False)], white, .02, .5, .05, 3); core = heap([(0, 0, .12, .36)], clay('#ffc21f', .5), .02, .4, .04, 4)
def daisy(u, y, size): x = at_k(u, y); at = (x, y, highest(x, y) + size * .75); turn = (rng.uniform(.75, 1.05), 0, rng.uniform(-.4, .4)); put(petals, at, turn, (size, size, size * .62)); put(core, at, turn, size)
for u, y, size in ([(26, 27, .23), (110, 33, .25), (408, 26, .22), (432, 38, .24), (500, 24.6, .2), (566, 44, .26), (720, 23.6, .2), (822, 43, .26), (930, 25, .21), (1010, 39, .25), (1046, 26.6, .22), (1410, 26, .23), (1330, 34, .25), (330, 42, .26), (1196, 43, .26), (180, 45, .28)] if not TALL else
                   [(24, 31, .22), (120, 40, .25), (262, 24, .17), (330, 26, .18), (378, 23.4, .16), (470, 25, .18), (300, 43, .25), (500, 42, .25), (640, 38, .24), (742, 32, .22), (215, 36, .23)]): daisy(u, y, size)

# ---- A little jetty in the yellow of the slide ----
yellow, orange = clay('#ffc62b', .6, 1), clay('#ff9233', .6, 1); jx, jy = POND[0] + POND[2] * (.80 if not TALL else .62), POND[1] + POND[3] * .52; way = np.array((-1, -.16)); way /= np.linalg.norm(way)
for k in range(6):
    c = np.array((jx, jy)) + way * (k * .5 - .55); me = pressed(plate(board(-.74, -.215, .74, .215).buffer(-.08).buffer(.08), .17, .07, yellow), .02, .5, .04, 70 + k); put(me, (c[0], c[1], .62 + .012 * (k % 2)), (0, 0, pi / 2 + np.arctan2(way[1], way[0]) + .03 * (-1) ** k), .92).name = 'jetty'
post = lathe([(0, -1.0), (.15, -.98), (.14, .9), (.15, .97), (0, 1.02)], orange, wobble=.05)
for k in (-.3, 1.8):
    for q in (-.62, .62): c = np.array((jx, jy)) + way * k + np.array((-way[1], way[0])) * q; put(post, (c[0], c[1], -.02), (0, 0, 0), .92).name = 'jetty'

# ---- The boy and the grandmother ----
places = {'boy': (150, 24.6, .95), 'gran': (612, 24.6, .85)} if TALL else {'boy': (196, 24.4, 1.14), 'gran': (1236, 25.2, 1.04)}
def person(who, take):
    u, y, size = places[who]; x = at_k(u, y); return people.stand(who, people.poses(who)[take], Matrix.Translation((x, y, float(ground(x, y)) - .04)) @ Matrix.Rotation(radians(people.SEAT[who]['turn']), 4, 'Z') @ Matrix.Scale(size, 4))

# ---- The sun and the clouds, up in the sky ----
def sky(what, take=0):
    y = 40; at = (0, y, UP + (HORIZON - 100) / FOCUS * y); g = np.random.default_rng(take)
    if what == 'sun':
        gold, ray = clay('#ffc928', .8, 1.6), clay('#ffd84f', .5, 1.2); new = [put(pressed(blob(gold), .05, .8, .05, take), at, (0, take, 0), 1.0)]
        for k in range(12):
            b = 2 * pi * k / 12 + .1; long = (1.95 if (k + take) % 2 else 1.72) + g.uniform(-.03, .03); line = np.array([(cos(b) * q + g.normal(0, .008), 0, sin(b) * q + g.normal(0, .008)) for q in np.linspace(1.32, long, 12)]); new.append(put(roll(line, .085, ray, .012, .3, .03, k + take), at))
        return new
    white = clay('#fffdf7', .7, 1.5); shape = {'a': [(-2.1, 0, -.1, .85), (-1.1, .1, .45, 1.1), (.35, 0, .75, 1.35), (1.6, 0, .2, 1.0), (2.45, 0, -.2, .7), (.2, -.3, -.2, .95), (-.9, -.2, -.25, .8)], 'b': [(-1.35, 0, 0, .75), (-.2, 0, .45, 1.1), (1.1, 0, .1, .85), (.2, -.2, -.2, .7)],
        'c': [(-2.5, 0, -.25, .62), (-1.6, 0, .1, .9), (-.5, .1, .1, .85), (.55, 0, .55, 1.15), (1.7, 0, .0, .85), (2.5, 0, -.25, .55), (.1, -.25, -.3, .75)]}[what[-1]]
    puffed = [(x + .03 * sin(2.1 * take + k), y, z + .035 * sin(2.1 * take + 2 * k), r * (1 + .035 * sin(2.1 * take + 1.7 * k))) for k, (x, y, z, r) in enumerate(shape)]      # kneaded a little between two takes
    return [put(heap(puffed, white, .07, .8, .07, len(shape)), at, (0, 0, 0), .8)]

if '--parts' not in sys.argv:
    seats = [(150, 248, 334), (623, 248, 334)] if TALL else [(199, 204, 363), (1233, 205, 350)]
    for who, (x, top, width) in zip(('boy', 'gran'), seats):
        puppet(who, x / WIDE, top / HIGH_K, width * 1.26 / HIGH_K, 20)(0)
    if '--splash' in sys.argv: [bpy.data.objects.remove(o) for o in still]; water.splash(int(next((f.split('=')[1] for f in sys.argv if f.startswith('--take=')), 7)))
    scene.render.filepath = out; bpy.ops.render.render(write_still=True); sys.exit()

# ---- The parts for the page ----
def area(l, t_, r_, b_):
    q = scene.render; q.use_border = q.use_crop_to_border = True; q.border_min_x, q.border_max_x, q.border_min_y, q.border_max_y = l / WIDE, r_ / WIDE, 1 - b_ / HIGH_K, 1 - t_ / HIGH_K
def shot(name, seen, where=None, scale=1, samples=SAMPLES):
    """One picture of only these things; the rest still throws its light and shadow on them."""
    for o in scene.objects:
        if o.type in ('MESH', 'CURVE'): o.visible_camera = o in seen
    area(*(where or (0, 0, WIDE, HIGH_K))); scene.render.resolution_x, scene.render.resolution_y = round(W * scale), round(W * scale * HIGH_K / WIDE); scene.cycles.samples = samples
    scene.render.filepath = f'{out}{"tall-" if TALL else ""}{name}.png'; bpy.ops.render.render(write_still=True)
things = {o for o in scene.objects if o.type in ('MESH', 'CURVE')}; land = [o for o in things if o.name.startswith(('land', 'jetty')) or o.name.startswith('roll') and o.location.length == 0]
asked = next((f.split('=')[1].split(',') for f in sys.argv if f.startswith('--jobs=')), ['scene', 'boy', 'gran', 'calm', 'splash', 'sky'])
box = {'boy': (60, 240, 380, 690), 'gran': (1100, 240, 1400, 690)}; bath, low = ((190, 250, 570, 640), (190, 446, 570, 640)) if TALL else ((440, 220, 1010, 610), (440, 430, 1010, 610))
for job in asked:
    if job == 'scene':
        # CSS anchors the shadows to the new seated figures at each breakpoint.
        shot('scene', things)
    elif job in places:
        far = [o for o in things if o.name.startswith(('lathe', 'hill')) or o.location.y > 45]; scene.render.use_persistent_data = True
        for o in far: o.hide_render = True                  # nothing back there shines on them
        for o in land: o.is_holdout = True                  # the grass hides what is in the ground
        for take in range(14):
            if os.path.exists(f'{out}{job}-{take}.png'): continue
            had = set(scene.objects); person(job, take); new = set(scene.objects) - had; shot(f'{job}-{take}', new | set(land), box[job]); [bpy.data.objects.remove(o) for o in new]
        for o in far: o.hide_render = False
        for o in land: o.is_holdout = False
    elif job in ('calm', 'splash'):
        first, last = (int(v) for v in next((f.split('=')[1] for f in sys.argv if f.startswith('--takes=')), '0-99').split('-'))
        for o in still: o.hide_render = True
        for o in land: o.is_holdout = True
        for i in range(first, min(last + 1, pond.CALM if job == 'calm' else len(pond.TIMES))):
            if os.path.exists(f'{out}{"tall-" if TALL else ""}{job}-{i}.png'): continue
            new = water.calm(i) if job == 'calm' else water.splash(i); shot(f'{job}-{i}', set(new) | set(land), low if job == 'calm' else bath); [bpy.data.objects.remove(o) for o in new]
        for o in land: o.is_holdout = False
        for o in still: o.hide_render = False
    else:
        for name, takes, where in (('sun', 4, (600, 0, 840, 220)), ('cloud-a', 3, (560, 0, 880, 200)), ('cloud-b', 3, (560, 0, 880, 200)), ('cloud-c', 3, (560, 0, 880, 200))):
            for take in range(takes):
                if os.path.exists(f'{out}{name}-{take}.png'): continue
                new = sky(name, take); shot(f'{name}-{take}', set(new), where, 1.6); [bpy.data.objects.remove(o) for o in new]
