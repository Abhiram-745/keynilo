"""The guardian: a soft vinyl shield with a face, arms and trainers."""
import math

import bpy
import numpy as np

from shapes import Flat, Space, blend, ellipse, path, pillow, stroke
from studio import vinyl

# The app's own shield, on its 120 x 132 grid.
SHIELD = "M60 5C62.8 5 65.3 6 67.4 7.9C76.4 16 88.3 21.2 101.4 22.6C108.3 23.3 113 28.2 113 35V54C113 87.5 94.6 112.6 66.6 125.4C62.4 127.3 57.6 127.3 53.4 125.4C25.4 112.6 7 87.5 7 54V35C7 28.2 11.7 23.3 18.6 22.6C31.7 21.2 43.6 16 52.6 7.9C54.7 6 57.2 5 60 5Z"
DEEP = .66


def outline(scale=1.0):
    p = path(SHIELD) * np.array([.0205, .0183]) + np.array([-1.23, 1.2])
    mid = np.array([0, .06])
    return (p - mid) * scale + mid


def child(o, parent):
    o.parent = parent
    return o


def holder(name, at=(0, 0, 0), parent=None):
    o = bpy.data.objects.new(name, None)
    o.location = at
    o.parent = parent
    bpy.context.collection.objects.link(o)
    return o


class Guardian:
    def __init__(self, legs=True):
        rim = vinyl("rim", "#2fa834", other="#a9f06c")
        limb = vinyl("limb", "#36ad39")
        ink = vinyl("ink", "#041000", rough=.22, coat=.15, soft=0)
        ink.node_tree.nodes["Principled BSDF"].inputs["Specular IOR Level"].default_value = .25
        white = vinyl("white", "#ffffff", rough=.3, soft=0, glow=.55)
        cheek = vinyl("cheek", "#ff8d6b", rough=.6, coat=0)
        tongue = vinyl("tongue", "#ff6f55", rough=.4)
        deep = vinyl("deep", "#1f8a2c")
        self.root = holder("guardian")
        self.body = holder("body", parent=self.root)

        inner = Flat(outline(.79), 230)
        near = inner.sample(inner.edge, -1.0)
        at = lambda x, z: near(np.stack([x, z], -1))
        step = lambda e, a, b: (lambda t: t * t * (3 - 2 * t))(np.clip((e - a) / (b - a), 0, 1))
        bump = lambda x, z: .055 * step(at(x, z), 0, .13) - .035 * np.exp(-(at(x, z) / .03) ** 2)
        shell, flat = pillow("shell", outline(), DEEP, rim, cells=230, power=.46, extra=bump, back=.8,
                             colour=lambda v: np.minimum(at(v[:, 0], v[:, 2]) / .024 + .5, -v[:, 1] * 20))
        gx, gz = np.meshgrid(flat.x, flat.z, indexing="ij")
        self.on = flat.sample(DEEP * flat.rise ** .46 + bump(gx, gz), 0.0)
        child(shell, self.body)

        self.eyes, self.moods = [], {"happy": [], "keen": [], "worried": []}
        for side in (-1, 1):
            eye = holder("eye", (side * .37, 0, .2), self.body)
            parts = [self.put("ball", ellipse(side * .37, .2, .185, .245), .075, ink),
                     self.put("shine", ellipse(side * .37 - .062, .295, .068, .08), .02, white, .066),
                     self.put("glint", ellipse(side * .37 + .068, .1, .032, .036), .012, white, .06)]
            for p in parts:
                child(p, eye)
                p.location = (-side * .37, 0, -.2)
            self.eyes.append(eye)
            child(self.put("cheek", ellipse(side * .63, -.12, .13, .082), .022, cheek), self.body)

        smile = path("M-22 0Q0 7 22 0Q20 28 0 28Q-20 28 -22 0Z", .01, (0, -.07))
        self.moods["happy"] = [self.put("mouth", smile, .03, ink, .004),
                               self.put("tongue", path("M-12 20Q0 9 12 20Q8 27 0 27Q-8 27 -12 20Z", .01, (0, -.065)), .02, tongue, .026)]
        arc = lambda a, b, dip, n=9: [(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t - dip * 4 * t * (1 - t)) for t in np.linspace(0, 1, n)]
        self.moods["keen"] = [self.put("line", stroke(arc((-.13, -.13), (.06, -.12), .05), .05), .03, ink)]
        self.moods["worried"] = [self.put("oh", ellipse(0, -.17, .07, .085), .03, ink)]
        for side in (-1, 1):
            self.moods["worried"].append(self.put("brow", stroke(arc((side * .56, .5), (side * .27, .6), -.03), .062), .035, ink))
        for parts in self.moods.values():
            for p in parts:
                child(p, self.body)
        child(self.put("tick", stroke([(-.14, -.55), (-.03, -.655), (.16, -.445)], .085), .04, deep), self.body)

        self.arms = []
        for side in (-1, 1):
            s = Space((-.5, -.4, -1.12), (.5, .4, .3), .016)
            arm = s.capsule((-.05, 0, .06), (.05, 0, -.5), .165, .135)
            hand = blend(s.ball((.07, 0, -.72), (.235, .2, .24)), s.capsule((-.06, -.06, -.62), (-.185, -.1, -.7), .08, .07), .06)
            arm = child(s.mesh("arm", blend(arm, hand, .12), limb), self.body)
            arm.location = (side * .96, .02, .02)
            arm.scale.x = side
            arm.rotation_mode = "ZYX"
            self.arms.append(arm)

        self.legs = []
        if legs:
            shoe, sole, lace = vinyl("shoe", "#0f4a20", rough=.4, other="#fdfdf4"), vinyl("sole", "#fdfdf4", rough=.5), vinyl("lace", "#ffd23f")
            for side in (-1, 1):
                foot = holder("foot", (side * .36, 0, -1.45), self.root)
                s = Space((-.4, -.62, -.12), (.4, .42, .8), .016)
                child(s.mesh("leg", s.capsule((0, .02, .1), (0, .02, .7), .125, .14), limb), foot)
                upper = blend(s.ball((0, -.2, .1), (.235, .3, .19)), s.ball((0, .08, .14), (.2, .22, .23)), .12)
                child(s.mesh("shoe", np.maximum(upper, -.015 - s.z), shoe, colour=lambda v: (-v[:, 1] - .335 + .25 * (.12 - v[:, 2])) / .02), foot)
                slab = np.sqrt((s.x / .255) ** 2 + ((s.y + .1) / .42) ** 2)
                child(s.mesh("sole", blend(np.maximum((slab - 1) * .26, np.abs(s.z + .015) - .045), np.full_like(s.x, 9.), .01) - .012, sole), foot)
                child(s.mesh("cuff", np.maximum(np.abs(np.sqrt(s.x ** 2 + (s.y - .05) ** 2) - .165) - .03, np.abs(s.z - .33) - .03) - .018, lace), foot)
                self.legs.append(foot)

        # A magnifying glass, held in the hand on the right.
        dark, gold, glass = vinyl("frame", "#123b1a", rough=.25), vinyl("gold", "#ffc52e", rough=.25), vinyl("glass", "#e9fbff", rough=.05, coat=0, soft=0)
        glass.node_tree.nodes["Principled BSDF"].inputs["Alpha"].default_value = .012
        self.lens = holder("lens", (.37, -1.05, .2), self.body)
        s = Space((-.5, -.12, -.95), (.75, .12, .5), .013)
        r = np.sqrt(s.x ** 2 + s.z ** 2)
        child(s.mesh("ring", np.sqrt((r - .37) ** 2 + s.y ** 2) - .055, dark), self.lens)
        child(s.mesh("pane", np.maximum(r - .37, np.abs(s.y) - .016), glass), self.lens)
        child(s.mesh("band", s.capsule((.27, 0, -.31), (.34, 0, -.39), .062), gold), self.lens)
        child(s.mesh("grip", s.capsule((.36, 0, -.41), (.58, 0, -.66), .066, .078), dark), self.lens)
        self.cape = None
        if legs:
            m = bpy.data.meshes.new("cape")
            nu, nv = 60, 40
            m.from_pydata([(0, 0, 0)] * (nu * nv), [], [(i * nv + j, i * nv + j + 1, (i + 1) * nv + j + 1, (i + 1) * nv + j) for i in range(nu - 1) for j in range(nv - 1)])
            m.polygons.foreach_set("use_smooth", np.ones(len(m.polygons), bool))
            m.materials.append(vinyl("cape", "#ffbf1f", rough=.55, coat=.1, soft=.2, glow=.1))
            self.cape = child(bpy.data.objects.new("cape", m), self.body)
            bpy.context.collection.objects.link(self.cape)
            t = self.cape.modifiers.new("thick", "SOLIDIFY")
            t.thickness = .045
            b = self.cape.modifiers.new("round", "BEVEL")
            b.width, b.segments = .02, 2
            self.flow(0)
        # Something is off.
        yellow = vinyl("alert", "#ffd83d")
        self.alert = holder("alert", (-1.12, -.3, 1.28), self.root)
        bubble = path("M22 0H78Q100 0 100 22V62Q100 84 78 84H76L86 112L52 84H22Q0 84 0 62V22Q0 0 22 0Z", .0068, (-.34, .3))
        o, f = pillow("bubble", bubble, .13, yellow, power=.4)
        child(o, self.alert)
        on = f.sample(.13 * f.rise ** .4, 0.0)
        child(pillow("bang", stroke([(0, .17), (0, .02)], .085), .035, ink, on=on)[0], self.alert)
        child(pillow("dot", ellipse(0, -.12, .05, .05), .035, ink, on=on)[0], self.alert)

    def put(self, name, shape, thick, material, lift=0.0):
        return pillow(name, shape, thick, material, on=self.on, lift=lift)[0]

    def flow(self, phase, blow=0.0):
        """Moves the cape: [phase] goes from 0 to 1 and round again."""
        u, v = np.meshgrid(np.linspace(-1, 1, 60), np.linspace(0, 1, 40), indexing="ij")
        w = 2 * math.pi * phase
        half = .74 + .62 * v ** 1.1
        x = u * half + blow * v ** 1.5 + .03 * v * np.sin(w + u * 2)
        z = .78 - 1.98 * v + .1 * v * np.cos(u * 6.5 + .4) + .1 * v * u ** 2
        y = .34 + .42 * v + .1 * v ** .7 * np.sin(u * 7.5 + w) + .05 * v * np.sin(v * 5 - w)
        self.cape.data.vertices.foreach_set("co", np.stack([x, y, z], -1).reshape(-1).astype("f"))
        self.cape.data.update()

    def pose(self, mood="happy", left=8, right=8, forward=(0, 0), blink=1, turn=0, tilt=0, lean=0, squash=0, lift=0, lens=None, alert=0, big=1):
        """Angles are in degrees. An arm at 0 hangs down, and at 180 it points up."""
        d = math.radians
        self.root.rotation_euler = (d(tilt), 0, d(turn))
        self.body.rotation_euler = (0, d(lean), 0)
        self.body.scale = (1 + squash * .5, 1 + squash * .5, 1 - squash)
        self.body.location.z = lift
        for name, parts in self.moods.items():
            for p in parts:
                p.hide_render = name != mood
        for side, eye in zip((-1, 1), self.eyes):
            k = big if side == 1 else 1
            eye.scale = (k, 1, max(.07, blink) * k)
        for side, arm, angle, ahead in zip((-1, 1), self.arms, (left, right), forward):
            twist = min(1, max(0, (angle - 60) / 40)) # a raised hand shows its palm, so the thumb points inwards
            arm.rotation_euler = (d(ahead), d(-side * angle), math.pi * twist)
        for holder_, on in ((self.lens, lens is not None), (self.alert, alert > 0)):
            for p in holder_.children:
                p.hide_render = not on
        if lens is not None:
            self.lens.location.x, self.lens.location.z = .37 + lens[0], .2 + lens[1]
        self.alert.scale = (max(alert, .01),) * 3
