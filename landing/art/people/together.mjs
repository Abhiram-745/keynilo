/* Dinner. The mother passes the bowl, the grandfather reaches for it, and the grandmother tells a story. */
import { Scene, brush, curve, fade, fill, hump, oval } from './rig.mjs'
import { arm, cream, creamLow, hand, lime, mug, olive, person, steam } from './cast.mjs'
import { flat, leg, ring, woodDark } from './props.mjs'

const LOOP = 10, scene = new Scene('Dinner together', 1000, 555, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const pass = (t) => hump(t, .8, 1.9, 6.4, 7.6), story = (t) => hump(t, 2.6, 3, 5, 5.5), laugh = (t) => hump(t, 5, 5.4, 7.6, 8.3)
const chair = (x, y, p, q, w) => [leg(x, y, p, q, w, w * .8, woodDark), fill('#a85c28', brush([[x, y + 4], [(x + p) / 2, (y + q) / 2], [p, q]], w * .4, [1, 1]))]

scene.part('chairs', { shapes: [
  fill('#8a4a26', curve([[230, 274, 1], [262, 268, 1], [268, 420, 1], [240, 420, 1]]), curve([[724, 268, 1], [750, 276, 1], [742, 380, 1], [724, 380, 1]])), fill('#8a4a26', curve([[10, 336, 1], [60, 322, 1], [70, 430, 1], [24, 440, 1]]), curve([[964, 328, 1], [992, 338, 1], [984, 440, 1], [950, 430, 1]])), ...chair(12, 338, 38, 552, 26), ...chair(988, 338, 966, 552, 26),
] })
scene.part('legs', { shapes: [fill('#132c2e', curve([[48, 480, 1], [150, 470, 1], [120, 530], [70, 540], [52, 520]])), fill('#33190f', curve([[860, 480, 1], [952, 480, 1], [948, 520], [930, 538], [890, 520]]))] })
const sway = (name, x, y, s, k = 1) => scene.part(name, { joint: [x, y], turn: (t) => k * wave(t, 2, s) + 1.1 * laugh(t) * Math.sin(t * 9 + s * 6), at: (t) => [0, .8 * wave(t, 3, s) - 1.6 * laugh(t) * Math.abs(Math.sin(t * 9 + s * 6))] })
sway('mother', 360, 380, .1, .6)
sway('grandmother', 620, 380, .4, .6)
sway('boy sits', 140, 480, .7, .7)
sway('grandfather', 860, 480, .9, .6)
const g = person(scene, 'gran', { at: [612, 212], high: 116, left: true, to: 390, parent: 'grandmother', loop: LOOP, act: {
  turn: (t) => 3 * wave(t, 2) * story(t) - 2 * laugh(t), look: (t) => [-3 - 3 * hump(t, 2.4, 2.8, 4, 4.4) + 8 * hump(t, 4, 4.4, 5.4, 5.8), 2 * pass(t) * (1 - story(t))], brow: (t) => 5 * story(t), smile: (t) => 1 + .3 * laugh(t), talk: (t) => story(t) * Math.max(0, .55 + .6 * Math.sin(t * 13)), shut: (t) => .8 * hump(t, 5.8, 6, 6.8, 7.1), blinks: [1, 3.6, 8.6] } })
g.dressed()
const m = person(scene, 'mum', { at: [366, 188], high: 112, to: 390, parent: 'mother', loop: LOOP, act: {
  turn: (t) => 3 * pass(t) + 1 * wave(t, 2, .2), look: (t) => [5, 3 * pass(t) * (1 - story(t))], brow: (t) => 4 * laugh(t), smile: (t) => 1 + .3 * laugh(t), blinks: [.6, 2.8, 5.6, 8.9] } })
m.dressed()
scene.part('table', { shapes: [fill('#d9975a', flat([262, 385], [742, 385], [950, 555], [50, 555])), fade('#eab678', [300, 385], [500, 540], flat([262, 385], [742, 385], [950, 555], [50, 555]), false, .6), fill('#c27f43', brush([[330, 520], [400, 524], [450, 520]], 2.4, [.1, .1]), brush([[600, 396], [660, 398], [700, 394]], 2.4, [.1, .1]), brush([[720, 530], [780, 528], [830, 532]], 2.4, [.1, .1]))] })
const plate = (x, y, w, h) => [fill('#b9743a', oval(x + 2, y + h * .24, w, h)), fill('#fbf0da', oval(x, y, w, h)), fill('#e2cfae', ...ring(x, y, w * .7, h * .62, 2.2))]
const mash = (x, y) => [fill('#f3d68a', oval(x, y, 22, 11), oval(x - 14, y + 5, 14, 8), oval(x + 6, y + 7, 16, 8)), fill('#d4582a', oval(x + 40, y + 2, 18, 11), oval(x + 30, y + 7, 12, 7)), fill('#f08a4a', oval(x + 44, y - 2, 7, 3))]
const steel = '#7b868b'
scene.part('plates', { shapes: [
  ...plate(405, 412, 57, 19), ...plate(580, 412, 57, 19), ...mash(562, 408), ...plate(258, 458, 63, 23), ...mash(246, 454), ...plate(724, 455, 61, 23),
  fill(steel, brush([[322, 407], [346, 430], [369, 452]], 7, [.6, 1]), brush([[664, 407], [642, 430], [622, 446]], 5, [1, 1]), brush([[620, 436], [614, 444], [616, 450]], 9, [.5, .5]), brush([[658, 434], [700, 431], [745, 430]], 7, [.7, 1]), brush([[162, 508], [200, 510], [232, 511]], 6, [1, 1]), oval(243, 511, 22, 8), brush([[818, 509], [780, 511], [750, 510]], 6, [1, 1]), brush([[752, 510], [734, 511], [718, 504]], 7, [1, .4]), brush([[752, 511], [734, 514], [716, 516]], 5, [1, .4])),
] })
scene.part('drinks', { shapes: [
  fill('#c08044', oval(422, 484, 30, 7), oval(508, 520, 46, 9), oval(342, 526, 36, 7), oval(638, 522, 36, 7)), fill('#fdf3df', flat([397, 414], [446, 414], [441, 486], [402, 486])), fill('#ef9a2a', flat([404, 440], [440, 440], [437, 480], [406, 480])), fill('#ffc163', oval(422, 440, 18, 5)), fill('#e6d5b4', ...ring(421.5, 414, 24.5, 6, 2)),
  fill('#fdf3df', brush([[526, 448], [548, 444], [560, 462], [548, 484], [530, 492]], 11, [1, 1]), curve([[472, 424, 1], [500, 430], [532, 424, 1], [530, 440], [540, 470], [540, 500], [526, 520], [502, 525], [480, 518], [470, 498], [472, 470], [484, 448]])), fill('#ef9a2a', curve([[482, 466, 1], [534, 466, 1], [537, 494], [524, 514], [502, 519], [484, 512], [475, 494]])), fill('#ffc163', oval(508, 466, 27, 6)),
  ...mug(342, 474, 48, 52), ...mug(638, 470, 48, 52, 1),
] })
steam(scene, 'steam, left', { at: [342, 468], k: .9, loop: LOOP, colour: '#fff3dc' })
steam(scene, 'steam, right', { at: [638, 464], k: .9, loop: LOOP, colour: '#fff3dc' })

/* The bowl goes over the table, and comes back empty-handed. */
const bowl = (t) => [30 * pass(t), -14 * Math.sin(Math.PI * Math.min(1, pass(t))) + 2 * wave(t, 3) - 5 * pass(t)]
const mFar = arm(scene, 'far arm of the mother', { parent: 'mother', shoulder: [428, 232], elbow: [446, 320], wrist: [452, 340], width: [48, 44, 30], colour: cream, low: creamLow, cuff: 0 })
mFar.upper()
scene.part('bowl', { at: bowl, turn: (t) => 1.6 * pass(t), joint: [498, 340], shapes: [
  fill('#e9b27a', oval(500, 368, 30, 6)), fill('#fbd3a0', curve([[430, 300, 1], [565, 300, 1], [560, 330], [540, 356], [510, 368], [484, 368], [456, 356], [436, 330]])), fade('#e5a467', [566, 330], [510, 330], curve([[500, 300, 1], [565, 300, 1], [560, 330], [540, 356], [510, 368, 1]]), false, .7), fill('#fde3bd', oval(497.5, 300, 67.5, 16)), fill('#c8492e', oval(497.5, 302, 60, 13)), fill('#e96b3a', oval(470, 302, 14, 6), oval(498, 298, 15, 6), oval(526, 302, 14, 6), oval(486, 308, 12, 5)), fill('#f6a65a', oval(464, 304, 6, 3), oval(500, 300, 6, 3), oval(530, 306, 7, 3), oval(514, 296, 5, 2.4)),
] })
steam(scene, 'steam of the bowl', { parent: 'bowl', at: [498, 292], k: 1.3, loop: LOOP, colour: '#fff0d8' })
hand(scene, 'hand of the mother', 'grip', { parent: 'bowl', at: [418, 340], long: 74, angle: 8 })
const mNear = arm(scene, 'near arm of the mother', { parent: 'mother', shoulder: [292, 236], elbow: [306, 346], wrist: [420, 342], go: bowl, width: [58, 54, 36], colour: cream, low: creamLow, light: ['#fff6dc', [264, 256], [280, 266]], fold: -1 })
mNear.upper()
mNear.lower()

/* The boy */
const b = person(scene, 'boy', { at: [138, 252], high: 124, to: 500, parent: 'boy sits', loop: LOOP, act: {
  turn: (t) => -9 + 1.5 * wave(t, 2) + 2 * pass(t), look: (t) => [5 + 2 * pass(t), -2], brow: (t) => 5 * hump(t, 1.4, 1.8, 2.8, 3.2) + 3 * laugh(t), smile: (t) => 1 + .3 * laugh(t), blinks: [1.3, 4.2, 6.6, 9.2], talk: (t) => .8 * laugh(t) * Math.max(0, .5 + .6 * Math.sin(t * 9)) } })
const bFar = arm(scene, 'far arm of the boy', { parent: 'boy sits', shoulder: [208, 304], elbow: [220, 400], wrist: [296, 428], width: [58, 40, 30], sleeve: 'short', stripe: lime })
bFar.upper()
bFar.lower()
hand(scene, 'far hand of the boy', 'rest', { parent: 'far arm of the boy, lower', at: [290, 426], long: 50, angle: 22, turn: (t) => 3 * wave(t, 3) })
b.dressed()
const bNear = arm(scene, 'near arm of the boy', { parent: 'boy sits', shoulder: [76, 314], elbow: [66, 436], wrist: [186, 468], width: [76, 50, 36], sleeve: 'short', stripe: lime })
bNear.lower()
bNear.upper()
hand(scene, 'near hand of the boy', 'rest', { parent: 'near arm of the boy, lower', at: [180, 467], long: 56, angle: 14, turn: (t) => 3 * wave(t, 2) })

/* The grandfather */
const take = (t) => [-26 * pass(t), -6 * pass(t) + 1.5 * wave(t, 3)]
const d = person(scene, 'grandad', { at: [846, 238], high: 138, left: true, to: 494, parent: 'grandfather', loop: LOOP, act: {
  turn: (t) => -2.5 * pass(t) + 1.4 * wave(t, 2, .5), look: (t) => [-4, 2 * pass(t) - 2 * story(t)], brow: (t) => 5 * pass(t), smile: (t) => 1 + .35 * laugh(t), blinks: [.3, 2.4, 5.2, 7.9] } })
const dFar = arm(scene, 'far arm of the grandfather', { parent: 'grandfather', shoulder: [790, 292], elbow: [750, 384], wrist: [664, 350], go: take, width: [66, 60, 42], light: [olive, [760, 290], [776, 298]], fold: 1 })
hand(scene, 'far hand of the grandfather', 'offer', { parent: 'far arm of the grandfather, lower', at: [674, 354], long: 82, flip: true, angle: 2, turn: (t) => -.7 * dFar.fore(t) })
dFar.upper()
dFar.lower()
d.dressed()
const dNear = arm(scene, 'near arm of the grandfather', { parent: 'grandfather', shoulder: [936, 312], elbow: [928, 440], wrist: [842, 466], width: [74, 70, 48], fold: 1 })
hand(scene, 'near hand of the grandfather', 'rest', { parent: 'near arm of the grandfather, lower', at: [850, 464], long: 72, flip: true, angle: -8, turn: (t) => 3 * wave(t, 2, .3) })
dNear.upper()
dNear.lower()
export default scene
