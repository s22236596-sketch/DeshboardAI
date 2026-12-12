# Deshboard AI

Native Android UI prototype built with Kotlin and Jetpack Compose. The project reuses the six supplied reference screenshots in `design/mockups/` and extracted illustrations/color tokens in `design/assets_extracted/`.

## Screens

- Home dashboard with desk illustration, new-chat card, feature cards, privacy card and bottom navigation.
- Animated navigation drawer with profile, recent chats, modules, settings and help/about entries.
- Chat with model/local status, user/assistant bubbles, copy/regenerate actions and keyboard-aware composer.
- Modules list with All/Loaded/Not Loaded filters and demo load/unload/delete actions.
- Module details with metadata and load/unload/delete/cancel actions.
- Settings with default module, Hinglish/streaming switches, font size/theme controls, storage actions and About.

## What is real now (v0.4.x)

On-device Gemma via LiteRT-LM (.litertlm), saved chats, Tavily web search / read page / images / download cards, direct file download into Downloads/DeshboardAI. See BUG_REPORT.md for tested bugs and fixes.

## Original prototype scope (historical)

This is a UI-first prototype. The Gemma/Phi/Llama entries demonstrate the supplied design only; no model runtime, real model import/download, persistent chat database, voice transcription or attachment picker is connected yet. Demo chat replies disclose that the on-device model runtime is not connected. Module load/delete state is in memory and resets when the app restarts.

## Termux build (local, verified 2026-12-12)

Built fully on the phone, no GitHub Actions needed:

```sh
./build-termux.sh      # runs gradle :app:assembleDebug, copies APK to /sdcard/Download
```

Output: `app/build/outputs/apk/debug/app-debug.apk` (about 19 MB, takes ~10 min on the phone).

One-time setup already done on this phone: Termux `aapt2` + `openjdk-17` + `gradle` packages; SDK in `~/android-sdk`
(`platforms/android-37.0` with an `android-37` symlink, `build-tools/36.0.0` with `aapt2` linked to Termux's aarch64 one,
`licenses/` accepted); `android.aapt2FromMavenOverride=$PREFIX/bin/aapt2` in `~/.gradle/gradle.properties`.
`local.properties` (sdk.dir) is git-ignored.

## Smoke-test checklist

1. Launch and verify Home layout, hero image, feature cards and bottom tabs.
2. Open/close the drawer; verify slide/fade transition and destinations.
3. Open Chat, send a message, verify latest-message scroll, keyboard resize, copy and regenerate feedback.
4. In Modules, try each filter, open detail pages, and toggle demo load/unload/delete states.
5. In Settings, toggle both switches, cycle default module/font size/theme and open storage/about actions.
6. Compare device screenshots against original 1440×2560 PNGs; system bars, display density and fonts can affect exact pixel matching.
