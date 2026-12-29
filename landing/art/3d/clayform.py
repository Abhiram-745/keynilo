"""Clay shapes as distance fields: everything is a function that says how far a point is from the surface. Shapes melt into each other,
get the lumps of clay pressed by hand, and are turned into a mesh. Needs numpy, scipy, scikit-image and fast-simplification."""
import numpy as np
from scipy.ndimage import map_coordinates
from skimage.measure import marching_cubes


def v(*a): return np.array(a, float)
def ln(p): return np.sqrt((p * p).sum(-1))
def lerp(a, b, t): return a + (b - a) * t
def step(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)


def melt(a, b, k=.05):
    h = np.clip(.5 + .5 * (b - a) / k, 0, 1)
    return b + (a - b) * h - k * h * (1 - h)


def carve(a, b, k=.02): return -melt(-a, b, k)


def ball(c, r): return lambda p: ln(p - v(*c)) - r


def egg(c, r):
    r = v(*r)
    def f(p):
        q = p - v(*c); a, b = ln(q / r), ln(q / (r * r))
        return a * (a - 1) / np.maximum(b, 1e-6)
    return f


def rod(a, b, r, r2=None):
    a, b = v(*a), v(*b); r2 = r if r2 is None else r2
    def f(p):
        t = np.clip(((p - a) @ (b - a)) / ((b - a) @ (b - a)), 0, 1)
        return ln(p - a - t[..., None] * (b - a)) - lerp(r, r2, t)
    return f


def path(points, r):
    """A rolled string of clay through [points]. [r] is one thickness, or one for every point."""
    r = np.broadcast_to(r, len(points)); parts = [rod(points[i], points[i + 1], r[i], r[i + 1]) for i in range(len(points) - 1)]
    def f(p):
        d = parts[0](p)
        for s in parts[1:]: d = np.minimum(d, s(p))
        return d
    return f


def block(c, h, r):
    h = v(*h) - r
    def f(p):
        q = np.abs(p - v(*c)) - h
        return ln(np.maximum(q, 0)) + np.minimum(q.max(-1), 0) - r
    return f


def ring(c, axis, R, r, flat=1):
    axis = v(*axis) / np.linalg.norm(axis)
    def f(p):
        q = p - v(*c); h = q @ axis; return np.hypot(ln(q - h[..., None] * axis) - R, h / flat) - r
    return f


def turned(f, axis, degrees, about=(0, 0, 0)):
    """The shape, turned round [axis] by the right hand."""
    m = spin(axis, degrees); o = v(*about)
    return lambda p: f((p - o) @ m + o)


def spin(axis, degrees):
    a = v(*axis) / np.linalg.norm(axis); t = np.radians(degrees); k = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
    return np.eye(3) + np.sin(t) * k + (1 - np.cos(t)) * k @ k


def any_of(*fs, k=0):
    def f(p):
        d = fs[0](p)
        for g in fs[1:]: d = melt(d, g(p), k) if k else np.minimum(d, g(p))
        return d
    return f


_noise = np.random.default_rng(7).normal(size=(32, 32, 32))


def lumps(p, size, seed=0):
    q = np.moveaxis(p / size + seed * 7.31, -1, 0)
    return map_coordinates(_noise, q.reshape(3, -1), order=3, mode="grid-wrap", prefilter=True).reshape(p.shape[:-1])


def mesh(f, box, cell=.02, press=.008, size=.2, fine=.0015, seed=0, chunk=1 << 21):
    """The surface of [f] inside [box] (low corner, high corner). [press] is how deep the lumps are, [size] how wide."""
    lo, hi = v(*box[0]), v(*box[1]); n = np.ceil((hi - lo) / cell).astype(int) + 1
    axes = [lo[i] + np.arange(n[i]) * cell for i in range(3)]
    grid = np.stack(np.meshgrid(*axes, indexing="ij"), -1).astype(np.float32); flat = grid.reshape(-1, 3); out = np.empty(len(flat), np.float32)
    for i in range(0, len(flat), chunk):
        p = flat[i:i + chunk]; d = f(p); near = np.abs(d) < .15
        if near.any():
            q = p[near]; a = lumps(q, size, seed)
            d = d.copy(); d[near] += press * np.tanh(a * 1.3) + (fine * lumps(q, size * .22, seed + 3) if fine else 0)
        out[i:i + chunk] = d
    verts, faces, _, _ = marching_cubes(out.reshape(n), 0, spacing=(cell,) * 3)
    tri = verts[faces]; out_ = (np.cross(tri[:, 0], tri[:, 1]) * tri[:, 2]).sum()
    return verts + lo, faces if out_ > 0 else faces[:, ::-1]


def normals(verts, faces):
    n = np.cross(verts[faces[:, 1]] - verts[faces[:, 0]], verts[faces[:, 2]] - verts[faces[:, 0]]); out = np.zeros_like(verts)
    for i in range(3): np.add.at(out, faces[:, i], n)
    return out / np.maximum(np.linalg.norm(out, axis=1, keepdims=True), 1e-9)
