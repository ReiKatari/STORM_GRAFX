# Third-Party Licenses & Open-Source Attributions - STORM GRAFX

**STORM GRAFX (version 1.10.21)** is distributed under the **Mozilla Public License Version 2.0 (MPL-2.0)**. See [LICENSE](LICENSE) and [LICENSES.md](LICENSES.md) for the full project license notice.

---

## Monetization Disclosure

**STORM GRAFX is 100% free and open-source software on both Android and Windows.**

- NO paid tiers or pro versions
- NO in-app purchases (IAP)
- NO subscriptions
- NO advertisements or ad SDKs
- NO non-commercial or proprietary emulation cores (every shipped emulation core and library is OSI-approved Free and Open Source Software)

---

## 1. Native Emulation Cores & C/C++ Libraries (`core/third_party/`)

STORM GRAFX builds a unified core (`storm_grafx_core`) alongside isolated native engine modules (`storm_engine_pce`, `storm_engine_pcfx`, `storm_engine_q88`, `storm_engine_np2`) defined in `core/CMakeLists.txt`:

| Component | Version | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Geargrafx** | 2024+ (`main`) | **GPL-3.0** | Ignacio Sanchez (drhelius) | https://github.com/drhelius/Geargrafx |
| **Beetle PCE (Mednafen)** | 1.29.0 (Mednafen 0.9.31) | **GPL-2.0** | Mednafen Team & Libretro Contributors | https://github.com/libretro/beetle-pce-libretro |
| **Beetle PC-FX (Mednafen)** | 0.9.36.5 | **GPL-2.0** | Mednafen Team & Libretro Contributors | https://github.com/libretro/beetle-pcfx-libretro |
| **PC6001VX** | 4.6.0 | **LGPL-2.1** | eighttails & Yumitaro | https://github.com/eighttails/PC6001VX |
| **QUASI88 (libretro)** | 0.6.4 | **BSD-3-Clause** | Showzoh Fukunaga & The RetroArch Team | https://github.com/libretro/quasi88-libretro |
| **Neko Project II kai (`NP2kai`)** | 0.86 kai (2026) | **MIT / BSD-style** | Yui, AZO234 & NP2kai Contributors | https://github.com/AZO234/NP2kai |
| **rcheevos** | RetroAchievements C SDK | **MIT** | RetroAchievements.org (Jamiras & contributors) | https://github.com/RetroAchievements/rcheevos |
| **librashader** | 0.8+ | **MPL-2.0 / MIT / GPL-3.0** | Ronny Chan (SnowflakePowered) | https://github.com/SnowflakePowered/librashader |
| **Google Oboe** | 1.11.2 | **Apache-2.0** | Google LLC | https://github.com/google/oboe |
| **libchdr** (bundled in Geargrafx & Mednafen) | 0.2 | **BSD-3-Clause** | Gregory Montoir, rtissera & contributors | https://github.com/rtissera/libchdr |
| **Zstandard (`zstd`)** (bundled in Geargrafx & Mednafen) | 1.x | **BSD-3-Clause / GPL-2.0** | Meta Platforms, Inc. | https://github.com/facebook/zstd |
| **LZMA SDK** (bundled in Geargrafx & Mednafen) | 19.00 | **Public Domain** | Igor Pavlov | https://7-zip.org/sdk.html |
| **miniz** (bundled in Geargrafx) | Bundled | **MIT / Unlicense** | Rich Geldreich | https://github.com/richgel999/miniz |
| **minivorbis / OggVorbis & Tremor** | Bundled | **BSD-3-Clause** | Xiph.Org Foundation & edubart | https://xiph.org/vorbis/ |
| **zlib** (bundled in Mednafen) | 1.2.11 | **zlib License** | Jean-loup Gailly & Mark Adler | https://github.com/madler/zlib |
| **AMD FidelityFX FSR (EASU / RCAS)** | 1.0 | **MIT** | Advanced Micro Devices, Inc. | https://github.com/GPUOpen-Effects/FidelityFX-FSR |

### Source Availability & License Compliance Notice

In compliance with **MPL-2.0 Section 3.2**, **GPL-2.0**, **GPL-3.0**, and **LGPL-2.1**:
- The complete source code of **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88**, **Neko Project II kai**, **rcheevos**, and **Google Oboe**, along with bundled `libchdr`, `zstd`, `LZMA SDK`, `miniz`, `minivorbis`, and `zlib`, plus all native integration bridges and CMake build scripts, is included directly in this public repository under [`core/third_party/`](core/third_party/).
- For **librashader**, the C integration headers (`librashader.h`, `librashader_ld.h`) are vendored in [`core/third_party/librashader`](core/third_party/librashader), and the complete upstream source code for `librashader` (MPL-2.0 / MIT / GPL-3.0) is publicly available at https://github.com/SnowflakePowered/librashader.
- Original integration code (`core/src/`, `core/include/`, including the V810 superblock JIT, BIOS manager, DSP audio pipeline, rewind engine, soft-patcher, and RAM search) is licensed under **MPL-2.0**.
- Our GPU shaders across Android (OpenGL ES 3.2, Vulkan, `.slangp`) and Windows (`SkiaSharp` SkSL) implement the MIT-licensed AMD FidelityFX FSR 1.0 EASU/RCAS algorithm alongside custom **MPL-2.0** CRT, LCD, and temporal passes.

---

## 2. Windows Desktop Dependencies (`windows/`)

Referenced in `StormGrafx.Desktop.csproj`, `StormGrafx.UI.csproj`, `StormGrafx.Core.csproj`, `Storm.AuroraFluid.Kit.csproj`, and `StormGrafx.Installer.csproj`:

| Component | Version | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Avalonia UI** (`Avalonia`, `Avalonia.Desktop`, `Avalonia.Skia`, `Avalonia.Themes.Fluent`) | 12.2.999-cibuild0100943-alpha | **MIT** | AvaloniaUI OÜ & contributors | https://github.com/AvaloniaUI/Avalonia |
| **SkiaSharp** | 3.119.4 | **MIT** | Mono / Microsoft Corporation | https://github.com/mono/SkiaSharp |
| **Windows Multimedia Audio (`winmm.dll`) & XInput (`xinput1_4.dll`)** | Windows OS API | System API | Microsoft Corporation | Built-in OS P/Invoke (`WinMmAudioOutput.cs`, `XInputGamepadService.cs`) |

---

## 3. Android Application Dependencies (`app/build.gradle.kts` & `gradle/libs.versions.toml`)

| Component | Version | License | Copyright Holder | Upstream Repository |
| --- | --- | --- | --- | --- |
| **Jetpack Compose BOM** (`compose-foundation`, `compose-material`, `compose-material-icons`, `compose-ui`, `compose-ui-tooling`) | 2026.05.00 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Activity & Activity Compose** | 1.13.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX AppCompat** | 1.7.1 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Core KTX** | 1.18.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX DocumentFile** | 1.1.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Lifecycle ViewModel & Compose** | 2.10.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Preference KTX** | 1.2.1 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **AndroidX Core SplashScreen** | 1.2.0 | **Apache-2.0** | Google LLC (AOSP) | https://github.com/androidx/androidx |
| **Material Components for Android** | 1.13.0 | **Apache-2.0** | Google LLC | https://github.com/material-components/material-components-android |
| **Kotlin Coroutines Core** | 1.10.8 | **Apache-2.0** | JetBrains s.r.o. | https://github.com/Kotlin/kotlinx.coroutines |
| **Kotlinx Serialization JSON** | 1.11.0 | **Apache-2.0** | JetBrains s.r.o. | https://github.com/Kotlin/kotlinx.serialization |
| **Coil Compose** | 2.7.0 | **Apache-2.0** | Coil Contributors | https://github.com/coil-kt/coil |
| **OkHttp** | 5.3.2 | **Apache-2.0** | Square, Inc. | https://github.com/square/okhttp |
| **Apache Commons Compress** | 1.27.1 | **Apache-2.0** | The Apache Software Foundation | https://github.com/apache/commons-compress |
| **XZ for Java** | 1.11 | **0BSD (Public Domain)** | Lasse Collin | https://tukaani.org/xz/java.html |
| **Markwon** | 4.6.2 | **Apache-2.0** | Dimitry Ivanov | https://github.com/noties/Markwon |

---

## 4. Architectural Inspiration & Reference Credits

- **Libretro (`libretro-common`)** (MIT) - Unified frontend/core bridge interfaces, VFS abstractions, and CD-ROM image access utilities.
- **Libretro Thumbnails** (https://github.com/libretro-thumbnails) - Optional public cover art repository (fetched via GitHub Raw and jsDelivr CDN mirrors).
- **Android Custom Vulkan & PanVK Driver Ecosystem** - Optional user-initiated GPU driver hub supporting open-source driver repositories, including **Mesa Freedreno Turnip**, **Adreno Tools (bylaws)**, and **malisx2 (ARM Mali PanVK)**.
- **melonDS** (Android port: **rafaelvcaetano**) - Referenced independently for portable Android emulator ergonomics.
- **WatermelonDS** (**SapphireRhodonite**) - UI architecture inspiration (independent from rafaelvcaetano's melonDS Android port).
