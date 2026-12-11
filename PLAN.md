# Deshboard AI — implementation plan

## Project status (checked 2026-12-11)
- Working folder: `~/DeshboardAI` (pre-existing Android project; preserve it).
- Stack: Kotlin + Jetpack Compose, package `com.deshboard.ai`, min SDK 24, compile/target SDK 37.
- All six original 1440×2560 mockups are already in `design/mockups/`; extracted visual assets and color tokens are in `design/assets_extracted/`.
- Kotlin app source is currently absent. Java 17 is installed in Termux; Gradle, an Android SDK path, and a Gradle wrapper were not detected at initial inspection.

## Visual reference screens
1. **Home** — warm off-white canvas, compact top bar, Hinglish hero and desk image, modules-ready chip, large new-chat card, three feature cards, privacy card, persistent three-tab navigation.
2. **Sidebar** — left navigation drawer with profile, selected chat row, history/saved prompts/modules/settings, recent conversations, and help/about; dimmed backdrop and slide animation.
3. **Chat** — model header/status, right-aligned user bubble, left-aligned assistant bubble, timestamps, copy/regenerate actions, attachment/mic/send controls and a keyboard-safe composer.
4. **Modules** — app header, import action, All/Loaded/Not loaded filters, cards for Gemma 2B, Phi 3 Mini and Llama 3.2 1B with size/status/load/unload/delete actions.
5. **Module detail** — back/menu bar, model icon/name/status, size/type/location/last-used metadata, unload/delete/cancel actions, warning banner.
6. **Settings** — profile, Chat/Storage/App groups, default module, Hinglish/streaming switches, font size, imported modules, clear history, theme/about, bottom navigation.

## Implementation sequence
1. Build a single-activity Compose prototype with reusable palette, typography, card, chip, icon-button and bottom-navigation components, using the supplied tokens/assets rather than redrawing them.
2. Implement navigation and state for all six reference screens; wire visible controls (drawer, tabs, filters, toggles, chat composer, module actions, detail, settings) without claiming local inference works until a model runtime is actually connected.
3. Match reference proportions, corner radii, strokes, spacing, icon weight, selected states and transitions; account for status/navigation bars, keyboard resize and smaller screens.
4. Run available static/build checks in Termux, resolve toolchain prerequisites only as needed, assemble a debug APK, and report exact install/test steps plus any device-specific limitations.

## Fidelity and testing notes
- Reference images are portrait 9:16 at 1440×2560; use density-independent sizing and responsive layouts rather than hardcoding screenshot pixels.
- Re-check each screen against the original PNGs on-device. Exact pixel equality depends on display density, system bars, font availability and runtime/device; visual deviations should be measured and corrected after a screenshot comparison.
- First delivery is a UI prototype. Actual on-device AI inference, model downloads, persistence and microphone/file permission behavior require separate integration and device testing.

## Termux build target
- Intended command: `gradle --no-daemon assembleDebug` from this project (or `./gradlew assembleDebug` if a wrapper is safely added).
- Expected output: `app/build/outputs/apk/debug/app-debug.apk`.
- Install/test on the Android device only after a successful build; use Android's package installer and verify launch/navigation on the device.
