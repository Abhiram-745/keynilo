/* Nan's granddaughter has her arms around her. They look at the phone together, and once at each other. */
import { curve, fill, hump } from './rig.mjs'
import { clamp, stage, sum } from './act.mjs'
import { cutout } from './cutout.mjs'
import { looped } from './painting.mjs'

const LOOP = 10, { full, trail, wave } = stage(LOOP), { blink } = looped(LOOP)
const { scene, part } = cutout('nan', 'Nan and her granddaughter', LOOP)
const together = full(0, [4.2, 1, 1.1, .02], [7.4, 0, 1.2]) // their heads lean closer
const sway = (t) => .55 * wave(t, 2)
const nan = sum(sway, (t) => 1.5 * together(t)), girl = sum((t) => sway(t - .15), (t) => -2.4 * together(t - .1))
const line = full(0, [.9, 1, .3], [2.1, -1, .3], [3.1, 0, .3]) // along the message
const gaze = (much) => (t) => [much * (2 * line(t) + 3 * together(t)), 1 - 2 * together(t)]
const eyes = (who, lids, look, ...places) => places.forEach((joint, k) => part(`${who}, eye ${k + 1}`, { parent: who, joint, at: look, size: (t) => [100, 100 * clamp(1 - lids(t), .1)] }))

part('body')
part('nan', { joint: [440, 370], turn: nan, at: (t) => [0, .8 * wave(t, 3)] })
scene.part('leans', { joint: [585, 260], turn: girl, at: (t) => [0, .8 * wave(t, 3)] })
part('braid, left', { parent: 'leans', joint: [541, 236], turn: (t) => -.6 * girl(t) + 5 * trail(girl, .3)(t) })
part('braid, right', { parent: 'leans', joint: [645, 160], turn: (t) => -.6 * girl(t) + 5 * trail(girl, .25)(t) })
part('girl', { parent: 'leans' })
eyes('nan', blink(1.6, 4.3, 8.8), gaze(1), [337, 249], [410, 240])
eyes('girl', blink(.5, 3.6, 7.5), gaze(-.6), [501.5, 154], [562, 147.5])

// A little pair of hearts rises as they lean together.
for (const [i, x, y] of [[0, 198, 205], [1, 130, 240]]) {
  const rise = (t) => hump(t - i * .38, 4.3, 6.8, 7, 8.7)
  const pop = (t) => (100 - i * 34) * hump(t - i * .38, 4.3, 4.66, 6, 6.8)
  scene.part('heart ' + i, {
    joint: [x, y], turn: (t) => (i ? -15 : 12) + 15 * wave(t, 2),
    at: (t) => [10 * wave(t, 2), -120 * rise(t)], size: (t) => [pop(t), pop(t)],
    shapes: [fill('#e44043', curve([[x, y + 28, 1], [x - 30, y - 7], [x - 18, y - 27], [x, y - 16, 1], [x + 18, y - 27], [x + 30, y - 7]]))],
  })
}
export default scene
