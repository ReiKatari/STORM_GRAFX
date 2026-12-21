# STORM GRAFX 1.10.11

## Русский (RU)
- **Стабильность Android 13 и доступ к хранилищу (E301):** безопасный запуск настроек доступа ко всем файлам с флагом `FLAG_ACTIVITY_NO_HISTORY`, перехват `ActivityNotFoundException`, ограничение `READ_EXTERNAL_STORAGE`/`WRITE_EXTERNAL_STORAGE` через `maxSdkVersion="32"`, `setTheme()` до `super.onCreate()` и отложенный вызов `applyImmersiveFullscreen`.
- **Аутентичные ТВ-таблицы и живой фон (E302, E307):** обновлены таблицы `УЭИТ-0167`, `ТИТ-0249 бис`, `SMPTE RP 219`, `Philips PM5544`, `EBU`, `Telefunken FuBK` и высокодетализированная `RCA Indian Head`, убран лишний плотный фон заголовков и настроек (непрозрачность `0.52` темная / `0.38` светлая), добавлен живой фон и полноэкранный просмотрщик на Windows x64.
- **Корректная атрибуция (E303):** уточнены ссылки на `melonDS` Android (`rafaelvcaetano`) и `WatermelonDS` (`SapphireRhodonite`) в документации.
- **Сканирование библиотеки и онбординг (E304):** карточка `EmptyLibraryOnboarding` отображается только при отсутствии настроенных папок и вне сканирования; добавлены карточки сканирования и пустой папки, защита `pruneMissingCachedRoms()` и ровные кнопки `48dp` со сбалансированными плашками накопителей.
- **Сопоставление и загрузка STORM GAMES WORLD (E305):** объединение `perPlatformTranslations` и `overviewTranslations` без потери `md5`/`crc`/`chdSha1`/`fileSizeBytes`, чтение SHA-1 заголовка CHD v5 (смещение `84..104`), приоритет `/dl/<releaseId>`, сброс устаревших `.part` и проверка размера файла.
- **Двухступенчатая стереопанорама DSP (E308):** обновлен `StormAudioStereoPanorama.hpp` (M/S с моно-басом 140 Гц, псевдостерео-декоррелятор >220 Гц и мягкий лимитер 0.85) с учетом частоты дискретизации; добавлена полная реализация и ползунок `0..12` (`Выключено`) на Windows x64.

## English (EN)
- **Android 13 Storage Stability (E301):** safe `FLAG_ACTIVITY_NO_HISTORY` all-files access launch catching `ActivityNotFoundException`, `maxSdkVersion="32"` on legacy storage permissions, `setTheme()` before `super.onCreate()`, and deferred `applyImmersiveFullscreen`.
- **Authentic TV Test Cards & Live Background (E302, E307):** updated `UEIT-0167`, `TIT-0249 bis`, `SMPTE RP 219`, `Philips PM5544`, `EBU`, `Telefunken FuBK`, and high-resolution `RCA Indian Head`, removed opaque header/settings shrouds (`0.52` dark / `0.38` light), and added live TV calibration background plus fullscreen viewer on Windows x64.
- **Accurate Upstream Credits (E303):** clearly distinguished `melonDS` Android port (`rafaelvcaetano`) from `WatermelonDS` (`SapphireRhodonite`).
- **Library Scan Guard & Onboarding Layout (E304):** strictly guarded `EmptyLibraryOnboarding` with `!isScanning && !hasConfiguredFolders`, added scanning and empty-folder cards, protected `pruneMissingCachedRoms()` during scans, and unified `48dp` buttons and storage pills.
- **STORM GAMES WORLD Matching & Download (E305):** merged `perPlatformTranslations` and `overviewTranslations` preserving `md5`/`crc`/`chdSha1`/`fileSizeBytes`, added CHD v5 header SHA-1 reader (offset `84..104`), prioritized `/dl/<releaseId>`, cleared stale `.part` files on release change, and verified downloaded size against `fileSizeBytes`.
- **Dual-Stage Stereo Panorama DSP (E308):** upgraded `StormAudioStereoPanorama.hpp` (140 Hz mono-bass anchor M/S, >220 Hz pseudo-stereo decorrelator, soft-knee limiter above 0.85) with sample-rate tracking, plus full Windows x64 DSP implementation and `0..12` slider.

## Español (ES)
- **STORM GRAFX 1.10.11:** Estabilidad de almacenamiento en Android 13 (E301), cartas de ajuste TV autenticas y fondo en vivo en Android y Windows (E302, E307), creditos precisos (E303), proteccion de escaneo y botones uniformes (E304), fusion de hashes SGW y lector SHA-1 CHD v5 (E305) y DSP de panorama estereo de doble etapa (E308).

## Français (FR)
- **STORM GRAFX 1.10.11:** Stabilite du stockage Android 13 (E301), mires TV authentiques et arriere-plan anime sur Android et Windows (E302, E307), credits exacts (E303), protection du scan et cartes uniformes (E304), fusion des empreintes SGW et lecteur SHA-1 CHD v5 (E305) et DSP panorama stereo double etage (E308).

## Deutsch (DE)
- **STORM GRAFX 1.10.11:** Android-13-Speicherstabilitaet (E301), authentische TV-Testbilder und Live-Hintergrund auf Android und Windows (E302, E307), korrekte Danksagungen (E303), Scan-Schutz und einheitliches Onboarding (E304), SGW-Hash-Zusammenfuehrung und CHD-v5-SHA-1-Leser (E305) sowie zweistufiges Stereo-Panorama-DSP (E308).

## Italiano (IT)
- **STORM GRAFX 1.10.11:** Stabilita archiviazione Android 13 (E301), monoscopi TV autentici e sfondo animato su Android e Windows (E302, E307), crediti accurati (E303), protezione scansione e onboarding uniforme (E304), unione hash SGW e lettore SHA-1 CHD v5 (E305) e DSP panorama stereo a doppio stadio (E308).

## Português (PT-BR)
- **STORM GRAFX 1.10.11:** Estabilidade de armazenamento no Android 13 (E301), cartas de teste TV autenticas e fundo ao vivo no Android e Windows (E302, E307), creditos precisos (E303), protecao de escaneamento e botoes uniformes (E304), mesclagem de hashes SGW e leitor SHA-1 CHD v5 (E305) e DSP panorama estereo de estagio duplo (E308).

## 日本語 (JA)
- **STORM GRAFX 1.10.11:** Android 13 ストレージ安定性改善 (E301)、本物の TV テストパターンとライブ背景の Android / Windows 対応 (E302, E307)、クレジット表記の修正 (E303)、スキャン中の空ライブラリ誤表示防止 (E304)、SGW ハッシュ統合と CHD v5 SHA-1 読み取り (E305)、2 段階ステレオパノラマ DSP (E308)。

## 简体中文 (ZH-Hans)
- **STORM GRAFX 1.10.11:** 修复 Android 13 存储权限崩溃 (E301)，更新真实电视测试图并支持 Android 与 Windows 实时背景 (E302, E307)，修正上游致谢信息 (E303)，修复扫描期间误显示引导页 (E304)，合并 SGW 哈希并支持 CHD v5 SHA-1 读取 (E305)，升级双级立体声全景 DSP (E308)。

## 한국어 (KO)
- **STORM GRAFX 1.10.11:** Android 13 저장소 안정성 개선 (E301), 정통 TV 테스트 패턴 및 Android / Windows 실시간 배경 적용 (E302, E307), 크레딧 표기 정확화 (E303), 스캔 중 빈 라이브러리 보호 (E304), SGW 해시 병합 및 CHD v5 SHA-1 리더 추가 (E305), 2단계 스테레오 파노라마 DSP 업그레이드 (E308).

## हिन्दी (HI)
- **STORM GRAFX 1.10.11:** Android 13 स्टोरेज स्थिरता (E301), प्रामाणिक TV टेस्ट कार्ड और Android / Windows लाइव पृष्ठभूमि (E302, E307), सटीक क्रेडिट (E303), स्कैन के दौरान खाली लाइब्रेरी सुरक्षा (E304), SGW हैश मर्ज व CHD v5 SHA-1 रीडर (E305) और ड्यूल-स्टेज स्टीरियो पैनोरमा DSP (E308)।

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.10.11:** Stabilitas penyimpanan Android 13 (E301), kartu uji TV autentik dan latar belakang aktif di Android dan Windows (E302, E307), kredit akurat (E303), perlindungan pemindaian pustaka (E304), penggabungan hash SGW dan pembaca SHA-1 CHD v5 (E305), serta DSP panorama stereo dua tahap (E308).
