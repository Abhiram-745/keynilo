/* The aeroplane, drawn live in 3D, so that it can turn, bank and climb. A small renderer for one model:
   art/3d/model.py makes the model, and the lamps are those of art/3d/studio.py. */

const POINT = `
attribute vec4 place, facing, colour, other;
uniform mat4 joints[8], view;
uniform vec4 looks[LOOKS];
varying vec3 vPlace, vFacing, vColour, vOther;
varying float vEdge, vSeen;
varying vec4 look;
void main() {
  mat4 joint = joints[int(facing.w + .5)];
  vec4 at = joint * vec4(place.xyz, 1.);
  vPlace = at.xyz;
  vFacing = mat3(joint) * facing.xyz;
  vColour = colour.rgb; vOther = other.rgb;
  vEdge = place.w; vSeen = colour.a; look = looks[int(other.a * 255. + .5)];
  gl_Position = view * at;
}`

const PAINT = `#extension GL_OES_standard_derivatives : enable
precision highp float;
uniform vec3 eye;
varying vec3 vPlace, vFacing, vColour, vOther;
varying float vEdge, vSeen;
varying vec4 look;
vec3 lit, shine;
vec3 sky(vec3 d) { return mix(vec3(.27, .38, .2), vec3(.58, .61, .57), smoothstep(-.7, .5, d.y)); }
void lamp(vec3 at, vec3 light, float size, vec3 n, vec3 r, float rough, float coat, float edge) {
  vec3 l = normalize(at);
  float d = dot(n, l), s = dot(r, l);
  lit += light * pow(max(0., (d + .28) / 1.28), 1.35);
  float blur = .06 + rough * .55;
  shine += light * (smoothstep(size - blur, size + blur * .4, s) * (.17 + .5 * edge) * (1. - rough) * 1.1
    + smoothstep(size - .02, size + .05, s) * coat * (.34 + .7 * edge)) * smoothstep(-.1, .25, d);
}
void main() {
  vec3 base = mix(vColour, vOther, clamp((vEdge - .5) / max(fwidth(vEdge), .001) + .5, 0., 1.));
  base = pow(base, vec3(2.2));
  vec3 n = normalize(vFacing), v = normalize(eye - vPlace);
  if (dot(n, v) < 0. && look.w < 1.) n = -n;
  vec3 r = reflect(-v, n);
  float edge = pow(1. - max(0., dot(n, v)), 4.);
  lit = vec3(0.); shine = vec3(0.);
  lamp(vec3(-4., 5.5, 5.), vec3(.86, .82, .72), .95, n, r, look.x, look.y, edge);
  lamp(vec3(5., 1.5, 4.), vec3(.17, .19, .21), .95, n, r, look.x, look.y, edge);
  lamp(vec3(3.5, 4.5, -4.), vec3(.62, .68, .5), .95, n, r, look.x, look.y, edge);
  lamp(vec3(-4.5, 1., -3.), vec3(.34, .44, .47), .95, n, r, look.x, look.y, edge);
  float seen = vSeen * vSeen * .55 + vSeen * .45;
  vec3 c = base * (sky(n) * seen + lit * mix(.45, 1., seen) + look.z);
  c += base * base * .1 * (1. - seen);
  c += (sky(r) * (.035 + edge * .6) * (.35 + look.y) + shine) * seen;
  float alpha = min(1., look.w + (look.w < 1. ? dot(shine, vec3(.5)) + edge * .5 : 0.));
  gl_FragColor = vec4(pow(c, vec3(1. / 2.2)) * alpha, alpha);
}`

/* 4 x 4 matrices, column by column. */
const times = (a, b) => Float32Array.from({ length: 16 }, (_, i) => a[i & 3] * b[i & 12] + a[(i & 3) + 4] * b[(i & 12) + 1] + a[(i & 3) + 8] * b[(i & 12) + 2] + a[(i & 3) + 12] * b[(i & 12) + 3])
const move = (x, y, z, sx = 1, sy = sx, sz = sx) => [sx, 0, 0, 0, 0, sy, 0, 0, 0, 0, sz, 0, x, y, z, 1]
const turn = { x: (a, c = Math.cos(a), s = Math.sin(a)) => [1, 0, 0, 0, 0, c, s, 0, 0, -s, c, 0, 0, 0, 0, 1], y: (a, c = Math.cos(a), s = Math.sin(a)) => [c, 0, -s, 0, 0, 1, 0, 0, s, 0, c, 0, 0, 0, 0, 1], z: (a, c = Math.cos(a), s = Math.sin(a)) => [c, s, 0, 0, -s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1] }

function unpack(bytes) {
  const size = new DataView(bytes.buffer).getUint32(0, true), note = JSON.parse(new TextDecoder().decode(bytes.subarray(4, 4 + size))), { points, corners } = note
  let at = 4 + size
  const wide = (count) => { const out = new Int16Array(count); for (let i = 0; i < count; i++) out[i] = bytes[at + i] | bytes[at + count + i] << 8; at += count * 2; return out }
  const faces = new Uint16Array(corners), back = wide(corners)
  for (let i = 0, top = 0; i < corners; i++) { faces[i] = top - back[i]; if (faces[i] === top) top++ }
  const place = new Int16Array(points * 4), small = new Uint8Array(points * 12)
  for (let k = 0; k < 4; k++) for (let i = 0, v = 0, step = wide(points); i < points; i++) place[i * 4 + k] = v += step[i]
  for (let k = 0; k < 12; k++) { for (let i = 0, v = 0; i < points; i++) small[i * 12 + k] = v = v + bytes[at + i] & 255; at += points }
  return { note, faces, place, small }
}

const ALONG = 36, ACROSS = 6

export async function build(canvas, file) {
  const gl = canvas.getContext('webgl', { alpha: true, antialias: true, premultipliedAlpha: true })
  if (!gl || !gl.getExtension('OES_standard_derivatives')) throw new Error('No WebGL')
  const answer = await file
  if (!answer.ok) throw new Error(`The model did not load: ${answer.status}`)
  const { note, faces, place, small } = unpack(new Uint8Array(await new Response(answer.body.pipeThrough(new DecompressionStream('gzip'))).arrayBuffer()))
  const { joints, looks, points } = note
  looks.push([.5, .15, .05, .999], [1, 0, .9, .11]) // the scarf, and the haze of the blades
  const program = gl.createProgram()
  for (const [kind, text] of [[gl.VERTEX_SHADER, POINT.replace('LOOKS', looks.length)], [gl.FRAGMENT_SHADER, PAINT]]) {
    const shader = gl.createShader(kind)
    gl.shaderSource(shader, text)
    gl.compileShader(shader)
    gl.attachShader(program, shader)
  }
  const slots = ['place', 'facing', 'colour', 'other']
  slots.forEach((name, i) => gl.bindAttribLocation(program, i, name))
  gl.linkProgram(program)
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(program) || 'The picture could not be set up')
  gl.useProgram(program)
  const spot = (name) => gl.getUniformLocation(program, name)
  gl.uniform4fv(spot('looks'), looks.flat())
  gl.uniform3f(spot('eye'), 0, .9, 13)
  const names = Object.keys(joints), at = { joints: spot('joints'), view: spot('view') }

  /* The scarf and the haze are made here: they are the last points, after the model's own. */
  const store = (kind, data, use = gl.STATIC_DRAW) => { const b = gl.createBuffer(); gl.bindBuffer(kind, b); gl.bufferData(kind, data, use); return b }
  const model = [store(gl.ARRAY_BUFFER, place), store(gl.ARRAY_BUFFER, small)], modelFaces = store(gl.ELEMENT_ARRAY_BUFFER, faces)
  const RING = 40, extra = ALONG * ACROSS + RING + 1, cloth = new Float32Array(extra * 7), paint = new Uint8Array(extra * 8), list = []
  for (let i = 0; i < ALONG - 1; i++) for (let j = 0; j < ACROSS - 1; j++) { const a = i * ACROSS + j; list.push(a, a + 1, a + ACROSS, a + 1, a + ACROSS + 1, a + ACROSS) }
  const cloths = list.length, hub = ALONG * ACROSS
  for (let i = 0; i < RING; i++) list.push(hub + RING, hub + i, hub + (i + 1) % RING)
  for (let i = 0; i < extra; i++) {
    const haze = i >= hub, a = (i - hub) / RING * 2 * Math.PI
    paint.set(haze ? [255, 255, 255, 255, 255, 255, 255, looks.length - 1] : [255, 194, 43, 255, 255, 194, 43, looks.length - 2], i * 8)
    if (haze) cloth.set([1.72, i === extra - 1 ? -.02 : -.02 + 1.02 * Math.cos(a), i === extra - 1 ? 0 : 1.02 * Math.sin(a), 1, 0, 0, 0], i * 7)
  }
  const loose = store(gl.ARRAY_BUFFER, cloth, gl.DYNAMIC_DRAW), tint = store(gl.ARRAY_BUFFER, paint), looseFaces = store(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(list))
  function wave(time, swing) {
    const spotOf = (i, j) => {
      const u = i / (ALONG - 1), v = j / (ACROSS - 1) * 2 - 1, w = time * 7
      return [-.62 - 1.5 * u, .7 + .16 * u + .15 * u ** .8 * Math.sin(u * 6.5 - w) + v * (.13 + .04 * u), .34 - .1 * Math.sin(u * 5 - w + 1) * u - .04 * v + swing * u * u]
    }
    for (let i = 0; i < ALONG; i++) for (let j = 0; j < ACROSS; j++) {
      const p = spotOf(i, j), a = spotOf(i + .5, j), b = spotOf(i, j + .5), [ax, ay, az] = a.map((q, k) => q - p[k]), [bx, by, bz] = b.map((q, k) => q - p[k])
      const n = [ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx], l = Math.hypot(...n)
      cloth.set([...p, n[0] / l, n[1] / l, n[2] / l, 0], (i * ACROSS + j) * 7)
    }
    gl.bindBuffer(gl.ARRAY_BUFFER, loose)
    gl.bufferSubData(gl.ARRAY_BUFFER, 0, cloth)
  }
  const bind = (own) => {
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, own ? modelFaces : looseFaces)
    gl.bindBuffer(gl.ARRAY_BUFFER, own ? model[0] : loose)
    if (own) {
      gl.vertexAttribPointer(0, 4, gl.SHORT, false, 8, 0)
      gl.bindBuffer(gl.ARRAY_BUFFER, model[1])
      gl.vertexAttribPointer(1, 4, gl.BYTE, false, 12, 0)
      gl.vertexAttribPointer(2, 4, gl.UNSIGNED_BYTE, true, 12, 4)
      gl.vertexAttribPointer(3, 4, gl.UNSIGNED_BYTE, true, 12, 8)
    } else {
      gl.vertexAttribPointer(0, 3, gl.FLOAT, false, 28, 0)
      gl.vertexAttribPointer(1, 4, gl.FLOAT, false, 28, 12)
      gl.bindBuffer(gl.ARRAY_BUFFER, tint)
      gl.vertexAttribPointer(2, 4, gl.UNSIGNED_BYTE, true, 8, 0)
      gl.vertexAttribPointer(3, 4, gl.UNSIGNED_BYTE, true, 8, 4)
    }
  }
  slots.forEach((_, i) => gl.enableVertexAttribArray(i))
  gl.enable(gl.DEPTH_TEST)
  gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA)

  /* The camera stands 13 away and a little higher, and sees 24 degrees. */
  const far = 60, near = 1, zoom = 1 / Math.tan(12 * Math.PI / 180), tilt = Math.atan2(.6, 13)
  const lens = [zoom, 0, 0, 0, 0, zoom, 0, 0, 0, 0, (far + near) / (near - far), -1, 0, 0, 2 * far * near / (near - far), 0]
  gl.uniformMatrix4fv(at.view, false, times(lens, times(turn.x(tilt), move(0, -.9, -13))))
  const k = note.size, all = new Float32Array(names.length * 16)

  return {
    resize(pixels) { canvas.width = canvas.height = pixels; gl.viewport(0, 0, pixels, pixels) },
    /* Angles in radians. [yaw] 0 flies right, and it grows as the plane turns away. [face] turns the pilot from looking ahead. */
    draw({ yaw, pitch, bank, size = 1, time, swing = 0, face = -1, wave: hello = 0 }) {
      const beat = time % 4.3, open = beat < .16 ? Math.max(.07, Math.abs(beat - .08) / .08) : 1
      const lift = (side, angle) => times(turn.y(angle > 1.2 ? Math.PI * Math.min(1, (angle - 1.05) / .7) : 0), turn.z(side * angle)) // a raised hand shows its palm
      const own = {
        plane: () => times(times(turn.y(yaw), turn.z(pitch)), turn.x(bank)),
        blades: () => turn.x(time * 25),
        pilot: () => times(turn.y(Math.PI / 2 + face), turn.z(.05 * Math.sin(time * 1.7))),
        left: () => times(turn.z(-1 * (.95 + hello * (1.6 + .3 * Math.sin(time * 9)))), turn.y(hello > .15 ? Math.PI * Math.min(1, (hello - .15) / .5) : 0)),
        right: () => lift(1, .95 + .06 * Math.sin(time * 3)),
      }
      const world = {}
      names.forEach((name, i) => {
        const { on, at: [x, y, z], scale, flip } = joints[name], s = Math.abs(scale) * (on ? 1 : size)
        const here = times(times(move(x * (on ? 1 : size), y * (on ? 1 : size), z), own[name] ? own[name]() : move(0, 0, 0)), move(0, 0, 0, flip ? -s : s, name.startsWith('eye') ? s * open : s, s))
        world[name] = on ? times(world[on], here) : here
        all.set(world[name], i * 16)
      })
      gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT)
      wave(time, swing)
      gl.disable(gl.BLEND)
      gl.uniformMatrix4fv(at.joints, false, all)
      bind(false)
      gl.drawElements(gl.TRIANGLES, cloths, gl.UNSIGNED_SHORT, 0)
      // The model's places are whole numbers, and [k] brings them back to size.
      const shrunk = new Float32Array(all)
      names.forEach((_, i) => shrunk.set(times(all.subarray(i * 16, i * 16 + 16), move(0, 0, 0, k)), i * 16))
      gl.uniformMatrix4fv(at.joints, false, shrunk)
      bind(true)
      gl.drawElements(gl.TRIANGLES, note.solid, gl.UNSIGNED_SHORT, 0)
      gl.enable(gl.BLEND)
      gl.depthMask(false)
      gl.drawElements(gl.TRIANGLES, note.corners - note.solid, gl.UNSIGNED_SHORT, note.solid * 2)
      gl.uniformMatrix4fv(at.joints, false, all)
      bind(false)
      gl.drawElements(gl.TRIANGLES, RING * 3, gl.UNSIGNED_SHORT, cloths * 2)
      gl.depthMask(true)
    },
  }
}
