/* An invitation with a key in it: he pulls it out with a small tug, it shines, and he lets it slide back in. */
import { brush, curve, ease, fill, hump } from './rig.mjs'
import { face, looped, painting, spring, steps } from './painting.mjs'

const LOOP = 7, OUT = 1.55, { late, wave, blink } = looped(LOOP)
const { scene, part, blush } = painting('invite', 'A key in an envelope', LOOP, [4, 6, 30, 4])
/* First a tug that is not enough, then it comes. */
const pull = steps([.5, 0], [.75, .16], [.95, .1], [1.1, .06], [OUT, 1.1], [1.75, 1], [4.7, 1], [5.6, 0]), tug = (t) => hump(t, .5, .72, .8, 1)
const key = (t) => [27 * pull(t), -31 * pull(t)], show = steps([OUT, 0], [2, 1], [4.4, 1], [5.2, 0])
const glad = steps([OUT, 0], [OUT + .3, 1], [4.8, 1], [5.6, 0]), breath = (t) => .5 - .5 * Math.cos(t * 2 * Math.PI / 3.5)

part('body', { joint: [150, 590], size: (t) => [100, 100 + .5 * breath(t)] })
scene.part('hold', { joint: [235, 480], turn: (t) => -2.6 * show(t) + 1.2 * tug(t), at: (t) => [1.5 * show(t), -4 * show(t)] })
part('far sleeve', { parent: 'hold', joint: [300, 490] })
/* His other wrist, behind the envelope. */
scene.part('wrist', { parent: 'hold', joint: [470, 350], at: (t) => key(t).map((n) => n * .9), shapes: [fill('#c4602c', curve([[458, 306, 1], [489, 322, 1], [480, 366], [446, 440, 1], [396, 440, 1], [440, 372]]))] })
part('back', { parent: 'hold', joint: [380, 400], over: [fill('#faeccc', curve([[309, 318, 1], [402, 259], [412, 258], [431, 276], [456, 313], [479, 355, 1]])), fill('#edd7aa', curve([[303, 322, 1], [476, 357, 1], [396, 402, 1], [383, 394], [372, 392], [359, 396, 1]]))] })
scene.part('pulled', { parent: 'hold', joint: [420, 310], at: key, turn: (t) => 5 * pull(t) + 2.2 * spring(t, OUT, { quick: 18, fade: 4 }) })
part('key', { parent: 'pulled', joint: [420, 310] })
part('front', { parent: 'hold', joint: [380, 400] })
part('key hand', { parent: 'pulled', joint: [420, 310] })
/* It shines. */
;[[-70, 26], [-35, 32], [0, 34], [35, 30]].forEach(([deg, long], k) => {
  const a = (deg - 22) * Math.PI / 180, s = (t) => Math.min(1, Math.max(0, (t - OUT - .1 - k * .03) / .55)), far = (t) => 1 - (1 - s(t)) ** 3
  scene.part(`shine ${k}`, { joint: [434, 248], turn: () => deg - 22, at: (t) => [Math.sin(a) * (46 + long * far(t)), -Math.cos(a) * (46 + long * far(t)) + 34], size: (t) => [100, 100 * Math.max(.02, Math.sin(Math.PI * (.1 + .9 * s(t))))], alpha: (t) => s(t) > 0 && s(t) < 1 ? 100 : 0, shapes: [fill('#f5b32b', brush([[434, 257], [434, 239]], 5, [.75, .75]))] })
})
part('sleeve', { joint: [70, 530], turn: (t) => -1.6 * show(t) + .7 * tug(t) })
part('hand', { parent: 'hold', joint: [235, 480] })

part('head', { joint: [180, 262], at: (t) => [0, -.8 * breath(t)], turn: (t) => 3 * tug(t) + 2.5 * late(pull, .08)(t) * (1 - glad(t)) - 4 * late(glad, .06)(t) + .8 * wave(t, 1), over: blush(0, 1) })
face(part, {
  eyes: [[208, 173], [267, 181]], brows: [[208, 137], [276, 146]], mouth: [224, 226], gaze: (t) => [3 + 1.5 * late(pull, 0)(t), 3 - 4.5 * pull(t)],
  lift: (t) => 9 * glad(t) - 2.5 * tug(t), lids: (t) => (1 + .08 * glad(t)) * (1 - blink(.3, 2.9, 4.95, 6.2)(t)), smile: (t) => 22 * glad(t) - 12 * tug(t),
})
export default scene
