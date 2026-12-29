/* The clay plane, photographed from four sides with its nose to the right, and six pictures between one side and the next, so that it
   really turns. flier(img) puts a canvas in the picture's place, and show(heading, time) draws it: 0 flies to the right, 90 towards you,
   180 to the left and -90 away from you. The propeller spins. */
function flier(img) {
  const canvas = document.createElement('canvas'), pen = canvas.getContext('2d'), photos = {}
  canvas.width = canvas.height = img.naturalWidth || 480
  const load = (name) => {
    const photo = new Image()
    photo.src = img.src.replace(/(side|near)-1/, name)
    photo.decode().then(() => { photos[name] = photo }, () => {})
  }
  const count = (n) => Array.from({ length: n }, (_, i) => i + 1)
  for (const view of ['side', 'near', 'front', 'back']) count(3).forEach((n) => load(`${view}-${n}`))
  for (const turn of ['side-near', 'near-front', 'side-back']) count(6).forEach((n) => load(`${turn}-${n}`))

  /* From one view to the next between two angles. */
  const towards = [['side', 6, 'near', 40], ['near', 52, 'front', 84]], away = [['side', 6, 'back', 46]]
  const name = (angle, near, blade) => {
    let view = 'side'
    for (const [from, start, to, end] of near ? towards : away) {
      if (angle >= end) view = to
      else if (angle > start) return `${from}-${to}-${Math.min(6, 1 + Math.floor((angle - start) / (end - start) * 6))}`
    }
    return `${view}-${blade}`
  }
  const put = (heading, way, time, seen) => {
    const angle = Math.abs(heading), photo = photos[name(way > 0 ? Math.min(90, angle) : Math.min(90, 180 - angle), heading >= 0, 1 + Math.floor(time * 30) % 3)]
    if (!photo) return
    pen.setTransform(way, 0, 0, 1, way < 0 ? canvas.width : 0, 0)
    pen.globalAlpha = seen
    pen.drawImage(photo, 0, 0, canvas.width, canvas.height)
  }
  let side = 0, since = -9
  return (heading, time) => {
    heading = ((heading + 180) % 360 + 360) % 360 - 180
    const way = Math.abs(heading) <= 90 ? 1 : -1
    if (!photos['side-1'] || !photos['near-1']) return
    if (!canvas.isConnected) img.replaceWith(canvas)
    if (side && way !== side) since = time
    side = way
    pen.setTransform(1, 0, 0, 1, 0, 0)
    pen.clearRect(0, 0, canvas.width, canvas.height)
    put(heading, way, time, 1)
    // Seen from the front or the back it changes over to its mirror image.
    const old = 1 - (time - since) / .2
    if (old > 0) put(heading, -way, time, old)
  }
}
