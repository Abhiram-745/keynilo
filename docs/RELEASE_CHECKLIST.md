# What is left before Google Play

The app is built, and the tests run on every push. The steps below need a person: a decision, an account or a real
phone. They are in the order that saves the most waiting. Google's rules were checked on 23 December 2026.

## 1. Decide

- [ ] **The app ID.** It is `app.safetykeyboard`, in `android/app/build.gradle.kts`. It can never change after the
      first upload.
- [ ] **Who it is for.** The design fits *13 to 15, 16 to 17, 18 and over*. With under-13s, Google's whole Families
      policy applies.
- [ ] **Families in the first release, or later?** Google's rules on monitoring could stand in the way.
      [PLAY_DECLARATIONS.md](PLAY_DECLARATIONS.md#family-alerts-and-googles-rules-on-monitoring) has the three choices. Later is the
      safest one, and takes one line. If you publish with families, do [BACKEND_SETUP.md](BACKEND_SETUP.md) first, step 5 included.
- [ ] **The developer account.** A personal account made after 13 November 2023 must first run a closed test with at
      least 12 people who stay in it for 14 days in a row. Start finding them now, because nothing else takes as long.
      [Google's page about it](https://support.google.com/googleplay/android-developer/answer/14151465).

## 2. The upload key

Done: GitHub signs the release bundle with it. Its SHA-256 fingerprint is
`52:17:55:E7:CC:B2:0C:C2:50:85:32:CC:CA:7C:66:06:A1:F9:62:89:8D:8A:E8:41:19:01:0B:79:90:4C:91:69`.

- [x] Make the key, and keep it and its password somewhere safe outside this repository:

  ```bash
  keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
  ```

- [x] Add it to GitHub, under *Settings > Secrets and variables > Actions*, as repository secrets with exactly these names:

  | Secret | What goes in it |
  |---|---|
  | `UPLOAD_KEYSTORE_BASE64` | What `base64 -w0 upload.jks` prints. On a Mac: `base64 -i upload.jks` |
  | `UPLOAD_KEYSTORE_PASSWORD` | The password of the file |
  | `UPLOAD_KEY_ALIAS` | The name of the key: `upload`. You can leave this one out if it is called that |
  | `UPLOAD_KEY_PASSWORD` | The password of the key. You can leave this one out too: the command above gives both the same one |

- [x] Run the Android workflow again, or push something. The summary page of the run now says one of these:

  | On the summary page | What it means |
  |---|---|
  | "signed and ready for Google Play", and a fingerprint | Download `safety-keyboard-release-aab` and upload it to Play |
  | "not signed, because there is no key" | None of the four secrets is there. The run stays green |
  | "not signed, because the key is not complete" | It names the secret that is still missing. The run stays green |
  | Anything else, and the run is red | The key is there but does not work. The message says which secret to look at |

- [ ] In Play Console, let Google keep the app signing key (*Play App Signing*). Then a lost upload key can be replaced. It
      also shows the fingerprint of the upload key, which should be the one above.

**How it works:** the bundle is built unsigned. One step after the build, `tools/sign_bundle.py`, gets the secrets, signs the
bundle, and reads it again to see that the signature is there. So no plugin or library that takes part in the build ever sees
your key. `tools/test_sign_bundle.py` tries this on every push with keys that it makes and throws away.

GitHub hides the value of every secret in its logs. The name of the key is one of them, so the word "upload" shows up there
as `***`. That is harmless.

To build a signed bundle on your own computer, put `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in
`android/keystore.properties`. Git ignores that file.

## 3. The privacy policy

- [x] **Contact email:** abhiramkakarla1@gmail.com, in `docs/PRIVACY_POLICY.md` and on *About your privacy* in the app
      (`safety.contact.email` in `android/gradle.properties`). Give Play Console the same one for the store page. It is public.
- [ ] Have someone with legal knowledge read it.
- [x] **Public page:** https://raw.githack.com/Abhiram-745/safety-keyboard-privacy/main/
- [ ] **Bring that page up to date.** It still has the text from before families and alerts. Put
      `docs/privacy-page/index.html` from here in its place, in the `safety-keyboard-privacy` repository. Do it before the first
      upload: an app that does more than its policy says is refused.
- [x] **Link in the app:** `safety.privacy.url` in `android/gradle.properties`. *About your privacy* shows
      *Full privacy policy*. Google wants the link in the app as well as on the store page.
- [ ] Give the same address to Play Console, under *App content > Privacy policy*.

## 4. Data safety form

Drafted from what the code does. Every app must fill in this form, also one that collects nothing. The answers depend on
whether families are in the build.

| Question | With families, as the app is now | Without (`supabase.url` empty) |
|---|---|---|
| Does your app collect or share any of the required user data types? | **Yes**, the five below | **No** |
| Is all of the user data encrypted in transit? | **Yes.** The app refuses connections without encryption | Not asked |
| How can people make an account? | *Username and other authentication* (email and a code), and *OAuth* (Google) | *My app does not allow users to create an account* |
| Where can they ask for the account to be deleted? | `https://raw.githack.com/Abhiram-745/safety-keyboard-privacy/main/#deleting-your-account` | Not asked |
| Can they ask for some data to be deleted, but keep the account? | **Yes.** Leaving the family does that | Not asked |

**With families**, this is what is *collected*. All of it is optional, none of it is handled "ephemerally", and the purposes are
*App functionality*, and for the first three also *Account management*:

| Google's type | What it is |
|---|---|
| Personal info: Name | The first name that somebody gives to their family |
| Personal info: Email address | For signing in, at Clerk |
| Personal info: User IDs | The account's number at Clerk |
| Personal info: Other info | Alerts: the kind of risk of a message that came in, and when. Only of members who said yes |
| Device or other IDs | The number by which Google wakes a guardian's phone, and where the ntfy app takes in alerts for guardians who connect it |

**Shared: No.** Clerk, Supabase and ntfy work for the app, which Google calls *service providers*. What guardians and the rest of the
family see was agreed to on a page that says so, which Google does not count as sharing either.

**Messages: No, in both cases.** Google says that "collect" means "transmitting data from your app off a user's device", and that
what is processed only on the device does not need to be disclosed. This is what the app touches without a family:

| Google's type | What the app does with it | Leaves the phone? |
|---|---|---|
| Messages (SMS, MMS, other in-app messages) | Reads notifications of the chosen chat apps, and what is typed there. Keeps flagged messages for 30 days, encrypted | No |
| Contacts | No access to the address book. Keeps the trusted people that somebody types in, encrypted | No |
| Personal info: name | Keeps a first name, if somebody gives one, for the greeting | No |
| App activity: other user-generated content | Keeps new words that were typed more than once, encrypted, at most 500 | No |
| App activity: app interactions | Keeps the number of messages checked per day for a week | No |
| App info and performance: crash logs, diagnostics | No crash reporting or analytics library in the app | No |
| Location, financial info, health, photos, audio, files, calendar, web history, device IDs | Not touched. A message can mention such things, and then the first row applies | No |

**Three things to know before you press Submit:**

- **The model download** is the only network request that somebody without a family ever makes. It sends no name,
  identifier or message, but GitHub sees an IP address, as with any download. The app never works out a place from it. If you
  move the file to a server of your own, check what that server logs, and answer again if it keeps something about a person.
- **Asking a trusted person** opens the phone's own messaging app with a text that the person can read and change
  before they send it. The app sends nothing itself.
- **Android's own crash reports**, which people can agree to share with Google, are not the app's collection.

If somebody adds analytics, crash reporting or another server later, this form and the policy are wrong from that day.

What holds this in place: `PrivacyTest` fails when another file opens a connection, when the family code gets to see a
message, when a library brings a new permission or a tracker, and when the policy and its page differ. `FamilyTest` checks that
an alert is a kind and a time, and the server refuses anything more. Backup is off in the manifest. The keyboard and the
listener write nothing about messages to the log.

## 5. The other forms

The words are in [PLAY_DECLARATIONS.md](PLAY_DECLARATIONS.md).

- [ ] **Ads:** none.
- [ ] **App access:** everything but families works without a login. Tell the reviewers how to see a warning: *Settings > Checking > Check a
      message*, and paste "Hi mum, new number, can you send £300 today?". For families they need an account. Signing in
      takes Google or a code from an email, so give them the address and password of a mailbox that you made for this.
- [ ] **Target audience and content**, from step 1, and the **content rating** questionnaire.
- [ ] **Permissions:** the reasons for notification access and the background download, if Play asks. Record the
      video that `PLAY_DECLARATIONS.md` describes on a real phone.
- [ ] **Store page:** the name, both descriptions, and the pictures in `docs/play/`.
- [ ] Look through *App content* for forms that are newer than this list.

## 6. A real phone

No part of this app has run on a real phone yet, only on emulators. Do section 4 of [RELEASE.md](RELEASE.md#4-phone-tests)
on one phone from about 2020 and one current one. These cannot be judged anywhere else:

- [ ] How typing feels: speed, vibration, suggestions and mended slips.
- [ ] How long the model takes to answer, and what it does to heat and battery over a day.
- [ ] A phone with 4 GB of memory with many apps open.
- [ ] TalkBack, by ear.

## 7. Upload

- [ ] Section 3 of [RELEASE.md](RELEASE.md#3-every-release): version, helpline numbers, green workflow.
- [ ] Internal testing first. Installing from Play also avoids Android's "Restricted setting" message, which
      blocks notification access for apps from elsewhere.
- [ ] Read the pre-launch report.
- [ ] Closed test, if your account needs it. Then ask for production access.
- [ ] Release to a small share of people first, and watch *Android vitals* for crashes.

**Good to know:** the app targets Android 16 (API 36), which Google has required for new apps since 31 August 2026. The next
step up usually comes each August.
