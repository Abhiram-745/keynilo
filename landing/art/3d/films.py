"""The films on the feature cards of the landing page, 15 takes a second: the puppy (Live checks), the two houses with the zip line (Family alerts) and the
   lock (Never shared). Every card has a landscape in its own colour. python films.py folder/ dog|houses|lock all|0,10 [width] [samples]; then python art/films.py folder/"""
from math import cos, hypot, pi, radians, sin
import bpy
import numpy as np
from cards import C, M, UP, add, asked, board, bubble, camera, core, dough, ease, heart, hook, lamp, leaf, logo, many, message, move, out, petals, scene, spin, what
from dough import clay, pressed, srgb
from kit import blob, grid_faces, heap, lathe, mesh, plate, put, roll, speckled
from mathutils import Matrix, Vector
from people import arc, ball, cut, melt, only, rod, shape, half
from scipy.interpolate import PchipInterpolator
from shapely.geometry import LineString, Point, Polygon, box

FPS = 15
def keys(*pairs): t, v = zip(*pairs); return PchipInterpolator(t, v)
def follow(target, seconds, hertz, damp):
    """Something soft that hangs behind what it follows, swings over and settles. Goes round without a jump."""
    n = 240; w = 2 * pi * hertz; x, v, trace = float(target(0)), 0., []
    for lap in range(2):
        trace = []
        for i in range(round(seconds * n)): trace.append(x); v += (w * w * (float(target(i / n)) - x) - 2 * damp * w * v) / n; x += v / n
    return lambda t: float(np.interp(t % seconds * n, np.arange(len(trace)), trace))

# ---- The land: rolling hills with a velvet top, all in the colour of the card ----
LAND = {'yellow': ('#e08a12', '#ffd257', '#ffe08a', '#f3b32c', ('#d9780f', '#e68c1a', '#f0a835', '#f4b548')), 'pink': ('#e04b8c', '#ff9fc4', '#ffc2da', '#f27aac', ('#c93473', '#d94a85', '#ec78a8', '#f08db6')),
        'lilac': ('#7a55dc', '#bda6fb', '#d3c6ff', '#9b7cf0', ('#6440c8', '#7350d6', '#9478ea', '#a48cf0')), 'blue': ('#1636b4', '#4a78f6', '#5f8af8', '#2c57e0', ('#142c9a', '#1c39b0', '#2f55dc', '#3c63e6'))}
CONE = [(0, .42), (.8, .43), (1.0, .56), (1.03, .8), (.96, 1.5), (.82, 2.4), (.66, 3.3), (.5, 4.1), (.36, 4.55), (.2, 4.78), (0, 4.86)]
TIERS = [(0, .42), (.8, .43), (1.04, .55), (1.04, .75), (.86, 1.3), (.6, 1.78), (.56, 1.86), (.8, 1.9), (.92, 2.05), (.88, 2.3), (.7, 2.8), (.5, 3.16), (.48, 3.24), (.66, 3.28), (.74, 3.42), (.68, 3.75), (.5, 4.3), (.3, 4.68), (0, 4.82)]
def land(colour, front, hills, trees, daisies, flat=lambda x, y: 0):
    dark, light, mist, fleck, woods = LAND[colour]; lawn = speckled(dark, light, .8, 1, 14, (5, 24, .6, mist), fleck)
    level = lambda x, y: front(x, y) + .012 * np.sin(2 * x + np.sin(y)) * np.sin(1.4 * y); grounds = [level]
    def field(f, a, b): X, Y = np.meshgrid(np.linspace(-24, 24, 260), np.linspace(a, b, 120)); put(mesh('land', np.stack([X, Y, f(X, Y)], -1).reshape(-1, 3), grid_faces(*X.shape), lawn))
    field(level, -11, 24)
    for x0, y0, h, w in hills:
        f = lambda x, y, x0=x0, y0=y0, h=h, w=w: front(x, y) * .3 + (h + 2) * np.exp(-((x - x0) / w) ** 2 - ((y - y0) / 4.6) ** 2) - 2; grounds.append(f); field(f, y0 - 6, y0 + 6)
    top = lambda x, y: max(float(f(x, y)) for f in grounds); g = np.random.default_rng(4); wood = [clay(c, 1, 1.5) for c in woods]
    for i, (x, y, size) in enumerate(trees):
        m = wood[i % 2 + 2 * (y > 9)]; at = (x, y, top(x, y) - .03); a = (0, g.uniform(-.05, .05), g.uniform(0, 6)); put(lathe([(.25, -.8), (.21, .3), (.23, .6)], m), at, a, size)
        put(pressed(lathe(TIERS if i % 3 == 1 else CONE, m, wobble=.03, seed=i), .055, .75, .05, i), at, a, size)
    for x, y, r in daisies: at = (x, y, top(x, y) + .7 * r); put(petals, at, (1.0, 0, .1), (r, r, r * .62)); put(core, at, (1.0, 0, .1), r)
    return top
def disc(at, r, thick, material): return add(blob(material), at @ Matrix.Diagonal((r, r, thick, 1)))

def dog():
    """The puppy sniffs at a friendly message and lets it go by. When a scam drops in, its ears go up and it barks it away."""
    from dog import Dog
    camera(12, 12, (0, 0, 3.9), 11, 34); T = 6.0
    front = lambda x, y: .12 * np.sin(x * .8 + y * .4) + .08 * np.cos(x * .76 - y * .77)
    top = land('yellow', front, [(-8, 16, 3.2, 9), (3, 19, 2.6, 9), (12, 16, 3.4, 9), (-6, 7.5, 1.6, 5.2), (1.5, 10.5, 1.9, 5.2), (7.6, 7.8, 2.0, 5)],
               [(-6.6, 7, .6), (-5.7, 7.4, .42), (-7.9, 16, .42), (4.9, 8, .4), (5.8, 7.6, .62), (6.7, 8, .44), (.6, 10.4, .4), (1.4, 10.4, .5)],
               [(-5.2, -1.9, .25), (-4.5, -1.4, .17), (-4.9, 2.3, .18), (.35, -3.0, .22), (.95, -2.7, .15), (4.9, -2.2, .24), (4.6, 1.6, .18), (2.4, 2.4, .15)])
    pup = Dog(); at = move(-1.75, .2, top(-1.75, .2) - .06) @ spin(47, 'Z') @ Matrix.Scale(1.36, 4); floor = top(2.9, -.9)
    ok, bad = 1.0, 3.0; bark = (3.95, 4.5)                                              # when they land; when it barks
    barks = lambda t: max([sin(pi * min(1, (t - b) / .3)) if 0 < t - b < .3 else 0 for b in bark])
    alert = keys((0, 0), (2.85, 0), (3.12, 1), (4.7, 1), (5.2, 0), (T, 0)); ears = follow(alert, T, 3.0, .38)
    nose = keys((0, 0), (.9, 0), (1.35, 1), (1.85, 1), (2.2, 0), (T, 0)); follow_ = keys((0, 0), (1.9, 0), (2.35, 1), (3.0, .15), (3.2, 0), (4.6, 0), (5.0, .5), (5.6, 0), (T, 0))
    tense = keys((0, 0), (2.9, 0), (3.2, 1), (4.75, 1), (5.15, 0), (T, 0)); lean = keys((0, 0), (3.2, 0), (3.45, 1), (3.8, 1), (3.95, .2), (T, 0))
    pant = keys((0, 1), (.8, 1), (1.1, .0), (2.4, 0), (2.75, .5), (3.0, 0), (5.0, 0), (5.35, 1), (T, 1))
    def fall(t, land_):
        """How high above the grass, and how much it is squashed."""
        g, d = 26, t - land_
        if d < 0: return .5 * g * d * d + 0, 1 + min(.12, -d * .4) * (d > -.4)
        high = 0
        for v in (3.4, 1.3):
            long = 2 * v / g
            if d < long: high = v * d - .5 * g * d * d; break
            d -= long
        q = t - land_; return high, 1 - .24 * np.exp(-q * 9) * cos(q * 26)
    def take(i):
        t = i / FPS; new = []; b = barks(t); sniff = nose(t); quick = .05 * sniff * sin(2 * pi * 4 * t); happy = 1 - tense(t); e = ears(t)
        flap = follow_.__call__(t); panting = pant(t); swing = b * .22
        new += [o for o in pup.pose(look=(-3 + 30 * sniff - 16 * b - 5 * tense(t) + 1.2 * panting * sin(2 * pi * 2.5 * t), 13 * lean(t) + 3 * sin(2 * pi * t / T) * happy, -26 + 22 * sniff + 12 * flap + 18 * tense(t)),
                                    ears=(min(1.1, max(-.05, e * .86 - swing + .06 * sniff)), min(1.1, max(-.05, e * .8 - swing + .12 * lean(t)))), wag=(30 * happy + 3) * sin(2 * pi * 2.5 * t), up=24 + 26 * tense(t),
                                    mouth=max(.6 * panting + .12 * panting * sin(2 * pi * 5 * t), 1.6 * b), tongue=panting, blink=max([np.exp(-((t - k) / .055) ** 2) for k in (.45, 2.35, 5.45)] + [.3 * b]),
                                    breath=sin(2 * pi * 2.5 * t) * panting + 1.6 * b, nod=.55 * sniff + quick + .55 * b - .25 * tense(t) * (1 - b), down=8 * sniff + 5 * b - 2.5 * tense(t))]
        for o in new: o.matrix_world = at
        for land_, colour, kind in ((ok, 'cyan', 'heart'), (bad, 'red', 'hook')):
            if t < land_ - .75: continue
            high, squash = fall(t, land_); x, y, z, a, tilt = 2.98, -.9, 0, 0, 0; q = t - land_; tilt = 9 * np.exp(-max(0, q) * 5) * sin(max(0, q) * 17 + 1.2) if q > 0 else 9
            if land_ == ok and t > 1.95:                                             # it hops on, out of the picture
                u = (t - 1.95) / .42; k = int(u); f = u - k; x += 1.25 * u; z = .95 * 4 * f * (1 - f); squash = 1 + .1 * sin(pi * f) - .16 * max(0, 1 - 8 * min(f, 1 - f)); tilt = -9 * sin(2 * pi * f)
                if x > 8: continue
            if land_ == bad and t > bark[0]:                                       # the first bark pushes it back, the second one blows it away
                u = t - bark[0] - .06
                if u > 0: x += .75 * (1 - np.exp(-u * 7)); z += max(0, 2.6 * u - 11 * u * u); tilt = -16 * sin(min(1, u / .5) * pi) * np.exp(-u * 1.5)
                u = t - bark[1] - .06
                if u > 0: x += 5.6 * u; z += max(0, 5.2 * u - 6.5 * u * u); a = -300 * u; tilt = 0
                if x > 8.5: continue
            size = 1.12; new += message(colour, kind, move(x, y, floor + .74 * size * squash + .5 * size * (squash > 0) + high + z - .5) @ spin(-14, 'Z') @ spin(tilt - a * -1 if a else tilt, 'Y') @ Matrix.Diagonal((1 / squash ** .5, 1, squash, 1)), size)
        return new
    return take, round(T * FPS)

def cottage(at, walls, roof, door, trim):
    """A round-cornered cottage with a roof of thick shingles. Returns the window panes, the door's hinge and the top of its chimney."""
    front = Polygon([(-1.62, 0), (-1.62, 2.3), (0, 3.72), (1.62, 2.3), (1.62, 0)]); wall = clay(walls, .8, 1.3); many([(board(front, 2.7, .26, wall, .045), UP)], at)
    a = np.arctan2(1.42, 1.62); long = 2.34; tile = [dough(plate(box(-.29, -.32, .29, .36).buffer(-.16).buffer(.2, 10), .17, .075, m), .012, .3, .028) for m in (clay(roof[0], .5, .7), clay(roof[1], .5, .7), clay(roof[2], .5, .7))]; g = np.random.default_rng(len(walls) + int(roof[0][1:3], 16))
    many([(board(box(.93, 2.0, 1.4, 4.42).buffer(-.04).buffer(.06), .56, .13, 'red', .03), move(0, .35, 0) @ UP), (board(box(.83, 4.3, 1.5, 4.6).buffer(.03), .76, .13, 'cream'), move(0, .35, 0) @ UP)], at)
    for s in (-1, 1):
        lie = at @ move(0, 0, 3.92) @ Matrix(((s * cos(a), 0, s * sin(a), 0), (0, 1, 0, 0), (-sin(a), 0, cos(a), 0), (0, 0, 0, 1)))           # x runs down the slope, z out of it
        many([(board(box(0, -1.62, long - .1, 1.62), .2, .08, clay(roof[0], .5, .7), .01), move(0, 0, -.12))], lie)
        for r in range(6):
            for k in range(8 if r % 2 else 7):
                y = (k - (3.5 if r % 2 else 3)) * .5
                if abs(y) > 1.76: continue
                many([(tile[g.integers(3)], move(long - .22 - r * .39, y, .03) @ spin(-7 + g.uniform(-2, 2), 'Y') @ spin(90 + g.uniform(-5, 5), 'Z') @ spin(180, 'X') @ spin(180, 'Z') @ Matrix.Scale(1.02, 4))], lie)
    add(roll(np.array([(0, y, 3.98) for y in np.linspace(-1.9, 1.9, 30)]), .19, clay(roof[1], .6, .7), .02, .4, .035, 5), at)
    edge = clay(trim, .5, .7); panes = []
    ring = dough(lathe([(.36, -.1), (.52, -.1), (.55, 0), (.5, .1), (.38, .1), (.34, 0), (.36, -.1)], edge), .008, .3, .024); bar = plate(box(-.045, -.4, .045, .4), .1, .04, edge)
    for x, z, k in ((.82, 1.42, 1), (0, 2.72, .72)): w = at @ move(x, -1.38, z) @ UP @ Matrix.Scale(k, 4); many([(ring, move(0, 0, .03)), (bar, move(0, 0, .06)), (bar, move(0, 0, .06) @ spin(90, 'Z'))], w); panes.append(w)
    shut = board(box(-.16, -.42, .16, .42).buffer(-.05).buffer(.07), .12, .05, clay(door, .6, .7), .012); many([(shut, move(s * .74, 0, .02) @ spin(s * -6, 'Y')) for s in (-1, 1)], panes[0])
    many([(board(box(-.62, -.13, .62, .13).buffer(-.04).buffer(.08), .34, .11, clay('#b06a3c', .7, .7), .015), move(.82, -1.52, .72) @ UP)], at)
    for k in range(5): q = at @ Vector((.36 + .23 * k, -1.62, .96 + .04 * (k % 2))); put(petals if k % 2 else blob(M['orange']), q, (1.1, 0, .2), .13 if k % 2 else .1); 
    for k in range(5): q = at @ Vector((.32 + .25 * k, -1.6, .8)); put(leaf('green'), q, (.1, (k - 2) * .25, 0), .3)
    arch = box(-.46, 0, .46, 1.2).union(Point(0, 1.2).buffer(.46, 24)); many([(board(arch.buffer(.13), .16, .07, edge, .012), move(-.62, -1.35, 0) @ UP), (board(arch, .1, .03, clay('#ffcf5a', 0), .001), move(-.62, -1.44, 0) @ UP)], at)
    leaf_ = board(arch.buffer(-.02), .16, .06, clay(door, .6, .7), .014); many([(board(box(-.7, -.3, .7, .3).buffer(-.1).buffer(.14), .2, .08, clay('#ffe9c7', .6, .7), .02), move(-.62, -1.75, .05))], at)
    knob = blob(M['yellow'])
    def door_(open_): h = at @ move(-1.08, -1.5, 0) @ spin(-open_, 'Z'); return many([(leaf_, move(.46, 0, 0) @ UP), (knob, move(.78, -.12, .72) @ Matrix.Scale(.075, 4))], h)
    return panes, door_, at @ Vector((1.16, .35, 4.65))

def houses():
    """An alert rides down the zip line from Gran's house. The bell at the other house rings, the lights go on, the door opens and hearts come out of the chimney."""
    camera(12.4, 12.4, (0, 0, 4.15), 10, 34); T = 6.4
    front = lambda x, y: .1 * np.sin(x * .8 + y * .4) + 2.0 / (1 + np.exp((x + .35) * 1.7)) * np.exp(-((y - 1.6) / 4.6) ** 2)
    top = land('pink', front, [(-9, 16, 3.4, 9), (2, 19, 2.6, 9), (11, 16, 3.6, 9), (-6, 8.5, 2.3, 5.5), (1.5, 10.5, 1.9, 5.2), (7.6, 8.4, 2.1, 5)],
               [(-6.6, 8, .6), (.0, 9.6, .44), (.75, 9.9, .56), (1.5, 10.2, .4), (6.6, 8, .62), (-9.6, 16, .5), (9, 15, .5), (-.35, 3.6, .3)],
               [(-5.2, -2.6, .25), (-4.6, -2.9, .17), (-.45, -1.4, .22), (.1, -1.75, .15), (5.3, -2.4, .24), (4.8, -2.8, .16), (.7, 2.6, .17), (1.4, -3.4, .2)])
    low = min(top(x, y) for x in (-4.9, -3.2, -1.7) for y in (-1.0, .8, 2.2)); a = move(-3.25, .7, low - .04) @ spin(20, 'Z') @ Matrix.Scale(.98, 4); b = move(3.2, -.35, .02) @ spin(-19, 'Z') @ Matrix.Scale(.98, 4)
    pa, door_a, chim_a = cottage(a, '#fff0d8', ('#1f7a4b', '#2a8d58', '#176640'), '#ee4f42', '#ffc62b'); pb, door_b, chim_b = cottage(b, '#ffe9a6', ('#2f62e6', '#4274f2', '#2551cc'), '#1f7a4b', '#fff2dc')
    for k in range(7): u = k / 6; x, y = -3.2 + .5 * u + 5.1 * u * u, -1.6 - 1.9 * sin(u * pi) ** 1 * .8 - .7 * u; put(blob(clay('#ffe6d2', .8, 1)), (x, y, top(x, y) + .01), (0, 0, k), (.36, .25, .1))
    # the line: a post by each house, and a bell at the end
    wood = clay('#a8623a', .8, .8); foot = Vector((-1.35, -.35, 0)); end = Vector((1.05, -1.35, 0)); foot.z, end.z = top(foot.x, foot.y), top(end.x, end.y)
    P, Q = Vector((-4.75, -1.15, 6.3)), Vector((4.7, -1.5, 5.2))
    P, Q = a @ Vector((-.95, -2.5, 4.45)), b @ Vector((.55, -2.3, 4.8))
    for h, p, x in ((a, P, -.95), (b, Q, .55)): z = (h.inverted() @ p); add(roll(np.array([(z.x, y, z.z + .04) for y in np.linspace(z.y - .12, .2, 24)]), .1, wood, .01, .3, .03, 2), h); disc(move(*p), .17, .17, M['yellow'])
    span = Q - P; run = span.length; drop = .8
    place = lambda u: P + span * u + Vector((0, 0, -drop * 4 * u * (1 - u)))
    # it rolls down for real: gravity along the line, a little drag, and what hangs swings
    n = 480; dt = 1 / n; START, BACK, STOP = .55, 4.7, .865; u, v, th, om, trace = .07, 0., 0., 0., []; hits = []
    for k in range(round(T * n)):
        t = k * dt; old = v
        if t < START: v = 0
        elif t < BACK:
            slope = (place(u + .001) - place(u - .001)); s = slope.normalized(); v += (-15 * s.z - .3 * v) * dt; u += v * dt / run
            if u > STOP and v > 0: u = STOP; hits.append((t, v)); v = -.32 * v
            if abs(v) < .12 and u > STOP - .03 and hits and t > hits[0][0] + .8: v *= .9; u += (STOP - u) * .02
        else: w = ease((t - BACK) / 1.45); w0 = getattr(houses, 'from_', None) or setattr(houses, 'from_', u) or u; new_ = w0 + (.07 - w0) * w; v = (new_ - u) * run / dt; u = new_
        acc = np.clip((v - old) / dt, -60, 60) if t > START else 0; om += (-(9.5 / 1.05) * sin(th) - acc / 1.05 * cos(th) * .55 - 1.1 * om) * dt; th += om * dt; trace.append((u, th))
    ding = hits[0][0]; print('arrives', ding, 'last swing', trace[-1], 'first', trace[0])
    fade = ease; rope = clay('#fff2dc', .3, .5)
    tag = [(board(bubble(2.0, 1.5, -1, .55), .5, .2, clay('#fff6e2', .7, 1.2), .03), move(0, -1.75, 0)), (logo(1.02, .22, 'green'), move(.02, -1.02, .27))]
    hanger = plate(LineString([(0, .06), (0, -.32)]).buffer(.06), .1, .04, wood); wheel = dough(lathe([(0, -.09), (.2, -.09), (.22, -.05), (.15, 0), (.22, .05), (.2, .09), (0, .09)], M['orange']), .004, .2, .02)
    bell = dough(lathe([(0, 0), (.16, -.02), (.27, -.12), (.33, -.36), (.4, -.56), (.55, -.68), (.56, -.76), (.46, -.78), (.3, -.62), (0, -.5)], M['yellow']), .008, .3, .024); clap = blob(M['orange'])
    glass = plate(Point(0, 0).buffer(.42), .08, .03, clay('#5a2a3f', .1)); lit = clay('#ffd64f', .0); bsdf = lit.node_tree.nodes['Principled BSDF']; bsdf.inputs['Emission Color'].default_value = srgb('#ffc93c'); bright = plate(Point(0, 0).buffer(.42), .08, .03, lit)
    lamp_ = bpy.data.lights.new('w', 'POINT'); lamp_.color = (1, .72, .3); lamp_.shadow_soft_size = .4; o = bpy.data.objects.new('w', lamp_); o.location = b @ Vector((-.5, -2.3, 1.2)); scene.collection.objects.link(o)
    many([(bright, Matrix.Identity(4))], pa[0]); many([(bright, Matrix.Identity(4))], pa[1]); door_a(0)
    puff = [heap([(0, 0, 0, .3), (.24, .05, .1, .22), (-.22, 0, .08, .23), (.02, -.05, .24, .24)], clay('#fff6ea', .5, .7), .015, .4, .03, k) for k in range(3)]; love = board(heart, .3, .13, clay('#ee3f4a', .4, .8), .015)
    ringing = lambda t: 0 if t < ding else 34 * np.exp(-(t - ding) * 1.25) * sin(2 * pi * 2.6 * (t - ding)) * fade((T - t) / .6)
    def take(i):
        t = i / FPS; new = []; u, th = trace[min(len(trace) - 1, round(t * n))]; spot = place(u)
        c = bpy.data.curves.new('rope', 'CURVE'); c.dimensions = '3D'; c.bevel_depth, c.bevel_resolution = .05, 4; line = c.splines.new('POLY'); w = np.concatenate([np.linspace(0, u, 24), np.linspace(u, 1, 24)[1:]]); line.points.add(len(w) - 1)
        for q, k in zip(line.points, w):
            part = k / u if k <= u else (1 - k) / (1 - u); a0, len_ = (P, u) if k <= u else (Q, 1 - u); p = a0.lerp(spot, part) + Vector((0, 0, -.55 * len_ * len_ * part * (1 - part))); q.co = (*p, 1)
        c.materials.append(rope); new.append(add(c, Matrix.Identity(4)))
        along = np.degrees(np.arctan2(span.y, span.x)); hold = move(*spot) @ spin(along, 'Z'); spin_ = -u * run / .2; new += many([(wheel, move(0, 0, .15) @ spin(np.degrees(spin_), 'Y') @ UP)], hold)
        hang = hold @ spin(-np.degrees(th), 'Y'); new += many([(hanger, move(0, -.12, .1) @ UP), (hanger, move(0, .12, .1) @ UP)], hang) + many(tag, hang @ move(0, 0, .28) @ UP @ Matrix.Scale(.9, 4))
        r = ringing(t); lag = 0 if t < ding else ringing(max(ding, t - .09)); at = move(*(Q + Vector((0, 0, -.1)))) @ spin(r, 'Y'); new += many([(bell, Matrix.Scale(1.25, 4)), (clap, spin(-lag * .7, 'Y') @ move(0, 0, -1.0) @ Matrix.Scale(.16, 4))], at)
        on = fade((t - ding - .12) / .22) * fade((T - .15 - t) / .5); bsdf.inputs['Emission Strength'].default_value = .5; new += many([(glass if on < .5 else bright, Matrix.Identity(4))], pb[0]) + many([(glass if fade((t - ding - .3) / .2) * fade((T - .3 - t) / .4) < .5 else bright, Matrix.Identity(4))], pb[1]); lamp_.energy = 95 * on
        new += door_b(78 * fade((t - ding - .35) / .55) * (1 + .06 * sin(9 * (t - ding))) * fade((T - .25 - t) / .6) if t > ding else 0)
        for house, start, base in (('a', .0, chim_a), ('b', .5, chim_b)):
            for k in range(8):                                                              # every .8 s one, 2.4 s in the air
                for lap in (0, T):
                    born = start + k * .8; age = t + lap - born
                    if not 0 <= age < 2.3: continue
                    kind = house == 'b' and ding + .25 < born < T - 1.2; s = ease(age / .5) * (1 - ease((age - 1.6) / .7)); p = base + Vector((.28 * sin(1.7 * age + k) * min(1, age) + .12 * age, 0, .1 + .95 * age)); size = (1.25 if kind else .5 + .28 * age) * s
                    if size > .1: new += many([(love if kind else puff[k % 3], (UP if kind else Matrix.Identity(4)))], move(*p) @ spin(14 * sin(2.4 * age + k), 'Y') @ Matrix.Scale(size, 4))
        return new
    return take, round(T * FPS)

def shoot(films):
    take, count = films[what]()
    for i in range(count) if asked == 'all' else range(*map(int, asked.split('-'))) if '-' in asked else map(int, asked.split(',')):
        new = take(i); scene.render.filepath = f'{out}{what}-{i}.png'; bpy.ops.render.render(write_still=True)
        for o in new:
            d, name = o.data, o.name.split('.')[0]; bpy.data.objects.remove(o)
            if name in ('coat', 'skin', 'p'): (bpy.data.hair_curves if name == 'coat' else bpy.data.meshes).remove(d)          # the dog is made anew for every take
if __name__ == '__main__': shoot({'dog': dog, 'houses': houses})
