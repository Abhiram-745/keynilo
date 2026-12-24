// Writes the drawings in scenery.html to img/. Needs Playwright: `node art/render.mjs [name…]` from landing/.
// `node art/render.mjs app` writes the guardian's parts for the Android app instead.
import { createRequire } from 'node:module'
import { writeFile } from 'node:fs/promises'
const { chromium } = createRequire(import.meta.url)('playwright')

const browser = await chromium.launch()
const page = await browser.newPage()
await page.goto(new URL('scenery.html', import.meta.url).href)
const wanted = process.argv.slice(2)
// The same boxes as in the app's Mascot.kt.
const boxes = { body: [48, 71, 224, 234], leaf: [116, 8, 90, 76], legs: [97, 256, 126, 76], arm: [242, 176, 62, 86] }
const save = async (url, file) => writeFile(new URL(file, import.meta.url), Buffer.from(url.split(',')[1], 'base64'))
if (wanted[0] === 'app') {
  for (const [part, box] of Object.entries(boxes)) {
    const url = await page.evaluate(([n, b]) => cut(n, b), [`guardian-${part}`, box])
    await save(url, `../../android/app/src/main/res/drawable-nodpi/art_guardian_${part}.webp`)
  }
} else for (const name of wanted.length ? wanted : await page.evaluate(() => names)) {
  const url = await page.evaluate((n) => draw(n), name)
  await save(url, `../img/${name}.webp`)
  console.log(name)
}
await browser.close()
