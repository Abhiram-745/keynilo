/* The phone wants an answer now. He presses it flat with one hand and raises the other: wait. First, breathe out. */
import { brush, curve, fill, hump } from './rig.mjs'
import { face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 8, STOP = 2.15, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('wait', 'Wait a moment', LOOP, [4, 6, 40, 2])
const ring = (from) => (t) => hump(t, from, from + .04, from + .4, from + .45), buzz = (t) => (ring(.4)(t) + ring(1.05)(t)) * Math.sin(t * 2 * Math.PI * 14)
const press = steps([1.35, 0], [1.6, -.9], [1.85, 1], [2.05, .8], [6.4, .8], [7.2, 0])
/* The raised hand rests lower, dips a little, and then goes up quickly; the palm arrives last. */
const up = (t) => t < 1.75 ? 0 : t < STOP ? steps([1.75, 0], [1.88, -.12], [STOP, 1])(t) : t < 6.5 ? 1 : steps([6.5, 1], [7.6, 0])(t)
const calm = steps([3, 0], [3.7, 1], [6.8, 1], [7.7, 0]), sigh = (t) => hump(t, 2.9, 3.4, 3.6, 4.6), down = steps([.5, 0], [.8, 1], [1.8, 1], [2.1, 0]), breath = (t) => .5 - .5 * Math.cos(t * Math.PI)

scene.part('up', { joint: [230, 540], turn: (t) => 1.1 * down(t) - .6 * up(t) })
part('body', { parent: 'up', joint: [230, 520], size: (t) => [100, 100 + .5 * breath(t) + 1.3 * sigh(t)], over: [fill('#cc6930', curve([[196, 196, 1], [222, 196, 1], [222, 250, 1], [198, 250, 1], [191, 238, 1]])), fill('#173d20', curve([[119, 424, 1], [150, 410, 1], [150, 462, 1], [119, 458, 1]]))] })
part('table', { over: [fill('#f8e6c8', curve([[30, 502, 1], [470, 502, 1], [420, 560, 1], [330, 584, 1], [70, 530, 1]]))] })
scene.part('shade', { joint: [0, 0], shapes: [fill('#dcc39c', curve([[30, 510], [60, 503], [240, 520], [240, 546], [140, 532], [50, 522]])), fill('#dcc39c', curve([[330, 505], [400, 499], [450, 504], [420, 513], [370, 512]]))] })
const swing = (t) => 11 * (1 - up(t)) - 2.6 * spring(t, STOP, { quick: 11, fade: 4 })
scene.part('raised', { joint: [408, 474], turn: swing })
part('forearm', { parent: 'raised', joint: [408, 474], over: [fill('#cd682e', curve([[376, 452], [398, 424], [424, 432], [440, 474], [428, 496], [408, 502], [388, 490]]))] })
part('upper arm', { joint: [408, 480] })
part('palm', { parent: 'raised', joint: [464, 355], turn: (t) => 13 * (1 - late(up, .07)(t)) - 6 * spring(t, STOP + .05, { quick: 11, fade: 3.6 }) + 1.2 * wave(t, 2), size: (t) => { const s = 100 + 4 * hump(t, STOP - .1, STOP + .1, STOP + .2, STOP + .7); return [s, s] } })
part('far sleeve', { parent: 'up', joint: [360, 330] })
part('phone', { joint: [322, 548], at: (t) => [2 * buzz(t), -Math.abs(buzz(t))], turn: (t) => .8 * buzz(t) })
part('arm', { joint: [66, 480], turn: (t) => 1.5 * press(t) + .3 * buzz(t), over: [fill('#cd6931', curve([[72, 440, 1], [120, 440, 1], [120, 462, 1], [72, 462, 1]])), fill('#652d13', brush([[78, 452], [98, 450.5], [117, 455]], 4.6, [.2, .7]))] })
part('sleeve', { parent: 'up', joint: [90, 330], turn: (t) => .5 * press(t) })

part('head', { parent: 'up', joint: [235, 247], at: (t) => [0, -.7 * breath(t) + 2 * sigh(t)], turn: (t) => 5 * late(down, .07)(t) - 2.6 * late(up, .05)(t) * (1 - calm(t)) - 1 * calm(t), over: blush(0, 1) })
face(part, {
  eyes: [[272, 160], [327, 168]], brows: [[273, 127], [336, 138]], mouth: [287, 214], gaze: (t) => [1 + 1.4 * up(t), 4.4 * down(t) - 1.4 * up(t)],
  lift: (t) => 6 * hump(t, .42, .6, 1.2, 1.5) + 2.5 * calm(t), frown: (t) => 7 * hump(t, 1.5, 1.8, 2.8, 3.3), lids: (t) => (1 - .75 * hump(t, 3, 3.25, 3.7, 4.1)) * (1 - blink(.3, 1.45, 5.3, 6.9)(t)), smile: (t) => 13 * calm(t),
})
export default scene
