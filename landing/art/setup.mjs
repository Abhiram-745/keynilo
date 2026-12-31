/* Rebuild the setup chapter after recording ScreenshotTest. Run node landing/art/setup.mjs with Playwright and ffmpeg. */
import { createRequire } from 'node:module'
import { readFile, writeFile } from 'node:fs/promises'
import { fileURLToPath } from 'node:url'
import { spawn } from 'node:child_process'
import { once } from 'node:events'
const { chromium } = createRequire(import.meta.url)('playwright')
const screens = new URL('../../android/app/src/test/screenshots/', import.meta.url)
const video = new URL('../video/', import.meta.url)
const shots = ['04 Start', '04 Keyboard consent', '04 Turn on', '04 Messages', '04 Message consent', '04a Turned on']
const images = await Promise.all(shots.map(async s => (await readFile(new URL(s + '.png', screens))).toString('base64')))
const browser = await chromium.launch()
try {
  const page = await browser.newPage()
  await page.evaluate(async images => {
    const canvas = document.createElement('canvas')
    const w = canvas.width = 720, h = canvas.height = 1558, ctx = canvas.getContext('2d')
    ctx.imageSmoothingQuality = 'high'
    const pictures = await Promise.all(images.map(async data => {
      const img = new Image()
      img.src = 'data:image/png;base64,' + data
      await img.decode()
      return img
    }))
    window.frame = (i, f, left, poster) => {
      const sheet = i === 1 || i === 4
      const progress = 1 - Math.pow(1 - Math.min(1, f / 9), 3)
      if (i && progress < 1) ctx.drawImage(pictures[i - 1], 0, 0, w, h)
      ctx.save()
      ctx.globalAlpha = i ? progress : 1
      ctx.drawImage(pictures[i], 0, sheet ? h * (1 - progress) : 0, w, h)
      ctx.restore()
      if (left < 11 && i < pictures.length - 1) {
        const t = 1 - left / 11
        ctx.beginPath()
        ctx.arc(w / 2, sheet ? 1307 : 1322, 12 + t * 34, 0, 2 * Math.PI)
        ctx.fillStyle = 'rgba(22,51,0,' + (1 - t) * .32 + ')'
        ctx.fill()
      }
      return canvas.toDataURL(poster ? 'image/webp' : 'image/png', .94).split(',')[1]
    }
  }, images)
  const poster = await page.evaluate(() => window.frame(0, 0, 50, true))
  await writeFile(new URL('2-setup.webp', video), Buffer.from(poster, 'base64'))
  const encoder = spawn('ffmpeg', ['-y', '-loglevel', 'error', '-f', 'image2pipe', '-framerate', '30', '-i', '-',
    '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '17', '-movflags', '+faststart', fileURLToPath(new URL('2-setup.mp4', video))],
    { stdio: ['pipe', 'inherit', 'inherit'] })
  const done = once(encoder, 'close')
  for (const [i, length] of [54, 106, 54, 54, 96, 60].entries()) {
    let picture
    for (let f = 0; f < length; f++) {
      if (f <= 9 || length - f < 11) {
        const data = await page.evaluate(args => window.frame(...args), [i, f, length - f])
        picture = Buffer.from(data, 'base64')
      }
      if (!encoder.stdin.write(picture)) await once(encoder.stdin, 'drain')
    }
  }
  encoder.stdin.end()
  if ((await done)[0] !== 0) throw Error('Could not render the setup clip')
} finally {
  await browser.close()
}
