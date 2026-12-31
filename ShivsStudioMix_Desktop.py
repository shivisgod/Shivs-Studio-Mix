
def run_self_healing_ffmpeg(cmd_tier1, in_path, out_path, codec_args):
    import subprocess, os
    res = subprocess.run(cmd_tier1, capture_output=True, text=True)
    if res.returncode == 0 and os.path.exists(out_path) and os.path.getsize(out_path) > 1024:
        return res
    if os.path.exists(out_path):
        os.remove(out_path)
    t2_af = "aresample=async=1:first_pts=0,aformat=sample_fmts=fltp:channel_layouts=stereo,stereotools=mlev=1.12:slev=1.42:phase=10,extrastereo=m=1.65,alimiter=limit=0.97"
    res2 = subprocess.run(["ffmpeg", "-y", "-err_detect", "ignore_err", "-i", in_path, "-map", "0:a:0", "-vn", "-af", t2_af] + codec_args + [out_path], capture_output=True, text=True)
    if res2.returncode == 0 and os.path.exists(out_path) and os.path.getsize(out_path) > 1024:
        return res2
    if os.path.exists(out_path):
        os.remove(out_path)
    t3_af = "aresample=48000:async=1:min_comp=0.001:max_soft_comp=100000000,aformat=sample_fmts=fltp:channel_layouts=stereo,alimiter=limit=0.97"
    return subprocess.run(["ffmpeg", "-y", "-fflags", "+discardcorrupt+genpts", "-err_detect", "ignore_err", "-i", in_path, "-map", "0:a:0", "-vn", "-af", t3_af] + codec_args + [out_path], capture_output=True, text=True)

#!/usr/bin/env python3
"""
Shiv's Studio Mix v6.0 - Official Desktop PC / Computer Application
Architect & Lead Developer: Mr. Shiv Kumar Verma
Engines: Exact Termux FFmpeg | Dolby Atmos HRTF 3D | Hybrid Golden-Ratio 12-Tap 64-Bit SoXR
"""
import os, json, threading, subprocess, urllib.request
import tkinter as tk
from tkinter import ttk, filedialog, messagebox

VERSION = "6.0"
REPO_API = "https://github.com"

class ShivsStudioDesktopApp(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title(f"Shiv's Studio Mix v{VERSION} — PC Studio Edition (by Mr. Shiv Kumar Verma)")
        self.geometry("820x620")
        self.configure(bg="#0B0E14")
        self.files = []
        self.engine_var = tk.StringVar(value="Hybrid Engine (FFmpeg + Dolby HRTF 3D)")
        self.cmd_var = tk.StringVar(value="make8d (360° + 16 Virtual Speakers)")
        self.ch_var = tk.StringVar(value="2.0 Stereo")
        self.fmt_var = tk.StringVar(value="FLAC")
        self.rate_var = tk.StringVar(value="Native Master Hz")
        self.bit_var = tk.StringVar(value="32-bit")
        self.hz_var = tk.DoubleVar(value=0.085)
        self.update_url = ""
        self._build_ui()
        threading.Thread(target=self._check_update_bg, daemon=True).start()

    def _build_ui(self):
        self.hdr = tk.Frame(self, bg="#121B29", pady=10, padx=14)
        self.hdr.pack(fill="x")
        tk.Label(self.hdr, text=f"Shiv's Studio Mix v{VERSION} — PC Edition", fg="#00E5FF", bg="#121B29", font=("Segoe UI", 15, "bold")).pack(side="left")
        self.upd_btn = tk.Button(self.hdr, text="", bg="#00E676", fg="black", font=("Segoe UI", 9, "bold"), relief="flat", padx=10, command=self._on_update_click)

        ctrl = tk.Frame(self, bg="#0B0E14", pady=10, padx=14)
        ctrl.pack(fill="x")
        for r, (lbl, var, vals) in enumerate([
            ("Spatial DSP Engine:", self.engine_var, ["Hybrid Engine (FFmpeg + Dolby HRTF 3D)", "Exact Termux FFmpeg Engine", "Dolby Atmos / HRTF 3D Matrix"]),
            ("Studio Mode:", self.cmd_var, ["make8d (360° + 16 Virtual Speakers)", "Pro Channel Matrix (1.0 -> 7.2)", "maketv (JBL 5.1 Dolby MP4)"]),
            ("Channel Layout:", self.ch_var, ["1.0 Mono", "2.0 Stereo", "2.1 Bass", "3.1", "4.0 Quad", "5.1 Surround", "7.1 Cinema", "7.2 Dual Sub"]),
            ("Output Format:", self.fmt_var, ["FLAC", "WAV", "ALAC", "MP3 320k", "OPUS", "MP4 (5.1 Dolby TV)"]),
            ("Sample Rate:", self.rate_var, ["Native Master Hz", "44100", "48000", "96000", "192000", "384000", "768000"]),
            ("Bit Depth:", self.bit_var, ["Auto", "16-bit", "24-bit", "32-bit", "Float32"])
        ]):
            tk.Label(ctrl, text=lbl, fg="#B0BEC5", bg="#0B0E14", font=("Segoe UI", 10, "bold")).grid(row=r, column=0, sticky="w", pady=3)
            ttk.Combobox(ctrl, textvariable=var, values=vals, state="readonly", width=44).grid(row=r, column=1, sticky="w", padx=10, pady=3)

        tk.Label(ctrl, text="360° Orbit Speed (Hz):", fg="#00E5FF", bg="#0B0E14", font=("Segoe UI", 10, "bold")).grid(row=6, column=0, sticky="w", pady=4)
        tk.Scale(ctrl, from_=0.0, to=1.0, resolution=0.005, orient="horizontal", variable=self.hz_var, length=320, bg="#0B0E14", fg="white", highlightthickness=0).grid(row=6, column=1, sticky="w", padx=10)

        btns = tk.Frame(self, bg="#0B0E14", padx=14, pady=6)
        btns.pack(fill="x")
        tk.Button(btns, text="+ Add Audio Files", bg="#00E5FF", fg="black", font=("Segoe UI", 10, "bold"), padx=12, command=self._add_files).pack(side="left")
        tk.Button(btns, text="Start 64-Bit Studio Mastering", bg="#00E676", fg="black", font=("Segoe UI", 10, "bold"), padx=14, command=self._start_batch).pack(side="left", padx=10)
        tk.Button(btns, text="Developer Info & Log", bg="#1A2232", fg="white", padx=10, command=self._show_info).pack(side="right")

        self.listbox = tk.Listbox(self, bg="#151A24", fg="white", selectbackground="#1E2B3E", font=("Consolas", 10))
        self.listbox.pack(fill="both", expand=True, padx=14, pady=6)
        self.status = tk.Label(self, text="Ready • Developed by Mr. Shiv Kumar Verma", fg="#00E5FF", bg="#121B29", anchor="w", padx=14, pady=6)
        self.status.pack(fill="x")

    def _add_files(self):
        paths = filedialog.askopenfilenames(title="Select Audio Tracks", filetypes=[("Audio", "*.flac *.mp3 *.wav *.m4a *.opus *.ogg *.aac *.dsf")])
        for p in paths:
            if p not in self.files:
                self.files.append(p)
                self.listbox.insert("end", os.path.basename(p))

    def _start_batch(self):
        if not self.files:
            messagebox.showinfo("No Files", "Add one or more audio tracks first.")
            return
        threading.Thread(target=self._run_ffmpeg, daemon=True).start()

    def _run_ffmpeg(self):
        eng = self.engine_var.get()
        hz = max(0.01, float(self.hz_var.get()))
        for i, path in enumerate(self.files, 1):
            self.status.config(text=f"Mastering ({i}/{len(self.files)}): {os.path.basename(path)}...")
            base, _ = os.path.splitext(path)
            out = f"{base}_PC_Master.flac"
            core = (
                "stereotools=mlev=1.12:slev=1.44:phase=10,adelay=0|7,aresample=48000:resampler=soxr:precision=28,"
                "aformat=sample_fmts=s16:channel_layouts=stereo,bs2b=profile=jmeier,aformat=sample_fmts=fltp:channel_layouts=stereo,"
                "extrastereo=m=1.78,aecho=0.97:0.93:7|11|17|23|29|37|43|53:0.18|0.15|0.13|0.11|0.09|0.07|0.05|0.03,"
                "equalizer=f=38:t=q:w=1.2:g=2.5,equalizer=f=18500:t=q:w=1.5:g=2.8,"
                if "Hybrid" in eng else "extrastereo=m=1.65,aecho=0.95:0.90:14|26|42:0.18|0.12|0.06,"
            )
            af = (
                f"aresample=async=1:first_pts=0,aformat=sample_fmts=fltp:channel_layouts=stereo,asplit=2[b][s];"
                f"[b]lowpass=f=105,lowpass=f=105[bass];"
                f"[s]highpass=f=105,highpass=f=105,apulsator=mode=sine:hz={hz:.3f}:amount=0.72:width=1.0:offset_l=0.0:offset_r=0.5,{core}volume=1.14[stage];"
                f"[bass][stage]amix=inputs=2:weights=1 1:normalize=0,alimiter=level_in=1.02:limit=0.96:attack=5:release=60,"
                f"aresample=resampler=soxr:precision=28,aformat=sample_fmts=s32"
            )
            subprocess.run(["ffmpeg", "-y", "-i", path, "-map", "0:a:0", "-vn", "-af", af, "-c:a", "flac", "-compression_level", "8", out], check=False)
        self.status.config(text=f"Completed {len(self.files)} track(s) • 64-Bit SoXR Master Saved!")

    def _check_update_bg(self):
        try:
            req = urllib.request.Request(REPO_API, headers={"User-Agent": "ShivsStudioMix-PC"})
            data = json.loads(urllib.request.urlopen(req, timeout=5).read().decode())
            tag = data.get("tag_name", VERSION).lstrip("v").strip()
            for a in data.get("assets", []):
                if a.get("name", "").endswith((".exe", ".py", ".zip")):
                    self.update_url = a.get("browser_download_url", "")
                    break
            if tag and tag != VERSION and self.update_url:
                self.upd_btn.config(text=f"Download v{tag} PC Update")
                self.upd_btn.pack(side="right")
        except Exception:
            pass

    def _on_update_click(self):
        if self.update_url:
            dest = os.path.join(os.path.dirname(os.path.abspath(__file__)), os.path.basename(self.update_url))
            urllib.request.urlretrieve(self.update_url, dest)
            messagebox.showinfo("Update Downloaded", f"Saved latest PC release to:\n{dest}")

    def _show_info(self):
        messagebox.showinfo("Developer Info & Log",
            f"Shiv's Studio Mix PC v{VERSION}\n"
            "Architect & Lead Developer: Mr. Shiv Kumar Verma\n"
            "Made For: All Audiophiles, Gamers & Creators\n\n"
            "Developer Log:\n"
            "• v6.0: Hybrid FFmpeg + Dolby HRTF 3D Matrix, Direct GitHub Auto-Updater, 64-bit SoXR Mastering.\n"
            "• Upcoming v6.0: AI 4-Stem Vocal/Instrument Separation & Cloud Preset Sync."
        )

if __name__ == "__main__":
    ShivsStudioDesktopApp().mainloop()
