/* The messages at the end of every page: real bodies that slide, fall, knock each other and come to rest. The picture behind them is a still from
   art/3d/valley.py; the same model gave the shapes in img/footer/pit.bin (python valley.py pit.bin --bodies). WebGL draws the messages with the
   picture's own camera and sun, behind and in front of the right things, with their shadows. Places are the model's: x right, y away, z up.
   pit(valley, k, bucket) starts it and gives back play(on) and knock(event). It needs WebGL 2; without it the picture stays still. */
async function pit(valley, letter, tin) {
  const canvas = document.createElement('canvas'), gl = window.DecompressionStream && canvas.getContext('webgl2', { alpha: true, premultipliedAlpha: true, antialias: true, powerPreference: 'low-power' })
  if (!gl) return
  const file = await fetch(new URL('pit.bin', letter.src))
  if (!file.ok) return
  const data = await new Response(file.body.pipeThrough(new DecompressionStream('gzip'))).arrayBuffer(), start = 4 + new Uint32Array(data, 0, 1)[0]
  const head = JSON.parse(new TextDecoder().decode(new Uint8Array(data, 4, start - 4)))

  /* ---- Little helpers for vectors ---- */
  const { min, max, abs, hypot, sqrt, sin, cos, exp, floor, random, PI } = Math
  const clamp = (x, a, b) => min(b, max(a, x)), dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], ease = (t) => { t = clamp(t, 0, 1); return t * t * (3 - 2 * t) }
  const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], unit = (a) => { const l = hypot(...a) || 1; return [a[0] / l, a[1] / l, a[2] / l] }
  const turn = ([x, y, z, w], [a, b, c]) => { // a direction, turned
    const i = 2 * (y * c - z * b), j = 2 * (z * a - x * c), k = 2 * (x * b - y * a)
    return [a + w * i + y * k - z * j, b + w * j + z * i - x * k, c + w * k + x * j - y * i]
  }
  const back = ([x, y, z, w], v) => turn([-x, -y, -z, w], v)
  const spin = (q, [a, b, c], much) => { // q, turned a little further
    const [x, y, z, w] = q, h = much / 2
    a *= h; b *= h; c *= h
    q[0] = x + a * w + b * z - c * y; q[1] = y + b * w + c * x - a * z; q[2] = z + c * w + a * y - b * x; q[3] = w - a * x - b * y - c * z
    const l = hypot(...q); for (let i = 0; i < 4; i++) q[i] /= l
  }

  /* ---- What does not move: how high everything is, the gutter of the slide, the K, the bucket ---- */
  const field = head.field, high = new Uint8Array(data, start + field.at, field.w * field.h), pot = head.bucket, [bx, by, bz] = pot.at, axis = [0, -Math.sin(pot.lean), Math.cos(pot.lean)]
  pot.floor = 2 // what lies deeper cannot be seen, so the pile starts here
  /* A place as the bucket sees it: across, away, and how high above its bottom; and a direction back in the world. */
  const inPot = (x, y, z) => { x -= bx; y -= by; z -= bz; return [x, y * axis[2] - z * axis[1], y * axis[1] + z * axis[2]] }
  const fromPot = ([x, y, z]) => [x, y * axis[2] + z * axis[1], -y * axis[1] + z * axis[2]]
  /* How deep the middle of a touching ball can get at every place, so that no message sinks into the side of a painted one next to it. */
  const FAT = .2, over = new Float32Array(high.length).fill(-9)
  for (let b = -2; b <= 2; b++) for (let a = -2; a <= 2; a++) {
    const far = hypot(a, b) * field.step; if (far > FAT) continue
    const more = sqrt(FAT * FAT - far * far) + field.low
    for (let j = max(0, -b); j < min(field.h, field.h - b); j++) for (let i = max(0, -a), n = j * field.w + i; i < min(field.w, field.w - a); i++, n++) over[n] = max(over[n], high[n + b * field.w + a] / 255 * (field.high - field.low) + more)
  }
  const height = (x, y) => {
    const i = clamp((x - field.x) / field.step, 0, field.w - 1.001), j = clamp((y - field.y) / field.step, 0, field.h - 1.001), a = floor(i), b = floor(j), u = i - a, v = j - b, n = b * field.w + a
    return (over[n] * (1 - u) + over[n + 1] * u) * (1 - v) + (over[n + field.w] * (1 - u) + over[n + field.w + 1] * u) * v
  }
  const way = new Float32Array(data, start + head.way[0], head.way[1] * 9), steps = head.way[1], WIDE = .66, DEEP = .3 // shallower than it looks, so that the messages can be seen over the edge
  const step = hypot(way[9] - way[0], way[10] - way[1], way[11] - way[2])
  const K = { x: 1.75, y: 34, turn: -16 * PI / 180, up: 0, lean: 0, wide: 1, tall: 1 }

  /* ---- The bodies. Each is a slab of clay made of balls that touch things: [x, y, z, radius] in its own size ---- */
  const G = 23, H = 1 / 240, SIZE = .56
  const balls = [[-.74, .44, 0, .34], [.74, .44, 0, .34], [-.74, -.44, 0, .34], [.74, -.44, 0, .34], [0, .44, 0, .35], [0, -.44, 0, .35], [-.4, 0, 0, .36], [.4, 0, 0, .36]]
  const colours = { lime: '#8bd646', cyan: '#36c3ee', pink: '#ff80c6', yellow: '#ffce2b', violet: '#a173f4', orange: '#ff9233', cream: '#fff2dc', blue: '#3572f0', red: '#ee4f42' }
  const light = '#f8eeda', dark = '#17452f', linear = (code) => [1, 3, 5].map((i) => (parseInt(code.slice(i, i + 2), 16) / 255) ** 2.2)
  const good = [['lime', 'dots'], ['violet', 'dots'], ['cream', 'heart'], ['cyan', 'lines'], ['yellow', 'lines'], ['pink', 'heart'], ['orange', 'dots'], ['blue', 'lines'], ['cream', 'dots'], ['cyan', 'dots']]
  const bad = [['red', 'hook', -1], ['red', 'parcel', 1], ['red', 'lock', -1], ['red', 'pound', 1]]
  const upright = [Math.SQRT1_2, 0, 0, Math.SQRT1_2] // faces us
  let bodies = [], count = 0, scams = 0
  function make([colour, kind, side = random() < .5 ? -1 : 1], p, q, size = SIZE) {
    const ink = colour === 'red' ? light : kind === 'heart' ? (colour === 'cream' ? colours.red : light) : ['cream', 'yellow', 'lime'].includes(colour) ? dark : light
    const body = {
      piece: `${kind}${side}`, board: linear(colours[colour]), ink: linear(ink), scam: colour === 'red', size, p, q: [...q], v: [0, 0, 0], w: [0, 0, 0], a: [...p], b: [...q],
      side,
      still: 0, lain: 0, most: .7, asleep: false, squash: 0, push: 0, flat: [0, 0, 1], seen: 1, at: 0, hits: 0, age: 0
    }
    bodies.push(grow(body, size))
    return body
  }
  function grow(o, size) {
    o.size = size
    o.balls = [...balls, [o.side * .33, -1, 0, .2]].map(([x, y, z, r]) => [x * size, y * size, z * size, r * size]) // the last one is the tail
    o.give = [2.4, 1.15, 1.8].map((x) => x / (size * size)) // one over how hard it is to turn, for each of its axes
    return o
  }
  /* A scam in the bucket: its wall, which gets wider upwards and steers in what comes from above, and its bottom. */
  function kept(o, r, x, y, z, fat) {
    const [a, b, c] = inPot(x, y, z), far = hypot(a, b) || 1, out = far + fat - (pot.low + (pot.wide - pot.low) * clamp((c - pot.floor) / (pot.top - pot.floor), 0, 1.3))
    if (out > 0 && out < 1 && c < pot.top + .5) { const n = fromPot([-a / far, -b / far, 0]); if (touch(o, [r[0] - n[0] * fat, r[1] - n[1] * fat, r[2] - n[2] * fat], n, out, .3) > 1) o.hits++ }
    const deep = pot.floor - c + fat
    if (deep > 0) { if (touch(o, [r[0] - axis[0] * fat, r[1] - axis[1] * fat, r[2] - axis[2] * fat], axis, deep, .6) > 1) o.hits++; o.down = true }
  }

  /* One contact: moves a body (and the other one) apart along n, lets it turn, and holds it with friction. */
  const yields = (o, r, n) => { const k = back(o.q, cross(r, n)); return 1 + k[0] * k[0] * o.give[0] + k[1] * k[1] * o.give[1] + k[2] * k[2] * o.give[2] }
  function shove(o, r, n, much) {
    for (let i = 0; i < 3; i++) o.p[i] += n[i] * much
    const k = back(o.q, cross(r, n)); for (let i = 0; i < 3; i++) k[i] *= o.give[i] * much
    spin(o.q, turn(o.q, k), 1)
  }
  const was = (o, r) => { const m = turn(o.b, back(o.q, r)); return [o.a[0] + m[0], o.a[1] + m[1], o.a[2] + m[2]] }
  const speed = (o, r) => { const m = cross(o.w, r); return [o.v[0] + m[0], o.v[1] + m[1], o.v[2] + m[2]] }
  let touches = []
  function touch(o, r, n, deep, rough, other, s) {
    const v = speed(o, r), u = other ? speed(other, s) : [0, 0, 0], into = -dot([v[0] - u[0], v[1] - u[1], v[2] - u[2]], n)
    // Out again no faster than it came in, so that nothing pops.
    deep = min(deep, max(into, 0) * H * 1.04 + (o.slide ? 1 : 2.5) * H)
    const moves = !other || !other.asleep, k = 1 / (yields(o, r, n) + (other && moves ? yields(other, s, n) : 0))
    shove(o, r, n, deep * k); if (other && moves) shove(other, s, n, -deep * k)
    const now = was(o, r), before = other ? was(other, s) : null
    let slip = [0, 1, 2].map((i) => o.p[i] + r[i] - now[i] - (other ? other.p[i] + s[i] - before[i] : 0)); const along = dot(slip, n)
    slip = slip.map((x, i) => x - n[i] * along)
    const far = hypot(...slip)
    if (far > 1e-7) {
      const t = slip.map((x) => -x / far), hold = min(far / (yields(o, r, t) + (other && moves ? yields(other, s, t) : 0)), rough * deep * k)
      shove(o, r, t, hold); if (other && moves) shove(other, s, t, -hold)
    }
    touches.push([o, r, n, into, other, s])
    if (into > 1.4 && !o.slide) press(o, n, into)
    if (other && into > 1.4) press(other, n, into * .8)
    return into
  }
  /* Clay gives way where it hits something, then comes back. */
  function press(o, n, into) { if (into * .035 > o.squash) { o.flat = back(o.q, n); o.push = max(o.push, min(4.5, into * .42)) } }

  function wake(o) { if (o.asleep) { o.asleep = false; o.still = 0 } }
  function tick() {
    touches = []
    for (const o of bodies) {
      if (o.asleep || o.sink || o.held) continue
      o.age += H
      o.a[0] = o.p[0]; o.a[1] = o.p[1]; o.a[2] = o.p[2]; for (let i = 0; i < 4; i++) o.b[i] = o.q[i]
      o.v[2] -= G * H
      if (o.slide) ride(o); else if (o.aim) { if (o.lain > .12) o.aim = null; else for (let i = 0; i < 2; i++) o.v[i] += (o.aim[i] - o.v[i]) * 9 * H }
      for (let i = 0; i < 3; i++) o.p[i] += o.v[i] * H
      spin(o.q, o.w, H)
    }
    for (let i = 0; i < bodies.length; i++) {
      const o = bodies[i]
      if (o.sink) continue
      if (!o.asleep && !o.free) for (const ball of o.balls) {
        if (o.slide && ball === o.balls[8]) continue
        const r = turn(o.q, ball), x = o.p[0] + r[0], y = o.p[1] + r[1], z = o.p[2] + r[2], fat = ball[3]
        if (o.slide) { gutter(o, r, x, y, z, fat); continue }
        if (o.caught) { kept(o, r, x, y, z, fat); continue }
        const h = height(x, y)
        if (z < h) {
          const e = .1, n = unit([(height(x - e, y) - height(x + e, y)) / (2 * e), (height(x, y - e) - height(x, y + e)) / (2 * e), 1]), deep = (h - z) * n[2]
          { const p = [r[0] - n[0] * fat, r[1] - n[1] * fat, r[2] - n[2] * fat]; if (touch(o, p, n, deep, .75) > 1) o.hits++ ; o.down = true }
        }
        // The K is a wall, with the room that it needs to lean over: nothing lies where it ducks.
        const c = cos(K.turn), s = sin(K.turn), X = (x - K.x) * c + (y - K.y) * s, Y = -(x - K.x) * s + (y - K.y) * c, wide = 2.2 + (X < 0 ? .15 + .3 * max(0, z) : .1 + .16 * max(0, z)) + fat - abs(X), thick = .95 + fat - abs(Y)
        if (wide > 0 && thick > 0 && z < 5.4) {
          const n = thick < wide ? [-s * Math.sign(Y), c * Math.sign(Y), 0] : [c * Math.sign(X), s * Math.sign(X), 0]
          touch(o, [r[0] - n[0] * fat, r[1] - n[1] * fat, r[2]], n, min(wide, thick), .4)
        }
        if (y < 45) for (const side of [-1, 1]) { const out = side * (x - 1.2) + fat - 9.4; if (out > 0) touch(o, [r[0] + side * fat, r[1], r[2]], [-side, 0, 0], out, .3) } // and not out of the picture
      }
      for (let j = i + 1; j < bodies.length; j++) {
        const d = bodies[j]
        if (d.sink || (o.asleep && d.asleep) || o.free || d.free || !!o.slide !== !!d.slide) continue
        const reach = (o.size + d.size) * 1.25, gx = d.p[0] - o.p[0], gy = d.p[1] - o.p[1], gz = d.p[2] - o.p[2]
        if (gx * gx + gy * gy + gz * gz > reach * reach) continue
        for (const m of o.balls) {
          const r = turn(o.q, m)
          for (const k of d.balls) {
            const s = turn(d.q, k), a = o.p[0] + r[0] - d.p[0] - s[0], b = o.p[1] + r[1] - d.p[1] - s[1], c = o.p[2] + r[2] - d.p[2] - s[2], far = sqrt(a * a + b * b + c * c), deep = m[3] + k[3] - far
            if (deep <= 0 || far < 1e-5) continue
            const n = [a / far, b / far, c / far], R = [r[0] - n[0] * m[3], r[1] - n[1] * m[3], r[2] - n[2] * m[3]], S = [s[0] + n[0] * k[3], s[1] + n[1] * k[3], s[2] + n[2] * k[3]]
            if (o.caught && d.caught) o.down = d.down = true
            if (o.asleep) { if (hypot(...d.v) > 3) wake(o) } else if (d.asleep && hypot(...o.v) > 3) wake(d)
            if (o.asleep) touch(d, S, [-n[0], -n[1], -n[2]], deep, .6, o, R); else touch(o, R, n, deep, .6, d, S)
          }
        }
      }
    }
    for (const o of bodies) {
      if (o.asleep || o.sink || o.held) continue
      const [x, y, z, w] = o.q, [a, b, c, d] = o.b, s = (w * d + x * a + y * b + z * c < 0 ? -2 : 2) / H
      for (let i = 0; i < 3; i++) o.v[i] = (o.p[i] - o.a[i]) / H
      o.w = [(-w * a + x * d - y * c + z * b) * s, (-w * b + y * d - z * a + x * c) * s, (-w * c + z * d - x * b + y * a) * s]
    }
    // Several balls of one body can be pushed at once. Dough never gets faster than a good throw by that.
    for (const o of bodies) {
      if (o.asleep || o.sink || o.held) continue
      const fast = hypot(...o.v), round = hypot(...o.w), most = o.free ? 40 : 20
      if (fast > most) o.v = o.v.map((x) => x * most / fast)
      if (round > 14) o.w = o.w.map((x) => x * 14 / round)
    }
    // A little bounce, only for hard knocks: it is dough.
    for (const [o, r, n, into, other, s] of touches) {
      if (into < 1.2 || o.asleep) continue
      const v = speed(o, r), u = other && !other.asleep ? speed(other, s) : [0, 0, 0], out = dot(v, n) - dot(u, n), lack = into * .22 - out
      if (lack > 0) for (let i = 0; i < 3; i++) { o.v[i] += n[i] * lack * (other ? .5 : .8); if (other && !other.asleep) other.v[i] -= n[i] * lack * .5 }
    }
    for (const o of bodies) {
      if (o.asleep || o.sink || o.held) continue
      if (o.down && !o.slide) { o.lain += H; if (!o.caught) o.v[2] = min(o.v[2], o.most) } // soft: what lands does not jump up again
      const old = min(1, o.lain / .7), calm = o.down ? 1 - (3.4 + 9 * old) * H : 1 - .1 * H, slow = o.down ? 1 - (5 + 4 * old) * H : 1 - .15 * H // dough does not roll about for long
      for (let i = 0; i < 3; i++) { o.v[i] *= calm; o.w[i] *= slow }
      const edge = !o.slide && !o.free && !o.caught && o.lain < 3 && abs(turn(o.q, [0, 0, 1])[2]) < .5 // still standing on its edge: it tips over
      if (!o.slide && !o.free && !o.caught && (o.lain < .7 || edge)) { // it would rather land with its face up and towards us
        const face = turn(o.q, [0, 0, 1]), want = cross(face, [0, -.72, .7]), top = turn(o.q, [0, 1, 0]), right = cross(top, [0, .7, .72])
        for (let i = 0; i < 3; i++) o.w[i] += (want[i] * (face[1] > .2 ? 60 : 34) + right[i] * 9 - o.w[i] * 3) * H
      }
      o.still = hypot(...o.v) + hypot(...o.w) * .3 < .2 ? o.still + H : 0
      if (o.still > .4 && !o.slide && !edge) { o.asleep = true; o.most = .7; o.v = [0, 0, 0]; o.w = [0, 0, 0] }
      o.down = false
    }
  }
  /* On the slide: where it is along the way, what keeps it upright, and the walls of the gutter, which carry it round the bends. */
  const frame = (t, k) => { const i = clamp(floor(t), 0, steps - 2), u = clamp(t - i, 0, 1), a = i * 9 + k; return [0, 1, 2].map((c) => way[a + c] * (1 - u) + way[a + 9 + c] * u) }
  const ahead = (t) => { const i = clamp(floor(t), 0, steps - 2) * 9; return unit([way[i + 9] - way[i], way[i + 10] - way[i + 1], way[i + 11] - way[i + 2]]) }
  const along = (x, y, z, t) => { const [a, b, c] = frame(t, 0), d = ahead(t); return t + ((x - a) * d[0] + (y - b) * d[1] + (z - c) * d[2]) / step }
  function ride(o) {
    o.at = along(...o.p, along(...o.p, o.at))
    if (o.at > steps - 1 + .5 * o.size / step) { // off the end: it tips forward and falls, never up
      o.slide = false; o.v[2] = min(o.v[2], 0)
      if (!o.scam) { o.aim = free(o); const d = ahead(o.at); o.w = cross([0, 0, 1], d).map((x) => x * (1.5 + random() * 1.5)) }
      return
    }
    const d = ahead(o.at), up = frame(o.at, 6), top = turn(o.q, [0, 1, 0]), face = turn(o.q, [0, 0, 1]), v = dot(o.v, d)
    // It leans into the bend like somebody on a slide, and looks at us as far as the walls let it.
    const next = ahead(min(steps - 2, o.at + 6)), bend = [next[0] - d[0], next[1] - d[1], 0], want = unit([up[0] + bend[0] * v * v * .05, up[1] + bend[1] * v * v * .05, up[2]])
    let out = cross(d, up); if (out[1] > 0) out = [-out[0], -out[1], -out[2]]
    const a = cross(top, want), b = cross(face, unit([out[0], out[1] - .35, out[2]]))
    for (let i = 0; i < 3; i++) { o.w[i] += (a[i] * 420 + b[i] * 130 - o.w[i] * 17) * H; o.v[i] += d[i] * ((o.pace - v) * .9 + max(0, 2.4 - v) * 6) * H }
  }
  /* How fast it drifts while it falls (across, away): about as it slid, a little towards where there is room and none of its own colour. */
  function free({ p, board }) {
    let best, most = -1
    for (let i = 0; i < 14; i++) {
      const v = [-.5 + random() * 3.5, -2 - random() * 7], x = p[0] + v[0] * .4, y = p[1] + v[1] * .5
      const room = min(4, ...bodies.map((d) => d.p === p || d.slide || d.sink || d.caught ? 4 : hypot(d.p[0] - x, d.p[1] - y) * (`${d.board}` === `${board}` ? .5 : 1)))
      if (room > most) { most = room; best = v }
    }
    return best
  }
  function gutter(o, r, x, y, z, fat) {
    const t = along(x, y, z, o.at)
    if (t > steps - 1) return
    const c = frame(t, 0), s = frame(t, 3), u = frame(t, 6), m = [x - c[0], y - c[1], z - c[2]], a = dot(m, s), b = dot(m, u)
    let n, deep
    if (b > 0) { deep = abs(a) + fat - WIDE; n = s.map((k) => -Math.sign(a) * k) } else {
      const far = hypot(a, b / DEEP); deep = far + fat - WIDE
      const p = -a / (far || 1), q = -b / DEEP / DEEP / (far || 1), l = hypot(p, q) || 1; n = [0, 1, 2].map((i) => (s[i] * p + u[i] * q) / l)
    }
    if (deep > 0) touch(o, [r[0] - n[0] * fat, r[1] - n[1] * fat, r[2] - n[2] * fat], n, deep, .02)
  }

  /* ---- Who does what: messages come out of the phone; the K catches a scam with its brow and flings it into the bucket ---- */
  let wait = .4, act = null, time = 0, wobble = 0
  function send() {
    const scam = count % 4 === 2, what = scam ? bad[scams++ % 4] : good[(count * 3 + floor(count / 7)) % good.length]
    const c = frame(3, 0), u = frame(3, 6), o = make(what, [0, 1, 2].map((i) => c[i] + u[i] * .1), upright)
    o.slide = true; o.at = 3; o.pace = 5.6 + random() * 1.2; o.seen = 0; o.v = ahead(3).map((x) => x * 3)
    count++
  }
  /* The speed that takes something from a to b in so many seconds, falling freely. */
  const throwTo = (a, b, t) => [(b[0] - a[0]) / t, (b[1] - a[1]) / t, (b[2] - a[2]) / t + G * t / 2]
  /* A place on the K, for the way it stands or is about to stand. */
  const onK = ([x, y, z], { lean, wide, tall, up }) => { const a = lean * PI / 180, c = cos(a), s = sin(a); return [K.x + c * wide * x + s * tall * z, K.y + y, up - s * wide * x + c * tall * z] }
  const brow = [-1.5, -.1, 5.5], ducked = { lean: -17, wide: 1.09, tall: .8, up: 0 }, mix = (a, b, t) => a + (b - a) * t
  const pose = (from, to, t) => { for (const key of ['lean', 'wide', 'tall']) K[key] = mix(from[key], to[key], t) }
  const HIGH = 1.12, KEPT = .7, mouth = axis.map((x, i) => pot.at[i] + x * (pot.top + .1)) // how long a scam is in the air, how big it is then, and where it goes in
  const tallest = { lean: 0, wide: 1, tall: 1 }
  function perform(h) {
    if (!act) {
      const o = bodies.find((o) => o.scam && o.slide && o.at > steps - 40)
      if (o) act = { o, t: 0, part: 'duck', from: { ...K } }; else return
    }
    const { o } = act
    act.t += h
    const t = act.t
    if (act.part === 'duck') { // it sees the scam coming, leans over to the slide and ducks
      pose(act.from, ducked, ease(t / .42))
      if (!o.slide) { act.part = 'fly'; act.t = 0; act.fly = .52; o.free = true; o.v = throwTo(o.p, onK(brow, ducked), act.fly); o.w = [1.5, 5, -2] }
    } else if (act.part === 'fly') { // straight onto its brow
      pose(K, ducked, .2)
      if (t >= act.fly) { act.part = 'catch'; act.t = 0; press(o, [.3, 0, .95], 9); o.held = true }
    } else if (act.part === 'catch') { // the K gives way under it like dough, then springs up and flings it
      const down = ease(t / .1), up = ease((t - .11) / .17), low = { lean: -22, wide: 1.15, tall: .71 }, before = K.lean
      pose(ducked, low, down); if (up) pose(low, { lean: 3, wide: .95, tall: 1.09 }, up)
      o.p = onK(brow, K); o.v = [0, 0, 0]; o.w = [0, 0, 0]; spin(o.q, [0, 1, 0], (K.lean - before) * PI / 180)
      if (up === 1) { o.held = false; o.v = throwTo(o.p, mouth.map((x, i) => x + (i ? 0 : random() * .5 - .25)), HIGH); o.w = [-5, 5 + random() * 2, 3]; act.part = 'aim'; act.t = 0; press(o, [-.3, 0, -.95], 6) }
    } else {
      const ring = exp(-t * 5) ; K.lean = 3 * ring + 13 * exp(-t * 4) * sin(t * 9); K.tall = 1 + .09 * exp(-t * 6) * cos(t * 17); K.wide = 1 - .05 * exp(-t * 6) * cos(t * 17)
      if (o.free) grow(o, mix(SIZE, KEPT, ease(t / .5))) // the swing makes it a little fatter, so that it can be seen well over there
      if (o.free && t > HIGH - .09) { o.free = false; o.caught = true; o.hits = 0; o.age = 0 } // now it is between the walls of the bucket
      if (o.caught && o.hits && !act.thud) { act.thud = true; wobble = .0001 }
      if (t > 2.6) {
        Object.assign(K, tallest); act = null
        // The bucket never runs over: the lowest one is squeezed out of sight and the others settle.
        const all = bodies.filter((o) => o.caught && !o.sink).sort((a, b) => inPot(...a.p)[2] - inPot(...b.p)[2])
        if (all.length > 7) { all[0].sink = .0001; all.forEach(wake) }
      }
    }
  }
  function stamp(x, y, hard, but) {
    for (const o of bodies) {
      if (o === but || o.slide || o.free || o.caught || o.sink) continue
      const a = o.p[0] - x, b = o.p[1] - y, far = hypot(a, b), k = max(0, 1 - far / 4)
      if (!k) continue
      wake(o); o.lain = 0; o.most = 9; o.v[2] += hard * k * (.7 + random() * .5); o.v[0] += a / (far + 1) * hard * .22 * k; o.v[1] += b / (far + 1) * hard * .22 * k
      for (let i = 0; i < 3; i++) o.w[i] += (random() - .5) * 4 * k
    }
  }
  const MOST = 15, beside = ([x, y]) => (abs((x - 1) / (x > 1 ? 20 : 14.5)) ** 2.2 + abs((y - 6) / 41) ** 2.2) ** (1 / 2.2) > .985
  function world(h) {
    time += h
    wait -= h
    if (wait < 0 && !bodies.some((o) => o.slide && o.at < 26)) { send(); wait = count % 4 === 3 ? 2.4 : 1.7 }
    perform(h)
    // Once there are many, one that carries nothing sinks into the pit where it is fullest, the oldest first, one at a time, so that the others stay where they are.
    const lying = bodies.filter((o) => o.asleep && !o.sink && !o.scam)
    if (lying.length > MOST && !bodies.some((o) => o.sink && !o.caught)) {
      let bare, most = -1
      for (const o of lying) {
        const by = bodies.filter((d) => d !== o && !d.slide && !d.free && hypot(d.p[0] - o.p[0], d.p[1] - o.p[1]) < 1.35)
        if (by.length > most && !by.some((d) => d.p[2] > o.p[2] + .1)) { most = by.length; bare = o }
      }
      if (bare) bare.sink = .0001
    }
    for (const o of bodies) {
      if (o.sink) { o.sink += h / 1.8; if (o.caught) for (let i = 0; i < 3; i++) o.p[i] -= axis[i] * h * 1.1; else o.p[2] -= h * .75; continue }
      if (o.slide) o.seen = clamp((o.at - 6) / 6, 0, 1)
      if (o.p[2] < -4 || o.p[1] < 25) o.sink = 1
      if (o.asleep && !o.caught && beside(o.p)) o.sink = .0001 // nothing stays lying on the meadow
      // The dent: a spring that dies quickly.
      o.push += (-o.squash * 520 - o.push * 26) * h; o.squash = clamp(o.squash + o.push * h, -.1, .26)
    }
    bodies = bodies.filter((o) => !(o.sink >= 1))
    for (let left = h; left > H / 2; left -= H) tick()
    if (wobble) { wobble += h; if (wobble > 1.2) wobble = 0 }
  }
  // Loose messages that already lie there when the page is opened.
  for (let i = 0; i < 14; i++) { const u = (i * .618 + .1) % 1; make(good[i % good.length], [-5.5 + 13 * u, 31.5 + (i * 7 % 20) / 20 * (8 - 3 * abs(u - .5)), 2.4 + (i % 4) * .8], upright).w = [random() * 2, random() * 2, random() * 2] }
  for (let i = 0; i < 700; i++) tick()
  // And the scams that it caught before: dropped in one after the other, so that they lie still when somebody comes.
  for (const i of [0, 1, 2, 3, 4, 5]) {
    const o = make(bad[(i + 1) % 4], axis.map((x, k) => pot.at[k] + x * 3.9 + (k ? 0 : [-.55, .55, 0][i % 3])), [Math.sin((90 - 25) * PI / 360), 0, 0, Math.cos((90 - 25) * PI / 360)], KEPT)
    o.caught = true
    for (let n = 0; n < 260; n++) tick()
  }

  /* ---- Drawing. The camera of the picture: 1 k is 1/1248 of its width ---- */
  const VIEW = [130, 150, 960, 670], NEAR = 24, FAR = 60, depthA = (FAR + NEAR) / (FAR - NEAR), depthB = -2 * FAR * NEAR / (FAR - NEAR)
  const camera = new Float32Array([ // x and z over y, as columns
    1387 * 2 / VIEW[2], 0, 0, 0,
    (624 - VIEW[0]) * 2 / VIEW[2] - 1, 1 - (300 - VIEW[1]) * 2 / VIEW[3], depthA, 1,
    0, 1387 * 2 / VIEW[3], 0, 0,
    0, -1387 * 8 * 2 / VIEW[3], depthB, 0])
  const sun = unit(head.sun), sx = unit(cross([0, 0, 1], sun)), sy = cross(sun, sx), MID = [1, 40, 2], R = 21
  const shade = new Float32Array([sx[0] / R, sy[0] / R, -sun[0] / 30, 0, sx[1] / R, sy[1] / R, -sun[1] / 30, 0, sx[2] / R, sy[2] / R, -sun[2] / 30, 0, -dot(sx, MID) / R, -dot(sy, MID) / R, dot(sun, MID) / 30, 1])
  const common = '#version 300 es\nprecision highp float; precision highp sampler2DShadow;\n'
  const vertex = `${common}layout(location=0) in vec3 p; layout(location=1) in float i; layout(location=2) in vec3 n;
    uniform mat4 to, model; uniform mat3 dent; uniform float size; invariant gl_Position; out vec3 at, face, mine; flat out float ink;
    void main() { vec3 q = p * size; vec4 w = model * vec4(dent * q, 1.); at = w.xyz; face = mat3(model) * n; mine = q; ink = i * 32767.; gl_Position = to * w; }`
  const lit = `${common}in vec3 at, face, mine; flat in float ink; out vec4 colour;
    uniform vec3 board, sign, sun; uniform float seen, only; uniform mat4 shade; uniform sampler2DShadow moving, fixed_; uniform sampler2D ground; uniform vec4 field; uniform vec2 levels; uniform vec3 pot, axis; uniform vec2 rim;
    float soft(sampler2DShadow map, vec3 s, float wide) { if (min(min(s.x, s.y), min(1. - s.x, 1. - s.y)) < .01) return 1.; float a = 0.; for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) a += texture(map, s + vec3(vec2(x, y) * wide / 1400., 0.)); return a / 9.; }
    float hash(vec3 p) { p = fract(p * .3183 + .1); p *= 17.; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }
    float noise(vec3 x) { vec3 i = floor(x), f = fract(x); f = f * f * (3. - 2. * f);
      return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y), mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z); }
    void main() {
      vec3 s = (shade * vec4(at, 1.)).xyz * .5 + .5; float over = at.z - (texture(ground, (at.xy - field.xy) / field.zw).r * levels.y + levels.x);
      if (only > .5) { // the picture's own things only get the shadows of what moves, where the sun reached them
        s.z -= .004; float a = (1. - soft(moving, s, 2.4)) * soft(fixed_, s - vec3(0., 0., .004), 1.5) * .44; colour = vec4(vec3(.02, .07, .05) * a, a); return;
      }
      vec3 q = mine * 4.5, n = normalize(face + .3 * (vec3(noise(q), noise(q + 31.), noise(q + 57.)) - .5) + .12 * (vec3(noise(q * 6.), noise(q * 6. + 9.), noise(q * 6. + 21.)) - .5));
      s.z -= .003; float day = max(0., dot(n, sun)) * min(soft(moving, s, 1.6), soft(fixed_, s - vec3(0., 0., .002), 1.6));
      float open = mix(.42, 1., smoothstep(-.35, .5, over)) * (.72 + .28 * n.z);
      vec3 d = at - pot; float up = dot(d, axis); if (length(d - axis * up) < rim.x && up < rim.y) open *= mix(.5, 1., smoothstep(rim.y - 2.2, rim.y, up)); // darker down in the bucket
      vec3 base = ink < .5 ? board : ink < 1.5 ? sign : vec3(.85, .078, .054);
      vec3 col = base * (vec3(.9, .86, .77) * day + vec3(.6, .62, .62) * open + .1) + .015;
      colour = vec4(pow(col, vec3(1. / 2.2)) * seen, seen);
    }`
  const nothing = `${common}out vec4 c; void main() { c = vec4(1.); }`
  function build(fragment) {
    const program = gl.createProgram()
    for (const [kind, text] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]]) { const s = gl.createShader(kind); gl.shaderSource(s, text); gl.compileShader(s); gl.attachShader(program, s) }
    gl.linkProgram(program)
    if (!gl.getProgramParameter(program, gl.LINK_STATUS)) throw Error(gl.getProgramInfoLog(program))
    const u = {}; for (let i = gl.getProgramParameter(program, gl.ACTIVE_UNIFORMS); i--;) { const { name } = gl.getActiveUniform(program, i); u[name] = gl.getUniformLocation(program, name) }
    return { program, u }
  }
  const paint = build(lit), flat = build(nothing)
  /* Every shape goes on the card once. */
  function shape(places, faces, size, each = 12) {
    const vao = gl.createVertexArray(); gl.bindVertexArray(vao)
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, places, gl.STATIC_DRAW)
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, faces, gl.STATIC_DRAW)
    gl.enableVertexAttribArray(0)
    if (each === 12) { gl.vertexAttribPointer(0, 3, gl.SHORT, true, 12, 0); gl.enableVertexAttribArray(1); gl.vertexAttribPointer(1, 1, gl.SHORT, true, 12, 6); gl.enableVertexAttribArray(2); gl.vertexAttribPointer(2, 3, gl.BYTE, true, 12, 8) } else gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 12, 0)
    return { vao, n: faces.length, size, type: faces.BYTES_PER_ELEMENT === 2 ? gl.UNSIGNED_SHORT : gl.UNSIGNED_INT }
  }
  const pieces = {}
  for (const [name, [at, n, faces, m, size]] of Object.entries(head.pieces)) pieces[name] = shape(new Uint8Array(data, start + at, n * 12), new Uint16Array(data, start + faces, m), size)
  { // the ground as a mesh
    const places = new Float32Array(field.w * field.h * 3), faces = new Uint32Array((field.w - 1) * (field.h - 1) * 6)
    for (let j = 0, n = 0; j < field.h; j++) for (let i = 0; i < field.w; i++, n++) places.set([field.x + i * field.step, field.y + j * field.step, field.low + high[n] / 255 * (field.high - field.low)], n * 3)
    for (let j = 0, n = 0; j < field.h - 1; j++) for (let i = 0; i < field.w - 1; i++, n += 6) { const a = j * field.w + i; faces.set([a, a + 1, a + field.w, a + 1, a + field.w + 1, a + field.w], n) }
    pieces.ground = shape(places, faces, 1, 0)
  }
  const ground = gl.createTexture()
  gl.activeTexture(gl.TEXTURE2); gl.bindTexture(gl.TEXTURE_2D, ground); gl.pixelStorei(gl.UNPACK_ALIGNMENT, 1)
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.R8, field.w, field.h, 0, gl.RED, gl.UNSIGNED_BYTE, high)
  for (const [key, value] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, key, value)
  const maps = [0, 1].map((slot) => {
    const map = gl.createTexture(), target = gl.createFramebuffer()
    gl.activeTexture(gl.TEXTURE0 + slot); gl.bindTexture(gl.TEXTURE_2D, map); gl.texStorage2D(gl.TEXTURE_2D, 1, gl.DEPTH_COMPONENT24, 1400, 1400)
    for (const [key, value] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE], [gl.TEXTURE_COMPARE_MODE, gl.COMPARE_REF_TO_TEXTURE]]) gl.texParameteri(gl.TEXTURE_2D, key, value)
    gl.bindFramebuffer(gl.FRAMEBUFFER, target); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, map, 0); gl.drawBuffers([gl.NONE]); return target
  })
  const same = new Float32Array([1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]), plain = new Float32Array([1, 0, 0, 0, 1, 0, 0, 0, 1])
  function show(kit, piece, model, dent = plain) {
    gl.uniformMatrix4fv(kit.u.model, false, model); gl.uniformMatrix3fv(kit.u.dent, false, dent); gl.uniform1f(kit.u.size, piece.size)
    gl.bindVertexArray(piece.vao); gl.drawElements(gl.TRIANGLES, piece.n, piece.type, 0)
  }
  /* The K leans round its foot in the plane of the picture. */
  const standing = () => { const a = K.lean * PI / 180, c = cos(a), s = sin(a); return new Float32Array([c * K.wide, 0, -s * K.wide, 0, 0, 1, 0, 0, s * K.tall, 0, c * K.tall, 0, K.x, K.y, K.up, 1]) }
  const place = (o) => { const x = turn(o.q, [1, 0, 0]), y = turn(o.q, [0, 1, 0]), z = turn(o.q, [0, 0, 1]); return new Float32Array([...x, 0, ...y, 0, ...z, 0, ...o.p, 1]) }
  function dented(o) { // flatter along the knock, wider across it
    const [x, y, z] = o.flat, s = o.squash, a = -1.5 * s, b = 1 + .5 * s, k = o.size
    return new Float32Array([b + a * x * x, a * x * y, a * x * z, a * x * y, b + a * y * y, a * y * z, a * x * z, a * y * z, b + a * z * z].map((m) => m * k))
  }
  function shadows(slot, things) {
    gl.bindFramebuffer(gl.FRAMEBUFFER, maps[slot]); gl.viewport(0, 0, 1400, 1400); gl.clear(gl.DEPTH_BUFFER_BIT)
    gl.useProgram(flat.program); gl.uniformMatrix4fv(flat.u.to, false, shade); things()
  }
  gl.enable(gl.DEPTH_TEST); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA)
  /* The bucket gives a little when something lands in it. */
  const beat = () => wobble ? exp(-wobble * 6) * sin(wobble * 19) : 0
  const knocked = () => { const b = beat(), x = 1 + .014 * b, z = 1 - .022 * b; return new Float32Array([x, 0, 0, 0, 0, 1, 0, 0, 0, 0, z, 0, bx - bx * x, 0, bz - bz * z, 1]) }
  const still = () => { for (const name of ['ground', 'slide', 'phone', 'bucket']) show(flat, pieces[name], name === 'bucket' ? knocked() : same) }
  gl.activeTexture(gl.TEXTURE3)
  shadows(1, () => { still(); show(flat, pieces.k, standing()) })
  let wide = 0
  function draw() {
    if (abs(valley.clientWidth - wide) > 1) {
      const pixel = min(devicePixelRatio, 2); wide = valley.clientWidth
      canvas.width = clamp(canvas.clientWidth * pixel, 300, 2048); canvas.height = canvas.width * VIEW[3] / VIEW[2]
    }
    shadows(0, () => { for (const o of bodies) if (o.seen > .5) show(flat, pieces[o.piece], place(o), dented(o)) })
    gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.viewport(0, 0, canvas.width, canvas.height); gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT)
    // What stands in the picture only hides things.
    gl.useProgram(flat.program); gl.uniformMatrix4fv(flat.u.to, false, camera); gl.colorMask(false, false, false, false); still(); show(flat, pieces.k, standing()); gl.colorMask(true, true, true, true)
    const { u } = paint
    gl.useProgram(paint.program); gl.uniformMatrix4fv(u.to, false, camera); gl.uniformMatrix4fv(u.shade, false, shade); gl.uniform3fv(u.sun, sun)
    gl.uniform1i(u.moving, 0); gl.uniform1i(u.fixed_, 1); gl.uniform1i(u.ground, 2); gl.uniform4f(u.field, field.x - field.step / 2, field.y - field.step / 2, field.w * field.step, field.h * field.step); gl.uniform2f(u.levels, field.low, field.high - field.low)
    gl.uniform3fv(u.pot, pot.at); gl.uniform3fv(u.axis, axis); gl.uniform2f(u.rim, pot.wide + .1, pot.top)
    gl.depthFunc(gl.EQUAL); gl.uniform1f(u.only, 1)
    for (const name of ['ground', 'slide', 'phone', 'bucket']) show(paint, pieces[name], name === 'bucket' ? knocked() : same)
    show(paint, pieces.k, standing())
    gl.depthFunc(gl.LESS); gl.uniform1f(u.only, 0)
    for (const o of bodies) { gl.uniform3fv(u.board, o.board); gl.uniform3fv(u.sign, o.ink); gl.uniform1f(u.seen, o.seen); show(paint, pieces[o.piece], place(o), dented(o)) }
    letter.style.transform = `translateY(calc(${(-K.up * 1387 / K.y).toFixed(2)} * var(--k))) rotate(${K.lean.toFixed(2)}deg) scale(${K.wide.toFixed(3)}, ${K.tall.toFixed(3)})`
    tin.style.transform = `scale(${(1 + .014 * beat()).toFixed(4)}, ${(1 - .022 * beat()).toFixed(4)})`
  }
  canvas.className = 'bodies'
  valley.append(canvas)
  draw()

  let run, last
  const loop = (now) => { run = requestAnimationFrame(loop); const h = min(.034, (now - (last ?? now)) / 1000); last = now; if (h) { world(Math.round(h / H) * H); draw() } }
  return {
    play(on) { cancelAnimationFrame(run); last = undefined; if (on) run = requestAnimationFrame(loop) },
    knock({ clientX, clientY }) { // a tap makes what lies there hop
      const box = canvas.getBoundingClientRect(), u = VIEW[0] + (clientX - box.left) / box.width * VIEW[2], v = VIEW[1] + (clientY - box.top) / box.height * VIEW[3]
      const y = clamp(1387 * 7.2 / max(40, v - 300), 26, 48); stamp((u - 624) / 1387 * y, y, 7)
    },
    step(h) { for (let t = 0; t < h; t += 1 / 60) world(1 / 60); draw() }, look: () => ({ bodies, act, K })
  }
}
