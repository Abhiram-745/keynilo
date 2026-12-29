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
  if (cast.get(actor.box) !== actor) return
  // The picture may be stored larger than it was drawn: the file knows the size of the drawing.
  const { img } = actor, w = file.w - 2 * PAD, h = w * img.getAttribute('height') / img.getAttribute('width')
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
  const wide = Math.min(file.w, Math.round(actor.box.clientWidth * file.w / (file.w - 2 * PAD) * Math.min(2, devicePixelRatio)))
  if (!wide || Math.abs(wide - canvas.width) < 3 && actor.play) return
  actor.play?.destroy()
  canvas.width = wide
  canvas.height = Math.round(wide * file.h / file.w)
  actor.play = lottie.loadAnimation({ renderer: 'canvas', loop: false, autoplay: false, animationData: structuredClone(file), rendererSettings: { context: pen, clearCanvas: true } })
  // The cutout scenes decode embedded artwork asynchronously. Keep the still until the first complete frame.
  const show = () => {
    draw(actor)
    if (!canvas.isConnected) actor.box.append(canvas)
    actor.box.classList.add('on')
  }
  if (actor.play.isLoaded) show()
  else actor.play.addEventListener('DOMLoaded', show)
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
    if (!actor.play?.isLoaded || !actor.on) continue
    // Keep the animation on its authored clock even on high-refresh displays.
    if (now - actor.lastDraw < 1000 / actor.file.fr - 1) continue
    // Everyone's story starts from the beginning when they come into view: what you scroll to, you see happen.
    const hidden = +getComputedStyle(actor.box).opacity < .01
    if (hidden) { actor.start = null; continue }
    actor.lastDraw = now
    actor.start ??= now
    actor.time = now - actor.start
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
    if (!isIntersecting) {
      actor.on = false
      actor.start = null
    }
    else if (intersectionRatio > .3) actor.on = true
  })
  cancelAnimationFrame(frame)
  if (seen.size) frame = requestAnimationFrame(run)
}, { threshold: [0, .32] })
function motion() {
  cancelAnimationFrame(frame)
  if (still.matches) {
    near.disconnect()
    eyesOn.disconnect()
    sizes.disconnect()
    seen.clear()
    for (const actor of cast.values()) {
      actor.play?.destroy()
      actor.canvas?.remove()
      actor.box.classList.remove('on')
    }
    cast.clear()
    return
  }
  for (const box of document.querySelectorAll('[data-person]')) {
    cast.set(box, { box, img: box.querySelector('img'), name: box.dataset.person })
    sizes.observe(box)
    near.observe(box)
    eyesOn.observe(box)
  }
}
motion()
still.addEventListener('change', motion)
