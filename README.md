# Safety Keyboard: Android app

> **Design source of truth:** Figma file https://www.figma.com/design/9oflr89DcvHuyN08fnry6X/Safety-App (link access: anyone can edit). Treat it as the source of truth for all UI work.

A privacy-first safety AI keyboard for teenagers and older adults. A fine-tuned Llama-3.2-1B (GGUF Q4_K_M, about 808 MB) runs on the phone through llama.cpp. It flags messages as `safe`, `urgency_or_fear`, `financial_or_credential_ask`, `impersonation_or_secrecy` or `harassment_or_self_harm`. Incoming messages are read through NotificationListenerService and drafts through the app's own IME keyboard. A regex pre-filter runs first, and there is no AccessibilityService. UK support line: Samaritans 116 123.

## Layout

| Path | What it is |
|---|---|
| `BUILD_BRIEF.md` | The build prompt for Claude Code: architecture, model download, privacy, Play Store readiness, tests and milestones |
| `design-pack/DESIGN_BRIEF.md` | The UI refinement prompt for Claude Design |
| `design-pack/screens/`, `illustrations/`, `reference/` | Current screen images, transparent illustrations and reference sheets |
| `design-pack/figma/` | The `.fig` export and per-screen PNG exports from Figma (these override the other screenshots) |
| `android/` | The app: Kotlin and Jetpack Compose. Start with `android/android.md` |
| `android/app/src/main/assets/prefilter_rules.json` | Regex pre-filter rules, shared with the Python evaluation |
| `docs/` | `schema.md` (model output contract and prompt), `RELEASE_CHECKLIST.md` (what is left before Google Play), `RELEASE.md` (every release), `BACKEND_SETUP.md` (switching families on), `PRIVACY_POLICY.md` and its web page, `PLAY_DECLARATIONS.md`, the kit README, and notes on the first skeleton |
| `supabase/` | The optional part: tables, rules and the Edge Function for families and guardian alerts |
| `tools/` | The illustration generator, the design comparison, and the check on finished builds |
| `PROGRESS.md` | What is done, what is left, and the decisions made on the way |

## Build the app

```bash
git submodule update --init --depth 1 android/llama.cpp
```

```bash
cd android && ./gradlew :app:assembleDebug
```

GitHub Actions also builds a debug APK and a release AAB for every push. They are under *Artifacts* on each run of the
Android workflow.

The model file (`*.gguf`) is **not** in this repo. The app downloads it on first run and checks its SHA-256.
