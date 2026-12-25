/* The woman with the parcel: she tosses it twice to feel its weight, shakes it, and doesn't trust it. */
import { Scene, brush, curve, ease, fade, fill, hump, oval, path, reach, see } from './rig.mjs'

const skin = '#cf7440', wool = '#eeae34', seam = '#c57913', shade = '#dc8f1e', hair = '#20201d', shine = '#3c3a35', line = '#8b3619', palm = '#b8572c'
const LOOP = 6.6

/* Motion: h is how far the hands are below their place, b the box. */
const G = 1450
function toss(start, high, low) { // when the box leaves, how high it goes, how deep the hands dip before
  const up = Math.sqrt(2 * high / G), speed = G * up, leave = -26, land = 8, down = Math.sqrt(2 * (high + land - leave) / G), push = 2 * (low - leave) / speed
  return { start, up, speed, leave, land, push, low, end: start + up + down, box: (t) => leave - speed * (t - start) + G * (t - start) ** 2 / 2 }
}
const one = toss(1.05, 118, 30), two = toss(2.95, 62, 20)
const settle = (s, v) => Math.exp(-5.6 * s) * (8 * Math.cos(9.5 * s) + (v + 45) / 9.5 * Math.sin(9.5 * s))
const hands = (t) => {
  let y = 0
  for (const { start, push, low, speed, leave, land, end } of [one, two]) {
    const go = start - push
    if (t > go - .42 && t <= go) y = path([[go - .42, 0], [go, low]])(t)
    else if (t > go && t <= start) y = low - (low - leave) * ((t - go) / push) ** 2
    else if (t > start && t <= end) y = path([[start, leave, -speed], [start + .1, leave - 24, 0], [start + (end - start) * .72, -14, 60], [end, land, 230]])(t)
    else if (t > end && t < end + 1) y = settle(t - end, 230 + speed * .33) * (1 - ease((t - end - .7) / .3))
  }
  return y
}
const flying = (t) => [one, two].find(({ start, end }) => t > start && t <= end)
const rattle = (t) => hump(t, 4.75, 4.95, 5.35, 5.6)
const shake = (t) => rattle(t) * Math.sin((t - 4.75) * 2 * Math.PI * 4.6)
const lift = (t) => hump(t, 4.4, 4.75, 5.55, 6.1) // she holds it up to her ear
const carry = (t) => [22 * lift(t) + 9 * shake(t), -20 * lift(t)]
const box = (t) => { const f = flying(t), [x, y] = carry(t); return [x, y + (f ? f.box(t) : hands(t))] }
const spin = (t) => { const f = flying(t); if (!f) return 5 * lift(t) + 3.5 * shake(t); const x = (t - f.start) / (f.end - f.start); return (f === one ? -9 : 7) * Math.sin(x * Math.PI) }
const above = (t) => Math.max(0, hands(t) + carry(t)[1] - box(t)[1]) // how far the box is off the hands
const wrap = (t) => (t % LOOP + LOOP) % LOOP
const later = (f, by) => (t) => f(wrap(t - by))

/* The body gives way under the weight, a moment after the hands. */
const body = (t) => [2 * lift(t), .34 * later(hands, .05)(t) + 1.6 * Math.sin(t / LOOP * 4 * Math.PI)]
const head = (t) => 4.6 * ease(later(above, .05)(t) / 95) - 4.4 * lift(t) - 1.2 * shake(t) * .5 - .05 * later(hands, .08)(t)
const swing = (f, by, much) => (t) => much * (head(t) - f(t))
const lag = (t) => later(head, .13)(t)
const blinks = [.35, 2.55, 4.3, 6.05]
const blink = (t) => Math.max(0, ...blinks.map((at) => hump(t, at, at + .07, at + .09, at + .19)))
const look = (t) => { const up = ease(later(above, .02)(t) / 90); return [-2.5 * (1 - lift(t)) - 1.5 * up, -6.5 * up + 2.5 * ease(hands(t) / 20) + 1.5 * lift(t)] }
const wonder = (t) => ease(above(t) / 60) // brows go up while it flies
const doubt = (t) => lift(t)

const scene = new Scene('Parcel', 770, 828, LOOP, [102, 79])

/* Arms */
const A = { shoulder: [470, 600], elbow: [312, 738], wrist: [232, 556] }, B = { shoulder: [782, 585], elbow: [640, 778], wrist: [440, 588] }
const pose = ({ shoulder, elbow, wrist }) => (t) => {
  const [bx, by] = body(t), [x, y] = carry(t)
  return reach(shoulder, elbow, wrist, [shoulder[0] + bx, shoulder[1] + by], [wrist[0] + x, wrist[1] + y + hands(t)])
}
const pa = pose(A), pb = pose(B)
const hold = (t) => { const [x, y] = carry(t); return [x, y + hands(t)] }
const flick = (t, by) => { const f = flying(wrap(t - by)); return f ? Math.sin(Math.min(1, (wrap(t - by) - f.start) / (f.end - f.start)) * Math.PI) ** .7 : 0 }

scene.part('body', { joint: [630, 900], at: body })

/* Behind: hair on the left, the far arm */
scene.part('head', { parent: 'body', joint: [648, 420], turn: head, at: (t) => [-1.5 * lift(t), 0] })
scene.part('hair, left', { parent: 'head', joint: [540, 170], turn: (t) => 1.5 * (lag(t) - head(t)), shapes: [
  fill(hair, curve([[600, 100], [560, 113], [530, 140], [510, 175], [503, 210], [504, 240], [495, 265], [478, 300], [467, 335], [470, 360], [480, 380], [495, 391, 1], [488, 372], [490, 356, 1], [497, 375], [510, 392], [530, 407], [557, 411, 1], [575, 420], [600, 421], [630, 400], [640, 200]])),
] })
scene.part('far arm, upper', { joint: A.shoulder, at: body, turn: (t) => pa(t).upper, shapes: [
  fill(wool, curve([[337, 640], [360, 611], [390, 578], [420, 548], [480, 520], [540, 600], [500, 690], [432, 752], [400, 779], [366, 796], [325, 803], [285, 782], [262, 740], [270, 690], [300, 660]])),
  fade(shade, [396, 780], [372, 706], curve([[320, 805], [366, 796], [400, 779], [432, 752], [500, 690], [470, 640], [420, 690], [370, 750]]), false, .95),
  fill(seam, brush([[337, 640], [352, 664], [363, 690], [367, 720]], 6), brush([[343, 648], [368, 660], [383, 680], [390, 699]], 6)),
] })
scene.part('far cuff, inside', { joint: A.elbow, at: (t) => pa(t).elbow, turn: (t) => pa(t).fore, shapes: [fill(seam, curve([[194, 558], [206, 548], [232, 538], [258, 528], [268, 533], [262, 546], [240, 563], [218, 572], [200, 573]]))] })
/* The hand under the box: what you see of it when the box is gone */
const handA = { joint: A.wrist, at: hold, turn: (t) => -5 * flick(t, .04) }
scene.part('far hand', { ...handA, shapes: [
  fill(skin, curve([[104, 425], [111, 455], [121, 477], [140, 495], [165, 514], [190, 538], [198, 562], [206, 590], [240, 592], [262, 560], [257, 535], [254, 515], [255, 500], [250, 480], [236, 461], [212, 451], [184, 450], [170, 440], [140, 430]])),
  fill(palm, curve([[183, 450, 1], [212, 451], [236, 461], [250, 480], [254, 499], [243, 503], [224, 499], [206, 484], [184, 476, 1]])),
  fill(line, brush([[183, 451], [181, 464], [184, 476], [205, 484], [221, 497], [230, 516]], 5.5)),
] })

/* The body */
scene.part('jumper', { parent: 'body', joint: [630, 900], size: (t) => [100, 100 + .5 * Math.sin(t / LOOP * 4 * Math.PI) - .05 * later(hands, .05)(t)], shapes: [
  fill(wool, curve([[582, 443], [560, 449], [520, 460], [482, 477], [455, 500], [436, 545], [427, 610], [426, 690], [431, 745], [439, 800], [435, 842], [427, 884, 1], [520, 900], [640, 906], [760, 900], [825, 884, 1], [815, 820], [817, 770], [828, 700], [842, 640], [850, 580], [846, 526], [822, 489], [782, 464], [730, 443]])),
  fade(shade, [700, 868], [668, 770], curve([[500, 760], [560, 815], [640, 858], [720, 830], [790, 765], [826, 700, 1], [816, 780], [815, 820], [824, 878, 1], [740, 884], [640, 886], [575, 850]]), false, 1),
  fill(seam, brush([[432, 652], [427, 700], [430, 748], [440, 795]], 7), brush([[471, 556], [478, 538], [487, 521]], 7, [1, .3])),
  fill(seam, brush([[558, 455], [556, 475], [566, 498], [592, 517], [630, 525], [676, 517], [719, 493], [750, 462]], 5.5)),
] })
scene.part('neck', { parent: 'body', joint: [648, 480], shapes: [
  fill(skin, curve([[596, 380], [595, 438, 1], [583, 446], [578, 465], [592, 488], [627, 498], [670, 490], [706, 469], [729, 443, 1], [724, 432], [734, 404], [722, 380]])),
  fill('#a04420', curve([[594, 385], [594, 438, 1], [622, 438], [656, 424], [690, 389, 1], [660, 370]])),
  fill(line, brush([[596, 432], [596, 446], [593, 458]], 5, [1, .3])),
] })

/* The head */
scene.part('hair, right', { parent: 'head', joint: [775, 190], turn: (t) => 1.7 * (lag(t) - head(t)), shapes: [
  fill(hair, curve([[700, 170], [755, 140], [785, 168], [804, 205], [820, 250], [842, 290], [858, 325], [862, 355], [855, 380], [828, 403, 1], [834, 388], [834, 372, 1], [822, 400], [800, 420], [780, 425], [766, 421, 1], [772, 412, 1], [750, 425], [725, 430], [705, 426], [689, 414, 1], [698, 404], [696, 380], [696, 300]])),
  fill(shine, brush([[815, 286], [827, 326], [827, 360], [817, 386]], 5), brush([[783, 346], [781, 374], [762, 402]], 4.5)),
] })
const face = (name, more) => scene.part(name, { parent: 'head', ...more })
face('face', { shapes: [
  fill(skin, curve([[596, 125], [555, 160], [533, 215], [522, 280], [519, 310], [522, 340], [531, 367], [546, 391], [566, 408], [592, 418], [622, 416], [655, 406], [688, 397], [704, 390], [712, 374], [717, 357], [730, 340], [745, 300], [740, 220], [680, 130]])),
  fade('#dd5a32', [533, 304], [566, 304], curve([[521, 285, 1], [524, 272], [545, 274], [563, 290], [566, 310], [552, 330], [530, 338], [523, 336, 1], [519, 310]]), true, .85), fade('#dd5a32', [667, 318], [704, 318], oval(667, 318, 37, 30), true, .85),
  fill(line, brush([[586, 252], [584, 272], [575, 290], [564, 305], [569, 317], [580, 323], [590, 323]], 6.5)),
  see(70, fill(line, brush([[605, 223], [604, 234], [609, 245]], 4), brush([[625, 331], [636, 345], [642, 362]], 4), brush([[672, 280], [678, 278], [686, 277]], 3), brush([[672, 285], [678, 286], [685, 290]], 3))),
] })
face('mouth', { joint: [595, 355], at: (t) => [-3 * doubt(t), -1.5 * wonder(t)], size: (t) => [100 - 34 * wonder(t) - 14 * doubt(t), 100 + 20 * wonder(t)], turn: (t) => 6 * doubt(t), shapes: [
  fill(line, brush([[571, 358], [583, 353], [595, 352], [607, 353], [620, 358]], 7.5, [.75, .75])),
] })
const pupil = (t) => { const s = 1 - blink(t); return s }
face('eye, left', { joint: [553, 263], at: look, size: (t) => [100 + 8 * blink(t), 100 * Math.max(.16, pupil(t)) * (1 + .1 * wonder(t) - .22 * doubt(t))], shapes: [fill(hair, oval(553, 263, 8, 12.5))] })
face('eye, right', { joint: [636, 275], at: look, size: (t) => [100, 100 * Math.max(.2, pupil(t))], shapes: [fill(hair, oval(636, 275, 8.5, 12.5))] })
const lid = (t) => [0, -5 * wonder(t) + 7 * blink(t) + 2 * doubt(t)]
face('eyelid, right', { joint: [643, 270], at: lid, shapes: [
  fill(skin, curve([[616, 244, 1], [668, 246, 1], [664, 274, 1], [640, 268], [622, 268, 1]])),
  fill(hair, brush([[626, 269], [640, 270], [651, 272], [659, 275]], 6.5, [.8, .8])),
] })
face('brow, left', { joint: [557, 216], at: (t) => [0, -8 * wonder(t) + 3 * doubt(t)], turn: (t) => -5 * wonder(t) + 7 * doubt(t), shapes: [fill(hair, brush([[538, 216], [545, 211], [554, 210], [566, 215], [576, 226]], 10, [.55, .8]))] })
face('brow, right', { joint: [647, 242], at: (t) => [0, -7 * wonder(t) + 2 * doubt(t)], turn: (t) => 4 * wonder(t) - 3 * doubt(t), shapes: [fill(hair, brush([[619, 237], [630, 242], [645, 243.5], [660, 242], [675, 246]], 10, [.75, .5]))] })
face('fringe', { shapes: [
  fill('#b7552a', curve([[591, 140, 1], [598, 168], [622, 201], [658, 224], [709, 243, 1], [712, 230, 1], [660, 200], [610, 140, 1]])),
  fill(hair, curve([[600, 100, 1], [640, 84], [672, 80], [720, 87], [760, 108], [790, 140], [810, 185], [818, 235], [810, 280], [785, 300], [745, 300], [734, 287, 1], [724, 278], [715, 262], [711, 239, 1], [680, 227], [640, 200], [615, 174], [602, 153], [597, 137, 1], [570, 150], [550, 171], [537, 200], [530, 235], [525, 265], [519, 300, 1], [508, 290], [504, 240], [503, 210], [510, 175], [530, 140], [560, 113]])),
  fill(shine, brush([[524, 197], [533, 170], [552, 147], [582, 131]], 4.5), brush([[619, 122], [640, 160], [675, 197], [708, 220], [748, 231]], 5.5), brush([[682, 144], [710, 177], [738, 196], [765, 207]], 5)),
] })
face('ear', { shapes: [
  fill(skin, curve([[728, 296], [735, 284], [746, 271], [762, 267], [777, 275], [782, 295], [776, 320], [761, 338], [741, 346], [726, 342], [715, 320]])),
  fill(line, brush([[742, 309], [748, 293], [757, 285], [768, 288]], 5.5), brush([[751, 297], [756, 309], [747, 324]], 5.5)),
] })

/* The box, and the shadow that the fingers throw on it while they hold it */
const tipsA = [
  { joint: [114, 452], skin: [[104, 430], [103, 412], [108, 390], [117, 363], [126, 354], [134, 359], [136, 372], [132, 390], [122, 407], [118, 430], [122, 462], [112, 462]] },
  { joint: [126, 460], skin: [[117, 452], [119, 420], [133, 391], [146, 369], [156, 362], [164, 367], [163, 379], [150, 400], [139, 422], [138, 450], [140, 474], [122, 474]], edge: [[134, 390], [122, 407], [118, 426], [117, 451]] },
  { joint: [144, 468], skin: [[134, 464], [137, 430], [150, 400], [162, 381], [170, 377], [178, 383], [178, 395], [170, 413], [160, 436], [158, 462], [160, 484], [140, 484]], edge: [[164, 376], [150, 399], [138, 421], [134, 464]] },
  { joint: [168, 474], skin: [[154, 474], [157, 442], [168, 417], [177, 405], [187, 407], [191, 418], [189, 432], [183, 450], [184, 476], [184, 492], [160, 492]], edge: [[178, 398], [168, 416], [157, 440], [154, 473]] },
]
const tipsB = [
  { joint: [440, 462], skin: [[362, 387], [363, 379], [371, 375], [383, 379], [402, 395], [428, 420], [443, 445], [450, 470], [446, 490], [430, 470], [408, 430], [385, 406]] },
  { joint: [418, 470], skin: [[341, 397], [343, 386], [351, 382], [363, 388], [385, 406], [408, 429], [428, 458], [440, 480], [430, 498], [410, 478], [388, 441], [365, 419]], edge: [[361, 386], [385, 406], [405, 426], [427, 456]] },
  { joint: [398, 482], skin: [[331, 410], [335, 402], [342, 401], [365, 419], [388, 440], [408, 471], [420, 492], [404, 505], [386, 490], [372, 468], [358, 449], [340, 430]], edge: [[341, 400], [368, 420], [388, 440], [407, 470]] },
  { joint: [380, 502], skin: [[325, 447], [328, 440], [337, 439], [352, 451], [374, 474], [390, 492], [396, 512], [380, 520], [362, 503], [350, 486], [336, 466]], edge: [[363, 453], [372, 467], [384, 487]] },
]
const over = (points, x, y) => curve(points.map(([a, b, c]) => [a + x, b + y, c]))
scene.part('box', { joint: [268, 350], at: box, turn: spin, shapes: [
  fill('#b67a42', curve([[127, 246], [260, 214, 1], [280, 211], [300, 215, 1], [416, 249], [427, 256], [428, 268, 1], [428, 424, 1], [424, 433], [278, 477, 1], [265, 480], [252, 477, 1], [122, 434], [119, 424, 1], [119, 258, 1]])),
  fill('#cf9a5b', curve([[119, 254, 1], [266, 299, 1], [266, 480, 1], [252, 477, 1], [122, 434], [119, 424, 1]])),
  fill('#dca467', curve([[119, 252, 1], [127, 246], [262, 214, 1], [280, 211], [300, 215, 1], [416, 249], [427, 256, 1], [265, 300, 1]])),
  fill('#b1e276', curve([[187, 234, 1], [229, 224, 1], [370, 268, 1], [329, 281, 1]])),
  fill('#9ccb60', curve([[329, 281, 1], [370, 268, 1], [371, 327, 1], [363, 325, 1], [358, 331, 1], [350, 329, 1], [345, 335, 1], [339, 332, 1], [331, 339, 1]])),
  fill('#a26d37', brush([[124, 253], [190, 275], [262, 300]], 5), brush([[265, 306], [265.5, 390], [265, 472]], 5)),
  fill('#8d5c2c', brush([[266, 300], [345, 277], [424, 257]], 5)),
  fill('#7fae4b', brush([[330, 281], [350, 275], [369, 269]], 5, [1, 1]), brush([[217, 231], [275, 250], [338, 272]], 4)),
] })
scene.part('grip', { parent: 'box', alpha: (t) => 100 * (1 - ease(above(t) / 14)) * (1 - ease(lift(t) * 2.5)), shapes: [
  fill('#8a5b2c', curve([[128, 355], [137, 362], [138, 374], [133, 393], [126, 392]]), curve([[160, 364], [167, 374], [165, 385], [152, 384]]), curve([[172, 378], [181, 388], [181, 398], [172, 414], [166, 400]]), curve([[182, 406], [193, 415], [194, 428], [189, 452], [180, 449]]),
    curve([[346, 383], [339, 391], [340, 402], [350, 404]]), curve([[338, 401], [329, 410], [331, 424], [344, 442], [360, 452], [364, 450], [350, 430]]), curve([[330, 440], [322, 448], [323, 460], [334, 461]]), curve([[366, 376], [361, 384], [366, 394]])),
] })

/* Fingers open as the box leaves and close on it, one after the other. */
tipsA.forEach(({ joint, skin: points, edge }, k) => scene.part(`far finger ${k + 1}`, { parent: 'far hand', joint, turn: (t) => (-15 + 2 * k) * flick(t, .02 + .018 * k) + 1.4 * shake(wrap(t - .02 * k)), shapes: [
  fill(skin, curve(points)), ...(edge ? [fill(line, brush(edge, 5.5, [.5, .6]))] : []),
] }))
scene.part('far arm, lower', { joint: A.elbow, at: (t) => pa(t).elbow, turn: (t) => pa(t).fore, shapes: [
  fill(wool, curve([[196, 556, 1], [187, 560], [187, 576], [198, 605], [201, 640], [214, 690], [240, 742], [272, 782], [312, 804], [350, 794], [374, 766], [378, 726], [362, 682], [337, 640], [322, 614], [306, 590], [288, 575], [276, 546], [268, 531], [256, 529, 1], [261, 540], [240, 560], [218, 569], [202, 571, 1]])),
  fade(shade, [396, 780], [372, 706], curve([[312, 803], [350, 794], [374, 766], [379, 722], [362, 740], [335, 772]]), false, .95),
  fill(seam, brush([[211, 616], [240, 612], [266, 599], [283, 581]], 5), brush([[196, 562], [197, 568], [204, 571]], 5)),
] })

scene.part('near arm, upper', { joint: B.shoulder, at: body, turn: (t) => pb(t).upper, shapes: [
  fill(wool, curve([[638, 697], [668, 658], [698, 612], [728, 568], [762, 537], [790, 512], [824, 502], [850, 514], [864, 540], [871, 580], [864, 635], [840, 700], [800, 758], [745, 812], [690, 845], [640, 858], [585, 838], [560, 778], [590, 720]])),
  fill(seam, brush([[638, 697], [668, 659], [698, 614], [728, 571], [762, 539], [800, 521]], 7, [1, .3]), brush([[640, 858], [690, 846], [745, 813], [798, 759], [836, 700]], 7, [1, .3])),
  fill(seam, brush([[691, 624], [698, 592], [712, 565]], 6.5, [1, .3])),
] })
scene.part('near cuff, inside', { joint: B.elbow, at: (t) => pb(t).elbow, turn: (t) => pb(t).fore, shapes: [fill(seam, curve([[408, 612], [420, 598], [446, 578], [472, 555], [480, 560], [466, 580], [446, 598], [420, 614]]))] })
/* The near hand in front of the box */
scene.part('near hand', { joint: B.wrist, at: hold, turn: (t) => 6 * flick(t, .05), shapes: [
  fill(skin, curve([[384, 487], [400, 470], [424, 455], [445, 452], [452, 480], [455, 510], [461, 540], [471, 558], [470, 590], [436, 626], [406, 606], [392, 585], [378, 560], [370, 530], [363, 503]])),
] })
;[...tipsB.entries()].reverse().forEach(([k, { joint, skin: points, edge }]) => scene.part(`near finger ${k + 1}`, { parent: 'near hand', joint, turn: (t) => (k === 3 ? -13 : 13 - 2 * k) * flick(t, .02 + .018 * k) - 1.4 * shake(wrap(t - .02 * k)), shapes: [
  fill(skin, curve(points)),
] }))
scene.part('lines on the near hand', { parent: 'near hand', joint: [410, 480], turn: (t) => 8 * flick(t, .03), shapes: tipsB.filter(({ edge }) => edge).map(({ edge }) => fill(line, brush(edge, 5.5, [.6, .5]))) })
scene.part('near arm, lower', { joint: B.elbow, at: (t) => pb(t).elbow, turn: (t) => pb(t).fore, shapes: [
  fill(wool, curve([[420, 611, 1], [446, 595], [462, 578], [472, 557, 1], [480, 556], [494, 572], [511, 595], [526, 600], [548, 617], [582, 652], [608, 676], [638, 697], [690, 715], [718, 760], [712, 812], [680, 846], [640, 858], [600, 848], [556, 815], [508, 768], [470, 724], [445, 688], [435, 663], [420, 641], [409, 622], [409, 614]])),
  fill(seam, brush([[470, 557], [480, 556], [494, 572], [511, 595], [526, 600], [548, 617], [582, 652], [608, 676], [638, 697]], 7, [.6, 1]), brush([[416, 601], [408, 613], [410, 623], [420, 641], [435, 663], [445, 688], [470, 724], [508, 768], [556, 815], [600, 848], [640, 858], [672, 852]], 7, [.7, .8])),
  fill(seam, brush([[443, 655], [468, 645], [491, 625], [506, 602]], 5), brush([[638, 697], [656, 722], [666, 744], [670, 763]], 7, [1, .3]), brush([[642, 695], [664, 700], [684, 715], [698, 734]], 6.5, [1, .3])),
] })

export default scene
