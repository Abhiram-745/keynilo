# Progress

| Milestone | State | Notes |
|---|---|---|
| 1. Project setup | Done | Compose app, theme, fonts. The detection code moved in, and its tests still pass |
| 2. UI | Done | Screens 01 to 10, glass tab bar, onboarding motion, redrawn mascot, icons and illustrations |
| 3. Services | Done | Keyboard with the inline warning, and the listener wired to Home and Alert detail |
| 4. Model | Done | llama.cpp, fine-tuned run 2, download with resume and SHA-256, progress, rules until ready |
| 5. Privacy | Done | Encrypted history, 30-day limit, delete, no backup, no message text in logs |
| 6. Quality | Partly | Tests, large text, dark theme, lint and emulator runs (Android 10 to 16) are in place. **TalkBack, speed and battery need a real phone** |
| 7. Release | Ready to finish | AAB, forms and checklist are here. **Needs your upload key and a public privacy policy** |

What is left, in order, is in `docs/RELEASE.md`.

## Decisions

- **Rules first, then the model, with one limit.** A crisis that the rules pick out stands unless the model is certain
  that it is harmless, because run 2 often misses distress. The numbers are in `docs/RELEASE.md`.
- **The keyboard never takes text away.** The design shows a card above the keys, so the words stay in the box,
  and *Clear reply* can be undone. The old skeleton removed the text by itself.
- **A call for help is never held back.** The support card appears and the message still sends.
- **The `cloud` version is gone.** The link check with Google broke "no network except the model download".
- **The app ID is `app.safetykeyboard`.** The skeleton's `org.example` is not accepted by Play.
- **Settings has a *Checking* group** that is not in the design. It holds the apps to check, *Check a message*
  and the download.
- **A dark theme** that is not in the design. It follows the phone, and uses the same greens.
- **English only.** The rules and training data are too.
