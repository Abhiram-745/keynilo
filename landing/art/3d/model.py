"""Packs the aeroplane and its pilot into one small file that the page can turn round and light live.

    python model.py ../../img/aeroplane.bin [share of the triangles to keep, .02]

The file is gzipped, and ../../plane.js reads it: the length of a JSON note (4 bytes), the note, the corners of the
triangles, then one value after the other for all points: place, side of a painted line, direction, joint, colour, shade,
colour across the line, and look. Each is stored as the change from the point before.
"""
import gzip
import json
import math
import struct
import sys

import bpy
import numpy as np
from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree

import studio
from plane import Plane

out, keep = sys.argv[1], float(sys.argv[2]) if len(sys.argv) > 2 else .02


def family(o):
    while o:
        yield o
        o = o.parent


def slim(o):
    o.modifiers.new("slim", "DECIMATE").ratio = min(1, max(keep, 700 / len(o.data.polygons)))


def look(material):
    b = material.node_tree.nodes["Principled BSDF"].inputs
    mix = next((n for n in material.node_tree.nodes if n.type == "MIX"), None)
    a, z = (np.array(mix.inputs[k].default_value[:3]) for k in ("A", "B")) if mix else (np.array(b["Base Color"].default_value[:3]),) * 2
    return a, z, dict(rough=round(b["Roughness"].default_value, 2), coat=round(b["Coat Weight"].default_value, 2), alpha=round(b["Alpha"].default_value, 2), glow=round(b["Emission Strength"].default_value, 2))


studio.empty_scene()
plane = Plane()
g = plane.pilot
g.pose("happy", left=0, right=0)
plane.root.rotation_euler = (0, 0, 0)
g.root.rotation_euler = (0, 0, 0)
joints = {"plane": plane.root, "blades": plane.blades, "pilot": g.root, "left": g.arms[0], "right": g.arms[1], "eyeL": g.eyes[0], "eyeR": g.eyes[1]}
names = {o: n for n, o in joints.items()}
things = [o for o in bpy.data.objects if o.type == "MESH" and not o.hide_render and o is not plane.scarf]
for o in things:
    slim(o)
bpy.context.view_layer.update()
deps = bpy.context.evaluated_depsgraph_get()

pieces = {}
for o in things:
    m = o.evaluated_get(deps).to_mesh()
    m.calc_loop_triangles()
    n = len(m.vertices)
    p, d, f = np.zeros(n * 3, "f"), np.zeros(n * 3, "f"), np.zeros(len(m.loop_triangles) * 3, "i")
    m.vertices.foreach_get("co", p)
    m.vertices.foreach_get("normal", d)
    m.loop_triangles.foreach_get("vertices", f)
    p, d, f = p.reshape(-1, 3), d.reshape(-1, 3), f.reshape(-1, 3)
    joint = next(names[a] for a in family(o) if a in names)
    here = np.array(joints[joint].matrix_world.inverted() @ o.matrix_world)
    world = np.array(o.matrix_world)
    turn = lambda M, v: v @ np.linalg.inv(M[:3, :3])  # rows times the inverse: right for directions, also when a part is stretched
    unit = lambda v: v / np.maximum(np.linalg.norm(v, axis=1, keepdims=True), 1e-9)
    a, z, how = look(o.data.materials[0])
    own = np.repeat(a[None], n, 0)
    if "paint" in m.attributes:
        own = np.zeros(n * 4, "f")
        m.attributes["paint"].data.foreach_get("color", own)
        own = own.reshape(-1, 4)[:, :3]
        z = z if "edge" in m.attributes else a
    t = np.zeros(n, "f")
    if "edge" in m.attributes:
        m.attributes["edge"].data.foreach_get("value", t)
    if np.linalg.det(here[:3, :3]) < 0:
        f = f[:, ::-1]
    pieces.setdefault((joint, *how.items()), []).append((p @ here[:3, :3].T + here[:3, 3], unit(turn(here, d)), own, f, p @ world[:3, :3].T + world[:3, 3], unit(turn(world, d)), np.repeat(z[None], n, 0), t))
    o.evaluated_get(deps).to_mesh_clear()

# How much of the sky each point can see. It darkens the seams between the parts. The arms and the blades move, so they cast nothing.
still = [q for (joint, *_), list_ in pieces.items() if joint not in ("left", "right", "blades") and dict(_)["alpha"] == 1 for q in list_]
points, faces, at = [], [], 0
for q in still:
    points.append(q[4]); faces.append(q[3] + at); at += len(q[4])
tree = BVHTree.FromPolygons(np.concatenate(points).tolist(), np.concatenate(faces).tolist())
k = np.arange(40) + .5
rays = np.stack([np.sqrt(k / 40) * np.cos(k * 2.39996), np.sqrt(k / 40) * np.sin(k * 2.39996), np.sqrt(1 - k / 40)], 1)


def seen(p, d):
    out = np.ones(len(p))
    for i, (o, n) in enumerate(zip(p, d)):
        spin = np.array(Vector(n).to_track_quat("Z", "Y").to_matrix())
        start = Vector(o + n * .012)
        out[i] = np.mean([1 if (hit := tree.ray_cast(start, Vector(r), 1.1)[3]) is None else min(1, hit / 1.1) ** .6 for r in rays @ spin.T])
    return out


srgb = lambda c: np.where(c <= .0031308, c * 12.92, 1.055 * np.maximum(c, 1e-9) ** (1 / 2.4) - .055)
order, looks, rows, faces, at = list(joints), [], [], [], 0
for (joint, *how), list_ in sorted(pieces.items(), key=lambda i: -dict(i[0][1:])["alpha"]):  # see-through parts come last
    how = dict(how)
    looks.append([how[k] for k in ("rough", "coat", "glow", "alpha")])
    for p, d, c, f, w, wd, c2, t in list_:
        shade = seen(w, wd) if how["alpha"] == 1 and joint not in ("blades", "left", "right") else np.ones(len(p)) * .95
        n = np.ones((len(p), 1))
        rows.append(np.concatenate([p[:, :1], p[:, 2:], -p[:, 1:2], np.clip(t, -15, 15)[:, None], d[:, :1], d[:, 2:], -d[:, 1:2], n * order.index(joint), srgb(c), shade[:, None], srgb(c2), n * (len(looks) - 1)], 1))
        faces.append(f + at)
        at += len(p)
    if how["alpha"] == 1:
        solid = sum(map(len, faces))
rows, faces = np.concatenate(rows), np.concatenate(faces)
assert at < 65536

# Triangles that lie close together go together, and points are numbered in the order of their first use: that packs well.
def near(f):
    c = rows[f][:, :, :3].mean(1)
    q = ((c - c.min(0)) / np.ptp(c, 0).max() * 1023).astype(int)
    key = sum(((q[:, k] >> bit) & 1) << (3 * bit + k) for bit in range(10) for k in range(3))
    return f[np.lexsort((key, rows[f[:, 0], 7] * 100 + rows[f[:, 0], 15]))]
faces = np.concatenate([near(faces[:solid]), near(faces[solid:])]).reshape(-1)
used, first = np.unique(faces, return_index=True)
used = used[np.argsort(first)]
new = np.zeros(at, int)
new[used] = np.arange(len(used))
faces, rows = new[faces], rows[used]
size = float(np.abs(rows[:, :3]).max())
top = np.maximum.accumulate(np.concatenate([[-1], faces[:-1]]))
step = lambda v: np.diff(v, prepend=0)
wide = lambda v: (v.astype("<i2").view("u1")[0::2].tobytes() + v.astype("<i2").view("u1")[1::2].tobytes())
data = [wide(top + 1 - faces)]
data += [wide(step((rows[:, k] / size * 4095).round())) for k in range(3)] + [wide(step((rows[:, 3] * 64).round()))]
data += [step((rows[:, k] * (100 if 4 <= k < 7 else 255 if 8 <= k < 15 else 1)).round()).astype(int).astype("u1").tobytes() for k in range(4, 16)]

spots = {}
for name, o in joints.items():
    parent = next((names[a] for a in family(o.parent) if a in names), None) if o.parent else None
    m = (joints[parent].matrix_world.inverted() if parent else Matrix()) @ o.matrix_world
    x, y, z = m.translation
    spots[name] = dict(on=parent, at=[round(x, 4), round(z, 4), round(-y, 4)], scale=round(m.to_scale().y, 4), flip=m.determinant() < 0)
head = json.dumps(dict(joints=spots, looks=looks, points=len(rows), corners=len(faces), solid=solid * 3, size=round(size / 4095, 8)), separators=(",", ":")).encode()
with gzip.GzipFile(out, "wb", 9, mtime=0) as file:
    file.write(struct.pack("<I", len(head)) + head + b"".join(data))
print(len(rows), "points,", len(faces) // 3, "triangles")
print(spots)
