/* The painted people move. Each painting is cut into layers (art/people/puppet.py), and a layer bends like cloth round a joint
   where an arm or a neck begins, so that every hand and face stays the way it was painted. The still picture stands there until
   the layers have loaded, and stays with reduced motion or without WebGL. */
{
  const PAD = 80 // room round the picture, for whatever moves out of it
  const still = matchMedia('(prefers-reduced-motion: reduce)')
  const mix = (a, b, x) => a + (b - a) * x
  const clamp = (x) => Math.min(1, Math.max(0, x))
  const smooth = (x) => x * x * x * (x * (6 * x - 15) + 10)

  /* Time. keys([second, value, how], ...) goes from one value to the next and starts again after the last.
     how: nothing glides, 'spring' swings past and settles, 'settle' does so gently, for heads, 'hit' starts at full speed, 'go' ends at it, 'even' keeps one speed. */
  const HOW = {
    spring: (x) => 1 - Math.exp(-7 * x) * Math.cos(11 * x) * (1 - x),
    settle: (x) => x < .6 ? 1.14 * smooth(x / .6) : 1.14 - .14 * smooth((x - .6) / .4),
    hit: (x) => 1 - (1 - x) ** 3,
    go: (x) => x ** 2.4,
    even: (x) => x,
  }
  const keys = (...list) => {
    const end = list.at(-1)[0]
    return (time) => {
      const t = ((time % end) + end) % end
      const k = list.findIndex(([at]) => at > t)
      const [from, a] = list[k - 1], [to, b, how] = list[k]
      return mix(a, b, (HOW[how] ?? smooth)((t - from) / (to - from)))
    }
  }
  const later = (f, by) => (t) => f(t - by)
  const wave = (t, every, much, from = 0) => much * Math.sin((t + from) / every * 2 * Math.PI)
  /* n quick ups and downs between two moments, which start and fade softly. */
  const beats = (t, from, to, n, much) => {
    const x = (t - from) / (to - from)
    return x <= 0 || x >= 1 ? 0 : much * Math.sin(x * n * 2 * Math.PI) * Math.sin(x * Math.PI) ** .7
  }
  const laugh = (t, from, to, n, much) => Math.abs(beats(t, from, to, n / 2, much))
  /* A throw from one point to another: x goes from 0 to 1, high is how far it rises above a straight line. */
  const arc = (from, to, high, x) => [mix(from[0], to[0], x), mix(from[1], to[1], x) - 4 * high * x * (1 - x)]
  /* Where a point goes that hangs on a chain of joints, the shoulder first, and how far it has turned. */
  const carry = ([x, y], ...chain) => {
    const m = chain.reduce((all, [joint, how]) => times(all, about(joint, how)), REST)
    return { at: [m[0] * x + m[2] * y + m[4], m[1] * x + m[3] * y + m[5]], turn: chain.reduce((sum, [, { turn = 0 }]) => sum + turn, 0) }
  }
  /* 1 open, 0 shut. */
  const blink = (t, ...at) => at.reduce((open, s) => Math.min(open, Math.abs(t - s) / .085), 1)
  const shut = (t, from, to) => 1 - clamp(Math.min(t - from, to - t) / .1)

  /* The cast. bones: joint, and what they hang on. layers: the bone, and bends to other bones, either from one point till another
     or "along" one line and "against" another. pose(t) tells every bone its turn (degrees), at (shift) and size. */
  const cast = {
    teen: {
      loop: 11,
      order: ['bubble', 'phone', 'arml', 'armr'],
      bones: { chest: [[400, 1040]], head: [[388, 545], 'chest'], curls: [[480, 210], 'head'], arml: [[110, 970], 'chest'], armr: [[800, 1000], 'chest'], phone: [[612, 690], 'chest'], bubble: [[765, 400]] },
      layers: {
        body: ['chest'], phone: ['phone'], arml: ['chest', { to: 'arml', from: [130, 960], till: [330, 850] }], armr: ['chest', { to: 'armr', from: [790, 990], till: [700, 850] }],
        head: ['chest', { to: 'head', from: [370, 565], till: [410, 462] }, { to: 'curls', from: [470, 270], till: [470, 30] }],
        bubble: ['bubble'],
      },
      pose(t) {
        // He types and sends it. The answer makes the phone jump right out of his hands, twice, before he has it again.
        const [SEND, JUMP, HIT, SLIP, GOT] = [2.45, 5.1, 5.98, 6.04, 6.55]
        const nod = keys([0, 2], [1.9, 3], [2.3, 5], [2.6, -4, 'settle'], [3.6, -2], [4.7, 1], [5.1, 3], [5.35, -8, 'hit'], [5.9, -5], [6.1, 3, 'hit'], [6.35, -3], [6.7, 2], [7.4, -6, 'settle'], [9.2, -4], [10.2, 2], [11, 2])
        const joy = laugh(t, 7.2, 9.2, 7, 1), type = t < 2.1 ? beats(t, .1, 2.1, 7, 1) : t > 9.7 ? beats(t, 9.7, 11, 4, 1) : 0, buzz = beats(t, 4.55, JUMP, 9, 1)
        // How far the hands are up, and how far apart.
        const lift = keys([0, 0], [2.1, 0], [2.35, 22], [2.55, -38, 'hit'], [3.3, 0], [4.9, 6], [JUMP, -14, 'go'], [5.35, -34, 'hit'], [5.8, -26], [HIT, -8], [6.1, 26, 'hit'], [6.3, -12], [GOT, -4], [6.72, 30, 'hit'], [7.4, 0, 'spring'], [11, 0])
        const apart = keys([0, 0], [JUMP, 0], [5.22, 1, 'hit'], [5.7, 1.15], [HIT, .15, 'go'], [6.06, .1], [6.2, .85, 'hit'], [GOT, 0, 'go'], [11, 0])
        const hold = (s) => ({ at: [612, 690 + lift(s)], turn: .8 * (s < 5.2 ? buzz : 0) })
        let phone = { at: [612 + 7 * buzz, 690 + lift(t) - 6 * Math.abs(type) - 6 * joy], turn: 1.1 * type + 3.4 * buzz }
        if (t > JUMP && t < HIT) { const x = (t - JUMP) / (HIT - JUMP); phone = { at: arc(hold(JUMP).at, hold(HIT).at, 265, x), turn: 360 * x } }
        else if (t >= SLIP && t < GOT) { const x = (t - SLIP) / (GOT - SLIP); phone = { at: arc(hold(SLIP).at, hold(GOT).at, 92, x), turn: 26 * Math.sin(x * 2 * Math.PI) } }
        const off = clamp((t - SEND) / .75), pop = keys([0, 0], [7, 0], [7.35, 1, 'spring'], [9.6, 1], [9.85, 0], [11, 0])(t), sent = t > SEND && t < 3.25
        const bubble = sent ? { at: [mix(-120, 60, off), mix(190, -330, 1 - (1 - off) ** 2)], turn: mix(-30, 24, off), size: [mix(.35, 1.05, Math.min(1, off * 2.4)), mix(.35, 1.05, Math.min(1, off * 2.4))], seen: clamp((1 - off) * 4) }
          : { size: [1.25 * pop, 1.25 * pop], turn: -14 * (1 - pop) + wave(t, 1.6, 2.5) + 3 * joy, at: [0, -5 * joy + wave(t, 2.1, 4)] }
        const L = Math.max(0, type), R = Math.max(0, -type)
        return {
          chest: { turn: keys([0, 0], [2.2, .8], [2.6, -1.1, 'settle'], [5.1, .4], [5.4, -2, 'hit'], [6.1, 1.4, 'hit'], [6.7, .8], [7.4, -1.4, 'settle'], [9.4, -.6], [10.4, 0], [11, 0])(t), size: [1, 1 + wave(t, 11 / 3, .003) + .012 * joy] },
          head: { turn: nod(t) - 1.8 * joy + .3 * type, at: [keys([0, 0], [2.3, 4], [2.6, -5], [5.1, 6], [5.35, -14, 'hit'], [6.1, 8, 'hit'], [7.4, -6], [9.4, 0], [11, 0])(t), -5 * joy + keys([0, 2], [2.3, 7], [2.65, -7], [5.1, 6], [5.35, -14, 'hit'], [6.1, 9, 'hit'], [6.4, -3], [6.75, 8, 'hit'], [7.5, -4], [9.4, 0], [11, 2])(t)] },
          curls: { turn: 1.3 * (nod(t) - later(nod, .13)(t)) + 1.8 * laugh(t - .07, 7.2, 9.2, 7, 1), size: [1, 1 + .03 * joy + .035 * keys([0, 0], [JUMP, 0], [5.3, 1, 'hit'], [6, 0], [11, 0])(t)] },
          arml: { turn: -5.2 * apart(t) + lift(t) * .075 - 1.5 * L - .6 * joy, at: [4 * buzz - 10 * apart(t), .55 * lift(t) - 5 * L] },
          armr: { turn: 6.5 * apart(t) - lift(t) * .05 + 2.2 * R + .6 * joy, at: [4 * buzz + 12 * apart(t), .8 * lift(t) - 6 * R - 4 * joy] },
          phone: { ...phone, at: [phone.at[0] - 612, phone.at[1] - 690] }, bubble,
          look: [keys([0, -2], [.7, 3], [1.4, -2], [2.3, 0], [2.6, 7], [3.4, 5], [4.5, 0], [5.1, 2], [6.7, 0], [7.2, 7], [9.4, 4], [10.2, 0], [11, -2])(t), keys([0, 3], [2.3, 3], [2.6, -5], [3.4, -6], [4.5, 1], [5.05, 3], [5.35, -8, 'hit'], [5.98, 2], [6.25, -3], [6.6, 3], [7.2, -4], [9.4, 0], [11, 3])(t)],
          open: Math.min(blink(t, 1.1, 2.3, 3.8, 5.05, 6.8, 10), shut(t, 7.5, 9)),
          brows: keys([0, 0], [2.3, 4], [2.6, -9, 'settle'], [4.4, 0], [5.1, 3], [5.25, -20, 'hit'], [5.95, -15], [6.1, -4], [6.25, -13], [6.7, 0], [7.2, -11], [9.4, -5], [11, 0])(t),
          grin: keys([0, 0], [2.4, 0], [2.9, .8], [4.4, .2], [5.1, 0], [5.25, -1.9, 'hit'], [6.5, -1.5], [7.1, 1], [9.4, .8], [10.4, 0], [11, 0])(t),
        }
      },
    },
    gran: {
      loop: 10.5, order: ['bubble', 'arms'],
      bones: { chest: [[418, 904]], head: [[455, 480], 'chest'], hair: [[430, 210], 'head'], hands: [[290, 860], 'chest'], bubble: [[85, 390]] },
      layers: {
        body: ['chest'], arms: ['chest', { to: 'hands', from: [290, 806], till: [290, 700] }],
        head: ['chest', { to: 'head', from: [455, 500], till: [440, 415] }, { to: 'hair', from: [440, 210], till: [440, 420], outside: [400, 250, 150] }],
        bubble: ['bubble'],
      },
      pose(t) {
        // Something nasty comes in. She looks at it, shakes her head, takes a swing with the phone and bats it away.
        const [PING, HIT] = [1.9, 5.05]
        const swing = keys([0, 0], [4.1, 0], [4.8, 8], [HIT, -13, 'go'], [5.25, -20, 'hit'], [5.9, -3, 'settle'], [7, 0], [10.5, 0])
        const push = (s) => [keys([0, 0], [4.1, 0], [4.8, 24], [HIT, -30, 'go'], [5.25, -44, 'hit'], [6, 0], [10.5, 0])(s), keys([0, 0], [PING, 0], [2.1, 9, 'hit'], [2.8, 3], [4.1, 0], [4.8, 26], [HIT, -30, 'go'], [5.25, -42, 'hit'], [6, 0, 'settle'], [10.5, 0])(s)]
        const nod = keys([0, 0], [1.8, -2], [2.15, 6, 'settle'], [3, 4], [4.1, 2], [4.8, 7], [HIT, 0, 'go'], [5.3, -5, 'hit'], [6.1, 3, 'settle'], [7, -3], [9, -2], [10.5, 0])
        const no = beats(t, 2.9, 4.4, 3, 1), joy = laugh(t, 6.5, 8.3, 6, 1), type = beats(t, .1, 1.8, 5, 1) + beats(t, 8.9, 10.5, 5, 1)
        const pop = keys([0, 0], [PING, 0], [2.3, 1, 'spring'], [10.5, 1])(t), flown = clamp((t - HIT) / .62), near = keys([0, 0], [2.6, 0], [4.8, 1], [10.5, 1])(t)
        const bubble = t < HIT ? { size: [pop * (1 + .2 * near), pop * (1 + .2 * near)], turn: 12 * (1 - pop) + 4 * beats(t, 2.3, 4.9, 5, 1), at: [-22 * near + wave(t, 2, 4), 42 * near + wave(t, 1.6, 6)] }
          : { size: [(1.2 - .5 * flown) * (1 - .3 * Math.max(0, 1 - 6 * flown)), 1.2 - .5 * flown], turn: -560 * flown, at: [-22 - 175 * flown, 42 - 520 * flown + 150 * flown * flown], seen: clamp((1 - flown) * 3.5) }
        const push_ = push(t)
        return {
          chest: { turn: keys([0, 0], [PING, 0], [2.2, 1.2, 'settle'], [4.1, .4], [4.8, 2.4], [HIT, -2, 'go'], [5.3, -3.2, 'hit'], [6.2, 0, 'settle'], [10.5, 0])(t), size: [1, 1 + wave(t, 3.5, .003) + .008 * joy] },
          head: { turn: nod(t) + 2 * no + 1.3 * joy, at: [keys([0, 0], [1.9, 0], [2.15, 14, 'hit'], [3, 9], [4.8, 13], [5.25, -5, 'hit'], [6.2, 0, 'settle'], [10.5, 0])(t) + 9 * no, keys([0, 0], [1.9, 0], [2.15, -9, 'hit'], [3, 0], [4.8, 5], [5.2, -5, 'hit'], [6.2, 0], [10.5, 0])(t) + 4 * joy] },
          hair: { turn: 1.5 * (nod(t) - later(nod, .15)(t)) + 2.6 * (no - beats(t - .14, 2.9, 4.4, 3, 1)) },
          hands: { at: [push_[0] + 2 * type, push_[1] - 4 * Math.abs(type) + wave(t, 3.5, 1.2) - 3 * joy], turn: swing(t) + beats(t, PING, 2.5, 5, 1.6) + .5 * type },
          bubble,
          look: [keys([0, -1], [.6, 3], [1.2, -3], [1.8, 1], [1.95, -7], [4.1, -5], [HIT, -7], [5.5, -9], [6.4, -3], [7, 2], [8.8, 2], [10.5, -1])(t) + 4 * no, keys([0, 3], [1.8, 3], [1.95, -1], [HIT, 1], [5.4, -9], [6, -7], [6.6, 0], [8.8, 0], [10.5, 3])(t)],
          open: Math.min(blink(t, .9, 2.6, 4.3, 5.9, 9), shut(t, 6.6, 8.1)),
          brows: keys([0, 0], [PING, 0], [2.05, -15, 'hit'], [2.9, -5], [4.1, 5], [4.8, 8], [HIT, 6], [5.3, -10, 'hit'], [6.4, -7], [8.6, -3], [10.5, 0])(t),
          grin: keys([0, 0], [PING, 0], [2.15, -1.7], [4.9, -1.9], [5.2, .4], [6.4, 1.1], [8.4, .8], [10, 0], [10.5, 0])(t),
        }
      },
    },
    lens: {
      loop: 10.5, order: ['glass', 'skin', 'big1', 'big2', 'hand', 'fore'],
      bones: { chest: [[560, 835]], head: [[500, 470], 'chest'], fore: [[256, 722], 'chest'], hand: [[186, 636], 'fore'], glass: [[109, 282], 'hand'], skin: [[109, 282], 'hand'], big1: [[109, 282]], big2: [[109, 282]] },
      layers: {
        body: ['chest'], fore: ['fore'], hand: ['hand'], glass: ['glass'], skin: ['skin'], big1: ['big1'], big2: ['big2'],
        head: ['chest', { to: 'head', from: [480, 470], till: [450, 395] }],
      },
      pose(t) {
        // He puts the glass to his eye, which gets very big in it, has a good look round and has seen enough.
        const arm = keys([0, 0], [.7, -7], [1.6, 35, 'settle'], [2.5, 35], [3.3, 31.5], [4.1, 33], [4.9, 36], [5.8, 35], [6.05, 39], [6.7, -7, 'settle'], [8.4, -4], [9.4, 0], [10.5, 0])
        const wrist = keys([0, 0], [.7, -5], [1.65, -6, 'settle'], [3.3, -9], [4.9, -4], [6.05, 4], [6.6, -13], [7.1, 8, 'settle'], [8.4, 3], [9.4, 0], [10.5, 0])
        const lean = keys([0, 0], [.7, 3], [1.6, -7, 'settle'], [3.3, -4], [4.1, -5], [4.9, -9], [5.8, -8], [6.4, 5, 'settle'], [8, 2], [10.5, 0]), aha = beats(t, 6.7, 8.2, 2, 1)
        const chest = { turn: keys([0, 0], [.7, 1], [1.6, -2.2, 'settle'], [5.8, -2.5], [6.4, 1.2, 'settle'], [8.4, 0], [10.5, 0])(t), size: [1, 1 + wave(t, 3.5, .003)] }
        const head = { turn: lean(t) + 3.2 * aha, at: [keys([0, 0], [.7, 6], [1.6, -26], [4.1, -22], [4.9, -32], [5.8, -30], [6.4, 6, 'settle'], [8.4, 0], [10.5, 0])(t), keys([0, 0], [.7, -3], [1.6, 12], [5.8, 14], [6.4, -6, 'settle'], [8.4, 0], [10.5, 0])(t) + 6 * aha] }
        const fore = { turn: arm(t) }, hand = { turn: wrist(t) }
        const look = [keys([0, -3], [.7, -5], [1.6, 0], [2.1, 0], [2.3, -7], [2.8, -7], [3, 7], [3.5, 7], [3.7, 0], [4.4, 0], [4.6, 6], [5.3, 5], [6.4, -1], [7, 0], [8.6, 0], [10.5, -3])(t), keys([0, 0], [2.1, 0], [2.3, 3], [3, -4], [3.7, 5], [4.4, 5], [4.7, -5], [5.4, 0], [10.5, 0])(t)]
        const open = Math.min(blink(t, .4, 2.05, 3.62, 5.45, 6.5, 9), 1)
        const lens = carry([109, 282], [this.bones.chest[0], chest], [this.bones.fore[0], fore], [this.bones.hand[0], hand]).at
        const big = (eye) => {
          const { at: [x, y], turn } = carry(eye, [this.bones.chest[0], chest], [this.bones.head[0], head]), dx = 2 * (x - lens[0]) + 2.4 * look[0], dy = 1.8 * (y - lens[1]) + 2.4 * look[1]
          return { at: [lens[0] + dx - 109, lens[1] + dy - 282], turn: turn + 6, size: [1, Math.max(.1, open)], seen: smooth(clamp((1.12 - Math.hypot(dx / 78, dy / 104)) / .35)) }
        }
        return {
          chest, head, fore, hand, skin: { seen: smooth(clamp((lens[0] - 262) / 62)) }, big1: big([412, 232]), big2: big([303, 242]), look, open,
          brows: keys([0, 0], [.7, 4], [1.6, -9, 'settle'], [3.5, -3], [4.7, -11], [5.6, -4], [6.3, -18, 'settle'], [8, -6], [9.4, 0], [10.5, 0])(t),
          grin: keys([0, 0], [.7, -.6], [1.7, -.9], [5.8, -.9], [6.5, 1.1], [8.4, .8], [10, 0], [10.5, 0])(t),
        }
      },
    },
    chat: {
      loop: 10.5, order: ['note1', 'note2', 'note3', 'hand'],
      bones: { chest: [[470, 848]], head: [[450, 385], 'chest'], fringe: [[430, 40], 'head'], fore: [[235, 760], 'chest'], hand: [[130, 610], 'fore'], note1: [[110, 310]], note2: [[101, 301]], note3: [[105, 305]] },
      layers: {
        body: ['chest', { to: 'fore', along: [[225, 740], [135, 640]], against: [[330, 520], [330, 760]], soft: 40 }], rest: ['chest', { to: 'fore', from: [330, 660], till: [200, 590], much: .5 }],
        hand: ['hand'], pad: ['chest'], note1: ['note1'], note2: ['note2'], note3: ['note3'],
        head: ['chest', { to: 'head', from: [444, 392], till: [440, 335] }, { to: 'fringe', from: [400, 60], till: [400, 175], outside: [430, 260, 135] }],
      },
      pose(t) {
        // One nasty message, and another, and another. He shuts his eyes, then shakes the lot out of his phone.
        const pings = [.8, 1.65, 2.35], SHAKE = 4.35
        const hit = pings.reduce((sum, at, k) => sum + (t > at ? (1 + .35 * k) * Math.exp(-5 * (t - at)) * Math.sin(Math.min(1, (t - at) * 9) * Math.PI / 2) : 0), 0)
        const shake = beats(t, SHAKE, 5.65, 6, 1), buzz = pings.reduce((sum, at) => sum + beats(t, at - .05, at + .4, 5, 1), 0)
        const drop = keys([0, 0], [.8, 0], [2.5, -5], [3.2, -4], [3.9, 5], [4.35, 6], [4.7, -3], [5.6, -2], [6.2, 5], [7, 3], [7.8, -4, 'settle'], [9.4, -1], [10.5, 0])
        const sigh = keys([0, 0], [3, 0], [3.5, 1.3], [4.2, -.6], [5.7, 0], [6.9, 1.6], [7.9, -1.2], [9.4, 0], [10.5, 0])
        const note = (k, x, y, size) => {
          const born = pings[k], off = SHAKE + .3 + .2 * k, s = Math.max(0, t - off), side = [-1, -.6, .7][k]
          const pop = t < born ? 0 : clamp((t - born) / .42), grown = pop ? HOW.spring(pop) * size : 0
          return { at: [x + side * 120 * s + 7 * buzz, y + wave(t, 2.1 + .3 * k, 5) - 330 * s + 1500 * s * s], turn: [-6, -14, 9][k] * (1 + (1 - pop) * 2) + side * 190 * s + 5 * shake, size: [grown, grown], seen: clamp((.82 - s) * 6) }
        }
        return {
          chest: { turn: .9 * hit - .8 * shake * .4, size: [1, 1 + .013 * sigh(t) + wave(t, 3.5, .002)] },
          head: { turn: drop(t) + 5.5 * hit - 1.4 * shake, at: [keys([0, 0], [3.2, -4], [4.2, 8], [4.7, -4], [6.2, -6], [7.8, 5], [10.5, 0])(t) + 13 * hit, keys([0, 0], [3.3, -4], [4.2, 10], [4.7, 0], [6.2, 4], [7, -5], [7.9, 6], [10.5, 0])(t) - 7 * hit] },
          fringe: { turn: 2.5 * (later(drop, .15)(t) - drop(t)) + 2.4 * hit + 2 * beats(t - .06, SHAKE, 5.65, 6, 1) },
          fore: { turn: keys([0, 0], [.8, 0], [2.6, 3], [3.3, 3], [4.3, -4], [4.6, 5], [5.6, 4], [6.4, -3], [8, -2.5], [10, 0], [10.5, 0])(t) + 1.8 * hit + 5.5 * shake },
          hand: { turn: 2.4 * buzz + 9 * beats(t - .05, SHAKE, 5.65, 6, 1) + keys([0, 0], [3.3, 0], [4.3, -6], [4.6, 6], [5.6, 4], [6.6, -5], [8, -4], [10, 0], [10.5, 0])(t) },
          note1: note(0, 14, -28, 1), note2: note(1, -62, -112, 1), note3: note(2, 44, -138, 1.08),
          look: [keys([0, 0], [.8, 0], [.95, -5], [3.3, -5], [4.4, -3], [5, -5], [6.2, -6], [7.4, -2], [8, 3], [9.4, 0], [10.5, 0])(t), keys([0, 2], [.8, 2], [.95, -2], [1.7, -5], [3.2, -5], [4.6, 0], [5.2, 6], [6.3, 7], [7.4, 1], [8, -1], [10.5, 2])(t)],
          open: Math.min(blink(t, .4, 1.6, 2.32, 6.8, 9.2), shut(t, 3.45, 4.4), shut(t, 7.1, 7.7)),
          brows: keys([0, 0], [.8, 0], [1, -6, 'hit'], [1.6, -3], [1.8, -9, 'hit'], [2.3, -6], [2.5, -13, 'hit'], [3.4, -4], [4.2, 6], [5.5, 6], [6.2, -4], [7.8, -6], [9.4, 0], [10.5, 0])(t),
          // A painted frown turned over is a smile.
          cheer: keys([0, 0], [6.9, 0], [7.5, 1], [9.7, 1], [10.2, 0], [10.5, 0])(t),
          grin: keys([0, 0], [.9, 0], [2.5, -1.5], [3.4, -1.8], [5.6, -1.2], [7, 0], [8, .6], [9.6, 0], [10.5, 0])(t),
        }
      },
    },
    mail: {
      loop: 9.6, order: ['letter', 'front', 'side', 'flag', 'palm', 'grip', 'fore'],
      bones: {
        chest: [[215, 677]], head: [[258, 335], 'chest'], hair: [[250, 130], 'head'], fore: [[458, 520], 'chest'], hand: [[555, 428], 'fore'], palm: [[553, 430], 'fore'],
        letter: [[670, 304]], front: [[670, 304]], post: [[800, 677]], flag: [[824, 282], 'post'], door: [[720, 412], 'post'],
      },
      layers: {
        box: ['post'], door: ['door'], side: ['post'], flag: ['flag'], body: ['chest'], fore: ['fore'], grip: ['hand'], palm: ['palm'], letter: ['letter'], front: ['front'],
        head: ['chest', { to: 'head', from: [258, 350], till: [265, 282] }, { to: 'hair', from: [250, 150], till: [250, 280], outside: [300, 180, 95] }],
      },
      pose(t) {
        // She has a good look at the letter, flicks it back into the box, and the box spits it out again.
        const AWAY = 3.2, HOME = 3.95, OUT = 5.85, CAUGHT = 6.7
        const arm = keys([0, 0], [.5, 5], [1.35, -34, 'settle'], [2.5, -32], [2.98, -10], [AWAY, -40, 'go'], [3.5, -57, 'hit'], [4.4, -26], [5.3, -24], [5.9, -46], [CAUGHT, -41], [6.95, -14, 'hit'], [7.5, -24], [8.6, 0], [9.6, 0])
        const wrist = keys([0, 0], [.5, 4], [1.45, 16, 'settle'], [2.05, 22], [2.5, 14], [2.98, -4], [AWAY, 26, 'go'], [3.45, 42, 'hit'], [4.4, 18], [5.3, 16], [5.9, 12], [CAUGHT, 20], [6.95, 2, 'hit'], [7.5, 10], [8.6, 0], [9.6, 0])
        const nod = keys([0, 0], [.6, 2], [1.4, -4, 'settle'], [2.5, -5], [2.98, -1], [3.45, 7], [4.6, 2], [5.3, 4], [5.8, 5], [6.1, -7], [CAUGHT, -5], [7, 4, 'hit'], [8.2, -1.5], [9.6, 0])
        const lean = keys([0, 0], [.6, .8], [1.4, -1.6], [2.98, -2.2], [3.4, 2, 'hit'], [4.6, .6], [5.4, 1.2], [6, -1.8], [CAUGHT, -1.4], [7, .9, 'hit'], [8.4, 0], [9.6, 0])
        const joy = laugh(t, 7.3, 8.6, 5, 1), no = beats(t, 1.7, 2.6, 2, 1)
        const chest = { turn: lean(t), size: [1, 1 + wave(t, 3.3, .003) + .007 * joy] }, fore = { turn: arm(t) }, hand = { turn: wrist(t) + 2.5 * no }
        const hold = (s) => carry([670, 304], [this.bones.chest[0], { turn: lean(s) }], [this.bones.fore[0], { turn: arm(s) }], [this.bones.hand[0], { turn: wrist(s) + 2.5 * beats(s, 1.7, 2.6, 2, 1) }])
        const mouth = [704, 300], inside = [862, 322], held = t <= AWAY || t >= CAUGHT, there = t > HOME && t < OUT
        // A lob to the mouth of the box, and from there it slides in. The way out is the same, backwards.
        const lob = (from, high, x) => ({ at: x < .74 ? arc(from.at, mouth, high, x / .74) : arc(mouth, inside, 0, (x - .74) / .26), turn: mix(from.turn, 12, Math.min(1, x / .74)) })
        let place = hold(t), flip = 1
        if (t > AWAY && t <= HOME) {
          const x = (t - AWAY) / (HOME - AWAY)
          place = lob(hold(AWAY), 150, x), flip = Math.cos(Math.min(1, x / .74) * 2 * Math.PI)
        } else if (t >= OUT && t < CAUGHT) {
          const x = 1 - (t - OUT) / (CAUGHT - OUT)
          place = lob(hold(CAUGHT), 205, x), flip = Math.cos(Math.min(1, x / .74) * 4 * Math.PI)
        }
        const small = there ? 0 : held ? 1 : mix(1, .6, clamp((place.at[0] - 600) / 200))
        const paper = (on) => ({ at: [place.at[0] - 670, place.at[1] - 304], turn: place.turn - 15.7, size: on ? [small, small * Math.max(.04, Math.abs(flip))] : [0, 0] })
        const clunk = beats(t, HOME - .02, 4.4, 3, 1), rattle = beats(t, 4.75, 5.9, 11, 1), spit = keys([0, 0], [5.75, 0], [5.9, 1], [6.3, 0, 'spring'], [9.6, 0])(t)
        return {
          chest, fore, hand: held ? hand : { ...hand, size: [0, 0] },
          palm: { turn: wrist(t) * .7 - 4 + 7 * beats(t, 5, 5.8, 2, 1), size: held ? [0, 0] : [1, 1] },
          letter: paper(flip >= 0), front: paper(flip < 0),
          head: { turn: nod(t) - 1.4 * joy + 2.2 * no, at: [keys([0, 0], [1.4, 9], [2.6, 10], [3.4, -2], [5.4, 7], [6.1, -8], [7.1, 2], [9.6, 0])(t), 3 * joy + keys([0, 0], [1.4, 4], [3, 3], [3.5, -4], [5.5, 2], [6.2, -4], [7, 7, 'hit'], [8, 0], [9.6, 0])(t)] },
          hair: { turn: 1.9 * (nod(t) - later(nod, .15)(t)) + 1.5 * no },
          post: { turn: 1.9 * clunk + 1.15 * rattle - 2.2 * spit, size: [1 + .012 * spit, 1 - .02 * spit] },
          door: { size: [1, 1 + .14 * clunk + .1 * rattle - .22 * spit] }, flag: { turn: keys([0, 0], [HOME, 0], [4.2, -88, 'spring'], [5.75, -88], [6.05, 0, 'spring'], [9.6, 0])(t) + 5 * rattle },
          look: [keys([0, 3], [.7, 3], [1.4, 4], [1.8, 1], [2.2, 5], [2.5, 1], [3, 4], [3.5, 6], [6, 6], [6.3, 3], [7, 5], [8.4, 2], [9.6, 3])(t), keys([0, 1], [1.3, -1], [2.6, 0], [3.25, -5], [3.7, 2], [5.8, 2], [6.2, -6], [6.7, -2], [7.2, 1], [9.6, 1])(t)],
          open: Math.min(blink(t, .55, 2.75, 4.35, 7.05, 9.1), shut(t, 7.5, 8.4)),
          brows: keys([0, 0], [1.3, 5], [2.6, 7], [3.2, 0], [3.5, -9], [4.5, -2], [5, -7], [5.95, -8], [6.1, -16, 'hit'], [6.8, -8], [8.4, 0], [9.6, 0])(t),
          grin: keys([0, 0], [1.3, -1.4], [2.7, -1.6], [3.5, .8], [4.6, .2], [5.9, -.8], [6.8, 1], [8.4, .7], [9.6, 0])(t),
        }
      },
    },
    help: {
      loop: 10.4, order: ['steam2', 'arm', 'biscuit', 'cuffl', 'cuffr', 'mug', 'drop1', 'drop2', 'drop3', 'knees'],
      bones: {
        boy: [[255, 205]], gran: [[630, 208]], arm: [[338, 352]], hand: [[372, 262], 'arm'], mug: [[580, 330]], steam: [[282, 266]], steam2: [[573, 268], 'mug'],
        biscuit: [[405, 209]], drop1: [[578, 266]], drop2: [[578, 266]], drop3: [[578, 266]],
      },
      layers: {
        room: [], knees: [], arm: ['arm', { to: 'hand', from: [366, 282], till: [380, 246] }], mug: ['mug'], biscuit: ['biscuit'], drop1: ['drop1'], drop2: ['drop2'], drop3: ['drop3'],
        cuffl: [null, { to: 'mug', from: [482, 342], till: [530, 328] }], cuffr: [null, { to: 'mug', from: [738, 348], till: [652, 336] }],
        boy: [null, { to: 'boy', from: [250, 212], till: [262, 178] }], gran: [null, { to: 'gran', from: [630, 214], till: [625, 178] }], steam1: ['steam'], steam2: ['steam2'],
        brow1: ['boy'], brow2: ['boy'], brow3: ['gran'], brow4: ['gran'], mouth2: ['gran'], eye1: ['boy'], eye2: ['boy'], eye3: ['gran'], eye4: ['gran'], lid1: ['boy'], lid2: ['boy'], lid3: ['gran'], lid4: ['gran'],
      },
      faces: { boy: [1, 2], gran: [3, 4] },
      pose(t) {
        // He tosses his biscuit, once, twice, and into Gran's tea. She eats it, and he finds himself another.
        const [ONE, GOT1, TWO, GOT2, FAR, SPLASH] = [1.2, 2, 2.6, 3.2, 4, 4.85]
        const arm = keys([0, 0], [.5, 0], [.95, 11], [ONE, -7, 'go'], [1.45, -12, 'hit'], [GOT1, -2], [2.12, 9, 'hit'], [2.4, 7], [TWO, -3, 'go'], [2.8, -7, 'hit'], [GOT2, 0], [3.32, 7, 'hit'], [3.7, 16], [FAR, 0, 'go'], [4.3, 26, 'hit'], [5, 18], [5.5, 6], [6.4, 4], [7.3, 52], [7.8, 50], [8.6, -5, 'settle'], [9.4, 0], [10.4, 0])
        const wrist = keys([0, 0], [.5, 0], [.95, -9], [ONE, 9, 'go'], [1.5, 12, 'hit'], [GOT1, 2], [2.12, -8, 'hit'], [2.45, -6], [TWO, 6, 'go'], [2.85, 7, 'hit'], [GOT2, 0], [3.32, -7, 'hit'], [3.7, -22], [FAR, 16, 'go'], [4.25, 34, 'hit'], [5, 10], [5.5, -12], [6.4, -6], [7.3, 14], [8.6, 3], [9.4, 0], [10.4, 0])
        const lift = keys([0, 0], [4, 0], [4.7, 1], [SPLASH, 1], [4.97, -.5, 'hit'], [5.4, 0, 'spring'], [6, 0], [6.75, 4.6], [7.5, 4.6], [8.3, 0], [10.4, 0])
        const tip = keys([0, 0], [6.3, 0], [6.8, 8], [7.5, 9], [8.2, 0], [10.4, 0]), bow = keys([0, 0], [6, 0], [6.75, 1], [7.5, 1], [8.3, 0], [10.4, 0])
        const reach = keys([0, 0], [6.5, 0], [7.3, 1], [7.8, 1], [8.5, 0], [10.4, 0]), down = (s) => [-6 * reach(s), 36 * reach(s)]
        const joy = laugh(t, 4.95, 6.1, 5, 1), yum = beats(t, 7.6, 9.2, 5, 1)
        const hold = (s) => carry([405, 209], [this.bones.arm[0], { turn: arm(s), at: down(s) }], [this.bones.hand[0], { turn: wrist(s) }])
        const mug = { at: [0, -20 * lift(t)], turn: tip(t) }, soaked = (s) => ({ at: [579, 263 - 20 * lift(s)], turn: 400 })
        const fly = (a, b, from, to, high, spin) => { const x = (t - a) / (b - a); return { at: arc(from.at, to.at, high, x), turn: mix(from.turn, to.turn, x) + spin * x } }
        const place = t < ONE ? hold(t) : t < GOT1 ? fly(ONE, GOT1, hold(ONE), hold(GOT1), 128, 360) : t < TWO ? hold(t) : t < GOT2 ? fly(TWO, GOT2, hold(TWO), hold(GOT2), 74, -360)
          : t < FAR ? hold(t) : t < SPLASH ? fly(FAR, SPLASH, hold(FAR), soaked(SPLASH), 150, 0) : t < 7.3 ? soaked(t) : hold(t)
        const eaten = t > 6.9 && t < 7.3 ? 0 : 1, watch = clamp((place.at[1] < 190 ? 190 - place.at[1] : 0) / 110)
        const splash = (vx, vy) => { const s = t - SPLASH, k = s > 0 && s < .55 ? 1 : 0; return { at: [vx * s, vy * s + 700 * s * s], size: [k, k], turn: vx * .3 } }
        const talk = keys([0, 0], [.6, -3], [1.2, 0], [2.4, -1], [3.3, -2], [3.7, -4], [4.1, 4, 'settle'], [5, 1], [6.4, 0], [7.3, 8], [7.8, 7], [8.6, -3, 'settle'], [9.5, 1], [10.4, 0])
        const listen = keys([0, 0], [1.4, 1.5], [2, -.5], [2.8, 1], [3.8, -1], [4.5, 5], [4.97, -5, 'hit'], [6, -1], [6.75, -5], [7.5, -4], [8.4, 2.5], [9.4, 0], [10.4, 0])
        return {
          boy: { turn: talk(t) - 2.2 * joy, at: [.8 * talk(t), -4 * joy - 4 * watch] }, gran: { turn: listen(t) + 2 * joy + .9 * yum, at: [-5 * bow(t), 21 * bow(t) - 3.5 * joy] },
          arm: { turn: arm(t), at: down(t) }, hand: { turn: wrist(t) }, mug,
          biscuit: { at: [place.at[0] - 405, place.at[1] - 209], turn: place.turn, size: [eaten, eaten] },
          drop1: splash(-75, -215), drop2: splash(20, -260), drop3: splash(95, -190),
          steam: { size: [1 + wave(t, 1.7, .07), 1 + wave(t, 2.3, .1)], turn: wave(t, 3, 5) }, steam2: { size: [1 - bow(t), 1 - bow(t) + wave(t, 2.1, .1)], turn: wave(t, 2.6, 5) },
          faces: {
            boy: { look: [keys([0, 0], [.7, 3], [3.3, 3], [4.4, 5], [6.4, 4], [7, 5], [7.8, 5], [8.6, 3], [10.4, 0])(t), -7 * watch + keys([0, 0], [6.6, 0], [7.2, 5], [7.8, 4], [8.5, 0], [10.4, 0])(t)], open: Math.min(blink(t, .4, 2.35, 3.5, 6.9, 9.6), shut(t, 5.1, 6)), brows: -9 * watch + keys([0, 0], [3.3, 0], [3.7, 5], [4.3, -10], [6, -4], [7, 0], [8.6, -7], [10.4, 0])(t) },
            gran: { look: [keys([0, 0], [.9, -5], [4, -5], [4.8, -1], [6, -4], [6.6, 0], [8.4, -4], [10.4, 0])(t), -6 * watch + keys([0, 0], [4.4, 0], [4.85, 5], [5.1, 3], [6, 0], [10.4, 0])(t)], open: Math.min(blink(t, .6, 2.3, 3.6, 4.9, 9.4), shut(t, 5.2, 6.1), shut(t, 6.8, 7.7)), brows: -8 * watch + keys([0, 0], [4.85, 0], [4.98, -13, 'hit'], [6.2, -4], [7.6, 0], [10.4, 0])(t), grin: keys([0, 0], [4.8, -.8], [5.1, 1.2], [6.1, .8], [6.6, 0], [7.7, 0], [8.4, 1], [10.4, 0])(t) },
          },
        }
      },
    },
    everyone: {
      loop: 9, order: ['pup', 'dog', 'eye9', 'eye10', 'lid9', 'lid10'],
      bones: { boy: [[275, 375]], mum: [[492, 345]], gran: [[728, 375]], grandad: [[935, 320]], phone: [[85, 455]], pup: [[575, 700]], dog: [[590, 612], 'pup'], star: [[172, 232], 'phone'] },
      layers: {
        bodies: [], phone: ['phone'], star: ['star'], dog: ['dog'], pup: ['pup'],
        mum: [null, { to: 'mum', from: [490, 355], till: [500, 292] }], grandad: [null, { to: 'grandad', from: [935, 335], till: [920, 285] }],
        gran: [null, { to: 'gran', from: [725, 388], till: [720, 332] }], boy: [null, { to: 'boy', from: [280, 382], till: [300, 328] }],
      },
      faces: { mum: [1, 2], gran: [3, 4], boy: [5, 6], grandad: [7, 8], dog: [9, 10] },
      pose(t) {
        // They squeeze in for the picture, and the dog jumps right into it.
        const near = keys([0, 0], [1.6, 0], [2.6, 1], [4.4, 1], [5.6, -.35], [7, .1], [9, 0]), snap = keys([0, 0], [3.5, 0], [3.62, 1, 'hit'], [4.15, 0], [9, 0])
        const joy = (d) => laugh(t - d, 4.6, 6.6, 6, 1)
        const head = (much, d) => near(t - d) * much
        const dog = keys([0, 0], [.6, 0], [1, -9], [1.7, -7], [2.1, 8], [2.7, 6], [3.1, 2], [3.4, -9, 'hit'], [4, 7], [4.4, 0], [5, -6], [6.4, 5], [7.6, 0], [9, 0])
        const hops = [[1.9, 2.22, 26], [2.34, 2.7, 34], [3.2, 4.02, 172], [4.14, 4.42, 22]]
        const jump = hops.reduce((up, [from, to, high]) => { const x = (t - from) / (to - from); return x > 0 && x < 1 ? 4 * high * x * (1 - x) : up }, 0)
        const squash = keys([0, 0], [1.7, 0], [1.88, .1], [1.95, 0, 'hit'], [2.7, 0], [3.1, .2], [3.2, -.1, 'go'], [3.6, 0], [4.02, 0], [4.08, .15, 'hit'], [4.2, 0], [4.42, 0], [4.48, .08, 'hit'], [4.8, 0], [9, 0])(t)
        const eek = keys([0, 0], [3.35, 0], [3.55, 1, 'hit'], [4.3, .5], [5, 0], [9, 0])(t)
        return {
          boy: { turn: head(6, 0) - 5 * eek - 2.4 * joy(0), at: [head(6, 0) - 5 * eek, -5 * joy(0) - 5 * eek] }, mum: { turn: head(-5, .12) - 3 * eek + 2.2 * joy(.1), at: [-4 * eek, 4 * joy(.1) - 9 * eek] },
          gran: { turn: head(-6, .2) + 9 * eek + 2.4 * joy(.16), at: [head(-5, .2) + 9 * eek, 4 * joy(.16) - 4 * eek] }, grandad: { turn: head(-7, .08) + 3 * eek + 2.8 * joy(.05), at: [head(-9, .08), -5 * joy(.05)] },
          phone: { turn: keys([0, 0], [.8, -5], [1.8, 3.4], [2.6, 0], [3.45, 0], [3.6, 2, 'hit'], [4, 0], [5, -4], [6.6, 0], [9, 0])(t) + .5 * joy(0) },
          pup: { at: [0, -jump], size: [1 + .6 * squash, 1 - squash], turn: 5 * Math.sin(jump / 172 * Math.PI) }, dog: { turn: dog(t), at: [0, -3.5 * Math.abs(beats(t, 4.8, 8.4, 9, 1))] },
          star: { size: [snap(t) * 2, snap(t) * 2], turn: 50 * snap(t) },
          faces: {
            mum: { look: [-1.5 * near(t), 0], open: Math.min(blink(t, 1.2, 4.25, 8), shut(t, 4.9, 6.2)) }, gran: { look: [-1.5 * near(t), 0], open: Math.min(blink(t, .6, 4.2, 7.4), shut(t, 5, 6.4)) },
            boy: { look: [-2 * near(t), 0], open: Math.min(blink(t, 2, 4.3, 7.7), shut(t, 4.8, 6)) }, grandad: { look: [-1.5 * near(t), 0], open: Math.min(blink(t, .9, 4.2, 8.2), shut(t, 4.75, 6.3)) },
            dog: { look: [0, 0], open: blink(t, 1.7, 4.22, 6.9) },
          },
        }
      },
    },
    diary: {
      loop: 11, order: ['line1', 'line2', 'line3', 'shade', 'fore', 'hand'],
      bones: {
        head: [[215, 280]], curls: [[260, 120], 'head'], fore: [[86, 455]], slide: [[190, 466], 'fore'], hand: [[192, 468], 'slide'], shade: [[248, 498]],
        line1: [[275, 506]], line2: [[271, 518]], line3: [[284, 521]], curtain1: [[358, 248]], curtain2: [[584, 252]],
      },
      layers: {
        room: [], shade: ['shade'], fore: ['fore', { to: 'slide', from: [96, 456], till: [180, 466] }], hand: ['hand'], line1: ['line1'], line2: ['line2'], line3: ['line3'],
        curtain1: [null, { to: 'curtain1', from: [358, 250], till: [372, 350] }], curtain2: [null, { to: 'curtain2', from: [584, 256], till: [578, 380] }],
        head: [null, { to: 'head', from: [212, 292], till: [225, 252] }, { to: 'curls', from: [260, 160], till: [260, 60] }],
      },
      pose(t) {
        // He writes a line, runs out of words, taps his chin with the pencil, has it, and scribbles the rest down.
        const up = keys([0, 0], [2.3, 0], [3.2, 1, 'settle'], [5.75, 1], [6, 1.06], [6.45, 0, 'go'], [11, 0])
        const busy = (t > .25 && t < 1.95) || (t > 6.5 && t < 9.5) ? 1 : 0, quick = t > 6 ? .19 : .26
        const one = keys([0, 0], [.2, 0], [1.9, 1, 'even'], [11, 1]), two = keys([0, 0], [6.5, 0], [7.85, 1, 'even'], [11, 1]), three = keys([0, 0], [8.05, 0], [9.4, 1, 'even'], [11, 1])
        const X = keys([0, -24], [.2, -24], [1.9, 20, 'even'], [2.3, 22], [6.45, -28], [6.5, -28], [7.85, 32, 'even'], [8.05, -15], [9.4, 42, 'even'], [9.7, 42], [9.95, 50], [10.6, -24], [11, -24])
        const Y = keys([0, 11], [.2, 11], [1.9, -7, 'even'], [2.3, -10], [6.45, 23], [6.5, 23], [7.85, -3, 'even'], [8.05, 26], [9.4, 3, 'even'], [9.62, -16], [9.74, 4, 'go'], [9.9, -8, 'hit'], [10.6, -4], [11, 11])
        const tap = Math.abs(beats(t, 3.4, 5.1, 2, 1)), aha = keys([0, 0], [5.45, 0], [5.6, 1, 'hit'], [6.3, .6], [7, 0], [11, 0])
        const nod = keys([0, 0], [1.9, 2], [2.5, 1], [3.2, -8, 'settle'], [4.3, -5], [5.3, -9], [5.45, -8], [5.62, -1, 'hit'], [6.1, -3], [6.6, 4], [8, 2], [9.4, 5], [10.1, -4, 'settle'], [11, 0])
        const fade = keys([0, 1], [9.9, 1], [10.6, 0], [11, 0])(t), grow = (f) => { const k = t > 9.9 ? fade : f(t); return { size: [k, k] } }
        const wind = (s) => keys([0, 0], [3, 0], [3.9, 1], [4.6, .45], [5.3, .9], [6.6, 0], [11, 0])(s), blow = wave(t, 3.7, .25) + .25
        const jot = busy * Math.sin(t / quick * 2 * Math.PI)
        return {
          fore: { turn: -60 * up(t) }, slide: { at: [(1 - up(t)) * X(t) + 24 * up(t), (1 - up(t)) * (Y(t) + 2.4 * jot) + 2 * up(t)] },
          hand: { turn: 87 * up(t) - 7 * tap + 1.8 * jot }, shade: { size: up(t) > .06 ? [0, 0] : [1, 1] },
          line1: grow(one), line2: grow(two), line3: grow(three),
          head: { turn: nod(t) + .35 * jot, at: [keys([0, 0], [3.2, -3], [5.4, -4], [5.6, 2, 'hit'], [6.6, 5], [9.4, 5], [10.2, 0], [11, 0])(t), -7 * aha(t) + keys([0, 0], [1.9, 3], [3.2, -5], [5.4, -4], [6.6, 5], [9.4, 5], [10.1, -4], [11, 0])(t)] },
          curls: { turn: 2.2 * (later(nod, .14)(t) - nod(t)) + 1.5 * wind(t) * Math.sin(t * 5), size: [1, 1 + .03 * aha(t)] },
          curtain1: { turn: -5.5 * wind(t) - 2.2 * blow + 1.5 * wind(t) * Math.sin(t * 6) }, curtain2: { turn: 7 * wind(t) + 2.4 * blow - 1.6 * wind(t) * Math.sin(t * 5.4 + 1) },
          look: [keys([0, 0], [1.9, 2.5], [2.6, 2], [3.2, -3], [4.2, 3], [5.4, 3], [5.6, 0], [6.4, 1], [7.85, 3], [8.05, 0], [9.4, 3], [10.2, 1], [11, 0])(t), keys([0, 2.5], [1.9, 2], [2.6, 1], [3.2, -5], [5.5, -5.5], [5.9, -2], [6.4, 3], [9.4, 2.5], [10.2, 0], [11, 2.5])(t)],
          open: Math.min(blink(t, 1.2, 2.55, 4.4, 5.5, 7.95), shut(t, 9.95, 10.6)), brows: keys([0, 0], [2.4, 0], [3.2, 4], [5.45, 5], [5.6, -14, 'hit'], [6.3, -7], [6.9, 2], [9.4, 2], [10, -5], [11, 0])(t),
          grin: keys([0, 0], [2.4, 0], [3.1, -2], [5.45, -2], [5.65, 1.3], [7, .4], [9.6, .4], [10.1, 1.1], [11, 0])(t),
        }
      },
    },
    quiet: {
      loop: 12, order: ['cat', 'paper', 'far', 'near'],
      bones: { chest: [[230, 372]], head: [[246, 176], 'chest'], paper: [[373, 365]], near: [[215, 350]], far: [[425, 285]], cat: [[215, 690]], puss: [[222, 655], 'cat'] },
      layers: {
        room: [], collar: ['chest'], paper: ['paper'], near: ['near'], far: ['far'],
        jumper: [null, { to: 'chest', from: [230, 372], till: [230, 230] }, { to: 'near', along: [[190, 335], [225, 352]], against: [[140, 270], [270, 290]], soft: 26 }, { to: 'far', along: [[405, 278], [430, 292]], against: [[355, 232], [340, 290]], soft: 22 }],
        head: ['chest', { to: 'head', from: [246, 180], till: [246, 146] }], cat: ['cat', { to: 'puss', from: [205, 640], till: [245, 600] }],
      },
      pose(t) {
        // He nods off over the paper and starts up. The paper flies in the air and comes down on his face, so he sleeps on under it, till a snore blows it off.
        const [JOLT, LAND, SNORE, BACK] = [3.1, 4.05, 9, 9.75]
        const awake = keys([0, 0], [JOLT, 0], [JOLT + .1, 1, 'hit'], [5, 1], [6, 0], [12, 0])(t)
        const breath = (.5 - .5 * Math.cos(t / 3 * 2 * Math.PI)) * (1 - awake) * (1 + .8 * keys([0, 0], [7.4, 0], [8.8, 1], [SNORE, 1], [9.3, 0], [12, 0])(t))
        const start = keys([0, 0], [JOLT, 0], [JOLT + .14, 1, 'hit'], [LAND, .55], [LAND + .1, -.4, 'hit'], [LAND + .7, 0, 'spring'], [12, 0])(t)
        const nod = keys([0, 3], [1.1, 4], [2, 9], [2.6, 11], [JOLT, 21, 'go'], [JOLT + .16, -11, 'hit'], [LAND, -8], [LAND + .12, 3, 'hit'], [4.8, -3, 'settle'], [6.2, 4], [8.2, 3], [SNORE, -4], [9.2, 5, 'hit'], [10.2, 1, 'settle'], [12, 3])
        const chest = { at: [0, -9 * start], size: [1 + .008 * breath, 1 + .035 * breath] }
        const head = { turn: nod(t), at: [0, Math.max(0, nod(t)) * .5 - 4 * Math.max(0, start)] }
        // The paper: in his lap, in the air, on his face, and down again.
        const lap = { at: [373, 365 - 2 * breath + keys([0, 0], [BACK, 0], [BACK + .09, 8, 'hit'], [BACK + .7, 0, 'spring'], [12, 0])(t)], turn: keys([0, 0], [BACK, 0], [BACK + .09, -4, 'hit'], [BACK + .7, 0, 'spring'], [12, 0])(t) }
        const on = carry([246, 100], [[230, 372], chest], [[246, 176], head]), puff = (t > 5.6 ? breath : 0)
        const face = { at: [on.at[0], on.at[1] - 7 * puff], turn: on.turn * .8 + 14 }
        let paper = lap
        if (t >= JOLT + .04 && t < LAND) { const x = (t - JOLT - .04) / (LAND - JOLT - .04); paper = { at: arc([373, 356], [246, 98], 150, x), turn: mix(0, 374, x) } }
        else if (t >= LAND && t < SNORE) paper = face
        else if (t >= SNORE && t < BACK) { const x = (t - SNORE) / (BACK - SNORE); paper = { at: arc([246, 90], [373, 365], 46, x), turn: mix(16, 0, x) + 24 * Math.sin(x * Math.PI) } }
        const press = t > LAND && t < SNORE ? 1 - .06 * puff : 1
        const hands = keys([0, 0], [JOLT, 0], [JOLT + .14, -26, 'hit'], [3.6, -20], [LAND, -16], [4.7, 0], [8.95, 0], [9.2, -8, 'hit'], [BACK - .05, -18], [BACK + .12, 4, 'go'], [10.4, 0, 'settle'], [12, 0])(t)
        const purr = .5 - .5 * Math.cos(t / 2.4 * 2 * Math.PI), wake = keys([0, 0], [JOLT + .1, 0], [JOLT + .26, 1, 'hit'], [4.6, .85], [5.6, 0], [SNORE + .05, 0], [SNORE + .2, .6, 'hit'], [10.2, 0], [12, 0])(t)
        return {
          chest, head, paper: { at: [paper.at[0] - 373, paper.at[1] - 365], turn: paper.turn, size: [press, press] },
          near: { at: [hands * .25, hands - 2 * breath], turn: -.35 * hands }, far: { at: [-.2 * hands, hands * .8 - 1.5 * breath], turn: .5 * hands },
          cat: { size: [1 + .004 * purr, 1 + .025 * purr], at: [0, -7 * keys([0, 0], [JOLT + .08, 0], [JOLT + .2, 1, 'hit'], [JOLT + .38, 0, 'go'], [12, 0])(t)] },
          puss: { turn: 9 * wake + .9 * purr + beats(t, 3.8, 4.4, 3, 2.5), at: [0, -13 * wake] },
          look: [keys([0, 0], [JOLT, 2], [3.5, 5], [LAND, 1], [12, 0])(t), keys([0, 0], [JOLT + .1, 0], [3.4, -6], [3.75, -6], [LAND, 2], [12, 0])(t)],
          open: t > JOLT + .03 && t < 4.6 ? 1.12 : .1, brows: keys([0, 0], [JOLT, 2], [JOLT + .14, -15, 'hit'], [LAND, -12], [5, 0], [9.2, 0], [9.4, -5], [10.3, 0], [12, 0])(t),
          grin: keys([0, .3], [2.4, 0], [JOLT, 0], [JOLT + .1, -3, 'hit'], [LAND, -2.4], [6, 0], [SNORE, 0], [9.9, 1.2], [12, .3])(t),
        }
      },
    },
    jet: {
      loop: 9.5,
      bones: { plane: [[627, 655]] }, layers: { plane: ['plane'] },
      pose(t) {
        // It flies along, dips its nose, and goes once round before it carries on.
        const round = keys([0, 0], [3, 0], [5.6, 1], [9.5, 1])(t) * 2 * Math.PI, R = 165, away = Math.sin(round / 2) ** 1.4
        const x = R * (-.45 + .45 * Math.cos(round) + .89 * Math.sin(round)), y = R * (-.89 + .89 * Math.cos(round) - .45 * Math.sin(round))
        const nose = keys([0, 0], [2.2, 0], [2.85, 11], [3.4, -6], [4.2, 0], [5.4, -4], [6, 7, 'settle'], [7, 0], [9.5, 0])(t), sway = beats(t, 6.4, 9.3, 3, 1)
        const size = (1 - .5 * away) * keys([0, 1], [2.2, 1], [2.85, .96], [5.4, 1], [5.9, 1.06, 'hit'], [6.8, 1], [9.5, 1])(t)
        return { plane: {
          turn: nose - round * 180 / Math.PI + wave(t, 9.5 / 3, 1.6) + 4 * sway, size: [size, size * (1 - .05 * Math.abs(sway))],
          at: [x + wave(t, 9.5 / 2, 10) + keys([0, 0], [2.2, 0], [2.85, -46], [3.6, 0], [5.4, 0], [6, 38, 'hit'], [7.4, 0], [9.5, 0])(t), y + 100 * away + wave(t, 9.5 / 4, 13) + keys([0, 0], [2.2, 0], [2.85, 48], [3.6, 0], [9.5, 0])(t)],
        } }
      },
    },
    /* The Features page. */
    press: {
      loop: 8,
      bones: { head: [[500, 490]], bun: [[530, 130], 'head'], hand: [[400, 760]], button: [[230, 800]] },
      layers: {
        body: [], pad: [], button: ['button'], hand: ['hand'],
        head: [null, { to: 'head', from: [478, 525], till: [462, 440] }, { to: 'bun', from: [520, 150], till: [530, 30] }],
      },
      pose(t) {
        // Looks, lifts the finger, presses, and is pleased.
        const lift = keys([0, 0], [1.4, 0], [2, 1], [2.25, 1], [2.45, 0], [5.2, 0], [5.6, .5], [5.85, 0], [6.05, .5], [6.3, 0], [8, 0])
        const push = keys([0, 0], [2.4, 0], [2.55, 1], [3, 0], [5.8, 0], [5.92, .7], [6.05, 0], [6.25, 0], [6.37, .7], [6.7, 0], [8, 0])
        const nod = keys([0, 0], [1.4, -2], [2.5, -3.5], [3.1, 3, 'settle'], [4.8, 2], [6.2, -2], [8, 0]), joy = laugh(t, 3.1, 4.7, 5, 1)
        return {
          head: { turn: nod(t) + 1.4 * joy, at: [0, keys([0, 0], [2.4, 0], [2.7, 7], [3.2, -3], [4.8, 0], [8, 0])(t) - 3 * joy] },
          bun: { turn: 1.6 * (later(nod, .15)(t) - nod(t)) + 1.4 * laugh(t - .08, 3.1, 4.7, 5, 1), size: [1, 1 + .02 * joy] },
          hand: { at: [0, -26 * lift(t) + 8 * push(t)], turn: 2 * lift(t) }, button: { at: [0, 8 * push(t)] },
          look: [keys([0, 0], [1.4, 0], [3, 0], [3.4, 5], [4.8, 4], [5.4, -1], [8, 0])(t), keys([0, 1], [2.6, 3], [3.2, -2], [4.8, -1], [5.6, 3], [8, 1])(t)],
          open: Math.min(blink(t, .7, 2.5, 5.3, 7.3), shut(t, 3.4, 4.5)), brows: keys([0, 0], [1.9, 5], [2.5, 6], [3, -10], [4.8, -5], [6, 2], [8, 0])(t), grin: keys([0, 0], [2.6, 0], [3.1, 1], [4.8, .6], [8, 0])(t),
        }
      },
    },
    comfort: {
      loop: 10,
      bones: { mum: [[300, 385]], boy: [[565, 405]], hand: [[640, 356]] },
      layers: {
        body: [], hand: ['hand'], boy: [null, { to: 'boy', from: [565, 408], till: [545, 335] }], mum: [null, { to: 'mum', from: [292, 388], till: [310, 305] }],
        brow1: ['mum'], brow2: ['mum'], brow3: ['boy'], brow4: ['boy'], eye1: ['mum'], eye2: ['mum'], eye3: ['boy'], eye4: ['boy'], lid1: ['mum'], lid2: ['mum'], lid3: ['boy'], lid4: ['boy'],
      },
      faces: { mum: [1, 2], boy: [3, 4] },
      pose(t) {
        const near = keys([0, 0], [1.6, 0], [2.8, 1], [6.4, .8], [8, 0], [10, 0]), sigh = keys([0, 0], [.6, 0], [1.5, -1], [2.6, 1], [5, .8], [6.4, -.6], [8.4, -.2], [10, 0])
        const pat = Math.abs(beats(t, 2.8, 6.2, 3, 1))
        return {
          mum: { turn: 3.2 * near(t) + wave(t, 5, .4), at: [3 * near(t), 2 * near(t)] }, boy: { turn: -2.6 * sigh(t), at: [-1.5 * near(t), 5 * sigh(t)] },
          hand: { turn: -7 * pat, at: [0, -1.5 * pat] },
          faces: {
            mum: { look: [keys([0, 0], [1.4, 3], [6.6, 2.5], [8, 0], [10, 0])(t), .8], open: Math.min(blink(t, .9, 5.9, 8.8), shut(t, 3.4, 5)), brows: keys([0, 0], [2.4, -5], [6, -3], [8, 0], [10, 0])(t) },
            boy: { look: [keys([0, 0], [5.2, 0], [5.8, -3.5], [7.6, -3], [8.6, 0], [10, 0])(t), keys([0, 0], [2.6, 1], [5.2, 1], [5.8, -1.5], [7.6, -1], [10, 0])(t)], open: Math.min(blink(t, 2, 5.4, 8.1), shut(t, 2.6, 3.8)), brows: keys([0, 0], [1.4, -5], [3, 2], [5.8, -8], [7.6, -6], [10, 0])(t) },
          },
        }
      },
    },
    nan: {
      loop: 10,
      bones: { nan: [[440, 400]], girl: [[585, 260]], phone: [[330, 720]] },
      layers: {
        body: [], phone: ['phone'], nan: [null, { to: 'nan', from: [442, 412], till: [428, 325] }], girl: [null, { to: 'girl', from: [588, 285], till: [580, 210] }],
        brow3: ['girl'], brow4: ['girl'], mouth1: ['nan'], mouth2: ['girl'], eye1: ['nan'], eye2: ['nan'], eye3: ['girl'], eye4: ['girl'], lid1: ['nan'], lid2: ['nan'], lid3: ['girl'], lid4: ['girl'],
      },
      faces: { nan: [1, 2], girl: [3, 4] },
      pose(t) {
        const sway = (s) => wave(s, 5, 1), laughs = (d) => laugh(t - d, 3.4, 5.4, 6, 1), type = beats(t, .6, 2.6, 7, 1) + beats(t, 7, 8.8, 6, 1)
        const nan = keys([0, 0], [2.6, -1.5], [3.3, 2.5], [5.4, 2], [6.8, -2.5], [8.8, -2], [10, 0]), girl = keys([0, 0], [1.6, -3], [3.2, -4], [5.4, 1.5], [7, 2], [8.6, -1.5], [10, 0])
        return {
          nan: { turn: nan(t) + .7 * sway(t) - 1.1 * laughs(0), at: [0, 2.5 * laughs(0)] }, girl: { turn: girl(t) + .7 * sway(t - .3) + 1.4 * laughs(.1), at: [0, -3 * laughs(.1)] },
          phone: { turn: .5 * type, at: [0, -4 * Math.abs(type) + wave(t, 3.4, 1.2) - 3 * laughs(0)] },
          faces: {
            nan: { look: [keys([0, 0], [2.8, -1], [3.4, 5], [5.4, 4], [6.6, -2], [10, 0])(t), keys([0, 2], [2.8, 2], [3.4, 0], [5.4, 0], [6.6, 3], [10, 2])(t)], open: Math.min(blink(t, 1.2, 3.2, 6.4, 8.9), shut(t, 3.8, 5.2)), grin: keys([0, 0], [3, 0], [3.6, 1], [5.4, .7], [7, 0], [10, 0])(t) },
            girl: { look: [keys([0, -3], [2.8, -4], [5.4, -2], [7, 0], [10, -3])(t), keys([0, 3], [2.8, 4], [3.6, 1], [5.6, 1], [7, 4], [10, 3])(t)], open: Math.min(blink(t, .8, 2.9, 7.3), shut(t, 3.7, 5)), brows: keys([0, 0], [2.8, -3], [3.3, -9], [5.4, -4], [7, 0], [10, 0])(t), grin: keys([0, 0], [2.8, 0], [3.4, 1], [5.4, .8], [7, 0], [10, 0])(t) },
          },
        }
      },
    },
    commute: {
      loop: 9,
      bones: { all: [[500, 800]], head: [[480, 355], 'all'], phone: [[330, 720], 'all'] },
      layers: { body: [], phone: ['phone'], head: ['all', { to: 'head', from: [482, 362], till: [470, 290] }] },
      pose(t) {
        // The train rocks a little, and somebody writes something funny.
        const nod = keys([0, 0], [1.3, -2.5], [3, -2], [3.6, 3.5, 'settle'], [5.4, 2.5], [6.6, -2], [9, 0]), joy = laugh(t, 3.8, 5.4, 5, 1), type = beats(t, 6, 8.2, 8, 1)
        return {
          all: { at: [0, wave(t, .75, .7)] }, head: { turn: nod(t) + wave(t, 3, .5) - 1.5 * joy, at: [keys([0, 0], [3, 0], [3.7, 5], [5.4, 4], [6.6, 0], [9, 0])(t), -4 * joy + keys([0, 0], [1.3, 4], [3, 4], [3.6, -3], [5.4, 0], [6.6, 4], [9, 0])(t)] },
          phone: { turn: .5 * type + wave(t, 3, .35), at: [1.5 * type, -4 * Math.abs(type) + keys([0, 0], [3.1, 0], [3.4, -9], [4.2, -3], [6, 0], [9, 0])(t) - 4 * joy] },
          look: [keys([0, -1], [1.3, -4], [3, -4], [3.7, 1], [5.4, 0], [6.4, -4], [9, -1])(t), keys([0, 1], [1.3, 5], [3, 5], [3.7, 0], [5.4, 0], [6.4, 5], [9, 1])(t)],
          open: Math.min(blink(t, 1, 3.3, 6.2, 8.3), shut(t, 4, 5.2)), brows: keys([0, 0], [3.1, 1], [3.5, -11], [5.4, -5], [6.8, 3], [9, 0])(t), grin: keys([0, 0], [3.2, 0], [3.7, 1], [5.4, .7], [6.8, 0], [9, 0])(t),
        }
      },
    },
    scan: {
      loop: 9,
      bones: { head: [[710, 355]], phone: [[730, 640]], star: [[584, 494], 'phone'] },
      layers: { body: [], phone: ['phone'], head: [null, { to: 'head', from: [712, 366], till: [690, 290] }], star: ['star'] },
      pose(t) {
        // Moves back and forth until the whole letter is in the picture.
        const aim = keys([0, 0], [1, -1], [2, .8], [2.9, 0], [4.8, 0], [6, -.4], [9, 0]), snap = keys([0, 0], [3.5, 0], [3.62, 1, 'hit'], [4.15, 0], [9, 0])
        const nod = keys([0, 0], [1, -3.5], [2, 2], [3, -2], [3.9, -1], [4.5, 3.5, 'settle'], [6.6, 2], [9, 0])
        return {
          phone: { at: [10 * aim(t), keys([0, 0], [1, 8], [2, -14], [2.9, -6], [3.5, -6], [3.6, -3], [3.9, -6], [5.4, 0], [9, 0])(t)], turn: -1.6 * aim(t) },
          head: { turn: nod(t), at: [keys([0, 0], [1, -5], [2, 2], [3, -5], [4.4, 0], [9, 0])(t), keys([0, 0], [1, 5], [2, -2], [3, 6], [4.4, -3], [6, 0], [9, 0])(t)] },
          star: { size: [1.5 * snap(t), 1.5 * snap(t)], turn: 50 * snap(t) },
          look: [keys([0, 0], [1, -3], [2, -1], [3.4, -3], [4.5, 3], [6.4, 3], [7.4, 0], [9, 0])(t), keys([0, 1], [1, 4], [3.6, 4], [4.5, -1], [6.4, -1], [9, 1])(t)],
          open: Math.min(blink(t, .6, 2.5, 4.2, 8), shut(t, 4.9, 6)), grin: keys([0, 0], [4, 0], [4.6, 1], [6.4, .8], [7.6, 0], [9, 0])(t),
        }
      },
    },
    clock: {
      loop: 8,
      bones: { pendulum: [[152, 255]], head: [[382, 255]], arm: [[318, 372]], hand: [[258, 335], 'arm'] },
      layers: { body: [], pendulum: ['pendulum'], hand: [null, { to: 'arm', from: [310, 356], till: [288, 350] }, { to: 'hand', from: [268, 338], till: [240, 325] }], head: [null, { to: 'head', from: [378, 258], till: [366, 226] }] },
      unit: .55,
      pose(t) {
        const wind = keys([0, 0], [.8, 0], [1.15, 1], [1.5, 0], [1.85, 1], [2.2, 0], [2.55, 1], [2.95, 0], [8, 0]), nod = keys([0, 0], [.8, -2.5], [2.9, -2], [3.6, 3], [5, 2.5], [6, 4], [7, 2], [8, 0])
        return {
          pendulum: { turn: -2.4 + wave(t, 2, 2.6) }, head: { turn: nod(t), at: [0, keys([0, 0], [.8, 2], [2.9, 2], [3.6, -2], [6.5, -1], [8, 0])(t)] },
          arm: { turn: 2.2 * wind(t) }, hand: { turn: -9 * wind(t) },
          look: [keys([0, -1], [3, -2], [3.6, -4], [6.6, -3], [8, -1])(t), keys([0, 3], [3, 4], [3.6, -4], [6.4, -4], [7.2, 1], [8, 3])(t)],
          open: Math.min(blink(t, .5, 3.2, 7), shut(t, 4.9, 6)), grin: keys([0, 0], [3.2, 0], [4, 1], [6.4, .8], [8, 0])(t),
        }
      },
    },
    invite: {
      loop: 9,
      bones: { head: [[205, 345]], curls: [[250, 110], 'head'], letter: [[215, 590]], star: [[484, 362], 'letter'] },
      layers: {
        body: [], letter: [null, { to: 'letter', from: [250, 588], till: [292, 540] }], star: ['star'],
        head: [null, { to: 'head', from: [205, 362], till: [225, 290] }, { to: 'curls', from: [240, 150], till: [240, 0] }],
      },
      pose(t) {
        const show = keys([0, 0], [1.2, 1.5], [1.9, -5, 'settle'], [4.6, -4], [6, 1], [9, 0]), nod = keys([0, 0], [1.2, 3], [2, -4, 'settle'], [4.6, -3], [6, 3], [9, 0]), joy = laugh(t, 2.4, 4.2, 5, 1)
        const shine = (from) => Math.sin(clamp((t - from) / .9) * Math.PI) * .8
        return {
          letter: { turn: show(t) + .5 * joy }, head: { turn: nod(t) - 1.5 * joy, at: [keys([0, 0], [1.2, 3], [2, -2], [4.6, 0], [9, 0])(t), -4 * joy] }, curls: { turn: 1.3 * (nod(t) - later(nod, .13)(t)) },
          star: { size: [shine(2) + shine(6.6), shine(2) + shine(6.6)], turn: 40 * (shine(2) + shine(6.6)) },
          look: [keys([0, 3], [1.2, 5], [2, -1], [4.6, 0], [5.4, 5], [8, 4], [9, 3])(t), keys([0, 2], [1.2, 4], [2, -1], [4.6, 0], [5.4, 4], [8, 3], [9, 2])(t)],
          open: Math.min(blink(t, .7, 1.8, 5.1, 7.6), shut(t, 2.7, 3.9)), brows: keys([0, 0], [1.2, 2], [1.9, -9], [4.6, -4], [6, 0], [9, 0])(t), grin: keys([0, 0], [1.8, 0], [2.4, 1], [4.6, .7], [6, 0], [9, 0])(t),
        }
      },
    },
    train: {
      loop: 12,
      bones: { head: [[330, 520]], lamp1: [[545, 260]], lamp2: [[545, 260]], lamp3: [[545, 260]] },
      layers: { room: [], arm: [null, { to: 'head', from: [400, 500], till: [385, 330] }], head: [null, { to: 'head', from: [270, 358], till: [285, 290] }], lamp1: ['lamp1'], lamp2: ['lamp2'], lamp3: ['lamp3'] },
      order: ['arm', 'head', 'brow1', 'mouth', 'eye1', 'eye2', 'lid1', 'lid2'],
      pose(t) {
        // Lights go by outside, and the eyes follow one now and then.
        const pass = (every, from, y) => { const x = ((t + from) % every) / 2.2, k = Math.sin(clamp(x) * Math.PI) ** .4 * (x < 1); return { at: [130 - 250 * clamp(x), y], size: [k, k] } }
        const follow = keys([0, 3], [1, 3.5], [1.9, -1], [2.3, 3], [5.2, 3.5], [6.2, -1], [6.7, 2], [9, 2], [9.6, 0], [11, 0], [12, 3])
        return {
          lamp1: pass(4, 3.4, -70), lamp2: pass(3, 1.2, 20), lamp3: pass(6, 0, 95),
          head: { turn: keys([0, 0], [2.6, .9], [5.4, -.7], [8.6, 1], [12, 0])(t), at: [wave(t, 1.5, .5), wave(t, .75, .8)] },
          look: [follow(t), keys([0, 0], [4, -1.5], [8, 0], [12, 0])(t)], open: Math.min(blink(t, 2.1, 6.4, 11.4), shut(t, 9.3, 10.8)), brows: keys([0, 0], [4, -4], [8, 0], [12, 0])(t), grin: keys([0, 0], [6.6, 0], [8, .8], [10.8, .6], [12, 0])(t),
        }
      },
    },
  }

  /* One WebGL canvas out of sight draws everybody. Each picture gets a plain canvas with a copy. */
  const studio = document.createElement('canvas')
  const gl = still.matches ? null : studio.getContext('webgl2', { premultipliedAlpha: true, antialias: false })
  const program = gl && (() => {
    const shader = (type, text) => {
      const s = gl.createShader(type)
      gl.shaderSource(s, text)
      gl.compileShader(s)
      return s
    }
    const p = gl.createProgram()
    gl.attachShader(p, shader(gl.VERTEX_SHADER, `#version 300 es
      in vec4 v; uniform vec2 room; uniform float pad; out vec2 uv;
      void main() { uv = v.zw; vec2 q = (v.xy + pad) / room * 2. - 1.; gl_Position = vec4(q.x, -q.y, 0, 1); }`))
    gl.attachShader(p, shader(gl.FRAGMENT_SHADER, `#version 300 es
      precision mediump float; in vec2 uv; uniform sampler2D sheet; uniform float seen; out vec4 c;
      void main() { c = texture(sheet, uv, -.6) * seen; }`))
    gl.linkProgram(p)
    if (!gl.getProgramParameter(p, gl.LINK_STATUS)) return null
    gl.useProgram(p)
    gl.enable(gl.BLEND)
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA)
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer())
    gl.enableVertexAttribArray(gl.getAttribLocation(p, 'v'))
    gl.vertexAttribPointer(gl.getAttribLocation(p, 'v'), 4, gl.FLOAT, false, 0, 0)
    return Object.assign(p, { room: gl.getUniformLocation(p, 'room'), pad: gl.getUniformLocation(p, 'pad'), seen: gl.getUniformLocation(p, 'seen') })
  })()

  const away = ([x, y], [[ax, ay], [bx, by]]) => {
    const k = clamp(((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2))
    return Math.hypot(x - mix(ax, bx, k), y - mix(ay, by, k))
  }
  function weight(point, { from, till, along, against, soft, outside, much = 1 }) {
    let w
    if (along) w = clamp((away(point, against) - away(point, along)) / (2 * soft) + .5)
    else {
      const dx = till[0] - from[0], dy = till[1] - from[1]
      w = clamp(((point[0] - from[0]) * dx + (point[1] - from[1]) * dy) / (dx * dx + dy * dy))
    }
    // The face inside this circle keeps its shape, only the hair round it swings.
    if (outside) w *= clamp((Math.hypot(point[0] - outside[0], point[1] - outside[1]) - outside[2]) / 60)
    return smooth(w) * much
  }

  function mesh(name, [sx, sy, w, h, x, y], [sw, sh], [bone, ...bends]) {
    const nx = bends.length ? Math.ceil(w / 24) : 1, ny = bends.length ? Math.ceil(h / 24) : 1
    const points = [], order = []
    for (let j = 0; j <= ny; j++) for (let i = 0; i <= nx; i++) {
      const px = x + w * i / nx, py = y + h * j / ny
      points.push([px, py, (sx + w * i / nx) / sw, (sy + h * j / ny) / sh, bends.map((b) => weight([px, py], b))])
    }
    for (let j = 0; j < ny; j++) for (let i = 0; i < nx; i++) {
      const a = j * (nx + 1) + i, b = a + 1, c = a + nx + 1, d = c + 1
      order.push(a, b, c, b, d, c)
    }
    return { name, bone, bends, points, order, box: [x, y, w, h], data: new Float32Array(order.length * 4) }
  }

  const REST = [1, 0, 0, 1, 0, 0]
  const times = (m, n) => [m[0] * n[0] + m[2] * n[1], m[1] * n[0] + m[3] * n[1], m[0] * n[2] + m[2] * n[3], m[1] * n[2] + m[3] * n[3], m[0] * n[4] + m[2] * n[5] + m[4], m[1] * n[4] + m[3] * n[5] + m[5]]
  const about = ([x, y], { turn = 0, at = [0, 0], size = [1, 1] } = {}) => {
    const c = Math.cos(turn * Math.PI / 180), s = Math.sin(turn * Math.PI / 180), a = c * size[0], b = s * size[0], d = -s * size[1], e = c * size[1]
    return [a, b, d, e, x + at[0] - a * x - d * y, y + at[1] - b * x - e * y]
  }

  function draw(actor, time) {
    const { role, layers, size, canvas, pen, sheet } = actor
    const t = time % role.loop, pose = role.pose(t), bones = {}
    for (const [name, [joint, on]] of Object.entries(role.bones)) bones[name] = times(on ? bones[on] : REST, about(joint, pose[name]))
    const W = canvas.width, H = canvas.height
    if (studio.width < W || studio.height < H) {
      studio.width = Math.max(studio.width, W)
      studio.height = Math.max(studio.height, H)
    }
    gl.viewport(0, studio.height - H, W, H)
    gl.clearColor(0, 0, 0, 0)
    gl.clear(gl.COLOR_BUFFER_BIT)
    gl.bindTexture(gl.TEXTURE_2D, sheet)
    gl.uniform2f(program.room, size[0] + 2 * PAD, size[1] + 2 * PAD)
    gl.uniform1f(program.pad, PAD)
    for (const layer of layers) {
      const { part, side, who, points, order, data, bends, box } = layer
      let base = layer.bone ? bones[layer.bone] : REST
      if (part) {
        // Eyes, brows and mouth slide a little over the face, which makes the head look round.
        const { look = [0, 0], open = 1, brows = 0, grin = 0, cheer = 0 } = who ? pose.faces[who] : pose
        if ((part === 'eye' && open < .16) || (part === 'lid' && open >= .16)) continue
        const joint = [box[0] + box[2] / 2, box[1] + box[3] / 2], k = actor.unit
        const own = part === 'eye' ? { at: [look[0] * k, look[1] * k], size: [1, open] }
          : part === 'lid' ? { at: [look[0] * k * .5, 0] }
          : part === 'brow' ? { at: [look[0] * k * .6, brows * k + look[1] * k * .4], turn: brows * -.25 * side }
          : { at: [look[0] * k * .7, look[1] * k * .5], size: [1 + .13 * grin + .2 * cheer, (1 + .28 * grin) * (1 - 2.1 * cheer)] }
        base = times(base, about(joint, own))
      }
      const to = bends.map((b) => bones[b.to])
      const moved = points.map(([x, y, , , w]) => {
        let X = base[0] * x + base[2] * y + base[4], Y = base[1] * x + base[3] * y + base[5]
        for (let i = 0; i < to.length; i++) if (w[i]) {
          const m = to[i]
          X = mix(X, m[0] * x + m[2] * y + m[4], w[i])
          Y = mix(Y, m[1] * x + m[3] * y + m[5], w[i])
        }
        return [X, Y]
      })
      order.forEach((p, i) => {
        data[4 * i] = moved[p][0]
        data[4 * i + 1] = moved[p][1]
        data[4 * i + 2] = points[p][2]
        data[4 * i + 3] = points[p][3]
      })
      gl.uniform1f(program.seen, pose[layer.bone]?.seen ?? 1)
      gl.bufferData(gl.ARRAY_BUFFER, data, gl.STREAM_DRAW)
      gl.drawArrays(gl.TRIANGLES, 0, order.length)
    }
    pen.clearRect(0, 0, W, H)
    pen.drawImage(studio, 0, 0, W, H, 0, 0, W, H)
  }

  async function enter(actor) {
    const { box, img, name } = actor, role = cast[name]
    const [rig, picture] = await Promise.all([
      fetch(`people/${name}.puppet.json`).then((r) => r.json()),
      fetch(`people/${name}.webp`).then((r) => r.blob()).then((b) => createImageBitmap(b, { premultiplyAlpha: 'premultiply' })),
    ])
    const sheet = gl.createTexture()
    gl.bindTexture(gl.TEXTURE_2D, sheet)
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, picture)
    gl.generateMipmap(gl.TEXTURE_2D)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE)
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE)
    const whose = (n) => Object.entries(role.faces ?? {}).find(([, eyes]) => eyes.includes(n))?.[0]
    const layers = Object.entries(rig.layers).map(([key, place]) => {
      const [, part, n] = key.match(/^(eye|lid|brow|mouth)(\d*)$/) ?? []
      const who = part && role.faces ? (part === 'mouth' ? role.layers[key][0] : whose(+n)) : undefined
      return { ...mesh(key, place, rig.sheet, role.layers[key] ?? [who ?? 'head']), part, who, side: n % 2 ? 1 : -1 }
    })
    const last = role.order ?? []
    layers.sort((a, b) => last.indexOf(a.name) - last.indexOf(b.name))
    const canvas = document.createElement('canvas'), [w, h] = rig.size
    canvas.setAttribute('aria-hidden', 'true')
    Object.assign(canvas.style, { left: `${-PAD / w * 100}%`, top: `${-PAD / h * 100}%`, width: `${(w + 2 * PAD) / w * 100}%`, height: `${(h + 2 * PAD) / h * 100}%` })
    Object.assign(actor, { role, layers, size: rig.size, sheet, canvas, pen: canvas.getContext('2d'), unit: role.unit ?? (role.faces ? .55 : Math.min(1, w / 850)) })
    fit(actor)
    draw(actor, 0)
    box.append(canvas)
    box.classList.add('on')
  }
  function fit(actor) {
    if (!actor.canvas) return
    const [w, h] = actor.size, wide = Math.min((w + 2 * PAD) * 1.25, actor.box.clientWidth * (w + 2 * PAD) / w * Math.min(2, devicePixelRatio))
    if (wide < 2) return
    actor.canvas.width = Math.round(wide)
    actor.canvas.height = Math.round(wide * (h + 2 * PAD) / (w + 2 * PAD))
    draw(actor, actor.time ?? 0)
  }

  const actors = new Map(), seen = new Set()
  let frame = 0, last = 0
  function run(now) {
    frame = seen.size ? requestAnimationFrame(run) : 0
    if (now - last < 15) return
    const step = Math.min(.05, (now - last) / 1000)
    last = now
    for (const actor of seen) {
      if (!actor.canvas) continue
      // What you scroll to starts from the beginning.
      if (+getComputedStyle(actor.box).opacity < .01) { actor.time = 0; continue }
      actor.time = (actor.time ?? 0) + step
      draw(actor, actor.time)
    }
  }
  if (program) {
    const near = new IntersectionObserver((list) => list.forEach(({ target, isIntersecting }) => {
      if (!isIntersecting) return
      near.unobserve(target)
      enter(actors.get(target)).catch((why) => console.warn('The picture stays still:', why))
    }), { rootMargin: '600px', scrollMargin: '600px' })
    const watch = new IntersectionObserver((list) => {
      list.forEach(({ target, isIntersecting }) => seen[isIntersecting ? 'add' : 'delete'](actors.get(target)))
      if (seen.size && !frame) frame = requestAnimationFrame(run)
    }, { threshold: .05 })
    const sizes = new ResizeObserver((list) => list.forEach(({ target }) => fit(actors.get(target))))
    for (const box of document.querySelectorAll('[data-puppet]')) {
      actors.set(box, { box, img: box.querySelector('img'), name: box.dataset.puppet })
      near.observe(box)
      watch.observe(box)
      sizes.observe(box)
    }
    // A phone can take the graphics chip away from a page in the background. Then the paintings come back.
    studio.addEventListener('webglcontextlost', () => {
      near.disconnect(), watch.disconnect(), sizes.disconnect(), seen.clear()
      for (const { box, canvas } of actors.values()) { box.classList.remove('on'); canvas?.remove() }
      actors.clear()
    })
    // For looking at one moment: puppets.show('teen', 2.5)
    window.puppets = { show: (name, t) => { for (const a of actors.values()) if (a.name === name && a.canvas) { seen.delete(a); draw(a, t) } }, cast }
  }
}
