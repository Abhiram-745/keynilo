/* Two people on a sofa. He tells her what happened, she listens, and has some of her tea. */
import { Scene, brush, curve, fade, fill, hump } from './rig.mjs'
import { arm, dark, green, hand, lime, mug, olive, person, steam, sun, wool } from './cast.mjs'

const LOOP = 10, scene = new Scene('A cup of tea with someone', 880, 427, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const tells = (t) => hump(t, .5, .9, 4.3, 4.8), asks = (t) => hump(t, 8.2, 8.5, 9.2, 9.6), sip = (t) => hump(t, 5, 5.9, 6.7, 7.6), nods = (t) => hump(t, 2, 2.3, 3.6, 4)
const talk = (t) => Math.max(tells(t), asks(t)) * (.35 + .65 * Math.abs(Math.sin(t * 8.3) * Math.sin(t * 3.1 + 1)))
const seat = '#cfdcb4', back = '#dbe5c4', pale = '#e9efd6', edge = '#17401f'

scene.part('sofa', { shapes: [
  fill(back, curve([[48, 330, 1], [54, 270], [68, 232], [92, 214], [130, 207], [300, 206], [440, 208], [600, 205], [770, 207], [800, 214], [818, 240], [826, 290], [826, 427, 1], [48, 427, 1]])),
  fade(seat, [440, 420], [440, 260], curve([[60, 260, 1], [820, 260, 1], [826, 427, 1], [48, 427, 1]]), false, 1),
  fade('#f0f4e0', [440, 204], [440, 226], curve([[70, 232], [92, 214], [130, 207], [300, 206], [440, 208], [600, 205], [770, 207], [800, 214], [812, 236], [440, 232]]), false, .9),
] })
const body = (name, x, n) => scene.part(name, { joint: [x, 400], at: (t) => [0, 1.3 * wave(t, 3, n)] })
body('boy, body', 220, 0)
body('gran, body', 620, .4)

/* The teenager */
const b = person(scene, 'boy', { at: [262, 177], high: 122, parent: 'boy, body', loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2) + 4 * tells(t) * Math.sin(t * 3.1) - 2 * sip(t) + 3 * asks(t), look: (t) => [4 * tells(t) + 3 - 2 * sip(t), -1 + 2 * sip(t)], brow: (t) => 5 * tells(t) * Math.abs(Math.sin(t * 1.9)) + 7 * asks(t), talk, smile: () => 1, blinks: [.4, 2.7, 4.9, 7.8] } })
b.dressed()
const say = (t) => { const k = Math.max(tells(t), asks(t)); return [k * 12 * Math.sin(t * 3.1 + .5) - 6 * (1 - k), k * 9 * Math.sin(t * 4.4) + 14 * (1 - k)] }
const right = arm(scene, 'boy, far arm', { parent: 'boy, body', shoulder: [318, 236], elbow: [333, 348], wrist: [362, 262], go: say, width: [58, 48, 30], sleeve: 'short', stripe: lime })
right.upper()
right.lower()
hand(scene, 'boy, far hand', 'offer', { parent: 'boy, far arm, lower', at: [361, 262], long: 88, turn: (t) => 7 * tells(t) * Math.sin(t * 4.4 - .5) })
scene.part('boy, legs', { shapes: [
  fill(dark, curve([[280, 380], [320, 356], [360, 345], [388, 350], [408, 372], [420, 405], [424, 427, 1], [230, 427, 1]])), fade(olive, [390, 344], [378, 366], curve([[320, 356], [360, 345], [388, 350], [408, 372], [390, 372], [350, 360]]), false, .5),
  fill(green, curve([[123, 427, 1], [128, 400], [150, 385], [190, 366], [225, 353], [255, 351], [278, 362], [290, 385], [296, 427, 1]])), fade(olive, [205, 354], [222, 382], curve([[140, 392], [190, 366], [225, 353], [255, 351], [274, 360], [230, 370], [160, 402]]), false, .8),
] })
const own = (t) => [1.5 * wave(t, 2, .2), 2.2 * wave(t, 3)]
scene.part('boy, cup', { parent: 'boy, body', joint: [284, 300], at: own })
steam(scene, 'steam, left', { parent: 'boy, cup', at: [282, 262], loop: LOOP })
scene.part('boy, mug', { parent: 'boy, cup', shapes: mug(283, 271, 54, 61) })
const left = arm(scene, 'boy, near arm', { parent: 'boy, body', shoulder: [154, 246], elbow: [142, 362], wrist: [216, 325], go: own, width: [70, 54, 40], sleeve: 'short', stripe: lime })
left.upper()
left.lower()
hand(scene, 'boy, near hand', 'grip', { parent: 'boy, near arm, lower', at: [214, 325], long: 56, angle: 0 })

/* The grandmother */
const idle = (t) => [1.5 * wave(t, 2, .6), 2 * wave(t, 3, .5)]
const drink = (t) => [10 * sip(t) + idle(t)[0], -104 * sip(t) + idle(t)[1]]
const g = person(scene, 'gran', { at: [612, 192], high: 142, left: true, parent: 'gran, body', loop: LOOP, act: {
  turn: (t) => 1.4 * wave(t, 2, .5) - 5 * nods(t) * Math.max(0, Math.sin(t * 7)) + 5 * sip(t) - 3 * asks(t), look: (t) => [-3.5 * (1 - sip(t)), 1 + 4 * sip(t)], brow: (t) => 5 * nods(t) + 6 * sip(t) + 5 * asks(t), smile: (t) => 1 + .3 * asks(t) - .7 * sip(t), shut: (t) => hump(t, 5.9, 6.1, 6.6, 6.8), blinks: [1.3, 3.8, 7.9, 9.7] } })
g.dressed()
scene.part('gran, legs', { shapes: [
  fill(dark, curve([[436, 427, 1], [442, 402], [456, 380], [480, 362], [510, 356], [545, 358], [590, 372], [610, 427, 1]])), fade(olive, [474, 356], [486, 376], curve([[442, 402], [456, 380], [480, 362], [510, 356], [545, 358], [500, 368], [462, 392]]), false, .8),
  fill(green, curve([[544, 427, 1], [552, 395], [564, 370], [585, 357], [612, 356], [645, 368], [690, 384], [708, 400], [720, 427, 1]])), fade(olive, [580, 352], [592, 376], curve([[552, 395], [564, 370], [585, 357], [612, 356], [645, 368], [600, 370], [570, 392]]), false, .8),
] })
scene.part('gran, cup', { parent: 'gran, body', joint: [576, 305], at: drink, turn: (t) => 9 * sip(t) })
steam(scene, 'steam, right', { parent: 'gran, cup', at: [575, 266], loop: LOOP })
scene.part('gran, mug', { parent: 'gran, cup', shapes: mug(576, 277, 56, 61, 1) })
const far = arm(scene, 'gran, far arm', { parent: 'gran, body', shoulder: [522, 246], elbow: [488, 336], wrist: [530, 330], go: (t) => [idle(t)[0], idle(t)[1] + 16 * sip(t)], width: [64, 58, 42], colour: wool, low: '#386a16', fold: -1, light: [sun, [478, 284], [494, 288]] })
far.upper()
far.lower()
hand(scene, 'gran, far hand', 'grip', { parent: 'gran, far arm, lower', at: [526, 330], long: 40, angle: 8 })
const near = arm(scene, 'gran, near arm', { parent: 'gran, body', shoulder: [728, 252], elbow: [722, 352], wrist: [640, 334], go: drink, width: [72, 66, 44], colour: wool, low: '#386a16', fold: 1 })
near.upper()
near.lower()
hand(scene, 'gran, near hand', 'grip', { parent: 'gran, near arm, lower', at: [642, 332], long: 52, flip: true, angle: -4, turn: (t) => -.8 * near.fore(t) })
/* The sofa's arms are in front. */
const rest = (s) => (list) => list.map(([x, y, c]) => [s > 0 ? x : 880 - x, y, c])
for (const s of [1, -1]) {
  const p = rest(s)
  scene.part(`arm of the sofa ${s}`, { shapes: [
    fill(pale, curve(p([[8, 350], [14, 326], [28, 310], [52, 301], [78, 304], [98, 320], [108, 345], [112, 380], [112, 427, 1], [30, 427, 1], [16, 418], [9, 396]]))), fade(seat, [s > 0 ? 60 : 820, 440], [s > 0 ? 60 : 820, 330], curve(p([[14, 330], [104, 330], [112, 427, 1], [30, 427, 1], [16, 418], [9, 396]])), false, 1),
    fill(edge, brush(p([[50, 299], [74, 300], [96, 314], [108, 340], [113, 375], [113, 427]]), 4.4, [.2, 1])),
  ] })
}
export default scene
