/* He writes a number in his address book. The telephone rings: there they are already. */
import { brush, curve, ease, fill, hump } from './rig.mjs'
import { aim, face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 8, RING = 4.1, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('book', 'His address book', LOOP, [4, 6, 4, 0])
/* The pen: along the line with small loops, then it lifts. */
const along = steps([.3, 0], [.5, 0], [2.9, 1], [6.6, 1], [7.6, 0])
const writing = (t) => hump(t, .35, .5, 2.8, 2.95), lifted = steps([2.9, 0], [3.25, 1], [7.1, 1], [7.7, 0])
const pen = (t) => [-13 + 27 * along(t) + writing(t) * 1.6 * Math.sin(t * 2 * Math.PI * 3.3), 5 - 9 * along(t) + writing(t) * 1.7 * Math.cos(t * 2 * Math.PI * 3.3) - 13 * lifted(t)]
const rings = (t) => Math.max(hump(t, RING, RING + .04, RING + .55, RING + .6), hump(t, RING + .8, RING + .84, RING + 1.35, RING + 1.4))
const rattle = (t) => rings(t) * Math.sin(t * 2 * Math.PI * 12)
const heard = steps([RING + .08, 0], [RING + .35, 1.12], [RING + .55, 1], [6.5, 1], [7.4, 0])
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 2.667)

/* The page goes on under his hand. */
part('room', { over: [fill('#fbe6c5', curve([[164, 512, 1], [200, 502], [250, 490], [284, 480, 1], [318, 512, 1], [280, 519], [236, 523], [196, 523, 1]]))] })
/* What he has just written stays until he starts again. */
const ink = brush([[285, 529], [289, 524.5], [292, 529], [296, 523], [299, 527.5], [303, 521], [306, 525.5], [311, 519]], 1.7, [.8, .8])
scene.part('ink', { joint: [284, 528], size: (t) => [100 * Math.max(.01, t < 6.6 ? along(t) : 1), 100], alpha: (t) => t < .45 ? 0 : 100 - 100 * ease((t - 6.7) / .6), shapes: [fill('#4b443c', ink)] })
part('jumper', { joint: [240, 480], size: (t) => [100, 100 + .7 * breath(t) + .6 * heard(t)] })
part('near hand', { joint: [398, 455], turn: (t) => 2.5 * heard(t) })
part('sleeve', aim([48, 452], [172, 474], (t) => pen(t).map((n) => n * .93)))
scene.part('writing', { joint: [230, 470], at: pen, turn: (t) => -5 * lifted(t) })
part('pen', { parent: 'writing', joint: [270, 470] })
part('hand', { parent: 'writing', joint: [230, 470] })
part('handset', { joint: [525, 400], at: (t) => [1.4 * rattle(t), -5 * rings(t) - 1.6 * Math.abs(rattle(t))], turn: (t) => 1.7 * rattle(t) - 1.5 * spring(t, RING + 1.36, { quick: 16, fade: 7 }) })
/* Three short strokes on both sides of the handset while it rings. */
for (const [side, x, y, s] of [['left', 470, 352, -1], ['right', 600, 352, 1]]) scene.part(`ring, ${side}`, { joint: [x, y + 20], alpha: (t) => 100 * rings(t), size: (t) => { const k = 92 + 12 * Math.abs(rattle(t)); return [k, k] }, shapes: [fill('#d9a22a', brush([[x, y], [x + 7 * s, y - 15]], 5), brush([[x - 18 * s, y - 8], [x - 16 * s, y - 24]], 5), brush([[x + 16 * s, y + 11], [x + 29 * s, y + 2]], 5))] })

part('head', { joint: [282, 232], at: (t) => [3 * heard(t), -.8 * breath(t) - 5 * heard(t)], turn: (t) => 2.2 * writing(t) * wave(t, 6) * .35 - 2.6 * late(lifted, .05)(t) * (1 - heard(t)) + 5 * late(heard, .05)(t), over: blush(0, 1) })
face(part, {
  eyes: [[310, 146], [372, 158]], brows: [[312, 112], [385, 128]], mouth: [321, 206],
  gaze: (t) => [-3 * (1 - lifted(t)) * (1 - along(t)) + 5.5 * heard(t), 1.8 * (1 - lifted(t)) - 3 * lifted(t) * (1 - heard(t)) + 2.5 * heard(t)],
  lift: (t) => 8 * late(heard, 0)(t) + 2 * lifted(t) * (1 - heard(t)), lids: (t) => (1 + .15 * heard(t)) * (1 - blink(2.95, RING + .7, 6.5, 7.6)(t)), smile: (t) => 18 * heard(t),
})
export default scene
