// Draws the big window at the bottom of the night with its flower box, the street lamp and the front door, and writes them
// to img/. Needs Playwright: `node art/window.mjs` from landing/.
import { createRequire } from 'node:module'
import { writeFile } from 'node:fs/promises'
const { chromium } = createRequire(import.meta.url)('playwright')

let seed = 11
const rnd = (a = 0, b = 1) => a + (b - a) * (((seed = (seed * 16807) % 2147483647) - 1) / 2147483646)
const f = (n) => +n.toFixed(1)
let defs = [], ids = 0
const def = (make) => { const id = `d${ids++}`; defs.push(make(id)); return `url(#${id})` }
const stops = (list) => list.map(([at, colour, alpha = 1]) => `<stop offset="${at}" stop-color="${colour}" stop-opacity="${alpha}"/>`).join('')
/* Colours along a line, in the picture's own pixels, and colours around a point. */
const along = (x1, y1, x2, y2, ...list) => def((id) => `<linearGradient id="${id}" gradientUnits="userSpaceOnUse" x1="${f(x1)}" y1="${f(y1)}" x2="${f(x2)}" y2="${f(y2)}">${stops(list)}</linearGradient>`)
const around = (x, y, r, ...list) => def((id) => `<radialGradient id="${id}" gradientUnits="userSpaceOnUse" cx="${x}" cy="${y}" r="${r}">${stops(list)}</radialGradient>`)
const soft = (by) => def((id) => `<filter id="${id}" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="${by}"/></filter>`)
const clip = (d) => def((id) => `<clipPath id="${id}"><path d="${d}"/></clipPath>`)
const path = (d, fill, more = '') => `<path d="${d}" fill="${fill}" ${more}/>`
const line = (d, colour, width, more = '') => `<path d="${d}" fill="none" stroke="${colour}" stroke-width="${width}" stroke-linecap="round" stroke-linejoin="round" ${more}/>`
const rect = (x, y, w, h, fill, r = 0, more = '') => `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${fill}" ${more}/>`
const oval = (x, y, rx, ry, fill, more = '') => `<ellipse cx="${f(x)}" cy="${f(y)}" rx="${f(rx)}" ry="${f(ry)}" fill="${fill}" ${more}/>`
const at = (x, y, turn, size, what) => `<g transform="translate(${f(x)} ${f(y)}) rotate(${f(turn)}) scale(${size})">${what}</g>`
const arch = (l, t, r, b) => `M${l} ${b}V${t + (r - l) / 2}A${(r - l) / 2} ${(r - l) / 2} 0 0 1 ${r} ${t + (r - l) / 2}V${b}Z`

/* The window: a painted frame around a warm room, and curtains held to both sides. */
function pane() {
  const w = 620, h = 1040, cloth = []
  /* Every fold runs from the rail over the tieback to the floor. It is laid out in thin strips, each in the shade of its place. */
  const rail = [-6, 34, 62, 92, 120, 146, 172], tie = [-6, 6, 14, 22, 30, 38, 47], foot = [-6, 16, 30, 44, 57, 70, 84]
  const shades = ['#d14c34', '#e05c41', '#ee6f51', '#fb8465', '#ff9777', '#ff9b7c', '#fb8767', '#ee7050', '#dd593f']
  const mix = (list, i) => { const k = Math.min(5, Math.floor(i)); return f(list[k] + (list[k + 1] - list[k]) * (i - k)) }
  const edge = (i) => { const r = mix(rail, i), t = mix(tie, i), g = mix(foot, i); return { r, t, g, c: `C${r + 2} 180 ${f(r * .8 + 4)} 380 ${t} 478`, d: `C${t + 4} 560 ${g} 640 ${g} 1060` } }
  const back = (i) => { const { r, t, g } = edge(i); return `C${g} 640 ${t + 4} 560 ${t} 478C${f(r * .8 + 4)} 380 ${r + 2} 180 ${r} -10` }
  for (let i = 0; i < 6; i++) shades.forEach((shade, k) => {
    const a = edge(i + k / 9), next = Math.min(6, i + (k + 1.5) / 9)
    cloth.push(path(`M${a.r} -10${a.c}${a.d}H${edge(next).g}${back(next)}Z`, shade))
  })
  const all = `M-6 -10${edge(0).c}${edge(0).d}H${foot[6]}${back(6)}Z`, inside = clip(all)
  const side = `<g transform="translate(16 0)">` +
    path(all, '#b8641a', `opacity=".5" transform="translate(16 8)" filter="${soft(11)}"`) + cloth.join('') +
    `<g clip-path="${inside}">` +
    path(`M-10 400Q30 470 70 440V478H-10Z`, along(0, 410, 0, 480, [0, '#8f2a1c', 0], [1, '#8f2a1c', .55])) + path('M-10 500H70V580Q30 520 -10 570Z', along(0, 500, 0, 575, [0, '#8f2a1c', .55], [1, '#8f2a1c', 0])) +
    path('M-10 0H190V300H-10Z', along(0, 0, 0, 300, [0, '#7d2430', .5], [1, '#7d2430', 0])) + '</g>' +
    line(`M${rail[6] - 3} -10${edge(6).c.replace(/^C(\S+)/, (_, x) => `C${x - 3}`)}`, '#fff0cf', 4.5) + line(`M${tie[6] - 2} 492C${tie[6] + 3} 560 ${foot[6] - 3} 640 ${foot[6] - 3} 1060`, '#fff0cf', 4.5) +
    /* the tieback, with its tassel */
    path('M-6 462C14 476 34 478 53 468C57 476 57 486 54 494C34 505 12 503 -6 490Z', along(0, 462, 0, 502, [0, '#fff6df'], [.55, '#ffe3a1'], [1, '#e6b354'])) + line('M-6 471C14 484 34 486 55 477M-6 481C14 494 34 495 55 486', '#d99f3e', 1.8, 'opacity=".8"') +
    oval(53, 481, 7.5, 9, along(46, 472, 60, 490, [0, '#ffe9a8'], [1, '#e0a23a'])) + path('M48 489H59L64 534C58 539 50 539 45 535Z', along(45, 0, 64, 0, [0, '#e9ae45'], [.45, '#ffdf87'], [1, '#d08f2c'])) + line('M51 497L50 533M55 497L56 535M58 498L61 532', '#b97a22', 1.4, 'opacity=".7"') + rect(47, 487, 13, 6, '#c98a2b', 3) + '</g>'
  const hole = arch(24, 24, 596, 1060), stripes = Array.from({ length: 13 }, (_, k) => rect(24 + k * 46, 0, 23, 1060, '#fff3b0', 0, 'opacity=".22"')).join('')
  return [w, h, path(arch(0, 0, 620, 1060), along(0, 0, 620, 0, [0, '#2a3e98'], [.5, '#223383'], [1, '#17256a'])) + line(`M3 1060V310A307 307 0 0 1 617 310V1060`, '#4359bd', 3, 'opacity=".75"') +
    path(arch(14, 14, 606, 1060), along(0, 0, 0, 700, [0, '#fff9e8'], [1, '#f3dcae'])) + path(hole, along(0, 24, 0, 900, [0, '#ffd34d'], [.5, '#ffe36a'], [1, '#ffc244'])) +
    `<g clip-path="${clip(hole)}">${stripes}${rect(0, 0, 620, 1060, around(310, 470, 420, [0, '#fffbd0', .85], [.55, '#fff0a0', .25], [1, '#ffb52e', 0]))}` +
    path('M24 24H596V330H24Z', along(0, 20, 0, 330, [0, '#d9791f', .5], [1, '#d9791f', 0])) + side + `<g transform="translate(620 0) scale(-1 1)">${side}</g>` +
    line(`M24 1060V310A286 286 0 0 1 596 310V1060`, '#8a4a18', 12, `opacity=".45" filter="${soft(6)}"`) + '</g>' +
    /* the stone at the top */
    path('M284 -2H336L330 40H290Z', along(284, 0, 336, 0, [0, '#4359bd'], [.5, '#33479f'], [1, '#1d2d78']))]
}

/* Leaves and flowers, drawn around their own middle. */
const leaf = (light, dark) => path('M0 0C-15-9-19-34 0-56C19-34 15-9 0 0Z', along(-14, 0, 14, 0, [0, light], [.5, light], [.52, dark], [1, dark])) + line('M0-3V-46', dark, 1.6, 'opacity=".8"')
const round = (colour, shade, heart) => [0, 72, 144, 216, 288].map((a) => `<g transform="rotate(${a})">${path('M0 2C-13-3-16-21-6-26C-3-28-1-26 0-24C1-26 3-28 6-26C16-21 13-3 0 2Z', around(0, 0, 28, [0, shade], [.42, colour], [1, colour]))}${line('M0-6V-15M-4-7L-7-14M4-7L7-14', shade, 1.3, 'opacity=".75"')}</g>`).join('') +
  oval(0, 0, 6.6, 6.6, around(-2, -2, 9, [0, '#ffe98e'], [1, heart])) + [0, 60, 120, 180, 240, 300].map((a) => oval(4.4 * Math.cos(a / 57.3), 4.4 * Math.sin(a / 57.3), 1.1, 1.1, '#b86a12')).join('')
const daisy = Array.from({ length: 13 }, (_, k) => `<g transform="rotate(${f(k * 27.7)})">${path('M0 0C-6-8-6-23 0-26C6-23 6-8 0 0Z', along(0, 0, 0, -26, [0, '#e9d5b8'], [.45, '#fffaf0'], [1, '#ffffff']))}</g>`).join('') + oval(0, 0, 7.6, 7.2, around(-2, -2, 10, [0, '#ffe06a'], [1, '#eea41f']))
const bell = path('M-13-34C-16-18-12-2 0 0C12-2 16-18 13-34L6-27L0-38L-6-27Z', along(-13, 0, 14, 0, [0, '#ffb0c4'], [.5, '#ff8fae'], [1, '#e8638a'])) + line('M0-36C-4-24-4-12 0-3', '#d9527b', 1.6, 'opacity=".6"')
const spray = Array.from({ length: 9 }, (_, k) => oval((k % 2 ? 4.6 : -4.6) * (1 - k / 14), -k * 6.4, 5.2 - k * .25, 4.6 - k * .2, k % 3 ? '#a78bf0' : '#c3adff')).join('')
const coral = round('#ff8264', '#e2513a', '#f0a526'), pink = round('#ffb3c6', '#ee7597', '#f0a526'), sunny = round('#ffd95a', '#f2a52a', '#d9822a')
const ivy = (n, sway) => { let out = '', x = 0, y = 0, d = 'M0 0'; for (let k = 0; k < n; k++) { x += sway * Math.sin(k * .9 + 1) * 3; y += 9.5; d += `L${f(x)} ${y}`; out += at(x, y, (k % 2 ? 118 : -118) + rnd(-18, 18), f(.3 - k * .008), leaf(k % 3 ? '#4fae56' : '#7ccb62', k % 3 ? '#2f8044' : '#46a052')) } return line(d, '#2f7a3c', 2.2) + out }

/* The flower box, wider than the window. */
function box() {
  const w = 760, h = 300, parts = [], floor = 186
  parts.push(rect(40, 262, 680, 16, '#040a26', 8, `opacity=".7" filter="${soft(8)}"`))
  for (const [count, low, high, pairs] of [[46, 1.15, 1.75, [['#1f6a3a', '#175330']]], [44, .95, 1.4, [['#358a49', '#246b3a'], ['#2b7a45', '#1e5f37']]], [36, .7, 1.1, [['#5cb457', '#3c924a'], ['#80c95c', '#55a650']]]])
    for (let k = 0; k < count; k++) { const x = 40 + (k + rnd(-.3, .3)) * 680 / (count - 1); parts.push(at(x, floor, (x - 380) / 24 + rnd(-24, 24), f(rnd(low, high) * (Math.abs(x - 380) > 215 ? 1 : .72)), leaf(...pairs[k % pairs.length]))) }
  const stem = (x, y, what, turn, size) => line(`M${x + rnd(-8, 8)} ${floor}Q${x + rnd(-6, 6)} ${(y + floor) / 2} ${x} ${y}`, '#2f8044', 3.4) + at(x, y, turn, size, what)
  for (const [x, y, what, turn, size] of [
    /* tall ones only at the sides, where nobody stands behind them */
    [66, 92, spray, -12, 1.05], [128, 70, spray, -5, 1.1], [632, 72, spray, 5, 1.1], [698, 98, spray, 12, .95],
    [96, 92, bell, -10, 1.05], [166, 96, bell, 4, .95], [596, 98, bell, -5, .95], [666, 90, bell, 10, 1.05],
    [60, 142, daisy, 8, .98], [112, 118, coral, -8, 1.06], [180, 134, daisy, 14, 1.12], [240, 138, sunny, 0, .84], [300, 144, coral, 20, 1.02], [362, 150, daisy, 4, .95], [420, 146, pink, 10, .98], [480, 144, coral, -14, 1.1], [540, 134, daisy, 24, 1.1], [592, 128, sunny, 12, .86], [644, 126, pink, -8, .96], [702, 136, coral, 10, 1],
    [90, 160, pink, 30, .72], [214, 162, coral, 40, .74], [334, 166, sunny, 0, .62], [452, 166, daisy, 0, .74], [566, 164, coral, 10, .74], [676, 164, daisy, 0, .74],
  ]) parts.push(stem(x, y, what, turn, size))
  for (let k = 0; k < 30; k++) parts.push(at(44 + k * 23.2, floor + 6, rnd(-34, 34), f(rnd(.45, .7)), leaf(...(k % 2 ? ['#6fc05a', '#479c4d'] : ['#3d944c', '#2a753d']))))
  parts.push(rect(40, 196, 680, 72, along(0, 196, 0, 268, [0, '#d9502f'], [.35, '#e8653f'], [1, '#b93d25']), 9))
  for (let k = 0; k < 7; k++) parts.push(rect(62 + k * 92.6, 212, 80, 42, along(0, 212, 0, 254, [0, '#c54529'], [.2, '#dd5836'], [1, '#e46642']), 7), line(`M${68 + k * 92.6} 253H${136 + k * 92.6}`, '#ff9a76', 2, 'opacity=".7"'))
  parts.push(rect(40, 194, 680, 14, along(0, 194, 0, 208, [0, '#7d2414', .6], [1, '#7d2414', 0])), rect(28, 178, 704, 20, along(0, 178, 0, 198, [0, '#ffab8c'], [.4, '#ff8a68'], [1, '#e8623f']), 8), line('M38 181.500H722', '#ffd2bd', 2, 'opacity=".85"'))
  for (const [x, n, s] of [[58, 7, 1.2], [128, 4, -1], [262, 5, 1], [398, 3, -1], [512, 6, -1.2], [634, 4, 1], [704, 8, -1.2]]) parts.push(at(x, 176, 0, 1, ivy(n, s)))
  return [w, h, parts.join('')]
}

/* The street lamp and the light it throws. */
function lamp() {
  const glow = around(150, 150, 150, [0, '#ffe89a', .75], [.28, '#ffd862', .36], [.62, '#ffca4a', .12], [1, '#ffca4a', 0])
  const iron = along(141, 0, 160, 0, [0, '#4a61c6'], [.35, '#2e439c'], [1, '#17256a'])
  return [300, 700, path('M112 196H188L292 690H8Z', along(0, 190, 0, 690, [0, '#ffd862', .26], [1, '#ffd862', 0]), `filter="${soft(9)}"`) + oval(150, 150, 150, 150, glow) +
    rect(144, 206, 12, 450, iron, 3) + [[136, 214, 28, 9], [139, 300, 22, 7], [139, 560, 22, 7], [134, 640, 32, 10], [126, 650, 48, 12], [118, 660, 64, 16]].map(([x, y, w, h]) => rect(x, y, w, h, iron, 4)).join('') +
    line('M150 262C126 262 124 238 138 234M150 262C174 262 176 238 162 234', '#2e439c', 5) +
    path('M116 106H184L172 204H128Z', along(0, 106, 0, 204, [0, '#fff6c4'], [.5, '#ffe672'], [1, '#ffc23c'])) + oval(150, 160, 15, 26, around(150, 162, 28, [0, '#ffffff'], [.6, '#fff8cf', .8], [1, '#fff3a0', 0])) +
    line('M116 106L128 204M184 106L172 204M139 106L143 204M161 106L157 204M121 146H179', '#22347f', 4) + rect(122, 202, 56, 11, iron, 4) + rect(108, 98, 84, 12, iron, 5) +
    path('M110 98C118 78 134 66 150 62C166 66 182 78 190 98Z', along(110, 0, 190, 0, [0, '#3f55b5'], [.4, '#2c4099'], [1, '#16246a'])) + line('M122 90C129 80 138 74 147 71', '#6d82da', 3, 'opacity=".8"') + rect(145, 46, 10, 18, iron, 4) + oval(150, 44, 8, 8, '#3f55b5')]
}

/* The front door with its step, a lantern and two pots. */
function door() {
  const wood = (x, y, w, h) => rect(x, y, w, h, along(x, y, x + w, y + h, [0, '#1d5730'], [1, '#347f46']), 5) + rect(x + 7, y + 7, w - 14, h - 14, along(x, y, x + w, y + h, [0, '#3f9152'], [1, '#2a703c']), 3) + line(`M${x + 9} ${y + h - 8}H${x + w - 9}`, '#6dbb74', 2, 'opacity=".65"')
  const brass = along(0, 262, 0, 290, [0, '#fff0a8'], [.5, '#ffd34f'], [1, '#c98a2b'])
  const pot = (x, what) => what + path(`M${x - 25} 432H${x + 25}L${x + 18} 482H${x - 18}Z`, along(x - 25, 0, x + 25, 0, [0, '#ff9d7b'], [.45, '#ec6c49'], [1, '#b5402a'])) + rect(x - 29, 422, 58, 14, along(0, 422, 0, 436, [0, '#ffb093'], [1, '#dd5a39']), 5)
  const bush = (x) => Array.from({ length: 30 }, (_, k) => at(x + rnd(-13, 13), 424, rnd(-62, 62), f(rnd(.9, 1.55)), leaf(...[['#1f6a3a', '#175330'], ['#358a49', '#246b3a'], ['#64b957', '#41984b']][Math.floor(k / 10)]))).join('')
  const stones = [[-1, 0], [-1, 1], [-1, 2], [-1, 3], [-1, 4]].map(([, k]) => [26, 298].map((x) => rect(x, 176 + k * 60, 36, 54, along(x, 0, x + 36, 0, [0, '#30449f'], [1, '#1d2d78']), 4)).join('')).join('')
  const wedges = Array.from({ length: 9 }, (_, k) => { const a = Math.PI + (k + .06) * Math.PI / 9, b = Math.PI + (k + .94) * Math.PI / 9, p = (r, t) => `${f(180 + r * Math.cos(t))} ${f(166 + r * Math.sin(t))}`; return path(`M${p(154, a)}A154 154 0 0 1 ${p(154, b)}L${p(120, b)}A120 120 0 0 0 ${p(120, a)}Z`, k % 2 ? '#30449f' : '#283b92') }).join('')
  const hood = 'M66 158A114 114 0 0 1 294 158Z'
  return [420, 500, `<g transform="translate(30 0)">` + oval(180, 486, 178, 13, '#ffd257', `opacity=".3" filter="${soft(7)}"`) + stones + wedges + path(arch(60, 46, 300, 470), along(0, 40, 0, 470, [0, '#fff8e4'], [1, '#efd7a6'])) +
    path(hood, along(0, 46, 0, 160, [0, '#ffd24c'], [1, '#ffeb8c'])) + path(hood, around(180, 158, 116, [0, '#ffffff', .8], [1, '#ffe27a', 0])) + line('M180 158V48M180 158L103 77M180 158L257 77M180 158L72 124M180 158L288 124', '#f6e3b8', 6) + path('M140 158A40 40 0 0 1 220 158Z', '#f6e3b8') + path('M150 158A30 30 0 0 1 210 158Z', '#ffcf4e') +
    rect(60, 156, 240, 14, along(0, 156, 0, 170, [0, '#fffaf0'], [1, '#d9bd86'])) + rect(74, 170, 212, 300, along(74, 0, 286, 0, [0, '#3c9150'], [.5, '#33824a'], [1, '#246638'])) + rect(74, 170, 212, 16, along(0, 170, 0, 186, [0, '#0c3018', .6], [1, '#0c3018', 0])) +
    wood(94, 192, 78, 102) + wood(188, 192, 78, 102) + wood(94, 336, 78, 116) + wood(188, 336, 78, 116) +
    rect(142, 306, 76, 17, brass, 6) + line('M150 316H210', '#a86f1c', 2.4) + oval(272, 322, 8.5, 8.5, around(269, 319, 11, [0, '#fff6c4'], [1, '#d99a2e'])) + oval(272, 326, 9, 5, '#123f20', 'opacity=".25"') +
    rect(48, 468, 264, 15, along(0, 468, 0, 483, [0, '#6076d6'], [.3, '#3f55b5'], [1, '#2a3d92']), 4) + rect(30, 482, 300, 18, along(0, 482, 0, 500, [0, '#5066c8'], [.3, '#33479f'], [1, '#22347f']), 4) + rect(116, 461, 128, 9, along(0, 461, 0, 470, [0, '#e0a04c'], [1, '#a8682a']), 4) +
    pot(42, bush(42)) + pot(318, bush(318)) + '</g>']
}

/* The flowers above are drawn once and share their colours. */
const shared = defs, from = ids
const browser = await chromium.launch()
const page = await browser.newPage()
for (const [name, make, size] of [['window', pane, 1.5], ['window-box', box, 1.8], ['street-lamp', lamp, 1.4], ['front-door', door, 1.6]]) {
  defs = name === 'window-box' ? [...shared] : []; ids = from; seed = 11
  const [w, h, what] = make()
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${w * size}" height="${h * size}" viewBox="0 0 ${w} ${h}"><defs>${defs.join('')}</defs>${what}</svg>`
  const url = await page.evaluate(async ([svg, w, h]) => {
    const img = new Image()
    img.src = URL.createObjectURL(new Blob([svg], { type: 'image/svg+xml' }))
    await img.decode()
    const canvas = Object.assign(document.createElement('canvas'), { width: w, height: h }), pen = canvas.getContext('2d')
    pen.drawImage(img, 0, 0)
    /* The same fine grain as on the people. */
    const all = pen.getImageData(0, 0, w, h), p = all.data
    let n = 7
    for (let i = 0; i < p.length; i += 4) { n = n * 16807 % 2147483647; const by = (n / 2147483647 - .5) * 25; p[i] += by; p[i + 1] += by; p[i + 2] += by }
    pen.putImageData(all, 0, 0)
    return canvas.toDataURL('image/webp', .76)
  }, [svg, w * size, h * size])
  const file = Buffer.from(url.split(',')[1], 'base64')
  await writeFile(new URL(`../img/${name}.webp`, import.meta.url), file)
  console.log(name, Math.round(file.length / 1024) + ' KB')
}
await browser.close()
