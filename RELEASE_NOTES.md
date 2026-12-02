# STORM GRAFX 1.1.0

---

## Русский

Крупное обновление архитектуры, производительности и интерфейса **STORM GRAFX 1.1.0** - объединение эмуляции всех 11 систем NEC в единое ядро **STORM CORE**, ускоренный **STORM COMPILER** и полное выравнивание стартового экрана, фильтров, плашек и настроек 1:1 с эталоном **STORM DS**.

### Что нового в 1.1.0
- **Единое ядро STORM CORE:** все 11 консолей и компьютеров NEC объединены под единым ядром `STORM CORE` с автоматической маршрутизацией и без устаревшего выбора `GearGrafx / Beetle PCE` в настройках и меню паузы.
- **Прокачанный STORM COMPILER (x86-64 + ARM64):** добавлен нативный эмиттер ARM64, 2-way кеш `FastDispatch` на 16 384 слота, O(1) отрицательный кеш для интерпретируемых PC (`hit_rate = 1.0000`), побитовая карта инвалидации SMC (64-бит на страницу), peephole-свертка констант (`LoadConst32`), снижение порога JIT (4/8) и цепочки до 4 суперблоков подряд.
- **Глубокая оптимизация ядра:** отдельный lock-free мьютекс аудио, кольцевой буфер 65 536 кадров на битовых масках, быстрый zero-copy/SWAR путь постобработки видео, целочисленный 3x3 LUT-матричный фильтр, `frame_skip` и `run_ahead` (0-2 кадра).
- **1:1 с STORM DS на Android и Windows x64:** убрана дублирующая кнопка смены вида из шапки (переключатель оставлен только над списком игр), фильтры и чипы переработаны 1:1 с STORM DS (`🏆 RA`, `MOD - RUS`, полные названия систем NEC и полные переведенные названия регионов), проведена дедупликация и группировка всех разделов настроек.

---

## English

Major engine, performance, and UI update **STORM GRAFX 1.1.0** - unifying all 11 NEC systems under **STORM CORE**, upgrading **STORM COMPILER**, and aligning the home screen, badges, filters, and settings 1:1 with **STORM DS**.

### Highlights of 1.1.0
- **Unified STORM CORE Engine:** All 11 NEC consoles and computers now run under a single unified `STORM CORE` engine with automatic internal routing and no legacy core switcher in Settings or Pause Menu.
- **Upgraded STORM COMPILER (x86-64 & ARM64):** Added native ARM64 V810 JIT codegen, 2-way 16,384-bucket `FastDispatch`, O(1) negative caching for non-jitted blocks (`1.0000` hit rate), 64-bit SMC page invalidation bitmap, SuperBlock peephole constant folding (`LoadConst32`), lower JIT thresholds (4/8), and 4-block chaining.
- **Deep Performance & Frame-Pacing Optimization:** Separate audio mutex, power-of-2 bitmask 65,536-frame DSP ring buffer, zero-copy/SWAR video fast path, fixed-point upscaling with flat-block early-out, plus wired `frame_skip` and `run_ahead` (0-2 frames).
- **1:1 STORM DS Home, Filters & Deduplicated Settings (Android & Windows x64):** Removed duplicate top-bar view toggle, aligned Row 1 & MOD chips (`🏆 RA`, `MOD - RUS`), ensured full NEC platform names and full localized region names everywhere, and regrouped Settings 1:1 with STORM DS.

---

## Deutsch

Großes Engine-, Performance- und UI-Update **STORM GRAFX 1.1.0** - Vereinheitlichung aller 11 NEC-Systeme unter **STORM CORE**, verbesserter **STORM COMPILER** sowie vollständige 1:1-Angleichung von Startseite, Filtern, Badges und Einstellungen an **STORM DS**.

### Neuerungen in 1.1.0
- **Einheitlicher STORM CORE:** Alle 11 NEC-Konsolen und -Computer laufen nun einheitlich unter `STORM CORE` ohne manuelle Kern-Auswahl in den Einstellungen oder im Pausenmenü.
- **Verbesserter STORM COMPILER (x86-64 & ARM64):** Nativer ARM64-JIT-Emitter, 2-Wege-`FastDispatch`-Cache (16.384 Slots), O(1)-Negativcache, 64-Bit-SMC-Bitmap, Peephole-Optimierung und Verketten von bis zu 4 SuperBlocks.
- **Tiefgreifende Kern-Optimierung:** Entkoppelter Audio-Mutex, 65.536-Frame-Ringpuffer mit Bitmasken, Zero-Copy-/SWAR-Videopfad, Festkomma-Upscaling sowie `frame_skip` und `run_ahead` (0-2 Frames).
- **1:1 STORM DS Design & bereinigte Einstellungen:** Doppelter Ansichtsumschalter oben entfernt, Filterzeilen (`🏆 RA`, `MOD - RUS`), vollständige NEC- und Regionsnamen sowie gruppierte Einstellungen wie bei STORM DS übernommen.

---

## Español

Gran actualización de arquitectura, rendimiento e interfaz **STORM GRAFX 1.1.0** - unificando los 11 sistemas NEC bajo **STORM CORE**, potenciando **STORM COMPILER** y alineando 1:1 la pantalla inicial, filtros, insignias y ajustes con **STORM DS**.

### Novedades en 1.1.0
- **Núcleo unificado STORM CORE:** Todas las 11 consolas y ordenadores NEC funcionan bajo el único motor `STORM CORE`, eliminando selectores redundantes en Ajustes y Menú de Pausa.
- **STORM COMPILER mejorado (x86-64 y ARM64):** Generación JIT nativa ARM64 para V810, caché `FastDispatch` de 16.384 cubetas, caché negativa O(1), mapa de bits SMC de 64 bits y encadenamiento de hasta 4 SuperBlocks.
- **Optimización profunda de vídeo y audio:** Mutex de audio independiente, búfer circular DSP por máscara de bits, ruta rápida de vídeo zero-copy/SWAR, reescalado en punto fijo y soporte activo de `frame_skip` y `run_ahead`.
- **Paridad 1:1 con STORM DS (Android y Windows x64):** Eliminado el botón duplicado de cambio de vista en la cabecera, filtros alineados (`🏆 RA`, `MOD - RUS`), nombres completos de plataformas NEC y regiones, y ajustes agrupados sin duplicados.

---

## Français

Mise à jour majeure **STORM GRAFX 1.1.0** - unifiant les 11 systèmes NEC sous **STORM CORE**, améliorant **STORM COMPILER** et alignant l'accueil, les filtres, les badges et les paramètres à 1:1 sur **STORM DS**.

### Nouveautés de 1.1.0
- **Moteur unifié STORM CORE :** Les 11 consoles et ordinateurs NEC fonctionnent désormais sous le moteur unique `STORM CORE` sans sélecteur manuel hérité.
- **STORM COMPILER amélioré (x86-64 & ARM64) :** Émission JIT native ARM64 V810, cache `FastDispatch` 2 voies (16 384 entrées), cache négatif O(1), bitmap SMC 64 bits, repliement de constantes et chaînage jusqu'à 4 SuperBlocks.
- **Optimisation approfondie :** Mutex audio isolé, tampon circulaire DSP en puissance de 2, chemin vidéo rapide zero-copy/SWAR, mise à l'échelle en virgule fixe, `frame_skip` et `run_ahead`.
- **Parité 1:1 avec STORM DS (Android & Windows x64) :** Suppression du bouton de vue en double en haut d'écran, filtres alignés (`🏆 RA`, `MOD - RUS`), noms complets NEC et régions localisées, et paramètres regroupés et dédupliqués.

---

## Italiano

Importante aggiornamento **STORM GRAFX 1.1.0** - tutti gli 11 sistemi NEC unificati sotto **STORM CORE**, **STORM COMPILER** potenziato e schermata iniziale, filtri, badge e impostazioni allineati 1:1 con **STORM DS**.

### Novità in 1.1.0
- **Motore unificato STORM CORE:** Tutte le 11 piattaforme NEC utilizzano ora il singolo motore `STORM CORE` con instradamento automatico e senza selettori obsoleti.
- **STORM COMPILER potenziato (x86-64 & ARM64):** Generatore JIT nativo ARM64, `FastDispatch` a 2 vie da 16.384 slot, cache negativa O(1), bitmap SMC a 64 bit e concatenamento fino a 4 SuperBlock.
- **Ottimizzazione profonda di core e frame pacing:** Mutex audio dedicato, ring buffer DSP mascherato a potenza di 2, percorso video veloce zero-copy/SWAR, `frame_skip` e `run_ahead` attivi.
- **Parità 1:1 con STORM DS (Android & Windows x64):** Rimosso il selettore vista duplicato in alto, filtri e chip allineati (`🏆 RA`, `MOD - RUS`), nomi completi NEC e regioni localizzate, impostazioni riorganizzate e deduplicate.

---

## Português

Grande atualização **STORM GRAFX 1.1.0** - unificando todos os 11 sistemas NEC no motor **STORM CORE**, aprimorando o **STORM COMPILER** e alinhando tela inicial, filtros, selos e configurações 1:1 ao **STORM DS**.

### Destaques da 1.1.0
- **Motor unificado STORM CORE:** Todos os 11 consoles e computadores NEC operam agora sob o núcleo unificado `STORM CORE`, sem seletores legados nas Configurações ou Pausa.
- **STORM COMPILER aprimorado (x86-64 e ARM64):** Codegen JIT nativo em ARM64, `FastDispatch` 2 vias (16.384 slots), cache negativo O(1), bitmap SMC de 64 bits e encadeamento de até 4 SuperBlocks.
- **Otimização profunda do núcleo:** Mutex de áudio dedicado, buffer circular DSP com máscara binária, caminho rápido zero-copy/SWAR de vídeo, além de `frame_skip` e `run_ahead`.
- **Paridade 1:1 com STORM DS (Android e Windows x64):** Removido o botão duplicado de modo de visualização no cabeçalho, filtros alinhados (`🏆 RA`, `MOD - RUS`), nomes completos de plataformas NEC e regiões, e configurações agrupadas sem duplicações.

---

## 日本語

大型アップデート **STORM GRAFX 1.1.0** - 全11機種のNECシステムを統合コア **STORM CORE** に一本化し、**STORM COMPILER** の高速化とホーム画面・フィルタ・設定の **STORM DS** 1:1 準拠を実現しました。

### 1.1.0 の主な新機能
- **統合エンジン STORM CORE:** 全11機種のNEC家庭用機・レトロPCを単一の `STORM CORE` へ統合し、設定やポーズ画面の旧コア切替を廃止しました。
- **強化版 STORM COMPILER (x86-64 & ARM64):** ARM64 ネイティブ V810 JIT、16,384スロット 2-way `FastDispatch`、O(1) ネガティブキャッシュ、64bit SMC ページビットマップ、4ブロック連続チェーンを実装しました。
- **コア深部最適化:** オーディオ専用ロックフリー経路、2のべき乗マスクの65,536フレームDSPリングバッファ、ゼロコピー/SWAR映像パス、`frame_skip` と `run_ahead` に対応しました。
- **STORM DS 1:1 UI (Android & Windows x64):** ヘッダーの重複した表示切替ボタンを削除し、フィルタ (`🏆 RA`、`MOD - RUS`)、NECフルネームと地域名の完全表示、設定のグループ化と重複排除を行いました。

---

## 简体中文

重大架构与性能更新 **STORM GRAFX 1.1.0** - 将全部 11 款 NEC 主机与电脑统一至 **STORM CORE** 单一核心，全面强化 **STORM COMPILER**，并使主界面、筛选栏与设置 1:1 对齐 **STORM DS**。

### 1.1.0 主要更新
- **统一核心 STORM CORE：** 全部 11 款 NEC 平台统一由 `STORM CORE` 自动路由运行，移除设置与暂停菜单中的旧核心切换项。
- **升级版 STORM COMPILER (x86-64 & ARM64)：** 新增原生 ARM64 V810 JIT 编译、16,384 槽位 2 路 `FastDispatch`、O(1) 负向缓存、64 位 SMC 页位图、常量折叠与最多 4 个超块直连。
- **深度性能与帧步调优化：** 分离音频互斥锁、65,536 帧位掩码环形缓冲、零拷贝/SWAR 视频快路径、定点缩放，以及实装 `frame_skip` 与 `run_ahead`。
- **1:1 对齐 STORM DS (Android 与 Windows x64)：** 移除顶部栏重复的视图切换按钮，对齐筛选标签 (`🏆 RA`、`MOD - RUS`)，全程显示完整 NEC 平台与区域名称，并对设置进行去重与分组重构。

---

## 한국어

주요 엔진 및 UI 업데이트 **STORM GRAFX 1.1.0** - 11종 NEC 시스템 전체를 단일 통합 코어 **STORM CORE** 로 통합하고 **STORM COMPILER** 를 고도화했으며, 홈 화면, 필터, 설정을 **STORM DS** 와 1:1로 일치시켰습니다.

### 1.1.0 주요 변경 사항
- **통합 엔진 STORM CORE:** 모든 NEC 콘솔과 컴퓨터 11종을 단일 `STORM CORE` 엔진으로 통합하고 레거시 코어 선택기를 제거했습니다.
- **고도화된 STORM COMPILER (x86-64 & ARM64):** ARM64 네이티브 V810 JIT, 16,384슬롯 2-way `FastDispatch`, O(1) 네거티브 캐시, 64비트 SMC 비트맵 및 최대 4개 슈퍼블록 체이닝을 적용했습니다.
- **코어 성능 심층 최적화:** 분리된 오디오 뮤텍스, 비트마스크 65,536프레임 DSP 링 버퍼, 제로카피/SWAR 비디오 패스트 패스, `frame_skip` 및 `run_ahead` 를 구현했습니다.
- **STORM DS 1:1 UI 정렬 (Android & Windows x64):** 상단 헤더의 중복 보기 전환 버튼을 제거하고 필터 (`🏆 RA`, `MOD - RUS`), 전체 NEC 기종/지역명 표기 및 설정 중복 제거와 그룹화를 완료했습니다.

---

## हिन्दी

प्रमुख इंजन, प्रदर्शन और UI अपडेट **STORM GRAFX 1.1.0** - सभी 11 NEC सिस्टम को एकीकृत **STORM CORE** में जोड़ा गया, **STORM COMPILER** को अपग्रेड किया गया, और होम स्क्रीन, फ़िल्टर तथा सेटिंग्स को **STORM DS** के साथ 1:1 संरेखित किया गया।

### 1.1.0 की मुख्य विशेषताएँ
- **एकीकृत STORM CORE इंजन:** सभी 11 NEC कंसोल और कंप्यूटर अब ऑटोमैटिक रूटिंग के साथ एक ही `STORM CORE` पर चलते हैं और पुराने कोर स्विचर को हटा दिया गया है।
- **अपग्रेडेड STORM COMPILER (x86-64 और ARM64):** नेटिव ARM64 V810 JIT, 16,384-स्लॉट 2-वे `FastDispatch`, O(1) नेगेटिव कैश, 64-बिट SMC बिटमैप और 4-ब्लॉक सुपरब्लॉक चेनिंग जोड़ी गई।
- **गहन प्रदर्शन अनुकूलन:** अलग ऑडियो म्युटेक्स, 65,536-फ्रेम बिटमास्क DSP रिंग बफर, जीरो-कॉपी/SWAR वीडियो फ़ास्ट पाथ, तथा सक्रिय `frame_skip` और `run_ahead` समर्थन।
- **STORM DS 1:1 UI (Android और Windows x64):** शीर्ष हेडर से डुप्लिकेट व्यू बटन हटाया गया, फ़िल्टर (`🏆 RA`, `MOD - RUS`), पूर्ण NEC प्लेटफ़ॉर्म और क्षेत्र नाम तथा समूहबद्ध सेटिंग्स लागू की गईं।
