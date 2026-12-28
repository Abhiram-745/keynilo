/* On the bus: trees go by, she sways with every bend, her phone buzzes, and it is something nice. */
import { curve, ease, fill, hump, oval } from './rig.mjs'
import { rounded } from './draw.mjs'
import { aim, around, face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 10, BUZZ = 3, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('bus', 'On the bus', LOOP, [4, 4, 4, 4])
/* A bump throws her up. At a stop the bus brakes, and she swings round the pole. */
const BUMP = 1.2, BRAKE = 7.3
const sway = (t) => 1 * wave(t, 2) + .5 * wave(t, 5, .2) + steps([BRAKE, 0], [BRAKE + .4, -3.3], [BRAKE + .75, -3], [BRAKE + 1.15, 2], [BRAKE + 1.5, -.9], [BRAKE + 1.9, 0])(t)
const bump = (t) => steps([BUMP, 0], [BUMP + .09, -1.6], [BUMP + .26, 5.2], [BUMP + .5, -3], [BUMP + .72, 1.4], [BUMP + 1, 0], [5.2, 0], [5.28, -1], [5.42, 3.2], [5.62, -1.8], [5.85, 0])(t)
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

/* The pole goes on behind her phone. */
scene.part('far pole', { shapes: [fill('#67806d', rounded([[421.5, 262], [437, 262], [437, 402], [421.5, 402]], 1)), fill('#97a992', rounded([[427.5, 262], [430.5, 262], [430.5, 402], [427.5, 402]], 1))] })

/* Her feet stay, her hips and shoulders give way. */
const hip = [265, 640], lean = (t) => sway(t)
scene.part('ride', { joint: hip, turn: lean, size: (t) => [100 - .35 * bump(t), 100 + bump(t)] })
part('body', { parent: 'ride', joint: hip, size: (t) => [100, 100 + .5 * breath(t)] })
scene.part('raise', { parent: 'ride', joint: [410, 420], at: (t) => [-10 * up(t) + 2.5 * shake(t), -20 * up(t) - 5 * late(bump, .06)(t)], turn: (t) => -9 * up(t) + shake(t) * 2 })
part('phone', { parent: 'raise', joint: [410, 390] })
part('hand', { parent: 'raise', joint: [410, 390] })
part('pole')
part('pole hand', { joint: [114, 300], turn: (t) => -2.2 * sway(t), at: (t) => [0, -1.6 * bump(t)] })

part('head', { parent: 'ride', joint: [265, 245], at: (t) => [0, -.7 * breath(t) - 1.2 * late(bump, .06)(t)], turn: (t) => -1.4 * late(sway, .1)(t) + 6 * late(up, .08)(t) - 6 * out(t) - 5 * late(glad, .05)(t) + 2.2 * glad(t) * Math.sin(t * 9), over: blush(0, 1) })
part('curl', { parent: 'head', joint: [353, 188], turn: (t) => -3.2 * late(sway, .3)(t) + 5 * late(bump, .12)(t) - 5 * late(up, .25)(t) + 5 * late(up, .1)(t) })
part('earring', { parent: 'head', joint: [230, 201], turn: (t) => -5 * late(sway, .3)(t) + 9 * late(bump, .1)(t) })
face(part, {
  eyes: [[284, 186], [328, 191]], brows: [[283, 162], [333, 166]], mouth: [298, 227],
  gaze: (t) => [3 - 5.5 * out(t), 1.6 - 3 * out(t)], lift: (t) => 5 * hump(t, BUZZ + .1, BUZZ + .25, BUZZ + 2, BUZZ + 3) + 1.5 * glad(t), lids: (t) => 1 - blink(.35, 2.9, 5.8, 8.6)(t), smile: (t) => 24 * glad(t),
})
/* What Mum wrote */
const note = steps([BUZZ + .25, 0], [BUZZ + .5, 118], [BUZZ + .7, 94], [BUZZ + .9, 100], [6.9, 100], [7.1, 0]), beat = (t) => 100 + 16 * Math.max(0, Math.sin((t - 4.1) * 2 * Math.PI / .8)) ** 3
scene.part('note', { joint: [446, 262], size: (t) => [note(t), note(t)], turn: (t) => 3 * wave(t, 5) - 1.6 * sway(t), at: (t) => [0, 3 * wave(t, 4, .3) - 3 * late(bump, .1)(t)],
  shapes: [fill('#1d4a26', rounded([[398, 158], [500, 158], [500, 236], [464, 236], [446, 260], [436, 236], [398, 236]], 13))] })
scene.part('heart', { parent: 'note', joint: [449, 200], size: (t) => [beat(t), beat(t)], shapes: [fill('#f0744c', oval(438.5, 191, 13.5, 13.5), oval(459.5, 191, 13.5, 13.5), rounded([[426.5, 196], [449, 186], [471.5, 196], [449, 223]], 3))] })
export default scene
