/* The train goes through the evening. The hills are slow, the lit houses quick, and his eyes go along with them. */
import { curve, ease, fill, hump, oval } from './rig.mjs'
import { rounded } from './draw.mjs'
import { face, looped, painting } from './painting.mjs'

const LOOP = 12, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('train', 'On the train, without a signal', LOOP, [4, 4, 4, 4])
/* Two slow swings and a small rattle. */
const sway = (t) => .7 * wave(t, 4) + .3 * wave(t, 7, .3), rattle = (t) => .5 * wave(t, 40) * (.6 + .4 * wave(t, 3))

part('room')
/* What passes behind the glass: every strip is drawn often enough that it can start again unseen. */
const glass = { shapes: [fill('#000000', curve([[329, 60, 1], [345, 57, 1], [588, 26, 1], [597, 40], [600, 62, 1], [600, 383, 1], [352, 341, 1], [322, 280, 1], [318, 110], [321, 75]]))] }
const strip = (name, length, times, shapes) => scene.part(name, { at: (t) => [-length * ((t / LOOP * times) % 1), 0], within: glass, shapes })
const again = (length, count, make) => Array.from({ length: count }, (_, k) => make(300 + k * length)).flat()
scene.part('sky', { within: glass, shapes: [fill('#1b333b', rounded([[300, 0], [610, 0], [610, 400], [300, 400]], 1)), fill('#234049', oval(520, 108, 38, 38)), fill('#f3dfae', oval(520, 108, 22, 22)), fill('#1b333b', oval(530, 102, 19, 19)), ...[[372, 92], [418, 132], [452, 84], [566, 150], [398, 168], [574, 72]].map(([x, y]) => fill('#c9d6c0', oval(x, y, 1.6, 1.6)))] })
strip('far hills', 300, 1, again(300, 3, (x) => [fill('#16292f', curve([[x - 1, 420, 1], [x - 1, 238, 1], [x + 60, 214], [x + 130, 240], [x + 205, 205], [x + 262, 226], [x + 301, 238, 1], [x + 301, 420, 1]]))]))
const house = (x, y, k, lit) => [fill('#0c181b', rounded([[x, y], [x + 34 * k, y], [x + 34 * k, y + 60 * k], [x, y + 60 * k]], 1), rounded([[x - 4 * k, y + 2], [x + 17 * k, y - 18 * k], [x + 38 * k, y + 2]], 2)), ...lit.map(([a, b]) => fill('#f4b740', rounded([[x + a * k, y + b * k], [x + (a + 8) * k, y + b * k], [x + (a + 8) * k, y + (b + 10) * k], [x + a * k, y + (b + 10) * k]], 1)))]
strip('village', 420, 2, again(420, 3, (x) => [fill('#0f1f23', curve([[x - 1, 440, 1], [x - 1, 285, 1], [x + 90, 268], [x + 190, 288], [x + 300, 270], [x + 421, 285, 1], [x + 421, 440, 1]])), ...house(x + 66, 252, 1, [[6, 8], [20, 8]]), ...house(x + 108, 262, .8, [[13, 9]]), ...house(x + 296, 250, 1.1, [[5, 9], [20, 9], [20, 26]])]))
const tree = (x, y, k) => fill('#0a1719', oval(x, y - 40 * k, 15 * k, 15 * k), oval(x - 13 * k, y - 26 * k, 14 * k, 13 * k), oval(x + 14 * k, y - 25 * k, 15 * k, 14 * k), oval(x, y - 24 * k, 15 * k, 13 * k), rounded([[x - 2.4 * k, y - 20 * k], [x + 2.4 * k, y - 20 * k], [x + 2.4 * k, y + 60], [x - 2.4 * k, y + 60]], 1))
strip('trees', 480, 5, again(480, 3, (x) => [fill('#091315', curve([[x - 1, 460, 1], [x - 1, 340, 1], [x + 160, 326], [x + 330, 338], [x + 481, 340, 1], [x + 481, 460, 1]])), tree(x + 70, 350, 1.2), tree(x + 112, 352, .9), tree(x + 330, 350, 1.4)]))
scene.part('shine', { within: glass, shapes: [{ ...fill('#7fa3a5', curve([[430, 20, 1], [470, 10, 1], [330, 360, 1], [300, 340, 1]]), curve([[490, 10, 1], [502, 8, 1], [370, 370, 1], [356, 366, 1]])), alpha: 9 }] })

scene.part('ride', { joint: [230, 500], at: (t) => [0, rattle(t)], turn: sway })
part('body', { parent: 'ride', joint: [230, 480], size: (t) => [100, 100 + .8 * (.5 - .5 * Math.cos(t * 2 * Math.PI / 3))] })
part('near arm', { joint: [90, 460], at: (t) => [1.2 * sway(t), rattle(t) * .7], turn: (t) => .5 * sway(t) })
/* The elbow stays where it leans; his head rests in the hand. */
const lean = (t) => 1.5 * late(sway, .12)(t)
scene.part('elbow', { joint: [345, 425], turn: lean, at: (t) => [0, rattle(t) * .5] })
part('far arm', { parent: 'elbow', joint: [345, 425] })
part('head', { parent: 'elbow', joint: [318, 240], turn: (t) => 1.6 * late(sway, .3)(t) + 2.4 * hump(t, 6.2, 7.2, 9.4, 10.4), over: blush(0, 1) })
/* A house comes by: the eyes go with it to the left, and jump back for the next one. */
const follow = (t) => { const s = (t + 1.1) % 3; return s < .5 ? 4 : s < 1.9 ? 4 - 6 * ((s - .5) / 1.4) : s < 2.05 ? -2 + 6 * ease((s - 1.9) / .15) : 4 }
face(part, {
  eyes: [[273, 201], [312, 202]], brows: [[270, 178], [313, 178]], mouth: [287, 243], gaze: (t) => [follow(t), -.5],
  lift: (t) => 3.5 * hump(t, 6.2, 6.6, 9.4, 10.2), lids: (t) => (1 - .15 * hump(t, 2, 3, 5, 6)) * (1 - blink(.75, 3.8, 6.85, 9.8)(t)), smile: (t) => 18 * hump(t, 6.3, 6.9, 9.3, 10.3),
})
export default scene
