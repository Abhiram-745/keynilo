/* Alone on the night train. The lights go by, and his eyes nearly fall shut. */
import { Scene, brush, curve, fade, fill, hump, oval } from './rig.mjs'
import { arm, hand, lime, person } from './cast.mjs'
import { flat, lying } from './props.mjs'

const LOOP = 10, scene = new Scene('On the night train', 601, 600, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const shake = (t) => 1 * wave(t, 6) + .6 * wave(t, 11, .3), sleepy = (t) => hump(t, 4.4, 6.4, 7.1, 7.4)
const room = curve([[160, 4], [300, 1], [450, 1], [560, 6], [596, 50], [600, 200], [600, 450], [590, 540], [540, 592], [400, 599], [180, 599], [60, 590], [24, 530], [6, 400], [2, 200], [14, 90], [60, 26]]), inRoom = { shapes: [fill('#ffffff', room)] }
const panes = [curve([[330, 62], [350, 54], [600, 18, 1], [600, 400, 1], [350, 352], [326, 340], [314, 300], [308, 120]]), curve([[0, 98, 1], [120, 80], [146, 84], [156, 104], [156, 156, 1], [0, 160, 1]])]
const seat = '#6f9470', seatLow = '#557a5c', pale = '#bcc898'

scene.part('carriage', { shapes: [
  fill('#f8e6c0', room), fade('#e4cf9f', [60, 20], [240, 140], room, false, .8), fill('#c9c396', brush([[20, 66], [214, 30], [380, 0]], 4, [1, 1]), brush([[172, 0], [198, 20], [214, 30], [215, 110]], 4, [1, 1])),
  fill('#b9bc8c', curve([[300, 60], [320, 42], [600, 0, 1], [600, 30, 1], [330, 76], [316, 120], [324, 360], [290, 300], [290, 100]]), curve([[0, 88, 1], [120, 72], [150, 76], [164, 100], [164, 160, 1], [0, 170, 1]])), fill('#13262e', ...panes),
  fill('#efdcb2', flat([290, 350], [600, 402], [600, 460], [290, 430])), fill('#d6c391', brush([[330, 366], [470, 390], [600, 416]], 4, [1, 1]), brush([[400, 418], [500, 436], [600, 452]], 4, [1, 1])), fill('#b3b585', flat([270, 440], [600, 452], [600, 600], [270, 600])), fill(seatLow, curve([[430, 500, 1], [600, 480, 1], [600, 590, 1], [480, 556], [446, 530]])),
], within: inRoom })
/* Lights outside, the near ones quicker than the far ones */
const W = 700, light = (x, y, l, c, w) => brush([[x, y], [x + l / 2, y], [x + l, y]], w, [.1, .3]), run = (name, n, c, w, list) => scene.part(name, { at: (t) => [-W * (t / LOOP * n % 1), 0], shapes: [fill(c, ...[0, W].flatMap((d) => list.map(([x, y, l]) => light(x + d, y + (x % 7), l, c, w))))], within: { shapes: [fill('#ffffff', ...panes)] } })
scene.part('hills', { at: (t) => [-W * (t / LOOP % 1), 0], shapes: [fill('#1d3a40', ...[0, W].map((d) => curve([[d - 10, 290], [d + 90, 236], [d + 190, 276], [d + 320, 224], [d + 450, 280], [d + 580, 240], [d + W + 10, 290], [d + W + 10, 420, 1], [d - 10, 420, 1]])))], within: { shapes: [fill('#ffffff', ...panes)] } })
scene.part('moon', { shapes: [fade('#ffe9b0', [520, 108], [566, 108], oval(520, 108, 46, 46), true, .45), fill('#ffefc4', oval(520, 108, 19, 19)), fill('#f3dc9f', oval(526, 103, 4, 4), oval(514, 114, 3, 3))] })
run('far lights', 2, '#e9b95c', 5, [[40, 286, 16], [120, 268, 12], [236, 290, 18], [300, 262, 12], [410, 284, 14], [500, 270, 16], [610, 288, 12]])
run('near lights', 6, '#ffd97a', 8, [[60, 330, 70], [330, 318, 80], [560, 336, 60]])
scene.part('glass', { shapes: [fill('#3d6168', brush([[322, 110], [324, 86], [344, 66]], 6, [.2, .2]), brush([[352, 344], [470, 366], [600, 390]], 5, [.2, 1]))], within: inRoom })
scene.part('seat', { at: (t) => [0, .4 * shake(t)], shapes: [
  fill(seatLow, curve([[0, 160, 1], [40, 150], [150, 152], [196, 170], [206, 240], [220, 420], [230, 600, 1], [0, 600, 1]])), fill(pale, curve([[20, 154], [60, 150], [160, 154], [190, 170], [200, 250], [214, 420], [220, 600, 1], [60, 600, 1], [30, 320], [34, 210]])), fill(seat, curve([[0, 160], [22, 158], [38, 190], [34, 260], [44, 400], [62, 600, 1], [0, 600, 1]])),
  fill('#f8e6c0', curve([[62, 166], [76, 152], [140, 150], [158, 160], [166, 200], [164, 250], [150, 262], [76, 268], [62, 256], [66, 210]])), fill('#9aac7c', ...[[70, 330, 1], [92, 306, 1], [62, 372, 1], [44, 240, 1]].flatMap(([x, y]) => [brush([[x, y + 20], [x + 4, y], [x - 4, y - 22]], 3, [.5, .5]), oval(x - 12, y - 4, 10, 5, .5), oval(x + 14, y - 8, 10, 5, -.6), oval(x - 13, y - 22, 9, 5, .5)])),
  fill(seat, curve([[180, 440], [300, 436], [360, 446], [362, 476], [300, 470], [200, 470]])),
], within: inRoom })
scene.part('tray', { shapes: [fill('#c6bd8e', curve([[360, 462], [480, 505], [520, 516], [560, 506], [600, 492, 1], [600, 474, 1], [360, 450, 1]])), fill('#fbeccb', curve([[362, 452], [390, 436], [440, 422], [470, 422], [600, 452, 1], [600, 476, 1], [540, 498], [510, 500], [480, 494], [370, 468]]))], within: inRoom })
scene.part('phone', { at: (t) => [0, .5 * shake(t)], shapes: lying([[448, 432], [528, 454], [492, 480], [412, 454]], { thick: 5, light: '#35525a', r: 8 }) })
scene.part('trousers', { at: (t) => [0, .6 * shake(t)], shapes: [fill('#14262d', curve([[96, 530], [150, 496], [280, 474], [350, 490], [410, 516], [428, 548], [434, 600, 1], [230, 600, 1], [130, 580]])), fade('#29454d', [300, 480], [300, 540], curve([[150, 496], [280, 474], [350, 490], [410, 516], [380, 530], [250, 520]]), false, .7), fill('#0b181d', brush([[370, 560], [350, 580], [346, 600]], 4, [.2, .5]))], within: inRoom })

scene.part('body', { joint: [220, 490], at: (t) => [0, .8 * shake(t)], turn: (t) => .9 * wave(t, 2) + 1.4 * sleepy(t) })
const drop = (t) => 12 * sleepy(t)
const b = person(scene, 'boy', { at: [226, 266], high: 142, to: 488, parent: 'body', loop: LOOP, act: {
  turn: (t) => -6 + .7 * wave(t, 3) + 6 * sleepy(t), shift: (t) => [0, .3 * drop(t)], look: (t) => [5 + 4 * wave(t, 6) * (1 - sleepy(t)), 1 + 3 * sleepy(t)], brow: (t) => -3 * sleepy(t) + 7 * hump(t, 7.2, 7.4, 8, 8.8), smile: (t) => .62 + .2 * wave(t, 1), shut: (t) => .9 * sleepy(t), blinks: [1.2, 3, 4, 7.6, 9] } })
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [290, 312], elbow: [352, 420], wrist: [318, 290], go: (t) => [2 * sleepy(t), drop(t)], width: [66, 54, 40], sleeve: 'short', stripe: lime })
b.dressed(() => {
  hand(scene, 'far hand', 'grip', { parent: 'far arm, lower', at: [316, 296], long: 62, angle: -100 })
  far.lower()
  far.upper()
})
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [116, 332], elbow: [100, 464], wrist: [222, 502], width: [86, 60, 44], sleeve: 'short', stripe: lime })
scene.part('armrest', { shapes: [fill(seatLow, curve([[10, 480, 1], [140, 516], [160, 540, 1], [40, 520, 1]])), fill(pale, curve([[6, 472], [30, 462], [160, 502], [175, 514], [172, 534], [148, 544], [134, 540], [20, 504], [6, 494]])), fill(seat, curve([[6, 474], [24, 474], [136, 510], [146, 524], [138, 541], [20, 504], [6, 494]]))], within: inRoom })
near.lower()
near.upper()
hand(scene, 'near hand', 'rest', { parent: 'near arm, lower', at: [216, 500], long: 84, angle: 24, turn: (t) => 2 * wave(t, 3) })
export default scene
