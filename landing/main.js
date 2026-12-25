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
$$('[data-rise], .friends').forEach((el) => entrance.observe(el))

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

/* Start an element's animation again. */
const again = (el, name) => {
  el.classList.remove(name)
  void el.getBoundingClientRect()
  el.classList.add(name)
}

/* The guardian: it answers questions, hops when poked, and turns to the pointer. */
const meet = $('.meet')
const guardian = $('.guardian')
const asks = $$('[data-say]')
const does = $('.does')
function answer(button) {
  meet.dataset.mood = button.dataset.set
  does.textContent = button.dataset.say
  asks.forEach((b) => b.setAttribute('aria-pressed', b === button))
  again(does, 'fresh')
  again(guardian, 'boing')
}
const next = () => answer(asks[(asks.findIndex((b) => b.ariaPressed === 'true') + 1) % asks.length])
asks.forEach((button) => button.addEventListener('click', () => { does.setAttribute('aria-live', 'polite'); answer(button) }))
guardian.addEventListener('click', next)

if (!still.matches && matchMedia('(hover: hover)').matches) {
  meet.addEventListener('pointermove', ({ clientX }) => {
    const box = guardian.getBoundingClientRect()
    const x = (clientX - box.left - box.width / 2) / innerWidth
    guardian.style.setProperty('--turn', `${Math.max(-1, Math.min(1, x * 1.6)) * 16}deg`)
  }, { passive: true })
}

/* A phone to try. [Square brackets] are the parts that get marked. The reasons and warnings are the app's own words, and
   its rules flag these messages and replies. */
const stories = {
  bank: {
    name: '+44 7700 900482', sub: 'Not in your contacts', face: '?',
    text: ['Your [bank account is locked.]', '[Send us the 6-digit code] now or [lose your money.]'],
    why: 'Asks for your bank code',
    reasons: [
      ['key', 'Asks for your bank code', 'Real banks never ask you to send a code, by text or on the phone.'],
      ['clock', 'Tries to rush you', 'Threats and deadlines are there to stop you thinking.'],
    ],
    risky: 'OK, it’s 482913', safe: 'I’ll call my bank.', nudge: 'Don’t send that code. Your bank will never ask for it.',
    hello: 'That one looks like a scam. What will you say?', good: 'Great idea. Use the number on your card.', back: 'No! It’s a scam. Call the bank x',
  },
  parcel: {
    name: 'Parcel Post', sub: 'Not in your contacts', face: 'P',
    text: ['Your parcel is held. [Reply with your card number and PIN] to [pay £1.99.]'],
    why: 'Asks for bank details',
    reasons: [
      ['parcel', 'Asks for bank details', 'Your bank already has them. It won’t ask in a message.'],
      ['key', 'Asks for money', 'Check with them another way, such as a call to the number you already have.'],
    ],
    risky: 'OK, my PIN is 4071', safe: 'Which parcel?', nudge: 'Don’t send that PIN. Your bank will never ask for it.',
    hello: 'A parcel that wants your PIN? Hmm.', good: 'Good question. You gave nothing away.', back: 'We didn’t order anything! x',
  },
  group: {
    name: 'Year 10 chat', sub: '14 people', face: 'Y', calm: true,
    text: ['Film night on Friday!', 'Sam’s coming too'],
    risky: 'nobody wants Sam here', safe: 'Nice, save us a seat!', nudge: 'This could hurt to read. You can change it, or not send it.',
    hello: 'Nothing risky here. I look at what you write, too.', good: 'Lovely. I’ll stay out of your way.', back: 'That’s not kind. Be nice x',
  },
}

const make = (tag, props = {}, ...children) => {
  const el = Object.assign(document.createElement(tag), props)
  el.append(...children)
  return el
}
const live = $('#live')
const liveIsland = $('.island', live)
const keeper = $('.keeper')
const chat = $('#chat')
const replies = $('#replies')
const sheet = $('#sheet')
const rooms = $$('[data-pick]')
let current, run = 0

const later = (ms) => new Promise((done) => setTimeout(done, still.matches ? 0 : ms))
function say(text, mood) {
  $('#says').textContent = text
  keeper.dataset.mood = mood
  again(keeper, 'boing')
}
const bubble = (text, mine) => {
  let i = 0
  const p = make('p', { className: mine ? 'mine' : '' }, ...text.split(/(\[.*?\])/).filter(Boolean).map((part) => {
    if (!part.startsWith('[')) return part
    const sign = make('mark', { textContent: part.slice(1, -1) })
    sign.style.setProperty('--i', i++)
    return sign
  }))
  chat.append(p)
  return p
}
const offer = (...options) => replies.replaceChildren(...options.map(([textContent, onclick]) => make('button', { type: 'button', textContent, onclick })))
const head = ({ name, sub, face }) => { $('#name').textContent = name; $('#sub').textContent = sub; $('#face').textContent = face }
const why = (on) => { sheet.classList.toggle('on', on); sheet.inert = !on }
const quiet = () => { liveIsland.dataset.state = 'rest'; live.classList.remove('typing') }
const plain = (text) => text.replace(/[[\]]/g, '')
const restart = () => offer(['Start again', () => open(current)])

async function open(name) {
  const turn = ++run
  const story = stories[current = name]
  rooms.forEach((b) => b.setAttribute('aria-pressed', b.dataset.pick === name))
  quiet()
  why(false)
  head(story)
  chat.replaceChildren()
  offer()
  for (const line of story.text) {
    await later(450)
    if (turn !== run) return
    bubble(plain(line))
  }
  await later(350)
  if (turn !== run) return
  liveIsland.dataset.state = 'check'
  keeper.dataset.mood = 'check'
  await later(1100)
  if (turn !== run) return
  if (story.calm) liveIsland.dataset.state = 'fine'
  else {
    chat.replaceChildren()
    story.text.forEach((line) => bubble(line))
    $('#why').textContent = story.why
    $('#reasons').replaceChildren(...story.reasons.map(([icon, title, text]) =>
      make('li', {}, make('img', { src: `img/spot-${icon}.webp`, alt: '' }), make('div', {}, make('b', { textContent: title }), text))))
    liveIsland.dataset.state = 'open'
  }
  say(story.hello, story.calm ? 'watch' : 'off')
  offer([story.risky, () => write(story)], [story.safe, () => { quiet(); offer(); bubble(story.safe, true); say(story.good, 'watch'); restart() }])
}
function write(story) {
  run++
  liveIsland.dataset.state = 'rest'
  offer()
  $('#draft').textContent = story.risky
  $('#nudge').textContent = story.nudge
  live.classList.add('typing')
  say('Wait! Look above the keyboard.', 'off')
}
const answers = {
  clear() {
    say('Phew. Nothing was sent.', 'watch')
    restart()
  },
  async ask(story) {
    const turn = ++run
    head({ name: 'Mum', sub: 'Online', face: 'M' })
    chat.replaceChildren()
    say('Asking someone you trust is always a good move.', 'watch')
    await later(400)
    if (turn !== run) return
    bubble(story.calm ? 'Can I say this in the group?' : 'Is this real?', true)
    await later(1100)
    if (turn !== run) return
    bubble(story.back)
    restart()
  },
  fine(story) {
    bubble(story.risky, true)
    say('OK, it’s sent. It’s always your call.', 'watch')
    restart()
  },
}
rooms.forEach((button) => button.addEventListener('click', () => {
  open(button.dataset.pick)
  if (innerWidth <= 860) $('.trial').scrollIntoView({ block: 'start' }) // the phone is below the list there
}))
$$('[data-do]').forEach((button) => button.addEventListener('click', () => {
  live.classList.remove('typing')
  answers[button.dataset.do](stories[current])
}))
$('#see').addEventListener('click', () => why(true))
$('#ok').addEventListener('click', () => { why(false); quiet() })
$('#shut').addEventListener('click', quiet)
new IntersectionObserver(([{ isIntersecting }], watcher) => {
  if (!isIntersecting) return
  watcher.disconnect()
  if (!run) open('bank')
}, { threshold: .4 }).observe(live)

/* Just me, or family mode. */
const night = $('.night')
$$('[name=mode]').forEach((radio) => radio.addEventListener('change', () => {
  night.dataset.mode = radio.value
  $$('.slip [data-for]').forEach((line) => { line.hidden = line.dataset.for !== radio.value })
}))
