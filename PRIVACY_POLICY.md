# Privacy Policy - STORM GRAFX

**Effective Date:** 2026-12-01
**Developer:** STORM TEAM
**Application:** STORM GRAFX (Android & Windows x64, version 1.0.0)
**Repository:** https://github.com/ReiKatari/STORM_GRAFX
**Website:** https://stormgamesworld.ru/programs?repo=STORM_GRAFX

---

## 1. Overview & Zero Telemetry Commitment

**STORM GRAFX** is 100% free and open-source software (licensed under MPL-2.0) developed and published by **STORM TEAM**.

- **Zero Advertising:** STORM GRAFX contains NO advertising SDKs and displays NO ads.
- **Zero Analytics or Tracking:** STORM GRAFX contains NO analytics SDKs, NO usage telemetry, NO behavioral profiling, and NO crash-reporting uploads.
- **Zero Paid Tiers:** STORM GRAFX has NO in-app purchases, NO subscriptions, and NO paid features on either Android or Windows.

STORM TEAM does not operate any telemetry servers and does not collect, sell, rent, or share personal data.

---

## 2. Local Data Stored on Your Device & Retention Periods

All emulation and configuration data is stored exclusively on your local device:

- **ROM & Media Library & Paths:** References to user-selected ROM/disk/tape folders, ROM metadata cache (`rom_library.json`), and favorites/recent history.
- **Gameplay Data:** Cartridge/backup RAM saves (`.sav`), save states (`.st0`..`.st9`), save-state screenshots (`.png`), BIOS files (`bios/`), cheats (`.json`), patches (`patches/`), and user preferences (`settings.json` on Windows / `SharedPreferences` on Android).
- **Cover Art Cache:** Optional locally cached game cover images downloaded only when the user enables Libretro or RetroAchievements cover fetching.
- **Offline RetroAchievements Queue:** Pending achievement or leaderboard submissions stored locally if a network error occurs while offline, automatically cleared once successfully delivered to RetroAchievements:
  - **Android:** `SharedPreferences` (`ra_pending_queue`)
  - **Windows:** `%LOCALAPPDATA%/STORM GRAFX/config/ra_offline_queue.json` (or `./data/config/ra_offline_queue.json` in portable mode)
- **RetroAchievements Session Credentials:** When signed in to RetroAchievements, ONLY your **username** and **API session token** are stored locally on your device. **Your plaintext password is NEVER stored on disk, in logs, or in URL query parameters** (all RetroAchievements authentication and API calls use HTTPS POST with `application/x-www-form-urlencoded`).

**Retention Period:**
- Local gameplay files, settings, and caches remain on your device only until you delete them, clear application data, or uninstall STORM GRAFX.
- RetroAchievements username and API session token are retained locally only while signed in and are **immediately erased** when you click **Sign Out / Logout** or uninstall the application.

---

## 3. External Network Connections & Server Locations

STORM GRAFX makes zero telemetry or tracking connections. By default, **automatic update checks on startup** are enabled (sending only anonymous standard HTTPS GET requests to STORM GAMES WORLD / GitHub release feeds with zero personal data or device identifiers) and can be disabled with one switch in Settings (`Check for updates on launch`). All other network requests occur **only** when explicitly initiated or enabled by the user (such as RetroAchievements sign-in, optional cover art downloads, or custom Vulkan/PanVK GPU driver downloads on Android).

| Service / Endpoint | Server Location | When Connected | Data Transmitted | Governing Policy |
| --- | --- | --- | --- | --- |
| **RetroAchievements** (`retroachievements.org`, `media.retroachievements.org`) | United States | ONLY when signed in to RetroAchievements or fetching RA game cover art / badges | HTTPS POST login credentials (password sent once during login to obtain an API token, never saved), username, API token, loaded ROM MD5 hash, unlocked achievement IDs, leaderboard scores, Rich Presence status, and cover/badge image requests | https://retroachievements.org/terms |
| **GitHub** (`api.github.com`, `github.com`, `raw.githubusercontent.com`) | United States (GitHub, Inc. / Microsoft) | Automatic update checks on startup (enabled by default, disableable via `Check for updates on launch` in Settings), manual update checks, release package downloads, optional Libretro Thumbnails cover-art index / image lookup, and optional user-initiated custom Vulkan/PanVK GPU driver catalog lookup and downloads (Turnip / Adreno / ARM Mali PanVK releases from GitHub on Android) | Standard HTTPS GET request (`User-Agent`, release metadata, public boxart filename, or public GPU driver release asset); zero personal data or device identifiers | https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement |
| **jsDelivr CDN** (`cdn.jsdelivr.net`, `fastly.jsdelivr.net`) | Global CDN (ProspectOne / Fastly) | ONLY when the user enables Libretro cover downloads or triggers cover fetching | Public game title / platform path to fetch Libretro Thumbnails boxart PNGs; zero personal identifiers | https://www.jsdelivr.com/terms/privacy-policy-jsdelivr-net |
| **STORM GAMES WORLD** (`stormgamesworld.ru`) | Russian Federation / Global CDN | Primary host for release update checks (`Check for updates on launch`, disableable in Settings), optional STORM GAMES WORLD 11-platform NEC game and Russian translation catalog (`/api/platforms`, `/api/games`, `/api/translations`), user-initiated ROM/translation downloads, optional background game/translation version update checks, and STORM DRIVER mirror downloads | Standard HTTPS GET requests for public release metadata, public game/translation catalog entries, and requested ROM/translation/driver files; zero personal identifiers or telemetry | https://stormgamesworld.ru |

---

## 4. GDPR & User Rights

Under the General Data Protection Regulation (GDPR) and equivalent privacy laws, users have rights of access, rectification, portability, and erasure:

- **Local Device Data:** Because STORM TEAM collects and retains zero personal data on its own servers, you exercise 100% direct control over all local data on your device:
  - **Access & Portability:** All saves, states, screenshots, and config files are stored in standard user-accessible directories (`%LOCALAPPDATA%/STORM GRAFX` or portable `./data` on Windows; app storage / SAF folders on Android).
  - **Instant Erasure:** Click **Sign Out** in RetroAchievements settings to erase stored RA tokens immediately, clear the cover cache in settings, or uninstall STORM GRAFX / delete its data folder to remove all local data permanently.
- **RetroAchievements Server Data:** Data submitted to your RetroAchievements account (unlocked trophies, points, leaderboard entries, Rich Presence) is stored on RetroAchievements servers and managed directly through your RetroAchievements account settings at https://retroachievements.org/settings.

---

## 5. Children's Privacy

STORM GRAFX does not knowingly collect personal information from children or any other users. RetroAchievements account usage is optional and governed by RetroAchievements' own age and account policies.

---

## 6. Contact & Support

If you have questions about this Privacy Policy or STORM GRAFX's data handling, contact STORM TEAM via:

- **GitHub Issues:** https://github.com/ReiKatari/STORM_GRAFX/issues
- **Project Portal:** https://stormgamesworld.ru/programs?repo=STORM_GRAFX
