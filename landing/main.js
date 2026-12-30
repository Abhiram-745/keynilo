const still = matchMedia('(prefers-reduced-motion: reduce)')
const $ = (selector, root = document) => root.querySelector(selector)
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)]

/* A figure counts up to what it says. */
function count(figure) {
  const [, sign, end, unit] = figure.textContent.match(/^(\D*)(\d+)(.*)$/)
  if (still.matches) return
  const start = performance.now()
  requestAnimationFrame(function step(now) {
    const x = Math.min(1, Math.max(0, (now - start) / 1100))
    figure.textContent = sign + Math.round(end * (1 - (1 - x) ** 3)) + unit
    if (x < 1) requestAnimationFrame(step)
  })
}

const fetched = (src) => { const photo = new Image(); photo.src = src; return photo.decode() }

/* Headlines and people come in when they are first seen. */
const entrance = new IntersectionObserver((entries) => {
  for (const { isIntersecting, target } of entries) {
    if (!isIntersecting) continue
    target.classList.add('in')
    entrance.unobserve(target)
    target.querySelectorAll('[data-count]').forEach(count)
  }
}, { threshold: .25 })
$$('[data-rise], .stolen, .count, .warning').forEach((el) => entrance.observe(el))

/* Stop motion. The scam on its hook and the airliner are shown ten pictures a second, like a film made of photos: every movement
   inside a set is held between two pictures, and the clay itself changes between three takes, name.webp, name.2.webp and name.3.webp. */
const sets = new Set()
let reshoot = (piece, src) => { piece.src = src } // gives a piece other pictures
if (!still.matches) {
  const pieces = new Map($$('[data-takes]').map((piece) => [piece, [piece.src]]))
  const more = (takes, first) => {
    for (const take of [2, 3]) {
      const photo = new Image()
      photo.onload = () => { if (takes[0] === first) takes.push(photo.src) }
      photo.src = first.replace('.webp', `.${take}.webp`)
    }
  }
  reshoot = (piece, src) => { const takes = pieces.get(piece); piece.src = src; takes.splice(0, takes.length, piece.src); more(takes, piece.src) }
  const onStage = new IntersectionObserver((entries) => {
    for (const { isIntersecting, target } of entries) {
      sets[isIntersecting ? 'add' : 'delete'](target)
      if (!isIntersecting) continue
      for (const [piece, takes] of pieces) {
        if (takes.asked || !target.contains(piece)) continue
        takes.asked = true
        more(takes, takes[0])
      }
    }
  })
  $$('.tackle, .airspace').forEach((set) => onStage.observe(set))
  let picture = 0
  setInterval(() => {
    picture++
    for (const set of sets) {
      for (const move of set.getAnimations({ subtree: true })) {
        if (!(move instanceof CSSAnimation) || move.playState === 'finished') continue
        const next = (move.currentTime ?? 0) + (move.held ? 100 : 0)
        if (next >= move.effect.getComputedTiming().endTime) { move.finish(); continue }
        move.held = true
        move.pause()
        move.currentTime = next
      }
      if (picture % 3 === 0) for (const [piece, takes] of pieces) if (set.contains(piece)) piece.src = takes[picture / 3 % takes.length]
    }
  }, 100)
}

/* The safe, also in stop motion: the door opens, the money hops out and off the page, and the door shuts on nothing. */
const till = $('.till')
if (!still.matches) {
  const [vault, ...stacks] = $$('img', till), photos = [], from = [[33.1, 49.6], [50.5, 47.7], [43.5, 81.6]]
  const door = [[0, 0], [12, 1], [14, 2], [16, 3], [18, 4], [20, 5], [72, 4], [74, 6], [76, 7], [78, 8], [80, 0], [94, 0]]
  // Out of the safe, down to the floor, and away in two more hops: [picture, across, down, how high]
  const hops = [[0], [6, 74, 99, 22], [12, 108, 100, 20], [18, 146, 100, 18]]
  let picture = 0, timer, asked
  const shoot = () => {
    picture = (picture + 1) % door.at(-1)[0]
    const photo = door.findLast(([at]) => at <= picture)[1]
    if (photos[photo]) vault.src = photos[photo]
    stacks.forEach((stack, i) => {
      const t = picture - 28 - 11 * i, k = hops.findIndex(([at]) => at > t), out = t >= 0
      stack.style.visibility = picture >= 18 && picture < 72 && (!out || k > 0) ? 'visible' : 'hidden'
      if (out && k < 1) return
      const [start, x0 = from[i][0], y0 = from[i][1]] = hops[out ? k - 1 : 0], [end, x1, y1, high] = hops[Math.max(1, k)]
      const x = out ? (t - start) / (end - start) : 0, near = out ? 1 + .012 * t : 1
      const flat = out ? [.8, .94, 1.08, 1.04, 1, 1.06][t - start] : t === -1 ? .84 : 1
      stack.style.left = `${x0 + (x1 - x0) * x}%`
      stack.style.top = `${y0 + (y1 - y0) * x - 4 * high * x * (1 - x)}%`
      stack.style.transform = `translate(-50%, -100%) rotate(${out ? 9 * Math.sin(x * 2 * Math.PI) : 0}deg) scale(${(2 - flat) * near}, ${flat * near})`
    })
  }
  new IntersectionObserver(([{ isIntersecting }]) => {
    clearInterval(timer)
    if (!isIntersecting) return
    if (!asked) for (const n of Array(9).keys()) {
      const photo = new Image()
      photo.onload = () => { photos[n] = photo.src }
      photo.src = vault.src.replace('till-1', `till-${n}`)
    }
    asked = true
    timer = setInterval(shoot, 100)
  }, { threshold: .2 }).observe(till)
}

/* The clay alarm clock, in stop motion: the red hand ticks round, and then the bells go. */
const ringer = $('.ringer')
if (!still.matches) {
  const hand = $('.hand', ringer), bells = $$('.bell', ringer)
  let picture = 0, second = 0, timer
  const shoot = () => {
    picture = (picture + 1) % 74
    const t = picture - 44, on = t >= 0 && t < 24, side = picture % 2 ? 1 : -1, loud = on ? Math.min(1, (t + 1) / 4, (24 - t) / 5) : 0
    if (picture % 10 === 0) second += 6
    // A hand of clay goes a little too far and comes back.
    hand.style.transform = `rotate(${second + (picture % 10 === 0 ? 2.5 : 0) + 2 * side * loud}deg)`
    bells.forEach((bell, i) => { bell.style.transform = `rotate(${side * (i ? -9 : 9) * loud}deg)` })
    ringer.style.transform = `translate(${1.6 * side * loud}%, ${-5 * loud * [0, 1, .5][t % 3 + (on ? 0 : -t % 3)]}%) rotate(${12 + 5 * side * loud}deg)`
  }
  shoot()
  new IntersectionObserver(([{ isIntersecting }]) => {
    clearInterval(timer)
    if (isIntersecting) timer = setInterval(shoot, 100)
  }).observe(ringer)
}

/* The clay films on the feature cards: nine takes a second, a rest at the start and at the end, and only while the card is in view. */
const films = { post: [26, 5, 16], houses: [24, 6, 12], diary: [28, 5, 10] }
if (!still.matches) for (const film of $$('.film')) {
  const name = film.dataset.film, [count, before, after] = films[name], length = before + count + after
  let tick = 0, timer, ready
  const shoot = () => {
    const i = Math.max(0, Math.min(count - 1, tick++ % length - before))
    film.style.setProperty('--c', i % 4)
    film.style.setProperty('--r', Math.floor(i / 4))
  }
  new IntersectionObserver(([{ isIntersecting }]) => {
    clearInterval(timer)
    if (!isIntersecting) return
    const src = new URL(`img/cards/${name}.webp`, location.href).href
    ready ??= fetched(src).then(() => {
      tick = 0
      film.style.setProperty('--sheet', `url(${src})`)
      film.style.setProperty('--rows', Math.ceil(count / 4))
      film.classList.add('on')
    }).catch(() => {})
    timer = setInterval(shoot, 110)
  }, { rootMargin: '60px' }).observe(film)
}

/* The security check, in stop motion. The belt carries messages, emails, websites and links through the scanner and stops twice for each scam:
   when the X-ray finds the hook in it, and when the cat knocks it into the bucket. Two scams never follow each other directly. Lengths are in scanners. */
{
  const set = $('.check-in'), top = $('.belt i', set), guard = $('.guard', set), buckets = $$('.bucket', set), scanner = $('.scan', set)
  const goods = $$('.good', set), rays = $$('.ray', set), bads = goods.flatMap((good, i) => good.matches('.bad') ? [i] : [])
  // Wide screens need a wider gap, so that a thing only comes round again once it is out of sight.
  const GAP = Math.max(.86, (innerWidth / scanner.offsetWidth + 1.3) / goods.length), LOOP = GAP * goods.length, STEP = .05, SEEN = .5, SLAP = 1.72,
    // A scam on its way into the bucket, picture by picture: how far across, how high its middle is, its turn. At the end it bobs up once.
    FALL = [[.08, .3, 25], [.16, .43, 70], [.235, .47, 115], [.285, .4, 150], [.305, .24, 172], [.31, .03, 184], [.31, -.18, 188], [.31, -.18, 188], [.31, -.1, 176], [.31, -.05, 170], [.31, -.14, 176], [.31, -.18, 180]], cats = []
  const gone = new Set()
  let run = GAP * bads[0] + SEEN - STEP + 1e-6, stop = 0, why = '', bad = bads[0], picture = 0, timer, thud = 99
  const look = (n) => { if (cats[n]) guard.src = cats[n] }
  function shoot() {
    picture++
    const moves = !stop
    if (moves) run += STEP
    else stop--
    const u = scanner.offsetWidth, left = scanner.offsetLeft, before = -left / u - .6
    const where = goods.map((_, i) => ((run - GAP * i - before) % LOOP + LOOP) % LOOP + before)
    for (const i of bads) {
      const x = where[i]
      if (x < before + .2) gone.delete(i)
      if (!moves || gone.has(i)) continue
      if (x >= SEEN && x < SEEN + STEP) { stop = 15; why = 'seen'; bad = i }
      if (x >= SLAP && x < SLAP + STEP) { stop = 20; why = 'slap'; bad = i }
    }
    const seen = stop && why === 'seen' ? 15 - stop : -1, slap = stop && why === 'slap' ? 20 - stop : -1, fall = slap - 5
    set.classList.toggle('found', seen > 2 && picture % 4 < 2)

    goods.forEach((good, i) => {
      let at = where[i], high = 0, turn = 0, size = 1, there = at > before && at < before + LOOP - .1
      if (gone.has(i)) there = false
      else if (i === bad && slap >= 0) {
        if (slap < 5) turn = picture % 2 ? 3 : -3
        good.classList.toggle('falling', fall >= 0)
        if (fall >= 0) {
          const [across, middle, tip] = FALL[Math.min(fall, FALL.length - 1)]
          at += across
          high = middle - good.offsetHeight / 2 / u
          turn = tip
          size = fall < 3 ? 1 : .86
          if (fall === 6) thud = 0
          if (fall >= FALL.length - 1) { gone.add(i); there = false; good.classList.remove('falling') }
        }
      }
      // It rocks a little as the belt starts and stops, and is held still inside the scanner.
      good.style.visibility = there ? 'visible' : 'hidden'
      good.style.transform = `translate(calc(${(at * u + left).toFixed(1)}px - 50%), ${(-high * u).toFixed(1)}px) rotate(${turn + (stop || picture % 6 > 2 ? 0 : 1.2)}deg) scale(${size})`
      const on = Math.abs(where[i] - SEEN) < .36 && !gone.has(i)
      rays[i].style.visibility = on ? 'visible' : 'hidden'
      if (on) rays[i].style.transform = `translateX(${((where[i] - SEEN) * 1.1 * u).toFixed(1)}px)`
    })
    top.style.backgroundPosition = `${(run % .932 * u).toFixed(1)}px 0`

    const wide = bads.some((i) => !gone.has(i) && where[i] > SEEN - .02 && where[i] < SLAP + .02)
    look(slap >= 4 ? 3 : slap >= 0 ? 2 : wide && picture % 34 !== 0 ? 1 : 0)
    const hop = seen >= 0 && seen < 5 ? [.05, .08, .05, 0, -.012][seen] : 0
    guard.style.transform = `translateY(${(-hop * u).toFixed(1)}px) scale(1, ${hop < 0 ? .97 : slap === 4 ? .985 : picture % 24 < 12 ? 1 : 1.01})`
    for (const half of buckets) half.style.transform = thud < 7 ? `rotate(${[0, 6, -5, 3, -2, 1, 0][thud]}deg) scale(${[1.05, 1, 1, 1, 1, 1, 1][thud]}, ${[.94, 1.02, 1, 1, 1, 1, 1][thud]})` : ''
    thud++
  }
  shoot()
  if (still.matches) set.classList.add('found')
  else new IntersectionObserver(([{ isIntersecting }]) => {
    clearInterval(timer)
    if (!isIntersecting) return
    if (!cats.length) [1, 2, 3, 4].forEach((n, i) => {
      const photo = new Image()
      photo.onload = () => { cats[i] = photo.src }
      photo.src = guard.src.replace(/guard-\d/, `guard-${n}`)
    })
    timer = setInterval(shoot, 100)
  }, { threshold: .15 }).observe(set.parentElement)
}

/* What is stolen while somebody reads this page: £659.5 million over the 181 days from January to June 2026. */
const meter = $('[data-meter]')
const perSecond = 659.5e6 / (181 * 24 * 60 * 60)
const opened = Date.now()
meter.nextElementSibling.textContent = 'stolen since you opened this page, at the average rate'
const tick = () => { meter.textContent = '£' + Math.round((Date.now() - opened) / 1000 * perSecond).toLocaleString('en-GB') }
tick()
new IntersectionObserver(([entry]) => {
  clearInterval(meter.timer)
  if (entry.isIntersecting) { tick(); meter.timer = setInterval(tick, still.matches ? 5000 : 120) }
}).observe(meter)

/* A scam hangs on the hook. The guardian flies by and cuts the line, the scam drops into the pond, and another is let down.
   It does so by itself a few times while the page is watched, and at any time when the bait is pressed. */
const headline = $('.headline')
const bait = $('.bait')
const scams = [ // the words are pressed into the clay (art/words.cjs, img/hero/bait-0.webp to bait-3.webp)
  'Your account is locked. Send us the 6-digit code now.',
  'Gran, it’s me. New number. Can you send £300 now?',
  'Missed us? Scan this code to pay for redelivery.',
  'Confirm your password now or lose your account.',
]
let at = 0 // which scam hangs there
const wait = (ms) => new Promise((done) => setTimeout(done, ms))
/* The clay plane comes out of the distance, sweeps past the line and cuts it as it waves, and climbs away again. Every other time it
   comes from the other side. The way is in hundredths of the page's width: across, up and towards you. HALF is when it is over the line, in milliseconds. */
const HALF = 1750, rescue = $('.rescue'), plane = still.matches ? null : flier($('img', rescue))
const course = [[-172, 40, -160], [-122, 32, -120], [-80, 20, -78], [-47, 7, -34], [-21, 0, -8], [1, -1, 2], [24, 4, -5], [50, 15, -28], [82, 32, -66], [124, 54, -112], [178, 78, -160]]
let flights = 0
function fly() {
  const side = flights++ % 2 ? -1 : 1, way = flight(course.map(([x, y, z]) => [x * side, y, z]), HALF / 500, { weight: 150 }), middle = way.at(.5), far = 95
  const place = (t) => {
    const near = Math.max(0, 1 - Math.abs(t - .5) * 3), [x, y, z] = way.at(t).map((v, i) => v - middle[i] * (i < 2 ? near : 0)), size = far / (far - z)
    return [x * size, -y * size, size]
  }
  const start = performance.now(), ramp = (a, b, x) => { x = Math.min(1, Math.max(0, (x - a) / (b - a))); return x * x * (3 - 2 * x) }
  let puffs = 0, take = -1
  requestAnimationFrame(function step(now) {
    const time = Math.max(0, now - start) / 1000, t = Math.min(1, time * 500 / HALF), [x, y, size] = place(t)
    rescue.style.transform = `translate(${x.toFixed(2)}vw, ${(y + .25 * Math.sin(time * 5)).toFixed(2)}vw) scale(${size.toFixed(3)})`
    // It moves smoothly, but its body is posed anew twelve times a second, like a clay model on film.
    if (Math.floor(time * 12) !== take) { take = Math.floor(time * 12); const u = Math.min(1, take / 12 * 500 / HALF); plane({ ...way.pose(u), time: take / 12, wave: ramp(.2, .34, u) * (1 - ramp(.6, .72, u)), look: ramp(.14, .3, u) * (1 - ramp(.62, .8, u)) }) }
    // Behind it the smoke is kneaded in stop motion: balls that swell into little clouds and crumble (img/clay/smoke.webp, nine takes each).
    while (puffs * 62 < time * 1000 - 110 && t < .97) {
      const [px, py, s] = place(puffs * 62 / HALF / 2), puff = document.createElement('i')
      puff.className = 'puff'
      puff.style.cssText = `--x:${px.toFixed(1)}vw;--y:${(py + .5 * Math.sin(puffs * 2.1)).toFixed(1)}vw;--s:${(s * (.7 + .3 * Math.abs(Math.sin(puffs * 2.3)))).toFixed(2)};--r:${puffs * 73 % 360}deg;--kind:${puffs % 2 * 100}%`
      puff.onanimationend = () => puff.remove()
      rescue.before(puff)
      puffs++
    }
    if (t < 1) requestAnimationFrame(step)
  })
}
/* The clay people and the water are posed anew several times a second, like in a stop motion film: all takes lie in one picture, and take()
   shows one of them. The boy and the grandmother scroll, tap and blink; when something falls into the pond they look up and laugh. */
const splash = $('.splash'), phone = matchMedia('(max-width: 860px)')
const take = (thing, i, cols) => { thing.style.setProperty('--c', i % cols); thing.style.setProperty('--r', Math.floor(i / cols)) }
const calm = [0, 1, 0, 1, 0, 0, 2, 3, 2, 3, 4, 3, 2, 2, 1, 0, 1, 5, 6, 6, 6, 7, 6, 0], merry = [8, 9, 9, 10, 10, 11, 12, 11, 10, 11, 12, 11, 12, 10, 13, 13]
const crowd = $$('.stage .clay').map((who, i) => ({ who, i: i * 9, late: i }))
if (!still.matches) for (const one of crowd) {
  fetched(`img/hero/${one.who.classList[1]}-takes.webp`).then(() => {
    one.who.classList.add('on')
    setInterval(() => {
      if (document.hidden) return
      if (one.glad !== undefined) {
        const at = one.glad++ - one.late
        take(one.who, at < 0 ? 0 : merry[at], 7)
        if (at >= merry.length - 1) one.glad = undefined
      } else if (++one.i % 2) take(one.who, calm[(one.i >> 1) % calm.length], 7)
    }, 100)
  }).catch(() => {})
}
/* The pond is never quite still, and its duck looks round. */
const pond = $('.pond'), stage = $('.hero .stage'), wet = phone.matches ? 'tall' : 'wide', src = (name) => new URL(`img/hero/${name}.webp`, location.href).href
let ripple = 0
if (!still.matches) setInterval(() => { if (!document.hidden && !stage.classList.contains('wet')) take(pond, ripple++ % 16, 4) }, 125)
const bath = () => {
  const water = src(`plunge-${wet}`), fall = src(`fall-${at}`)
  splash.style.setProperty('--water', `url(${water})`)
  bait.style.setProperty('--fall', `url(${fall})`)
  return Promise.allSettled([fetched(water), fetched(fall)])
}
/* Runs a movement for so many milliseconds; step gets 0 to 1. */
const play = (long, step) => new Promise((done) => {
  const start = performance.now()
  const next = (now) => { const p = Math.min(1, Math.max(0, now - start) / long); step(p); p < 1 ? requestAnimationFrame(next) : done() }
  requestAnimationFrame(next)
})
/* The scam falls into the pond, faster and faster, and turns over because the hook is heavy. As it meets the water the film of the pond takes over:
   it plunges in, the water closes and shoots up, it comes up again, rocks on the waves, and goes under for good. WHEN is TIMES in art/3d/pond.py. */
const WHEN = [0, 45, 90, 135, 180, 230, 280, 340, 400, 460, 530, 600, 680, 760, 840, 920, 1000, 1080, 1160, 1240, 1330, 1420, 1510, 1600, 1700, 1800, 1900, 2000, 2100, 2200, 2300, 2420, 2540, 2660, 2780, 2900, 3020, 3140, 3280, 3420, 3600, 3800, 4000]
const tumble = $('.tumble')
async function dive() {
  await bath()
  const from = bait.getBoundingClientRect(), to = splash.getBoundingClientRect(), tall = phone.matches, k = to.width / (tall ? 380 : 570), last = 209.5 * k / bait.offsetWidth
  const x = to.x + (tall ? 190 : 282) * k - from.x - from.width / 2, y = to.y + (360 - (tall ? 250 : 220)) * k - from.y - from.height * .6676
  bait.classList.add('falls')
  await play(Math.min(900, Math.max(560, 1900 * y / (600 * k))), (p) => {
    take(tumble, Math.min(19, Math.floor(p * 20)), 5)
    bait.style.transform = `translate(${x * p}px, ${y * p * p}px) scale(${1 / (1 + (1 / last - 1) * p)})`
  })
  take(splash, 0, 6)
  stage.classList.add('wet')
  bait.classList.remove('falls')
  bait.style.visibility = 'hidden'
  wait(130).then(() => crowd.forEach((one) => { one.glad = 0 }))
  let shown = 0
  play(4000, (p) => {
    while (WHEN[shown + 1] <= p * 4000) shown++
    if (p < 1) take(splash, Math.min(41, shown), 6); else { ripple = 0; take(pond, 0, 4); stage.classList.remove('wet') }
  })
  await wait(3000)
}
let busy = false, timer
async function cut() {
  if (busy) return
  busy = true
  if (!still.matches) {
    headline.dataset.act = 'fly'
    fly()
    await wait(HALF)
    headline.dataset.act = 'cut'
    await dive()
  }
  at = (at + 1) % scams.length
  reshoot($('img', bait), src(`bait-${at}`))
  bait.setAttribute('aria-label', `A scam text: ${scams[at]} Cut it loose and see another`)
  for (const rule of ['transform', 'visibility']) bait.style.removeProperty(rule)
  headline.dataset.act = 'lower'
  if (!still.matches) { await wait(1300); bath() }
  busy = false
}
bait.addEventListener('click', cut)
let turns = 0
new IntersectionObserver(([entry]) => {
  clearInterval(timer)
  if (!entry.isIntersecting || still.matches) return
  timer = setInterval(() => {
    if (document.hidden || bait.matches(':focus-visible')) return
    if (++turns > scams.length) return clearInterval(timer)
    cut()
  }, 7000)
}, { threshold: .4 }).observe(bait)

/* Just me, or family mode. */
const privacy = $('.privacy')
$$('[name=mode]').forEach((radio) => radio.addEventListener('change', () => {
  privacy.dataset.mode = radio.value
  $$('[data-for]', privacy).forEach((line) => { line.hidden = line.dataset.for !== radio.value })
}))
