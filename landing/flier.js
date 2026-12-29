/* The clay plane: a 3D model (img/clay/flier.bin, made by art/3d/flier.py) drawn with WebGL, so that it can turn any way.
   flier(img) puts a canvas in the picture's place and gives back show(). Without WebGL the picture stays.
   Everything is in the page's directions: x to the right, y up and z towards you. The plane's own: x is its nose, y its left, z up. */
function flier(img, sharp = 1) {
  const canvas = document.createElement('canvas')
  const gl = window.DecompressionStream && canvas.getContext('webgl', { antialias: true, alpha: true, premultipliedAlpha: true })
  if (!gl) return () => {}
  const vertex = `
    attribute vec3 p, n, c; attribute float g, l, s;
    uniform mat3 turn; uniform float time, blade, wave; uniform vec2 look;
    varying vec3 at, face, clay; varying float light, gloss;
    vec2 spin(vec2 v, float a) { float x = cos(a), y = sin(a); return vec2(v.x * x - v.y * y, v.x * y + v.y * x); }
    void main() {
      vec3 q = p * 2.2, m = n;
      if (g > .5 && g < 1.5) { q.z += .02; q.yz = spin(q.yz, blade); q.z -= .02; m.yz = spin(m.yz, blade); }
      else if (g > 1.5 && g < 2.5) { vec3 o = vec3(.12, .66, .5); q -= o; q.yz = spin(q.yz, wave); q += o; m.yz = spin(m.yz, wave); }
      else if (g > 2.5 && g < 3.5) {
        vec3 o = vec3(-.1, 0., .62); q -= o; q.xz = spin(q.xz, look.y); q.xy = spin(q.xy, look.x); q += o; m.xz = spin(m.xz, look.y); m.xy = spin(m.xy, look.x);
      } else if (g > 3.5 && g < 4.5) {
        float far = max(0., -.42 - q.x);
        q.y += far * (.2 * sin(time * 13. - far * 7.) + .1 * sin(time * 5.3)); q.z += far * .16 * cos(time * 11. - far * 6. + q.y * 4.);
        m.y += .5 * cos(time * 13. - far * 7.) * min(1., far * 3.) * m.x;
      }
      at = p * 2.2; face = turn * m; clay = c; light = l; gloss = s;
      vec3 v = turn * (q - vec3(0., 0., .18));
      gl_Position = vec4(v.xy / 2.42 * 9., -v.z * .3 * 9. / 2.42, 9. - v.z);
    }`
  const fragment = `
    precision highp float;
    uniform float glass, seen; varying vec3 at, face, clay; varying float light, gloss;
    float hash(vec3 p) { p = fract(p * .3183 + .1); p *= 17.; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }
    float noise(vec3 x) {
      vec3 i = floor(x), f = fract(x); f = f * f * (3. - 2. * f);
      return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
        mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
    }
    void main() {
      float soft = 1. - gloss * .9;
      vec3 q = at * 9., n = normalize(face + soft * .16 * (vec3(noise(q), noise(q + 31.), noise(q + 57.)) - .5) + soft * .07 * (vec3(noise(q * 5.), noise(q * 5. + 9.), noise(q * 5. + 21.)) - .5));
      vec3 sun = normalize(vec3(-.5, .78, .62)), eye = vec3(0., 0., 1.), base = pow(clay, vec3(2.2));
      float open = mix(.2, 1., pow(light, 1.15)), day = max(0., (dot(n, sun) + .28) / 1.28), sky = .5 + .5 * n.y;
      vec3 lit = vec3(1.5, 1.42, 1.3) * day * day * mix(.45, 1., light) + mix(vec3(.3, .24, .2), vec3(.5, .52, .54), sky) * open + vec3(.2, .19, .18) * max(0., dot(n, normalize(vec3(.8, .1, .5)))) * open;
      vec3 warm = mix(base, base * base * 1.1 + base * .1, .35 * (1. - light)); // light that has been in the clay comes out a deeper colour
      vec3 col = warm * lit;
      vec3 h = normalize(sun + eye);
      col += light * (mix(.035, .5, gloss * gloss) * pow(max(0., dot(n, h)), mix(18., 90., gloss)) + .05 * pow(1. - max(0., n.z), 3.));
      col = col / (1. + col * .16); col = pow(col, vec3(1. / 2.2));
      float a = seen;
      if (glass > .5) { float edge = 1. - abs(n.z); a = .16 + .5 * edge * edge + .7 * pow(max(0., dot(n, h)), 60.); col = mix(col, vec3(1.), .35); }
      gl_FragColor = vec4(col * a, a);
    }`
  const program = gl.createProgram()
  for (const [kind, text] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]]) {
    const shader = gl.createShader(kind)
    gl.shaderSource(shader, text)
    gl.compileShader(shader)
    gl.attachShader(program, shader)
  }
  gl.linkProgram(program)
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return () => {}
  gl.useProgram(program)
  const at = (name) => gl.getUniformLocation(program, name)
  const u = { turn: at('turn'), time: at('time'), blade: at('blade'), wave: at('wave'), look: at('look'), glass: at('glass'), seen: at('seen') }

  let model
  fetch(new URL('flier.bin', img.src)).then((file) => new Response(file.body.pipeThrough(new DecompressionStream('gzip'))).arrayBuffer()).then((data) => {
    const [corners, all, blades, pane] = new Uint32Array(data, 0, 4)
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer())
    gl.bufferData(gl.ARRAY_BUFFER, new Uint8Array(data, 16, corners * 16), gl.STATIC_DRAW)
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, gl.createBuffer())
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint8Array(data, 16 + corners * 16), gl.STATIC_DRAW)
    for (const [name, size, type, even, start] of [['p', 3, gl.SHORT, true, 0], ['g', 1, gl.UNSIGNED_BYTE, false, 6], ['l', 1, gl.UNSIGNED_BYTE, true, 7], ['n', 3, gl.BYTE, true, 8], ['s', 1, gl.UNSIGNED_BYTE, true, 11], ['c', 3, gl.UNSIGNED_BYTE, true, 12]]) {
      const spot = gl.getAttribLocation(program, name)
      gl.enableVertexAttribArray(spot)
      gl.vertexAttribPointer(spot, size, type, even, 16, start)
    }
    gl.enable(gl.DEPTH_TEST)
    gl.enable(gl.CULL_FACE)
    gl.enable(gl.BLEND)
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA)
    model = { solid: all - blades - pane, blades, pane }
  }, () => {})

  const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]
  const unit = (a) => { const l = Math.hypot(...a) || 1; return a.map((x) => x / l) }
  /* ahead: where the nose points. up: roughly where its top points. wave and look: 0 to 1, how much it waves and looks at you. */
  return ({ ahead, up, time, wave = 0, look = 0 }) => {
    if (!model) return
    if (!canvas.isConnected) img.replaceWith(canvas)
    const size = Math.min(1100, Math.round(canvas.clientWidth * Math.min(2, devicePixelRatio || 1) * sharp * 1.25))
    if (!size) return
    if (canvas.width !== size) canvas.width = canvas.height = size
    const nose = unit(ahead), left = unit(cross(up, nose)), top = cross(nose, left), you = unit([0, .12, 1])
    const side = Math.atan2(dot(you, left), dot(you, nose)), most = 1.15
    gl.viewport(0, 0, size, size)
    gl.clearColor(0, 0, 0, 0)
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT)
    gl.uniformMatrix3fv(u.turn, false, [...nose, ...left, ...top])
    gl.uniform1f(u.time, time)
    gl.uniform1f(u.wave, -.12 + wave * .42 * Math.sin(time * 11))
    gl.uniform2f(u.look, look * Math.max(-most, Math.min(most, side)), look * .1 * Math.sin(time * 5.5))
    gl.uniform1f(u.glass, 0)
    gl.uniform1f(u.seen, 1)
    gl.drawElements(gl.TRIANGLES, model.solid, gl.UNSIGNED_SHORT, 0)
    // The blades are a blur: the same two, many times over a part of their round.
    gl.depthMask(false)
    gl.disable(gl.CULL_FACE)
    for (let i = 0; i < 9; i++) {
      gl.uniform1f(u.blade, time * 27 + i * .13)
      gl.uniform1f(u.seen, .1 + .028 * i)
      gl.drawElements(gl.TRIANGLES, model.blades, gl.UNSIGNED_SHORT, model.solid * 2)
    }
    gl.enable(gl.CULL_FACE)
    gl.uniform1f(u.glass, 1)
    gl.drawElements(gl.TRIANGLES, model.pane, gl.UNSIGNED_SHORT, (model.solid + model.blades) * 2)
    gl.depthMask(true)
  }
}

/* A flight through [points] (across, up, towards you), as smooth as a real one: the nose follows the way, and the plane leans into
   its turns just as much as the turn needs. at(t) is where it is, from 0 to 1; with [ring] the end joins the start. */
function flight(points, seconds, { ring = false, weight = 60 } = {}) {
  const n = points.length, spans = ring ? n : n - 3
  const at = (t) => {
    const s = ring ? ((t % 1) + 1) % 1 * spans : Math.min(.99999, Math.max(0, t)) * spans, k = Math.floor(s), f = s - k, g = 1 - f
    const w = [g ** 3 / 6, (3 * f ** 3 - 6 * f ** 2 + 4) / 6, (3 * g ** 3 - 6 * g ** 2 + 4) / 6, f ** 3 / 6]
    return [0, 1, 2].map((axis) => w.reduce((sum, v, j) => sum + v * points[(k + j) % n][axis], 0))
  }
  const pose = (t) => {
    const h = .035 / seconds, m = ring ? t : Math.min(1 - 2 * h, Math.max(2 * h, t)), a = at(m - h), b = at(m), c = at(m + h), step = .035
    const ahead = c.map((x, i) => (x - a[i]) / 2 / step), pull = c.map((x, i) => (x - 2 * b[i] + a[i]) / step / step)
    return { ahead, up: [pull[0], weight + pull[1], pull[2]] }
  }
  return { at, pose }
}
