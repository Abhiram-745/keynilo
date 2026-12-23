"""Scene builder: layers of fills and strokes, written as VectorDrawable and SVG."""
import os
import re
import numpy as np
import cv2
from trace import *
from trace import _n, _p, _d

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.join(HERE, '..', '..')
SRC = os.path.join(REPO, 'design-pack', 'illustrations')
RES = os.path.join(REPO, 'android', 'app', 'src', 'main', 'res', 'drawable')
NIGHT = RES + '-night'

# One palette for every scene, so a person looks the same wherever they appear.
C = dict(
    green='#9FE870', forest='#163300', white='#FFFFFF', mid='#1F4A1C', fold='#143A10', jumper='#255228', jfold='#183C1A', yellow='#FFE15C',
    mint='#DDF1D0', pale='#F2F5EE', cloth='#ECEFE4', clothshade='#D3D8CA', keys='#FFFFFF',
    skin='#C47A4A', skinshade='#8E4F2B', skinline='#7A4122', gskin='#B56C41', gshade='#82472A', gline='#6B381D',
    hair='#2D1D16', hairdeep='#1B100B', grey='#BDBBBC', greyshade='#98979A', ink='#163300',
)

SHIELD = ('M60 5C62.8 5 65.3 6 67.4 7.9C76.4 16 88.3 21.2 101.4 22.6C108.3 23.3 113 28.2 113 35V54C113 87.5 94.6 112.6 '
          '66.6 125.4C62.4 127.3 57.6 127.3 53.4 125.4C25.4 112.6 7 87.5 7 54V35C7 28.2 11.7 23.3 18.6 22.6'
          'C31.7 21.2 43.6 16 52.6 7.9C54.7 6 57.2 5 60 5Z')


def xf(d, s=1, tx=0, ty=0, rot=0, M=None):
    """Transforms path data made of M L C V H Z."""
    if M is None:
        a = np.radians(rot)
        M = np.array([[np.cos(a), -np.sin(a)], [np.sin(a), np.cos(a)]]) * s
    out, cur = '', (0, 0)
    for c, args in re.findall(r'([MLCVHZ])([^MLCVHZ]*)', d):
        v = [float(x) for x in re.findall(r'-?\d*\.?\d+', args)]
        if c == 'V':
            c, v = 'L', [cur[0], v[0]]
        if c == 'H':
            c, v = 'L', [v[0], cur[1]]
        q = [(v[i], v[i + 1]) for i in range(0, len(v), 2)]
        if q:
            cur = q[-1]
        out += c + ' '.join(_p(M @ np.array(p) + (tx, ty)) for p in q)
    return out


def tight(d):
    """The same path with relative steps. Android reads each path again for every size, and this makes it a third shorter."""
    out, cur, start, last = '', np.zeros(2), np.zeros(2), ''
    for c, args in re.findall(r'([MLCVHZ])([^MLCVHZ]*)', d):
        v = [float(x) for x in re.findall(r'-?\d*\.?\d+', args)]
        if c == 'Z':
            out, cur, last = out + 'z', start, 'z'
            continue
        if c in 'VH':
            c, v = 'L', [cur[0], v[0]] if c == 'V' else [v[0], cur[1]]
        n = 6 if c == 'C' else 2
        for i in range(0, len(v), n):
            q = np.round(np.array(v[i:i + n]).reshape(-1, 2), 1)
            if c == 'M' and i == 0:
                out, start, last = out + 'M' + ' '.join(_n(x) for x in q[0]), q[0], 'M'
            else:
                k = 'l' if c == 'M' else c.lower()
                t = ''
                for x in np.round((q - cur).ravel(), 1):
                    x = _n(x).replace('0.', '.', 1) if abs(x) < 1 and x else _n(x)
                    t += x if not t or x[0] == '-' else ' ' + x
                out += t if k == last and t[0] == '-' else (' ' if k == last else k) + t
                last = k
            cur = q[-1]
    return out


# On a dark page the dark hair and clothes would sink in, so those are lifted. The rest stays as it is.
LIFT = {'#2D1D16': '#5A3D2E', '#1B100B': '#3A261C', '#1F4A1C': '#33752E', '#143A10': '#265C21', '#255228': '#3A7A3E', '#183C1A': '#275A2A'}


def night(xml, name):
    for a, b in LIFT.items():
        xml = xml.replace(a, b)
    if name == 'ill_turnon_hand':  # keep the sleeve visible against the dark page
        xml = xml.replace('fillColor="#163300"', 'fillColor="#33752E"')
    return xml


class Plane:
    """A tilted phone: draw in its own flat coordinates, get artwork coordinates back."""

    def __init__(self, tl, tr, bl):
        tl, tr, bl = map(lambda q: np.array(q, 'f8'), (tl, tr, bl))
        self.o, self.w, self.h = tl, np.hypot(*(tr - tl)), np.hypot(*(bl - tl))
        self.M = np.array([(tr - tl) / self.w, (bl - tl) / self.h]).T

    def __call__(self, d):
        return xf(d, 1, self.o[0], self.o[1], M=self.M)


class Scene:
    def __init__(self, name, crop, dp_width):
        """crop: the part of the source artwork that is shown (x0, y0, x1, y1)."""
        self.name, self.crop = name, crop
        self.k = dp_width / (crop[2] - crop[0])
        self.layers = {}
        self.cur = None

    def layer(self, n):
        self.cur = self.layers.setdefault(n, [])
        return self

    def fill(self, d, color):
        self.cur.append(('f', d, C.get(color, color)))
        return self

    def line(self, pts, w, color, closed=False):
        d = pts if isinstance(pts, str) else _d(spline(pts, closed), closed, ID)
        self.cur.append(('s', d, C.get(color, color), w))
        return self

    def write(self):
        x0, y0, x1, y1 = self.crop
        W, H = x1 - x0, y1 - y0
        w, h = W * self.k, H * self.k
        # Its own size stays under 200 dp, which Android asks for. How large it is on the page is up to Scenes.kt.
        own = 200 / max(w, h)
        size = 'android:width="%sdp" android:height="%sdp" android:viewportWidth="%s" android:viewportHeight="%s"' % (
            _n(w * own), _n(h * own), _n(W), _n(H))
        os.makedirs(RES, exist_ok=True)
        os.makedirs(NIGHT, exist_ok=True)
        os.makedirs(os.path.join(HERE, 'svg'), exist_ok=True)
        svgs = []
        for n, ops in self.layers.items():
            v = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated by tools/illustrations/scenes.py. Edit there. -->\n'
            v += '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    %s>\n' % size
            g = ''
            for o in ops:
                d = xf(o[1], 1, -x0, -y0)
                if o[0] == 'f':
                    v += '    <path android:fillColor="%s" android:pathData="%s" />\n' % (o[2], tight(d))
                    g += '<path fill="%s" d="%s"/>' % (o[2], d)
                else:
                    v += ('    <path android:strokeColor="%s" android:strokeWidth="%s" android:strokeLineCap="round" '
                          'android:strokeLineJoin="round" android:pathData="%s" />\n') % (o[2], _n(o[3]), tight(d))
                    g += '<path fill="none" stroke="%s" stroke-width="%s" stroke-linecap="round" stroke-linejoin="round" d="%s"/>' % (
                        o[2], _n(o[3]), d)
            v += '</vector>\n'
            fn = 'ill_' + self.name + ('_' + n if n else '')
            # The original SVGs stay available for the design pack. For Android, only
            # export the layers still used alongside the painted character artwork.
            if fn.startswith('ill_turnon_') or fn == 'ill_help_heart':
                open(os.path.join(RES, fn + '.xml'), 'w').write(v)
                dark = night(v, fn)
                if dark != v:
                    open(os.path.join(NIGHT, fn + '.xml'), 'w').write(dark)
            svgs.append('<g id="%s">%s</g>' % (n or self.name, g))
        open(os.path.join(HERE, 'svg', self.name + '.svg'), 'w').write(
            '<svg xmlns="http://www.w3.org/2000/svg" width="%s" height="%s" viewBox="0 0 %s %s">%s</svg>' % (
                _n(w), _n(h), _n(W), _n(H), '\n'.join(svgs)))
        print(self.name, 'size %.1f x %.1f dp' % (w, h), {k: len(v) for k, v in self.layers.items()})


class Traced(Art):
    """An Art whose drawn lines have been wiped, ready to be cut into plain colour shapes."""

    def __init__(self, src, palette, wipe=(), core=2):
        self.wipes = wipe
        super().__init__(os.path.join(SRC, src + '.png'), palette, (), core)
        # wipe: strokes ('s', pts, width) and ellipses ('e', cx, cy, rx, ry) and rects ('r', x0, y0, x1, y1, key)
        m = np.zeros((self.h, self.w), 'u1')
        force = []
        for w in wipe:
            if w[0] == 's':
                q = np.concatenate([np.array([_bz(c, t) for t in np.linspace(0, 1, 24)]) for c in spline(w[1])])
                cv2.polylines(m, [np.int32(q * S)], False, 1, int(w[2] * S))
            elif w[0] == 'e':
                cv2.ellipse(m, (int(w[1] * S), int(w[2] * S)), (int(w[3] * S), int(w[4] * S)), 0, 0, 360, 1, -1)
            elif w[0] == 'p':   # force a polygon to one colour
                force.append(w)
            else:
                force.append(w)
        for w in force:
            if w[0] == 'p':
                r = self.region(w[1])
                self.idx[r & (self.idx > 0) if w[2] else r] = self.keys.index(w[2]) + 1 if w[2] else 0
                m[r] = 0
                continue
            _, x0, y0, x1, y1, key = w
            self.idx[int(y0 * S):int(y1 * S), int(x0 * S):int(x1 * S)] = self.keys.index(key) + 1 if key else 0
        solid = self.idx > 0
        j = nd.distance_transform_edt(m.astype(bool) | ~solid, return_distances=False, return_indices=True)
        self.idx = np.where(solid, self.idx[tuple(j)], 0)
        self.flat = self.idx

    def shape(self, key, under=(), region=None, err=.8, r=4, corner=50, minarea=80, soft=1.6, holes=True, full=()):
        """Outline of one colour. It runs r pixels beneath every colour named in `under`."""
        m = self.mask(key, region=region)
        if full:
            m = m | self.mask(list(full), region=region)
        if under == '*':
            under = [k for k in self.keys if k not in ([key] if isinstance(key, str) else key)]
        if under:
            m = grow(m, self.mask(list(under)), r)
        return outline(m, err, soft=soft, corner=corner, minarea=minarea, holes=holes)


def _bz(c, t):
    return (1 - t) ** 3 * c[0] + 3 * (1 - t) ** 2 * t * c[1] + 3 * (1 - t) * t * t * c[2] + t ** 3 * c[3]


class Marks:
    """Lines and eyes, used twice: to wipe the traced art and to draw the clean version."""

    def __init__(self):
        self.items = []

    def s(self, pts, w, color, extra=9, wipe=True, group='line'):
        self.items.append(('s', pts, w, color, extra, wipe, group))
        return self

    def e(self, cx, cy, rx, ry, rot, color, extra=6, group='line'):
        self.items.append(('e', cx, cy, rx, ry, rot, color, extra, group))
        return self

    def wipes(self):
        out = []
        for i in self.items:
            if i[0] == 's' and i[5]:
                out.append(('s', i[1], i[2] + i[4]))
            if i[0] == 'e':
                out.append(('e', i[1], i[2], i[3] + i[7], i[4] + i[7]))
        return out

    def draw(self, sc, group='line', only=None):
        for i in self.items:
            if i[-1] != group:
                continue
            if i[0] == 's':
                sc.line(i[1], i[2], i[3])
            else:
                sc.fill(oval(*i[1:6]), i[6])


def sparks(sc, cx, cy, r0, r1, angles, w, color='yellow'):
    for a in angles:
        a = np.radians(a)
        u = np.array([np.sin(a), -np.cos(a)])
        sc.line('M%sL%s' % (_p((cx, cy) + u * r0), _p((cx, cy) + u * r1)), w, color)


def shield(sc, cx, cy, height, color='green', tick=True, tcolor='forest', tw=11):
    """cx, cy: centre of the silhouette. height: tip to tip."""
    s = height / 122
    sc.fill(xf(SHIELD, s, cx - 60 * s, cy - 66 * s), color)
    if tick:
        sc.line(xf('M38.5 64L53 78.5L81.5 50', s, cx - 60 * s, cy - 66 * s), tw * s, tcolor)


def bubble(x, y, w, h, r, tail, base=26):
    """Rounded speech bubble. tail = (tip x, tip y, side) with side 'l' or 'r'."""
    tx, ty, side = tail
    b = y + h
    k = .5522847 * r
    x2 = x + w
    if side == 'l':     # straight edge on the left, slope on the right
        t = 'L%s C%s %s %s L%s' % (_p((tx + base + 14, b)), _p((tx + base + 6, b)), _p((tx + base, b + 3)), _p((tx + base - 5, b + 8)), _p((tx + 6.5, ty - 2)))
        t += 'C%s %s %s' % (_p((tx + 3.5, ty + 1)), _p((tx, ty - .5)), _p((tx, ty - 5)))
        t += 'L%s' % _p((tx, b))
    else:
        t = 'L%s L%s' % (_p((tx, b)), _p((tx, ty - 5)))
        t += 'C%s %s %s' % (_p((tx, ty - .5)), _p((tx - 3.5, ty + 1)), _p((tx - 6.5, ty - 2)))
        t += 'L%s C%s %s %s' % (_p((tx - base + 5, b + 8)), _p((tx - base, b + 3)), _p((tx - base - 6, b)), _p((tx - base - 14, b)))
    q = 'M%s L%s' % (_p((x + r, y)), _p((x2 - r, y)))
    q += 'C%s %s %s' % (_p((x2 - r + k, y)), _p((x2, y + r - k)), _p((x2, y + r)))
    q += 'L%s C%s %s %s' % (_p((x2, b - r)), _p((x2, b - r + k)), _p((x2 - r + k, b)), _p((x2 - r, b)))
    q += t
    q += 'L%s C%s %s %s' % (_p((x + r, b)), _p((x + r - k, b)), _p((x, b - r + k)), _p((x, b - r)))
    q += 'L%s C%s %s %s Z' % (_p((x, y + r)), _p((x, y + r - k)), _p((x + r - k, y)), _p((x + r, y)))
    return q
