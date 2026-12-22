"""Turns flat artwork into a few clean Bezier shapes.

labels()   snaps a raster to a small palette and removes anti-alias slivers
outline()  fits smooth cubic curves (Schneider) to a region, keeping real corners
stroke()   replaces a thin drawn line by one constant-width centre line
"""
import cv2
import numpy as np
from scipy import ndimage as nd
from skimage.measure import find_contours
from skimage.morphology import skeletonize

S = 2  # work at twice the source resolution


def rgb(h):
    return [int(h[i:i + 2], 16) for i in (1, 3, 5)]


def lab_of(h):
    return cv2.cvtColor(np.uint8([[rgb(h)]]), cv2.COLOR_RGB2LAB)[0, 0].astype('f4')


class Art:
    def __init__(self, path, palette, lines=(), core=2):
        """palette: list of (source hex, key, optional region (x0,y0,x1,y1))."""
        im = cv2.imread(path, -1)
        a = cv2.GaussianBlur(im[..., 3].astype('f4'), (0, 0), 1.0)
        g = cv2.bilateralFilter(im[..., :3], 7, 22, 3)
        g = cv2.resize(g, None, fx=S, fy=S, interpolation=cv2.INTER_CUBIC)
        a = cv2.resize(a, None, fx=S, fy=S, interpolation=cv2.INTER_CUBIC)
        lab = cv2.cvtColor(g, cv2.COLOR_BGR2LAB).astype('f4')
        h, w = a.shape
        self.keys = [k for k in dict.fromkeys(p[1] for p in palette)]
        best = np.full((h, w), 1e9, 'f4')
        idx = np.zeros((h, w), 'i2')
        for hx, key, *reg in palette:
            d = lab - lab_of(hx)
            d = (d[..., 0] * .8) ** 2 + d[..., 1] ** 2 + d[..., 2] ** 2
            if reg:
                x0, y0, x1, y1 = [int(v * S) for v in reg[0]]
                m = np.ones((h, w), bool)
                m[y0:y1, x0:x1] = False
                d[m] = 1e9
            u = d < best
            best[u] = d[u]
            idx[u] = self.keys.index(key) + 1
        idx[a < 128] = 0
        self.raw = idx.copy()
        # keep only the solid heart of every colour, then let hearts grow until they meet
        k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * core + 1,) * 2)
        heart = np.zeros_like(idx)
        for i in range(len(self.keys) + 1):
            m = cv2.morphologyEx((idx == i).astype('u1'), cv2.MORPH_OPEN, k)
            n, l, st, _ = cv2.connectedComponentsWithStats(m)
            for j in range(1, n):
                if st[j, 4] < 60 * S * S:
                    m[l == j] = 0
            heart[m > 0] = i + 1
        self.lines = lines
        j = nd.distance_transform_edt(heart == 0, return_distances=False, return_indices=True)
        self.idx = heart[tuple(j)] - 1
        # second map with the drawn lines painted out
        ln = np.isin(self.idx, [self.keys.index(k) + 1 for k in lines])
        j = nd.distance_transform_edt(ln, return_distances=False, return_indices=True)
        self.flat = self.idx[tuple(j)]
        self.h, self.w = h, w

    def mask(self, keys, flat=True, region=None):
        if isinstance(keys, str):
            keys = [keys]
        m = np.isin(self.flat if flat else self.idx, [self.keys.index(k) + 1 for k in keys])
        if region is not None:
            m = m & self.region(region)
        return m

    def region(self, r):
        m = np.zeros((self.h, self.w), 'u1')
        if len(r) == 4 and not hasattr(r[0], '__len__'):
            x0, y0, x1, y1 = r
            r = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
        cv2.fillPoly(m, [np.int32(np.array(r) * S)], 1)
        return m > 0


def grow(m, into, r=4):
    """Lets a lower colour run a little way under the ones on top of it."""
    k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * r * S + 1,) * 2)
    return m | ((cv2.dilate(m.astype('u1'), k) > 0) & into)


# ---------------------------------------------------------------- curve fitting

def _bez(c, t):
    t = t[:, None]
    return (1 - t) ** 3 * c[0] + 3 * (1 - t) ** 2 * t * c[1] + 3 * (1 - t) * t * t * c[2] + t ** 3 * c[3]


def _unit(v):
    n = np.hypot(*v)
    return v / n if n else v


def _gen(p, u, t1, t2):
    b0, b1, b2, b3 = (1 - u) ** 3, 3 * u * (1 - u) ** 2, 3 * u * u * (1 - u), u ** 3
    A1, A2 = t1 * b1[:, None], t2 * b2[:, None]
    q = p - (p[0] * (b0 + b1)[:, None] + p[-1] * (b2 + b3)[:, None])
    c = np.array([[np.sum(A1 * A1), np.sum(A1 * A2)], [np.sum(A1 * A2), np.sum(A2 * A2)]])
    x = np.array([np.sum(A1 * q), np.sum(A2 * q)])
    L = np.hypot(*(p[-1] - p[0]))
    try:
        a = np.linalg.solve(c, x)
    except np.linalg.LinAlgError:
        a = np.array([L / 3, L / 3])
    if a[0] < 1e-3 * L or a[1] < 1e-3 * L or max(a) > 4 * L + 1:
        a = np.array([L / 3, L / 3])
    return np.array([p[0], p[0] + t1 * a[0], p[-1] + t2 * a[1], p[-1]])


def _reparam(p, c, u):
    d1 = 3 * (c[1:] - c[:-1])
    d2 = 2 * (d1[1:] - d1[:-1])
    t = u[:, None]
    q = _bez(c, u) - p
    q1 = (1 - t) ** 2 * d1[0] + 2 * (1 - t) * t * d1[1] + t * t * d1[2]
    q2 = (1 - t) * d2[0] + t * d2[1]
    den = np.sum(q1 * q1, 1) + np.sum(q * q2, 1)
    s = np.where(np.abs(den) > 1e-9, np.sum(q * q1, 1) / den, 0)
    return np.clip(u - s, 0, 1)


def _tan(p, i, k, two=False):
    a, b = max(0, i - k), min(len(p) - 1, i + k)
    return _unit(p[a] - p[b]) if two else None


def _fit(p, t1, t2, err, out, k=9):
    if len(p) < 3:
        L = np.hypot(*(p[-1] - p[0])) / 3
        out.append(np.array([p[0], p[0] + t1 * L, p[-1] + t2 * L, p[-1]]))
        return
    s = np.r_[0, np.cumsum(np.hypot(*np.diff(p, axis=0).T))]
    u = s / s[-1]
    for _ in range(14):
        c = _gen(p, u, t1, t2)
        d = np.sum((_bez(c, u) - p) ** 2, 1)
        if d.max() < err * err:
            out.append(c)
            return
        u = _reparam(p, c, u)
    i = int(np.clip(d.argmax(), 2, len(p) - 3)) if len(p) > 5 else len(p) // 2
    t = _tan(p, i, k, True)
    _fit(p[:i + 1], t1, t, err, out, k)
    _fit(p[i:], -t, t2, err, out, k)


def fit_open(p, err, k=9):
    out = []
    k0 = min(k, len(p) - 1)
    _fit(p, _unit(p[k0] - p[0]), _unit(p[-1 - k0] - p[-1]), err, out, k)
    return out


def resample(p, step=1.0):
    s = np.r_[0, np.cumsum(np.hypot(*np.diff(p, axis=0).T))]
    n = max(4, int(s[-1] / step))
    t = np.linspace(0, s[-1], n + 1)
    return np.c_[np.interp(t, s, p[:, 0]), np.interp(t, s, p[:, 1])]


def _end_tangent(q, k):
    """Direction in which the curve leaves q[0], allowing for its curvature."""
    k = min(k, len(q) - 1)
    d = q[1:k + 1] - q[0]
    t = np.arange(1, k + 1, dtype='f8')
    if k < 4:
        return _unit(d[-1])
    A = np.c_[t, t * t]
    c, *_ = np.linalg.lstsq(A, d, rcond=None)
    return _unit(c[0])


def _arc(q, err):
    q = q.copy()
    if len(q) > 8:   # light smoothing, ends pinned
        z = nd.gaussian_filter1d(q, 1.6, axis=0, mode='nearest')
        w = np.clip(np.minimum(np.arange(len(q)), np.arange(len(q))[::-1]) / 5, 0, 1)[:, None]
        q = q * (1 - w) + z * w
    out = []
    k = max(3, min(14, len(q) // 3))
    _fit(q, _end_tangent(q, k), _end_tangent(q[::-1], k), err, out, 8)
    return out


def fit_closed(p, err, corner=50, k=7):
    """p: closed contour (first == last), source pixels."""
    p = resample(p)[:-1]
    n = len(p)
    if n < 12:
        return []
    a = p - np.roll(p, k, 0)
    b = np.roll(p, -k, 0) - p
    ang = np.degrees(np.abs(np.arctan2(a[:, 0] * b[:, 1] - a[:, 1] * b[:, 0], np.sum(a * b, 1))))
    cs = [i for i in range(n) if ang[i] > corner and ang[i] == max(ang[(i + j) % n] for j in range(-k, k + 1))]
    keep = []
    for i in cs:
        if not keep or i - keep[-1] > k:
            keep.append(i)
    if len(keep) > 1 and keep[0] + n - keep[-1] <= k:
        keep.pop()
    if not keep:
        # smooth loop: start on an extreme point so handles end up horizontal
        i = int(p[:, 1].argmin())
        q = nd.gaussian_filter1d(np.roll(p, -i, 0), min(2.5, n / 24), axis=0, mode='wrap')
        q = np.r_[q, q[:1]]
        out = []
        m = n // 2
        t0 = _unit(q[k] - q[-1 - k])
        t1 = _tan(q, m, k, True)
        _fit(q[:m + 1], t0, t1, err, out)
        _fit(q[m:], -t1, -t0, err, out)
        return out
    # blurring rounds every corner a little: put the point back where the two sides really meet
    gap = 3
    tip = {}
    for i in keep:
        l = p[np.arange(i - gap, i - gap - 9, -1) % n]
        r = p[np.arange(i + gap, i + gap + 9) % n]
        u, v = -_end_tangent(l, 8), -_end_tangent(r, 8)
        M = np.array([u, -v]).T
        tip[i] = p[i]
        if abs(np.linalg.det(M)) > .3:
            s = np.linalg.solve(M, r[0] - l[0])
            c = l[0] + u * s[0]
            if s[0] > 0 and s[1] > 0 and np.hypot(*(c - p[i])) < 5:
                tip[i] = c
    out = []
    for a, b in zip(keep, keep[1:] + [keep[0] + n]):
        mid = p[np.arange(a + gap, b - gap + 1) % n] if b - a > 2 * gap else p[[(a + b) // 2 % n]]
        out += _arc(resample(np.r_[tip[a][None], mid, tip[b % n][None]]), err)
    return out


def _d(c, closed, tr):
    f = lambda q: '%s %s' % tuple(('%.1f' % v).rstrip('0').rstrip('.') for v in tr(q))
    s = 'M' + f(c[0][0])
    for b in c:
        s += 'C' + ' '.join(f(q) for q in b[1:])
    return s + ('Z' if closed else '')


ID = lambda q: q


def outline(m, err=.8, tr=ID, soft=1.6, minarea=80, corner=50, holes=True):
    """Region mask -> path data in source pixels (then through tr)."""
    f = np.pad(cv2.GaussianBlur(m.astype('f4'), (0, 0), soft * S / 2), 2)
    out = []
    for c in find_contours(f, .5):
        c = (c[:, ::-1] - 2 + .5) / S
        area = .5 * np.sum(c[:-1, 0] * c[1:, 1] - c[1:, 0] * c[:-1, 1])
        if abs(area) < minarea or (not holes and area > 0):
            continue
        b = fit_closed(c, err, corner)
        if b:
            out.append(_d(b, True, tr))
    return ''.join(out)


def parts(m, minarea=25):
    n, l, st, ce = cv2.connectedComponentsWithStats(m.astype('u1'))
    return [(l == i, st[i], ce[i] / S) for i in range(1, n) if st[i, 4] > minarea * S * S]


def centreline(m):
    """Longest path through the skeleton of a thin blob, with end caps put back. Returns points, width."""
    dt = cv2.distanceTransform(m.astype('u1'), cv2.DIST_L2, 5)
    sk = skeletonize(m)
    ys, xs = np.nonzero(sk)
    pt = {(y, x): i for i, (y, x) in enumerate(zip(ys, xs))}

    def far(s):
        prev = {s: None}
        q = [s]
        for u in q:
            for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0), (1, 1), (1, -1), (-1, 1), (-1, -1)):
                v = (u[0] + dy, u[1] + dx)
                if v in pt and v not in prev:
                    prev[v] = u
                    q.append(v)
        return q[-1], prev
    a, _ = far(next(iter(pt)))
    b, prev = far(a)
    path = []
    while b:
        path.append(b)
        b = prev[b]
    p = np.array(path, 'f8')[:, ::-1]
    w = 2 * np.median([dt[int(y), int(x)] for x, y in p])
    return (p + .5) / S, w / S


def stroke(m, err=1.6, tr=ID):
    p, w = centreline(m)
    if len(p) > 12:
        p = np.c_[nd.gaussian_filter1d(p[:, 0], 5, mode='nearest'), nd.gaussian_filter1d(p[:, 1], 5, mode='nearest')]
    p = resample(p)
    return _d(fit_open(p, err, min(12, max(2, len(p) // 4))), False, tr), w


def ellipse(m):
    """Moment fit: centre, radii, angle in degrees (radius b along the angle axis is the long one)."""
    M = cv2.moments(m.astype('u1'), True)
    cx, cy = M['m10'] / M['m00'], M['m01'] / M['m00']
    u, v, w = M['mu20'] / M['m00'], M['mu11'] / M['m00'], M['mu02'] / M['m00']
    e, vec = np.linalg.eigh([[u, v], [v, w]])
    a = np.degrees(np.arctan2(vec[1, 1], vec[0, 1]))
    return (cx + .5) / S, (cy + .5) / S, 2 * e[0] ** .5 / S, 2 * e[1] ** .5 / S, a


# ---------------------------------------------------------------- hand-placed marks

def spline(pts, closed=False, tension=1 / 6):
    """Smooth curve through a few points (centripetal-ish Catmull-Rom), as a list of cubics."""
    p = np.array(pts, 'f8')
    n = len(p)
    if n == 2 and not closed:
        return [np.array([p[0], p[0] + (p[1] - p[0]) / 3, p[1] - (p[1] - p[0]) / 3, p[1]])]
    get = (lambda i: p[i % n]) if closed else (lambda i: p[min(max(i, 0), n - 1)])
    out = []
    # tangents scaled by the neighbouring chord lengths, so uneven spacing never makes a wobble
    T = []
    for i in range(n):
        a, b, c = get(i - 1), p[i], get(i + 1)
        la, lb = np.hypot(*(b - a)), np.hypot(*(c - b))
        if la < 1e-6:
            t = None
        elif lb < 1e-6:
            t = None
        else:
            t = _unit((b - a) / la * lb + (c - b) / lb * la)
        T.append(t)
    if not closed:   # natural ends: mirror the next tangent in the chord
        for i, j in ((0, 1), (n - 1, n - 2)):
            ch = _unit(p[j] - p[i])
            t = T[j] if j > i else -T[j]
            T[i] = _unit(2 * np.dot(t, ch) * ch - t)
            if j < i:
                T[i] = -T[i]
    for i in range(n if closed else n - 1):
        a, b = p[i], p[(i + 1) % n]
        L = np.hypot(*(b - a))
        ta, tb = T[i], T[(i + 1) % n]
        k = L * (1 / 3 + .1 * (1 - np.dot(ta, tb)))
        out.append(np.array([a, a + ta * k, b - tb * k, b]))
    return out


def roundpoly(pts, r):
    """Polygon with rounded corners (r: one radius or one per corner)."""
    p = [np.array(q, 'f8') for q in pts]
    n = len(p)
    rs = r if hasattr(r, '__len__') else [r] * n
    segs = []
    for i in range(n):
        a, b, c = p[i - 1], p[i], p[(i + 1) % n]
        u, v = _unit(a - b), _unit(c - b)
        th = np.arccos(np.clip(np.dot(u, v), -1, 1))
        d = rs[i] / np.tan(th / 2)
        k = 4 / 3 * np.tan((np.pi - th) / 4) * rs[i]
        s, e = b + u * d, b + v * d
        segs.append((s, s - u * k, e - v * k, e))
    d = 'M%s' % _p(segs[0][0])
    for i, (s, c1, c2, e) in enumerate(segs):
        if i:
            d += 'L' + _p(s)
        d += 'C%s %s %s' % (_p(c1), _p(c2), _p(e))
    return d + 'Z'


def _n(v):
    s = ('%.1f' % v).rstrip('0').rstrip('.')
    return '0' if s in ('-0', '') else s


def _p(q):
    return _n(q[0]) + ' ' + _n(q[1])


def rrect(x, y, w, h, r):
    return roundpoly([(x, y), (x + w, y), (x + w, y + h), (x, y + h)], r)


def oval(cx, cy, rx, ry=None, rot=0):
    ry = rx if ry is None else ry
    a = np.radians(rot)
    R = np.array([[np.cos(a), -np.sin(a)], [np.sin(a), np.cos(a)]])
    k = .5522847
    P = np.array([(0, -1), (k, -1), (1, -k), (1, 0), (1, k), (k, 1), (0, 1), (-k, 1), (-1, k), (-1, 0), (-1, -k), (-k, -1), (0, -1)])
    P = P * (rx, ry) @ R.T + (cx, cy)
    return 'M' + _p(P[0]) + ''.join('C' + ' '.join(_p(q) for q in P[i:i + 3]) for i in range(1, 13, 3)) + 'Z'
