/* Something about this letter isn't right. She reads it, brings it closer, reads that line again, and shakes her head. */
import { curve, fill, hump } from './rig.mjs'
import { face, looped, painting, steps } from './painting.mjs'

const LOOP = 9, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('letter', 'A letter that is not right', LOOP, [4, 6, 6, 0])
const near = steps([1.9, 0], [2.2, -.12], [2.75, 1], [4.6, 1], [5.1, -.35], [6.9, -.35], [7.7, 0]), doubt = steps([2.2, 0], [2.7, 1], [6.9, 1], [7.7, 0])
const shake = (t) => hump(t, 5.1, 5.4, 6.3, 6.6) * Math.sin((t - 5.1) * 2 * Math.PI * 1.35), breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3), rustle = (t) => hump(t, 2.7, 2.75, 2.8, 3.4) * Math.sin((t - 2.7) * 22)
/* Her eyes go along the lines, and jump back. */
const lines = (t) => { const read = (from, to) => t < from || t > to ? 0 : ((t - from) % .62) / .5 < 1 ? ((t - from) % .62) / .5 : 1 - (((t - from) % .62) - .5) / .12; return read(.15, 2.01) + read(2.9, 4.76) }

scene.part('up', { joint: [220, 640], turn: (t) => 1 * near(t) })
part('body', { parent: 'up', joint: [220, 600], size: (t) => [100, 100 + .5 * breath(t)], over: [fill('#c86630', curve([[204, 246, 1], [240, 236, 1], [240, 290, 1], [204, 290, 1]]))] })
/* The whole arm from the shoulder, the hand with the letter from the wrist. */
scene.part('reach', { parent: 'up', joint: [425, 440], turn: (t) => -5 * near(t), at: (t) => [-7 * near(t), 0] })
part('arm', { parent: 'reach', joint: [425, 440] })
scene.part('holds', { parent: 'reach', joint: [606, 408], turn: (t) => 3 * late(near, .06)(t) + 1.2 * wave(t, 2) * .5 })
scene.part('wrist', { parent: 'holds', joint: [606, 408], shapes: [fill('#c8622c', curve([[578, 380, 1], [642, 372, 1], [634, 404], [616, 426], [596, 414]]))] })
part('letter', { parent: 'holds', joint: [640, 290], turn: (t) => 1.1 * rustle(t) })
part('hand', { parent: 'holds', joint: [606, 408], over: [fill('#cb652d', curve([[634, 335], [668, 330], [660, 362], [636, 390], [610, 392], [622, 358]]))] })
part('head', { parent: 'up', joint: [262, 268], at: (t) => [7 * near(t) + 2.4 * shake(t), -.7 * breath(t) + 2 * near(t)], turn: (t) => 3.4 * late(near, .08)(t) + 1.6 * late(shake, .04)(t), over: blush(0, 1) })
part('earring', { parent: 'head', joint: [195, 186], turn: (t) => 9 * late(near, .12)(t) - 9 * late(near, .32)(t) - 9 * late(shake, .12)(t) })
face(part, {
  eyes: [[289, 166], [355, 174]], brows: [[290, 129], [365, 122]], mouth: [302, 231], gaze: (t) => [1.6 + 3.2 * (lines(t) - .4) * (1 - hump(t, 4.7, 4.9, 6.7, 7)), 1.4 + 1.6 * near(t)],
  lift: (t) => 4.5 * hump(t, 4.5, 4.8, 5.4, 6), frown: (t) => 5 * doubt(t) - 2, lids: (t) => (1 - .22 * near(t)) * (1 - blink(2.12, 4.82, 6.8)(t)), smile: (t) => 5 * (1 - doubt(t)) - 3 * doubt(t),
})
export default scene
