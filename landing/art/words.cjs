// Draws the words of the scams as masks, 300 pixels to a unit of art/3d/scam.py: node words.cjs (needs Playwright). One letter after the other, each set down by hand, a little askew.
const { chromium } = require('playwright'), fs = require('fs'), path = require('path')
const scams = [['Your account', 'is locked. Send', 'us the 6-digit', 'code now.'], ['Gran, it’s me.', 'New number.', 'Can you send', '£300 now?'], ['Missed us?', 'Scan this code', 'to pay for', 'redelivery.'], ['Confirm your', 'password now', 'or lose your', 'account.']]
;(async () => {
  const browser = await chromium.launch(), page = await browser.newPage({ viewport: { width: 1320, height: 840 } }), font = fs.readFileSync(path.join(__dirname, '../fonts/dm_sans_bold.woff2')).toString('base64')
  for (const [n, lines] of scams.entries()) {
    await page.setContent(`<style>@font-face { font-family: d; src: url(data:font/woff2;base64,${font}) } body { margin: 0; background: #000 } canvas { display: block }</style><canvas width=1320 height=840></canvas>`)
    await page.evaluate(async ([lines, n]) => {
      await document.fonts.load('100px d'); const c = document.querySelector('canvas').getContext('2d'); c.fillStyle = c.strokeStyle = '#fff'; c.lineJoin = 'round'; c.lineWidth = 10; c.font = '100px d'; c.letterSpacing = '0px'
      const size = Math.min(152, 1040 / Math.max(...lines.map((l) => c.measureText(l).width + l.length * 1.2)) * 100), high = Math.min(178, size * 1.16); let seed = n * 7 + 3; const dice = () => (seed = seed * 16807 % 2147483647) / 2147483647 - .5; for (let i = 0; i < 9; i++) dice()
      c.font = `${size}px d`
      lines.forEach((line, i) => { for (let k = 0; k < line.length; k++) { const x = 60 + c.measureText(line.slice(0, k)).width + k * size * .012, w = c.measureText(line[k]).width; c.save(); c.translate(x + w / 2, 160 + i * high + dice() * 7); c.rotate(dice() * .055); c.strokeText(line[k], -w / 2, 0); c.fillText(line[k], -w / 2, 0); c.restore() } })
    }, [lines, n])
    await page.screenshot({ path: path.join(__dirname, `words/${n}.png`) })
  }
  await browser.close()
})()
