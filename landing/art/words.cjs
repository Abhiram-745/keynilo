// Aligned masks for the cream lettering on the hook. Run from landing with Node and Playwright.
const { chromium } = require('playwright')
const path = require('node:path')
const fs = require('node:fs')
const scams = [
  ['Locked out?', 'Send your', '6-digit code.'],
  ['Gran, it’s me.', 'Can you send', '£300 now?'],
  ['Missed us?', 'Pay £1.99 for', 'redelivery.'],
  ['Confirm your', 'password or', 'lose access.'],
]

async function draw() {
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM })
  const page = await browser.newPage()
  const font = fs.readFileSync(path.join(__dirname, '../fonts/dm_sans_bold.woff2')).toString('base64')
  await page.setContent(`<style>@font-face { font-family: d; src: url(data:font/woff2;base64,${font}) }</style><canvas width="1320" height="840"></canvas>`)
  await page.evaluate(async () => { await document.fonts.load('100px d') })
  for (const [n, lines] of scams.entries()) {
    const png = await page.evaluate(lines => {
      const c = document.querySelector('canvas').getContext('2d')
      c.fillStyle = 'black'
      c.fillRect(0, 0, 1320, 840)
      c.fillStyle = 'white'
      c.textAlign = 'center'
      c.font = '100px d'
      const size = Math.min(178, 108000 / Math.max(...lines.map(line => c.measureText(line).width)))
      c.font = `${size}px d`
      lines.forEach((line, i) => c.fillText(line, 660, 470 + (i - 1) * 198))
      return c.canvas.toDataURL().split(',')[1]
    }, lines)
    fs.writeFileSync(path.join(__dirname, 'words', n + '.png'), Buffer.from(png, 'base64'))
  }
  await browser.close()
}
draw()
