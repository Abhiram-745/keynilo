/* Acting: movements with weight. A loop is one small story, told with steps that swing a little past their goal and settle.
   Everything here repeats without a seam: what still swings at the end of a loop goes on at its start. */
import { brush, curve, fill, oval } from './rig.mjs'

/* From 0 to 1. first: seconds until it gets there; over: how far it swings past (0 = not at all). */
const swing = (s, first, over) => {
  if (s <= 0) return 0
  if (!over) { const x = Math.min(1, s / first); return x * x * x * (10 - 15 * x + 6 * x * x) }
  const a = -Math.log(over) / first, w = Math.PI / first
  return 1 - Math.exp(-a * s) * (Math.cos(w * s) + a / w * Math.sin(w * s))
}
/* The website wants its people quiet and the app wants them lively: build.mjs sets `calm` before it loads a scene that both play. */
export const mood = { calm: false }
/* much: how large the movements of a story are. People who only stir a little (below 1) also take their time, and neither shake nor laugh out loud. */
export const stage = (LOOP, much = 1) => {
  const wrap = (t) => (t % LOOP + LOOP) % LOOP
  /* A story in steps: [when, value, seconds, over]. It begins and ends at `rest`. */
  const full = (rest, ...steps) => {
    let last = rest
    const list = steps.map(([at, value, first = .4, over = 0]) => { const by = value - last; last = value; return { at, by, first, over } })
    if (Math.abs(last - rest) > 1e-6) list.push({ at: LOOP - .5, by: rest - last, first: .5, over: 0 })
    return (time) => { const t = wrap(time); return list.reduce((sum, { at, by, first, over }) => sum + by * (swing(t - at, first, over) + swing(t - at + LOOP, first, over) - 1), rest) }
  }
  const story = (rest, ...steps) => much === 1 ? full(rest, ...steps) : full(rest, ...steps.map(([at, value, first = .4, over = 0]) => [at, rest + (value - rest) * much, first * 1.8, over / 3]))
  /* The same movement a moment later: the body after the hand, the hair after the head. */
  const later = (f, by) => (t) => f(t - by)
  /* How much something soft trails behind what it hangs on, in the same unit. */
  const trail = (f, by, much = 1) => (t) => much * (f(t - by) - f(t))
  const wave = (t, times, shift = 0) => Math.sin((t / LOOP * times + shift) * 2 * Math.PI)
  /* Laughter: quick shakes, each weaker than the one before. */
  const giggle = (from, count, every = .17, fade = .86) => (time) => {
    const t = wrap(time) - from, k = Math.floor(t / every)
    return much < 1 || t < 0 || k >= count ? 0 : fade ** k * Math.sin((t / every - k) * Math.PI) ** 2
  }
  /* A phone that buzzes */
  const buzz = (...times) => (time) => { const t = wrap(time); return much < 1 ? 0 : times.reduce((s, at) => s + (t > at && t < at + .34 ? Math.sin((t - at) / .34 * Math.PI) * Math.sin((t - at) * 82) : 0), 0) }
  return { wrap, story, full, later, trail, wave, giggle, buzz }
}
export const sum = (...list) => (t) => list.reduce((s, f) => s + f(t), 0)
export const clamp = (n, low = 0, high = 1) => Math.min(high, Math.max(low, n))

/* A head that turns: what is nearer to us moves further. look gives [x, y] from about -1 to 1. */
export const turning = (look, x = 10, y = 8) => (depth) => (t) => { const [a, b] = look(t); return [a * x * depth, b * y * depth] }

/* A face with feelings. part draws on the head; joy says how glad (0 to 1), with eyes that close into arcs; open says how far the mouth is open. */
export const eye = (part, name, [x, y, rx, ry, lean = 0], { at, blink, joy = () => 0, wide = () => 0, ink, arc = 1 }) => {
  const shut = (t) => clamp((joy(t) - .55) / .25)
  part(name, { joint: [x, y], at, size: (t) => { const lid = clamp(1 - blink(t) - .5 * clamp(joy(t) / .55) + .16 * wide(t), .12, 1.3); return [(100 + 8 * blink(t) + 9 * wide(t)) * (shut(t) > .5 ? 0 : 1), 100 * lid] }, shapes: [fill(ink, oval(x, y, rx, ry, lean))] })
  const w = rx * 1.75 * arc, h = ry * .95 * arc, turn = ([a, b]) => [x + a * Math.cos(lean) - b * Math.sin(lean), y + a * Math.sin(lean) + b * Math.cos(lean)]
  part(`${name}, glad`, { joint: [x, y], at, size: (t) => shut(t) > .5 ? [100, 55 + 45 * clamp(joy(t))] : [0, 0], shapes: [fill(ink, brush([[-w, h * .5], [-w * .55, -h * .28], [0, -h * .52], [w * .55, -h * .28], [w, h * .5]].map(turn), rx * .82, [.7, .7]))] })
}
/* A mouth that opens from a smiling line: teeth above, tongue below. line: three to five points of the smile. deep: how far it opens. */
export const mouth = (part, name, line, { at, open, ink, tongue = '#d9563a', teeth = '#fff4e2', deep, size = () => [100, 100], width }) => {
  const [a, b] = [line[0], line.at(-1)], cx = (a[0] + b[0]) / 2, cy = (a[1] + b[1]) / 2, mid = line[Math.floor(line.length / 2)]
  const ux = (b[0] - a[0]), uy = (b[1] - a[1]), wide = Math.hypot(ux, uy), across = [ux / wide, uy / wide], down = [-across[1], across[0]]
  const p = (s, d) => [cx + across[0] * wide * s + down[0] * d, cy + across[1] * wide * s + down[1] * d], sag = (mid[0] - cx) * down[0] + (mid[1] - cy) * down[1]
  part(name, { joint: [cx, cy], at, size: (t) => open(t) > .28 ? [0, 0] : size(t), shapes: [fill(ink, brush(line, width, [.75, .75]))] })
  const hole = curve([[...p(-.54, -1), 1], p(-.25, sag * .5), p(0, sag * .62), p(.25, sag * .5), [...p(.54, -1), 1], p(.46, deep * .5), p(.24, deep * .9), p(0, deep), p(-.24, deep * .9), p(-.46, deep * .5)])
  const joint = p(0, 0), more = { joint, at, size: (t) => open(t) > .28 ? [90 + 14 * clamp(open(t), 0, 1.2), 100 * clamp(open(t), .28, 1.25)] : [0, 0] }
  part(`${name}, open`, { ...more, shapes: [fill(ink, hole),
    fill(tongue, curve([p(-.27, deep * .8), p(-.12, deep * .58), p(.05, deep * .56), p(.2, deep * .64), p(.3, deep * .78), p(.2, deep * .9), p(0, deep * .97), p(-.2, deep * .9)])),
    fill(teeth, curve([[...p(-.45, sag * .14 + 1), 1], p(-.22, sag * .58), p(0, sag * .7), p(.22, sag * .58), [...p(.45, sag * .14 + 1), 1], p(.36, deep * .27), p(0, deep * .34), p(-.36, deep * .27)])),
  ] })
}

/* A body that is cut off below ends in one straight line, however it moves: draw it deeper than the picture and let the picture's edge cut it. */
export const cut = (scene, floor) => { scene.height = floor + 60; return scene }
