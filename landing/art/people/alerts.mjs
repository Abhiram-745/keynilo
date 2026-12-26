/* She writes from her armchair, and somewhere else her daughter's phone hums: she reads it at once. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, cream, creamLow, dark, green, hand, leaf, olive, person, sun, wool } from './cast.mjs'
import { box, flat, leg, phoneBody, wood, woodDark, woodLow } from './props.mjs'

const LOOP = 9, scene = new Scene('An alert', 1000, 580, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const types = (t) => hump(t, .2, .5, 1.8, 2.1), tap = (t, k) => types(t) * Math.max(0, Math.sin(t * 13 + k * Math.PI)), SEND = 2.3, LAND = 3.5
const reads = (t) => hump(t, 3.7, 4.1, 6, 6.5), glad = (t) => hump(t, 5.4, 5.9, 7.9, 8.6), buzz = (t) => t > LAND && t < LAND + .5 ? Math.sin((t - LAND) * 75) * (1 - (t - LAND) * 2) : 0
const chair = '#f6e8cf', shade = '#e2cb9f', edge = '#cbb287'

scene.part('wall between', { shapes: [fill('#ead9bb', box(496, 60, 500, 580, 1))] })
scene.part('armchair', { shapes: [
  fill(chair, curve([[64, 450, 1], [30, 420], [8, 330], [2, 280], [14, 252], [60, 228], [140, 216], [230, 214], [290, 222], [320, 246], [336, 320], [440, 420, 1], [460, 450], [458, 580, 1], [70, 580, 1]])), fill(shade, curve([[20, 258], [40, 262], [52, 300], [60, 425, 1], [32, 420], [10, 330], [6, 280]])), fade(shade, [230, 240], [150, 300], curve([[130, 224], [300, 226], [330, 300], [330, 440, 1], [90, 430, 1], [80, 300]]), false, .8),
  fill(chair, curve([[372, 420], [420, 402], [456, 414], [474, 444], [470, 474], [458, 490, 1], [458, 580, 1], [420, 580, 1], [360, 460]])), fill(edge, brush([[456, 418], [434, 424], [421, 446], [420, 480]], 3.6, [.2, .2])),
] })
scene.part('gran, body', { joint: [220, 440], at: (t) => [0, 1.4 * wave(t, 3)] })
const g = person(scene, 'gran', { at: [222, 248], high: 146, parent: 'gran, body', loop: LOOP, act: {
  turn: (t) => 1.4 * wave(t, 2) + 3 * types(t) - 3 * glad(t), look: (t) => [4 - 1 * glad(t), 5 - 3 * hump(t, 2.2, 2.6, 3.6, 4)], brow: (t) => 5 * hump(t, 2.2, 2.6, 3.4, 4) + 3 * glad(t), smile: (t) => .7 + .3 * hump(t, 2.2, 2.6, 8, 8.8) + .25 * glad(t), blinks: [1, 2.9, 5, 7.7] } })
g.dressed()
scene.part('gran, legs', { shapes: [
  fill(dark, curve([[196, 580, 1], [200, 510], [220, 470], [250, 452], [320, 438], [380, 454], [418, 490], [434, 540], [440, 580, 1]])), fill(green, curve([[262, 580, 1], [250, 530], [230, 490], [250, 454], [320, 440], [372, 452], [410, 482], [428, 530], [438, 580, 1]])), fade(olive, [390, 452], [366, 480], curve([[320, 440], [372, 452], [410, 482], [428, 530], [400, 510], [350, 470]]), false, .7), fill(dark, brush([[292, 466], [330, 486], [356, 520], [370, 578]], 5, [.1, .5])),
] })
const G = (k) => (t) => [1.4 * wave(t, 2), 2 * wave(t, 3) + 2.5 * tap(t, k)]
const gFar = arm(scene, 'gran, other arm', { parent: 'gran, body', shoulder: [310, 300], elbow: [374, 398], wrist: [352, 368], go: G(1), width: [66, 66, 46], colour: wool, low: '#386a16' })
gFar.upper()
gFar.lower()
scene.part('gran, phone', { parent: 'gran, body', joint: [335, 310], at: (t) => [1.4 * wave(t, 2), 2 * wave(t, 3)], turn: (t) => tap(t, 0) - tap(t, 1), shapes: [fill(phoneBody, curve([[298, 358, 1], [302, 300], [312, 270], [322, 262], [364, 262], [374, 268], [372, 282], [350, 360, 1]])), fill('#1d4a2c', curve([[312, 270], [322, 262], [364, 262], [374, 268], [373, 276], [362, 268], [326, 268]])), fill('#fcc51f', oval(359, 278, 5, 5))] })
hand(scene, 'gran, other hand', 'grip', { parent: 'gran, body', at: [380, 352], long: 62, flip: true, angle: 26, turn: (t) => 4 * tap(t, 1) })
const gNear = arm(scene, 'gran, near arm', { parent: 'gran, body', shoulder: [126, 300], elbow: [138, 414], wrist: [244, 372], go: G(0), width: [84, 80, 48], colour: wool, low: '#386a16', light: [sun, [88, 330], [108, 334]] })
gNear.upper()
gNear.lower()
scene.part('gran, folds', { parent: 'gran, near arm, lower', shapes: [fill(leaf, brush([[136, 402], [160, 382], [200, 366], [234, 350]], 4, [.1, .4]), brush([[124, 386], [142, 376], [166, 378]], 3.6, [.1, .1]))] })
hand(scene, 'gran, near hand', 'grip', { parent: 'gran, near arm, lower', at: [242, 372], long: 84, angle: -12, turn: (t) => -4 * tap(t, 0) })
scene.part('arm of the chair', { shapes: [
  fill(chair, curve([[64, 428], [110, 432], [160, 446], [188, 468], [196, 500], [197, 580, 1], [42, 580, 1], [34, 500], [18, 474], [24, 446]])), fade(shade, [80, 590], [90, 490], curve([[36, 500, 1], [146, 526, 1], [148, 580, 1], [42, 580, 1]]), false, 1), fill(edge, brush([[172, 452], [140, 452], [124, 476], [128, 506], [146, 528], [148, 578]], 3.6, [.2, .8]), brush([[42, 502], [90, 514], [134, 526]], 3.4, [.1, .1])),
] })

/* The daughter at her desk */
scene.part('chair', { shapes: [leg(582, 510, 574, 580, 24, 16), leg(665, 540, 665, 580, 22, 18), leg(570, 410, 590, 520, 16, 14), fill(wood, curve([[556, 306], [600, 296, 1], [608, 410, 1], [560, 416], [548, 380], [540, 330]])), fade('#e9ab62', [540, 300], [580, 340], curve([[556, 306], [600, 296, 1], [604, 340, 1], [546, 350], [540, 330]]), false, .8), fill(woodLow, curve([[574, 510], [600, 496], [700, 500], [730, 530], [720, 552], [660, 556], [600, 546], [576, 530]])), fill(wood, curve([[574, 506], [600, 492], [700, 496], [730, 524], [660, 538], [600, 528]]))] })
scene.part('mum, body', { joint: [700, 480], at: (t) => [0, 1.4 * wave(t, 3, .4)] })
const m = person(scene, 'mum', { at: [732, 231], high: 112, parent: 'mum, body', loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2, .4) + 4 * reads(t) - 2.5 * glad(t) - 3 * hump(t, .6, 1, 2.6, 3.2), look: (t) => [3 + 2 * reads(t) - 1 * glad(t), 1 + 4 * reads(t)], brow: (t) => 7 * hump(t, 3.5, 3.7, 4.2, 4.7) + 3 * glad(t), smile: (t) => .8 + .35 * glad(t) - .25 * hump(t, 3.6, 3.9, 5, 5.6), blinks: [1.4, 3.45, 5.3, 8.2] } })
const M = (t) => [1.4 * wave(t, 2, .4), 2 * wave(t, 3, .3) - 6 * reads(t)]
m.dressed()
scene.part('mum, legs', { shapes: [fill(dark, curve([[602, 494, 1], [640, 480], [700, 452], [780, 470], [838, 494], [850, 530], [840, 580, 1], [736, 580, 1], [728, 540], [660, 530], [620, 514]]))] })
scene.part('desk', { shapes: [
  leg(706, 440, 703, 580, 34, 26, '#b9672f'), leg(902, 470, 900, 580, 34, 28, '#b9672f'), fill(woodLow, flat([704, 440], [906, 470], [906, 512], [710, 486])), fill(woodDark, flat([906, 470], [1000, 428], [1000, 468], [906, 512])),
  fill('#bf6f33', flat([669, 424], [906, 453], [906, 474], [669, 442])), fill('#96502a', flat([906, 453], [1000, 412], [1000, 432], [906, 474])), fill(wood, flat([669, 424], [890, 355], [1000, 366], [1000, 412], [906, 453])), fade('#e9ab62', [890, 350], [860, 430], flat([669, 424], [890, 355], [1000, 366], [1000, 412], [906, 453]), false, .7),
] })
const glow = (t) => .75 + .25 * hump(t, 3.4, 3.6, 8, 8.8)
scene.part('lamp', { shapes: [
  fill('#c76f12', brush([[948, 360], [962, 316], [978, 272]], 8, [1, 1]), brush([[978, 270], [955, 240], [930, 210]], 8, [1, 1])), fill('#e09018', oval(978, 270, 9, 9)), fill('#d9870f', curve([[912, 364], [984, 364, 1], [983, 374], [948, 381], [914, 374]])), fill('#fbb21d', oval(948, 363, 36, 11)),
] })
scene.part('light', { joint: [886, 258], alpha: (t) => 100 * glow(t), shapes: [fade('#ffdf8a', [886, 262], [830, 400], curve([[850, 236, 1], [916, 278, 1], [960, 410, 1], [740, 410, 1]]), false, .5)] })
scene.part('shade', { shapes: [fill('#f9ab1a', curve([[902, 190], [918, 183], [932, 192], [934, 204], [926, 214], [928, 240], [922, 266], [912, 278, 1], [848, 234, 1], [856, 218], [878, 206], [896, 204]])), fade('#ffd257', [866, 206], [900, 236], curve([[902, 190], [918, 183], [926, 200], [900, 240], [848, 234, 1], [856, 218], [878, 206], [896, 204]]), false, .8), fill('#fff0b4', curve([[848, 233], [862, 234], [890, 248], [912, 270], [912, 277], [896, 276], [866, 260], [850, 242]])), fill('#ffffff', oval(882, 254, 13, 9, .5))] })
scene.part('notebook', { shapes: [fill(green, flat([814, 416], [896, 434], [948, 404], [860, 384])), fill('#e6d2a6', flat([818, 412], [896, 428], [946, 400], [866, 382])), fill('#fff4dd', flat([818, 404], [894, 420], [946, 392], [868, 378])), fill('#c9ac78', ...[[842, 408, 872, 396], [858, 412, 890, 398], [874, 415, 906, 401]].map(([x, y, p, q]) => brush([[x, y], [(x + p) / 2, (y + q) / 2], [p, q]], 2.4, [.2, .2]))), fill(green, ...[892, 905, 919, 932].map((x, k) => brush([[x - 4, 387 + k * 1.8], [x, 379 + k * 1.8], [x + 6, 384 + k * 1.8]], 2.6, [.8, .8])))] })
scene.part('mum, phone', { parent: 'mum, body', joint: [840, 350], at: (t) => { const [x, y] = M(t); return [x + 2.4 * buzz(t), y] }, turn: (t) => -4 * reads(t) + 2 * buzz(t), shapes: [fill(phoneBody, curve([[796, 380], [828, 318], [838, 308], [878, 307], [885, 314], [880, 326], [844, 384], [832, 388], [800, 389]])), fill('#1d4a2c', curve([[828, 318], [838, 308], [878, 307], [885, 314], [874, 313], [840, 314]]))] })
/* It lights up on her face. */
hand(scene, 'mum, far hand', 'grip', { parent: 'mum, phone', at: [876, 366], long: 50, flip: true, angle: 8 })
const mNear = arm(scene, 'mum, near arm', { parent: 'mum, body', shoulder: [634, 290], elbow: [644, 402], wrist: [756, 378], go: M, width: [72, 70, 44], colour: cream, low: creamLow, light: ['#fff6dc', [600, 330], [618, 334]] })
mNear.upper()
mNear.lower()
scene.part('mum, folds', { parent: 'mum, near arm, lower', shapes: [fill(creamLow, brush([[646, 390], [664, 372], [690, 366], [736, 360]], 3.8, [.1, .4]), brush([[640, 366], [654, 362], [670, 366]], 3.2, [.1, .1]))] })
hand(scene, 'mum, near hand', 'grip', { parent: 'mum, near arm, lower', at: [754, 378], long: 66, angle: -14, turn: (t) => -5 * Math.max(0, Math.sin(t * 5)) * hump(t, 4.6, 4.9, 5.6, 6) })
/* What travels from one to the other */
const way = (t) => ease((t - SEND) / (LAND - SEND)), from = [346, 250], to = [846, 296]
const spot = (t) => { const k = way(t); return [from[0] + (to[0] - from[0]) * k, from[1] + (to[1] - from[1]) * k - 170 * Math.sin(Math.PI * k) * (1 - .1 * k)] }
scene.part('message', { joint: [346, 250], at: (t) => { const [x, y] = spot(t); return [x - from[0], y - from[1]] }, turn: (t) => -42 + 88 * way(t), alpha: (t) => 100 * hump(t, SEND - .15, SEND + .1, LAND - .12, LAND + .05), size: (t) => { const s = 100 * hump(t, SEND - .2, SEND + .2, LAND - .2, LAND + .15); return [s, s] }, shapes: [fill('#fdc72b', curve([[318, 258, 1], [384, 250, 1], [326, 232, 1], [338, 249, 1]])), fill('#e39a10', curve([[318, 258, 1], [384, 250, 1], [334, 270, 1], [338, 256, 1]]))] })
;[0, .18].forEach((late, k) => [-1, 1].forEach((s) => scene.part(`hum ${k} ${s}`, { parent: 'mum, phone', joint: [840, 348], alpha: (t) => 100 * hump(t, LAND + late, LAND + late + .1, LAND + late + .3, LAND + late + .55), shapes: [fill('#f2a512', brush(s < 0 ? [[806 - k * 12, 330 - k * 3], [798 - k * 12, 342 - k * 3], [792 - k * 12, 356 - k * 3]] : [[892 + k * 12, 336 + k * 2], [886 + k * 12, 350 + k * 2], [878 + k * 12, 362 + k * 2]], 4, [.4, .4]))] })))
export default scene
