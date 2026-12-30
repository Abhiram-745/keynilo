"""The water of the hero and all that happens on it: calm waves that never stop, a duck, lily pads, and the scam that falls in. The big waves are worked out as
   waves (they run to the shore and come back), the crown and the drops as water that is thrown and falls. hero.py puts it all into the valley."""
from math import cos, exp, pi, radians, sin
import bpy
import numpy as np
from mathutils import Matrix
from scipy.ndimage import map_coordinates
from dough import clay, srgb
from kit import grid_faces, mesh, plate, put
from people import ball, cut, melt, rod, shape
from shapely.geometry import Point, Polygon
import scam

CALM, SIZE = 16, .815                                     # so many takes of still water, eight a second; how big the scam is down there
TIMES = [0, .045, .09, .135, .18, .23, .28, .34, .4, .46, .53, .6, .68, .76, .84, .92, 1, 1.08, 1.16, 1.24, 1.33, 1.42, 1.51, 1.6, 1.7, 1.8, 1.9, 2, 2.1, 2.2, 2.3, 2.42, 2.54, 2.66, 2.78, 2.9, 3.02, 3.14, 3.28, 3.42, 3.6, 3.8]  # when each take of the splash is
HIT, G = .13, 21                                          # when the bubble (not yet its hook) meets the water
def by_height(m, stops, lo, hi):
    """Water is darker in a hollow and pale on a crest."""
    n, l = m.node_tree.nodes, m.node_tree.links; geo, split, span, ramp = (n.new(f'ShaderNode{k}') for k in ('NewGeometry', 'SeparateXYZ', 'MapRange', 'ValToRGB'))
    l.new(geo.outputs['Position'], split.inputs[0]); l.new(split.outputs['Z'], span.inputs[0]); span.inputs[1].default_value, span.inputs[2].default_value = lo, hi; l.new(span.outputs[0], ramp.inputs[0])
    for i, (z, code) in enumerate(stops): e = ramp.color_ramp.elements[i] if i < 2 else ramp.color_ramp.elements.new(1); e.position, e.color = (z - lo) / (hi - lo), srgb(code)
    l.new(ramp.outputs[0], n['Principled BSDF'].inputs['Base Color']); return m

class Pond:
    def __init__(self, x, y, wide, deep, small=1):
        self.x, self.y, self.wide, self.deep, self.small = x, y, wide, deep, small
        self.water = by_height(clay('#2f9ff0', .3, 1.6), [(-.42, '#1a62bd'), (-.13, '#2684e2'), (-.055, '#3a9ff0'), (.0, '#74c8fa'), (.09, '#a9e2fe'), (.4, '#e6f8ff')], -.5, .5); self.water.node_tree.nodes['Principled BSDF'].inputs['Roughness'].default_value = .42
        self.spray = by_height(clay('#62c4f6', .5, .6), [(-.1, '#57b7f6'), (.6, '#7bcdfa'), (1.5, '#a5e0fd'), (3.2, '#e2f6ff')], -.2, 3.4); self.spray.node_tree.nodes['Principled BSDF'].inputs['Roughness'].default_value = .45
        self.duck_at, self.pads = np.array((-.65 * wide, .06 * deep)), [(np.array(p) * (wide, deep), r, t) for p, r, t in (((.45, -.20), .62, .5), ((.20, .58), .46, 2.2), ((-.28, -.36), .54, 4), ((.66, -.02), .38, 1.2))]
        self.waves = None; self.model()
    # ---- The waves ----
    def still(self, x, y, i):
        """Places are from the middle of the pond. It is the same again after CALM takes."""
        t = 2 * pi * i / CALM; r = np.hypot(x - self.duck_at[0], (y - self.duck_at[1]) * 1.1)
        return -.06 + .046 * np.sin(x * 1.5 + y * .9 - t) + .036 * np.sin(-x * 1.1 + y * 2.1 - t + 1.3) + .018 * np.sin(x * 2.6 - y * 1.7 + 2 * t) + .045 * np.sin(5.2 * r - 2 * t) * np.exp(-((r - 1.1) / .7) ** 2)
    def edge(self, a): return 1.03 + .035 * np.sin(3 * a + 1) + .03 * np.sin(5 * a)
    def storm(self):
        """What the falling scam does to the water, take by take: a hollow, rings that run out, come back from the shore and cross."""
        d = .1; xs, ys = np.arange(-self.wide * 1.15, self.wide * 1.15, d), np.arange(-self.deep * 1.15, self.deep * 1.15, d); X, Y = np.meshgrid(xs, ys); a = np.arctan2(Y / self.deep, X / self.wide)
        inside = np.hypot(X / self.wide, Y / self.deep) < self.edge(a); z, v, h = np.zeros_like(X), np.zeros_like(X), 1 / 240; out = []; t = 0; todo = list(TIMES); c2 = 4.6 ** 2
        def drop(rx, ry): q = (X / rx) ** 2 + (Y / ry) ** 2; g = np.exp(-q) - .5 * np.exp(-q / 2); return g
        big, slim = drop(1.7 * self.small, .9 * self.small), drop(1.5, .6); old = self.scam(0)[2]
        while todo:
            if t >= todo[0] - 1e-9: out.append(z.copy()); todo.pop(0); continue
            lap = sum(np.where(np.roll(inside, s, k), np.roll(z, s, k), z) - z for s, k in ((1, 0), (-1, 0), (1, 1), (-1, 1))) / d ** 2
            v += (c2 * lap - .9 * v) * h
            if HIT < t < HIT + .16: v -= big * 62 * h
            if .5 < t < .68: v += big * 26 * h                                               # the hollow closes
            now = self.scam(t)[2]
            if t > .8 and -1.6 < now < 2: v += slim * (now - old) * 3.6
            old = now; z += v * h; z *= inside; t += h
        self.waves = (xs, ys, d, out)
    def level(self, x, y, take=None, i=0):
        z = self.still(x, y, i)
        if take is None: return z
        xs, ys, d, out = self.waves; a = map_coordinates(out[take], [(np.asarray(y) - ys[0]) / d, (np.asarray(x) - xs[0]) / d], order=1, mode='nearest'); t = TIMES[take]
        return z * min(1, .35 + t / 5.8) + .62 * np.tanh(a / .62) * (1 if t < 3 else (3.9 - t) / .9)
    def surface(self, take=None, i=0):
        R, B = np.meshgrid(np.linspace(0, 1, 120), np.linspace(0, 2 * pi, 240, endpoint=False), indexing='ij'); x, y = self.wide * self.edge(B) * R * np.cos(B), self.deep * self.edge(B) * R * np.sin(B)
        return put(mesh('pool', np.stack([x, y, self.level(x, y, take, i)], -1).reshape(-1, 3), [tuple(f) for f in grid_faces(120, 240, True)], self.water), (self.x, self.y, 0))
    def tilt(self, at, wide, take, i):
        """How something flat lies on the waves: how high, and leaning which way."""
        a, b = np.array([(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)]).T; q = self.level(at[0] + a * wide, at[1] + b * wide, take, i); return np.mean(q), Matrix.Rotation(-np.arctan((q[1] - q[2]) / 2 / wide), 4, 'Y') @ Matrix.Rotation(np.arctan((q[3] - q[4]) / 2 / wide), 4, 'X')
    # ---- What swims ----
    def model(self):
        gold, wing, orange, dark, leaf, leaf2, pink, rose = clay('#ffcb2e', .6, .7), clay('#ffb91f', .6, .6), clay('#ff8126', .5, .4), clay('#2b1a12', 0), clay('#8bd454', .7, .6), clay('#5fbf5a', .7, .6), clay('#ff9ccf', .5, .5), clay('#ff6fb5', .5, .5)
        self.body = [shape(melt(.3, ball((0, 0, .2), (.78, .54, .42)), ball((.36, 0, .32), .42), rod([(-.5, 0, .32), (-.92, 0, .74)], [.26, .09])), gold, .03, .02, .4, 1)] + [shape(melt(.12, ball((-.02, s * .5, .36), (.42, .12, .25)), rod([(-.25, s * .5, .4), (-.6, s * .5, .56)], [.13, .06])), wing, .02, .01, .3, 2) for s in (-1, 1)]
        self.head = [shape(melt(.22, rod([(0, 0, -.1), (.05, 0, .32)], [.32, .27]), ball((.08, 0, .5), (.4, .37, .37))), gold, .025, .014, .35, 3), shape(melt(.05, ball((.5, 0, .44), (.24, .2, .062)), ball((.45, 0, .37), (.18, .15, .05))), orange, .014, .005, .2, 4)] + [shape(ball((.31, s * .245, .585), (.062, .05, .078)), dark, .009, 0) for s in (-1, 1)] + [shape(ball((.352, s * .275, .615), .019), clay('#ffffff', 0), .004, 0) for s in (-1, 1)]
        self.leaves = [plate(Point(0, 0).buffer(1, 48).difference(Polygon([(0, .1), (.75, 1.2), (1.4, .5)]).buffer(.04)).buffer(-.08).buffer(.08), .16, .07, m) for m in (leaf, leaf2)]
        self.flower = [shape(melt(.03, *[rod([(cos(a) * .1, sin(a) * .1, .05), (cos(a) * r, sin(a) * r, h)], [.1, .13]) for a in np.linspace(q, q + 2 * pi, n, endpoint=False)]), m, .02, .005, .2, n) for m, n, r, h, q in ((pink, 8, .42, .16, 0), (rose, 6, .27, .33, .4))] + [shape(ball((0, 0, .26), .13), clay('#ffd23c', .5, .3), .015, .006, .1)]
        self.parts = scam.build(None); [bpy.context.scene.collection.objects.unlink(o) for o in self.parts]
    def place(self, me, m): o = bpy.data.objects.new('swims', me); o.matrix_world = m; bpy.context.scene.collection.objects.link(o); return o
    def life(self, take=None, i=0):
        """The duck and the leaves, on the water as it is now."""
        new = []; here = Matrix.Translation((self.x, self.y, 0)); t = 2 * pi * i / CALM
        # Calm, it paddles on the spot and looks round once. When something falls in it starts, looks up, rides the waves and shakes its head.
        size, s = 1.12 * self.small, 0 if take is None else TIMES[take]; far = lambda a, b: max(0, min(1, (s - a) / (b - a))); hump = lambda a, b, c_, d: (lambda p, q: p * p * (3 - 2 * p) * (1 - q * q * (3 - 2 * q)))(far(a, b), far(c_, d))
        shy = 0 if take is None else hump(HIT, .3, 2.2, 3.5)
        for k, (at, r, turn) in enumerate(self.pads):
            at = at * (1 + .32 * shy * (.8 - np.hypot(*(at / (self.wide, self.deep)))) / .5); z, lean = self.tilt(at, r * .7, take, i); m = here @ Matrix.Translation((at[0], at[1], z + .05)) @ lean; new.append(self.place(self.leaves[k % 2], m @ Matrix.Rotation(turn + .05 * sin(t + k), 4, 'Z') @ Matrix.Scale(r, 4)))
            if k in (0, 2): new += [self.place(me, m @ Matrix.Translation((-.1 * r, .1 * r, .06)) @ Matrix.Scale(.8 if k else .95, 4)) for me in self.flower]
        z, lean = self.tilt(self.duck_at + (-.35 * shy, 0), .75, take, i); look = .5 * max(0, sin(t)) ** 2
        up, side, flap = -.42 * (0 if take is None else hump(0, .12, .5, .9)) + .06 * sin(2 * t), look * (1 if take is None else far(3, 3.8)) + (0 if take is None else .5 * sin((s - 2.1) * 17) * hump(2.1, 2.2, 2.5, 2.8)), 0 if take is None else hump(HIT, .22, .7, 1.1) * (.75 + .35 * sin(s * 34))
        m = here @ Matrix.Translation((self.duck_at[0] - .35 * shy, self.duck_at[1], z + .02 + .1 * flap)) @ lean @ Matrix.Rotation(radians(-32) + .06 * sin(t), 4, 'Z') @ Matrix.Rotation(-.2 * flap, 4, 'Y') @ Matrix.Scale(size, 4)
        new.append(self.place(self.body[0], m)); new += [self.place(me, m @ Matrix.Translation((.2, k * .42, .45)) @ Matrix.Rotation(k * .95 * flap, 4, 'X') @ Matrix.Translation((-.2, -k * .42, -.45))) for me, k in zip(self.body[1:], (-1, 1))]
        return new + [self.place(me, m @ Matrix.Translation((.44, 0, .66)) @ Matrix.Rotation(side, 4, 'Z') @ Matrix.Rotation(up, 4, 'Y')) for me in self.head]
    # ---- The scam and the water it throws up ----
    def scam(self, t):
        """Across, how it is turned over, and how high its middle is: it plunges in, shoots up again, rocks, and goes under for good."""
        if t < HIT: return 0, -208 - 60 * t, 3.3 - 15 * t
        if t < .98: k = t - HIT; return 0, -216 - 14 * sin(k * 3.2), 1.35 - 15 * k * exp(-2.4 * k) - 1.1 * k if k < .42 else max(-2.7, 1.35 - 15 * k * exp(-2.4 * k) - 1.1 * k)
        k = t - .98; low = 1.35 - 15 * .85 * exp(-2.04) - .935
        z = low + (.2 - low) * (1 - exp(-7.5 * k) * cos(k * 6.6)) + .2 * exp(-1.0 * k) * sin(k * 7)
        return .16 * sin(k * 2.6), -212 + 24 * exp(-.9 * k) * sin(k * 6.4), z - 2.6 * max(0, k - 1.35) ** 1.7
    def crown(self, take):
        t = TIMES[take] - HIT; f = self.small; g = np.random.default_rng(11); parts = []
        if t <= 0: return None
        n = 15; turns = np.sort((np.arange(n) + g.uniform(-.32, .32, n)) / n * 2 * pi); tall = g.uniform(.62, 1.12, n)
        if t < 1.02:
            grow = lambda q: 1 - np.exp(-3.4 * q); rx, ry = lambda q: f * (1.7 + .62 * grow(q)), lambda q: f * (.6 + 1.05 * grow(q)); rise = lambda q: max(.0, 9.6 * q - G / 2 * q * q) * f
            fine = np.linspace(0, 2 * pi, 361); lobes = sum(h * np.exp(-((np.angle(np.exp(1j * (fine - a)))) / .1) ** 2) for a, h in zip(turns, tall)); H = rise(t)
            if H > .05:
                def wall(p):
                    a = np.arctan2(p[..., 1] / ry(t), p[..., 0] / rx(t)); u = np.clip(p[..., 2] / max(H, .3), 0, 1.4); there = np.hypot(p[..., 0] / rx(t), p[..., 1] / ry(t)); far = np.hypot(rx(t) * np.cos(a), ry(t) * np.sin(a))
                    top = H * (.40 + .09 * np.sin(2 * a + 1) + .05 * np.sin(3 * a) + .56 * np.interp(a % (2 * pi), fine, lobes)); w = np.abs(there - 1 - .36 * u ** 1.5 - .02 * np.sin(5 * a + 9 * t)) * far * .9 - (.21 * np.clip(1 - p[..., 2] / np.maximum(top, .05), 0, 1) ** .7 + .06); e = p[..., 2] - top; h = np.maximum(.16 - np.abs(w - e), 0) / .16; return np.maximum(w, e) + h * h * .16 / 4
                wall.box = (np.array((-rx(t) * 1.7, -ry(t) * 1.7, -.25)), np.array((rx(t) * 1.7, ry(t) * 1.7, H * 1.15 + .1))); parts.append(wall)
        # Each point of the crown throws two or three drops; as long as one is near, a neck of water holds it.
        g = np.random.default_rng(5)
        for a, h in zip(turns, tall):
            for k in range(3):
                t0 = .07 + .13 * k + g.uniform(0, .07); r = f * g.uniform(.085, .19) * (1 - .12 * k); push = g.uniform(.85, 1.25); q = t - t0
                if q <= 0: continue
                rx0, ry0, H0 = f * (1.7 + .62 * (1 - exp(-3.4 * t0))) * 1.2, f * (.6 + 1.05 * (1 - exp(-3.4 * t0))) * 1.25, f * max(0, 9.6 * t0 - G / 2 * t0 * t0) * (.4 + .56 * h)
                vz = (9.6 - G * t0) * f * (.55 + .5 * h) * push + 1.2; vr = f * 2.9 * exp(-3.4 * t0) * push + 1.1; p = np.array((cos(a) * (rx0 + vr * q), sin(a) * (ry0 + vr * q), H0 + vz * q - G / 2 * q * q))
                if p[2] < .02: continue
                v = np.array((cos(a) * vr, sin(a) * vr, vz - G * q)); back = v / max(np.linalg.norm(v), .1); parts.append(rod([p - back * r * min(1.6, np.linalg.norm(v) * .16), p], [r * .55, r]))
        # The hollow closes and shoots up as a column that breaks into drops.
        q = t - .5
        if 0 < q < .85:
            h = f * (8.4 * q - G / 2 * q * q)
            if h > .05: z = np.linspace(-.15, h, 9); parts.append(rod([(.05 * sin(3 * b), .03 * sin(4 * b), b) for b in z], f * np.array([.62, .44, .31, .24, .2, .18, .19, .22, .2]) * (1 - .2 * q)))
            for v, r in ((9.6, .2), (10.7, .13), (11.6, .09)):
                z = f * (v * q - G / 2 * q * q)
                if z > .1: parts.append(ball((.06 * sin(v * 9) + .5 * q * sin(v), 0, z), f * np.array((r, r, r * 1.2))))
        t = TIMES[take]
        if t > 2.6:                                                                           # its last air
            for k in range(7):
                q = (t - 2.62 - .13 * k) / .3
                if 0 < q < 1: r = .06 + .13 * sin(pi * q) * g.uniform(.6, 1); parts.append(ball((g.uniform(-.8, .8), g.uniform(-.35, .25), .02), (r * 1.2, r * 1.2, r)))
        if not parts: return None
        return put(shape(melt(.14, *parts), self.spray, .05, .012, .4, take), (self.x, self.y, 0))
    def splash(self, take):
        if self.waves is None: self.storm()
        i = (TIMES[take] - 4) * 8 % CALM; across, over, z = self.scam(TIMES[take]); new = [self.surface(take, i)] + self.life(take, i); thrown = self.crown(take); new += [thrown] if thrown else []
        if z > -2.4:
            m = Matrix.Translation((self.x + across, self.y, z)) @ Matrix.Rotation(radians(-24 + 12 * min(1, TIMES[take]) + (0 if TIMES[take] < .98 else 11 * exp(-.7 * (TIMES[take] - .98)) * sin((TIMES[take] - .98) * 4.6))), 4, 'Y') @ Matrix.Rotation(radians(over), 4, 'X') @ Matrix.Scale(SIZE, 4)
            for o in self.parts: new.append(self.place(o.data, m))
        return new
    def calm(self, i=0): return [self.surface(None, i)] + self.life(None, i)
