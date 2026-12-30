"""The puppy on the card "Live checks": one skin over bones, with a short coat. It faces -y, sits on z = 0 and is about 4.9 high.
   Try-out: python dog.py out.png [width] [samples] [turn]"""
import sys
from math import cos, pi, radians, sin
import bpy
import numpy as np
from mathutils import Euler
from scipy.spatial import cKDTree
sys.path.insert(0, __file__.rsplit('/', 1)[0])
from dough import clay, srgb
from people import ball, rod, melt, cut, only, half, shape, fat, slab, arc

CREAM, TAN, BROWN = (np.array(srgb(c)[:3]) for c in ('#fbeeda', '#d68f49', '#9c5b2b'))
step = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))
NECK = np.array((0, -.12, 3.0)); HEAD = np.array((0, -.42, 3.72))                 # where the head turns, and its middle

# ---- The shape ----
def both(make): return [make(s) for s in (-1, 1)]
def trunk():
    back = rod([(0, 1.02, .82), (0, .62, 1.45), (0, .16, 2.15), (0, -.08, 2.72), (0, -.2, 3.25)], [.86, .86, .74, .55, .5])
    chest = melt(.4, ball((0, -.30, 2.02), (.62, .56, .74)), ball((0, -.36, 2.5), (.42, .36, .5)))
    hips = both(lambda s: melt(.3, ball((s * .66, .72, .82), (.46, .82, .78)), ball((s * .74, .1, .62), (.34, .46, .46))))
    hind = both(lambda s: melt(.12, rod([(s * .86, .62, .22), (s * .92, -.05, .19), (s * .95, -.36, .2)], [.24, .21, .23]), *[ball((s * .95 + k * .135, -.58 - .05 * (k == 0), .165), (.105, .2, .15)) for k in (-1, 0, 1)]))
    return melt(.34, melt(.45, back, chest), *hips), hind
def leg(s):
    """One front leg, from the shoulder to the toes."""
    x = s * .40
    bone = rod([(x * 1.05, -.18, 2.05), (x * 1.08, -.36, 1.35), (x, -.50, .75), (x, -.56, .32)], [.42, .32, .25, .235])
    paw = melt(.1, ball((x, -.66, .21), (.29, .32, .2)), *[ball((x + k * .125, -.9 - .045 * (abs(k) < 1), .15), (.115, .18, .15)) for k in (-1.25, -.42, .42, 1.25)])
    return cut(melt(.16, bone, paw), *[rod([(x + k * .125, -.86, .3), (x + k * .125, -1.12, .22), (x + k * .125, -1.14, .02)], .022) for k in (-.83, 0, .83)], k=.05)
def head():
    c = HEAD
    at = lambda x, y, z: (x, c[1] + y, c[2] + z)
    skull = melt(.3, ball(at(0, .06, .2), (.72, .74, .64)), ball(at(-.36, -.2, -.1), (.40, .46, .42)), ball(at(.36, -.2, -.1), (.40, .46, .42)))
    brow = both(lambda s: ball(at(s * .33, -.44, .40), (.2, .16, .12)))
    muzzle = melt(.2, rod([at(0, -.5, -.08), at(0, -.88, -.12), at(0, -1.13, -.13)], [.37, .30, .235]), *both(lambda s: ball(at(s * .155, -1.0, -.24), (.2, .3, .2))))
    return melt(.17, melt(.22, skull, *brow), muzzle)
def chin():
    c = HEAD; return melt(.14, rod([(0, c[1] - .35, c[2] - .36), (0, c[1] - .7, c[2] - .42), (0, c[1] - .99, c[2] - .40)], [.25, .2, .16]))
def groove():
    """The line under the nose, and the two lips."""
    c = HEAD; at = lambda x, y, z: (x, c[1] + y, c[2] + z)
    return [rod([at(0, -1.36, -.14), at(0, -1.33, -.34)], .018)]
EYE = [np.array((s * .315, HEAD[1] - .59, HEAD[2] + .10)) for s in (-1, 1)]
def ear_():
    """An ear hanging down from the origin, broad and thin, its tip round. It is bent afterwards."""
    f = rod([(0, 0, .02), (0, -.03, -.3), (0, -.07, -.72), (0, -.1, -1.02)], [.2, .37, .40, .24])
    g = lambda p: f(p * (3.2, 1, 1)) * .55
    g.box = (np.array((-.2, -.6, -1.4)), np.array((.2, .5, .35))); return g
def tail_(): return rod(arc([(0, 0, 0), (0, .5, .0), (0, 1.0, .06), (0, 1.42, .16)], 12), np.interp(np.linspace(0, 1, 12), (0, .3, .75, 1), (.23, .22, .17, .07)))

# ---- Colour: a cream dog with a tan back, tan sides of the head and a cream blaze ----
def coat(p, part):
    x, y, z = p.T; wave = .07 * np.sin(5 * x + 3 * z) + .06 * np.sin(7 * y - 4 * z + 1) + .05 * np.sin(11 * z + 6 * x)
    if part == 'head':
        q = p - HEAD; blaze = .13 + .17 * step(.5, -.35, q[:, 2]) + .06 * step(.5, .9, q[:, 2]) + wave * .5
        tan = step(blaze - .035, blaze + .035, np.abs(q[:, 0])) * step(-.74, -.56, q[:, 1] + wave * .6) * step(-.5, -.34, q[:, 2] + wave)
        tan *= step(2.92, 3.14, z + wave); dark = .35 * step(.1, .6, q[:, 2])
    elif part == 'ear': tan = np.ones(len(p)); dark = .55 + .3 * step(-.3, -1.1, z)
    elif part == 'tail': tan = step(1.12, .98, y + wave); dark = np.full(len(p), .25)
    else:
        saddle = step(-.05, .2, y + .28 * np.abs(x) + wave - .16 * step(1.2, 2.6, z)) * step(.55, .95, z + wave + .3 * step(.5, .9, np.abs(x)))
        spot = step(.05, -.05, np.linalg.norm((p - (-.95, .62, .98)) / (.6, .52, .5), axis=1) - 1 + wave); tan = np.maximum(saddle, spot); dark = .3 * step(1.0, 2.2, z) + .1
        if part == 'leg': tan = tan * 0
    tan, dark = tan[:, None], dark[:, None]
    return CREAM * (1 - tan) + (TAN * (1 - dark) + BROWN * dark) * tan
def flow(p, n, part):
    """Which way the hair lies."""
    if part == 'head':
        q = p - HEAD; d = np.stack([q[:, 0] * .8, np.full(len(p), .9), -.25 + 0 * q[:, 2]], 1); low = step(-.35, -.7, q[:, 2])[:, None]; d = d * (1 - low) + np.array((0, .15, -1)) * low
    elif part == 'tail': d = np.tile((0, 1., .1), (len(p), 1))
    elif part == 'ear': d = np.tile((0, -.12, -1.), (len(p), 1))
    else: d = np.stack([p[:, 0] * .25, .45 * step(.4, 1.6, p[:, 2]), np.full(len(p), -1.)], 1)
    d = d - (d * n).sum(1)[:, None] * n; return d / np.maximum(np.linalg.norm(d, axis=1), 1e-6)[:, None]

def points(me): v = np.empty(len(me.vertices) * 3); me.vertices.foreach_get('co', v); return v.reshape(-1, 3)
def normals(me): v = np.empty(len(me.vertices) * 3); me.vertices.foreach_get('normal', v); return v.reshape(-1, 3)
def colour_from(name, rough, sheen=.0):
    m = bpy.data.materials.new(name); m.use_nodes = True; n, l = m.node_tree.nodes, m.node_tree.links; p = n['Principled BSDF']; a = n.new('ShaderNodeAttribute'); a.attribute_name = 'tint'
    l.new(a.outputs['Color'], p.inputs['Base Color']); p.inputs['Roughness'].default_value = rough; p.inputs['Specular IOR Level'].default_value = .2; p.inputs['Sheen Weight'].default_value = sheen; return m

class Part:
    """A skin with its coat; 'bend' moves every place of it."""
    def __init__(self, kind, f, fine=.028, hairs=26000, long=.1, bare=None, press=.008, seed=0):
        self.kind = kind; dummy = SKIN; me = shape(f, dummy, fine, press, .5, seed); self.me = me; self.p = points(me); self.n = normals(me); g = np.random.default_rng(seed + 5)
        tint = np.concatenate([coat(self.p, kind) * .98, np.ones((len(self.p), 1))], 1); a = me.attributes.new('tint', 'FLOAT_COLOR', 'POINT'); a.data.foreach_set('color', tint.ravel().astype(np.float32))
        tri = np.empty(len(me.polygons) * 3, int); me.polygons.foreach_get('vertices', tri); tri = tri.reshape(-1, 3); q = self.p[tri]; area = np.linalg.norm(np.cross(q[:, 1] - q[:, 0], q[:, 2] - q[:, 0]), axis=1)
        k = g.choice(len(tri), hairs, p=area / area.sum()); u = g.random((hairs, 2)); u = np.where(u.sum(1, keepdims=True) > 1, 1 - u, u); w = np.stack([1 - u.sum(1), u[:, 0], u[:, 1]], 1)
        root = (q[k] * w[..., None]).sum(1); nor = (self.n[tri[k]] * w[..., None]).sum(1); nor /= np.linalg.norm(nor, axis=1)[:, None]
        length = long(root) if callable(long) else np.full(hairs, long)
        if bare is not None: length = length * bare(root)
        keep = length > .012; root, nor, length = root[keep], nor[keep], length[keep]
        lie = flow(root, nor, kind) + g.normal(0, .11, root.shape); clump = .5 * np.sin(root * 9 + g.uniform(0, 6, 3)); lie = lie + .30 * clump
        L = (length * g.uniform(.7, 1.15, len(length)))[:, None]; self.hair = np.stack([root - nor * .01, root + (nor * .40 + lie * .45) * L * .5, root + (nor * .30 + lie * 1.1) * L], 1)
        self.tint = np.concatenate([coat(root, kind) * g.uniform(.95, 1.05, (len(root), 1)), np.ones((len(root), 1))], 1).clip(0, 1)
    def show(self, bend):
        """The objects for one take."""
        me = self.me.copy(); me.vertices.foreach_set('co', bend(self.p).ravel()); me.update(); me.materials.clear(); me.materials.append(SKIN); o = bpy.data.objects.new('skin', me); bpy.context.scene.collection.objects.link(o)
        n = len(self.hair); h = bpy.data.hair_curves.new('coat'); h.add_curves([3] * n); h.attributes['position'].data.foreach_set('vector', bend(self.hair.reshape(-1, 3)).astype(np.float32).ravel())
        r = h.attributes.get('radius') or h.attributes.new('radius', 'FLOAT', 'POINT'); r.data.foreach_set('value', np.tile((.0075, .006, .0012), n).astype(np.float32))
        t = h.attributes.new('tint', 'FLOAT_COLOR', 'CURVE'); t.data.foreach_set('color', self.tint.astype(np.float32).ravel()); h.materials.append(COAT); q = bpy.data.objects.new('coat', h); bpy.context.scene.collection.objects.link(q); return [o, q]

def turn(p, where, angles): m = np.array(Euler([radians(a) for a in angles]).to_matrix()); return (p - where) @ m.T + where
def gloss(code, rough, coat_=0): m = clay(code, 0); b = m.node_tree.nodes['Principled BSDF']; b.inputs['Roughness'].default_value = rough; b.inputs['Coat Weight'].default_value = coat_; b.inputs['Coat Roughness'].default_value = .06; b.inputs['Specular IOR Level'].default_value = .5; return m

class Dog:
    def __init__(self):
        global SKIN, COAT
        SKIN, COAT = colour_from('skin', .8), colour_from('coat', .55); body, hind = trunk(); c = HEAD
        no_eye = lambda p: np.min([step(.17, .25, np.linalg.norm(p - e, axis=1)) for e in EYE], 0)
        near = lambda p: no_eye(p) * step(.12, .26, np.linalg.norm((p - (0, c[1] - 1.3, c[2] + .02)) / (1.1, 1, 1), axis=1)) * step(0, .06, np.abs(p[:, 0]) + .12 * (p[:, 1] > c[1] - 1.2) + .3 * (p[:, 2] > c[2] - .1))
        face = lambda p: .045 + .11 * step(c[1] - .95, c[1] - .1, p[:, 1])
        sockets = [ball(e + (0, -.03, .015), .2) for e in EYE]
        self.body = Part('body', melt(.2, body, *hind), .034, 150000, lambda p: .035 + .07 * step(.2, .8, p[:, 2]) + .08 * step(.5, 1.5, p[:, 2]) * step(3.2, 2.4, p[:, 2]) + .03 * (p[:, 1] < 0), seed=1)
        self.legs = [Part('leg', leg(s), .028, 42000, lambda p: .022 + .075 * step(.3, 1.6, p[:, 2]), seed=2 + s) for s in (-1, 1)]
        neck = rod([(0, -.02, 2.75), (0, -.2, 3.25), (0, c[1] + .1, c[2] - .1)], [.55, .5, .52])
        whole = cut(melt(.2, head(), neck), *sockets, *groove(), k=.05)
        self.head = Part('head', whole, .024, 120000, face, near, .005, 6)
        self.jaw = Part('head', chin(), .02, 14000, .04, None, .003, 7)
        self.ears = [Part('ear', ear_(), .02, 36000, .085, None, .004, 8 + s) for s in (-1, 1)]
        self.tail = Part('tail', tail_(), .022, 24000, lambda p: .1 + .09 * step(.4, 1.1, p[:, 1]), None, .004, 12)
        self.nose = shape(cut(melt(.1, ball((0, c[1] - 1.335, c[2] + .015), (.185, .12, .125)), ball((0, c[1] - 1.36, c[2] - .07), (.09, .09, .09))), *both(lambda s: ball((s * .095, c[1] - 1.455, c[2] + .0), (.042, .05, .036))), k=.03), gloss('#231a1a', .32, .5), .009, .003, .06)
        self.eye = [shape(ball(e, .178), gloss('#6b3514', .06, 1), .011, 0) for e in EYE]
        self.black = []
        for e in EYE: self.black.append(shape(only(ball(e, .1805), ball(e + (.0, -.175, .0), .135), .002), gloss('#070505', .05, 1), .008, 0))
        self.glint = [shape(ball(e + (-.045, -.163, .066), (.042, .02, .044)), gloss('#ffffff', .3), .005, 0) for e in EYE]
        for m in self.glint: b = m.materials[0].node_tree.nodes['Principled BSDF']; b.inputs['Emission Color'].default_value = (1, 1, 1, 1); b.inputs['Emission Strength'].default_value = .9
        self.rim = [shape(cut(ball(e + (0, .012, 0), (.208, .196, .194)), ball(e + (0, -.15, .012), (.178, .26, .172)), k=.02), gloss('#2a1610', .6), .009, 0) for e in EYE]
        self.lid = [shape(only(ball(e + (0, .004, 0), .198), half(e + (0, 0, .0), (0, -.0, -1)), .01), SKIN, .012, 0) for e in EYE]
        for m in self.lid: a = m.attributes.new('tint', 'FLOAT_COLOR', 'POINT'); a.data.foreach_set('color', np.tile((*(TAN * .8 + BROWN * .2), 1), (len(m.vertices), 1)).ravel().astype(np.float32))
        mouth = lambda p: only(melt(.1, rod([(0, c[1] - .35, c[2] - .33), (0, c[1] - 1.0, c[2] - .33)], [.24, .17])), half((0, 0, c[2] - .33), (0, 0, 1)), .03)
        self.gum = shape(mouth(0), gloss('#4a1716', .5), .014, 0)
        self.tongue = shape(melt(.05, *[ball((s * .06, 0, 0), (.13, .56, .05)) for s in (-1, 1)]), gloss('#ef7f86', .35, .25), .012, .003, .2)
        ring = [(.66 * cos(t), .63 * sin(t), .08 * sin(t)) for t in np.linspace(0, 2 * pi, 49)]
        self.collar = shape(rod(ring, .1), clay('#17704d', .5, .5), .016, .006, .3)
        tag = only(ball((0, 0, 0), .24), slab((0, 0, 0), (.4, .05, .4), .03), .02); self.tag = shape(tag, gloss('#ffc62b', .4), .01, .003, .2)

    def pose(self, look=(0, 0, 0), ears=(0, 0), wag=0, up=0, mouth=0, tongue=0, blink=0, breath=0, paw=0, nod=0, lift=0, down=0):
        """look: turn of the head (down, sideways lean, round) in degrees; ears: 0 hanging to 1 pricked; wag and up: the tail in degrees; mouth: 0 to 1;
           nod: the head goes forward; down: the chest bows; paw: 0 to 1, the left front paw rises."""
        out = []; look = np.array(look, float)
        def chest(p):
            q = p.copy(); w = step(1.0, 2.6, p[:, 2]); q += (p - (0, .1, 2.0)) * (.022 * breath * np.exp(-((p[:, 2] - 1.9) / .7) ** 2))[:, None]
            a = radians(down); m = np.array(Euler((a, 0, 0)).to_matrix()); r = (q - (0, .8, .9)) @ m.T + (0, .8, .9); return q + (r - q) * w[:, None]
        def neck(p):
            """The head turns, the neck follows bit by bit."""
            w = step(2.75, 3.4, p[:, 2])[:, None]; p0 = p; p = p + (p - NECK) * .36 * w; half_ = turn(p, NECK, look * .5); full = turn(half_, NECK + (0, -.15, .45), look * .5); q = p + (full - p) * w; q[:, 1] -= .3 * nod * w[:, 0]; q[:, 2] -= (.1 * nod + .2) * w[:, 0]; return chest(q)
        jaw_at = np.array((0, HEAD[1] - .2, HEAD[2] - .3)); jaw = lambda p: neck(turn(p, jaw_at, (26 * mouth, 0, 0)))
        out += self.body.show(chest)
        for s, me in zip((-1, 1), self.legs):
            def bend(p, s=s):
                if s < 0 or not paw: return chest(p)
                a = turn(p, np.array((.4, -.5, .72)), (45 * paw, 0, 0)); q = p + (a - p) * step(.95, .55, p[:, 2])[:, None]                     # wrist
                b = turn(q, np.array((.42, -.3, 1.45)), (-62 * paw, 0, 0)); return chest(q + (b - q) * step(1.75, 1.25, p[:, 2])[:, None])
            out += me.show(bend)
        out += self.head.show(neck) + self.jaw.show(jaw)
        def add(me, bend): m = me.copy(); m.vertices.foreach_set('co', bend(points(me)).ravel()); m.update(); o = bpy.data.objects.new('p', m); bpy.context.scene.collection.objects.link(o); out.append(o)
        add(self.nose, neck); add(self.gum, jaw)
        for i, e in enumerate(EYE):
            add(self.rim[i], neck)
            for me in (self.eye, self.black, self.glint): add(me[i], neck)
            add(self.lid[i], lambda p: neck(turn(turn(p, e, (0, (1, -1)[i] * 9 * (1 - blink), 0)), e, (-96 + 128 * blink, 0, 0))))
        if tongue:
            def hang(p):
                t = np.clip((.5 - p[:, 1]) / 1.0, 0, 1); a = radians(75) * step(.55, .95, t) * tongue; q = p.copy(); q[:, 1] = HEAD[1] - .5 - (t * .62) * (.6 + .4 * tongue) ; q[:, 2] = HEAD[2] - .36 + p[:, 2] * 1 - .3 * tongue * step(.6, 1.15, t) - .02; return jaw(q)
            add(self.tongue, hang)
        for s, me, k in zip((-1, 1), self.ears, ears):
            root = HEAD + (s * .56, .1, .47)
            def bend(p, s=s, k=k, root=root):
                """k = 0: it folds over and hangs beside the cheek; k = 1: the root stands up and only the tip flops."""
                t = np.clip(-p[:, 2] / 1.05, 0, 1.3); start, fold = radians(98 + 62 * k), radians(4 + 56 * k)
                a = start + (fold - start) * step(.0, .42 + .4 * k, t); n = 40; u = np.linspace(0, 1.4, n); aa = start + (fold - start) * step(.0, .42 + .4 * k, u)
                # the middle line: the angle is measured from straight down
                line = np.cumsum(np.stack([np.sin(aa), -np.cos(aa)], 1), 0) * (u[1] * 1.05); lx, lz = np.interp(t, u, line[:, 0]), np.interp(t, u, line[:, 1]); over = np.minimum(0, -p[:, 2]) * -1
                q = np.stack([lx + p[:, 0] * np.cos(a), p[:, 1] + .1 * t, lz + p[:, 0] * np.sin(a) + over * .4], 1); q[:, 0] *= s; q = turn(q, np.zeros(3), (0, 0, -s * (48 - 8 * k))); return neck(q + root)
            out += me.show(bend)
        def wagged(p):
            t = np.clip(p[:, 1] / 1.42, 0, 1); a = radians(wag) * (.45 + .55 * t); b = radians(up) * (.5 + .5 * t); q = np.stack([p[:, 0] * np.cos(a) - p[:, 1] * np.sin(a), p[:, 0] * np.sin(a) + p[:, 1] * np.cos(a) * np.cos(b), p[:, 2] + p[:, 1] * np.sin(b)], 1); return q + (0, 1.62, .32)
        out += self.tail.show(wagged)
        ring = lambda p: neck(turn(p, np.zeros(3), (14, 0, 0)) + (0, -.16, 2.86)); add(self.collar, ring); add(self.tag, lambda p: ring(turn(p, np.zeros(3), (-14, 0, 0)) + (0, -.80, -.34)))
        return out

if __name__ == '__main__':
    out = sys.argv[1]; W, S, T = (int(sys.argv[i]) if len(sys.argv) > i else d for i, d in ((2, 500), (3, 16), (4, 38)))
    for o in list(bpy.data.objects): bpy.data.objects.remove(o)
    scene = bpy.context.scene; scene.render.engine = 'CYCLES'; scene.cycles.samples, scene.cycles.use_denoising, scene.cycles.max_bounces = S, True, 5; scene.view_settings.view_transform = 'Standard'; scene.render.film_transparent = False
    w = bpy.data.worlds.new('w'); scene.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = (.95, .96, 1, 1); w.node_tree.nodes['Background'].inputs[1].default_value = .72
    light = bpy.data.lights.new('sun', 'SUN'); light.energy, light.angle, light.color = 2.6, radians(9), (1, .96, .89); lamp = bpy.data.objects.new('sun', light); lamp.rotation_euler = [radians(a) for a in (44, 6, 34)]; scene.collection.objects.link(lamp)
    cam = bpy.data.cameras.new('c'); eye = bpy.data.objects.new('c', cam); a = radians(9); eye.rotation_euler = (pi / 2 - a, 0, 0); eye.location = (0, -30 * cos(a), 2.6 + 30 * sin(a)); cam.lens = 36 * 30 / 13; scene.collection.objects.link(eye); scene.camera = eye
    scene.render.resolution_x, scene.render.resolution_y = W * 2, W; plane = bpy.data.meshes.new('g'); plane.from_pydata([(-40, -40, 0), (40, -40, 0), (40, 40, 0), (-40, 40, 0)], [], [(0, 1, 2, 3)]); plane.materials.append(clay('#f2b52a', 0)); scene.collection.objects.link(bpy.data.objects.new('g', plane))
    dog = Dog(); poses = [dict(mouth=.6, tongue=1, wag=35, up=25, look=(3, -4, -16)), dict(ears=(1, 1), look=(-2, 12, -14), wag=-20, up=40, paw=1)]
    from mathutils import Matrix
    for k, pose in enumerate(poses):
        for o in dog.pose(**pose): o.matrix_world = Matrix.Translation((-3.1 + 6.2 * k, 0, 0)) @ Matrix.Rotation(radians(T), 4, 'Z')
    scene.render.filepath = out; bpy.ops.render.render(write_still=True)
