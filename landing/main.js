const still = matchMedia('(prefers-reduced-motion: reduce)')
const $ = (selector, root = document) => root.querySelector(selector)
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)]

/* Headlines and people come in when they are first seen. */
const entrance = new IntersectionObserver((entries) => {
  for (const { isIntersecting, target } of entries) {
    if (!isIntersecting) continue
    target.classList.add('in')
    entrance.unobserve(target)
  }
}, { threshold: .25 })
$$('[data-rise], .grandad, .friends').forEach((el) => entrance.observe(el))

/* The aeroplane loops, dawdles next to the headline, flies on, and comes round again. */
const skies = {
  wide: { box: [1440, 560], width: 44, near: [1226, 392], routes: [
    'M-180 505C40 485 190 400 262 268S330 60 214 74S96 236 236 300S520 330 700 210S1000 -20 1110 140S1110 405 1226 392S1420 300 1600 60',
    'M-180 60C60 60 210 190 420 260S820 420 960 300S1010 90 900 96S800 260 930 340S1130 410 1226 392S1450 330 1600 420',
  ] },
  tall: { box: [390, 260], width: 22, near: [240, 106], routes: [
    'M-90 208C-10 200 60 190 98 144S96 52 54 68S40 166 112 180S186 144 240 106S360 50 470 20',
    'M-90 40C0 30 60 60 110 110S190 170 200 110S140 40 130 90S190 130 240 106S380 90 470 130',
  ] },
}
const flight = $('.flight.over')
const plane = $('.plane')
const smoke = $('.smoke')

function chart({ near }, d) {
  const path = document.createElementNS('http://www.w3.org/2000/svg', 'path')
  path.setAttribute('d', d)
  const length = path.getTotalLength(), count = 420, at = []
  for (let i = 0; i <= count; i++) at.push(path.getPointAtLength((i / count) * length))
  let slow = 0, turn = 0
  const points = at.map(({ x, y }, i) => {
    const a = at[Math.max(0, i - 2)], b = at[Math.min(count, i + 2)]
    let angle = Math.atan2(b.y - a.y, b.x - a.x) * 180 / Math.PI
    angle += Math.round((turn - angle) / 360) * 360 // keep turning the same way through a loop
    turn = angle
    if (Math.hypot(x - near[0], y - near[1]) < Math.hypot(at[slow].x - near[0], at[slow].y - near[1])) slow = i
    return { x, y, angle, nx: -Math.sin(angle * Math.PI / 180), ny: Math.cos(angle * Math.PI / 180) }
  })
  return { points, count, slow }
}

function draw(sky, { points, count, slow }, at, tail) {
  const unit = 100 / sky.box[0], i = Math.min(count - 1, Math.floor(at)), part = Math.min(1, at - i)
  const a = points[i], b = points[i + 1], mix = (k) => a[k] + (b[k] - a[k]) * part
  plane.style.translate = `${mix('x') * unit}cqw ${mix('y') * unit}cqw`
  plane.style.rotate = `${mix('angle') + 5}deg`
  plane.style.scale = .6 + .4 * Math.min(1, at / slow)
  // Smoke: narrow behind the plane, wider as it spreads, and gone at its end.
  const from = Math.max(0, Math.floor(tail)), to = Math.min(count, Math.floor(at) - 3), one = [], other = []
  for (let k = from; k <= to; k++) {
    const old = (at - k) / Math.max(1, at - tail), p = points[k]
    const w = sky.width / 2 * (.2 + .8 * old ** .8) * Math.min(1, (1 - old) * 2.6)
    one.push(`${(p.x + p.nx * w).toFixed(1)} ${(p.y + p.ny * w).toFixed(1)}`)
    other.push(`${(p.x - p.nx * w).toFixed(1)} ${(p.y - p.ny * w).toFixed(1)}`)
  }
  smoke.firstElementChild.setAttribute('d', to > from ? `M${one.concat(other.reverse()).join('L')}Z` : '')
}

let sky, charts, lap = 0, at = 0, left = 0, past = []
function look() {
  const next = matchMedia('(max-width: 640px)').matches ? skies.tall : skies.wide
  if (next === sky) return
  sky = next
  charts = sky.routes.map((d) => chart(sky, d))
  smoke.setAttribute('viewBox', `0 0 ${sky.box.join(' ')}`)
  at = left = 0
  past = []
  if (still.matches) draw(sky, charts[0], charts[0].slow, charts[0].slow * .42)
}
look()
addEventListener('resize', look)

function fly(now, before = now) {
  const step = Math.min(50, now - before), route = charts[lap % 2]
  const close = Math.exp(-(((at - route.slow) / 26) ** 2))
  at += step * .062 * (1 - .93 * close)
  past.push([now, at])
  if (at > route.count && !left) left = now
  const linger = left ? 3400 - (now - left) * 4 : 3400 // once the plane has gone, its smoke clears quickly
  while (past.length > 1 && now - past[0][0] > linger) past.shift()
  draw(sky, route, Math.min(at, route.count), past[0][1])
  if (left && now - left > 750) {
    lap++
    left = 0
    at = 0
    past = []
    flight.classList.add('behind') // from now on it passes behind the words
  }
  if (up) requestAnimationFrame((then) => fly(then, now))
}
let up = false
if (!still.matches) new IntersectionObserver(([{ isIntersecting }]) => {
  if (isIntersecting === up) return
  up = isIntersecting
  past = []
  if (up) requestAnimationFrame((now) => fly(now))
}).observe($('.hero .pitch'))

/* The phone plays a short story: a scam, then a message that is fine. After three rounds it rests on the warning. */
const phone = $('.phone')
const screen = $('.screen')
const island = $('.island')
let onScreen = false
let wake = () => {}
new IntersectionObserver(([entry]) => {
  onScreen = entry.isIntersecting
  if (onScreen) wake()
}).observe(phone)

const pause = async (ms) => {
  await new Promise((done) => setTimeout(done, ms))
  if (!onScreen) await new Promise((done) => { wake = done })
}
const bubbles = (chat) => $$(`.chat.${chat} p`)

async function receive(chat) {
  bubbles(chat).forEach((p) => p.classList.add('wait'))
  screen.dataset.chat = chat
  await pause(600)
  for (const p of bubbles(chat)) {
    if (p.classList.contains('mine')) continue
    p.classList.remove('wait')
    await pause(850)
  }
  island.dataset.state = 'check'
  await pause(1300)
}

async function story() {
  screen.classList.remove('typing')
  island.dataset.state = 'rest'
  bubbles('scam').forEach((p) => p.classList.add('wait'))
  await pause(500)
  for (let round = 1; ; round++) {
    await receive('scam')
    island.dataset.state = 'open'
    screen.classList.add('typing')
    if (round === 3) return
    await pause(5200)
    screen.classList.remove('typing')
    island.dataset.state = 'rest'
    await pause(700)
    await receive('safe')
    island.dataset.state = 'fine'
    await pause(700)
    $('.chat .mine').classList.remove('wait')
    await pause(1700)
    island.dataset.state = 'rest'
    await pause(700)
  }
}
if (!still.matches) story()

/* The guardian: it changes mood, hops when poked, and turns to the pointer. */
const meet = $('.meet')
const guardian = $('.guardian')
const does = {
  watch: 'Stays quiet until you need it.',
  check: 'Looks for scams, pressure and bullying, right on your phone.',
  off: 'Says why, calmly. You decide what happens next.',
}
function hop() {
  guardian.classList.remove('boing')
  void guardian.getBoundingClientRect() // start the hop again
  guardian.classList.add('boing')
}
function feel(mood) {
  meet.dataset.mood = mood
  $('.does').textContent = does[mood]
  $$('[data-set]').forEach((b) => b.setAttribute('aria-pressed', b.dataset.set === mood))
  hop()
}
const jobs = Object.keys(does)
const next = () => feel(jobs[(jobs.indexOf(meet.dataset.mood) + 1) % jobs.length])
let turns = 0
const stop = () => {
  clearInterval(turns)
  $('.does').setAttribute('aria-live', 'polite') // say it out loud only when someone asked
}
$$('[data-set]').forEach((button) => button.addEventListener('click', () => { stop(); feel(button.dataset.set) }))
guardian.addEventListener('click', () => { stop(); next() })
if (!still.matches) new IntersectionObserver(([{ isIntersecting }], watcher) => {
  if (!isIntersecting) return
  watcher.disconnect()
  turns = setInterval(() => { if (!document.hidden) next() }, 4200)
  setTimeout(() => clearInterval(turns), 4200 * 6 + 100) // twice through, then it rests
}, { threshold: .6 }).observe(guardian)

if (!still.matches && matchMedia('(hover: hover)').matches) {
  meet.addEventListener('pointermove', ({ clientX }) => {
    const box = guardian.getBoundingClientRect()
    const x = (clientX - box.left - box.width / 2) / innerWidth
    guardian.style.setProperty('--turn', `${Math.max(-1, Math.min(1, x * 1.6)) * 16}deg`)
  }, { passive: true })
}

/* Messages to check. [Square brackets] are the parts that get highlighted; the reasons are the app's own words. */
const messages = {
  bank: {
    from: '+44 7700 900482, not in your contacts',
    text: 'Your [bank account is locked.] [Send us the 6-digit code] now or [lose your money.]',
    reasons: [
      ['key', 'Asks for your bank code', 'Real banks never ask you to send a code, by text or on the phone.'],
      ['clock', 'Tries to rush you', 'Threats and deadlines are there to stop you thinking.'],
    ],
  },
  parcel: {
    from: 'Parcel Post, not in your contacts',
    text: 'We couldn’t deliver your parcel. [Pay £1.99 here] [before midnight] or it goes back.',
    reasons: [
      ['parcel', 'Asks you to pay through a link', 'Don’t tap it. Go to the website or app you normally use.'],
      ['clock', 'Tries to rush you', 'Threats and deadlines are there to stop you thinking.'],
    ],
  },
  chat: {
    from: 'Year 10 chat',
    text: 'lol [nobody wants you here.] just leave the group already',
    reasons: [['pause', 'Unkind words', 'This is about them, not you. You don’t have to reply.']],
  },
  mum: {
    from: 'Mum',
    text: 'Running 10 mins late, sorry! Can you put the oven on? x',
    reasons: [['device', 'Looks fine', 'Nothing risky here, so we stay out of your way.']],
  },
}

const make = (tag, props = {}, ...children) => {
  const el = Object.assign(document.createElement(tag), props)
  el.append(...children)
  return el
}
const check = $('.check')
const picks = $$('[data-pick]')

function show(name) {
  const { from, text, reasons } = messages[name]
  $('#from').textContent = from
  $('#message').replaceChildren(...text.split(/(\[.*?\])/).filter(Boolean).map((part) =>
    part.startsWith('[') ? make('mark', { textContent: part.slice(1, -1) }) : part))
  $('#reasons').replaceChildren(...reasons.map(([icon, title, why]) =>
    make('li', {}, make('img', { src: `img/spot-${icon}.webp`, alt: '' }), make('div', {}, make('b', { textContent: title }), why))))
  for (const list of [$$('mark', check), $$('li', check)]) list.forEach((el, i) => el.style.setProperty('--i', i))
  check.classList.remove('fresh')
  void check.offsetWidth // start the animations again
  check.classList.add('fresh')
  picks.forEach((b) => b.setAttribute('aria-pressed', b.dataset.pick === name))
}
picks.forEach((button) => button.addEventListener('click', () => show(button.dataset.pick)))

/* Just me, or family mode. */
const night = $('.night')
$$('[name=mode]').forEach((radio) => radio.addEventListener('change', () => {
  night.dataset.mode = radio.value
  $$('.mode [data-for]').forEach((line) => { line.hidden = line.dataset.for !== radio.value })
}))
