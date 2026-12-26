/* She waters her plants while her phone lies there, and the leaves enjoy it. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, hand, person, sun, wool } from './cast.mjs'
import { flat, lying, ring } from './props.mjs'

const LOOP = 10, scene = new Scene('Time for the plants', 635, 600, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const pour = (t) => ease((t - 1.2) / .9) * (1 - ease((t - 6) / .9)), glad = (t) => hump(t, 6.8, 7.3, 9, 9.6), wet = (t) => ease((t - 2.4) / 2.6) * (1 - ease((t - 9) / .9))
const leafy = '#3b7d35', deep = '#1f5a30', vein = '#174525'

scene.part('window', { shapes: [
  fill('#c9803f', flat([0, 0], [277, 62], [277, 440], [0, 540])), fill('#fff0d2', flat([23, 40], [262, 82], [262, 446], [23, 484])), fill('#e9b46c', flat([23, 28], [262, 80], [262, 86], [23, 42]), flat([246, 80], [262, 82], [262, 446], [246, 446])),
  fill('#cfd9a4', curve([[23, 262], [44, 250], [62, 262], [66, 280], [84, 278], [92, 300], [110, 316], [150, 330], [176, 300], [196, 286], [212, 262], [236, 256], [246, 260, 1], [246, 446, 1], [23, 482, 1]])), fade('#aebf78', [130, 480], [130, 380], flat([23, 340], [246, 340], [246, 446], [23, 482]), false, .7),
] })
const leafAt = (x, y, a, l, w = .42) => { const c = Math.cos(a), s = Math.sin(a), q = (u, v, k) => [x + c * u * l - s * v * l, y + s * u * l + c * v * l, k]; return curve([q(0, 0, 1), q(.3, -w * .5), q(.68, -w * .42), q(1, 0, 1), q(.68, w * .42), q(.3, w * .5)]) }
const twig = (stem, leaves, c, w = 4) => [fill(c, brush(stem, w, [1, .5])), fill(c, ...leaves.map(([x, y, a, l]) => leafAt(x, y, a, l)))]
scene.part('tree outside', { joint: [30, 190], turn: (t) => 2 * wave(t, 2), shapes: twig([[24, 190], [40, 150], [60, 116], [80, 96]], [[44, 118, -1.5, 44], [70, 104, -.55, 52], [68, 116, .25, 54], [36, 164, -.4, 52], [30, 186, .15, 0.1], [50, 180, .4, 58], [26, 210, -.5, 34]], '#9fba6a') })
scene.part('window frame', { shapes: [fill('#c9803f', flat([149, 32], [161, 34], [161, 462], [149, 464]), flat([23, 222], [262, 232], [262, 246], [23, 238]))] })
scene.part('sill', { shapes: [fill('#e8d3a4', curve([[70, 588], [120, 597], [340, 548], [340, 520, 1], [70, 560, 1]])), fill('#b4682f', flat([0, 510], [262, 440], [350, 470], [350, 496], [61, 562], [0, 536])), fill('#e9a85c', flat([0, 510], [262, 446], [350, 480], [350, 496], [61, 562], [0, 534])), fill('#a5592a', flat([0, 534], [61, 562], [61, 591], [0, 562])), fill('#b86c33', flat([61, 562], [350, 494], [350, 520], [61, 591])), fill('#c98343', brush([[80, 530], [130, 522], [170, 510]], 2.4, [.1, .1]), brush([[110, 546], [160, 534], [210, 524]], 2.4, [.1, .1]), brush([[250, 512], [290, 504], [330, 496]], 2.4, [.1, .1]))] })
const pot = (x, y, w, h, c, low) => [fill(low, oval(x + 8, y + h, w * .5, 9)), fill(c, curve([[x - w * .42, y + 26, 1], [x + w * .42, y + 26, 1], [x + w * .33, y + h - 8], [x + w * .2, y + h], [x - w * .2, y + h], [x - w * .33, y + h - 8]])), fade(low, [x + w * .45, y + h], [x, y + h * .6], curve([[x - w * .42, y + 26, 1], [x + w * .42, y + 26, 1], [x + w * .33, y + h - 8], [x + w * .2, y + h], [x - w * .2, y + h], [x - w * .33, y + h - 8]]), false, .7), fill(c, curve([[x - w * .5, y, 1], [x + w * .5, y, 1], [x + w * .49, y + 24], [x + w * .3, y + 32], [x - w * .3, y + 32], [x - w * .49, y + 24]])), fill(low, brush([[x - w * .4, y + 34], [x, y + 38], [x + w * .4, y + 34]], 5, [.2, .2])), fill('#4a2412', oval(x, y + 2, w * .43, 7))]
/* Every leaf hangs a little until there has been water. */
const plant = (name, [x, y], leaves, s, colour = deep) => leaves.forEach(([px, py, a, l, w = .5], n) => {
  const side = Math.cos(a) >= 0 ? 1 : -1, droop = Math.abs(Math.cos(a)) > .15 ? 7 : 2
  scene.part(`${name}, leaf ${n + 1}`, { joint: [x, y], turn: (t) => side * droop * (1 - wet(t - n * .08)) + 1.4 * wave(t, 3, s + n * .17), shapes: [fill('#4f8f3e', brush([[x, y], [(x + px) / 2 + side * -4, (y + py) / 2], [px, py]], 5, [1, .6])), fill(n % 2 ? leafy : colour, leafAt(px, py, a, l, w)), fill(vein, brush([[px, py], [px + Math.cos(a) * l * .5, py + Math.sin(a) * l * .5], [px + Math.cos(a) * l * .92, py + Math.sin(a) * l * .92]], 2.4, [.6, .1]))] })
})
/* Behind: the plant in the brown pot */
scene.part('brown plant', { joint: [284, 378], turn: (t) => 1.6 * wave(t, 2, .4), shapes: [...twig([[282, 380], [276, 340], [254, 290]], [[274, 336, -2.6, 36], [276, 330, -1.3, 32], [264, 310, -2.8, 32], [266, 306, -1.1, 30], [255, 292, -1.8, 30], [278, 360, -2.7, 32]], deep, 4), ...twig([[288, 380], [292, 330], [312, 262]], [[290, 350, -.4, 38], [293, 330, -2.4, 30], [296, 318, -.5, 38], [302, 296, -2.3, 28], [304, 292, -.4, 36], [310, 272, -2.2, 30], [312, 264, -1.0, 34]], deep, 4)] })
scene.part('brown pot', { shapes: [fill('#7a4329', curve([[250, 378, 1], [318, 378, 1], [314, 460], [300, 470], [268, 470], [256, 460]])), fill('#4a2412', oval(284, 378, 34, 6))] })
/* The hanging pot */
scene.part('hanging pot', { joint: [234, 58], turn: (t) => 1.8 * wave(t, 2) + .6 * wave(t, 5, .2), shapes: [fill(vein, brush([[234, 58], [224, 100], [212, 150]], 3.4, [1, 1]), brush([[234, 58], [246, 100], [258, 150]], 3.4, [1, 1]), oval(234, 58, 5, 5)), fill('#e4643f', curve([[202, 168, 1], [268, 168, 1], [262, 200], [248, 216], [222, 216], [208, 200]])), fade('#b8432a', [270, 210], [230, 190], curve([[202, 168, 1], [268, 168, 1], [262, 200], [248, 216], [222, 216], [208, 200]]), false, .8),
  ...twig([[206, 166], [206, 210], [214, 250]], [[206, 196, 2.4, 32], [208, 214, .6, 30], [212, 230, 2.2, 28], [214, 240, .7, 26], [214, 250, 1.9, 32]], leafy, 3), ...twig([[266, 160], [274, 200], [270, 244]], [[270, 180, .6, 32], [272, 206, 2.4, 26], [272, 214, .8, 30], [270, 238, 1.7, 34]], deep, 3), fill(leafy, ...[[222, 148, -2.4, 40], [230, 150, -1.2, 42], [212, 152, 2.9, 42], [208, 158, 2.3, 34], [250, 152, -.5, 42], [262, 156, .4, 38], [236, 158, 1.2, 30], [220, 156, 1.6, 28]].map(([x, y, a, l]) => leafAt(x, y, a, l, .5))), fill(deep, ...[[240, 148, -1.6, 40], [216, 150, -2.9, 36], [256, 158, .9, 34], [246, 160, 1.9, 28]].map(([x, y, a, l]) => leafAt(x, y, a, l, .5)))] })
plant('big plant', [84, 440], [[80, 352, -2.1, 82, .56], [88, 326, -1.05, 78, .5], [100, 372, -.5, 80, .5], [72, 404, 2.95, 62, .62], [100, 398, .55, 58, .62]], 0)
scene.part('orange pot', { shapes: pot(82, 438, 94, 92, '#e98a24', '#b85a14') })
plant('small plant', [180, 434], [[176, 352, -1.75, 44, .5], [184, 330, -1.0, 40, .46], [188, 346, -.4, 42, .46], [172, 392, -2.7, 40, .5], [190, 376, -.45, 48, .46], [190, 414, -.5, 36, .5], [172, 420, -2.5, 34, .5]], .3, leafy)
scene.part('red pot', { shapes: pot(179, 432, 78, 76, '#dc5f32', '#a33c1c') })
scene.part('phone', { shapes: lying([[222, 492], [282, 476], [312, 486], [250, 506]], { thick: 6, light: '#dfe8c6', r: 7 }) })

/* The grandmother */
scene.part('skirt', { shapes: [fill('#173f25', flat([384, 500], [462, 500], [462, 600], [380, 598]))] })
scene.part('body', { joint: [470, 600], at: (t) => [0, .9 * wave(t, 3)], turn: (t) => -1.4 * pour(t) + 1 * glad(t) })
const g = person(scene, 'gran', { at: [458, 222], high: 150, left: true, to: 599, parent: 'body', loop: LOOP, act: {
  turn: (t) => -5 - 3 * pour(t) + 5 * glad(t) + .8 * wave(t, 2), look: (t) => [-6 + 2 * glad(t), 6 - 4 * glad(t)], brow: (t) => 6 * glad(t), smile: (t) => .9 + .4 * glad(t), blinks: [.7, 3.2, 5.6, 7.4] } })
/* The can turns around the hand that holds it. */
const at = (t) => [-26 * pour(t) + 1.5 * wave(t, 2), -8 * pour(t) + 1.5 * wave(t, 3)], tip = (t) => -19 * pour(t)
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [372, 292], elbow: [346, 452], wrist: [306, 452], go: (t) => { const [x, y] = at(t); const a = tip(t) * Math.PI / 180, c = Math.cos(a), s = Math.sin(a); return [x + 82 - 82 * c - 96 * s, y - 96 - 82 * s + 96 * c] }, width: [70, 60, 40], colour: wool, light: [sun, [342, 280], [360, 294]], cuff: 0 })
far.upper()
g.dressed()
far.lower()
/* Drops leave the rose one after the other and fall on the small plant. */
const DROPS = 9
Array.from({ length: DROPS }, (_, n) => {
  const s = (t) => ((t * 1.6 + n / DROPS) % 1), x0 = 200 - (n % 3) * 9
  scene.part(`drop ${n + 1}`, { joint: [x0, 396], at: (t) => [-16 * s(t), 6 + 46 * s(t) ** 1.6], alpha: (t) => 100 * hump(t, 2.1, 2.3, 6, 6.2) * (1 - ease((s(t) - .8) / .2)), shapes: [fill('#6fb7cf', curve([[x0, 390, 1], [x0 + 4, 398], [x0, 403], [x0 - 4, 398]]))] })
})
scene.part('can', { parent: 'body', joint: [394, 356], at, turn: tip, shapes: [
  fill('#e4734f', ...ring(388, 366, 30, 44, 11)), fill('#f4a383', brush([[332, 428], [290, 402], [246, 384]], 17, [1.1, .7])), fill('#e4734f', curve([[246, 366, 1], [250, 382], [246, 396], [226, 398, 1], [230, 380], [240, 368]])), fill('#a8432a', oval(233, 383, 5, 16, .35)),
  fill('#fbab87', curve([[293, 368, 1], [358, 342, 1], [402, 420], [400, 432], [370, 452], [330, 462], [316, 456], [306, 420]])), fade('#e4734f', [404, 420], [350, 410], curve([[358, 342, 1], [402, 420], [400, 432], [370, 452], [350, 458], [340, 380]]), false, .7), fill('#fbbb9b', oval(326, 355, 35, 14, -.36)), fill('#c24a30', oval(328, 354, 24, 7, -.36)),
] })
scene.part('holds the can', { parent: 'body', at })
hand(scene, 'far hand', 'grip', { parent: 'far arm, lower', at: [312, 452], long: 60, flip: true, angle: 26, turn: (t) => -.7 * far.fore(t) + tip(t) })
hand(scene, 'near hand', 'grip', { parent: 'holds the can', at: [462, 386], long: 86, flip: true, angle: 20, turn: (t) => .5 * tip(t) })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [560, 300], elbow: [580, 440], wrist: [464, 388], go: at, width: [104, 96, 60], colour: wool, low: '#174525', light: [sun, [606, 280], [584, 296]], fold: 1 })
near.upper()
near.lower()
export default scene
