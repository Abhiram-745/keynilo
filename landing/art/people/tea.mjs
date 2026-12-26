/* Nothing to worry about: tea in the good chair. She lifts the mug, smells it with her eyes closed, and is content. */
import { curve, fill, hump } from './rig.mjs'
import { face, looped, painting, steps } from './painting.mjs'
import { steam } from './cast.mjs'

const LOOP = 9, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('tea', 'Tea in the good chair', LOOP, [4, 6, 6, 4])
const lift = steps([.8, 0], [1.05, -.06], [1.9, 1], [4.6, 1], [5.7, 0]), smell = steps([1.9, 0], [2.5, 1], [3.9, 1], [4.5, 0]), happy = steps([4, 0], [4.5, 1], [7.6, 1], [8.6, 0]), breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3)
const tap = (t, k) => hump(t, 6.1 + k * .34, 6.24 + k * .34, 6.26 + k * .34, 6.4 + k * .34)

part('room')
part('body', { joint: [290, 400], size: (t) => [100, 100 + .5 * breath(t) + .9 * smell(t)], over: [
  fill('#f8e8cc', curve([[280, 286, 1], [350, 270, 1], [360, 356, 1], [334, 384, 1], [289, 388, 1], [287, 330, 1]])), fill('#acca41', curve([[142, 332, 1], [240, 316, 1], [283, 286, 1], [291, 326, 1], [292, 392, 1], [238, 384, 1], [160, 394, 1], [126, 384, 1], [118, 360, 1]])),
  fill('#b0cb48', curve([[347, 284, 1], [376, 284, 1], [376, 362, 1], [361, 362, 1], [352, 318, 1]])),
  fill('#8fb036', curve([[232, 384, 1], [292, 366, 1], [292, 392, 1], [289, 404, 1], [276, 398, 1]])), fill('#1c421c', curve([[141, 339], [160, 330, 1], [190, 325.5, 1], [237, 326, 1], [237, 329, 1], [188, 330, 1], [160, 332, 1]])), fill('#f8e8cc', curve([[314, 246, 1], [336, 244, 1], [338, 286, 1], [318, 286, 1]])),
] })
part('book')
/* The forearm turns round the elbow; the mug stays level. */
const turn = (t) => -17 * lift(t)
scene.part('forearm', { joint: [142, 362], turn, at: (t) => [3 * lift(t), -9 * lift(t)] })
part('arm', { parent: 'forearm', joint: [142, 362] })
scene.part('holds', { parent: 'forearm', joint: [262, 342], turn: (t) => 17 * lift(t) - 5 * late(lift, .06)(t) + .8 * wave(t, 2) })
part('mug', { parent: 'holds', joint: [262, 342] })
part('hand', { parent: 'holds', joint: [262, 342] })
steam(scene, 'mug', { at: [334, 284], k: 1, loop: LOOP, colour: '#dcc8a2', parent: 'holds' })
steam(scene, 'pot', { at: [140, 408], k: .8, loop: LOOP, colour: '#dcc8a2' })
part('far hand', { joint: [500, 355], turn: (t) => -5 * (tap(t, 0) + tap(t, 1) + tap(t, 2)) })
part('head', { joint: [275, 178], at: (t) => [0, -.7 * breath(t) + 3 * smell(t)], turn: (t) => 6 * late(smell, .06)(t) + 1.5 * lift(t) - 3.6 * late(happy, .06)(t) + .7 * wave(t, 1), over: blush(0, 1) })
part('earring', { parent: 'head', joint: [223, 121], turn: (t) => 9 * late(smell, .06)(t) - 9 * late(smell, .26)(t) - 9 * late(happy, .06)(t) + 9 * late(happy, .26)(t) })
face(part, {
  eyes: [[284, 107], [329, 112]], brows: [[284, 75], [336, 82]], mouth: [295, 143], gaze: (t) => [.8, 3 * lift(t) * (1 - happy(t))],
  lift: (t) => 4 * smell(t) + 3 * happy(t), lids: (t) => (1 - .94 * hump(t, 2.1, 2.4, 3.9, 4.2)) * (1 - blink(.4, 5.6, 7.4)(t)), smile: (t) => 9 * smell(t) + 12 * happy(t),
})
export default scene
