/* Writes the Lottie files that the app plays: node landing/art/people/app.mjs */
import { mkdirSync, writeFileSync } from 'node:fs'
import { PAD } from './rig.mjs'
const out = new URL('../../../android/app/src/main/assets/people/', import.meta.url)
mkdirSync(out, { recursive: true })
for (const name of ['teen', 'gran', 'spot', 'nudge', 'choose', 'lamp', 'celebrate', 'people', 'help', 'signin', 'mail', 'create', 'invite', 'together', 'join', 'alerts', 'handbag', 'comfort', 'show', 'wait', 'letter', 'tea', 'diary', 'bus', 'book', 'clock', 'train', 'books', 'quiet', 'garden']) {
  const { default: scene } = await import(`./${name === 'help' ? 'heart' : name}.mjs`) // help.mjs is the website's
  // Two of them are on the website as well, with more room around them than the app needs.
  if (name === 'teen' || name === 'gran') Object.assign(scene, { width: scene.width - 2 * PAD + 24, height: scene.height - 2 * PAD + 16, start: [12, 16] })
  const text = JSON.stringify(scene.json())
  writeFileSync(new URL(`${name}.json`, out), text)
  console.log(name, `${Math.round(text.length / 1024)} KB`)
}
