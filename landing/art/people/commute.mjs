/* On the train: he reads, scrolls on with his thumb, and smiles at what comes. */
import { clamp, stage, sum } from './act.mjs'
import { cutout } from './cutout.mjs'
import { looped } from './painting.mjs'

const LOOP = 9, { full, wave } = stage(LOOP), { blink } = looped(LOOP)
const { scene, part } = cutout('commute', 'Chatting on the train', LOOP)
const scroll = full(0, [1.5, 1, .34], [1.95, 0, .5], [5.6, 1, .34], [6.05, 0, .5])
const nod = sum((t) => .8 * wave(t, 2), full(0, [2.1, 2, .8], [5.3, -.6, .9], [8, 0, .8]))
const line = full(0, [.4, 1, .3], [1.5, -1, .25], [2.5, 1, .8], [3.7, -1, .25], [4.6, .8, .8], [5.6, 0, .25])

part('body')
part('head', { joint: [480, 335], turn: nod, at: (t) => [0, wave(t, 3)] })
part('thumb', { joint: [198, 506], turn: (t) => -7 * scroll(t), at: (t) => [0, -1.5 * scroll(t)] })
;[[383, 198], [456.5, 193.5]].forEach((joint, k) => part(`eye ${k + 1}`, { parent: 'head', joint, at: (t) => [2.4 * line(t) - 1, 1.5], size: (t) => [100, 100 * clamp(1 - blink(1.95, 5.2, 7.7)(t), .1)] }))
export default scene
