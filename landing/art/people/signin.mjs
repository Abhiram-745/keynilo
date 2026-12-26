/* The grandfather turns the key, and the door opens: there is light inside. */
import { Scene, brush, curve, ease, fade, fill, hump, oval } from './rig.mjs'
import { arm, dark, gold, hand, olive, person } from './cast.mjs'
import { box, flat, ring } from './props.mjs'

const LOOP = 9, scene = new Scene('Come in', 456, 600, LOOP)
const wave = (t, n, s = 0) => Math.sin((t / LOOP * n + s) * 2 * Math.PI)
const turnKey = (t) => ease((t - .9) / .5) * (1 - ease((t - 7.9) / .4)), open = (t) => ease((t - 1.6) / 1.3) * (1 - ease((t - 6.8) / 1)), glad = (t) => hump(t, 2, 2.6, 6.4, 7)

scene.part('ground', { shapes: [fill('#efdcb6', oval(214, 566, 212, 32)), fill('#d9c08f', oval(96, 566, 82, 13))] })
scene.part('frame', { shapes: [
  fill('#8fb82f', flat([222, 42], [446, 0], [446, 532], [222, 504])), fill('#b6d84a', flat([222, 42], [240, 39], [240, 506], [222, 504])), fill('#a9cf3f', flat([418, 6], [446, 0], [446, 532], [418, 529])), fill('#7da226', flat([240, 39], [246, 60], [246, 505], [240, 506])),
  fill('#ffe39a', flat([246, 62], [418, 32], [418, 528], [246, 504])), fade('#fff6d6', [418, 280], [300, 280], flat([246, 62], [418, 32], [418, 528], [246, 504]), false, .9), fill('#e8b95c', flat([246, 470], [418, 486], [418, 528], [246, 504])),
] })
/* Inside: a lamp and a plant */
scene.part('inside', { shapes: [fill('#c96d2e', brush([[286, 440], [285, 470]], 26, [1, .8])), fill('#4c7c2a', brush([[286, 440], [274, 410], [262, 396]], 11, [.6, .1]), brush([[286, 440], [288, 400], [284, 376]], 12, [.6, .1]), brush([[286, 440], [300, 412], [312, 400]], 11, [.6, .1]))] })
scene.part('door', { joint: [418, 290], size: (t) => [100 - 52 * open(t), 100], shapes: [
  fill('#1d4a2b', flat([246, 62], [418, 32], [418, 528], [246, 504])), fade('#0f2f1a', [418, 300], [340, 300], flat([246, 62], [418, 32], [418, 528], [246, 504]), false, .7),
  ...[[[275, 96], [320, 88], [320, 266], [275, 266]], [[343, 84], [392, 75], [392, 266], [343, 266]], [[275, 312], [320, 318], [320, 464], [275, 460]], [[343, 314], [392, 316], [392, 474], [343, 466]]].flatMap((p) => [fill('#0f2f1a', flat(...p)), fill('#235633', flat(...p.map(([x, y], k) => [x + (k === 0 || k === 3 ? 4 : -3), y + (k < 2 ? 5 : -4)])))]),
  fill('#e39a14', box(253, 264, 271, 312, 8)), fill('#ffc93c', box(254, 265, 268, 309, 7)), fill('#4a2c08', oval(261, 283, 4, 5), flat([259, 284], [263, 284], [264, 297], [258, 297])),
] })
scene.part('step', { shapes: [fill('#e4c89c', flat([170, 513], [226, 501], [446, 531], [386, 548])), fill('#c19a6d', flat([170, 513], [386, 548], [386, 582], [170, 542])), fill('#a37c53', flat([386, 548], [446, 531], [446, 562], [386, 582]))] })
scene.part('light on the step', { alpha: (t) => 100 * open(t), shapes: [fade('#fff0b8', [330, 510], [330, 560], flat([246, 504], [418, 527], [386, 548], [200, 519]), false, .95)] })
/* The lantern */
scene.part('glow of the lantern', { joint: [178, 82], alpha: (t) => 70 + 12 * wave(t, 5) + 18 * open(t), shapes: [fade('#ffe08a', [178, 82], [226, 82], oval(178, 82, 48, 48), true, .75)] })
scene.part('lantern', { shapes: [fill(dark, brush([[180, 127], [204, 126]], 7, [1, 1]), oval(203, 127, 8.5, 15.5)), fill('#1d4a2b', curve([[156, 66, 1], [178, 46, 1], [202, 66, 1]])), fill(dark, flat([160, 66], [198, 66], [191, 112], [167, 112]), brush([[179, 34], [179, 50]], 4.6, [1, 1]), brush([[179, 110], [179, 136]], 6, [1, .8])), fill('#ffd45e', flat([165, 70], [193, 70], [188, 107], [170, 107])), fade('#fff6d0', [179, 90], [193, 90], flat([165, 70], [193, 70], [188, 107], [170, 107]), true, .9), fill(dark, flat([177.5, 68], [180.5, 68], [180.5, 108], [177.5, 108]))] })

/* The grandfather */
scene.part('shoes', { shapes: [fill('#33190f', curve([[30, 545], [44, 541], [62, 548], [78, 560], [83, 570], [76, 576], [50, 574], [32, 566]]), curve([[93, 540], [108, 535], [126, 542], [148, 550], [158, 560], [150, 565], [118, 563], [94, 558]]))] })
scene.part('trousers', { shapes: [fill('#5b3520', flat([32, 350], [138, 350], [132, 538], [91, 538], [88, 400], [70, 545], [28, 545])), fade('#3c2012', [150, 450], [100, 450], flat([92, 350], [138, 350], [132, 538], [91, 538]), false, .7), fill('#3c2012', brush([[103, 388], [94, 396], [91, 420], [90, 470]], 3, [.2, .1]))] })
scene.part('body', { joint: [86, 360], at: (t) => [0, .9 * wave(t, 3)], turn: (t) => .9 * turnKey(t) - 1.4 * glad(t) })
const p = person(scene, 'grandad', { at: [92, 204], high: 94, to: 366, parent: 'body', loop: LOOP, act: {
  turn: (t) => 1.6 * wave(t, 2) + 4 * hump(t, .4, .8, 1.5, 1.9) - 3 * glad(t), look: (t) => [4, 6 * hump(t, .3, .7, 1.6, 2)], brow: (t) => 7 * glad(t), smile: (t) => .9 + .5 * glad(t), blinks: [.2, 2, 4.4, 7.4] } })
const go = (t) => [-30 * open(t), -4 * open(t) + .8 * wave(t, 3)]
const far = arm(scene, 'far arm', { parent: 'body', shoulder: [132, 256], elbow: [148, 306], wrist: [198, 290], go, width: [42, 40, 28], light: [olive, [150, 250], [140, 262]] })
p.dressed()
scene.part('hem', { parent: 'body', shapes: [fill(dark, brush([[34, 361], [84, 366], [142, 362]], 5, [.8, .8]))] })
far.upper()
far.lower()
/* It stays with him: he pulls the key out as the door goes. */
scene.part('key', { parent: 'body', joint: [234, 285], at: go, size: (t) => [100, 100 - 26 * Math.sin(Math.PI * turnKey(t))], shapes: [fill('#e39a14', ...ring(230, 286, 10.5, 11.5, 5)), fill(gold, brush([[240, 285], [262, 285]], 5, [1, 1]), flat([250, 285], [254, 285], [254, 293], [250, 293]), flat([257, 285], [261, 285], [261, 292], [257, 292]))] })
scene.part('holds the key', { parent: 'body', at: go })
hand(scene, 'far hand', 'grip', { parent: 'holds the key', at: [198, 292], long: 38, angle: 4, turn: (t) => 18 * turnKey(t) * (1 - open(t)) })
const near = arm(scene, 'near arm', { parent: 'body', shoulder: [36, 256], elbow: [22, 312], wrist: [38, 366], go: (t) => [2 * wave(t, 2), 0], width: [46, 42, 30], light: [olive, [4, 270], [16, 274]], fold: -1 })
hand(scene, 'near hand', 'rest', { parent: 'body', at: [36, 366], long: 46, angle: 84, turn: (t) => 3 * wave(t, 2) })
near.upper()
near.lower()
scene.start = [8, 0]
export default scene
