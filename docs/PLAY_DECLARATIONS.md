# Google Play forms

Drafts to paste into Play Console. Check each one against the build you upload.

## Data safety

The answers, with the reasons, are in [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md#4-data-safety-form).

## Notification access: prominent disclosure

The app shows this before it opens Android's setting, with *I agree* and *Not now*. *Not now* leaves
everything off. The code is `Disclosure.notifications` in `SettingsScreen.kt`.

> Keynilo reads new message, email and DM notifications (unless you skip an app or choose specific apps in Settings), to look for signs of scams,
> pressure and bullying. It does this even when the app is closed.
>
> Messages are checked on this phone. Safe ones are forgotten straight away. Flagged ones are kept here for
> 30 days, encrypted, so that you can look at them again.
>
> Your messages are never sent to us or to anyone else. You can switch this off at any time in Settings.

**If Play asks why the app needs it:**

> Keynilo warns people about scams, pressure and bullying in messages they receive. Reading message,
> email and DM notifications (only after the user's consent, with per-app opt-out or an allowlist) is the only way
> to do this without an accessibility service or access to SMS. It is off by default, needs the user's consent
> inside the app first, and all processing happens on the device.

A short screen recording is usually asked for. Show: Welcome, Turn on in 3 steps, the disclosure, *I agree*,
picking apps, Android's setting, a test message and the warning.

## Keyboard: prominent disclosure

> Keynilo reads what you type in message, email and other text apps (unless you skip an app in Settings), to warn you before you send something risky.
>
> Your messages are checked on this phone and then forgotten. They are never saved, sent or shared. Password, PIN, search and web-address boxes are
> never checked.
>
> To suggest words, the keyboard remembers new words that you use more than once in any app, such as names. Only the
> words, encrypted, on this phone. You can switch that off or clear them in Settings.
>
> Android shows a warning about every new keyboard, saying that it may collect what you type. This one sends nothing to
> anyone.

## Family alerts: consent

Whoever joins a family as a member sees this on their own phone, before anything can be sent. *Join without alerts* is a
full answer: they are in the family, and nobody hears anything. It is asked again when somebody switches alerts on later. The
code is `FamilyConsentScreen` in `FamilyScreens.kt`.

> **Join The Shahs?** Priya and Dev would like to know when a high-risk message reaches this phone. It's up to you.
>
> *(a picture of the alert: "Possible scam message detected. Sam · 14:32")*
>
> **What they get.** The kind of risk, your name and the time. Four kinds: a scam, a "keep this secret", a threat or bullying,
> or a cry for help. At most one of each in ten minutes.
>
> **What they never get.** *The message:* Not a word of it, not who sent it, and not which app it was in. That stays on this
> phone. *Anything you type:* Only messages that reach you count. What you write is never passed on.
>
> **How it gets there.** Through two services. Supabase keeps your name, and each alert for 30 days. ntfy.sh carries the note to
> your guardians, and forgets it after 12 hours.
>
> **You stay in charge.** Stop at any time. Switch alerts off or leave, without asking. Guardians can see whether alerts are on.
>
> *Join and share alerts* / *Join without alerts*

## Family alerts and Google's rules on monitoring

**Read this before you send the app to Google. It is the biggest risk of a refusal.**

Google's [Malware policy](https://support.google.com/googleplay/android-developer/answer/9888380) has a part on stalkerware. An app
may send personal data about the person who uses a phone to somebody else "for monitoring purposes" only if it is made and
marketed *exclusively* for parents to monitor their children, or for employers. It may not do so with anybody else, "even with
their knowledge and permission".

Our case is that this is not monitoring. The person whose phone it is decides, on that phone, to let somebody know that a risky
message came in, much like asking a friend. They can stop at any time, the People page shows that it is on, and no message,
sender or app is ever sent. The reviewer may still see it differently, above all because a guardian can look after an adult.
Pick one of these:

| Choice | What to do | What it means |
|---|---|---|
| **Families later** (safest for the first release) | Leave `supabase.url=` empty in `android/gradle.properties` | The family pages and all their traffic are gone. The data safety form stays at *No*. Take what the public policy says about families and accounts out until then. Add families in an update, when the app is in the store and you have asked Google |
| **Ask first** | Describe the feature to Play support from Play Console, with the consent text above | Slow, but then you know |
| **Go ahead as it is** | Say openly in the store text what families do (it is in the draft below). Consider the flag `isMonitoringTool` with the value `other`, which [Google](https://support.google.com/googleplay/android-developer/answer/12955211) has for apps that are neither for parents nor for employers, and that its reviewers then look at | It can be refused. With the flag, Play Protect tells people that a monitoring app is on their phone, and the policy also wants a notification that never goes away. The app has neither now |

Never describe the app as a way to see somebody's messages, or to watch them without their knowledge. It can do neither.

## User-initiated data transfer (`RUN_USER_INITIATED_JOBS`)

> The user taps Download to fetch one file (986 MB, or 1.9 GB on phones with 12 GB of memory or more, or 397 MB on phones with less memory) that makes the on-device checker smarter. The job shows a
> progress notification, can be paused, and prefers Wi-Fi.

## Permissions in the app

| Permission | Used for |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | The model download, and families for those who want one. `PrivacyTest` fails if another file opens a connection |
| `RUN_USER_INITIATED_JOBS` | Lets that download carry on in the background |
| `POST_NOTIFICATIONS` | The heads-up about a risky message, the download's progress, and family alerts for guardians |
| `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` | Going on after a restart: checking new messages, and a guardian's phone that looks for alerts every 15 minutes |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Checking new messages goes on after the app is closed, with a quiet notification that says so. Only while *Check notifications* is on |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Asks the person, on the page *Keep it running*, to let that go on in the background |
| `VIBRATE` | A small tap on each key |
| `SYSTEM_ALERT_WINDOW` | The island at the top of the screen, which shows checks and warnings over other apps. Off until the person turns it on in the app and in Android's settings. It shows no message text and no sender |
| `BIND_NOTIFICATION_LISTENER_SERVICE`, `BIND_INPUT_METHOD` | Held by Android, so that only the system can start the two services |

Not used: AccessibilityService, SMS, call log, contacts, location, camera, microphone, all-files access,
advertising ID.

## Audience and content

- **Target age:** decide this first, because it changes which rules apply. *13 to 15, 16 to 17, 18 and over*
  fits the design. If you include under-13s, the whole Families policy applies.
- **Content rating:** no violence, sexual content, gambling or purchases. The app shows messages that other
  people sent, and nothing that users share publicly.
- **Ads:** none.
- **Monitoring:** see [above](#family-alerts-and-googles-rules-on-monitoring). `isMonitoringTool` is not set.
- **Not a medical device:** it points to helplines and does not assess anyone's mental health.

## Store listing

**Name:** Keynilo

**Contact email:** abhiramkakarla1@gmail.com

**Privacy policy:** https://raw.githack.com/Abhiram-745/safety-keyboard-privacy/main/

**Short description** (80 characters at most):

> A calm nudge when a message looks risky. Checked on your phone, not online.

**Full description:**

> Keynilo gives you a gentle heads-up when a message looks like a scam, puts you under pressure or is
> unkind. It is made for teenagers and older adults, and anyone who would like a second opinion.
>
> • See why a message was flagged, in plain words
> • Get a pause before you send a code, PIN or bank details
> • Ask someone you trust with one tap
> • Find help fast: Samaritans, Childline, Shout and 159
> • Type by tapping or by sliding over the keys, with suggestions that learn on your phone only
>
> PRIVATE BY DESIGN
> Messages are checked on your phone and never sent to us. Works without an account. No ads, no tracking.
>
> FAMILY ALERTS, IF YOU WANT THEM
> Join a family with a code, and choose whether its guardians hear when a high-risk message reaches you. They get the kind of
> risk, your first name and the time. Never the message, and never who sent it. You can stop at any time. This is the only part
> that needs an account.
>
> SETTING IT UP
> 1. Turn on the Keynilo keyboard in Android settings
> 2. Choose it as your keyboard
> 3. Allow notification access, if you want new messages checked too
>
> Keynilo is a helper, not a guarantee. It can miss things and it can be wrong. In an emergency,
> call 999.
>
> Built with Qwen.
