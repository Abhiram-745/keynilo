# What is left before Google Play

The app is built, and the tests run on every push. The steps below need a person: a decision, an account or a real
phone. They are in the order that saves the most waiting. Google's rules were checked on 23 December 2026.

## 1. Decide

- [ ] **The app ID.** It is `app.safetykeyboard`, in `android/app/build.gradle.kts`. It can never change after the
      first upload.
- [ ] **Who it is for.** The design fits *13 to 15, 16 to 17, 18 and over*. With under-13s, Google's whole Families
      policy applies.
- [ ] **The developer account.** A personal account made after 13 November 2023 must first run a closed test with at
      least 12 people who stay in it for 14 days in a row. Start finding them now, because nothing else takes as long.
      [Google's page about it](https://support.google.com/googleplay/android-developer/answer/14151465).

## 2. The upload key

Without it, the release bundle from GitHub is unsigned and Play refuses it.

- [ ] Make the key, and keep it and its password somewhere safe outside this repository:

  ```bash
  keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
  ```

- [ ] Add it to GitHub, under *Settings > Secrets and variables > Actions*, as repository secrets with exactly these names:

  | Secret | What goes in it |
  |---|---|
  | `UPLOAD_KEYSTORE_BASE64` | What `base64 -w0 upload.jks` prints. On a Mac: `base64 -i upload.jks` |
  | `UPLOAD_KEYSTORE_PASSWORD` | The password of the file |
  | `UPLOAD_KEY_ALIAS` | The name of the key: `upload`. You can leave this one out if it is called that |
  | `UPLOAD_KEY_PASSWORD` | The password of the key. You can leave this one out too: the command above gives both the same one |

- [ ] Run the Android workflow again, or push something. The summary page of the run now says one of these:

  | On the summary page | What it means |
  |---|---|
  | "signed and ready for Google Play", and a fingerprint | Download `safety-keyboard-release-aab` and upload it to Play |
  | "not signed, because there is no key" | None of the four secrets is there. The run stays green |
  | "not signed, because the key is not complete" | It names the secret that is still missing. The run stays green |
  | Anything else, and the run is red | The key is there but does not work. The message says which secret to look at |

- [ ] In Play Console, let Google keep the app signing key (*Play App Signing*). Then a lost upload key can be replaced. It
      also shows the fingerprint of the upload key, which should be the one from the summary page.

**How it works:** the bundle is built unsigned. One step after the build, `tools/sign_bundle.py`, gets the secrets, signs the
bundle, and reads it again to see that the signature is there. So no plugin or library that takes part in the build ever sees
your key. `tools/test_sign_bundle.py` tries this on every push with keys that it makes and throws away.

GitHub hides the value of every secret in its logs. The name of the key is one of them, so the word "upload" shows up there
as `***`. That is harmless.

To build a signed bundle on your own computer, put `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in
`android/keystore.properties`. Git ignores that file.

## 3. The privacy policy

- [ ] **Contact email:** add it to `docs/PRIVACY_POLICY.md`, where it says TODO. It is the only TODO. Play Console asks
      for a contact email for the store page too. Both are public, so do not use a private address.
- [ ] Have someone with legal knowledge read it.
- [ ] **Public page:** put it on an ordinary web page. Google accepts no PDF, no login and no page that is blocked in some
      countries. This repository is private, so a link to the file here does not work.
- [ ] **Link in the app:** set `safety.privacy.url` in `android/gradle.properties`. *About your privacy* then shows
      *Full privacy policy*. Google wants the link in the app as well as on the store page.
- [ ] Give the same address to Play Console, under *App content > Privacy policy*.

## 4. Data safety form

Drafted from what the code does. Every app must fill in this form, also one that collects nothing.

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data encrypted in transit? | Only asked after a *Yes* |
| Can users ask for their data to be deleted? | Only asked after a *Yes* |

**Why "No" is right.** Google says that "collect" means "transmitting data from your app off a user's device", and that
what is processed only on the device does not need to be disclosed. This is what the app touches:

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

- **The model download** is the only network request. It sends no name, identifier or message, but GitHub sees an IP address,
  as with any download. The app never works out a place from it. If you move the file to a server of your own,
  check what that server logs, and answer again if it keeps something about a person.
- **Asking a trusted person** opens the phone's own messaging app with a text that the person can read and change
  before they send it. The app sends nothing itself.
- **Android's own crash reports**, which people can agree to share with Google, are not the app's collection.

If somebody adds analytics, crash reporting, a login or a server later, this form and the policy are wrong from that day.

What holds this in place: `PrivacyTest` fails when a second file opens a connection, or when any web page but the policy can be opened. Backup is off in the
manifest. The keyboard and the listener write nothing about messages to the log.

## 5. The other forms

The words are in [PLAY_DECLARATIONS.md](PLAY_DECLARATIONS.md).

- [ ] **Ads:** none.
- [ ] **App access:** everything works without a login. Tell the reviewers how to see a warning: *Settings > Check a
      message*, and paste "Hi mum, new number, can you send £300 today?".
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
