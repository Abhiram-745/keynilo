/* The grandmother in setup: she looks at what she can do, thinks about two of them, and then presses the one she wants. */
import { Scene, brush, curve, ease, fade, fill, hump, oval, path, see } from './rig.mjs'
import { hole, loop, plane, pop, slabOn } from './draw.mjs'

const skin = '#df7331', lit = '#fca540', line = '#8a3c1b', under = '#7d3a18', hair = '#d0bfbe', strand = '#93827f', warm = '#f6d8b1', ink = '#191009'
const wool = '#afd647', sun = '#f0e24c', shade = '#6a9a22', leaf = '#17431a', cream = '#f8e9d0', mint = '#dcf2b9', mintLow = '#b5d98c', sign = '#1c3a08', yellow = '#fdd32a', gold = '#dfa012', gilt = '#fcc51f'
const LOOP = 9
const wrap = (t) => (t % LOOP + LOOP) % LOOP
const later = (f, by) => (t) => f(wrap(t - by))
const wave = (t, times, shift = 0) => Math.sin((t / LOOP * times + shift) * 2 * Math.PI)

/* The story */
const PRESS = 4.85, UP = 5.4
const first = (t) => hump(t, .5, .85, 1.7, 2.1) // she looks at the hand: block it
const second = (t) => hump(t, 1.95, 2.35, 3.4, 3.85) // and at the people: ask somebody
const windUp = (t) => hump(t, 4.2, 4.6, 4.66, PRESS)
const press = (t) => ease((t - 4.68) / (PRESS - 4.68)) * (1 - ease((t - UP) / .25))
const down = (t) => ease((t - PRESS + .05) / .06) * (1 - (t > UP ? pop(UP)(t) : 0)) // the button gives way, and springs back
const glad = (t) => ease((t - 5.15) / .4) * (1 - ease((t - 7.9) / .8))
const laugh = (t) => hump(t, 5.45, 5.75, 6.75, 7.05) // eyes shut with pleasure

const breathe = (t) => wave(t, 3)
const bounce = (t) => t > UP ? Math.exp(-3.2 * (t - UP)) * Math.sin(9 * (t - UP)) : 0
const body = (t) => [-1.6 * first(t) + 1.5 * press(t), 1.1 * breathe(t) + 2.5 * press(t) - 3.5 * bounce(t)]
const head = (t) => 1.2 * wave(t, 2) - 6 * first(t) - 3.4 * second(t) + 1.2 * windUp(t) + 3.4 * press(t) + 2.6 * glad(t) + 1.6 * bounce(t)
const lag = later(head, .12), jiggle = (t, much) => much * (lag(t) - head(t))
const look = (t) => [-5.2 * first(t) - 3.2 * second(t) + 1.6 * press(t) + 1 + .6 * wave(t, 2), 2.6 + 1.2 * first(t) + 1.6 * second(t) + 1.2 * press(t) - 1.8 * glad(t)]
const flat = (much) => (t) => { const [x, y] = look(t); return [(x - 1) * much, (y - 2.6) * much] }
const blink = (t) => Math.max(0, ...[.4, 2, 3.7, 4.2, 7.6, 8.5].map((s) => hump(t, s, s + .07, s + .09, s + .2)))

/* Where the hand is: 0 is with the finger on the button. */
const hand = (t) => {
  const waits = 1 - ease((t - 4.68) / (PRESS - 4.68)) + ease((t - UP) / .5)
  return [-40 * second(t) - 14 * first(t) + 3 * wave(t, 3) * waits + 5 * windUp(t), -27 * waits - 14 * windUp(t) + 3 * wave(t, 4) * waits + 6 * down(t)]
}

const scene = new Scene('You stay in charge', 590, 595, LOOP)
scene.part('body', { joint: [270, 560], at: body })
scene.part('head', { parent: 'body', joint: [250, 285], turn: head, at: (t) => [-3 * first(t), 1.5 * press(t)] })
scene.part('hair, behind', { parent: 'head', joint: [250, 150], turn: (t) => jiggle(t, .7), shapes: [
  fill(strand, curve([[280, 40], [340, 80], [390, 150], [409, 195], [404, 218], [384, 238], [342, 256], [320, 258], [230, 262], [200, 259], [176, 251], [160, 234], [150, 200], [180, 100]])),
] })

/* The clothes */
scene.part('blouse', { parent: 'body', shapes: [fill(cream, curve([[185, 290, 1], [330, 290, 1], [330, 552, 1], [200, 552, 1]]))] })
scene.part('neck', { parent: 'body', joint: [255, 300], turn: (t) => .3 * head(t), shapes: [
  fill(skin, curve([[192, 240], [190, 268], [196, 291], [204, 313], [222, 327], [244, 334], [263, 335], [285, 331], [302, 321], [311, 311], [314, 288], [313, 262], [300, 240]])),
  fill(under, curve([[205, 238], [216, 254], [232, 263], [240, 278], [256, 289], [275, 293.5], [291, 290], [300, 281], [305, 262], [300, 240]])),
  fill(under, curve([[190, 236], [189, 255], [190, 272, 1], [203, 262], [213, 250], [205, 235]])),
] })
scene.part('cardigan', { parent: 'body', joint: [270, 560], size: (t) => [100 + .3 * breathe(t), 100 + .4 * breathe(t)], shapes: [
  fill(wool, curve([[191, 267, 1], [170, 268], [150, 274], [125, 287], [103, 308], [82, 333], [62, 362], [47, 395], [32, 430], [20, 460], [16, 490], [20, 510], [31, 524], [50, 534], [80, 552, 1], [242, 552, 1], [240, 460], [236, 420], [229, 385], [218, 350], [205, 320], [196, 291]])),
  fade(sun, [84, 318], [122, 345], curve([[191, 267], [170, 268], [150, 274], [125, 287], [103, 308], [82, 333], [62, 362], [47, 395], [32, 430], [22, 455], [60, 440], [90, 390], [130, 320], [185, 280]]), false, 1),
  fill(wool, curve([[310, 259, 1], [326, 258], [345, 260], [370, 267], [395, 277], [420, 292], [445, 310], [473, 328], [497, 350], [508, 400], [507, 552, 1], [312, 552, 1], [311, 460], [308.5, 400], [308, 360], [310, 315], [313, 285]])),
  fade(sun, [398, 274], [386, 300], curve([[330, 258], [345, 260], [370, 267], [395, 277], [420, 292], [445, 310], [473, 328], [460, 335], [410, 310], [360, 285]]), false, 1),
  fade(shade, [410, 500], [412, 430], curve([[311, 430, 1], [506, 430, 1], [506, 552, 1], [312, 552, 1]]), false, .9), fade(shade, [200, 520], [200, 450], curve([[168, 440, 1], [238, 440, 1], [241, 552, 1], [168, 552, 1]]), false, .9),
  fill(leaf, brush([[148, 349], [160, 373], [167, 400], [170, 430], [169, 470]], 6.5, [.1, .9]), brush([[185, 341], [198, 370], [205, 405], [207, 440], [205, 488]], 6.5, [.1, .8]), brush([[434, 325], [416, 341], [403, 362], [395, 380], [392, 397]], 4.6, [.1, .2])),
  fill('#386a16', curve([[307, 264, 1], [311, 262, 1], [313.5, 280], [312.5, 292, 1], [310, 276]])),
  fill(leaf, brush([[351, 383], [352, 370], [358, 350], [368, 327], [380, 305]], 4.4, [.8, .6]), curve([[344, 328, 1], [341, 342], [346, 353], [354, 359, 1], [354, 345], [350, 335]]), curve([[387, 344, 1], [372, 345], [360, 353], [356, 360, 1], [370, 360], [380, 354]]),
    curve([[360, 297, 1], [356, 310], [360, 322], [368, 329, 1], [369, 315], [366, 304]]), curve([[402, 314, 1], [386, 315], [374, 323], [370, 330, 1], [384, 331], [395, 325]]), curve([[393, 283, 1], [381, 292], [378, 302], [379, 311, 1], [389, 303], [394, 292]]), oval(335, 400, 11.3, 11.3)),
] })

/* The head */
const face = (name, more) => scene.part(name, { parent: 'head', ...more })
face('face', { shapes: [
  fill(skin, curve([[270, 50], [300, 62], [328, 85], [345, 112], [352, 140], [357, 162], [358.5, 185], [356, 206], [348, 226], [336, 244], [320, 258], [302, 267], [280, 272], [258, 270], [235, 262], [214, 249], [200, 235], [193, 224], [178, 222], [160, 216], [158, 190], [180, 150], [230, 100]])),
  fade('#c25a22', [290, 274], [282, 244], curve([[348, 226], [336, 244], [320, 258], [302, 267], [280, 272], [258, 270], [235, 262], [214, 249], [250, 240], [310, 235]]), false, .4),
  fill('#a34a20', curve([[203, 150, 1], [220, 144], [240, 133], [262, 114], [279, 90], [283, 62, 1], [284, 74], [279, 98], [260, 122], [240, 138], [220, 147]])),
  fill('#a34a20', curve([[190, 176, 1], [178, 189], [167, 200], [162, 212, 1], [161, 204], [168, 192], [180, 181]])),
  fill(line, brush([[171.5, 203], [174, 209], [180, 214]], 3, [.2, .4])),
] })
face('cheeks', { at: flat(.3), alpha: (t) => 80 + 20 * glad(t), shapes: [fade('#dc431c', [229, 214], [259, 214], oval(229, 214, 30, 25), true, .85), fade('#dc431c', [342, 190], [366, 190], curve([[322, 180], [336, 168], [356, 165], [358, 190], [354, 207], [338, 212], [324, 200]]), true, .85)] })
face('mouth', { joint: [296, 226], at: flat(.3), size: (t) => [100 - 24 * first(t) - 24 * second(t) - 10 * windUp(t) + 8 * glad(t), 100 - 45 * first(t) - 45 * second(t) - 20 * windUp(t) + 25 * glad(t)], turn: (t) => 4 * second(t) - 4 * first(t), shapes: [fill(ink, brush([[269, 221.5], [280, 230], [296, 234], [311, 229], [322, 217]], 5.8, [.75, .75]))] })
face('wrinkle', { at: flat(.3), shapes: [fill(line, brush([[325, 201], [332, 201], [337, 207]], 3.6, [.3, .3]))] })
const open = (t) => Math.max(8, 100 * (1 - Math.max(blink(t), ease(laugh(t) * 1.6))))
const seen = (t) => laugh(t) > .55 ? 0 : 100
;[[261.5, 181, 7.4, 10.4, 'left'], [325.5, 161.5, 7.8, 10, 'right']].forEach(([x, y, rx, ry, name]) => {
  face(`eye, ${name}`, { joint: [x, y], at: look, alpha: seen, size: (t) => [100, open(t)], shapes: [fill(ink, oval(x - 1, y - 2.6, rx, ry, -.1)), fill('#fff4e0', oval(x + 1.8, y - 7, 1.9, 2.3))] })
  face(`glad eye, ${name}`, { joint: [x, y], at: (t) => [0, 1 - 1.5 * laugh(t)], alpha: (t) => 100 - seen(t), size: (t) => [70 + 34 * laugh(t), 40 + 62 * laugh(t)], shapes: [fill(ink, brush([[x - 13, y + 4], [x - 7, y - 4], [x, y - 7], [x + 7, y - 5.5], [x + 13, y + 1]], 5.4, [.7, .7]))] })
})
face('nose', { at: flat(.6), shapes: [fade(lit, [313, 192], [299, 194], curve([[304, 182], [312, 190], [316, 199], [308, 206], [300, 198]]), false, .9), fill('#4d2410', brush([[305, 183], [312.5, 190.5], [316, 198], [312.5, 206], [304, 209], [296, 208]], 4, [.2, .3]))] })
const brow = (t) => -5 * first(t) - 6 * second(t) + 3.5 * windUp(t) + 1.5 * press(t) - 5 * laugh(t) + 1.5 * blink(t)
face('brow, left', { joint: [243, 138], at: (t) => [flat(.4)(t)[0], brow(t)], turn: (t) => 7 * second(t) + 5 * windUp(t), shapes: [fill(ink, brush([[223.5, 149], [232, 138], [244, 132], [254, 131], [261, 134]], 6.4, [.6, .7]))] })
face('brow, right', { joint: [322, 112], at: (t) => [flat(.4)(t)[0], brow(t) * (1 - .8 * second(t))], turn: (t) => -5 * windUp(t), shapes: [fill(ink, brush([[307, 119.5], [313, 112], [322, 108.8], [331, 111], [336.5, 115.5]], 6.4, [.7, .6]))] })
face('hair', { joint: [250, 120], turn: (t) => jiggle(t, .55), shapes: [
  fill(hair, curve([[281, 57, 1], [282, 72], [276, 90], [265, 106], [250, 121], [230, 134], [212, 143], [200, 150, 1], [196, 162], [190, 173], [180, 184], [168, 197], [161, 210], [160, 222], [165, 238], [178, 250], [193, 256.5], [208, 258, 1], [195, 265], [175, 269], [150, 266], [130, 261], [110, 254], [95, 243], [85, 228], [80, 210], [80, 190], [86, 173], [96, 157], [108, 142], [120, 125], [132, 100], [143, 80], [155, 60], [170, 45], [190, 31], [215, 20], [240, 16.5], [265, 18], [290, 26], [300, 45, 1]])),
  fill(hair, curve([[262, 20, 1], [290, 26], [315, 38], [335, 53], [352, 73], [365, 95], [378, 118], [392, 135], [410, 153], [421, 172], [423, 186], [418, 203], [408, 220], [395, 233], [378, 245], [358, 254], [336, 257, 1], [355, 246], [369, 228], [375, 204], [371, 183], [361, 166, 1], [357, 156], [352, 142], [346, 124], [338, 107], [326, 91], [310, 78], [295, 68], [280, 56, 1]])),
  fill(strand, curve([[160, 162, 1], [140, 175], [124, 190], [114, 210], [113, 230], [119, 245], [133, 258], [161, 267, 1], [146, 253], [133, 235], [131, 215], [138, 194], [150, 175]]), curve([[385, 155, 1], [400, 170], [410, 190], [411, 207], [401, 226], [383, 241, 1], [394, 222], [399, 203], [397, 180]])),
  fill(strand, brush([[151, 139], [170, 142], [195, 137], [220, 122], [237, 100], [247, 79]], 4.6, [.1, .1]), brush([[169, 153], [189, 156], [212, 147]], 3.6, [.1, .1])),
  fade(warm, [128, 62], [172, 92], curve([[262, 20], [240, 16.5], [215, 20], [190, 31], [170, 45], [155, 60], [143, 80], [132, 100], [120, 125], [108, 142], [96, 157], [86, 173], [81, 188], [120, 165], [160, 100], [220, 45]]), false, 1),
] })
/* The glasses sit a little lower while she looks down over them. */
const G = '#1c4a21'
const leftGlass = [[218, 176], [227, 163], [244, 154], [262, 152], [277, 157], [285, 168], [286, 181], [281, 194], [270, 204], [253, 208.5], [237, 204], [224, 192]]
const rightGlass = [[303, 160], [305, 146], [315, 135.5], [330, 129.5], [348, 127], [360.5, 128.5], [363, 146], [359, 165], [350, 177], [335, 184.5], [320, 182], [309, 173]]
face('glasses', { joint: [290, 165], at: (t) => { const [x, y] = flat(.45)(t); return [x, y + 1.5 * press(t) - 1.5 * glad(t)] }, shapes: [
  see(9, fill('#ffffff', curve(leftGlass), curve(rightGlass))),
  see(38, fill('#ffffff', brush([[232, 190], [238, 172], [250, 163]], 5, [.2, .2]), brush([[315, 168], [317, 152], [327, 142]], 5, [.2, .2]))),
  fill(G, ...loop(leftGlass, 6.4)), fill(G, ...loop(rightGlass, 6.4)), fill(G, brush([[284, 165], [291, 160], [303, 161]], 6.4, [1, 1])),
  fill(G, curve([[184, 180, 1], [194, 173], [210, 172], [220, 166], [224, 174], [219, 186], [208, 180, 1]]), curve([[346, 124.5, 1], [360, 124], [366.5, 127], [366, 134], [363, 144, 1], [356, 134]])),
] })
face('earring', { joint: [182, 208], turn: (t) => 3.2 * (lag(t) - head(t)) + 6 * bounce(t), shapes: [fill(gilt, oval(182, 221.5, 13, 13)), fill('#ffd94a', oval(180, 218, 9, 8.5)), fade(gold, [182, 236], [182, 222], oval(182, 221.5, 13, 13), false, .8)] })

/* The arm that presses */
const shoulder = [440, 330]
scene.part('sleeve', { parent: 'body', joint: shoulder, at: (t) => hand(t).map((n) => n * .62), turn: (t) => { const [x, y] = hand(t); return -.045 * x + .05 * y }, shapes: [
  fade(shade, [440, 478], [440, 425], curve([[412, 420], [470, 400], [506, 430], [506, 466], [470, 476], [430, 470]]), false, .8),
  fill(wool, curve([[473, 327], [490, 329], [515, 336], [537, 350], [552, 370], [560, 392], [560, 415], [552, 437], [540, 451], [520, 462], [500, 467], [470, 466], [440, 458], [418, 430], [412, 390], [424, 352], [446, 333]])),
  fade(sun, [490, 324], [486, 352], curve([[446, 333], [473, 327], [490, 329], [515, 336], [537, 350], [552, 370], [530, 372], [490, 350], [456, 352]]), false, .95),
  fade(shade, [530, 468], [512, 424], curve([[560, 405], [552, 437], [540, 451], [520, 462], [500, 467], [470, 466], [440, 458], [460, 440], [510, 430], [540, 400]]), false, 1),
  fill('#24500d', curve([[430, 366], [444, 355], [458, 350], [472, 349], [490, 353], [506, 364], [515, 380], [518, 397], [514, 416], [504, 434], [490, 446], [450, 440], [420, 410]])),
] })

/* The three things she can do */
const W = [[47, 198, 'hand'], [204, 349, 'people'], [354, 509, 'tick']]
const flatly = slabOn(plane([0, 0], [1, 0], [0, 1]))
const hop = [first, second, () => 0]
W.forEach(([from, to, name], k) => {
  const chosen = k === 2
  scene.part(`${name}, edge`, { shapes: [fill(chosen ? gold : mintLow, flatly(from, 464, to, 590, 33))] })
  scene.part(name, { joint: [(from + to) / 2, 520], at: (t) => [0, chosen ? 6 * down(t) - 3 * bounce(t) : -4 * hop[k](t)], shapes: [
    fill(chosen ? yellow : mint, flatly(from, 457, to, 583, 33)), fade(chosen ? '#fff08a' : '#f4fbd8', [(from + to) / 2, 455], [(from + to) / 2, 505], flatly(from, 457, to, 583, 33), false, .9), fade(chosen ? gilt : '#c5e39e', [(from + to) / 2, 586], [(from + to) / 2, 520], flatly(from, 457, to, 583, 33), false, .9),
  ] })
})
scene.part('stop', { parent: 'hand', joint: [126, 566], turn: (t) => 9 * first(t) * Math.sin((t - .7) * 11), shapes: [
  fill(sign, flatly(101, 478, 113, 540, 6), flatly(116, 470, 129, 540, 6.4), flatly(132, 477, 144.5, 540, 6), flatly(147, 491, 160, 540, 6.4), curve([[101, 514, 1], [160, 514, 1], [160, 530], [154, 550], [142, 561], [125, 565], [109, 560], [97, 547], [88, 530], [81, 518], [82, 514.5], [89, 514], [95, 520], [101, 528, 1]])),
] })
const person = (x, y) => [oval(x, y - 40, 15.2, 15.2), curve([[x - 28, y + 6], [x - 25, y - 7], [x - 14, y - 18], [x, y - 21.5], [x + 14, y - 18], [x + 25, y - 7], [x + 28, y + 6], [x + 26, y + 9, 1], [x - 26, y + 9, 1]])]
const jump = (t, by) => -7 * second(t) * Math.max(0, Math.sin((t - 2.1 - by) * 8.5))
scene.part('friend', { parent: 'people', at: (t) => [0, jump(t, .18)], shapes: [fill(sign, ...person(301, 543))] })
scene.part('friend in front', { parent: 'people', at: (t) => [0, jump(t, 0)], shapes: [fill('#d8efb4', curve([[222, 556, 1], [222, 540], [234, 522], [255, 516], [276, 522], [288, 540], [288, 556, 1]]), oval(257, 503, 19, 19)), fill(sign, ...person(256, 543))] })
scene.part('yes', { parent: 'tick', joint: [432, 520], size: (t) => { const s = 100 - 9 * down(t) + 16 * (t > UP ? Math.exp(-4 * (t - UP)) * Math.cos(9 * (t - UP)) : 0) * ease((t - UP) / .08); return [s, s] }, shapes: [fill(sign, brush([[398, 521], [408, 531], [421, 545, 1], [432, 533], [446, 516], [466, 491]], 13, [1, 1]))] })
/* A ring goes out from the button. */
;[0, .16].forEach((wait, k) => scene.part(`ring ${k + 1}`, { joint: [431, 520], size: (t) => { const s = 100 + (k ? 26 : 17) * ease((t - PRESS - wait) / .75); return [s, s * (k ? 1.03 : 1.02)] }, alpha: (t) => t < PRESS + wait ? 0 : 75 * (1 - ease((t - PRESS - wait) / .75)), shapes: [fill(k ? '#f6d648' : gilt, flatly(354, 457, 509, 583, 33), hole(flatly(359, 462, 504, 578, 29)))] }))

const poke = (t) => 5 * press(t) - 4 * windUp(t)
const wrist = [476, 392]
scene.part('arm', { joint: wrist, at: hand, turn: (t) => -2.5 * windUp(t) + 1.5 * press(t) + .1 * hand(t)[0] })
const part = (name, more) => scene.part(name, { parent: 'arm', ...more })
part('shadow of the finger', { alpha: (t) => 100 * ease((press(t) - .55) / .4), shapes: [see(75, fill('#a8780c', curve([[426, 456, 1], [430, 457], [426, 472], [420, 484], [410, 491], [402, 487], [396, 478], [410, 470]])))] })
const curl = (k) => (t) => 3.5 * press(t) - 3 * windUp(t) + 1.2 * wave(t, 4, k * .12) + 2 * second(t) * Math.sin(t * 7 + k)
;[[484, 424, [[474, 400], [500, 396], [509, 412], [501, 431], [492, 441], [483, 447], [476, 443], [472, 425]]], [462, 420, [[450, 400], [480, 400], [484, 424], [479, 442], [471, 451], [461, 453.5], [454, 448], [450, 426]]], [441, 416, [[428, 398], [456, 398], [461, 420], [455, 444], [449, 451], [440, 454.5], [432, 452], [427, 440], [427, 418]]]].forEach(([x, y, points], k) => part(`finger ${4 - k}`, { joint: [x + 3, y - 22], turn: curl(k), shapes: [fill(skin, curve(points)), ...(k < 2 ? [fill(line, k ? brush([[464, 410], [460, 428], [452, 449]], 4.6, [.15, .8]) : brush([[487, 413], [484, 428], [477, 445]], 4.6, [.15, .8]))] : [])] }))
part('back of the hand', { shapes: [
  fill(skin, curve([[398, 412], [403, 392], [412, 376], [428, 364.5], [445, 357], [465, 354.5], [485, 356.5], [500, 364], [510, 378], [512, 396], [507, 410], [492, 414], [470, 412], [440, 414], [420, 424]])),
  fade('#c75f28', [512, 410], [474, 388], curve([[500, 364], [510, 378], [512, 396], [507, 410], [492, 414], [470, 412], [480, 380]]), false, .6),
] })
part('first finger', { joint: [416, 398], turn: poke, shapes: [
  fill(line, brush([[437, 406], [433.5, 426], [427.5, 450]], 5, [.15, .8])),
  fill(skin, curve([[400, 402], [412, 388], [430, 388], [437, 404], [433, 426], [428, 450], [424, 471], [418, 482], [410, 486.5], [402, 482], [397, 471], [394, 456], [394, 438], [396, 419]])),
  fade(lit, [393, 420], [412, 424], curve([[400, 402], [412, 392], [416, 402], [410, 430], [408, 465], [399, 474], [394, 456], [394, 438], [396, 419]]), false, .55),
] })
part('light on the hand', { shapes: [fade(lit, [420, 360], [436, 390], curve([[397, 415], [403, 392], [412, 376], [428, 364.5], [445, 357], [465, 354.5], [482, 356], [466, 372], [436, 384], [414, 408]]), false, .85)] })

export default scene
