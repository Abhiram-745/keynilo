/* The sky over "The AI runs on your phone": stars, and northern lights that move slowly and lie on the lake.
   Every curtain is a long ribbon that hangs from the sky and folds over itself. */
{
  const heavens = document.querySelector('.heavens')
  const [stars, twinkling, lights] = heavens.querySelectorAll('canvas')
  const shoreline = document.querySelector('.night .far')
  const quiet = matchMedia('(prefers-reduced-motion: reduce)')
  /** Where the water begins in night-far.webp, from 0 at its top to 1 at its foot. */
  const SHORE = 200 / 420
  const size = () => {
    const sky = heavens.getBoundingClientRect(), far = shoreline.getBoundingClientRect()
    return { w: sky.width, h: sky.height, shore: far.top - sky.top + far.height * SHORE, start: document.querySelector('.night').getBoundingClientRect().top - sky.top }
  }

  function drawStars({ w, h, start }) {
    let seed = 11
    const random = () => (seed = (seed * 16807) % 2147483647) / 2147483647
    const sharp = Math.min(devicePixelRatio, 2)
    for (const canvas of [stars, twinkling]) {
      canvas.width = w * sharp; canvas.height = h * sharp
      const c = canvas.getContext('2d')
      c.scale(sharp, sharp)
      for (let i = 0; i < Math.min(260, (w * h) / 6200); i++) {
        const x = random() * w, y = random() * h, big = random()
        const r = big > .93 ? 1.7 : big > .6 ? 1.05 : .7
        c.globalAlpha = Math.min(1, Math.max(0, (y - start * .35) / (start * .65 || 1))) * (.35 + random() * .65)
        c.fillStyle = random() < .18 ? '#ffe9a3' : '#fff'
        c.beginPath(); c.arc(x, y, r, 0, 7); c.fill()
      }
    }
  }

  const vertex = `
    attribute vec2 at;
    uniform float time, shore, mirror;
    uniform vec2 size;
    uniform vec4 curtain;  // foot, height, seed, speed
    varying vec2 p; varying float strength; varying float y;
    float wave(float a) { return sin(a + curtain.z * 5.1); }
    vec2 foot(float s) {
      float t = time * curtain.w, wide = max(size.x, 1180.);
      float x = size.x * .5 + (s - .5) * wide * 1.35
        + wide * (.075 * wave(s * 11. + t) + .042 * wave(s * 23. - t * 1.3 + 1.) + .016 * wave(s * 47. + t * 1.7));
      float y = curtain.x + 74. * wave(s * 5.2 + t * .6) + 38. * wave(s * 12.4 - t * .8 + 2.) + 9. * wave(s * 41. + t * 1.4);
      return vec2(x, y);
    }
    void main() {
      float s = at.x, v = at.y, t = time * curtain.w;
      vec2 a = foot(s);
      float across = abs(foot(s + .002).x - a.x) / .002 / max(size.x, 1180.);
      float tall = curtain.y * (.72 + .28 * wave(s * 8.3 - t * .7) + .16 * wave(s * 31. + t));
      a.y -= tall * v;
      a.x += tall * v * .1 * wave(s * 3. + 1.);
      if (mirror > .5) {
        a.y = shore + (shore - a.y) * .09;
        a.x += sin(a.y * .16 + time * 1.3) * 7. + sin(a.y * .47 - time * 2.1) * 3.;
      }
      p = vec2(s, v); y = a.y;
      strength = smoothstep(.0, .5, across) * smoothstep(0., .1, s) * (1. - smoothstep(.9, 1., s)) * (.66 + .34 * wave(s * 6.1 + t * 1.1));
      gl_Position = vec4(a.x / size.x * 2. - 1., 1. - a.y / size.y * 2., 0, 1);
    }`
  const fragment = `
    precision highp float;
    uniform float time, shore, mirror, glow;
    uniform vec4 curtain;
    varying vec2 p; varying float strength; varying float y;
    float hash(float n) { return fract(sin(n * 91.345) * 47453.5453); }
    float noise(float x) { float i = floor(x), f = fract(x); return mix(hash(i), hash(i + 1.), f * f * (3. - 2. * f)); }
    void main() {
      float s = p.x + curtain.z, v = p.y, t = time * curtain.w;
      float rays = .5 * noise(s * 46. + t * 2.2) + .32 * noise(s * 128. - t * 3.) + .18 * noise(s * 340. + t * 4.);
      float reach = mix(.42, 1., noise(s * 70. - t * 2.));                 // some rays go higher than others
      float body = smoothstep(0., .055, v) * exp(-v / reach * 2.7) * (1. - smoothstep(.55, 1., v));
      float light = strength * glow * (body * (.35 + 1.15 * rays) + .5 * smoothstep(0., .05, v) * exp(-v * 19.));
      vec3 colour = mix(vec3(.66, 1., .52), vec3(.2, .92, .56), smoothstep(0., .16, v));
      colour = mix(colour, vec3(.1, .68, .74), smoothstep(.14, .5, v));
      colour = mix(colour, vec3(.46, .34, .92), smoothstep(.42, .92, v));
      if (mirror > .5) {
        if (y < shore) discard;
        light *= 2.6 * (.45 + .55 * noise(y * .33 + time * .8)) * (1. - smoothstep(20., 260., y - shore));
      } else if (y > shore + 4.) discard;
      vec3 c = 1. - exp(-colour * light);
      c += (hash(gl_FragCoord.x * .713 + gl_FragCoord.y * 1.931) - .5) * .02 * step(.004, light);
      gl_FragColor = vec4(c, max(c.r, max(c.g, c.b)));
    }`

  const STEPS = 420, ROWS = 14
  /** Foot of the curtain below the headline's top (part of the way to the shore), height in px, seed, speed, glow. */
  const curtains = [
    [.60, 320, .37, .055, .62],
    [.38, 420, .81, .045, .8],
    [.52, 520, .12, .07, 1.35],
  ]

  function paintLights() {
    const gl = lights.getContext('webgl', { alpha: true, premultipliedAlpha: true, antialias: false, powerPreference: 'low-power' })
    if (!gl) return
    const program = gl.createProgram()
    for (const [type, source] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]]) {
      const shader = gl.createShader(type)
      gl.shaderSource(shader, source); gl.compileShader(shader); gl.attachShader(program, shader)
    }
    gl.linkProgram(program)
    if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return
    gl.useProgram(program)
    const points = [], order = []
    for (let i = 0; i <= STEPS; i++) for (let j = 0; j <= ROWS; j++) points.push(i / STEPS, (j / ROWS) ** 1.6)
    for (let i = 0; i < STEPS; i++) for (let j = 0; j < ROWS; j++) {
      const a = i * (ROWS + 1) + j, b = a + ROWS + 1
      order.push(a, b, a + 1, a + 1, b, b + 1)
    }
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer())
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(points), gl.STATIC_DRAW)
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, gl.createBuffer())
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(order), gl.STATIC_DRAW)
    const at = gl.getAttribLocation(program, 'at')
    gl.enableVertexAttribArray(at); gl.vertexAttribPointer(at, 2, gl.FLOAT, false, 0, 0)
    const set = Object.fromEntries(['time', 'shore', 'mirror', 'size', 'curtain', 'glow'].map((name) => [name, gl.getUniformLocation(program, name)]))
    gl.enable(gl.BLEND)
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_COLOR)

    let box
    const fit = () => {
      box = size()
      const scale = Math.min(.6, 900 / box.w)
      lights.width = box.w * scale; lights.height = box.h * scale
      gl.viewport(0, 0, lights.width, lights.height)
    }
    const draw = (now) => {
      gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT)
      gl.uniform1f(set.time, 40 + now / 1000)
      gl.uniform2f(set.size, box.w, box.h)
      gl.uniform1f(set.shore, box.shore)
      for (const mirror of [0, 1]) for (const [foot, tall, seed, speed, glow] of curtains) {
        gl.uniform1f(set.mirror, mirror); gl.uniform1f(set.glow, glow)
        gl.uniform4f(set.curtain, box.start + (box.shore - box.start) * foot, tall, seed, speed)
        gl.drawElements(gl.TRIANGLES, order.length, gl.UNSIGNED_SHORT, 0)
      }
    }

    let seen = false, last = -99
    const frame = (now) => {
      if (!seen || quiet.matches) return
      if (now - last > 30) { draw(now); last = now }
      requestAnimationFrame(frame)
    }
    new IntersectionObserver(([{ isIntersecting }]) => {
      const starts = isIntersecting && !seen
      seen = isIntersecting
      if (starts) requestAnimationFrame(frame)
    }).observe(heavens)
    fit(); draw(0)
    return () => { fit(); draw(performance.now()) }
  }

  /* The sky is drawn when it comes near, and again when the page changes size. */
  new IntersectionObserver(([{ isIntersecting }], watcher) => {
    if (!isIntersecting) return
    watcher.disconnect()
    let width = 0, again = 0
    const redraw = paintLights()
    new ResizeObserver(() => {
      clearTimeout(again)
      again = setTimeout(() => {
        const box = size()
        redraw?.()
        if (box.w !== width) drawStars(box)
        width = box.w
      }, width ? 150 : 0)
    }).observe(heavens)
  }, { rootMargin: '900px' }).observe(heavens)
}
