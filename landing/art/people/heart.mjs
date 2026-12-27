/* Tea on the sofa, and somebody who is there for him. The app's own story on the sofa of help.mjs, which is on the website. */
import { brush, curve, ease, fill, hump, oval } from './rig.mjs'
import { aim, around, face, looped, painting, spring, steps } from './painting.mjs'
import { steam } from './cast.mjs'

const LOOP = 9, { late, wave, blink } = looped(LOOP)
const { scene, part, blush, painted } = painting('help', 'Tea, and a heart', LOOP, [4, 14, 4, 0])
/* A heart jumps out of her tea. He catches it, tosses it up once more to see if it is real, and gives it back. */
const R = 13, PALM = [319, 147], TEA = [434, 196]
const flight = (start, from, to, high, G) => { // high: how far the top is above the higher of the two
  const top = Math.min(from[1], to[1]) - high, up = Math.sqrt(2 * (from[1] - top) / G), down = Math.sqrt(2 * (to[1] - top) / G)
  return { start, end: start + up + down, from, to, at: (t) => { const s = t - start; return [from[0] + (to[0] - from[0]) * s / (up + down), from[1] - G * up * s + G * s * s / 2] } }
}
const comes = flight(1.2, TEA, PALM, 13, 330), again = flight(3.75, [PALM[0], PALM[1] - 7], PALM, 68, 620), back = flight(6.1, [PALM[0], PALM[1] - 7], TEA, 15, 330)
const flights = [comes, again, back], flying = (t) => flights.find(({ start, end }) => t >= start && t <= end)
/* The palm: down before a throw, up with it, and it gives way under the heart. */
const throws = (t, { start }) => t < start - .42 || t > start + .5 ? 0 : t < start - .14 ? 9 * ease((t - start + .42) / .28) : t < start ? 9 - 16 * ((t - start + .14) / .14) ** 1.6 : -7 * (1 - ease((t - start) / .5))
const catches = (t, { end }) => t < end || t > end + 1.3 ? 0 : 11 * Math.exp(-5 * (t - end)) * Math.sin(12 * (t - end)) * (1 - ease((t - end - .9) / .4))
const palm = (t) => throws(t, again) + throws(t, back) + catches(t, comes) + catches(t, again)
const heart = (t) => { const f = flying(t); return f ? f.at(t) : t < comes.start || t > back.end ? TEA : [PALM[0], PALM[1] + palm(t)] }
const got = steps([comes.end - .05, 0], [comes.end + .3, 1], [5.9, 1], [6.5, 0]), plop = (t) => spring(t, back.end, { quick: 15, fade: 5 }) + .7 * spring(t, comes.start, { quick: 15, fade: 5 })
const glad = steps([back.end, 0], [back.end + .3, 1], [8.6, 1], [9, 0]), offers = steps([.25, 0], [.95, 1], [1.7, 1], [2.4, 0]), air = (t) => flights.reduce((sum, f) => sum + hump(t, f.start, f.start + .25, f.end - .2, f.end + .1), 0)
const breath = (t, k = 0) => .5 - .5 * Math.cos((t / 3 + k) * 2 * Math.PI)

/* These silhouettes continue underneath the moving parts. The flattened
   painting has bits of the original hands and cups in those areas. */
const skin = '#d97438', shade = '#8a401d', green = '#1b391c', lime = '#b5d44f'
const shape = (colour, ...points) => fill(colour, curve(points))
const line = (colour, width, ...points) => fill(colour, brush(points, width))
const dot = (colour, x, y, rx, ry = rx) => fill(colour, oval(x, y, rx, ry))
const details = (name, ...colours) => painted(name).filter(s => colours.includes(s.colour))
scene.part('sofa', { shapes: [
  shape('#d5dfb2', [32,236], [61,172], [114,156], [551,156], [601,169], [628,225], [604,320,1], [61,320,1]),
  ...[false, true].flatMap(right => {
    const p = (x, y) => [right ? 660 - x : x, y]
    return [
      shape('#e4e9c4', p(6,292),p(12,253),p(39,227),p(68,230),p(83,260),p(84,320),p(26,320)),
      shape('#d5dfb2',p(6,299),p(12,257),p(29,238),p(52,240),p(68,273),p(74,319),p(24,320)),
      line(green,3,p(44,225),p(67,231),p(81,254),p(85,292),p(84,320)),
    ]
  }),
] })
scene.part('boy', { joint: [160, 280], size: t => [100, 100 + .8 * breath(t) - .06 * palm(t)], shapes: [
  shape(green, [80,234],[93,185],[121,154],[164,139],[207,145],[240,170],[261,207],[264,248],[240,291],[99,295],[91,245]),
  shape('#accd49',[86,201],[113,189],[144,188],[211,196],[255,195],[262,218],[204,219],[122,211],[83,219]),
  line('#102711',3,[142,173],[144,206],[139,241]),
  line('#102711',3,[242,190],[242,215],[238,245]),
  shape(skin,[160,139],[166,108],[205,117],[207,155],[188,161]),
  shape('#713416',[173,110],[206,118],[207,147],[196,145],[185,132]),
] })
// Her bob turns with her face, behind the neck.
scene.part('gran hair', { parent: 'gran head', shapes: details('gran head', '#cfbdbc', '#8c7b78', '#574335') })
scene.part('gran', { joint: [460, 280], turn: t => -.8 * offers(t), size: t => [100, 100 + .65 * breath(t,.4)], shapes: [
  shape(lime,[356,264],[363,222],[396,165],[446,139],[497,136],[542,164],[566,211],[573,254],[561,287],[566,320,1],[404,320,1],[389,287]),
  shape('#fff2dc',[444,151],[495,150],[468,212],[461,277],[410,277],[434,221],[438,174]),
  shape('#cb6834',[442,154],[451,117],[481,108],[501,137],[483,157],[456,165]),
  shape('#763719',[447,125],[483,111],[470,136],[452,145]),
  line(green,3.2,[407,184],[398,210],[396,235]),
  line(green,3.2,[522,182],[514,207],[511,248]),
  line(green,1.9,[491,198],[504,175],[519,157]),
  fill(green, oval(519,160,4,9,.72), oval(505,167,3.8,8,-.12), oval(515,172,8,3.8,-.22),
    oval(499,177,3.7,8,-.4), oval(506,186,8,3.6,-.1), oval(481,198,5,5)),
  line('#709133',3,[523,289],[545,290],[562,283]),
] })

/* His elbow rests behind his knee. The raised arm swings as one piece. */
scene.part('gesture', { joint: [249,263], at: t => [0, .55 * palm(t)], turn: t => .32 * palm(t), shapes: [
  shape(skin,[229,266],[237,223],[255,200],[267,169],[285,147],[294,148],[292,159],[288,169],
    [323,161],[330,162],[330,167,1],[336,170],[335,175],[331,178,1],[330,183],[316,193],
    [289,204],[283,222],[274,256],[261,274]),
  line('#592714',2,[303,177],[318,171],[329,167]),
  line('#592714',2,[306,185],[322,181],[331,177]),
  line(shade,2,[282,219],[286,204],[298,200]),
  line('#f79b48',2.5,[258,194],[267,169],[279,154]),
] })
scene.part('knees', { shapes: [
  shape('#123118',[178,320,1],[193,279],[252,267],[285,260],[305,275],[318,320,1]),
  shape(green,[93,320,1],[107,288],[163,268],[202,265],[219,286],[223,320,1]),
  shape('#0d2615',[216,275],[227,270],[244,275],[255,320,1],[222,320,1]),
  line('#344d24',5,[110,298],[149,276],[185,266],[208,272]),
  line('#0d2615',4,[260,320],[262,308],[269,295]),
  shape('#123118',[326,320,1],[335,294],[364,272],[391,269],[447,280],[457,320,1]),
  shape(green,[399,320,1],[422,281],[447,268],[493,280],[527,298],[541,320,1]),
  line('#344d24',5,[333,305],[348,284],[378,272]),
  line('#344d24',5,[409,310],[424,286],[446,273],[470,276]),
] })

/* Local mug coordinates start at the centre of the rim. */
function mug(name, parent, x, y) {
  scene.part(name, { parent, shapes: [
    shape('#ffda49',[x-21,y+2],[x,y-3],[x+21,y+2],[x+20,y+42],[x+14,y+47],[x-14,y+47],[x-21,y+41]),
    dot('#ffe677',x,y+1,20,3.5), dot('#835622',x,y+1,16,2.1),
    line('#f6ae2e',2,[x+20,y+6],[x+19,y+39],[x+14,y+45]),
  ] })
  steam(scene, name + ' steam', { parent, at: [x,y-4], k: .72, loop: LOOP, colour: '#fffaf0' })
}
scene.part('his grip', { joint: [105,270], shapes: [
  shape(skin,[86,233],[91,226],[128,230],[132,254],[118,278],[91,283]),
  line('#844019',4,[86,237],[99,229],[127,232]),
  line('#ffe27a',5,[196,209],[183,208],[181,224],[195,236]),
] })
mug('his mug','his grip',211,202)
scene.part('his fingers', { parent: 'his grip', shapes: [
  shape(skin,[88,263],[106,260],[150,239],[168,218],[185,211],[198,213],[202,218],[200,222,1],
    [203,227],[200,232,1],[202,236],[197,242,1],[196,247],[184,254],[160,258],[118,286],[101,290],[90,284]),
  line('#f59946',3,[108,261],[151,239],[168,218],[187,211]),
  line(shade,2.5,[103,263],[112,255],[131,247]),
  line('#632816',2,[182,223],[192,221],[200,222]),
  line('#632816',2,[181,235],[190,233],[200,232]),
  line('#632816',2,[184,246],[192,244],[197,242]),
] })

/* Attach the sleeve ends to the same wrist points as her fingers, while the
   elbows stay on the sofa. */
const grip = [433,230]
const held = t => [-3 * offers(t), -4 * offers(t) + 3 * plop(t) - .65 * breath(t,.4)]
const tip = t => -1.5 * offers(t)
scene.part('her grip', { joint: grip, at: held, turn: tip })
function sleeve(name, elbow, wrist, shapes) {
  const follow = t => {
    const [x,y] = around(grip, wrist, tip(t)), [dx,dy] = held(t)
    return [x+dx,y+dy]
  }
  scene.part(name, { ...aim(elbow,wrist,follow), shapes })
}
sleeve('left sleeve',[371,255],[401,244],[
  shape(lime,[356,266],[360,243],[389,229],[400,225],[409,248],[405,264],[383,268]),
  line(green,2.8,[365,246],[380,235],[396,232]),
  line('#759536',3,[393,234],[398,251],[408,256]),
])
sleeve('right sleeve',[544,262],[482,245],[
  shape(lime,[476,249],[487,233],[513,237],[551,247],[565,264],[554,283],[521,279],[483,261]),
  line(green,2.8,[487,235],[514,240],[539,257]),
  line(green,2.8,[521,240],[540,236],[559,245]),
  line('#759536',3,[488,237],[484,251],[477,258]),
])

/* Behind her mug, so that it comes up out of the tea and goes down into it. */
const seen = (t) => t >= comes.start && t <= back.end
const beat = (t) => 100 + 9 * hump(t, 5, 5.1, 5.12, 5.3) + 9 * hump(t, 5.35, 5.45, 5.47, 5.7)
const small = (t) => t < comes.start + .16 ? .45 + .55 * ease((t - comes.start) / .16) : t > back.end - .14 ? .45 + .55 * ease((back.end - t) / .14) : 1
scene.part('heart', { joint: [0, 0], at: heart, turn: (t) => { const f = flying(t); if (!f) return -6 + .4 * palm(t); const x = (t - f.start) / (f.end - f.start); return -6 + (f === again ? -360 * ease(x) : (f === comes ? 14 : -14) * Math.sin(x * Math.PI)) }, size: (t) => { const k = small(t) * beat(t), p = flying(t) ? 0 : palm(t); return [k * (1 + .008 * p), k * (1 - .012 * p)] }, alpha: (t) => seen(t) ? 100 : 0, shapes: [
  fill('#ee6c4a', curve([[0, 13, 1], [-13, 0], [-14.5, -7], [-8, -12.5], [-1.6, -10], [0, -6.5, 1], [1.6, -10], [8, -12.5], [14.5, -7], [13, 0]])), fill('#f9a084', curve([[-11, -4], [-9.6, -8.4], [-6, -9.6], [-7.6, -7], [-9, -3]])),
] })

mug('her mug','her grip',433,206)
scene.part('her fingers', { parent: 'her grip', shapes: [
  shape(skin,[392,230],[402,220],[416,218],[421,222],[419,226,1],[423,230],[420,235,1],[422,239],[418,244,1],
    [419,248],[412,253],[400,256],[393,251]),
  line('#f29849',2,[393,231],[402,221],[415,219]),
  line('#65301d',1.8,[406,229],[413,227],[419,226]),
  line('#65301d',1.8,[407,238],[414,236],[420,235]),
  line('#65301d',1.8,[407,248],[413,246],[418,244]),
  shape(skin,[490,243],[482,231],[460,220],[447,218],[442,222],[444,227,1],
    [441,231],[444,236,1],[442,240],[447,245,1],[447,249],[459,255],[483,262],[490,256]),
  line('#f29849',2,[447,219],[459,221],[476,229]),
  line('#65301d',1.8,[444,227],[454,228],[465,231]),
  line('#65301d',1.8,[444,236],[454,237],[464,241]),
  line('#65301d',1.8,[447,245],[455,247],[464,251]),
] })

/* Drops, where it goes in. */
;[[-16, 30], [-5, 42], [8, 38], [18, 26]].forEach(([dx, high], k) => { const s = (t) => (t - back.end - .02) / .5; scene.part(`drop ${k}`, { at: (t) => { const x = Math.min(1, Math.max(0, s(t))); return [432 + dx * (.35 + x), 203 - high * 4 * x * (1 - x)] }, alpha: (t) => s(t) > 0 && s(t) < 1 ? 100 : 0, shapes: [fill('#9a5a2c', oval(0, 0, 2.6, 3))] }) })

/* Keep the painted curls and spectacles. Draw the cheeks as continuous
   silhouettes so the neck shadow stays behind each turning face. */
const boyHead = [
  shape('#291a13',[143,97],[138,85],[130,74],[135,60],[133,45],[149,35],[155,18],[167,12],[180,14],
    [195,5],[205,7],[213,17],[226,14],[235,18],[239,30],[251,37],[253,48],[258,60],[249,71],
    [245,82],[219,99],[167,102]),
  ...details('boy head', '#3f2212', '#934d23', '#552d15'),
  shape('#1d130c',[131,70],[146,67],[169,67],[184,77],[178,95],[148,102],[139,96],[138,86],[131,80]),
  line('#180e08',4,[163,48],[172,53],[181,49],[185,37]),
  line('#180e08',3,[193,45],[202,43],[207,35]),
  line('#180e08',4,[210,46],[218,51],[226,49],[230,39]),
  line('#180e08',3,[233,55],[240,58],[246,51]),
  shape(skin,[151,99],[159,86],[170,86],[178,94],[184,84],[182,73],[190,70],[193,62],
    [201,63],[208,58],[220,64],[230,59],[242,67],[243,96],[238,119],[227,135],[211,139],
    [191,132],[174,113],[159,113]),
  line('#fa9244',3,[152,95],[160,86],[170,86],[176,92]),
  line('#773617',2.5,[161,95],[166,96],[171,102]),
  line('#773617',2.1,[228,93],[233,104],[231,107],[225,108]),
  ...blush(0),
]
scene.part('boy head', { joint: [195, 135], at: (t) => [0, -.9 * breath(t) + .12 * palm(t)], turn: (t) => 4.5 * late(got, .06)(t) * (1 - .9 * air(t)) - 3.5 * late(air, .05)(t) - 2.5 * glad(t), shapes: boyHead })
face(part, {
  of: 'boy ', head: 'boy head', eyes: [[211, 92], [237, 93]], brows: [[206, 74], [236, 75]], mouth: [218, 114],
  gaze: (t) => { const [x, y] = seen(t) ? heart(t) : [430, 100], d = Math.hypot(x - 224, y - 92); return [3 * (x - 224) / d, 3.2 * (y - 92) / d] },
  lift: (t) => 5 * air(t) + 2 * glad(t), lids: (t) => 1 - blink(.5, 2.6, 5.5, 8.1)(t), smile: (t) => 4 + 9 * got(t) * (1 - air(t)) + 9 * glad(t), talk: (t) => -52 + 46 * Math.min(1, air(t)) + 20 * hump(t, comes.end, comes.end + .15, comes.end + .7, comes.end + 1),
})
const granHead = [
  shape('#d47037',[411,73],[418,55],[431,37],[435,43],[445,55],[464,69],[480,75],[496,88],[497,100],
    [484,121],[468,132],[449,135],[430,129],[415,117],[413,106],[414,94]),
  ...blush(1),
  line('#843c1a',1.8,[434,96],[432,104],[435,106],[441,106]),
  line('#833c1e',1.5,[431,110],[429,112],[429,116]),
  line('#833c1e',1.5,[460,102],[464,104],[466,107]),
  ...details('gran head', '#1d300d'),
  dot('#f9bf31',495,99,5),
]
scene.part('gran head', { joint: [472, 130], at: (t) => [0, -.9 * breath(t, .4)], turn: (t) => -3.5 * late(offers, .08)(t) - 3 * hump(t, 6.4, 6.8, back.end, back.end + .4) + 4.5 * late(glad, .06)(t) + .8 * wave(t, 1), shapes: granHead })
// The nose and smile shared a cutout. Only the smile should move.
const granFeature = (name, how) => name === 'gran mouth'
  ? scene.part(name, { ...how, shapes: [line('#241007',3.2,[435,112],[442,115],[451,113],[458,107])] })
  : part(name, how)
face(granFeature, {
  of: 'gran ', head: 'gran head', eyes: [[422, 93], [451, 89]], brows: [[418, 73], [450, 67]], mouth: [446, 112], gaze: (t) => { const [x, y] = seen(t) ? heart(t) : TEA, d = Math.hypot(x - 436, y - 90); return [2.6 * (x - 436) / d, 2.4 * (y - 90) / d] },
  lift: (t) => 3.5 * air(t) + 2.5 * glad(t), lids: (t) => (1 - .75 * hump(t, back.end + .1, back.end + .3, 7.9, 8.3)) * (1 - blink(.8, 3.2, 5.6)(t)), smile: (t) => 8 + 8 * got(t) + 12 * glad(t),
})
export default scene
