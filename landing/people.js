/* The people act: they type, look up, throw a parcel. Each one is drawn in parts with joints (art/people) and stored as a
   Lottie file in people/. The picture stands there until the file has loaded, and stays with reduced motion.
   A file is the picture's size plus PAD on every side, so that a thrown parcel is not cut off. */
const PAD = 60, still = matchMedia('(prefers-reduced-motion: reduce)')
let player, grain
const load = () => player ??= new Promise((done, failed) => {
  const script = document.createElement('script')
  script.onload = () => done(window.lottie)
  script.onerror = failed
  script.src = 'vendor/lottie.min.js'
  document.head.append(script)
})
/* The fine grain that the painted pictures have. */
const speckle = () => {
  if (grain) return grain
  grain = document.createElement('canvas')
  grain.width = grain.height = 256
  const pen = grain.getContext('2d'), dots = pen.createImageData(256, 256)
  for (let k = 0; k < dots.data.length; k += 4) {
    dots.data[k] = dots.data[k + 1] = dots.data[k + 2] = Math.random() * 255
    dots.data[k + 3] = 255
  }
  pen.putImageData(dots, 0, 0)
  return grain
}

const cast = new Map(), seen = new Set()
let frame = 0
async function enter(actor) {
  const [lottie, file] = await Promise.all([load(), fetch(`people/${actor.name}.json`).then((r) => r.json())])
  const { box, img } = actor, w = +img.getAttribute('width'), h = +img.getAttribute('height')
  const canvas = document.createElement('canvas')
  canvas.setAttribute('aria-hidden', 'true')
  Object.assign(canvas.style, { left: `${-PAD / w * 100}%`, top: `${-PAD / h * 100}%`, width: `${file.w / w * 100}%`, height: `${file.h / h * 100}%` })
  actor.canvas = canvas
  actor.pen = canvas.getContext('2d')
  actor.file = file
  actor.play = lottie.loadAnimation({ renderer: 'canvas', loop: false, autoplay: false, animationData: file, rendererSettings: { context: actor.pen, clearCanvas: true } })
  size(actor)
  draw(actor, performance.now())
  box.append(canvas)
  box.classList.add('on')
}
function size(actor) {
  if (!actor.canvas) return
  const wide = Math.min(actor.file.w, Math.round(actor.box.clientWidth * actor.file.w / +actor.img.getAttribute('width') * Math.min(2, devicePixelRatio)))
  if (!wide || wide === actor.canvas.width) return
  actor.canvas.width = wide
  actor.canvas.height = Math.round(wide * actor.file.h / actor.file.w)
  actor.play.resize(actor.canvas.width, actor.canvas.height)
  actor.at = -1
}
function draw(actor, now) {
  const { play, pen, canvas, file } = actor
  const at = now / 1000 * file.fr % file.op
  play.goToAndStop(at, true)
  pen.save()
  pen.setTransform(1, 0, 0, 1, 0, 0)
  pen.globalCompositeOperation = 'source-atop'
  pen.globalAlpha = .055
  pen.fillStyle = pen.createPattern(speckle(), 'repeat')
  pen.fillRect(0, 0, canvas.width, canvas.height)
  pen.restore()
}
function run(now) {
  frame = requestAnimationFrame(run)
  for (const actor of seen) if (actor.play && +getComputedStyle(actor.box).opacity > .01) draw(actor, now)
}
const sizes = new ResizeObserver((list) => list.forEach(({ target }) => size(cast.get(target))))
const near = new IntersectionObserver((list) => list.forEach(({ target, isIntersecting }) => {
  if (!isIntersecting) return
  near.unobserve(target)
  enter(cast.get(target)).catch(() => {}) // the picture stays
}), { rootMargin: '600px' })
const eyesOn = new IntersectionObserver((list) => {
  list.forEach(({ target, isIntersecting }) => seen[isIntersecting ? 'add' : 'delete'](cast.get(target)))
  cancelAnimationFrame(frame)
  if (seen.size) frame = requestAnimationFrame(run)
}, { rootMargin: '60px' })
if (!still.matches) for (const box of document.querySelectorAll('[data-person]')) {
  cast.set(box, { box, img: box.querySelector('img'), name: box.dataset.person })
  sizes.observe(box)
  near.observe(box)
  eyesOn.observe(box)
}
