/* Dinner with everyone. She holds out the bowl, grandad says yes please, and the others look on hungrily. */
import { hump } from './rig.mjs'
import { aim, face, looped, painting, steps } from './painting.mjs'
import { steam } from './cast.mjs'

const LOOP = 10, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('together', 'Dinner together', LOOP, [4, 18, 4, 0])
const breath = (t, k) => .5 - .5 * Math.cos((t / LOOP * 3 + k) * 2 * Math.PI)
/* She offers the bowl twice: a dip, and then towards him. */
const offer = steps([.4, 0], [.75, -.12], [1.4, 1.05], [1.7, 1], [4.1, 1], [5, 0]), bowl = (t) => [20 * offer(t), -9 * offer(t) + 3 * hump(t, .45, .75, .8, 1.2)]
/* His hand: come on, come on. */
const wants = (t) => hump(t, 1.5, 1.9, 4, 4.7), beckon = (t) => wants(t) * (.5 - .5 * Math.cos((t - 1.5) * 2 * Math.PI / .72))
const laugh = (t) => hump(t, 5.2, 5.6, 7.4, 8.2), giggle = (t) => laugh(t) * Math.abs(Math.sin((t - 5.2) * 2 * Math.PI * 1.35))

part('room')
part('mum', { joint: [360, 387], turn: (t) => 1.1 * offer(t), size: (t) => [100, 100 + .5 * breath(t, 0)] })
part('gran', { joint: [620, 387], size: (t) => [100, 100 + .5 * breath(t, .3) + .7 * giggle(t)] })
part('boy', { joint: [110, 480], turn: (t) => .8 * offer(t), size: (t) => [100, 100 + .5 * breath(t, .6) + .7 * giggle(t)] })
part('boy far arm', { joint: [215, 395], turn: (t) => .7 * offer(t) })
part('boy near arm', { joint: [60, 430], turn: (t) => -.6 * offer(t) })
part('grandad', { joint: [870, 480], turn: (t) => -.9 * wants(t), size: (t) => [100, 100 + .5 * breath(t, .8) + .7 * giggle(t)] })
const hand = (t) => [-9 * wants(t) - 3 * beckon(t), -6 * wants(t) - 5 * beckon(t)]
part('grandad arm', aim([770, 380], [662, 365], hand))
part('grandad hand', { joint: [664, 362], at: hand, turn: (t) => 13 * beckon(t) - 3 * wants(t) })
part('grandad near sleeve', { joint: [930, 450], turn: (t) => .8 * giggle(t) })
part('grandad near hand', { joint: [845, 470], turn: (t) => 2 * giggle(t) })
part('mum arm', aim([318, 345], [406, 348], bowl))
scene.part('carry', { joint: [430, 350], at: bowl, turn: (t) => 1.4 * offer(t) })
steam(scene, 'warm', { at: [498, 287], k: 1.15, loop: LOOP, colour: '#eadcc2', parent: 'carry' })
part('bowl', { parent: 'carry', joint: [430, 350] })
part('mum hand', { parent: 'carry', joint: [430, 350] })

part('mum head', { joint: [362, 180], at: (t) => [3.4 * offer(t), .3 * offer(t) - .6 * breath(t, 0)], turn: (t) => 3.4 * late(offer, .08)(t) - 3 * late(laugh, .1)(t), over: blush(2, 3) })
part('curl', { parent: 'mum head', joint: [437, 98], turn: (t) => 8 * late(offer, .1)(t) - 8 * late(offer, .28)(t) - 5 * late(giggle, .1)(t) })
/* Everyone looks at the bowl first, and then at each other. */
const people = {
  mum: { eyes: [[377, 124], [418, 125]], brows: [[372, 101], [419, 103]], mouth: [394, 157], gaze: (t) => [2.6 * offer(t) - 1.5 * laugh(t), 1 * offer(t)], blinks: [.6, 4.4, 7.9] },
  gran: { eyes: [[579, 154], [615, 154]], brows: [[575, 127], [619, 125]], mouth: [604, 182], gaze: (t) => [-3 * hump(t, 1, 1.2, 3.4, 3.6) + 2.6 * laugh(t), 2.4 * hump(t, 1, 1.2, 3.4, 3.6)], blinks: [.95, 3.5, 6.4, 9.1] },
  boy: { eyes: [[169, 197], [207, 194]], brows: [[164, 173], [205, 168]], mouth: [187, 229], gaze: (t) => [1.4 + 1.2 * offer(t), -1.2 * offer(t) - .8 * laugh(t)], blinks: [1.3, 3.7, 5.3, 8.6] },
  grandad: { eyes: [[786, 173], [828, 175]], brows: [[788, 146], [837, 148]], mouth: [810, 211], gaze: (t) => [-1.8 * wants(t) - .6, 1.5 * wants(t)], blinks: [1.45, 4.8, 7.7] },
}
part('gran head', { joint: [625, 208], at: (t) => [0, -.6 * breath(t, .3) + 1.8 * giggle(t)], turn: (t) => -3.4 * hump(t, 1, 1.5, 3.4, 4.2) + 3.6 * late(laugh, .12)(t) + .8 * wave(t, 1), over: blush(4, 5) })
part('boy head', { joint: [150, 245], at: (t) => [0, -.6 * breath(t, .6) + 2 * giggle(t)], turn: (t) => 4 * late(offer, .15)(t) - 3.6 * late(laugh, .08)(t), over: blush(0, 1) })
part('grandad head', { joint: [848, 232], at: (t) => [0, -.6 * breath(t, .8) + 1.8 * late(giggle, .08)(t)], turn: (t) => -3.6 * late(wants, .1)(t) + 1.2 * beckon(t) + 3 * late(laugh, .16)(t), over: blush(6, 7) })
for (const [who, { eyes, brows, mouth, gaze, blinks }] of Object.entries(people)) face(part, {
  of: `${who} `, head: `${who} head`, eyes, brows, mouth, gaze, lift: (t) => 3.6 * laugh(t) + 2.4 * (who === 'grandad' ? wants(t) : offer(t)),
  lids: (t) => (1 - .55 * giggle(t)) * (1 - blink(...blinks)(t)), smile: (t) => 12 * laugh(t) + 5 * giggle(t),
})
export default scene
