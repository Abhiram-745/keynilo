/* The family that the app's pictures are about: the teenager, his grandparents and his mother. Everybody is drawn once,
   so they look the same in every picture. A picture says where they are, what they wear and what they do. */
import { brush, curve, fade, fill, hump, oval, reach, Scene } from './rig.mjs'
import boyScene from './nudge.mjs'
import granScene from './choose.mjs'
import grandadScene from './spot.mjs'

export const skin = '#dc7032', lit = '#fb9c38', line = '#7a2f10', under = '#84371a', ink = '#1a110a'
export const green = '#17381f', dark = '#0c2415', olive = '#6f7f22', lime = '#a9d242', wool = '#afd647', sun = '#f0e24c', leaf = '#17431a', cream = '#f6e8cf', creamLow = '#cdb995', gold = '#fcc51f'

/* The mother has her hair up. */
const mumScene = new Scene('Mum', 300, 370, 1)
{
  const hair = '#2a1a12', rim = '#a9561d', put = (name, shapes, more = {}) => mumScene.part(name, { parent: 'head', shapes, ...more })
  mumScene.part('head', { joint: [188, 212] })
  put('hair, behind', [
    fill(hair, oval(114, 32, 30.5, 25.5), oval(146, 38, 21, 22), oval(78, 63, 27, 25), oval(73, 101, 23.5, 26), oval(105, 65, 34, 38)),
    fade(rim, [110, 6], [113, 24], oval(114, 32, 30.5, 25.5), false, .8), fade(rim, [62, 44], [72, 60], oval(78, 63, 27, 25), false, .8),
    fill(hair, curve([[100, 70], [84, 100], [79, 128], [81, 150], [88, 168], [98, 181], [112, 191], [130, 197], [145, 202], [156, 202], [170, 190], [150, 120]])),
    fade(rim, [152, 42], [160, 60], curve([[84, 118], [90, 92], [106, 66], [130, 50], [160, 42], [166, 60], [120, 80]]), false, 0),
  ], { joint: [110, 120] })
  mumScene.part('neck', { parent: 'body', joint: [185, 235], shapes: [
    fill(skin, curve([[153, 196], [155, 214], [153, 225], [140, 232], [150, 246], [164, 260], [185, 267], [205, 266], [222, 260], [235, 252], [232, 240], [218, 235], [210, 228], [208, 212], [200, 196]])),
    fade(lit, [140, 230], [158, 234], curve([[154, 212], [153, 225], [140, 232], [150, 246], [160, 240], [160, 222]]), false, .8),
    fill('#6b3016', curve([[153, 202], [162, 214], [175, 224], [190, 229], [209.5, 227.5, 1], [208, 208], [190, 204]])),
  ] })
  put('face', [
    fill(skin, curve([[170, 60], [150, 95], [136, 125], [130, 160], [138, 187], [150, 200], [166, 210], [184, 215], [202, 215], [218, 210], [231, 199], [240, 184], [244.5, 166], [244, 150], [241, 136], [236, 110], [215, 80]])),
    fade('#dc431c', [163, 168], [185, 168], oval(163, 168, 22, 17), true, .85), fade('#dc431c', [236, 148], [254, 148], curve([[220, 145], [228, 133], [240, 131], [244.5, 150], [243.5, 164], [230, 163]]), true, .85),
  ])
  put('mouth', [fill(ink, brush([[185, 177], [194, 182], [204, 183], [214, 179], [222, 168]], 4.2, [.8, .8]))], { joint: [204, 178] })
  put('eye, left', [fill(ink, oval(171.5, 144.5, 6.3, 8.6, -.12)), fill('#fff4e0', oval(173.6, 140.6, 1.4, 1.8))], { joint: [171.5, 145] })
  put('eye, right', [fill(ink, oval(219.5, 130.5, 6, 8.4, -.12)), fill('#fff4e0', oval(221.4, 126.8, 1.4, 1.8))], { joint: [219.5, 131] })
  put('nose', [fade(lit, [212, 150], [200, 153], curve([[198, 138], [208, 146], [211, 152], [204, 158], [198, 150]]), false, .8), fill('#4d2410', brush([[201, 140], [209, 146], [213, 153], [209, 160.5], [200, 162]], 3.6, [.15, .3]))])
  put('brow, left', [fill(ink, brush([[145, 131], [149, 121], [156, 115.5], [166, 114]], 5, [.8, .8]))], { joint: [156, 121] })
  put('brow, right', [fill(ink, brush([[202, 105], [210, 101.5], [218, 102.5], [224, 106.5]], 5, [.8, .8]))], { joint: [213, 104] })
  put('ear', [
    fill(skin, curve([[133, 158], [127, 152], [118, 149.5], [109, 153], [103.5, 162], [104, 174], [109, 184], [118, 190], [128, 191], [142, 180]])),
    fade(lit, [112, 152], [118, 166], curve([[133, 158], [127, 152], [118, 149.5], [109, 153], [103.5, 162], [104, 172], [120, 170]]), false, .7),
  ])
  put('hair, strand', [fill(hair, curve([[236, 100], [246, 116], [253, 120], [262, 130], [268.5, 142], [268, 153], [262, 162], [260, 169], [264, 177], [269, 188], [265, 197], [258, 201], [255, 198.5], [261, 191], [260, 184], [250, 174], [248, 165], [251, 156], [255, 147], [252, 138], [243, 133], [236, 126]]))], { joint: [248, 118] })
  put('hair', [
    fill(hair, curve([[84, 118], [90, 92], [106, 66], [130, 50], [160, 42.5], [185, 43], [205, 50], [219, 62], [222, 66.5, 1], [236, 70], [249, 81], [256, 97], [252.5, 119], [247, 128], [240, 131, 1], [234, 113], [226, 95], [214, 83], [200, 77], [186, 72], [175.5, 66, 1], [175, 78], [168, 90], [155, 100], [141, 110], [135, 124], [134, 143], [131, 157, 1], [124, 150], [112, 150], [104, 160], [103, 172], [90, 165]])),
    fade(rim, [116, 54], [128, 72], curve([[84, 118], [90, 92], [106, 66], [130, 50], [158, 43], [160, 60], [120, 84], [96, 118]]), false, .75),
    fade(rim, [244, 74], [236, 84], curve([[222, 66.5], [236, 70], [249, 81], [256, 97], [246, 96], [234, 80]]), false, .5),
  ], { joint: [170, 90] })
  put('earring', [fill(gold, oval(130, 187.5, 7.6, 7.6)), fade('#dfa012', [130, 196], [130, 187], oval(130, 187.5, 7.6, 7.6), false, .8)], { joint: [130, 180] })
}

/* The twig on the grandmother's cardigan */
export const sprig = (x, y, k = 1, side = 1) => {
  const p = (list) => list.map(([a, b, c]) => [x + side * a * k, y + b * k, c])
  return fill(leaf, brush(p([[0, 0], [1, -13], [7, -33], [17, -56], [29, -78]]), 4.4 * k, [.8, .6]), ...[[[-7, -55, 1], [-10, -41], [-5, -30], [3, -24, 1], [3, -38], [-1, -48]], [[36, -39, 1], [21, -38], [9, -30], [5, -23, 1], [19, -23], [29, -29]], [[9, -86, 1], [5, -73], [9, -61], [17, -54, 1], [18, -68], [15, -79]], [[51, -69, 1], [35, -68], [23, -60], [19, -53, 1], [33, -52], [44, -58]], [[42, -100, 1], [30, -91], [27, -81], [28, -72, 1], [38, -80], [43, -91]]].map((l) => curve(p(l))))
}
/* What they wear, without the arms. first goes under the neck, over goes over it. */
const CLOTHES = {
  boy: { neck: [262, 177], high: 122, first: [
  fill(green, curve([[212, 185], [185, 190], [160, 202], [142, 224], [140, 250], [146, 285], [156, 330], [164, 470, 1], [330, 470, 1], [338, 320], [345, 270], [335, 230], [318, 205], [298, 193], [275, 187]])),
  fade(olive, [146, 206], [166, 228], curve([[212, 185], [185, 190], [160, 202], [143, 224], [142, 246], [158, 236], [195, 205]]), false, .95),
  fill(lime, curve([[141, 254, 1], [180, 250], [240, 254], [342, 262, 1], [342, 298, 1], [300, 292], [230, 286], [170, 282], [146, 286, 1]])),
  fade(dark, [300, 400], [290, 320], curve([[190, 300], [340, 300, 1], [330, 470, 1], [170, 470, 1]]), false, .9),
], over: [] },
  gran: { neck: [612, 192], high: 142, left: true, first: [fill(cream, curve([[582, 185, 1], [660, 185, 1], [660, 500, 1], [545, 500, 1]]))], over: [
  fill(wool, curve([[596, 183, 1], [570, 190], [545, 202], [524, 222], [508, 250], [500, 290], [500, 340], [500, 500, 1], [552, 500, 1], [566, 320], [576, 250], [588, 210]])),
  fill(wool, curve([[664, 182, 1], [690, 188], [712, 200], [732, 222], [746, 252], [755, 290], [760, 340], [755, 380], [752, 500, 1], [650, 500, 1], [618, 370], [614, 310], [622, 262], [640, 220]])),
  fade(sun, [540, 200], [556, 224], curve([[596, 183], [570, 190], [545, 202], [524, 222], [508, 250], [530, 240], [572, 205]]), false, .95), fade(sun, [724, 206], [704, 226], curve([[664, 182], [690, 188], [712, 200], [732, 222], [746, 252], [724, 236], [690, 204]]), false, .95),
  fade('#6a9a22', [700, 500], [700, 360], curve([[622, 360, 1], [755, 360, 1], [752, 499, 1], [652, 499, 1]]), false, .9),
  fill(leaf, oval(640, 265, 7, 7)), sprig(656, 264, .62),
] },
  grandad: { neck: [482, 220], high: 170, left: true, first: [
  fill(green, curve([[437, 227], [405, 240], [385, 258], [380, 275], [396, 300], [396, 330], [388, 370], [382, 430], [380, 530, 1], [612, 530, 1], [613, 400], [611, 350], [602, 300], [588, 268], [565, 245], [534, 231], [480, 220]])),
  fade(olive, [588, 258], [560, 284], curve([[534, 231], [565, 245], [588, 268], [602, 300], [608, 330], [585, 300], [545, 256]]), false, .95), fade(olive, [392, 246], [412, 266], curve([[437, 227], [405, 240], [385, 258], [384, 274], [410, 266]]), false, .9),
  fill(dark, brush([[549, 312], [535, 350], [528, 400], [527, 466]], 8, [.1, .8])),
  fade(dark, [440, 530], [440, 430], curve([[384, 425, 1], [610, 425, 1], [610, 529, 1], [383, 529, 1]]), false, .6),
], over: [] },
  mum: { neck: [188, 212], high: 145, first: [fill('#1c3312', curve([[140, 240, 1], [240, 240, 1], [240, 520, 1], [190, 520, 1]]))], over: [
  fill(cream, curve([[140, 231, 1], [110, 236], [88, 250], [70, 280], [40, 330], [62, 520, 1], [203, 520, 1], [198, 350], [190, 310], [176, 275], [160, 250]])),
  fill(cream, curve([[231, 238, 1], [250, 244], [266, 256], [276, 272], [282, 300], [284, 520, 1], [229, 520, 1], [236, 340], [238, 300], [236, 262]])),
  fade('#fff6dc', [96, 246], [120, 262], curve([[140, 231], [110, 236], [88, 250], [76, 268], [110, 270], [140, 250]]), false, 1), fade('#e2cda6', [262, 380], [262, 300], curve([[240, 300, 1], [280, 300, 1], [283, 519, 1], [232, 519, 1]]), false, .8),
  fill(creamLow, brush([[116, 296], [122, 316], [124, 340], [122, 350]], 5, [.1, .7])),
] },
}

/* neck: the point the head turns on. high: from chin to brow, to compare sizes. sway: hair that follows later. */
const CAST = {
  boy: { from: boyScene, neck: [215, 268], high: 190, behind: ['back hair'], throat: ['neck'], front: ['hair, right', 'face', 'cheeks', 'mouth, smile', 'eye, left', 'eye, right', 'nose', 'brow, left', 'brow, right', 'hair', 'ear'] },
  gran: { from: granScene, neck: [250, 285], high: 215, behind: ['hair, behind'], throat: ['neck'], front: ['face', 'cheeks', 'mouth', 'wrinkle', 'eye, left', 'eye, right', 'nose', 'brow, left', 'brow, right', 'hair', 'glasses', 'earring'] },
  grandad: { from: grandadScene, neck: [190, 262], high: 205, behind: [], throat: ['throat', 'collar'], front: ['hair, behind', 'face', 'cheeks', 'wrinkles', 'smile line', 'mouth', 'eye, left', 'eye, right', 'nose', 'brow, left', 'brow, right', 'ear', 'hair'] },
  mum: { from: mumScene, neck: [188, 212], high: 145, behind: ['hair, behind'], throat: ['neck'], front: ['face', 'mouth', 'eye, left', 'eye, right', 'nose', 'brow, left', 'brow, right', 'hair, strand', 'hair', 'ear', 'earring'] },
}
const zero = () => 0

/* Someone in a scene. at: where the neck is. high: how tall the face is there. left: looks to the left.
   to: how far down the clothes go, if they would show under a table. loop: seconds until everything starts again. act: turn, shift, look, brow, worry, smile, blinks, shut: all functions of time. */
export function person(scene, who, { as = who, at, high, left = false, parent, loop, to, act = {} }) {
  const { from, neck, high: own, behind, throat, front } = CAST[who], k = 100 * high / own, u = own / 215, size = [left ? -k : k, k], side = left ? -1 : 1
  const { turn = zero, shift = () => [0, 0], look = () => [0, 0], brow = zero, worry = zero, smile = () => 1, shut = zero, talk = zero, blinks = [1.1, 3.4, 5.2] } = act
  const wrap = (t) => (t % loop + loop) % loop, lag = (t) => turn(wrap(t - .12)) - turn(t)
  const blink = (t) => Math.max(shut(t), ...blinks.map((s) => hump(t, s, s + .07, s + .09, s + .2)))
  const gaze = (t) => { const [x, y] = look(t); return [x * side * u, y * u] }, flat = (much) => (t) => gaze(t).map((n) => n * much)
  const home = () => [at[0] - neck[0], at[1] - neck[1]]
  scene.part(`${as}, body end`, { parent, joint: neck, at: home, size: () => size, turn: (t) => .25 * turn(t) })
  scene.part(`${as}, head end`, { parent, joint: neck, at: (t) => { const [x, y] = shift(t), [a, b] = home(); return [a + x, b + y] }, size: () => size, turn })
  const moves = (name) => {
    if (/^hair|^back hair/.test(name)) return { turn: (t) => side * (/strand/.test(name) ? 2.2 : /behind/.test(name) ? .9 : .5) * lag(t) }
    if (/^earring/.test(name)) return { turn: (t) => side * 4 * lag(t) }
    if (/^eye/.test(name)) return { at: gaze, size: (t) => [100, Math.max(11, 100 * (1 - blink(t)))] }
    if (/^mouth/.test(name)) return { at: flat(.3), size: (t) => [80 + 20 * Math.abs(smile(t)), 100 * smile(t)], alpha: talking }
    if (/^brow/.test(name)) return { at: (t) => [flat(.4)(t)[0], -u * brow(t) + 1.5 * u * blink(t)], turn: (t) => (/left/.test(name) ? -1 : 1) * worry(t) }
    if (/^nose/.test(name)) return { at: flat(.55) }
    if (/^glasses/.test(name)) return { at: flat(.4) }
    if (/^cheeks|^smile|^wrinkle/.test(name)) return { at: flat(.3) }
    return {}
  }
  const talking = act.talk && ((t) => talk(t) > .12 ? 0 : 100)
  const bring = (names, root) => names.forEach((name) => {
    const { joint, shapes } = from.layers.find((layer) => layer.name === name)
    scene.part(`${as} ${name}`, { joint, shapes, parent: `${as}, ${root} end`, ...moves(name) })
    if (/^mouth/.test(name) && act.talk) {
      const [x, y] = joint, p = (list) => list.map(([a, b, c]) => [x + a * own / 215, y + b * own / 215, c])
      scene.part(`${as} mouth, open`, { joint, parent: `${as}, head end`, at: flat(.3), alpha: (t) => 100 - talking(t), size: (t) => [84 + 16 * talk(t), 30 + 80 * talk(t)], shapes: [
        fill('#3a130a', curve(p([[-22, -9], [0, -7], [22, -13], [20, 4], [9, 15], [-6, 15], [-18, 5]]))), fill('#c8492e', curve(p([[-13, 9], [0, 3], [14, 6], [8, 14], [-5, 14.5]]))), fill('#fff3df', curve(p([[-19, -8.6, 1], [0, -6.6], [19, -11.6, 1], [17, -6], [0, -1.6], [-16, -3.6]])))] })
    }
  })
  const wear = (name, shapes) => {
    const own = CLOTHES[who], s = 100 * high / own.high
    const end = to && (to - at[1]) / s * 100 + own.neck[1], hem = Math.max(...shapes.flatMap((shape) => shape.paths.flatMap((path) => path.v.map(([, y]) => y)))) - 1.5, cut = (points) => points.map(([x, y]) => [x, y > hem ? end : Math.min(y, end)])
    if (to) shapes = shapes.map((shape) => ({ ...shape, paths: shape.paths.map((path) => ({ ...path, v: cut(path.v) })) }))
    if (shapes.length) scene.part(`${as}, ${name}`, { parent, joint: own.neck, at: () => [at[0] - own.neck[0], at[1] - own.neck[1]], size: () => [left === !!own.left ? s : -s, s], shapes })
  }
  const parts = { behind: () => bring(behind, 'head'), neck: () => bring(throat, 'body'), head: () => bring(front, 'head') }
  /* dressed: everything at once. between: draws what comes before the head, such as an arm behind it. */
  return { ...parts, dressed: (between) => { parts.behind(); wear('clothes', CLOTHES[who].first); parts.neck(); wear('cardigan', CLOTHES[who].over); between?.(); parts.head() } }
}

/* A long shape that gets thinner or thicker on the way. Round at both ends. */
export function taper(points, widths) {
  const n = points.length, left = [], right = []
  points.forEach(([x, y], k) => {
    const a = points[Math.max(0, k - 1)], b = points[Math.min(n - 1, k + 1)], d = Math.hypot(b[0] - a[0], b[1] - a[1]), w = widths[k] / 2, nx = -(b[1] - a[1]) / d * w, ny = (b[0] - a[0]) / d * w
    left.push([x + nx, y + ny])
    right.unshift([x - nx, y - ny])
  })
  const cap = (p, q, w) => { const a = Math.atan2(p[1] - q[1], p[0] - q[0]); return [-45, 0, 45].map((d) => [p[0] + Math.cos(a - d * Math.PI / 180) * w / 2, p[1] + Math.sin(a - d * Math.PI / 180) * w / 2]) }
  return curve([...left, ...cap(points[n - 1], points[n - 2], widths[n - 1]), ...right, ...cap(points[0], points[1], widths[0])])
}
const mix = (a, b, f) => [a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f]

/* An arm that follows its hand. go: how far the hand is from where it was drawn. Everything is drawn in the parent's coordinates.
   sleeve: 'long' (with cuff) or 'short' (with a stripe). fold: a line along one side of the upper arm, 1 or -1. */
export function arm(scene, name, { parent, shoulder, elbow, wrist, go = () => [0, 0], width: [a, b, c], colour = green, light, low = dark, sleeve = 'long', cuff = 1, stripe, fold = 0 }) {
  const at = (t) => { const [x, y] = go(t); return reach(shoulder, elbow, wrist, shoulder, [wrist[0] + x, wrist[1] + y]) }
  const long = sleeve === 'long', top = [mix(shoulder, elbow, .02), mix(shoulder, elbow, .5), elbow], bottom = [elbow, mix(elbow, wrist, .5), wrist]
  const upper = () => {
    const shapes = long ? [fill(colour, taper(top, [a, (a + b) / 2, b]))] : [fill(skin, taper([mix(shoulder, elbow, .3), mix(shoulder, elbow, .7), elbow], [b * 1.02, b, b]))]
    if (!long) {
      const d = Math.hypot(elbow[0] - shoulder[0], elbow[1] - shoulder[1]), ux = (elbow[0] - shoulder[0]) / d, uy = (elbow[1] - shoulder[1]) / d, w = a * .56
      const p = (f, s) => { const [x, y] = mix(shoulder, elbow, f); return [x - uy * s, y + ux * s] }
      shapes.push(fill(under, curve([[...p(.5, -w * .9), 1], [...p(.62, -w * .84)], [...p(.66, 0)], [...p(.62, w * .84)], [...p(.5, w * .9), 1]])))
      shapes.push(fill(colour, curve([p(-.04, 0), p(.04, w * .66), [...p(.3, w * .98)], [...p(.56, w * 1.04), 1], [...p(.6, 0)], [...p(.56, -w * 1.04), 1], [...p(.3, -w * .98)], p(.04, -w * .66)])))
      if (stripe) shapes.push(fill(stripe, curve([[...p(.2, w * .965), 1], [...p(.23, 0)], [...p(.2, -w * .965), 1], [...p(.41, -w * 1.01), 1], [...p(.45, 0)], [...p(.41, w * 1.01), 1]])))
    }
    if (long && stripe) {
      const d = Math.hypot(elbow[0] - shoulder[0], elbow[1] - shoulder[1]), w = (a + b) / 4, p = (f, s) => { const [x, y] = mix(shoulder, elbow, f); return [x - (elbow[1] - shoulder[1]) / d * s, y + (elbow[0] - shoulder[0]) / d * s] }
      shapes.push(fill(stripe, curve([[...p(.22, w), 1], p(.15, 0), [...p(.22, -w), 1], [...p(.55, -w * .98), 1], p(.48, 0), [...p(.55, w * .98), 1]])))
    }
    if (fold) {
      const d = Math.hypot(elbow[0] - shoulder[0], elbow[1] - shoulder[1]), side = (f, w) => { const [x, y] = mix(shoulder, elbow, f); return [x - (elbow[1] - shoulder[1]) / d * w * fold, y + (elbow[0] - shoulder[0]) / d * w * fold] }
      shapes.push(fill(low, brush([side(.02, a * .4), side(.3, a * .47), side(.6, (a + b) * .24), side(.95, b * .42)], a * .075, [.1, .5])))
    }
    if (light) shapes.push(fade(light[0], light[1], light[2], long ? taper(top, [a, (a + b) / 2, b]) : curve([[...mix(shoulder, elbow, -.05)], ...top]), false, .8))
    scene.part(`${name}, upper`, { parent, joint: shoulder, turn: (t) => at(t).upper, shapes: light && !long ? shapes.slice(0, -1) : shapes })
  }
  const lower = () => scene.part(`${name}, lower`, { parent, joint: elbow, at: (t) => at(t).elbow, turn: (t) => at(t).fore, shapes: [
    fill(long ? colour : skin, taper(bottom, [b, (b + c) / 2, c])),
    ...(long && cuff ? [fill(low, brush([[mix(elbow, wrist, .9)[0] - (wrist[1] - elbow[1]) / Math.hypot(wrist[0] - elbow[0], wrist[1] - elbow[1]) * c * .46, mix(elbow, wrist, .9)[1] + (wrist[0] - elbow[0]) / Math.hypot(wrist[0] - elbow[0], wrist[1] - elbow[1]) * c * .46], mix(elbow, wrist, .94), [mix(elbow, wrist, .9)[0] + (wrist[1] - elbow[1]) / Math.hypot(wrist[0] - elbow[0], wrist[1] - elbow[1]) * c * .46, mix(elbow, wrist, .9)[1] - (wrist[0] - elbow[0]) / Math.hypot(wrist[0] - elbow[0], wrist[1] - elbow[1]) * c * .46]], c * .07, [.4, .4]))] : []),
  ] })
  return { upper, lower, turned: (t) => at(t).upper, fore: (t) => at(t).fore }
}

/* Hands. wrist: where each one starts. reach: from there to the finger tips. */
const HANDS = {
  /* A palm with open fingers, pointing up. The thumb is on the right. */
  open: { wrist: [59, 262], long: 94, shapes: [
    fill(skin, curve([[41, 282], [41, 258], [28, 240], [17, 222], [12, 208], [11, 201], [15.5, 197.5], [22, 200], [30, 210, 1], [25, 196], [20.5, 184], [21.5, 179], [26.5, 177], [32, 181], [37, 193], [40.5, 200, 1], [37, 187], [35, 176], [37, 170], [42, 168], [47.5, 171], [52, 183], [57.5, 199, 1], [58, 186], [58, 175], [60, 169.8], [64.5, 168], [69, 171], [72, 182], [76, 204], [79.8, 219, 1], [86, 209], [93, 203], [99, 202], [102, 206], [100, 215], [95, 227], [89, 241], [80, 254], [78, 262], [77, 282]])),
    ...[[11, 197, 22, 210], [21, 177, 33, 192], [35, 168, 49, 182], [58, 168, 70, 182], [92, 201, 103, 214]].map(([x, y, p, q]) => fade(lit, [x + 4, y], [x + 7, y + 10], oval((x + p) / 2, (y + q) / 2 - 1, (p - x) / 2 - 1, (q - y) / 2 - 2), false, .55)),
    fill(line, brush([[31, 212], [27.5, 207], [25, 204]], 2, [.1, .6]), brush([[43, 212], [39, 203], [37, 196]], 2, [.1, .6]), brush([[57, 208], [56, 200], [55, 194]], 2, [.1, .6]), brush([[63.5, 244], [65, 233], [70, 226], [78, 221]], 1.9, [.1, .6])),
  ] },
  /* A flat hand from the side, pointing up. */
  side: { wrist: [325, 205], long: 105, shapes: [
    fill(skin, curve([[301, 224], [300, 200], [300.5, 150], [297, 104], [302, 98.5], [309, 98], [318, 107], [327, 127], [333, 150], [335.5, 170], [336.5, 190], [339, 205], [342, 224]])),
    fade(lit, [328, 118], [318, 126], curve([[309, 98], [318, 107], [327, 127], [333, 150], [335.5, 170], [330, 160], [320, 130]]), false, .55),
    fill(line, brush([[325, 149], [319.5, 128], [309, 106.5]], 2.6, [.1, .4]), brush([[301, 105], [304, 104], [309, 107]], 1.8, [.3, .3]), brush([[302, 222], [301.5, 200], [302, 150], [299, 112]], 2.8, [.5, .1])),
  ] },
  /* Fingers around something upright on the right, such as a mug. The arm comes from the left. */
  grip: { wrist: [214, 325], long: 56, shapes: [
    fill(skin, curve([[196, 326], [205, 314], [212, 306], [218, 292], [226, 285.5], [238, 282], [255, 281.5], [264, 285], [268, 291], [266, 296], [270, 303], [266, 309], [268, 317], [266, 323], [261, 328], [260, 334], [251, 339], [238, 340.5], [226, 341], [214, 349]])),
    fade(lit, [220, 284], [230, 296], curve([[212, 306], [218, 292], [226, 285.5], [238, 282], [255, 281.5], [250, 290], [230, 294]]), false, .8),
    fill('#3b1808', brush([[243, 296], [253, 293.5], [266, 294.5]], 2.6, [.4, .4]), brush([[245, 312.5], [255, 310], [266, 308.5]], 2.8, [.4, .4]), brush([[247, 328], [254, 326], [262, 323.5]], 2.6, [.4, .4])),
  ] },
  /* A palm that points up to the right, as if to say: look. */
  offer: { wrist: [360, 262], long: 88, shapes: [
    fill(skin, curve([[343, 268], [353, 252], [358, 238], [364, 224], [370, 211], [378, 200], [385, 194.5], [391, 196], [393, 202], [389, 212], [386, 222, 1], [400, 219], [420, 215], [434, 214], [440, 217.5], [440, 222.5], [434, 225, 1], [444, 226], [446.5, 230.5], [443.5, 235.5], [434, 239, 1], [441, 241], [441, 246], [434, 250], [420, 255], [400, 260], [384, 267], [374, 278], [366, 292]])),
    fade(lit, [366, 204], [378, 214], curve([[353, 252], [364, 224], [378, 200], [385, 194.5], [391, 196], [380, 214], [368, 240]]), false, .7),
    fill(line, brush([[404, 232], [418, 228.5], [434, 225.5]], 2.2, [.2, .5]), brush([[406, 243], [420, 241.5], [434, 239]], 2.2, [.2, .5]), brush([[386, 222], [380, 230], [377, 240]], 2, [.4, .1])),
  ] },
  /* A hand that lies on something, seen from above, pointing right. */
  rest: { wrist: [100, 100], long: 80, shapes: [
    fill(skin, curve([[80, 86], [100, 87], [118, 84], [134, 84], [150, 90], [164, 97], [176, 104], [180, 109], [177, 113.5], [170, 113], [172, 117], [167, 121], [160, 119.5], [160, 123.5], [153, 126], [146, 124], [144, 127.5], [135, 128], [122, 122], [100, 116], [80, 116]])),
    fade(lit, [130, 82], [128, 96], curve([[100, 87], [118, 84], [134, 84], [150, 90], [164, 97], [176, 104], [150, 100], [120, 94]]), false, .65),
    fill(line, brush([[142, 101], [156, 106], [170, 113]], 2.4, [.1, .5]), brush([[136, 108], [148, 113], [160, 119.5]], 2.4, [.1, .5]), brush([[131, 115], [138, 119], [146, 124]], 2.2, [.1, .5])),
  ] },
  /* Fingers and thumb that hold something thin, such as paper or a pen, up to the left. */
  pinch: { wrist: [625, 385], long: 118, shapes: [
    fill(skin, curve([[603, 418], [604, 384], [616, 361], [631, 336], [634, 334], [612, 323], [606, 316], [605, 307], [611, 302], [602, 297], [600, 288], [606, 282], [611, 281], [604, 276], [604, 268], [610, 264.5], [626, 266], [658, 272], [659, 266], [645, 257], [630, 247], [634, 243], [650, 243], [670, 249], [680, 259], [688, 277], [692, 295], [694, 308], [689, 320], [686, 332], [677, 345], [662, 362], [642, 379], [634, 392], [632, 418]])),
    fade(lit, [690, 262], [672, 276], curve([[650, 243], [670, 249], [680, 259], [688, 277], [692, 295], [694, 308], [684, 300], [672, 270]]), false, .6),
    fill(line, brush([[611, 281], [630, 285], [650, 291], [664, 300], [676, 312]], 4, [.5, .3]), brush([[608, 302], [630, 309], [648, 318], [666, 332]], 4, [.5, .3]), brush([[658, 271], [670, 280], [684, 293]], 4, [.4, .3]), brush([[616, 360], [630, 340], [634, 334], [645, 347]], 3.6, [.1, .1])),
  ] },
}
/* parent: usually the lower arm. at: where the wrist is. long: how long the hand is there. turn is added to the angle it was drawn at. */
export function hand(scene, name, kind, { parent, at, long, angle = 0, flip = false, turn = zero, size = zero }) {
  const { wrist, long: own, shapes } = HANDS[kind], k = 100 * long / own
  return scene.part(name, { parent, joint: wrist, at: () => [at[0] - wrist[0], at[1] - wrist[1]], turn: (t) => angle + turn(t), size: (t) => [(flip ? -k : k) * (1 + size(t)), k], shapes })
}

/* A mug, x and y at the middle of its rim, with its handle on one side. */
export const mug = (x, y, w, h, side = -1, colour = '#fcd13a', shade = '#dfa81c') => [
  fill(shade, brush([[x + side * w * .46, y + h * .2], [x + side * w * .78, y + h * .24], [x + side * w * .8, y + h * .56], [x + side * w * .44, y + h * .68]], w * .13, [1, 1])),
  fill(colour, curve([[x - w / 2, y, 1], [x + w / 2, y, 1], [x + w * .47, y + h * .74], [x + w * .36, y + h * .95], [x, y + h], [x - w * .36, y + h * .95], [x - w * .47, y + h * .74]])),
  fade(shade, [x + w * .5, y], [x + w * .12, y], curve([[x, y, 1], [x + w / 2, y, 1], [x + w * .47, y + h * .74], [x + w * .36, y + h * .95], [x, y + h, 1]]), false, .55),
  fill('#ffe680', oval(x, y, w / 2, h * .075)), fill('#5a3012', oval(x, y + h * .008, w * .41, h * .05)),
]
/* Steam that rises, bends and goes. */
export const steam = (scene, name, { parent, at: [x, y], k = 1, loop, colour = '#ffffff' }) => [0, .5].forEach((late, n) => {
  const s = (t) => (t / loop * Math.round(loop / 2.6) + late) % 1
  scene.part(`${name} ${n + 1}`, { parent, joint: [x, y], at: (t) => [(n ? 7 : -7) * k + 2 * k * Math.sin(s(t) * 5), -16 * k * s(t)], alpha: (t) => 90 * Math.sin(Math.PI * s(t)), size: (t) => [70 + 30 * s(t), 60 + 45 * s(t)], shapes: [fill(colour, brush([[x, y], [x - 6 * k, y - 11 * k], [x + 3 * k, y - 22 * k], [x - 1 * k, y - 36 * k]], 5.5 * k, [.1, .1]))] })
})
export { mumScene as default }
