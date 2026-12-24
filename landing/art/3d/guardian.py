"""The guardian: a soft vinyl shield with a face, arms and trainers."""
import math

import bpy
import numpy as np

from shapes import Flat, Space, blend, ellipse, path, pillow, stroke
from studio import linear, vinyl

# A round-cheeked shield, on a 120 x 132 grid.
SHIELD = "M60 7C64 7 67 9 71 11.500C80 17 90 19.500 102 20.500C111 21.500 116 27.500 116 37V55C116 88 95 110 68.500 121.500C63 124 57 124 51.500 121.500C25 110 4 88 4 55V37C4 27.500 9 21.500 18 20.500C30 19.500 40 17 49 11.500C53 9 56 7 60 7Z"
DEEP = .68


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


def tone(*stops):
    """Colours that run into each other from the bottom up: pairs of a height and a colour."""
    z, c = np.array([k for k, _ in stops]), np.array([linear(k)[:3] for _, k in stops])
    return lambda v: np.stack([np.interp(v[:, 2], z, c[:, i]) for i in range(3)], 1)


def glove(s, side=1):
    """A hand with a thumb and three soft fingers, hanging down from the wrist at (0, 0, -.5)."""
    palm = s.ball((.0, 0, -.7), (.17, .125, .175))
    hand = blend(palm, s.capsule((0, 0, -.52), (0, 0, -.6), .1, .12), .08)
    for x, z, lean, r in ((-.095, -.8, -.05, .07), (.005, -.83, 0, .075), (.1, -.79, .05, .068)):
        hand = blend(hand, s.capsule((x, 0, z + .1), (x + lean, -.02, z - .12), r, r * .92), .035)
    return blend(hand, s.capsule((-.1, -.03, -.62), (-.25, -.09, -.7), .07, .062), .05)


class Guardian:
    def __init__(self, legs=True):
        rim, pad = vinyl("rim", "#259436", rough=.3, painted=True), vinyl("pad", "#a5f067", rough=.36, coat=.22, painted=True)
        limb = vinyl("limb", "#2b9c3a", painted=True)
        white = vinyl("white", "#ffffff", rough=.3, soft=0, glow=.55)
        cream = vinyl("cream glove", "#fff6e0", rough=.42, coat=.2)
        gold = vinyl("gold", "#ffc22b", rough=.24, coat=.6, soft=0)
        ink = vinyl("ink", "#16330a", rough=.4, coat=.1, soft=0)
        self.root = holder("guardian")
        self.body = holder("body", parent=self.root)

        # The body, and a padded face lying on it.
        shell, flat = pillow("shell", outline(), DEEP, rim, cells=260, power=.5, back=.85, paint=tone((-1.2, "#0f7030"), (-.2, "#1f9438"), (1.1, "#43c04a")))
        child(shell, self.body)
        ground = flat.sample(DEEP * flat.rise ** .5, 0.0)
        skin = tone((-1.05, "#6fd544"), (-.1, "#a2ee62"), (.95, "#c9fb8c"))
        rose = np.array(linear("#ff8a5c")[:3])

        def face(v):
            blush = sum(np.exp(-((v[:, 0] - side * .655) / .15) ** 2 - ((v[:, 2] + .165) / .1) ** 2) for side in (-1, 1))[:, None]
            return skin(v) * (1 - .82 * blush) + rose * .82 * blush
        front, puff = pillow("face", outline(.835), .15, pad, on=ground, cells=260, power=.42, paint=face)
        child(front, self.body)
        rise = puff.sample(.15 * puff.rise ** .42, 0.0)
        self.on = lambda p: ground(p) + rise(p)

        # Large eyes that glow a little at the bottom.
        glass = vinyl("glass eye", "#0b2408", rough=.3, coat=.3, soft=0, painted=True)
        iris = tone((-.13, "#3fa53c"), (.02, "#14511c"), (.18, "#06170a"), (.4, "#041006"))
        self.eyes, self.brows, self.moods = [], [], {"happy": [], "keen": [], "worried": []}
        for side in (-1, 1):
            x, z = side * .375, .1
            eye = holder("eye", (x, 0, z), self.body)
            parts = [self.put("ball", ellipse(x, z, .215, .275), .085, glass, paint=iris),
                     self.put("shine", ellipse(x - .066, z + .11, .08, .092, .3), .02, white, .076),
                     self.put("glint", ellipse(x + .078, z - .1, .036, .04), .014, white, .066)]
            for p in parts:
                child(p, eye)
                p.location = (-x, 0, -z)
            self.eyes.append(eye)

        mouth, tongue = vinyl("mouth", "#5a1220", rough=.45, coat=.1, soft=0), vinyl("tongue", "#ff7a63", rough=.4)
        smile = path("M-23 0Q0 7 23 0C25 -.5 26 1.500 25 4C21 18 11 25 0 25C-11 25 -21 18 -25 4C-26 1.500 -25 -.5 -23 0Z", .01, (0, -.17))
        self.moods["happy"] = [self.put("mouth", smile, .03, mouth, .004),
                               self.put("tongue", path("M-15 18Q0 7 15 18Q9 24 0 24Q-9 24 -15 18Z", .01, (0, -.168)), .02, tongue, .024)]
        arc = lambda a, b, dip, n=9: [(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t - dip * 4 * t * (1 - t)) for t in np.linspace(0, 1, n)]
        self.moods["keen"] = [self.put("line", stroke(arc((-.11, -.21), (.09, -.19), .055), .05), .03, mouth)]
        self.moods["worried"] = [self.put("oh", ellipse(0, -.25, .068, .08), .03, mouth)]
        for side in (-1, 1):
            self.moods["happy"].append(self.put("brow", stroke(arc((side * .5, .5), (side * .29, .53), -.035), .05), .03, ink))
            self.moods["keen"].append(self.put("brow", stroke(arc((side * .5, .45 + .07 * (side > 0)), (side * .29, .45 + .07 * (side > 0)), -.03), .05), .03, ink))
            self.moods["worried"].append(self.put("brow", stroke(arc((side * .53, .44), (side * .28, .55), -.02), .05), .03, ink))
        for parts in self.moods.values():
            for p in parts:
                child(p, self.body)
        child(self.put("tick", stroke([(-.1, .665), (-.02, .59), (.115, .74)], .07), .045, gold), self.body)

        self.arms = []
        for side in (-1, 1):
            s = Space((-.42, -.3, -1.12), (.42, .3, .3), .014)
            arm = s.mesh("arm", s.capsule((-.06, 0, .06), (0, 0, -.46), .135, .098), limb, paint=tone((-.5, "#2fa63e"), (.1, "#1c8434")))
            child(arm, self.body)
            arm.location = (side * .99, .02, -.08)
            arm.scale.x = side
            arm.rotation_mode = "ZYX"
            child(s.mesh("glove", glove(s), cream), arm)
            child(s.mesh("cuff", np.sqrt((np.sqrt(s.x ** 2 + s.y ** 2) - .098) ** 2 + ((s.z + .5) / 1.25) ** 2) - .042, gold), arm)
            self.arms.append(arm)

        self.legs = []
        if legs:
            shoe, sole = vinyl("shoe", "#1c7c38", rough=.35, other="#fff6e0"), vinyl("sole", "#fff6e0", rough=.5, coat=.15)
            for side in (-1, 1):
                foot = holder("foot", (side * .35, 0, -1.42), self.root)
                foot.rotation_euler.z = math.radians(side * 9)
                s = Space((-.4, -.66, -.14), (.4, .46, .8), .015)
                child(s.mesh("leg", s.capsule((0, .03, .1), (0, .03, .75), .115, .135), limb, paint=lambda v: np.tile(linear("#1d8836")[:3], (len(v), 1))), foot)
                upper = blend(s.ball((0, -.2, .1), (.25, .31, .21)), s.ball((0, .1, .16), (.215, .23, .24)), .14)
                child(s.mesh("shoe", np.maximum(upper, .01 - s.z), shoe, colour=lambda v: (-v[:, 1] - .3 + .35 * (.14 - v[:, 2])) / .02), foot)
                slab = np.sqrt((s.x / .275) ** 2 + ((s.y + .1) / .455) ** 2)
                child(s.mesh("sole", blend(np.maximum((slab - 1) * .27, np.abs(s.z + .02) - .05), np.full_like(s.x, 9.), .01) - .022, sole), foot)
                child(s.mesh("sock", np.sqrt((np.sqrt(s.x ** 2 + (s.y - .06) ** 2) - .15) ** 2 + ((s.z - .37) / 1.3) ** 2) - .05, gold), foot)
                for z, y in ((.235, -.26), (.29, -.17)):
                    lace = s.capsule((-.1, y, z - .012), (.1, y, z - .012), .026)
                    child(s.mesh("lace", lace, sole), foot)
                self.legs.append(foot)

        # A magnifying glass, held in the hand on the right.
        dark, pane = vinyl("frame", "#17502a", rough=.25), vinyl("glass", "#e9fbff", rough=.05, coat=0, soft=0)
        pane.node_tree.nodes["Principled BSDF"].inputs["Alpha"].default_value = .012
        self.lens = holder("lens", (.385, -1.12, .1), self.body)
        s = Space((-.5, -.12, -1.0), (.8, .12, .5), .013)
        r = np.sqrt(s.x ** 2 + s.z ** 2)
        child(s.mesh("ring", np.sqrt((r - .38) ** 2 + s.y ** 2) - .052, gold), self.lens)
        child(s.mesh("pane", np.maximum(r - .38, np.abs(s.y) - .016), pane), self.lens)
        child(s.mesh("band", s.capsule((.28, 0, -.32), (.35, 0, -.4), .062), gold), self.lens)
        child(s.mesh("grip", s.capsule((.37, 0, -.42), (.6, 0, -.68), .066, .078), dark), self.lens)
        self.cape = None
        if legs:
            m = bpy.data.meshes.new("cape")
            nu, nv = 90, 48
            m.from_pydata([(0, 0, 0)] * (nu * nv), [], [(i * nv + j, i * nv + j + 1, (i + 1) * nv + j + 1, (i + 1) * nv + j) for i in range(nu - 1) for j in range(nv - 1)])
            m.polygons.foreach_set("use_smooth", np.ones(len(m.polygons), bool))
            m.materials.append(vinyl("cape", "#ffc02a", rough=.6, coat=.05, soft=.2, glow=.17))
            self.cape = child(bpy.data.objects.new("cape", m), self.body)
            bpy.context.collection.objects.link(self.cape)
            t = self.cape.modifiers.new("thick", "SOLIDIFY")
            t.thickness = .05
            b = self.cape.modifiers.new("round", "BEVEL")
            b.width, b.segments = .022, 3
            self.flow(0)
        # Something is off.
        yellow, night = vinyl("alert", "#ffd02e", rough=.3), vinyl("bang", "#5a1220", rough=.4, soft=0)
        self.alert = holder("alert", (-1.16, -.3, 1.2), self.root)
        bubble = path("M26 0H74Q100 0 100 24V60Q100 84 74 84L70 84Q74 98 86 108Q62 104 46 84H26Q0 84 0 60V24Q0 0 26 0Z", .0068, (-.34, .3))
        o, f = pillow("bubble", bubble, .15, yellow, power=.45)
        child(o, self.alert)
        on = f.sample(.15 * f.rise ** .45, 0.0)
        child(pillow("bang", stroke([(0, .17), (0, .03)], .09), .035, night, on=on)[0], self.alert)
        child(pillow("dot", ellipse(0, -.12, .052, .052), .035, night, on=on)[0], self.alert)

    def put(self, name, shape, thick, material, lift=0.0, paint=None):
        return pillow(name, shape, thick, material, on=self.on, lift=lift, paint=paint)[0]

    def flow(self, phase, blow=0.0):
        """Moves the cape: [phase] goes from 0 to 1 and round again."""
        u, v = np.meshgrid(np.linspace(-1, 1, 90), np.linspace(0, 1, 48), indexing="ij")
        w = 2 * math.pi * phase
        half = .86 + .66 * v ** .9 - .12 * v ** 3
        fold = np.sin(u * 9 + w + .5 * np.sin(w)) * v ** .8
        x = u * half + blow * v ** 1.5 + .03 * v * np.sin(w + u * 2)
        z = .62 - 1.92 * v + .1 * v * u ** 2 + .05 * v * np.cos(u * 9 + w) + .16 * (1 - v) * (1 - u ** 2)
        y = .2 + .38 * v ** .8 + .25 * (1 - v) * (1 - u ** 2) + .1 * fold + .04 * v * np.sin(v * 5 - w)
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
            self.lens.location.x, self.lens.location.z = .375 + lens[0], .1 + lens[1]
        self.alert.scale = (max(alert, .01),) * 3
