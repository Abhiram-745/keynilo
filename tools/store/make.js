// Makes the Google Play images from the real screens: node tools/store/make.js
// Needs Playwright. Record the screens first (see "Screenshots" in android/android.md).
const { chromium } = require('playwright')
const fs = require('fs')
const path = require('path')
const root = path.resolve(__dirname, '../..')
const app = path.join(root, 'android/app/src')
const out = path.join(root, 'docs/store')
const data = (file, type) => `data:${type};base64,${fs.readFileSync(file).toString('base64')}`
const font = (name, file, weight) => `@font-face{font-family:${name};font-weight:${weight};src:url(${data(path.join(app, 'main/res/font', file), 'font/ttf')})}`
const fonts = font('Display', 'bricolage_grotesque_extrabold.ttf', 800) + font('Body', 'dm_sans_medium.ttf', 500)

// The mascot comes from the launcher icon, so there is only one drawing of it.
const icon = fs.readFileSync(path.join(app, 'main/res/drawable/ic_launcher_foreground.xml'), 'utf8')
const mascot = [...icon.matchAll(/<path ([^>]*)\/>/g)].map(([, p]) => {
  const at = (name, otherwise) => (p.match(new RegExp(`android:${name}="([^"]*)"`)) || [, otherwise])[1]
  return `<path d="${at('pathData')}" fill="${at('fillColor', 'none')}" stroke="${at('strokeColor', 'none')}" stroke-width="${at('strokeWidth', 0)}" stroke-linecap="round" stroke-linejoin="round"/>`
}).join('')
const shield = (height, style = '') => `<svg viewBox="7 5 106 121.8" height="${height}" style="display:block;${style}">${mascot}</svg>`

const page = (w, h, css, body) => `<style>${fonts}*{box-sizing:border-box;margin:0}body{width:${w}px;height:${h}px;overflow:hidden;font-family:Body;color:#163300;${css}}
h1{font-family:Display;font-weight:800;letter-spacing:-.025em;line-height:1.02}</style>${body}`

const phones = [
  ['1-warning', '07 Keyboard warning', 'A calm nudge<br>before you send', '#9FE870', '#163300'],
  ['2-why', '06 Alert detail', 'See why,<br>in plain words', '#163300', '#9FE870'],
  ['3-home', '05 Home', 'Checked on<br>your phone', '#F1F4EC', '#163300'],
  ['4-people', '08 Trusted people', 'Ask someone<br>you trust', '#9FE870', '#163300'],
  ['5-help', '09 Get help', 'Real help,<br>one tap away', '#163300', '#9FE870'],
  ['6-larger', '07 Keyboard warning, larger text', 'Larger text<br>when you want it', '#F1F4EC', '#163300'],
]

;(async () => {
  const browser = await chromium.launch()
  const shoot = async (name, w, h, html) => {
    const tab = await browser.newPage({ viewport: { width: w, height: h } })
    await tab.setContent(html)
    await tab.evaluate(() => document.fonts.ready)
    await tab.screenshot({ path: path.join(out, name + '.png') })
    await tab.close()
  }
  // Play rounds the corners of the icon itself.
  await shoot('icon-512', 512, 512, page(512, 512, 'background:#163300;display:grid;place-items:center', shield(344)))
  await shoot('feature-1024x500', 1024, 500, page(1024, 500, 'background:#163300;display:flex;align-items:center;justify-content:space-between;padding:0 112px 0 72px',
    `<div><h1 style="font-size:92px;color:#9FE870">Chat safely.<br>Stay you.</h1><p style="font-size:30px;color:#fff;margin-top:26px">Checked on your phone, not online.</p></div>${shield(300)}`))
  for (const [name, screen, words, back, ink] of phones) {
    const image = data(path.join(app, 'test/screenshots', screen + '.png'), 'image/png')
    await shoot('phone-' + name, 1080, 1920, page(1080, 1920, `background:${back};text-align:center`,
      `<h1 style="font-size:112px;color:${ink};padding-top:104px">${words}</h1>
       <div style="width:820px;height:1600px;margin:76px auto 0;background:#0E1F02;border-radius:92px;padding:20px 20px 0"><img src="${image}" style="display:block;width:780px;border-radius:72px"></div>`))
  }
  await browser.close()
})()
