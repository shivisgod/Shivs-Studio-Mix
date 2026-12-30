# 🎧 Shiv's Studio Mix (v5.5 — Android & PC Edition)

**The Privilege of Out-of-Restrictions Audio Mastering, 11.0ch Spatial Virtualizer & Bit-Perfect USB DAC Player**  
*Architected & Developed by **Mr. Shiv Kumar Verma** — Made Free & Open for All Audiophiles, Gamers & Studio Creators.*

---

## 📥 Download Latest Version (v5.5)

* 📱 **Android App (APK):** [Download ShivsStudioMix_v5.5.apk](https://github.com "Download ShivsStudioMix_v5.5.apk from GitHub Releases") *(100% Offline • No Ads • Built-In FFmpeg SoXR 28-Bit + Hybrid Dolby HRTF 3D Engine)*
* 💻 **PC / Computer Edition (Windows / Linux / macOS):** [Download ShivsStudioMix_Desktop.py](https://github.com "Download ShivsStudioMix_Desktop.py from GitHub Releases") *(Includes `build_windows_exe.bat` & automated GitHub Actions `.exe` builder)*
* 📦 **Previous Archive (v4):** [View All Releases](https://github.com "View all releases on GitHub")

---

## ✨ What's New in v5.5

### 1. 3 Spatial DSP Mastering Engines (Switchable in Settings `⚙`)
* **Hybrid Engine (Termux FFmpeg + Dolby Atmos HRTF 3D):** Merges 64-bit `fltp` Linkwitz-Riley sub-bass crossover (`105 Hz`), Meier binaural crossfeed (`bs2b`), Mid/Side phase elevation (`stereotools`), Haas precedence delay, Golden-Ratio 8-tap prime acoustic reflections (`7–53 ms`), and `38 Hz` sub / `18.5 kHz` air contour via 28-bit SoXR.
* **Exact Termux FFmpeg Engine:** Original verbatim `make8d` / `maketv` 64-bit SoXR filter graph with Meier crossfeed and 16-virtual-speaker 360° room array.
* **Dolby Atmos / HRTF 3D Matrix:** Phase-coherent multi-band HRTF + cinematic height & surround object matrix.
* **Full Channel Matrix (`1.0` to `7.2`) & `maketv` (`5.1` E-AC-3 Dolby MP4):** Converts any track (`.flac`, `.wav`, `.alac`, `.mp3`, `.m4a`, `.opus`, `.dsf`, `.eac3`) into discrete 5.1/7.2 surround or TV-ready MP4s with embedded album art.

### 2. Hi-Res Player, Internal 360° Modulation & Bit-Perfect USB DAC Engine
* **Real-Time Internal Track 360° Modulation (`0.000 Hz`–`1.000 Hz`):** Live phase/envelope scanner demodulates and re-times the circular 360° motion inside the audio waveform itself.
* **64-Bit IEEE-754 TPDF Audio Pipeline & Sigma-Delta DSD Remastering:** Double-precision internal processing with TPDF dithering and 2nd-order sigma-delta noise shaping.
* **Out-of-Restrictions Sample Rate & Bit Depth:** Unlocks `44.1 kHz` through `768 kHz` and `16-bit`, `24-bit`, `32-bit`, and `Float32` while hardware-locking DSD (`DSD64`–`DSD1024`) strictly to your connected USB DAC's real capability (e.g., KZ Acoustics M2).
* **Official Dolby Atmos Sender & Receiver:** Open or share `.eac3` / `.ac3` / `.m4a` / `.mp4` / `.flac` bitstreams directly with untouched pass-through and Wi-Fi Cast / Bluetooth 3D Binaural routing.
* **Adaptive Uncropped Album Art, `.lrc`/Embedded Lyrics, Live FFT Visualizer & Speed Presets:** Includes `Super Slowed`, `Slowed`, `Normal 1.0x`, `Fast`, `Super Fast`, `Vinyl Pitch`, and `Nightmare` modes, plus Long-Press Volume Track Skip and Custom Volume Steps (`7` to `105`).

### 3. Poweramp-Style Rotary Studio Rack & 11.0ch Background Virtualizer
* **Rotary Compressor & 7-Knob Schroeder Reverb:** Precision rotary dials for Attack, Release, Ratio, Frequency, Threshold, Gain, Balance, Damp, Filter, Fade, Pre-Delay, Size, and Mix alongside the 10-Band Graphic Equalizer.
* **11.0-Channel Background Virtualizer (Games & Music):** Auto-detects spatial games (BGMI, CODM, Genshin Impact, Free Fire) or enhances any background music and game app with adjustable Stage Immersion Intensity (`0%–100%`).

---

## 🛠️ How to Install

### Android (`ShivsStudioMix_v5.5.apk`)
1. Open the [Latest Release Page](https://github.com "Download ShivsStudioMix_v5.5.apk") and download **`ShivsStudioMix_v5.5.apk`**.
2. Tap the downloaded `.apk` file and allow installation from your browser/file manager if prompted.
3. Open **Shiv's Studio Mix**, grant **All Files Access** to scan your lossless library, and enjoy! Mastered tracks are saved to `/Internal Storage/Shiv's Conversion/`.

### PC / Computer (`ShivsStudioMix_Desktop.py` / `.exe`)
1. Install **Python 3.10+** and ensure **`ffmpeg`** is in your system PATH.
2. Run `python ShivsStudioMix_Desktop.py` (or double-click `build_windows_exe.bat` on Windows to generate `ShivsStudioMix_PC_v5.5.exe`).
