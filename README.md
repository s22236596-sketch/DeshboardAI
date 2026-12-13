# Deshboard AI

An Android chat app (Kotlin, Jetpack Compose) that runs a small language model on the phone itself, with optional web search. It talks Hinglish by default and the notes in this repo (`BUG_REPORT.md`, `PLAN_*.md`) are written in Hinglish too.

## What it does (v0.6.x)

- On-device chat with Gemma through LiteRT-LM. You import the `.litertlm` model files yourself; none are in this repo.
- Saved chats, message copy / edit / regenerate / continue, Low / Medium / Max answer modes.
- Optional web search and page reading through [Tavily](https://tavily.com). You paste your own key in Settings; it is stored in the app's private storage and is never part of the source.
- Images in answers, source chips, download cards. Files are saved to `Downloads/DeshboardAI`, and a running download can be cancelled.
- Searches on the Play Store, YouTube, GitHub and similar sites, and an in-app browser with a basic ad block.
- Attachments: photo, video (a few frames), PDF, zip, docx / xlsx / pptx and text files. Photos and video need a vision-capable model such as Gemma.
- The app answers some things in code instead of by the model: the clock, what it can do, alarms, and checks on links and sources.
- It does not look for unofficial copies of episodes, movies, or cracked / mod files.

## Privacy

With web search off, chats stay on the phone. With it on, the text of a question is sent to Tavily and pages are fetched from the internet.

## Build

Built on an Android phone with Termux, no CI: `./build-termux.sh` runs `gradle :app:assembleDebug` and copies the APK to `/sdcard/Download`. It needs `openjdk-17`, `gradle` and `aapt2` from Termux and an Android SDK in `~/android-sdk` (`local.properties` is git-ignored). Unit tests: `gradle :app:testDebugUnitTest`.

## State

Unit tests pass on every round (see `BUG_REPORT.md`). UI changes are tested on a real phone in rounds; the newest round's checklist is at the end of that file.

## License

No license file yet, so the usual default applies: all rights reserved by the owner.
