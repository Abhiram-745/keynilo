# Google Play forms

Drafts to paste into Play Console. Check each one against the build you upload.

## Data safety

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |

Why that is true: Play counts data as collected only when it is sent off the device. Messages, drafts,
learned words, contacts and history are processed and stored on the phone only. The one network request is the model
download. It sends no identifiers, but the host sees an IP address, as with any download. Before you answer,
**check what the host logs and for how long**. If you host the file yourself and keep logs that link to a
person, answer again with that in mind.

## Notification access: prominent disclosure

The app shows this before it opens Android's setting, with *I agree* and *Not now*. *Not now* leaves
everything off. The code is `Disclosure.notifications` in `SettingsScreen.kt`.

> Safety Keyboard reads new message notifications from the chat apps you pick, to look for signs of scams,
> pressure and bullying. It does this even when the app is closed.
>
> Messages are checked on this phone. Safe ones are forgotten straight away. Flagged ones are kept here for
> 30 days, encrypted, so that you can look at them again.
>
> Nothing is sent to us or to anyone else. You can switch this off at any time in Settings.

**If Play asks why the app needs it:**

> Safety Keyboard warns people about scams, pressure and bullying in messages they receive. Reading the
> notifications of the chat apps that the user picks is the only way to do this without an accessibility
> service or access to SMS. It is off by default, needs the user's consent inside the app first, and all
> processing happens on the device.

A short screen recording is usually asked for. Show: Welcome, Turn on in 3 steps, the disclosure, *I agree*,
picking apps, Android's setting, a test message and the warning.

## Keyboard: prominent disclosure

> Safety Keyboard reads what you type in the chat apps you pick, to warn you before you send something risky.
>
> Your messages are checked on this phone and then forgotten. They are never saved, sent or shared. Password boxes are
> never read.
>
> To suggest words, the keyboard remembers new words that you use more than once in any app, such as names. Only the
> words, encrypted, on this phone. You can switch that off or clear them in Settings.
>
> Android shows a warning about every new keyboard, saying that it may collect what you type. This one sends nothing to
> anyone.

## User-initiated data transfer (`RUN_USER_INITIATED_JOBS`)

> The user taps Download to fetch one 808 MB file that makes the on-device checker smarter. The job shows a
> progress notification, can be paused, and prefers Wi-Fi.

## Permissions in the app

| Permission | Used for |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | The model download, and nothing else. `PrivacyTest` fails if another file opens a connection |
| `RUN_USER_INITIATED_JOBS` | Lets that download carry on in the background |
| `POST_NOTIFICATIONS` | The heads-up about a risky message, and the download's progress |
| `VIBRATE` | A small tap on each key |
| `BIND_NOTIFICATION_LISTENER_SERVICE`, `BIND_INPUT_METHOD` | Held by Android, so that only the system can start the two services |

Not used: AccessibilityService, SMS, call log, contacts, location, camera, microphone, all-files access,
advertising ID.

## Audience and content

- **Target age:** decide this first, because it changes which rules apply. *13 to 15, 16 to 17, 18 and over*
  fits the design. If you include under-13s, the whole Families policy applies.
- **Content rating:** no violence, sexual content, gambling or purchases. The app shows messages that other
  people sent, and nothing that users share publicly.
- **Ads:** none.
- **Not a monitoring tool:** it is for the phone's own user, so `isMonitoringTool` is not set. Do not
  describe it as a way for parents to see a child's messages.
- **Not a medical device:** it points to helplines and does not assess anyone's mental health.

## Store listing

**Name:** Safety Keyboard

**Short description** (80 characters at most):

> A calm nudge when a message looks risky. Checked on your phone, not online.

**Full description:**

> Safety Keyboard gives you a gentle heads-up when a message looks like a scam, puts you under pressure or is
> unkind. It is made for teenagers and older adults, and anyone who would like a second opinion.
>
> • See why a message was flagged, in plain words
> • Get a pause before you send a code, PIN or bank details
> • Ask someone you trust with one tap
> • Find help fast: Samaritans, Childline, Shout and 159
>
> PRIVATE BY DESIGN
> Messages are checked on your phone and never sent to us. No account, no ads, no tracking.
>
> SETTING IT UP
> 1. Turn on the Safety Keyboard in Android settings
> 2. Choose it as your keyboard
> 3. Allow notification access, if you want new messages checked too
>
> Safety Keyboard is a helper, not a guarantee. It can miss things and it can be wrong. In an emergency,
> call 999.
>
> Built with Llama.
