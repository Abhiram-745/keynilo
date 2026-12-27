/* A picture that cutout.py cut into parts, ready to move: the painted parts themselves are in the Lottie file. */
import { readFileSync } from 'node:fs'
import { Scene } from './rig.mjs'

export function cutout(name, title, seconds) {
  const file = (path) => readFileSync(new URL(`./cutouts/${name}/${path}`, import.meta.url))
  const { size, parts } = JSON.parse(file('places.json')), scene = new Scene(title, ...size, seconds, [0, 0]), pictures = []
  /* The joint is one layer and the picture another one on it, so that whatever hangs on the joint can use the picture's places. */
  const part = (key, how = {}) => { scene.part(key, how).part(`${key}, painted`, { parent: key }); pictures.push(key) }
  const drawn = scene.json.bind(scene)
  scene.json = () => {
    const json = drawn()
    for (const key of pictures) {
      const [path, x, y, w, h] = parts[key], layer = json.layers.find(({ nm }) => nm === `${key}, painted`)
      json.assets.push({ id: key, w, h, u: '', p: `data:image/webp;base64,${file(path).toString('base64')}`, e: 1 })
      Object.assign(layer, { ty: 2, refId: key })
      layer.ks.p = { a: 0, k: [x, y] }
    }
    return json
  }
  return { scene, part }
}
