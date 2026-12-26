/* The teenager shows a message to his grandfather, who looks, thinks, and nods: good that you asked. */
import { Scene, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, dark, hand, lime, olive, person, skin, under } from './cast.mjs'

const LOOP = 10, scene = new Scene('Show somebody', 760, 590, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const shows = (t) => ease((t - .4) / .9) * (1 - ease((t - 8.4) / 1.1)), asks = (t) => hump(t, 1, 1.2, 2.9, 3.2), thinks = (t) => hump(t, 2.2, 2.8, 5, 5.5), nods = (t) => hump(t, 5.4, 5.6, 7, 7.4), told = (t) => hump(t, 5.7, 5.9, 7.6, 7.9)
const chat = (t) => .3 + .7 * Math.abs(Math.sin(t * 8.1) * Math.sin(t * 3.3 + 1)), relief = (t) => ease((t - 6.2) / .8) * (1 - ease((t - 8.8) / .9))

scene.part('table, edge', { shapes: [fill('#dcc79c', curve([[2, 486, 1], [758, 486, 1], [742, 526], [684, 562], [560, 584], [400, 593], [240, 586], [110, 564], [34, 530]]))] })
scene.part('boy, body', { joint: [200, 480], at: (t) => [0, 1.5 * wave(t, 3)], turn: (t) => 1.2 * shows(t) - 1.2 * relief(t) })
scene.part('grandad, body', { joint: [590, 480], at: (t) => [0, 1.5 * wave(t, 3, .4)], turn: (t) => -1.6 * thinks(t) })
const b = person(scene, 'boy', { at: [208, 232], high: 162, to: 500, parent: 'boy, body', loop: LOOP, act: {
  turn: (t) => 1.4 * wave(t, 2) - 2 * asks(t) - 3 * relief(t), look: (t) => [4, 2 - 2 * asks(t) + 2 * thinks(t)], brow: (t) => 4 + 3 * asks(t), worry: (t) => 13 * (1 - relief(t)), smile: (t) => -.5 + 1.45 * relief(t), talk: (t) => asks(t) * chat(t) * .8, blinks: [.7, 3.4, 5.2, 7.8] } })
const g = person(scene, 'grandad', { at: [552, 244], high: 172, to: 500, left: true, parent: 'grandad, body', loop: LOOP, act: {
  turn: (t) => 1.3 * wave(t, 2, .4) - 5 * thinks(t) - 5 * nods(t) * Math.max(0, Math.sin(t * 9)), look: (t) => [-3 - 3 * thinks(t), 1 + 6 * Math.max(thinks(t), .5 * shows(t)) - 4 * nods(t)], brow: (t) => 5 * asks(t) - 2 * thinks(t) + 4 * nods(t), worry: (t) => -5 * thinks(t), smile: (t) => .75 - .5 * thinks(t) + .35 * relief(t), talk: (t) => told(t) * chat(t) * .7, blinks: [1.3, 4.1, 7.5, 9] } })
scene.part('boy, other arm', { parent: 'boy, body', shapes: [fill(skin, curve([[264, 420, 1], [306, 414, 1], [316, 450], [320, 500, 1], [264, 500, 1]])), fill(under, curve([[264, 426, 1], [306, 416, 1], [310, 432], [266, 446, 1]])), fill(dark, curve([[270, 300], [300, 320], [316, 370], [322, 414, 1], [290, 426], [262, 430, 1]]))] })
b.dressed()
g.dressed()
scene.part('table', { shapes: [fill('#f8ebd0', curve([[4, 488, 1], [756, 488, 1], [738, 522], [680, 554], [558, 576], [400, 584], [242, 578], [112, 556], [38, 526]])), fade('#fffaf0', [380, 486], [380, 556], curve([[4, 488, 1], [756, 488, 1], [738, 522], [680, 554], [112, 556], [38, 526]]), false, .9), fill('#e2cfa8', oval(170, 502, 92, 11), oval(420, 494, 44, 8), oval(600, 518, 130, 13))] })
/* His hand with the phone */
const go = (t) => [-12 - 30 * (1 - shows(t)) + 1.5 * wave(t, 2), 20 * (1 - shows(t)) + 2 * wave(t, 3)]
const near = arm(scene, 'boy, near arm', { parent: 'boy, body', shoulder: [92, 336], elbow: [136, 462], wrist: [284, 398], go, width: [104, 82, 50], sleeve: 'short', stripe: lime })
near.upper()
near.lower()
scene.part('boy, hold', { parent: 'boy, near arm, lower', joint: [284, 398], turn: (t) => -.7 * near.fore(t) - 4 * (1 - shows(t)) })
scene.part('phone', { parent: 'boy, hold', shapes: [fill('#0f2a18', curve([[304, 370, 1], [322, 288], [332, 274], [346, 271], [386, 272], [396, 278], [396, 292], [372, 372], [360, 384], [312, 384, 1]])), fill('#1f4d2d', curve([[322, 288], [332, 274], [346, 271], [386, 272], [396, 279], [386, 279], [346, 278], [334, 282]])), fill('#fcc51f', oval(341, 292, 5, 5))] })
hand(scene, 'boy, near hand', 'grip', { parent: 'boy, hold', at: [282, 398], long: 106, angle: -14 })
/* The grandfather rubs his chin. */
const rub = (t) => [-4 * Math.sin(t * 4) * thinks(t), 3 * Math.cos(t * 4) * thinks(t) + 1.2 * wave(t, 3)]
const far = arm(scene, 'grandad, far arm', { parent: 'grandad, body', shoulder: [496, 392], elbow: [430, 470], wrist: [470, 344], go: rub, width: [92, 84, 54], light: [olive, [388, 380], [410, 384]] })
far.upper()
far.lower()
hand(scene, 'grandad, far hand', 'grip', { parent: 'grandad, far arm, lower', at: [470, 346], long: 88, angle: -58, turn: (t) => -.5 * far.fore(t) })
const rest = arm(scene, 'grandad, near arm', { parent: 'grandad, body', shoulder: [668, 336], elbow: [682, 474], wrist: [566, 496], go: (t) => [1.5 * wave(t, 2, .4), 0], width: [100, 88, 58], fold: 1 })
rest.upper()
rest.lower()
hand(scene, 'grandad, near hand', 'rest', { parent: 'grandad, near arm, lower', at: [566, 496], long: 124, flip: true, angle: -8, turn: (t) => 3 * thinks(t) * Math.sin(t * 6) })
export default scene
