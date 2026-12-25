/* Draws the town that leads from day to night, and writes it into index.html after the comments that name each piece.
   They are inline so that the windows can light up one after another. Run: node art/roofs.mjs */
import { readFileSync, writeFileSync } from 'node:fs'

const night = '#0a1440', roof = '#1a2a74', brick = '#121e58', far = '#83bdea', off = '#1a2863', lamp = '#ffe15c'
let lit = 0
const rect = (x, y, w, h, fill, more = '') => `<rect x="${x}" y="${y}" width="${w}" height="${h}" fill="${fill}"${more}/>`
const path = (d, fill) => `<path d="${d}" fill="${fill}"/>`

/* A window: lit ones carry their turn, so that CSS can switch them on in order. inside is drawn against the light. */
function pane(x, y, w = 46, h = 62, { on = true, arch = false, inside = '', bars = true } = {}) {
  const shape = arch ? `M${x} ${y + h}V${y + w / 2}a${w / 2} ${w / 2} 0 0 1 ${w} 0V${y + h}Z` : `M${x} ${y}h${w}v${h}h${-w}Z`
  const cross = bars ? `<path d="M${x + w / 2} ${y}v${h}M${x} ${y + h * .42}h${w}" stroke="${night}" stroke-width="4"/>` : ''
  const sill = rect(x - 6, y + h, w + 12, 7, roof, ' rx="2"')
  if (!on) return path(shape, off) + cross + sill
  return path(shape, off) + `<g class="lit" style="--i:${lit++}">${path(shape, lamp)}${inside && `<g transform="translate(${x} ${y})">${inside}</g>`}</g>` + cross + sill
}
const chimney = (x, y, h = 70) => rect(x, y, 44, h, brick) + rect(x - 5, y, 54, 11, roof) + rect(x + 5, y - 17, 12, 18, roof) + rect(x + 26, y - 17, 12, 18, roof)
const aerial = (x, y) => `<path d="M${x} ${y}v-74M${x - 30} ${y - 66}h60M${x - 20} ${y - 52}h40M${x - 26} ${y - 73}v14M${x - 8} ${y - 73}v14M${x + 10} ${y - 73}v14M${x + 27} ${y - 73}v14" stroke="${night}" stroke-width="5" stroke-linecap="round" fill="none"/>`
/* Gable to the front. */
const gable = (x, w, eaves, peak, wall = night) => path(`M${x - 2} 700V${eaves}L${x + w / 2} ${peak}L${x + w + 2} ${eaves}V700Z`, wall) +
  `<path d="M${x - 16} ${eaves + 12}L${x + w / 2} ${peak - 4}L${x + w + 16} ${eaves + 12}" stroke="${roof}" stroke-width="20" stroke-linejoin="round" stroke-linecap="round" fill="none"/>`
/* Roof to the front. */
const long = (x, w, eaves, top, wall = night) => rect(x - 2, eaves, w + 4, 700 - eaves, wall) + path(`M${x - 16} ${eaves + 8}L${x + 26} ${top}H${x + w - 26}L${x + w + 16} ${eaves + 8}Z`, roof)
const dormer = (x, y) => path(`M${x - 12} ${y + 24}L${x + 35} ${y - 20}L${x + 82} ${y + 24}Z`, brick) + rect(x, y + 20, 70, 62, brick) + pane(x + 14, y + 26, 42, 44)

const cat = `<path d="M8 62c0-18 5-25 13-27l-3-14 7 5h7l7-5-2 14c6 4 8 14 7 27Z" fill="${night}"/><path d="M44 61c9-2 9-14 4-20" stroke="${night}" stroke-width="5" stroke-linecap="round" fill="none"/>`
const plant = `<path d="M17 62l-3-16h20l-3 16Z" fill="#e4603f"/><path d="M24 46C22 30 12 26 8 28c1 10 8 17 16 18ZM24 46c0-20 10-27 16-26 1 12-6 24-16 26ZM24 46c-4-14-2-24 1-29 5 7 4 20-1 29Z" fill="#14502b"/>`
const reader = `<path d="M10 80c0-22 10-31 27-31s29 9 29 31Z" fill="#e4603f"/><path d="M31 40h14v13c-4 5-10 5-14 0Z" fill="#b85a2b"/><circle cx="37" cy="30" r="15" fill="#d9743a"/><path d="M21 31c-3-17 8-23 18-22 10 0 18 8 14 21-3-7-8-10-14-10-8 0-14 3-18 11Z" fill="#2b1a12"/><path d="M12 80l5-22 13 3-5 19Z" fill="#14502b"/><circle cx="23" cy="70" r="6" fill="#d9743a"/>`
const gran = reader.replace('#e4603f', '#7cc24f').replace('#2b1a12', '#d8d3dc')
const curtains = `<path d="M0 0h16c0 26-6 44-16 52ZM46 0H30c0 26 6 44 16 52Z" fill="#ff8a6b"/>`

const grown = (what) => `<g transform="scale(1.27)">${what}</g>`

const back = [
  path('M60 700V372l58-62 58 62v328Z', far), path('M196 700V330h150v370Z', far), rect(222, 296, 26, 40, far),
  path('M560 700V300h52V214l34-104 34 104v86h52v400Z', far),   // the church
  path('M1000 700V336l74-66 74 66v364Z', far), path('M1190 700V300h140v400Z', far), rect(1290, 262, 26, 44, far),
  path('M1500 700V356l70-60 70 60v344Z', far), path('M1890 700V322h170v378Z', far), rect(1916, 290, 26, 36, far),
  path('M2150 700V350l74-64 74 64v350Z', far),
]
const front = [
  long(-40, 336, 440, 340), chimney(40, 290), dormer(150, 362), pane(20, 484, 46, 62, { on: false }), pane(110, 484, 46, 62, { inside: plant }), pane(200, 484),
  gable(296, 262, 410, 268), pane(400, 352, 50, 66, { arch: true }), pane(340, 470, 46, 62, { inside: curtains, bars: false }), pane(464, 470, 46, 62, { on: false }),
  long(558, 396, 470, 380), chimney(610, 322), chimney(860, 322), aerial(770, 382), pane(604, 512), pane(690, 512, 46, 62, { on: false }), pane(776, 512, 46, 62, { inside: cat, bars: false }), pane(862, 512),
  gable(954, 284, 420, 262), chimney(1130, 280, 90), pane(1056, 366, 76, 84, { inside: gran, bars: false }), pane(1000, 496), pane(1140, 496, 46, 62, { on: false }),
  long(1238, 346, 456, 366), aerial(1310, 368), dormer(1390, 386), pane(1284, 500, 46, 62, { on: false }), pane(1376, 500, 46, 62, { inside: curtains, bars: false }), pane(1468, 500),
  long(1584, 394, 430, 336), chimney(1880, 286), pane(1630, 474), pane(1716, 474, 46, 62, { on: false }), pane(1802, 474, 46, 62, { inside: plant }), pane(1888, 474, 46, 62, { on: false }),
  gable(1978, 244, 440, 306), pane(2072, 386, 50, 66, { arch: true }), pane(2020, 496, 46, 62, { on: false }), pane(2130, 496),
  long(2222, 250, 462, 372), chimney(2300, 320), pane(2264, 506), pane(2350, 506, 46, 62, { on: false }),
]
const roofs = `<svg class="roofs" viewBox="0 90 2400 530" aria-hidden="true">${back.join('')}${front.join('')}${rect(-10, 585, 2420, 60, night)}</svg>`

/* The house the guardian stands on. */
lit = 2
const small = (x, y, what = {}) => `<g transform="translate(${x} ${y}) scale(.74)">${pane(0, 0, 46, 62, what)}</g>`
const house = `<svg class="house" viewBox="0 0 520 480" aria-hidden="true">${rect(18, 14, 484, 466, night, ' rx="8"')}${rect(0, 0, 520, 24, roof, ' rx="8"')}` +
  small(66, 66, { on: false }) + small(154, 66, { inside: plant }) + small(242, 66) + small(330, 66, { on: false }) + small(418, 66, { inside: curtains, bars: false }) +
  small(66, 160, { inside: curtains, bars: false }) + small(154, 160, { on: false }) + `<g transform="translate(228 156) scale(.8)">${pane(0, 0, 76, 84, { inside: reader, bars: false })}</g>` + small(330, 160) + small(418, 160, { on: false }) + '</svg>'

/* The same houses further down, on both sides of the night's text. */
lit = 0
const cell = (col, row, w, h, what) => pane(30 + col * 130, 40 + row * 190, w, h, what)
const facade = (side, rows) => `<svg class="facade ${side}" viewBox="0 0 330 1560" aria-hidden="true">${rows.join('')}</svg>`
const w = 58, H = 80
const floors = facade('left', [
  cell(0, 0, w, H, { on: false }), cell(1, 0, w, H), cell(0, 1, w, H, { inside: grown(plant) }), cell(1, 1, w, H, { on: false }),
  cell(0, 2, w, H, { on: false }), pane(150, 420, 76, 84, { inside: gran, bars: false }), cell(0, 3, w, H), cell(1, 3, w, H, { on: false }),
  cell(0, 4, w, H, { on: false }), cell(1, 4, w, H, { inside: grown(cat), bars: false }), cell(0, 5, w, H, { inside: grown(curtains), bars: false }), cell(1, 5, w, H, { on: false }),
]) + facade('right', [
  cell(0, 0, w, H, { inside: grown(curtains), bars: false }), cell(1, 0, w, H, { on: false }), cell(0, 1, w, H, { on: false }), cell(1, 1, w, H),
  cell(0, 2, w, H), cell(1, 2, w, H, { inside: grown(plant) }), pane(20, 610, 76, 84, { inside: reader, bars: false }), cell(1, 3, w, H, { on: false }),
  cell(0, 4, w, H, { on: false }), cell(1, 4, w, H),
])

const curtain = `<svg viewBox="0 0 160 720" preserveAspectRatio="none">${path('M0 0H160C158 190 128 400 44 470C52 560 58 640 62 720H0Z', '#ff8a6b')}${path('M0 0H70C66 200 50 380 20 462H0Z', '#f2714f')}${path('M0 452C20 462 38 468 52 462L46 492C30 496 14 492 0 484Z', '#fff3d6')}</svg>`
const curtains2 = curtain + curtain

const flower = (x, y, r, c) => [0, 72, 144, 216, 288].map((a) => `<circle cx="${(x + r * .62 * Math.cos(a * Math.PI / 180)).toFixed(1)}" cy="${(y + r * .62 * Math.sin(a * Math.PI / 180)).toFixed(1)}" r="${(r * .52).toFixed(1)}" fill="${c}"/>`).join('') + `<circle cx="${x}" cy="${y}" r="${(r * .34).toFixed(1)}" fill="${lamp}"/>`
const leaf = (x, y, s, turn, c) => `<path transform="translate(${x} ${y}) rotate(${turn}) scale(${s})" d="M0 0C-16-10-18-34 0-52C18-34 16-10 0 0Z" fill="${c}"/>`
const leaves = Array.from({ length: 23 }, (_, k) => leaf(34 + k * 29.6, 82, .95 + .28 * Math.sin(k * 2.1), 22 * Math.sin(k * 1.7), k % 3 ? '#2f7a3c' : '#4c9f45')).join('')
const blooms = [[60, 38, 19], [128, 26, 21], [196, 44, 17], [262, 24, 20], [330, 40, 19], [402, 24, 21], [470, 42, 18], [538, 26, 20], [604, 42, 18], [656, 30, 17]].map(([x, y, r], k) => flower(x, y, r, k % 3 === 1 ? '#fff6e0' : '#ff7d5c')).join('')
const street = `<svg class="sillbox" viewBox="0 -10 720 150">${leaves}${blooms}${rect(10, 74, 700, 58, '#e4603f', ' rx="10"')}${rect(0, 66, 720, 20, '#ff8a6b', ' rx="8"')}</svg>` +
  `<svg class="door" viewBox="0 0 250 420">${path('M10 420V130a115 115 0 0 1 230 0V420Z', roof)}${path('M34 122a91 91 0 0 1 182 0Z', lamp)}<path d="M125 122V32M125 122L62 56M125 122L188 56" stroke="${roof}" stroke-width="8"/>${rect(34, 138, 182, 282, '#2f7a3c')}${rect(56, 164, 60, 92, '#26652f', ' rx="4"')}${rect(134, 164, 60, 92, '#26652f', ' rx="4"')}${rect(56, 300, 60, 92, '#26652f', ' rx="4"')}${rect(134, 300, 60, 92, '#26652f', ' rx="4"')}${rect(98, 270, 54, 13, lamp, ' rx="6"')}<circle cx="196" cy="282" r="8" fill="${lamp}"/></svg>` +
  `<svg class="lamp" viewBox="0 0 150 560"><circle cx="75" cy="92" r="75" fill="${lamp}" opacity=".16"/>${path('M48 56H102L94 128H56Z', lamp)}${path('M40 56L75 26L110 56Z', roof)}${rect(69, 128, 12, 420, roof)}${rect(50, 124, 50, 10, roof, ' rx="4"')}${rect(54, 520, 42, 40, roof, ' rx="6"')}</svg>`

const page = new URL('../index.html', import.meta.url)
let html = readFileSync(page, 'utf8')
for (const [name, svg] of Object.entries({ roofs, house, facade: floors, curtains: curtains2, street })) html = html.replace(new RegExp(`(<!-- ${name} -->).*?(</div>)?\n`), (_, mark, end = '') => `${mark}${svg}${end}\n`)
writeFileSync(page, html)
