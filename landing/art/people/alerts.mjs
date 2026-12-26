/* Two rooms, one message. She sends it, it flies over the wall, the phone on the other side buzzes, and an answer comes back. */
import { curve, ease, fill, hump, oval } from './rig.mjs'
import { rounded } from './draw.mjs'
import { face, looped, painting, steps } from './painting.mjs'

const LOOP = 10, SENT = 1.7, THERE = 2.75, REPLY = 5.9, BACK = 6.95, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('alerts', 'She sends a message, and it arrives', LOOP, [4, 4, 4, 0])
const taps = (from, to, every) => (t, hand = 0) => { if (t < from || t > to) return 0; const s = (t - from) / every, k = Math.floor(s); return k % 2 === hand ? Math.sin(Math.min(1, (s - k) / .8) * Math.PI) : 0 }
const types = taps(.2, 1.65, .16), answers = taps(4.3, 5.8, .24)
const buzzAt = (when) => (t) => hump(t, when, when + .04, when + .4, when + .46) * Math.sin(t * 2 * Math.PI * 14), here = buzzAt(BACK), over = buzzAt(THERE)
const send = (when) => (t) => hump(t, when - .16, when - .02, when + .06, when + .4)
const mums = steps([THERE + .1, 0], [THERE + .5, 1], [5.9, 1], [6.6, 0]), glad = steps([THERE + .5, 0], [THERE + .9, 1], [7, 1], [8, 0]), happy = steps([BACK + .1, 0], [BACK + .5, 1], [9, 1], [9.8, 0])
const breath = (t, k) => .5 - .5 * Math.cos((t / LOOP * 3 + k) * 2 * Math.PI)

part('room', { over: [fill('#dc974a', curve([[745, 401, 1], [884, 361, 1], [872, 380, 1], [816, 408, 1], [810, 414, 1], [700, 418, 1]]))] })
part('gran', { joint: [270, 470], size: (t) => [100, 100 + .5 * breath(t, 0)] })
part('gran sleeve', { joint: [130, 400], turn: (t) => -.8 * send(SENT)(t) })
part('gran far sleeve', { joint: [380, 420] })
const phone = (t) => [1.8 * here(t), -7 * send(SENT)(t) - 3 * happy(t)]
scene.part('gran holds', { joint: [310, 360], at: phone, turn: (t) => -2 * send(SENT)(t) + .6 * here(t) })
part('gran phone', { parent: 'gran holds', joint: [325, 330] })
part('gran hand', { parent: 'gran holds', joint: [245, 370], turn: (t) => 2.6 * types(t, 0) })
part('gran far hand', { parent: 'gran holds', joint: [357, 385], turn: (t) => -3 * types(t, 1) })
part('gran head', { joint: [230, 230], at: (t) => [0, -.7 * breath(t, 0)], turn: (t) => -4 * late(send(SENT), .1)(t) + 3 * hump(t, SENT + .2, SENT + .6, 2.6, 3.4) - 3.4 * late(happy, .08)(t), over: blush(0, 1) })
part('gran earring', { parent: 'gran head', joint: [190, 183], turn: (t) => 9 * late(happy, .08)(t) - 9 * late(happy, .28)(t) })
face(part, {
  of: 'gran ', head: 'gran head', eyes: [[248, 174], [287, 180]], brows: [[247, 146], [294, 154]], mouth: [257, 208], gaze: (t) => [1.2 + 2.4 * hump(t, SENT, SENT + .15, 2.5, 2.8), 2.2 - 3.6 * hump(t, SENT, SENT + .15, 2.5, 2.8)],
  lift: (t) => 3.5 * send(SENT)(t) + 5 * happy(t), lids: (t) => 1 - blink(2.7, 5, BACK + .5, 9.2)(t), smile: (t) => 18 * happy(t),
})

/* The messages: small bubbles that jump out of one phone and are caught by the other. They fly behind Mum's head, never over her face. */
const fly = (name, from, to, start, end, colours, lines) => {
  const s = (t) => Math.min(1, Math.max(0, (t - start) / (end - start))), way = (t) => { const x = s(t); return x < .5 ? 2 * x * x * .9 + .1 * x : 1 - (2 * (1 - x) * (1 - x) * .9 + .1 * (1 - x)) }
  const grow = (t) => Math.min(1, s(t) / .22) * Math.min(1, (1 - s(t)) / .14), dir = Math.sign(to[0] - from[0])
  scene.part(name, { joint: [0, 0], at: (t) => { const w = way(t); return [from[0] + (to[0] - from[0]) * w, from[1] + (to[1] - from[1]) * w - 4 * 150 * w * (1 - w)] }, turn: (t) => dir * (-10 + 22 * way(t)), size: (t) => { const g = 100 * ease(grow(t)); return [g, g] }, alpha: (t) => s(t) > 0 && s(t) < 1 ? 100 : 0, shapes: [
    fill(colours[0], rounded([[-38, -26], [38, -26], [38, 20], [-38, 20]], 9)), fill(colours[0], curve([[-dir * 27, 12, 1], [-dir * 5, 12, 1], [-dir * 5, 20, 1], [-dir * 25, 35, 1]])),
    ...lines.map(([w, y]) => fill(colours[1], rounded([[-25, y - 3], [-25 + w, y - 3], [-25 + w, y + 3], [-25, y + 3]], 3))),
  ] })
}
fly('message', [334, 262], [846, 312], SENT, THERE, ['#f0704c', '#ffe9d6'], [[50, -13], [50, -2], [28, 9]])
fly('answer', [846, 300], [340, 256], REPLY, BACK, ['#b4d44a', '#1f4a2a'], [[50, -8], [30, 4]])

part('mum', { joint: [650, 470], size: (t) => [100, 100 + .5 * breath(t, .5)] })
const lifted = (t) => [1.8 * over(t) - 3 * mums(t), -9 * mums(t) - 6 * send(REPLY)(t)]
scene.part('mum holds', { joint: [840, 380], at: lifted, turn: (t) => .7 * over(t) - 3 * mums(t) })
part('mum phone', { parent: 'mum holds', joint: [840, 350] })
part('mum far hand', { parent: 'mum holds', joint: [850, 380] })
part('mum sleeve', { joint: [645, 410], turn: (t) => -1.6 * mums(t) - 1.2 * answers(t, 0) })
part('mum hand', { joint: [745, 382], at: (t) => [-1.6 * mums(t), -4.5 * mums(t)], turn: (t) => -2 * mums(t) - 5 * (answers(t, 0) + answers(t, 1)) })
part('mum head', { joint: [708, 222], at: (t) => [0, -.7 * breath(t, .5)], turn: (t) => 4 * late(mums, .08)(t) - 4.4 * late(glad, .1)(t) + .8 * wave(t, 1), over: blush(2, 3) })
part('curl', { parent: 'mum head', joint: [793, 160], turn: (t) => -6 * late(mums, .26)(t) + 6 * late(mums, .1)(t) })
part('mum earring', { parent: 'mum head', joint: [681, 177], turn: (t) => -9 * late(mums, .28)(t) + 9 * late(mums, .1)(t) })
face(part, {
  of: 'mum ', head: 'mum head', eyes: [[733, 171], [770, 177]], brows: [[734, 149], [776, 157]], mouth: [741, 206], gaze: (t) => [1 + 1.4 * mums(t), 1.4 + 1.6 * mums(t)],
  lift: (t) => 6 * hump(t, THERE, THERE + .15, 3.6, 4.2) + 2.5 * glad(t), lids: (t) => 1 - blink(1.2, THERE + .6, 5.75, 8.4)(t), smile: (t) => 22 * glad(t),
})

export default scene
