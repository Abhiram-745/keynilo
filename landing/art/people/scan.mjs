/* She lines up her phone with the letter, taps, and has a look at the picture. */
import { brush, fill, hump } from './rig.mjs'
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

// A glint at the shutter, then a second, smaller one on the page.
for (const [i, x, y] of [[0, 506, 446], [1, 442, 638]]) {
  const flash = (t) => hump(t - i * .13, 3.2, 3.32, 3.37, 3.68)
  scene.part('shutter ' + i, {
    joint: [x, y], turn: (t) => 24 * flash(t), alpha: (t) => 100 * flash(t),
    size: (t) => [100 * flash(t), 100 * flash(t)],
    shapes: [fill('#ffffff', brush([[x - 39, y], [x, y], [x + 39, y]], 12), brush([[x, y - 52], [x, y], [x, y + 52]], 13))],
  })
}
export default scene
