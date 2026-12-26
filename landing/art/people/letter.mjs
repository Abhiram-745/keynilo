/* The grandmother reads a letter line by line, and doesn't believe a word. */
import { Scene, brush, curve, fade, fill, hump } from './rig.mjs'
import { arm, hand, person, sun, wool } from './cast.mjs'
import { flat } from './props.mjs'

const LOOP = 10, scene = new Scene('Is that real?', 724, 600, LOOP), low = '#386a16'
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const reads = (t) => hump(t, .3, .8, 4, 4.4), near = (t) => hump(t, 4.2, 4.8, 6.2, 6.8), no = (t) => hump(t, 6.7, 7, 8.2, 8.6), row = (t) => t * 1.1 % 1
scene.part('body', { joint: [210, 600], at: (t) => [0, 1.6 * wave(t, 3)], turn: (t) => 1.2 * near(t) - .8 * no(t) })
const go = (t) => [-34 * near(t) + 12 * no(t) + 2 * wave(t, 2), 8 * near(t) + 10 * no(t) + 3 * wave(t, 3)]
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [392, 380], elbow: [494, 510], wrist: [616, 400], go, width: [124, 118, 76], colour: wool, low, fold: 1 })
const g = person(scene, 'gran', { at: [246, 296], high: 236, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1 * wave(t, 2) + 3 + 5 * near(t) + 5 * no(t) * Math.sin(t * 8.5) - 3 * no(t), shift: (t) => [8 * near(t), 0], look: (t) => [3 + reads(t) * (-2 + 5 * row(t)) + 2 * near(t), 2 * reads(t) + 1], brow: (t) => -5 - 3 * near(t) + 6 * no(t), worry: (t) => -13 - 3 * near(t), smile: () => -.6, blinks: [.2, 2.4, 4.1, 6.6, 9] } })
g.dressed()
far.upper()
far.lower()
const paper = { parent: 'body', joint: [600, 330], at: go, turn: (t) => 3 * near(t) - 5 * no(t) + 1.2 * wave(t, 3, .3) }
scene.part('letter', { ...paper, shapes: [
  fill('#fbeed4', curve([[522, 138, 1], [612, 132], [706, 134, 1], [668, 250], [606, 386, 1], [520, 390], [432, 396, 1], [482, 270]])), fade('#e3cfa4', [440, 400], [500, 330], curve([[474, 290], [650, 290, 1], [606, 386, 1], [520, 390], [432, 396, 1]]), false, .8),
  fill('#d9c294', brush([[504, 230], [580, 229], [660, 226]], 5, [.3, .3]), brush([[486, 317], [540, 315], [600, 314]], 5, [.3, .3])),
  fill('#b7a47c', ...[[538, 162, 130], [532, 178, 124], [526, 194, 130], [520, 210, 92], [498, 250, 124], [492, 266, 120], [486, 282, 104], [470, 336, 96], [462, 352, 84]].map(([x, y, l]) => brush([[x, y], [x + l / 2, y - 1], [x + l, y - 1.5]], 4.4, [.9, .9]))), fill('#f0694c', flat([530, 146], [566, 144], [562, 154], [527, 156])),
] })
scene.part('hand end', { parent: 'far arm, lower', joint: [616, 400], turn: (t) => -.8 * far.fore(t) + 3 * near(t) - 5 * no(t) })
hand(scene, 'far hand', 'pinch', { parent: 'hand end', at: [616, 402], long: 150 })
const own = arm(scene, 'near arm', { parent: 'body', shoulder: [80, 390], elbow: [62, 560], wrist: [80, 680], width: [146, 136, 120], colour: wool, low, light: [sun, [8, 470], [38, 474]], fold: -1 })
own.upper()
own.lower()
scene.start = [16, 0]
export default scene
