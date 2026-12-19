# SaveCube (云档盒)

[简体中文](README_CN.md) | **English**

A **Nintendo 3DS UI-inspired** cloud save manager & sync app crafted for **Android retro handhelds** — supporting **dual-screen** devices (e.g., Retroid Pocket Duo) as well as **16:9**, **3:2**, and **4:3** single-screen handhelds.

Browse local saves across all your emulators with **real-time rotating 3D console models**, **HD ROM box art covers**, **Chinese/English title matching**, **smart played-save filtering**, and **automatic safety backups** — syncing seamlessly to your **Self-Hosted Server**, **WebDAV**, or **Microsoft OneDrive**.

[![Latest Release](https://img.shields.io/github/v/release/Exynos671/SaveCube?style=flat-square&color=2e9e5b)](https://github.com/Exynos671/SaveCube/releases/latest)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/Exynos671/SaveCube/releases/latest)
[![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)

---

## Screenshots

| 16:9 Single-Screen (3D Console Showcase) | 3:2 Single-Screen (Compact Dual-Pane) |
| :---: | :---: |
| ![16:9 Single Screen](docs/images/single_16_9.png) | ![3:2 Single Screen](docs/images/single_3_2.png) |

| Dual-Screen / 4:3 Console Grid | 3DS Saves with Auto Box Art & Grouping |
| :---: | :---: |
| ![4:3 Console Grid](docs/images/dual_bottom_home.png) | ![3DS Covers Grid](docs/images/games_3ds_covers.png) |

---

## Key Features

- **Authentic 3DS UI & Real-Time 3D Hardware Models**
  - Pure Jetpack Compose 120fps perspective 3D renderer showcasing rotating hardware models for **3DS, NDS, GBA, GBC, PSP, PS2, NGC, Wii, PS1, N64, DC, SS, SFC, FC, MD, PCE, WS, VB, Arcade, and DOS**.
  - 4 built-in 3DS themes: *Animal Breeze* (default), *Classic Silver*, *Midnight Gloss*, and *Mint Cream*.
- **Adaptive Multi-Screen Layouts**
  - **Dual-Screen** (auto-detects secondary display on devices like Retroid Pocket Duo): 16:9 Top showcase screen + 4:3 Bottom interactive grid, with synchronized foreground restore & double-back exit confirmation.
  - **Single-Screen**: Auto-adapts to **16:9**, **3:2**, and **4:3** handheld aspect ratios, plus manual preview/override in Settings.
- **Full Gamepad & Analog Stick Navigation**
  - D-Pad & Left Analog Stick navigation with high-contrast 3DS focus cursor (no focus wandering).
  - **L2 / R2 Triggers** (analog & digital) smoothly scale icon grid density (`3 ↔ 4 ↔ 5 ↔ 6` columns) with a **120fps linear scaling animation**.
  - `A` Open / Details · `B` Back · `X` Smart Sync · `Y` Cloud Config · `L1/R1` Switch Consoles · `Start` Settings · `Select` Switch Layout.
- **Smart Save Discovery & Game-Centric Grouping**
  - **Played-Save Detector**: Automatically distinguishes real played saves from 0-byte/blank files, >80 MB PSP install packs, and ROM-pack bulk-unpack template clusters (`Sync Played Only` by default, with 1-tap toggle & per-save override).
  - **ROM Header Title ID & Cover Resolver**: Reads exact **3DS NCSD/NCCH Title IDs** from `.cci`/`.3ds` and **Wii/NGC Game IDs** from `.wbfs`/`.iso`, parses Pegasus `metadata.pegasus.txt` and TF card `media/` box art, and syncs compressed JPEG cover thumbnails (`~20 KB`) to the cloud so other handhelds display covers even without local ROMs.
  - **Unified Game Cards**: Bundles native battery saves, attached save states, and multi-emulator saves of the same game into **one icon** (`+N` badge) that syncs together as a set.
  - **Auto-Refresh**: Rescans automatically when returning from an emulator, plus a 1-tap Refresh button in the top bar.
- **Safe, Controllable Multi-Backend Cloud Sync**
  - Supports **Self-Hosted SaveCube Server** (with 10-version history & rollback), **WebDAV** (Nextcloud / Alist / Jianguoyun / Synology NAS), and **Microsoft OneDrive** (OAuth Device Code login).
  - Local vs. Cloud timestamp & SHA-256 comparison verdict, **Pause / Resume / Stop** sync controls, and **automatic local safety backups** (`/sdcard/SaveCubeBackups/`) before any overwrite or local deletion with 1-tap restore.

---

## Supported Consoles & Emulators

| Console | Supported Emulators / Paths |
| :--- | :--- |
| **Nintendo 3DS** | Azahar (`azahar/sdmc`), AzaharPlus (`azadata/sdmc`), Citra (`citra-emu/sdmc`) |
| **Nintendo DS** | DraStic (`DraStic/backup`, `DraStic/savestates`), melonDS (`melonDS`), RetroArch |
| **GBA / GBC / SFC / FC / MD / PS1 / DC / SS / PCE / WS / VB / Arcade / DOS** | RetroArch (`RetroArch/saves`, `RetroArch/states`, auto-classified via core playlists/logs & ROM index) |
| **PSP** | PPSSPP (`PSP/SAVEDATA` w/ `PARAM.SFO` & `ICON0.PNG`, `PSP/PPSSPP_STATE`) |
| **PlayStation 2** | ARMSX2 (`armsx2`), AetherSX2 / NetherSX2 (`aethersx2DATA/files`) |
| **GameCube & Wii** | Dolphin MMJR2 (`mmjr2-vbi`), Dolphin (`dolphin-emu`) |
| **Nintendo 64** | M64PlusFZ (`M64PlusFZ/GameData`), RetroArch |
| **Custom** | Add any custom folder (flat files or per-game directories) in Settings |

---

## Installation

1. Download the latest `SaveCube-x.x.x.apk` from [**GitHub Releases**](https://github.com/Exynos671/SaveCube/releases/latest).
2. Install on your Android handheld (Android 8.0+).
3. Launch **SaveCube (云档盒)** and grant **All Files Access** (`MANAGE_EXTERNAL_STORAGE`) so it can scan emulator save folders and TF card ROM artwork.
4. Tap the **Cloud** icon (or press `Y`) to configure your **Self-Hosted Server**, **WebDAV**, or **OneDrive**.

---

## Self-Hosted Server Deployment

The server (`server/savesync_server.py`) is a **zero-dependency** Python 3.10+ HTTP + SQLite service.

### Option A: Run Directly with Python 3

```bash
git clone https://github.com/Exynos671/SaveCube.git
cd SaveCube/server
python3 savesync_server.py
```

On first run, a secure Bearer token (`sc3ds_...`) is automatically generated and saved to `api_token.txt`:

```bash
cat api_token.txt
```

*(You can also pass a custom token via `SAVESYNC_API_TOKEN=your_secret_token`.)*

### Option B: Docker Compose

```bash
cd SaveCube/server
docker compose up -d
cat data/api_token.txt
```

### Connecting in SaveCube App

- **Server URL**:
  - LAN / direct IP: `http://<your-server-ip>:8020`
  - HTTPS reverse proxy (recommended, e.g. Caddy/Nginx forwarding `/savesync/*` → `127.0.0.1:8020` with `max_size 128MB`): `https://<your-domain>/savesync`
- **API Token**: Paste the `sc3ds_...` token from `api_token.txt`.

#### Example Caddy Reverse Proxy Snippet

```caddyfile
your-domain.com {
    handle_path /savesync/* {
        request_body {
            max_size 128MB
        }
        reverse_proxy 127.0.0.1:8020
    }
}
```

---

## Building from Source

Requires JDK 17+ (or JDK 21) and Android SDK (API 35/36):

```bash
cd android
./gradlew assembleRelease
```

---

## License

MIT License — see [LICENSE](LICENSE).
