/* He winds the grandfather clock. With every turn of the key a weight climbs, and then he listens to it tick. */
import { ease, fill, oval } from './rig.mjs'
import { rounded } from './draw.mjs'
import { face, looped, painting, steps } from './painting.mjs'

const LOOP = 8, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('clock', 'Winding the clock', LOOP, [4, 4, 4, 4])
/* Four turns of the key: slowly over, quickly back. */
const TURNS = [.35, 1.2, 2.05, 2.9]
const crank = (t) => Math.max(0, ...TURNS.map((s) => t < s || t > s + .8 ? 0 : t < s + .5 ? ease((t - s) / .5) : 1 - ease((t - s - .5) / .3)))
const wound = (t) => TURNS.reduce((sum, s) => sum + ease((t - s) / .5) / 4, 0) * (1 - ease((t - 4.4) / 3.4))
const swing = (t) => -3.6 + 4.4 * wave(t, 4)
const pleased = steps([3.5, 0], [3.95, 1], [6.9, 1], [7.7, 0])

/* The marks on the face, and the dark inside the case that the pendulum swings in front of. */
const marks = Array.from({ length: 12 }, (_, k) => { const a = k * Math.PI / 6, c = Math.cos(a), s = Math.sin(a), at = (r, w) => [160 + r * .95 * s + w * c, 163 - r * c + w * s]; return rounded([at(42, -1.7), at(42, 1.7), at(33, 1.7), at(33, -1.7)], 1.2) })
part('room', { over: [fill('#fde8c3', oval(160, 163, 40, 44)), fill('#5a2e18', ...marks), fill('#33190f', rounded([[114, 264], [206, 265], [206, 525], [114, 532]], 2)), fill('#46200f', rounded([[118, 306], [186, 297], [186, 512], [118, 517]], 3))] })
part('pendulum', { joint: [153, 264], turn: swing })
/* The chains get shorter as the weights go up, one up and the other down. */
const chain = (name, x, bottom, climb) => scene.part(name, { joint: [x, 266], size: (t) => [100, 100 * (bottom + climb(t) - 266) / (bottom - 266)], shapes: [fill('#b0692a', rounded([[x - 1.4, 266], [x + 1.4, 266], [x + 1.4, bottom], [x - 1.4, bottom]], .4))] })
const up = (t) => -44 * wound(t), down = (t) => 30 * wound(t)
chain('chain, left', 131, 333, up)
chain('chain, right', 171.5, 359, down)
part('weight, left', { joint: [131, 330], at: (t) => [0, up(t)] })
part('weight, right', { joint: [171, 356], at: (t) => [0, down(t)] })
/* The hands go a step with every swing. */
const tick = (t) => { const s = t * 1; return (Math.floor(s) + ease((s % 1) * 5)) }
part('hour hand', { joint: [160, 163], turn: (t) => tick(t) * 30 / LOOP })
part('minute hand', { joint: [160, 163], turn: (t) => tick(t) * 360 / LOOP })
scene.part('pin', { joint: [160, 163], shapes: [fill('#5a2e18', rounded([[155, 158], [165, 158], [165, 168], [155, 168]], 5))] })

/* The turn starts in the hand; the arm, the back and the head follow. */
const lean = (t) => .9 * late(crank, .05)(t) - 1.1 * pleased(t)
scene.part('lean', { joint: [415, 445], turn: (t) => -lean(t) })
part('far arm', { parent: 'lean', joint: [332, 366], turn: (t) => 4.2 * crank(t) })
part('key', { joint: [163, 320], size: (t) => [100, 100 * Math.cos(1.15 * crank(t))], turn: (t) => -1.5 * crank(t) })
part('far hand', { parent: 'far arm', joint: [251, 338], turn: (t) => -13 * crank(t) })
part('jumper', { parent: 'lean', joint: [415, 445], size: (t) => [100, 100 + .5 * (1 - Math.cos(t * Math.PI))] })
part('near arm', { parent: 'lean', joint: [455, 385], turn: (t) => 1.6 * late(crank, .08)(t) })
part('near hand', { parent: 'near arm', joint: [352, 402], turn: (t) => 3 * late(crank, .14)(t) - 5 * pleased(t) })
/* Then he looks up at the face of the clock and nods along. */
const look = steps([0, 0], [3.4, 0], [3.65, 1], [6.6, 1], [6.9, 0])
part('head', { parent: 'lean', joint: [378, 232], turn: (t) => -2.5 * late(crank, .08)(t) + 5.5 * late(look, .08)(t) + 1.6 * pleased(t) * wave(t, 4, .1), over: blush(0, 1) })
face(part, {
  eyes: [[323, 184], [359, 182]], brows: [[322, 164], [362, 161]], mouth: [348, 215], gaze: (t) => [-2 - 1.5 * look(t) + 2.2 * (1 - look(t)), 1.6 - 5 * look(t)],
  lift: (t) => 5 * late(look, .05)(t) - 1.5 * crank(t), smile: (t) => 16 * pleased(t) - 14 * crank(t), lids: (t) => (1 - .25 * crank(t)) * (1 - blink(1.05, 3.45, 5.6, 6.75)(t)),
})
export default scene
