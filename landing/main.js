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
$$('[data-rise], .shown, .friends, .slip, .note').forEach((el) => entrance.observe(el))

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
  $('.shown').dataset.show = name
  picks.forEach((b) => b.setAttribute('aria-pressed', b.dataset.pick === name))
}
picks.forEach((button) => button.addEventListener('click', () => show(button.dataset.pick)))

/* The deck. The marks between the cards stay where they are, so they tell how far each card has come. */
const cards = $$('.card')
const marks = $$('.at')
cards.forEach((card, i) => card.style.setProperty('--i', i))
const rests = cards.map((card) => getComputedStyle(card)) // live, so .top is always where a card comes to rest
function deal() {
  let onTop = 0
  for (let i = cards.length - 1; i >= 0; i--) {
    const rest = parseFloat(rests[i].top) || 0
    const e = Math.max(0, Math.min(1, (marks[i].getBoundingClientRect().top - rest) / (innerHeight - rest)))
    cards[i].style.setProperty('--e', e.toFixed(4))
    cards[i].style.setProperty('--p', onTop.toFixed(4))
    onTop += 1 - e
  }
}
if (!still.matches) {
  let asked = 0
  const ask = () => { asked ||= requestAnimationFrame(() => { asked = 0; deal() }) }
  addEventListener('scroll', ask, { passive: true })
  addEventListener('resize', ask)
  deal()
  // A keyboard can reach a card that lies under another one: bring it back up.
  $('.deck').addEventListener('focusin', ({ target }) => {
    const i = cards.indexOf(target.closest('.card'))
    if (cards[i].style.getPropertyValue('--p') > .3) marks[i].scrollIntoView()
  })
  if (matchMedia('(hover: hover)').matches) for (const card of cards) {
    card.addEventListener('pointermove', ({ clientX, clientY }) => {
      const box = card.getBoundingClientRect()
      card.style.setProperty('--mx', ((clientX - box.left) / box.width * 2 - 1).toFixed(3))
      card.style.setProperty('--my', ((clientY - box.top) / box.height * 2 - 1).toFixed(3))
    }, { passive: true })
    card.addEventListener('pointerleave', () => { card.style.setProperty('--mx', 0); card.style.setProperty('--my', 0) })
  }
}

/* The family card uses the visitor's own names. They stay on the page. */
const trust = $('.trust')
trust.addEventListener('input', () => {
  $('[data-who]').textContent = trust.who.value
  $('[data-me]').textContent = trust.me.value.trim() || 'Sam'
})
trust.addEventListener('submit', (event) => event.preventDefault())
