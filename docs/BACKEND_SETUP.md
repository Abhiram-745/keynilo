# Setting up families

Families and guardian alerts need three services: **Clerk** signs people in, **Supabase** keeps the family and sends the
alerts, and **ntfy** carries them to phones. The code is all here. The steps below switch it on, and need about 20 minutes and
your logins for the first two. Until then the keyboard and all the checks work, and only the family pages say that
something went wrong.

The app finds the services through `android/gradle.properties`. These values are public by design, so they may be in the
repository. Secret keys may not, and the app never needs one.

| Line | Now | What it is |
|---|---|---|
| `clerk.publishable.key` | `pk_test_…` | The Clerk app, a *development* one. See step 5 before you publish |
| `supabase.url`, `supabase.anon.key` | project `rzvkemlbpcllrzvsbnnu`, `sb_publishable_…` | The Supabase project, in London (eu-west-2) |
| `ntfy.server.url` | `https://ntfy.sh` | Where alerts are posted. The Edge Function has to use the same one |

## Family alerts checklist

Message, email, screenshot and QR checks run on the phone. They need no database, storage bucket, API key or Edge Function.
The optional screenshot reader downloads two verified files from Hugging Face. No image is sent there.

On 24 December 2026, at about 14:45 UTC, the configured project answered as it should: HTTP 401 for an unsigned alert, and
permission denied for anonymous reads of all five tables. An earlier check that day had returned HTTP 404. So steps 2 to 4 are
only needed again for another project, or after a change to the migration or the function. Signing up, making a
family, joining it and leaving were tried on the live project that day.

- [x] Clerk and Supabase know each other, and email codes work (step 1).
- [x] The tables are online (step 3).
- [x] The `alert` function is online (step 4). The default ntfy server needs no extra secret.
- [x] Both checks below give the expected answers.
- [x] `20261224161350_alerts_that_arrive.sql` and version 2 of the `alert` function are online. The whole way from signing up to a
      guardian finding an alert was tried on the live project after that. The names of the files are the versions that the
      project knows, so that `db push` does not run them twice.
- [x] `20261228162937_family_settings.sql` is online: a guardian can change five settings of a member who said yes. Strangers were
      refused on the live project. Changing one between two phones was not tried yet.
- [ ] Test an invitation and a guardian alert with two accounts. Check that no message text appears in the alert.
- [ ] Before public release, switch Clerk to production and update the matching Supabase provider and Android configuration.

## 1. Let Clerk and Supabase know each other

1. In Clerk, open **[Connect with Supabase](https://dashboard.clerk.com/setup/supabase)**, pick the app and activate it. That puts
   `"role": "authenticated"` into every session token. Without it, Supabase treats everybody as a stranger.
2. In Supabase, open
   **[Authentication > Third-Party Auth](https://supabase.com/dashboard/project/rzvkemlbpcllrzvsbnnu/auth/third-party)**, add
   **Clerk**, and give it this domain: `https://internal-krill-1266.clerk.accounts.dev`

While you are in Clerk, look at **User & authentication**:

- **Email:** sign-up and sign-in with an email *verification code* are on.
- **Password:** off, because nobody ever types one. If it is on and wanted for every new account, the app makes up a long random
  one that it throws away.
- **SSO connections:** Google is on.

## 2. Sign in to the Supabase command line

All commands run in the folder of this repository. They need [Node](https://nodejs.org) 20 or newer, and nothing has to be
installed first. The `@3` matters: in version 2, step 3 has no `--remote`, and in version 3 nothing reaches your project
without it.

```bash
npx supabase@3 login
```

```bash
npx supabase@3 link --project-ref rzvkemlbpcllrzvsbnnu
```

## 3. Make the tables

First look at what would happen. It should name only the files in `supabase/migrations/` that are not online yet.

```bash
npx supabase@3 db push --remote --dry-run
```

```bash
npx supabase@3 db push --remote
```

If it wants a password, that is the database password from when you made the project. A forgotten one can be reset in the
dashboard, under *Database > Settings*.

This makes five tables (`families`, `members`, `invites`, `alerts`, `push_addresses`), the rules about who may read what, the
functions that the app calls, and a job that deletes old alerts every night.

Never change these tables by hand in the dashboard. Add another file to `supabase/migrations/` and push again.

## 4. Put the function online

It posts the alerts. Supabase gives it the keys by itself, so there is nothing to fill in.

```bash
npx supabase@3 functions deploy alert --use-api
```

Only if you use another ntfy server, or an ntfy account of your own, tell the function as well. The address is the same as in
`ntfy.server.url`:

```bash
npx supabase@3 secrets set NTFY_SERVER_URL=https://ntfy.example.org NTFY_TOKEN=tk_your_token
```

### Alerts at once, through Google

Free, and without a payment card. Google only carries "look now"; the phone then fetches the alert from Supabase.

1. In the [Firebase console](https://console.firebase.google.com/), make a project without Google Analytics, and add an Android app
   with the package name `app.safetykeyboard`.
2. Copy four public values out of its `google-services.json` into `android/gradle.properties`: `project_id`, `mobilesdk_app_id`,
   `current_key` and `project_number`, as `firebase.project`, `firebase.app`, `firebase.key` and `firebase.sender`.
3. *Project settings > Service accounts > Generate new private key*. This file is **secret**: never put it in the repository. Its
   whole text goes into a [secret of the function](https://supabase.com/dashboard/project/rzvkemlbpcllrzvsbnnu/functions/secrets)
   named `FCM_SERVICE_ACCOUNT`.

The answer of the function says `"fast":true` when Google or ntfy took the alert. Its log says why one did not.

### Is it there?

This must print `401`. The function is online, and turns away whoever is not signed in.

```bash
curl -s -o /dev/null -w "%{http_code}\n" -X POST https://rzvkemlbpcllrzvsbnnu.supabase.co/functions/v1/alert
```

This must say `permission denied for table families`. The tables are there, and closed to strangers.

```bash
curl -s "https://rzvkemlbpcllrzvsbnnu.supabase.co/rest/v1/families?select=id" -H "apikey: sb_publishable_ptTGTPx2NsQ0iUtlflLM0g_-C4fde5d"
```

### Try it with two phones

1. **Guardian:** *People > Family alerts > Create a family*, sign in, then *Invite somebody > A member*.
2. **Member:** open the invitation (or scan its QR code), sign in with another address, *Join and share alerts*. Turn on
   *Check notifications* and download the smarter checker: without it, scams only get a mild warning, and guardians hear
   about high risks only.
3. Send the member a chat message from a third phone: "Hi mum, new number. Can you send £300 today please?"
4. The guardian gets "Possible scam message detected", with the member's name and the time. This takes up to 15 minutes, or a
   few seconds with the ntfy app (*Instant alerts* on the family page).

If nothing comes: *Edge Functions > alert > Logs* in Supabase shows whether the member's phone called, and with which answer.
`200` and `{"sent":false}` means that the member does not share alerts, or that there was one of the same kind in the last ten
minutes. `401` means that step 1 is not finished.

To try signing in without a mailbox, use any address with `+clerk_test` in it, such as `sam+clerk_test@example.com`. The code is
always `424242`. This works on the development app of Clerk only.

Before every release, start *Actions > Sign in for real* on GitHub. It signs in with the live services in the app that people
download, on two emulators, and makes and deletes a family. The unit tests use a made-up account, so they can't see what goes
wrong there. It opens Google's page, but it can't sign in with a real Google account.

## 5. Before you publish

- **Clerk:** a development app stops at 100 users and sends email to at most 100 people a day. Whoever comes after that reads that
  family mode is full; the rest of the app needs no account. For more people, make a *production* instance. [Clerk's list](https://clerk.com/docs/guides/development/deployment/production) says what it needs: a **domain of your
  own**, for the DNS records, and your own **Google OAuth** credentials. Then:
  - put the new `pk_live_…` key into `clerk.publishable.key`;
  - under *Native applications*, switch the native API on, and allow the redirect `clerk://app.safetykeyboard.callback`;
  - do step 1 again, with the new domain.

  Accounts don't move along, so everybody signs in once more and makes their family again. A domain costs about £10 a year, and
  Clerk's free plan has production instances.
- **Being signed in** ends after 7 days at Clerk, whatever people do. Alerts don't depend on it: every phone has a key of its own
  (`public.phones`). *Sessions > Native sessions* in Clerk's dashboard can make it longer, which saves people a sign-in when they
  want to change something. In production that takes a paid plan.
- **ntfy:** only the second way, now that Google rings. ntfy.sh is free, but it counts messages per sending address, and the function shares its address with other
  Supabase projects. It said no to every alert in the live test of 24 December 2026. No alert is lost by that: guardians' phones
  look in the database every 15 minutes. For alerts at once, get [an account](https://ntfy.sh/#pricing) and set `NTFY_TOKEN`,
  or [run your own server](https://docs.ntfy.sh/install/) and change both addresses. The function's log says when ntfy refuses.
- **Supabase:** a project on the free plan is paused after a week in which nobody uses it. One guardian's phone, which asks every 15
  minutes, is enough use. Supabase writes an email before it pauses anything.
- **Google Play:** read the part about family alerts in [PLAY_DECLARATIONS.md](PLAY_DECLARATIONS.md#family-alerts-and-googles-rules-on-monitoring). To
  publish without families first, leave `supabase.url=` empty. The family pages are gone then, and nothing else changes.

## How it works

1. A message arrives on the member's phone, and is checked there. Only a high risk goes on, and only if the member said yes
   to alerts.
2. The phone sends the function two things, and proves who it is with its own key, or with its Clerk token: `{"kind":"scam","at":"2026-12-23T14:32:07Z"}`.
   The function refuses a request that holds anything else.
3. The database looks at the key or the token, at whether this member shares alerts, and at the last alert. There is at most one of each
   kind in ten minutes. It keeps the kind, the time and whose phone it was.
4. The function posts the title and "Sam · 14:32" to the family's own ntfy topic. The topic is 43 random characters. Only
   guardians can read it from the database, and it changes whenever somebody leaves. If ntfy refuses, the alert stays in the database.
5. A guardian's phone looks in the database every 15 minutes, and on the topic if the database does not answer. With the ntfy app
   ([UnifiedPush](https://unifiedpush.org)) it gets an alert at once. It shows only words that our own server uses, and each alert once.

| Where | What |
|---|---|
| `supabase/migrations/` | Tables, row level security and functions |
| `supabase/functions/alert/` | The Edge Function, and its tests |
| `supabase/tests/`, `tools/test_backend.sh` | Tries out all of it on an empty Postgres. CI runs this on every push |
| `android/app/src/main/java/app/safetykeyboard/family/` | The app's side. `FamilyBackend` and `Account` are the two interfaces, `SupabaseBackend` and `ClerkAccount` what is behind them |
