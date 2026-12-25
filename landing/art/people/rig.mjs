/* A small kit to draw a character in parts and write it as a Lottie file.
   Every part is drawn in the coordinates of the whole picture, so a joint is simply a point in it. */
export const FPS = 60, PAD = 60
const round = (n) => Math.round(n * 100) / 100

/* A smooth line through points. A point with a third value is a corner. */
export function curve(points, closed = true) {
  const n = points.length, i = [], o = [], v = []
  points.forEach(([x, y, corner], k) => {
    const a = points[(k - 1 + n) % n], b = points[(k + 1) % n], end = !closed && (k === 0 || k === n - 1)
    const before = Math.hypot(x - a[0], y - a[1]), after = Math.hypot(b[0] - x, b[1] - y), all = before + after || 1
    const tx = (b[0] - a[0]) / all, ty = (b[1] - a[1]) / all, flat = corner || end
    v.push([round(x), round(y)])
    i.push(flat ? [0, 0] : [round(-tx * before / 3), round(-ty * before / 3)])
    o.push(flat ? [0, 0] : [round(tx * after / 3), round(ty * after / 3)])
  })
  return { i, o, v, c: closed }
}
/* A brush line: thick in the middle, thin at the ends. */
export function brush(points, width, [from, to] = [.35, .35]) {
  const path = curve(points, false), dense = []
  for (let k = 0; k < points.length - 1; k++) for (let s = 0; s < 6; s++) dense.push(bezier(path, k, s / 6))
  dense.push(points.at(-1))
  const left = [], right = [], last = dense.length - 1
  dense.forEach(([x, y], k) => {
    const a = dense[Math.max(0, k - 1)], b = dense[Math.min(last, k + 1)], d = Math.hypot(b[0] - a[0], b[1] - a[1]) || 1, f = k / last
    const w = width / 2 * Math.min(1, from + (1 - from) * f * 4, to + (1 - to) * (1 - f) * 4), nx = -(b[1] - a[1]) / d * w, ny = (b[0] - a[0]) / d * w
    left.push([x + nx, y + ny])
    right.unshift([x - nx, y - ny])
  })
  const tip = (p, q, s) => { const d = Math.hypot(p[0] - q[0], p[1] - q[1]) || 1; return [p[0] + (p[0] - q[0]) / d * s, p[1] + (p[1] - q[1]) / d * s] }
  return curve([...left, tip(dense[last], dense[last - 1], width / 2 * to), ...right, tip(dense[0], dense[1], width / 2 * from)])
}
function bezier({ i, o, v }, k, t) {
  const u = 1 - t, p = [0, 1].map((d) => u ** 3 * v[k][d] + 3 * u * u * t * (v[k][d] + o[k][d]) + 3 * u * t * t * (v[k + 1][d] + i[k + 1][d]) + t ** 3 * v[k + 1][d])
  return p
}
export const oval = (x, y, rx, ry, turn = 0) => {
  const c = Math.cos(turn), s = Math.sin(turn), at = (a, b) => [round(a * c - b * s), round(a * s + b * c)], K = .5523
  return { c: true, v: [at(0, -ry), at(rx, 0), at(0, ry), at(-rx, 0)].map(([a, b]) => [round(a + x), round(b + y)]),
    o: [at(rx * K, 0), at(0, ry * K), at(-rx * K, 0), at(0, -ry * K)], i: [at(-rx * K, 0), at(0, -ry * K), at(rx * K, 0), at(0, ry * K)] }
}

const rgb = (hex) => [1, 3, 5].map((k) => round(parseInt(hex.slice(k, k + 2), 16) / 255 * 1000) / 1000)
const still = { ty: 'tr', p: { a: 0, k: [0, 0] }, a: { a: 0, k: [0, 0] }, s: { a: 0, k: [100, 100] }, r: { a: 0, k: 0 }, o: { a: 0, k: 100 } }
/* One colour over one or more paths. A path may also be a function of time that gives points. */
export const fill = (colour, ...paths) => ({ colour, paths, alpha: 100 })
export const see = (alpha, shape) => ({ ...shape, alpha })
/* A colour that fades out: from one point to another, or from a centre to an edge. */
export const fade = (colour, from, to, path, round = false, strength = 1) => ({ colour, paths: [path], alpha: 100, from, to, round, strength })

/* Samples a motion and keeps only the frames that matter. */
function keys(motion, frames, tolerance) {
  const at = Array.from({ length: frames + 1 }, (_, f) => [motion(f / FPS)].flat().map((n) => round(n)))
  const keep = new Set([0, frames]), cut = (a, b) => {
    let worst = 0, where = -1
    for (let f = a + 1; f < b; f++) {
      const off = Math.max(...at[f].map((n, d) => Math.abs(n - (at[a][d] + (at[b][d] - at[a][d]) * (f - a) / (b - a)))))
      if (off > worst) { worst = off; where = f }
    }
    if (worst > tolerance) { keep.add(where); cut(a, where); cut(where, b) }
  }
  cut(0, frames)
  const list = [...keep].sort((a, b) => a - b)
  if (list.length === 2 && at[0].every((n, d) => Math.abs(n - at[frames][d]) <= tolerance)) return { a: 0, k: at[0].length > 1 ? at[0] : at[0][0] }
  const many = at[0], low = at[0].length > 1 ? many.map(() => .667) : .667, high = at[0].length > 1 ? many.map(() => .333) : .333
  return { a: 1, k: list.map((f, k) => k === list.length - 1 ? { t: f, s: at[f] } : { t: f, s: at[f], i: { x: low, y: low }, o: { x: high, y: high } }) }
}

export class Scene {
  /* from: where the top left corner of the still picture lies in the drawing. With it, the file has PAD more on every side, so that nothing gets cut off. */
  constructor(name, width, height, seconds, from) {
    const more = from ? 2 * PAD : 0
    Object.assign(this, { name, width: width + more, height: height + more, frames: Math.round(seconds * FPS), layers: [], start: from ? from.map((n) => PAD - n) : [0, 0] })
  }
  /* joint: the point it turns around. at: where that point goes (a shift), turn: degrees, size: [x, y] in per cent. In front of all parts before it. */
  /* within: another part's settings. Only what lies inside its shapes is seen, like something behind a window. */
  part(name, { joint = [0, 0], parent, at, turn, size, alpha, shapes = [], within }) {
    this.layers.push({ name, joint, parent, at, turn, size, alpha, shapes, matte: within && { tt: 1 } })
    if (within) this.layers.push({ name: `${name}, window`, joint: [0, 0], shapes: [], ...within, matte: { td: 1 } })
    return this
  }
  json() {
    const { frames, start } = this, index = Object.fromEntries(this.layers.map(({ name }, k) => [name, this.layers.length - k]))
    const layers = this.layers.map(({ name, joint, parent, at, turn, size, alpha, shapes, matte }) => ({
      ddd: 0, ind: index[name], ty: shapes.length ? 4 : 3, nm: name, ...(parent && { parent: index[parent] }), sr: 1, ip: 0, op: frames, st: 0, bm: 0, ...matte,
      ks: {
        o: alpha ? keys(alpha, frames, .5) : { a: 0, k: 100 },
        r: turn ? keys(turn, frames, .04) : { a: 0, k: 0 },
        p: at ? keys((t) => { const [x, y] = at(t), home = parent ? [0, 0] : start; return [joint[0] + x + home[0], joint[1] + y + home[1]] }, frames, .12) : { a: 0, k: parent ? joint : [joint[0] + start[0], joint[1] + start[1]] },
        a: { a: 0, k: joint },
        s: size ? keys(size, frames, .1) : { a: 0, k: [100, 100] },
      },
      // Lottie draws the first shape on top.
      ...(shapes.length && { shapes: [...shapes].reverse().map((shape) => ({ ty: 'gr', it: [...shape.paths.map((ks) => ({ ty: 'sh', ks: { a: 0, k: ks } })), paint(shape), still] })) }),
    })).reverse()
    return { v: '5.9.0', fr: FPS, ip: 0, op: frames, w: this.width, h: this.height, nm: this.name, ddd: 0, assets: [], layers }
  }
}
function paint({ colour, alpha, from, to, round: radial, strength }) {
  if (!from) return { ty: 'fl', c: { a: 0, k: [...rgb(colour), 1] }, o: { a: 0, k: alpha }, r: 1 }
  const c = rgb(colour)
  return { ty: 'gf', o: { a: 0, k: alpha }, r: 1, t: radial ? 2 : 1, s: { a: 0, k: from }, e: { a: 0, k: to }, g: { p: 2, k: { a: 0, k: [0, ...c, 1, ...c, 0, strength, 1, 0] } } }
}

/* Motion */
export const ease = (x) => { x = Math.min(1, Math.max(0, x)); return x * x * (3 - 2 * x) }
export const hump = (t, from, up, down, to) => ease((t - from) / (up - from)) * (1 - ease((t - down) / (to - down)))
/* A smooth way through [time, value, speed]. */
export const path = (stops) => (t) => {
  if (t <= stops[0][0]) return stops[0][1]
  for (let k = 1; k < stops.length; k++) {
    const [a, p, u = 0] = stops[k - 1], [b, q, w = 0] = stops[k]
    if (t > b) continue
    const d = b - a, x = (t - a) / d
    return p * (1 + 2 * x) * (1 - x) ** 2 + u * d * x * (1 - x) ** 2 + q * x * x * (3 - 2 * x) + w * d * x * x * (x - 1)
  }
  return stops.at(-1)[1]
}
/* Two bones from a shoulder to a wrist: how far each turns from the drawn pose, and where the elbow goes. */
export function reach(shoulder, elbow, wrist, moved, target) {
  const a = Math.hypot(elbow[0] - shoulder[0], elbow[1] - shoulder[1]), b = Math.hypot(wrist[0] - elbow[0], wrist[1] - elbow[1])
  const dx = target[0] - moved[0], dy = target[1] - moved[1], d = Math.min(a + b - .5, Math.hypot(dx, dy))
  const side = Math.sign((wrist[0] - shoulder[0]) * (elbow[1] - shoulder[1]) - (wrist[1] - shoulder[1]) * (elbow[0] - shoulder[0]))
  const angle = Math.atan2(dy, dx) + side * Math.acos((a * a + d * d - b * b) / (2 * a * d))
  const e = [moved[0] + a * Math.cos(angle), moved[1] + a * Math.sin(angle)]
  const deg = (p, q) => Math.atan2(q[1] - p[1], q[0] - p[0]) * 180 / Math.PI, near = (n) => ((n + 540) % 360) - 180
  return { upper: near(deg(moved, e) - deg(shoulder, elbow)), fore: near(deg(e, target) - deg(elbow, wrist)), elbow: [e[0] - elbow[0], e[1] - elbow[1]] }
}

/* Turns that carry the far end of a stiff arm along with a shift. */
export const follow = (joint, end) => ([x, y]) => { const a = end[0] - joint[0], b = end[1] - joint[1]; return (a * y - b * x) / (a * a + b * b) * 180 / Math.PI }
/* Typing: when each tap comes, and with which hand (0 or 1). press gives 0 to 1. */
export function typing(bursts, every, seed = 1) {
  const taps = [], chance = (n) => { const x = Math.sin((n + seed) * 127.1) * 43758.5453; return x - Math.floor(x) }
  for (const [from, to] of bursts) for (let t = from, n = 0; t < to; n++) { taps.push([t, chance(taps.length) < .62 ? n % 2 : (n + 1) % 2]); t += every * (.8 + .5 * chance(taps.length + 50)) }
  const len = Math.min(every * .55, .13)
  return { taps, press: (t, hand) => Math.max(0, ...taps.filter(([, h]) => h === hand).map(([at]) => hump(t, at - len, at, at + .02, at + len * 1.5))), busy: (t) => Math.max(0, ...bursts.map(([a, b]) => hump(t, a - .3, a, b, b + .35))) }
}
export const blinking = (...times) => (t) => Math.max(0, ...times.map((at) => hump(t, at, at + .07, at + .09, at + .19)))
