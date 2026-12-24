"""The little aeroplane, flown by the guardian. Its nose points to the right."""
import math

import bpy
import numpy as np

from guardian import Guardian, child, holder
from shapes import Space, blend, pillow, stroke
from studio import vinyl


class Plane:
    def __init__(self):
        red, cream = vinyl("red", "#ff5a36", other="#fff4d6"), vinyl("cream", "#fff4d6")
        tips = vinyl("tips", "#fff4d6", other="#ff5a36")
        gold, dark, steel = vinyl("gold", "#ffc52e"), vinyl("dark", "#123b1a", rough=.4), vinyl("steel", "#e8efe6", rough=.25)
        self.root = holder("plane")
        put = lambda o: child(o, self.root)

        s = Space((-2.35, -.85, -.95), (1.75, .85, 1.0), .02)
        hull = blend(s.ball((.25, 0, 0), (1.22, .62, .64)), s.capsule((-.5, 0, .02), (-2.0, 0, .3), .46, .15), .3)
        hole = s.ball((-.12, 0, .66), (.62, .4, .42))
        belly = lambda v: (-.13 - v[:, 2] - .14 * v[:, 0] * (v[:, 0] < 0)) / .035 + .5
        put(s.mesh("hull", -blend(-hull, hole, .06), red, colour=belly))
        lip = np.sqrt((np.sqrt(((s.x + .12) / 1.36) ** 2 + (s.y) ** 2) - .385) ** 2 + (s.z - .5 + .1 * (s.x + .12) ** 2) ** 2) - .06
        put(s.mesh("lip", lip, dark))

        def wing(name, a, b, thick, at, edge):
            q = Space((-a - .1, -b - .1, -.25), (a + .1, b + .1, .55), .02)
            z = q.z - .09 * np.abs(q.y) ** 1.5
            d = ((np.abs(q.x) / a) ** 2.4 + (np.abs(q.y) / b) ** 5 + (z / thick) ** 2) ** .5 - 1
            o = put(q.mesh(name, d * thick, tips, colour=lambda v: (np.abs(v[:, 1]) - edge) / .03 + .5))
            o.location = at
        wing("wing", .54, 1.95, .1, (.28, 0, -.16), 1.42)
        wing("tail", .34, .85, .075, (-1.9, 0, .34), .55)
        q = Space((-.6, -.12, -.3), (.5, .12, 1.1), .018)
        fin = np.maximum(((np.abs(q.x + .28 * q.z) / .36) ** 3 + (np.abs(q.z - .3) / .6) ** 3) ** (1 / 3) * .36 - .36, np.abs(q.y) - .035) - .03
        put(q.mesh("fin", fin, red, colour=lambda v: (v[:, 2] - .62) / .02)).location = (-1.88, 0, .36)

        # The engine: a ring, a nose and the blades.
        q = Space((-.3, -.75, -.75), (.75, .75, .75), .02)
        r = np.sqrt(q.y ** 2 + q.z ** 2)
        put(q.mesh("ring", np.sqrt((r - .4) ** 2 + (q.x / 1.5) ** 2) - .1, cream)).location = (1.3, 0, 0)
        put(q.mesh("nose", blend(q.ball((.1, 0, 0), (.42, .22, .22)), q.capsule((-.1, 0, 0), (.1, 0, 0), .3, .24), .1), gold)).location = (1.4, 0, 0)
        self.blades = holder("blades", (1.62, 0, 0), self.root)
        q = Space((-.12, -.3, -1.05), (.12, .3, 1.05), .02)
        child(q.mesh("blade", blend(q.ball((0, 0, .52), (.045, .13, .46)), q.ball((0, 0, -.52), (.045, .13, .46)), .05), steel), self.blades)
        haze = vinyl("haze", "#ffffff", rough=.4, coat=0, soft=0)
        haze.node_tree.nodes["Principled BSDF"].inputs["Alpha"].default_value = .14
        bpy.ops.mesh.primitive_circle_add(vertices=96, radius=.98, fill_type="NGON", location=(1.62, 0, 0), rotation=(0, math.pi / 2, 0))
        bpy.context.object.data.materials.append(haze)
        put(bpy.context.object)

        for side in (-1, 1):
            q = Space((-.4, -.3, -.4), (.4, .3, .75), .02)
            r = np.sqrt(q.x ** 2 + q.z ** 2)
            put(q.mesh("wheel", np.sqrt((r - .17) ** 2 + q.y ** 2) - .1, dark)).location = (.55, side * .5, -.92)
            put(q.mesh("hub", np.maximum(r - .12, np.abs(q.y) - .07) - .02, gold)).location = (.55, side * .5, -.92)
            put(q.mesh("strut", q.capsule((0, 0, 0), (-.12, -side * .22, .55), .05), steel)).location = (.55, side * .5, -.92)

        screen = vinyl("screen", "#e9fbff", rough=.03, coat=.6, soft=0)
        screen.node_tree.nodes["Principled BSDF"].inputs["Alpha"].default_value = .28
        q = Space((-.6, -.6, -.1), (.6, .6, .7), .02)
        bowl = np.abs(np.sqrt((q.x / .8) ** 2 + q.y ** 2 + (q.z / 1.25) ** 2) - .4) - .018
        put(q.mesh("screen", np.maximum(np.maximum(bowl, .1 - q.x), -q.z), screen)).location = (.18, 0, .46)

        self.pilot = Guardian(legs=False)
        self.pilot.root.parent = self.root
        self.pilot.root.scale = (.56,) * 3
        self.pilot.root.location = (-.14, 0, .98)
        self._goggles(dark, steel)
        self.scarf = None
        self._scarf(gold)

    def _goggles(self, dark, steel):
        g = self.pilot
        blue = vinyl("goggle", "#8fe3ff", rough=.05, coat=1)
        for side in (-1, 1):
            q = Space((-.36, -.2, -.36), (.36, .2, .36), .016)
            r = np.sqrt(q.x ** 2 + (q.z * 1.12) ** 2)
            y = float(g.on([[side * .26, .78]])[0])
            for name, d, m in (("rim", np.sqrt((r - .2) ** 2 + q.y ** 2) - .055, dark), ("eye", q.ball((0, 0, 0), (.2, .07, .18)), blue)):
                o = child(q.mesh("goggle " + name, d, m), g.body)
                o.location, o.rotation_euler = (side * .25, -y - .06, .72), (math.radians(-14), 0, math.radians(side * 10))
        strap = [np.array([(x, .74 + .05 * (1 - (x / .95) ** 2) + dz) for x in np.linspace(a, b, 12)] + [(x, .74 + .05 * (1 - (x / .95) ** 2) + dz - .1) for x in np.linspace(b, a, 12)]) for a, b, dz in ((-1.0, -.42, .05), (.42, 1.0, .05), (-.1, .1, .06))]
        for piece in strap:
            child(pillow("strap", piece, .04, dark, on=g.on)[0], g.body)

    def _scarf(self, gold):
        m = bpy.data.meshes.new("scarf")
        nu, nv = 60, 8
        m.from_pydata([(0, 0, 0)] * (nu * nv), [], [(i * nv + j, i * nv + j + 1, (i + 1) * nv + j + 1, (i + 1) * nv + j) for i in range(nu - 1) for j in range(nv - 1)])
        m.polygons.foreach_set("use_smooth", np.ones(len(m.polygons), bool))
        m.materials.append(gold)
        self.scarf = child(bpy.data.objects.new("scarf", m), self.root)
        bpy.context.collection.objects.link(self.scarf)
        t = self.scarf.modifiers.new("thick", "SOLIDIFY")
        t.thickness = .05
        q = Space((-.75, -.65, -.25), (.75, .65, .25), .022)
        o = child(q.mesh("knot", np.sqrt((np.sqrt((q.x / 1.28) ** 2 + (q.y / .95) ** 2) - .4) ** 2 + q.z ** 2) - .1, gold), self.root)
        o.location = (-.14, 0, .56)

    def fly(self, phase, spin):
        """[phase] is the whole loop, from 0 to 1. [spin] turns the blades, in degrees."""
        w = 2 * math.pi * phase
        u, v = np.meshgrid(np.linspace(0, 1, 60), np.linspace(-1, 1, 8), indexing="ij")
        x = -.55 - 1.45 * u
        z = .62 + .2 * u + .17 * u ** .8 * np.sin(u * 7 - w * 2) + v * (.13 + .03 * u)
        y = -.3 + .1 * np.sin(u * 5 - w * 2 + 1) * u + .04 * v
        self.scarf.data.vertices.foreach_set("co", np.stack([x, y, z], -1).reshape(-1).astype("f"))
        self.scarf.data.update()
        self.blades.rotation_euler = (math.radians(spin), 0, 0)
        blink = 1 - .95 * max(0, 1 - abs(phase - .62) / .045)
        self.pilot.pose("happy", left=150 + 22 * math.sin(w * 2), right=50, blink=blink, turn=26, lean=-3 + 3 * math.sin(w))
        self.root.rotation_euler = (math.radians(11 + 1.5 * math.sin(w)), math.radians(-9), math.radians(-24))
