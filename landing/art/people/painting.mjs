/* A painting that was cut into parts by trace.py, ready to move. */
import { readFileSync } from 'node:fs'
import { FPS, Scene, ease, fade, fill, hump, oval } from './rig.mjs'

/* Light that the brush left as speckles at an edge (cream on grey hair, olive on dark green wool) turns into a hard patch
   once it is a clean shape, so it gets the colour that it lies on. */
const rgb = (c) => [1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16))
const calm = (shapes) => {
  if (!shapes.length) return shapes
  const base = shapes[0].c, [r, g, b] = rgb(base), grey = r > 185 && Math.max(r, g, b) - Math.min(r, g, b) < 34 && b > 170, wool = g > r + 20 && g > b + 15 && g < 85
  const speckle = ([x, y, z]) => grey ? x > r + 8 && y > 150 && z > 100 && x - z > 14 : wool && y > g + 6 && y > z + 34 && x > y - 38 && (Math.hypot(x - r, y - g, z - b) < 78 || (y > x && x > y - 30 && z < 62))
  return shapes.map((s, k) => k && speckle(rgb(s.c)) ? { ...s, c: base } : s)
}

/* room: how much space there is around the picture, for whatever leaves it: [left, top, right, bottom] */
export function painting(name, title, seconds, [left, top, right, bottom] = [0, 0, 0, 0]) {
  const read = (folder) => JSON.parse(readFileSync(new URL(`./${folder}/${name}.json`, import.meta.url), 'utf8'))
  const cut = read('cuts'), shapes = read('shapes'), scene = new Scene(title, cut.size[0] + left + right, cut.size[1] + top + bottom, seconds)
  scene.start = [left, top]
  const painted = (part) => { if (!shapes[part]) throw new Error(`${name} has no part ${part}`); return calm(shapes[part]).map(({ c, p }) => fill(c, ...p)) }
  /* Adds a part of the painting. over and under: more shapes, in front of the painted ones or behind them. */
  const part = (key, { from = key, over = [], under = [], ...how } = {}) => scene.part(key, { ...how, shapes: [...under, ...painted(from), ...over] })
  /* The blushes were taken out of the picture: they are soft. */
  const blush = (...which) => which.map((k) => { const [x, y, rx, ry, colour = '#dd4a22'] = cut.soft[k]; return fade(colour, [x, y], [x + rx * 1.15, y], oval(x, y, rx * 1.15, ry * 1.15), true, .72) })
  return { scene, part, blush, painted }
}

/* Parts of another painting, such as a face for a portrait. */
export const borrowed = (name, ...parts) => { const shapes = JSON.parse(readFileSync(new URL(`./shapes/${name}.json`, import.meta.url), 'utf8')); return parts.flatMap((part) => calm(shapes[part]).map(({ c, p }) => fill(c, ...p))) }

/* Time that starts again */
export const looped = (seconds) => {
  const wrap = (t) => (t % seconds + seconds) % seconds
  /* The same movement a moment later, and softer: what hangs on something follows it. */
  const late = (f, by) => (t) => f(wrap(t - by))
  const wave = (t, times, start = 0) => Math.sin((t / seconds * times + start) * 2 * Math.PI)
  const blink = (...when) => (t) => Math.max(0, ...when.map((s) => hump(t, s, s + .07, s + .09, s + .2)))
  return { wrap, late, wave, blink }
}
/* A knock at a certain moment that swings out. */
export const spring = (t, when, { much = 1, quick = 9, fade = 5 } = {}) => t < when ? 0 : much * Math.exp(-fade * (t - when)) * Math.sin(quick * (t - when))
/* A stiff arm between a joint that stays and a hand that goes somewhere: it turns, and the little that is missing it shifts. */
export const aim = (joint, wrist, go) => {
  const at = (t) => { const [x, y] = go(t), a = Math.atan2(wrist[1] - joint[1], wrist[0] - joint[0]), q = [wrist[0] + x - joint[0], wrist[1] + y - joint[1]], b = Math.atan2(q[1], q[0]), l = Math.hypot(wrist[0] - joint[0], wrist[1] - joint[1]); return { turn: ((b - a) * 180 / Math.PI + 540) % 360 - 180, at: [q[0] - Math.cos(b) * l, q[1] - Math.sin(b) * l] } }
  return { joint, turn: (t) => at(t).turn, at: (t) => at(t).at }
}
/* Where a point goes that turns around a centre. */
export const around = (centre, point, degrees) => { const a = degrees * Math.PI / 180, x = point[0] - centre[0], y = point[1] - centre[1]; return [x * Math.cos(a) - y * Math.sin(a) - x, x * Math.sin(a) + y * Math.cos(a) - y] }
/* What a face does. Every point is where that thing is in the picture; every motion is a function of time.
   gaze: where the eyes look, [x, y]. lift: how far the brows go up. lids: 1 is open. smile: how much wider the mouth is, in per cent. */
export function face(part, { of = '', head = 'head', eyes, brows, mouth, gaze = () => [0, 0], lift = () => 0, frown = () => 0, lids = () => 1, smile = () => 0, talk }) {
  const how = { parent: head }, sides = ['left', 'right']
  brows?.forEach((joint, k) => part(`${of}brow, ${sides[k]}`, { ...how, joint, at: (t) => { const [x, y] = gaze(t); return [x * .45, y * .3 - lift(t)] }, turn: (t) => (k ? -1 : 1) * frown(t) }))
  eyes?.forEach((joint, k) => part(`${of}eye, ${sides[k]}`, { ...how, joint, at: gaze, size: (t) => [100, Math.max(8, 100 * lids(t))] }))
  if (mouth) part(`${of}mouth`, { ...how, joint: mouth, at: (t) => { const [x, y] = gaze(t); return [x * .4, y * .25] }, size: (t) => [100 + smile(t), 100 + (talk ? talk(t) : smile(t) * .8)] })
}
/* A shift in the picture, seen by something inside a part that is turned and moved itself. */
export const inside = (joint, turn, at = () => [0, 0]) => (point, shift) => (t) => {
  const a = -turn(t) * Math.PI / 180, [u, v] = at(t), [p, q] = shift(t), x = point[0] + p - joint[0] - u, y = point[1] + q - joint[1] - v
  return [joint[0] + x * Math.cos(a) - y * Math.sin(a) - point[0], joint[1] + x * Math.sin(a) + y * Math.cos(a) - point[1]]
}
/* From one value to another through stops of [time, value]. Every stop is reached smoothly. */
export const steps = (...stops) => (t) => { let value = stops[0][1]; for (let k = 1; k < stops.length; k++) { const [a, p] = stops[k - 1], [b, q] = stops[k]; if (t >= b) value = q; else if (t > a) return p + (q - p) * ease((t - a) / (b - a)) } return value }
export { FPS }
