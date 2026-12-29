"""The clay plane as a 3D model, after Jyoti's four pictures of it. Its nose points along x, its left wing along y, up is z.
Writes img/clay/flier.bin, which flier.js draws. Run with a Python that has numpy, scipy, scikit-image, fast-simplification, trimesh and embreex."""
import gzip, json, os, sys
import numpy as np
import fast_simplification, trimesh
from clayform import *

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../img/clay/flier.bin")
RED, CREAM, YELLOW, GREEN, LIME, WHITE = "#e2523f", "#ecdcbb", "#f2b71d", "#23813a", "#8cc63e", "#f6f3ee"
BROWN, GREY, DARK, BLUE, PINK, INK, MOUTH = "#774433", "#55534f", "#2f2f2e", "#74bbdc", "#ee7f7a", "#262a29", "#5b1f1c"
BODY, PROP, ARM, HEAD, SCARF, GLASS = range(6)
parts = []


def part(colour, f, box, group=BODY, keep=1500, cell=.02, press=.008, size=.22, gloss=.3, fine=.0012):
    a, b = mesh(f, box, cell, press, size, fine, seed=len(parts))
    if len(b) > keep: a, b = fast_simplification.simplify(a.astype(np.float32), b.astype(np.int32), target_count=keep, agg=4)
    parts.append((colour, group, gloss, a, b)); print(len(parts), colour, group, len(a), len(b))


# ---- The body of the plane, in slices along x ----
xs = [-2.0, -1.85, -1.5, -1.0, -.5, 0, .5, .95, 1.32]
top = [.1, .17, .24, .36, .46, .5, .53, .54, .5]
low = [-.05, -.12, -.25, -.39, -.53, -.63, -.67, -.64, -.55]
wide = [.03, .1, .2, .33, .46, .55, .59, .58, .53]


def body(more=0):
    def f(p):
        x = p[..., 0]; t, l, w = (np.interp(x, xs, a) for a in (top, low, wide)); c, h = (t + l) / 2, (t - l) / 2
        r = ((np.abs(p[..., 1]) / w) ** 2.3 + (np.abs(p[..., 2] - c) / h) ** 2.3) ** (1 / 2.3)
        d = (r - 1) * np.minimum(w, h) * .92
        return np.maximum(np.maximum(d, -2 - x), x - 1.3) - more
    return f


seat = lambda p: np.maximum((np.hypot((p[..., 0] - .17) / .68, p[..., 1] / .47) - 1) * .45, -.25 - p[..., 2])
split = lambda p: -.1 - .05 * step(-.2, -1.8, p[..., 0]) + .018 * np.sin(p[..., 0] * 5 + p[..., 1] * 3) - p[..., 2]
part(RED, lambda p: carve(np.maximum(body(.022)(p), split(p)), seat(p)), ((-2.1, -.72, -.4), (1.4, .72, .7)), keep=5200, press=.011, size=.26)
part(CREAM, lambda p: carve(body()(p) + .045 * step(.03, -.03, split(p)), seat(p)), ((-2.1, -.72, -.8), (1.4, .72, .7)), keep=3400, press=.011, size=.26)
# the rolled edge round the seat
edge = []
for a in np.linspace(0, 2 * np.pi, 61):
    x, y = .17 + .69 * np.cos(a), .48 * np.sin(a); zs = np.linspace(-.2, .8, 400); q = np.stack([np.full(400, x), np.full(400, y), zs], -1); d = body(.02)(q)
    edge.append((x, y, zs[np.where(d < 0)[0][-1]] if (d < 0).any() else .2))
edge = [np.mean([edge[(i + j) % 60] for j in (-2, -1, 0, 1, 2)], 0) for i in range(61)]
part("#d64a38", path(edge, .062), ((-.65, -.62, -.1), (1, .62, .75)), keep=2600, press=.005)

# ---- The nose ----
def cowl(p):
    r = np.hypot(p[..., 1], p[..., 2] + .02); q = np.stack([np.abs(p[..., 0] - 1.43) - .09, np.abs(r - .475) - .015], -1)
    return ln(np.maximum(q, 0)) + np.minimum(q.max(-1), 0) - .1
part(CREAM, cowl, ((1.2, -.65, -.67), (1.68, .65, .63)), keep=3400, press=.007)
part(DARK, lambda p: np.maximum(np.hypot(p[..., 1], p[..., 2] + .02) - .42, np.abs(p[..., 0] - 1.3) - .05), ((1.2, -.5, -.5), (1.4, .5, .5)), keep=300, press=0, fine=0)
part(GREY, any_of(*[rod((1.42, .16 * np.cos(a), .16 * np.sin(a) - .02), (1.42, .37 * np.cos(a), .37 * np.sin(a) - .02), .05) for a in np.arange(9) * 2 * np.pi / 9],
                  ball((1.36, 0, -.02), .24)), ((1.1, -.47, -.5), (1.65, .47, .47)), keep=2200, press=.003)
part(YELLOW, any_of(egg((1.62, 0, -.02), (.4, .225, .225)), k=0), ((1.45, -.3, -.3), (2.1, .3, .3)), keep=900, press=.006)


def blade(p, cut):
    s = np.abs(p[..., 2] + .02); y = p[..., 1] * np.sign(p[..., 2] + .02); w = np.interp(s, [0, .2, .5, .72, .88, .95], [.05, .07, .115, .12, .075, .01])
    d = np.hypot(np.maximum(np.abs(y) - w + .035, 0), (p[..., 0] - 1.68 - y * .28) * 1.0) - .035
    d = np.maximum(d, s - .93)
    return np.maximum(d, (s - .7) if cut > 0 else (.7 - s))
part(CREAM, lambda p: blade(p, 1), ((1.5, -.2, -1), (1.86, .2, .96)), PROP, keep=900, press=.004, cell=.016)
part(YELLOW, lambda p: blade(p, -1) - .004, ((1.5, -.2, -1), (1.86, .2, .96)), PROP, keep=500, press=.002, cell=.014)

# ---- Wings, tail and wheels ----
def wing(half, front, back, z, thick, round_, lift, a, b, more=0):
    def f(p):
        s = np.abs(p[..., 1]); t = np.clip(s / half, 0, 1); lead, trail = lerp(front, front - .16 * (front - back), t), lerp(back, back + .12 * (front - back), t)
        c, h = (lead + trail) / 2, (lead - trail) / 2; q = np.stack([np.abs(p[..., 0] - c) - h + round_, s - half + round_], -1)
        flat = ln(np.maximum(q, 0)) + np.minimum(q.max(-1), 0) - round_
        th = lerp(thick, thick * .62, t); mid = z + lift * s; e = np.stack([flat + th, np.abs(p[..., 2] - mid) * 1.0], -1)
        d = np.where(flat + th > 0, ln(np.maximum(e, 0)) - th, np.abs(p[..., 2] - mid) - th)
        return np.maximum(np.maximum(d - more, s - b), a - s)
    return f
part(CREAM, wing(2.02, .82, -.3, -.36, .125, .3, .035, 0, 1.36), ((-.45, -1.4, -.6), (1, 1.4, -.1)), keep=3000, press=.009)
part(RED, wing(2.02, .82, -.3, -.36, .125, .3, .035, 1.36, 3, .006), ((-.45, -2.15, -.6), (1, 2.15, -.05)), keep=2400, press=.007)
part(RED, wing(.98, -1.2, -2.0, .03, .078, .2, .02, 0, 3), ((-2.15, -1.1, -.15), (-1.1, 1.1, .2)), keep=2000, press=.006)


def fin(p, more=0):
    x, z = p[..., 0], p[..., 2]; h = np.stack([x, z], -1)
    pts = [(-1.98, .0), (-2.0, .62), (-1.93, .86), (-1.76, .93), (-1.6, .84), (-1.36, .42), (-1.15, .28), (-1.15, 0)]
    d = np.full(x.shape, 1e9); inside = np.ones(x.shape, bool)
    s = np.ones(x.shape)
    for i in range(len(pts)):
        a, b = np.array(pts[i]), np.array(pts[i - 1]); e, w = b - a, h - a; t = np.clip((w @ e) / (e @ e), 0, 1); d = np.minimum(d, ((w - t[..., None] * e) ** 2).sum(-1))
        c = np.stack([h[..., 1] >= a[1], h[..., 1] < b[1], e[0] * w[..., 1] > e[1] * w[..., 0]], -1); s = np.where(c.all(-1) | (~c).all(-1), -s, s)
    flat = s * np.sqrt(d); th = .085; e = np.stack([flat + .05, np.abs(p[..., 1]) - th + .05], -1)
    return ln(np.maximum(e, 0)) + np.minimum(e.max(-1), 0) - .05 - more
box = ((-2.15, -.2, -.1), (-1, .2, 1.05))
part(RED, lambda p: np.maximum(fin(p), p[..., 2] - .69), box, keep=1600, press=.006, cell=.018)
part(CREAM, lambda p: np.maximum(fin(p, .008), .685 - p[..., 2]), box, keep=800, press=.005, cell=.018)
part(CREAM, lambda p: np.maximum(np.maximum(fin(p, .022), np.abs(p[..., 2] - .43) - .075), p[..., 0] + 1.74), box, keep=500, press=.004, cell=.016)
for s in (1, -1):
    part(CREAM, rod((.62, s * .42, -.5), (.69, s * .7, -.92), .115, .09), ((.3, min(s * .2, s * .95), -1.1), (1, max(s * .2, s * .95), -.3)), keep=500)
    def shoe(p):
        x = p[..., 0]; w = np.interp(x, [.18, .3, .55, .8, .98, 1.05], [.0, .1, .19, .215, .17, .05]); h = np.interp(x, [.18, .3, .55, .8, .98, 1.05], [.0, .09, .17, .2, .15, .04])
        d = (np.hypot((p[..., 1] - s * .72) / np.maximum(w, .02), (p[..., 2] + .93) / np.maximum(h, .02)) - 1) * np.minimum(w, h) * .8
        return np.maximum(np.maximum(d, .2 - x), x - 1.04)
    b = lambda z0, z1: ((.1, s * .72 - .3, z0), (1.15, s * .72 + .3, z1))
    part(RED, shoe, b(-1.25, -.65), keep=1300, press=.005)
    part(DARK, lambda p: np.maximum(ring((.72, s * .72, -1.08), (0, 1, 0), .16, .1)(p), 0 * p[..., 0] - 1), b(-1.45, -.75), keep=1100, press=.003, gloss=.15)
    part(GREY, egg((.72, s * .72, -1.08), (.1, .11, .1)), b(-1.45, -.75), keep=260, press=0)
part(CREAM, rod((-1.32, 0, -.25), (-1.5, 0, -.44), .05), ((-1.7, -.2, -.6), (-1.1, .2, -.1)), keep=260)
part(DARK, ring((-1.53, 0, -.47), (0, 1, 0), .085, .055), ((-1.8, -.2, -.7), (-1.3, .2, -.25)), keep=600, press=.002, cell=.016, gloss=.15)

# ---- The pilot ----
def skull(p):
    z = p[..., 2]; t = np.clip((z - .6) / 1.02, 0, 1); q = p - v(-.1, 0, 1.12); hw, hd = lerp(.45, .57, t ** .8), lerp(.33, .4, t)
    e = np.stack([np.abs(q[..., 0]) - hd + .2, np.abs(q[..., 1]) - hw + .2, np.abs(q[..., 2]) - .5 + .2], -1)
    return ln(np.maximum(e, 0)) + np.minimum(e.max(-1), 0) - .2
H = ((-.7, -.75, .5), (.55, .75, 1.75))
part(GREEN, skull, H, HEAD, keep=2600, press=.008)
def face(p):
    t = np.clip((p[..., 2] - .6) / 1.02, 0, 1); hw = lerp(.37, .47, t ** .8); e = np.stack([np.abs(p[..., 1]) - hw + .13, np.abs(p[..., 2] - 1.12) - .45 + .13], -1)
    flat = ln(np.maximum(e, 0)) + np.minimum(e.max(-1), 0) - .13; return np.maximum(melt(np.maximum(skull(p) - .035, .08 - p[..., 0]), 9 + 0 * flat, .01), flat)
part(LIME, face, H, HEAD, keep=2000, press=.006)


def front(y, z):
    """How far forward the face is there."""
    x = np.linspace(.6, 0, 1200); d = face(np.stack([x, np.full(1200, y), np.full(1200, z)], -1)); return x[np.argmax(d < 0)]
def disc(y, z, ry, rz, deep, up=.0): return egg((front(y, z) + up, y, z), (deep, ry, rz))
F = ((.1, -.55, .6), (.55, .55, 1.6))
for s in (1, -1):
    part(INK, disc(s * .165, 1.17, .066, .09, .035), F, HEAD, keep=420, press=0, fine=0, cell=.012, gloss=.9)
    part(WHITE, any_of(ball((front(s * .165, 1.17) + .03, s * .165 + .022, 1.205), .021), ball((front(s * .165, 1.17) + .03, s * .165 - .02, 1.135), .01)), F, HEAD, keep=160, press=0, fine=0, cell=.009)
    part("#1d4a2a", path([(front(y, z) + .008, y, z) for y, z in ((s * .11, 1.325), (s * .16, 1.35), (s * .225, 1.325))], .02), F, HEAD, keep=260, press=0, fine=0, cell=.012)
    part(PINK, disc(s * .29, 1.03, .066, .058, .024), F, HEAD, keep=260, press=0, fine=0, cell=.012)
def mouth(p):
    y, z = p[..., 1], p[..., 2]; top_ = 1.045 + 1.2 * y * y; return np.maximum(np.maximum((np.hypot(y / .135, (z - 1.04) / .16) - 1) * .13, z - top_), np.abs(p[..., 0] - front(0, 1) + .005) - .018)
part(MOUTH, mouth, F, HEAD, keep=500, press=0, fine=0, cell=.01)
part("#e0605a", lambda p: np.maximum(egg((front(0, .93) + .006, 0, .925), (.022, .075, .05))(p), mouth(p) - .012), F, HEAD, keep=260, press=0, fine=0, cell=.01)
# goggles, pushed up on the forehead
band = lambda p: np.maximum(np.abs(skull(p) - .02) - .02, np.abs(p[..., 2] - 1.42 - .1 * (p[..., 0] + .1)) - .055) - .008
part(BROWN, band, H, HEAD, keep=2400, press=.002, cell=.016)
for s in (1, -1):
    c, n = v(.335, s * .215, 1.545), v(.86, s * .12, .42); n = n / np.linalg.norm(n)
    part(BROWN, any_of(ring(c - n * .05, n, .13, .075), egg(c - n * .12, (.1, .13, .13))), H, HEAD, keep=900, press=.002)
    part(YELLOW, ring(c + n * .035, n, .148, .042), H, HEAD, keep=900, press=.003, cell=.016)
    part(BLUE, lambda p: np.maximum(ln(p - (c - n * .2)) - .275, ln(p - (c + n * .02)) - .14), H, HEAD, keep=420, press=.002, gloss=1)
part(BROWN, rod((.4, -.08, 1.55), (.4, .08, 1.55), .034), H, HEAD, keep=200, press=0, cell=.014)

part(GREEN, any_of(rod((-.1, 0, -.1), (-.1, 0, .5), .33, .36), k=0), ((-.6, -.5, -.3), (.4, .5, .9)), keep=700)
def scarf(p):
    q = p - v(-.1, 0, .6); a = np.arctan2(q[..., 1], q[..., 0]); r = np.hypot(q[..., 0], q[..., 1] * .84)
    d = np.stack([(r - .355) / .8, (q[..., 2] - .018 * np.sin(3 * a + 1)) / 1.35], -1); return melt(ln(d) - .06, ln(np.stack([(r - .375) / .8, (q[..., 2] - .055 - .02 * np.sin(2 * a)) / 1.2], -1)) - .05, .012)
part(YELLOW, scarf, ((-.65, -.65, .4), (.45, .65, .82)), keep=2200, press=.005)
def tail(y, z, drop, long_):
    def f(p):
        s = -(p[..., 0] + .42); mid = y + .05 * np.sin(s * 5 + z * 9), z + drop * s + .05 * np.sin(s * 6.5 + y * 8)
        w = lerp(.055, .115, np.clip(s / .35, 0, 1)); a = np.stack([np.abs(p[..., 2] - mid[1]) - w + .03, np.abs(p[..., 1] - mid[0]) - .032 + .03], -1)
        return np.maximum(np.maximum((ln(np.maximum(a, 0)) + np.minimum(a.max(-1), 0) - .03) * .85, -.02 - s), s - long_ - .3 * (p[..., 2] - mid[1]))
    return f
part(YELLOW, any_of(tail(-.06, .66, .2, .66), k=0), ((-1.25, -.3, .4), (-.35, .3, 1.05)), SCARF, keep=1500, press=.004, cell=.016)
part(YELLOW, any_of(tail(.08, .56, -.03, .62), k=0), ((-1.2, -.3, .3), (-.35, .3, .9)), SCARF, keep=1500, press=.004, cell=.016)


def glove(at, along, up, spread=.5, curl=0):
    """A hand at [at]: fingers along [along], the thumb to the side of [up]."""
    at, a, u = v(*at), v(*along) / np.linalg.norm(along), v(*up); u = u - a * (u @ a); u /= np.linalg.norm(u); n = np.cross(a, u); fs = [egg(at, (.105, .105, .105))]
    for i, k in enumerate((-1, -.33, .33, 1)):
        d = a * np.cos(k * spread) + u * np.sin(k * spread); m = at + a * .05 + u * k * .06; tip = m + d * (.15 - .02 * abs(k)) + n * curl * .09; fs.append(rod(m, tip, .038, .034))
    d = u * .8 + a * .5; fs.append(rod(at + u * .05, at + d * .17 + n * curl * .05, .042, .036)); return any_of(*fs, k=.022), a, at
g, a, at = glove((.4, -.28, .36), (.75, .45, .1), (0, .2, 1), .22, .9)
part(GREEN, path([(-.12, -.3, .5), (.02, -.35, .4), (.16, -.35, .34), (.3, -.32, .34)], [.09, .09, .085, .08]), ((-.3, -.65, .0), (.5, -.1, .6)), keep=900)
part(WHITE, any_of(g, ring(at - a * .1, a, .07, .034), k=.01), ((.15, -.6, .05), (.75, 0, .6)), keep=1500, press=.003, cell=.014)
part(DARK, any_of(rod((.55, -.12, .02), (.5, -.14, .42), .035), rod((.5, -.24, .4), (.5, .02, .46), .045), k=.02), ((.3, -.4, -.1), (.8, .2, .6)), keep=500, press=0)
SH, EL = (-.08, .3, .42), (.12, .66, .5)
part(GREEN, rod(SH, EL, .1, .095), ((-.3, .1, .2), (.4, .9, .8)), keep=400)
g, a, at = glove((.16, .84, .98), (.05, .28, 1), (.15, -1, 0), .55, -.1)
part(GREEN, path([EL, (.13, .75, .7), (.15, .8, .86)], [.095, .09, .08]), ((-.1, .5, .3), (.4, 1, 1)), ARM, keep=700)
part(WHITE, any_of(g, ring(at - a * .1, a, .07, .034), k=.01), ((-.1, .5, .75), (.45, 1.2, 1.35)), ARM, keep=1700, press=.003, cell=.014)
# the windscreen: a thin bowl
part("#e9eee6", lambda p: np.maximum(np.maximum(np.abs(ln((p - v(.62, 0, .42)) * v(1, .95, 1.0)) - .34) - .012, .66 - p[..., 0] + .25 * (p[..., 2] - .42)), body(.0)(p) * -1), ((.4, -.45, .3), (1.05, .45, .85)), GLASS, keep=900, press=0, fine=0, cell=.016, gloss=1)

# ---- One mesh, with the light that reaches each corner of it ----
verts = np.concatenate([p[3] for p in parts]).astype(np.float32); shift = np.cumsum([0] + [len(p[3]) for p in parts]); faces = np.concatenate([p[4] + shift[i] for i, p in enumerate(parts)])
norm = np.concatenate([normals(p[3], p[4]) for p in parts]); group = np.concatenate([np.full(len(p[3]), p[1]) for p in parts]); gloss = np.concatenate([np.full(len(p[3]), p[2]) for p in parts])
colour = np.concatenate([np.tile([int(p[0][i:i + 2], 16) for i in (1, 3, 5)], (len(p[3]), 1)) for p in parts])
solid = np.isin(group[faces[:, 0]], (BODY, HEAD, ARM, SCARF)); scene = trimesh.Trimesh(verts, faces[solid], process=False); rng = np.random.default_rng(1); seen = np.zeros(len(verts)); RAYS = 96
from trimesh.ray.ray_pyembree import RayMeshIntersector
caster = RayMeshIntersector(scene)
for _ in range(RAYS):
    d = rng.normal(size=verts.shape); d /= np.linalg.norm(d, axis=1, keepdims=True); d = d + norm * 1.001; d /= np.linalg.norm(d, axis=1, keepdims=True)
    hit = caster.intersects_first(verts + norm * .012, d); far = np.ones(len(verts))
    ok = hit >= 0
    if ok.any():
        tri = verts[faces[solid][hit[ok]]].mean(1); far[ok] = np.clip(np.linalg.norm(tri - verts[ok], axis=1) / 1.1, 0, 1) ** 1.2
    seen += far
light = seen / RAYS
SCALE = 2.2
data = np.zeros(len(verts), dtype=[("p", "<i2", 3), ("g", "u1"), ("l", "u1"), ("n", "i1", 3), ("s", "u1"), ("c", "u1", 3), ("x", "u1")])
data["p"] = np.round(verts / SCALE * 32767); data["g"] = group; data["l"] = np.round(light * 255); data["n"] = np.round(norm * 127); data["s"] = np.round(gloss * 255); data["c"] = colour
kind = group[faces[:, 0]]; order = np.argsort((kind == PROP) + 2 * (kind == GLASS), kind="stable"); faces = faces[order]; assert len(verts) < 65536, len(verts)
head = np.array([len(verts), faces.size, 3 * (kind == PROP).sum(), 3 * (kind == GLASS).sum()], "<u4").tobytes()
raw = head + data.tobytes() + faces.astype("<u2").tobytes()
open(OUT, "wb").write(gzip.compress(raw, 9)); print("corners", len(verts), "faces", len(faces), "KB", os.path.getsize(OUT) // 1024)
