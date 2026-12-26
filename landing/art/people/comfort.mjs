/* Something unkind was sent. His mother has an arm around him, strokes his shoulder, and after a while he feels a little better. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, cream, creamLow, dark, green, hand, lime, line, lit, person, skin } from './cast.mjs'
import { flat, leg, lying, table, wood, woodLow } from './props.mjs'

const LOOP = 11, scene = new Scene('Not alone with it', 620, 655, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const stroke = (t) => hump(t, .4, 1, 5.6, 6.3) * Math.sin((t - .4) * 3.2), says = (t) => hump(t, 1.2, 1.4, 3.4, 3.7) * (.3 + .7 * Math.abs(Math.sin(t * 7.7) * Math.sin(t * 3)))
const better = (t) => ease((t - 5.4) / 1.2) * (1 - ease((t - 9.6) / 1.1)), upTo = (t) => hump(t, 6, 6.6, 8.6, 9.4), lean = (t) => hump(t, .6, 1.4, 8.8, 10.2)

scene.part('bench', { shapes: [leg(80, 580, 72, 660, 30, 26, woodLow), leg(540, 580, 536, 660, 28, 24, woodLow), leg(584, 575, 598, 660, 26, 22), fill(woodLow, flat([22, 590], [560, 590], [618, 554], [618, 580], [562, 614], [22, 614])), fill(wood, flat([22, 588], [70, 554], [618, 552], [562, 590]))] })
scene.part('mum, body', { joint: [200, 560], at: (t) => [0, 1.5 * wave(t, 3)], turn: (t) => .8 * lean(t) })
scene.part('boy, body', { joint: [450, 560], at: (t) => [0, 1.5 * wave(t, 3, .3) + 1.5 - 3 * better(t)], turn: (t) => -.8 * lean(t) })
const m = person(scene, 'mum', { at: [226, 250], high: 142, to: 580, parent: 'mum, body', loop: LOOP, act: {
  turn: (t) => 1.1 * wave(t, 2) + 4 + 3 * lean(t) - 2 * better(t), look: (t) => [4, 4], brow: (t) => 2 + 2 * better(t), worry: (t) => 6 * (1 - better(t)), smile: (t) => .75 + .3 * better(t), talk: says, blinks: [.9, 4, 6.4, 9.2] } })
const b = person(scene, 'boy', { at: [440, 281], high: 144, to: 560, left: true, parent: 'boy, body', loop: LOOP, act: {
  turn: (t) => -5 + 1.2 * wave(t, 2, .4) + 5 * better(t) + 2 * upTo(t), look: (t) => [-2 - 2 * upTo(t), 5 - 9 * upTo(t)], brow: (t) => 2 + 3 * upTo(t), worry: (t) => 15 - 9 * better(t), smile: (t) => -.65 + 1.3 * better(t), blinks: [1.6, 3.2, 5.6, 8.4, 10.3] } })
scene.part('legs', { shapes: [fill(green, curve([[150, 660, 1], [140, 600], [160, 556], [300, 556, 1], [300, 660, 1]])), fill(dark, curve([[296, 660, 1], [296, 580], [330, 540], [470, 520], [548, 530], [560, 560], [540, 590], [480, 610], [478, 660, 1]])), fill('#1b3a2c', curve([[390, 660, 1], [384, 600], [420, 550], [480, 530], [548, 530], [562, 560], [540, 590], [480, 610], [478, 660, 1]]))] })
/* Her arm around him goes behind his back. */
m.dressed()
scene.part('mum, arm behind him', { parent: 'mum, body', shapes: [fill(cream, curve([[250, 262], [300, 268], [350, 290], [360, 340], [330, 400], [290, 410], [262, 350]])), fade('#e2cda6', [340, 380], [300, 310], curve([[262, 350], [320, 280], [350, 290], [360, 340], [330, 400], [290, 410]]), false, .8)] })
const bFar = arm(scene, 'boy, far arm', { parent: 'boy, body', shoulder: [338, 350], elbow: [326, 456], wrist: [350, 520], width: [76, 58, 44], sleeve: 'short', stripe: lime })
b.dressed()
bFar.upper()
bFar.lower()
/* Only her fingers show, over his shoulder. */
scene.part('mum, hand on his shoulder', { parent: 'boy, body', joint: [505, 268], at: (t) => [3 * stroke(t), 3 + 5 * stroke(t)], turn: (t) => 5 * stroke(t), shapes: [
  fill(skin, curve([[482, 262], [500, 255], [518, 257], [534, 270], [546, 282], [555, 296], [555, 307], [548, 308], [544, 311], [536, 312], [530, 306], [523, 307], [513, 304], [508, 294], [505, 282], [495, 274]])), fade(lit, [530, 256], [520, 276], curve([[482, 262], [500, 255], [518, 257], [534, 270], [546, 282], [530, 280], [505, 268]]), false, .7),
  fill(line, brush([[508, 275], [516, 288], [523, 305]], 2.6, [.2, .5]), brush([[520, 273], [530, 286], [537, 308]], 2.6, [.2, .5]), brush([[531, 276], [541, 288], [548, 304]], 2.6, [.2, .5])),
] })
const bNear = arm(scene, 'boy, near arm', { parent: 'boy, body', shoulder: [540, 344], elbow: [546, 452], wrist: [456, 520], width: [82, 62, 46], sleeve: 'short', stripe: lime })
bNear.upper()
bNear.lower()
scene.part('table', { shapes: [leg(90, 540, 66, 660, 32, 28, woodLow), leg(400, 540, 424, 660, 32, 28, woodLow), ...table(230, 505, 226, 46, 24), fill('#b9712f', oval(190, 484, 100, 10), oval(214, 540, 66, 12))] })
scene.part('phone', { shapes: lying([[150, 530], [200, 512], [276, 530], [230, 552]], { thick: 9, light: '#8b9c86' }) })
const go = (t) => [2 * wave(t, 2), 1.5 * wave(t, 3)]
const near = arm(scene, 'mum, near arm', { parent: 'mum, body', shoulder: [126, 326], elbow: [112, 462], wrist: [262, 476], go, width: [96, 86, 58], colour: cream, low: creamLow, fold: -1, light: ['#fff6dc', [80, 370], [102, 374]] })
near.upper()
near.lower()
hand(scene, 'mum, near hand', 'rest', { parent: 'mum, near arm, lower', at: [260, 477], long: 112, angle: 2, turn: (t) => 2.5 * stroke(t) })
export default scene
