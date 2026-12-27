// Makes the row of screens for the release notes from the real screens: node tools/store/release.js
// Needs Playwright. Record the screens first (see "Screenshots" in android/android.md).
const { chromium } = require('playwright')
const fs = require('fs')
const path = require('path')
const root = path.resolve(__dirname, '../..')
const app = path.join(root, 'android/app/src')
const data = (file, type) => `data:${type};base64,${fs.readFileSync(file).toString('base64')}`

const cards = [
  ['07 Keyboard warning', 'A calm nudge<br>before you send', '#9FE870', '#163300'],
  ['connect 1 Quick check', 'Check a message<br>from any app', '#163300', '#9FE870'],
  ['web 1 Fake website', 'A warning before<br>a fake website', '#CDEFF0', '#163300'],
  ['05 Home', 'Checked on<br>your phone', '#FFEB99', '#163300'],
]

const html = `<style>
@font-face{font-family:Display;font-weight:800;src:url(${data(path.join(app, 'main/res/font/bricolage_grotesque_extrabold.ttf'), 'font/ttf')})}
*{box-sizing:border-box;margin:0}
body{width:1600px;height:800px;display:flex;gap:20px;background:transparent}
section{flex:1;border-radius:36px;overflow:hidden;text-align:center;padding-top:44px}
h2{font:800 38px/1.06 Display;letter-spacing:-.02em}
div{width:300px;margin:34px auto 0;background:#0E1F02;border-radius:42px;padding:8px}
img{display:block;width:100%;border-radius:34px}
</style>` + cards.map(([screen, words, back, ink]) => `<section style="background:${back};color:${ink}"><h2>${words}</h2>
<div><img src="${data(path.join(app, 'test/screenshots', screen + '.png'), 'image/png')}"></div></section>`).join('')

;(async () => {
  const browser = await chromium.launch()
  const tab = await browser.newPage({ viewport: { width: 1600, height: 800 }, deviceScaleFactor: 1.5 })
  await tab.setContent(html)
  await tab.evaluate(() => document.fonts.ready)
  await tab.screenshot({ path: path.join(root, 'docs/releases/screens.png'), omitBackground: true })
  await browser.close()
})()
