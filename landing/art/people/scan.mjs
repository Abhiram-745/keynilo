/* She lines up her phone with the letter, taps, and has a look at the picture. */
import { clamp, stage, sum } from './act.mjs'
import { cutout } from './cutout.mjs'
import { looped } from './painting.mjs'

const LOOP = 9, { full, wave } = stage(LOOP), { blink } = looped(LOOP)
const { scene, part } = cutout('scan', 'A photo of a letter', LOOP)
const tap = full(0, [2.3, -1, .6], [3.15, .5, .14], [3.4, -.5, .4], [4.4, 0, .7])
const nod = sum((t) => .7 * wave(t, 2), full(0, [1, -2.2, .9], [3.6, 1.4, .8], [7.4, 0, .9]))
const look = full(0, [1, -1, .4], [3.5, .6, .35], [7, 0, .5])

part('body')
part('head', { joint: [705, 330], turn: nod, at: (t) => [0, wave(t, 3)] })
part('finger', { joint: [682, 474], turn: (t) => 3.2 * tap(t) })
;[[602, 215], [673, 203]].forEach((joint, k) => part(`eye ${k + 1}`, { parent: 'head', joint, at: (t) => [2.6 * look(t), 1.4 - .8 * look(t)], size: (t) => [100, 100 * clamp(1 - blink(.9, 3.45, 6.6)(t), .1)] }))
export default scene
