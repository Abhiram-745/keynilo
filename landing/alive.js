/* The people act: they type, blink, look around, breathe, and one tosses her parcel. Each picture is one flat image that a
   shader bends around a few pins. What has to come loose (typing fingers, the parcel) sits cut out in a small sheet, made
   from the same picture. Without WebGL, or with reduced motion, the plain picture stays.

   All places are in the picture's own pixels, all times in seconds.
   eyes: x, y, half width, half height; every two belong to one face. look: where they look, as a shift.
   pins: [centre x, y, reach x, y], then { on: [x, y], turn: degrees } or { by: [x, y] }; turn and by are functions of time.
   sheet: behind is the picture without its loose parts, props are the loose parts, front is what lies over them. */
const bump = (x, from, to) => x > from && x < to ? Math.sin((x - from) / (to - from) * Math.PI) ** 2 : 0
const ease = (x) => { x = Math.min(1, Math.max(0, x)); return x * x * (3 - 2 * x) }
const chance = (n) => { const x = Math.sin(n * 127.1 + 11.7) * 43758.5453; return x - Math.floor(x) }
const wave = (size, every, late = 0) => (t) => size * Math.sin((t / every + late) * 2 * Math.PI)

/* People hold a pose, then move to the next one and settle. They don't swing like a pendulum. */
const pose = (size, every, seed = 0) => (t) => {
  const x = t / every + seed * 7.3, k = Math.floor(x), f = (x - k) * every
  const from = chance(k + seed * 31) * 2 - 1, to = chance(k + 1 + seed * 31) * 2 - 1
  return size * (from + (to - from) * (ease(f / .9) + .07 * Math.sin(Math.min(1, Math.max(0, (f - .7) / .9)) * Math.PI)))
}
const glance = (size, seed = 0) => (t) => {
  const x = t / 1.9 + seed * 5.1, k = Math.floor(x), f = ease((x - k) * 1.9 / .13)
  const at = (n) => chance(n + seed * 17) < .45 ? [0, 0] : [chance(n + seed * 13) * 2 - 1, chance(n + seed * 19) - .5]
  const a = at(k - 1), b = at(k)
  return [size * (a[0] + (b[0] - a[0]) * f), size * (a[1] + (b[1] - a[1]) * f)]
}

/* Typing: a burst of taps with two fingers, then a moment to read. */
const typing = ({ tap, burst, rest, late = 0, both = .5 }) => {
  const at = (t) => {
    t += late
    const x = t % (burst + rest), n = Math.floor(t / tap), f = t / tap - n
    const down = x < burst && chance(n) > .14 ? Math.sin(f * Math.PI) ** 1.5 : 0
    return { x, down, left: chance(n + .5) < both }
  }
  return {
    finger: (left, turn) => (t) => { const now = at(t); return now.left === left ? turn * now.down : 0 },
    hands: (t) => { const now = at(t); return [now.down * (now.left ? 5 : -5), now.down * 9] },
    look: (size) => (t) => {
      const { x } = at(t), away = ease((x - burst - .25) / .15) * (1 - ease((x - burst - rest + .2) / .15))
      const line = x / 1.3 % 1, along = Math.min(1, Math.floor(line * 5) / 3.4) * 2 - 1
      return [size * (along * (1 - away) + .5 * away), size * (.45 - 1.5 * away)]
    },
    nod: (turn) => (t) => { const { x } = at(t); return turn * ease((x - burst - .1) / .5) * (1 - ease((x - burst - rest + .5) / .5)) },
  }
}
const quick = typing({ tap: .17, burst: 3.3, rest: 1.7 })
const slow = typing({ tap: .4, burst: 4.8, rest: 2, late: 2.6, both: .3 })

/* The parcel: hands dip, throw, wait and give way as it lands. Once a bit higher, once a bit lower, then she holds it. */
const throwing = (t, high) => {
  if (t < .34) { const y = 15 * ease(t / .34); return { box: y, hands: y, turn: 0 } }
  if (t < .46) { const y = 15 - 25 * ((t - .34) / .12) ** 1.6; return { box: y, hands: y, turn: 0 } }
  const up = Math.sqrt(high) * .078, f = (t - .46) / up
  if (f < 1) return { box: -10 + 14 * f - 4 * high * f * (1 - f), hands: -10 + 14 * ease(f * 1.6), turn: Math.sin(f * Math.PI) }
  const s = t - .46 - up, y = Math.exp(-5.5 * s) * (4 + 24 * Math.sin(13 * s))
  return { box: y, hands: y, turn: 0 }
}
const toss = (t) => {
  t %= 6.4
  if (t < 1.75) return throwing(t, 84)
  const now = throwing(t - 1.75, 52)
  now.turn *= -.8
  return now
}

/* His phone buzzes, he looks, and he sighs. */
const buzz = (t) => { t %= 6; return (bump(t, 0, .45) + bump(t, .6, 1.05)) * Math.sin(t * 58) }
const sigh = (t) => { t %= 6; return ease((t - 2.2) / 1) * (1 - ease((t - 3.4) / 1.1)) }
const press = (t) => { const x = t / 4.6 % 1; return x < .1 ? Math.sin(x / .1 * Math.PI / 2) : x < .2 ? 1 : x < .32 ? Math.cos((x - .2) / .12 * Math.PI / 2) : 0 }
const pat = (t) => { const x = t / 5.5 % 1; return bump(x, .1, .2) + bump(x, .22, .32) }
const search = (t) => [12 * Math.cos(t / 5 * 2 * Math.PI), 8 * Math.sin(t / 2.5 * 2 * Math.PI)]

const cast = {
  press: {
    eyes: [[357, 344, 11, 15], [446, 330, 11, 16]],
    pins: [
      [[440, 250, 340, 330], { on: [420, 450], turn: (t) => pose(2, 3.1)(t) - 2 * press(t) }],
      [[560, 640, 330, 280], { by: (t) => [0, 5 * press(t)] }],
      [[235, 735, 170, 125], { by: (t) => [0, 12 * press(t)] }],
    ],
    extra: burst,
  },
  bench: {
    eyes: [[394, 178, 8, 12], [456, 184, 8, 12], [613, 170, 7, 12], [674, 174, 8, 12]],
    pins: [
      [[395, 150, 210, 240], { on: [400, 300], turn: pose(2.2, 3.4, 1) }],
      [[675, 150, 230, 250], { on: [690, 300], turn: pose(2.2, 2.9, 2) }],
      [[215, 320, 100, 100], { by: (t) => [5 * pat(t), 10 * pat(t)] }],
      [[450, 580, 150, 110], { by: (t) => [0, pose(6, 3.7, 3)(t)] }],
    ],
    extra: steam,
  },
  home: {
    eyes: [[264, 229, 9, 13], [338, 244, 9, 12], [438, 394, 8, 12], [516, 394, 8, 12], [610, 190, 8, 13], [689, 176, 9, 13]],
    pins: [
      [[255, 190, 240, 270], { on: [250, 360], turn: pose(2.2, 3.3, 1) }],
      [[477, 370, 165, 190], { on: [477, 500], turn: pose(4, 2.1, 2) }],
      [[665, 150, 230, 260], { on: [690, 330], turn: pose(2.2, 3.7, 3) }],
    ],
  },
  everyone: {
    eyes: [[291, 238, 8, 11], [355, 248, 8, 11], [494, 196, 8, 11], [558, 204, 8, 12], [656, 248, 7, 10], [716, 240, 8, 10], [866, 182, 8, 10], [931, 174, 8, 10], [548, 500, 8, 10], [608, 508, 8, 10]],
    pins: [
      [[320, 210, 170, 220], { on: [310, 370], turn: pose(2.4, 2.7, 1) }],
      [[525, 170, 170, 240], { on: [510, 340], turn: pose(2.2, 3.3, 2) }],
      [[715, 230, 180, 210], { on: [720, 370], turn: pose(2.2, 3, 3) }],
      [[920, 150, 190, 230], { on: [930, 310], turn: pose(2.2, 3.6, 4) }],
      [[588, 510, 140, 140], { on: [590, 650], turn: pose(6, 1.5, 5) }],
      [[110, 260, 150, 170], { by: (t) => [0, wave(7, 3.4)(t)] }],
    ],
  },
  teen: {
    eyes: [[474, 341, 16, 20], [582, 368, 14, 19]],
    look: quick.look(6),
    pins: [
      [[480, 260, 430, 430], { on: [430, 500], turn: (t) => pose(1.2, 2.6)(t) + quick.nod(-3)(t) }],
      [[610, 700, 280, 200], { by: quick.hands }],
    ],
    sheet: {
      name: 'parts-teen', behind: [0, 0, 168, 67, 534, 661],
      props: [
        { cut: [172, 0, 116, 55, 509, 662], on: [522, 690], turn: quick.finger(true, 27), by: quick.hands },
        { cut: [292, 0, 94, 62, 635, 669], on: [716, 708], turn: quick.finger(false, -27), by: quick.hands },
      ],
    },
  },
  gran: {
    eyes: [[286, 282, 13, 16], [388, 259, 14, 17]],
    look: slow.look(5),
    pins: [
      [[380, 220, 400, 370], { on: [420, 430], turn: (t) => pose(1.2, 3.1)(t) + slow.nod(3)(t) }],
      [[248, 620, 260, 190], { by: slow.hands }],
    ],
    sheet: {
      name: 'parts-gran', behind: [0, 0, 169, 69, 165, 568],
      props: [
        { cut: [173, 0, 96, 58, 146, 581], on: [160, 618], turn: slow.finger(true, 26), by: slow.hands },
        { cut: [273, 0, 110, 64, 261, 569], on: [350, 610], turn: slow.finger(false, -26), by: slow.hands },
      ],
    },
  },
  // Flowers in the wind.
  wild: {
    eyes: [],
    pins: [
      [[320, 150, 900, 860], { on: [320, 1038], turn: wave(1.6, 6) }],
      [[130, 380, 260, 330], { on: [240, 800], turn: wave(1.4, 3.7, .4) }],
      [[540, 330, 260, 380], { on: [420, 800], turn: wave(1.4, 4.3, .7) }],
    ],
  },
  lens: {
    eyes: [[412, 232, 12, 18], [307, 242, 12, 17]],
    look: (t) => { const [x, y] = search(t); return [x * .4, y * .4] },
    pins: [
      [[420, 200, 330, 330], { on: [450, 440], turn: pose(2.2, 2.8) }],
      [[125, 380, 190, 330], { by: search }],
    ],
  },
  parcel: {
    eyes: [[451, 184, 10, 14], [540, 196, 16, 11]],
    look: (t) => { const { box, hands } = toss(t); return [-4, Math.max(-6, (box - hands) * .12) + 1] },
    pins: [
      [[565, 180, 300, 300], { on: [560, 370], turn: (t) => { const { box, hands } = toss(t); return pose(1.4, 3.2)(t) - (box - hands) * .04 } }],
      [[75, 335, 190, 180], { by: (t) => [0, toss(t).hands] }],
      [[290, 350, 150, 180], { by: (t) => [0, toss(t).hands] }],
    ],
    sheet: {
      name: 'parts-parcel', behind: [0, 0, 350, 330, 0, 120],
      props: [{ cut: [354, 0, 316, 275, 14, 129], on: [172, 266], turn: (t) => toss(t).turn * 5, by: (t) => [0, toss(t).box] }],
      front: [674, 0, 314, 114, 15, 270],
    },
  },
  chat: {
    eyes: [[323, 231, 11, 14], [408, 220, 11, 14]],
    look: (t) => { const x = t % 6; return x > .3 && x < 4.6 ? [-5 + 3 * (Math.floor(x * 2.4) % 3), 4] : glance(5)(t) },
    pins: [
      [[400, 170, 300, 270], { on: [440, 370], turn: (t) => pose(1.2, 3)(t) - 3 * sigh(t) }],
      [[95, 480, 170, 210], { by: (t) => [5 * buzz(t), pose(6, 2.6, 2)(t)] }],
      [[470, 560, 330, 260], { by: (t) => [0, -9 * sigh(t)] }],
    ],
  },
}

/* A few strokes jump out when the button goes down. */
function burst(c, t) {
  const x = t / 4.6 % 1
  if (x < .06 || x > .24) return
  const k = (x - .06) / .18
  c.strokeStyle = '#163300'
  c.lineWidth = 9 * (1 - k)
  for (const [px, py, a] of [[66, 742, 200], [112, 690, 235], [330, 690, -48], [388, 742, -18]]) {
    const dx = Math.cos(a * Math.PI / 180), dy = Math.sin(a * Math.PI / 180), near = 6 + 30 * k, far = near + 30 * Math.sin(k * Math.PI)
    c.beginPath()
    c.moveTo(px + dx * near, py + dy * near)
    c.lineTo(px + dx * far, py + dy * far)
    c.stroke()
  }
}
function steam(c, t) {
  c.lineWidth = 7
  for (const [px, late] of [[440, 0], [472, .5]]) {
    const k = (t / 3.4 + late) % 1
    c.strokeStyle = `rgb(255 250 235 / ${Math.sin(k * Math.PI) * .6})`
    c.beginPath()
    for (let i = 0; i <= 12; i++) c.lineTo(px + Math.sin(i / 2.2 + t * 1.6 + late * 5) * 6, 520 - k * 46 - i * 4)
    c.stroke()
  }
}

const vertex = `#version 300 es
in vec2 at; uniform vec2 size; uniform float pad; out vec2 p;
void main() { p = at * (size + 2. * pad) - pad; gl_Position = vec4(at.x * 2. - 1., 1. - at.y * 2., 0, 1); }`
const fragment = `#version 300 es
precision highp float;
in vec2 p; out vec4 ink;
uniform sampler2D art; uniform vec2 size;
uniform vec4 zone[6], move[6]; // move: the pivot and an angle, or a shift and nothing
uniform vec4 eye[10]; uniform float shut[10]; uniform vec2 look[10];
void main() {
  vec2 q = p;
  for (int i = 0; i < 6; i++) {
    if (zone[i].z == 0.) continue;
    float w = 1. - smoothstep(.5, 1., length((p - zone[i].xy) / zone[i].zw));
    vec2 d = p - move[i].xy;
    float s = sin(move[i].z), c = cos(move[i].z);
    q -= w * (move[i].w > 0. ? d - vec2(c * d.x + s * d.y, c * d.y - s * d.x) : move[i].xy);
  }
  for (int i = 0; i < 10; i++) if (eye[i].z > 0.) q -= look[i] * (1. - smoothstep(.5, 1., length((q - eye[i].xy) / eye[i].zw) / 2.4));
  for (int i = 0; i < 10; i++) {
    if (shut[i] == 0.) continue;
    vec2 d = (q - eye[i].xy) / eye[i].zw;
    float near = 1. - smoothstep(1.25, 1.7, abs(d.x));
    d.y -= shut[i] * .35 * (1. - min(d.x * d.x, 1.));
    float t = min(abs(d.y) / 1.75, 1.);
    if (near > 0. && t < 1.) q.y = mix(q.y, eye[i].y + sign(d.y) * mix(t, pow(t, .22), shut[i]) * 1.75 * eye[i].w, near);
  }
  vec2 uv = q / size;
  ink = any(lessThan(uv, vec2(0))) || any(greaterThan(uv, vec2(1))) ? vec4(0) : texture(art, uv, -.6);
}`

const board = document.createElement('canvas')
const gl = matchMedia('(prefers-reduced-motion: reduce)').matches ? null : board.getContext('webgl2', { premultipliedAlpha: true, antialias: false })
if (gl) begin()

function begin() {
  const program = gl.createProgram()
  for (const [kind, code] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]]) {
    const shader = gl.createShader(kind)
    gl.shaderSource(shader, code)
    gl.compileShader(shader)
    gl.attachShader(program, shader)
  }
  gl.linkProgram(program)
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return
  gl.useProgram(program)
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer())
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([0, 0, 1, 0, 0, 1, 1, 1]), gl.STATIC_DRAW)
  const at = gl.getAttribLocation(program, 'at')
  gl.enableVertexAttribArray(at)
  gl.vertexAttribPointer(at, 2, gl.FLOAT, false, 0, 0)
  gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true)
  const u = Object.fromEntries(['size', 'pad', 'zone', 'move', 'eye', 'shut', 'look'].map((name) => [name, gl.getUniformLocation(program, name)]))

  const shown = new Set()
  let frame = 0, last = 0

  function load(picture) {
    const texture = gl.createTexture()
    gl.bindTexture(gl.TEXTURE_2D, texture)
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, picture)
    gl.generateMipmap(gl.TEXTURE_2D)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE)
    return texture
  }

  function wake(actor) {
    const { box, img, name, loose } = actor
    const { eyes, pins, extra, sheet, look } = cast[name]
    const w = img.naturalWidth, h = img.naturalHeight, pad = Math.round(w * .04) // room to lean out of the picture
    // Swaps the loose parts for what is behind them, or takes only what lies in front.
    const cut = ([sx, sy, cw, ch, x, y], under) => {
      const paper = document.createElement('canvas')
      paper.width = w
      paper.height = h
      const pen = paper.getContext('2d')
      if (under) { pen.drawImage(under, 0, 0); pen.clearRect(x, y, cw, ch) }
      pen.drawImage(loose, sx, sy, cw, ch, x, y, cw, ch)
      return paper
    }
    const canvas = document.createElement('canvas')
    canvas.ariaHidden = 'true'
    Object.assign(canvas.style, { left: `${-pad / w * 100}%`, top: `${-pad / h * 100}%`, width: `${(1 + 2 * pad / w) * 100}%`, height: `${(1 + 2 * pad / h) * 100}%` })
    box.append(canvas)
    const zone = new Float32Array(24), eye = new Float32Array(40)
    pins.forEach(([place], i) => zone.set(place, i * 4))
    eyes.forEach((place, i) => eye.set(place, i * 4))
    Object.assign(actor, { texture: load(sheet ? cut(sheet.behind, img) : img), front: sheet?.front && load(cut(sheet.front)), props: sheet?.props ?? [],
      canvas, pen: canvas.getContext('2d'), w, h, pad, pins, extra, zone, eye, move: new Float32Array(24), shut: new Float32Array(10), look: new Float32Array(20),
      looks: eyes.slice(0, eyes.length / 2).map((_, i) => look ?? glance(eyes[i * 2][2] * .4, i + 1)),
      blinks: eyes.slice(0, eyes.length / 2).map((_, i) => .8 + i * .9 + Math.random() * 2), breath: 3.4 + Math.random() })
  }

  function draw(actor, t) {
    const { canvas, pen, w, h, pad, pins, props, extra, zone, move, eye, shut, look, looks, blinks, breath, texture, front, loose } = actor
    const scale = Math.min(1, actor.width * Math.min(devicePixelRatio, 2.5) / w)
    const cw = Math.round((w + 2 * pad) * scale), ch = Math.round((h + 2 * pad) * scale)
    if (canvas.width !== cw || canvas.height !== ch) { canvas.width = cw; canvas.height = ch }
    if (board.width < cw || board.height < ch) { board.width = Math.max(board.width, cw); board.height = Math.max(board.height, ch) }
    pins.forEach(([, { on, turn, by }], i) => move.set(on ? [...on, turn(t) * Math.PI / 180, 1] : [...by(t), 0, 0], i * 4))
    blinks.forEach((when, i) => {
      if (t > when + .24) blinks[i] = t + (Math.random() < .2 ? .12 : 2.2 + Math.random() * 3.2)
      shut[i * 2] = shut[i * 2 + 1] = Math.min(1, bump(t, when, when + .24) * 1.35)
      const at = looks[i](t)
      look.set([...at, ...at], i * 4)
    })
    // The chest rises, the feet stay.
    const grow = 1 + .006 * (1 + Math.sin(t / breath * 2 * Math.PI)) / 2, foot = (h + pad) * scale
    pen.setTransform(1, 0, 0, 1, 0, 0)
    pen.clearRect(0, 0, cw, ch)
    const paint = (which) => {
      gl.viewport(0, board.height - ch, cw, ch)
      gl.clear(gl.COLOR_BUFFER_BIT)
      gl.bindTexture(gl.TEXTURE_2D, which)
      gl.uniform2f(u.size, w, h)
      gl.uniform1f(u.pad, pad)
      gl.uniform4fv(u.zone, zone)
      gl.uniform4fv(u.move, move)
      gl.uniform4fv(u.eye, eye)
      gl.uniform1fv(u.shut, shut)
      gl.uniform2fv(u.look, look)
      gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4)
      pen.setTransform(1, 0, 0, grow, 0, foot * (1 - grow))
      pen.drawImage(board, 0, 0, cw, ch, 0, 0, cw, ch)
    }
    paint(texture)
    for (const { cut: [sx, sy, pw, ph, x, y], on, turn, by } of props) {
      const [dx, dy] = by(t)
      pen.setTransform(scale, 0, 0, scale * grow, pad * scale, pad * scale * grow + foot * (1 - grow))
      pen.translate(on[0] + dx, on[1] + dy)
      pen.rotate(turn(t) * Math.PI / 180)
      pen.drawImage(loose, sx, sy, pw, ph, x - on[0], y - on[1], pw, ph)
    }
    if (front) paint(front)
    if (extra) {
      pen.setTransform(scale, 0, 0, scale, pad * scale, pad * scale)
      pen.lineCap = pen.lineJoin = 'round'
      extra(pen, t)
    }
  }

  function tick(now) {
    frame = shown.size ? requestAnimationFrame(tick) : 0
    if (now - last < 30) return // about 30 pictures a second is enough for this
    last = now
    for (const actor of shown) {
      if (!actor.texture) wake(actor)
      draw(actor, now / 1000)
      actor.box.classList.add('on')
    }
  }

  const actors = new Map()
  const sizes = new ResizeObserver((entries) => entries.forEach(({ target, contentRect }) => { actors.get(target).width = contentRect.width }))
  const eyesOn = new IntersectionObserver((entries) => {
    for (const { target, isIntersecting } of entries) {
      const actor = actors.get(target)
      if (!isIntersecting) { actor.seen = false; shown.delete(actor); continue }
      actor.seen = true
      const { sheet } = cast[actor.name]
      if (sheet && !actor.loose) { actor.loose = new Image(); actor.loose.src = `img/${sheet.name}.webp` }
      Promise.all([actor.img.decode(), actor.loose?.decode()]).then(() => {
        if (!actor.seen) return
        shown.add(actor)
        frame ||= requestAnimationFrame(tick)
      }, () => {})
    }
  }, { rootMargin: '80px' })
  for (const box of document.querySelectorAll('[data-alive]')) {
    actors.set(box, { box, img: box.querySelector('img'), name: box.dataset.alive, width: box.clientWidth })
    sizes.observe(box)
    eyesOn.observe(box)
  }
  board.addEventListener('webglcontextlost', () => {
    cancelAnimationFrame(frame)
    eyesOn.disconnect()
    shown.clear()
    actors.forEach(({ box }) => box.classList.remove('on'))
  })
}
