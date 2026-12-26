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
$$('[data-rise], .shown, .friends, .warning').forEach((el) => entrance.observe(el))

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

/* Match the highlighted words on the phone to the reason below them. */
const clues = $('.clues')
const cluePicks = $$('[data-clue-pick]', clues)
for (const button of cluePicks) button.addEventListener('click', () => {
  const choice = button.dataset.cluePick
  clues.dataset.clue = choice
  cluePicks.forEach(pick => pick.setAttribute('aria-pressed', pick === button))
  $$('[data-reason]', clues).forEach(reason => { reason.hidden = reason.dataset.reason !== choice })
})

/* The first example is in the HTML so it also works without JavaScript.
   Square brackets mark the phrases to highlight in each other example. */
const messages = {
  parcel: {
    from: 'Photo of a delivery slip · QR code',
    text: 'Missed us? [Scan this code] to pay for redelivery.',
    reasons: [
      ['parcel', 'A risky link in the code', 'Keynilo can check the address inside a QR code without opening the page.'],
      ['device', 'Check with the courier', 'Look up your parcel in the courier’s own app before you pay.'],
    ],
  },
  chat: {
    from: 'Group notification · Year 10',
    text: 'lol [nobody wants you here.] just leave the group already',
    reasons: [
      ['pause', 'This looks like bullying', 'You don’t owe anyone a reply. Keep a screenshot and tell someone you trust.'],
      ['support', 'Want to talk?', 'If you’re under 19, you can call Childline free on 0800 1111.'],
    ],
  },
  mum: {
    from: 'Your draft · To Mum',
    text: 'Just got on the bus. I’ll pick up some milk on the way home x',
    reasons: [['device', 'No warning signs', 'The keyboard stays quiet so you can finish your reply.']],
  },
}

const make = (tag, props = {}, ...children) => {
  const el = Object.assign(document.createElement(tag), props)
  el.append(...children)
  return el
}
const check = $('.check')
const picks = $$('[data-pick]')

const initialCheck = check.cloneNode(true)
function show(name) {
  if (name === 'bank') check.replaceChildren(...initialCheck.cloneNode(true).children)
  else renderMessage(messages[name])
  animateCheck(name)
}
function renderMessage({ from, text, reasons }) {
  $('#from').textContent = from
  $('#message').replaceChildren(...text.split(/(\[.*?\])/).filter(Boolean).map((part) =>
    part.startsWith('[') ? make('mark', { textContent: part.slice(1, -1) }) : part))
  $('#reasons').replaceChildren(...reasons.map(([icon, title, why]) =>
    make('li', {}, make('img', { src: `img/spot-${icon}.webp`, alt: '' }), make('div', {}, make('b', { textContent: title }), why))))
}
function animateCheck(name) {
  for (const list of [$$('mark', check), $$('li', check)]) list.forEach((el, i) => el.style.setProperty('--i', i))
  check.classList.remove('fresh')
  void check.offsetWidth // start the animations again
  check.classList.add('fresh')
  $('.shown').dataset.show = name
  picks.forEach((b) => b.setAttribute('aria-pressed', b.dataset.pick === name))
}
picks.forEach((button) => button.addEventListener('click', () => show(button.dataset.pick)))

/* The arrows turn the cards one by one. */
const row = $('.pair')
const [back, on] = $$('.turn button')
const step = () => row.children[1].offsetLeft - row.children[0].offsetLeft
const progress = $('.progress')
const ends = () => {
  const range = row.scrollWidth - row.clientWidth
  progress.style.setProperty('--fraction', Math.max(0, Math.min(1, row.scrollLeft / range)))
  back.disabled = row.scrollLeft < 8
  on.disabled = row.scrollLeft > row.scrollWidth - row.clientWidth - 8
}
back.addEventListener('click', () => row.scrollBy({ left: -step(), behavior: still.matches ? 'auto' : 'smooth' }))
on.addEventListener('click', () => row.scrollBy({ left: step(), behavior: still.matches ? 'auto' : 'smooth' }))
row.addEventListener('scroll', ends, { passive: true })
addEventListener('resize', ends)
ends()

/* With a mouse, a card lifts and leans towards the pointer, and the row can be pulled along. */
if (matchMedia('(hover: hover) and (pointer: fine)').matches) {
  const rest = (card) => ['--x', '--y', '--lift'].forEach((name) => card.style.removeProperty(name))
  if (!still.matches) for (const card of row.children) {
    card.addEventListener('pointermove', ({ clientX, clientY }) => {
      const box = card.getBoundingClientRect()
      card.style.setProperty('--x', ((clientX - box.left) / box.width * 2 - 1).toFixed(3))
      card.style.setProperty('--y', ((clientY - box.top) / box.height * 2 - 1).toFixed(3))
      card.style.setProperty('--lift', 1)
    }, { passive: true })
    card.addEventListener('pointerleave', () => rest(card))
  }
  let from = null
  row.addEventListener('dragstart', (event) => event.preventDefault())
  row.addEventListener('pointerdown', ({ clientX, button }) => { if (button === 0) from = { x: clientX, left: row.scrollLeft } })
  addEventListener('pointermove', ({ clientX }) => {
    if (!from) return
    if (Math.abs(clientX - from.x) > 6) row.classList.add('held')
    if (row.classList.contains('held')) row.scrollLeft = from.left + from.x - clientX
  }, { passive: true })
  const drop = () => {
    if (!from) return
    const pulled = row.scrollLeft - from.left
    from = null
    if (!row.classList.contains('held')) return
    // On to the next card after a short pull, and only then snap again, so that the row glides there.
    const further = Math.abs(pulled) > 40 ? Math.sign(pulled) * .35 : 0
    const cards = Math.round(row.scrollLeft / step() + further)
    row.scrollTo({ left: cards * step(), behavior: still.matches ? 'auto' : 'smooth' })
    setTimeout(() => row.classList.remove('held'), still.matches ? 0 : 600)
  }
  addEventListener('pointerup', drop)
  addEventListener('pointercancel', drop)
}

/* Just me, or family mode. */
const privacy = $('.privacy')
$$('[name=mode]').forEach((radio) => radio.addEventListener('change', () => {
  privacy.dataset.mode = radio.value
  $$('[data-for]', privacy).forEach((line) => { line.hidden = line.dataset.for !== radio.value })
}))
