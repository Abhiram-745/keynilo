"""Place a frame of the pond artwork among the props, facing the camera."""
from pathlib import Path

import bpy
from mathutils import Vector

from kit import mesh, put


def puppet(who, x, top, height, depth):
    """Centre x, top edge and height are fractions of the camera frame."""
    camera = bpy.context.scene.camera
    bpy.context.view_layer.update()
    corners = camera.data.view_frame(scene=bpy.context.scene)
    scale = -depth / corners[0].z
    width = (max(p.x for p in corners) - min(p.x for p in corners)) * scale
    high = (max(p.y for p in corners) - min(p.y for p in corners)) * scale

    material = bpy.data.materials.new(who)
    material.use_nodes = True
    nodes, links = material.node_tree.nodes, material.node_tree.links
    tex = nodes.new('ShaderNodeTexImage')
    art = Path(__file__).resolve().parents[1]
    cols = 6
    path = art.parent / 'img' / 'hero' / f'seated-{who}.webp'
    tex.image = bpy.data.images.load(str(path), check_existing=True)
    # Keep the studio light baked into the photographs.
    colour = nodes.new('ShaderNodeEmission')
    links.new(tex.outputs['Color'], colour.inputs['Color'])
    mix = nodes.new('ShaderNodeMixShader')
    links.new(tex.outputs['Alpha'], mix.inputs[0])
    links.new(nodes.new('ShaderNodeBsdfTransparent').outputs[0], mix.inputs[1])
    links.new(colour.outputs[0], mix.inputs[2])
    links.new(mix.outputs[0], nodes['Material Output'].inputs['Surface'])

    h = high * height
    w = h * 50 / 63
    quad = [(0, 0), (1, 0), (1, 1), (0, 1)]
    # Use the camera edges, since the hero camera has a shifted horizon.
    left = min(p.x for p in corners) * scale
    upper = max(p.y for p in corners) * scale
    centre = Vector((left + x * width, upper - top * high, -depth))
    points = [camera.matrix_world @ (centre + Vector(((u - .5) * w, (v - 1) * h, 0))) for u, v in quad]
    face = mesh(who, points, [(0, 1, 2, 3)], material, smooth=False)
    uv = face.uv_layers.new()
    put(face)

    def expose(i):
        for k, (u, v) in enumerate(quad):
            uv.data[k].uv = ((i % cols + u) / cols, (1 - i // cols + v) / 2)
        face.update()

    return expose
