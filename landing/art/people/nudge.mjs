/* The teenager in setup: a message comes in, he starts to answer, and a calm note makes him stop, read it and take his words back. */
import { Scene, brush, curve, ease, fade, fill, hump, oval, path, reach, see } from './rig.mjs'

const skin = '#e47630', lit = '#fba43f', line = '#7a3513', under = '#7a3818', hair = '#251b13', arc = '#120f0b', glow = '#9b5723'
const shirt = '#17391f', fold = '#0b2712', olive = '#7d8420', lime = '#acd343', paper = '#f9f0db', ink = '#1b5a3a', note = '#ffd131'
const LOOP = 10
const wrap = (t) => (t % LOOP + LOOP) % LOOP
const later = (f, by) => (t) => f(wrap(t - by))
const wave = (t, times, shift = 0) => Math.sin((t / LOOP * times + shift) * 2 * Math.PI)

/* The story, in seconds */
const ARRIVES = .5, TYPES = [1.75, 2.02, 2.36, 2.62, 3.0], NOTE = 3.3, READ = 6.05, DELETES = [6.7, 6.98, 7.26, 7.54, 7.8], CLEAR = 9.15
const pop = (from) => (t) => { const s = t - from; return s <= 0 ? 0 : 1 - Math.exp(-11 * s) * Math.cos(13 * s) }
const gone = (t) => ease((t - CLEAR) / .35)
const alarm = (t) => ease((t - NOTE - .12) / .28) * (1 - ease((t - READ + .55) / .5)) // how surprised he is
const relief = (t) => ease((t - READ + .45) / .55) * (1 - ease((t - LOOP + .9) / .8))

/* The phone leans, so what is on it is placed in its own width (a) and height (b), both from 0 to 1. */
const at = (a, b) => [381 + 108 * a - 47 * b, 230 + 8.5 * a + 219 * b]
const hold = [425, 500] // the wrist that holds it
const knock = (t) => [...TYPES, ...DELETES].reduce((sum, k) => sum + (t > k ? Math.exp(-13 * (t - k)) * Math.sin(26 * (t - k)) : 0), 0)
const buzz = (t) => t > NOTE ? Math.exp(-7 * (t - NOTE)) * Math.sin(52 * (t - NOTE)) : 0
const lean = (t) => 1.1 * wave(t, 2) + .9 * knock(t) + 1.3 * buzz(t) - 3.2 * alarm(t) * (1 - .25 * wave(t, 3))
const elbowFar = [372, 590]
const turn = ([x, y], [cx, cy], deg) => { const r = deg * Math.PI / 180, c = Math.cos(r), s = Math.sin(r); return [cx + (x - cx) * c - (y - cy) * s, cy + (x - cx) * s + (y - cy) * c] }
const phoneTurn = (t) => lean(t) * .55
const onPhone = (t, a, b) => turn(turn(at(a, b), hold, phoneTurn(t)), elbowFar, lean(t) * .45)

/* The hand that types: where the tip of the finger is */
const tip = [366, 405], wrist = [240, 482]
const keysHit = [[.2, .765], [.42, .69], [.25, .85], [.58, .765], [.36, .69]], del = [.86, .85]
const taps = [...TYPES.map((when, k) => ({ when, to: keysHit[k] })), ...DELETES.map((when) => ({ when, to: del }))]
const press = (t) => Math.max(0, ...taps.map(({ when }) => hump(t, when - .1, when, when + .035, when + .15)))
const rest = (t) => { const [x, y] = onPhone(t, .12, .78); return [x - 7 + 2 * wave(t, 3), y + 4 + 3 * wave(t, 2, .2)] }
const away = (t) => { const [x, y] = onPhone(t, .12, .78); return [x - 24 + 1.5 * wave(t, 4), y - 12 + 3 * wave(t, 4, .25)] } // the finger hangs in the air
const goal = (t) => {
  const stops = [[0, rest], [TYPES[0] - .4, rest], ...TYPES.map((when, k) => [when, (s) => onPhone(s, ...keysHit[k]), true]), [NOTE + .28, away], [READ - .05, away],
    ...DELETES.map((when) => [when, (s) => onPhone(s, ...del), true]), [DELETES.at(-1) + .55, rest], [LOOP, rest]]
  let k = 0
  while (k < stops.length - 2 && t > stops[k + 1][0]) k++
  const [from, a, hitA] = stops[k], [to, b, hitB] = stops[k + 1], span = to - from
  const x = hitB && hitA ? ease((t - from - .06) / (span - .1)) : ease((t - from - (hitA ? .06 : 0)) / (span - (hitA ? .06 : 0)))
  const [ax, ay] = a(t), [bx, by] = b(t), hop = hitA && hitB ? 9 * Math.sin(Math.PI * x) : 0
  const up = hitB && !hitA ? 10 * Math.sin(Math.PI * x) : 0
  return [ax + (bx - ax) * x - hop * .4, ay + (by - ay) * x - hop - up]
}
const lifted = (t) => 1 - press(t)

/* Body and head */
const breathe = (t) => wave(t, 3)
const body = (t) => [-3.5 * alarm(t) + .8 * wave(t, 1), 1.1 * breathe(t) - 2.5 * alarm(t) + 1.5 * relief(t)]
const notice = (t) => hump(t, ARRIVES + .05, ARRIVES + .35, 1.3, 1.8)
const nod = (t) => hump(t, 6.25, 6.45, 6.5, 6.75) + .7 * hump(t, 6.8, 7, 7.05, 7.3)
const head = (t) => 1.3 * wave(t, 2, .1) - 5.5 * alarm(t) * (1 - .35 * ease((t - NOTE - 1) / .8)) + 2.4 * relief(t) + 3 * nod(t) + 1.5 * notice(t) + .5 * knock(t)
const lag = later(head, .11)
const jiggle = (t, much = 1) => much * (lag(t) - head(t))
const blinks = [.2, 1.45, NOTE + .1, 4.75, READ - .15, 8.35]
const blink = (t) => Math.max(0, ...blinks.map((s) => hump(t, s, s + .07, s + .09, s + .2)))
const read = (t) => t > 3.9 && t < 5.6 ? path([[3.9, 0], [4.3, 1], [4.45, -.4], [4.75, .9], [4.9, -.4], [5.25, .8], [5.6, 0]])(t) : 0
const look = (t) => [1.6 * notice(t) + 1.6 * alarm(t) + 2.2 * read(t) + .7 * relief(t), 1.4 * (1 - alarm(t)) - 3.2 * alarm(t) - 1.5 * notice(t) + .5 * read(t)]

const scene = new Scene('Heads-up', 540, 569, LOOP)
const add = scene.part.bind(scene)
add('stage', { at: () => [19, 0] })
scene.part = (name, more) => add(name, { parent: 'stage', ...more })

/* A shape with round corners, and one that lies on the phone's glass */
function rounded(points, r) {
  const K = .5523, i = [], o = [], v = []
  points.forEach(([x, y], k) => {
    const a = points[(k - 1 + points.length) % points.length], b = points[(k + 1) % points.length]
    const to = ([p, q]) => { const d = Math.hypot(p - x, q - y), s = Math.min(r, d / 2); return [(p - x) / d * s, (q - y) / d * s] }
    const u = to(a), w = to(b)
    v.push([x + u[0], y + u[1]], [x + w[0], y + w[1]])
    i.push([0, 0], [-w[0] * K, -w[1] * K])
    o.push([-u[0] * K, -u[1] * K], [0, 0])
  })
  return { i, o, v, c: true }
}
const slab = (a, b, c, d, r) => rounded([at(a, b), at(c, b), at(c, d), at(a, d)], r)
const move = (points, x, y) => points.map(([a, b, c]) => [a + x, b + y, c])

/* Far arm */
scene.part('body', { joint: [230, 560], at: body })
scene.part('far sleeve', { parent: 'body', joint: [330, 400], turn: (t) => .6 * lean(t), shapes: [
  fill(under, curve([[312, 500], [335, 492], [356, 486], [372, 500], [366, 522], [335, 520], [314, 530]])),
  fill(skin, curve([[312, 522], [330, 511], [352, 504], [366, 500], [385, 520], [392, 570], [390, 600], [312, 600]])),
  fill(shirt, curve([[290, 340], [318, 352], [334, 385], [345, 430], [356, 475], [366, 497, 1], [355, 499], [334, 503], [312, 514, 1], [290, 480]])),
  fill(lime, curve([[290, 396, 1], [336, 402, 1], [345, 441, 1], [290, 437, 1]])),
  fill(fold, curve([[300, 420, 1], [312, 470], [313, 512, 1], [322, 508, 1], [318, 465]])),
] })
scene.part('far arm', { joint: elbowFar, at: body, turn: (t) => lean(t) * .45, shapes: [
  fill(skin, curve([[352, 519], [367, 493], [386, 468], [400, 440], [470, 430], [462, 465], [446, 482], [431, 518], [414, 550], [402, 580], [380, 610], [345, 610], [336, 575], [340, 545]])),
  fade(lit, [368, 492], [368, 524], curve([[352, 519], [367, 493], [384, 471, 1], [372, 510], [350, 560], [340, 545]]), true, .85),
  fade('#c55a24', [436, 520], [408, 505], curve([[462, 465], [446, 482], [431, 518], [414, 550], [402, 580], [380, 580], [420, 470]]), false, .7),
  fill(line, brush([[354, 517], [346, 530], [339, 545]], 3.4, [1, .2])),
] })
scene.part('held', { parent: 'far arm', joint: hold, turn: phoneTurn })
scene.part('palm', { parent: 'held', shapes: [
  fill(skin, curve([[388, 480], [400, 440], [450, 400], [478, 396], [492, 405], [493, 420], [487, 436], [468, 460], [445, 482], [420, 510], [396, 505]])),
] })

/* The phone */
const held = (name, more) => scene.part(name, { parent: 'held', ...more })
const shell = curve([[374, 236], [383, 224], [399, 219], [440, 221.5], [487, 225], [501, 233], [507, 249], [500, 288], [488, 335], [472, 398], [457, 453], [447, 468], [428, 474], [395, 472], [351, 467], [337, 459], [333, 438], [343, 385], [358, 305]])
held('phone', { shapes: [
  fill('#0c2612', shell),
  fill('#1c4627', curve([[375, 238], [384, 226], [400, 220], [440, 223], [479, 227], [492, 234], [496, 248], [489, 288], [476, 335], [459, 398], [447, 445], [438, 460], [422, 465], [395, 463], [350, 459], [338, 451], [334, 437], [345, 385], [360, 305]])),
  fade('#8f9a2c', [352, 320], [366, 323], curve([[374, 236], [383, 224], [399, 219], [404, 228], [384, 240], [345, 437], [333, 438], [343, 385], [358, 305]]), false, .95),
  fade('#8f9a2c', [430, 219], [429, 229], curve([[374, 236], [383, 224], [399, 219], [440, 221.5], [487, 225], [495, 232], [440, 233], [390, 232]]), false, .8),
  fill('#d3f0a8', slab(0, 0, 1, 1, 17)),
  fill('#93bd80', slab(0, .8, 1, 1, 17), slab(0, .615, 1, .87, .1)),
] })
const row = (b, n, from, step = .154) => Array.from({ length: n }, (_, k) => [from + k * step, b])
const pads = [...row(.69, 6, .115), ...row(.765, 5, .2), ...row(.84, 5, .1, .148), del]
held('keys', { shapes: [fill('#6f9c60', ...pads.map(([a, b]) => slab(a - .058, b - .024, a + .058, b + .034, 4))), fill(paper, ...pads.map(([a, b]) => slab(a - .058, b - .029, a + .058, b + .027, 4))),
  fill('#6f9c60', slab(.22, .902, .74, .964, 5)), fill(paper, slab(.22, .897, .74, .957, 5)),
  fill(ink, brush([at(.835, .839), at(.89, .839)], 2.4, [1, 1]), brush([[...at(.857, .826)], [...at(.834, .839), 1], [...at(.857, .853)]], 2.4, [1, 1]))] })
/* A key goes dark while the finger is on it. */
;[...new Set(taps.map(({ to }) => to))].forEach((to, k) => {
  const [a, b] = pads.reduce((best, p) => Math.hypot(p[0] - to[0], (p[1] - to[1]) * 2) < Math.hypot(best[0] - to[0], (best[1] - to[1]) * 2) ? p : best)
  held(`pressed ${k + 1}`, { alpha: (t) => 90 * Math.max(0, ...taps.filter((tap) => tap.to === to).map(({ when }) => hump(t, when - .03, when, when + .05, when + .22))), shapes: [fill('#c9e39a', slab(a - .058, b - .026, a + .058, b + .03, 4))] })
})
/* What he is sent */
const bubble = (from, corner) => ({ joint: corner, size: (t) => { const s = 100 * pop(from)(t); return [s, s] }, alpha: (t) => 100 * ease((t - from) / .08) * (1 - gone(t)) })
const push = (t) => 47 * (pop(NOTE)(t)) * (t > NOTE ? 1 : 0) * (1 - gone(t)) // the note pushes the chat down
const slide = (t) => [-.2146 * push(t), push(t)]
held('chat', { at: slide })
scene.part('message', { parent: 'chat', ...bubble(ARRIVES, at(.09, .27)), shapes: [
  fill(paper, slab(.09, .08, .7, .25, 9), curve([[...at(.25, .24), 1], [...at(.085, .285), 1], [...at(.09, .19), 1]])),
  fill('#7d8a63', slab(.17, .122, .6, .143, 2.4), slab(.17, .182, .46, .203, 2.4)),
] })
/* What he is writing: a word for every tap, and one less for every tap on delete */
held('field', { shapes: [fill('#eefbd6', slab(.06, .505, .94, .59, 9.5))] })
const words = [[.13, .24], [.27, .33], [.36, .5], [.53, .61], [.64, .78]]
words.forEach(([a, c], k) => held(`word ${k + 1}`, { joint: at(a, .548), size: (t) => { const s = 100 * Math.min(1.12, pop(TYPES[k])(t)) * (1 - ease((t - DELETES[4 - k]) / .1)); return [s, s] }, alpha: (t) => t > TYPES[k] && t < DELETES[4 - k] + .12 ? 100 : 0, shapes: [fill(ink, slab(a, .536, c, .56, 2.6))] }))
/* The calm note */
held('note', { joint: at(.5, .13), at: (t) => { const y = -30 * (1 - Math.min(1.12, pop(NOTE)(t))) * (t > NOTE ? 1 : 1) - 26 * gone(t); return [-.2146 * y, y] },
  size: (t) => { const s = 100 + 3.5 * Math.exp(-4 * Math.max(0, t - NOTE)) * (t > NOTE ? 1 : 0); return [s, s] }, alpha: (t) => 100 * ease((t - NOTE) / .12) * (1 - gone(t)), shapes: [
  see(22, fill('#3b5b20', slab(.05, .062, .97, .247, 11))),
  fill(note, slab(.05, .045, .95, .23, 11)),
] })
const S = at(.185, .137)
const noteAlpha = (t) => 100 * ease((t - NOTE) / .12) * (1 - gone(t))
scene.part('shield', { parent: 'note', joint: S, alpha: noteAlpha, turn: (t) => 4.5 + (t > NOTE + .1 ? 16 * Math.exp(-4 * (t - NOTE - .1)) * Math.sin(12 * (t - NOTE - .1)) : 0), shapes: [
  fill(shirt, curve(move([[0, -13, 1], [6, -9.5], [11, -8.5, 1], [11, 0], [7, 8.5], [0, 13.5, 1], [-7, 8.5], [-11, 0], [-11, -8.5, 1], [-6, -9.5]], ...S))),
  fill(note, brush(move([[-4.8, .3], [-1.4, 4], [5, -4]], ...S), 3.4, [1, 1])),
] })
scene.part('note, words', { parent: 'note', alpha: noteAlpha, shapes: [fill(shirt, slab(.33, .092, .8, .117, 2.7)), fill('#8a7418', slab(.33, .152, .86, .172, 2.2), slab(.33, .19, .62, .21, 2.2))] })

/* The fingers around the phone */
const clasp = (k) => (t) => -5 * ease(alarm(t)) + 2.5 * hump(t, 8.2 + k * .07, 8.35 + k * .07, 8.4 + k * .07, 8.6 + k * .07)
held('far finger 1', { joint: [499, 360], turn: clasp(0), shapes: [
  fill(skin, curve([[475, 352], [480, 338], [492, 333], [503, 341], [507, 357], [504, 370], [498, 380], [488, 366], [479, 361]])), fade(lit, [482, 335], [488, 350], curve([[475, 352], [480, 338], [492, 333], [503, 341], [495, 348], [482, 356]]), false, .6)] })
held('far finger 2', { joint: [499, 392], turn: clasp(1), shapes: [
  fill(line, curve([[479, 361], [490, 365], [499, 375], [500, 381], [488, 374]])),
  fill(skin, curve([[462, 379], [467, 368], [477, 364], [490, 367], [500, 377], [502, 391], [497, 407], [490, 408], [483, 398], [470, 393]])), fade(lit, [468, 366], [474, 380], curve([[462, 379], [467, 368], [477, 364], [490, 367], [480, 378], [468, 386]]), false, .6)] })
held('far finger 3', { joint: [488, 420], turn: clasp(2), shapes: [
  fill(line, curve([[470, 392], [483, 397], [492, 408], [492, 412], [480, 404]])),
  fill(skin, curve([[454, 407], [458, 397], [470, 394], [483, 398], [492, 408], [493, 421], [486, 437], [474, 432], [460, 420]])), fade(lit, [460, 395], [466, 409], curve([[454, 407], [458, 397], [470, 394], [480, 398], [470, 407], [460, 414]]), false, .6),
  fill(line, brush([[460, 420], [467, 425], [472, 434]], 3, [1, .4]))] })

/* The body */
scene.part('back hair', { parent: 'body', joint: [215, 268], turn: head, shapes: [fill(hair, curve([[150, 195], [168, 214], [172, 228], [178, 240, 1], [195, 235], [200, 190], [170, 180]]))] })
scene.part('shirt', { parent: 'body', joint: [230, 569], size: (t) => [100, 100 + .5 * breathe(t)], shapes: [
  fill(shirt, curve([[92, 345], [112, 322], [140, 303], [157, 290], [200, 300], [243, 306], [267, 315], [290, 327], [310, 343], [322, 360], [331, 380], [330, 430], [320, 480], [318, 530], [321, 600, 1], [124, 600, 1], [112, 480], [90, 400]])),
  fill(lime, curve([[100, 374, 1], [122, 374], [160, 377], [200, 383], [233, 388], [273, 394], [334, 403, 1], [333, 442, 1], [290, 437], [243, 432], [190, 427], [140, 423], [100, 420, 1]])),
  fill(fold, curve([[280, 490], [310, 470], [314, 520], [290, 530], [255, 552], [228, 580], [180, 580], [230, 530]])),
] })
scene.part('neck', { parent: 'body', joint: [205, 300], turn: (t) => .35 * head(t), shapes: [
  fill(skin, curve([[182, 215], [178, 234], [173, 253], [164, 272], [153, 288], [166, 305], [183, 318], [203, 327], [223, 330], [237, 327], [243, 318], [244, 303], [245, 288], [246, 250]])),
  fade(lit, [164, 262], [178, 268], curve([[182, 215], [178, 234], [173, 253], [164, 272], [153, 288], [166, 300], [182, 275], [192, 235]]), false, .8),
  fill(under, curve([[187, 226, 1], [191, 243], [200, 264], [213, 284], [228, 300], [243, 306, 1], [246, 285], [240, 260], [200, 215]])),
] })

/* The head */
scene.part('head', { parent: 'body', joint: [215, 268], turn: head, at: (t) => [-1.5 * alarm(t), 1.5 * nod(t)] })
const face = (name, more) => scene.part(name, { parent: 'head', ...more })
face('hair, right', { joint: [345, 120], turn: (t) => jiggle(t, 1.2), shapes: [fill(hair, curve([[318, 100], [380, 123, 1], [386, 140], [382, 157], [371, 168], [360, 172, 1], [358, 184], [350, 195], [333, 202, 1], [325, 180]]))] })
face('face', { shapes: [
  fill(skin, curve([[343, 150], [342, 170], [340, 183], [334, 201], [328, 219], [320, 240], [309, 259], [294, 275], [277, 286], [260, 290], [244, 289], [229, 282], [213, 267], [200, 249], [192, 232], [187, 214], [188, 150], [220, 100], [330, 100]])),
  fade('#c9602a', [285, 292], [270, 262], curve([[320, 240], [309, 259], [294, 275], [277, 286], [260, 290], [244, 289], [229, 282], [250, 262], [290, 250]]), false, .45),
] })
const flat = (much) => (t) => { const [x, y] = look(t); return [x * much, y * much] } // the face turns a little with the eyes
face('cheeks', { at: flat(.35), alpha: (t) => 84 + 16 * relief(t), shapes: [fade('#db3f1c', [240, 213], [273, 213], oval(240, 213, 33, 30), true, .85),
  fade('#db3f1c', [309, 233], [329, 233], curve([[290, 225], [305, 214], [327, 219], [322, 236], [314, 250], [300, 251], [290, 240]]), true, .85)] })
face('mouth, smile', { joint: [268, 247], at: flat(.35), alpha: (t) => alarm(t) > .5 ? 0 : 100, size: (t) => [100 - 45 * alarm(t) + 9 * relief(t), 100 - 60 * alarm(t) + 22 * relief(t)], shapes: [fill(hair, brush([[248, 236], [255, 247], [266, 255], [278, 257], [288, 253.5]], 5.4, [.8, .8]))] })
face('mouth, oh', { joint: [270, 248], at: flat(.35), alpha: (t) => alarm(t) > .5 ? 100 : 0, size: (t) => { const o = 1 - ease((t - NOTE - 1) / .6); return [70 + 50 * (1 - o), 45 + 55 * o] }, shapes: [fill('#4a1a10', oval(270, 249, 7, 6.2, .15))] })
const small = (t) => 100 * Math.max(.1, 1 - blink(t))
face('eye, left', { joint: [261, 199], at: look, size: (t) => [100 + 6 * alarm(t), small(t) * (1 + .1 * alarm(t) - .1 * relief(t))], shapes: [fill(hair, oval(261, 199, 7.8, 10.6, .2)), fill('#fff4e0', oval(263.6, 194.6, 1.9, 2.2))] })
face('eye, right', { joint: [312.5, 213.5], at: look, size: (t) => [100 + 6 * alarm(t), small(t) * (1 + .1 * alarm(t) - .1 * relief(t))], shapes: [fill(hair, oval(312.5, 213.5, 6.8, 10, .3)), fill('#fff4e0', oval(315, 209.4, 1.7, 2))] })
face('nose', { at: flat(.6), shapes: [
  fade(lit, [297, 222], [284, 222], curve([[292.5, 205], [297, 218], [300, 229], [294, 236], [286, 232], [290, 218]]), false, 1),
  fill(line, brush([[293, 206], [296, 219], [299.5, 228], [297, 235], [289, 238], [278, 234.5]], 4.2, [.2, .3]))] })
const up = (t) => -7.5 * alarm(t) * (1 - .45 * ease((t - NOTE - 1) / .8)) - 2 * notice(t) + 2 * blink(t) - 1.5 * relief(t)
const brows = (much) => (t) => { const [x, y] = look(t); return [x * .4, y * .3 + up(t) * much] }
face('brow, left', { joint: [262, 157], at: brows(1), turn: (t) => -5 * alarm(t), shapes: [fill(hair, brush([[242, 161], [251, 155], [262, 153], [273, 155], [281, 160]], 9.6, [.75, .75]))] })
face('brow, right', { joint: [325, 177], at: brows(.85), turn: (t) => 4 * alarm(t), shapes: [fill(hair, brush([[315, 173.5], [322, 172.5], [330, 178], [335.5, 187]], 9, [.8, .7]))] })
/* The curls: one shape, with a few that bounce by themselves */
const curls = [[133, 115.5, 1], [127, 103], [126, 87], [133, 68], [147, 58], [162, 55], [172.5, 57, 1], [174, 42], [183, 27], [197, 18.5], [213, 16.5], [229, 20.5], [238, 27.5, 1], [248, 17], [263, 10.5], [277, 9.5], [293, 15], [305, 28], [311, 44, 1], [320, 40], [333, 39], [348, 45], [357, 58], [359, 77.5, 1], [370, 80], [381, 91], [385, 107], [380.5, 123, 1]]
const fringe = [[383, 140, 1], [371, 155], [357, 158], [343, 155, 1], [333, 152], [324, 146], [319, 138, 1], [310, 143], [298, 143], [287, 136], [281, 125, 1], [270, 131], [257, 130.5], [246, 127], [240, 121, 1], [237, 133], [230, 143], [220, 148, 1], [218, 163], [212, 177], [206, 182, 1], [200, 178], [175, 190], [152, 196], [143, 188], [137, 177], [138, 166, 1], [128, 160], [123, 141], [126, 123]]
face('hair', { joint: [255, 170], turn: (t) => jiggle(t, .8), shapes: [
  fill(hair, curve([...curls, ...fringe])),
  fade(glow, [146, 54], [155, 76], curve([[127, 95], [126, 87], [133, 68], [147, 58], [162, 55], [178, 57], [172, 75], [150, 82]]), false, .95),
  fade(glow, [205, 13], [211, 46], curve([[173, 55], [174, 42], [183, 27], [197, 18.5], [213, 16.5], [229, 20.5], [239, 28], [232, 45], [205, 52]]), false, .95),
  fade(glow, [270, 5], [271, 38], curve([[239, 28], [248, 17], [263, 10.5], [277, 9.5], [293, 15], [305, 28], [309, 40], [290, 40], [250, 42]]), false, .95),
  fade(glow, [345, 38], [334, 62], curve([[313, 44], [320, 40], [333, 39], [348, 45], [357, 58], [359, 74], [345, 66], [325, 52]]), false, .95),
  fade(glow, [382, 86], [364, 102], curve([[361, 79], [370, 80], [381, 91], [385, 107], [381, 120], [370, 106]]), false, .95),
  fill(arc, brush([[184, 88], [189, 101], [203, 110], [218, 108], [228, 91]], 8, [.1, .1]), brush([[248, 71], [236, 76], [232, 88], [238, 101]], 6, [.1, .1]), brush([[286, 63], [285, 77], [275, 86], [261, 86]], 6.5, [.1, .1]), brush([[331, 84], [330, 100], [319, 111], [306, 112], [293, 105]], 8, [.1, .1]), brush([[361, 118], [359, 130], [347, 137], [332, 131]], 6.5, [.1, .1])),
] })
face('ear', { joint: [195, 185], turn: (t) => jiggle(t, .6), shapes: [
  fill(skin, curve([[202, 183], [200, 168], [193, 158], [177, 152], [161, 158], [152, 171], [149, 187], [155, 203], [167, 213], [180, 217], [192, 217], [200, 205]])),
  fade(lit, [160, 158], [170, 170], curve([[200, 168], [193, 158], [177, 152], [161, 158], [152, 171], [149, 187], [155, 200], [168, 180], [184, 166]]), false, .85),
  fill(line, brush([[169, 174.5], [177, 175], [184, 183], [187, 197]], 4.6, [.3, .7])),
] })

/* The arm that types */
const N = { shoulder: [84, 370], elbow: [84, 560], wrist }
const knuckle = [294, 392]
const poke = (t) => -7 * lifted(t) + 5 * press(t) - 7 * alarm(t) // the first finger lifts and presses
const bend = (t) => -6 * alarm(t) + 2.5 * lifted(t)
const arm = (t) => {
  // The tip should be at the goal: take off what the finger and the hand turn by themselves.
  const end = turn(turn(tip, knuckle, poke(t)), wrist, bend(t)), [x, y] = goal(t)
  return reach(N.shoulder, N.elbow, N.wrist, [N.shoulder[0] + body(t)[0], N.shoulder[1] + body(t)[1]], [wrist[0] + x - end[0], wrist[1] + y - end[1]])
}
const wristAt = (t) => { const end = turn(turn(tip, knuckle, poke(t)), wrist, bend(t)), [x, y] = goal(t); return [x - end[0], y - end[1]] }
scene.part('inside the sleeve', { parent: 'body', joint: [146, 297], turn: (t) => .66 * arm(t).upper, shapes: [fill(under, curve([[20, 494], [44, 474], [90, 460], [150, 462], [162, 484], [130, 500], [80, 512], [44, 517], [28, 512]]))] })
scene.part('near arm, upper', { joint: N.shoulder, at: body, turn: (t) => arm(t).upper, shapes: [
  fill(skin, curve([[36, 470], [40, 505], [44, 533], [51, 560], [70, 600], [135, 600], [165, 520], [158, 480], [90, 440]])),
  fill(under, curve([[36, 490], [55, 478], [80, 470], [105, 467], [160, 466], [160, 488], [112, 479], [80, 481], [58, 489], [40, 502]])),
] })
scene.part('near arm, lower', { joint: N.elbow, at: (t) => arm(t).elbow, turn: (t) => arm(t).fore, shapes: [
  fill(skin, curve([[48, 548], [58, 520], [93, 520], [112, 508], [138, 498], [167, 487], [200, 470], [228, 456], [246, 450], [268, 480], [257, 499], [240, 514], [227, 527], [205, 548], [183, 570], [160, 594], [100, 608], [62, 590]])),
  fade(lit, [158, 482], [158, 540], curve([[93, 532], [112, 508], [138, 498], [167, 487], [200, 470], [216, 462, 1], [200, 492], [150, 525], [105, 545]]), true, .95),
  fade('#c9602a', [215, 545], [185, 520], curve([[257, 499], [240, 514], [227, 527], [205, 548], [183, 570], [160, 594], [130, 580], [200, 510]]), false, .55),
  fill(line, brush([[139, 498.5], [120, 507], [104, 518], [93, 533]], 3.4, [1, .2])),
] })
scene.part('near sleeve', { parent: 'body', joint: [146, 297], turn: (t) => .66 * arm(t).upper, shapes: [
  fill(shirt, curve([[153, 287, 1], [133, 293.5], [100, 305.5], [80, 317], [60, 333], [44, 356], [33, 380], [23, 410], [16, 453], [13, 480], [13, 498], [20, 510], [32, 517], [42, 518, 1], [40, 503], [44, 490], [66, 477], [100, 471], [135, 473], [139, 490], [152, 492, 1], [172, 483, 1], [160, 440], [146, 405], [130, 378], [112, 361, 1], [150, 352], [168, 325], [160, 296]])),
  fill(lime, curve([[25, 407, 1], [40, 394], [67, 380], [93, 374], [122, 374, 1], [134, 398], [146, 424, 1], [113, 421], [80, 424], [43, 437], [16, 457, 1], [18, 430]])),
  fill('#0f2c17', curve([[13, 498], [20, 510], [32, 517], [42, 518, 1], [39, 502], [44, 490, 1], [26, 497], [13, 488, 1]])),
  fill(fold, curve([[112, 361, 1], [125, 382], [134, 402], [139, 424], [148, 450], [158, 488, 1], [172, 483, 1], [160, 443], [146, 407], [130, 378]])),
  fade(olive, [62, 322], [92, 356], curve([[153, 287], [133, 293.5], [100, 305.5], [80, 317], [60, 333], [44, 356], [33, 380], [23, 409], [40, 394], [70, 385], [120, 340], [165, 300]]), false, .95),
  fade(olive, [12, 480], [26, 482], curve([[16, 457], [13, 480], [13, 498], [20, 510], [30, 500], [30, 450]]), false, .8),
] })
const hand = (name, more) => scene.part(name, { parent: 'near hand', ...more })
scene.part('near hand', { joint: wrist, at: wristAt, turn: bend })
const curl = (k) => (t) => -5 * alarm(t) + 2.2 * press(wrap(t - .02 * k)) + 1.2 * wave(t, 4, k * .1)
hand('near finger 4', { joint: [296, 462], turn: curl(3), shapes: [fill(line, curve([[296, 444], [312, 450], [322, 459], [321, 468], [300, 462]])), fill(skin, curve([[285, 452], [300, 449], [313, 454], [320, 463], [318, 472], [312, 479], [301, 482], [290, 480], [280, 470]]))] })
hand('near finger 3', { joint: [297, 438], turn: curl(2), shapes: [fill(line, curve([[298, 420], [317, 427], [331, 440], [330, 448], [305, 440]])), fill(skin, curve([[288, 424], [303, 423], [318, 429], [328, 438], [331, 448], [328, 456], [322, 461], [310, 452], [296, 447], [284, 442]]))] })
hand('near finger 2', { joint: [297, 414], turn: curl(1), shapes: [fill(skin, curve([[288, 398], [303, 402], [320, 406], [333, 414], [340, 426], [338, 436], [331, 441], [320, 432], [306, 425], [290, 421]]))] })
hand('back of the hand', { shapes: [
  fill(skin, curve([[214, 468], [230, 454], [241, 435], [252, 415], [264, 401], [279, 389], [294, 384], [306, 390], [306, 410], [303, 430], [300, 450], [297, 466], [292, 479], [280, 490], [267, 497], [255, 500], [236, 500]])),
  fade(lit, [270, 388], [270, 432], curve([[233, 450, 1], [241, 435], [252, 415], [264, 401], [279, 389], [294, 384], [300, 392], [280, 405], [264, 425], [248, 440]]), true, .95),
  fill(line, brush([[300, 423.5], [312, 426.5], [322, 433], [329, 440]], 3, [.2, .6]), brush([[296, 443.5], [308, 448], [317, 454], [321, 460]], 3, [.2, .6]), brush([[290, 480], [292, 474], [296, 470], [301, 472]], 2.8, [.5, .4])),
] })
hand('near finger 1', { joint: knuckle, turn: poke, shapes: [
  fill(line, curve([[296, 401], [312, 402], [330, 406], [336, 413], [322, 409], [305, 405]])),
  fill(skin, curve([[280, 392], [292, 383], [305, 379.5], [322, 379], [340, 381.5], [357, 386], [369, 392.5], [373.5, 401], [369, 409], [358, 411.5], [342, 408], [322, 403.5], [302, 402], [288, 406]])),
  fade(lit, [327, 377], [325, 394], curve([[280, 392], [292, 383], [305, 379.5], [322, 379], [340, 381.5], [357, 386], [369, 392.5], [373.5, 401], [355, 397], [320, 392], [290, 398]]), false, .85),
] })

export default scene
