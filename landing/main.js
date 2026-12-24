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

/* The aeroplane flies in along its smoke, loops, and stays next to the headline. */
async function fly() {
  const plane = $('.plane')
  const smoke = $$('.smoke').find((svg) => svg.getClientRects().length)
  const route = $('.route', smoke), length = route.getTotalLength(), unit = 100 / smoke.viewBox.baseVal.width
  const steps = 90, frames = []
  let turn = null
  for (let i = 0; i <= steps; i++) {
    const at = (i / steps) * length
    const { x, y } = route.getPointAtLength(at)
    const a = route.getPointAtLength(Math.max(0, at - 14)), b = route.getPointAtLength(Math.min(length, at + 14))
    let angle = Math.atan2(b.y - a.y, b.x - a.x) * 180 / Math.PI
    if (turn !== null) angle += Math.round((turn - angle) / 360) * 360 // keep turning the same way through the loop
    turn = angle
    frames.push({ x, y, angle, far: i / steps })
  }
  const whole = Math.round(turn / 360) * 360
  const flight = frames.map(({ x, y, angle, far }) => {
    const settle = Math.max(0, (far - .86) / .14) // the last stretch eases into level flight
    return { translate: `${x * unit}cqw ${y * unit}cqw`, rotate: `${(angle + 6) * (1 - settle) + whole * settle}deg`, scale: `${.55 + .45 * far}` }
  })
  const timing = { duration: 4200, delay: 500, easing: 'cubic-bezier(.35, .1, .3, 1)', fill: 'both' }
  plane.animate(flight, timing)
  await $('.reveal', smoke).animate([{ strokeDashoffset: 1 }, { strokeDashoffset: .035 }], timing).finished
  smoke.parentElement.classList.add('landed')
}
if (still.matches) $('.flight').classList.add('landed')
else fly()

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
  await pause(1300)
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
$$('[data-set]').forEach((button) => button.addEventListener('click', () => feel(button.dataset.set)))
guardian.addEventListener('click', hop)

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
    text: 'Your [bank account is locked.] [Send us the 6-digit code] now or [lose your money.]',
    reasons: [
      ['key', 'Asks for your bank code', 'Real banks never ask you to send a code, by text or on the phone.'],
      ['clock', 'Tries to rush you', 'Threats and deadlines are there to stop you thinking.'],
    ],
  },
  parcel: {
    text: 'We couldn’t deliver your parcel. [Pay £1.99 here] [before midnight] or it goes back.',
    reasons: [
      ['parcel', 'Asks you to pay through a link', 'Don’t tap it. Go to the website or app you normally use.'],
      ['clock', 'Tries to rush you', 'Threats and deadlines are there to stop you thinking.'],
    ],
  },
  chat: {
    text: 'lol [nobody wants you here.] just leave the group already',
    reasons: [['pause', 'Unkind words', 'This is about them, not you. You don’t have to reply.']],
  },
  mum: {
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
  const { text, reasons } = messages[name]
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
