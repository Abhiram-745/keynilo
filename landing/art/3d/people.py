"""The boy and the grandmother of the hero, modelled in clay. Every part is a formula for how far away its surface is, so parts melt into each other like dough.
   Try-out: python people.py out.png boy|gran [take] [width] [samples]"""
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

SKIN, BLUSH, INK, WHITE = clay('#b96f45', .35, .5), clay('#e06f4c', .3, .5), clay('#23130c', 0), clay('#fffaf0', .2, .5)

def hand(side, tap=0):
    """Fingers round the back of a phone that stands upright at the origin, its face along +y (towards the owner). side: -1 is on the picture's left."""
    s = side; parts = [ball((s * .50, .02, -.12), (.2, .2, .27))]
    for i, z in enumerate((.12, -.04, -.2, -.35)): parts.append(rod([(s * .56, -.03, z), (s * .47, -.17, z + .02), (s * (.18 + .04 * abs(i - 1)), -.2, z + .05)], [.092, .092, .08]))
    thumb = rod([(s * .5, .08, -.1), (s * .42, .2, .1 + .05 * tap), (s * .2, .17 - .02 * tap, .2 + .1 * tap)], [.11, .1, .085])
    return melt(.045, *parts), thumb

def boy(add, pose):
    """add(part, mesh, joint) hangs a mesh on 'body', 'head' or 'hands'."""
    green, lime = clay('#1f5a3c', .5, .6), clay('#a8dc4e', .5, .6); hair = clay('#4a2c1f', .5, .5)
    # the jumper
    trunk = melt(.35, ball((0, .1, -1.1), (.95, .62, 1.3)), rod([(-.72, .1, -.28), (.72, .1, -.28)], .36)); arms = []
    for s in (-1, 1): arms.append(rod([(s * .84, .08, -.32), (s * 1.08, -.18, -1.18), (s * .6, -1.0, -1.02)], [.34, .32, .25]))
    jumper = melt(.16, trunk, *arms); band = slab((0, 0, -.72), (3, 3, .17), .02)
    add('body', shape(jumper, green, .035, .02, .5, 1)); add('body', shape(only(fat(melt(.05, trunk), .02), band), lime, .03, .012, .5, 2))
    for s, arm in zip((-1, 1), arms):
        m = Matrix.Identity(4); a, b = np.array((s * .84, .08, -.32)), np.array((s * 1.08, -.18, -1.18)); v = (b - a) / np.linalg.norm(b - a); mid = a + (b - a) * .45
        ring = lambda p, v=v, mid=mid: np.abs((p - mid) @ v) - .15
        ring.box = (mid - .6, mid + .6); add('body', shape(only(fat(rod([a, b], [.34, .32]), .02), ring), lime, .03, .012, .5, 3 + s))
    add('body', shape(melt(.1, *[rod([(.36 * cos(t), .06 + .3 * sin(t), .06 + .05 * sin(t)) for t in np.linspace(0, 2 * pi, 25)], .09)]), green, .025, .01, .4, 6)); add('body', shape(rod([(0, .1, -.3), (0, .06, .4)], .27), SKIN, .03, 0))
    for s in (-1, 1): add('body', shape(rod([(s * .66, -.92, -1.03), (s * .5, -1.12, -.98)], .17), SKIN, .025, .008, .3, 8))
    # the head: its middle is the origin of the joint
    face = melt(.3, ball((0, 0, .12), (.84, .8, .82)), ball((0, -.1, -.3), (.66, .62, .52)), ball((-.42, -.32, -.22), .34), ball((.42, -.32, -.22), .34))
    add('head', shape(face, SKIN, .028, .012, .5, 10)); add('head', shape(ball((0, -.86, -.08), (.13, .13, .12)), clay('#c67a4d', .2, .4), .015, .004, .2, 11))
    for s in (-1, 1):
        add('head', shape(cut(ball((s * .84, .04, -.02), (.14, .2, .25)), ball((s * .97, -.1, -.02), (.09, .11, .15)), k=.08), SKIN, .02, .006, .3, 12)); add('head', shape(only(ball((s * .47, -.5, -.28), (.19, .16, .13)), fat(face, .02), .02), BLUSH, .015, 0))
    faces(add, pose, face, .29, .04, (.085, .05, .115), hair)
    # curls
    g = np.random.default_rng(4); curls = []
    for i in range(150):
        z = 1 - (i + .5) / 150 * 1.35; r = np.sqrt(max(0, 1 - z * z)); t = i * 2.39996; d = np.array((r * cos(t), r * sin(t), z))
        if d[1] < -.05 and d[2] < .62 + .07 * sin(6 * d[0]): continue
        if d[2] < .1 and abs(d[0]) > .8 and d[1] < .25: continue
        curls.append(ball(d * (.86, .82, .86) + (0, .04, .16) + g.normal(0, .02, 3), g.uniform(.2, .27)))
    add('head', shape(melt(.035, *curls), hair, .026, .01, .2, 14)); add('head', shape(ball((0, .13, .25), (.85, .72, .78)), hair, .04, 0))
    phone(add, clay('#8fd334', .35, .5), pose)

def faces(add, pose, face, out, high, size, brows):
    """Eyes, brows and mouth, new for every take: pose['eyes'] 1 open .. 0 shut, pose['look'] sideways and down, pose['smile'], pose['laugh']."""
    on = lambda x, z, lift=0: (x, -float(depth(face, x, z)) - lift, z); lift = .05 * pose.get('brows', 0)
    for s in (-1, 1):
        x = s * out; open_ = pose['eyes'] if not (pose.get('wink') and s == 1) else 0; a, b = pose['look']
        add('head', shape(rod([on(x + s * dx, high + dz + lift, .015) for dx, dz in ((-.17, .27), (-.05, .325), (.08, .32), (.19, .25))], [.034, .05, .048, .026]), brows, .012, .004, .2, 13))
        if open_ > .3:
            c = np.array(on(x, high, -.012)); add('head', shape(ball(c, (size[0] * 1.45, .05, size[2] * 1.3 * min(1, open_))), WHITE, .01, 0))
            c = np.array(on(x + a * .035, high + b * .035, .012)); add('head', shape(ball(c, (size[0], .05, size[2] * open_)), INK, .009, 0)); add('head', shape(ball(c + (-.03, -.042, .045 * open_), .026), WHITE, .006, 0))
        else: add('head', shape(rod([on(x + dx, high + dz, .012) for dx, dz in ((-.13, -.03), (-.06, .025), (.03, .035), (.13, -.02))], .026), INK, .009, 0))
    w, z = .24 + .03 * pose['smile'], -.34
    if pose.get('laugh'):
        c = np.array(on(0, z - .02, -.02)); gap = only(ball(c, (.25, .1, .2)), slab((0, c[1], z - .17), (.4, .4, .17), .02), .03); add('head', shape(gap, clay('#6b221c', 0), .011, 0))
        add('head', shape(only(ball(c - (0, .012, 0), (.24, .1, .19)), slab((0, c[1], z - .03), (.21, .4, .036), .015), .01), WHITE, .008, 0)); add('head', shape(only(ball(c - (0, .012, 0), (.23, .1, .185)), ball((0, c[1], z - .22), (.13, .3, .09)), .01), clay('#e0675c', 0), .009, 0))
    else: add('head', shape(rod([on(x, z + (.16 * abs(x / w) ** 2 - .05) * pose['smile'], .004) for x in np.linspace(-w, w, 11)], [.016, .024, .028, .03, .03, .03, .03, .03, .028, .024, .016]), clay('#5e2417', 0), .008, 0))

def phone(add, colour, pose):
    add('hands', shape(slab((0, 0, .1), (.44, .075, .78), .07), colour, .02, .006, .4, 20))
    add('hands', shape(slab((.2, -.085, .62), (.15, .035, .17), .03), clay('#17402c', .2), .012, 0)); [add('hands', shape(ball((.2, -.125, z), .055), INK, .01, 0)) for z in (.69, .55)]
    for s in (-1, 1):
        palm, thumb = hand(s, pose['tap'] if s == pose.get('hand', 1) else 0); add('hands', shape(palm, SKIN, .02, .008, .25, 22 + s)); add('hands', shape(thumb, SKIN, .02, .004, .25, 25 + s))

def gran(add, pose):
    lime, cream, silver, green = clay('#a9d845', .5, .6), clay('#fff3dd', .4, .6), clay('#c3bec6', .6, .5), clay('#1c5c3c', .3, .4)
    trunk = melt(.4, ball((0, .1, -1.15), (1.0, .7, 1.3)), rod([(-.7, .1, -.32), (.7, .1, -.32)], .38)); arms = [rod([(s * .84, .08, -.38), (s * 1.12, -.2, -1.2), (s * .6, -1.0, -1.02)], [.36, .35, .27]) for s in (-1, 1)]
    opening = rod([(0, -.45, .1), (0, -.62, -.6), (0, -.75, -2.4)], [.5, .4, .34])
    add('body', shape(melt(.16, cut(trunk, opening, k=.12), *arms), lime, .035, .02, .5, 31)); add('body', shape(fat(trunk, -.07), cream, .035, .012, .5, 32))
    add('body', shape(rod([(.3 * cos(t), .04 + .27 * sin(t), .04 + .04 * sin(t)) for t in np.linspace(0, 2 * pi, 25)], .075), cream, .022, .008, .4, 33)); add('body', shape(rod([(0, .1, -.3), (0, .06, .4)], .25), SKIN, .03, 0))
    for s in (-1, 1):
        add('body', shape(rod([(s * .7, -.88, -1.03), (s * .62, -.98, -1.02)], .275), lime, .025, .01, .4, 34)); add('body', shape(rod([(s * .66, -.92, -1.03), (s * .5, -1.12, -.98)], .16), SKIN, .025, .008, .3, 35))
    # a sprig of leaves on the cardigan
    at = lambda x, z: (x, -float(depth(trunk, x, z)), z); stem = [at(.44, -.98), at(.52, -.78), at(.56, -.55), at(.54, -.36)]; add('body', shape(rod(stem, .022), green, .012, 0))
    for (x, z), turn in zip(((.4, -.8), (.66, -.72), (.42, -.58), (.7, -.5), (.46, -.36), (.62, -.28)), (.8, -.8, .7, -.8, .5, -.3)):
        x_, y_, z_ = at(x, z); add('body', shape(rod([(x_ - .06 * sin(-turn), y_, z_ - .07), (x_, y_ - .01, z_), (x_ + .06 * sin(-turn), y_, z_ + .07)], [.03, .055, .015]), green, .012, 0))
    face = melt(.3, ball((0, 0, .1), (.82, .8, .8)), ball((0, -.08, -.32), (.64, .62, .5)), ball((-.42, -.32, -.24), .34), ball((.42, -.32, -.24), .34))
    add('head', shape(face, SKIN, .028, .012, .5, 40)); add('head', shape(ball((0, -.86, -.12), (.13, .14, .13)), clay('#c67a4d', .2, .4), .015, .004, .2, 41))
    for s in (-1, 1):
        add('head', shape(only(ball((s * .47, -.5, -.34), (.18, .16, .13)), fat(face, .02), .02), BLUSH, .015, 0))
        ring = [(s * .33 + .25 * np.sign(cos(t)) * abs(cos(t)) ** .8, -.9 + .32 * (s * .33 + .25 * cos(t)) ** 2, .03 + .215 * np.sign(sin(t)) * abs(sin(t)) ** .8) for t in np.linspace(0, 2 * pi, 41)]
        add('head', shape(rod(ring, .036), green, .012, .003, .2, 44)); add('head', shape(rod([(s * .57, -.8, .07), (s * .84, -.3, .08)], .034), green, .012, 0)); add('head', shape(ball((s * .86, -.12, -.42), .105), clay('#ffc62b', .2), .014, .003, .2, 45))
    add('head', shape(rod([(-.09, -.92, .06), (0, -.94, .09), (.09, -.92, .06)], .032), green, .012, 0))
    faces(add, pose, face, .32, .05, (.075, .05, .1), silver)
    # a bob: a cap of hair, two full sides and a parting swept to one side
    cap = melt(.25, ball((0, .16, .24), (.97, .86, .88)), rod([(-.84, .02, .3), (-.99, -.02, -.2), (-.86, -.12, -.62)], [.3, .34, .2]), rod([(.84, .02, .3), (.99, -.02, -.2), (.86, -.12, -.62)], [.3, .34, .2]), rod([(-.7, .5, -.2), (0, .72, -.3), (.7, .5, -.2)], .42))
    fringe = melt(.12, rod([(.2, -.55, .98), (-.25, -.72, .84), (-.66, -.56, .5), (-.88, -.3, .1)], [.16, .2, .19, .15]), rod([(.2, -.55, .98), (.5, -.62, .82), (.76, -.46, .5), (.9, -.25, .1)], [.16, .18, .17, .15]), rod([(.15, -.4, 1.02), (-.4, -.5, .92), (-.8, -.2, .5)], [.17, .2, .2]))
    add('head', shape(cut(melt(.12, cap, fringe), melt(.2, ball((0, -.75, -.12), (.66, .6, .62)), ball((0, -.7, -.5), (.6, .5, .5))), k=.1), silver, .028, .016, .35, 46))
    phone(add, clay('#174a32', .35, .5), pose)

def depth(f, x, z):
    y = np.linspace(-2, .5, 400); d = f(np.stack([np.full(400, x), y, np.full(400, z)], -1)); return -y[np.argmax(d < 0)]

def stand(who, pose, base=Matrix.Identity(4)):
    """Puts somebody on the stage and returns their pieces. base is where the middle of the chest goes."""
    things = []
    joints = {'body': Matrix.Translation((0, 0, 0)) @ Matrix.Scale(1, 4),
              'head': Matrix.Translation((0, -.06, .98 + pose.get('bob', 0))) @ Euler([radians(a) for a in pose['head']]).to_matrix().to_4x4(),
              'hands': Matrix.Translation((0, -1.22, -.78 + pose.get('lift', 0))) @ Euler([radians(a) for a in pose.get('phone', (-28, 0, 0))]).to_matrix().to_4x4()}
    def add(joint, me): o = bpy.data.objects.new(who, me); o.matrix_world = base @ joints[joint]; bpy.context.scene.collection.objects.link(o); things.append(o)
    {'boy': boy, 'gran': gran}[who](add, pose); return things

def poses(who):
    """The takes: eight for scrolling and tapping, then six for looking at the splash."""
    turn = 16 if who == 'boy' else -14; look = (.2 if who == 'boy' else -.2, -1)
    base = dict(eyes=.9, look=look, smile=1, tap=0, head=(9, 0, turn), brows=.4)
    calm = [dict(), dict(tap=1), dict(tap=0, head=(10, 1, turn)), dict(tap=1, head=(11, 1, turn + 1), lift=.01), dict(eyes=0, head=(11, 2, turn + 1), lift=.01), dict(tap=1, head=(10, 1, turn), smile=1.25), dict(head=(9, 0, turn), smile=1.3), dict(tap=1, smile=1.1)]
    s = 1 if who == 'boy' else -1
    up = [dict(eyes=0, head=(8, 0, turn)), dict(eyes=1.15, look=(s, 0), smile=.6, head=(-2, 4 * s, turn + 14 * s), bob=.03), dict(eyes=1.2, look=(s, 0), laugh=1, brows=1.4, head=(-5, 6 * s, turn + 18 * s), bob=.06), dict(eyes=0, laugh=1, brows=1.4, head=(-6, 4 * s, turn + 18 * s), bob=.02), dict(eyes=0, laugh=1, brows=1.4, head=(-4, 7 * s, turn + 16 * s), bob=.07), dict(eyes=1, look=(s * .5, 0), smile=1.4, head=(4, 2 * s, turn + 8 * s), bob=.02)]
    out = [{**base, **p} for p in calm + up]
    if who == 'gran': out[5]['wink'] = out[6]['wink'] = True
    return out

if __name__ == '__main__':
    out, who = sys.argv[1:3]; take, W, S = (int(sys.argv[i]) if len(sys.argv) > i else d for i, d in ((3, 0), (4, 600), (5, 16)))
    for o in list(bpy.data.objects): bpy.data.objects.remove(o)
    scene = bpy.context.scene; scene.render.engine = 'CYCLES'; scene.cycles.samples = S; scene.cycles.use_denoising = True; scene.view_settings.view_transform = 'Standard'
    world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True; world.node_tree.nodes['Background'].inputs[0].default_value = (.95, .96, 1, 1); world.node_tree.nodes['Background'].inputs[1].default_value = .7
    light = bpy.data.lights.new('s', 'SUN'); light.energy, light.angle, light.color = 2.7, radians(12), (1, .96, .88); o = bpy.data.objects.new('s', light); o.rotation_euler = [radians(a) for a in (46, 10, 38)]; scene.collection.objects.link(o)
    cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); eye.location = (0, -14, .6); eye.rotation_euler = (radians(89), 0, 0); cam.lens = 118; scene.collection.objects.link(eye); scene.camera = eye
    stand(who, poses(who)[take], Matrix.Rotation(radians(22 if who == 'boy' else -22), 4, 'Z'))
    scene.render.resolution_x, scene.render.resolution_y = W, W; scene.render.filepath = out; bpy.ops.render.render(write_still=True)
