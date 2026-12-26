/* All is well: the grandmother has her tea in the armchair, and wiggles her foot. */
import { Scene, brush, curve, fade, fill, hump, oval } from './rig.mjs'
import { arm, dark, green, hand, mug, olive, person, skin, steam, sun, wool } from './cast.mjs'
import { flat, leg, teapot, woodDark, woodLow } from './props.mjs'

const LOOP = 10, scene = new Scene('A cup of tea', 620, 704, LOOP), low = '#386a16'
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const sip = (t) => hump(t, 1.6, 2.6, 3.7, 4.7), glad = (t) => hump(t, 4.2, 4.8, 7, 7.8), reads = (t) => hump(t, 6.6, 7.2, 9.4, 9.9)
const chair = '#f8ead0', shade = '#e3cda1', edge = '#cbb287'

scene.part('armchair', { shapes: [
  leg(118, 570, 122, 622, 30, 24), leg(568, 580, 566, 634, 34, 26), leg(256, 620, 256, 680, 40, 28),
  fill(chair, curve([[66, 380, 1], [46, 290], [42, 236], [54, 206], [90, 188], [160, 180], [240, 176], [330, 176], [380, 188], [404, 220], [412, 280], [440, 360, 1], [560, 360], [604, 374], [618, 410], [606, 450], [594, 470], [594, 580], [580, 590], [440, 612, 1], [300, 626], [240, 632], [150, 606], [92, 580], [78, 500]])), fill(shade, curve([[62, 216], [84, 224], [98, 270], [106, 340], [108, 380, 1], [66, 380, 1], [48, 290], [46, 236]])), fade(shade, [250, 190], [200, 260], curve([[140, 186], [360, 184], [400, 230], [410, 380, 1], [120, 380, 1], [130, 260]]), false, .7),
  fade(shade, [560, 380], [470, 350], curve([[400, 330, 1], [450, 330, 1], [560, 360], [580, 400], [560, 470], [420, 470, 1]]), false, .9), fill(edge, brush([[590, 382], [560, 388], [546, 414], [548, 450], [560, 500], [556, 560]], 3.6, [.2, .5])), fill('#efdcb6', curve([[290, 500], [370, 508], [390, 560], [420, 612, 1], [290, 626, 1]])), fill(edge, brush([[292, 560], [340, 560], [388, 556]], 3.4, [.3, .1])),
] })
scene.part('body', { joint: [262, 380], at: (t) => [0, 1.5 * wave(t, 3)] })
const g = person(scene, 'gran', { at: [264, 196], high: 154, to: 400, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1.4 * wave(t, 2) - 4 * sip(t) + 3 * reads(t) - 2 * glad(t), look: (t) => [3, 3 * sip(t) + 6 * reads(t)], brow: (t) => 5 * sip(t) + 3 * glad(t), smile: (t) => 1 + .35 * glad(t) - .6 * sip(t), shut: (t) => Math.max(hump(t, 2.6, 2.8, 3.5, 3.7), .9 * hump(t, 5, 5.2, 6.1, 6.3)), blinks: [.8, 4.5, 7.2, 9] } })
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [368, 250], elbow: [420, 322], wrist: [506, 348], go: (t) => [0, 1 * wave(t, 3)], width: [70, 62, 42], colour: wool, low, fold: 1 })
g.dressed()
/* Legs, feet and the book on her lap */
scene.part('foot, far', { joint: [530, 620], turn: (t) => 7 * Math.sin(t * 5.2) * hump(t, 4.4, 5, 8.6, 9.4), shapes: [fill(skin, curve([[486, 600, 1], [530, 600, 1], [534, 640], [500, 652]])), fill(green, curve([[498, 656], [520, 642], [548, 640], [576, 654], [590, 672], [586, 684], [560, 686], [520, 684], [500, 676]]))] })
scene.part('legs', { shapes: [
  fill(dark, curve([[290, 390, 1], [360, 372], [460, 392], [510, 410], [526, 450], [540, 540], [544, 606, 1], [494, 612, 1], [470, 520]])), fill(green, curve([[286, 392, 1], [340, 396], [440, 408], [474, 434], [482, 480], [492, 560], [496, 634, 1], [416, 634, 1], [390, 570], [370, 510, 1], [292, 494, 1]])), fade(olive, [470, 410], [440, 440], curve([[340, 396], [440, 408], [474, 434], [482, 480], [460, 460], [420, 430]]), false, .7),
  fill('#7a3517', curve([[438, 634, 1], [488, 634, 1], [486, 644], [440, 646]])), fill(skin, curve([[438, 642, 1], [486, 640, 1], [494, 662], [470, 674], [442, 664]])), fill(green, curve([[436, 660], [444, 654], [466, 668], [488, 656], [512, 654], [540, 672], [548, 690], [540, 700], [500, 702], [460, 696], [438, 684]])),
  fill('#d8c08f', flat([310, 420], [380, 452], [446, 432], [508, 396], [440, 372], [382, 392])), fill('#fff6e2', curve([[310, 410, 1], [340, 398], [382, 392, 1], [446, 420, 1], [420, 430], [380, 446, 1]])), fill('#fff9ec', curve([[382, 392, 1], [410, 374], [440, 368, 1], [508, 390, 1], [470, 404], [446, 422, 1]])),
  fill('#c9b182', ...[[334, 412, 366, 402], [348, 420, 384, 408], [364, 428, 400, 414], [408, 392, 440, 378], [424, 398, 460, 384], [440, 406, 476, 390]].map(([x, y, p, q]) => brush([[x, y], [(x + p) / 2, (y + q) / 2 - 2], [p, q]], 2.6, [.3, .3]))),
] })
far.upper()
far.lower()
hand(scene, 'far hand', 'rest', { parent: 'far arm, lower', at: [502, 346], long: 88, angle: 6, turn: (t) => -2 * Math.max(0, Math.sin(t * 5.2)) * hump(t, 4.4, 5, 8.6, 9.4) })
const go = (t) => [-34 * sip(t) + 1.5 * wave(t, 2, .3), -112 * sip(t) + 2 * wave(t, 3, .2)]
scene.part('cup', { parent: 'body', joint: [332, 325], at: go, turn: (t) => -14 * hump(t, 2.4, 2.9, 3.4, 3.8) })
steam(scene, 'steam', { parent: 'cup', at: [334, 284], k: 1.2, loop: LOOP, colour: '#ead9b4' })
scene.part('mug', { parent: 'cup', shapes: mug(334, 296, 64, 66, -1, '#fbc766', '#e09f3a') })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [158, 256], elbow: [154, 358], wrist: [244, 334], go, width: [86, 80, 50], colour: wool, low, light: [sun, [116, 300], [138, 304]] })
near.upper()
near.lower()
scene.part('folds', { parent: 'near arm, lower', shapes: [fill(low, brush([[146, 336], [164, 330], [200, 328], [236, 326]], 4, [.1, .4]), brush([[144, 322], [162, 318], [180, 324]], 3.6, [.1, .1]))] })
hand(scene, 'near hand', 'grip', { parent: 'near arm, lower', at: [242, 334], long: 74, angle: -6, turn: (t) => -.85 * near.fore(t) })
scene.part('arm of the chair', { shapes: [
  fill(chair, curve([[66, 392], [80, 376], [120, 374], [200, 386], [262, 392], [288, 416], [292, 450], [290, 626, 1], [240, 634, 1], [150, 606], [92, 580], [80, 500], [66, 440]])), fade(shade, [110, 640], [140, 480], curve([[80, 470, 1], [232, 480, 1], [240, 632, 1], [150, 606], [92, 580]]), false, 1), fill(edge, brush([[262, 402], [230, 406], [214, 430], [216, 458], [232, 480], [238, 530], [240, 620]], 3.8, [.2, .6]), brush([[84, 446], [140, 458], [218, 472]], 3.4, [.1, .1])),
] })
scene.part('table', { shapes: [
  leg(104, 520, 104, 640, 18, 14), leg(42, 520, 18, 672, 20, 14, woodLow), leg(162, 520, 184, 672, 20, 14, woodLow), fill('#8a4a24', curve([[2, 488, 1], [200, 488, 1], [198, 508], [150, 526], [100, 531], [50, 526], [4, 508]])), fill('#b8693a', oval(101, 488, 99, 27)), fade('#d48a52', [30, 466], [90, 500], oval(101, 488, 99, 27), false, .7),
] })
steam(scene, 'steam of the pot', { at: [140, 404], k: .8, loop: LOOP, colour: '#ead9b4' })
scene.part('pot', { shapes: teapot(80, 452, .96, 1) })
scene.part('letter', { shapes: [fill('#fbeed4', flat([92, 492], [132, 508], [182, 484], [144, 472])), fill('#c9b182', brush([[92, 492], [138, 489], [145, 473]], 2.4, [.5, .5]), brush([[138, 489], [160, 487], [181, 484]], 2.4, [.5, .5]))] })
export default scene
