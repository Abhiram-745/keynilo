/* Draws the pictures of the aeroplane that the page shows until the 3D one is ready: node art/stills.mjs (needs Playwright). */
import { createServer } from 'node:http'
import { readFile, writeFile } from 'node:fs/promises'
import { createRequire } from 'node:module'
const { chromium } = createRequire(import.meta.url)('playwright')

const home = new URL('..', import.meta.url), kinds = { js: 'text/javascript', bin: 'application/octet-stream' }
const server = createServer(async ({ url }, answer) => {
  const data = url === '/' ? '<!doctype html>' : await readFile(new URL(`.${url}`, home)).catch(() => null)
  answer.writeHead(data ? 200 : 404, { 'content-type': kinds[url.split('.').pop()] || 'text/html' }).end(data)
}).listen(0)
const browser = await chromium.launch(), page = await browser.newPage()
await page.goto(`http://localhost:${server.address().port}/`)
for (const [name, pixels] of [['wide', 800], ['tall', 560], ['tour', 640]]) {
  const picture = await page.evaluate(async ([name, pixels]) => {
    const [{ build }, { skies, chart, pose }] = await Promise.all([import('/plane.js'), import('/flight.js')])
    const canvas = document.createElement('canvas'), plane = await build(canvas, fetch('/img/aeroplane.bin'))
    plane.resize(pixels)
    plane.draw(pose(chart(skies[name]), 0))
    return canvas.toDataURL('image/webp', .9)
  }, [name, pixels])
  await writeFile(new URL(`img/plane-${name}.webp`, home), Buffer.from(picture.split(',')[1], 'base64'))
}
await browser.close()
server.close()
