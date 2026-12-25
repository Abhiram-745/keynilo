"""Shapes for the 3D artwork: soft pillows cut from flat outlines, and rounded solids blended together."""
import math
import re

import bpy
import numpy as np
from scipy import ndimage, sparse
from scipy.interpolate import RegularGridInterpolator
from scipy.sparse.linalg import spsolve
from skimage import draw, measure


def path(d, scale=1.0, at=(0, 0), steps=24):
    """Points of an SVG path (absolute M, L, H, V, C, Q and Z), with z pointing up."""
    out, x, y = [], 0, 0
    for op, args in re.findall(r"([MLHVCQZ])([^MLHVCQZ]*)", d):
        n = [float(v) for v in re.findall(r"-?\d*\.?\d+", args)]
        size = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "Q": 4, "Z": 1}[op]
        for i in range(0, len(n), size):
            a = n[i:i + size]
            if op in "ML":
                x, y = a
                out.append((x, y))
            elif op == "H":
                x = a[0]
                out.append((x, y))
            elif op == "V":
                y = a[0]
                out.append((x, y))
            else:
                p = [(x, y)] + [tuple(a[k:k + 2]) for k in range(0, size, 2)]
                for t in np.linspace(0, 1, steps + 1)[1:]:
                    q = p
                    while len(q) > 1:
                        q = [((1 - t) * u[0] + t * v[0], (1 - t) * u[1] + t * v[1]) for u, v in zip(q, q[1:])]
                    out.append(q[0])
                x, y = a[-2:]
    pts = np.array(out)
    return np.stack([pts[:, 0] * scale + at[0], -pts[:, 1] * scale + at[1]], 1)


def ellipse(cx, cz, rx, rz, tilt=0, n=72):
    t = np.linspace(0, 2 * math.pi, n, endpoint=False)
    x, z, c, s = rx * np.cos(t), rz * np.sin(t), math.cos(tilt), math.sin(tilt)
    return np.stack([cx + x * c - z * s, cz + x * s + z * c], 1)


def stroke(points, width, n=10):
    """The outline of a line with round ends, as a list of overlapping outlines."""
    out = []
    for a, b in zip(points, points[1:]):
        a, b = np.array(a, float), np.array(b, float)
        d = (b - a) / np.linalg.norm(b - a)
        turn = math.atan2(d[1], d[0])
        cap = lambda c, s: [(c[0] + width / 2 * math.cos(s + k), c[1] + width / 2 * math.sin(s + k)) for k in np.linspace(-math.pi / 2, math.pi / 2, n)]
        out.append(np.array(cap(b, turn) + cap(a, turn + math.pi)))
    return out


class Flat:
    """An outline on a grid: how far each point is from the edge, and how high a soft pillow would be there."""

    def __init__(self, outlines, cells=230, pad=.16):
        outlines = outlines if isinstance(outlines, list) else [outlines]
        pts = np.concatenate(outlines)
        lo, hi = pts.min(0), pts.max(0)
        size = (hi - lo).max()
        lo, hi = lo - size * pad, hi + size * pad
        self.step = (hi - lo).max() / cells
        self.x, self.z = np.arange(lo[0], hi[0], self.step), np.arange(lo[1], hi[1], self.step)
        fine = 3  # the outline is drawn larger, so that its edge stays smooth
        mask = np.zeros((len(self.x) * fine, len(self.z) * fine), bool)
        for o in outlines:
            r, c = draw.polygon((o[:, 0] - lo[0]) / self.step * fine, (o[:, 1] - lo[1]) / self.step * fine, mask.shape)
            mask[r, c] = True
        far = ndimage.distance_transform_edt(mask) - ndimage.distance_transform_edt(~mask)
        far = ndimage.gaussian_filter(far, 2)
        self.edge = far[::fine, ::fine] * self.step / fine
        self.rise = self._rise()

    def _rise(self):
        inside = self.edge > 0
        index = -np.ones(inside.shape, int)
        index[inside] = np.arange(inside.sum())
        rows, cols, vals = [index[inside]], [index[inside]], [np.full(inside.sum(), 4.0)]
        for axis, by in ((0, 1), (0, -1), (1, 1), (1, -1)):
            near = np.roll(index, by, axis)[inside]
            ok = near >= 0
            rows.append(index[inside][ok]); cols.append(near[ok]); vals.append(np.full(ok.sum(), -1.0))
        grid = sparse.csc_matrix((np.concatenate(vals), (np.concatenate(rows), np.concatenate(cols))))
        u = np.zeros(inside.shape)
        u[inside] = spsolve(grid, np.ones(inside.sum()))
        return u / u.max()

    def sample(self, values, fill=None):
        return RegularGridInterpolator((self.x, self.z), values, bounds_error=False, fill_value=fill)


def mesh(name, volume, origin, step, material, warp=None, colour=None, smooth=5, paint=None):
    """A mesh around the part of [volume] that is above zero. [paint] gives each point its own colour, for soft changes."""
    v, f, _, _ = measure.marching_cubes(np.pad(volume, 1, constant_values=min(volume.min(), -1e-3)), 0)
    v = (v - 1) * np.array(step) + np.array(origin)
    if warp:
        v = warp(v)
    m = bpy.data.meshes.new(name)
    m.from_pydata(v.tolist(), [], f[:, ::-1].tolist())
    m.polygons.foreach_set("use_smooth", np.ones(len(m.polygons), bool))
    if colour is not None:
        a = m.attributes.new("tint", "FLOAT", "POINT")
        value = colour(v).astype("f")
        a.data.foreach_set("value", np.clip(value, 0, 1))
        m.attributes.new("edge", "FLOAT", "POINT").data.foreach_set("value", value) # not cut off, so that model.py can draw a sharp line
    if paint is not None:
        rgba = np.concatenate([paint(v), np.ones((len(v), 1))], 1)
        m.attributes.new("paint", "FLOAT_COLOR", "POINT").data.foreach_set("color", rgba.astype("f").reshape(-1))
    m.materials.append(material)
    o = bpy.data.objects.new(name, m)
    bpy.context.collection.objects.link(o)
    if smooth:
        s = o.modifiers.new("smooth", "SMOOTH")
        s.factor, s.iterations = .5, smooth
    return o


def pillow(name, outlines, thick, material, on=None, lift=0.0, cells=150, power=.5, extra=None, colour=None, back=1.0, paint=None):
    """A soft shape cut from [outlines], as deep as [thick]. It can lie on a surface: [on](x, z) gives its height."""
    flat = Flat(outlines, cells)
    top = thick * flat.rise ** power
    ys = np.linspace(-thick * 1.25 - .02, thick * 1.25 + .02, max(26, int(thick * 2.5 / flat.step) + 8))
    front = np.where(flat.edge > 0, top ** 2, flat.edge * thick * 1.2)
    if extra is not None:
        gx, gz = np.meshgrid(flat.x, flat.z, indexing="ij")
        front = np.where(flat.edge > .02, np.maximum(top + extra(gx, gz), .004) ** 2, front)
    rear = np.where(flat.edge > 0, (top * back) ** 2, flat.edge * thick * 1.2)
    vol = np.where((ys < 0)[None, :, None], front[:, None, :], rear[:, None, :]) - (ys ** 2)[None, :, None]

    def warp(v):
        if on is not None:
            v[:, 1] -= on(v[:, [0, 2]]) + lift
        else:
            v[:, 1] -= lift
        return v
    return mesh(name, vol, (flat.x[0], ys[0], flat.z[0]), (flat.step, ys[1] - ys[0], flat.step), material, warp, colour, paint=paint), flat


def blend(a, b, k):
    """The union of two solids with a soft seam [k] wide."""
    h = np.clip(.5 + .5 * (b - a) / k, 0, 1)
    return b * (1 - h) + a * h - k * h * (1 - h)


class Space:
    """A box of points to build a solid in. Distances are negative inside."""

    def __init__(self, lo, hi, step):
        self.lo, self.step = lo, step
        self.x, self.y, self.z = np.meshgrid(*[np.arange(a, b, step) for a, b in zip(lo, hi)], indexing="ij")

    def ball(self, at, r):
        r = np.array(r if np.ndim(r) else (r, r, r), float)
        q = np.sqrt(((self.x - at[0]) / r[0]) ** 2 + ((self.y - at[1]) / r[1]) ** 2 + ((self.z - at[2]) / r[2]) ** 2)
        return (q - 1) * r.min()

    def capsule(self, a, b, ra, rb=None):
        rb = ra if rb is None else rb
        a, b = np.array(a, float), np.array(b, float)
        d = b - a
        px, py, pz = self.x - a[0], self.y - a[1], self.z - a[2]
        t = np.clip((px * d[0] + py * d[1] + pz * d[2]) / (d @ d), 0, 1)
        return np.sqrt((px - t * d[0]) ** 2 + (py - t * d[1]) ** 2 + (pz - t * d[2]) ** 2) - (ra + (rb - ra) * t)

    def box(self, at, half, r):
        q = [np.abs(p - c) - h + r for p, c, h in zip((self.x, self.y, self.z), at, half)]
        return np.sqrt(sum(np.maximum(v, 0) ** 2 for v in q)) + np.minimum(np.maximum(np.maximum(q[0], q[1]), q[2]), 0) - r

    def mesh(self, name, distance, material, **more):
        return mesh(name, -distance, self.lo, (self.step,) * 3, material, **more)
