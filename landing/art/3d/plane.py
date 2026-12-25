"""The little aeroplane, flown by the guardian. Its nose points to the right. model.py packs it for the page."""
import math

import bpy
import numpy as np

from guardian import Guardian, child, holder
from shapes import Space, blend, pillow
from studio import vinyl


class Plane:
    def __init__(self):
        red, cream = vinyl("red", "#ff5533", other="#fff1cf", rough=.28, coat=.5), vinyl("cream", "#fff1cf", rough=.35)
        tips = vinyl("tips", "#fff1cf", other="#ff5533", rough=.3, coat=.45)
        gold, dark, pad = vinyl("gold", "#ffc22b", rough=.26, coat=.5), vinyl("dark", "#17351c", rough=.5), vinyl("pad", "#1f7a35", rough=.55, coat=.1)
        steel = vinyl("blade", "#fff6e0", other="#ffc22b", rough=.3)
        self.root = holder("plane")
        put = lambda o: child(o, self.root)

        # A plump body that rises to a slim tail, with a painted line sweeping up along it.
        s = Space((-2.45, -1.0, -1.0), (1.75, 1.0, 1.0), .022)
        hull = blend(s.ball((.32, 0, -.02), (1.2, .74, .72)), s.capsule((-.5, 0, .06), (-2.1, 0, .42), .52, .13), .38)
        hole = s.ball((-.2, 0, .74), (.66, .52, .5))
        sweep = lambda v: (-.1 + .2 * np.clip(-v[:, 0], 0, 3) ** 1.35 * .42 - v[:, 2]) / .035 + .5
        put(s.mesh("hull", -blend(-hull, hole, .07), red, colour=sweep))
        ring = np.sqrt(((s.x + .2) / 1.24) ** 2 + s.y ** 2) - .47
        put(s.mesh("rim", np.sqrt(ring ** 2 + ((s.z - .55 + .12 * (s.x + .2) ** 2 + .1 * s.y ** 2) / 1.05) ** 2) - .075, pad))

        def wing(name, chord, span, thick, at, edge, rise):
            q = Space((-chord - .1, -span - .1, -.3), (chord + .1, span + .1, .65), .022)
            y = np.abs(q.y) / span
            c = chord * (1 - .28 * y ** 2)
            z = q.z - rise * np.abs(q.y) ** 1.6
            d = ((np.abs(q.x + .1 * chord * y ** 2) / c) ** 2.3 + y ** 6 + (z / (thick * (1 - .35 * y))) ** 2) ** .5 - 1
            put(q.mesh(name, d * thick, tips, colour=lambda v: (np.abs(v[:, 1]) - edge) / .03 + .5)).location = at
        wing("wing", .6, 1.95, .125, (.3, 0, -.3), 1.38, .075)
        wing("tail", .36, .82, .085, (-2.0, 0, .44), .52, .05)
        q = Space((-.75, -.14, -.3), (.55, .14, 1.15), .018)
        z = q.z - .32
        fin = (((np.abs(q.x + .34 * q.z + .02) / (.4 - .1 * np.clip(q.z, 0, 1))) ** 2.6 + (np.abs(z) / .62) ** 2.6) ** (1 / 2.6) - 1) * .36
        put(q.mesh("fin", blend(np.maximum(fin, np.abs(q.y) - .05), np.full_like(fin, 9.), .01) - .03, red, colour=lambda v: (v[:, 2] - .66) / .02)).location = (-1.98, 0, .46)

        # The engine: a ring, a nose and two blades.
        q = Space((-.35, -.85, -.85), (.85, .85, .85), .022)
        r = np.sqrt(q.y ** 2 + q.z ** 2)
        put(q.mesh("ring", np.sqrt((r - .47) ** 2 + (q.x / 1.7) ** 2) - .125, cream)).location = (1.3, 0, -.02)
        put(q.mesh("throat", np.maximum(r - .42, np.abs(q.x + .1) - .1), dark)).location = (1.36, 0, -.02)
        put(q.mesh("nose", blend(q.ball((.12, 0, 0), (.36, .23, .23)), q.capsule((-.1, 0, 0), (.08, 0, 0), .2, .23), .1), gold)).location = (1.52, 0, -.02)
        self.blades = holder("blades", (1.72, 0, -.02), self.root)
        q = Space((-.14, -.3, -1.1), (.14, .3, 1.1), .02)
        blade = lambda side: q.ball((side * q.y * .22, 0, side * .56), (.05, .15 , .5))
        child(q.mesh("blade", blend(blade(1), blade(-1), .05), steel, colour=lambda v: (np.abs(v[:, 2]) - .84) / .02), self.blades)

        # Wheels in tear-shaped covers.
        for side in (-1, 1):
            q = Space((-.75, -.35, -.5), (.5, .35, .95), .02)
            at = (.62, side * .56, -.98)
            cover = blend(q.ball((.06, 0, .04), (.33, .19, .27)), q.capsule((0, 0, .07), (-.55, 0, .16), .17, .04), .14)
            put(q.mesh("cover", np.maximum(cover, -.09 - q.z), red, colour=lambda v: (v[:, 2] * 0 - 9))).location = at
            r = np.sqrt((q.x - .06) ** 2 + (q.z + .06) ** 2)
            put(q.mesh("wheel", np.sqrt((r - .11) ** 2 + q.y ** 2) - .1, dark)).location = at
            put(q.mesh("strut", q.capsule((0, 0, .15), (-.12, -side * .2, .7), .065), cream)).location = at

        screen = vinyl("screen", "#e9fbff", rough=.03, coat=.6, soft=0)
        screen.node_tree.nodes["Principled BSDF"].inputs["Alpha"].default_value = .3
        q = Space((-.7, -.7, -.1), (.7, .7, .7), .022)
        bowl = np.abs(np.sqrt((q.x / .8) ** 2 + q.y ** 2 + (q.z / 1.1) ** 2) - .46) - .02
        put(q.mesh("screen", np.maximum(np.maximum(bowl, .12 - q.x), -q.z), screen)).location = (.16, 0, .52)

        self.pilot = Guardian(legs=False)
        self.pilot.root.parent = self.root
        self.pilot.root.scale = (.65,) * 3
        self.pilot.root.location = (-.22, 0, 1.08)
        for o in [o for o in self.pilot.body.children if o.name.startswith("tick")]:
            bpy.data.objects.remove(o)
        self._goggles(dark, gold)
        self.scarf = None
        self._scarf(gold)

    def _goggles(self, dark, gold):
        """Pushed up on the forehead, with a band that runs round the back."""
        g = self.pilot
        blue = vinyl("goggle", "#7fd8ff", rough=.06, coat=1, soft=0)
        for side in (-1, 1):
            q = Space((-.34, -.22, -.34), (.34, .22, .34), .016)
            r = np.sqrt((q.x / 1.12) ** 2 + q.z ** 2)
            y = float(g.on(np.array([[side * .25, .8]]))[0])
            for name, d, m in (("rim", np.sqrt((r - .185) ** 2 + (q.y / 1.2) ** 2) - .058, gold), ("eye", q.ball((0, 0, 0), (.2, .08, .18)), blue)):
                o = child(q.mesh("goggle " + name, d, m), g.body)
                o.location, o.rotation_euler = (side * .235, -y - .05, .78), (math.radians(-26), 0, math.radians(side * 8))
        rise = lambda x: .8 - .1 * x ** 2
        for a, b in ((-1.02, -.44), (-.05, .05), (.44, 1.02)):
            x = np.linspace(a, b, 14)
            band = np.concatenate([np.stack([x, rise(x) + .055], 1), np.stack([x, rise(x) - .055], 1)[::-1]])
            child(pillow("strap", band, .045, dark, on=g.on)[0], g.body)

    def _scarf(self, gold):
        m = bpy.data.meshes.new("scarf")
        nu, nv = 60, 8
        m.from_pydata([(0, 0, 0)] * (nu * nv), [], [(i * nv + j, i * nv + j + 1, (i + 1) * nv + j + 1, (i + 1) * nv + j) for i in range(nu - 1) for j in range(nv - 1)])
        m.polygons.foreach_set("use_smooth", np.ones(len(m.polygons), bool))
        m.materials.append(gold)
        self.scarf = child(bpy.data.objects.new("scarf", m), self.root)
        bpy.context.collection.objects.link(self.scarf)
        q = Space((-.8, -.7, -.28), (.8, .7, .28), .022)
        o = child(q.mesh("knot", np.sqrt((np.sqrt((q.x / 1.22) ** 2 + (q.y / 1.0) ** 2) - .4) ** 2 + (q.z / 1.1) ** 2) - .115, gold), self.root)
        o.location = (-.2, 0, .66)
