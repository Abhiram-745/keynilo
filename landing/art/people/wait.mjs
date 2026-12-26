/* The teenager doesn't answer yet. One hand stays on the phone, the other says: wait. He breathes in and out. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, dark, hand, lime, person } from './cast.mjs'
import { lying } from './props.mjs'

const LOOP = 10, scene = new Scene('Wait a moment', 552, 600, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
/* Two slow breaths in every round */
const air = (t) => .5 - .5 * Math.cos(t / LOOP * 4 * Math.PI)
const calm = (t) => ease((t - 5.6) / 1.4) * (1 - ease((t - 9) / .9)), out = (t) => hump(t, 6.2, 6.7, 8.6, 9.3)

scene.part('table, edge', { shapes: [fill('#d9c294', curve([[0, 497, 1], [536, 497, 1], [528, 526], [492, 560], [420, 588], [320, 603], [240, 603], [140, 590], [50, 562], [10, 528]])), fill(dark, brush([[0, 497], [268, 497], [536, 497]], 4, [1, 1]))] })
scene.part('body', { joint: [230, 500], at: (t) => [0, 2.5 - 6 * air(t)], size: (t) => [100 + 1 * air(t), 100 + .8 * air(t)] })
const b = person(scene, 'boy', { at: [238, 236], high: 166, to: 498, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1.2 * wave(t, 1) - 3 * air(t) + 2 * out(t) - 2 * hump(t, 2, 2.4, 4, 4.6), shift: (t) => [0, -2 * air(t)], look: (t) => [3, 4 - 5 * hump(t, 2, 2.4, 4, 4.6)], brow: (t) => 2 + 3 * out(t), worry: (t) => 9 * (1 - calm(t)), smile: (t) => -.42 + 1.1 * calm(t), shut: (t) => out(t) * .92, blinks: [1, 3, 5] } })
const go = (t) => [4 * wave(t, 1) - 10 * calm(t), -16 * air(t) + 34 * calm(t)]
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [352, 324], elbow: [408, 456], wrist: [466, 356], go, width: [92, 76, 50], sleeve: 'short', stripe: lime })
b.dressed()
far.upper()
far.lower()
scene.part('fold', { parent: 'far arm, lower', shapes: [fill('#7a2f10', brush([[388, 450], [390, 432], [400, 412], [408, 402]], 3.6, [.1, .1]))] })
hand(scene, 'far hand', 'open', { parent: 'far arm, lower', at: [467, 352], long: 124, flip: true, angle: 2, turn: (t) => -.6 * far.fore(t) + 2 * wave(t, 3) })
scene.part('table', { shapes: [fill('#f8e9cc', curve([[2, 499, 1], [534, 499, 1], [524, 524], [488, 554], [416, 580], [320, 594], [240, 594], [144, 582], [52, 556], [14, 526]])), fade('#fff8e6', [268, 498], [268, 560], curve([[2, 499, 1], [534, 499, 1], [524, 524], [488, 554], [52, 556], [14, 526]]), false, .9), fill('#dfc79a', oval(130, 520, 104, 13), oval(394, 510, 56, 8), oval(330, 566, 84, 14))] })
scene.part('phone', { shapes: lying([[238, 528], [306, 510], [406, 548], [338, 568]], { thick: 11 }) })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [98, 324], elbow: [78, 466], wrist: [224, 492], go: (t) => [0, -1.5 + 5 * air(t)], width: [104, 80, 54], sleeve: 'short', stripe: lime })
near.upper()
near.lower()
scene.part('near fold', { parent: 'near arm, lower', shapes: [fill('#7a2f10', brush([[92, 452], [110, 448], [130, 453]], 3.6, [.1, .1]))] })
hand(scene, 'near hand', 'rest', { parent: 'near arm, lower', at: [222, 492], long: 122, angle: 12, turn: (t) => 1.5 * wave(t, 2) })
scene.start = [8, 0]
export default scene
