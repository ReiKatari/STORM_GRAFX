<p align="center"><img src="logo.png" width="220" alt="STORM GRAFX Logo" /></p>
<h1 align="center">STORM GRAFX</h1>
<img src="https://img.shields.io/badge/Платформы-Android%20%7C%20Windows%20x64-0ea5e9" alt="Платформы" />
<img src="https://img.shields.io/badge/Ядро-STORM%20CORE%20(11%20систем%20NEC)-7c3aed" alt="Ядро" />
<img src="https://img.shields.io/badge/Android-Kotlin%20%7C%20Jetpack%20Compose%20%7C%20NDK%2028-16a34a" alt="Android" />
<img src="https://img.shields.io/badge/Desktop-.NET%2010%20%7C%20Avalonia%20UI%20%7C%20SkiaSharp-2563eb" alt="Desktop" />
<img src="https://img.shields.io/badge/Графика-Vulkan%201.1%20%7C%20OpenGL%20ES%203.2%20%7C%20librashader-ea580c" alt="Графика" />
<img src="https://img.shields.io/badge/Лицензия-MPL--2.0-475569" alt="Лицензия" />

> Флагманский бесплатный кроссплатформенный эмулятор полной линейки консолей и компьютеров NEC (11 систем) для Android и Windows x64. Объединяет единое ядро STORM CORE с суперблочным W^X JIT-компилятором STORM COMPILER (V810 для PC-FX), Vulkan 1.1 / OpenGL ES 3.2 / librashader / SkSL, 32 арт-рамки, 24 3D-скина, хаб драйверов ARM Mali PanVK / Adreno и каталог STORM GAMES WORLD.

**Версия:** `1.10.12` | **GitHub:** [ReiKatari/STORM_GRAFX](https://github.com/ReiKatari/STORM_GRAFX) | **Релизы:** [STORM GRAFX 1.10.12](https://github.com/ReiKatari/STORM_GRAFX/releases/tag/1.10.12) | **STORM GAMES WORLD:** [Страница проекта](https://stormgamesworld.ru/programs?repo=STORM_GRAFX) | **Конфиденциальность:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) | **Лицензии:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)

---

## О проекте

**STORM GRAFX** - это 100% бесплатный эмулятор с открытым исходным кодом (`MPL-2.0`, без рекламы, подписок и телеметрии) для всех 11 консолей и домашних компьютеров **NEC** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**.

Проект выполнен в фирменной дизайн-системе экосистемы **STORM** (**Watermelon** на Android и **AuroraFluid** на Windows), открывается в полноэкранном режиме, полностью локализован на 12 языков (`ru`, `en`, `de`, `es`, `fr`, `it`, `pt-BR`, `id`, `ja`, `zh-Hans`, `ko`, `hi`) и хранит все пользовательские данные на Android в единой открытой папке `/storage/emulated/0/STORM GRAFX/` (правило E317).

---

## Технологический стек

- **Нативное ядро**: C/C++17, STORM CORE (`storm_grafx_core`), Geargrafx, Beetle PCE (`storm_engine_pce`), Beetle PC-FX (`storm_engine_pcfx`), PC6001VX, QUASI88 (`storm_engine_q88`, `fmgen`), Neko Project II kai (`storm_engine_np2`)
- **Оптимизация и SIMD**: STORM COMPILER (`Interpreter / Balanced / Turbo / Max`), `FastDispatch`, нативный `x86-64` и `ARM64` W^X V810 SuperBlock JIT (`memfd_create`), `IdleSkip`, инвалидация SMC
- **Android**: Kotlin, Jetpack Compose, Material 3, Android NDK 28 (`arm64-v8a`, `armeabi-v7a`), CMake, Ninja, Coil, ADPF
- **Windows x64**: C#, .NET 10, Avalonia UI, SkiaSharp (SkSL), MSVC Release, XInput, прямой проброс клавиатуры NEC
- **Графика и шейдеры**: Vulkan 1.1, OpenGL ES 3.2, librashader (`.slang` / `.slangp` / `.glsl` / `.glslp`, 34 пресета + `dot.glsl`), AMD FidelityFX FSR 1 / FSR 3, libadrenotools (Adreno Turnip / ARM Mali PanVK `malisx2`)
- **Звук и сохранения**: Google Oboe, WinMM, Dynamic Rate Control (DRC), Эрмитова интерполяция, 3-режимный HPF, XOR-перемотка (Rewind), патчи IPS / IPS32 / UPS / BPS
- **Экосистема и сервисы**: RetroAchievements (`rcheevos`), RAM Cheat Finder, libchdr, Zstandard, LZMA SDK, Libretro Thumbnails, GitHub / STORM GAMES WORLD Updater

---

## Поддерживаемые платформы и форматы

### Поддерживаемые 11 систем NEC и требования BIOS

| Система NEC | Движок по умолчанию | Статус BIOS | Ожидаемые файлы BIOS (и алиасы) | Поддерживаемые носители |
| --- | --- | --- | --- | --- |
| **NEC TurboGrafx-16** (PC Engine) | STORM CORE | Не требуется | - | `.pce`, `.hes`, `.zip`, `.7z` |
| **NEC SuperGrafx** | STORM CORE | Не требуется | - | `.sgx`, `.pce`, `.zip`, `.7z` |
| **NEC TurboExpress** (PC Engine GT) | STORM CORE | Не требуется | - | `.pce`, `.zip`, `.7z` |
| **NEC TurboGrafx-CD** (PC Engine CD-ROM2) | STORM CORE | **Обязателен реальный BIOS** | `syscard3.pce` (`syscard3u.pce`, `syscard3j.pce`, `syscard2.pce`, `syscard1.pce`, `gexpress.pce`) | `.chd`, `.cue`, `.ccd`, `.iso`, `.toc`, `.m3u` |
| **NEC PC-FX** | STORM CORE + V810 JIT | **Обязателен реальный BIOS** | `pcfx.rom` (`pcfxbios.bin`, `pcfxv101.bin`); опционально `fx-scsi.rom` | `.chd`, `.cue`, `.ccd`, `.toc`, `.pcfx`, `.m3u` |
| **NEC PC-6001** (mkII / mkIISR) | STORM CORE | Встроенный совместимый | `BASICROM.60` (`BASICROM.62`, `BASICROM.61`), `CGROM60.60` (`CGROM60.62`, `CGROM60m.62`) | `.p6`, `.p6t`, `.cas`, `.wav`, `.d88`, `.zip`, `.7z` |
| **NEC PC-6601** (6601SR) | STORM CORE | Встроенный совместимый | `BASICROM.66` (`SYSTEMROM1.64`, `SYSTEMROM1.68`, `BASICROM.68`), `VOICEROM.66` (`VOICEROM.62`) | `.p6`, `.p6t`, `.d88`, `.cas`, `.wav`, `.zip`, `.7z` |
| **NEC PC-8001** (mkII) | STORM CORE | **Обязателен реальный BIOS** | `n88n.rom` или `n80.rom` (`pc8001.rom`); опционально `disk.rom` | `.n80`, `.d88`, `.t88`, `.cmt`, `.zip`, `.7z` |
| **NEC PC-8801** (mkIISR / VA) | STORM CORE | **Обязателен реальный BIOS** | `n88.rom`, `n88_0.rom`, `n88_1.rom`, `n88_2.rom`, `n88_3.rom`, `disk.rom` | `.d88`, `.88d`, `.t88`, `.n88`, `.cmt`, `.zip`, `.7z` |
| **NEC PC-9801** | STORM CORE | Встроенный HLE BIOS | `bios.rom`, `font.bmp` (`font.rom`), `sound.rom` | `.fdi`, `.hdm`, `.xdf`, `.2hd`, `.nfd`, `.d88`, `.hdi`, `.nhd`, `.vhd`, `.d98`, `.thd`, `.fdd`, `.nfdi`, `.iso`, `.cue`, `.ccd` |
| **NEC PC-9821** | STORM CORE | Встроенный HLE BIOS | `bios9821.rom` (`bios.rom`), `font.bmp` (`font.rom`), `sound.rom` | `.fdi`, `.hdm`, `.xdf`, `.2hd`, `.nfd`, `.d88`, `.hdi`, `.nhd`, `.vhd`, `.iso`, `.cue`, `.ccd` |

Встроенный **BIOS Manager** выполняет предзапусковую проверку с вычислением MD5 и отчётом по каждой платформе.

### Пакеты релизов

| Артефакт | Платформа | Назначение |
| --- | --- | --- |
| `STORM_GRAFX_1.10.12.apk` | Android 8.0+ (`arm64-v8a`, `armeabi-v7a`) | Подписанная двух-архитектурная сборка с единым ядром STORM CORE, Google Oboe, librashader, 32 арт-рамками, 24 3D-скинами и хабом драйверов Vulkan / PanVK |
| `STORM_GRAFX_1.10.12_Windows.zip` | Windows 10/11 (x64) | Портативная версия с `STORM GRAFX.exe` и 5 нативными DLL (`storm_grafx_core`, `pce`, `pcfx`, `q88`, `np2`) |
| `STORM_GRAFX_1.10.12_Setup.exe` | Windows 10/11 (x64) | Подписанный установщик STORM INSTALLER (Standard / Portable, 11 языков) |

---

## Ключевые возможности

- **Единое ядро STORM CORE и STORM COMPILER**: интегрированные подсистемы `Geargrafx`, `Beetle PCE`, `Beetle PC-FX` (со строгим W^X dual-map `memfd_create` ARM64 V810 JIT и `FastDispatch`), `PC6001VX`, `QUASI88` (`fmgen` YM2203/YM2608) и `NP2kai` (HLE BIOS, FDD/HDD, SASI/IDE, FPU, PC-9801-86 / SB16) с авто-маршрутизацией и подсказками производительности ADPF.
- **Графика, Vulkan, шейдеры и драйверы**: Vulkan 1.1, OpenGL ES 3.2, `librashader` и SkiaSharp SkSL (`dot.glsl` + 34 пресета `.glsl` / `.glslp` / `.slang` / `.slangp`, многопроходный редактор, `CRT Scanlines`, `LCD Grid`, `RGB Subpixel`, `Sharp Bilinear`, `xBRZ`, AMD FSR 1 / FSR 3, цветопрофили NEC) и центр драйверов Vulkan / ARM Mali PanVK (`malisx2`, Turnip, Adreno 8xx/710/720 через `libadrenotools` с изоляцией `.so` в `filesDir/vulkan_drivers`).
- **32 арт-рамки NEC, 24 3D-скина и эргономичные оверлеи**: рамки (`Side Art`, `Hardware Studio`, `JP Edition`, `CRT Monitor`) с импортом PNG/WebP/CFG, 24 процедурных 3D-корпуса, редактор раскладки с Undo/Redo (40 шагов), оверлеи `2-кнопочный` / `Avenue Pad 6` / `FX-PAD`, правый стик (`Мышь NEC`, `Действия`, `D-Pad`, `Хоткеи`), экранная и физическая клавиатура `STORM_NEC_KEY_*`, мышь `PC-FX` / `PC-98xx` и горячая смена CD/дискет/кассет.
- **Быстрые сохранения (Quick Save/Load), перемотка, патчи и читы**: 10 быстрых слотов (`.st0`..`.st9`) с превью, `F5` / `F8`, XOR дельта-перемотка (Rewind), мягкое патчирование на лету (**IPS, IPS32, UPS, BPS**), чит-движок и живой сканер памяти **RAM Cheat Finder**, а также звук с DRC, Эрмитовой интерполяцией и 3-режимным HPF.
- **Единая папка данных `/storage/emulated/0/STORM GRAFX/` (E317)**: автоматическое создание 13 стандартных подпапок (`bios`, `saves`, `states`, `cheats`, `covers`, `screenshots`, `shaders`, `bezels`, `roms`, `logs`, `settings`, `drivers`, `cache`), безопасная односторонняя миграция и сохранение пользовательских шейдеров при обновлении приложения.
- **RetroAchievements, STORM GAMES WORLD и 12 языков**: живой рантайм **rcheevos** (Softcore / Hardcore 2x, Rich Presence, офлайн-очередь), единый 11-платформенный каталог, двойное зеркало обновлений и 12 языков локализации без горизонтальной прокрутки в настройках.

---

## Инструкция по использованию и горячие клавиши

### Быстрый старт (Android и Windows)

1. Запустите **STORM GRAFX** и укажите папки с образами в **«Настройки -> Библиотека и BIOS»** (на Android также работает `/storage/emulated/0/STORM GRAFX/roms/`, на Windows - Drag-and-Drop).
2. При необходимости откройте **BIOS Manager** и добавьте дампы для `TurboGrafx-CD`, `PC-FX`, `PC-8001` или `PC-8801` (для остальных систем BIOS не требуется или встроен).
3. Выберите скин, оверлей (`2-кнопочный`, `Avenue Pad 6`, `FX-PAD`), профиль геймпада (**XInput** на Windows) и шейдер RetroArch.
4. Для компьютеров `PC-6001..PC-9821` переключайте режим клавиатуры кнопкой на верхней панели HUD или клавишей `F12`.

### Горячие клавиши (Windows)

- **Управление NEC**: Стрелки (D-Pad), `X` (`I`), `Z` (`II`), `A` (`III`), `S` (`IV`), `Q` (`V`), `W` (`VI`), `Enter` (`Run`), `Backspace` (`Select`) + **XInput**
- **`Ctrl+K`** - Быстрая палитра команд и поиск игр
- **`Esc`** (или `Shift+Esc` при активной клавиатуре NEC) - Открыть / закрыть меню паузы
- **`F5` / `F8`** - Быстрое сохранение / Быстрая загрузка
- **`F9`** - Смена диска / дискеты / кассеты
- **`F11`** - Полноэкранный режим
- **`F12`** - Переключение сквозного режима клавиатуры NEC
- **`Ctrl+F12` / `PrintScreen`** - Сохранить скриншот в PNG (`%LOCALAPPDATA%\STORM GRAFX\screenshots`)
- **`Space` / `R`** - Ускорение (Fast-Forward) / Перемотка назад (Rewind)

---

## Сборка из исходного кода

### Требования

- **Android**: JDK 21, Android SDK Platform 36 (`compileSdk = 36`, `minSdk = 26`), Android NDK `28.0.13004108`, CMake `3.22.1+`, Ninja.
- **Windows x64**: Visual Studio 2022 / Insiders (MSVC), Windows SDK 10.0, CMake, Ninja, `.NET 10 SDK`.

### Команды сборки

```bash
git clone https://github.com/ReiKatari/STORM_GRAFX.git
cd STORM_GRAFX

# 1. Нативное ядро и изолированные движки (Windows x64, низконагруженная сборка)
cmake -S core -B core/build_win -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build core/build_win --parallel 4
./core/build_win/core_smoke_test.exe

# 2. Клиент Windows x64 (.NET 10 + Avalonia UI)
dotnet publish windows/src/StormGrafx.Desktop/StormGrafx.Desktop.csproj -c Release -r win-x64 --self-contained true -m:2 /nr:false

# 3. Релизная сборка Android APK (низконагруженная сборка)
./gradlew :app:assembleRelease --max-workers=2 -Dorg.gradle.priority=low
```

Готовые артефакты релиза сохраняются в папку `releases/` (`STORM_GRAFX_1.10.12.apk`, `STORM_GRAFX_1.10.12_Windows.zip`, `STORM_GRAFX_1.10.12_Setup.exe`).

---

## Благодарности и открытые проекты (Credits)

Проект **STORM GRAFX** создан благодаря выдающейся работе авторов и сообществ следующих открытых проектов:

- **[Geargrafx](https://github.com/drhelius/Geargrafx)** (**Ignacio Sanchez / drhelius**) - точная эмуляция TurboGrafx-16, TurboGrafx-CD, SuperGrafx и TurboExpress.
- **[Beetle PCE](https://github.com/libretro/beetle-pce-libretro)** и **[Beetle PC-FX](https://github.com/libretro/beetle-pcfx-libretro)** (**Mednafen Team** и участники **Libretro**) - альтернативный движок PC Engine / CD и эмуляция 32-битной консоли NEC PC-FX.
- **[PC6001VX](https://github.com/eighttails/PC6001VX)** (**eighttails** и **Yumitaro**) - эмуляция компьютеров NEC PC-6001 / PC-6601 и встроенные совместимые ROM.
- **[QUASI88](https://github.com/libretro/quasi88-libretro)** (**Showzoh Fukunaga** и **RetroArch Team**) - эмуляция компьютеров NEC PC-8001 / PC-8801.
- **[Neko Project II kai (`NP2kai`)](https://github.com/AZO234/NP2kai)** (**Yui**, **AZO234** и сообщество NP2kai) - эмуляция семейства NEC PC-9801 / PC-9821 и встроенный HLE BIOS.
- **[librashader](https://github.com/SnowflakePowered/librashader)** (**Ronny Chan / SnowflakePowered**) - кросс-API движок шейдеров RetroArch `.slangp` для OpenGL ES 3 и Vulkan.
- **[RetroAchievements / rcheevos](https://github.com/RetroAchievements/rcheevos)** (**Jamiras** и сообщество RetroAchievements) - хеширование, достижения, таблицы лидеров, Rich Presence и поддержка режима Hardcore.
- **[Google Oboe](https://github.com/google/oboe)** - низколатентный вывод звука AAudio / OpenSL ES на Android.
- **[AMD FidelityFX FSR](https://github.com/GPUOpen-Effects/FidelityFX-FSR)** - алгоритмы пространственного масштабирования изображения.
- **[melonDS](https://github.com/melonDS-emu/melonDS)** (Android-порт: **rafaelvcaetano**) - референсные идеи управления для портативных Android-приложений.
- **[WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS)** (**SapphireRhodonite**) - вдохновение в области современного интерфейса Android UI.
- **[Avalonia UI](https://avaloniaui.net/)**, **[SkiaSharp](https://github.com/mono/SkiaSharp)**, **Jetpack Compose**, **Coil**, **libchdr**, **Zstandard**, **LZMA SDK** и **[Libretro Thumbnails](https://github.com/libretro-thumbnails)** - UI-фреймворки, форматы сжатия дисков и официальная база обложек.

---

## Лицензия, конфиденциальность и информация о бесплатности

- **Полная бесплатность:** **STORM GRAFX** полностью бесплатен и распространяется с открытым исходным кодом (`MPL-2.0`) - без рекламы, без встроенных покупок, без подписок и без телеметрии.
- **Лицензия проекта:** [LICENSE](LICENSE) (`MPL-2.0`).
- **Политика конфиденциальности:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) (ноль телеметрии; сохраняются только локальные файлы пользователя и токен RetroAchievements при явном входе).
- **Лицензии сторонних компонентов:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) (полный перечень всех ядер, библиотек и исходных репозиториев).
- **Официальная страница:** [stormgamesworld.ru](https://stormgamesworld.ru/programs?repo=STORM_GRAFX).
