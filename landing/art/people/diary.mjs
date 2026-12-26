/* He writes in his diary. When he has thought about it, he smiles and goes on. It has a lock: nobody else reads it. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, hand, lime, person } from './cast.mjs'
import { box, flat, leg, wood, woodDark, woodLow } from './props.mjs'

const LOOP = 10, scene = new Scene('Only for him', 623, 582, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const cloth = '#f6e2b6', fold = '#d9bf8a', twig = '#a9b36c'

scene.part('wall', { shapes: [fill('#c6cf9d', curve([[330, 120, 1], [600, 60, 1], [606, 440, 1], [580, 456], [470, 450], [380, 440], [300, 440], [296, 300]]))] })
scene.part('window', { shapes: [
  fill('#c99763', flat([400, 48], [580, 22], [580, 402], [396, 372])), fill('#fff1cf', flat([410, 60], [570, 40], [570, 380], [410, 350])),
  fill('#aebb72', curve([[410, 256], [424, 252], [436, 268], [438, 286], [452, 286], [460, 304], [474, 310], [480, 336], [500, 342], [500, 322], [512, 306], [528, 300], [536, 278], [552, 270], [570, 276, 1], [570, 380, 1], [410, 350, 1]])), fade('#8f9f55', [480, 380], [480, 320], flat([410, 330], [570, 330], [570, 380], [410, 350]), false, .6),
] })
/* The sun wanders over the glass. */
scene.part('shine', { at: (t) => [150 * (t / LOOP), 0], alpha: (t) => 80 * Math.sin(Math.PI * t / LOOP), shapes: [fill('#fffbea', flat([400, 60], [440, 60], [360, 350], [320, 350]), flat([452, 60], [466, 60], [386, 350], [372, 350]))], within: { shapes: [fill('#ffffff', flat([410, 60], [570, 40], [570, 276], [410, 252]))] } })
scene.part('window frame', { shapes: [fill('#c99763', box(479, 46, 491, 346, 1), flat([400, 185], [580, 186], [580, 199], [400, 197])), fill('#e9c288', flat([394, 340], [560, 366], [560, 384], [394, 354])), fill('#b27c4a', flat([394, 354], [560, 384], [560, 398], [394, 368])), fill(woodDark, brush([[334, 38], [470, 26], [612, 13]], 9, [1, 1]), oval(335, 38, 9, 9), oval(611, 13, 9.5, 9.5))] })
const twigs = (list) => list.flatMap(([x, y, k]) => [brush([[x, y], [x + 6 * k, y - 22], [x + 14 * k, y - 46]], 2.6, [.6, .4]), ...[[-6, -14], [15, -18], [-1, -34], [23, -38], [15, -56]].map(([a, b]) => oval(x + a * k, y + b, 5, 10, (a < 6 ? -.6 : .6) * k))])
const blow = (s) => (t) => 1.1 * wave(t, 2, s) + .5 * wave(t, 3, s)
scene.part('curtain, left', { joint: [385, 24], turn: blow(0), shapes: [
  fill(cloth, curve([[346, 26, 1], [365, 22], [385, 24], [405, 18], [430, 20, 1], [428, 80], [418, 140], [396, 200], [382, 238], [392, 300], [398, 384, 1], [380, 392], [360, 388], [344, 380, 1], [340, 300], [344, 238], [340, 160]])),
  fill(fold, brush([[366, 30], [364, 120], [360, 226]], 4, [.3, .1]), brush([[404, 28], [398, 120], [374, 226]], 4, [.3, .1]), brush([[362, 256], [366, 320], [364, 380]], 4, [.1, .3])), fill('#e6cd98', curve([[338, 226], [360, 234], [386, 226], [384, 246], [362, 254], [340, 246]])), fill(twig, ...twigs([[358, 110, 1], [398, 96, 1], [372, 186, 1], [352, 356, 1], [376, 306, -1]])),
] })
scene.part('curtain, right', { joint: [560, 14], turn: blow(.3), shapes: [
  fill(cloth, curve([[511, 14, 1], [540, 8], [570, 10], [602, 4, 1], [604, 120], [602, 230], [606, 300], [613, 426, 1], [590, 430], [560, 420], [540, 416, 1], [552, 330], [566, 250], [544, 190], [520, 110]])),
  fill(fold, brush([[540, 18], [552, 120], [584, 226]], 4, [.3, .1]), brush([[580, 14], [586, 120], [594, 226]], 4, [.3, .1]), brush([[584, 262], [576, 340], [578, 420]], 4, [.1, .3])), fill('#e6cd98', curve([[564, 238], [586, 242], [606, 230], [606, 250], [588, 260], [566, 258]])), fill(twig, ...twigs([[534, 90, -1], [568, 80, 1], [540, 144, -1], [580, 140, 1], [566, 194, 1], [558, 400, 1], [580, 366, 1], [588, 320, -1]])),
] })
scene.part('chair', { shapes: [fill(woodLow, curve([[18, 334, 1], [80, 318, 1], [90, 400, 1], [28, 406, 1]])), leg(16, 336, 32, 500, 26, 26, woodDark), fill(woodLow, brush([[10, 334], [18, 420], [26, 500]], 12, [1, 1]))] })

scene.part('body', { joint: [200, 500], turn: (t) => .7 * wave(t, 2) + 1 * hump(t, 5.6, 6.2, 8, 8.8), at: (t) => [0, .8 * wave(t, 3)] })
const thinks = (t) => hump(t, 5, 5.7, 7.6, 8.2)
const b = person(scene, 'boy', { at: [208, 256], high: 134, to: 500, parent: 'body', loop: LOOP, act: {
  turn: (t) => 8 - 7 * thinks(t) + .8 * wave(t, 3), look: (t) => [4 + 3 * thinks(t) + 1.6 * (1 - thinks(t)) * Math.sin(t * 5), 7 - 15 * thinks(t)], brow: (t) => 5 * thinks(t), smile: (t) => .75 + .45 * hump(t, 6.2, 6.7, 8.6, 9.4), blinks: [1.8, 4.9, 6.6, 8.3] } })
const pen = (t) => { const w = 1 - hump(t, 4.6, 5.1, 8, 8.5), s = (t % 1.7) / 1.7, line = s < .82 ? s / .82 : 1 - (s - .82) / .18; return [w * 34 * line - 18 - 4 * thinks(t), w * (1.8 * Math.sin(t * 17) - 9 * line) - 6 * thinks(t)] }
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [286, 300], elbow: [362, 392], wrist: [364, 432], go: (t) => [0, .5 * wave(t, 3)], width: [74, 62, 46], stripe: lime, fold: 1 })
b.dressed()
scene.part('table', { shapes: [
  leg(568, 480, 572, 582, 34, 34, woodDark), fill(woodDark, flat([22, 520], [100, 582], [22, 582])), fill('#5b2d17', flat([60, 540], [580, 500], [560, 545], [480, 582], [120, 582])), fill(woodDark, flat([22, 518], [48, 530], [120, 582], [22, 582])),
  fill(woodLow, curve([[4, 500, 1], [300, 560, 1], [608, 466, 1], [608, 488, 1], [430, 555], [300, 612, 1], [4, 524, 1]])), fill(wood, curve([[4, 498, 1], [70, 484], [330, 428], [392, 421, 1], [608, 466, 1], [300, 590, 1]])), fade('#efb064', [200, 440], [340, 560], curve([[4, 498, 1], [70, 484], [330, 428], [392, 421, 1], [608, 466, 1], [300, 590, 1]]), false, .5),
  fill('#b9712f', brush([[440, 450], [480, 460], [520, 462]], 2.6, [.1, .1]), brush([[90, 516], [130, 528], [170, 532]], 2.6, [.1, .1]), brush([[430, 520], [470, 508], [500, 494]], 2.6, [.1, .1])),
] })
scene.part('diary', { shapes: [
  fill('#a35f2c', curve([[184, 514, 1], [288, 564, 1], [470, 488, 1], [440, 500], [300, 572]])), fill('#17432a', curve([[180, 506, 1], [286, 556, 1], [464, 481, 1], [464, 474, 1], [300, 440, 1], [184, 496, 1]])),
  fill('#d8c08e', curve([[190, 500, 1], [288, 548, 1], [456, 478, 1], [456, 466, 1], [288, 528, 1], [190, 488, 1]])), fill('#fff2d2', curve([[190, 490, 1], [240, 478], [290, 480], [370, 500, 1], [330, 512], [288, 534, 1]]), curve([[290, 456, 1], [320, 444], [360, 442], [400, 452], [456, 468, 1], [410, 478], [370, 500, 1], [330, 484], [292, 472]])), fade('#e2c998', [372, 498], [350, 486], curve([[290, 480], [370, 500, 1], [330, 512], [300, 500]]), false, .8),
  fill('#a9977a', ...[[366, 480, 392, 466], [372, 486, 402, 470], [394, 478, 424, 464]].map(([x, y, p, q]) => brush([[x, y], [(x + p) / 2, (y + q) / 2 - 2], [p, q]], 2.2, [.2, .2]))),
] })
/* The lines he has written, one after the other */
;[[262, 505, 314, 490], [270, 513, 326, 497], [280, 521, 338, 504]].forEach(([x, y, p, q], n) => scene.part(`line ${n + 1}`, { alpha: (t) => 100 * ease((t - .4 - n * 1.7) / 1.2) * (1 - ease((t - 9.3) / .6)), shapes: [fill('#6f6552', brush([[x, y], [x + (p - x) * .3, y + (q - y) * .3 - 2], [x + (p - x) * .6, y + (q - y) * .6 + 2], [p, q]], 2.4, [.3, .3]))] }))
scene.part('lock', { joint: [380, 508], turn: (t) => 2 * wave(t, 1), shapes: [fill('#5b6468', brush([[374, 520], [372, 508], [382, 504], [392, 510], [394, 518]], 5.6, [1, 1])), fill('#8a969b', flat([373, 520], [396, 506], [412, 518], [411, 530], [392, 540], [381, 534])), fill('#aab5b9', flat([373, 520], [396, 506], [401, 510], [378, 524])), fill('#20282b', oval(393, 520, 4, 4), flat([392, 521], [396, 521], [396, 529], [392, 529]))] })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [98, 316], elbow: [84, 462], wrist: [204, 466], go: pen, width: [92, 88, 54], stripe: lime, fold: -1 })
far.upper()
far.lower()
hand(scene, 'far hand', 'rest', { parent: 'far arm, lower', at: [370, 430], long: 66, angle: 122 })
scene.part('writing', { parent: 'body', at: pen })
scene.part('pen', { parent: 'writing', joint: [288, 474], turn: (t) => 2 * Math.sin(t * 9) * (1 - thinks(t)), shapes: [fill('#f0a62c', brush([[232, 396], [262, 440], [292, 484]], 11, [1, 1])), fill('#ffc964', brush([[236, 398], [264, 440], [291, 480]], 3, [1, 1])), fill('#e4c391', flat([286, 484], [296, 478], [303, 496])), fill('#2b2b33', flat([298, 489], [301, 487], [304, 498])), fill('#8a969b', brush([[230, 393], [234, 399]], 12, [1, 1])), fill('#c4573a', brush([[222, 382], [228, 391]], 11.4, [1, .9]))] })
hand(scene, 'near hand', 'grip', { parent: 'writing', at: [202, 466], long: 86, angle: 6 })
near.upper()
near.lower()
export default scene
