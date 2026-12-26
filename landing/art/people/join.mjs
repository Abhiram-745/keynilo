/* The phone on the table buzzes: an invitation. He taps yes, a tick jumps up, and they are pleased with each other. */
import { brush, curve, ease, fill, hump, oval } from './rig.mjs'
import { face, looped, painting, spring, steps } from './painting.mjs'
import { steam } from './cast.mjs'

const LOOP = 9, BUZZ = .7, TAP = 2.75, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('join', 'Joining the family', LOOP, [4, 6, 4, 4])
const buzz = (t) => Math.max(hump(t, BUZZ, BUZZ + .04, BUZZ + .35, BUZZ + .4), hump(t, BUZZ + .6, BUZZ + .64, BUZZ + .95, BUZZ + 1)), shake = (t) => buzz(t) * Math.sin(t * 2 * Math.PI * 14)
const look = steps([BUZZ + .1, 0], [BUZZ + .35, 1], [3, 1], [3.4, 0]), other = steps([BUZZ + .22, 0], [BUZZ + .5, 1], [3.15, 1], [3.6, 0])
/* His hand goes over, lifts a finger's breadth, taps, and comes back. */
const go = steps([1.75, 0], [2.4, 1], [3.05, 1], [3.8, 0]), hover = (t) => hump(t, 1.75, 2.2, 2.45, TAP) + .55 * hump(t, TAP + .02, TAP + .16, TAP + .2, TAP + .5)
const glad = steps([3, 0], [3.45, 1], [6.6, 1], [7.6, 0]), laugh = (t) => hump(t, 3.8, 4.1, 5.6, 6.2) * Math.abs(Math.sin((t - 3.8) * 2 * Math.PI * 1.25)), breath = (t, k) => .5 - .5 * Math.cos((t / 3 + k) * 2 * Math.PI)

part('table')
part('phone', { joint: [410, 530], at: (t) => [1.8 * shake(t), -.8 * Math.abs(shake(t)) + 1.6 * hump(t, TAP - .03, TAP, TAP + .03, TAP + .12)], turn: (t) => .7 * shake(t) })
scene.part('boy, up', { joint: [220, 500], turn: (t) => 1.9 * go(t) - .5 * glad(t) })
part('boy', { parent: 'boy, up', joint: [220, 480], size: (t) => [100, 100 + .5 * breath(t, 0) + .8 * laugh(t)] })
part('boy far arm', { joint: [390, 450], turn: (t) => .5 * go(t), over: [fill('#d06d36', curve([[214, 464], [240, 469], [284, 455], [318, 456], [342, 474], [332, 500], [262, 502], [216, 486]]))] })
scene.part('elbow', { joint: [72, 470], at: (t) => [15 * go(t), 0] })
part('boy near arm', { parent: 'elbow', joint: [72, 470], turn: (t) => 6.4 * go(t) - 4.6 * hover(t) })
part('boy sleeve', { parent: 'boy, up', joint: [82, 332], turn: (t) => -6 * go(t) })
part('mum', { joint: [630, 500], turn: (t) => -.5 * other(t), size: (t) => [100, 100 + .5 * breath(t, .4) + .8 * laugh(t)] })
part('mum hand', { joint: [625, 478], turn: (t) => 3 * hump(t, 3.9, 4.05, 4.1, 4.25) + 3 * hump(t, 4.3, 4.45, 4.5, 4.65) })
part('boy mug'); part('mug')
steam(scene, 'his', { at: [180, 480], k: .85, loop: LOOP, colour: '#eadcc2' })
/* The tick, over the phone */
const shown = (t) => { const s = t - TAP - .06; return s < 0 ? 0 : t > 6.4 ? 1 - ease((t - 6.4) / .25) : 1 - Math.exp(-9 * s) * Math.cos(12 * s) }
scene.part('yes', { joint: [418, 500], at: (t) => [14, -84 + 2.5 * wave(t, 3)], size: (t) => [100 * shown(t), 100 * shown(t)], alpha: (t) => shown(t) > .02 ? 100 : 0, turn: (t) => 6 * spring(t, TAP + .06, { quick: 11, fade: 3 }), shapes: [
  fill('#8fae32', oval(419, 432, 33, 33)), fill('#b4d44a', oval(417.5, 430, 32, 32)), fill('#1a3f22', brush([[402, 430.5, 1], [413, 442.5, 1], [434.5, 417.5, 1]], 8, [.9, .9])),
] })

part('boy head', { parent: 'boy, up', joint: [235, 252], at: (t) => [0, -.7 * breath(t, 0) + 2 * laugh(t)], turn: (t) => 5 * late(look, .07)(t) - 2.6 * late(glad, .06)(t), over: blush(0, 1) })
face(part, {
  of: 'boy ', head: 'boy head', eyes: [[265, 175], [315, 174]], brows: [[259, 145], [315, 142]], mouth: [284, 219], gaze: (t) => [1 + 1.4 * look(t) + 1.2 * glad(t), 4.4 * look(t)],
  lift: (t) => 5 * hump(t, BUZZ + .05, BUZZ + .2, 1.6, 2) + 5 * glad(t), lids: (t) => (1 - .5 * laugh(t)) * (1 - blink(.4, 1.6, 3.2, 6.9)(t)), smile: (t) => 18 * glad(t) - 6 * go(t),
})
part('mum head', { joint: [625, 245], at: (t) => [0, -.7 * breath(t, .4) + 2 * late(laugh, .08)(t)], turn: (t) => -4.5 * late(other, .08)(t) + 2.4 * late(glad, .14)(t), over: blush(2, 3) })
part('curl', { parent: 'mum head', joint: [537, 142], turn: (t) => 7 * late(other, .25)(t) - 7 * late(other, .1)(t) + 6 * late(laugh, .1)(t) })
part('earring', { parent: 'mum head', joint: [670, 199], turn: (t) => 9 * late(other, .28)(t) - 9 * late(other, .1)(t) })
face(part, {
  of: 'mum ', head: 'mum head', eyes: [[559, 167], [611, 171]], brows: [[559, 137], [618, 142]], mouth: [588, 217], gaze: (t) => [-1 - 1.4 * other(t) - 1.2 * glad(t), 4.4 * other(t)],
  lift: (t) => 4 * hump(t, BUZZ + .2, BUZZ + .4, 1.8, 2.2) + 6 * glad(t), lids: (t) => (1 - .5 * late(laugh, .08)(t)) * (1 - blink(.55, 2, 3.4, 7.1)(t)), smile: (t) => 18 * glad(t),
})
export default scene
