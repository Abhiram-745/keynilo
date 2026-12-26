/* He writes in his diary. At the end of the line the lock hops shut by itself, and he likes that. */
import { brush, curve, ease, fill, hump } from './rig.mjs'
import { aim, face, looped, painting, steps } from './painting.mjs'

const LOOP = 9, SHUT = 4.55, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('diary', 'His diary, with a lock', LOOP, [4, 4, 4, 0])
const along = steps([.3, 0], [.5, 0], [3.3, 1], [7.4, 1], [8.5, 0])
const writing = (t) => hump(t, .35, .5, 3.2, 3.35), lifted = steps([3.3, 0], [3.65, 1], [7.9, 1], [8.6, 0])
const pen = (t) => [-12 + 28 * along(t) + writing(t) * 1.7 * Math.sin(t * 2 * Math.PI * 3.1), 4 - 9 * along(t) + writing(t) * 1.8 * Math.cos(t * 2 * Math.PI * 3.1) - 13 * lifted(t)]
/* The lock: it ducks, jumps, and lands shut. */
const UP = .34, jump = (t) => { const s = (t - SHUT + UP) / UP; return s < 0 || s > 1 ? 0 : -30 * 4 * s * (1 - s) }
const duck = (t) => Math.max(hump(t, SHUT - UP - .3, SHUT - UP - .06, SHUT - UP - .04, SHUT - UP + .08), t < SHUT ? 0 : Math.exp(-9 * (t - SHUT)) * Math.cos(20 * (t - SHUT)))
const open = steps([SHUT - .1, 1], [SHUT + .02, 0], [7.6, 0], [8.1, 1])
const look = steps([SHUT - .7, 0], [SHUT - .4, 1], [6.9, 1], [7.4, 0]), glad = steps([SHUT, 0], [SHUT + .35, 1], [6.9, 1], [7.8, 0])
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3)

/* The page goes on under his hand. */
part('room', { over: [fill('#fbe9c8', curve([[189, 501, 1], [225, 485], [290, 468, 1], [320, 481, 1], [300, 489], [276, 503], [262, 512], [234, 516, 1]]))] })
part('left curtain', { joint: [362, 254], turn: (t) => 1.1 * wave(t, 2) + .5 * wave(t, 3, .3), size: (t) => [100 + 1.6 * wave(t, 2, .2), 100] })
part('right curtain', { joint: [586, 262], turn: (t) => 1.1 * wave(t, 2, .1) + .5 * wave(t, 3, .5), size: (t) => [100 + 1.6 * wave(t, 2, .3), 100] })
const ink = brush([[297, 505], [301, 500], [304, 505], [308, 498.5], [311, 503.5], [315, 497], [318, 502], [324, 495]], 1.8, [.8, .8])
scene.part('ink', { joint: [296, 505], size: (t) => [100 * Math.max(.01, t < 7.4 ? along(t) : 1), 100], alpha: (t) => t < .45 ? 0 : 100 - 100 * ease((t - 7.5) / .7), shapes: [fill('#6a6460', ink)] })
part('jumper', { joint: [210, 490], size: (t) => [100, 100 + .7 * breath(t)] })
part('near hand', { joint: [376, 446], turn: (t) => 1.8 * look(t) })
part('sleeve', aim([60, 460], [190, 474], (t) => pen(t).map((n) => n * .93)))
scene.part('writing', { joint: [240, 470], at: pen, turn: (t) => -5 * lifted(t) })
part('pencil', { parent: 'writing', joint: [270, 460] })
part('hand', { parent: 'writing', joint: [240, 470] })
scene.part('padlock', { joint: [396, 541], at: (t) => [0, jump(t)], size: (t) => [100 + 9 * duck(t), 100 - 14 * duck(t)] })
part('shackle', { parent: 'padlock', joint: [396, 520], at: (t) => [0, -5 * open(t)], turn: (t) => -24 * open(t) + 6 })
part('lock', { parent: 'padlock', joint: [396, 541] })

part('head', { joint: [215, 245], at: (t) => [2 * look(t), -.8 * breath(t)], turn: (t) => 1.1 * wave(t, 5) * writing(t) + 4.5 * late(look, .08)(t) - 3 * late(glad, .05)(t), over: blush(0, 1) })
face(part, {
  eyes: [[255, 202], [300, 213]], brows: [[259, 177], [310, 190]], mouth: [261, 244],
  gaze: (t) => [-1.5 + 3 * along(t) * (1 - look(t)) + 4 * look(t), 1.4 + 1.4 * look(t)], lift: (t) => 6 * hump(t, SHUT - .55, SHUT - .35, SHUT + .4, SHUT + 1) + 2.5 * glad(t),
  lids: (t) => 1 - blink(1.7, 3.75, 6.2, 8.4)(t), smile: (t) => 20 * glad(t),
})
export default scene
