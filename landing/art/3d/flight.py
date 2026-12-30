"""The airliner over the hills (Offline AI), 24 takes a second, and the alarm clock (Scams, explained), both after Jyoti's clay pictures.
   python flight.py folder/ plane|clock|bluehills all|0,10 [width] [samples]"""
import films
from films import *
from people import fat, slab

LAND['forest'] = ('#1c5a06', '#63b52c', '#2a6a12', '#3f8a1a', ('#23650c', '#2f7a12', '#2f7a12', '#3c8c1a'))

def airliner():
    """Nose along x, the wings along y. Returns what never moves, and the fan of an engine."""
    yellow, orange, cream, red, dark, mid = clay('#ffc21f', .8, 1.1), clay('#f5a51b', .8, 1.1), clay('#fff0d6', .8, 1.1), clay('#f0533c', .8, 1.1), clay('#14573f', .6, .8), clay('#5fae7c', .5, .6); glint = clay('#d9f5e4', 0)
    f = rod(arc([(-4.0, 0, .75), (-2.4, 0, .28), (-.4, 0, 0), (1.8, 0, .02), (3.35, 0, -.12)], 26), np.interp(np.linspace(0, 1, 26), (0, .2, .5, .8, 1), (.30, .86, 1.28, 1.34, 1.02))); L = lambda x: -.32 - .035 * (x < -9) + 0 * x
    top_ = only(f, half((0, 0, -.12), (0, 0, -1)), .05); belt = only(fat(f, .015), slab((0, 0, -.32), (9, 9, .24), .05), .04); low = only(fat(f, -.03), half((0, 0, -.42), (0, 0, 1)), .05)
    out = [(shape(top_, yellow, .035, .014, .45, 1), Matrix.Identity(4)), (shape(belt, orange, .035, .012, .4, 2), Matrix.Identity(4)), (shape(low, cream, .035, .014, .45, 3), Matrix.Identity(4))]
    pane = only(fat(f, .045), slab((3.35, 0, .52), (1.15, 9, .36), .16, (0, .10, 0)), .05); out.append((shape(pane, dark, .028, .006, .3, 4), Matrix.Identity(4)))
    def side(x, z, y0=-3):                                                              # the nearest place of the skin seen from -y
        y = np.linspace(y0, 0, 400); d = f(np.stack([np.full(400, x), y, np.full(400, z)], -1)); return float(y[np.argmax(d < 0)])
    for x in (-1.75, -.8, .15, 1.1):
        for s in (1, -1): y = side(x, .42) * s; out.append((blob(dark), move(x, y, .42) @ spin(-14 * s, 'X') @ Matrix.Diagonal((.25, .09, .30, 1))))
    for x in (2.75, 3.0): out.append((shape(rod([(x - .07, side(x, .42) - .05, .36), (x + .07, side(x, .68) - .05, .72)], .035), glint, .01, 0), Matrix.Identity(4)))
    wing = Polygon([(1.35, 0), (-.55, 0), (-2.35, 4.7), (-1.35, 5.0), (-.75, 4.7)]).buffer(-.12).buffer(.34, 14); tail = Polygon([(.75, 0), (-.35, 0), (-1.05, 1.75), (-.45, 1.9), (-.1, 1.7)]).buffer(-.08).buffer(.2, 12)
    for s in (-1, 1):
        flip = Matrix.Diagonal((1, s, 1, 1)); w, t = board(affinity_(wing, s), .46, .2, red, .035), board(affinity_(tail, s), .32, .14, red, .02)
        out += [(w, move(.35, s * .75, -.52) @ spin(s * 5, 'X')), (t, move(-3.35, s * .2, .75) @ spin(s * 4, 'X'))]
        eng = move(.5, s * 2.35, -1.02); hull = lathe([(0, -1.0), (.36, -.98), (.55, -.6), (.68, 0), (.68, .55), (.6, .74), (.5, .78), (.44, .66), (.42, .45), (0, .42)], yellow); inner = lathe([(.0, .5), (.45, .5), (.45, .56), (0, .56)], dark)
        out += [(dough(hull, .025, .5, .04), eng @ spin(90, 'Y')), (inner, eng @ spin(90, 'Y')), (board(box(-.5, -.14, .5, .14).buffer(.05), .5, .1, red, .01), eng @ move(-.05, 0, .62) @ UP)]
    fin = Polygon([(1.0, -.25), (-.75, -.25), (-1.35, 2.0), (-.95, 2.25), (-.35, 2.05)]).buffer(-.08).buffer(.22, 12); band = fin.buffer(.03).intersection(box(-3, 1.05, 3, 1.62))
    out += [(board(fin, .36, .15, red, .02), move(-3.2, 0, 1.0) @ UP), (board(band, .44, .1, cream, .012), move(-3.2, 0, 1.0) @ UP)]
    blade = board(box(-.07, .08, .07, .42).buffer(.03), .06, .02, mid, .004); fan = [(blade, spin(k * 45, 'Z')) for k in range(8)] + [(blob(mid), Matrix.Diagonal((.17, .17, .16, 1)))]
    return out, fan
def affinity_(p, s):
    from shapely import affinity
    return p if s > 0 else affinity.scale(p, 1, -1, origin=(0, 0))

def plane():
    films.FPS = 24; T = 4.0; camera(21, 21 / 1.66, (0, 0, 0), 9, 46); L = 26.0
    # the land goes round: every hill comes back after L
    dark, light, mist, fleck, woods = LAND['forest']; k = 2 * pi / L; g = np.random.default_rng(3); parts = []
    def strip(y0, high, base, seed):
        q = np.random.default_rng(seed).uniform(0, 6.3, 3); f = lambda x: base + high * (.55 * np.sin(2 * k * x + q[0]) + .3 * np.sin(3 * k * x + q[1]) + .2 * np.sin(5 * k * x + q[2]))
        n = 520; x = np.linspace(-L, L * 1.5, n); a = np.linspace(-.35, pi / 2, 46); X = np.repeat(x[None], 46, 0); Z = f(x)[None] - 4.2 * (1 - np.sin(np.maximum(a, 0)))[:, None] - np.maximum(0, -a)[:, None] * 6; Y = y0 - 5.5 * np.cos(a)[:, None] * np.ones((1, n))
        me = mesh('strip', np.stack([X, Y, Z], -1).reshape(-1, 3), grid_faces(46, n), None); return me, f
    kind = []
    for y0, high, base, seed, dim in ((20, 1.2, -7.5, 1, 1), (9, .8, -8.1, 5, 0)):
        lawn = speckled(dark if not dim else '#174a06', light if not dim else '#4a9420', .8, 1, 9, (90, 120, .5, mist), fleck); me, f = strip(y0, high, base, seed); me.materials.clear(); me.materials.append(lawn); things = [(me, Matrix.Identity(4))]; wood = [clay(c, 1, 1.5) for c in woods]
        spots = g.uniform(0, L, 9); trees = []
        for j, x in enumerate(spots):
            m = wood[j % 2 + (2 if dim else 0)]; tree = pressed(lathe(TIERS if j % 3 == 1 else CONE, m, wobble=.03, seed=j), .055, .75, .05, j); size = g.uniform(.34, .62) * (1.15 if dim else 1)
            for lap in (-L, 0, L):
                if -L < x + lap < L * 1.5: things.append((tree, move(x + lap, y0 - .6 + (j % 3) * .4, f(x) - .1) @ Matrix.Scale(size, 4)))
        kind.append((things, L / T if not dim else L / T))
    laps = {0: 1, 1: 1}; objs = []
    for (things, _), slow in zip(kind, (1, 1)): objs.append(([(o, o.matrix_world.copy()) for o in many(things, Matrix.Identity(4))]))
    body, fan = airliner(); white = clay('#f4fbf0', .7, 1); puffs = []
    for j in range(4):
        r = np.random.default_rng(j + 20); balls = [(x, r.uniform(-.2, .2), .25 * cos(x * .9) + r.uniform(0, .15), r.uniform(.5, .8) * (1 - .13 * abs(x))) for x in np.linspace(-1.9, 1.9, 7)] + [(x, 0, .62, r.uniform(.5, .72)) for x in (-.75, .05, .8)]; puffs.append(heap(balls, white, .03, .6, .06, j))
    clouds = [(0, 3.0, 5, 4.4, 1.0, 1), (1, 16, 6, 3.4, .8, 1), (2, 9, 6, -3.6, .85, 1), (3, 21, 3, -4.2, 1.0, 1), (1, 6, -5, -4.3, 1.05, 2), (0, 19, -6, 4.3, .8, 2), (2, 14, -7, -4.9, 1.2, 2)]          # which, where, how deep, how high, size, rounds
    def take(i):
        t = i / films.FPS; w = 2 * pi * t / T; new = []
        for things in objs:
            for o, m in things: o.matrix_world = move(-L * (t / T), 0, 0) @ m
        roll_, pitch, yaw = 5 * sin(w) + 2 * sin(2 * w + 1), -9 + 2.6 * sin(w + 1.1) + 1.0 * sin(3 * w), -24 + 2.5 * sin(w - .6); bob = .30 * sin(w + .2) + .09 * sin(3 * w + 2)
        at = move(4.6 + .16 * sin(w + 2), 0, .55 + bob) @ spin(yaw, 'Z') @ spin(pitch, 'Y') @ spin(-14 + roll_, 'X') @ Matrix.Scale(1.0, 4); new += many(body, at)
        for s in (-1, 1): new += many(fan, at @ move(.5 + .6, s * 2.35, -1.02) @ spin(90, 'Y') @ spin(360 * t / T * 10 + 11 * s, 'Z'))
        for j, x, y, z, size, rounds in clouds:
            x = (x - 34 * rounds * t / T) % 34 - 17; new += many([(puffs[j], Matrix.Identity(4))], move(x, y, z + .1 * sin(w + j)) @ Matrix.Scale(size, 4))
        return new
    return take, round(T * films.FPS)

def clock():
    """48 takes of ticking, twelve ticks for one round of the red hand; then 16 of ringing."""
    films.FPS = 12; camera(7.6, 7.6, (0, 0, .62), 3, 26); red, ochre, cream, ink = clay('#e8443c', .8, 1), clay('#ffab2b', .6, .8), clay('#fff1d8', .8, 1.2), clay('#2c3138', .5, .7)
    case = [(dough(lathe([(0, -.75), (1.7, -.72), (2.12, -.5), (2.2, 0), (2.1, .42), (1.9, .55), (1.76, .4), (1.5, .05), (0, .05)], red), .03, .7, .05), UP), (dough(lathe([(1.56, .35), (1.80, .35), (1.84, .5), (1.72, .62), (1.58, .56), (1.56, .35)], ochre), .015, .4, .03), UP), (dough(lathe([(0, .30), (1.62, .32), (1.62, .42), (0, .43)], cream), .014, .7, .04), UP)]
    for k in range(12): a = radians(30 * k); big = k % 3 == 0; case.append((plate(rod_shape(.27 if big else .16), .1, .035, ink), move(1.36 * sin(a), -.45, 1.36 * cos(a)) @ UP @ spin(90 - 30 * k, 'Z')))
    for s in (-1, 1): case.append((shape(rod([(s * 1.25, 0, -1.6), (s * 1.62, -.05, -2.4)], [.24, .2]), ink, .025, .01), Matrix.Identity(4)))
    case += [(shape(rod(arc([(-.52, 0, 2.12), (-.44, 0, 2.62), (0, 0, 2.74), (.44, 0, 2.62), (.52, 0, 2.12)], 18), .085), ink, .02, .006), Matrix.Identity(4))]
    bell = [(dough(lathe([(0, .62), (.36, .56), (.62, .32), (.74, 0), (.72, -.08), (.6, -.06), (0, .1)], red), .015, .4, .03), move(0, 0, .28)), (shape(rod([(0, 0, -.3), (0, 0, .4)], .1), ink, .02, 0), Matrix.Identity(4)), (blob(ink), move(0, 0, .95) @ Matrix.Scale(.12, 4))]
    def pointer(long, wide, m): return board(Polygon([(-wide * .7, -.28), (wide * .7, -.28), (wide, long * .5), (0, long), (-wide, long * .5)]).buffer(.04), .12, .045, m, .006)
    hour, minute, second = pointer(.78, .1, ink), pointer(1.12, .085, ink), pointer(1.2, .035, red); hub = blob(ink); knock = [(shape(rod([(0, 0, 0), (0, 0, .5)], .05), ink, .014, 0), Matrix.Identity(4)), (blob(ochre), move(0, 0, .55) @ Matrix.Diagonal((.2, .13, .13, 1)))]
    def take(i):
        new = []; shake = 0; hop = 0; squash = 1; tick = i // 4; turn_ = 30 * tick + (0, 34, 28, 31)[i % 4] - 30 * (i % 4 > 0) + (30 if i % 4 else 0) - 30
        if i >= 48: j = i - 48; f = j % 4 / 4; side = 1 if j // 4 % 2 == 0 else -1; hop = .42 * 4 * f * (1 - f); squash = (.93, 1.03, 1.05, 1.0)[j % 4]; shake = side * (4, 9, 7, 2)[j % 4]; turn_ = -30 + (3 if j % 2 else -3)
        else: shake = (0, .9, -.5, 0)[i % 4]
        at = move(0, 0, -2.45 + hop) @ spin(shake, 'Y') @ Matrix.Diagonal((1 / squash ** .5, 1, squash, 1)) @ move(0, 0, 2.45); new += many(case, at); beat = 0 if i < 48 else (1 if i % 2 else -1)
        for s in (-1, 1): new += many(bell, at @ move(s * 1.32, 0, 1.92) @ spin(s * 38 + (beat * 7 if beat == s else 0), 'Y') @ Matrix.Scale(.95, 4))
        new += many(knock, at @ move(0, -.05, 2.1) @ spin(38 * beat, 'Y'))
        face = at @ move(0, -.5, 0) @ UP; new += many([(hour, spin(32, 'Z')), (minute, move(0, 0, .05) @ spin(-52, 'Z')), (second, move(0, 0, .13) @ spin(-turn_ - 30, 'Z')), (hub, move(0, 0, .14) @ Matrix.Diagonal((.17, .17, .1, 1)))], face)
        return new
    return take, 64
def rod_shape(w): return box(-w / 2, -.02, w / 2, .02).buffer(.05, 8)

def bluehills():
    """The still landscape behind the phone."""
    camera(12, 12, (0, 0, 3.9), 11, 34); front = lambda x, y: .12 * np.sin(x * .8 + y * .4) + .08 * np.cos(x * .76 - y * .77)
    land('blue', front, [(-8, 16, 3.6, 9), (3, 19, 2.6, 9), (12, 16, 3.6, 9), (-6.4, 7.5, 2.2, 5.2), (1.5, 10.5, 1.9, 5.2), (7.6, 7.8, 2.4, 5)], [(-6.3, 7, .6), (-5.4, 7.4, .42), (-7.9, 16, .42), (5.6, 8, .5), (6.5, 7.6, .66), (7.3, 8, .46), (-4.2, 11, .4)], [(-5.2, -1.9, .25), (-4.5, -1.5, .17), (-5.4, 1.6, .18), (5.3, -2.2, .24), (4.8, -2.7, .16)])
    return (lambda i: []), 1

if __name__ == '__main__': shoot({'plane': plane, 'clock': clock, 'bluehills': bluehills})
