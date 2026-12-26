/* On the bus: trees go by, she sways with every bend, her phone buzzes, and it is something nice. */
import { curve, ease, fill, hump, oval } from './rig.mjs'
import { rounded } from './draw.mjs'
import { aim, around, face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 10, BUZZ = 3, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('bus', 'On the bus', LOOP, [4, 4, 4, 4])
const sway = (t) => 1.1 * wave(t, 2) + .45 * wave(t, 5, .2), bump = (t) => 2 * spring(t, 1.4, { quick: 15, fade: 6 }) + 1.6 * spring(t, 7.2, { quick: 15, fade: 6 })
const buzz = (t) => Math.max(hump(t, BUZZ, BUZZ + .04, BUZZ + .3, BUZZ + .34), hump(t, BUZZ + .5, BUZZ + .54, BUZZ + .8, BUZZ + .84)), shake = (t) => buzz(t) * Math.sin(t * 2 * Math.PI * 14)
const up = steps([BUZZ + .2, 0], [BUZZ + .4, -.08], [BUZZ + .9, 1.06], [BUZZ + 1.1, 1], [7.4, 1], [8.4, 0])
const glad = steps([BUZZ + 1.2, 0], [BUZZ + 1.6, 1], [7.2, 1], [8, 0]), out = steps([.2, 0], [.5, 1], [2.8, 1], [3.05, 0], [8.4, 0], [8.8, 1], [9.7, 1], [10, 0])
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 2.5)

part('room')
/* The street behind the windows */
const pane = (...p) => curve(p.map(([x, y]) => [x, y, 1]))
const panes = { shapes: [fill('#000000', rounded([[29, 132], [44, 134], [60, 150], [60, 404], [4, 408], [9, 330], [15, 270], [10, 220], [14, 175]], 7), rounded([[155, 146], [345, 176], [345, 222], [155, 208]], 6), rounded([[155, 214], [420, 236], [420, 380], [155, 380]], 4), rounded([[438, 185], [469, 192], [469, 230], [438, 226]], 4), rounded([[438, 241], [469, 244], [469, 372], [438, 374]], 4), pane([345, 176], [420, 183], [420, 230], [345, 222]), rounded([[501, 198], [540, 204], [548, 250], [552, 300], [553, 350], [501, 352]], 6))] }
const puff = (x, y, k, c) => fill(c, oval(x, y, 34 * k, 34 * k), oval(x - 30 * k, y + 20 * k, 26 * k, 26 * k), oval(x + 32 * k, y + 16 * k, 29 * k, 29 * k), rounded([[x - 56 * k, y + 20 * k], [x + 61 * k, y + 20 * k], [x + 61 * k, y + 200], [x - 56 * k, y + 200]], 6))
const strip = (name, length, times, make) => scene.part(name, { at: (t) => [-length * ((t / LOOP * times) % 1), 0], within: panes, shapes: Array.from({ length: Math.ceil(560 / length) + 1 }, (_, k) => make(k * length)).flat() })
scene.part('light', { within: panes, shapes: [fill('#fbf0dc', rounded([[0, 100], [570, 100], [570, 420], [0, 420]], 1))] })
strip('far trees', 330, 2, (x) => [puff(x + 60, 318, 1.1, '#eae8cd'), puff(x + 220, 330, .9, '#eae8cd')])
strip('near trees', 560, 3, (x) => [puff(x + 120, 330, 1.2, '#dbe0bd'), puff(x + 400, 350, 1, '#dbe0bd')])
scene.part('shine', { within: panes, shapes: [{ ...fill('#fffaf0', pane([30, 130], [44, 130], [6, 260], [0, 240]), pane([200, 215], [222, 215], [170, 330], [156, 320]), pane([460, 180], [470, 190], [440, 300], [438, 260]), pane([540, 200], [550, 210], [508, 330], [501, 310])), alpha: 55 }] })

/* Her feet stay, her hips and shoulders give way. */
const hip = [265, 640], lean = (t) => sway(t)
scene.part('ride', { joint: hip, turn: lean, at: (t) => [0, bump(t)] })
part('body', { parent: 'ride', joint: hip, size: (t) => [100, 100 + .5 * breath(t)] })
scene.part('raise', { parent: 'ride', joint: [410, 420], at: (t) => [-4 * up(t) + shake(t), -6 * up(t)], turn: (t) => -5 * up(t) + shake(t) * .7 })
part('phone', { parent: 'raise', joint: [410, 390] })
part('hand', { parent: 'raise', joint: [410, 390] })
part('pole')
part('pole hand', { joint: [114, 300], turn: (t) => -1.5 * sway(t) })

part('head', { parent: 'ride', joint: [265, 245], at: (t) => [0, -.7 * breath(t) + .5 * late(bump, .07)(t)], turn: (t) => -1.4 * late(sway, .1)(t) + 3.4 * late(up, .08)(t) - 3 * out(t) - 2.4 * late(glad, .05)(t), over: blush(0, 1) })
part('curl', { parent: 'head', joint: [353, 188], turn: (t) => -3.2 * late(sway, .3)(t) + 4 * late(bump, .12)(t) - 5 * late(up, .25)(t) + 5 * late(up, .1)(t) })
part('earring', { parent: 'head', joint: [230, 201], turn: (t) => -5 * late(sway, .3)(t) + 8 * late(bump, .1)(t) })
face(part, {
  eyes: [[284, 186], [328, 191]], brows: [[283, 162], [333, 166]], mouth: [298, 227],
  gaze: (t) => [3 - 5.5 * out(t), 1.6 - 3 * out(t)], lift: (t) => 5 * hump(t, BUZZ + .1, BUZZ + .25, BUZZ + 2, BUZZ + 3) + 1.5 * glad(t), lids: (t) => 1 - blink(.35, 2.9, 5.8, 8.6)(t), smile: (t) => 24 * glad(t),
})
export default scene
