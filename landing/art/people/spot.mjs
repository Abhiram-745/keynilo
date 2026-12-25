/* The grandfather in setup: messages go by under his magnifying glass. Two are fine. The third asks for a code, and he spots it. */
import { Scene, brush, curve, ease, fade, fill, hump, oval, path, reach } from './rig.mjs'
import { hole, plane, pop, slabOn } from './draw.mjs'

const skin = '#da7032', lit = '#fb9c38', line = '#87391a', under = '#7a3517', throat = '#a94a24', hair = '#cbbbb8', warm = '#f3d3ae', ink = '#1a120c'
const knit = '#17391e', fold = '#0a2611', olive = '#a08c22', cream = '#f7e6ca', paper = '#faf1e1', frame = '#95c73d', rim = '#dfd73d', side = '#5f9422', glass = '#d2ebb2', ring = '#1d3a0b', yellow = '#fdc91e', brown = '#5b4206'
const LOOP = 9
const wrap = (t) => (t % LOOP + LOOP) % LOOP
const later = (f, by) => (t) => f(wrap(t - by))
const wave = (t, times, shift = 0) => Math.sin((t / LOOP * times + shift) * 2 * Math.PI)

/* The story: how many messages have gone by */
const MOVES = [[1.55, 2.15], [3.45, 4.05], [8.05, 8.75]]
const gone = path([[MOVES[0][0], 0], [MOVES[0][1], 1], [MOVES[1][0], 1], [MOVES[1][1], 2], [MOVES[2][0], 2], [MOVES[2][1], 3]])
const flick = (t) => MOVES.reduce((sum, [from, to]) => sum + hump(t, from - .1, from + .18, to - .1, to + .3), 0) // the glass lifts off while they move
const FOUND = 4.3
const found = (t) => ease((t - FOUND) / .3) * (1 - ease((t - 7.7) / .5))
const oh = (t) => ease((t - FOUND) / .25) * (1 - ease((t - 5.9) / .5)) // his eyebrows go up
const sure = (t) => ease((t - 5.9) / .5) * (1 - ease((t - 7.9) / .6)) // he knows, and smiles

/* The phone leans. a goes across it, b down. */
const U = [181, 18.3], V = [-78, 380], at = plane([372, 54], U, V), slab = slabOn(at)
const grip = [505, 440]
const lean = (t) => .7 * wave(t, 2) - 1.6 * oh(t) * .8 + .5 * wave(t, 3, .3)

/* The glass hovers over a message, and circles over the one he doubts. */
const L = [396.5, 284.5]
const circle = (t) => ease((t - FOUND - .2) / .5) * (1 - ease((t - 7) / .7))
const lens = (t) => [4 * wave(t, 2, .1) - 16 * flick(t) + 11 * circle(t) * Math.cos((t - FOUND) * 3.1) - 3 * oh(t), 3 * wave(t, 3) - 9 * flick(t) + 9 * circle(t) * Math.sin((t - FOUND) * 3.1)]
const tilt = (t) => -2.6 * flick(t) + 1.2 * wave(t, 2, .3) + 2 * oh(t)

/* The head follows. */
const nod = (t) => hump(t, 6.3, 6.5, 6.55, 6.8) + .7 * hump(t, 6.85, 7.05, 7.1, 7.35) + .5 * hump(t, 1.05, 1.2, 1.25, 1.45) + .5 * hump(t, 2.95, 3.1, 3.15, 3.35)
const head = (t) => 1.3 * wave(t, 2) + 3.6 * oh(t) - 1.2 * sure(t) + 3 * nod(t) - 1.8 * flick(t)
const lean2 = (t) => [5 * oh(t) + 1.2 * wave(t, 1), 3 * oh(t) + 1.5 * nod(t)]
const breathe = (t) => wave(t, 3)
const body = (t) => [2.5 * oh(t) + .6 * wave(t, 1), 1.1 * breathe(t)]
const lag = later(head, .11), jiggle = (t, much) => much * (lag(t) - head(t))
const blink = (t) => Math.max(0, ...[.6, 1.6, 3.5, FOUND - .12, 5.8, 8.1].map((s) => hump(t, s, s + .07, s + .09, s + .2)))
const read = (t) => [[.25, 1.3], [2.3, 3.2], [4.6, 5.7]].reduce((sum, [from, to]) => t > from && t < to ? path([[from, 0], [from + .35, 1], [from + .5, -.6], [to - .15, 1], [to, 0]])(t) : sum, 0)
const look = (t) => [2.4 + 2 * read(t) + lens(t)[0] * .07 + 1.5 * oh(t), 3.2 + lens(t)[1] * .1 - 1.6 * flick(t) - 1.5 * sure(t)]

const scene = new Scene('Spot the signs', 600, 572, LOOP)
scene.part('body', { joint: [200, 550], at: body })

/* Far arm */
scene.part('far sleeve', { parent: 'body', joint: [420, 530], turn: (t) => .3 * lean(t), shapes: [
  fill(fold, curve([[330, 440], [344, 480], [354, 520], [372, 530], [400, 534], [430, 530], [458, 517], [484, 495], [500, 474], [508, 452], [440, 420]])),
] })
scene.part('held', { joint: grip, turn: lean, at: (t) => [1.5 * wave(t, 1), 1.4 * breathe(t) - 2 * oh(t)] })
const held = (name, more) => scene.part(name, { parent: 'held', ...more })
held('palm', { shapes: [
  fill('#0f2f17', curve([[468, 486], [500, 440], [524, 450], [512, 480], [490, 506], [466, 512]])),
  fill('#c5602a', curve([[490, 440], [505, 390], [548, 385], [550, 408], [537, 430], [520, 445], [506, 452], [494, 466]])),
] })

/* The phone */
const shell = curve([[336, 116], [339, 102], [345, 72], [358, 51], [377, 39], [400, 35], [460, 40], [520, 46], [546, 55], [564, 72], [573, 98], [570, 125], [541, 290], [512, 430], [506, 453], [496, 468], [480, 474], [460, 474], [390, 467], [325, 458], [298, 447], [287, 425], [291, 395], [313, 260]])
held('phone', { shapes: [
  fill(side, shell),
  fill(frame, curve([[336, 116], [339, 102], [345, 72], [358, 51], [377, 39], [400, 35], [460, 40], [520, 46], [546, 58], [560, 76], [563, 100], [559, 125], [531, 290], [502, 428], [496, 448], [486, 462], [470, 466], [390, 459], [325, 450], [300, 440], [289, 423], [293, 395], [313, 260]])),
  fade(rim, [322, 200], [337, 203], curve([[336, 116], [339, 102], [345, 72], [358, 51], [377, 39], [392, 40], [372, 60], [362, 110], [340, 230], [313, 260, 1], [325, 186]]), false, .95),
  fade(rim, [450, 38], [448, 53], curve([[345, 72], [358, 51], [377, 39], [400, 35], [460, 40], [520, 46], [546, 56], [556, 66], [520, 62], [400, 52], [370, 60]]), false, .95),
  fade(side, [400, 474], [404, 446], curve([[287, 425], [291, 415], [310, 438], [450, 453], [500, 440], [496, 468], [480, 474], [390, 467], [325, 458], [298, 447]]), false, .8),
  fill(glass, slab(0, 0, 1, 1, 27)),
] })
/* The messages: the same three over and over, so the end is like the beginning. */
const STEP = .25
const rows = [-3, -2, -1, 0, 1, 2, 3, 4, 5, 6]
const kind = (k) => ((k % 3) + 3) % 3
const list = rows.flatMap((k) => {
  const b = .59 + k * STEP, [from, to] = [[.08, .66], [.34, .92], [.08, .72]][kind(k)], tail = kind(k) === 1
  return [[slab(from, b - .075, to, b + .075, 20), curve(tail
    ? [[...at(to - .16, b + .05), 1], [...at(to - .02, b + .03), 1], [...at(to - .005, b + .12), 2]]
    : [[...at(from + .16, b + .05), 1], [...at(from + .01, b + .125), 1], [...at(from + .02, b + .03), 1]])],
  [slab(from + .09, b - .032, to - .1, b - .012, 3.6), slab(from + .09, b + .014, to - .24, b + .034, 3.6)]]
})
held('chat', { at: (t) => [-gone(t) * STEP * V[0], -gone(t) * STEP * V[1]], within: { parent: 'held', shapes: [fill(glass, slab(0, 0, 1, 1, 27))] }, shapes: [
  fill(paper, ...list.filter((_, k) => k % 2 === 0).flat()),
  fill('#b8bf98', ...list.filter((_, k) => k % 2 === 1).flat()),
] })
held('camera', { shapes: [fill('#1b360c', slab(.315, .037, .665, .078, 7.6))] })

/* The fingers around it */
const clasp = (k) => (t) => -5 * oh(t) + 3 * hump(t, 7.2 + k * .07, 7.35 + k * .07, 7.4 + k * .07, 7.6 + k * .07)
const rest = '#cf6530'
;[
  { joint: [562, 322], skin: [[521, 304], [524, 295], [535, 290], [550, 291], [564, 303], [571, 320], [570, 334], [564, 341], [553, 330], [538, 322], [526, 316]], top: [530, 292] },
  { joint: [562, 356], skin: [[505, 332], [510, 322], [525, 318], [545, 323], [561, 335], [571, 350], [570, 364], [562, 378], [550, 364], [535, 356], [515, 349], [507, 342]], top: [518, 320], edge: [[527, 316], [541, 321], [555, 329], [565, 338]] },
  { joint: [552, 388], skin: [[496, 364], [500, 353], [512, 349], [535, 355], [552, 365], [561, 378], [562, 389], [556, 402], [548, 410], [540, 396], [525, 386], [508, 379], [499, 372]], top: [508, 351], edge: [[514, 348], [533, 355], [549, 364], [561, 377]] },
  { joint: [538, 414], skin: [[497, 395], [502, 385], [514, 381], [530, 387], [543, 397], [549, 409], [545, 422], [534, 435], [519, 432], [508, 412], [500, 405]], top: [506, 384], edge: [[513, 380], [528, 386], [540, 395], [547, 405]] },
].forEach(({ joint, skin: points, top, edge }, k) => held(`far finger ${k + 1}`, { joint, turn: clasp(k), shapes: [
  ...(edge ? [fill(under, brush(edge, 6, [.3, .4]))] : []), fill(rest, curve(points)), fade(lit, top, [top[0] + 9, top[1] + 24], curve(points), true, .75),
] }))
held('far line', { shapes: [fill(under, brush([[500, 405], [508, 414], [518, 424]], 3.4, [.3, .8]))] })

/* The jumper */
scene.part('jumper', { parent: 'body', joint: [200, 555], size: (t) => [100, 100 + .5 * breathe(t)], shapes: [
  fill(knit, curve([[110, 262], [150, 250], [250, 250], [274, 259], [290, 268], [303, 277], [322, 310], [338, 380], [347, 460], [357, 518], [358, 538], [350, 549], [332, 554, 1], [120, 556, 1], [70, 480], [60, 380], [80, 290]])),
  fade('#33531f', [292, 262], [286, 282], curve([[262, 255], [274, 259], [290, 268], [303, 277], [312, 292], [290, 290], [262, 275]]), false, .9),
  fill(fold, curve([[330, 440], [312, 478], [280, 500], [240, 512], [200, 536], [170, 556], [226, 556], [262, 520], [300, 496], [338, 462]])),
] })
scene.part('throat', { parent: 'body', joint: [190, 290], turn: (t) => .25 * head(t), shapes: [
  fill(throat, curve([[136, 215], [138, 242], [155, 262], [180, 283], [203, 299], [217, 316, 1], [223, 300], [242, 262], [220, 230]])),
  fill(under, curve([[142, 215], [150, 230], [165, 252], [185, 273], [205, 285], [225, 289], [231, 285], [244, 260], [210, 235]])),
] })
scene.part('collar', { parent: 'body', shapes: [
  fill(cream, curve([[180, 311], [200, 318], [217, 322], [228, 315], [241, 304], [232, 298], [222, 302, 1], [217, 314, 1], [205, 300], [190, 296]])),
  fill('#b5a184', curve([[184, 312, 1], [191, 315], [198, 301, 1], [190, 304]]), curve([[229, 301, 1], [234, 306], [240, 304, 1], [236, 301]])),
  fill(cream, curve([[139, 230, 1], [128, 240], [122, 257], [131, 278], [148, 303], [160, 322], [167, 329], [174, 325], [184, 311], [198, 300, 1], [180, 284], [155, 263], [140, 243, 1]])),
  fill(cream, curve([[240, 265, 1], [252, 264], [259, 280], [263, 300], [263, 316], [258, 319], [241, 305], [227, 300, 1]])),
  fade('#cfb893', [246, 262], [244, 288], curve([[240, 265, 1], [252, 264], [259, 280], [248, 292], [232, 290]]), false, .7),
] })

/* The head */
scene.part('head', { parent: 'body', joint: [190, 262], turn: head, at: lean2 })
const face = (name, more) => scene.part(name, { parent: 'head', ...more })
face('hair, behind', { joint: [262, 80], turn: (t) => jiggle(t, .8), shapes: [
  fill(hair, curve([[235, 60], [250, 42], [266, 45], [281, 56], [291, 73], [295, 92], [292, 110], [285, 125], [260, 110]])), fade(warm, [268, 42], [272, 68], curve([[250, 42], [266, 45], [281, 56], [291, 73], [270, 72], [248, 60]]), false, .5)] })
face('face', { shapes: [
  fill(skin, curve([[246, 52], [262, 62], [277, 81], [288, 105], [293, 125], [300, 150], [306, 174], [308, 195], [304, 218], [295, 237], [280, 253], [262, 262], [240, 267], [218, 264], [195, 259], [175, 250], [160, 238], [150, 225], [144, 212], [136, 150], [130, 80], [200, 50]])),
  fade('#b9541f', [250, 268], [240, 238], curve([[304, 218], [295, 237], [280, 253], [262, 262], [240, 267], [218, 264], [195, 259], [175, 250], [200, 235], [260, 235]]), false, .4),
  fill('#97421c', brush([[134, 80], [165, 82], [195, 80.5], [221, 73], [240, 61], [249, 51]], 4.5, [.3, .5])),
] })
const flat = (much) => (t) => { const [x, y] = look(t); return [(x - 2.4) * much, (y - 3.2) * much] }
face('cheeks', { at: flat(.4), alpha: (t) => 80 + 20 * sure(t), shapes: [fade('#dd4319', [193, 190], [224, 190], oval(193, 190, 31, 26), true, .85), fade('#dd4319', [297, 174], [318, 174], curve([[276, 165], [290, 155], [300, 152], [306, 174], [307, 192], [292, 196], [278, 186]]), true, .8)] })
face('wrinkles', { at: flat(.4), shapes: [fill(line, brush([[199, 185], [210, 188], [223, 181]], 3.4, [.2, .2]), brush([[280, 166], [288, 168], [295, 161]], 3.4, [.2, .2]))] })
face('smile line', { joint: [205, 215], at: flat(.4), turn: (t) => -5 * sure(t), shapes: [fill(line, brush([[203, 229], [206, 212], [224, 196]], 3.8, [.2, .2]))] })
face('mouth', { joint: [252, 217], at: flat(.4), size: (t) => [100 - 38 * oh(t) + 6 * sure(t), 100 - 62 * oh(t) + 18 * sure(t)], shapes: [fill(ink, brush([[228, 213.5], [238, 221], [252, 224.5], [266, 221.5], [274, 215], [279, 207.5]], 6, [.75, .75]))] })
const open = (t) => Math.max(10, 100 * (1 - blink(t)) + 9 * oh(t) - 18 * sure(t))
face('eye, left', { joint: [218, 163.5], at: look, size: (t) => [100 + 5 * oh(t), open(t)], shapes: [fill(ink, oval(215.6, 160.3, 7.3, 10.3, -.08)), fill('#fff4e0', oval(218.6, 156, 1.9, 2.3))] })
face('eye, right', { joint: [279, 148.4], at: look, size: (t) => [100 + 5 * oh(t), open(t)], shapes: [fill(ink, oval(276.6, 145.2, 6.5, 9.7, -.14)), fill('#fff4e0', oval(279, 141, 1.7, 2.1))] })
face('nose', { at: flat(.7), shapes: [fill(ink, brush([[255, 154.5], [263, 164], [271, 175], [275, 184], [270, 192], [261, 194.5], [250, 192.5]], 4.4, [.15, .5]))] })
const brow = (t) => -8 * oh(t) - 2 * sure(t) - 2 * nod(t) + 2 * blink(t)
face('brow, left', { joint: [198, 125], at: (t) => [flat(.5)(t)[0], brow(t)], turn: (t) => 4 * oh(t), shapes: [fill(hair, curve([[170, 141], [169, 134], [178, 122], [192, 112], [206, 108], [216, 110], [220, 117], [216, 123], [204, 126], [193, 131], [184, 140], [176, 145]]))] })
face('brow, right', { joint: [268, 104], at: (t) => [flat(.5)(t)[0], brow(t) * .8], turn: (t) => -4 * oh(t), shapes: [fill(hair, curve([[248, 106], [251, 98], [262, 94.5], [275, 97], [285, 103], [288, 111], [283, 115.5], [274, 113], [265, 111], [256, 113.5], [250, 111]]))] })
face('ear', { joint: [146, 200], turn: (t) => jiggle(t, .5), shapes: [
  fill(skin, curve([[93, 171], [88, 185], [90, 201], [98, 214], [111, 222], [126, 226], [139, 224], [151, 216], [156, 195], [146, 172], [132, 163], [120, 157], [107, 157], [98, 162]])),
  fade(lit, [98, 160], [112, 184], curve([[93, 171], [88, 185], [90, 201], [104, 200], [118, 178], [138, 170], [132, 163], [120, 157], [107, 157], [98, 162]]), false, .95),
  fill(line, brush([[109, 183], [118, 181], [127, 189], [134, 201]], 5.4, [.2, .8])),
] })
face('hair', { joint: [150, 150], turn: (t) => jiggle(t, .7), shapes: [
  fill(hair, curve([[98, 83, 1], [103, 68], [115, 50], [135, 34], [160, 20], [185, 13.5], [210, 12], [232, 16], [246, 26], [252, 38], [250, 47], [243, 56], [230, 66], [212, 74], [190, 79], [165, 80], [133, 79.5, 1], [142, 85], [149, 97], [151, 112], [148, 128], [142, 141, 1], [149, 153], [151, 165], [149, 174], [142, 177], [134, 172], [125, 162], [112, 157], [100, 161], [93, 171, 1], [82, 160], [73, 145], [69, 127], [72, 110], [82, 94]])),
  fade(warm, [160, 14], [176, 48], curve([[98, 83], [103, 68], [115, 50], [135, 34], [160, 20], [185, 13.5], [210, 12], [232, 16], [246, 26], [225, 34], [190, 38], [150, 52], [120, 72]]), false, .95),
  fade(warm, [72, 98], [98, 118], curve([[97, 84], [82, 94], [72, 110], [69, 127], [74, 138], [90, 122], [106, 98]]), false, .85),
  fill('#b7a5a6', brush([[122, 74], [150, 62], [190, 58], [226, 44]], 3, [.1, .1])),
] })

/* The arm with the glass */
const N = { shoulder: [86, 325], elbow: [84, 505], wrist: [216, 456] }
const arm = (t) => { const [x, y] = lens(t), [bx, by] = body(t); return reach(N.shoulder, N.elbow, N.wrist, [N.shoulder[0] + bx, N.shoulder[1] + by], [N.wrist[0] + x, N.wrist[1] + y]) }
scene.part('near arm, upper', { joint: N.shoulder, at: body, turn: (t) => arm(t).upper, shapes: [
  fill(knit, curve([[124, 256], [100, 267], [75, 284], [52, 303], [38, 325], [28, 355], [22, 385], [20, 420], [24, 460], [32, 498], [48, 520], [74, 530], [110, 525], [140, 490], [148, 441], [142, 425], [133, 400], [120, 378], [106, 358], [130, 310]])),
  fill(fold, curve([[106, 359, 1], [122, 378], [134, 402], [141, 425], [149, 445, 1], [139, 446, 1], [136, 425], [129, 402], [119, 380]])),
  fade(olive, [34, 318], [80, 346], curve([[124, 256], [100, 267], [75, 284], [52, 303], [38, 325], [28, 355], [22, 385], [20, 420], [24, 460], [32, 498], [60, 490], [70, 380], [124, 290]]), false, 1),
] })
scene.part('near hand', { joint: N.wrist, at: lens, turn: tilt })
const hand = (name, more) => scene.part(name, { parent: 'near hand', ...more })
hand('thumb', { joint: [250, 400], shapes: [
  fill(skin, curve([[222, 420], [230, 390], [245, 375], [265, 367], [285, 365.5], [299, 369], [302, 380], [290, 400], [260, 430]])),
  fade(lit, [258, 366], [268, 396], curve([[222, 420], [230, 390], [245, 375], [265, 367], [285, 365.5], [299, 369], [290, 380], [262, 390], [240, 412]]), false, .9)] })
/* The glass, and what it shows */
hand('handle', { shapes: [
  fill(ring, curve([[321, 340, 1], [349, 366, 1], [331, 390, 1], [300, 432, 1], [262, 418, 1], [290, 382, 1], [304, 360, 1]])),
  fill('#0d2307', curve([[349, 366, 1], [331, 390, 1], [300, 432, 1], [288, 428, 1], [336, 358, 1]])),
  fill(yellow, curve([[314, 349, 1], [344, 370, 1], [335, 383, 1], [303.5, 361, 1]])),
  fill('#d79f12', curve([[336, 364, 1], [344, 370, 1], [335, 383, 1], [326, 377, 1]])),
] })
const disc = oval(...L, 79, 81)
hand('glass', { shapes: [fill('#dcefb4', disc), fade('#f3f5bd', [350, 240], [410, 290], disc, true, .7)] })
const window_ = { parent: 'near hand', joint: N.wrist, shapes: [fill(paper, disc)] }
const D = [Math.sin(-.2), Math.cos(-.2)], GAP = 132
const drift = (t) => { const [x, y] = lens(t); return [-gone(t) * GAP * D[0] - .55 * x, -gone(t) * GAP * D[1] - .55 * y] } // through a glass things move the other way
const big = (x, y, w, h, r, k) => slabOn(plane([L[0] + k * GAP * D[0], L[1] + k * GAP * D[1]], [1, .09], [-.09, 1]))(x - w / 2, y - h / 2, x + w / 2, y + h / 2, r)
const spot = (k, x, y) => plane([L[0] + k * GAP * D[0], L[1] + k * GAP * D[1]], [1, .09], [-.09, 1])(x, y)
const tailBig = (k) => { const flip = kind(k) === 1 ? 1 : -1, p = [[...spot(k, 34 * flip, 32), 1], [...spot(k, 60 * flip, 54), 1], [...spot(k, 58 * flip, 24), 1]]; return curve(flip > 0 ? p.reverse() : p) }
const messages = rows.slice(1, 9)
hand('messages', { joint: L, at: drift, within: window_, shapes: [
  fill(paper, ...messages.filter((k) => kind(k) !== 2).flatMap((k) => [big(0, 0, 138, 74, 30, k), tailBig(k)])),
  fill('#9aa57c', ...messages.filter((k) => kind(k) !== 2).flatMap((k) => kind(k) ? [big(-8, -13, 88, 9, 4.4, k), big(-20, 11, 64, 9, 4.4, k)] : [big(-14, -13, 76, 9, 4.4, k), big(-4, 11, 96, 9, 4.4, k)])),
  fill(yellow, ...messages.filter((k) => kind(k) === 2).flatMap((k) => [big(0, 0, 142, 78, 32, k), tailBig(k)])),
  fill(brown, ...messages.filter((k) => kind(k) === 2).flatMap((k) => [big(-26, -16, 48, 9.5, 4.6, k), big(26, -16, 38, 9.5, 4.6, k)])),
] })
/* It asks for a code: six boxes, and he sees them one by one. */
;[-48, -29, -10, 9, 28, 47].forEach((x, i) => {
  const sign = (t) => 1 + .3 * hump(t, FOUND + .25 + i * .09, FOUND + .36 + i * .09, FOUND + .4 + i * .09, FOUND + .62 + i * .09)
  const [px, py] = spot(2, x, 11)
  hand(`code ${i + 1}`, { joint: [px, py], at: (t) => { const [a, b] = drift(t); return [a, b] }, size: (t) => [100 * sign(t), 100 * sign(t)], alpha: (t) => 100 * ease((gone(t) - 1.35) / .25) * (1 - ease((gone(t) - 2.75) / .2)), shapes: [fill(brown, oval(px, py, 6.6, 6.6))] })
})
/* What he thinks of it: a tick for two of them */
;[[.85, 0], [2.75, 1]].forEach(([when, k]) => {
  const c = [L[0] + 47, L[1] + 40], out = MOVES[k][0] - .05
  hand(`tick ${k + 1}`, { joint: c, size: (t) => { const s = 100 * pop(when)(t) * (1 - ease((t - out) / .15)); return [s, s] }, alpha: (t) => t > when && t < out + .2 ? 100 : 0, shapes: [fill('#2f7d3d', oval(...c, 17, 17)), fill(paper, brush([[c[0] - 7.5, c[1] + .5], [c[0] - 2, c[1] + 6], [c[0] + 8, c[1] - 6]], 5, [1, 1]))] })
})
hand('shine', { alpha: (t) => 55 + 25 * wave(t, 2), shapes: [fill('#ffffff', brush([[334, 262], [342, 238], [358, 221], [376, 212]], 7, [.3, .3]), brush([[331, 283], [331, 275]], 7, [.8, .8]))] })
hand('ring', { shapes: [
  fill('#0c2007', oval(L[0], L[1] + 1.5, 95, 97), hole(oval(...L, 77, 79))),
  fill(ring, oval(L[0] - 1, L[1] - 1, 93.5, 95), hole(oval(L[0] - .5, L[1], 81, 83))),
  fill('#a08f22', brush([[311, 243], [324, 222], [343, 204], [366, 193], [392, 188.5]], 3.6, [.1, .1])),
] })
/* His other fingers, around the handle */
const squeeze = (k) => (t) => -4 * flick(t) + 1.5 * wave(t, 3, k * .1) + 4 * oh(t)
hand('near finger 3', { joint: [276, 462], turn: squeeze(2), shapes: [fill(under, brush([[286, 437], [300, 440], [312, 447], [316, 453]], 7, [.2, .5])), fill(skin, curve([[262, 440], [285, 439], [303, 443], [313, 451], [313, 464], [304, 473], [290, 477], [276, 475], [262, 470]]))] })
hand('near finger 2', { joint: [272, 428], turn: squeeze(1), shapes: [fill(under, brush([[289, 409], [305, 412], [320, 419], [328, 427]], 7, [.2, .5])), fill(skin, curve([[262, 408], [290, 411], [308, 415], [325, 422], [330, 432], [326, 443], [315, 449.5], [300, 442], [284, 438], [262, 440]]))] })
hand('near finger 1', { joint: [272, 398], turn: squeeze(0), shapes: [fill(under, brush([[273, 382], [290, 378.5], [306, 380]], 5, [.2, .4])), fill(skin, curve([[258, 388], [274, 382], [292, 380.5], [312, 383], [329, 389], [339, 398], [342, 408], [338, 418], [328, 424], [312, 415], [294, 410], [262, 412]]))] })
hand('back of the hand', { shapes: [
  fill(skin, curve([[205, 445], [207, 429], [218, 410], [230, 391], [247, 383], [264, 386], [282, 400], [284, 430], [280, 460], [276, 474], [264, 480], [246, 486], [235, 495], [222, 485], [211, 466]])),
  fade(lit, [228, 392], [250, 412], curve([[206, 434], [218, 410], [230, 391], [247, 383], [262, 388], [250, 405], [230, 428]]), false, .9),
  fill(under, brush([[289, 409], [303, 411], [315, 416]], 3.4, [.1, .5]), brush([[285, 437.5], [298, 439.5], [309, 445]], 3.4, [.1, .5]), brush([[275, 475], [281, 466], [290, 467]], 3.4, [.5, .3])),
] })
scene.part('near arm, lower', { joint: N.elbow, at: (t) => arm(t).elbow, turn: (t) => arm(t).fore, shapes: [
  fill(fold, curve([[62, 502], [70, 480], [92, 460], [120, 448], [142, 442], [146, 452], [100, 475], [74, 505]])),
  fill(knit, curve([[44, 505], [64, 500], [74, 482], [96, 464], [130, 451], [165, 439], [190, 428], [205, 421.5], [213, 423, 1], [206, 436], [206, 452], [212, 470], [222, 485], [236, 496, 1], [240, 503], [228, 520], [210, 535], [190, 545], [168, 553], [130, 560], [95, 556], [66, 542], [48, 524]])),
  fade(olive, [140, 446], [148, 468], curve([[64, 500], [74, 482], [96, 464], [130, 451], [165, 439], [190, 428], [205, 421.5], [213, 423, 1], [206, 436], [180, 458], [120, 482], [74, 512]]), false, .8),
  fill(fold, brush([[180, 474], [196, 469], [209, 460]], 5, [.1, .4]), brush([[188, 497], [201, 494], [214, 480]], 6, [.1, .4]), brush([[204, 512], [218, 505], [228, 493]], 5, [.1, .4]), brush([[172, 446], [186, 441], [202, 432]], 3, [.1, .4])),
] })

export default scene
