// Offline camera pass over the individual clay exposures from 3d/airlock.py.
const { createCanvas, loadImage } = require('@napi-rs/canvas')
const { spawn } = require('node:child_process')
const { once } = require('node:events')
const { writeFileSync } = require('node:fs')
const { join } = require('node:path')

const [, , frames, requested] = process.argv
const art = join(__dirname, '../img')
const clay = name => loadImage(join(art, 'clay', name + '.webp'))
const exposure = (name, i) => loadImage(join(frames, name + '-' + i + '.png'))

async function flight(ctx) {
  const sky = await clay('field-forest')
  const clouds = await Promise.all([1, 2, 3].map(i => clay('sky-' + i)))
  const size = ctx.canvas.width
  return async frame => {
    const time = frame / 144
    const w = 2 * Math.PI * time
    ctx.drawImage(sky, -.3 * size, 0, 1.6 * size, size)
    // Wrap beyond the edges. Whole numbers of passes keep the cut invisible.
    function pass(layer, offset, laps, top, descent, width, alpha) {
      const u = (offset - laps * time + laps) % 1
      const cloud = clouds[layer]
      ctx.globalAlpha = alpha
      ctx.drawImage(cloud, (u * (1 + width) - width) * size, (top + descent * (1 - u)) * size,
        width * size, width * size * cloud.height / cloud.width)
      ctx.globalAlpha = 1
    }
    pass(1, .36, 1, .01, .24, .24, .48)
    pass(0, .95, 1, .04, .32, .37, .78)
    pass(2, .27, 2, .34, .36, .49, .52)
    pass(0, .79, 2, .58, .26, .32, .73)

    // The camera catches up as the jet levels out. Track at 24 fps between
    // the 12 fps hand-posed banks, so the plane always travels through space.
    const jet = await exposure('jet', Math.floor(frame / 2))
    const width = size * (.95 + .094 * Math.sin(w + .25))
    const x = size * (.548 + .071 * Math.sin(w - .92))
    const y = size * (.455 - .125 * Math.sin(w - .40))
    ctx.save()
    ctx.translate(x, y)
    ctx.rotate(-.25 - .16 * Math.cos(w - .4))
    ctx.lineCap = 'round'
    ctx.strokeStyle = '#fff8cb'
    for (const [offset, altitude] of [[.1, .19], [.46, -.06], [.82, .23]]) {
      const t = (time * 5 + offset) % 1
      ctx.globalAlpha = .85 * Math.sin(t * Math.PI) ** 2
      ctx.lineWidth = 6
      ctx.beginPath()
      ctx.moveTo(width * (-.22 - t * .3), width * altitude)
      ctx.lineTo(width * (-.305 - t * .3), width * altitude)
      ctx.stroke()
    }
    ctx.restore()
    ctx.drawImage(jet, x - width / 2, y - width * .35, width, width * .7)
    pass(2, .61, 3, .61, .22, .64, 1)
  }
}

// Pause on the reactions. Keep the slide and turn at their full cadence.
const holds = { 0: 4, 9: 2, 14: 1, 25: 2, 31: 1, 35: 1, 39: 2, 49: 2, 58: 2, 64: 6 }
const lockFrames = Array.from({ length: 73 }, (_, i) => Array(1 + (holds[i] || 0)).fill(i)).flat()

async function lock(ctx) {
  const wall = await clay('field-lilac')
  const hills = await exposure('violet', 0)
  const { width, height } = ctx.canvas
  const set = createCanvas(width, height)
  const floor = set.getContext('2d')
  floor.drawImage(wall, 0, 0, width, height)
  floor.drawImage(hills, 0, 0, width, height)
  function shadow(x, y, rx, ry, color) {
    floor.save()
    floor.translate(x, y)
    floor.rotate(.055)
    floor.scale(rx, ry)
    const shade = floor.createRadialGradient(0, 0, 0, 0, 0, 1)
    shade.addColorStop(0, color)
    shade.addColorStop(1, '#35105400')
    floor.fillStyle = shade
    floor.fillRect(-1, -1, 2, 2)
    floor.restore()
  }
  shadow(1015, 555, 270, 49, '#35105473')
  shadow(988, 564, 175, 16, '#351054aa')
  return async frame => {
    const pose = lockFrames[frame]
    ctx.drawImage(set, 0, 0)
    ctx.drawImage(await exposure('guard', pose), 628, 8, 684, 627)

    // Three small marks at the latch, on the frame it clicks shut.
    const t = (frame - lockFrames.indexOf(35)) / 8
    if (t < 0 || t >= 1) return
    ctx.save()
    ctx.translate(1132, 178)
    ctx.lineCap = 'round'
    ctx.lineWidth = 11 * (1 - t * t)
    for (const angle of [-1.5, -.91, -.33]) {
      ctx.save()
      ctx.rotate(angle)
      ctx.strokeStyle = angle === -.91 ? '#ffda52' : '#fff8de'
      ctx.beginPath()
      ctx.moveTo(22 + t * 71, 0)
      ctx.lineTo(55 + t * 38, 0)
      ctx.stroke()
      ctx.restore()
    }
    ctx.restore()
  }
}

async function encode(name, width, height, fps, count, poster, prepare) {
  const canvas = createCanvas(width, height)
  const ctx = canvas.getContext('2d')
  const draw = await prepare(ctx)
  const out = join(art, 'cards', name)
  const encoder = spawn('ffmpeg', ['-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgba',
    '-s', width + 'x' + height, '-r', fps, '-i', 'pipe:0', '-vf', 'scale=out_color_matrix=bt709,format=yuv420p',
    '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-c:v', 'libx264',
    '-preset', 'fast', '-threads', 3, '-crf', 18, '-movflags', '+faststart', '-an', out + '.mp4'],
    { stdio: ['pipe', 'ignore', 'inherit'] })
  const done = once(encoder, 'close')
  for (let i = 0; i < count; i++) {
    await draw(i)
    if (i === poster) writeFileSync(out + '.webp', canvas.toBuffer('image/webp', 91))
    if (!encoder.stdin.write(ctx.getImageData(0, 0, width, height).data)) await once(encoder.stdin, 'drain')
  }
  encoder.stdin.end()
  const [status] = await done
  if (status) throw Error('FFmpeg exited with code ' + status)
}

async function run() {
  if (!requested || requested === 'jet') await encode('airborne', 760, 760, 24, 144, 6, flight)
  if (!requested || requested === 'guard') await encode('keeper', 1392, 638, 16, lockFrames.length, lockFrames.indexOf(61), lock)
}
run().catch(error => { console.error(error); process.exit(1) })
