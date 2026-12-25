/* Shapes and movements that several characters share. */
import { curve } from './rig.mjs'

/* A shape with round corners */
export function rounded(points, r) {
  const K = .5523, i = [], o = [], v = []
  points.forEach(([x, y], k) => {
    const a = points[(k - 1 + points.length) % points.length], b = points[(k + 1) % points.length]
    const to = ([p, q]) => { const d = Math.hypot(p - x, q - y), s = Math.min(r, d / 2); return [(p - x) / d * s, (q - y) / d * s] }
    const u = to(a), w = to(b)
    v.push([x + u[0], y + u[1]], [x + w[0], y + w[1]])
    i.push([0, 0], [-w[0] * K, -w[1] * K])
    o.push([-u[0] * K, -u[1] * K], [0, 0])
  })
  return { i, o, v, c: true }
}
/* Something flat that leans, such as a phone: a goes across and b goes down, both from 0 to 1. */
export const plane = ([x, y], [ax, ay], [bx, by]) => (a, b) => [x + a * ax + b * bx, y + a * ay + b * by]
export const slabOn = (at) => (a, b, c, d, r) => rounded([at(a, b), at(c, b), at(c, d), at(a, d)], r)
export const move = (points, x, y) => points.map(([a, b, c]) => [a + x, b + y, c])
export const turn = ([x, y], [cx, cy], deg) => { const r = deg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r); return [cx + (x - cx) * c - (y - cy) * s, cy + (x - cx) * s + (y - cy) * c] }
/* Springs from 0 to 1, a little past it, and back. */
export const pop = (from) => (t) => { const s = t - from; return s <= 0 ? 0 : 1 - Math.exp(-11 * s) * Math.cos(13 * s) }
export const shield = ([x, y], k = 1) => curve([[0, -13, 1], [6, -9.5], [11, -8.5, 1], [11, 0], [7, 8.5], [0, 13.5, 1], [-7, 8.5], [-11, 0], [-11, -8.5, 1], [-6, -9.5]].map(([a, b, c]) => [a * k + x, b * k + y, c]))
/* The same outline the other way round: put after a shape, it cuts a hole in it. */
export const hole = ({ i, o, v }) => ({ c: true, v: [...v].reverse(), i: [...o].reverse(), o: [...i].reverse() })
/* A closed line of even width, such as the rim of a pair of glasses: two outlines for one fill. */
export function loop(points, width) {
  const n = points.length, along = points.map(([x, y], k) => {
    const a = points[(k - 1 + n) % n], b = points[(k + 1) % n], d = Math.hypot(b[0] - a[0], b[1] - a[1])
    return [x, y, -(b[1] - a[1]) / d * width / 2, (b[0] - a[0]) / d * width / 2]
  })
  const area = points.reduce((s, [x, y], k) => { const [p, q] = points[(k + 1) % n]; return s + x * q - p * y }, 0), side = Math.sign(area)
  return [curve(along.map(([x, y, p, q]) => [x - side * p, y - side * q])), hole(curve(along.map(([x, y, p, q]) => [x + side * p, y + side * q])))]
}
