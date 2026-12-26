/* She takes a book out of the box and puts it in its place on the shelf. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, cream, creamLow, hand, person, skin } from './cast.mjs'
import { box, flat, leg, wood, woodDark, woodLow } from './props.mjs'

const LOOP = 9, scene = new Scene('Everything in its place', 635, 600, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
/* 0: in front of the shelf, 1: in its place */
const put = (t) => ease((t - 1.2) / 1.2) * (1 - ease((t - 7.6) / .9)), glad = (t) => hump(t, 2.8, 3.3, 5.2, 5.8), pat = (t) => hump(t, 2.5, 2.6, 2.7, 2.85) + hump(t, 2.95, 3.05, 3.15, 3.3)

scene.part('ground', { shapes: [fill('#efe0c0', oval(330, 566, 290, 26))] })
const spine = (x, y, p, q, c, band) => [fill(c, box(x, y, p, q, 3)), fill(band, box(x + 1, y + 18, p - 1, y + 22, 0), box(x + 1, y + 28, p - 1, y + 31, 0), box(x + 1, q - 24, p - 1, q - 20, 0))]
const lean = (list, c) => fill(c, flat(...list))
scene.part('shelf', { shapes: [
  leg(568, 480, 568, 522, 24, 18, woodDark), leg(618, 460, 618, 500, 20, 16, woodDark), fill(wood, box(345, 190, 580, 492, 5)), fill(woodLow, flat([574, 190], [634, 191], [634, 468], [574, 492])), fade('#8a4a22', [634, 340], [590, 340], flat([574, 190], [634, 191], [634, 468], [574, 492]), false, .7),
  fill('#6b3119', box(359, 206, 560, 332, 1), box(359, 346, 560, 476, 1)), fade('#93502a', [359, 270], [440, 270], box(359, 206, 560, 332, 1), false, .8), fade('#93502a', [359, 410], [440, 410], box(359, 346, 560, 476, 1), false, .8), fill('#e6a259', box(352, 332, 560, 337, 1), box(348, 192, 572, 197, 2)),
  ...spine(512, 226, 534, 332, '#1c4a2f', '#5f9a6c'), ...spine(537, 242, 558, 332, '#a4b93c', '#6d8424'), fill('#1c4a2f', box(376, 364, 398, 476, 3)), fill('#a4b93c', box(400, 370, 424, 476, 3)), lean([[426, 376], [450, 370], [478, 474], [450, 476]], '#7c9a35'), lean([[494, 380], [512, 374], [506, 474], [480, 476]], '#e4643f'), ...spine(512, 368, 534, 474, '#1c4a2f', '#5f9a6c'), ...spine(537, 384, 558, 474, '#a4b93c', '#6d8424'),
] })
/* The yellow one leans until there is something beside it. */
scene.part('yellow book', { joint: [508, 331], turn: (t) => -11 * (1 - ease((t - 2) / .4) * (1 - ease((t - 7.7) / .5))), shapes: [fill('#f5b32e', box(486, 244, 509, 331, 3)), fill('#d18d18', box(487, 262, 508, 266, 0), box(487, 306, 508, 310, 0))] })

scene.part('shoe', { shapes: [fill(skin, curve([[90, 470], [54, 492], [36, 508], [44, 518], [100, 512], [110, 490]])), fill('#3a1f14', curve([[60, 462], [38, 474], [22, 490], [0, 508], [2, 520], [24, 522], [44, 516], [38, 500], [56, 484], [84, 474]]))] })
scene.part('legs', { shapes: [fill('#24502f', curve([[54, 432, 1], [180, 400, 1], [250, 412], [290, 440], [292, 500], [260, 536], [200, 551], [150, 544], [78, 524], [78, 498], [84, 484], [60, 460]])), fade('#173a22', [180, 552], [180, 490], curve([[78, 524], [84, 484], [240, 500], [260, 536], [200, 551], [150, 544]]), false, .8), fill('#122c19', brush([[84, 484], [130, 502], [180, 512], [230, 508]], 4, [.3, .1]), brush([[176, 424], [200, 440], [226, 462]], 4, [.2, .1]))] })
scene.part('body', { joint: [170, 450], at: (t) => [0, .9 * wave(t, 3)], turn: (t) => 1.6 * put(t) * (1 - ease((t - 3.4) / 1)) + 1 * wave(t, 1) })
const m = person(scene, 'mum', { at: [212, 206], high: 122, to: 460, parent: 'body', loop: LOOP, act: {
  turn: (t) => 2 + 2.4 * hump(t, .9, 1.6, 2.8, 3.4) - 5 * glad(t) + .8 * wave(t, 2), look: (t) => [6, 2 - 2 * put(t)], brow: (t) => 5 * glad(t), smile: (t) => .8 + .45 * glad(t), blinks: [.6, 2.9, 5.4, 7.4] } })
/* The hand goes with the book, taps it twice and rests in the air. */
const book = (t) => [30 * put(t), -2 * put(t) - 12 * Math.sin(Math.PI * put(t))]
const go = (t) => { const [x, y] = book(t), rest = ease((t - 3.5) / .8) * (1 - ease((t - 6.6) / .8)); return [x * (1 - .9 * rest) - 24 * rest - 5 * pat(t) - 6 * put(t), y + 30 * rest] }
scene.part('green book', { joint: [430, 326], at: book, turn: (t) => 13 * (1 - put(t)), size: (t) => [100 - 48 * put(t), 100], shapes: [
  fill('#1c4a2f', box(404, 226, 470, 330, 4)), fill('#12331f', box(404, 226, 413, 330, 3)), fill('#fbeccb', flat([412, 228], [466, 228], [462, 236], [412, 236])), fill('#6fa04c', box(424, 258, 456, 272, 2))] })
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [262, 252], elbow: [292, 334], wrist: [364, 298], go, width: [62, 56, 40], colour: cream, low: creamLow })
hand(scene, 'far hand', 'grip', { parent: 'far arm, lower', at: [362, 298], long: 62, angle: -14, turn: (t) => -.75 * far.fore(t) })
far.upper()
far.lower()
m.dressed()
scene.part('hem', { parent: 'body', shapes: [fill(creamLow, ...[[96, 432], [124, 440], [152, 444]].map(([x, y]) => brush([[x, y], [x - 4, y + 16]], 2.4, [.5, .5])))] })
/* The box, with the next books */
const wide = (x, y, c, top, s = 0) => [fill(c, flat([x, y], [x + 78, y + 18], [x + 90 + s, y + 110], [x + 10, y + 110])), fill(top, flat([x + 2, y - 3], [x + 14, y - 9], [x + 86, y + 9], [x + 78, y + 18]))]
scene.part('back of the box', { shapes: [fill('#8a552a', flat([230, 440], [352, 402], [468, 432], [352, 476])), ...wide(368, 404, '#1c4a2f', '#fbeccb'), ...wide(344, 420, '#f5b32e', '#fff0cc', -10)] })
const lift = (t) => -14 * hump(t, 4.4, 5, 5.6, 6.2)
scene.part('lime book', { at: (t) => [0, lift(t)], shapes: wide(290, 384, '#a4b93c', '#fbeccb', 4) })
scene.part('front books', { shapes: wide(262, 434, '#1c4a2f', '#fbeccb') })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [132, 258], elbow: [128, 384], wrist: [238, 396], go: (t) => [1.5 * wave(t, 2), lift(t)], width: [84, 78, 46], colour: cream, low: creamLow, light: ['#fff6dc', [90, 260], [110, 274]], fold: -1 })
near.upper()
near.lower()
hand(scene, 'near hand', 'rest', { parent: 'near arm, lower', at: [236, 394], long: 82, angle: 6, turn: (t) => -.6 * near.fore(t) })
scene.part('box', { shapes: [
  fill('#e0a052', flat([230, 440], [350, 472], [350, 598], [230, 560])), fill('#c98239', flat([350, 472], [469, 434], [469, 552], [350, 598])), fill('#b8752f', flat([232, 482], [326, 532], [350, 480], [350, 492], [326, 532], [232, 494]), flat([350, 480], [388, 526], [469, 488], [469, 500], [386, 532])), fill('#eab062', flat([230, 440], [350, 472], [316, 516], [196, 478])), fill('#dc9a4b', flat([350, 472], [469, 434], [502, 472], [388, 514])), fill('#a4672a', brush([[350, 474], [350, 596]], 2.6, [1, 1])),
] })
export default scene
