/* Tea on the sofa, and somebody who is there for him. */
import { curve, ease, fill, hump, oval } from './rig.mjs'
import { face, looped, painting, spring, steps } from './painting.mjs'
import { steam } from './cast.mjs'

const LOOP = 9, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('help', 'Tea, and a heart', LOOP, [4, 14, 4, 0])
/* A heart jumps out of her tea. He catches it, tosses it up once more to see if it is real, and gives it back. */
const R = 13, PALM = [319, 147], TEA = [434, 196]
const flight = (start, from, to, high, G) => { // high: how far the top is above the higher of the two
  const top = Math.min(from[1], to[1]) - high, up = Math.sqrt(2 * (from[1] - top) / G), down = Math.sqrt(2 * (to[1] - top) / G)
  return { start, end: start + up + down, from, to, at: (t) => { const s = t - start; return [from[0] + (to[0] - from[0]) * s / (up + down), from[1] - G * up * s + G * s * s / 2] } }
}
const comes = flight(1.2, TEA, PALM, 13, 330), again = flight(3.75, [PALM[0], PALM[1] - 7], PALM, 68, 620), back = flight(6.1, [PALM[0], PALM[1] - 7], TEA, 15, 330)
const flights = [comes, again, back], flying = (t) => flights.find(({ start, end }) => t >= start && t <= end)
/* The palm: down before a throw, up with it, and it gives way under the heart. */
const throws = (t, { start }) => t < start - .42 || t > start + .5 ? 0 : t < start - .14 ? 9 * ease((t - start + .42) / .28) : t < start ? 9 - 16 * ((t - start + .14) / .14) ** 1.6 : -7 * (1 - ease((t - start) / .5))
const catches = (t, { end }) => t < end || t > end + 1.3 ? 0 : 11 * Math.exp(-5 * (t - end)) * Math.sin(12 * (t - end)) * (1 - ease((t - end - .9) / .4))
const palm = (t) => throws(t, again) + throws(t, back) + catches(t, comes) + catches(t, again)
const heart = (t) => { const f = flying(t); return f ? f.at(t) : t < comes.start || t > back.end ? TEA : [PALM[0], PALM[1] + palm(t)] }
const got = steps([comes.end - .05, 0], [comes.end + .3, 1], [5.9, 1], [6.5, 0]), plop = (t) => spring(t, back.end, { quick: 15, fade: 5 }) + .7 * spring(t, comes.start, { quick: 15, fade: 5 })
const glad = steps([back.end, 0], [back.end + .3, 1], [8.6, 1], [9, 0]), offers = steps([.25, 0], [.95, 1], [1.7, 1], [2.4, 0]), air = (t) => flights.reduce((sum, f) => sum + hump(t, f.start, f.start + .25, f.end - .2, f.end + .1), 0)
const breath = (t, k = 0) => .5 - .5 * Math.cos((t / 3 + k) * 2 * Math.PI)

part('sofa')
part('boy', { joint: [160, 280], size: (t) => [100, 100 + .9 * breath(t) - .06 * palm(t)] })
part('gran', { joint: [460, 280], turn: (t) => -.8 * offers(t), size: (t) => [100, 100 + .9 * breath(t, .4)] })
part('legs')
/* The forearm goes with the hand, from the elbow on his knee. */
part('boy right arm', { joint: [248, 262], at: (t) => [0, .55 * palm(t)], turn: (t) => .32 * palm(t) })
part('boy mug', { joint: [205, 245] })
part('boy left arm', { joint: [105, 270] })
steam(scene, 'his tea', { at: [215, 196], k: .62, loop: LOOP, colour: '#fff6e2' })

/* Behind her mug, so that it comes up out of the tea and goes down into it. */
const seen = (t) => t >= comes.start && t <= back.end
const beat = (t) => 100 + 9 * hump(t, 5, 5.1, 5.12, 5.3) + 9 * hump(t, 5.35, 5.45, 5.47, 5.7)
const small = (t) => t < comes.start + .16 ? .45 + .55 * ease((t - comes.start) / .16) : t > back.end - .14 ? .45 + .55 * ease((back.end - t) / .14) : 1
scene.part('heart', { joint: [0, 0], at: heart, turn: (t) => { const f = flying(t); if (!f) return -6 + .4 * palm(t); const x = (t - f.start) / (f.end - f.start); return -6 + (f === again ? -360 * ease(x) : (f === comes ? 14 : -14) * Math.sin(x * Math.PI)) }, size: (t) => { const k = small(t) * beat(t), p = flying(t) ? 0 : palm(t); return [k * (1 + .008 * p), k * (1 - .012 * p)] }, alpha: (t) => seen(t) ? 100 : 0, shapes: [
  fill('#ee6c4a', curve([[0, 13, 1], [-13, 0], [-14.5, -7], [-8, -12.5], [-1.6, -10], [0, -6.5, 1], [1.6, -10], [8, -12.5], [14.5, -7], [13, 0]])), fill('#f9a084', curve([[-11, -4], [-9.6, -8.4], [-6, -9.6], [-7.6, -7], [-9, -3]])),
] })

part('boy head', { joint: [195, 135], at: (t) => [0, -.9 * breath(t) + .12 * palm(t)], turn: (t) => 4.5 * late(got, .06)(t) * (1 - .9 * air(t)) - 3.5 * late(air, .05)(t) - 2.5 * glad(t), over: blush(0) })
face(part, {
  of: 'boy ', head: 'boy head', eyes: [[211, 92], [237, 93]], brows: [[206, 74], [236, 75]], mouth: [218, 114],
  gaze: (t) => { const [x, y] = seen(t) ? heart(t) : [430, 100], d = Math.hypot(x - 224, y - 92); return [3 * (x - 224) / d, 3.2 * (y - 92) / d] },
  lift: (t) => 5 * air(t) + 2 * glad(t), lids: (t) => 1 - blink(.5, 2.6, 5.5, 8.1)(t), smile: (t) => 4 + 9 * got(t) * (1 - air(t)) + 9 * glad(t), talk: (t) => -52 + 46 * Math.min(1, air(t)) + 20 * hump(t, comes.end, comes.end + .15, comes.end + .7, comes.end + 1),
})
part('gran head', { joint: [472, 130], at: (t) => [0, -.9 * breath(t, .4)], turn: (t) => -3.5 * late(offers, .08)(t) - 3 * hump(t, 6.4, 6.8, back.end, back.end + .4) + 4.5 * late(glad, .06)(t) + .8 * wave(t, 1), over: blush(1) })
face(part, {
  of: 'gran ', head: 'gran head', eyes: [[422, 93], [451, 89]], brows: [[418, 73], [450, 67]], mouth: [446, 112], gaze: (t) => { const [x, y] = seen(t) ? heart(t) : TEA, d = Math.hypot(x - 436, y - 90); return [2.6 * (x - 436) / d, 2.4 * (y - 90) / d] },
  lift: (t) => 3.5 * air(t) + 2.5 * glad(t), lids: (t) => (1 - .75 * hump(t, back.end + .1, back.end + .3, 7.9, 8.3)) * (1 - blink(.8, 3.2, 5.6)(t)), smile: (t) => 8 + 8 * got(t) + 12 * glad(t),
})
const held = (t) => [-3 * offers(t), -4 * offers(t) + 3 * plop(t) - .6 * breath(t, .4)]
scene.part('cup', { joint: [436, 230], at: held })
part('gran mug', { parent: 'cup', joint: [436, 230] })
part('gran left hand', { parent: 'cup', joint: [402, 245] })
part('gran right hand', { parent: 'cup', joint: [470, 245] })
/* Drops, where it goes in. */
;[[-16, 30], [-5, 42], [8, 38], [18, 26]].forEach(([dx, high], k) => { const s = (t) => (t - back.end - .02) / .5; scene.part(`drop ${k}`, { at: (t) => { const x = Math.min(1, Math.max(0, s(t))); return [432 + dx * (.35 + x), 203 - high * 4 * x * (1 - x)] }, alpha: (t) => s(t) > 0 && s(t) < 1 ? 100 : 0, shapes: [fill('#9a5a2c', oval(0, 0, 2.6, 3))] }) })
export default scene
