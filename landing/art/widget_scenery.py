"""Draws what the home screen widgets of the Android app show: skies and hills from the artwork of this page, the people
from the app's own screens, and the flowers and the watering can of the garden.

    python widget_scenery.py ../../android/app/src/main/res/drawable-nodpi      (from landing/art; needs pillow and numpy)
"""
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

IMG = "../img"
out = sys.argv[1]
app = lambda name: Image.open(f"{out}/{name}.webp").convert("RGBA")
page = lambda name: Image.open(f"{IMG}/{name}.webp").convert("RGBA")
rgb = lambda c: np.array([int(c[i:i + 2], 16) for i in (1, 3, 5)], float)
noise = np.random.default_rng(7)


def save(name, picture, quality=86):
    picture.save(f"{out}/art_{name}.webp", quality=quality, method=6)
    print(name, picture.size)


def tall(picture, height):
    picture = picture.crop(picture.getchannel("A").point(lambda a: 255 * (a > 3)).getbbox())
    return picture.resize((round(picture.width * height / picture.height), height), Image.LANCZOS)


def slope(w, h, stops, tilt=.35):
    """Colours that run from the top left to the bottom right."""
    x, y = np.meshgrid(np.linspace(0, 1, w), np.linspace(0, 1, h))
    t = x * (1 - tilt) + y * tilt
    at, colours = [s for s, _ in stops], np.array([rgb(c) for _, c in stops])
    a = np.stack([np.interp(t, at, colours[:, i]) for i in range(3)], -1)
    return Image.fromarray((a + noise.uniform(-1, 1, a.shape)).clip(0, 255).astype("uint8")).convert("RGBA")


def paste(on, what, x, y, width, alpha=1.0):
    what = what.resize((width, round(what.height * width / what.width)), Image.LANCZOS)
    what.putalpha(what.getchannel("A").point(lambda a: round(a * alpha)))
    on.alpha_composite(what, (x, y))


def ground(base, light, dark, blade):
    """The hill in front: rolling, speckled like the page's own hills, with some grass along its edge."""
    w, h, k = 1200, 190, 2
    x = np.arange(w * k) / (w * k)
    edge = (34 + 13 * np.sin(x * 5.2 + .6) + 5 * np.sin(x * 13)) * k
    y = np.arange(h * k)[:, None]
    deep = (y - edge) / (h * k)
    grain = noise.random((h * k // 3 + 1, w * k // 3 + 1)).repeat(3, 0).repeat(3, 1)[:h * k, :w * k]
    a = np.broadcast_to(rgb(base), (h * k, w * k, 3)).copy()
    a[grain < .34 * np.clip(1 - deep / .32, 0, 1)] = rgb(light)
    a[grain > 1 - .22 * np.clip(deep / .5, 0, 1)] = rgb(dark)
    hill = Image.fromarray(np.dstack([a, np.where(deep > 0, 255, 0)]).astype("uint8"), "RGBA")
    grass = Image.new("RGBA", hill.size)
    d = ImageDraw.Draw(grass)
    for at in noise.uniform(0, w * k, 46):
        foot = edge[int(at)] + 5 * k
        for lean in (-6, -2, 3, 7):
            top = noise.uniform(9, 19) * k
            d.polygon([(at + lean * k * .5 - 2.2 * k, foot), (at + lean * k * .5 + 2.2 * k, foot), (at + lean * k * 1.3, foot - top)], fill=blade)
    grass.alpha_composite(hill)
    return grass.resize((w, h), Image.LANCZOS)


# Skies. Quiet on the left, where the words are.
day = slope(1200, 800, [(0, "#e4f9d6"), (.42, "#c9f3dc"), (1, "#74d8dc")])
paste(day, page("cloud-a"), 700, 165, 270, .95)
paste(day, page("cloud-b"), 1035, 255, 170, .85)
save("widget_sky_day", day.convert("RGB"))
night = slope(1200, 800, [(0, "#0c1b41"), (.5, "#0f2654"), (1, "#17496b")], .6)
aurora = page("night-sky").convert("RGB").resize((1200, 650), Image.LANCZOS)
fade = np.clip((np.linspace(0, 1, 1200) - .3) / .4, 0, 1)[None, :] * np.clip((1 - np.linspace(0, 1, 650)) / .45, 0, 1)[:, None]
night.paste(aurora, (0, 0), Image.fromarray((fade * 255).astype("uint8")))
paste(night, page("moon"), 1035, 180, 74)
save("widget_sky_night", night.convert("RGB"))

# The hills far away: a part of the page's, without its flat lower half.
far = page("day-far").crop((700, 60, 2140, 420)).resize((1200, 300), Image.LANCZOS)
save("widget_hills_day", far)
save("widget_hills_night", page("night-far").crop((800, 20, 2240, 380)).resize((1200, 300), Image.LANCZOS))
save("widget_ground_day", ground("#1f7a3a", "#3f9f49", "#175f2e", "#17602d"))
save("widget_ground_night", ground("#0f3f2d", "#1c5a3c", "#0a2f23", "#0b3425"))

# People from the app's screens, cut off straight, so that they can stand behind the lower edge of a widget.
for name, person in {"gran": "gran", "check": "spot"}.items():
    p = app(f"art_{person}")
    save(f"widget_{name}", p.crop((0, 0, p.width, round(p.height * .93))), 90)


# The garden, flat and speckled like the app's small pictures.
K = 4


class Sheet:
    """A drawing on a grid of [w] x [h], [k] times as large while it is made."""

    def __init__(self, w, h):
        self.size, self.image = (w * K, h * K), Image.new("RGBA", (w * K, h * K))
        self.grain = Image.fromarray((noise.random((h * K // 7 + 1, w * K // 7 + 1)) * 255).astype("uint8")).resize(self.size, Image.BICUBIC)

    def add(self, draw, colour, shade=None, frm=.35, to=1.0, side=(1, 1)):
        """[draw] paints a white shape. The speckles in [shade] get denser towards [side], from [frm] to [to] of the shape."""
        mask = Image.new("L", self.size)
        draw(ImageDraw.Draw(mask))
        self.image.paste(Image.new("RGBA", self.size, colour), (0, 0), mask)
        if shade:
            l, t, r, b = mask.getbbox()
            x, y = np.meshgrid((np.arange(self.size[0]) - l) / (r - l), (np.arange(self.size[1]) - t) / (b - t))
            along = (x * side[0] + y * side[1]) / sum(side)
            dense = np.clip((along - frm) / (to - frm), 0, 1) * .62
            spots = (np.asarray(self.grain) / 255 < dense) * np.asarray(mask)
            self.image.paste(Image.new("RGBA", self.size, shade), (0, 0), Image.fromarray(spots.astype("uint8")))

    def done(self, name, height):
        save(name, tall(self.image, height), 92)


def petals(count, reach, long, broad, turn=0.0):
    """Ovals around the middle of a 100 x 100 sheet."""
    def draw(d):
        for i in range(count):
            a = 2 * np.pi * i / count + turn
            t = np.linspace(0, 2 * np.pi, 60)
            u, v = reach + long * np.cos(t), broad * np.sin(t)
            d.polygon(list(zip((50 + u * np.cos(a) - v * np.sin(a)) * K, (50 + u * np.sin(a) + v * np.cos(a)) * K)), fill=255)
    return draw


oval = lambda l, t, r, b: lambda d: d.ellipse([v * K for v in (l, t, r, b)], fill=255)
for name, count, reach, long, broad, petal, shade, middle, dark in (
    ("daisy", 9, 27, 19, 9, "#fff8e4", "#e8d9b0", "#ffb01f", "#e58a0c"),
    ("coral", 6, 24, 20, 14, "#ff6a4d", "#e24a32", "#ffc33d", "#f09a17"),
    ("gold", 8, 26, 20, 11, "#ffc02e", "#f0920f", "#17452c", "#0e3020"),
):
    f = Sheet(100, 100)
    f.add(petals(count, reach, long, broad, .2), petal, shade)
    f.add(oval(36, 36, 64, 64), middle, dark)
    f.done(f"flower_{name}", 150)


def line(points, width):
    def draw(d):
        d.line([(x * K, y * K) for x, y in points], fill=255, width=round(width * K), joint="curve")
        for x, y in (points[0], points[-1]):
            d.ellipse([(x - width / 2) * K, (y - width / 2) * K, (x + width / 2) * K, (y + width / 2) * K], fill=255)
    return draw


def arc(cx, cy, rx, ry, a, b, n=50):
    t = np.radians(np.linspace(a, b, n))
    return list(zip(cx + rx * np.cos(t), cy + ry * np.sin(t)))


shape = lambda *p: lambda d: d.polygon([(x * K, y * K) for x, y in p], fill=255)
CORAL, DEEP = "#ff6a4d", "#dd4530"
can = Sheet(250, 170)
can.add(line(arc(150, 52, 38, 34, 180, 360), 9), "#ffc02e", "#f0920f")                                     # the bow on top
can.add(line(arc(188, 100, 38, 34, -88, 88), 10), "#ffc02e", "#f0920f")                             # the handle at the back
can.add(shape((108, 104), (108, 134), (44, 66), (52, 56)), CORAL, DEEP, side=(0, 1))         # the spout
can.add(shape((56, 40), (28, 70), (38, 80), (68, 52)), "#ffc02e", "#f0920f", side=(1, 1))    # its rose
can.add(lambda d: d.polygon([(x * K, y * K) for x, y in [(104, 60), (196, 60), (206, 146)] + arc(150, 146, 56, 11, 0, 180) + [(94, 146)]], fill=255), CORAL, DEEP, side=(1, .4))
can.add(oval(104, 50, 196, 70), DEEP)
can.add(shape((99.5, 100), (200.5, 100), (202.5, 116), (97.5, 116)), "#fff3d6", "#ecd6a0", side=(1, .2))
can.done("watering_can", 380)
