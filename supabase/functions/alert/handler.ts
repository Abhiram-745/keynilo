/**
 * Tells the guardians of a family that a high-risk message came in on a member's phone.
 *
 * The phone sends two things: the kind of risk and the time. The guardians get those two and the member's name. There is no
 * message, no sender and no app name in here, and a request that brings anything else is refused.
 */

import { ring, type ServiceAccount } from './google.ts'

export type Settings = {
  supabase: string
  publishableKey: string
  secretKey: string
  /** Where alerts are posted, without a slash at the end. */
  ntfy: string
  /** Only for an ntfy server, or an account there, that wants to know who is posting. */
  ntfyToken?: string
  /** For ringing at once through Google. Without it, phones look by themselves. */
  google?: ServiceAccount | null
}

/** The same words as in RiskKind.kt. The app shows nothing that does not start with one of these. */
export const titles: Record<string, string> = {
  scam: 'Possible scam message detected',
  secrecy: 'Possible “keep this secret” message detected',
  threat: 'Possible threat or bullying in a message',
  distress: 'Possible cry for help in a message',
  test: 'Test alert. Family alerts are working',
}

/** The time as it was on the member's phone, with that phone's distance from Greenwich. */
const time = /^\d{4}-\d{2}-\d{2}T(\d{2}:\d{2}):\d{2}(?:Z|[+-]\d{2}:\d{2})$/

/** For the log of the function: why ntfy did not take it. Never whose alert it was, or where it was going. */
function refused(status: number): false {
  console.warn(`ntfy did not take an alert: ${status || 'no answer'}`)
  return false
}

const answer = (status: number, body: unknown = {}) => Response.json(body, { status })

/** Null for anything but a known kind and a time. */
function read(body: string): { kind: string; at: string; clock: string } | null {
  if (body.length > 200) return null
  try {
    const { kind, at, ...more } = JSON.parse(body)
    const clock = typeof at === 'string' ? time.exec(at)?.[1] : undefined
    return clock && typeof kind === 'string' && Object.hasOwn(titles, kind) && Object.keys(more).length === 0 ? { kind, at, clock } : null
  } catch {
    return null
  }
}

export async function handle(request: Request, settings: Settings, fetch: typeof globalThis.fetch = globalThis.fetch): Promise<Response> {
  if (request.method !== 'POST') return answer(405)
  // The key of the phone, or the token of the person who is signed in on it. The database looks at either.
  const phone = request.headers.get('x-phone')
  const member = request.headers.get('authorization')
  if (phone === null ? !member?.startsWith('Bearer ') : !/^[A-Za-z0-9_-]{43}$/.test(phone)) return answer(401)
  const alert = read(await request.text())
  if (!alert) return answer(400)

  const post = (url: string, headers: Record<string, string>, body: string) => fetch(url, { method: 'POST', headers, body, signal: AbortSignal.timeout(10_000) })
  const database = (what: string, headers: Record<string, string>, body: unknown) =>
    post(`${settings.supabase}/rest/v1/rpc/${what}`, { 'content-type': 'application/json', ...headers }, JSON.stringify(body))
  // A key of the old kind is a token as well, and goes in both places.
  const server = { apikey: settings.secretKey, ...(settings.secretKey.startsWith('eyJ') && { authorization: `Bearer ${settings.secretKey}` }) }

  // The database looks at who is asking, at whether this person said yes, and at when the last alert of this kind was.
  const raised = await database('raise_alert', { apikey: settings.publishableKey, ...(phone === null && { authorization: member! }) },
    { risk: alert.kind, happened: alert.at, shown: alert.clock, ...(phone !== null && { phone }) }).catch(() => null)
  if (raised === null) return answer(503)
  if (!raised.ok) return answer(raised.status === 401 || raised.status === 403 ? 401 : 503)
  const id = await raised.json()
  if (id === null) return answer(200, { sent: false })

  // From here on the alert is kept, and nothing that goes wrong may ask the phone to send it again.
  const about = await database('alert_to_send', server, { alert: id }).then((r) => (r.ok ? r.json() : null), () => null)
  if (!about) return answer(200, { sent: true, fast: false })
  const { name, topic, addresses, tokens = [] } = about
  const title = titles[alert.kind]
  const line = `${name} · ${alert.clock}`
  const pass = settings.ntfyToken ? { authorization: `Bearer ${settings.ntfyToken}` } : {}

  // "firebase=no": ntfy does not hand it on to Google.
  const onTopic = topic === '' ? Promise.resolve(false)
    : post(`${settings.ntfy}/${topic}?title=${encodeURIComponent(title)}&priority=high&firebase=no`, pass, line).then((r) => r.ok || refused(r.status), () => refused(0))
  // The same words, straight to phones that have the ntfy app. Never to another server. If one does not get it, that phone finds it on the topic.
  const near = (addresses as string[]).filter((address) => address.startsWith(`${settings.ntfy}/up`))
  const rings = settings.google && tokens.length > 0 ? ring(settings.google, tokens, fetch) : Promise.resolve([])
  const [posted, rung] = await Promise.all([onTopic, rings, Promise.allSettled(near.map((address) => post(address, pass, `${title}\n${line}`)))])
  const gone = (tokens as string[]).filter((_, i) => rung[i] === 'gone')
  await Promise.allSettled(gone.map((token) => database('forget_token', server, { gone: token })))
  // Without either it is still sent: the alert is in the database, and the guardians' phones look there every 15 minutes.
  return answer(200, { sent: true, fast: posted || rung.includes('yes') })
}
