/* The grandfather winds the tall clock, so that it keeps running. */
import { Scene, brush, curve, fade, fill, hump, oval } from './rig.mjs'
import { arm, dark, gold, hand, olive, person } from './cast.mjs'
import { box, flat, ring } from './props.mjs'

const LOOP = 8, scene = new Scene('It keeps running', 500, 708, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const winds = (t) => hump(t, .4, .8, 3.8, 4.3), glad = (t) => hump(t, 4, 4.6, 7, 7.6)
const red = '#8f3f1c', deep = '#6b2c14', night = '#4a1e10', shine = '#b45a2c'

scene.part('ground', { shapes: [fill('#efe0c0', oval(270, 690, 226, 18))] })
scene.part('clock', { shapes: [
  fill(night, flat([32, 64], [90, 52], [96, 250], [92, 660], [84, 700], [26, 676], [30, 560], [40, 400], [38, 240])),
  fill(red, flat([84, 60], [236, 62], [238, 240], [230, 256], [230, 536], [240, 552], [240, 650], [250, 662], [248, 682], [226, 684], [200, 674], [170, 684], [130, 682], [110, 688], [106, 700], [82, 702], [82, 652], [90, 552], [90, 256], [84, 240])),
  fill(red, curve([[82, 56, 1], [102, 44], [114, 20], [132, 8], [148, 10, 1], [148, 18, 1], [136, 26], [136, 42], [146, 50], [158, 46, 1], [168, 46, 1], [180, 50], [188, 40], [186, 24], [178, 16, 1], [178, 10, 1], [196, 10], [210, 24], [222, 46], [250, 66, 1], [246, 78, 1], [82, 78, 1]])),
  fill(shine, curve([[155, 40, 1], [152, 26], [157, 6], [163, 2], [169, 6], [173, 26], [170, 40, 1]])), fill(shine, box(80, 76, 246, 86, 3), box(82, 232, 244, 242, 3), box(88, 542, 238, 552, 3), box(80, 648, 246, 658, 3)),
  fade(deep, [250, 400], [200, 400], flat([190, 90], [236, 90], [230, 256], [230, 536], [240, 552], [240, 650], [190, 650]), false, .7),
  fill(deep, curve([[106, 108, 1], [116, 90], [138, 72], [160, 68], [184, 72], [206, 90], [214, 108, 1], [214, 222, 1], [106, 222, 1]])), fill('#d9ae54', curve([[114, 116, 1], [124, 114], [132, 92], [160, 80], [188, 92], [196, 114], [206, 120, 1], [206, 214, 1], [114, 214, 1]])), fill('#a77c30', curve([[134, 112], [144, 94], [160, 88], [176, 94], [186, 112], [160, 106]])),
  fill('#b98d3a', oval(160, 164, 47, 47)), fill('#fff1d4', oval(160, 164, 43, 43)), fill('#3a1c10', ...Array.from({ length: 12 }, (_, k) => { const a = k * Math.PI / 6, c = Math.cos(a), s = Math.sin(a); return brush([[160 + c * 31, 164 + s * 31], [160 + c * 38, 164 + s * 38]], k % 3 ? 2.6 : 4, [1, 1]) })),
  fill(deep, box(108, 256, 214, 540, 3)), fill('#2c120a', box(114, 262, 208, 532, 2)), fade(night, [114, 270], [160, 270], box(114, 262, 208, 532, 2), false, .9),
  fill(deep, curve([[100, 586, 1], [112, 576, 1], [214, 576, 1], [226, 586, 1], [226, 624, 1], [214, 634, 1], [112, 634, 1], [100, 624, 1]])), fill(red, curve([[104, 588, 1], [114, 580, 1], [212, 580, 1], [222, 588, 1], [222, 622, 1], [212, 630, 1], [114, 630, 1], [104, 622, 1]])),
] })
/* A second is a second: the pendulum goes to and fro every two of them. */
scene.part('pendulum', { joint: [160, 268], turn: (t) => 6.5 * Math.sin(t * Math.PI), shapes: [fill('#c98a1c', brush([[160, 266], [160, 360], [160, 452]], 6, [1, 1])), fill('#f2a81e', oval(160, 472, 25, 27)), fade('#ffe07a', [150, 456], [170, 484], oval(160, 472, 25, 27), false, .9)] })
const up = (t) => -46 * (winds(t) > 0 || t > 3.8 ? Math.min(1, Math.max(0, (t - .8) / 3)) : 0) * (1 - Math.min(1, Math.max(0, (t - 4.6) / 3.2)))
scene.part('weight, left', { at: (t) => [0, .55 * up(t)], shapes: [fill('#c98a1c', brush([[130, 160], [130, 340]], 2.4, [1, 1])), fill('#f2a81e', box(121, 334, 138, 400, 4)), fade('#ffe07a', [122, 340], [134, 340], box(121, 334, 138, 400, 4), false, .8)], within: { shapes: [fill('#ffffff', box(114, 262, 208, 532, 2))] } })
scene.part('weight, right', { at: (t) => [0, up(t)], shapes: [fill('#c98a1c', brush([[190, 180], [190, 400]], 2.4, [1, 1])), fill('#f2a81e', box(181, 380, 198, 440, 4)), fade('#ffe07a', [182, 384], [194, 384], box(181, 380, 198, 440, 4), false, .8)], within: { shapes: [fill('#ffffff', box(114, 262, 208, 532, 2))] } })
/* The hands jump on with every second. */
const tick = (t) => { const k = Math.floor(t), s = t - k; return k + Math.min(1, s * 9) }
scene.part('hour hand', { joint: [160, 164], turn: () => -58, shapes: [fill('#3a1c10', brush([[160, 168], [160, 142]], 5.4, [1, .5]))] })
scene.part('minute hand', { joint: [160, 164], turn: (t) => 45 * tick(t), shapes: [fill('#3a1c10', brush([[160, 170], [160, 132]], 3.8, [1, .4])), fill('#3a1c10', oval(160, 164, 4.4, 4.4))] })
scene.part('open door', { shapes: [fill(deep, flat([0, 250], [102, 262], [102, 536], [8, 556], [0, 548])), fill(red, flat([2, 252], [94, 262], [94, 534], [10, 552])), fill('#fdeccb', flat([22, 268], [86, 274], [86, 524], [22, 536])), fill('#c9a88c', flat([42, 270], [86, 274], [86, 524], [42, 532])), fill('#e8d5bd', brush([[36, 370], [54, 340], [72, 312]], 3, [.2, .2]), brush([[52, 442], [64, 420], [76, 402]], 3, [.2, .2]), brush([[36, 490], [54, 462], [74, 430]], 3, [.2, .2])), fill('#e39a14', box(96, 294, 104, 320, 2), box(96, 478, 104, 504, 2))] })

/* The grandfather */
scene.part('shoes', { shapes: [fill('#33190f', curve([[398, 664], [350, 660], [326, 674], [316, 686], [322, 692], [372, 688], [398, 686]]), curve([[472, 668], [430, 668], [408, 684], [402, 698], [410, 704], [448, 700], [472, 690]]))] })
scene.part('trousers', { shapes: [fill('#a26a31', flat([346, 430], [480, 430], [476, 670], [424, 668], [404, 520], [398, 664], [348, 660])), fade('#7a4c20', [490, 560], [430, 560], flat([404, 430], [480, 430], [476, 670], [424, 668], [404, 520]), false, .7), fill('#6b4119', brush([[390, 478], [400, 486], [404, 510], [404, 540]], 3.4, [.2, .1]))] })
scene.part('body', { joint: [420, 440], at: (t) => [0, 1.2 * wave(t, 2)], turn: (t) => -.8 * winds(t) + 1 * glad(t) })
const crank = (t) => winds(t) * Math.sin((t - .6) * 6.4)
const p = person(scene, 'grandad', { at: [380, 240], high: 122, to: 448, left: true, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1.3 * wave(t, 2) - 4 * winds(t) + 4 * glad(t), look: (t) => [-4, 4 * winds(t) - 5 * glad(t)], brow: (t) => 5 * glad(t), smile: (t) => .8 + .45 * glad(t), blinks: [.3, 2.6, 4.4, 6.8] } })
const go = (t) => [-2 * winds(t), 2 * crank(t) + 1 * wave(t, 2)]
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [336, 304], elbow: [306, 372], wrist: [254, 336], go, width: [54, 50, 34] })
far.upper()
far.lower()
scene.part('key end', { parent: 'body', joint: [200, 318], at: go, size: (t) => [100, 100 - 34 * Math.abs(crank(t))], shapes: [fill('#e39a14', ...ring(204, 318, 13, 16, 6)), fill(gold, brush([[192, 318], [168, 318]], 6, [1, 1]), flat([170, 318], [175, 318], [175, 330], [170, 330]), flat([179, 318], [184, 318], [184, 328], [179, 328]))] })
scene.part('holds the key', { parent: 'body', at: go })
hand(scene, 'far hand', 'grip', { parent: 'holds the key', at: [254, 334], long: 52, flip: true, angle: 14, turn: (t) => 16 * crank(t) })
p.dressed()
scene.part('hem', { parent: 'body', shapes: [fill(dark, brush([[342, 443], [410, 450], [472, 442]], 6, [.8, .8]))] })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [452, 306], elbow: [462, 400], wrist: [360, 398], go: (t) => [1.5 * wave(t, 2), 1 * wave(t, 2, .3)], width: [60, 56, 38], light: [olive, [490, 320], [474, 326]], fold: 1 })
near.upper()
near.lower()
hand(scene, 'near hand', 'rest', { parent: 'near arm, lower', at: [358, 398], long: 62, flip: true, angle: -4 })
export default scene
