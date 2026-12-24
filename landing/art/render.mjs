// Writes the drawings in scenery.html to img/. Needs Playwright: `node art/render.mjs [name…]` from landing/.
import { createRequire } from 'node:module'
import { writeFile } from 'node:fs/promises'
const { chromium } = createRequire(import.meta.url)('playwright')

const browser = await chromium.launch()
const page = await browser.newPage()
await page.goto(new URL('scenery.html', import.meta.url).href)
const wanted = process.argv.slice(2)
for (const name of wanted.length ? wanted : await page.evaluate(() => names)) {
  const url = await page.evaluate((n) => draw(n), name)
  const file = Buffer.from(url.split(',')[1], 'base64')
  await writeFile(new URL(`../img/${name}.webp`, import.meta.url), file)
  console.log(name, Math.round(file.length / 1024) + ' KB')
}
await browser.close()
