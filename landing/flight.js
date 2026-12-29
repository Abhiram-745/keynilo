/* The clay plane's flight, in stop motion: a closed route in 3D that never leaves the page. It turns, banks and climbs along the way. */
const still = matchMedia('(prefers-reduced-motion: reduce)')

/* Each route is a ring of points in a box: across, down, and depth (0 is nearest). The curve runs smoothly between them.
   The flight begins where the plane first passes [from] on its way to the right. A picture of it hangs there until it can fly. */
const skies = {
  wide: {
    box: [1440, 560], eye: [720, 270], far: 900, plane: 372, speed: 275, smoke: 34, from: 235,
    route: [
      [170, 400, -70], [470, 250, -30], [860, 140, 0], [1210, 380, 0], [1400, 330, -200], [1230, 130, -440], [760, 50, -520], [300, 90, -440], [20, 230, -270],
      [150, 420, -60], [480, 190, -40], [850, 180, 0], [1190, 230, 0], [1400, 400, -190], [1210, 380, -420], [720, 230, -500], [270, 130, -440], [20, 240, -260],
    ],
  },
  /* The tour: round the back of the phone. */
  tour: {
    box: [1440, 700], eye: [720, 260], far: 900, plane: 300, speed: 240, smoke: 28, from: 300, back: true,
    route: [[170, 250, -40], [420, 130, 0], [720, 150, -60], [1040, 240, 0], [1300, 270, -30], [1400, 170, -230], [1150, 60, -430], [760, 130, -500], [360, 90, -430], [70, 120, -240]],
  },
  tall: {
    box: [390, 260], eye: [195, 110], far: 360, plane: 184, speed: 96, smoke: 17, from: 130,
    route: [[80, 138, -30], [195, 150, 0], [310, 140, -20], [350, 96, -110], [255, 42, -190], [135, 44, -190], [40, 92, -110]],
  },
}

const mix = (a, b, t) => a + (b - a) * t
const wrap = (a) => a - Math.round(a / (2 * Math.PI)) * 2 * Math.PI
const ease = (t) => { t = Math.min(1, Math.max(0, t)); return t * t * (3 - 2 * t) }

function chart({ route, box, eye, far, speed, from }) {
  const n = route.length, count = n * 60, points = [], length = []
  for (let i = 0; i <= count; i++) {
    const at = i / count * n, k = Math.floor(at), t = at - k, u = 1 - t
    const w = [u ** 3 / 6, (3 * t ** 3 - 6 * t ** 2 + 4) / 6, (3 * u ** 3 - 6 * u ** 2 + 4) / 6, t ** 3 / 6]
    const p = [0, 1, 2].map((axis) => w.reduce((sum, v, j) => sum + v * route[(k + j) % n][axis], 0))
    points.push(p)
    if (!i) { length.push(0); continue }
    const calm = 1.25 - .5 * Math.min(1, Math.abs(p[0] - eye[0]) / box[0] * 2.1) ** 2 // quicker past the words, slower beside them
    length.push(length[i - 1] + Math.hypot(...p.map((v, axis) => v - points[i - 1][axis])) / calm)
  }
  const lap = length[count] / speed
  let start = 0
  const place = (time) => {
    const want = (((time + start) % lap + lap) % lap) * speed
    let a = 0, b = count
    while (b - a > 1) { const m = (a + b) >> 1; if (length[m] <= want) a = m; else b = m }
    const t = (want - length[a]) / (length[b] - length[a])
    return [0, 1, 2].map((axis) => mix(points[a][axis], points[b][axis], t))
  }
  const at = (time) => { const p = place(time); p[1] += box[1] * .008 * Math.sin(time * 1.4); return p }
  const see = ([x, y, z]) => { const s = far / (far - z); return [eye[0] + (x - eye[0]) * s, eye[1] + (y - eye[1]) * s, s] }
  const aim = (time) => {
    const [a, b] = [at(time - .06), at(time + .06)], v = b.map((k, axis) => k - a[axis])
    return { yaw: Math.atan2(-v[2], v[0]), pitch: Math.atan2(-v[1], Math.hypot(v[0], v[2])), away: v[2] < 0, front: at(time)[2] > -far * .25 }
  }
  const right = (time) => see(place(time))[0] > from
  for (let time = 0; time < lap; time += .02) if (!right(time) && right(time + .02) && !aim(time).away) { start = time; break }
  return { at, see, aim, lap }
}

/* Where the plane is, and how it is turned. */
function pose(route, time) {
  const [x, y, size] = route.see(route.at(time)), { yaw, pitch, away, front } = route.aim(time)
  const turn = wrap(route.aim(time + .3).yaw - route.aim(time - .3).yaw) / .6
  return {
    x, y, away, front, yaw, pitch, size, time,
    bank: -Math.atan(turn * .48) + .05 * Math.sin(time * 1.1), // it leans into its turns
    swing: -turn * .28,
    face: 1.25 * Math.sin(-Math.PI / 2 - yaw), // the pilot looks at you, but not over the tail
    wave: ease((time - .4) * 1.2) * ease((size - .9) * 12) * ease(Math.cos(yaw) * 2), // it waves when it is near
  }
}

export { skies, chart, pose }

/* The clay plane was photographed from four sides, with its nose to the right. Which picture shows it, and whether it is turned over:
   the heading is 0 to the right, 90 towards you, 180 to the left and 270 away from you. */
function view(yaw) {
  const to = ((-yaw * 180 / Math.PI) % 360 + 360) % 360
  if (to < 22 || to > 338) return ['side', 1]
  if (to < 66) return ['near', 1]
  if (to < 114) return ['front', 1]
  if (to < 158) return ['near', -1]
  if (to < 202) return ['side', -1]
  return ['back', to < 270 ? -1 : 1]
}

export function fly(host) {
  if (still.matches) return
  const holder = host.querySelector('.plane'), plane = holder.querySelector('img'), smoke = host.querySelector('.smoke')
  const pen = smoke.getContext('2d'), photos = {}
  for (const name of ['side', 'near', 'front', 'back']) for (const n of [1, 2, 3]) {
    const photo = new Image()
    photo.onload = () => { photos[`${name}-${n}`] = photo.src }
    photo.src = plane.src.replace('near-1', `${name}-${n}`)
  }
  let sky, route, unit, dense, time = 0, picture = 0
  const measure = () => {
    const next = skies[host.dataset.sky || (innerWidth <= 640 ? 'tall' : 'wide')]
    if (next !== sky) { sky = next; route = chart(sky); time = 0 }
    unit = host.clientWidth / sky.box[0]
    dense = Math.min(2, devicePixelRatio || 1)
    smoke.width = host.clientWidth * dense
    smoke.height = host.clientHeight * dense
    holder.style.width = `${sky.plane * unit}px`
    draw()
  }

  function draw() {
    const { x, y, away, front, yaw, pitch, bank, size } = pose(route, time), [name, way] = view(yaw)
    holder.style.translate = `${x * unit}px ${y * unit}px`
    const src = photos[`${name}-${picture % 3 + 1}`]
    if (src) plane.src = src
    plane.style.transform = `scale(${(size * way).toFixed(3)}, ${size.toFixed(3)}) rotate(${(name === 'front' ? bank * 24 : -pitch * 50 + bank * 6).toFixed(1)}deg)`
    smoke.style.zIndex = away ? 2 : 1
    holder.style.zIndex = front && !sky.back ? 4 : 1 // round the headline: across the front, and back behind it

    // Smoke: narrow behind the plane, wider as it spreads, and gone at its end.
    pen.clearRect(0, 0, smoke.width, smoke.height)
    pen.strokeStyle = '#fffdf2'
    pen.lineCap = 'round'
    const steps = 90, tail = Math.min(3.2, time), gap = .3
    let before
    for (let i = 0; i <= steps; i++) {
      const old = i / steps, [px, py, ps] = route.see(route.at(time - gap - old * tail))
      if (before) {
        pen.lineWidth = Math.max(.01, sky.smoke * unit * dense * ps * (.16 + .84 * old ** .8) * Math.min(1, (1 - old) * 2.4))
        pen.beginPath()
        pen.moveTo(before[0] * unit * dense, before[1] * unit * dense)
        pen.lineTo(px * unit * dense, py * unit * dense)
        pen.stroke()
      }
      before = [px, py]
    }
  }

  measure()
  new ResizeObserver(measure).observe(host)
  host.classList.add('up')
  // Stop motion: ten pictures a second.
  let timer
  new IntersectionObserver(([{ isIntersecting }]) => {
    clearInterval(timer)
    if (isIntersecting) timer = setInterval(() => { time += .1; picture++; draw() }, 100)
  }).observe(host)
}

const host = globalThis.document?.querySelector('.flight')
if (host) fly(host)
