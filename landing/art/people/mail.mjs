/* She flicks a letter into the letterbox. The lid claps shut, the flag goes up; and there is post for her as well. */
import { brush, curve, ease, fill, hump, oval } from './rig.mjs'
import { rounded } from './draw.mjs'
import { around, face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 9, GO = 1.25, IN = 1.62, CLAP = 2.1, OPEN = 5.4, OUT = 5.75, CATCH = 6.2, { late, blink } = looped(LOOP)
const { scene, part, blush } = painting('mail', 'A letter for the family', LOOP, [4, 6, 6, 0])
/* The hand: back, forward, and it lets go. Later it catches. */
const flick = steps([.5, 0], [1, -1], [GO, .9], [1.75, .35], [2.6, .1], [5.3, .1], [5.7, .45], [CATCH, .5])
const push = (t) => t < CATCH ? flick(t) : t < 6.6 ? .5 - .9 * Math.sin((t - CATCH) / .4 * Math.PI / 2) : steps([6.6, -.4], [7.4, .06], [7.9, 0])(t)
const hand = (t) => [22 * push(t), -7 * Math.max(0, push(t)) + 5 * Math.max(0, -push(t))]
/* She takes the new letter to herself and reads who wrote: the arm folds at the elbow. */
const own = steps([6.5, 0], [7.1, 1.06], [7.3, 1], [8.1, 1], [8.75, 0]), fold = -19, elbow = [440, 505]
const folded = (t) => { const [x, y] = around(elbow, [548, 312], fold * own(t)); return [x - 16 * own(t), y - 4 * own(t)] }
/* The letter flies on where the hand stops. */
const gone = (t) => t < GO ? 0 : t < IN ? (t - GO) / (IN - GO) : t < OUT ? 1 : t < CATCH ? 1 - ((t - OUT) / (CATCH - OUT)) ** 1.6 : 0
const shut = (t) => t < CLAP - .3 ? 0 : t < CLAP ? ((t - CLAP + .3) / .3) ** 1.8 : t < OPEN ? 1 - .1 * Math.abs(spring(t, CLAP, { quick: 14, fade: 7 })) : Math.max(0, 1 - ((t - OPEN) / .26) ** 1.6)
const bounce = (t) => spring(t, CLAP, { quick: 20, fade: 7 }) + .6 * spring(t, OPEN + .26, { quick: 20, fade: 7 })
const flag = (t) => t < CLAP + .12 ? 0 : t < 4.9 ? 1 - Math.exp(-6 * (t - CLAP - .12)) * Math.cos(13 * (t - CLAP - .12)) : 1 - ease((t - 4.9) / .4)
const glad = steps([CLAP, 0], [CLAP + .35, 1], [4.6, 1], [5.2, .1], [CATCH, .1], [CATCH + .3, 1], [8, 1], [9, 0]), oh = (t) => hump(t, OPEN + .05, OPEN + .18, CATCH, CATCH + .4)
const breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3)

/* The round opening of the box, g smaller on every side. */
const arch = (g) => curve([[571 + g, 364 - g, 1], [571 + g, 236], [588 + g * .8, 184 + g * .7], [633, 153 + g], [679 - g * .8, 184 + g * .7], [697 - g, 238], [696 - g, 374 - g, 1]])
scene.part('post', { joint: [705, 600], turn: (t) => .9 * bounce(t) })
part('box', { parent: 'post', joint: [705, 600], over: [fill('#b1cf43', arch(-1)), fill('#16361f', arch(9)), fill('#24502a', curve([[580, 355, 1], [580, 240], [596, 190], [632, 164], [648, 162, 1], [630, 180], [626, 210], [626, 322, 1]])), fill('#2f5f2f', curve([[580, 355, 1], [626, 322, 1], [688, 326, 1], [688, 364, 1]]))] })
/* Open the lid hangs down; closed it is the round door of the box. */
const hinge = [633, 368]
part('lid', { parent: 'post', joint: hinge, size: (t) => [100, Math.max(.01, 100 * (1 - 2 * shut(t)))], alpha: (t) => shut(t) < .5 ? 100 : 0 })
part('knob', { parent: 'post', joint: hinge, at: (t) => [30 * shut(t), 0], size: (t) => [100, Math.max(.01, 100 * (1 - 2 * shut(t)))], alpha: (t) => shut(t) < .5 ? 100 : 0 })

scene.part('lean', { joint: [190, 620], turn: (t) => .9 * push(t) })
scene.part('reach', { parent: 'lean', joint: elbow, at: (t) => { const [x, y] = hand(t); return [x - 16 * own(t), y - 4 * own(t)] }, turn: (t) => 2.2 * push(t) + fold * own(t) })
scene.part('hand', { parent: 'reach', joint: [490, 385], turn: (t) => 9 * late(push, .03)(t) - 7 * gone(t), shapes: [
  fill('#cc6731', curve([[462, 356], [474, 326], [486, 300], [502, 280], [522, 270], [541, 275], [549, 288], [556, 299], [557, 313], [560, 325], [554, 338], [548, 351], [534, 362], [519, 380], [506, 402], [484, 392]])),
  ...[[[551, 294], [535, 291], [519, 297]], [[558, 319], [540, 315], [522, 321]], [[552, 341], [538, 338], [524, 343]]].map((l) => fill('#743617', brush(l, 3.4, [.8, .2]))),
] })
/* Held it goes with the hand; let go it turns and gets smaller on its way into the dark. */
part('letter', {
  joint: [593, 270], at: (t) => { const g = gone(t), [x, y] = hand(t), [p, q] = folded(t); return [p + x * 1.25 * (1 - g) + 54 * g, q + y * 1.6 * (1 - g) + 14 * g - 46 * g * (1 - g) + 9 * push(t) * (1 - g) * -1] },
  turn: (t) => 6 * push(t) * (1 - gone(t)) + 14 * gone(t) + fold * own(t), size: (t) => { const k = 100 - 43 * gone(t); return [k, k] }, alpha: (t) => shut(t) > .98 ? 0 : 100,
})
scene.part('door', { parent: 'post', joint: hinge, size: (t) => [100, Math.max(.01, 100 * (2 * shut(t) - 1))], alpha: (t) => shut(t) < .5 ? 0 : 100, shapes: [fill('#86a735', arch(-1)), fill('#b1cf43', arch(3)), fill('#9dbc3a', arch(15)), fill('#aeca45', arch(18)), fill('#16361f', rounded([[622, 192], [645, 192], [643, 212], [624, 212]], 6)), fill('#2c5c30', oval(633.5, 199, 6, 4))] })
part('side', { parent: 'post', joint: [705, 600], over: [fill('#afcc42', rounded([[716, 226], [806, 226], [806, 284], [716, 284]], 12))] })
part('flag', { parent: 'post', joint: [731, 249], turn: (t) => -88 * flag(t) })

part('body', { parent: 'lean', joint: [190, 620], size: (t) => [100, 100 + .5 * breath(t)], over: [
  // What her near arm covered in the painting.
  fill('#b0ce43', curve([[112, 440, 1], [240, 440, 1], [231, 566, 1], [56, 566, 1], [70, 500]]), curve([[305, 440, 1], [362, 440, 1], [368, 566, 1], [305, 566, 1]])),
  fill('#f8eaca', curve([[233, 440, 1], [312, 440, 1], [309, 566, 1], [229, 566, 1]])),
] })
part('arm', { parent: 'reach', joint: [440, 505] })
part('thumb', { parent: 'reach', joint: [505, 345], turn: (t) => 9 * late(push, .03)(t) - 26 * gone(t) })
/* Her other hand comes up when the flag does, and again for the letter. */
const up = steps([CLAP + .1, 0], [CLAP + .5, 1.1], [CLAP + .75, 1], [4.3, 1], [4.9, 0], [6.7, 0], [7.2, .8], [8.1, .8], [8.8, 0])
part('near arm', { parent: 'lean', joint: [60, 530], turn: (t) => -13 * up(t) })
part('near hand', { parent: 'near arm', joint: [200, 530], turn: (t) => -16 * late(up, .08)(t) + 5 * up(t) * Math.sin(t * 2 * Math.PI * 1.6) })
part('head', { parent: 'lean', joint: [225, 240], at: (t) => [0, -.7 * breath(t) - 3 * oh(t)], turn: (t) => 2.2 * late(push, .06)(t) - 4.5 * late(glad, .1)(t) + 3 * oh(t) + 5 * own(t), over: blush(0, 1) })
part('earring', { parent: 'head', joint: [172, 176], turn: (t) => -9 * late(push, .18)(t) + 9 * late(glad, .22)(t) })
face(part, {
  eyes: [[260, 152], [319, 155]], brows: [[258, 109], [326, 114]], mouth: [277, 204], gaze: (t) => [2 - 1.5 * own(t) + 2.4 * hump(t, .9, 1.1, 4.8, 5) + 2 * oh(t), 1.2 + .8 * oh(t)],
  lift: (t) => 6 * glad(t) + 9 * oh(t), lids: (t) => (1 + .15 * oh(t)) * (1 - blink(.4, 2.9, 4.95, 7)(t)), smile: (t) => 14 * glad(t) - 24 * oh(t),
})
export default scene
