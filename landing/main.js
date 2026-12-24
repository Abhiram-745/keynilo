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

/* The guardian: it changes mood, hops when poked, and keeps an eye on the pointer. */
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
  let queued = false
  meet.addEventListener('pointermove', ({ clientX, clientY }) => {
    if (queued) return
    queued = true
    requestAnimationFrame(() => {
      queued = false
      const box = guardian.getBoundingClientRect()
      const x = clientX - box.left - box.width / 2, y = clientY - box.top - box.height * .45
      const far = Math.hypot(x, y) || 1, reach = Math.min(1, far / 200)
      $('.look', guardian).style.transform = `translate(${(x / far) * reach * 9}px, ${(y / far) * reach * 7}px)`
    })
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
