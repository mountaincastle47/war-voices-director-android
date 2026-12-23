# War Voices Director (Android)

Native **Kotlin + Jetpack Compose (Material 3)** Android player, DSP mixer, and offline session exporter for continuous, front-aware pre-battle speeches with **narrator bridges** and **bilingual live subtitles**.

> **Note (Public Edition):** This public repository and its release APK contain **zero copyrighted audio assets**. Bring your own licensed or public-domain speech pack folder (`manifest.json` + `clips/*.opus|.flac|.ogg|.wav|.mp3`) via the built-in Android folder picker (**Import Speech Pack Folder…**).

## Features
- **Shuffle-Bag Fair Rotation:** Cycles through 100% of matching speeches before repeating, with zero back-to-back repeats and deterministic seeded playback.
- **Front-Aware Narrator Bridges:** Plays historical narration clips (`role: "narration"`) when transitioning between fronts/operations, plus an instant **Next Front** button and notification action.
- **Bilingual Live Subtitles:** Displays native-language `original_text` alongside italicized English `text` translations in real time, with auto-scroll and memory-safe auto-trim.
- **Background Foreground Service:** Continues playback with the screen off using a partial `WakeLock`, audio focus handling, `MediaSessionCompat`, and lock-screen / notification controls (`Pause/Resume`, `Next Speech`, `Next Front`, `Bed ON/OFF`, `Stop`).
- **48 kHz Stereo DSP & Click-Free Ambience Bed:**
  - `5 ms` lookahead brickwall peak limiter capped at **`-1.5 dBFS`** with live stereo L/R VU meters.
  - Seamless looping ambience bed support with a click-free **`30 ms`** ON/OFF fade ramp.
  - **Analyze Bed & Ratio Lock:** Measures ambience RMS and speech-band energy to set an optimal bed-to-speech volume ratio automatically.
- **Offline Session Exporter:** Renders deterministic 48 kHz 16-bit stereo `.wav` sessions to `Music/VoicesOfWar/` with synced bilingual `.transcript.txt` files in `Downloads/VoicesOfWar/`.

## Custom Speech Pack Schema (`manifest.json`)
Place a `manifest.json` and a `clips/` folder inside any directory on your phone and select it in the app with **Import Speech Pack Folder…**. See [`app/src/public/assets/manifest.example.json`](app/src/public/assets/manifest.example.json) for a full example:

```json
{
  "version": 2,
  "sample_rate": 48000,
  "channels": 2,
  "speeches": [
    {
      "id": "unique_clip_id",
      "title": "Operation: Sector (Faction)",
      "operation": "Operation Name",
      "map": "Sector Name",
      "faction": "Example Faction",
      "language": "German",
      "front": "western",
      "role": "attacker",
      "clip_path": "clips/unique_clip_id.opus",
      "duration_s": 18.0,
      "cues": [
        {
          "start_s": 0.0,
          "end_s": 8.0,
          "original_text": "Vorwärts, Kameraden!",
          "text": "Forward, comrades!"
        }
      ]
    }
  ]
}
```

Supported `front` values: `western`, `italian`, `eastern`, `middle_east`, `air_assault`, `other`.  
Supported `role` values: `attacker`, `defender`, `briefing`, `narration`, `victory`.

## Build from Source
Requirements: JDK 17+, Android SDK 35 (`minSdk = 29`).

```powershell
.\gradlew.bat testPublicDebugUnitTest
.\gradlew.bat assemblePublicRelease
```

The copyright-safe APK is written to `app/build/outputs/apk/public/release/app-public-release.apk`.

## License
MIT License — Copyright (c) 2026 `mountaincastle47`.
