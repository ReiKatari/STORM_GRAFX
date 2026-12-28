# Third-Party Notices - STORM GRAFX

**STORM GRAFX** incorporates or interacts with open-source software, emulation cores, libraries, standards, and utilities developed by their respective authors. All trademarks and copyrights belong to their respective owners.

## Attributed Components and Upstream Projects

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

## Prebuilt Native Libraries (Android `jniLibs`)

The repository includes prebuilt native shared libraries required for reproducible Android APK packaging:

- `app/src/main/jniLibs/arm64-v8a/liblibrashader.so`
- `app/src/main/jniLibs/armeabi-v7a/liblibrashader.so`
- `app/src/main/jniLibs/x86_64/liblibrashader.so`

## License Compliance

Upstream third-party components retain their original licenses (MIT, Apache-2.0, BSD, MPL-2.0, LGPL, or GPL as specified in their respective source trees and upstream repositories).
