#!/usr/bin/env python3
"""
Automated AI Feature & Screenshot Showcase Updater for Gendev Audio Bible.

How it works:
1. Scans the real Android Kotlin codebase (`app/src/main/java/com/example/**`),
   `AndroidManifest.xml`, `docs/screenshots/`, and recent git commits.
2. When `GEMINI_API_KEY` is configured in GitHub Secrets, calls the official
   Google Gemini API (`gemini-2.5-flash`) to generate an up-to-date, accurate
   Indonesian Markdown showcase of all current & newly added APK features.
3. Optional `--regenerate-images` mode: when explicitly requested and `GEMINI_API_KEY`
   is set, calls Gemini's image generation endpoint (`gemini-2.5-flash-image`) to
   refresh feature visuals in `docs/screenshots/` for new UI capabilities.
4. When `GEMINI_API_KEY` is not set, runs in deterministic Auto-Scan Mode so CI
   still updates `docs/FEATURES_SHOWCASE.md` and `README.md` reliably with zero errors.
"""

from __future__ import annotations

import argparse
import base64
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parent.parent
SRC_ROOT = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "example"
MANIFEST_PATH = REPO_ROOT / "app" / "src" / "main" / "AndroidManifest.xml"
README_PATH = REPO_ROOT / "README.md"
SHOWCASE_DOC_PATH = REPO_ROOT / "docs" / "FEATURES_SHOWCASE.md"
SCREENSHOTS_DIR = REPO_ROOT / "docs" / "screenshots"

START_MARKER = "<!-- AI-FEATURES-START -->"
END_MARKER = "<!-- AI-FEATURES-END -->"


def run_git(args: list[str]) -> str:
    try:
        out = subprocess.check_output(
            ["git", *args],
            cwd=REPO_ROOT,
            stderr=subprocess.DEVNULL,
            text=True,
        )
        return out.strip()
    except Exception:
        return ""


def collect_codebase_inventory() -> dict[str, Any]:
    screens = sorted(p.stem for p in (SRC_ROOT / "ui" / "screens").glob("*.kt")) if (SRC_ROOT / "ui" / "screens").exists() else []
    audio_files = sorted(p.stem for p in (SRC_ROOT / "audio").glob("*.kt")) if (SRC_ROOT / "audio").exists() else []
    data_files = sorted(p.stem for p in (SRC_ROOT / "data").rglob("*.kt")) if (SRC_ROOT / "data").exists() else []
    ai_files = sorted(p.stem for p in (SRC_ROOT / "ai").glob("*.kt")) if (SRC_ROOT / "ai").exists() else []
    screenshots = sorted(
        p.name for p in SCREENSHOTS_DIR.iterdir() if p.is_file() and p.suffix.lower() in {".png", ".jpg", ".jpeg", ".webp"}
    ) if SCREENSHOTS_DIR.exists() else []

    manifest_text = MANIFEST_PATH.read_text(encoding="utf-8") if MANIFEST_PATH.exists() else ""
    services = re.findall(r'android:name="([^"]+)"[^>]*android:foregroundServiceType="([^"]+)"', manifest_text, re.DOTALL)
    recent_commits = run_git(["log", "-n", "8", "--pretty=format:- %h %s (%ad)", "--date=short"])

    feature_signals = {
        "has_sleep_timer": (SRC_ROOT / "audio" / "CinematicAudioController.kt").exists()
        and "SleepTimerMode" in (SRC_ROOT / "audio" / "CinematicAudioController.kt").read_text(encoding="utf-8"),
        "has_background_book_download": (SRC_ROOT / "audio" / "BookAudioDownloadService.kt").exists(),
        "has_bundled_seed_loader": (SRC_ROOT / "data" / "local" / "BundledBibleSeedLoader.kt").exists(),
        "has_embedded_full_bible_asset": (REPO_ROOT / "app" / "src" / "main" / "assets" / "bible_seed.json.gz").exists()
        or (REPO_ROOT / "app" / "src" / "main" / "assets" / "bible_seed.json").exists(),
        "has_embedded_music_assets": len(list((REPO_ROOT / "app" / "src" / "main" / "assets" / "music").glob("score_*.ogg"))) >= 6
        if (REPO_ROOT / "app" / "src" / "main" / "assets" / "music").exists() else False,
        "has_instant_live_tts": (SRC_ROOT / "audio" / "IndonesianNarrationEngine.kt").exists()
        and "speakVerseAndAwait" in (SRC_ROOT / "audio" / "IndonesianNarrationEngine.kt").read_text(encoding="utf-8")
        and (SRC_ROOT / "audio" / "CinematicAudioController.kt").exists()
        and "playLiveChapter" in (SRC_ROOT / "audio" / "CinematicAudioController.kt").read_text(encoding="utf-8"),
        "has_daily_random_verse": (SRC_ROOT / "ui" / "screens" / "HomeScreen.kt").exists()
        and "DailyRandomVerseCard" in (SRC_ROOT / "ui" / "screens" / "HomeScreen.kt").read_text(encoding="utf-8"),
        "has_local_clear_tts": (SRC_ROOT / "audio" / "IndonesianNarrationEngine.kt").exists()
        and (SRC_ROOT / "audio" / "IndonesianPronunciationHelper.kt").exists(),
        "has_studio_v3_music": (SRC_ROOT / "audio" / "CinematicMusicSynthesizer.kt").exists()
        and "score_v3_" in (SRC_ROOT / "audio" / "CinematicMusicSynthesizer.kt").read_text(encoding="utf-8"),
    }

    return {
        "screens": screens,
        "audio_modules": audio_files,
        "data_modules": data_files,
        "ai_modules": ai_files,
        "foreground_services": services,
        "screenshots": screenshots,
        "recent_commits": recent_commits or "- Initial release",
        "feature_signals": feature_signals,
        "updated_utc": datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC"),
    }


def call_gemini_text(api_key: str, inventory: dict[str, Any]) -> str | None:
    url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
    prompt = (
        "Kamu adalah Technical Writer Android untuk aplikasi 'Gendev Audio Bible — Cinematic Edition'.\n"
        "Berdasarkan inventaris kode asli berikut (JANGAN mengarang fitur yang tidak ada di inventaris), "
        "buat ringkasan Markdown singkat berbahasa Indonesia yang rapi, akurat, dan menarik untuk README GitHub:\n"
        "- Gunakan maksimal 7 poin fitur utama dengan emoji minimal & profesional.\n"
        "- Soroti secara khusus fitur terbaru: 100% Full Offline Tanpa Download Audio (TTS Lokal Bahasa Indonesia real-time ayat-demi-ayat + 6 musik pengiring sinematik .ogg tertanam langsung di APK), Setelan Suara Instan (Daniel/Ruth, tempo, intonasi, jeda), Kartu Ayat Acak Harian di Beranda, 66 Kitab Alkitab Tertanam, dan Timer Tidur latar belakang.\n"
        "- Jangan sertakan blok kode markdown wrapper ```markdown.\n\n"
        f"INVENTARIS KODE:\n{json.dumps(inventory, indent=2, ensure_ascii=False)}"
    )
    payload = {
        "contents": [{"parts": [{"text": prompt}]}],
        "generationConfig": {"temperature": 0.3, "maxOutputTokens": 900},
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json", "x-goog-api-key": api_key},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        parts = data.get("candidates", [{}])[0].get("content", {}).get("parts", [])
        text = "".join(p.get("text", "") for p in parts).strip()
        return text or None
    except Exception as exc:
        print(f"[WARN] Gemini text generation fallback triggered: {exc}", file=sys.stderr)
        return None


def maybe_regenerate_screenshot_with_gemini(api_key: str, inventory: dict[str, Any]) -> bool:
    """Optionally refreshes the latest feature highlight visual when `--regenerate-images` is passed."""
    url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent"
    prompt = (
        "Clean flat modern Android Material Design 3 mobile app interface screenshot without device frame, "
        "luxury dark midnight indigo theme #0D0A1A with warm gold #E6B85C and emerald #34D399 accents. "
        "Show Gendev Audio Bible Cinematic Audio Player with glowing gold waveform, Mazmur 23 TB, "
        "Timer Tidur 15:00 Tutup Apk badge, and clean Narrator & Music sliders. Crisp readable Indonesian UI labels."
    )
    payload = {
        "contents": [{"parts": [{"text": prompt}]}],
        "generationConfig": {"responseModalities": ["IMAGE"]},
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json", "x-goog-api-key": api_key},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        for cand in data.get("candidates", []):
            for part in cand.get("content", {}).get("parts", []):
                inline = part.get("inlineData") or part.get("inline_data")
                if inline and inline.get("data"):
                    SCREENSHOTS_DIR.mkdir(parents=True, exist_ok=True)
                    img_bytes = base64.b64decode(inline["data"])
                    mime = inline.get("mimeType") or inline.get("mime_type") or "image/jpeg"
                    ext = ".png" if "png" in mime else ".jpg"
                    out_path = SCREENSHOTS_DIR / f"03_player_sleep_timer{ext}"
                    out_path.write_bytes(img_bytes)
                    print(f"[OK] Regenerated screenshot with Gemini AI -> {out_path.relative_to(REPO_ROOT)}")
                    return True
    except Exception as exc:
        print(f"[WARN] Gemini image refresh skipped (keeping existing screenshots): {exc}", file=sys.stderr)
    return False


def build_deterministic_feature_summary(inventory: dict[str, Any]) -> str:
    signals = inventory["feature_signals"]
    lines = [
        "1. **Beranda Modern & Kartu Ayat Acak Harian (`DailyRandomVerseCard`)** — "
        "Menampilkan ayat harian otomatis dari 66 kitab SQLite lokal dengan tombol **Acak**, **Salin**, **Dengar Ayat**, dan **Baca Pasal**, plus strip 6 tema musik pengiring tertanam."
        if signals.get("has_daily_random_verse")
        else "1. **Beranda Sinematik & Akses Cepat** — Navigasi cepat menuju Pembaca Alkitab, Studio Suara & Musik, Asisten AI, dan Pustaka 66 Kitab.",
        "2. **100% Full Offline Tanpa Download — Pemutaran TTS Lokal Instan (`speakVerseAndAwait` + `playLiveChapter`)** — "
        "Narasi bahasa Indonesia langsung dibacakan real-time ayat demi ayat (<100 ms tanpa mengunduh atau membuat berkas WAV) untuk suara **Daniel** & **Ruth** dengan pelafalan profesional (*'Allah'*, *'Tuhan'*) via `IndonesianPronunciationHelper`."
        if signals.get("has_instant_live_tts")
        else "2. **Studio Suara & Musik Offline** — Narasi lokal Bahasa Indonesia untuk 2 profil suara.",
        "3. **6 Musik Pengiring Sinematik Tertanam Langsung di APK (`assets/music/score_*.ogg`)** — "
        "6 orkestra bebas royalti (*Creation, Worship, Miracle, Passion, Victory, Peace*) tertanam permanen (~632 KB total) dan diputar instan via `ExoPlayer` lengkap dengan *auto-ducking* otomatis."
        if signals.get("has_embedded_music_assets")
        else "3. **6 Kategori Musik Latar Sinematik Bebas Royalti + Auto-Ducking** — Musik pengiring orkestra dengan volume independen.",
        "4. **Setelan Suara Live & Pratinjau Real-Time (`AiAudioStudioScreen`)** — "
        "Atur profil suara (Daniel/Ruth), gaya narasi, tempo, intonasi, jeda antarayat, volume, dan suasana musik latar langsung tanpa antrean proses file."
        if signals.get("has_local_clear_tts")
        else "4. **Setelan Suara & Musik Latar** — Atur tempo, nada, dan musik latar.",
        "5. **66 Kitab Alkitab (1.189 Pasal TB) Tertanam Otomatis di APK (`bible_seed.json.gz`)** — "
        "Seluruh teks Alkitab + pencarian ayat offline + navigasi baca/dengar 1 ketuk langsung siap dipakai sejak pemasangan APK."
        if signals.get("has_embedded_full_bible_asset")
        else "5. **Integrasi Sumber Alkitab (`sonnylazuardi/alkitab-api` & SABDA)** — Penyimpanan pasal otomatis ke SQLite lokal.",
        "6. **Timer Tidur Latar Belakang, WakeLock & Kontrol Audio Focus (`CinematicAudioController`)** — "
        "Timer 5–60 menit / *Akhir Pasal* dengan *fade-out* 5 detik dan opsi tutup aplikasi otomatis (`SleepTimerMode`) untuk pemutaran nyaman walau layar mati."
        if signals["has_sleep_timer"]
        else "6. **Cinematic Audio Player** — Pemutaran audio lengkap dengan kontrol ayat.",
        f"7. **AI Bible Assistant & Material Design 3 ({len(inventory['screens'])} Layar Utama)** — "
        f"Studi konteks ayat bersama Gemini AI (terpisah dari teks Alkitab resmi) di `{', '.join(inventory['screens'])}` dengan tema *Luxury Dark Sanctuary*, *Light Parchment*, dan *Material You*.",
    ]
    return "\n".join(lines)


def build_showcase_markdown(inventory: dict[str, Any], feature_summary: str, mode_label: str) -> str:
    shots = inventory["screenshots"]
    shot_titles = {
        "01_beranda_home.jpg": "1. Beranda & Ayat Acak Harian",
        "02_alkitab_reader.jpg": "2. Pembaca Alkitab (66 Kitab TB)",
        "03_player_sleep_timer.jpg": "3. Audio Player & Timer Tidur",
        "04_offline_per_book.jpg": "4. Pustaka 66 Kitab Offline",
        "05_ai_audio_studio.jpg": "5. Studio Suara TTS Lokal & Musik Tertanam",
        "06_ai_assistant.jpg": "6. AI Bible Assistant (Gemini)",
    }
    gallery_cells = []
    for name in shots:
        caption = shot_titles.get(name, name.rsplit(".", 1)[0].replace("_", " ").title())
        gallery_cells.append((caption, f"docs/screenshots/{name}"))

    gallery_md_parts = []
    for i in range(0, len(gallery_cells), 3):
        chunk = gallery_cells[i : i + 3]
        header = "| " + " | ".join(c[0] for c in chunk) + " |"
        sep = "| " + " | ".join(":---:" for _ in chunk) + " |"
        imgs = "| " + " | ".join(f'<img src="{c[1]}" width="240" alt="{c[0]}" />' for c in chunk) + " |"
        gallery_md_parts.append(f"{header}\n{sep}\n{imgs}")
    gallery_md = "\n\n".join(gallery_md_parts) + ("\n" if gallery_md_parts else "")

    return (
        f"{START_MARKER}\n"
        f"<!-- Generated automatically by scripts/update_ai_showcase.py ({mode_label}) on {inventory['updated_utc']} -->\n\n"
        f"### Tangkapan Layar & Pratinjau Fitur APK\n\n"
        f"{gallery_md}\n"
        f"### Fitur Utama Terkini ({mode_label})\n\n"
        f"{feature_summary}\n\n"
        f"_Terakhir disinkronkan otomatis: **{inventory['updated_utc']}** • Lihat detail arsitektur di [`docs/FEATURES_SHOWCASE.md`](docs/FEATURES_SHOWCASE.md)._\n"
        f"{END_MARKER}"
    )


def write_showcase_doc(inventory: dict[str, Any], feature_summary: str, mode_label: str) -> str:
    shots_md = "\n".join(
        f"- [`{name}`](screenshots/{name})" for name in inventory["screenshots"]
    ) or "- (Belum ada screenshot)"

    services_md = "\n".join(
        f'- `{name}` (`foregroundServiceType="{stype}"`)' for name, stype in inventory["foreground_services"]
    ) or "- (Tidak ada)"

    content = f"""# Gendev Audio Bible — AI Feature & Screenshot Showcase

> Diperbarui otomatis pada **{inventory['updated_utc']}** melalui mode **{mode_label}**.

## Ringkasan Fitur Terkini

{feature_summary}

## Galeri Tangkapan Layar

{shots_md}

## Inventaris Modul Android Aktif
- **Layar Compose ({len(inventory['screens'])}):** `{', '.join(inventory['screens'])}`
- **Modul Audio ({len(inventory['audio_modules'])}):** `{', '.join(inventory['audio_modules'])}`
- **Modul Data & Penyimpanan ({len(inventory['data_modules'])}):** `{', '.join(inventory['data_modules'])}`
- **Modul AI ({len(inventory['ai_modules'])}):** `{', '.join(inventory['ai_modules'])}`

## Foreground Services Terdaftar
{services_md}

## Riwayat Pembaruan Terbaru
{inventory['recent_commits']}
"""
    SHOWCASE_DOC_PATH.parent.mkdir(parents=True, exist_ok=True)
    SHOWCASE_DOC_PATH.write_text(content, encoding="utf-8")
    return content


def update_readme(block: str) -> None:
    if not README_PATH.exists():
        return
    readme = README_PATH.read_text(encoding="utf-8")
    if START_MARKER in readme and END_MARKER in readme:
        pattern = re.compile(re.escape(START_MARKER) + r".*?" + re.escape(END_MARKER), re.DOTALL)
        updated = pattern.sub(lambda _: block, readme, count=1)
    else:
        updated = readme.rstrip() + "\n\n" + block + "\n"
    README_PATH.write_text(updated, encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description="Auto-update GitHub README & showcase docs using Gemini AI or code scan.")
    parser.add_argument("--regenerate-images", action="store_true", help="Also ask Gemini Image API to refresh showcase screenshot.")
    parser.add_argument("--dry-run", action="store_true", help="Print generated block without modifying files.")
    args = parser.parse_args()

    api_key = os.environ.get("GEMINI_API_KEY", "").strip()
    inventory = collect_codebase_inventory()

    if args.regenerate_images and api_key:
        maybe_regenerate_screenshot_with_gemini(api_key, inventory)
        inventory = collect_codebase_inventory()

    ai_summary = call_gemini_text(api_key, inventory) if api_key else None
    if ai_summary:
        mode_label = "Gemini AI Auto-Sync"
        summary = ai_summary
    else:
        mode_label = "Codebase Auto-Scan"
        summary = build_deterministic_feature_summary(inventory)

    block = build_showcase_markdown(inventory, summary, mode_label)
    if args.dry_run:
        print(block)
        return 0

    write_showcase_doc(inventory, summary, mode_label)
    update_readme(block)
    print(f"[OK] Updated README.md and docs/FEATURES_SHOWCASE.md via {mode_label}.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
