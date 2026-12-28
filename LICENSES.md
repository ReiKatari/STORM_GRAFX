# Multi-License Architecture & Core Separation - STORM GRAFX

**Version:** 1.10.21
**Original Wrapper & UI License:** MPL-2.0 (Mozilla Public License Version 2.0)
**Bundled Emulation Cores:** GPL-3.0 (Geargrafx), GPL-2.0 (Beetle PCE, Beetle PC-FX), LGPL-2.1 (PC6001VX), BSD-3-Clause (QUASI88), MIT/BSD (NP2kai)

---

## 1. License Separation Notice

STORM GRAFX is structured with explicit separation between original STORM TEAM application/wrapper code and third-party emulation cores:

1. **Original STORM TEAM Code (`app/`, `core/src/`, `core/include/`, `windows/`)**:
   - Android Jetpack Compose UI, Kotlin runtime bridges, native C++ JNI/audio/shader wrapper layers, and the Rust/WebView2 Windows desktop client are original works licensed under **MPL-2.0** (see [LICENSE](LICENSE)).
2. **Third-Party Emulation Cores (`core/third_party/`)**:
   - Upstream emulation cores remain governed by their respective upstream licenses listed below.
3. **Combined Binary Distributions**:
   - Original STORM GRAFX wrapper, Kotlin/Compose UI, C++ runtime bridges, and Rust desktop host source files are licensed under MPL-2.0. Combined binary distributions linking Geargrafx (GPL-3.0) and Beetle PCE/PC-FX (GPL-2.0) honor GPL-3.0 terms as a whole, with complete third-party source included in core/third_party/.

---

## 2. Emulation Cores in This Repository

| Core / Engine | Upstream License | Source Directory | Upstream Repository |
| --- | --- | --- | --- |
| Geargrafx | **GPL-3.0** | `core/third_party/geargrafx` | https://github.com/drhelius/Geargrafx |
| Beetle PCE (Mednafen) | **GPL-2.0** | `core/third_party/beetle-pce` | https://github.com/libretro/beetle-pce-libretro |
| Beetle PC-FX (Mednafen) | **GPL-2.0** | `core/third_party/beetle-pcfx` | https://github.com/libretro/beetle-pcfx-libretro |
| PC6001VX | **LGPL-2.1** | `core/third_party/pc6001vx` | https://github.com/eighttails/PC6001VX |
| QUASI88 (`libretro-quasi88`) | **BSD-3-Clause** | `core/third_party/quasi88` | https://github.com/libretro/quasi88-libretro |
| Neko Project II kai (`NP2kai`) | **MIT / BSD-style** | `core/third_party/np2kai` | https://github.com/AZO234/NP2kai |

---

## 3. Additional Components & Assets

- Hardware bezel packs and RetroArch shader presets are documented in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
- Complete source code for all copyleft and third-party cores is shipped intact under `core/third_party/`.
- STORM GRAFX is 100% free software with zero advertisements, zero subscriptions, and zero telemetry.
