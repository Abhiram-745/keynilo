/* The grandmother holds on to her bag. Her phone lights up again, she looks, and pulls the bag a little closer. */
import { Scene, brush, curve, fade, fill, hump, oval } from './rig.mjs'
import { arm, dark, green, hand, mug, olive, person, steam, sun, wool } from './cast.mjs'
import { flat, leg, lying, table, woodDark, woodLow } from './props.mjs'

const LOOP = 9, scene = new Scene('Hold on to it', 620, 593, LOOP), low = '#386a16'
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const AGAIN = 1.2, rings = (t) => hump(t, AGAIN, AGAIN + .15, AGAIN + 2.2, AGAIN + 2.7), looks = (t) => hump(t, 1.4, 1.9, 3.6, 4.2), hugs = (t) => hump(t, 2.5, 3, 6.6, 7.6), no = (t) => hump(t, 4.3, 4.6, 5.7, 6.1)

scene.part('chair', { shapes: [leg(588, 390, 566, 560, 20, 20, woodLow), fill(woodDark, curve([[560, 250], [600, 256], [616, 272], [614, 320], [604, 398], [594, 408], [560, 404, 1]])), fill(woodLow, curve([[556, 250], [588, 254], [600, 268], [598, 320], [588, 398], [578, 406], [552, 404, 1]])), leg(570, 545, 578, 600, 20, 16), fill(woodLow, curve([[430, 545, 1], [576, 540], [582, 560], [560, 580], [430, 590, 1]]))] })
scene.part('body', { joint: [420, 520], at: (t) => [2 * hugs(t), 1.6 * wave(t, 3)] })
const g = person(scene, 'gran', { at: [396, 215], high: 172, left: true, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1.3 * wave(t, 2) - 5 * looks(t) + 3 * hugs(t) + 4.5 * no(t) * Math.sin(t * 9), look: (t) => [-4 * looks(t) + 1, 3 + 5 * looks(t)], brow: (t) => 3 + 4 * looks(t), worry: () => 13, smile: (t) => -.62 + .15 * no(t), blinks: [.7, 3.9, 4.4, 7.4] } })
const hold = (t) => [-3 * hugs(t) * -1, -5 * hugs(t) + 1.5 * wave(t, 3, .2)]
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [290, 292], elbow: [232, 402], wrist: [288, 342], go: hold, width: [84, 78, 52], colour: wool, low, light: [sun, [214, 330], [234, 334]] })
g.dressed()
scene.part('legs', { shapes: [fill(dark, curve([[204, 600, 1], [214, 556], [250, 520], [320, 488], [400, 484], [470, 500], [520, 560], [540, 600, 1]])), fill(green, curve([[318, 600, 1], [324, 560], [342, 524], [380, 506], [430, 504], [480, 524], [540, 560], [562, 600, 1]])), fade(olive, [360, 500], [384, 536], curve([[324, 560], [342, 524], [380, 506], [430, 504], [470, 516], [400, 524], [350, 566]]), false, .6)] })
far.upper()
far.lower()
/* The bag */
const bag = { parent: 'body', joint: [350, 400], at: hold, turn: (t) => 1.2 * wave(t, 2, .3) - 2 * hugs(t) }
scene.part('bag', { ...bag, shapes: [
  fill(green, brush([[412, 348], [410, 312], [396, 282], [372, 268], [350, 274], [336, 296], [332, 330]], 13, [1, 1])),
  fill(dark, curve([[296, 366], [312, 346], [360, 336], [430, 340], [446, 352], [456, 400], [462, 450], [452, 474], [380, 480], [290, 462], [270, 444], [278, 404]])), fade('#2f5d33', [290, 380], [340, 420], curve([[296, 366], [312, 346], [360, 336], [400, 338], [340, 400], [300, 450], [272, 440], [278, 404]]), false, .8),
  fill('#f0694c', curve([[306, 352], [330, 334], [380, 334], [436, 340], [440, 350], [428, 374], [400, 386], [352, 388], [318, 374]])), fade('#ff9474', [340, 332], [352, 372], curve([[306, 352], [330, 334], [380, 334], [436, 340], [420, 356], [360, 354]]), false, .7), fill('#f9ab1a', curve([[345, 374], [361, 375], [362, 392], [352, 397], [343, 391]])),
  fill('#24502b', brush([[402, 358], [411, 332], [406, 304], [388, 278]], 11, [1, .8])),
] })
hand(scene, 'far hand', 'grip', { parent: 'far arm, lower', at: [284, 342], long: 78, angle: -22, turn: (t) => -.6 * far.fore(t) - 3 * hugs(t) })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [518, 296], elbow: [522, 438], wrist: [392, 436], go: hold, width: [92, 88, 56], colour: wool, low, fold: 1 })
near.upper()
near.lower()
scene.part('folds', { parent: 'near arm, lower', shapes: [fill(low, brush([[404, 410], [450, 402], [490, 390], [520, 408]], 4.6, [.3, .1]), brush([[476, 398], [488, 386], [504, 384]], 4, [.1, .1]))] })
hand(scene, 'near hand', 'grip', { parent: 'near arm, lower', at: [388, 437], long: 100, flip: true, angle: -6, turn: (t) => 3 * hugs(t) })
/* The table with her phone */
scene.part('table', { shapes: [leg(48, 520, 36, 600, 26, 22), leg(180, 540, 180, 600, 24, 22), leg(306, 520, 318, 600, 28, 24, woodLow), ...table(176, 466, 174, 44, 24), fill('#a9632a', oval(112, 464, 40, 9), oval(196, 490, 70, 13))] })
steam(scene, 'steam', { at: [112, 384], k: 1.1, loop: LOOP, colour: '#e9d9b8' })
scene.part('cup', { shapes: mug(112, 398, 66, 68, -1, '#fbe9c4', '#ddbf85') })
scene.part('phone', { joint: [198, 474], at: (t) => { const s = t - AGAIN; return [s > 0 && s < .7 ? 2.6 * Math.sin(s * 85) * (1 - s) : 0, 0] }, shapes: [...lying([[132, 480], [212, 448], [264, 464], [190, 498]], { thick: 9, light: '#26402d' })] })
scene.part('phone, lit', { parent: 'phone', alpha: (t) => 100 * rings(t), shapes: [fill('#fff6e2', flat([146, 480], [212, 454], [250, 465], [188, 491])), fill('#f0694c', flat([164, 480], [204, 464], [226, 470], [188, 486])), fill('#ffffff', brush([[178, 479], [194, 473], [208, 469]], 3.4, [.9, .9]))] })
export default scene
