/* He turns the phone round: look at this. Grandad leans in, reads, nods, and pats the table: we'll sort it out. */
import { brush, curve, ease, fill, hump } from './rig.mjs'
import { face, looped, painting, steps } from './painting.mjs'

const LOOP = 9, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('show', 'He shows it to Grandad', LOOP, [4, 6, 6, 2])
const offer = steps([.5, 0], [.8, -.22], [1.35, 1], [5.6, 1], [6.5, 0]), look = steps([1.15, 0], [1.75, 1], [3.4, 1], [4, 0])
const nod = (t) => hump(t, 3.5, 3.72, 3.76, 3.98) + .8 * hump(t, 4, 4.2, 4.24, 4.46), sure = steps([3.7, 0], [4.2, 1], [7.6, 1], [8.5, 0])
const pat = (t) => hump(t, 4.6, 4.78, 4.8, 4.92) + .85 * hump(t, 4.98, 5.14, 5.16, 5.28), glad = steps([4.4, 0], [5, 1], [7.7, 1], [8.6, 0])
const sigh = (t) => hump(t, 4.8, 5.2, 5.4, 6.2), breath = (t, k) => .5 - .5 * Math.cos((t / 3 + k) * 2 * Math.PI)

scene.part('boy, up', { joint: [180, 530], turn: (t) => 1.3 * offer(t) - .6 * glad(t) })
part('body', { parent: 'boy, up', joint: [180, 510], size: (t) => [100, 100 + .5 * breath(t, 0) + 1 * sigh(t)] })
scene.part('grandad, up', { joint: [600, 530], turn: (t) => -2 * look(t) })
part('grandad', { parent: 'grandad, up', joint: [600, 510], size: (t) => [100, 100 + .5 * breath(t, .4)] })
part('table', { over: [fill('#f8e6c8', curve([[90, 492, 1], [740, 492, 1], [735, 500, 1], [560, 524, 1], [430, 530, 1], [90, 512, 1]]))] })
scene.part('shade', { joint: [0, 0], shapes: [fill('#dcc3a0', curve([[84, 508], [130, 500], [262, 501], [262, 517], [190, 522], [110, 518]])), fill('#dcc3a0', curve([[376, 494], [440, 491], [600, 505], [738, 494], [730, 512], [600, 530], [490, 541], [440, 536], [430, 505], [395, 506]]))] })
/* The forearm swings round the elbow, the hand turns the phone over to him. */
scene.part('forearm', { joint: [126, 492], turn: (t) => -3.4 * offer(t), at: (t) => [3 * offer(t), -1 * offer(t)] })
part('arm', { parent: 'forearm', joint: [126, 492] })
scene.part('holds', { parent: 'forearm', joint: [262, 405], turn: (t) => 11 * late(offer, .05)(t) - 2.4 * hump(t, 2, 2.3, 2.5, 2.9) })
part('phone', { parent: 'holds', joint: [262, 405] })
part('hand', { parent: 'holds', joint: [262, 405] })
part('sleeve', { parent: 'boy, up', joint: [100, 335] })

part('boy head', { parent: 'boy, up', joint: [205, 245], at: (t) => [0, -.7 * breath(t, 0) + 1.5 * sigh(t)], turn: (t) => 3.4 * late(offer, .1)(t) * (1 - glad(t)) - 2 * glad(t) + .7 * wave(t, 1), over: blush(0, 1) })
/* His mouth: worried first, a smile once Grandad has nodded. */
const swap = (t) => t < 4.55 || t > 8.35 ? 0 : 1
scene.part('boy smile', { parent: 'boy head', joint: [252, 210], size: (t) => { const s = 100 - 60 * (hump(t, 4.5, 4.55, 4.56, 4.8) + hump(t, 8.15, 8.34, 8.35, 8.4)); return [s, s] }, alpha: (t) => 100 * swap(t), shapes: [fill('#1c140e', brush([[236, 205], [251, 213], [268, 204]], 5, [.5, .5]))] })
face((name, o) => part(name, name === 'boy mouth' ? { ...o, alpha: (t) => 100 - 100 * swap(t) } : o), {
  of: 'boy ', head: 'boy head', eyes: [[236, 154], [288, 157]], brows: [[236, 125], [294, 126]], mouth: [252, 210], gaze: (t) => [1.5 + 1.8 * offer(t), 1.6 - 2.4 * offer(t)],
  lift: (t) => 3 * hump(t, 1, 1.3, 1.9, 2.5) + 3 * glad(t), frown: (t) => 0, lids: (t) => (1 - .25 * sigh(t)) * (1 - blink(.35, 2.1, 4.9, 7.2)(t)), smile: () => 0,
})

part('grandad far arm', { joint: [405, 480], turn: (t) => -2.4 * look(t) })
part('grandad near arm', { joint: [700, 490], turn: (t) => 1.6 * pat(t) })
part('grandad hand', { parent: 'grandad near arm', joint: [560, 505], turn: (t) => 7 * pat(t) })
scene.part('grandad, thinks', { parent: 'grandad, up', joint: [540, 250], at: (t) => [-3 * look(t), 2.4 * look(t) - .7 * breath(t, .4)], turn: (t) => -3.2 * late(look, .08)(t) + 2.4 * late(glad, .06)(t) })
part('grandad head', { parent: 'grandad, thinks', joint: [545, 225], turn: (t) => -5 * nod(t), over: blush(2) })
face(part, {
  of: 'grandad ', head: 'grandad head', eyes: [[450, 161], [507, 158]], brows: [[443, 126], [510, 120]], mouth: [490, 217], gaze: (t) => [-1.2 - 1.6 * look(t), 3 * look(t)],
  lift: (t) => 6 * hump(t, 1.7, 2.1, 2.8, 3.3) + 3.5 * glad(t), lids: (t) => (1 - .2 * look(t)) * (1 - blink(.7, 2.6, 3.74, 6.6)(t)), smile: (t) => 12 * sure(t),
})
part('grandad chin hand', { parent: 'grandad, thinks', joint: [452, 360], turn: (t) => -1.5 * nod(t) })
export default scene
