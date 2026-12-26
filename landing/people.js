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
  const { img } = actor, w = +img.getAttribute('width'), h = +img.getAttribute('height')
  const canvas = document.createElement('canvas')
  canvas.setAttribute('aria-hidden', 'true')
  Object.assign(canvas.style, { left: `${-PAD / w * 100}%`, top: `${-PAD / h * 100}%`, width: `${file.w / w * 100}%`, height: `${file.h / h * 100}%` })
  Object.assign(actor, { canvas, file, lottie, pen: canvas.getContext('2d') })
  size(actor)
}
/* The player sizes its own helper canvases only when it starts, so another size means a new start. */
function size(actor) {
  if (!actor.canvas) return
  const { canvas, file, lottie, pen } = actor
  const wide = Math.min(file.w, Math.round(actor.box.clientWidth * file.w / +actor.img.getAttribute('width') * Math.min(2, devicePixelRatio)))
  if (!wide || Math.abs(wide - canvas.width) < 3 && actor.play) return
  actor.play?.destroy()
  canvas.width = wide
  canvas.height = Math.round(wide * file.h / file.w)
  actor.play = lottie.loadAnimation({ renderer: 'canvas', loop: false, autoplay: false, animationData: structuredClone(file), rendererSettings: { context: pen, clearCanvas: true } })
  draw(actor)
  if (canvas.isConnected) return
  actor.box.append(canvas)
  actor.box.classList.add('on')
}
function draw(actor) {
  const { play, pen, canvas, file, time = 0 } = actor
  const at = time / 1000 * file.fr % file.op
  // Always a whole new picture: the player skips frames in which nothing moves, and the grain would then be laid over itself.
  play.renderer.renderFrame(at, true)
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
  for (const actor of seen) {
    if (!actor.play) continue
    // Everyone's story starts from the beginning when they come into view: what you scroll to, you see happen.
    const hidden = +getComputedStyle(actor.box).opacity < .01
    if (hidden || !actor.on) { actor.start = null; if (hidden) continue }
    if (actor.on) actor.start ??= now
    actor.time = actor.on ? now - actor.start : 0
    draw(actor)
  }
}
const sizes = new ResizeObserver((list) => list.forEach(({ target }) => size(cast.get(target))))
const near = new IntersectionObserver((list) => list.forEach(({ target, isIntersecting }) => {
  if (!isIntersecting) return
  near.unobserve(target)
  enter(cast.get(target)).catch(() => {}) // the picture stays
}), { rootMargin: '600px' })
const eyesOn = new IntersectionObserver((list) => {
  list.forEach(({ target, isIntersecting, intersectionRatio }) => {
    const actor = cast.get(target)
    seen[isIntersecting ? 'add' : 'delete'](actor)
    if (!isIntersecting) actor.on = false
    else if (intersectionRatio > .3) actor.on = true
  })
  cancelAnimationFrame(frame)
  if (seen.size) frame = requestAnimationFrame(run)
}, { threshold: [0, .32] })
if (!still.matches) for (const box of document.querySelectorAll('[data-person]')) {
  cast.set(box, { box, img: box.querySelector('img'), name: box.dataset.person })
  sizes.observe(box)
  near.observe(box)
  eyesOn.observe(box)
}
