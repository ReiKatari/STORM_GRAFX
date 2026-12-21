<p align="center">
  <img src="logo.png" width="220" alt="STORM GRAFX Logo" />
</p>

<h1 align="center">STORM GRAFX</h1>

<p align="center">
  <strong>Флагманский кроссплатформенный эмулятор консолей и компьютеров NEC (11 систем + единое ядро STORM CORE + STORM COMPILER + Vulkan 1.1 / GLES3 / librashader / SkSL + 32 арт-рамки и 24 3D-скина + 34 шейдера RetroArch + интерактивная клавиатура/мышь/смена дисков NEC + ARM Mali PanVK Driver Hub + интерфейс STORM Watermelon / AuroraFluid)</strong><br />
  Платформы: <code>Android (arm64-v8a, armeabi-v7a)</code> и <code>Windows x64</code>
</p>

<p align="center">
  <strong>Версия 1.10.11</strong> -
  <a href="https://github.com/ReiKatari/STORM_GRAFX">GitHub Repository</a> -
  <a href="https://github.com/ReiKatari/STORM_GRAFX/releases/latest">Последний релиз (Latest Release)</a> -
  <a href="https://stormgamesworld.ru/programs?repo=STORM_GRAFX">Страница на STORM GAMES WORLD</a> -
  <a href="PRIVACY_POLICY.md">Политика конфиденциальности (Privacy Policy)</a> -
  <a href="THIRD_PARTY_LICENSES.md">Лицензии и компоненты (Third-Party Licenses)</a>
</p>

---

## О проекте

**STORM GRAFX** - это 100% бесплатный эмулятор с открытым исходным кодом (MPL-2.0, без рекламы, без платных подписок и без телеметрии) для полной линейки консолей и компьютеров **NEC** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**.

Проект выполнен в фирменной дизайн-системе экосистемы **STORM** (**Watermelon** на Android и **AuroraFluid** на Windows), открывается в истинно полноэкранном режиме, полностью локализован на **12 языков** (`ru`, `en`, `de`, `es`, `fr`, `it`, `pt-BR`, `id`, `ja`, `zh-Hans`, `ko`, `hi`) и объединяет **единое ядро STORM CORE для всех 11 систем NEC**, **STORM COMPILER**, **Vulkan 1.1 / OpenGL ES 3.2 / SkiaSharp SkSL**, **официальные шейдеры RetroArch (`dot.glsl` + 34 пресета, `.glsl`/`.glslp`/`.slang`/`.slangp` через `librashader` и SkSL)**, **32 художественные рамки NEC и 24 процедурных 3D-скина**, **RetroAchievements (`rcheevos`)** и **единый 11-платформенный каталог STORM GAMES WORLD**.

---

## Поддерживаемые 11 систем NEC и требования BIOS

| Система NEC | Движок по умолчанию | Статус BIOS | Ожидаемые файлы BIOS (и алиасы) | Поддерживаемые носители |
| --- | --- | --- | --- | --- |
| **NEC TurboGrafx-16** (PC Engine) | `STORM CORE` | Не требуется | - | `.pce`, `.hes`, `.zip`, `.7z` |
| **NEC SuperGrafx** | `STORM CORE` | Не требуется | - | `.sgx`, `.pce`, `.zip`, `.7z` |
| **NEC TurboExpress** (PC Engine GT) | `STORM CORE` | Не требуется | - | `.pce`, `.zip`, `.7z` |
| **NEC TurboGrafx-CD** (PC Engine CD-ROM2) | `STORM CORE` | **Обязателен реальный BIOS** | `syscard3.pce` (`syscard3u.pce`, `syscard3j.pce`, `syscard2.pce`, `syscard1.pce`, `gexpress.pce`) | `.chd`, `.cue`, `.ccd`, `.iso`, `.toc`, `.m3u` |
| **NEC PC-FX** | `STORM CORE` + `V810 JIT` | **Обязателен реальный BIOS** | `pcfx.rom` (`pcfxbios.bin`, `pcfxv101.bin`); опционально `fx-scsi.rom` | `.chd`, `.cue`, `.ccd`, `.toc`, `.pcfx`, `.m3u` |
| **NEC PC-6001** (mkII / mkIISR) | `STORM CORE` | Встроенный совместимый (реальный опционально) | `BASICROM.60` (`BASICROM.62`, `BASICROM.61`), `CGROM60.60` (`CGROM60.62`, `CGROM60m.62`) | `.p6`, `.p6t`, `.cas`, `.wav`, `.d88`, `.zip`, `.7z` |
| **NEC PC-6601** (6601SR) | `STORM CORE` | Встроенный совместимый (реальный опционально) | `BASICROM.66` (`SYSTEMROM1.64`, `SYSTEMROM1.68`, `BASICROM.68`), `VOICEROM.66` (`VOICEROM.62`) | `.p6`, `.p6t`, `.d88`, `.cas`, `.wav`, `.zip`, `.7z` |
| **NEC PC-8001** (mkII) | `STORM CORE` | **Обязателен реальный BIOS** | `n88n.rom` или `n80.rom` (`pc8001.rom`); опционально `disk.rom` | `.n80`, `.d88`, `.t88`, `.cmt`, `.zip`, `.7z` |
| **NEC PC-8801** (mkIISR / VA) | `STORM CORE` | **Обязателен реальный BIOS** | `n88.rom`, `n88_0.rom`, `n88_1.rom`, `n88_2.rom`, `n88_3.rom`, `disk.rom` | `.d88`, `.88d`, `.t88`, `.n88`, `.cmt`, `.zip`, `.7z` |
| **NEC PC-9801** | `STORM CORE` | Встроенный HLE BIOS (реальный опционально) | `bios.rom`, `font.bmp` (`font.rom`), `sound.rom` | `.fdi`, `.hdm`, `.xdf`, `.2hd`, `.nfd`, `.d88`, `.hdi`, `.nhd`, `.vhd`, `.d98`, `.thd`, `.fdd`, `.nfdi`, `.iso`, `.cue`, `.ccd` |
| **NEC PC-9821** | `STORM CORE` | Встроенный HLE BIOS (реальный опционально) | `bios9821.rom` (`bios.rom`), `font.bmp` (`font.rom`), `sound.rom` | `.fdi`, `.hdm`, `.xdf`, `.2hd`, `.nfd`, `.d88`, `.hdi`, `.nhd`, `.vhd`, `.iso`, `.cue`, `.ccd` |

Встроенный **BIOS Manager** выполняет предзапусковую проверку с вычислением MD5 и точным отчётом по каждой платформе, не допуская тихого падения при отсутствии обязательных дампов для `TurboGrafx-CD`, `PC-FX`, `PC-8001` или `PC-8801`.

---

## Ключевые особенности и архитектура

### 1. Унифицированная архитектура из единое ядро STORM CORE и STORM COMPILER
- **Geargrafx (`storm_grafx_core`):** высокоточная эмуляция HuC6280 / HuC6270 / HuC6202 для `TurboGrafx-16`, `TurboGrafx-CD`, `SuperGrafx` и `TurboExpress` с поддержкой Arcade Card, CHD, Zstandard и LZMA.
- **Beetle PCE (`storm_engine_pce`):** изолированный движок на базе Mednafen для `TurboGrafx-16/CD`, `SuperGrafx` и `TurboExpress` в составе единого ядра STORM CORE с авто-маршрутизацией.
- **Beetle PC-FX (`storm_engine_pcfx`):** 32-битная эмуляция `NEC PC-FX` (V810, HuC6273, KING, RAINBOW, 7up) с поддержкой CD/CHD и деинтерлейсингом.
- **PC6001VX (`storm_grafx_core`):** эмуляция домашних компьютеров `NEC PC-6001` и `PC-6601` со встроенным совместимым ROM.
- **QUASI88 (`storm_engine_q88`):** изолированный движок для `NEC PC-8001` и `NEC PC-8801` с FM-синтезом YM2203/YM2608 (`fmgen`).
- **Neko Project II kai (`storm_engine_np2`):** изолированный движок для `NEC PC-9801` и `NEC PC-9821` с поддержкой HLE BIOS, FDD/HDD, SASI/IDE, FPU, MMX/SSE и звуковых плат PC-9801-86 / Sound Blaster 16.
- **STORM COMPILER (суперблочный JIT и FastDispatch):** режимы `Interpreter`, `Balanced`, `Turbo` и `Max`, хеш-таблица `FastDispatch`, нативный x86-64 и ARM64 V810 SuperBlock JIT для `PC-FX`, O(1) negative-cache и прямой SuperBlock chaining, пропуск циклов ожидания (`IdleSkip`), инвалидация при самомодифицирующемся коде (`SMC`) и телеметрия кэша в реальном времени.
- **Графика, звук и функции удобства:**
  - **Vulkan 1.1 + OpenGL ES 3.2 + RetroArch `librashader`** на Android и **SkiaSharp SkSL** на Windows (`dot.glsl`, 34 готовых пресета `.glsl`/`.glslp`/`.slang`/`.slangp`, многопроходный редактор цепочки шейдеров, `CRT Scanlines`, `LCD Grid`, `RGB Subpixel`, `Sharp Bilinear`, `xBRZ`, **AMD FidelityFX FSR 1** и **FSR 3**, а также точное выравнивание GLES3-вьюпорта под вырезы рамок).
  - **Цветокоррекция NEC:** профили `PCE RGB`, `TG-16 Composite`, `TurboExpress LCD`, `PC-98 CRT`, `PC-6001 Green` и `Modern Boost`.
  - **Аудио DSP и низкая задержка:** динамический контроль частоты (**Dynamic Rate Control, DRC**), Эрмитова интерполяция, 3-режимный фильтр верхних частот (`Off` / `Accurate` / `Remove DC`) и **Google Oboe** (Android) / **WinMM** (Windows).
  - **Перемотка, патчи и читы:** XOR дельта-сжатие перемотки назад (`Rewind`), быстрые слоты сохранений (`.st0`..`.st9`), мягкое патчирование на лету (**IPS, IPS32, UPS, BPS**), движок чит-кодов и живой сканер памяти **RAM Cheat Finder**.

### 2. 32 арт-рамки NEC, 24 3D-скина, эргономичные оверлеи, правый стик, клавиатура, мышь и смена носителей
- **32 художественные рамки NEC + импорт PNG/CFG и 24 3D-корпуса + режим «Без корпуса»:** тематические рамки (`Side Art`, `Hardware Studio`, `JP Edition`, `CRT Monitor`) для всех 11 систем с автоподгонкой под портрет и альбом, импортом `.png`/`.webp`/`.cfg`, а также модели 3D-корпусов для `TurboGrafx-16`, `PC Engine`, `CoreGrafx I/II`, `TurboDuo`, `PC Engine Duo-RX`, `SuperGrafx`, `TurboExpress`, `PC Engine GT`, `PC-FX` (White / Dark Edition), `PC-6001` / `mkII`, `PC-6601SR`, `PC-8001` / `mkII`, `PC-8801` (`mkIISR` / `MA2`), `PC-9801` (`VM` / Amber CRT / Green CRT), `PC-9821Ra`, `Trinitron CRT` и `STORM Aurora`.
- **Независимые профили по системам, оверлей и редактор с Undo/Redo:** увеличенный эргономичный оверлей с быстрыми действиями (`Клавиатура`, `Диск / Носитель`, `6 кнопок`, `Мышь`, `Правый стик`, `Скриншот`), редактор раскладки с историей отмены до 40 шагов, карусель 10 быстрых слотов с превью, кастомизатор меню паузы 1:1 с `STORM DS`, а также отдельные по платформам 3D-скин, затемнение корпуса, пресет экрана, стиль кнопок, 2-кнопочный / 6-кнопочный оверлей (`Avenue Pad 6` / `FX-PAD`), турбо-переключатели `I`/`II` и шейдер RetroArch.
- **Правый аналоговый стик, интерактивная клавиатура, мышь и горячая смена дисков:** сквозной правый стик с режимами (`Авто`, `Мышь NEC`, `Кнопки действий`, `Дубль D-Pad`, `Горячие клавиши`, `Выключен`), встроенная экранная и сквозная физическая клавиатура NEC (`STORM_NEC_KEY_*`) для компьютеров `PC-6001..PC-9821`, проброс мыши для `PC-FX` и `PC-98xx` и мгновенная смена CD/дискет/кассет прямо во время игры.

### 3. Хаб драйверов Vulkan / ARM Mali PanVK, RetroAchievements, обновления и STORM GAMES WORLD
- **Центр драйверов Vulkan и ARM Mali PanVK (Android):** 15 репозиториев драйверов, включая **STORM DRIVER**, **KIMCHI / Mr. Purple / Weab-Chan / Whitebelyash Turnip**, фильтры для **Adreno 8xx / 710 / 720** и **malisx2 (ARM Mali PanVK)**, с импортом ZIP-пакетов и кнопкой очистки кэша шейдеров.
- **RetroAchievements (`rcheevos`):** полноценная поддержка достижений, таблиц лидеров, Rich Presence, режима **Hardcore** (с блокировкой загрузки состояний, перемотки и читов в Hardcore) и офлайн-очереди синхронизации.
- **Двойное зеркало обновлений:** переключение между **STORM GAMES WORLD** и **GitHub** с автоматическим резервным переходом и чистой установкой.
- **Каталог STORM GAMES WORLD для всех 11 платформ:** просмотр игр по всем 11 системам NEC, региональные обложки, переводы `STORM TEAM` на русский язык, точное сравнение версий и обновление файлов с сохранением всех сейвов и состояний.

---

## Что нового в версии 1.5.0

- **Новая фирменная иконка без границ**: пересозданная насыщенная неоновая иконка с CD-ROM2 диском, HuCard и монограммой `GX` в едином стиле семейства STORM (Android Adaptive Icon `mipmap-anydpi-v26`, legacy/round и Windows x64).
- **Управление и унификация STORM DS**: отключение и автоскрытие сенсорного управления при подключении геймпада, два режима ускорения (`Hold` и `Toggle`), горячая кнопка вызова меню, объёмная 3D-анимация кнопок, безелы и 3D-скины NEC.
- **Графика, драйверы и ядро**: прокачанный **STORM CORE / STORM COMPILER**, FSR1/FSR3, 3D-глубина, единая библиотека шейдеров, поддержка драйверов ARM Mali PanVK (`malisx2`) + Adreno, 100% локализация на 12 языков и встроенные актуальные BIOS.

---

## Форматы сборок релиза

Актуальные сборки доступны на странице [последнего релиза на GitHub](https://github.com/ReiKatari/STORM_GRAFX/releases/latest) и на портале [STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_GRAFX):

| Артефакт | Платформа | Назначение |
| --- | --- | --- |
| **Android APK** | Android 8.0+ (`arm64-v8a`, `armeabi-v7a`, `x86_64`) | Подписанная универсальная сборка с единым ядром STORM CORE, `Google Oboe`, `librashader`, 32 арт-рамками и 24 3D-скинами, хабом драйверов Vulkan / PanVK и каталогом STORM GAMES WORLD |
| **Windows Portable ZIP** | Windows 10/11 (x64) | Автономный `STORM GRAFX.exe` + нативные библиотеки (`storm_grafx_core.dll`, `storm_engine_pce.dll`, `storm_engine_pcfx.dll`, `storm_engine_q88.dll`, `storm_engine_np2.dll`), режим портативного хранения через `portable.txt` |
| **Windows Setup EXE** | Windows 10/11 (x64) | Фирменный установщик `STORM INSTALLER` (11 языков, темы AuroraFluid, режимы Standard / Portable, установка в `Program Files` и регистрация в Windows) |

---

## Инструкция по использованию и горячие клавиши

### Быстрый старт (Android и Windows)
1. Запустите **STORM GRAFX** и укажите папки с образами в **«Настройки -> Библиотека и BIOS»** (на Windows также поддерживается перетаскивание файлов и папок в окно приложения).
2. При необходимости откройте **BIOS Manager** и добавьте системные ROM для `TurboGrafx-CD`, `PC-FX`, `PC-8001` или `PC-8801` (для `TurboGrafx-16`, `SuperGrafx` и `TurboExpress` BIOS не нужен; для `PC-6001`, `PC-6601`, `PC-9801` и `PC-9821` по умолчанию работает встроенный совместимый/HLE BIOS).
3. Выберите скин, оверлей (`2-кнопочный`, `Avenue Pad 6`, `FX-PAD`), раскладку клавиатуры/геймпада (включая **XInput** с виброотдачей на Windows) и шейдер в настройках или в меню паузы.
4. Для игр на компьютерах **PC-6001..PC-9821** переключайте режим клавиатуры кнопкой на верхней панели HUD или клавишей `F12`.

### Горячие клавиши (Windows)
- **Управление геймпадом NEC:** Стрелки (D-Pad), `X` (`I`), `Z` (`II`), `A` (`III`), `S` (`IV`), `Q` (`V`), `W` (`VI`), `Enter` (`Run`), `Backspace` (`Select`) + полная поддержка **XInput**
- **`Ctrl+K`** - Быстрая палитра команд и поиск игр
- **`Esc`** (или `Shift+Esc` при активной клавиатуре NEC) - Открыть / закрыть меню паузы
- **`F5` / `F8`** - Быстрое сохранение / Быстрая загрузка
- **`F9`** - Смена диска / дискеты / кассеты
- **`F12`** - Переключение сквозного режима клавиатуры NEC
- **`Ctrl+F12` / `PrintScreen`** - Сохранить скриншот в PNG (`%LOCALAPPDATA%\STORM GRAFX\screenshots`)
- **`Space`** - Ускорение эмуляции (Fast-Forward)
- **`R`** - Перемотка времени назад (Rewind)

---

## Сборка из исходного кода

### Требования (Android)
- **JDK**: 21
- **Android SDK**: Platform 36 (`compileSdk = 36`, `minSdk = 26`)
- **Android NDK**: `28.0.13004108`
- **CMake**: `3.22.1+` + **Ninja**

### Требования (Windows x64)
- **Visual Studio 2022 / Insiders (MSVC)** + **CMake** + **Ninja** + **Windows SDK 10.0** (для сборки `storm_grafx_core.dll` и изолированных движков)
- **.NET 10 SDK** (`10.0+`) (для клиента Avalonia UI и установщика)

### Команды сборки
```bash
git clone https://github.com/ReiKatari/STORM_GRAFX.git
cd STORM_GRAFX

# 1. Нативное ядро и изолированные движки (Windows x64, низконагруженная сборка)
cmake -S core -B core/build_win -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build core/build_win --parallel 4
./core/build_win/core_smoke_test.exe

# 2. Клиент Windows x64 (.NET 10 + Avalonia)
dotnet publish windows/src/StormGrafx.Desktop/StormGrafx.Desktop.csproj -c Release -r win-x64 --self-contained true -m:4

# 3. Релизная сборка Android APK (низконагруженная сборка)
./gradlew :app:assembleRelease --max-workers=3 -Dorg.gradle.priority=low
```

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
