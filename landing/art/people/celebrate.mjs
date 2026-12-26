/* A high five with everything that belongs to it: back, a swing, a clap that both of them feel, and a laugh. */
import { brush, curve, ease, fill, hump } from './rig.mjs'
import { face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 5, CLAP = 1.75, { late, blink } = looped(LOOP)
const { scene, part, blush } = painting('celebrate', 'High five', LOOP, [30, 26, 8, 2])
/* How far the hands are apart. They speed up until they meet. */
const apart = (t) => t < CLAP - .24 ? steps([.35, 0], [1.15, 1], [CLAP - .24, 1.08])(t) : t < CLAP ? 1.08 * (1 - ((t - CLAP + .24) / .24) ** 2) : .16 * Math.max(0, spring(t, CLAP, { quick: 15, fade: 6 }))
const hit = (t) => spring(t, CLAP, { quick: 14, fade: 4.5 })
const glad = steps([CLAP, 0], [CLAP + .18, 1], [3.7, 1], [4.7, 0]), aim = (t) => hump(t, .5, 1.1, CLAP - .1, CLAP + .05)
const laugh = (t) => hump(t, CLAP + .4, CLAP + .7, 3.2, 3.8) * Math.abs(Math.sin((t - CLAP - .4) * 2 * Math.PI * 1.7))
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 2.5)

for (const [name, foot, s] of [['boy', [120, 500], 1], ['grandad', [500, 500], -1]]) scene.part(`${name}, up`, { joint: foot, turn: (t) => s * (-4.2 * late(apart, 0)(t) + 1.6 * hit(t)), at: (t) => [0, -10 * hump(t, CLAP - .2, CLAP - .02, CLAP + .05, CLAP + .4) - 3 * laugh(t) - .8 * breath(t)] })
part('boy', { parent: 'boy, up', joint: [120, 480], over: [fill('#0c2615', curve([[190, 312], [206, 284], [217, 320], [222, 350], [214, 371], [190, 376]]))] })
part('grandad', { parent: 'grandad, up', joint: [500, 480] })
scene.part('grandad swing', { parent: 'grandad, up', joint: [378, 345], at: (t) => [-4 * (1 - Math.min(1, 3 * apart(t))), 0], turn: (t) => 15 * apart(t) })
part('grandad hand', { parent: 'grandad swing', joint: [322, 210], turn: (t) => 11 * late(apart, .05)(t) - 4 * hit(t) })
part('grandad arm', { parent: 'grandad swing', joint: [378, 345] })
part('grandad head', { parent: 'grandad, up', joint: [480, 215], at: (t) => [0, 2.5 * late(laugh, .05)(t)], turn: (t) => 4 * late(apart, .06)(t) - 3 * late(hit, .06)(t) + 3.5 * glad(t), over: blush(2, 3) })
face(part, {
  of: 'grandad ', head: 'grandad head', eyes: [[412, 120], [464, 130]], brows: [[421, 86], [481, 98]], mouth: [434, 172],
  gaze: (t) => [-2 - 1.5 * aim(t), -1.5 * aim(t) + glad(t)], lift: (t) => 8 * glad(t) - 1.5 * aim(t), lids: (t) => (1 - .62 * laugh(t)) * (1 - blink(.3, 4.3)(t)), smile: (t) => 14 * glad(t) + 6 * laugh(t),
})
part('boy head', { parent: 'boy, up', joint: [130, 215], at: (t) => [0, 2.5 * late(laugh, .08)(t)], turn: (t) => -5 * late(apart, .06)(t) + 3.5 * late(hit, .06)(t) - 4 * glad(t), over: blush(0, 1) })
face(part, {
  of: 'boy ', head: 'boy head', eyes: [[148, 147], [192, 136]], brows: [[136, 116], [184, 104]], mouth: [175, 181],
  gaze: (t) => [2 + 1.5 * aim(t), -2 * aim(t) - .5 * glad(t)], lift: (t) => 8 * glad(t) - 1.5 * aim(t), lids: (t) => (1 - .7 * laugh(t)) * (1 - blink(.42, 4.45)(t)), smile: (t) => 12 * glad(t), talk: (t) => 45 * glad(t) + 35 * laugh(t),
})
part('boy arm', { parent: 'boy, up', joint: [165, 345], turn: (t) => -15 * apart(t) + 1.5 * hit(t) })

/* The clap: short strokes that fly out from where the hands meet. */
const RAYS = [[-62, 34], [-38, 44], [-13, 50], [13, 50], [38, 44], [62, 34]]
RAYS.forEach(([deg, long], k) => {
  const a = deg * Math.PI / 180, dir = [Math.sin(a), -Math.cos(a)], s = (t) => (t - CLAP + .015) / .5, far = (t) => 1 - (1 - Math.min(1, Math.max(0, s(t)))) ** 3
  scene.part(`clap ${k}`, {
    joint: [300, 78], turn: () => deg, at: (t) => dir.map((n) => n * (10 + long * far(t))), size: (t) => [100, 100 * Math.max(.02, Math.sin(Math.PI * Math.min(1, .12 + .88 * far(t))))],
    alpha: (t) => s(t) > 0 && s(t) < 1 ? 100 : 0, shapes: [fill(k % 2 ? '#f2654a' : '#f5b32b', brush([[300, 88], [300, 66]], 6.4, [.75, .75]))],
  })
})
export default scene
