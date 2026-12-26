/* The grandfather writes a number into his book. Then he remembers whose it is, and looks up. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, gold, hand, olive, person } from './cast.mjs'
import { box, flat, leg, ring, wood, woodDark, woodLow } from './props.mjs'

const LOOP = 10, scene = new Scene('Numbers that matter', 654, 634, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const up = (t) => hump(t, 5.2, 5.9, 8.2, 8.9)

scene.part('body', { joint: [250, 500], turn: (t) => .6 * wave(t, 2) + .8 * up(t), at: (t) => [0, .9 * wave(t, 3)] })
const p = person(scene, 'grandad', { at: [282, 250], high: 182, to: 520, parent: 'body', loop: LOOP, act: {
  turn: (t) => 7 - 6 * up(t) + .8 * wave(t, 3), look: (t) => [3 + 1.4 * (1 - up(t)) * Math.sin(t * 5), 7 - 9 * up(t)], brow: (t) => 7 * up(t), smile: (t) => .75 + .45 * up(t), blinks: [1.6, 5.1, 6.9, 8.5] } })
const pen = (t) => { const w = 1 - up(t), s = (t % 1.6) / 1.6, l = s < .82 ? s / .82 : 1 - (s - .82) / .18; return [w * 32 * l - 26, w * (1.8 * Math.sin(t * 17) - 7 * l) - 6 * up(t)] }
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [372, 300], elbow: [420, 420], wrist: [392, 452], width: [92, 80, 56], light: [olive, [424, 300], [400, 312]], fold: 1 })
p.dressed()
scene.part('table', { shapes: [
  leg(606, 520, 606, 634, 40, 40, woodDark), leg(48, 540, 48, 634, 44, 42, woodDark), fill('#5b2d17', flat([50, 545], [230, 610], [600, 520], [600, 596], [470, 634], [110, 634], [50, 600])), fill(woodDark, flat([50, 545], [230, 612], [230, 634], [110, 634], [50, 606])),
  fill(woodLow, curve([[3, 504, 1], [230, 600, 1], [650, 495, 1], [650, 520, 1], [230, 632, 1], [3, 536, 1]])), fill(wood, curve([[3, 504, 1], [120, 486], [420, 452], [584, 474, 1], [650, 495, 1], [230, 602, 1]])), fade('#efb064', [160, 480], [330, 590], curve([[3, 504, 1], [120, 486], [420, 452], [584, 474, 1], [650, 495, 1], [230, 602, 1]]), false, .5),
  fill('#b9712f', brush([[40, 512], [80, 516], [120, 512]], 2.6, [.1, .1]), brush([[120, 540], [160, 552], [200, 552]], 2.6, [.1, .1]), brush([[440, 526], [490, 520], [540, 508]], 2.6, [.1, .1])),
] })
scene.part('address book', { shapes: [
  fill('#a35f2c', curve([[160, 536, 1], [250, 582, 1], [452, 526, 1], [430, 540], [260, 592]])), fill('#17432a', curve([[150, 522, 1], [246, 576, 1], [340, 552], [440, 520, 1], [430, 508, 1], [290, 480, 1], [160, 512, 1]])),
  fill('#d8c08e', curve([[160, 522, 1], [248, 568, 1], [345, 542, 1], [430, 516, 1], [430, 506, 1], [248, 552, 1], [160, 510, 1]])), fill('#fff2d2', curve([[160, 512, 1], [210, 498], [280, 500], [345, 536, 1], [300, 540], [248, 556, 1]]), curve([[284, 484, 1], [320, 474], [370, 478], [430, 508, 1], [380, 514], [345, 536, 1], [310, 512], [284, 500]])), fade('#e2c998', [346, 534], [322, 516], curve([[284, 502], [345, 536, 1], [300, 540], [276, 520]]), false, .8),
  fill('#a9977a', ...[[320, 500, 352, 490], [332, 511, 372, 497], [346, 518, 396, 502]].map(([x, y, a, b]) => brush([[x, y], [(x + a) / 2, (y + b) / 2 - 2], [a, b]], 2.6, [.2, .2]))),
] })
;[[232, 536, 288, 524], [242, 544, 300, 531]].forEach(([x, y, a, b], n) => scene.part(`line ${n + 1}`, { alpha: (t) => 100 * ease((t - .5 - n * 1.6) / 1.2) * (1 - ease((t - 9.3) / .6)), shapes: [fill('#6f6552', brush([[x, y], [x + (a - x) * .3, y + (b - y) * .3 - 2], [x + (a - x) * .6, y + (b - y) * .6 + 2], [a, b]], 2.6, [.3, .3]))] }))
/* The telephone waits, and shakes a little when he thinks of it. */
const rings = (t) => hump(t, 6, 6.1, 7.2, 7.4) * Math.sin(t * 44)
scene.part('telephone', { shapes: [
  fill('#a35f2c', oval(520, 504, 80, 14)), fill('#0c2415', oval(446, 496, 14, 7), oval(518, 510, 14, 7), oval(570, 482, 12, 7)), fill('#1c4a2b', curve([[484, 392, 1], [550, 396, 1], [578, 420], [585, 474, 1], [560, 488], [526, 510, 1], [430, 492, 1], [430, 470], [456, 430]])), fade('#0f2f1a', [590, 450], [540, 440], curve([[550, 396, 1], [578, 420], [585, 474, 1], [526, 510, 1], [522, 480], [542, 420]]), false, .9), fill('#2f6a3d', brush([[436, 470], [470, 480], [516, 486]], 4, [.3, .3])), fill('#0f2f1a', box(484, 382, 500, 402, 4), box(536, 388, 552, 408, 4)),
  fill('#e8cf8c', oval(494, 438, 34, 28, -.2)), fill('#1c4a2b', oval(494, 438, 14, 11, -.2), ...Array.from({ length: 9 }, (_, k) => { const a = -.9 + k * .62; return oval(494 + 24.5 * Math.cos(a), 438 + 19.5 * Math.sin(a), 4.6, 4.3) })),
] })
scene.part('receiver', { joint: [524, 384], turn: (t) => 1.6 * rings(t), at: (t) => [0, -3 * Math.abs(rings(t))], shapes: [fill('#1c4a2b', curve([[441, 398], [450, 378], [474, 365], [510, 362], [552, 370], [586, 384], [604, 402], [607, 424], [596, 438], [574, 434], [556, 418, 1], [556, 404], [530, 390], [496, 386], [478, 394], [470, 412, 1], [452, 416], [442, 410]])), fade('#6d9a4a', [510, 362], [512, 376], curve([[450, 378], [474, 365], [510, 362], [552, 370], [586, 384], [560, 386], [510, 376], [470, 382]]), false, .7), fill('#0f2f1a', brush([[446, 400], [460, 402], [474, 396]], 3, [.2, .2]), brush([[558, 410], [578, 422], [602, 420]], 3, [.2, .2]))] })
scene.part('cord', { shapes: [fill('#0f2f1a', ...[[428, 412], [426, 424], [425, 436], [427, 448]].map(([x, y]) => ring(x + 3, y, 11, 8, 4)).flat())] })
far.upper()
far.lower()
hand(scene, 'far hand', 'rest', { parent: 'far arm, lower', at: [400, 448], long: 92, angle: 158, flip: false })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [164, 312], elbow: [104, 452], wrist: [196, 472], go: pen, width: [118, 108, 70], light: [olive, [112, 296], [140, 312]], fold: -1 })
scene.part('writing', { parent: 'body', at: pen })
scene.part('pen', { parent: 'writing', joint: [280, 500], turn: (t) => 1.6 * Math.sin(t * 9) * (1 - up(t)), shapes: [fill('#c4573a', brush([[218, 384], [252, 444], [288, 506]], 14, [.8, 1])), fill(gold, brush([[212, 398], [220, 414], [228, 426]], 3.4, [1, 1]), brush([[211, 398], [216, 390], [222, 388]], 3.4, [1, 1])), fill('#d8b06a', flat([280, 506], [292, 499], [296, 516])), fill('#10281a', flat([290, 512], [294, 510], [297, 522]))] })
hand(scene, 'near hand', 'grip', { parent: 'writing', at: [186, 474], long: 104, angle: 8 })
near.upper()
near.lower()
export default scene
