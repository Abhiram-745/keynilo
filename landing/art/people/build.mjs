/* Writes the Lottie files: node art/people/build.mjs */
import { mkdirSync, writeFileSync } from 'node:fs'
import { mood } from './act.mjs'
mood.calm = true
const out = new URL('../../people/', import.meta.url)
mkdirSync(out, { recursive: true })
for (const name of ['parcel', 'teen', 'gran', 'chat', 'lens', 'press', 'bench', 'nan', 'commute', 'scan', 'home', 'everyone']) {
  const { default: scene } = await import(`./${name}.mjs`), text = JSON.stringify(scene.json())
  writeFileSync(new URL(`${name}.json`, out), text)
  console.log(name, `${Math.round(text.length / 1024)} KB`)
}
