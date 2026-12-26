/* She hangs up an empty frame, puts it straight, and one after the other the family appears in it. */
import { Scene, brush, curve, ease, fade, fill, hump, oval, path } from './rig.mjs'
import { hole, pop } from './draw.mjs'
import { arm, cream, creamLow, green, hand, person, skin } from './cast.mjs'
import { flat, leg, wood, woodLow } from './props.mjs'

const LOOP = 10, scene = new Scene('A frame for the family', 430, 600, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const tilt = path([[0, 5], [.7, 5], [1.5, -2.5], [2.1, 1], [2.6, 0], [9.2, 0], [10, 5]]), glad = (t) => hump(t, 3.4, 4, 7.8, 8.6), nail = [313, 10]
const swing = ([x, y]) => (t) => { const a = tilt(t) * Math.PI / 180, dx = x - nail[0], dy = y - nail[1]; return [nail[0] + dx * Math.cos(a) - dy * Math.sin(a) - x, nail[1] + dx * Math.sin(a) + dy * Math.cos(a) - y] }

scene.part('ground', { shapes: [fill('#efdcb6', oval(200, 576, 198, 22)), fill('#dcc494', oval(64, 580, 50, 10), oval(150, 570, 46, 9), oval(252, 580, 72, 11))] })
scene.part('shadow of the frame', { joint: nail, turn: tilt, shapes: [fill('#eadfca', flat([246, 60], [406, 50], [406, 278], [246, 264]))] })
scene.part('frame', { joint: nail, turn: tilt, shapes: [
  fill('#7d4220', brush([[282, 48], [313, 10]], 2.6, [1, 1]), brush([[313, 10], [354, 44]], 2.6, [1, 1])), fill('#6b6f70', oval(313, 9, 6, 6)),
  fill(wood, flat([238, 48], [398, 42], [398, 268], [238, 256])), fill('#e9a860', flat([238, 48], [398, 42], [386, 52], [250, 58])), fill(woodLow, flat([398, 42], [398, 268], [380, 252], [380, 58])), fill('#c27635', flat([238, 256], [398, 268], [380, 250], [258, 240])),
  fill('#fff5e2', flat([258, 68], [372, 64], [372, 246], [258, 238])), fade('#ead6ae', [258, 80], [276, 80], flat([258, 68], [372, 64], [372, 246], [258, 238]), false, .7), fill('#b06a30', brush([[262, 52], [320, 50], [372, 50]], 2, [.1, .1]), brush([[246, 90], [247, 150], [246, 220]], 2, [.1, .1]), brush([[290, 250], [330, 254], [364, 256]], 2, [.1, .1])),
] })
/* The family in the frame */
const face = (k, x, y, r, at, wear, hair) => scene.part(`picture ${k}`, { parent: 'frame', joint: [x, y + r * 2.6], size: (t) => { const s = 100 * pop(at)(t) * (1 - ease((t - 8.7) / .4)); return [s, s] }, shapes: [
  ...hair[0], fill(wear, curve([[x - r * 1.5, y + r * 2.9, 1], [x - r * 1.35, y + r * 1.7], [x - r * .6, y + r * 1.15], [x + r * .6, y + r * 1.15], [x + r * 1.35, y + r * 1.7], [x + r * 1.5, y + r * 2.9, 1]])), fill(skin, brush([[x, y + r * .6], [x, y + r * 1.4]], r * .8, [1, .8])), fill(skin, oval(x, y, r * .92, r)), ...hair[1],
  fill('#1a110a', oval(x - r * .34, y + r * .02, r * .1, r * .14), oval(x + r * .34, y + r * .02, r * .1, r * .14), brush([[x - r * .3, y + r * .4], [x, y + r * .56], [x + r * .3, y + r * .4]], r * .12, [.6, .6])), fade('#dc431c', [x - r * .55, y + r * .3], [x - r * .2, y + r * .3], oval(x - r * .55, y + r * .3, r * .3, r * .26), true, .7), fade('#dc431c', [x + r * .55, y + r * .3], [x + r * .85, y + r * .3], oval(x + r * .55, y + r * .3, r * .3, r * .26), true, .7),
] })
const cap = (x, y, r, c) => fill(c, curve([[x - r * 1.02, y + r * .1], [x - r * 1.08, y - r * .5], [x - r * .5, y - r * 1.16], [x + r * .5, y - r * 1.16], [x + r * 1.08, y - r * .5], [x + r * 1.02, y + r * .1], [x + r * .7, y - r * .42], [x, y - r * .5], [x - r * .7, y - r * .42]]))
face('1', 290, 134, 17, 3.2, green, [[], [cap(290, 134, 17, '#cbbfc2')]])
face('2', 341, 136, 16, 3.8, '#afd647', [[fill('#d0c2c6', curve([[320, 142], [322, 122], [341, 114], [360, 122], [362, 142], [358, 156], [341, 158], [324, 156]]))], [cap(341, 136, 16, '#d0c2c6'), fill(green, ...[-5.6, 5.6].flatMap((d) => [oval(341 + d, 137, 5, 4.4), hole(oval(341 + d, 137, 3.8, 3.2))]))]])
face('3', 316, 178, 18, 4.4, '#17381f', [[], [fill('#291910', oval(300, 168, 8, 8), oval(308, 160, 8.5, 8), oval(319, 158, 9, 8), oval(330, 163, 8, 8), oval(333, 172, 6.5, 7)), fill('#a9d242', flat([292, 214], [340, 214], [341, 222], [291, 222]))]])

/* The stool with the hammer */
scene.part('stool', { shapes: [
  leg(236, 460, 232, 556, 16, 14, '#c47a16'), leg(300, 455, 318, 566, 17, 14, '#d98d1c'), fill('#c47a16', brush([[196, 526], [236, 512], [300, 520]], 8, [1, 1])), leg(196, 455, 174, 578, 18, 15, '#f0ab2c'), fill('#f0ab2c', brush([[190, 526], [244, 540], [306, 524]], 9, [1, 1])), leg(254, 460, 256, 592, 19, 17, '#f0ab2c'),
  fill('#d98d1c', curve([[176, 438, 1], [316, 438, 1], [314, 454], [280, 466], [246, 468], [212, 466], [178, 454]])), fill('#f7b93c', oval(246, 438, 70, 20)), fade('#ffd673', [200, 422], [240, 446], oval(246, 438, 70, 20), false, .7),
  fill('#5e3120', brush([[200, 440], [240, 430]], 13, [1, 1])), fill('#d98d1c', brush([[238, 431], [264, 424]], 8, [1, 1])), fill('#6d7274', curve([[250, 402, 1], [268, 404], [282, 414], [298, 426], [294, 438], [282, 440], [272, 428], [262, 416], [250, 412, 1]])),
] })
scene.part('tape', { shapes: [fill('#e0c793', curve([[340, 560, 1], [392, 560, 1], [392, 580], [366, 590], [340, 580]]), flat([322, 582], [342, 574], [346, 592], [326, 598])), fill('#f2ddb0', oval(366, 560, 26, 10)), fill('#8a6a44', oval(366, 560, 16, 6))] })

/* She */
scene.part('shoes', { shapes: [fill(skin, flat([38, 535], [68, 535], [72, 558], [36, 558]), flat([116, 530], [146, 530], [152, 556], [116, 552])), fill('#173a22', curve([[32, 556], [44, 566], [66, 566], [86, 576], [95, 588], [84, 594], [54, 590], [32, 580], [28, 568]]), curve([[112, 550], [124, 560], [146, 556], [170, 556], [188, 566], [182, 576], [150, 575], [118, 568], [110, 560]]))] })
scene.part('trousers', { shapes: [fill('#1d4229', flat([36, 340], [164, 340], [154, 536], [106, 532], [103, 430], [78, 542], [26, 536])), fade('#0f2a18', [170, 440], [110, 440], flat([106, 340], [164, 340], [154, 536], [106, 532]), false, .6), fill('#0f2a18', brush([[130, 356], [116, 368], [110, 400], [106, 440]], 3.4, [.2, .1]), brush([[27, 522], [50, 528], [78, 524]], 2.6, [.4, .4]), brush([[107, 522], [130, 526], [155, 522]], 2.6, [.4, .4]))] })
scene.part('body', { joint: [100, 350], at: (t) => [0, 1 * wave(t, 3)], turn: (t) => .22 * tilt(t) - 1.4 * glad(t) })
const m = person(scene, 'mum', { at: [110, 150], high: 100, to: 364, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1.5 * wave(t, 2) - .7 * tilt(t) - 5 * glad(t), look: (t) => [4, -3 + 2 * glad(t)], brow: (t) => 5 * hump(t, .3, .8, 2.4, 2.8) + 5 * glad(t), smile: (t) => .9 + .4 * glad(t), blinks: [.4, 2.8, 5, 7.6] } })
const hi = swing([238, 80]), lo = swing([238, 230])
const free = (f, x, y) => (t) => { const [a, b] = f(t), g = glad(t); return [a + x * g, b + y * g] }
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [152, 190], elbow: [198, 184], wrist: [224, 108], go: hi, width: [48, 44, 30], colour: cream, low: creamLow })
far.upper()
far.lower()
hand(scene, 'far hand', 'grip', { parent: 'far arm, lower', at: [225, 104], long: 46, angle: -44 })
m.dressed()
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [62, 196], elbow: [92, 274], wrist: [206, 244], go: free(lo, -92, 34), width: [52, 48, 32], colour: cream, low: creamLow, light: ['#fff6dc', [34, 220], [48, 226]], fold: -1 })
near.upper()
near.lower()
scene.part('pocket', { parent: 'body', shapes: [fill(creamLow, ...[[[50, 308], [47, 330], [46, 344], [54, 351]], [[54, 351], [70, 353], [80, 350]], [[80, 350], [86, 334], [89, 313]], [[50, 308], [68, 311], [89, 313]]].map((l) => brush(l, 2.2, [.7, .7])))] })
hand(scene, 'near hand', 'grip', { parent: 'near arm, lower', at: [207, 243], long: 50, angle: -10 })
scene.start = [16, 0]
export default scene
