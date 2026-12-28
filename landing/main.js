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

/* Headlines and people come in when they are first seen. */
const entrance = new IntersectionObserver((entries) => {
  for (const { isIntersecting, target } of entries) {
    if (!isIntersecting) continue
    target.classList.add('in')
    entrance.unobserve(target)
    target.querySelectorAll('[data-count]').forEach(count)
  }
}, { threshold: .25 })
$$('[data-rise], .stolen, .count, .friends, .warning, .diary').forEach((el) => entrance.observe(el))

/* Stop motion. The clay hook and the clay plane are shown ten pictures a second, like a film made of photos: every movement
   inside a set is held between two pictures, and the clay itself changes between three takes, name.webp, name.2.webp and name.3.webp. */
const sets = new Set()
if (!still.matches) {
  const pieces = new Map($$('[data-takes]').map((piece) => [piece, [piece.src]]))
  const onStage = new IntersectionObserver((entries) => {
    for (const { isIntersecting, target } of entries) {
      sets[isIntersecting ? 'add' : 'delete'](target)
      if (!isIntersecting) continue
      for (const [piece, takes] of pieces) {
        if (takes.asked || !target.contains(piece)) continue
        takes.asked = true
        for (const take of [2, 3]) {
          const photo = new Image()
          photo.onload = () => takes.push(photo.src)
          photo.src = takes[0].replace('.webp', `.${take}.webp`)
        }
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

/* Just me, or family mode. */
const privacy = $('.privacy')
$$('[name=mode]').forEach((radio) => radio.addEventListener('change', () => {
  privacy.dataset.mode = radio.value
  $$('[data-for]', privacy).forEach((line) => { line.hidden = line.dataset.for !== radio.value })
}))
