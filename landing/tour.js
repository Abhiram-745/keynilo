const still = matchMedia('(prefers-reduced-motion: reduce)')
const $ = (selector) => document.querySelector(selector)
const $$ = (selector) => [...document.querySelectorAll(selector)]

/* Seven clips, one after the other. Only the one that plays and the next one are loaded. */
const clips = ['1-welcome', '2-setup', '3-home', '4-keyboard', '5-island', '6-check', '7-dark']
const tour = $('.tour'), play = $('.play'), chapters = $$('.reel li button'), acts = $$('.acts > div'), friends = [...$('.friend').children]
const videos = clips.map((name) => {
  const v = Object.assign(document.createElement('video'), { muted: true, playsInline: true, preload: 'none', poster: `video/${name}.webp`, src: `video/${name}.mp4`, disablePictureInPicture: true })
  v.setAttribute('aria-hidden', 'true')
  return v
})
$('#screen').append(...videos)

let now = -1, wanted = false
function show(n) {
  if (n !== now) {
    if (now >= 0) videos[now].pause()
    now = n
    tour.dataset.now = n
    for (const list of [videos, acts, friends]) list.forEach((el, i) => el.classList.toggle('on', i === n))
    acts.forEach((el, i) => { el.inert = i !== n })
    chapters.forEach((b, i) => {
      b.style.setProperty('--done', i < n ? 1 : 0)
      if (i === n) b.setAttribute('aria-current', 'step')
      else b.removeAttribute('aria-current')
    })
  }
  if (videos[n].readyState) videos[n].currentTime = 0
  dusk()
  if (videos[n + 1]) videos[n + 1].preload = 'auto'
}
/* The last clip switches the app to dark, and the meadow follows. */
function dusk() {
  tour.classList.toggle('late', now === clips.length - 1 && (videos[now].currentTime > .8 || still.matches))
}
function run(on) {
  wanted = on
  if (!on) return videos[now].pause()
  if (videos[now].ended && now === clips.length - 1) show(0)
  videos[now].play().catch(() => mark()) // the browser wants a tap first
}
function mark() {
  const on = !videos[now].paused
  play.setAttribute('aria-label', on ? 'Pause' : 'Play')
  tour.classList.toggle('playing', on)
}
function tick() {
  const v = videos[now]
  if (v.duration) chapters[now].style.setProperty('--done', v.currentTime / v.duration)
  dusk()
  if (!v.paused) requestAnimationFrame(tick)
}
videos.forEach((v, i) => {
  v.addEventListener('play', () => { mark(); tick() })
  v.addEventListener('pause', mark)
  v.addEventListener('ended', () => {
    if (i !== now || i === clips.length - 1) return mark()
    show(i + 1)
    run(true)
  })
})
play.addEventListener('click', () => run(videos[now].paused))
$('.tap').addEventListener('click', () => run(videos[now].paused))
chapters.forEach((b, i) => b.addEventListener('click', () => { show(i); run(true) }))

show(0)
if (!still.matches) new IntersectionObserver(([{ isIntersecting }], watcher) => {
  if (!isIntersecting) return videos[now].pause()
  if (now === 0 && !wanted && !videos[0].currentTime) run(true)
  else if (wanted) run(true)
}, { threshold: .3 }).observe($('.phone'))
