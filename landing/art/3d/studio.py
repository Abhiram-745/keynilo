"""The colours, the lights and the camera."""
import math

import bpy


def linear(hex_colour):
    c = [int(hex_colour[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    return tuple(v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4 for v in c) + (1,)


def vinyl(name, colour, rough=.34, coat=.35, soft=.12, other=None, glow=0, painted=False):
    """A smooth toy plastic. With [other], the mesh's own tint mixes the two colours. When [painted], the mesh brings its colour."""
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nodes, links = m.node_tree.nodes, m.node_tree.links
    b = nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = linear(colour)
    b.inputs["Roughness"].default_value = rough
    b.inputs["Coat Weight"].default_value = coat
    b.inputs["Coat Roughness"].default_value = .12
    b.inputs["Subsurface Weight"].default_value = soft
    b.inputs["Subsurface Radius"].default_value = (.5, .6, .25)
    b.inputs["Subsurface Scale"].default_value = .12
    if glow:
        b.inputs["Emission Color"].default_value = linear(colour)
        b.inputs["Emission Strength"].default_value = glow
    if painted:
        own = nodes.new("ShaderNodeAttribute")
        own.attribute_name = "paint"
        links.new(own.outputs["Color"], b.inputs["Base Color"])
    if other:
        tint = nodes.new("ShaderNodeAttribute")
        tint.attribute_name = "tint"
        mix = nodes.new("ShaderNodeMix")
        mix.data_type = "RGBA"
        links.new(tint.outputs["Fac"], mix.inputs["Factor"])
        mix.inputs["A"].default_value, mix.inputs["B"].default_value = linear(colour), linear(other)
        links.new(mix.outputs["Result"], b.inputs["Base Color"])
    return m


def light(at, look, power, size, colour="#ffffff"):
    d = bpy.data.lights.new("light", "AREA")
    d.energy, d.size, d.color = power, size, linear(colour)[:3]
    o = bpy.data.objects.new("light", d)
    o.location = at
    aim(o, look)
    bpy.context.collection.objects.link(o)
    return o


def aim(o, look):
    from mathutils import Vector
    o.rotation_euler = (Vector(look) - Vector(o.location)).to_track_quat("-Z", "Y").to_euler()


def empty_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def studio(width, height, look=(0, 0, 0), far=9.5, up=.9, side=0, lens=85, samples=48):
    s = bpy.context.scene
    s.render.engine = "CYCLES"
    s.cycles.samples, s.cycles.use_denoising, s.cycles.use_adaptive_sampling = samples, True, True
    s.cycles.max_bounces = 6
    s.render.resolution_x, s.render.resolution_y = width, height
    s.render.film_transparent = True
    s.render.use_persistent_data = True
    s.render.image_settings.file_format, s.render.image_settings.color_mode = "PNG", "RGBA"
    s.view_settings.view_transform = "Standard"
    s.view_settings.look = "None"
    s.world = bpy.data.worlds.new("w")
    s.world.use_nodes = True
    s.world.node_tree.nodes["Background"].inputs[0].default_value = linear("#f3fff0")
    s.world.node_tree.nodes["Background"].inputs[1].default_value = .62
    light((-4, -5, 5.5), look, 430, 3.2, "#fff6e2")
    light((5, -4, 1.5), look, 80, 4, "#e6f4ff")
    light((3.5, 4, 4.5), look, 420, 2.5, "#f4ffe0")
    light((-4.5, 3, 1), look, 160, 2, "#c9f5ff")
    c = bpy.data.objects.new("camera", bpy.data.cameras.new("camera"))
    c.data.lens = lens
    c.location = (look[0] + side, look[1] - far, look[2] + up)
    aim(c, look)
    bpy.context.collection.objects.link(c)
    s.camera = c


def shoot(file):
    bpy.context.scene.render.filepath = file
    bpy.ops.render.render(write_still=True)
