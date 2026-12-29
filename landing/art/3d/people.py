"""The boy and the grandmother, modelled in clay after Jyoti's pictures: he sits on the grass, she on a rock, both with a phone. Every part is a formula for
   how far away its surface is, so parts melt into each other like dough. Try-out: python people.py out.png boy|gran [take] [width] [samples] [--face]"""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from mathutils import Euler, Matrix, Vector
from skimage.measure import marching_cubes
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from dough import clay, srgb

# ---- Distances. p is a list of places, (n, 3) ----
def ball(c, r):
    c, r = np.array(c, float), np.array(np.broadcast_to(r, 3), float)
    def f(p):
        q = (p - c) / r; k = np.linalg.norm(q, axis=-1); return (k - 1) * r.min() if np.ptp(r) == 0 else k * (k - 1) / np.maximum(np.linalg.norm(q / r, axis=-1), 1e-6)
    f.box = (c - r, c + r); return f
def rod(points, r):
    """A sausage through some places; r may differ from place to place."""
    a = np.array(points, float); r = np.array(np.broadcast_to(r, len(a)), float)
    def f(p):
        d = np.full(p.shape[:-1], 1e9)
        for i in range(len(a) - 1):
            v = a[i + 1] - a[i]; t = np.clip((p - a[i]) @ v / max(v @ v, 1e-9), 0, 1); d = np.minimum(d, np.linalg.norm(p - a[i] - t[..., None] * v, axis=-1) - (r[i] + (r[i + 1] - r[i]) * t))
        return d
    f.box = ((a - r[:, None]).min(0), (a + r[:, None]).max(0)); return f
def slab(c, half, r, turn=(0, 0, 0)):
    m = np.array(Euler(turn).to_matrix()); half = np.array(half, float) - r; c = np.array(c, float); reach = np.abs(m) @ (half + r)
    def f(p):
        q = np.abs((p - c) @ m) - half; return np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - r
    f.box = (c - reach, c + reach); return f
def melt(k, *parts):
    """Together, with soft joints about k wide."""
    def f(p):
        d = parts[0](p)
        for g in parts[1:]:
            e = g(p); h = np.maximum(k - np.abs(d - e), 0) / k; d = np.minimum(d, e) - h * h * k / 4
        return d
    f.box = (np.min([g.box[0] for g in parts], 0), np.max([g.box[1] for g in parts], 0)); return f
def cut(a, *others, k=.04):
    def f(p):
        d = a(p)
        for g in others: e = -g(p); h = np.maximum(k - np.abs(d - e), 0) / k; d = np.maximum(d, e) + h * h * k / 4
        return d
    f.box = a.box; return f
def only(a, b, k=.04):
    f = cut(a, lambda p: -b(p), k=k); f.box = (np.maximum(a.box[0], b.box[0]), np.minimum(a.box[1], b.box[1])); return f
def fat(a, by):
    f = lambda p: a(p) - by; f.box = (a.box[0] - by, a.box[1] + by); return f

def shape(f, material, fine=.03, press=.018, spread=.4, seed=0):
    """The surface of a formula as a mesh, with soft dabs of a thumb."""
    lo, hi = f.box[0] - 3 * fine - press, f.box[1] + 3 * fine + press; n = np.ceil((hi - lo) / fine).astype(int) + 1
    grid = np.stack(np.meshgrid(*[lo[i] + np.arange(n[i]) * fine for i in range(3)], indexing='ij'), -1)
    g = np.random.default_rng(seed); q = grid.reshape(-1, 3)
    d = np.concatenate([f(part) for part in np.array_split(q, max(1, len(q) // 400000))])
    if press: d = d + press * sum(np.sin(q @ (g.normal(size=3) * 1.5 / spread) + g.uniform(0, 6)) for _ in range(5)) / 2.4
    v, t, _, _ = marching_cubes(d.reshape(n), 0, spacing=(fine,) * 3)
    me = bpy.data.meshes.new('part'); me.from_pydata((v + lo).tolist(), [], t[:, ::-1].tolist()); me.update(); me.shade_smooth(); me.materials.append(material); return me

def half(at, normal):
    """Everything on one side of a flat cut; the normal points away from what is kept."""
    at, normal = np.array(at, float), np.array(normal, float) / np.linalg.norm(normal); f = lambda p: (p - at) @ normal; f.box = (np.full(3, -9.), np.full(3, 9.)); return f
def depth(f, x, z):
    """How far in front the surface is at this place of the face."""
    y = np.linspace(-2, .6, 500); d = f(np.stack([np.full(500, x), y, np.full(500, z)], -1)); return -y[np.argmax(d < 0)] if (d < 0).any() else 0
def loop(r, z, tilt=0, middle=(0, 0), n=33): return [(middle[0] + r[0] * cos(t), middle[1] + r[1] * sin(t), z + tilt * sin(t)) for t in np.linspace(0, 2 * pi, n)]
def arc(points, n=14):
    """A smooth line through a few places."""
    from scipy.interpolate import CubicSpline
    q = np.array(points, float); return CubicSpline(np.linspace(0, 1, len(q)), q)(np.linspace(0, 1, n))
taper = lambda n, r, ends=.45: r * (ends + (1 - ends) * np.sin(np.linspace(0, pi, n)) ** .6)

def skin(code, red, spots=()):
    """Skin: light goes a little way into it, and the cheeks are warm, softly fading out."""
    m = clay(code, .28, .5); n, l = m.node_tree.nodes, m.node_tree.links; p = n['Principled BSDF']; p.inputs['Roughness'].default_value = .55; p.inputs['Specular IOR Level'].default_value = .32
    p.inputs['Subsurface Weight'].default_value, p.inputs['Subsurface Scale'].default_value, p.inputs['Subsurface Radius'].default_value = .22, .16, (1, .32, .18)
    where = n.new('ShaderNodeTexCoord'); last = None
    for at, r, much in spots:
        far = n.new('ShaderNodeVectorMath'); far.operation = 'DISTANCE'; far.inputs[1].default_value = at; l.new(where.outputs['Object'], far.inputs[0])
        ramp = n.new('ShaderNodeMapRange'); ramp.interpolation_type = 'SMOOTHERSTEP'; l.new(far.outputs['Value'], ramp.inputs[0])
        for i, v in zip((1, 2, 3, 4), (0, r, much, 0)): ramp.inputs[i].default_value = v
        mix = n.new('ShaderNodeMix'); mix.data_type = 'RGBA'; l.new(ramp.outputs[0], mix.inputs['Factor']); mix.inputs[7].default_value = srgb(red)
        if last: l.new(last, mix.inputs[6])
        else: mix.inputs[6].default_value = srgb(code)
        last = mix.outputs[2]
    if last: l.new(last, p.inputs['Base Color'])
    return m
def smooth(code, bump=.3, size=.5, rough=.5):
    m = clay(code, bump, size); m.node_tree.nodes['Principled BSDF'].inputs['Roughness'].default_value = rough; return m
INK = smooth('#1d110d', 0, 1, .32); LINE = smooth('#4a1a10', 0, 1, .6); WHITE = clay('#fffaf0', .2, .5); GLINT = clay('#ffffff', 0)
TONE = {'boy': skin('#d8925f', '#dd6a4c'), 'gran': skin('#d08a5c', '#d9604a')}
CHEEKS = [((s * .52, -.62, -.24), .33, .66) for s in (-1, 1)]
FACE = {'boy': skin('#d8925f', '#e2502f', CHEEKS + [((0, -1.03, -.15), .15, .3)] + [((s * .98, -.02, -.1), .2, .4) for s in (-1, 1)]), 'gran': skin('#d08a5c', '#dd4c30', CHEEKS + [((0, -1.02, -.16), .2, .42)])}

def skull(who):
    """The head: a round top, full cheeks, a small soft chin and a button nose, all one piece."""
    old = who == 'gran'
    f = melt(.36, ball((0, .04, .16), (.86, .86, .84)), ball((0, -.14, -.28), (.72, .68, .56)), ball((-.38, -.40, -.30), .35), ball((.38, -.40, -.30), .35), ball((0, -.52, -.62), (.3, .27, .23)))
    nose = melt(.1, rod([(0, -.80, .02), (0, -.92, -.11)], [.045, .085]), ball((0, -.985, -.15), (.125, .13, .115) if old else (.112, .125, .105)))
    return melt(.13, f, nose), f

def features(add, who, pose, f, brow):
    """Eyes, brows and mouth, new in every take. Eyes are simple dark ovals; shut ones are little bows."""
    on = lambda x, z, out=0: (x, -float(depth(f, x, z)) - out, z); up = .05 * pose.get('brows', 0); a, b = pose['look']; old = who == 'gran'
    for s in (-1, 1):
        x, z = s * .33, .03; open_ = 0 if pose.get('wink') and s == 1 else pose['eyes']
        high = .33 if not old else .37
        line = arc([on(x + s * dx, high + dz + up, .012) for dx, dz in ((-.15, -.035), (-.03, .045), (.10, .03), (.19, -.05))]); add(shape(rod(line, taper(14, .043 if not old else .032, .4)), brow, .011, .003, .2, 13))
        if open_ > .3:
            c = np.array(on(x + a * .03, z + b * .02, -.012)); add(shape(ball(c, (.078, .05, .112 * min(1.12, open_))), INK, .009, 0)); add(shape(ball(c + (-.026, -.043, .045), (.02, .014, .024)), GLINT, .005, 0))
        else:
            bow = arc([on(x + dx, z + dz, .008) for dx, dz in ((-.12, -.035), (-.045, .035), (.045, .04), (.12, -.025))]); add(shape(rod(bow, taper(14, .025, .5)), INK, .008, 0))
            if old: [add(shape(rod([on(x + s * u0, z + v0, .003), on(x + s * u1, z + v1, .001)], [.012, .006]), LINE, .006, 0)) for u0, v0, u1, v1 in ((.15, -.03, .22, -.01), (.15, -.06, .21, -.08))]
    w, z, smile = .225 + .025 * pose['smile'], -.45, pose['smile']
    if pose.get('laugh'):
        c = np.array(on(0, z - .0, -.03)); gap = only(ball(c, (.235, .12, .19)), half((0, 0, z + .03), (0, 0, 1)), .04); add(shape(gap, smooth('#5a1a16', 0), .01, 0))
        add(shape(only(ball(c - (0, .014, 0), (.21, .11, .17)), slab((0, c[1], z - .0), (.2, .4, .034), .014), .01), WHITE, .008, 0)); add(shape(only(ball(c - (0, .012, 0), (.215, .12, .178)), ball((0, c[1], z - .2), (.13, .3, .09)), .01), smooth('#e0675c', 0), .009, 0))
    else:
        line = arc([on(x * w, z + (.125 * abs(x) ** 1.9 - .05) * smile + (.012 if old else .018) * x, .0) for x in np.linspace(-1, 1, 7)], 24); add(shape(rod(line, taper(24, .027 if not old else .024, .3)), LINE, .008, 0))
        if old: add(shape(rod(arc([on(x * .15, z - .012 + (.05 * x * x - .035), .004) for x in (-1, 0, 1)], 12), taper(12, .026, .3)), INK, .008, 0))
    if old:
        for s in (-1, 1): add(shape(rod(arc([on(s * .30, -.27, .001), on(s * .355, -.36, .001), on(s * .35, -.45, .001)], 10), taper(10, .013, .3)), LINE, .006, 0))

def curls():
    """Fat balls of dough all over, bigger on top, with a fringe that hangs over the forehead."""
    g = np.random.default_rng(11); out = []; n = 58
    for i in range(n):
        z = 1 - (i + .5) / n * 1.56; r = np.sqrt(max(0, 1 - z * z)); t = i * 2.39996 + 1.1; d = np.array((r * cos(t), r * sin(t), z))
        front = d[1] < -.12 and d[2] < .52 + .08 * sin(5 * d[0] + 1); side = abs(d[0]) > .62 and d[2] < .02 and d[1] < .36
        if front or side: continue
        size = g.uniform(.27, .37) * (1 if d[2] > .1 else .84); out.append(ball(d * (.92, .88, .84) + (0, .09, .24) + g.normal(0, .035, 3), size * g.uniform(.88, 1.12, 3)))
    for x, y, z, r in ((-.60, -.56, .70, .21), (-.30, -.72, .74, .23), (.06, -.78, .70, .25), (.40, -.68, .66, .23), (.66, -.46, .54, .21), (-.78, -.30, .46, .19), (.80, -.24, .32, .19), (-.87, -.24, .26, .17), (.88, -.22, .20, .17), (-.86, -.25, .04, .12), (.86, -.25, .02, .12)): out.append(ball((x, y, z), r * g.uniform(.92, 1.1, 3)))
    return out

def bob():
    """Smooth silver hair to the chin: one parting, a big sweep over the forehead, ends that turn in, and the marks between the strands."""
    lock = lambda s, r, *q: rod(arc([(s * x, y, z) for x, y, z in q], 14), np.interp(np.linspace(0, 1, 14), np.linspace(0, 1, len(r)), r)); sides = []
    for s in (-1, 1):                                       # three locks on each side, their ends curl in under the cheek
        sides += [lock(s, (.26, .28, .27, .20, .10), (.62, -.05, .55), (.86, -.14, .10), (.96, -.20, -.34), (.90, -.32, -.72), (.66, -.44, -.90)), lock(s, (.34, .33, .31, .22, .10), (.62, .2, .5), (.88, .14, .02), (.98, .08, -.44), (.90, -.04, -.84), (.66, -.18, -1.0)), lock(s, (.38, .37, .33, .24, .12), (.5, .45, .4), (.78, .48, -.05), (.84, .42, -.48), (.74, .30, -.84), (.5, .15, -.96))]
    full = melt(.2, ball((0, .1, .20), (.96, .94, .86)), ball((.08, -.06, .44), (.76, .74, .58)), melt(.07, *sides), rod([(-.5, .72, -.25), (0, .84, -.3), (.5, .72, -.25)], .42))
    a = [np.array(q) for q in ((-.26, .66), (.02, -.02), (.0, -.75))]; rr = (.05, .60, .62)
    def opening(p):
        q = p[..., [0, 2]]; d = np.full(p.shape[:-1], 1e9)
        for i in range(2): v = a[i + 1] - a[i]; t = np.clip((q - a[i]) @ v / (v @ v), 0, 1); e = np.linalg.norm(q - a[i] - t[..., None] * v, axis=-1) - (rr[i] + (rr[i + 1] - rr[i]) * t); d = np.minimum(d, e)
        return np.maximum(d, p[..., 1] + .12)
    hair = cut(full, opening, k=.16); marks = []
    on = lambda x, z: (x, -float(depth(full, x, z)) - .004, z)
    for path in (((-.22, .80), (.12, .74), (.52, .42), (.86, -.05), (.98, -.5)), ((-.18, .92), (.28, .90), (.74, .56), (1.02, .1)), ((-.02, .70), (.34, .50), (.64, .16)), ((-.32, .78), (-.62, .46), (-.84, .02), (-.96, -.46)), ((-.36, .9), (-.72, .62), (-.98, .16)), ((.84, .0), (.90, -.34), (.80, -.68)), ((-.82, -.05), (-.88, -.36), (-.78, -.66))):
        marks.append(rod(arc([on(*q) for q in path], 22), taper(22, .04, .1)))
    def beside(s, y, z):
        x = np.linspace(2, .2, 400); d = full(np.stack([s * x, np.full(400, y), np.full(400, z)], -1)); return (s * float(x[np.argmax(d < 0)]) + s * .004, y, z)
    for s in (-1, 1):
        for path in (((-.30, .78), (-.16, .30), (-.20, -.25), (-.34, -.72)), ((-.05, .86), (.12, .35), (.08, -.25), (-.08, -.80)), ((.22, .80), (.40, .30), (.36, -.25), (.16, -.76)), ((.05, .1), (.0, -.35), (-.20, -.80)), ((.55, .45), (.64, .0), (.52, -.55))):
            marks.append(rod(arc([beside(s, *q) for q in path], 22), taper(22, .042, .1)))
    part = rod(arc([on(-.26, .72), (-.24, -.52, 1.03), (-.16, -.1, 1.2)], 12), taper(12, .04, .3))
    return cut(hair, *marks, part, k=.035)

def spectacles(add, f, green):
    for s in (-1, 1):
        ring = []
        for t in np.linspace(0, 2 * pi, 49):
            u, v = np.sign(cos(t)) * abs(cos(t)) ** .82, np.sign(sin(t)) * abs(sin(t)) ** .82; flick = .11 * max(0, u) ** 2 * max(0, v + .25); x = s * (.335 + .262 * u + flick * .6); ring.append((x, -1.005 + .36 * x * x, .015 + .20 * v + flick))
        add(shape(rod(ring, .037), green, .011, .002, .2, 44)); add(shape(rod(arc([(s * .60, -.865, .13), (s * .78, -.55, .11), (s * .93, -.12, .06)], 8), .034), green, .012, 0))
    add(shape(rod(arc([(-.08, -1.0, .06), (0, -1.045, .09), (.08, -1.0, .06)], 8), .034), green, .01, 0))

def fingers(side, tap=0):
    """A hand round the edge of a phone that stands at the origin with its back towards us (-y)."""
    s = side; palm = melt(.12, ball((s * .60, .06, -.20), (.21, .23, .31)), rod([(s * .62, .10, -.30), (s * .70, .30, -.52)], [.21, .19])); out = [palm]
    for z, reach, r in ((.13, .10, .092), (-.055, .03, .098), (-.24, .07, .096), (-.405, .16, .082)):
        out.append(rod(arc([(s * .60, .0, z - .02), (s * .575, -.15, z + .01), (s * .43, -.205, z + .03), (s * (.16 + reach), -.195, z + .015 + .02 * tap * (z > .1))], 9), np.interp(np.linspace(0, 1, 9), (0, .5, 1), (r, r * 1.04, r * .88))))
    thumb = rod(arc([(s * .56, .14, -.16), (s * .44, .20, .06 + .05 * tap), (s * .2, .17, .2 + .1 * tap)], 7), [.12, .12, .115, .11, .105, .1, .09])
    return melt(.035, *out), thumb

def telephone(add, tone, colour, pose):
    add(shape(slab((0, 0, .12), (.47, .085, .86), .075), colour, .02, .004, .5, 20), 1)
    add(shape(slab((-.24, -.088, .74), (.125, .03, .155), .03), smooth('#10291d', .1), .011, 0), 1); [add(shape(ball((-.24, -.12, z), (.056, .03, .056)), INK, .009, 0), 1) for z in (.80, .675)]; add(shape(ball((-.262, -.145, .815), .013), GLINT, .004, 0), 1)
    for s in (-1, 1):
        for k, me in enumerate(fingers(s, pose['tap'] if s == pose.get('hand', 1) else 0)): add(shape(me, tone, .017, .005, .25, 22 + s + k))

def shoe(ankle, toe, up, colour, sole=None, lace=None):
    """A shoe from the ankle to the toe; up points to its instep. Returns (mesh, ...)."""
    ankle, toe, up = (np.array(v, float) for v in (ankle, toe, up)); ahead = (toe - ankle) / np.linalg.norm(toe - ankle); up = up - (up @ ahead) * ahead; up /= np.linalg.norm(up); heel = ankle - .13 * ahead - .11 * up; mid = ankle + .42 * (toe - ankle) - .05 * up
    body = melt(.16, rod([heel, mid, toe - .06 * up], [.205, .215, .225]), rod([ankle - .02 * up, ankle + .13 * up - .03 * ahead], [.2, .2])) if sole else cut(rod([ankle - .06 * ahead, ankle + .5 * (toe - ankle), toe], [.185, .175, .165]), ball(ankle + .17 * up + .1 * ahead, (.17, .24, .13)), k=.06)
    out = [shape(body, colour, .018, .006, .3, 50)]
    if sole: low = half(ankle - .165 * up, up); out.append(shape(only(fat(body, .035), low, .05), sole, .018, .006, .3, 51))
    if lace:
        side = np.cross(ahead, up)
        for k in (.14, .27, .40): c = ankle + ahead * k + up * (.185 - .13 * k); out.append(shape(rod(arc([c - side * .12 - up * .03, c + up * .025, c + side * .12 - up * .03], 7), .026), lace, .01, 0))
    return out

KEEP = {}
def once(key, make):
    """Parts that never move are only modelled once."""
    if key not in KEEP: KEEP[key] = make()
    return KEEP[key]

def boy_body(seat):
    green, lime, tone = clay('#1d5b40', .45, .6), clay('#92bf42', .45, .6), TONE['boy']; out = []
    trunk = melt(.35, ball((0, .04, .62), (.74, .60, .62)), ball((0, -.0, 1.25), (.75, .57, .85)), rod([(-.46, -.03, 1.86), (.46, -.03, 1.86)], .36)); upper, arms = [], []
    for s in (-1, 1): a, b, c = (s * .68, -.02, 1.82), (s * .98, -.42, 1.12), (s * .60, -1.06, 1.18); upper.append(rod([a, b], [.33, .29])); arms.append(rod([a, b, c], [.33, .29, .225]))
    sweater = melt(.12, cut(trunk, half((0, 0, .34), (0, 0, 1)), k=.1), *arms); band = slab((0, 0, 1.50), (3, 3, .165), .02); out.append(shape(sweater, green, .026, .012, .5, 1)); out.append(shape(only(fat(sweater, .010), band, .02), lime, .022, .008, .5, 2))
    out.append(shape(rod(loop((.37, .33), 2.13, .07, (0, -.03)), .085), green, .02, .006, .4, 6))
    for s in (-1, 1): out.append(shape(rod([(s * .66, -.96, 1.17), (s * .575, -1.10, 1.185)], .243), green, .02, .006, .3, 8)); out.append(shape(rod([(s * .60, -1.06, 1.18), (s * .50, -1.26, 1.20)], .175), tone, .02, .005, .3, 9))
    out.append(shape(melt(.12, rod([(0, .0, 1.9), (0, -.06, 2.6)], [.33, .29]), ball((0, -.03, 2.06), (.4, .34, .14))), tone, .026, .004, .4, 10))
    if not seat: return out
    jeans, cream = clay('#2c5f9e', .5, .6), clay('#fff3dd', .4, .6); legs = [rod([(s * .34, -.05, .44), (s * .50, -1.04, .86)], [.43, .36]) for s in (-1, 1)]
    out.append(shape(melt(.14, ball((0, .06, .40), (.76, .62, .42)), *[cut(leg, half((s * .50, -1.02, .85), (0, .92, -.39)), k=.05) for s, leg in zip((-1, 1), legs)]), jeans, .026, .012, .5, 12))
    for s in (-1, 1):
        t = np.array((s * .16, -.99, .42)); t /= np.linalg.norm(t); c = np.array((s * .497, -1.0, .845)); u = np.cross(t, (1, 0, 0)); u /= np.linalg.norm(u); v = np.cross(t, u); out.append(shape(rod([c + .345 * (cos(a) * u + sin(a) * v) for a in np.linspace(0, 2 * pi, 33)], .055), jeans, .018, .006, .4, 14))
        out.append(shape(rod(arc([(s * .47, -.9, .80), (s * .52, -1.22, .88), (s * .57, -1.55, .60), (s * .61, -1.86, .30)], 14), np.linspace(.27, .19, 14)), tone, .022, .006, .4, 15)); out.append(shape(rod([(s * .60, -1.76, .38), (s * .62, -1.93, .22)], .215), cream, .02, .008, .3, 16))
    return out
def gran_body(seat):
    lime, cream, green, tone = clay('#8fbb40', .45, .6), clay('#fff3df', .4, .6), clay('#1f6a45', .3, .4), TONE['gran']; out = []; U = 1.0
    trunk = melt(.35, ball((0, .04, 1.52), (.82, .64, .55)), ball((0, .0, 2.12), (.80, .60, .80)), rod([(-.46, -.02, 2.76), (.46, -.02, 2.76)], .37)); arms = [rod([(s * .68, -.02, 2.72), (s * 1.02, -.40, 2.02), (s * .62, -1.04, 2.10)], [.35, .32, .26]) for s in (-1, 1)]
    vee = [(0, -.62, 3.05), (0, -.66, 2.5), (0, -.72, 1.9), (0, -.74, 1.1)]; opening = rod(vee, [.42, .33, .29, .36]); coat = cut(cut(trunk, half((0, 0, 1.12), (0, 0, 1)), k=.12), opening, k=.09)
    out.append(shape(melt(.13, coat, *arms), lime, .026, .012, .5, 31)); out.append(shape(fat(trunk, -.055), cream, .03, .008, .5, 32)); out.append(shape(rod(loop((.35, .32), 2.985, .09, (0, -.05)), .06), cream, .02, .004, .4, 33))
    for s in (-1, 1):
        edge = []
        for x, z in ((.40, 3.02), (.40, 2.86), (.335, 2.5), (.30, 2.1), (.31, 1.7), (.36, 1.3)): edge.append((s * x, -float(depth(trunk, s * x, z)) + .015, z))
        out.append(shape(rod(arc(edge, 24), .062), lime, .018, .005, .3, 36))
        a, b = np.array((s * .70, -.92, 2.085)), np.array((s * .585, -1.10, 2.115)); out.append(shape(rod([a, b], .272), lime, .02, .004, .3, 34)); t = (b - a) / np.linalg.norm(b - a); u = np.cross(t, (0, 0, 1)); u /= np.linalg.norm(u); v = np.cross(t, u)
        for k in range(26): d = cos(k * pi / 13) * u + sin(k * pi / 13) * v; out.append(shape(rod([a + .27 * d, b + .27 * d], .02), lime, .011, 0))
        out.append(shape(rod([(s * .62, -1.04, 2.10), (s * .50, -1.26, 2.12)], .17), tone, .02, .005, .3, 35))
    out.append(shape(melt(.12, rod([(0, .0, 2.8), (0, -.06, 3.5)], [.32, .28]), ball((0, -.04, 2.95), (.38, .33, .16))), tone, .026, .004, .4, 10))
    whole = melt(.13, coat, *arms); at = lambda x, z, o=.012: np.array((x, -float(depth(whole, x, z)) - o, z)); [out.append(shape(ball(at(.42, z), (.062, .04, .062)), green, .012, 0)) for z in (2.42, 1.95)]
    stem = arc([at(.56, 2.32), at(.62, 2.52), at(.60, 2.74)], 10); out.append(shape(rod(stem, .02), green, .01, 0))
    for (x, z), (dx, dz) in zip(((.50, 2.46), (.70, 2.50), (.50, 2.62), (.70, 2.66), (.60, 2.80)), ((-.055, .05), (.05, .055), (-.055, .05), (.045, .055), (0, .065))): a, b, c = at(x - dx, z - dz), at(x, z), at(x + dx, z + dz); out.append(shape(rod([a, b, c], [.022, .05, .014]), green, .011, 0))
    if not seat: return out
    brown, leather = clay('#7a5140', .55, .7), smooth('#5d3829', .4, .5, .45)
    skirt = melt(.45, ball((0, .02, 1.28), (.84, .66, .42)), *[rod([(s * .34, -.1, 1.26), (s * .36, -1.05, 1.22), (s * .37, -1.28, .52)], [.46, .44, .47]) for s in (-1, 1)], rod([(0, -.6, 1.2), (0, -1.1, 1.12), (0, -1.27, .52)], [.45, .44, .45])); hem = half((0, 0, .64), (0, 0, -1))
    out.append(shape(cut(skirt, lambda p: (.64 - p[..., 2]) * -1, k=.05), brown, .03, .016, .55, 60)); out.append(shape(rod(loop((.80, .43), .67, 0, (0, -1.27)), .05), brown, .02, .008, .4, 61))
    for s in (-1, 1): out.append(shape(rod([(s * .27, -1.28, .85), (s * .29, -1.32, .24), (s * .31, -1.52, .17)], [.20, .15, .15]), tone, .02, .005, .3, 62))
    stone = clay('#8d6a52', 1.1, 1.6); g = np.random.default_rng(3); rock = ball((.1, .32, .22), (1.95, 1.25, .84))
    cuts = [half(np.array((.1, .32, .22)) + d * np.array((1.95, 1.25, .84)) * g.uniform(.86, .95), d / np.array((1.95, 1.25, .84))) for d in (lambda q: q / np.linalg.norm(q, axis=1)[:, None])(g.normal(size=(26, 3))) if d[2] > -.2]
    def lump(p):
        d = rock(p)
        for c in cuts: e = c(p); h = np.maximum(.09 - np.abs(d - e), 0) / .09; d = np.maximum(d, e) + h * h * .09 / 4
        return d
    lump.box = rock.box; out.append(shape(lump, stone, .035, .02, .5, 63)); return out
def boy_head():
    f, plain = skull('boy'); out = [(shape(f, FACE['boy'], .02, .005, .5, 10))]
    for s in (-1, 1): out.append(shape(cut(ball((s * .90, .06, -.08), (.15, .22, .29)), ball((s * 1.03, -.09, -.06), (.125, .155, .20)), k=.05), FACE['boy'], .016, .003, .3, 12))
    hair = smooth('#4b3029', .55, .5, .5); out.append(shape(melt(.014, *curls()), hair, .02, .014, .22, 14)); out.append(shape(cut(ball((0, .13, .22), (.90, .82, .84)), half((0, -.42, 0), (0, 1, 0)), k=.1), hair, .035, 0)); return out, f, hair
def gran_head():
    f, plain = skull('gran'); out = [shape(f, FACE['gran'], .02, .005, .5, 40)]; silver, green = smooth('#b3afba', .45, .7, .42), smooth('#1d6444', .15, .4, .4)
    out.append(shape(bob(), silver, .02, .006, .5, 46)); spectacles(out.append, f, green); out.append(shape(ball((.80, -.40, -.42), .1), smooth('#ffc021', .15, 1, .35), .012, 0)); out.append(shape(ball((-.80, -.40, -.42), .1), smooth('#ffc021', .15, 1, .35), .012, 0)); return out, f, smooth('#6d5148', .2)

SEAT = {'boy': dict(head=(0, -.13, 3.14), hands=(0, -1.44, 1.40), turn=40), 'gran': dict(head=(0, -.13, 4.0), hands=(0, -1.44, 2.30), turn=-36)}
def stand(who, pose, base=Matrix.Identity(4), seat=True):
    """Puts somebody on the stage and returns their pieces; base is where the ground under them goes. Without seat there is only the upper half."""
    things = []; place = SEAT[who]; turned = lambda a: Euler([radians(v) for v in a]).to_matrix().to_4x4()
    joints = {'body': Matrix.Identity(4), 'head': Matrix.Translation(np.array(place['head']) + (0, 0, pose.get('bob', 0))) @ turned(pose['head']), 'hands': Matrix.Translation(np.array(place['hands']) + (0, 0, pose.get('lift', 0))) @ turned(pose.get('phone', (-24, 0, 0)))}
    def hang(me, joint, size=1): o = bpy.data.objects.new(who, me); o.matrix_world = base @ joints[joint] @ Matrix.Scale(size, 4); bpy.context.scene.collection.objects.link(o); things.append(o)
    for me in once((who, 'body', seat), lambda: {'boy': boy_body, 'gran': gran_body}[who](seat)): hang(me, 'body')
    parts, f, brow = once((who, 'head'), {'boy': boy_head, 'gran': gran_head}[who])
    for me in parts: hang(me, 'head')
    new = []; features(new.append, who, pose, f, brow); [hang(me, 'head') for me in new]
    for me in once((who, 'hands', pose['tap']), lambda: (lambda got: (telephone(lambda m, k=0: got.append(m), TONE[who], once((who, 'case'), lambda: smooth({'boy': '#93cb36', 'gran': '#1b5a40'}[who], .3, .6, .42)), pose), got)[1])([])): hang(me, 'hands', .77)
    if seat:
        colours = once((who, 'leather'), lambda: (clay('#23654a', .5, .6), clay('#fff3dd', .4, .6)) if who == 'boy' else (smooth('#5d3829', .4, .5, .45), None))
        for s in (-1, 1):
            tip = pose.get('foot', 0) if s == 1 else 0
            if who == 'boy': b = radians(62 + tip); args = ((s * .625, -1.98, .24), (s * .74, -1.98 - .50 * cos(b), .24 + .50 * sin(b)), (0, sin(b), cos(b)), colours[0], colours[1], colours[1])
            else: b = radians(tip); args = ((s * .29, -1.36, .15), (s * .34, -1.36 - .46 * cos(b), .12 + .46 * sin(b)), (0, .1, 1), colours[0], None, None)
            for me in once((who, 'shoe', s, tip), lambda: shoe(*args)): hang(me, 'body')
    return things

def poses(who):
    """The takes: eight for scrolling and tapping, then six for looking at the splash."""
    s = 1 if who == 'boy' else -1; turn = -10 * s; base = dict(eyes=1, look=(.4 * s, -.6), smile=1, tap=0, head=(13, 4 * s, turn), brows=0, wink=who == 'gran')
    calm = [dict(), dict(tap=1), dict(head=(14, 5 * s, turn), foot=7), dict(tap=1, head=(15, 5 * s, turn + s), lift=.012, foot=7), dict(eyes=0, head=(15, 6 * s, turn + s), lift=.012), dict(tap=1, head=(14, 5 * s, turn), smile=1.2, foot=7), dict(head=(13, 3 * s, turn), smile=1.25), dict(tap=1, smile=1.1, head=(13, 3 * s, turn - s), foot=7)]
    up = [dict(eyes=0, head=(12, 3 * s, turn), wink=False), dict(eyes=1.1, look=(s, 0), smile=.7, head=(-2, 5 * s, turn + 15 * s), bob=.03, brows=1), dict(eyes=1.12, look=(s, 0), laugh=1, brows=1.5, head=(-5, 7 * s, turn + 19 * s), bob=.06, foot=12), dict(eyes=0, laugh=1, brows=1.4, head=(-6, 5 * s, turn + 19 * s), bob=.02), dict(eyes=0, laugh=1, brows=1.4, head=(-4, 8 * s, turn + 17 * s), bob=.07, foot=12), dict(eyes=1, look=(s * .5, -.2), smile=1.25, head=(6, 4 * s, turn + 6 * s), bob=.02)]
    return [{**base, **p} for p in calm + [{'wink': False, **p} for p in up]]

if __name__ == '__main__':
    plain = [a for a in sys.argv if not a.startswith('--')]; out, who = plain[1:3]; take, W, S = (int(plain[i]) if len(plain) > i else d for i, d in ((3, 0), (4, 600), (5, 16)))
    for o in list(bpy.data.objects): bpy.data.objects.remove(o)
    scene = bpy.context.scene; scene.render.engine = 'CYCLES'; scene.cycles.samples = S; scene.cycles.use_denoising = True; scene.view_settings.view_transform = 'Standard'
    world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True; world.node_tree.nodes['Background'].inputs[0].default_value = (.95, .97, 1, 1); world.node_tree.nodes['Background'].inputs[1].default_value = .62
    light = bpy.data.lights.new('s', 'SUN'); light.energy, light.angle, light.color = 2.6, radians(14), (1, .95, .86); o = bpy.data.objects.new('s', light); o.rotation_euler = [radians(a) for a in (46, 10, 38)]; scene.collection.objects.link(o)
    top = 4.5 if who == 'boy' else 5.3; mid, high = ((SEAT[who]['head'][2] - .0, 3.0) if '--face' in sys.argv else (top / 2 - .1, top + .5)); cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); eye.location = (0, -24, mid + 2.1); eye.rotation_euler = (radians(85), 0, 0); cam.sensor_width, cam.lens = 36, 36 * 24 / high; scene.collection.objects.link(eye); scene.camera = eye
    bpy.ops.mesh.primitive_plane_add(size=60); bpy.context.object.data.materials.append(clay('#6fb070', .4))
    stand(who, poses(who)[take], Matrix.Rotation(radians(SEAT[who]['turn']), 4, 'Z'))
    scene.render.resolution_x, scene.render.resolution_y = W, W; scene.render.filepath = out; bpy.ops.render.render(write_still=True)
