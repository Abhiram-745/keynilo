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

/* Keep all four examples in one grid cell so the layout doesn't jump when
   the text changes. */
const spot = $('.spot')
const examples = $$('[data-example]', spot)
const picks = $$('[data-pick]', spot)
const shown = $('.shown', spot)

function showExample(index) {
  const name = picks[index].dataset.pick
  if (shown.dataset.show === name) return
  shown.dataset.show = name
  examples.forEach(example => {
    const active = example.dataset.example === name
    example.setAttribute('aria-hidden', !active)
    example.classList.toggle('fresh', active)
  })
  picks.forEach((button, i) => button.setAttribute('aria-pressed', i === index))
}

picks.forEach((button, index) => button.addEventListener('click', () => showExample(index)))

/* Just me, or family mode. */
const privacy = $('.privacy')
$$('[name=mode]').forEach((radio) => radio.addEventListener('change', () => {
  privacy.dataset.mode = radio.value
  $$('[data-for]', privacy).forEach((line) => { line.hidden = line.dataset.for !== radio.value })
}))
