/* On the bus: the town goes by outside, she holds on, and something funny is on her phone. */
import { Scene, brush, curve, fade, fill, hump, oval } from './rig.mjs'
import { arm, cream, creamLow, hand, person } from './cast.mjs'
import { box, flat } from './props.mjs'

const LOOP = 8, scene = new Scene('On the way', 560, 652, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const ride = (t) => 1.6 * wave(t, 5) + 1 * wave(t, 8, .3), lean = (t) => 1.2 * wave(t, 2) + .5 * wave(t, 5, .2), funny = (t) => hump(t, 3, 3.4, 6, 6.8)
const blob = curve([[280, 4], [400, 24], [490, 90], [540, 190], [546, 330], [556, 430], [530, 540], [430, 620], [290, 650], [150, 630], [50, 560], [6, 440], [12, 300], [20, 170], [90, 70], [180, 18]])
const wall = '#cdd8b8', rail = '#7f9c86', railLow = '#64826d', seat = '#9db196'
const glass = [curve([[10, 134, 1], [40, 134], [60, 148], [64, 176], [58, 390], [44, 402], [4, 406, 1]]), curve([[158, 164], [172, 146], [230, 146], [440, 180], [464, 196], [468, 226], [464, 352], [448, 368], [320, 366], [170, 370], [156, 356]]), curve([[504, 206], [518, 198], [560, 206, 1], [560, 350, 1], [512, 350], [502, 338]])]

scene.part('bus', { shapes: [fill(wall, blob), fade('#e2e9d2', [280, 0], [280, 200], blob, false, .8), fill(seat, ...glass)] })
scene.part('daylight', { shapes: [fill('#fdf6e4', ...glass)] })
/* The town outside is drawn twice, so it can go by without an end. */
const tree = (x, y, r, c) => [fill('#b08a5a', brush([[x, y], [x, y + r * 1.8]], r * .22, [1, 1])), fill(c, oval(x, y, r, r * 1.15), oval(x - r * .6, y + r * .3, r * .7, r * .7), oval(x + r * .6, y + r * .3, r * .7, r * .7))]
const house = (x, y, w, h, c, roof) => [fill(c, flat([x, y], [x + w, y], [x + w, 420], [x, 420])), fill(roof, flat([x - 8, y], [x + w / 2, y - h], [x + w + 8, y])), fill('#fff3cf', box(x + w * .18, y + 22, x + w * .4, y + 48, 2), box(x + w * .6, y + 22, x + w * .82, y + 48, 2))]
const W = 640, town = (d) => [...house(20 + d, 286, 90, 40, '#f2c879', '#d97f45'), ...tree(150 + d, 312, 30, '#9ec56a'), ...house(204 + d, 262, 74, 46, '#e9a07d', '#a9553a'), ...tree(318 + d, 322, 24, '#7fae58'), ...house(360 + d, 300, 110, 38, '#cfe0a8', '#6f9a4c'), ...tree(510 + d, 306, 32, '#9ec56a'), ...house(560 + d, 276, 66, 42, '#f7dda0', '#d97f45')]
scene.part('town', { at: (t) => [-W * (t / LOOP * 2 % 1), 0], shapes: [fill('#dfe9c4', flat([-20, 372], [1900, 372], [1900, 420], [-20, 420])), ...town(0), ...town(W)], within: { shapes: [fill('#ffffff', ...glass)] } })
scene.part('inside', { shapes: [
  fill(seat, brush([[156, 206], [300, 214], [466, 236]], 9, [1, 1])),
  fill('#b9c8a6', brush([[70, 88], [200, 104], [560, 172]], 3.4, [.4, .4]), brush([[140, 30], [340, 78], [540, 112]], 3.4, [.4, .4]), brush([[88, 96], [86, 300], [92, 500]], 3, [.4, .4])),
  fill(seat, curve([[452, 370], [520, 360], [560, 372, 1], [560, 640, 1], [470, 640, 1], [462, 440]])), fade('#b7c7ac', [500, 360], [500, 440], curve([[452, 370], [520, 360], [560, 372, 1], [560, 470, 1], [462, 470, 1]]), false, .8), fill(rail, brush([[482, 372], [496, 354], [540, 352], [562, 356]], 7, [1, 1])),
  fill('#8ea589', curve([[384, 520], [450, 510], [500, 530], [500, 660, 1], [370, 660, 1]])), fill(seat, curve([[0, 470, 1], [130, 500, 1], [150, 660, 1], [0, 660, 1]])),
], within: { shapes: [fill('#ffffff', blob)] } })
scene.part('rails', { shapes: [fill(rail, box(420, 44, 436, 640, 7)), fill('#9db8a3', box(423, 46, 428, 600, 2)), fill(railLow, box(417, 84, 440, 110, 6), brush([[438, 94], [480, 104], [520, 116]], 13, [1, 1]))], within: { shapes: [fill('#ffffff', blob)] } })

/* She */
scene.part('body', { joint: [270, 640], at: (t) => [0, ride(t)], turn: lean })
scene.part('trousers', { parent: 'body', shapes: [fill('#173f35', curve([[172, 500, 1], [360, 500, 1], [366, 640, 1], [282, 650, 1], [276, 622, 1], [270, 650, 1], [168, 640, 1], [164, 580]])), fill('#0d2b24', brush([[310, 552], [286, 570], [278, 600], [276, 626]], 4, [.2, .3]), brush([[250, 474], [288, 478], [326, 474]], 3.4, [.6, .6]))] })
const m = person(scene, 'mum', { at: [280, 258], high: 122, to: 548, parent: 'body', loop: LOOP, act: {
  turn: (t) => -.9 * lean(t) + 4 - 3 * funny(t) + .8 * wave(t, 5), look: (t) => [4 + 1.5 * Math.sin(t * 5) * (1 - funny(t)), 5], brow: (t) => 5 * funny(t), smile: (t) => .75 + .5 * funny(t), talk: (t) => .75 * hump(t, 3.5, 3.7, 4.6, 5), blinks: [1, 2.8, 5.4, 7.2] } })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [186, 332], elbow: [142, 424], wrist: [116, 350], go: (t) => { const [a, b] = [lean(t) * Math.PI / 180 * 290, ride(t)]; return [-a, -b] }, width: [74, 68, 42], colour: cream, low: creamLow })
near.upper()
near.lower()
m.dressed()
scene.part('pole', { shapes: [fill(rail, box(105, 4, 126, 640, 9)), fill('#9db8a3', box(109, 8, 115, 630, 3))] })
hand(scene, 'near hand', 'grip', { at: [104, 330], long: 58, angle: -46 })
const go = (t) => [1.6 * wave(t, 3), 2 * wave(t, 4, .2) - 3 * funny(t)]
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [352, 328], elbow: [374, 432], wrist: [410, 372], go, width: [66, 62, 42], colour: cream, low: creamLow, fold: 1 })
far.upper()
far.lower()
scene.part('phone', { parent: 'body', joint: [410, 360], at: go, turn: (t) => 1.5 * wave(t, 3, .1), shapes: [fill('#0f2a18', curve([[366, 360, 1], [394, 290], [404, 278], [442, 277], [450, 284], [446, 298], [418, 362], [406, 371], [368, 371]])), fill('#1f4d2d', curve([[394, 290], [404, 278], [442, 277], [450, 284], [440, 284], [406, 285]])), fill('#46714f', oval(411, 293, 4, 4))] })
hand(scene, 'far hand', 'grip', { parent: 'phone', at: [434, 372], long: 58, flip: true, angle: 30 })
export default scene
