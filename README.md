# Keynilo: Android app

It used to be called Safety Keyboard. The app ID and some names in the code still say so, because changing them would
make it a new app that no longer updates the old one.

**[Download Keynilo for Android](https://github.com/Abhiram-745/keynilo/releases/latest)**

A privacy-first safety AI keyboard for teenagers and older adults. A fine-tuned Qwen2.5-1.5B (GGUF Q4_K_M, about 986 MB) runs on the phone through llama.cpp, or SmolLM3-3B (1.9 GB) on phones with 12 GB of memory or more, or Qwen3-0.6B (397 MB) on phones with less than 6 GB. It flags messages as `safe`, `urgency_or_fear`, `financial_or_credential_ask`, `impersonation_or_secrecy` or `harassment_or_self_harm`. Incoming messages are read through NotificationListenerService and drafts through the app's own IME keyboard. A regex pre-filter runs first, and messages and typing never go through an AccessibilityService. The only one is optional, off by default and limited to browsers: it spots fake virus warnings and prizes (`web/PageGuard.kt`). UK support line: Samaritans 116 123.

## Layout

| Path | What it is |
| `design-pack/DESIGN_BRIEF.md` | The UI refinement prompt for Claude Design |
| `design-pack/screens/`, `illustrations/`, `reference/` | Current screen images, transparent illustrations and reference sheets |
| `design-pack/figma/` | The `.fig` export and per-screen PNG exports from Figma (these override the other screenshots) |
| `android/` | The app: Kotlin and Jetpack Compose. Start with `android/android.md` |
| `android/app/src/main/assets/prefilter_rules.json` | Regex pre-filter rules, shared with the Python evaluation |
| `docs/` | `schema.md` (model output contract and prompt), `RELEASE_CHECKLIST.md` (what is left before Google Play), `RELEASE.md` (every release), `BACKEND_SETUP.md` (switching families on), `PRIVACY_POLICY.md` and its web page, `PLAY_DECLARATIONS.md`, the kit README, and notes on the first skeleton |
| `supabase/` | The optional part: tables, rules and the Edge Function for families and guardian alerts |
| `tools/` | The illustration generator, the design comparison, and the check on finished builds |
| `PROGRESS.md` | What is done, what is left, and the decisions made on the way |


The model file (`*.gguf`) is **not** in this repo. The app downloads it on first run and checks its SHA-256.
