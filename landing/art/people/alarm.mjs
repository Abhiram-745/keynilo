/* A wind-up clock for the deadline in the parcel message. */
import { Scene, brush, curve, fill, hump, oval } from './rig.mjs'

const scene = new Scene('A deadline', 400, 400, 6, [0, 0])
const ink = '#2e242a', shadow = '#9b2533', red = '#f84b38', sun = '#ffb531', light = '#ffe294'
const ring = t => hump(t, 1.2, 1.4, 2, 2.3) + hump(t, 2.55, 2.67, 3.1, 3.42)
const shake = t => ring(t) * Math.sin(2 * Math.PI * t * 7)
const centre = [200, 218]
scene.part('wobble', {
  joint: [200, 350], turn: t => 4 * shake(t), at: t => [0, -13 * Math.abs(shake(t))],
})
const onClock = (name, options) => scene.part(name, { parent: 'wobble', ...options })
onClock('handle', { shapes: [
  fill(ink, brush([[143, 80], [158, 46], [199, 32], [240, 46], [257, 80]], 10, [1, 1])),
] })
onClock('hammer', {
  joint: [200, 87], turn: t => 43 * shake(t),
  shapes: [fill(ink, oval(200, 74, 5, 29), oval(200, 51, 28, 10))],
})
for (const sign of [-1, 1]) {
  const x = n => 200 + sign * n
  onClock('foot ' + sign, { shapes: [
    fill(ink, curve([[x(69), 311], [x(107), 380], [x(116), 380], [x(104), 313]])),
    fill(ink, oval(x(103), 104, 9, 45, -sign * .67)),
  ] })
  onClock('bell ' + sign, {
    joint: [x(108), 92], turn: t => -9 * shake(t),
    shapes: [
      fill(ink, oval(x(148), 37, 12, 12)),
      fill(shadow, oval(x(118), 80, 73, 48, sign * .64)),
      fill(red, curve([[x(52), 51, 1], [x(88), 26], [x(145), 40], [x(174), 85], [x(163), 129, 1]])),
      fill('#ff9980', brush([[x(77), 44], [x(107), 37], [x(135), 44]], 8)),
      fill(ink, oval(x(107), 90, 72, 13, sign * .61)),
    ],
  })
  for (let j = 0; j < 2; j++) {
    const y = 26 + j * 25
    onClock('chime ' + sign + j, {
      alpha: t => 100 * ring(t), at: t => [sign * 3 * shake(t), 0],
      shapes: [fill('#fff5ca', brush([[x(166), y + 7], [x(177), y], [x(185), y - 10]], 8))],
    })
  }
}
onClock('case', { shapes: [
  fill(shadow, oval(196, 224, 154, 149)), fill(red, oval(201, 214, 150, 149)),
  fill('#ff9670', brush([[62, 208], [83, 145], [130, 100], [192, 78]], 9)),
  fill(ink, oval(204, 218, 127, 126)), fill(sun, oval(204, 214, 125, 125)),
  fill(light, oval(200, 211, 121, 120)), fill('#fff9dd', oval(...centre, 114, 113)),
] })
for (let k = 0; k < 12; k++) {
  const angle = k * Math.PI / 6
  onClock('hour ' + k, { joint: centre, turn: () => angle * 180 / Math.PI,
    shapes: [fill(ink, oval(200, 119, k % 3 ? 3.5 : 5, k % 3 ? 7 : 11))] })
}
onClock('hour hand', { joint: centre, turn: () => -33, shapes: [fill(ink, oval(200, 190, 9, 44))] })
onClock('minute hand', { joint: centre, turn: () => 49, shapes: [fill(ink, oval(200, 182, 7, 52))] })
onClock('ticking', {
  joint: centre, turn: t => {
    const tick = t * 2
    return 30 * (Math.floor(tick) + 1 - Math.exp(-16 * (tick % 1)) * Math.cos(20 * (tick % 1)))
  },
  shapes: [fill(red, oval(200, 191, 3, 66)), fill(red, oval(...centre, 14, 14)), fill(sun, oval(...centre, 6, 6))],
})
export default scene
