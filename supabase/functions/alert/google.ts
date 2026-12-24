/**
 * Rings at a guardian's phone through Google (Firebase Cloud Messaging, HTTP v1). All it says is "look now": the phone then
 * fetches the alert from our own database. No name, no kind of risk and no time goes to Google.
 */

/** The parts that we need of the key file that Firebase hands out. */
export type ServiceAccount = { project_id: string; client_email: string; private_key: string }

export type Rung = 'yes' | 'no' | 'gone'

/** Null when there is no key, or when what is there is not one. Alerts then take the slower ways. */
export function account(secret: string | undefined): ServiceAccount | null {
  if (!secret) return null
  try {
    const { project_id, client_email, private_key } = JSON.parse(secret)
    if ([project_id, client_email, private_key].every((part) => typeof part === 'string' && part !== '')) return { project_id, client_email, private_key }
  } catch { /* said below */ }
  console.warn('FCM_SERVICE_ACCOUNT is not a key file from Firebase')
  return null
}

const encode = (bytes: Uint8Array | string) =>
  btoa(typeof bytes === 'string' ? bytes : String.fromCharCode(...bytes)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')

/** Google's pass lasts an hour, and this function often lives long enough to use one twice. */
let pass: { value: string; until: number; email: string } | null = null

async function passFor(google: ServiceAccount, fetch: typeof globalThis.fetch): Promise<string | null> {
  const now = Math.floor(Date.now() / 1000)
  if (pass && pass.email === google.client_email && pass.until > now + 60) return pass.value
  const claims = { iss: google.client_email, scope: 'https://www.googleapis.com/auth/firebase.messaging', aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3600 }
  const letter = `${encode(JSON.stringify({ alg: 'RS256', typ: 'JWT' }))}.${encode(JSON.stringify(claims))}`
  const der = Uint8Array.from(atob(google.private_key.replace(/-----[^-]+-----|\s/g, '')), (c) => c.charCodeAt(0))
  const key = await crypto.subtle.importKey('pkcs8', der, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign'])
  const signed = new Uint8Array(await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, new TextEncoder().encode(letter)))
  const response = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST', headers: { 'content-type': 'application/x-www-form-urlencoded' }, signal: AbortSignal.timeout(5_000),
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${letter}.${encode(signed)}` }).toString(),
  })
  if (!response.ok) {
    console.warn(`Google did not accept our key: ${response.status}`)
    return null
  }
  const { access_token, expires_in } = await response.json()
  pass = { value: access_token, until: now + expires_in, email: google.client_email }
  return access_token
}

/** One answer for each phone. "gone" is a phone where the app was removed, so its number can go too. */
export async function ring(google: ServiceAccount, tokens: string[], fetch: typeof globalThis.fetch): Promise<Rung[]> {
  try {
    const bearer = await passFor(google, fetch)
    if (!bearer) return tokens.map(() => 'no')
    return await Promise.all(tokens.map(async (token): Promise<Rung> => {
      try {
        const response = await fetch(`https://fcm.googleapis.com/v1/projects/${google.project_id}/messages:send`, {
          method: 'POST', headers: { 'content-type': 'application/json', authorization: `Bearer ${bearer}` }, signal: AbortSignal.timeout(5_000),
          // High: Android wakes a sleeping phone for it. After 12 hours the phone has long looked by itself.
          body: JSON.stringify({ message: { token, data: { look: 'now' }, android: { priority: 'HIGH', ttl: '43200s' } } }),
        })
        if (response.ok) return 'yes'
        const gone = response.status === 404 && (await response.text()).includes('UNREGISTERED')
        // The project's name is no secret, and must be the one that the app was built with.
        if (!gone) console.warn(`Google did not ring: ${response.status} (project ${google.project_id})`)
        return gone ? 'gone' : 'no'
      } catch {
        console.warn('Google did not ring: no answer')
        return 'no'
      }
    }))
  } catch {
    console.warn('the key for Google could not be used')
    return tokens.map(() => 'no')
  }
}
