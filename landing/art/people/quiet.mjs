/* He nods off over the paper. His head drops, he starts up, looks around as if nothing had happened, and falls asleep again. The cat has seen it all. */
import { fill, hump, oval } from './rig.mjs'
import { looped, painting, spring, steps } from './painting.mjs'
import { steam } from './cast.mjs'

const LOOP = 10, JOLT = 3.3, { late, blink } = looped(LOOP)
const { scene, part, blush } = painting('quiet', 'Quiet hours', LOOP, [4, 14, 4, 4])
const ink = '#20150e'
/* Asleep: slow breaths. Awake: hardly any. */
const awake = steps([JOLT, 0], [JOLT + .12, 1], [5.9, 1], [7.4, 0])
const breath = (t) => (.5 - .5 * Math.cos((t - .2) * 2 * Math.PI / 2.5)) * (1 - .8 * awake(t))
const nod = steps([0, 6], [1.5, 7], [2.3, 9.5], [2.9, 11], [3.2, 19], [JOLT + .16, -5], [3.9, -2.5], [5.6, -1], [6.4, 2], [7.2, 1], [8.2, 5], [9, 4], [10, 6])
const jolt = (t) => spring(t, JOLT, { quick: 13, fade: 6 })
const look = steps([3.8, 0], [4.05, -5], [4.55, -5], [4.8, 6], [5.4, 6], [5.7, 1])
const lids = (t) => Math.min(1, steps([JOLT, 0], [JOLT + .08, 1.25], [3.8, 1], [5.6, 1], [6.1, .45], [6.4, .7], [7.1, 0])(t)) * (1 - blink(4.65, 5.5)(t))
const start = (t) => hump(t, JOLT, JOLT + .1, 3.7, 4.1)

part('room')
steam(scene, 'steam', { at: [486, 240], k: 1.1, loop: LOOP, colour: '#e9dcc0' })
part('jumper', { joint: [230, 330], at: (t) => [0, -4 * jolt(t)], size: (t) => [100 + .5 * breath(t), 100 + 2.2 * breath(t)] })
scene.part('chest', { joint: [200, 160], at: (t) => [0, -4 * jolt(t) - 3.6 * breath(t)] })
part('collar', { parent: 'chest', joint: [200, 160] })
scene.part('lap', { joint: [280, 330], at: (t) => [0, -9 * jolt(t) - 1.2 * breath(t)], turn: (t) => 2.4 * steps([0, .4], [3.2, 1], [JOLT + .12, -1.4], [3.9, 0], [6, 0], [10, .4])(t) })
part('paper', { parent: 'lap', joint: [290, 300] })
part('far hand', { parent: 'lap', joint: [350, 250], turn: (t) => 4 * jolt(t) })
part('near hand', { parent: 'lap', joint: [190, 305], turn: (t) => -6 * jolt(t) })

part('head', { parent: 'chest', joint: [198, 142], turn: nod, at: (t) => [look(t) * .5, .28 * Math.max(0, nod(t))], over: blush(0, 1) })
const face = { parent: 'head' }, gaze = (t) => [look(t), 0]
part('brow, left', { ...face, joint: [183, 64], at: (t) => [look(t) * .4, -6.5 * start(t) - 1.5 * awake(t)] })
part('brow, right', { ...face, joint: [231, 55], at: (t) => [look(t) * .4, -6.5 * start(t) - 1.5 * awake(t)] })
/* Shut they are the painted lines, open they are drawn. */
const shut = (t) => lids(t) > .16 ? 0 : 100, open = (t) => 100 - shut(t)
part('eye, left', { ...face, joint: [189, 88], alpha: shut })
part('eye, right', { ...face, joint: [232, 80], alpha: shut })
for (const [side, x, y] of [['left', 189, 84], ['right', 232, 77]]) scene.part(`eye, ${side}, open`, { ...face, joint: [x, y], at: gaze, alpha: open, size: (t) => [100, 100 * lids(t)], shapes: [fill(ink, oval(x, y, 5.4, 7.6, -.1)), fill('#fff1dc', oval(x + 1.8, y - 3, 1.3, 1.7))] })
part('mouth', { ...face, joint: [214, 121], size: (t) => [100 - 34 * start(t), 100 - 30 * start(t)], at: (t) => [look(t) * .35, 0] })

/* The cat breathes in its own time. It opens one eye when he starts, and shuts it again. */
const purr = (t) => .5 - .5 * Math.cos((t + .6) * 2 * Math.PI / 2)
const peep = (t) => hump(t, 3.6, 3.75, 5.2, 5.6), ear = (t) => spring(t, 3.42, { much: 9, quick: 22, fade: 6 }) + spring(t, 7.8, { much: 6, quick: 24, fade: 7 })
part('cat', { joint: [140, 592], size: (t) => [100 + .4 * purr(t), 100 + 2.6 * purr(t)] })
part('cat head', { joint: [240, 570], at: (t) => [0, -1.4 * purr(t) - 3 * peep(t)], turn: (t) => 1.2 * late(purr, .2)(t) - 5 * peep(t) + .3 * ear(t) })
part('paws')
export default scene
