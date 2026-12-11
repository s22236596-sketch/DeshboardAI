# Deshboard AI

Native Android UI prototype built with Kotlin and Jetpack Compose. The project reuses the six supplied reference screenshots in `design/mockups/` and extracted illustrations/color tokens in `design/assets_extracted/`.

## Screens

- Home dashboard with desk illustration, new-chat card, feature cards, privacy card and bottom navigation.
- Animated navigation drawer with profile, recent chats, modules, settings and help/about entries.
- Chat with model/local status, user/assistant bubbles, copy/regenerate actions and keyboard-aware composer.
- Modules list with All/Loaded/Not Loaded filters and demo load/unload/delete actions.
- Module details with metadata and load/unload/delete/cancel actions.
- Settings with default module, Hinglish/streaming switches, font size/theme controls, storage actions and About.

## Current scope

This is a UI-first prototype. The Gemma/Phi/Llama entries demonstrate the supplied design only; no model runtime, real model import/download, persistent chat database, voice transcription or attachment picker is connected yet. Demo chat replies disclose that the on-device model runtime is not connected. Module load/delete state is in memory and resets when the app restarts.

## Termux build

Project settings currently require Java 17, Gradle 9.6+ and Android SDK platform 37 (see `app/build.gradle.kts`). From this folder:

```sh
gradle :app:assembleDebug
```

Expected output: `app/build/outputs/apk/debug/app-debug.apk`. Java 17 and Gradle are now installed in Termux. An Android SDK path was not present at the last check; the current build attempt will confirm the exact SDK/tooling requirement before any further setup.

## Smoke-test checklist

1. Launch and verify Home layout, hero image, feature cards and bottom tabs.
2. Open/close the drawer; verify slide/fade transition and destinations.
3. Open Chat, send a message, verify latest-message scroll, keyboard resize, copy and regenerate feedback.
4. In Modules, try each filter, open detail pages, and toggle demo load/unload/delete states.
5. In Settings, toggle both switches, cycle default module/font size/theme and open storage/about actions.
6. Compare device screenshots against original 1440×2560 PNGs; system bars, display density and fonts can affect exact pixel matching.
