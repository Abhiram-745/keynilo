/* Two people at a table with tea. The phone between them says that it worked, and they are glad. */
import { Scene, brush, curve, fade, fill, hump, oval } from './rig.mjs'
import { pop } from './draw.mjs'
import { arm, cream, creamLow, hand, lime, mug, person, steam } from './cast.mjs'
import { lying, teapot, wood } from './props.mjs'

const LOOP = 9, scene = new Scene('Now you are connected', 854, 600, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const DONE = 1.6, yes = (t) => t < DONE ? 0 : pop(DONE)(t) * (1 - hump(t, 8, 8.3, 9, 9.5))
const sees = (t) => hump(t, 1.2, 1.6, 2.6, 3), glad = (t) => hump(t, 2.3, 2.8, 6.8, 7.6)
const his = (t) => hump(t, 2.9, 3.1, 4.3, 4.6), hers = (t) => hump(t, 4.9, 5.1, 6.4, 6.7), chat = (t) => .3 + .7 * Math.abs(Math.sin(t * 8.1) * Math.sin(t * 3.3 + 1))

scene.part('table, edge', { shapes: [fill('#b8763a', curve([[0, 470, 1], [854, 470, 1], [844, 508], [800, 552], [700, 584], [560, 598], [427, 601], [290, 598], [150, 582], [54, 550], [10, 508]]))] })
scene.part('boy, body', { joint: [230, 480], at: (t) => [0, 1.5 * wave(t, 3)] })
scene.part('mum, body', { joint: [620, 480], at: (t) => [0, 1.5 * wave(t, 3, .4)] })
const b = person(scene, 'boy', { at: [248, 236], high: 172, to: 500, parent: 'boy, body', loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2) + 6 * sees(t) - 3 * glad(t) + 2 * his(t) * Math.sin(t * 5), look: (t) => [4, 7 * sees(t)], brow: (t) => 6 * sees(t) + 4 * his(t), smile: (t) => 1 + .35 * glad(t), talk: (t) => his(t) * chat(t), blinks: [.6, 2.8, 5.4, 7.6] } })
const m = person(scene, 'mum', { at: [600, 249], high: 150, to: 500, left: true, parent: 'mum, body', loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2, .4) - 6 * sees(t) + 3 * glad(t) + 2 * hers(t) * Math.sin(t * 5), look: (t) => [-3, 6 * sees(t)], brow: (t) => 6 * sees(t) + 4 * hers(t), smile: (t) => 1 + .35 * glad(t), talk: (t) => hers(t) * chat(t), blinks: [.9, 3.1, 4.6, 7.9] } })
const still = (n) => (t) => [2 * wave(t, 2, n), 1.4 * wave(t, 3, n)]
const farBoy = arm(scene, 'boy, far arm', { parent: 'boy, body', shoulder: [358, 318], elbow: [384, 448], wrist: [270, 456], go: still(.2), width: [84, 66, 46], sleeve: 'short', stripe: lime })
b.dressed()
farBoy.upper()
const mumTop = arm(scene, 'mum, far arm', { parent: 'mum, body', shoulder: [512, 336], elbow: [492, 462], wrist: [596, 480], go: still(.5), width: [92, 88, 60], colour: cream, low: creamLow, light: ['#fff6dc', [456, 380], [478, 384]] })
m.dressed()
mumTop.upper()
scene.part('table', { shapes: [
  fill(wood, curve([[0, 468, 1], [854, 468, 1], [842, 500], [800, 540], [700, 572], [560, 588], [427, 591], [290, 588], [150, 570], [54, 540], [12, 500]])), fade('#efb873', [427, 466], [427, 560], curve([[0, 468, 1], [854, 468, 1], [842, 500], [800, 540], [54, 540], [12, 500]]), false, .8),
  fill('#b9712f', ...[[36, 525, 70], [88, 546, 34], [234, 536, 72], [248, 569, 84], [430, 575, 74], [463, 554, 58], [636, 566, 26], [790, 526, 30], [504, 533, 16]].map(([x, y, l]) => brush([[x, y], [x + l / 2, y + 1], [x + l, y]], 2.4, [.1, .1]))),
  fill('#c98743', oval(150, 494, 110, 14), oval(360, 482, 60, 10), oval(700, 492, 120, 16), oval(178, 552, 40, 9), oval(580, 562, 38, 9), oval(712, 550, 52, 11)),
] })
farBoy.lower()
hand(scene, 'boy, far hand', 'rest', { parent: 'boy, far arm, lower', at: [272, 456], long: 84, flip: true })
const nearBoy = arm(scene, 'boy, near arm', { parent: 'boy, body', shoulder: [104, 322], elbow: [84, 452], wrist: [238, 474], go: still(.1), width: [92, 72, 52], sleeve: 'short', stripe: lime })
nearBoy.upper()
nearBoy.lower()
hand(scene, 'boy, near hand', 'rest', { parent: 'boy, near arm, lower', at: [236, 474], long: 100, angle: 9, turn: (t) => 2 * wave(t, 4) })
mumTop.lower()
const nearMum = arm(scene, 'mum, near arm', { parent: 'mum, body', shoulder: [728, 336], elbow: [752, 460], wrist: [640, 476], go: still(.8), width: [98, 92, 60], colour: cream, low: creamLow, fold: 1 })
nearMum.upper()
nearMum.lower()
scene.part('folds', { parent: 'mum, near arm, lower', shapes: [fill(creamLow, brush([[664, 446], [710, 432], [744, 430], [772, 440]], 4.4, [.2, .1]), brush([[738, 420], [756, 416], [772, 418]], 3.6, [.1, .1]))] })
hand(scene, 'mum, near hand', 'rest', { parent: 'mum, near arm, lower', at: [640, 476], long: 118, flip: true, angle: -6 })
steam(scene, 'steam, left', { at: [181, 476], k: 1.1, loop: LOOP, colour: '#fff8e8' })
steam(scene, 'steam, right', { at: [578, 490], k: 1.1, loop: LOOP, colour: '#fff8e8' })
scene.part('cups', { shapes: [...mug(181, 492, 64, 62, -1, '#fbf0da', '#dcc79f'), ...mug(576, 504, 64, 62, 1, '#fbf0da', '#dcc79f'), ...teapot(712, 522, .92, -1, '#f07a55', '#cf5636')] })
scene.part('phone', { joint: [410, 532], at: (t) => { const s = t - DONE + .25; return [s > 0 && s < .3 ? 2 * Math.sin(s * 90) : 0, 0] }, shapes: lying([[424, 494], [482, 510], [398, 552], [338, 538]], { thick: 10 }) })
scene.part('yes', { parent: 'phone', joint: [410, 524], size: (t) => [100 * yes(t), 62 * yes(t)], shapes: [fill('#2f8a43', oval(410, 524, 21, 21)), fill('#ffffff', brush([[400, 525], [407, 532], [420, 516]], 5.4, [1, 1]))] })
export default scene
