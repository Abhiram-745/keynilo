/* A high five. They swing from the shoulder, their hands meet, and a little later they do it again. */
import { Scene, brush, curve, ease, fade, fill, hump } from './rig.mjs'
import { arm, dark, green, hand, lime, olive, person, skin, under } from './cast.mjs'

export const FROM = 3 // what comes before plays only once
const LOOP = 11, span = LOOP - FROM, scene = new Scene('High five', 620, 485, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / span * n + s) * 2 * Math.PI)
const HITS = [.5, 7.2]
/* 1 is far apart, 0 is hands together. */
const apart = (t) => Math.max(t < HITS[0] ? 1 - ease(t / HITS[0]) ** 1.6 : 0, t < HITS[1] ? ease((t - 5.9) / .75) * (1 - ease((t - 6.8) / (HITS[1] - 6.8)) ** 1.6) : 0)
const bump = (t) => HITS.reduce((s, at) => s + (t > at ? Math.exp(-5.5 * (t - at)) * Math.sin(17 * (t - at)) : 0), 0)
const glad = (t) => Math.max(hump(t, .4, .6, 2.2, 2.9), hump(t, 7.1, 7.35, 9.2, 10))
const lean = (t) => 3 * apart(t) - 3 * bump(t)
const breathe = (n) => (t) => 1.4 * wave(t, 3, n)

scene.part('boy, body', { joint: [110, 470], turn: (t) => -lean(t), at: (t) => [0, 0] })
scene.part('grandad, body', { joint: [500, 470], turn: (t) => lean(t), at: (t) => [0, 0] })
const boy = person(scene, 'boy', { at: [136, 215], high: 143, parent: 'boy, body', loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2) - 4 * apart(t) + 5 * bump(t), shift: (t) => [0, breathe(0)(t) * .6], look: (t) => [3 + 2 * apart(t), -3 * apart(t)], brow: (t) => 6 * apart(t) + 5 * glad(t), smile: (t) => 1 + .35 * glad(t), talk: (t) => .9 * glad(t), blinks: [2.6, 4.6, 5.7, 9.9] } })
const old = person(scene, 'grandad', { at: [482, 220], high: 170, left: true, parent: 'grandad, body', loop: LOOP, act: {
  turn: (t) => 1.5 * wave(t, 2, .4) + 4 * apart(t) - 5 * bump(t), shift: (t) => [0, breathe(.3)(t) * .6], look: (t) => [-2 - 2 * apart(t), -3 * apart(t)], brow: (t) => 7 * apart(t) + 5 * glad(t), smile: (t) => 1 + .4 * glad(t), blinks: [2.9, 4.2, 5.9, 9.6], } })

/* Behind them: his other arm, and the grandfather's raised arm. */
scene.part('boy, other arm', { parent: 'boy, body', shapes: [
  fill(skin, curve([[186, 396, 1], [222, 396, 1], [228, 430], [229, 460], [220, 470], [186, 474, 1]])), fill(under, curve([[186, 396, 1], [224, 394, 1], [225, 404], [186, 420, 1]])),
  fill(dark, curve([[186, 260], [204, 272], [216, 310], [226, 350], [232, 400, 1], [210, 408], [184, 412, 1]])),
] })
const right = arm(scene, 'grandad, arm', { parent: 'grandad, body', shoulder: [418, 300], elbow: [350, 350], wrist: [322, 224], go: (t) => [30 * apart(t) + 3 * bump(t), 22 * apart(t)], width: [92, 82, 50], light: [olive, [360, 250], [380, 300]], cuff: 0 })
hand(scene, 'grandad, hand', 'side', { parent: 'grandad, arm, lower', at: [320, 207], long: 106, turn: (t) => 9 * apart(t) - 4 * bump(t) })
right.lower()
right.upper()
scene.part('ribs of the cuff', { parent: 'grandad, arm, lower', shapes: [fill(dark, ...[[301, 218], [312, 214], [324, 212], [336, 211]].map(([x, y], k) => brush([[x, y], [x + 1 + k, y + 14], [x + 3 + k * 3, y + 28]], 3.4, [.3, .1])))] })
/* Their clothes */
boy.behind()
old.behind()
scene.part('shirt', { parent: 'boy, body', joint: [100, 470], size: (t) => [100, 100 + .5 * breathe(0)(t)], shapes: [
  fill(green, curve([[95, 234], [70, 242], [46, 258], [32, 280], [24, 310], [18, 350], [12, 400], [8, 445], [10, 460], [25, 468], [60, 473], [120, 475], [187, 473, 1], [187, 380], [207, 276], [190, 258], [160, 244]])),
  fade(olive, [40, 258], [62, 282], curve([[95, 234], [70, 242], [46, 258], [32, 280], [24, 310], [20, 340], [50, 310], [90, 256]]), false, .95),
  fill(lime, curve([[20, 332, 1], [40, 344], [70, 352], [120, 356], [187, 354, 1], [187, 392, 1], [120, 394], [66, 388], [15, 369, 1]])),
  fade(dark, [187, 420], [120, 400], curve([[110, 372], [187, 372, 1], [187, 473, 1], [130, 474], [110, 430]]), false, .8),
] })
boy.neck()
scene.part('jumper', { parent: 'grandad, body', joint: [500, 470], size: (t) => [100, 100 + .5 * breathe(.3)(t)], shapes: [
  fill(green, curve([[437, 227], [405, 240], [385, 258], [380, 275], [396, 300], [396, 330], [388, 370], [380, 410], [374, 445], [376, 462], [390, 469], [450, 471], [530, 469], [580, 464], [603, 455], [612, 435], [613, 400], [611, 350], [602, 300], [588, 268], [565, 245], [534, 231], [480, 220]])),
  fade(olive, [588, 258], [560, 284], curve([[534, 231], [565, 245], [588, 268], [602, 300], [608, 330], [585, 300], [545, 256]]), false, .95), fade(olive, [392, 246], [412, 266], curve([[437, 227], [405, 240], [385, 258], [384, 274], [410, 266]]), false, .9),
  fill(dark, brush([[549, 312], [535, 350], [528, 400], [527, 466]], 8, [.1, .8])),
  fade(dark, [440, 480], [440, 430], curve([[376, 425], [612, 425], [603, 455], [580, 464], [530, 469], [450, 471], [390, 469], [376, 462]]), false, .7),
] })
old.neck()
old.head()
boy.head()
const left = arm(scene, 'boy, arm', { parent: 'boy, body', shoulder: [82, 312], elbow: [196, 346], wrist: [272, 224], go: (t) => [-30 * apart(t) - 3 * bump(t), 22 * apart(t)], width: [104, 66, 44], sleeve: 'short', stripe: lime })
left.upper()
left.lower()
hand(scene, 'boy, hand', 'side', { parent: 'boy, arm, lower', at: [277, 207], long: 106, flip: true, turn: (t) => -9 * apart(t) + 4 * bump(t) })
export default scene
