/* The phone buzzes: someone wants money. She starts, pulls her bag close, has a careful look, and shakes her head. */
import { ease, fill, hump, oval } from './rig.mjs'
import { rounded } from './draw.mjs'
import { face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 9, BUZZ = 1.2, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('handbag', 'Holding on to her bag', LOOP, [4, 8, 4, 0])
const buzz = (t) => Math.max(hump(t, BUZZ, BUZZ + .05, BUZZ + .45, BUZZ + .5), hump(t, BUZZ + .7, BUZZ + .75, BUZZ + 1.1, BUZZ + 1.15))
const shake = (t) => buzz(t) * Math.sin(t * 2 * Math.PI * 15)
/* Bag and arms: up and tight at once, then slowly loose. */
const hug = steps([BUZZ + .12, 0], [BUZZ + .22, -.12], [BUZZ + .48, 1.12], [BUZZ + .7, 1], [6.8, 1], [8.2, 0])
const back = steps([BUZZ + .1, 0], [BUZZ + .45, 1.15], [BUZZ + .7, 1], [2.9, 1], [3.7, -1], [4.9, -1], [5.4, .3], [7, .3], [8.4, 0])
const no = (t) => hump(t, 5.1, 5.35, 6.6, 6.9) * Math.sin((t - 5.1) * 2 * Math.PI / .72)
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3)
const wide = (t) => hump(t, BUZZ + .1, BUZZ + .2, 2.5, 2.9)

part('room')
scene.part('lean', { joint: [450, 500], turn: (t) => 2.4 * back(t) })
part('body', { parent: 'lean', joint: [450, 500], size: (t) => [100, 100 + .7 * breath(t)] })
part('table')
part('phone', { joint: [200, 480], at: (t) => [1.7 * shake(t), -.7 * Math.abs(shake(t))], turn: (t) => .8 * shake(t) })
/* The message that is not to be trusted: it is after her coins. */
const shown = (t) => { const s = t - BUZZ - .1; return s < 0 ? 0 : t > 6.2 ? 1 - ease((t - 6.2) / .22) : 1 - Math.exp(-10 * s) * Math.cos(12 * s) }
scene.part('message', { joint: [190, 430], size: (t) => [100 * shown(t), 100 * shown(t)], alpha: (t) => shown(t) > .02 ? 100 : 0, turn: (t) => 3 * spring(t, BUZZ + .1, { quick: 9, fade: 2 }) - 5 * hump(t, 6, 6.15, 6.3, 6.6), shapes: [
  fill('#f0704c', rounded([[104, 306], [190, 298], [195, 356], [182, 358], [190, 384], [160, 360], [109, 363]], 10)),
  fill('#d9a01c', oval(150.4, 331.6, 19, 19)), fill('#f7bd35', oval(148.8, 330, 18.4, 18.4)), fill('#fbd976', oval(148.8, 330, 12.8, 12.8)), fill('#f7bd35', oval(148.8, 330, 10.2, 10.2)),
] })
const pull = (t) => [6 * hug(t), -11 * hug(t)]
scene.part('hold', { parent: 'lean', joint: [360, 440], at: pull, turn: (t) => 2 * hug(t) })
part('left arm', { parent: 'lean', joint: [262, 300], at: (t) => [3 * hug(t), -8 * hug(t)], turn: (t) => -2 * hug(t) })
part('bag', { parent: 'hold', joint: [360, 440] })
part('right arm', { parent: 'lean', joint: [545, 440], at: (t) => [2 * hug(t), -5 * hug(t)], turn: (t) => 1.9 * hug(t) })
part('left hand', { parent: 'hold', joint: [275, 350], turn: (t) => -3 * late(hug, .05)(t) })
part('right hand', { parent: 'hold', joint: [372, 435], turn: (t) => 3 * late(hug, .05)(t) })

part('head', { parent: 'lean', joint: [400, 205], at: (t) => [3.2 * no(t), -1.2 * breath(t) - 3 * wide(t)], turn: (t) => -4 * late(back, .07)(t) + 1.6 * no(t) + 2 * spring(t, BUZZ + .12, { quick: 14, fade: 5 }), over: blush(0, 1) })
part('earring', { parent: 'head', joint: [443, 133], turn: (t) => 9 * late(back, .15)(t) * (1 - ease((t - 2) / 1)) + 12 * late(no, .1)(t) })
const down = steps([BUZZ + .05, 0], [BUZZ + .16, 1], [5, 1], [5.2, 0], [6.9, 0])
face(part, {
  eyes: [[321, 137], [372, 125]], brows: [[309, 106], [365, 94]], mouth: [363, 176],
  gaze: (t) => [-4.5 * down(t) + 1.5 * no(t), 4 * down(t) - 1.5 * wide(t)], lift: (t) => 7 * wide(t) - 2.5 * hump(t, 3.1, 3.5, 5, 5.3), frown: (t) => 7 * hump(t, 3.1, 3.5, 6.6, 7.2),
  lids: (t) => (1 + .28 * wide(t) - .28 * hump(t, 3.1, 3.5, 4.8, 5.1)) * (1 - blink(.7, 2.95, 5.15, 6.9)(t)), smile: (t) => -22 * wide(t),
})
export default scene
