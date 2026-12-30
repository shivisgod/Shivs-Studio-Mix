# 🎧 Shiv's Studio Mix (v5.5 — Android & PC Edition)

**Out-of-Restrictions Audio Mastering, 11.0-Channel Spatial Virtualizer & Bit-Perfect USB DAC Player**  
*Architected & Developed by **Mr. Shiv Kumar Verma** — Free & Open for All Audiophiles, Gamers & Studio Creators.*

---

## 📥 Download Latest Release (v5.5)

* 📱 **Android App (APK):** [Download ShivsStudioMix_v5.5.apk](https://github.com) *(100% Offline • No Ads • Built-In 64-Bit SoXR + Hybrid Dolby HRTF 3D Engine)*
* 💻 **Windows PC App (.exe):** [Download ShivsStudioMix_PC_v5.5.exe](https://github.com) *(Standalone Windows Executable — No Python Required)*
* 🐧 **Linux / macOS / Python Edition:** [Download ShivsStudioMix_Desktop.py](https://github.com) *(Cross-Platform Desktop GUI)*
* 📦 **Previous Archive (v4):** [View All Releases](https://github.com)

---

## ✨ Key Features in v5.5

### 1. Three Spatial DSP Mastering Engines (Switchable in Settings `⚙`)
* **Hybrid Engine (Termux FFmpeg + Dolby Atmos HRTF 3D):** Combines 64-bit `fltp` Linkwitz-Riley sub-bass crossover (`105 Hz`), Meier binaural crossfeed (`bs2b`), Mid/Side phase elevation (`stereotools`), Haas precedence delay, Golden-Ratio 8-tap prime acoustic reflections (`7–53 ms`), and `38 Hz` sub / `18.5 kHz` air contour via 28-bit SoXR.
* **Exact Termux FFmpeg Engine:** Verbatim `make8d` / `maketv` 64-bit SoXR graph with Meier crossfeed and 16-virtual-speaker 360° room array.
* **Dolby Atmos / HRTF 3D Matrix:** Phase-coherent multi-band HRTF + cinematic height and surround object matrix.
* **Channel Matrix (`1.0` to `7.2`) & `maketv` (`5.1` E-AC-3 Dolby MP4):** Converts `.flac`, `.wav`, `.alac`, `.mp3`, `.m4a`, `.opus`, `.dsf`, and `.eac3` tracks into discrete surround files or TV-ready MP4s with embedded cover art.

### 2. Hi-Res Player, Real-Time 360° Modulation & Bit-Perfect USB DAC Engine
* **Real-Time Internal Track 360° Modulation (`0.000 Hz`–`1.000 Hz`):** Live L/R phase and envelope scanner demodulates and re-times circular 360° motion directly inside the audio waveform.
* **64-Bit IEEE-754 TPDF Audio Pipeline & Sigma-Delta DSD Remastering:** Double-precision internal processing with TPDF dithering and 2nd-order sigma-delta noise shaping.
* **Out-of-Restrictions Sample Rate & Bit Depth:** Unlocks `44.1 kHz` through `768 kHz` and `16-bit`, `24-bit`, `32-bit`, and `Float32` while hardware-locking DSD (`DSD64`–`DSD1024`) strictly to your connected USB DAC's real capability (e.g., KZ Acoustics M2).
* **Official Dolby Atmos Sender & Receiver:** Open or share `.eac3`, `.ac3`, `.m4a`, `.mp4`, and `.flac` bitstreams directly with untouched pass-through, Wi-Fi Cast, and Bluetooth 3D Binaural routing.
* **Playback & Hardware Controls:** Adaptive uncropped album art, `.lrc`/embedded lyrics, live FFT visualizer, speed presets (`Super Slowed`, `Slowed`, `Normal 1.0x`, `Fast`, `Super Fast`, `Vinyl Pitch`, `Nightmare`), long-press volume track skip, custom volume steps (`7`–`105`), and direct in-app OTA updates.

### 3. Poweramp-Style Rotary Studio Rack & 11.0-Channel Background Virtualizer
* **Rotary Compressor & 7-Knob Schroeder Reverb:** Precision rotary dials for Attack, Release, Ratio, Frequency, Threshold, Gain, Balance, Damp, Filter, Fade, Pre-Delay, Size, and Mix alongside the 10-Band Graphic Equalizer.
* **11.0-Channel Background Virtualizer (Games & Music):** Auto-detects spatial games (BGMI, CODM, Genshin Impact, Free Fire) or enhances any background music and game app with adjustable Stage Immersion Intensity (`0%–100%`).

---

## 🛠️ Quick Installation

### Android (`ShivsStudioMix_v5.5.apk`)
1. Download **`ShivsStudioMix_v5.5.apk`** from [Latest Releases](https://github.com).
2. Tap the `.apk` file to install and grant **All Files Access** on first launch to scan your music library.
3. Mastered files are saved to `/Internal Storage/Shiv's Conversion/`.

### Windows / PC (`ShivsStudioMix_PC_v5.5.exe`)
1. Download **`ShivsStudioMix_PC_v5.5.exe`** from [Latest Releases](https://github.com) (requires `ffmpeg` installed on your PC).
2. Double-click **`ShivsStudioMix_PC_v5.5.exe`** to launch the desktop mastering studio.

---

## 📋 Developer Log & Roadmap
* **v5.5:** Added standalone Windows `.exe` + cross-platform PC Desktop app, direct in-app OTA updater, 11.0ch background game/music virtualizer, rotary compressor & reverb rack, real-time internal 360° modulation, 64-bit TPDF pipeline, and Dolby Atmos sender/receiver.
* **v5.0:** Added Dual/Hybrid FFmpeg + Dolby HRTF 3D engine, hardware-locked USB DAC DSD, adaptive album art, lyrics, and live FFT spectrum.
* **v4.0:** Initial public Android release with 64-bit SoXR mastering, 1.0–7.2 channel matrix, and 10-band EQ.
* **Upcoming (v6.0):** AI 4-Stem Vocal & Instrument Separation and Android/PC preset sync.
