/* The aeroplane, drawn live in 3D, so that it can turn, bank and climb. Built into ../plane.js:
     npm install three@0.188 esbuild
     npx esbuild plane.js --bundle --minify --format=esm --outfile=../plane.js */
import {
  BufferAttribute, BufferGeometry, CircleGeometry, Color, DoubleSide, Group, Mesh, MeshBasicMaterial,
  MeshPhysicalMaterial, NoToneMapping, PerspectiveCamera, PMREMGenerator, Scene, SphereGeometry, BackSide, PlaneGeometry, WebGLRenderer,
} from 'three'

/* The studio: a pale sky and four large lamps, as in 3d/studio.py. */
function studio(renderer) {
  const room = new Scene()
  room.add(new Mesh(new SphereGeometry(50, 24, 12), new MeshBasicMaterial({ color: new Color('#f3fff0').multiplyScalar(.62), side: BackSide })))
  for (const [x, y, z, power, size, colour] of [
    [-4, 5.5, 5, 430, 3.2, '#fff6e2'], [5, 1.5, 4, 80, 4, '#e6f4ff'], [3.5, 4.5, -4, 420, 2.5, '#f4ffe0'], [-4.5, 1, -3, 160, 2, '#c9f5ff'],
  ]) {
    const lamp = new Mesh(new PlaneGeometry(size, size), new MeshBasicMaterial({ color: new Color(colour).multiplyScalar(power / Math.PI / size ** 2) }))
    lamp.position.set(x, y, z)
    lamp.lookAt(0, 0, 0)
    room.add(lamp)
  }
  const maker = new PMREMGenerator(renderer)
  const light = maker.fromScene(room, .02).texture
  maker.dispose()
  return light
}

/* Seams between the parts are darker: each point knows how much of the sky it sees. */
function vinyl({ rough, coat, alpha, glow }) {
  const m = new MeshPhysicalMaterial({
    vertexColors: true, roughness: rough, clearcoat: coat, clearcoatRoughness: .12, metalness: 0,
    transparent: alpha < 1, opacity: alpha, depthWrite: alpha === 1, side: alpha < 1 ? DoubleSide : 0,
  })
  m.onBeforeCompile = (shader) => {
    shader.vertexShader = shader.vertexShader.replace('#include <common>', '#include <common>\nattribute float seen, edge; attribute vec3 other; varying float vSeen, vEdge; varying vec3 vOther;')
      .replace('#include <begin_vertex>', '#include <begin_vertex>\nvSeen = seen; vEdge = edge; vOther = other;')
    shader.fragmentShader = shader.fragmentShader.replace('#include <common>', '#include <common>\nvarying float vSeen, vEdge; varying vec3 vOther;')
      .replace('#include <color_fragment>', 'diffuseColor.rgb *= mix(vColor.rgb, vOther, clamp(vEdge, 0., 1.));')
      .replace('#include <aomap_fragment>', `
        reflectedLight.indirectDiffuse *= vSeen;
        reflectedLight.indirectSpecular *= vSeen;
        clearcoatSpecularIndirect *= vSeen;
        totalEmissiveRadiance += diffuseColor.rgb * ${glow.toFixed(2)};`)
  }
  m.customProgramCacheKey = () => 'vinyl' + glow
  return m
}

const srgb = (v) => (v <= .04045 ? v / 12.92 : ((v + .055) / 1.055) ** 2.4)

function unpack(buffer) {
  const size = new DataView(buffer).getUint32(0, true)
  const { joints, pieces } = JSON.parse(new TextDecoder().decode(new Uint8Array(buffer, 4, size)))
  const groups = {}
  for (const [name, { at, scale, flip }] of Object.entries(joints)) {
    const g = groups[name] = new Group()
    g.position.set(...at)
    g.scale.setScalar(Math.abs(scale))
    if (flip) g.scale.x *= -1
  }
  for (const [name, { on }] of Object.entries(joints)) if (on) groups[on].add(groups[name])
  let at = 4 + size
  for (const piece of pieces) {
    const { points: n, faces, joint, size } = piece, g = new BufferGeometry()
    const place = new Int16Array(buffer, at, n * 4), facing = new Int8Array(buffer, at += n * 8, n * 4), paint = new Uint8Array(buffer, at += n * 4, n * 8)
    const position = new Float32Array(n * 3), normal = new Float32Array(n * 3), color = new Float32Array(n * 3), other = new Float32Array(n * 3), seen = new Float32Array(n), edge = new Float32Array(n)
    for (let i = 0; i < n; i++) {
      for (let k = 0; k < 3; k++) {
        position[i * 3 + k] = place[i * 4 + k] / 32767 * size
        normal[i * 3 + k] = facing[i * 4 + k] / 127
        color[i * 3 + k] = srgb(paint[i * 4 + k] / 255)
        other[i * 3 + k] = srgb(paint[(n + i) * 4 + k] / 255)
      }
      seen[i] = paint[i * 4 + 3] / 255
      edge[i] = place[i * 4 + 3] / 64
    }
    g.setAttribute('position', new BufferAttribute(position, 3))
    g.setAttribute('normal', new BufferAttribute(normal, 3))
    g.setAttribute('color', new BufferAttribute(color, 3))
    g.setAttribute('other', new BufferAttribute(other, 3))
    g.setAttribute('seen', new BufferAttribute(seen, 1))
    g.setAttribute('edge', new BufferAttribute(edge, 1))
    g.setIndex(new BufferAttribute(new Uint16Array(buffer, at += n * 8, faces * 3), 1))
    at += faces * 6
    at += -at & 3
    groups[joint].add(new Mesh(g, vinyl(piece)))
  }
  return groups
}

const ALONG = 40, ACROSS = 6
function scarf() {
  const g = new BufferGeometry(), index = []
  g.setAttribute('position', new BufferAttribute(new Float32Array(ALONG * ACROSS * 3), 3))
  for (let i = 0; i < ALONG - 1; i++) for (let j = 0; j < ACROSS - 1; j++) {
    const a = i * ACROSS + j
    index.push(a, a + 1, a + ACROSS, a + 1, a + ACROSS + 1, a + ACROSS)
  }
  g.setIndex(index)
  const cloth = new Mesh(g, new MeshPhysicalMaterial({ color: '#ffc52e', roughness: .34, clearcoat: .35, clearcoatRoughness: .12, side: DoubleSide }))
  cloth.frustumCulled = false
  /* [swing] pushes the loose end sideways in a turn. */
  cloth.wave = (time, swing) => {
    const p = g.attributes.position
    for (let i = 0; i < ALONG; i++) {
      const u = i / (ALONG - 1), w = time * 6
      for (let j = 0; j < ACROSS; j++) {
        const v = j / (ACROSS - 1) * 2 - 1
        p.setXYZ(i * ACROSS + j, -.5 - 1.5 * u, .62 + .2 * u + .17 * u ** .8 * Math.sin(u * 7 - w) + v * (.13 + .03 * u),
          .3 - .1 * Math.sin(u * 5 - w + 1) * u - .04 * v + swing * u * u)
      }
    }
    p.needsUpdate = true
    g.computeVertexNormals()
  }
  return cloth
}

export async function build(canvas, file) {
  const renderer = new WebGLRenderer({ canvas, alpha: true, antialias: true, powerPreference: 'low-power' })
  renderer.toneMapping = NoToneMapping
  const answer = await fetch(file)
  if (!answer.ok) throw new Error(`${file}: ${answer.status}`)
  const { plane, blades, pilot, left, right, eyeL, eyeR } = unpack(await new Response(answer.body.pipeThrough(new DecompressionStream('gzip'))).arrayBuffer())
  const scene = new Scene()
  scene.environment = studio(renderer)
  const camera = new PerspectiveCamera(24, 1, 1, 60)
  camera.position.set(0, .9, 13)
  camera.lookAt(0, .3, 0)
  const cloth = scarf()
  plane.add(cloth)
  const haze = new Mesh(new CircleGeometry(.98, 48), new MeshBasicMaterial({ color: '#fff', transparent: true, opacity: .14, side: DoubleSide, depthWrite: false }))
  haze.position.set(1.62, 0, 0)
  haze.rotation.y = Math.PI / 2
  plane.add(haze)
  plane.rotation.order = 'YZX'
  pilot.rotation.order = 'YXZ'
  left.rotation.order = right.rotation.order = 'XYZ'
  scene.add(plane)

  return {
    resize(pixels) { renderer.setSize(pixels, pixels, false) },
    /* Angles in radians. [yaw] 0 flies right, and it grows as the plane turns away. [face] turns the pilot from looking ahead. */
    draw({ yaw, pitch, bank, size = 1, time, swing = 0, face = -1, wave = 0 }) {
      plane.rotation.set(bank, yaw, pitch)
      plane.scale.setScalar(size)
      blades.rotation.x = time * 23
      cloth.wave(time, swing)
      pilot.rotation.set(0, Math.PI / 2 + face, .05 * Math.sin(time * 1.7))
      const lift = (g, side, angle) => { g.rotation.set(0, angle > 1.2 ? Math.PI * Math.min(1, (angle - 1.05) / .7) : 0, side * angle) }
      lift(left, -1, .85 + wave * (1.75 + .35 * Math.sin(time * 9)))
      lift(right, 1, .85 + .06 * Math.sin(time * 3))
      const beat = time % 4.3
      eyeL.scale.y = eyeR.scale.y = beat < .16 ? Math.max(.07, Math.abs(beat - .08) / .08) : 1
      renderer.render(scene, camera)
    },
  }
}
