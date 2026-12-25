# Progress

| Milestone | State | Notes |
|---|---|---|
| 1. Project setup | Done | Compose app, theme, fonts. The detection code moved in, and its tests still pass |
| 2. UI | Done | Screens 01 to 10, liquid glass tab bar that can be dragged, iOS-style switches, light and dark, onboarding motion, mascot, icons and illustrations |
| 3. Services | Done | Keyboard with the inline warning, suggestions and swipe typing, and the listener wired to Home and Alert detail |
| 4. Model | Done | llama.cpp, fine-tuned Qwen2.5-1.5B, download with resume and SHA-256, progress, rules until ready |
| 5. Privacy | Done | Encrypted history, 30-day limit, delete, no backup, no message text in logs. The policy is public, and **its page needs the new text** |
| 6. Quality | Partly | Tests, large text, dark theme, lint and emulator runs (Android 10 to 16) are in place. **TalkBack, speed and battery need a real phone** |
| 7. Release | Ready to finish | CI signs the AAB with the upload key. Forms and checklist are here. **Needs a Play Console account** |
| 8. Families | Online, not tried out | Optional sign-in, families with codes and roles, alerts for guardians. The database and the function are online. **Signing in and a real alert between two accounts still have to be tried** (`docs/BACKEND_SETUP.md`) |

What is left, in order, is in `docs/RELEASE_CHECKLIST.md`.

## Decisions

- **Rules first, then the model, with one limit.** A crisis that the rules pick out stands unless the model is certain
  that it is harmless, because run 2 often misses distress. The numbers are in `docs/RELEASE.md`.
- **The keyboard never takes text away.** The design shows a card above the keys, so the words stay in the box,
  and *Clear reply* can be undone. The old skeleton removed the text by itself.
- **A call for help is never held back.** The support card appears and the message still sends.
- **The `cloud` version is gone.** The link check with Google broke "messages are only checked on the phone".
- **An alert for a guardian is a kind of risk, a name and a time.** The app has no way to send more, the server no place to
  put it. Only messages that arrive can cause one. What somebody types is never reported, because they would stop writing to
  the people who help them.
- **Alerts need a yes on the member's own phone,** and end with one tap. Guardians see whether they are on.
- **ntfy instead of Firebase.** Alerts do not pass through Google, and the build needs no key file. Without the ntfy app, a
  guardian's phone looks every 15 minutes.
- **The app ID is `app.safetykeyboard`.** The skeleton's `org.example` is not accepted by Play.
- **Settings has a *Checking* group** that is not in the design. It holds the apps to check, *Check a message*
  and the download.
- **A dark theme** that is not in the design. It follows the phone or a choice in Settings, and uses the same greens.
- **English only.** The rules and training data are too.
