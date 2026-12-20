# STORM GRAFX 1.10.10

## Русский (RU)
- **Поддержка кастомных драйверов MTK/Mali Vulkan и MaliSX2:** устранена блокировка проверки `/dev/mali0` политикой SELinux на Android 11+ (определение MaliSX2 по архитектуре GPU), добавлен резервный поиск библиотек `panvkPreferred` для архивов без `libraryName` в `meta.json`.
- **Кристально чистый звук и стабильность Android 13 / TV Box:** полностью устранены принудительные глухие low-pass фильтры звука и инверсия Oboe DRC (возвращено чистое звучание эталона 1.3.0), перенесены защита пересоздания Vulkan-семафоров, безопасный жизненный цикл пользовательских ICD-драйверов (`safe_close_vk_lib`), единственная активная видеоповерхность и троттленный ADPF, исключающие белый экран и вылеты на Android 13 и ТВ-приставках.
- **Истинно замедленная перемотка Rewind:** скорость 0.5x откалибрована до плавного покадрового замедления (~6 кадров/сек назад с учетом интервала снимков) для миллисекундного контроля, сохранены единые 3 жеста (короткое нажатие, удержание, двойной клик для кругового меню скорости) для Ускорения и Перемотки.
- **Крупные горячие клавиши и идеальные оверлеи:** горячие клавиши в горизонтальном режиме увеличены в 1.5+ раза (от 44dp) с гарантированным резервом пространства без наложения и обрезки кнопок платформ (MIC, COIN, L/R, ZL/ZR), во всех эмуляторах применена единая прямоугольная портретная панель горячих клавиш и аутентичная ровная геометрия реальных контроллеров без наклонов.
- **Полная унификация главного экрана, Настроек и Windows x64:** внедрена единая строка сортировки в стиле STORM GCW (выпадающий список с иконками A-Z, Недавние, По времени, Платформа + счетчик игр + Сетка/Список), двойные выпадающие фильтры Категорий и Платформ с иконками, единый 12-раздельный хаб Настроек, 5 канонических профилей STORM COMPILER, 4 профиля производительности, очищенные рабочие шейдеры и уникальные безели.
- **Платформенные улучшения STORM GRAFX:** Удалена дублирующая плашка обновлений SGW на главном экране, кнопка выхода отображается только на ТВ-приставках, уменьшен шрифт заголовка, внедрены выпадающий фильтр MOD и панель «Сортировка» с 14 иконками, увеличены шрифты нижних и экранных кнопок, добавлены цветные анимированные хоткеи и значки меню паузы StormPauseTileIcon, очищены упоминания JIT -> STORM COMPILER, исправлено URI-кодирование SGW (280 правил EQ8 Ultra).

## English (EN)
- **MTK/Mali Vulkan & MaliSX2 Driver Support:** removed SELinux-fragile `/dev/mali0` gate blocking MaliSX2 detection on Android 11+ devices and added `panvkPreferred` library fallback when custom driver packages omit `libraryName` in `meta.json`.
- **Crystal-Clear Audio & Android 13 / TV Box Stability:** eliminated forced muffled audio low-pass filters and Oboe DRC issues (restoring crystal-clear 1.3.0-grade fidelity), deployed Vulkan acquire semaphore recreation, safe custom ICD lifecycle (`safe_close_vk_lib`), single active video surface allocation, and throttled ADPF to eliminate 2-3 minute white-screen exits on Android 13 TV boxes.
- **True Slow-Motion Rewind Calibration:** calibrated 0.5x rewind to smooth millisecond-accurate slow motion (~6 game frames/sec backward, capture-interval compensated) with unified 3-gesture controls (tap toggle, hold momentary, double-tap radial speed wheel) for both Fast-Forward and Rewind.
- **Larger Landscape Hotkeys & Authentic Overlays:** enlarged landscape wing hotkeys by 1.5x+ (>= 44dp) with dedicated clearance preventing MIC/COIN/shoulder overlap, unified edge-to-edge rectangular portrait hotkey bars, and authentic straight real-hardware controller geometry across all platforms.
- **Full Home, Settings & Windows x64 Unification:** unified STORM GCW-style Sort Bar (icon dropdown + game counter + Grid/List toggle), dual Category + Platform icon dropdowns, 12-section Settings hub, 5 canonical STORM COMPILER modes, 4 Performance modes, deduplicated working shaders, and unique platform bezels.
- **STORM GRAFX Highlights:** Removed redundant top SGW updates banner, gated Exit button to Android TV devices, refined compact header typography, added MOD dropdown filter and full-width Sort bar with 14 icons, enlarged pause bottom and virtual gamepad button labels, upgraded hotkey bar and StormPauseTileIcon badges, purged JIT branding to STORM COMPILER, and hardened SGW URI encoding (280-rule EQ8 Ultra).

## Español (ES)
- **STORM GRAFX 1.10.10:** Audio cristalino sin filtro low-pass forzado, estabilidad total en Android 13 y TV Box (semaforos Vulkan y superficie unica), rebobinado 0.5x en camara lenta real, teclas rapidas horizontales 1.5x mas grandes sin solapamiento, barra de ordenacion unificada estilo STORM GCW, 12 secciones de Ajustes y paridad completa en Windows x64. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM GRAFX 1.10.10:** Audio cristallin sans filtre passe-bas force, stabilite Android 13 / TV Box (semaphores Vulkan et surface unique), rembobinage 0.5x au ralenti precis, raccourcis paysage agrandis 1.5x sans chevauchement, barre de tri unifiee style STORM GCW, 12 sections de Parametres et parite Windows x64 complete. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM GRAFX 1.10.10:** Kristallklarer Ton ohne erzwungenen Tiefpassfilter, volle Android 13 / TV-Box-Stabilitaet (Vulkan-Semaphoren und Einzelflaeche), echtes Zeitlupen-Rewind bei 0.5x, 1.5x groessere Querformat-Hotkeys ohne Ueberlappung, einheitliche STORM GCW-Sortierleiste, 12 Einstellungsbereiche und Windows x64 Paritaet. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM GRAFX 1.10.10:** Audio cristallino senza filtro passa-basso forzato, stabilita completa su Android 13 e TV Box (semafori Vulkan e superficie singola), riavvolgimento 0.5x al rallentatore reale, tasti rapidi orizzontali 1.5x piu grandi senza sovrapposizioni, barra ordinamento stile STORM GCW, 12 sezioni Impostazioni e parita Windows x64. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM GRAFX 1.10.10:** Audio cristalino sem filtro passa-baixa forcado, estabilidade total no Android 13 e TV Box (semaforos Vulkan e superficie unica), retrocesso 0.5x em camera lenta real, atalhos horizontais 1.5x maiores sem sobreposicao, barra de ordenacao unificada estilo STORM GCW, 12 secoes de Configuracoes e paridade Windows x64. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.10.10:** Audio jernih tanpa filter low-pass paksa, stabilitas penuh Android 13 / TV Box (semafor Vulkan dan permukaan tunggal), rewind 0.5x gerak lambat presisi, tombol pintas lanskap 1.5x lebih besar tanpa tumpang tindih, bilah urut terpadu gaya STORM GCW, 12 halaman Pengaturan, dan paritas Windows x64. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM GRAFX 1.10.10:** 強制ローパスフィルタを除去したクリアな音質、Android 13 / TV Box向けVulkanセマフォ再生成・単一サーフェスによる安定化、真のスローモーション0.5x巻き戻し、重なりのない1.5倍大型横画面ホットキー、STORM GCW形式の並び替えバー、12カテゴリ統一設定およびWindows x64完全統一を実現しました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM GRAFX 1.10.10:** 강제 로우패스 필터를 제거한 선명한 오디오, Android 13 / TV 박스 안정화(Vulkan 세마포어 재생성 및 단일 서피스), 진정한 슬로우모션 0.5x 되감기, 겹침 없는 1.5배 대형 가로 핫키, STORM GCW 스타일 정렬 바, 12개 통합 설정 페이지 및 Windows x64 완전 통일을 적용했습니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM GRAFX 1.10.10:** 彻底移除强制闷音低通滤波并恢复清澈音质，全面加固 Android 13 与电视盒子稳定性（Vulkan 信号量重建与单一画面层），精准校准 0.5x 慢动作倒带，横屏快捷键放大 1.5 倍以上且零重叠，统一 STORM GCW 风格排序栏、12 大设置页面及 Windows x64 完整体验。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM GRAFX 1.10.10:** जबरन मफल लो-पास ऑडियो हटाकर साफ ध्वनि, Android 13 और TV Box स्थिरता (Vulkan सेमाफोर और सिंगल सरफेस), सटीक स्लो-मोशन 0.5x रिवाइंड, बिना ओवरलैप 1.5x बड़े लैंडस्केप हॉटकी, STORM GCW शैली की सॉर्ट बार, 12 एकीकृत सेटिंग पेज और Windows x64 पूर्ण समानता जोड़ी गई है। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।

---

## STORM GRAFX 1.10.7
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
- **STORM GRAFX 1.10.0:** Localizacion completa en 12 idiomas, nueva barra de biblioteca con 2 filtros desplegables, arranque en frio acelerado con extraccion asincrona de BIOS y sombreadores, soporte completo de pistas .cue/.ccd/.toc/.m3u con deduplicacion SAF y cuota LRU de 1 GB, STORM DRIVER 13.0.0, controles activos de latencia de audio, overclock de CPU, mando de 6 botones, cache Vulkan y multijugador NEC Multitap 1-5P / LAN / Relay. Incluye soporte mejorado para drivers Vulkan MaliSX2/PanVK en MTK/Mali sin bloqueo SELinux.

## Français (FR)
- **STORM GRAFX 1.10.0:** Localisation complete en 12 langues, barre de bibliotheque a 2 filtres deroulants, demarrage a froid accelere avec extraction asynchrone des BIOS et shaders, prise en charge complete des pistes .cue/.ccd/.toc/.m3u avec deduplication SAF et quota LRU de 1 Go, STORM DRIVER 13.0.0, reglages actifs pour la latence audio, l'overclock CPU, la manette 6 boutons, le cache Vulkan et le multijoueur NEC Multitap 1-5P / LAN / Relay. Inclut le support ameliore des pilotes Vulkan MaliSX2/PanVK sur MTK/Mali sans blocage SELinux.

## Deutsch (DE)
- **STORM GRAFX 1.10.0:** Vollstaendige Lokalisierung in 12 Sprachen, Bibliothek mit 2 Dropdown-Filtern, schnellerer Kaltstart durch asynchrone BIOS-/Shader-Entpackung, vollstaendige Unterstuetzung fuer .cue/.ccd/.toc/.m3u-Tracks mit SAF-Deduplizierung und 1-GB-LRU-Limit, STORM DRIVER 13.0.0, aktive Regler fuer Audiolatenz, CPU-Uebertaktung, 6-Tasten-Pad, Vulkan-Shader-Cache sowie NEC Multitap 1-5P / LAN / Relay. Enthaelt verbesserte Unterstuetzung fuer MTK/Mali Vulkan- und MaliSX2/PanVK-Treiber ohne SELinux-Blockade.

## Italiano (IT)
- **STORM GRAFX 1.10.0:** Localizzazione completa in 12 lingue, libreria con barra a 2 menu a discesa, avvio a freddo piu rapido con estrazione asincrona di BIOS e shader, supporto completo per tracce .cue/.ccd/.toc/.m3u con deduplicazione SAF e quota LRU da 1 GB, STORM DRIVER 13.0.0, controlli attivi per latenza audio, overclock CPU, pad a 6 tasti, cache shader Vulkan e multiplayer NEC Multitap 1-5P / LAN / Relay. Include supporto migliorato per i driver Vulkan MaliSX2/PanVK su MTK/Mali senza blocchi SELinux.

## Português (PT-BR)
- **STORM GRAFX 1.10.0:** Localizacao completa em 12 idiomas, biblioteca com barra de 2 filtros suspensos, inicializacao a frio acelerada com extracao asincrona de BIOS e shaders, suporte completo a faixas .cue/.ccd/.toc/.m3u com deduplicacao SAF e cota LRU de 1 GB, STORM DRIVER 13.0.0, controles ativos de latencia de audio, overclock de CPU, controle de 6 botoes, cache Vulkan e multijogador NEC Multitap 1-5P / LAN / Relay. Inclui suporte aprimorado para drivers Vulkan MaliSX2/PanVK em MTK/Mali sem bloqueio SELinux.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.10.0:** Lokalisasi penuh dalam 12 bahasa termasuk bahasa Indonesia, bilah pustaka dengan 2 filter dropdown, startup lebih cepat dengan ekstraksi BIOS dan shader asinkron, dukungan penuh trek .cue/.ccd/.toc/.m3u dengan deduplikasi SAF dan kuota cache LRU 1 GB, STORM DRIVER 13.0.0, pengaturan aktif untuk latensi audio, overclock CPU, pad 6 tombol, cache shader Vulkan, serta multipemain NEC Multitap 1-5P / LAN / Relay. Menyertakan dukungan driver Vulkan MaliSX2/PanVK untuk MTK/Mali tanpa hambatan SELinux.

## 日本語 (JA)
- **STORM GRAFX 1.10.0:** 12言語の完全ローカライズ、2つのドロップダウンフィルターバーを備えたライブラリ、BIOS・シェーダー・キャッシュの非同期化による起動高速化、.cue/.ccd/.toc/.m3uトラック対応とSAF重複排除・1GB LRUキャッシュ制限、STORM DRIVER 13.0.0、音声遅延・CPUオーバークロック・6ボタンパッド・Vulkanシェーダーキャッシュ設定、NECマルチタップ1-5P/LAN/リレー対戦に対応しました。 SELinux制限を回避したMTK/Mali向けMaliSX2/PanVKカスタムドライバ検出にも対応しました。

## 한국어 (KO)
- **STORM GRAFX 1.10.0:** 12개 언어 완전 현지화, 2개 드롭다운 필터 바를 갖춘 라이브러리, BIOS/셰이더/캐시 비동기 로딩을 통한 빠른 실행, .cue/.ccd/.toc/.m3u 트랙 지원 및 SAF 중복 제거와 1GB LRU 캐시 제한, STORM DRIVER 13.0.0, 오디오 지연/CPU 오버클럭/6버튼 패드/Vulkan 셰이더 캐시 실시간 설정, NEC 멀티탭 1-5P / LAN / 릴레이 멀티플레이어를 적용했습니다. SELinux 차단을 우회한 MTK/Mali용 MaliSX2/PanVK 커스텀 드라이버 지원이 강화되었습니다.

## 简体中文 (ZH-Hans)
- **STORM GRAFX 1.10.0:** 全面完成12种语言本地化，升级双下拉筛选栏游戏库，异步化 BIOS、着色器与缓存解析以大幅加速冷启动，完善 .cue/.ccd/.toc/.m3u 轨道文件支持与 SAF 去重及 1 GB LRU 缓存限额，更新至 STORM DRIVER 13.0.0，实时接入音频延迟、CPU 超频、6 键手柄、Vulkan 着色器缓存设置，并支持 NEC Multitap 1-5P / LAN / 互联网中继联机。 新增绕过 SELinux 限制的 MTK/Mali Vulkan 与 MaliSX2/PanVK 驱动兼容支持。

## हिन्दी (HI)
- **STORM GRAFX 1.10.0:** सभी 12 भाषाओं में पूर्ण स्थानीयकरण, 2-ड्रॉपडाउन फ़िल्टर बार के साथ नई लाइब्रेरी, बैकग्राउंड BIOS/शेडर/कैश लोडिंग से तेज़ स्टार्टअप, .cue/.ccd/.toc/.m3u ट्रैक सपोर्ट के साथ SAF डुप्लिकेट हटाना और 1 GB LRU कैश सीमा, STORM DRIVER 13.0.0, ऑडियो लेटेंसी/CPU ओवरक्लॉक/6-बटन पैड/Vulkan शेडर कैश नियंत्रण और NEC मल्टीटैप 1-5P / LAN / रिले मल्टीप्लेयर जोड़े गए हैं। SELinux बाधा के बिना MTK/Mali Vulkan और MaliSX2/PanVK कस्टम ड्राइवर सपोर्ट जोड़ा गया है।
