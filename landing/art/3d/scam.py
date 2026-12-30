"""The scam in clay, for fall.py and hero.py: a thick red speech bubble on its hook. The words are strips of cream dough, pressed into the red so that it gives way round them.
   Places are in hundredths of a pixel of img/clay/hook.webp (484 to 734); the middle of the bubble is the middle of everything."""
from math import cos, pi, radians, sin
import bpy
import numpy as np
from PIL import Image
from scipy.ndimage import distance_transform_edt, gaussian_filter, map_coordinates
from dough import clay
from people import arc, cut, melt, rod, shape

at = lambda u, v, y=0: ((u - 242) / 100, y, (490 - v) / 100)
c, s = cos(radians(9)), sin(radians(9)); FRONT = -.44
flat = lambda p: (p[..., 0] * c + p[..., 2] * s, -p[..., 0] * s + p[..., 2] * c - .1)        # a place on the face, seen straight
def writing(n):
    """How far every place of the face is from the words (art/words/n.png); less than nothing inside them."""
    a = np.asarray(Image.open(f'{__file__.rsplit("/", 2)[0]}/words/{n}.png').convert('L')).astype(float) / 255; a = np.pad(a, 60); d = distance_transform_edt(a < .5) - distance_transform_edt(a >= .5); d = gaussian_filter(d, 1.6) / 300
    rows = np.nonzero((d < 0).any(1))[0]; middle = (rows[0] + rows[-1]) / 2; cols = np.nonzero((d < 0).any(0))[0]; centre = (cols[0] + cols[-1]) / 2
    return lambda x, z: map_coordinates(d, [middle - (z + .27) * 300, centre + x * 300], order=1, mode='nearest')
def bubble(words=None):
    """A thick cake of dough with round corners and a tail."""
    def f(p):
        x, z = flat(p)
        q = np.stack([np.abs(x) - 2.24 + .85, np.abs(z) - 1.7 + .85], -1); d = np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - .85
        a, b = np.array((-.62, -1.25)), np.array((-1.36, -2.24)); v = b - a; w = np.stack([x, z], -1) - a; t = np.clip(w @ v / (v @ v), 0, 1); e = np.linalg.norm(w - t[..., None] * v, axis=-1) - (.62 - .45 * t); h = np.maximum(.35 - np.abs(d - e), 0) / .35; d = np.minimum(d, e) - h * h * .35 / 4
        k = np.stack([d + .3, np.abs(p[..., 1]) - .44 + .3], -1); out = np.linalg.norm(np.maximum(k, 0), axis=-1) + np.minimum(k.max(-1), 0) - .3
        if words:                                                                              # pushed in round the words, and a soft bank where that dough went
            far = np.maximum(words(x, z), 0); out = out + np.where(p[..., 1] < 0, .085 * np.exp(-(far / .06) ** 2) - .028 * np.exp(-((far - .15) / .06) ** 2), 0)
        return out
    f.box = (np.array((-2.7, -.6, -2.7)), np.array((2.7, .6, 2.2))); return f
def strips(words):
    """The words: round on top like rolled dough, a little uneven, their feet in the red."""
    def f(p):
        x, z = flat(p); k = np.stack([words(x, z) + .055, np.abs(p[..., 1] - FRONT) - .115 + .055], -1); return np.linalg.norm(np.maximum(k, 0), axis=-1) + np.minimum(k.max(-1), 0) - .055
    f.box = (np.array((-2.3, FRONT - .13, -1.9)), np.array((2.3, FRONT + .1, 1.5))); return f
def build(n=None):
    """All of it as objects round the middle of the bubble; n is which words, or none."""
    words = None if n is None else writing(n); hole = rod([at(229, 356, -1), at(229, 356, 1)], [.17, .17])
    steel = clay('#8b9096', .5, .4); p = steel.node_tree.nodes['Principled BSDF']; p.inputs['Metallic'].default_value, p.inputs['Roughness'].default_value = .55, .36
    hook = arc([at(246, 118), at(262, 185, .2), at(277, 250, .55), at(272, 312, .74), at(251, 350, .5), at(230, 357, 0), at(204, 349, -.5), at(180, 318, -.66), at(168, 270, -.62), at(171, 212, -.5)], 40)
    green = clay('#1f6a45', .8, .3); pieces = [
        shape(cut(bubble(words), hole, k=.16), clay('#d93f38', .8, 1.3), .02 if words else .035, .075, .8, 7),
        shape(melt(.05, rod(hook, np.r_[np.full(30, .105), np.linspace(.105, .025, 10)]), rod([at(171, 262, -.6), at(191, 286, -.64)], [.07, .02]), rod([(*(np.array(at(243, 97)) + (.235 * cos(a), 0, .235 * sin(a))),) for a in np.linspace(0, 2 * pi, 30)], .085)), steel, .022, .004, .3, 2),
        shape(melt(.02, *[rod([at(243 + 13 * cos(a), 69 + 5 * k + 2 * sin(a), -.12 * sin(a)) for a in np.linspace(0, 2 * pi, 20)], .055) for k in (0, 1.6)], rod(arc([at(243, 78, .05), at(242, 60, 0), at(241, 38), at(241, 20), at(240, -2)], 12), .042), rod(arc([at(243, 68, -.1), at(250, 52, -.1), at(257, 41, -.08)], 6), .045), rod(arc([at(236, 74, -.1), at(233, 90, -.16), at(243, 98, -.12)], 6), .05)), green, .014, .003, .15, 3)]
    if words: pieces.append(shape(strips(words), clay('#fff0d8', .55, .35), .0125, .012, .16, 4 + n))
    things = [bpy.data.objects.new('scam', me) for me in pieces]; [bpy.context.scene.collection.objects.link(o) for o in things]; return things
