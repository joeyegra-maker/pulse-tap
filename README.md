# Pulse Tap

A one-button rhythm tap game that plays the music already on your phone.
Pick a song, tap the screen in time with the beat, build a combo, and beat your best score.

Made for Joseph Onah. Built with Kotlin for Android (Pixel 6, arm64).

## Install

1. Download `PulseTap-1.0.apk` from the Releases page.
2. Open the file on your Pixel 6. If Android asks, allow "Install unknown apps" for your browser or Files app.
3. Open **Pulse Tap**, tap **PLAY**, and allow music access when Android asks.
4. Pick a song. Tap the screen as notes reach the pad.

## How it plays

- One lane. Notes fall to a chunky pad near the bottom.
- Tap anywhere on the play screen to hit.
- `PERFECT!` gives the most points. `GOOD` gives fewer. A missed note breaks your combo.
- The result screen shows your big score, your best score, and your combo.
- The best score is saved on the phone. The game needs no network.

## Screens

| Screen | Colour | What it does |
| --- | --- | --- |
| Home | Coral | Title, pulse disc, best score, big PLAY button |
| Song picker | Grape | Reads music files on the phone, tap a song to start |
| Loading | Plum | Shows "FINDING THE BEAT" while the song is analysed |
| Play | Plum | Falling notes, hit pad, combo, score |
| Result | Yellow | Hero score, rank, best score, stats, PLAY AGAIN / HOME |

## How it works

- `MainActivity` swaps custom drawn views. There are no Material widgets.
- `audio/AudioRepository.kt` reads songs from `MediaStore` and decodes the start of the song to PCM with `MediaExtractor` and `MediaCodec`.
- `game/BeatDetector.kt` finds beats from loudness rises (energy onset peaks).
- `game/GameEngine.kt` builds a fair chart (notes at least 230 ms apart, max 4 notes per second) and judges taps: PERFECT within 80 ms, GOOD within 160 ms, then a MISS.
- Playback uses `MediaPlayer`, and the audio position drives note timing.
- Best score is stored in `SharedPreferences`.

## Build

Needs JDK 17 and the Android SDK (compileSdk 34, build-tools 34.0.0). `ANDROID_HOME` must point at the SDK.

```bash
gradle :app:assembleDebug
gradle :app:assembleRelease
```

- The app has no native C/C++ code. The module sets `abiFilters` to `arm64-v8a`.
- Release signing uses `keystore/pulsetap.jks` if it exists. Keep that file private: anyone with it can sign updates as Pulse Tap. In a fresh clone without the keystore, the release build falls back to the debug signature.
- Fonts (`LuckiestGuy.ttf`, `Fredoka.ttf`, both from Google Fonts, open licences) are in `app/src/main/assets/fonts`. If they are missing, the `fetchFonts` Gradle task downloads them before the build.

## Tests

```bash
gradle :app:testDebugUnitTest          # logic tests + Paparazzi screenshot checks
gradle :app:recordPaparazziDebug       # write or refresh screenshot images
gradle :app:verifyPaparazziDebug       # compare screens with the saved images
```

`ScreenshotTest.kt` renders every screen with Paparazzi at Pixel 6 size: home, picker (list, empty, music locked), loading, play (combo, miss), and result (new best, no new best). The images live in `app/src/test/snapshots/images/`. Run `recordPaparazziDebug` once after a fresh clone to create them.
