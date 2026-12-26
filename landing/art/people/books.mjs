/* She unpacks a box of books: one goes into the shelf with a push that the others feel, and there is another one to look at. */
import { ease, hump } from './rig.mjs'
import { aim, face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 9, HIT = 1.15, { late, blink } = looped(LOOP)
const { scene, part, blush } = painting('books', 'Unpacking the books', LOOP, [4, 6, 4, 4])
/* The book: out a little, then in with one push. */
const push = (t) => t > .8 && t < HIT ? -26 + 26 * ((t - .8) / (HIT - .8)) ** 2 : steps([HIT, 0], [6.9, 0], [8.1, -26], [9, -26])(t < .8 ? 9 : t)
const knock = (t) => spring(t, HIT, { quick: 15, fade: 5 })
const proud = steps([HIT, 0], [HIT + .4, 1], [2.4, 1], [2.9, 0])
/* The one in the box: lifted with a small swing before it, and let down. */
const raise = steps([2.9, 0], [3.2, -.1], [3.75, 1.08], [4, 1], [5.6, 1], [6.35, 0])
const down = steps([2.4, 0], [2.75, 1], [6.5, 1], [6.9, 0])
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3)
const far = (t) => [push(t) + 2 * knock(t), 0]

part('room')
part('yellow', { joint: [488, 333], turn: (t) => 5 * Math.max(0, knock(t)) })
part('book', { joint: [400, 330], at: far, turn: (t) => 3 * knock(t) - .16 * push(t) * 0 })
part('green', { joint: [330, 440], at: (t) => [-4 * raise(t), -44 * raise(t)], turn: (t) => -5 * raise(t) })
part('front')
part('far hand', { joint: [372, 295], at: far })
part('far arm', aim([250, 250], [362, 302], far))
scene.part('lean', { joint: [140, 440], turn: (t) => .07 * push(t) + 1.2 * down(t) - .8 * proud(t) })
part('body', { parent: 'lean', joint: [140, 440], size: (t) => [100, 100 + .6 * breath(t)] })
part('box')
const lift = (t) => [-4 * raise(t), -44 * raise(t)]
part('arm', aim([140, 372], [238, 398], lift))
part('hand', { joint: [245, 400], at: lift, turn: (t) => -4 * raise(t) })

part('head', { parent: 'lean', joint: [195, 190], at: (t) => [0, -.8 * breath(t)], turn: (t) => -4.5 * proud(t) + 5.5 * late(down, .08)(t) - 3.5 * hump(t, 4, 4.5, 5.4, 5.9) - .08 * push(t), over: blush(0, 1) })
part('curl', { parent: 'head', joint: [293, 146], turn: (t) => 7 * late(proud, .15)(t) - 7 * late(down, .22)(t) + 5 * late(knock, .1)(t) })
part('earring', { parent: 'head', joint: [178, 154], turn: (t) => 8 * late(proud, .15)(t) - 8 * late(down, .2)(t) })
face(part, {
  eyes: [[231, 146], [271, 153]], brows: [[230, 123], [278, 131]], mouth: [240, 183],
  gaze: (t) => [4 - 3 * down(t), 1 + 1.5 * down(t) - 1.5 * proud(t)], lift: (t) => 5 * proud(t) + 5 * hump(t, 4, 4.4, 5.3, 5.8) - 2 * hump(t, .75, .9, HIT, HIT + .2),
  lids: (t) => 1 - blink(.3, 2.55, 5.1, 6.6)(t), smile: (t) => 18 * proud(t) + 14 * hump(t, 4, 4.4, 5.4, 6) - 10 * hump(t, .75, .9, HIT, HIT + .2),
})
export default scene
