import { account } from './google.ts'
import { handle } from './handler.ts'

/** Supabase hands a function its keys by itself. New projects have them by name, and older ones have a single one. */
const key = (named: string, single: string) => JSON.parse(Deno.env.get(named) ?? '{}').default ?? Deno.env.get(single) ?? ''

const google = account(Deno.env.get('FCM_SERVICE_ACCOUNT'))

Deno.serve((request) =>
  handle(request, {
    supabase: Deno.env.get('SUPABASE_URL')!,
    publishableKey: key('SUPABASE_PUBLISHABLE_KEYS', 'SUPABASE_ANON_KEY'),
    secretKey: key('SUPABASE_SECRET_KEYS', 'SUPABASE_SERVICE_ROLE_KEY'),
    ntfy: (Deno.env.get('NTFY_SERVER_URL') || 'https://ntfy.sh').replace(/\/+$/, ''),
    ntfyToken: Deno.env.get('NTFY_TOKEN') || undefined,
    google,
  })
)
