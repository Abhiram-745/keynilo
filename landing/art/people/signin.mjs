/* The key fits. The lock turns, the door swings open, and warm light falls on the step and on his face. */
import { curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 8, TURN = 1.1, { late, blink } = looped(LOOP)
const { scene, part, blush } = painting('signin', 'Home: the key fits', LOOP, [4, 4, 4, 4])
/* The key: in, a turn with a click, and out again. */
const key = steps([.55, 0], [TURN, 1.06], [TURN + .12, 1], [1.7, 1], [2, 0]), out = steps([1.95, 0], [2.35, 1], [6.9, 1], [7.5, 0])
const click = (t) => spring(t, TURN, { quick: 26, fade: 12 })
/* The door is heavy: slow to start, and it swings a little at the end. */
const open = (t) => t < 2.45 ? 0 : t < 5.5 ? (() => { const s = (t - 2.45) / 1.05; return s < 1 ? s * s * (3 - 2 * s) * 1.05 : 1 + .05 * Math.exp(-4 * (s - 1)) * Math.cos(6 * (s - 1)) })() : 1 - ease((t - 5.5) / .95)
const shut = (t) => spring(t, 6.44, { quick: 24, fade: 10 })
const glad = steps([2.7, 0], [3.3, 1], [5.9, 1], [6.8, 0]), breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 2.667)
const corner = (...p) => curve(p.map(([x, y]) => [x, y, 1]))

part('room')
/* Inside: a warm hall with a picture, and a lamp on a small table. */
scene.part('hall', { shapes: [
  fill('#f8d78c', corner([246, 56], [419, 32], [419, 529], [246, 504])), fill('#e2a95c', corner([246, 470], [419, 486], [419, 529], [246, 504])), fill('#fbe6b4', corner([246, 56], [300, 48], [300, 475], [246, 470])),
  fill('#b9713a', corner([258, 132], [296, 127], [296, 186], [258, 188])), fill('#fff4d8', corner([262.5, 136.5], [291.5, 132.5], [291.5, 181.5], [262.5, 183])), fill('#a9cc3e', curve([[262.5, 172, 1], [272, 160], [282, 166], [291.5, 156, 1], [291.5, 181.5, 1], [262.5, 183, 1]])), fill('#f5b32b', oval(281, 147, 5, 5)),
  fill('#8a4d22', corner([254, 392], [300, 394], [300, 401], [254, 399]), corner([259, 398], [264, 398], [264, 474], [259, 473]), corner([290, 400], [295, 400], [295, 478], [290, 477])),
  fill('#1f4a2a', curve([[270, 393, 1], [268, 380], [273, 370], [281, 370], [286, 380], [284, 394, 1]])), fill('#f5b32b', corner([265, 342], [289, 342], [295, 370], [259, 369])), fill('#ffd978', corner([269, 342], [277, 342], [277, 370], [266, 369.5])),
] })
scene.part('lit', { joint: [330, 500], alpha: (t) => 100 * Math.min(1, open(t) * 1.6), shapes: [fade('#ffe7a8', [250, 515], [330, 515], curve([[222, 505, 1], [247, 504, 1], [320, 514, 1], [285, 536, 1], [172, 516, 1]]), true, .95)] })
const hinge = { joint: [418, 280], size: (t) => [100 - 44 * open(t) + .5 * shut(t), 100 + 1.6 * open(t)] }
scene.part('leaf', hinge)
part('door', { parent: 'leaf', joint: [418, 280] })
part('plate', { parent: 'leaf', joint: [263, 288], turn: (t) => .8 * click(t) })
scene.part('glow', { joint: [180, 100], alpha: (t) => 45 + 55 * glad(t), size: (t) => { const k = 100 + 14 * glad(t); return [k, k] }, shapes: [fade('#ffd36b', [180, 100], [236, 100], oval(180, 100, 56, 56), true, .3)] })
part('lamp glass')

scene.part('lean', { joint: [90, 365], turn: (t) => 1.3 * hump(t, .4, .9, 1.7, 2.1) - .9 * glad(t) })
const away = (t) => [-15 * out(t), 3 * out(t)]
part('near hand', { parent: 'lean', joint: [26, 372], turn: (t) => -2.5 * late(glad, .1)(t) })
part('jumper', { parent: 'lean', joint: [90, 365], size: (t) => [100, 100 + .6 * breath(t)] })
part('far arm', { parent: 'lean', joint: [146, 300], at: (t) => away(t).map((n) => n * .85), turn: (t) => 1.4 * key(t) + 2 * out(t) })
scene.part('grip', { parent: 'lean', joint: [205, 294], at: away, turn: (t) => 1.2 * out(t) })
part('key', { parent: 'grip', joint: [255, 287], size: (t) => [100, 100 * Math.cos(1.25 * key(t))] })
part('far hand', { parent: 'grip', joint: [205, 294], turn: (t) => 9 * key(t) })
part('head', { parent: 'lean', joint: [92, 202], at: (t) => [0, -.7 * breath(t)], turn: (t) => 3.2 * hump(t, .3, .7, 1.7, 2.2) - 3.4 * late(glad, .08)(t), over: blush(0, 1) })
face(part, {
  eyes: [[102, 160], [130, 160]], brows: [[99, 145], [131, 144]], mouth: [113, 186],
  gaze: (t) => [2 - .5 * glad(t), 2.2 * hump(t, .1, .3, 2.1, 2.3) - 1.4 * glad(t)], lift: (t) => 5 * glad(t) + 2 * hump(t, TURN, TURN + .1, 1.5, 1.8),
  lids: (t) => 1 - blink(.15, 2.2, 4.4, 6.9)(t), smile: (t) => 18 * glad(t),
})
export default scene
