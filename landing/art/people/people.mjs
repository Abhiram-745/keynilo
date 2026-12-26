/* The people who look out for you wave, one after the other, and are pleased to see each other. */
import { Scene, brush, curve, fade, fill, hump, oval } from './rig.mjs'
import { cream, creamLow, dark, green, hand, leaf, olive, person, sprig, sun, wool } from './cast.mjs'

const LOOP = 9, scene = new Scene('People who look out for you', 880, 370, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const hello = (from) => (t) => hump(t, from, from + .35, from + 1.5, from + 2)
const shake = (go, from) => (t) => 13 * go(t) * Math.sin((t - from) * 9.5) - 3 * go(t) + 1.2 * wave(t, 2, from / 9)
const A = .5, B = 2.6, C = 4.8, mum = hello(A), grandad = hello(B), gran = hello(C), all = (t) => hump(t, 6.9, 7.3, 8.1, 8.6)

const g = person(scene, 'grandad', { at: [440, 206], high: 152, loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2) + 5 * grandad(t) - 4 * mum(t) + 3 * gran(t) + 2 * all(t), look: (t) => [-9 * mum(t) * .9 - 3 + 5 * gran(t), 1], brow: (t) => 6 * grandad(t) + 3 * all(t), smile: (t) => 1.05 + .3 * grandad(t) + .25 * all(t), blinks: [.4, 2.5, 4.7, 7.2] } })
const body = (name, joint, n) => scene.part(name, { joint, at: (t) => [0, 1.3 * wave(t, 3, n)] })
body('grandad, body', [430, 350], .3)
g.behind()
scene.part('jumper', { parent: 'grandad, body', shapes: [
  fill(green, curve([[262, 351, 1], [262, 340], [270, 305], [285, 265], [305, 230], [330, 212], [370, 201], [400, 197], [490, 197], [520, 210], [545, 225], [563, 245], [576, 265], [585, 300], [588, 351, 1]])),
  fade(olive, [566, 238], [540, 262], curve([[490, 197], [520, 210], [545, 225], [563, 245], [576, 265], [560, 275], [520, 235]]), false, .9), fade(olive, [310, 222], [330, 246], curve([[285, 265], [305, 230], [330, 212], [370, 201], [380, 212], [330, 245]]), false, .8),
] })
g.neck()
g.head()
scene.part('grandad, arm', { parent: 'grandad, body', joint: [318, 350], turn: shake(grandad, B), at: (t) => [0, -5 * grandad(t)] })
hand(scene, 'grandad, hand', 'open', { parent: 'grandad, arm', at: [337, 236], long: 108, angle: 3, turn: (t) => 5 * grandad(t) * Math.sin((t - B) * 9.5 - .7) })
scene.part('grandad, sleeve', { parent: 'grandad, arm', shapes: [
  fill(green, curve([[266, 351, 1], [262, 345], [270, 300], [290, 260], [309, 234], [322, 232], [340, 238], [356, 236], [364, 246], [364, 280], [356, 320], [346, 351, 1]])),
  fade(olive, [276, 280], [304, 292], curve([[266, 340], [270, 300], [290, 260], [309, 234], [318, 236], [304, 270], [286, 320]]), false, .9),
  fill(dark, brush([[363, 250], [361, 285], [352, 320], [345, 345]], 7, [.1, .6]), brush([[311, 237], [324, 244], [342, 247], [360, 242]], 3.4, [.3, .3])),
] })

const m = person(scene, 'mum', { at: [188, 212], high: 145, loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2, .4) - 4 * mum(t) + 3.5 * grandad(t) + 2.5 * gran(t) - 2 * all(t), look: (t) => [3 * grandad(t) + 3 * gran(t) - 3 * mum(t), 0], brow: (t) => 6 * mum(t) + 3 * all(t), smile: (t) => 1 + .35 * mum(t) + .25 * all(t), blinks: [.3, 2.4, 5, 7.4] } })
body('mum, body', [170, 350], 0)
m.behind()
scene.part('top', { parent: 'mum, body', shapes: [fill('#1c3312', curve([[140, 240, 1], [240, 240, 1], [240, 354, 1], [190, 354, 1]]))] })
m.neck()
scene.part('mum, cardigan', { parent: 'mum, body', shapes: [
  fill(cream, curve([[140, 231, 1], [110, 236], [88, 250], [70, 280], [40, 330], [50, 350, 1], [203, 354, 1], [198, 350], [190, 310], [176, 275], [160, 250]])),
  fill(cream, curve([[231, 238, 1], [250, 244], [266, 256], [276, 272], [282, 300], [272, 354, 1], [229, 354, 1], [236, 340], [238, 300], [236, 262]])),
  fade('#fff6dc', [96, 246], [120, 262], curve([[140, 231], [110, 236], [88, 250], [76, 268], [110, 270], [140, 250]]), false, 1), fade('#e2cda6', [262, 380], [262, 300], curve([[238, 300], [282, 300], [272, 354, 1], [229, 354, 1]]), false, .8),
  fill(creamLow, brush([[116, 296], [122, 316], [124, 340], [122, 350]], 5, [.1, .7])),
] })
m.head()
scene.part('mum, arm', { parent: 'mum, body', joint: [64, 345], turn: (t) => -shake(mum, A)(t), at: (t) => [0, -5 * mum(t)] })
hand(scene, 'mum, hand', 'open', { parent: 'mum, arm', at: [59, 262], long: 94, turn: (t) => -5 * mum(t) * Math.sin((t - A) * 9.5 - .7) })
scene.part('mum, sleeve', { parent: 'mum, arm', shapes: [
  fill(cream, curve([[30, 341], [18, 332], [22, 300], [32, 268], [41, 256], [50, 264], [64, 267], [76, 262], [82, 266], [87, 290], [86, 320], [84, 355, 1]])),
  fade('#fff6dc', [24, 290], [44, 296], curve([[18, 332], [22, 300], [32, 268], [41, 256], [46, 270], [36, 320]]), false, 1), fade('#e2cda6', [54, 372], [54, 320], curve([[18, 332], [86, 320], [84, 355, 1], [30, 341]]), false, .8),
  fill(creamLow, brush([[82, 268], [88, 292], [86, 320], [80, 344]], 5, [.1, .4]), brush([[40, 263], [50, 271], [64, 274], [79, 269]], 2.8, [.3, .3])),
] })

const n = person(scene, 'gran', { at: [699, 224], high: 157, left: true, loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2, .7) + 4.5 * gran(t) - 3 * grandad(t) - 2 * mum(t) + 2 * all(t), look: (t) => [-3 * grandad(t) - 3 * mum(t) + 4 * gran(t), 0], brow: (t) => 6 * gran(t) + 3 * all(t), smile: (t) => .95 + .35 * gran(t) + .3 * all(t), blinks: [.7, 2.6, 4.6, 7.6] } })
body('gran, body', [700, 350], .6)
n.behind()
scene.part('blouse', { parent: 'gran, body', shapes: [fill(cream, curve([[650, 210, 1], [745, 210, 1], [700, 354, 1], [620, 354, 1]]))] })
n.neck()
scene.part('gran, cardigan', { parent: 'gran, body', shapes: [
  fill(wool, curve([[665, 219, 1], [640, 226], [612, 236], [590, 256], [570, 285], [554, 320], [544, 354, 1], [624, 354, 1], [630, 330], [638, 285], [650, 245]])),
  fill(wool, curve([[737, 217, 1], [758, 224], [780, 238], [800, 258], [812, 300], [820, 354, 1], [672, 354, 1], [684, 330], [700, 285], [716, 255], [729, 235]])),
  fade(sun, [594, 250], [616, 268], curve([[665, 219], [640, 226], [612, 236], [590, 256], [570, 285], [600, 275], [640, 240]]), false, .95), fade(sun, [786, 240], [764, 258], curve([[737, 217], [758, 224], [780, 238], [800, 258], [780, 262], [745, 236]]), false, .95),
  fade('#6a9a22', [600, 385], [600, 325], curve([[556, 320], [631, 320], [624, 354, 1], [544, 354, 1]]), false, .8), fade('#6a9a22', [740, 385], [740, 325], curve([[688, 320], [815, 320], [820, 354, 1], [672, 354, 1]]), false, .8),
  fill(leaf, brush([[603, 278], [591, 300], [585, 325], [584, 352]], 6, [.1, .7])), fill(leaf, oval(703, 309, 7.6, 7.6)), sprig(723, 307, .67),
] })
n.head()
scene.part('gran, arm', { parent: 'gran, body', joint: [796, 350], turn: shake(gran, C), at: (t) => [0, -5 * gran(t)] })
hand(scene, 'gran, hand', 'open', { parent: 'gran, arm', at: [815, 268], long: 92, flip: true, angle: 6, turn: (t) => 5 * gran(t) * Math.sin((t - C) * 9.5 - .7) })
scene.part('gran, sleeve', { parent: 'gran, arm', shapes: [
  fill(wool, curve([[766, 354, 1], [768, 330], [776, 290], [790, 268], [798, 268], [812, 274], [828, 272], [834, 268], [841, 290], [844, 325], [834, 339]])),
  fade(sun, [844, 290], [822, 296], curve([[834, 268], [841, 290], [844, 325], [830, 320], [824, 280]]), false, .9), fade('#6a9a22', [800, 385], [800, 325], curve([[768, 320], [844, 320], [834, 339], [766, 354, 1]]), false, .8),
  fill('#386a16', brush([[792, 269], [776, 296], [768, 326], [766, 354]], 6, [.1, .6])), fill(leaf, brush([[793, 274], [808, 281], [824, 280], [836, 274]], 3, [.3, .3])),
] })
export default scene
