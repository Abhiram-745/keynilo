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

/* A scam hangs on the hook. The guardian flies by and cuts the line, the scam drops behind the meadow, and another is let down.
   It does so by itself a few times while the page is watched, and at any time when the bait is pressed. */
const headline = $('.headline')
const bait = $('.bait')
const lure = $('.lure')
const scams = [
  lure.innerHTML,
  'Gran, it’s me. New number. Can you send <span>£300</span> now?',
  'Missed us? Scan this code to pay for redelivery.',
  'Confirm your password now or lose your account.',
]
const wait = (ms) => new Promise((done) => setTimeout(done, ms))
let at = 0, busy = false, timer
async function cut() {
  if (busy) return
  busy = true
  if (!still.matches) {
    headline.dataset.act = 'fly'
    await wait(1150) // the plane is over the line, half way through its flight
    headline.dataset.act = 'cut'
    await wait(1250)
  }
  at = (at + 1) % scams.length
  lure.innerHTML = scams[at]
  headline.dataset.act = 'lower'
  if (!still.matches) await wait(1300)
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
