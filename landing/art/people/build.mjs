/* Writes the Lottie files: node art/people/build.mjs */
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { PAD } from './rig.mjs'
const out = new URL('../../people/', import.meta.url)
mkdirSync(out, { recursive: true })
const paintings = ['bus', 'clock', 'train', 'invite', 'quiet', 'show', 'mail', 'help', 'diary', 'comfort', 'celebrate', 'handbag', 'wait', 'book', 'create', 'together', 'tea']
for (const name of process.argv.slice(2).length ? process.argv.slice(2) : ['parcel', 'teen', 'gran', 'chat', 'lens', 'press', 'bench', 'nan', 'commute', 'scan', 'home', 'everyone', 'alarm', ...paintings]) {
  const { default: scene } = await import(`./${name}.mjs`)
  // The app paintings have individual margins. Centre each original drawing inside the web player’s standard bleed.
  if (paintings.includes(name)) {
    const [w, h] = JSON.parse(readFileSync(new URL(`cuts/${name}.json`, import.meta.url))).size
    Object.assign(scene, { width: w + 2 * PAD, height: h + 2 * PAD, start: [PAD, PAD] })
  }
  const text = JSON.stringify(scene.json())
  writeFileSync(new URL(`${name}.json`, out), text)
  console.log(name, `${Math.round(text.length / 1024)} KB`)
}
