/* The grandmother finds a letter in her postbox, takes it out, and is pleased. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { slabOn, plane } from './draw.mjs'
import { arm, dark, green, hand, person, sun, wool } from './cast.mjs'

const LOOP = 8, scene = new Scene('A letter', 845, 600, LOOP), low = '#386a16'
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const out = (t) => ease((t - 1) / 1.1) * (1 - ease((t - 6.3) / 1.2)), glad = (t) => hump(t, 2.2, 2.7, 5.3, 6)
const go = (t) => [64 * (1 - out(t)) + 1.5 * wave(t, 2), -8 * (1 - out(t)) + 3 * wave(t, 3)]
const flat = slabOn(plane([0, 0], [1, 0], [0, 1]))

/* The postbox */
scene.part('post', { shapes: [fill('#24481f', flat(680, 370, 734, 640, 3)), fill(dark, flat(708, 370, 734, 640, 3))] })
scene.part('postbox', { shapes: [
  fill('#9cc932', curve([[640, 152], [775, 154], [805, 168], [824, 196], [831, 236], [831, 362, 1], [705, 379, 1], [690, 200]])), fade(sun, [740, 150], [740, 200], curve([[640, 152], [775, 154], [805, 168], [822, 192], [760, 196], [690, 190]]), false, .8), fade('#6f9f1e', [780, 380], [780, 290], curve([[706, 280, 1], [831, 280, 1], [831, 362, 1], [706, 379, 1]]), false, .7),
  fill('#7fae22', curve([[640, 152], [672, 158], [695, 180], [706, 220], [707, 378, 1], [690, 376, 1], [690, 230], [670, 175]])),
  fill('#b9dc55', curve([[570, 362, 1], [570, 230], [580, 186], [606, 160], [640, 152], [672, 164], [692, 192], [700, 236], [700, 372, 1]])),
  fill(dark, curve([[578, 356, 1], [578, 232], [588, 192], [610, 168], [638, 162], [664, 172], [684, 198], [692, 236], [692, 364, 1]])), fade('#2f5b2a', [578, 300], [650, 280], curve([[578, 356, 1], [578, 232], [588, 192], [610, 168], [630, 163], [626, 220], [626, 358, 1]]), false, .9),
] })
scene.part('door of the postbox', { shapes: [
  fill('#b9dc55', curve([[572, 360, 1], [702, 372, 1], [670, 410], [645, 445], [610, 468], [575, 477], [535, 468], [516, 446], [520, 418], [540, 392]])),
  fill('#83ad2c', curve([[578, 366, 1], [688, 376, 1], [662, 408], [638, 438], [606, 459], [574, 466], [540, 459], [524, 442], [528, 420], [548, 396]])), fill(dark, flat(546, 474, 570, 492, 3)),
] })
/* The flag goes up as the letter comes out. */
scene.part('flag', { joint: [729, 250], turn: (t) => -78 * out(t) + 5 * hump(t, 2.05, 2.15, 2.2, 2.5), shapes: [fill(green, flat(724, 238, 798, 258, 4), flat(772, 238, 798, 276, 4)), fill('#23502b', oval(729, 250, 11, 14)), fill('#3f7a42', oval(729, 250, 4.5, 7))] })

scene.part('body', { joint: [200, 600], at: (t) => [3 * (1 - out(t)), 1.6 * wave(t, 3)], turn: (t) => 1.2 * (1 - out(t)) })
const g = person(scene, 'gran', { at: [214, 272], high: 214, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1.4 * wave(t, 2) + 5 * (1 - out(t)) - 3 * glad(t), look: (t) => [3 + 3 * (1 - out(t)), 2 + 2 * glad(t)], brow: (t) => 6 * glad(t) + 3 * (1 - out(t)), smile: (t) => .9 + .4 * glad(t), blinks: [.6, 2.1, 4.4, 6.4] } })
g.dressed()
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [348, 350], elbow: [404, 484], wrist: [488, 388], go, width: [116, 98, 64], colour: wool, low, fold: 1 })
far.upper()
far.lower()
scene.part('letter', { parent: 'body', joint: [540, 330], at: go, turn: (t) => -3 * (1 - out(t)) + 2 * wave(t, 2, .2), shapes: [
  fill('#d9c295', curve([[511, 248, 1], [650, 208, 1], [678, 300, 1], [539, 341, 1]])), fill('#fbedd2', curve([[508, 244, 1], [648, 204, 1], [676, 296, 1], [537, 337, 1]])),
  fill('#c9ac78', brush([[511, 247], [552, 266], [592, 281], [612, 262], [646, 207]], 3.6, [.6, .6]), brush([[574, 275], [556, 304], [539, 333]], 3.2, [.6, .6]), brush([[612, 262], [642, 278], [673, 294]], 3.2, [.6, .6])),
  fill('#ef6f4d', curve([[594, 270], [600, 264], [607, 267], [606, 275], [596, 285, 1], [585, 279], [582, 271], [588, 266]])),
] })
hand(scene, 'far hand', 'grip', { parent: 'far arm, lower', at: [484, 388], long: 92, angle: -36, turn: (t) => -.6 * far.fore(t) })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [70, 356], elbow: [66, 512], wrist: [200, 524], go: (t) => [2 * wave(t, 2, .4), 3 * wave(t, 3, .1)], width: [126, 104, 70], colour: wool, low, light: [sun, [14, 420], [44, 424]] })
near.upper()
near.lower()
scene.part('folds', { parent: 'near arm, lower', shapes: [fill(low, brush([[48, 494], [78, 482], [130, 486], [196, 496]], 5, [.1, .4]), brush([[56, 464], [84, 465], [102, 478]], 4.4, [.1, .1]))] })
hand(scene, 'near hand', 'rest', { parent: 'near arm, lower', at: [196, 524], long: 138, angle: -6, turn: (t) => 1.5 * wave(t, 2) })
scene.start = [14, 0]
export default scene
