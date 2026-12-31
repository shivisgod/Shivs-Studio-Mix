# 🎧 Shiv's Studio Mix (`v6.0` Final Master — Android APK & PC Edition)

**Lead Developer & Architect:** Mr. Shiv Kumar Verma  
**Platforms:** Android (`ShivsStudioMix_v6.0.apk`) & Windows/Linux Desktop (`ShivsStudioMix_Desktop.py` / `ShivsStudioMix_PC_v6.0.exe`)  
**Repository:** [https://github.com/shivisgod/Shivs-Studio-Mix](https://github.com/shivisgod/Shivs-Studio-Mix)

## 📸 App Screenshots (`v6.0` Final Master)

| Preview A | Preview B |
| :---: | :---: |
| ![Screenshot 1](screenshots/screen_1.jpg) | ![Screenshot 2](screenshots/screen_2.jpg) |
| ![Screenshot 3](screenshots/screen_3.jpg) | ![Screenshot 4](screenshots/screen_4.jpg) |
| ![Screenshot 5](screenshots/screen_5.jpg) | ![Screenshot 6](screenshots/screen_6.jpg) |
| ![Screenshot 7](screenshots/screen_7.jpg) | ![Screenshot 8](screenshots/screen_8.jpg) |
| ![Screenshot 9](screenshots/screen_9.jpg) | ![Screenshot 10](screenshots/screen_10.jpg) |
| ![Screenshot 11](screenshots/screen_11.jpg) |  |

---

## ✨ What's New in `v6.0` (Final Master Edition)

* **Zero-Distortion Anti-Aliased 64-Bit DSP Engine (`LiveSpatialProcessor.kt`):** 4th-order Nyquist anti-aliasing low-pass filter + `tanh` soft-knee mastering limiter + hardware DAC buffer flush (`onFlush()`) eliminating ultrasonic ringing on `Vinyl Pitch`, `Nightmare`, `Mid Slowed`, and `Mid Fast`.
* **Real-Time Synced Karaoké Lyrics Highlighting (`AudioEngine.kt` & `PlayerScreen.kt`):** 64-bit `Long`-offset parser supporting **50 MB – 500 MB+ 24-bit/192kHz FLAC** Vorbis `LYRICS`, ID3v2.3/2.4 `USLT`, MP4 `©lyr`, and `.lrc` files with cross-folder lookup and live line-by-line Karaoké highlighting + tap-to-seek.
* **JBL Bar MultiBeam & Dolby Atmos Acoustic Thrower (`AudioEngine.kt` & `StudioScreens.kt`):** Phase-coherent center dialogue lock (`FC`), Haas-free side-wall acoustic beam throwers (`FL`/`FR` + `BL`/`BR`), and `115 Hz` LFE crossover in `768 kbps E-AC-3 5.1` (`maketv`).
* **Material You Expressive Bento UI & Full Horizontal Studio Sliders (`MainActivity.kt` & `EqAndHelpScreens.kt`):** All rotary knobs (`360° Orbit`, `4-Stem AI`, `Compressor`, `Reverb`) converted to Material You horizontal sliders with haptic long-press precision numeric keyboard entry and persistent On/Off state across tabs.
* **v6.0 Studio AI 4-Stem Separator & Android ↔ PC Sync:** Real-time `Vocals`, `Drums`, `Bass`, and `Melody` stem sliders with one-tap `Vocal Solo`, `Karaoke / Inst`, and JSON sync between Android and PC.
* **Live Notification Bar Self-Healing Auto-Coder (`SpatialBackgroundService.kt` & `AutoCoderSelfHeal.kt`):** Real-time DSP & invariant monitor in the Android notification shade with one-tap **`Self-Heal & Audit`**.
