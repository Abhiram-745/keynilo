/* He has read something unkind and lets his head hang. She leans in, strokes his shoulder, and he looks up with half a smile. */
import { brush, ease, fill, hump } from './rig.mjs'
import { face, looped, painting, steps } from './painting.mjs'

const LOOP = 10, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('comfort', 'A bad message, and an arm around him', LOOP, [4, 14, 4, 0])
/* One deep sigh: up, and then everything sinks. */
const sigh = steps([.3, 0], [1.2, 1], [1.45, 1], [2.3, -.75], [3.4, -.6], [5.4, 0])
const low = steps([1.3, 0], [2.3, 1], [4.6, 1], [5.5, -.55], [8.2, -.55], [9.6, 0])
const near = steps([2.2, 0], [3.1, 1], [7.8, 1], [9.2, 0])
/* The hand on his shoulder strokes three times. */
const stroke = (t) => hump(t, 3, 3.3, 5, 5.4) * (.5 - .5 * Math.cos((t - 3) * 2 * Math.PI / .8))
const squeeze = (t) => Math.max(hump(t, 5.6, 5.85, 6, 6.3), .8 * hump(t, 6.4, 6.62, 6.75, 7.1))
const glad = steps([5, 0], [5.6, 1], [8.3, 1], [9.2, 0])
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 2.5)

part('room')
scene.part('mum', { joint: [190, 560], turn: (t) => -.9 * near(t) })
part('mum body', { parent: 'mum', joint: [190, 560], size: (t) => [100, 100 + .5 * breath(t)] })
part('boy body', { joint: [460, 560], turn: (t) => -1.1 * near(t) + .5 * stroke(t), size: (t) => [100, 100 + 1.5 * sigh(t)] })
part('table')
part('arm', { joint: [120, 465], turn: (t) => -.5 * near(t) })
part('hand', { joint: [262, 480], at: (t) => [2 * near(t), 0], turn: (t) => 2.4 * squeeze(t), size: (t) => [100 - 2 * squeeze(t), 100 + 3 * squeeze(t)] })
part('head', { parent: 'mum', joint: [215, 225], at: (t) => [-3 * near(t), 2.5 * near(t) - .8 * breath(t)], turn: (t) => 3 * late(near, .1)(t) - 1.6 * wave(t, 1), over: blush(0, 1) })
part('earring', { parent: 'head', joint: [187, 180], turn: (t) => -6 * late(near, .3)(t) + 5 * late(near, .1)(t) })
face(part, {
  eyes: [[247, 169], [294, 179]], brows: [[248, 144], [301, 155]], mouth: [257, 215],
  gaze: (t) => [2 + 1.5 * near(t), 1 + 1.4 * low(t)], lift: (t) => 3 * hump(t, 1.6, 2, 4.4, 5), lids: (t) => 1 - blink(.8, 2.6, 5.9, 8.8)(t), smile: (t) => 8 * glad(t) - 10 * hump(t, 1.6, 2.2, 4.6, 5.2),
})
part('boy head', { joint: [425, 262], at: (t) => [1.5 * near(t), -5 * sigh(t) + 3 * low(t)], turn: (t) => -2.6 * late(low, .08)(t) - 1.2 * stroke(t), over: blush(2, 3) })
face(part, {
  of: 'boy ', head: 'boy head', eyes: [[354, 219], [402, 212]], brows: [[347, 197], [398, 189]],
  gaze: (t) => [-3.4 * glad(t), 2 * Math.max(0, low(t)) - 3.4 * glad(t)], lift: (t) => 4 * glad(t) - 1.5 * Math.max(0, low(t)), frown: (t) => 5 * glad(t),
  lids: (t) => 1 - .9 * hump(t, 1.9, 2.3, 3, 3.3) - blink(5.25, 7.4)(t) * .9,
})
part('boy mouth', { parent: 'boy head', joint: [388, 258], at: (t) => [0, 1.5 * Math.max(0, low(t))], size: (t) => [100, Math.max(4, 100 * (1 - 2 * glad(t)))], alpha: (t) => glad(t) < .5 ? 100 : 0 })
scene.part('boy smile', { parent: 'boy head', joint: [388, 257], size: (t) => [100, Math.max(4, 100 * (2 * glad(t) - 1))], alpha: (t) => glad(t) < .5 ? 0 : 100, shapes: [fill('#5e2410', brush([[373, 253], [380, 259.5], [390, 261], [401, 254]], 3.6))] })
part('shoulder hand', { joint: [492, 266], at: (t) => [-1.4 * near(t) + 3 * stroke(t), -3 * sigh(t) + 5 * stroke(t)], turn: (t) => 5 * stroke(t) })
export default scene
