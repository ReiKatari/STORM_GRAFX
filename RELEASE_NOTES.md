## STORM GRAFX 1.10.5
- Fixed session stability (ADPF throttling, RA ping isolation, thermal UI marshaling, Vulkan fallback resilience), rewind pacing & 450ms double-tap radial window, dedicated P1/P2 controller cards, dialog gamepad navigation & TextField activation, Hardcore launch toast guard, and Vulkan driver metadata persistence.

## 1.10.3
- **Platform Icons in STORM GAMES WORLD (Android & Windows):** added dedicated NEC platform icons (`ic_plat_*.png`) to all STORM GAMES WORLD tabs and filter chips.
- **Delete Game with Confirmation:** added safe local ROM deletion (including exclusive `.cue`/`.ccd`/`.toc` companion cleanup and SAF write-permission validation) to card long-press and desktop right-click menus.
- **100% MicroSD & USB OTG / External Storage Support:** added TTL volume cache refresh, UUID-less volume fallback via `createOpenDocumentTreeIntent()`, disconnected-volume library cache preservation, and Windows inaccessible-folder safe enumeration.
- **Opt-In Direct Launch from STORM GAMES WORLD:** added reactive Direct Play toggle in library settings with seamless catalog merging and LRU temporary stream cache.

## 1.10.2

- Full-screen, uniform-height, zero-truncation overlay and bezel/skin dialogs on Android.
- Wired unique per-platform Nano Banana 3 bezels across all 13 NEC platforms on Android and Windows (`assets/bezels/<platform_key>/<style>.webp` and `_portrait.webp`).
- Complete 12-language localization for all remaining settings values and hardware labels (Android & Windows) and removed third-party core selector from Settings UI while keeping automatic STORM CORE routing.

## 1.10.1

- Added unified 2-dropdown filter bar with Nano Banana 3 category and NEC hardware icons (Android & Windows).
- Removed top platform badges from game covers across Library and STORM GAMES WORLD.

# STORM GRAFX 1.10.0

## Русский (RU)
- **Единый стандарт STORM Android и 12 языков:** завершена полная локализация на все 12 языков (включая полный перевод индонезийского языка), обновлена панель библиотеки с 2 выпадающими фильтрами, колонкой Продолжить игру в ландшафте и раздельным отображением версий базовых ROM и переводов.
- **Быстрый запуск, SAF и работа с CD-образами:** перенесены извлечение BIOS, распаковка шейдеров и парсинг кэша библиотеки в фоновые потоки, добавлены каноническая дедупликация file:// и SAF, поддержка смежных треков .cue/.ccd/.toc/.m3u и LRU-квота кэша 1 ГБ.
- **Ядро STORM CORE, настройки и Vulkan Driver 13.0.0:** обновлен каталог драйверов до STORM DRIVER 13.0.0 и malisx2 0.7.0, подключены живые настройки задержки звука, разгона CPU, 6-кнопочного пада, выбора ядра PCE и кэша шейдеров Vulkan, а также обновлен диалог сетевой игры для режимов NEC Multitap 1-5P / LAN / Internet Relay.

## English (EN)
- **STORM Unified Android Standard & 12 Locales:** completed full 12-language localization (including complete Indonesian translation), upgraded the Library with a unified 2-dropdown filter bar, Continue Playing landscape column, and separate Base vs Translation version display.
- **Faster Startup, SAF & CD Media Handling:** moved BIOS extraction, shader unpacking, and library cache parsing to background threads; added canonical file:// vs SAF deduplication, full .cue/.ccd/.toc/.m3u companion track handling, and a 1 GB LRU active ROM cache quota.
- **STORM CORE, Settings & STORM DRIVER 13.0.0:** updated the Vulkan driver catalog to STORM DRIVER 13.0.0 and malisx2 0.7.0, wired live controls for audio latency, CPU overclock, 6-button pad, PCE core preference, and Vulkan shader cache, and updated Multiplayer for NEC Multitap 1-5P / LAN / Internet Relay.

## Español (ES)
- **STORM GRAFX 1.10.0:** Localizacion completa en 12 idiomas, nueva barra de biblioteca con 2 filtros desplegables, arranque en frio acelerado con extraccion asincrona de BIOS y sombreadores, soporte completo de pistas .cue/.ccd/.toc/.m3u con deduplicacion SAF y cuota LRU de 1 GB, STORM DRIVER 13.0.0, controles activos de latencia de audio, overclock de CPU, mando de 6 botones, cache Vulkan y multijugador NEC Multitap 1-5P / LAN / Relay.

## Français (FR)
- **STORM GRAFX 1.10.0:** Localisation complete en 12 langues, barre de bibliotheque a 2 filtres deroulants, demarrage a froid accelere avec extraction asynchrone des BIOS et shaders, prise en charge complete des pistes .cue/.ccd/.toc/.m3u avec deduplication SAF et quota LRU de 1 Go, STORM DRIVER 13.0.0, reglages actifs pour la latence audio, l'overclock CPU, la manette 6 boutons, le cache Vulkan et le multijoueur NEC Multitap 1-5P / LAN / Relay.

## Deutsch (DE)
- **STORM GRAFX 1.10.0:** Vollstaendige Lokalisierung in 12 Sprachen, Bibliothek mit 2 Dropdown-Filtern, schnellerer Kaltstart durch asynchrone BIOS-/Shader-Entpackung, vollstaendige Unterstuetzung fuer .cue/.ccd/.toc/.m3u-Tracks mit SAF-Deduplizierung und 1-GB-LRU-Limit, STORM DRIVER 13.0.0, aktive Regler fuer Audiolatenz, CPU-Uebertaktung, 6-Tasten-Pad, Vulkan-Shader-Cache sowie NEC Multitap 1-5P / LAN / Relay.

## Italiano (IT)
- **STORM GRAFX 1.10.0:** Localizzazione completa in 12 lingue, libreria con barra a 2 menu a discesa, avvio a freddo piu rapido con estrazione asincrona di BIOS e shader, supporto completo per tracce .cue/.ccd/.toc/.m3u con deduplicazione SAF e quota LRU da 1 GB, STORM DRIVER 13.0.0, controlli attivi per latenza audio, overclock CPU, pad a 6 tasti, cache shader Vulkan e multiplayer NEC Multitap 1-5P / LAN / Relay.

## Português (PT-BR)
- **STORM GRAFX 1.10.0:** Localizacao completa em 12 idiomas, biblioteca com barra de 2 filtros suspensos, inicializacao a frio acelerada com extracao asincrona de BIOS e shaders, suporte completo a faixas .cue/.ccd/.toc/.m3u com deduplicacao SAF e cota LRU de 1 GB, STORM DRIVER 13.0.0, controles ativos de latencia de audio, overclock de CPU, controle de 6 botoes, cache Vulkan e multijogador NEC Multitap 1-5P / LAN / Relay.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.10.0:** Lokalisasi penuh dalam 12 bahasa termasuk bahasa Indonesia, bilah pustaka dengan 2 filter dropdown, startup lebih cepat dengan ekstraksi BIOS dan shader asinkron, dukungan penuh trek .cue/.ccd/.toc/.m3u dengan deduplikasi SAF dan kuota cache LRU 1 GB, STORM DRIVER 13.0.0, pengaturan aktif untuk latensi audio, overclock CPU, pad 6 tombol, cache shader Vulkan, serta multipemain NEC Multitap 1-5P / LAN / Relay.

## 日本語 (JA)
- **STORM GRAFX 1.10.0:** 12言語の完全ローカライズ、2つのドロップダウンフィルターバーを備えたライブラリ、BIOS・シェーダー・キャッシュの非同期化による起動高速化、.cue/.ccd/.toc/.m3uトラック対応とSAF重複排除・1GB LRUキャッシュ制限、STORM DRIVER 13.0.0、音声遅延・CPUオーバークロック・6ボタンパッド・Vulkanシェーダーキャッシュ設定、NECマルチタップ1-5P/LAN/リレー対戦に対応しました。

## 한국어 (KO)
- **STORM GRAFX 1.10.0:** 12개 언어 완전 현지화, 2개 드롭다운 필터 바를 갖춘 라이브러리, BIOS/셰이더/캐시 비동기 로딩을 통한 빠른 실행, .cue/.ccd/.toc/.m3u 트랙 지원 및 SAF 중복 제거와 1GB LRU 캐시 제한, STORM DRIVER 13.0.0, 오디오 지연/CPU 오버클럭/6버튼 패드/Vulkan 셰이더 캐시 실시간 설정, NEC 멀티탭 1-5P / LAN / 릴레이 멀티플레이어를 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM GRAFX 1.10.0:** 全面完成12种语言本地化，升级双下拉筛选栏游戏库，异步化 BIOS、着色器与缓存解析以大幅加速冷启动，完善 .cue/.ccd/.toc/.m3u 轨道文件支持与 SAF 去重及 1 GB LRU 缓存限额，更新至 STORM DRIVER 13.0.0，实时接入音频延迟、CPU 超频、6 键手柄、Vulkan 着色器缓存设置，并支持 NEC Multitap 1-5P / LAN / 互联网中继联机。

## हिन्दी (HI)
- **STORM GRAFX 1.10.0:** सभी 12 भाषाओं में पूर्ण स्थानीयकरण, 2-ड्रॉपडाउन फ़िल्टर बार के साथ नई लाइब्रेरी, बैकग्राउंड BIOS/शेडर/कैश लोडिंग से तेज़ स्टार्टअप, .cue/.ccd/.toc/.m3u ट्रैक सपोर्ट के साथ SAF डुप्लिकेट हटाना और 1 GB LRU कैश सीमा, STORM DRIVER 13.0.0, ऑडियो लेटेंसी/CPU ओवरक्लॉक/6-बटन पैड/Vulkan शेडर कैश नियंत्रण और NEC मल्टीटैप 1-5P / LAN / रिले मल्टीप्लेयर जोड़े गए हैं।
