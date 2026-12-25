/* The people move a little: they blink, breathe and look around. Each picture is one flat image that a shader bends around
   a few pins, so nothing had to be cut apart. Without WebGL, or with reduced motion, the plain picture stays.

   All places are in the picture's own pixels. eyes: x, y, half width, half height; every two belong to one face.
   pins: [centre x, y, reach x, y], then either { on: [x, y], turn: degrees } or { by: [x, y] }, and how it moves. */
const cast = {
  press: {
    eyes: [[357, 344, 11, 15], [446, 330, 11, 16]],
    pins: [
      [[440, 250, 340, 330], { on: [420, 450], turn: 1.8, every: 6 }],
      [[560, 640, 330, 280], { by: [0, -5], every: 4.2 }],
      [[235, 735, 170, 125], { by: [0, 11], as: 'press', every: 4.6 }],
    ],
    extra: burst,
  },
  bench: {
    eyes: [[394, 178, 8, 12], [456, 184, 8, 12], [613, 170, 7, 12], [674, 174, 8, 12]],
    pins: [
      [[395, 150, 210, 240], { on: [400, 300], turn: 1.7, every: 7 }],
      [[675, 150, 230, 250], { on: [690, 300], turn: -1.7, every: 6.2 }],
      [[215, 320, 100, 100], { by: [5, 9], as: 'pat', every: 5.5 }],
      [[450, 580, 150, 110], { by: [0, -5], every: 4.4 }],
    ],
    extra: steam,
  },
  home: {
    eyes: [[264, 229, 9, 13], [338, 244, 9, 12], [438, 394, 8, 12], [516, 394, 8, 12], [610, 190, 8, 13], [689, 176, 9, 13]],
    pins: [
      [[255, 190, 240, 270], { on: [250, 360], turn: 1.6, every: 6.6 }],
      [[477, 370, 165, 190], { on: [477, 500], turn: -2.6, every: 3.8 }],
      [[665, 150, 230, 260], { on: [690, 330], turn: -1.5, every: 7.2 }],
    ],
  },
  everyone: {
    eyes: [[291, 238, 8, 11], [355, 248, 8, 11], [494, 196, 8, 11], [558, 204, 8, 12], [656, 248, 7, 10], [716, 240, 8, 10], [866, 182, 8, 10], [931, 174, 8, 10], [548, 500, 8, 10], [608, 508, 8, 10]],
    pins: [
      [[320, 210, 170, 220], { on: [310, 370], turn: 1.8, every: 5.2 }],
      [[525, 170, 170, 240], { on: [510, 340], turn: -1.6, every: 6.4 }],
      [[715, 230, 180, 210], { on: [720, 370], turn: 1.6, every: 5.8 }],
      [[920, 150, 190, 230], { on: [930, 310], turn: -1.7, every: 6.8 }],
      [[588, 510, 140, 140], { on: [590, 650], turn: 4, every: 2.6 }],
      [[110, 260, 150, 170], { by: [0, -7], every: 3.4 }],
    ],
  },
  teen: {
    eyes: [[474, 341, 16, 20], [582, 368, 14, 19]],
    pins: [
      [[480, 260, 430, 430], { on: [430, 500], turn: 1.6, every: 6.4 }],
      [[640, 700, 170, 130], { by: [-3, -6], as: 'pat', every: 3.4 }],
    ],
  },
  gran: {
    eyes: [[286, 282, 13, 16], [388, 259, 14, 17]],
    pins: [
      [[380, 220, 400, 370], { on: [420, 430], turn: 1.5, every: 7 }],
      [[250, 640, 190, 130], { by: [2, -6], as: 'pat', every: 4.4 }],
    ],
  },
  // Flowers in the wind.
  wild: {
    eyes: [],
    pins: [
      [[320, 150, 900, 860], { on: [320, 1038], turn: 1.6, every: 6 }],
      [[130, 380, 260, 330], { on: [240, 800], turn: 1.4, every: 3.7 }],
      [[540, 330, 260, 380], { on: [420, 800], turn: -1.4, every: 4.3 }],
    ],
  },
  lens: {
    eyes: [[412, 232, 12, 18], [307, 242, 12, 17]],
    pins: [
      [[420, 200, 330, 330], { on: [450, 440], turn: 1.8, every: 6 }],
      [[125, 380, 190, 330], { by: [12, 8], as: 'circle', every: 5 }],
    ],
  },
  parcel: {
    eyes: [[451, 184, 10, 14], [540, 196, 16, 11]],
    pins: [
      [[565, 180, 300, 300], { on: [560, 370], turn: 2, every: 5.6 }],
      [[165, 270, 240, 260], { by: [7, 7], as: 'circle', every: 4.6 }],
    ],
  },
  chat: {
    eyes: [[323, 231, 11, 14], [408, 220, 11, 14]],
    pins: [
      [[400, 170, 300, 270], { on: [440, 370], turn: 1.8, every: 6.4 }],
      [[95, 480, 170, 210], { by: [0, -8], every: 3.8 }],
    ],
  },
}

const bump = (x, from, to) => x > from && x < to ? Math.sin((x - from) / (to - from) * Math.PI) ** 2 : 0
const ways = {
  sway: (x) => Math.sin(x * 2 * Math.PI) * .72 + Math.sin(x * 3.7 + 1) * .28,
  press: (x) => { x %= 1; return x < .1 ? Math.sin(x / .1 * Math.PI / 2) : x < .2 ? 1 : x < .32 ? Math.cos((x - .2) / .12 * Math.PI / 2) : 0 },
  pat: (x) => { x %= 1; return bump(x, .1, .2) + bump(x, .22, .32) },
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
uniform vec4 eye[10]; uniform float shut[10];
void main() {
  vec2 q = p;
  for (int i = 0; i < 6; i++) {
    if (zone[i].z == 0.) continue;
    float w = 1. - smoothstep(.5, 1., length((p - zone[i].xy) / zone[i].zw));
    vec2 d = p - move[i].xy;
    float s = sin(move[i].z), c = cos(move[i].z);
    q -= w * (move[i].w > 0. ? d - vec2(c * d.x + s * d.y, c * d.y - s * d.x) : move[i].xy);
  }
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
  const u = Object.fromEntries(['size', 'pad', 'zone', 'move', 'eye', 'shut'].map((name) => [name, gl.getUniformLocation(program, name)]))

  const shown = new Set()
  let frame = 0, last = 0

  function wake(actor) {
    const { box, img, name } = actor
    const texture = gl.createTexture()
    gl.bindTexture(gl.TEXTURE_2D, texture)
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img)
    gl.generateMipmap(gl.TEXTURE_2D)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE)
    const w = img.naturalWidth, h = img.naturalHeight, pad = Math.round(w * .04) // room to lean out of the picture
    const canvas = document.createElement('canvas')
    canvas.ariaHidden = 'true'
    Object.assign(canvas.style, { left: `${-pad / w * 100}%`, top: `${-pad / h * 100}%`, width: `${(1 + 2 * pad / w) * 100}%`, height: `${(1 + 2 * pad / h) * 100}%` })
    box.append(canvas)
    const { eyes, pins, extra } = cast[name]
    const zone = new Float32Array(24), eye = new Float32Array(40)
    pins.forEach(([place], i) => zone.set(place, i * 4))
    eyes.forEach((place, i) => eye.set(place, i * 4))
    Object.assign(actor, { texture, canvas, pen: canvas.getContext('2d'), w, h, pad, pins, extra, zone, eye, move: new Float32Array(24), shut: new Float32Array(10),
      blinks: eyes.slice(0, eyes.length / 2).map((_, i) => .8 + i * .9 + Math.random() * 2) })
  }

  function draw(actor, t) {
    const { canvas, pen, w, h, pad, pins, extra, zone, move, eye, shut, blinks, texture } = actor
    const scale = Math.min(1, actor.width * Math.min(devicePixelRatio, 2.5) / w)
    const cw = Math.round((w + 2 * pad) * scale), ch = Math.round((h + 2 * pad) * scale)
    if (canvas.width !== cw || canvas.height !== ch) { canvas.width = cw; canvas.height = ch }
    if (board.width < cw || board.height < ch) { board.width = Math.max(board.width, cw); board.height = Math.max(board.height, ch) }
    pins.forEach(([, { on, turn, by, as = 'sway', every }], i) => {
      const x = t / every + i * .37
      if (on) move.set([...on, turn * Math.PI / 180 * ways[as](x), 1], i * 4)
      else if (as === 'circle') move.set([by[0] * Math.cos(x * 2 * Math.PI), by[1] * Math.sin(x * 4 * Math.PI), 0, 0], i * 4)
      else { const k = ways[as](as === 'sway' ? x : t / every); move.set([by[0] * k, by[1] * k, 0, 0], i * 4) }
    })
    blinks.forEach((when, i) => {
      if (t > when + .24) blinks[i] = t + (Math.random() < .2 ? .12 : 2.2 + Math.random() * 3.2)
      shut[i * 2] = shut[i * 2 + 1] = Math.min(1, bump(t, when, when + .24) * 1.35)
    })
    gl.viewport(0, board.height - ch, cw, ch)
    gl.clear(gl.COLOR_BUFFER_BIT)
    gl.bindTexture(gl.TEXTURE_2D, texture)
    gl.uniform2f(u.size, w, h)
    gl.uniform1f(u.pad, pad)
    gl.uniform4fv(u.zone, zone)
    gl.uniform4fv(u.move, move)
    gl.uniform4fv(u.eye, eye)
    gl.uniform1fv(u.shut, shut)
    gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4)
    pen.setTransform(1, 0, 0, 1, 0, 0)
    pen.clearRect(0, 0, cw, ch)
    pen.drawImage(board, 0, 0, cw, ch, 0, 0, cw, ch)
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
      actor.img.decode().then(() => {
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
