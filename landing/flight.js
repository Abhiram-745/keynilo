/* The clay plane on the tour: a round that never ends, in 3D, behind the phone and back in front of the meadow. flier.js draws the plane
   and works out how it turns, climbs and leans. A route is a ring of points in a box: across, down, and depth (0 is nearest). */
const skies = {
  wide: {
    box: 1440, eye: [720, 260], far: 900, plane: 330, seconds: 17, weight: 330, puff: 62,
    route: [[90, 90, -230], [330, 40, -130], [610, 90, -50], [850, 150, -60], [1090, 260, 10], [1330, 270, -60], [1440, 140, -260], [1240, 40, -430], [930, 90, -500], [600, 150, -490], [290, 60, -450], [60, 90, -350]],
  },
  tall: {
    box: 390, eye: [195, 90], far: 420, plane: 176, seconds: 13, weight: 130, puff: 30,
    route: [[30, 120, -50], [115, 105, 0], [215, 60, 0], [315, 70, -20], [385, 110, -100], [340, 70, -220], [235, 30, -270], [120, 45, -270], [20, 80, -190]],
  },
}
const host = document.querySelector('.flight')
if (host && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
  const holder = host.querySelector('.plane'), smoke = host.querySelector('.smoke'), pen = smoke.getContext('2d'), show = flier(holder.querySelector('img'))
  const takes = Object.assign(new Image(), { src: 'img/clay/smoke.webp' })
  let sky, way, unit, dense, time = 1.5, take = -1
  const see = ([x, y, z]) => { const s = sky.far / (sky.far - z); return [(sky.eye[0] + (x - sky.eye[0]) * s) * unit, (sky.eye[1] + (-y - sky.eye[1]) * s) * unit, s] }

  function draw() {
    const [x, y, size] = see(way.at(time / sky.seconds))
    holder.style.translate = `${x.toFixed(2)}px ${(y + 5 * unit * Math.sin(time * 2.3)).toFixed(2)}px`
    holder.style.scale = size.toFixed(4)
    // The body and the smoke are filmed on clay's own clock, twelve pictures a second.
    if (Math.floor(time * 12) === take) return
    take = Math.floor(time * 12)
    const near = Math.min(1, Math.max(0, (size - .8) * 6)), film = take / 12
    show({ ...way.pose(film / sky.seconds), time: film, wave: near * Math.min(1, Math.max(0, Math.sin(film * .9) * 3)), look: near })
    // Balls that swell into little clouds and crumble, nine takes each.
    pen.clearRect(0, 0, smoke.width, smoke.height)
    if (!takes.naturalWidth) return
    const every = 2, last = Math.floor(take / every), a = takes.naturalHeight / 2
    for (let i = 9; i >= 0; i--) {
      const n = last - i, age = take - n * every - 4, k = Math.floor(age / 1.5)
      if (k < 0 || k > 8 || n * every < 18) continue
      const [px, py, s] = see(way.at(n * every / 12 / sky.seconds)), w = sky.puff * 1.9 * unit * s * (.75 + .3 * Math.abs(Math.sin(n * 2.3))) * dense
      pen.save(); pen.translate(px * dense, (py - age * .5 * unit) * dense); pen.rotate(n * 1.27); pen.drawImage(takes, k * a, n % 2 * a, a, a, -w / 2, -w / 2, w, w); pen.restore()
    }
  }
  const measure = () => {
    const next = skies[innerWidth <= 640 ? 'tall' : 'wide']
    if (next !== sky) { sky = next; way = flight(sky.route.map(([x, y, z]) => [x, -y, z]), sky.seconds, { ring: true, weight: sky.weight }) }
    unit = host.clientWidth / sky.box
    dense = Math.min(2, devicePixelRatio || 1)
    smoke.width = host.clientWidth * dense
    smoke.height = host.clientHeight * dense
    holder.style.width = `${sky.plane * unit}px`
    take = -1
    draw()
  }
  measure()
  new ResizeObserver(measure).observe(host)
  let on = false, last
  const step = (now) => {
    if (!on) return
    time += Math.min(.05, (now - (last ?? now)) / 1000)
    last = now
    draw()
    requestAnimationFrame(step)
  }
  new IntersectionObserver(([{ isIntersecting }]) => {
    if (isIntersecting && !on) { last = undefined; requestAnimationFrame(step) }
    on = isIntersecting
  }).observe(host)
}
