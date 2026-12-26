/* She waters the plant that lets its leaves hang, and it stands up straight again. */
import { ease, fill, hump, oval } from './rig.mjs'
import { around, face, inside, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 9, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('garden', 'Watering the plants', LOOP, [4, 4, 4, 4])
const pour = steps([.6, 0], [.85, -.06], [1.6, 1.05], [1.9, 1], [3.9, 1], [4.6, -.04], [4.9, 0])
const drunk = (t) => t < 2.6 ? 0 : t > 7 ? 1 - ease((t - 7) / 2) : Math.max(0, 1 - Math.exp(-3.2 * (t - 2.6)) * Math.cos(7 * (t - 2.6)))
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3)
const glad = steps([3.9, 0], [4.5, 1], [7.4, 1], [8.4, 0])

part('room')
part('big plant', { joint: [84, 440], turn: (t) => .7 * wave(t, 2) })
part('basket', { joint: [234, 58], turn: (t) => 1.3 * wave(t, 3, .2) })
/* It hangs until the water comes. */
part('plant', { joint: [178, 434], turn: (t) => 7 - 8 * drunk(t) + .6 * wave(t, 3), size: (t) => [97 + 4 * drunk(t), 88 + 14 * drunk(t)] })
/* The can turns around her grip and goes up a little, so that the rose hangs over the pot. */
const grip = [395, 372], tilt = (t) => -13 * pour(t), lift = (t) => [-16 * pour(t), -24 * pour(t)]
/* Water: drops that leave the rose one after another and fall as drops do. */
const rose = (t) => { const [x, y] = around(grip, [231, 388], tilt(t)), [p, q] = lift(t); return [231 + x + p, 388 + y + q] }
const FALL = .34, DROPS = 40
for (let k = 0; k < DROPS; k++) {
  const from = 1.42 + k * 2.55 / DROPS, side = [0, 6, -5, 3, -2][k % 5], start = rose(from)
  scene.part(`drop ${k}`, {
    joint: [0, 0], at: (t) => { const s = Math.min(FALL, Math.max(0, t - from)); return [start[0] + side * .5 - (108 + side * 3) * s, start[1] + side + 18 * s + 270 * s * s] },
    turn: (t) => 58 - 45 * ease((t - from) / FALL), alpha: (t) => t >= from && t < from + FALL ? 100 : 0, shapes: [fill('#7dbccb', oval(0, 0, 3.1, 8)), fill('#d5ecef', oval(-.7, 2, 1, 3))],
  })
}
part('body', { joint: [470, 600], turn: (t) => -1.1 * pour(t), size: (t) => [100, 100 + .5 * breath(t)] })
part('left sleeve', { joint: [380, 452], at: (t) => lift(t).map((n) => n * .6), turn: (t) => -5 * pour(t) })
scene.part('grip', { joint: grip, at: lift, turn: tilt })
part('can', { parent: 'grip', joint: grip })
part('left hand', { parent: 'grip', joint: [300, 440], turn: (t) => 5 * pour(t) })
part('right arm', { joint: [600, 440], at: (t) => lift(t).map((n) => n * .55), turn: (t) => 4 * pour(t) })
part('right hand', { joint: [466, 392], at: (t) => { const [x, y] = around(grip, [400, 350], tilt(t)), [p, q] = lift(t); return [x + p, y + q] }, turn: (t) => -5 * pour(t) })
part('head', { joint: [455, 215], at: (t) => [-3 * pour(t), -.7 * breath(t) + pour(t)], turn: (t) => -4 * late(pour, .08)(t) + 3.4 * late(glad, .06)(t), over: blush(0, 1) })
part('earring', { parent: 'head', joint: [500, 152], turn: (t) => 7 * late(pour, .2)(t) - 8 * late(glad, .2)(t) })
face(part, {
  eyes: [[395, 157], [439, 146]], brows: [[383, 126], [435, 109]], mouth: [433, 186],
  gaze: (t) => [-4 - 1.5 * pour(t), 2 + 1.6 * pour(t)], lift: (t) => 6 * glad(t) + 2 * pour(t), lids: (t) => 1 - blink(.5, 4.2, 5.7, 8.2)(t) - .55 * hump(t, 4.6, 4.8, 5.4, 5.6), smile: (t) => 14 * glad(t),
})
export default scene
