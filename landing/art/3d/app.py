"""Renders the guardian for the Android app, in parts that the app moves by itself.

    python app.py ../../../android/app/src/main/res/drawable-nodpi

All parts share one 660 x 730 grid. It prints where each one sits there and where the raised arm turns: those numbers
are in the app's Mascot.kt. The parts still throw their shadows on each other, although each is rendered alone.
"""
import sys
import tempfile

import bpy
from bpy_extras.object_utils import world_to_camera_view
from PIL import Image

import studio
from guardian import Guardian, child
from shapes import stroke

W, H = 660, 730
TURN = -5
out = sys.argv[1]
work = tempfile.mkdtemp()


def everything(o):
    return [o] + [p for c in o.children for p in everything(c)]


def shot(name, seen, gone=()):
    """Renders [seen]. The rest is not in the picture but keeps its shadow, except for what is [gone]."""
    seen, gone = ([p for o in group for p in everything(o)] for group in (seen, gone))
    hidden = {o: o.hide_render for o in gone}
    for o in gone:
        o.hide_render = True
    for o in bpy.data.objects:
        if o.type == "MESH":
            o.visible_camera = o in seen
    studio.shoot(f"{work}/{name}.png")
    for o, was in hidden.items():
        o.hide_render = was
    return Image.open(f"{work}/{name}.png").convert("RGBA")


def save(name, picture, box=None):
    box = box or picture.getchannel("A").point(lambda a: 255 * (a > 3)).getbbox()
    picture.crop(box).save(f"{out}/art_guardian_{name}.webp", quality=90, method=6)
    print(f"{name}: IntRect({', '.join(map(str, box))})")


studio.empty_scene()
g = Guardian()
studio.studio(W, H, look=(0, 0, -.02), samples=96, far=10.5, up=.7, lens=88)
left, right = g.arms
props = [g.lens, g.alert]
face = [o for o in g.body.children if o not in (left, right, g.cape, g.lens)]
g.flow(0)

g.pose("happy", left=16, right=140, turn=TURN)
save("cape", shot("cape", [g.cape], props))
save("limbs", shot("limbs", [left, *g.legs], props + [right]))
save("arm", shot("arm", [right], props + face))  # it moves, so it can't keep the shield's shadow
save("body", shot("body", face, props + [right]))

# Android shows the middle of the opening screen's picture: a circle two thirds as wide. This keeps inside it.
whole = shot("whole", [g.root], props)
small = whole.resize((round(W * .72), round(H * .72)), Image.LANCZOS)
splash = Image.new("RGBA", (720, 720))
splash.alpha_composite(small, (360 - round(345 * .72), 360 - round(405 * .72)))
save("splash", splash, (0, 0, 720, 720))

at = world_to_camera_view(bpy.context.scene, bpy.context.scene.camera, right.matrix_world.translation)
print(f"shoulder: Offset({at.x * W:.0f}f, {(1 - at.y) * H:.0f}f)")

# Closed eyes, for a blink. Asleep, it also has its arms down and no tick, because nothing is being checked.
dark = bpy.data.materials["ink"]
eyes = [stroke([(side * .375 + x, .05 + 3.4 * x * x) for x in (-.17, -.13, -.08, -.03, .03, .08, .13, .17)], .055) for side in (-1, 1)]
smile = stroke([(x, -.25 + 3 * x * x) for x in (-.13, -.09, -.045, 0, .045, .09, .13)], .05)
draw = lambda shape: child(g.put("asleep", shape, .03, dark), g.body)
lids = [draw(e) for e in eyes]
save("blink", shot("blink", face + lids, props + [right, *g.eyes]), (195, 265, 480, 425))
grin = [o for parts in g.moods.values() for o in parts]
FACE = (185, 225, 490, 455)


def look(name, *shapes, aside=0.0):
    """A face for the app to lay over the body's: [shapes] in place of the grin and its brows, and the eyes turned [aside]."""
    own = [child(g.put(name, s, .03, dark), g.body) for s in shapes]
    for eye in g.eyes:
        eye.location.x += aside
    save(name, shot(name, face + own, props + [right, *lids, *grin]), FACE)
    for eye in g.eyes:
        eye.location.x -= aside
    for o in own:
        o.hide_render = True


arc = lambda x, z, half, bend: stroke([(x + half * t, z + bend * t * t) for t in (-1, -.6, -.25, .25, .6, 1)], .05)
brows = lambda z: [arc(side * .39, z, .11, -.035) for side in (-1, 1)]
look("careful", arc(0, -.25, .1, .025), *brows(.6))
look("looking", arc(.05, -.25, .075, .03), *brows(.55), aside=.075)
draw(smile)
g.pose("asleep", left=12, right=12, turn=TURN)
save("asleep", shot("asleep", [g.root], props + [*g.eyes, *(o for o in face if o.name.startswith("tick"))]))
