/* The teenager has a key for you: he pulls it out of the envelope, and lets it slide back. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { hole } from './draw.mjs'
import { arm, dark, hand, lime, olive, person } from './cast.mjs'

const LOOP = 8, scene = new Scene('A key for you', 530, 600, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const up = (t) => ease((t - .9) / 1) * (1 - ease((t - 5.8) / 1)), glad = (t) => hump(t, 1.6, 2, 5, 5.7)
const letter = (t) => [1.5 * wave(t, 2), 3 * wave(t, 3)]
const pull = (t) => { const [x, y] = letter(t), k = 1 - up(t); return [x - 26 * k, y + 26 * k] }

scene.part('body', { joint: [160, 600], at: (t) => [0, 1.6 * wave(t, 3)] })
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [270, 380], elbow: [330, 492], wrist: [440, 420], go: letter, width: [80, 84, 60] })
far.upper()
far.lower()
const b = person(scene, 'boy', { at: [196, 262], high: 186, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2) + 4 * (1 - up(t)) - 3 * glad(t), look: (t) => [4 + 2 * up(t), 5 - 5 * glad(t)], brow: (t) => 6 * glad(t), smile: (t) => 1 + .3 * glad(t), talk: (t) => .75 * hump(t, 2, 2.3, 3.6, 4), blinks: [.5, 1.6, 4.5, 6.2] } })
b.dressed()
/* Envelope: the back, the key, and the pocket in front of it */
const env = { parent: 'body', joint: [370, 400], at: letter, turn: (t) => 1.6 * wave(t, 2, .3) }
scene.part('envelope, back', { ...env, shapes: [fill('#efdcb4', curve([[299, 320, 1], [404, 258], [412, 256], [420, 260], [480, 360, 1], [450, 489, 1], [277, 451, 1]])), fade('#fff4dc', [380, 250], [370, 330], curve([[299, 320, 1], [404, 258], [412, 256], [420, 260], [480, 360, 1]]), false, .9), fade('#d3b680', [380, 420], [380, 330], curve([[299, 322, 1], [478, 361, 1], [392, 404], [372, 394], [358, 394]]), false, .9)] })
scene.part('key', { parent: 'body', joint: [412, 312], at: pull, turn: (t) => 3 * wave(t, 2, .1) + 5 * hump(t, 1.8, 1.95, 2.05, 2.4), shapes: [
  fill('#dd8d06', curve([[346, 372, 1], [372, 352, 1], [383, 372], [372, 382], [366, 376], [361, 382], [368, 392], [359, 401, 1]])),
  fill('#fbae0c', curve([[396, 343, 1], [350, 384, 1], [337, 366, 1], [384, 326, 1]]), oval(412, 312, 31, 31), hole(oval(414, 311, 12, 12))), fade('#ffd54a', [392, 286], [412, 306], curve([[382, 312], [390, 290], [412, 281], [432, 288], [420, 296], [400, 304]]), false, .9), fill('#1f5a36', curve([[368, 340, 1], [374, 334, 1], [387, 349, 1], [380, 355, 1]])),
] })
/* A glint when it is out */
;[[384, 270, 1.75, 11], [447, 292, 1.9, 8], [372, 300, 2.05, 7]].forEach(([x, y, at, r], k) => scene.part(`glint ${k + 1}`, { parent: 'key', joint: [x, y], size: (t) => { const s = 100 * hump(t, at, at + .2, at + .3, at + .75); return [s, s] }, shapes: [fill('#fff0a8', curve([[x, y - r, 1], [x + r * .22, y - r * .22], [x + r, y, 1], [x + r * .22, y + r * .22], [x, y + r, 1], [x - r * .22, y + r * .22], [x - r, y, 1], [x - r * .22, y - r * .22]]))] }))
scene.part('holds the key', { parent: 'body', at: pull })
hand(scene, 'far hand', 'grip', { parent: 'holds the key', at: [492, 356], long: 84, flip: true, angle: 26, turn: (t) => 3 * up(t) })
scene.part('envelope, pocket', { ...env, shapes: [
  fill('#fbedd2', curve([[299, 320, 1], [360, 398], [373, 393], [390, 404], [480, 360, 1], [450, 489, 1], [277, 451, 1]])), fade('#e3cb9b', [360, 480], [366, 420], curve([[290, 385, 1], [470, 405, 1], [450, 489, 1], [277, 451, 1]]), false, .5),
  fill('#c9ac78', brush([[301, 323], [330, 362], [359, 396]], 3.4, [.6, .6]), brush([[390, 404], [434, 382], [478, 362]], 3.4, [.6, .6]), brush([[280, 449], [326, 414], [360, 397], [373, 393], [388, 400], [416, 438], [448, 487]], 3.4, [.6, .6])),
] })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [66, 356], elbow: [72, 508], wrist: [214, 480], go: letter, width: [116, 104, 66], stripe: lime, light: [olive, [18, 330], [46, 344]] })
near.upper()
near.lower()
scene.part('folds', { parent: 'near arm, lower', shapes: [fill(dark, brush([[62, 502], [96, 482], [150, 470], [206, 460]], 5, [.1, .4]), brush([[60, 478], [84, 472], [104, 478]], 4.4, [.1, .1]))] })
hand(scene, 'near hand', 'grip', { parent: 'near arm, lower', at: [214, 482], long: 116, angle: 4 })
scene.start = [34, 0]
export default scene
