"""Packs the aeroplane and its pilot into one small file that the page can turn round and light live.

    python model.py ../../img/plane.bin [share of the triangles to keep, .02]

The file is gzipped, and holds: the length of a JSON list (4 bytes), the list, then for each piece its points and which side of a
painted line they are on (int16 x 4), directions (int8 x 4), colour and shade (uint8 x 4), the colour across
the line (uint8 x 4) and triangles (uint16 x 3). y points up.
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
plane.fly(0, 0)
g = plane.pilot
g.pose("happy", left=0, right=0)
plane.root.rotation_euler = (0, 0, 0)
g.root.rotation_euler = (0, 0, 0)
joints = {"plane": plane.root, "blades": plane.blades, "pilot": g.root, "left": g.arms[0], "right": g.arms[1], "eyeL": g.eyes[0], "eyeR": g.eyes[1]}
names = {o: n for n, o in joints.items()}
things = [o for o in bpy.data.objects if o.type == "MESH" and not o.hide_render and o is not plane.scarf and "circle" not in o.name.lower()]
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
    t = np.zeros(n, "f")
    if "edge" in m.attributes:
        m.attributes["edge"].data.foreach_get("value", t)
    if np.linalg.det(here[:3, :3]) < 0:
        f = f[:, ::-1]
    pieces.setdefault((joint, *how.items()), []).append((p @ here[:3, :3].T + here[:3, 3], unit(turn(here, d)), np.repeat(a[None], n, 0), f, p @ world[:3, :3].T + world[:3, 3], unit(turn(world, d)), np.repeat(z[None], n, 0), t))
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


info, data = [], []
for (joint, *how), list_ in pieces.items():
    how = dict(how)
    p, d, c, w, wd, c2, t = (np.concatenate([q[i] for q in list_]) for i in (0, 1, 2, 4, 5, 6, 7))
    f, at = [], 0
    for q in list_:
        f.append(q[3] + at); at += len(q[0])
    f = np.concatenate(f)
    shade = seen(w, wd) if how["alpha"] == 1 and joint not in ("blades",) else np.ones(len(p))
    up = lambda v: np.stack([v[:, 0], v[:, 2], -v[:, 1]], 1)
    p, d = up(p), up(d)
    size = float(np.abs(p).max())
    srgb = lambda c: np.where(c <= .0031308, c * 12.92, 1.055 * np.maximum(c, 1e-9) ** (1 / 2.4) - .055)
    join = lambda v, extra, kind: np.concatenate([v, extra[:, None]], 1).round().astype(kind).tobytes()
    none = np.zeros(len(p))
    assert len(p) < 65536
    blob = join(p / size * 32767, np.clip(t, -500, 500) * 64, "<i2") + join(d * 127, none, "i1") + join(srgb(c) * 255, shade * 255, "u1") + join(srgb(c2) * 255, none, "u1") + f.astype("<u2").tobytes()
    blob += b"\0" * (-len(blob) % 4)
    info.append(dict(joint=joint, points=len(p), faces=len(f), size=round(size, 5), **how))
    data.append(blob)

spots = {}
for name, o in joints.items():
    parent = next((names[a] for a in family(o.parent) if a in names), None) if o.parent else None
    m = (joints[parent].matrix_world.inverted() if parent else Matrix()) @ o.matrix_world
    x, y, z = m.translation
    spots[name] = dict(on=parent, at=[round(x, 4), round(z, 4), round(-y, 4)], scale=round(m.to_scale().y, 4), flip=m.determinant() < 0)
head = json.dumps(dict(joints=spots, pieces=info), separators=(",", ":")).encode()
head += b" " * (-len(head) % 4)
with gzip.GzipFile(out, "wb", 9, mtime=0) as file:
    file.write(struct.pack("<I", len(head)) + head + b"".join(data))
print(sum(i["points"] for i in info), "points,", sum(i["faces"] for i in info), "triangles")
for i in info:
    print(i)
print(spots)
