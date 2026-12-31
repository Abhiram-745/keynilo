"""The lock on the card "Never shared": messages hop in through the keyhole, it gulps, the arch swings round and snaps shut and the lid falls over the keyhole.
   python lock.py folder/ lock all|0,10 [width] [samples]"""
from films import *

def shaken(seconds, hertz, damp, *kicks):
    """A spring that is hit at some moments."""
    n = 480; w = 2 * pi * hertz; trace = []; x = v = 0.
    for lap in range(2):
        trace = []
        for i in range(round(seconds * n)):
            t = i / n
            for at, much in kicks:
                if abs(t - at) < .5 / n: v += much * w
            trace.append(x); v += (-w * w * x - 2 * damp * w * v) / n; x += v / n
    return lambda t: float(np.interp(t % seconds * n, np.arange(len(trace)), trace))

def lock():
    camera(24, 24 / 2.18, (0, 0, 3.95), 10, 40); T = 6.4
    front = lambda x, y: .12 * np.sin(x * .7 + y * .4) + .08 * np.cos(x * .6 - y * .7) - (1.75 + .17 * np.maximum(0, y - 3)) / (1 + np.exp(np.clip((x + .3) * .85, -30, 30)))
    top = land('lilac', front, [(10.5, 16, 3.6, 9), (3.4, 12, 1.9, 5), (11.4, 8, 2.1, 4.8)], [(9.9, 8, .62), (10.8, 8.2, .44), (11.7, 7.8, .7), (3.2, 12, .5), (4.0, 12.2, .38), (8.0, 15, .5), (8.8, 15.2, .36)],
               [(.2, -1.9, .26), (.95, -2.3, .17), (9.9, -2.9, .26), (10.6, -2.5, .17), (8.9, 1.6, .2), (-3.4, -3.6, .22), (-9.2, -3.4, .24), (-8.4, -3.8, .16)])
    X, Y = 4.7, .6; Z = top(X, Y - .5) - .12; base = move(X, Y, Z) @ spin(-17, 'Z') @ Matrix.Scale(.97, 4)
    enter = (1.05, 1.85, 2.65); SWING, SNAP, OPEN = 3.05, 3.62, 5.45
    # the body: a thick pillow with a rim, a plate and a real hole
    yellow, amber, lime, cream = clay('#ffc62b', .8, 1.3), clay('#ff9d2e', .7, 1), clay('#7fd13b', .7, 1), clay('#fff2dc', .6, .9)
    hole = Point(0, .42).buffer(1.02).union(Polygon([(-.5, .1), (.5, .1), (.74, -1.2), (-.74, -1.2)]).buffer(.08)); outline = box(-3.25, -2.25, 3.25, 2.25).buffer(-1.0).buffer(1.0, 24)
    body = [(board(outline.difference(hole), 2.5, .33, yellow, .035), UP), (board(outline.buffer(.16).difference(outline.buffer(-.34)), .62, .24, amber, .02), move(0, -.62, 0) @ UP), (board(outline.buffer(.16).difference(outline.buffer(-.34)), .62, .24, amber, .02), move(0, .62, 0) @ UP),
            (board(hole.buffer(.36).difference(hole.buffer(.02)), .34, .13, cream, .012), move(0, -1.27, 0) @ UP), (board(box(-2.2, -2, 2.2, 2), .2, .05, clay('#24104f', 0), .001), move(0, .85, 0) @ UP)]
    body = [(d, move(0, 0, 2.25) @ m) for d, m in body]
    for x in (-1.75, 1.75): body.append((lathe([(0, -.2), (.86, -.18), (.88, .06), (.72, .16), (.62, .1), (0, .1)], amber), move(x, 0, 4.5)))
    R = 1.75; arch = dough(plate(LineString([(-R, -1.6), *[(R * cos(a), 1.15 + R * sin(a)) for a in np.linspace(pi, 0, 60)], (R, -.3)]).buffer(.52), 1.04, .5, lime), .03, .7, .05)
    lid = [(board(Point(0, 0).buffer(1.6, 40), .3, .14, lime, .015), move(0, -1.98, 0)), (logo(1.75, .24, M['green']), move(0, -1.98, .22)), (board(LineString([(0, 0), (0, -.8)]).buffer(.17), .22, .1, lime, .01), Matrix.Identity(4)), (blob(M['yellow']), move(0, 0, .14) @ Matrix.Scale(.24, 4))]
    star = board(Polygon([((.85 if i % 2 == 0 else .3) * cos(i * pi / 4 + pi / 2), (.85 if i % 2 == 0 else .3) * sin(i * pi / 4 + pi / 2)) for i in range(8)]).buffer(-.05).buffer(.1, 8), .3, .12, 'cream', .012)
    swell = shaken(T, 3.4, .22, *[(t, .075) for t in enter], (SNAP, -.13), (OPEN, .05)); rock = shaken(T, 2.3, .2, *[(t + .01, .075) for t in enter], (SNAP, -.05), (SWING + .28, .045)); lift = shaken(T, 6, .25, (SNAP, -.07))
    n = 480; flap = []; a, v = 96., 0.                                          # the lid: held open, then it falls like a pendulum
    for k in range(round(T * n)):
        t = k / n
        if t < SNAP + .06: a, v = 96. + 1.5 * rock(t) * 10, 0
        elif t < OPEN + .05: v += (-46 * 57.3 * sin(radians(a)) - 3.4 * v) / n; a += v / n
        else: held = held_ if (held_ := locals().get('held')) is not None else a; a = held + (96 - held) * ease((t - OPEN - .05) / .45)
        flap.append(a)
    def message_at(t, k):
        """Two hops over the grass and a leap into the keyhole."""
        born = enter[k] - 1.35; u = t - born
        if u < 0 or t > enter[k] + .1: return None
        mouth = base @ Vector((0, -.2, 2.5)); spots = [Vector((13.2, -3.0, 0)), Vector((10.4, -3.4, 0)), Vector((7.7, -3.5, 0)), mouth]; long = (.4, .4, .55); high = (1.5, 1.6, 1.9)
        for i in range(3):
            if u <= long[i] or i == 2: break
            u -= long[i]
        f = min(1.12, u / long[i]); p, q = spots[i].copy(), spots[i + 1].copy(); rest = .62
        for s in (p, q):
            if s is not q or i < 2: s.z = top(s.x, s.y) + rest
        at = p.lerp(q, f); at.z += high[i] * 4 * f * (1 - f); near = min(f, 1 - f) if i < 2 else f; squash = 1 - .3 * max(0, 1 - near * 7) + .13 * sin(pi * min(1, f)); slim = 1
        if i == 2: slim = 1 - .30 * ease((f - .62) / .3)
        return at, squash, slim, (-16 + 32 * f) * (1 if i < 2 else .6)
    kinds = (('lime', 'dots'), ('cyan', 'heart'), ('pink', 'lines'))
    def take(i):
        t = i / FPS; new = []; s = swell(t); wide, high = 1 + s * .9, 1 - s * .75 if s < 0 else 1 - s * .35
        if s < 0: wide, high = 1 - s * .55, 1 + s
        at = base @ spin(-57 * rock(t), 'X') @ Matrix.Diagonal((wide, 1 + max(0, s) * 1.6, high, 1)); new += many(body, at)
        open_ = 1 - ease((t - SWING) / .42) if t < OPEN else ease((t - OPEN - .08) / .5); up = 1.15 * (1 - np.clip((t - SNAP + .13) / .13, 0, 1) ** 2) if t < OPEN else 1.15 * (ease((t - OPEN) / .2) + .12 * sin(pi * min(1, max(0, (t - OPEN - .16) / .2))))
        breathe = .05 * sin(2 * pi * t * 5 / T) * (up / 1.15); new.append(add(arch, at @ move(-R, 0, 4.55 + up + lift(t) + breathe) @ spin(-58 * open_, 'Z') @ move(R, 0, 0) @ UP))
        new += many(lid, at @ move(0, -1.52, 4.42) @ UP @ spin(-flap[min(len(flap) - 1, round(t * n))], 'Z'))
        for k, (colour, kind) in enumerate(kinds):
            got = message_at(t, k)
            if got: p, squash, slim, tilt = got; new += message(colour, kind, move(*p) @ spin(-12, 'Z') @ spin(tilt, 'Y') @ Matrix.Diagonal((slim / squash ** .5, 1, squash * slim ** .5, 1)), .8)
        for k, (dx, dz, size) in enumerate(((-3.0, 7.6, .62), (2.9, 8.0, .75), (3.9, 6.3, .5), (-3.9, 6.0, .42))):
            u = (t - SNAP - .05 - .05 * k) / .95
            if 0 < u < 1: s_ = size * ease(u / .25) * (1 - ease((u - .55) / .45)); new += many([(star, UP)], base @ move(dx * (.72 + .33 * ease(u * 2)), -.6, 4.6 + (dz - 4.6) * (.6 + .45 * ease(u * 2))) @ spin(70 * u, 'Y') @ Matrix.Scale(max(.02, s_), 4))
        return new
    return take, round(T * FPS)

def hills():
    "The hills with the shadow of the lock on them, but without the lock: the place for Jyoti's drawn padlock (art/padlock.py)."
    take, _ = lock()
    def bare(i):
        new = take(4)
        for o in new: o.visible_camera = False
        return new
    return bare, 1

if __name__ == '__main__': shoot({'lock': lock, 'hills': hills})
