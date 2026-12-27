/* The three people who are there for you. They wave the whole time, a hand never hangs in the air for nothing; one after another they come up and wave with all their heart. */
import { ease, hump } from './rig.mjs'
import { face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 7, { late, blink } = looped(LOOP)
const { scene, part, blush } = painting('people', 'Three people who wave', LOOP, [6, 14, 6, 2])
/* Who waves most when, how many times in a loop, and which way the hand leans. */
const who = {
  mum: { from: .4, times: 13, swing: 15, side: 1, foot: [105, 330], wrist: [46, 200], neck: [137, 160], shoulders: ['mum'], tilt: -4 },
  grandad: { from: 2.2, times: 11, swing: 11, side: -1, foot: [310, 330], wrist: [252, 176], neck: [338, 145], tilt: 5 },
  gran: { from: 4, times: 12, swing: 15, side: -1, foot: [515, 330], wrist: [610, 206], neck: [525, 158], tilt: 5 },
}
const busy = (w) => (t) => hump(t, w.from, w.from + .35, w.from + 1.9, w.from + 2.4)
const wave = (w) => (t) => (.42 + .58 * busy(w)(t)) * Math.sin((t - w.from) * 2 * Math.PI * w.times / LOOP) * w.swing
const rise = (w) => (t) => { const s = t - w.from; return s < 0 || s > 2.6 ? 0 : hump(t, w.from, w.from + .22, w.from + 1.9, w.from + 2.5) + .5 * spring(t, w.from + .16, { quick: 12, fade: 5 }) }
const breath = (t, k) => .5 - .5 * Math.cos((t / LOOP * 2 + k) * 2 * Math.PI)

const body = (name, k) => {
  const w = who[name], up = rise(w)
  scene.part(`${name}, up`, { joint: w.foot, at: (t) => [0, -8 * up(t) - .9 * breath(t, k)], turn: (t) => .05 * wave(w)(t) })
  part(name, { parent: `${name}, up`, joint: w.foot })
}
const head = (name, spots, eyes, brows, mouth) => {
  const w = who[name], up = rise(w), glad = busy(w)
  part(`${name} head`, { parent: `${name}, up`, joint: w.neck, at: (t) => [0, -1.5 * late(up, .06)(t)], turn: (t) => w.tilt * late(glad, .06)(t) - .13 * late(wave(w), .08)(t), over: blush(...spots) })
  if (name === 'mum') {
    part('curl', { parent: 'mum head', joint: [188, 92], turn: (t) => .5 * late(wave(w), .13)(t) + 9 * late(up, .2)(t) - 9 * late(up, .1)(t) })
    part('earring', { parent: 'mum head', joint: [97, 134], turn: (t) => .7 * late(wave(w), .12)(t) })
  }
  /* The others look at the one who waves. */
  const others = Object.entries(who).filter(([n]) => n !== name)
  const look = (t) => others.reduce((sum, [, o]) => sum + Math.sign(o.neck[0] - w.neck[0]) * 3 * busy(o)(t), 0) * (1 - glad(t))
  face(part, {
    of: `${name} `, head: `${name} head`, eyes, brows, mouth, gaze: (t) => [look(t), -.4 * glad(t)],
    lift: (t) => 4.5 * glad(t), lids: (t) => (1 - .1 * glad(t)) * (1 - blink(w.from + .02, (w.from + 2.9) % LOOP)(t)), smile: (t) => 16 * late(glad, .05)(t),
  })
}
const hand = (name) => { const w = who[name]; part(`${name} hand`, { parent: `${name}, up`, joint: w.wrist, at: (t) => [0, -4 * busy(w)(t)], turn: (t) => w.side * 4 * busy(w)(t) + wave(w)(t) }) }
body('mum', 0); body('grandad', .3); body('gran', .6)
head('mum', [0, 1], [[128, 108], [164, 98]], [[116, 91], [160, 77]], [152, 132])
head('grandad', [], [[322, 82], [365, 89]], [[323, 58], [371, 68]], [338, 118])
head('gran', [2], [[482, 112], [513, 106]], [[474, 91], [512, 83]], [508, 134])
hand('mum'); hand('grandad'); hand('gran')
export default scene
