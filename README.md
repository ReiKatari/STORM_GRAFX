<p align="center"><img src="logo.png" alt="STORM GRAFX" width="128" height="128" /></p>

<h1 align="center">STORM GRAFX</h1>

<p align="center">
<img src="https://img.shields.io/badge/Rust-Native_Desktop-8b5cf6?style=for-the-badge&logo=rust&logoColor=white" alt="Rust" />
<img src="https://img.shields.io/badge/WebView2-Tao_%2F_Wry-06b6d4?style=for-the-badge" alt="WebView2" />
<img src="https://img.shields.io/badge/Android-Jetpack_Compose-10b981?style=for-the-badge&logo=android&logoColor=white" alt="Android Jetpack Compose" />
<img src="https://img.shields.io/badge/Core-Native_C%2B%2B-3b82f6?style=for-the-badge" alt="Native C++ Core" />
<img src="https://img.shields.io/badge/Graphics-Vulkan_%2F_GLES_%2F_WebGL2-f59e0b?style=for-the-badge" alt="Vulkan / GLES / WebGL2" />
<img src="https://img.shields.io/badge/Languages-16-ec4899?style=for-the-badge" alt="16 Languages" />
</p>

## Описание

**STORM GRAFX** - полностью бесплатный эмулятор без рекламы, без платных подписок и без телеметрии для систем **все системы NEC: PC Engine / TurboGrafx-16, SuperGrafx, TurboExpress, PC Engine CD-ROM2, PC-FX, PC-6001, PC-6601, PC-8001, PC-8801 и PC-9801 / PC-9821** на **Windows** и **Android**.

Новый настольный клиент Windows перенесен на единую высокопроизводительную архитектуру **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) в фирменной дизайн-системе **STORM AURORA FLUID**. Клиент Android построен на **Jetpack Compose** с хранением пользовательских данных в открытой папке `/storage/emulated/0/STORM GRAFX/` и поддержкой полноэкранного режима без системных панелей.

Полезные документы и ссылки: [Политика конфиденциальности](PRIVACY_POLICY.md) | [Сторонние компоненты](THIRD_PARTY_LICENSES.md) | [Страница на STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_GRAFX) | [Репозиторий GitHub](https://github.com/ReiKatari/STORM_GRAFX).

<details>
<summary><strong>Скриншоты интерфейса</strong></summary>

<p align="center"><img src="assets/screenshots/01_library.png" alt="Библиотека игр STORM GRAFX" width="900" /></p>
<p align="center"><img src="assets/screenshots/02_settings.png" alt="Настройки STORM GRAFX" width="900" /></p>
<p align="center"><img src="assets/screenshots/03_gameplay.png" alt="Игровой процесс STORM GRAFX" width="900" /></p>
<p align="center"><img src="assets/screenshots/04_sgw.png" alt="Каталог STORM GAMES WORLD в STORM GRAFX" width="900" /></p>
<p align="center"><img src="assets/screenshots/05_guide.png" alt="Интерактивная инструкция STORM GRAFX" width="900" /></p>

</details>

## Происхождение и форки

Оригинальная оболочка **STORM TEAM**, интегрирующая открытые ядра **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88** и **Neko Project II kai (NP2kai)**.

В рамках экосистемы **STORM** проект STORM GRAFX использует единую архитектуру настольной оболочки на Rust, общий установщик Windows, унифицированное окно обновлений с зеркалами **GitHub** и **STORM GAMES WORLD**, а также общий стандарт локализации на 16 языков.

## Описание технологического стека
- **Настольный клиент Windows (Rust)**: `Rust`, `Tao`, `Wry/WebView2`, `Axum`, `Tokio`, локальный loopback-сервер с сессионным токеном, кастомное окно без системных рамок, системный трей и дизайн-система **STORM AURORA FLUID**.
- **Аудио и ввод Windows**: низколатентный вывод звука **WASAPI**, нативная поддержка геймпадов **XInput**, прямой проброс клавиатуры и мыши.
- **Графика Windows**: аппаратный рендеринг **WebGL2**, многопроходная постобработка **librashader** и масштабирование **AMD FidelityFX FSR**.
- **Клиент Android**: `Kotlin`, `Jetpack Compose`, `Material 3`, `Android NDK`, низколатентный звук **Google Oboe** (AAudio / OpenSL ES), `Coil` и загрузка пользовательских драйверов GPU через `libadrenotools`.
- **Нативные ядра эмуляции (C/C++)**: Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai внутри оптимизированной среды **STORM COMPILER** (SIMD AVX2 / SSE2 / ARM64 NEON, выровненные структуры памяти и быстрые кэши).
- **Онлайн, архивы и обложки**: `rcheevos` (RetroAchievements), поддержка архивов ZIP/7Z и сжатых образов, база обложек **Libretro Thumbnails**.
- **Установщик Windows**: единый однофайловый установщик на **.NET Windows Forms** со сжатием, чистым путем `C:\Program Files\STORM GRAFX`, тихим режимом `/S` и безопасным удалением.

## Ключевые возможности

- **Точная эмуляция и производительность**: нативные ядра C++ (Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai) с ускорителем **STORM COMPILER** (SIMD AVX2 / SSE2 / ARM64 NEON, выравнивание структур по кэш-линиям, быстрые неблокирующие счетчики).
- **Профильные возможности платформ**: Поддержка образов CHD/CUE/ISO/M3U, дискет D88/FDI/HDI/NFD, смены дисков и виртуальной клавиатуры компьютеров NEC, а также турбо-переключателей PC Engine.
- **Современный интерфейс STORM AURORA FLUID**: единая дизайн-система для Windows (`Rust` + `WebView2`) и Android (`Jetpack Compose`), 9 тем оформления, 13 акцентов, плавная анимация, кастомные выпадающие списки, переносимые вкладки и системный трей на Windows.
- **Библиотека игр и быстрый поиск**: сетка обложек, компактный список, автоматическое сканирование каталогов и архивов (ZIP, 7Z и поддерживаемые форматы образов), фильтрация по платформам и моментальный поиск.
- **Графика, шейдеры и безели**: аппаратный вывод **Vulkan**, **OpenGL ES** и **WebGL2**, многопроходной конвейер шейдеров **librashader** (`.slangp` / `.glslp`), пространственное масштабирование **AMD FidelityFX FSR**, библиотека аутентичных 3D-скинов и безелей.
- **Низколатентный звук**: вывод звука через **WASAPI** на Windows и **Google Oboe** (AAudio / OpenSL ES) на Android со стереообработкой без щелчков и рассинхронизации.
- **Управление и периферия**: полная поддержка геймпадов **XInput** и Android HID, гибкое переназначение клавиш, горячие клавиши, профили управления и экранный оверлей с настройкой прозрачности и масштаба.
- **Удобство игры**: быстрые сохранения и загрузка, ускорение времени, перемотка назад, пауза с единым меню, скриншоты, локальные патчи и читы.
- **Онлайн-функции**: интеграция **RetroAchievements (`rcheevos`)** (достижения, таблицы лидеров, Rich Presence, режим Hardcore), загрузка обложек **Libretro Thumbnails** и единое окно обновлений с выбором зеркал (`GitHub` / `STORM GAMES WORLD`).
- **16 языков и интерактивная инструкция (`F1`)**: полная локализация интерфейса, установщика, трея и руководства с алфавитным списком языков на родном языке и поддержкой RTL (`ar` / `ur`).

## Поддерживаемые платформы и форматы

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

**Примечание по BIOS:** Картриджи PC Engine / SuperGrafx работают без BIOS; для CD-ROM2 требуется `syscard3.pce`, для PC-FX - `pcfx.rom`, для PC-8001/PC-8801 - системные ROM в `bios/`, для PC-98 встроен HLE BIOS.

## Установка и запуск

- **Windows (Установщик)**: скачайте файл `Setup.exe` со страницы релизов [GitHub](https://github.com/ReiKatari/STORM_GRAFX/releases) или [STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_GRAFX) и запустите мастер установки. Путь по умолчанию: `C:\Program Files\STORM GRAFX`. Поддерживается тихая установка с ключом `/S`.
- **Windows (Портативный режим)**: скачайте архив `Portable.zip`, распакуйте в любую папку и запустите `STORM GRAFX.exe`. Рядом создается маркер `.portable` и каталог `data/`, без записей в реестр.
- **Android (APK)**: скачайте файл `.apk` со страницы релизов [GitHub](https://github.com/ReiKatari/STORM_GRAFX/releases) или [STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_GRAFX) и установите на смартфон или планшет (единая подпись позволяет обновлять поверх без удаления сохранений). Рабочий каталог: `/storage/emulated/0/STORM GRAFX/`.
- **Горячие клавиши и инструкция**: нажмите `F1` для открытия встроенной интерактивной инструкции на вашем языке, `Ctrl+O` для запуска образа, `F11` для полноэкранного режима и `Esc` для меню паузы.
- **Обновления**: встроенное окно обновлений проверяет свежие релизы через зеркала **STORM GAMES WORLD** и **GitHub** и поддерживает установку прямо из приложения.

## Благодарности

### Ядра эмуляции и референсы

- **[Geargrafx](https://github.com/drhelius/Geargrafx)** (**Ignacio Sanchez / drhelius**) - точная эмуляция TurboGrafx-16, TurboGrafx-CD, SuperGrafx и TurboExpress.
- **[Beetle PCE](https://github.com/libretro/beetle-pce-libretro)** и **[Beetle PC-FX](https://github.com/libretro/beetle-pcfx-libretro)** (**Mednafen Team** и участники **Libretro**) - альтернативный движок PC Engine / CD и эмуляция 32-битной консоли NEC PC-FX.
- **[PC6001VX](https://github.com/eighttails/PC6001VX)** (**eighttails** и **Yumitaro**) - эмуляция компьютеров NEC PC-6001 / PC-6601 и встроенные совместимые ROM.
- **[QUASI88](https://github.com/libretro/quasi88-libretro)** (**Showzoh Fukunaga** и **RetroArch Team**) - эмуляция компьютеров NEC PC-8001 / PC-8801.
- **[Neko Project II kai (`NP2kai`)](https://github.com/AZO234/NP2kai)** (**Yui**, **AZO234** и сообщество NP2kai) - эмуляция семейства NEC PC-9801 / PC-9821 и встроенный HLE BIOS.
- **[melonDS](https://github.com/melonDS-emu/melonDS)** (Android-порт: **rafaelvcaetano**) - референсные идеи управления для портативных Android-приложений.

### Форматы, архивы, аудио и образы

- **[Google Oboe](https://github.com/google/oboe)** - низколатентный вывод звука AAudio / OpenSL ES на Android.

### Шейдеры, графика и масштабирование

- **[librashader](https://github.com/SnowflakePowered/librashader)** (**Ronny Chan / SnowflakePowered**) - кросс-API движок шейдеров RetroArch `.slangp` для OpenGL ES 3 и Vulkan.
- **[AMD FidelityFX FSR](https://github.com/GPUOpen-Effects/FidelityFX-FSR)** - алгоритмы пространственного масштабирования изображения.
- **Jetpack Compose**, **Coil**, **libchdr**, **Zstandard**, **LZMA SDK** и **[Libretro Thumbnails](https://github.com/libretro-thumbnails)** - UI-фреймворки, форматы сжатия дисков и официальная база обложек.

### Библиотеки, интерфейсные фреймворки и рантаймы

- **[WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS)** (**SapphireRhodonite**) - вдохновение в области современного интерфейса Android UI.
- **Rust, Tao, Wry, Axum, Tokio, WebView2, WASAPI, XInput, WebGL2:** авторы и сообщества соответствующих открытых проектов - основа нового настольного клиента Windows.

### Драйверы GPU

- **libadrenotools и драйверы Vulkan / Turnip для устройств Qualcomm Adreno на Android.**

### Инструменты, сервисы и тестирование

- **[RetroAchievements / rcheevos](https://github.com/RetroAchievements/rcheevos)** (**Jamiras** и сообщество RetroAchievements) - хеширование, достижения, таблицы лидеров, Rich Presence и поддержка режима Hardcore.

## Локализация и описание на 16 языках

<details>
<summary><strong>Deutsch</strong></summary>

<div>

**STORM GRAFX** - Kostenloser Emulator ohne Werbung, Abonnements und Telemetrie für **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Neue Windows-Desktop-App auf **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) im Design **STORM AURORA FLUID**, Android-App mit **Jetpack Compose** und native C++-Kerne (**Kerne:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Bibliothek mit Covern, Shader-Pipeline (`librashader`), Rahmen- und Bezel-Bibliothek, Speicherstände, Zeitraffer, Rücklauf, RetroAchievements, Gamepad-Unterstützung und interaktive Anleitung (F1).
- Windows: `Setup.exe` (`C:\Program Files\STORM GRAFX`, silent `/S`) oder `Portable.zip` (`.portable` + `data/`). Android: `.apk`-Datei installieren (einheitliche Signatur für direkte Updates).

</div>

</details>

<details>
<summary><strong>English</strong></summary>

<div>

**STORM GRAFX** - Free emulator with no ads, no subscriptions, and no telemetry for **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Built on a new **Rust** Windows desktop shell (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) with **STORM AURORA FLUID**, **Android Jetpack Compose**, and native C++ emulation cores (**Cores:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Cover-art library, `librashader` shader pipeline, bezels and skins, save states, fast forward, rewind, RetroAchievements, full controller mapping, and an interactive built-in guide (F1).
- Windows: run `Setup.exe` (`C:\Program Files\STORM GRAFX`, silent `/S`) or extract `Portable.zip` (`.portable` + `data/`). Android: install the `.apk` package (unified signature supports in-place updates).

</div>

</details>

<details>
<summary><strong>Español</strong></summary>

<div>

**STORM GRAFX** - Emulador gratuito, sin anuncios, sin suscripciones y sin telemetría para **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Nueva aplicación de escritorio en Windows con **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) y **STORM AURORA FLUID**, cliente **Android Jetpack Compose** y núcleos nativos en C++ (**Núcleos:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Biblioteca con carátulas, shaders (`librashader`), marcos y biseles, estados guardados, avance rápido, rebobinado, RetroAchievements, soporte completo de mandos y guía interactiva (F1).
- Windows: ejecuta `Setup.exe` (`C:\Program Files\STORM GRAFX`, silencioso `/S`) o descomprime `Portable.zip` (`.portable` + `data/`). Android: instala el archivo `.apk`.

</div>

</details>

<details>
<summary><strong>Français</strong></summary>

<div>

**STORM GRAFX** - Émulateur gratuit, sans publicité, sans abonnement et sans télémétrie pour **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Nouvelle application Windows en **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) avec **STORM AURORA FLUID**, client **Android Jetpack Compose** et cœurs natifs C++ (**Cœurs:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Bibliothèque avec jaquettes, shaders (`librashader`), habillages et bordures, sauvegardes instantanées, avance rapide, rembobinage, RetroAchievements, prise en charge complète des manettes et guide interactif (F1).
- Windows : lancez `Setup.exe` (`C:\Program Files\STORM GRAFX`, silencieux `/S`) ou extrayez `Portable.zip` (`.portable` + `data/`). Android : installez le fichier `.apk`.

</div>

</details>

<details>
<summary><strong>Italiano</strong></summary>

<div>

**STORM GRAFX** - Emulatore gratuito, senza pubblicità, senza abbonamenti e senza telemetria per **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Nuova app desktop Windows in **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) con **STORM AURORA FLUID**, client **Android Jetpack Compose** e core nativi C++ (**Core:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Libreria con copertine, pipeline shader (`librashader`), cornici e skin, salvataggi rapidi, avanzamento veloce, riavvolgimento, RetroAchievements, supporto controller completo e guida interattiva (F1).
- Windows: avvia `Setup.exe` (`C:\Program Files\STORM GRAFX`, silenzioso `/S`) o estrai `Portable.zip` (`.portable` + `data/`). Android: installa il pacchetto `.apk`.

</div>

</details>

<details>
<summary><strong>Português (Brasil)</strong></summary>

<div>

**STORM GRAFX** - Emulador gratuito, sem anúncios, sem assinaturas e sem telemetria para **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Novo cliente desktop Windows em **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) com **STORM AURORA FLUID**, cliente **Android Jetpack Compose** e núcleos nativos em C++ (**Núcleos:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Biblioteca com capas, shaders (`librashader`), molduras e skins, estados salvos, avanço rápido, retrocesso, RetroAchievements, suporte completo a controles e guia interativo (F1).
- Windows: execute `Setup.exe` (`C:\Program Files\STORM GRAFX`, silencioso `/S`) ou extraia `Portable.zip` (`.portable` + `data/`). Android: instale o arquivo `.apk`.

</div>

</details>

<details>
<summary><strong>Tiếng Việt</strong></summary>

<div>

**STORM GRAFX** - Trình giả lập miễn phí, không quảng cáo, không đăng ký trả phí và không thu thập dữ liệu cho **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Ứng dụng Windows mới viết bằng **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) với giao diện **STORM AURORA FLUID**, ứng dụng **Android Jetpack Compose** và lõi C++ gốc (**Lõi:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Thư viện ảnh bìa, bộ đổ bóng `librashader`, khung viền, lưu trạng thái tức thì, tua nhanh, tua lại, RetroAchievements, hỗ trợ tay cầm đầy đủ và hướng dẫn tương tác (F1).
- Windows: chạy `Setup.exe` (`C:\Program Files\STORM GRAFX`, cài đặt im lặng `/S`) hoặc giải nén `Portable.zip` (`.portable` + `data/`). Android: cài đặt tệp `.apk`.

</div>

</details>

<details>
<summary><strong>Беларуская</strong></summary>

<div>

**STORM GRAFX** - Бясплатны эмулятар без рэкламы, падпісак і тэлеметрыі для **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Новае настольнае прыкладанне Windows на **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) у сістэме **STORM AURORA FLUID**, кліент **Android Jetpack Compose** і натыўныя ядры C++ (**Ядры:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Бібліятэка з вокладкамі, шэйдары `librashader`, безэлі і скіны, хуткія захаванні, паскарэнне, перамотка назад, RetroAchievements, поўная падтрымка геймпадаў і інтэрактыўная інструкцыя (F1).
- Windows: запусціце `Setup.exe` (`C:\Program Files\STORM GRAFX`, ціхі рэжым `/S`) або распакуйце `Portable.zip` (`.portable` + `data/`). Android: усталюйце файл `.apk`.

</div>

</details>

<details>
<summary><strong>Русский</strong></summary>

<div>

**STORM GRAFX** - Бесплатный эмулятор без рекламы, подписок и телеметрии для **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Новый клиент Windows на **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) в дизайн-системе **STORM AURORA FLUID**, клиент **Android Jetpack Compose** и нативные ядра C++ (**Ядра:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Библиотека с обложками, шейдеры `librashader`, безели и скины, быстрые сохранения, ускорение, перемотка назад, RetroAchievements, полная поддержка геймпадов и интерактивная инструкция (F1).
- Windows: запустите `Setup.exe` (`C:\Program Files\STORM GRAFX`, тихий режим `/S`) или распакуйте `Portable.zip` (`.portable` + `data/`). Android: установите файл `.apk` (единая подпись для обновления поверх).

</div>

</details>

<details>
<summary><strong>Українська</strong></summary>

<div>

**STORM GRAFX** - Безкоштовний емулятор без реклами, підписок і телеметрії для **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- Новий клієнт Windows на **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) у системі **STORM AURORA FLUID**, клієнт **Android Jetpack Compose** та нативні ядра C++ (**Ядра:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- Бібліотека з обкладинками, шейдери `librashader`, безелі та скіни, швидкі збереження, прискорення, перемотування назад, RetroAchievements, повна підтримка геймпадів та інтерактивна інструкція (F1).
- Windows: запустіть `Setup.exe` (`C:\Program Files\STORM GRAFX`, тихий режим `/S`) або розпакуйте `Portable.zip` (`.portable` + `data/`). Android: встановіть файл `.apk`.

</div>

</details>

<details>
<summary><strong>اردو</strong></summary>

<div dir="rtl">

**STORM GRAFX** - اشتہارات، سبسکرپشن اور ٹیلی میٹری کے بغیر مفت ایمولیٹر: **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- **Rust** (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`) پر مبنی نیا Windows کلائنٹ اور **STORM AURORA FLUID** ڈیزائن، **Android Jetpack Compose** ایپ اور نیٹو C++ کورز (**کورز:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- کور آرٹ لائبریری، `librashader` شیڈرز، فریم اور اسکنز، فوری سیو اسٹیٹس، فاسٹ فارورڈ، ریوائنڈ، RetroAchievements، مکمل گیم پیڈ سپورٹ اور انٹرایکٹو گائیڈ (F1)۔
- Windows: `Setup.exe` (`C:\Program Files\STORM GRAFX`, خاموش انسٹال `/S`) چلائیں یا `Portable.zip` نکالیں۔ Android: `.apk` فائل انسٹال کریں۔

</div>

</details>

<details>
<summary><strong>العربية</strong></summary>

<div dir="rtl">

**STORM GRAFX** - محاكي مجاني بدون إعلانات وبدون اشتراكات وبدون تتبع لـ **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- تطبيق سطح مكتب جديد لنظام Windows بلغة **Rust** (`Tao` و`Wry/WebView2` و`Axum` و`Tokio` و`WASAPI` و`XInput` و`WebGL2`) بتصميم **STORM AURORA FLUID** وتطبيق **Android Jetpack Compose** وأنوية C++ أصلية (**الأنوية:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- مكتبة أغلفة ألعاب، مظللات `librashader`، إطارات ومظاهر، حفظ فوري، تسريع وإرجاع، RetroAchievements، دعم كامل لأذرع التحكم ودليل تفاعلي (F1).
- Windows: شغّل `Setup.exe` (`C:\Program Files\STORM GRAFX`، وضع صامت `/S`) أو فك ضغط `Portable.zip`. Android: ثبّت ملف `.apk`.

</div>

</details>

<details>
<summary><strong>हिन्दी</strong></summary>

<div>

**STORM GRAFX** - बिना विज्ञापन, बिना सदस्यता और बिना टेलीमेट्री के नि:शुल्क एमुलेटर: **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- **STORM AURORA FLUID** के साथ **Rust** Windows डेस्कटॉप क्लाइंट (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`), **Android Jetpack Compose** और नेटिव C++ कोर (**कोर:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- कवर आर्ट लाइब्रेरी, `librashader` शेडर पाइपलाइन, फ्रेम और स्किन, सेव स्टेट्स, फास्ट फॉरवर्ड, रिवाइंड, RetroAchievements, पूर्ण कंट्रोलर समर्थन और इंटरैक्टिव गाइड (F1)।
- Windows: `Setup.exe` (`C:\Program Files\STORM GRAFX`, साइलेंट `/S`) चलाएं या `Portable.zip` अनज़िप करें। Android: `.apk` पैकेज इंस्टॉल करें।

</div>

</details>

<details>
<summary><strong>বাংলা</strong></summary>

<div>

**STORM GRAFX** - বিজ্ঞাপন, সাবস্ক্রিপশন ও টেলিমেট্রি ছাড়া বিনামূল্যের এমুলেটর: **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- **STORM AURORA FLUID** ডিজাইনে **Rust** Windows ক্লায়েন্ট (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`), **Android Jetpack Compose** ও নেটিভ C++ কোর (**কোর:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- কভার আর্ট লাইব্রেরি, `librashader` শেডার পাইপলাইন, ফ্রেম ও স্কিন, সেভ স্টেট, ফাস্ট ফরোয়ার্ড, রিওয়াইন্ড, RetroAchievements, পূর্ণ কন্ট্রোলার সাপোর্ট ও ইন্টারঅ্যাকটিভ গাইড (F1)।
- Windows: `Setup.exe` (`C:\Program Files\STORM GRAFX`, সাইলেন্ট `/S`) চালান অথবা `Portable.zip` এক্সট্র্যাক্ট করুন। Android: `.apk` ফাইল ইনস্টল করুন।

</div>

</details>

<details>
<summary><strong>日本語</strong></summary>

<div>

**STORM GRAFX** - 広告・サブスクリプション・テレメトリなしの無料エミュレーター: **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- **STORM AURORA FLUID** デザインの **Rust** 製 Windows クライアント (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`)、**Android Jetpack Compose** アプリ、ネイティブ C++ コアを搭載 (**コア:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- カバーアート付きライブラリ、`librashader` シェーダー、ベゼルとスキン、ステートセーブ、早送り・巻き戻し、RetroAchievements、コントローラー対応、対話型ガイド (F1)。
- Windows: `Setup.exe` (`C:\Program Files\STORM GRAFX`、サイレント `/S`) を実行するか `Portable.zip` を展開。Android: `.apk` をインストール。

</div>

</details>

<details>
<summary><strong>简体中文</strong></summary>

<div>

**STORM GRAFX** - 无广告、无订阅、无遥测的免费模拟器: **PC Engine, TurboGrafx-16, SuperGrafx, PC Engine CD, PC-FX, PC-6001, PC-88, PC-98**.

- 采用 **STORM AURORA FLUID** 设计的全新 **Rust** Windows 桌面端 (`Tao`, `Wry/WebView2`, `Axum`, `Tokio`, `WASAPI`, `XInput`, `WebGL2`)、**Android Jetpack Compose** 客户端与原生 C++ 核心 (**核心:** Geargrafx, Beetle PCE, Beetle PC-FX, PC6001VX, QUASI88, NP2kai).
- 封面库、`librashader` 着色器管线、边框与皮肤、即时存档、快进与倒带、RetroAchievements 成就、完整手柄映射和交互式指南 (F1)。
- Windows: 运行 `Setup.exe` (`C:\Program Files\STORM GRAFX`，静默参数 `/S`) 或解压 `Portable.zip`。Android: 安装 `.apk` 安装包。

</div>

</details>
