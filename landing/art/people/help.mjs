/* Tea on the sofa. He tells her about it, with his hands; she listens, and smiles. */
import { ease, hump } from './rig.mjs'
import { face, looped, painting, steps } from './painting.mjs'
import { steam } from './cast.mjs'

const LOOP = 9, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('help', 'Talking it over', LOOP, [4, 14, 4, 0])
/* He talks twice, with a pause in which she answers. */
const says = (t) => Math.max(hump(t, .3, .5, 2.7, 3), hump(t, 5.6, 5.8, 8, 8.4))
const word = (t) => says(t) * (.5 + .5 * Math.sin(t * 2 * Math.PI * 2.9) * Math.cos(t * 2 * Math.PI * .7))
const show = (t) => 9 * hump(t, .4, .75, 1.1, 1.5) - 7 * hump(t, 1.3, 1.65, 2, 2.6) + 10 * hump(t, 5.7, 6, 6.5, 6.9) - 6 * hump(t, 6.7, 7, 7.5, 8.1)
/* She listens, laughs softly into her tea, and says yes to something. */
const sip = steps([1.1, 0], [1.35, -.05], [2.1, 1.04], [2.3, 1], [3.5, 1], [4.3, 0]), drinks = (t) => hump(t, 2.2, 2.5, 3.1, 3.5)
const yes = (t) => hump(t, 4.5, 4.7, 5.3, 5.6) * Math.sin((t - 4.5) * 2 * Math.PI / .55)
const breath = (t, k = 0) => .5 - .5 * Math.cos((t / 3 + k) * 2 * Math.PI)
const LIFT = 7

part('sofa')
part('boy', { joint: [160, 280], turn: (t) => .12 * show(t), size: (t) => [100, 100 + .9 * breath(t)] })
part('gran', { joint: [460, 280], turn: (t) => -.6 * sip(t), size: (t) => [100, 100 + .9 * breath(t, .4)] })
part('legs')
part('boy right arm', { joint: [248, 262], turn: show, at: (t) => [0, -.1 * Math.abs(show(t))] })
part('boy mug', { joint: [205, 245], turn: (t) => .25 * show(t) })
part('boy left arm', { joint: [105, 270], turn: (t) => .15 * show(t) })
steam(scene, 'his tea', { at: [215, 196], k: .62, loop: LOOP, colour: '#fff6e2' })

part('boy head', { joint: [195, 135], at: (t) => [0, -.9 * breath(t) + 1.2 * word(t)], turn: (t) => -.32 * late(show, .08)(t) + 2.4 * hump(t, 3.1, 3.6, 5, 5.6), over: blush(0) })
face(part, {
  of: 'boy ', head: 'boy head', eyes: [[211, 92], [237, 93]], brows: [[206, 74], [236, 75]], mouth: [218, 114], gaze: (t) => [1.6 * (1 - hump(t, .9, 1, 1.5, 1.6)), -1.8 * hump(t, .9, 1, 1.5, 1.6)],
  lift: (t) => .35 * Math.abs(show(t)) + 1.5 * word(t), lids: (t) => 1 - blink(.9, 3, 5.5, 7.4)(t), smile: (t) => -14 * word(t) - 4 * (1 - says(t)), talk: (t) => -52 * (1 - says(t)) + 30 * word(t) - 18 * says(t),
})
part('gran head', { joint: [472, 130], at: (t) => [0, -.9 * breath(t, .4) + 3 * drinks(t)], turn: (t) => -3 * late(sip, .1)(t) + 3.5 * drinks(t) + 1.7 * yes(t) + 1.4 * wave(t, 1), over: blush(1, 2) })
face(part, {
  of: 'gran ', head: 'gran head', eyes: [[422, 93], [451, 89]], brows: [[418, 73], [450, 67]], mouth: [446, 112], gaze: (t) => [-1.8, 1.4 * drinks(t)],
  lift: (t) => 3 * hump(t, 4.4, 4.7, 5.4, 6) + 1.5 * hump(t, 5.8, 6, 6.6, 7), lids: (t) => (1 - .8 * drinks(t)) * (1 - blink(.6, 4.4, 6.9)(t)), smile: (t) => 14 * hump(t, 4.4, 4.8, 8, 8.8) + 12 * drinks(t),
})
const held = (t) => [2 * sip(t), -LIFT * sip(t) - .6 * breath(t, .4)], tip = (t) => 3 * drinks(t)
scene.part('cup', { joint: [436, 230], at: held, turn: tip })
part('gran mug', { parent: 'cup', joint: [436, 230] })
part('gran left hand', { parent: 'cup', joint: [402, 245] })
part('gran right hand', { parent: 'cup', joint: [470, 245] })
export default scene
