import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { generateKeyPairSync, createVerify } from 'node:crypto'
import { account } from './google.ts'
import { handle, titles, type Settings } from './handler.ts'

const settings: Settings = { supabase: 'https://db.example', publishableKey: 'sb_publishable_x', secretKey: 'sb_secret_x', ntfy: 'https://ntfy.sh' }
const topic = 'T'.repeat(43)
const about = { kind: 'scam', name: 'Sam', topic, addresses: ['https://ntfy.sh/upAbC?up=1', 'https://elsewhere.example/upAbC', 'https://ntfy.sh.evil.example/up'] }

type Call = { url: string; method: string; headers: Headers; body: string }

/** Stands in for the database and for ntfy, and writes down everything that goes out. */
function world(answers: Record<string, () => Response> = {}) {
  const calls: Call[] = []
  const fetch = (async (url: string, init: RequestInit) => {
    calls.push({ url, method: init.method ?? 'GET', headers: new Headers(init.headers), body: String(init.body ?? '') })
    const own = Object.keys(answers).find((part) => url.includes(part))
    if (own) return answers[own]()
    if (url.endsWith('raise_alert')) return Response.json('5e3f7a52-0000-4000-8000-000000000000')
    if (url.endsWith('alert_to_send')) return Response.json(about)
    return Response.json({})
  }) as typeof globalThis.fetch
  return { calls, fetch }
}

const ask = (body: unknown, headers: Record<string, string> = { Authorization: 'Bearer token-of-sam' }, method = 'POST') =>
  new Request('https://db.example/functions/v1/alert', { method, headers, body: method === 'GET' ? undefined : typeof body === 'string' ? body : JSON.stringify(body) })
const scam = { kind: 'scam', at: '2026-12-23T14:32:07+00:00' }

test('guardians get the kind of risk, the name and the time, and nothing else', async () => {
  const { calls, fetch } = world()
  const response = await handle(ask(scam), settings, fetch)
  assert.deepEqual([response.status, await response.json()], [200, { sent: true, fast: true }])
  const [raise, , onTopic, straight] = calls
  assert.equal(raise.headers.get('authorization'), 'Bearer token-of-sam')
  assert.equal(raise.headers.get('apikey'), 'sb_publishable_x')
  assert.deepEqual(JSON.parse(raise.body), { risk: 'scam', happened: '2026-12-23T14:32:07+00:00', shown: '14:32' })
  const url = new URL(onTopic.url)
  assert.equal(url.origin + url.pathname, `https://ntfy.sh/${topic}`)
  assert.deepEqual(Object.fromEntries(url.searchParams), { title: 'Possible scam message detected', priority: 'high', firebase: 'no' })
  assert.equal(onTopic.body, 'Sam · 14:32')
  assert.equal(straight.url, 'https://ntfy.sh/upAbC?up=1')
  assert.equal(straight.body, 'Possible scam message detected\nSam · 14:32')
  assert.equal(calls.length, 4, 'addresses on other servers are left out')
  assert.equal(calls.slice(2).some((c) => c.headers.has('authorization') || c.headers.has('apikey')), false, 'no key and no token leaves for ntfy')
})

test('the time is the one on the phone, wherever that is', async () => {
  const { calls, fetch } = world()
  await handle(ask({ kind: 'threat', at: '2026-07-01T23:05:00+05:30' }), settings, fetch)
  assert.equal(calls[2].body, 'Sam · 23:05')
})

test('a request that brings anything else is refused before it goes anywhere', async () => {
  const wrong = [
    { ...scam, text: 'Hi mum, send me the code' }, { ...scam, from: 'Mum' }, { kind: 'Hi mum', at: scam.at }, { kind: 'toString', at: scam.at },
    { kind: 'scam' }, { kind: 'scam', at: '14:32' }, { kind: 'scam', at: '2026-12-23T14:32:07+00:00 call me' }, { kind: ['scam'], at: scam.at }, 'scam', '', '[]', 'null',
    JSON.stringify(scam) + ' '.repeat(200),
  ]
  for (const body of wrong) {
    const { calls, fetch } = world()
    assert.equal((await handle(ask(body), settings, fetch)).status, 400, JSON.stringify(body))
    assert.equal(calls.length, 0)
  }
})

test('nobody gets in without a token', async () => {
  const { calls, fetch } = world({ raise_alert: () => Response.json({ message: 'JWT expired' }, { status: 401 }) })
  assert.equal((await handle(ask(scam, {}), settings, fetch)).status, 401)
  assert.equal(calls.length, 0)
  assert.equal((await handle(ask(scam), settings, fetch)).status, 401, 'an old token')
  assert.equal(calls.length, 1, 'and nothing is sent')
  assert.equal((await handle(ask('', {}, 'GET'), settings, fetch)).status, 405)
})

test('a phone can come with its own key', async () => {
  const phone = 'k'.repeat(43)
  const { calls, fetch } = world()
  assert.equal((await handle(ask(scam, { 'x-phone': phone }), settings, fetch)).status, 200)
  assert.equal(calls[0].headers.has('authorization'), false)
  assert.equal(JSON.parse(calls[0].body).phone, phone)
  assert.equal(calls.slice(1).some((c) => c.body.includes(phone) || c.headers.has('x-phone')), false, 'and it goes nowhere else')
  assert.equal((await handle(ask(scam, { 'x-phone': 'hello' }), settings, fetch)).status, 401)
  const broken = world({ raise_alert: () => { throw new TypeError('network') } })
  assert.equal((await handle(ask(scam, { 'x-phone': phone }), settings, broken.fetch)).status, 503, 'the phone tries again')
})

test('the database can say that there is nothing to send', async () => {
  const { calls, fetch } = world({ raise_alert: () => Response.json(null) })
  const response = await handle(ask(scam), settings, fetch)
  assert.deepEqual([response.status, await response.json()], [200, { sent: false }])
  assert.equal(calls.length, 1)
})

test('when ntfy is out of reach, the alert stays for the guardians to find, and the phone does not send it again', async () => {
  for (const broken of [() => new Response('', { status: 429 }), () => { throw new TypeError('network') }]) {
    const { calls, fetch } = world({ [topic]: broken })
    const response = await handle(ask(scam), settings, fetch)
    assert.deepEqual([response.status, await response.json()], [200, { sent: true, fast: false }])
    assert.equal(calls.some((c) => c.method === 'DELETE'), false)
    assert.equal(calls.some((c) => c.url === 'https://ntfy.sh/upAbC?up=1'), true, 'phones with the ntfy app are still tried')
  }
})

test('an alert that is in the database counts as sent, whatever happens after that', async () => {
  for (const broken of [() => new Response('', { status: 500 }), () => { throw new TypeError('network') }]) {
    const { calls, fetch } = world({ alert_to_send: broken })
    assert.deepEqual(await (await handle(ask(scam), settings, fetch)).json(), { sent: true, fast: false })
    assert.equal(calls.length, 2)
  }
})

test('one phone that is out of reach does not matter', async () => {
  const { fetch } = world({ '/upAbC': () => { throw new TypeError('network') } })
  assert.equal((await handle(ask(scam), settings, fetch)).status, 200)
})

test('Google rings, and learns nothing about the alert', async () => {
  const { privateKey, publicKey } = generateKeyPairSync('rsa', { modulusLength: 2048, privateKeyEncoding: { type: 'pkcs8', format: 'pem' }, publicKeyEncoding: { type: 'spki', format: 'pem' } })
  const google = account(JSON.stringify({ type: 'service_account', project_id: 'keynilo-test', client_email: 'x@keynilo-test.example', private_key: privateKey }))
  const { calls, fetch } = world({
    [topic]: () => new Response('', { status: 429 }),
    alert_to_send: () => Response.json({ ...about, tokens: ['phone-one', 'phone-two', 'phone-three'] }),
    'oauth2.googleapis.com': () => Response.json({ access_token: 'pass', expires_in: 3599 }),
  })
  const answers = [() => Response.json({ name: 'x' }), () => Response.json({ error: { details: [{ errorCode: 'UNREGISTERED' }] } }, { status: 404 }), () => Response.json({}, { status: 503 })]
  const withPhones = (async (url: string, init: RequestInit) => {
    const response = await fetch(url, init)
    return url.includes('fcm.googleapis.com') ? answers[['phone-one', 'phone-two', 'phone-three'].indexOf(JSON.parse(String(init.body)).message.token)]() : response
  }) as typeof globalThis.fetch
  const response = await handle(ask(scam), { ...settings, google }, withPhones)
  assert.deepEqual(await response.json(), { sent: true, fast: true }, 'one phone that rang is enough')
  const rings = calls.filter((c) => c.url.includes('googleapis.com'))
  assert.equal(rings.length, 4)
  assert.equal(rings.some((c) => /Sam|scam|14:32|T{43}/.test(c.body)), false)
  assert.deepEqual(JSON.parse(rings[1].body), { message: { token: 'phone-one', data: { look: 'now' }, android: { priority: 'HIGH', ttl: '43200s' } } })
  assert.equal(rings[1].url, 'https://fcm.googleapis.com/v1/projects/keynilo-test/messages:send')
  const [head, claims, signature] = new URLSearchParams(rings[0].body).get('assertion')!.split('.')
  assert.equal(createVerify('RSA-SHA256').update(`${head}.${claims}`).verify(publicKey, signature, 'base64url'), true)
  assert.deepEqual(calls.filter((c) => c.url.endsWith('forget_token')).map((c) => JSON.parse(c.body)), [{ gone: 'phone-two' }], 'only the phone that is gone')
})

test('a broken key for Google does not stop an alert', async () => {
  assert.equal(account('{}'), null)
  assert.equal(account('not json'), null)
  assert.equal(account(undefined), null)
  const { fetch } = world({ alert_to_send: () => Response.json({ ...about, tokens: ['phone-one'] }) })
  const response = await handle(ask(scam), { ...settings, google: { project_id: 'p', client_email: 'other@example', private_key: 'nonsense' } }, fetch)
  assert.deepEqual([response.status, await response.json()], [200, { sent: true, fast: true }])
})

test('an ntfy account and an old project key go where they belong', async () => {
  const { calls, fetch } = world()
  await handle(ask(scam), { ...settings, secretKey: 'eyJold', ntfyToken: 'tk_1' }, fetch)
  assert.equal(calls[1].headers.get('authorization'), 'Bearer eyJold')
  assert.equal(calls[2].headers.get('authorization'), 'Bearer tk_1')
})

test('the app, the function and the database know the same kinds', () => {
  const app = readFileSync('android/app/src/main/java/app/safetykeyboard/family/RiskKind.kt', 'utf8')
  assert.deepEqual(Object.fromEntries([...app.matchAll(/\w+\("(\w+)", "([^"]+)"/g)].map((m) => [m[1], m[2]])), titles)
  const sql = readFileSync('supabase/migrations/20261224161350_alerts_that_arrive.sql', 'utf8')
  assert.deepEqual([...sql.match(/kind in \(([^)]+)\)/)![1].matchAll(/\w+/g)].map((m) => m[0]), Object.keys(titles))
})
