# 🎧 Shiv's Studio Mix (`v5.5` — Android APK & PC Edition)

**Lead Developer & Architect:** Mr. Shiv Kumar Verma  
**Platforms:** Android (`ShivsStudioMix_v5.5.apk`) & Windows/Linux Desktop (`ShivsStudioMix_Desktop.py` / `ShivsStudioMix_PC_v5.5.exe`)  
**Repository:** [https://github.com/shivisgod/Shivs-Studio-Mix](https://github.com/shivisgod/Shivs-Studio-Mix)

## 📸 App Screenshots (`v5.5`)

| Preview A | Preview B |
| :---: | :---: |
| ![Screenshot 1](screenshots/screen_1.jpg) | ![Screenshot 2](screenshots/screen_2.jpg) |
| ![Screenshot 3](screenshots/screen_3.jpg) | ![Screenshot 4](screenshots/screen_4.jpg) |
| ![Screenshot 5](screenshots/screen_5.jpg) | ![Screenshot 6](screenshots/screen_6.jpg) |
| ![Screenshot 7](screenshots/screen_7.jpg) | ![Screenshot 8](screenshots/screen_8.jpg) |
| ![Screenshot 9](screenshots/screen_9.jpg) | ![Screenshot 10](screenshots/screen_10.jpg) |

---

## ✨ What's New in `v5.5`

* **3-Tier Offline Self-Healing FFmpeg Cascade (`AudioEngine.kt`):** Pre-graph `aresample=async=1:first_pts=0` frame and timestamp normalization paired with a 3-stage automatic fallback cascade eliminates `Error while processing the decoded data for stream #0:0` on both raw Hi-Res FLAC masters and previously processed 8D tracks.
* **Precision Keyboard Entry on All EQ Knobs & Sliders (`EqAndHelpScreens.kt`):** Long-press any rotary knob (`360° Orbit`, `Compressor`, `Reverb`) or slider (`Sub-Bass`, `Stage Separation`, and all 10 EQ bands from `31Hz` to `16kHz`) to open an auto-focused numeric entry modal with haptic feedback, `±` sign toggle, `Zero / Reset`, and `Enter`-key commit.
* **Upgraded USB DAC & DSD Remastering Pipeline (`DacHardware.kt` / `PlayerScreen.kt`):**
  * Unlocks `44.1kHz–768kHz` sample rates and `16-bit`, `24-bit`, `32-bit`, and `Float32` formats across both Android Speakers and external USB DACs while hardware-locking DSD (`DSD64` to `DSD1024x48`) to your connected DAC's real capability (e.g., KZ Acoustics M2 `DSD64`).
  * Dedicated **`DSD Remastering (Auto / Enable / Disable)`** chips, tap-to-off active DSD toggles, and persistent **`Allow 48 kHz-based DSD (x48)`** switching with automatic `44.1x` fallback.
  * Streamlined `Customize Output` dialog with automatic background Dolby Atmos / Chromecast bitstream pass-through handling.
* **Zero-Volume-Change Hardware Track Skipping (`MainActivity.kt`):** Long-press **Volume Up** for `Next Track` and **Volume Down** for `Previous Track` with **zero accidental volume change**, alongside customizable **7 to 105 volume steps** on short taps.
* **Studio Rotary Rack, Compressor Presets & 8-Preset Reverb (`EqAndHelpScreens.kt`):**
  * **`360° Orbit` Rotary Knob** integrated directly into the Equalizer Rotary Rack (`0.000 Hz` – `1.000 Hz`).
  * **Compressor One-Tap Presets:** `Gentle Glue`, `Vocal Punch`, `Bass Tightener`, `Studio Limiter`, and `Analog Master` with 7 rotary controls (`Attack`, `Release`, `Ratio`, `Frequency`, `Threshold`, `Gain`, `Balance`).
  * **8-Preset Reverb Selector Dialog:** `Auditorium`, `Echo`, `Great Hall`, `Light Reverb`, `Scene`, `Small Room`, `Stadium`, and `Studio` paired with a 7-knob Schroeder stereo comb/all-pass matrix.
* **Offline Self-Healing Auto-Coder & Version-Gated Hub (`AutoCoderSelfHeal.kt`):** Live runtime/source diagnostic card in the Help Hub plus an OTA updater that stays hidden until a newer GitHub release is published.

---

## 🏗️ Core Architecture

| Module | Responsibility |
| :--- | :--- |
| **`MainActivity.kt`** | 4-tab Studio UI (`Studio`, `Player & DAC`, `EQ`, `Help`), 3-engine Spatial DSP switcher, ExoPlayer native AC3 / E-AC3 / E-AC3 JOC (Dolby Atmos) / TrueHD / DTS / PCM pipeline, USB DAC auto-pause broadcast receiver, and `onKeyUp`-decoupled volume/track hardware keys. |
| **`AudioEngine.kt` & `StudioScreens.kt`** | Batch & single-track converter exporting to `/storage/emulated/0/Shiv's Conversion/` (`make8d`, `Pro Channel Matrix 1.0 → 7.2`, `maketv` 768k E-AC-3 5.1 MP4) with 28-bit SoXR resampling, Linkwitz-Riley crossovers, and 3-tier self-healing recovery. |
| **`DacHardware.kt` & `PlayerScreen.kt`** | Out-of-restrictions sample rate & bit depth matrix, hardware-verified DSD tier lock, live FFT spectrum visualizer, adaptive uncropped album art, lyrics viewer, and speed/pitch modes (`Super Slowed` to `Super Fast`, `Vinyl Pitch`, `Nightmare`). |
| **`LiveSpatialProcessor.kt`** | Real-time 64-bit IEEE-754 double-precision PCM engine with TPDF dithering, 2nd-order Sigma-Delta DSD noise shaping, 360° circular envelope modulator, 7-knob Schroeder reverb, and 11.0-channel (`7.1.4`) HRTF virtual speaker matrix. |
| **`EqualizerEngine.kt` & `EqAndHelpScreens.kt`** | 10-band EQ (`31Hz–16kHz`, `-12dB` to `+12dB`), `11.0-Channel Background Virtualizer (Games & Music)`, rotary Compressor & Reverb racks, and haptic long-press precision numeric entry. |
| **`SpatialBackgroundService.kt` & `AutoCoderSelfHeal.kt`** | Persistent foreground spatial service, cross-session state persistence (`dsdAllow48`, `orbit360Hz`, `volumeSteps`), offline invariant auditor, and GitHub release installer. |

---

## 🛠️ Offline Termux Build Pipeline

Built 100% offline on Android using **Termux** (`OpenJDK 17/21`, `Gradle 9.4`, `aapt2`, `FFmpeg 9.1`, `Python 3.14`):

```bash
./gradlew assembleDebug --offline --no-daemon \
  -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
```

### Installed Global Termux Shortcuts (`$PREFIX/bin`)
* **`buildshiv`** — Reads `CURRENT_VERSION` (`5.5`) from `SpatialBackgroundService.kt`, compiles the debug APK offline, outputs `/storage/emulated/0/Download/ShivsStudioMix_v5.5.apk`, and archives a timestamped source backup to `/storage/emulated/0/Download/All back-ups/`.
* **`bumpver <version>`** — Synchronizes version strings across Android (`SpatialBackgroundService.kt`, `MainActivity.kt`) and PC (`ShivsStudioMix_Desktop.py`, `build_windows_exe.bat`).
