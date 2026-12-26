/* Things that stand around in the pictures. */
import { brush, curve, fade, fill, oval } from './rig.mjs'
import { hole, rounded } from './draw.mjs'

export const wood = '#d58a43', woodLow = '#a85c28', woodDark = '#7d4220', screen = '#fbedd2', phoneBody = '#12301c'
/* A shape with straight sides */
export const flat = (...points) => curve(points.map(([x, y]) => [x, y, 1]))
export const box = (x, y, p, q, r = 6) => rounded([[x, y], [p, y], [p, q], [x, q]], r)
export const leg = (x, y, p, q, a, b, colour = woodDark) => { const d = Math.hypot(p - x, q - y), nx = -(q - y) / d / 2, ny = (p - x) / d / 2; return fill(colour, rounded([[x + nx * a, y + ny * a], [p + nx * b, q + ny * b], [p - nx * b, q - ny * b], [x - nx * a, y - ny * a]], 4)) }
/* A round table, seen a little from above */
export const table = (x, y, rx, ry, thick, top = wood, side = woodLow) => [
  fill(side, curve([[x - rx, y, 1], [x + rx, y, 1], [x + rx * .985, y + thick * .9], [x + rx * .72, y + thick + ry * .66], [x, y + thick + ry], [x - rx * .72, y + thick + ry * .66], [x - rx * .985, y + thick * .9]])),
  fill(top, oval(x, y, rx, ry)), fade('#e9ab62', [x - rx, y - ry], [x, y + ry * .4], oval(x, y, rx, ry), false, .55),
  fill('#b9712f', ...[[-.72, -.1, .22], [-.2, -.55, .2], [.35, .35, .24], [-.45, .5, .2], [.5, -.35, .18]].map(([a, b, l]) => brush([[x + a * rx, y + b * ry], [x + (a + l / 2) * rx, y + b * ry + 1], [x + (a + l) * rx, y + b * ry]], 2.2, [.1, .1]))),
]
/* A phone that lies there. Four corners, starting at the far left one and going round like a clock. */
export const lying = (corners, { thick = 9, light = screen, r = 9, rim = .1 } = {}) => {
  const [a, b, c, d] = corners, mid = [0, 1].map((k) => (a[k] + b[k] + c[k] + d[k]) / 4), inner = corners.map((p) => p.map((n, k) => n + (mid[k] - n) * rim * 1.5))
  return [fill('#08180e', rounded(corners.map(([x, y]) => [x, y + thick]), r), rounded([d, c, [c[0], c[1] + thick], [d[0], d[1] + thick]], 2)), fill(phoneBody, rounded(corners, r)), fill(light, rounded(inner, r * .5))]
}
export const teapot = (x, y, k = 1, side = 1, colour = '#fbc766', low = '#e09f3a') => {
  const p = (list) => list.map(([a, b, c]) => [x + side * a * k, y + b * k, c])
  const body = curve(p([[-34, -36], [-44, -14], [-38, 14], [-24, 28], [0, 31], [24, 28], [38, 14], [44, -14], [34, -36], [0, -40]]))
  return [fill(low, brush(p([[-36, -26], [-62, -28], [-62, 4], [-36, 10]]), 11 * k, [1, 1])), fill(colour, curve(p([[34, 8, 1], [52, -4], [58, -24], [68, -31, 1], [55, -36], [46, -24], [36, -16, 1]]))), fill(colour, body), fade(low, [x + side * 42 * k, y + 20 * k], [x, y - 6 * k], body, false, .8), fill(low, brush(p([[-34, -34], [0, -28], [34, -34]]), 4 * k, [.6, .6])), fill(colour, curve(p([[-31, -37, 1], [-22, -47], [0, -51], [22, -47], [31, -37, 1], [0, -32]]))), fill(low, oval(x, y - 56 * k, 7 * k, 7 * k))]
}
/* A closed ring, such as a handle */
export const ring = (x, y, rx, ry, w) => [oval(x, y, rx, ry), hole(oval(x, y, rx - w, ry - w))]
