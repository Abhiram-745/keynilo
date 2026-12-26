/* She hangs a frame. It is crooked, she sets it straight, and then the family moves in, one after another. */
import { curve, ease, fill, fade, hump, oval } from './rig.mjs'
import { aim, around, borrowed, face, inside, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 9, SET = 1.5, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('create', 'Room for the family', LOOP, [4, 6, 26, 4])
/* The frame hangs from its nail. She pushes it a little too far, and back. */
const NAIL = [313, 8]
const tilt = steps([.45, -5.5], [.7, -5.9], [1.2, 2.6], [SET, -.5], [1.7, 0], [7.9, 0], [8.35, -6.1], [8.6, -5.2], [8.85, -5.5])
const slip = (t) => hump(t, 7.95, 8.1, 8.6, 9), glad = steps([1.9, 0], [2.3, 1], [7.6, 1], [8, 0]), breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3)
const shift = (point) => (t) => around(NAIL, point, tilt(t))
const line = (a, b, w) => { const d = Math.hypot(b[0] - a[0], b[1] - a[1]), x = -(b[1] - a[1]) / d * w / 2, y = (b[0] - a[0]) / d * w / 2; return curve([[a[0] + x, a[1] + y, 1], [b[0] + x, b[1] + y, 1], [b[0] - x, b[1] - y, 1], [a[0] - x, a[1] - y, 1]]) }

part('room')
scene.part('hung', { joint: NAIL, turn: tilt })
scene.part('string', { parent: 'hung', joint: NAIL, shapes: [fill('#8a4a26', line([313, 8], [281, 50], 2.6), line([313, 8], [356, 46], 2.6))] })
part('wall shadow', { parent: 'hung', joint: NAIL })
part('frame', { parent: 'hung', joint: NAIL, over: [fill('#e6ebc4', curve([[258, 71.5, 1], [371, 66, 1], [371, 244.5, 1], [258, 237, 1]]))] })
/* The portraits: they come up behind the lower edge, each with a hop. */
const pane = { parent: 'hung', joint: NAIL, shapes: [fill('#000000', curve([[258, 71.5, 1], [371, 66, 1], [371, 244.5, 1], [258, 237, 1]]))] }
const who = (name) => ['head', 'brow, left', 'brow, right', 'eye, left', 'eye, right', 'mouth'].map((x) => `${name} ${x}`)
const moves = (key, at, [cx, cy], k, from, shapes) => {
  const up = (t) => t < from ? 0 : t > 7.35 ? 1 - ease((t - 7.35 - (from - 2) * .12) / .45) : 1 - Math.exp(-7.5 * (t - from)) * Math.cos(6.5 * (t - from))
  scene.part(key, { parent: 'hung', within: pane, joint: [cx, cy], at: (t) => [at[0] - cx, at[1] - cy + 150 * (1 - up(t))], size: () => [k, k], turn: (t) => 3 * wave(t, 2, from) * up(t), shapes })
}
moves('grandad', [322, 200], [338, 210], 38, 3.1, borrowed('people', 'grandad', ...who('grandad')))
moves('gran', [292, 238], [525, 235], 39, 2.55, borrowed('people', 'gran', ...who('gran')))
moves('boy', [343, 248], [128, 330], 25, 2, borrowed('celebrate', 'boy', ...who('boy')))
scene.part('nail', { joint: NAIL, shapes: [fill('#5d5a55', oval(313, 7, 5, 5)), fill('#8d8a84', oval(311.6, 5.6, 2.6, 2.6))] })

const hip = [100, 362], lean = (t) => .5 * (tilt(t) + .1) * -.55 + .3 * glad(t)
scene.part('lean', { joint: hip, turn: lean })
const seen = inside(hip, lean)
const far = seen([221, 110], shift([240, 75])), near = seen([207, 252], shift([240, 230]))
part('far arm', { parent: 'lean', ...aim([140, 180], [221, 110], far) })
part('body', { parent: 'lean', joint: hip, size: (t) => [100, 100 + .5 * breath(t)], over: [fill('#f5e2c0', oval(72, 372.6, 15, 3.6))] })
part('near arm', { parent: 'lean', ...aim([112, 268], [207, 252], near) })
part('far hand', { parent: 'hung', joint: [240, 75] })
part('near hand', { parent: 'hung', joint: [240, 230] })
part('head', { parent: 'lean', joint: [100, 145], at: (t) => [0, -.7 * breath(t)], turn: (t) => -.7 * late(tilt, .1)(t) - 4.5 * late(glad, .08)(t) + 3 * slip(t), over: blush(0, 1) })
part('curl', { parent: 'head', joint: [150, 88], turn: (t) => 1.6 * late(tilt, .15)(t) - 1.6 * late(tilt, .3)(t) + 8 * late(glad, .1)(t) - 8 * late(glad, .28)(t) })
part('earring', { parent: 'head', joint: [68, 127], turn: (t) => 10 * late(glad, .1)(t) - 10 * late(glad, .28)(t) })
/* She looks at whoever has just come in. */
const eyes = steps([1.8, 0], [2.1, 1], [2.55, 1], [2.75, 2.2], [3.1, 2.2], [3.4, 1.4], [7.4, 1.4], [7.8, 0])
face(part, {
  eyes: [[97, 103], [130, 93]], brows: [[88, 87], [125, 73]], mouth: [120, 125], gaze: (t) => [1.6 + .4 * eyes(t), -1.8 + 1.3 * eyes(t)],
  lift: (t) => 4.5 * glad(t) + 4 * slip(t) - 1.5 * hump(t, .5, .8, 1.3, 1.6), lids: (t) => (1 + .12 * slip(t)) * (1 - blink(.3, 1.85, 4.6, 6.4)(t)), smile: (t) => 20 * glad(t) - 26 * slip(t),
})
export default scene
