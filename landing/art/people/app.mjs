/* Writes the Lottie files that only the app plays: node landing/art/people/app.mjs */
import { mkdirSync, writeFileSync } from 'node:fs'
const out = new URL('../../../android/app/src/main/assets/people/', import.meta.url)
mkdirSync(out, { recursive: true })
for (const name of ['spot', 'nudge', 'choose', 'lamp']) {
  const { default: scene } = await import(`./${name}.mjs`), text = JSON.stringify(scene.json())
  writeFileSync(new URL(`${name}.json`, out), text)
  console.log(name, `${Math.round(text.length / 1024)} KB`)
}
