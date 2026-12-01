# STORM GRAFX 1.0.0

---

## Русский

Первый флагманский релиз **STORM GRAFX** - универсального кроссплатформенного эмулятора консолей и компьютеров **NEC** для **Android** и **Windows x64**.

### Ключевые возможности 1.0.0
- **Единая эмуляция 11 систем NEC через 6 нативных движков:** `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801` и `NEC PC-9821` на базе **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88** и **Neko Project II kai**.
- **STORM Compiler (суперблочный JIT):** высокопроизводительный движок компиляции блоков и быстрой диспетчеризации (`FastDispatch`), включая нативный x86-64 V810 JIT для NEC PC-FX, пропуск простоев (`IdleSkip`) и защиту самомодифицирующегося кода (`SMC`).
- **24 процедурных 3D-скина NEC и адаптивные оверлеи:** аутентичные корпуса всех 11 систем (включая `Trinitron CRT` и `STORM Aurora`), поддержка 2-кнопочного и 6-кнопочного геймпада (`Avenue Pad 6` / `FX-PAD`), турбо-переключателей и независимых раскладок/шейдеров для каждой платформы.
- **Интерактивная клавиатура, мышь и смена дисков NEC:** экранная и физическая клавиатура NEC для PC-6001 / PC-6601 / PC-8001 / PC-8801 / PC-9801 / PC-9821, проброс мыши и горячая смена CD/дискет/кассет (`.chd`, `.cue`, `.d88`, `.fdi`, `.hdm`, `.hdi`, `.p6`, `.zip`, `.7z`).
- **Менеджер BIOS и предзапусковые проверки:** автоматический поиск и проверка контрольных сумм MD5 перед запуском, чёткое разделение на платформы без BIOS (HuCard), платформы со встроенным совместимым/HLE BIOS (`PC-6001`, `PC-6601`, `PC-9801`, `PC-9821`) и платформы, требующие реальный BIOS (`TurboGrafx-CD`, `PC-FX`, `PC-8001`, `PC-8801`).
- **Хаб драйверов Vulkan и ARM Mali PanVK (Android):** 15 репозиториев драйверов (включая **STORM DRIVER**, **Turnip**, фильтры Adreno 7xx/8xx и **malisx2 ARM Mali PanVK**), импорт ZIP и очистка кэша шейдеров.
- **Двойное зеркало обновлений и каталог STORM GAMES WORLD:** автообновление через `STORM GAMES WORLD` и `GitHub`, а также 11-платформенный каталог **STORM GAMES WORLD** с обложками, русскими переводами `STORM TEAM` и точной заменой версий.

---

## English

First flagship release of **STORM GRAFX** - a unified cross-platform **NEC** console and home/business computer emulator for **Android** and **Windows x64**.

### Highlights of 1.0.0
- **Unified 11-System NEC Emulation via 6 Native Engines:** `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801`, and `NEC PC-9821` powered by **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88**, and **Neko Project II kai**.
- **STORM Compiler Superblock JIT:** FastDispatch block compiler with native x86-64 V810 JIT acceleration for NEC PC-FX, idle-loop skipping (`IdleSkip`), and self-modifying code (`SMC`) invalidation.
- **24 NEC 3D Hardware Skins & Virtual/Physical Overlays:** Authentic 3D chassis across all 11 systems (plus `Trinitron CRT` and `STORM Aurora`), 2-button and 6-button (`Avenue Pad 6` / `FX-PAD`) virtual and physical overlays, turbo switches, and independent per-system profiles and shaders.
- **Interactive NEC Keyboard, Mouse & Media Swap:** On-screen and physical NEC keyboard pass-through for PC-6001 / PC-6601 / PC-8001 / PC-8801 / PC-9801 / PC-9821, NEC mouse forwarding, and live CD/floppy/tape swapping (`.chd`, `.cue`, `.d88`, `.fdi`, `.hdm`, `.hdi`, `.p6`, `.zip`, `.7z`).
- **BIOS Manager & Pre-Launch Checks:** Automated MD5 verification before launch, clearly distinguishing HuCard no-BIOS systems, built-in compatible/HLE BIOS systems (`PC-6001`, `PC-6601`, `PC-9801`, `PC-9821`), and systems requiring real BIOS dumps (`TurboGrafx-CD`, `PC-FX`, `PC-8001`, `PC-8801`).
- **ARM Mali PanVK & Vulkan Driver Hub (Android):** 15 curated driver repositories (including **STORM DRIVER**, **Turnip**, Adreno 7xx/8xx filters, and **malisx2 ARM Mali PanVK**), ZIP import, and shader cache clearing.
- **Dual-Mirror Updater & STORM GAMES WORLD 11-Platform Catalog:** Dual-mirror self-update (`STORM GAMES WORLD` / `GitHub`), RetroAchievements (`rcheevos` Hardcore), and the 11-platform **STORM GAMES WORLD** catalog with regional artwork and `STORM TEAM` translations.

---

## Deutsch

Erstes Flaggschiff-Release von **STORM GRAFX** - dem einheitlichen plattformübergreifenden **NEC**-Konsolen- und Computeremulator für **Android** und **Windows x64**.

### Highlights in 1.0.0
- **Einheitliche 11-System-NEC-Emulation über 6 native Engines:** `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801` und `NEC PC-9821` auf Basis von **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88** und **Neko Project II kai**.
- **STORM Compiler Superblock-JIT:** FastDispatch-Blockcompiler mit nativem x86-64 V810-JIT für NEC PC-FX, `IdleSkip` und SMC-Schutz.
- **24 NEC-3D-Gehäuse & virtuelle/physische Overlays:** Authentische 3D-Skins für alle 11 Systeme, 2- und 6-Tasten-Overlays (`Avenue Pad 6` / `FX-PAD`), Turbo-Schalter und eigene Profile/Shader pro System.
- **Interaktive NEC-Tastatur, Maus & Medienwechsel:** Bildschirmtastatur und physischer Tastatur-Pass-Through, Maus-Weiterleitung sowie CD-/Disketten-/Kassettenwechsel im laufenden Betrieb.
- **BIOS-Manager & Startprüfungen:** MD5-Vorabprüfung mit klarer Trennung zwischen BIOS-freien HuCard-Systemen, integriertem kompatiblem/HLE-BIOS und Systemen mit Pflicht-BIOS.
- **ARM Mali PanVK & Vulkan-Treiber-Hub (Android):** 15 Treiber-Repositories inklusive **STORM DRIVER**, **Turnip** und **malisx2 ARM Mali PanVK** sowie ZIP-Import und Shader-Cache-Bereinigung.
- **Dual-Mirror-Updater & STORM GAMES WORLD 11-Plattform-Katalog:** Automatische Updates über `STORM GAMES WORLD` / `GitHub` sowie der komplette 11-Plattform-Katalog.

---

## Español

Primer lanzamiento insignia de **STORM GRAFX**, el emulador multiplataforma unificado de consolas y ordenadores **NEC** para **Android** y **Windows x64**.

### Novedades principales de 1.0.0
- **Emulación unificada de 11 sistemas NEC con 6 motores nativos:** `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801` y `NEC PC-9821` mediante **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88** y **Neko Project II kai**.
- **Compilador STORM Compiler (Superblock JIT):** Despacho rápido (`FastDispatch`), JIT nativo x86-64 V810 para NEC PC-FX, `IdleSkip` y protección contra código automodificable.
- **24 skins 3D de hardware NEC y superposiciones:** Carcasas 3D auténticas para los 11 sistemas, mandos de 2 y 6 botones (`Avenue Pad 6` / `FX-PAD`), interruptores turbo y perfiles/shaders independientes por sistema.
- **Teclado NEC interactivo, ratón e intercambio de discos:** Teclado virtual y físico directo, compatibilidad con ratón NEC y cambio en caliente de CD, disquetes y cintas.
- **Gestor de BIOS y comprobaciones previas al inicio:** Verificación MD5 previa al arranque diferenciando sistemas sin BIOS, sistemas con BIOS compatible/HLE integrado y sistemas con BIOS obligatorio.
- **Hub de controladores Vulkan y ARM Mali PanVK (Android):** 15 repositorios incluyendo **STORM DRIVER**, **Turnip** y **malisx2 ARM Mali PanVK**, importación ZIP y limpieza de caché de shaders.
- **Actualizador Dual-Mirror y catálogo STORM GAMES WORLD de 11 plataformas:** Actualizaciones automáticas mediante `STORM GAMES WORLD` y `GitHub`, además del catálogo unificado para las 11 plataformas NEC.

---

## Français

Première version majeure de **STORM GRAFX**, l'émulateur multiplateforme unifié de consoles et micro-ordinateurs **NEC** pour **Android** et **Windows x64**.

### Points forts de la version 1.0.0
- **Émulation unifiée de 11 systèmes NEC via 6 moteurs natifs :** `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801` et `NEC PC-9821` avec **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88** et **Neko Project II kai**.
- **Compilateur JIT superbloc STORM Compiler :** Dispatch rapide (`FastDispatch`), JIT natif x86-64 V810 pour NEC PC-FX, `IdleSkip` et invalidation SMC.
- **24 habillages 3D NEC et overlays virtuels/physiques :** Coques 3D authentiques, contrôleurs 2 et 6 boutons (`Avenue Pad 6` / `FX-PAD`), interrupteurs turbo et profils/shaders indépendants par système.
- **Clavier NEC interactif, souris et changement de média :** Clavier virtuel et physique direct, prise en charge de la souris NEC et changement à chaud de CD, disquettes et cassettes.
- **Gestionnaire de BIOS et vérifications pré-lancement :** Contrôle MD5 avant démarrage distinguant les systèmes HuCard sans BIOS, les systèmes avec BIOS compatible/HLE intégré et les BIOS obligatoires.
- **Hub de pilotes Vulkan et ARM Mali PanVK (Android) :** 15 dépôts incluant **STORM DRIVER**, **Turnip** et **malisx2 ARM Mali PanVK**, import ZIP et purge du cache de shaders.
- **Mise à jour Dual-Mirror et catalogue STORM GAMES WORLD 11 plateformes :** Mises à jour via `STORM GAMES WORLD` / `GitHub` et catalogue unifié pour les 11 systèmes NEC.

---

## Italiano

Prima versione ammiraglia di **STORM GRAFX**, l'emulatore multipiattaforma unificato di console e computer **NEC** per **Android** e **Windows x64**.

### Novità principali della 1.0.0
- **Emulazione unificata di 11 sistemi NEC con 6 motori nativi:** `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801` e `NEC PC-9821` tramite **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88** e **Neko Project II kai**.
- **Compilatore JIT superblock STORM Compiler:** `FastDispatch`, JIT nativo x86-64 V810 per NEC PC-FX, `IdleSkip` e gestione SMC.
- **24 skin 3D NEC e overlay virtuali/fisici:** Scocche 3D autentiche per tutti gli 11 sistemi, layout a 2 e 6 pulsanti (`Avenue Pad 6` / `FX-PAD`), selettori turbo e profili/shader separati per piattaforma.
- **Tastiera NEC interattiva, mouse e cambio dischi:** Tastiera su schermo e pass-through fisico, supporto mouse NEC e cambio rapido di CD, floppy e cassette.
- **Gestore BIOS e controlli pre-avvio:** Verifica MD5 automatica prima dell'avvio con distinzione tra sistemi senza BIOS, BIOS compatibile/HLE integrato e BIOS reale obbligatorio.
- **Hub driver Vulkan e ARM Mali PanVK (Android):** 15 repository tra cui **STORM DRIVER**, **Turnip** e **malisx2 ARM Mali PanVK**, importazione ZIP e pulizia della cache shader.
- **Updater Dual-Mirror e catalogo STORM GAMES WORLD a 11 piattaforme:** Aggiornamenti tramite `STORM GAMES WORLD` / `GitHub` e catalogo completo per tutti gli 11 sistemi NEC.

---

## Português

Primeiro lançamento principal do **STORM GRAFX**, o emulador multiplataforma unificado de consoles e computadores **NEC** para **Android** e **Windows x64**.

### Destaques da versão 1.0.0
- **Emulação unificada de 11 sistemas NEC com 6 motores nativos:** `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801` e `NEC PC-9821` via **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88** e **Neko Project II kai**.
- **STORM Compiler Superblock JIT:** `FastDispatch`, JIT nativo x86-64 V810 para NEC PC-FX, `IdleSkip` e proteção contra código automodificável.
- **24 skins 3D da NEC e overlays virtuais/físicos:** Carcaças 3D autênticas, controles de 2 e 6 botões (`Avenue Pad 6` / `FX-PAD`), chaves turbo e perfis/shaders independentes por sistema.
- **Teclado NEC interativo, mouse e troca de mídia:** Teclado virtual e físico direto, suporte a mouse NEC e troca dinâmica de CDs, disquetes e fitas.
- **Gerenciador de BIOS e verificações pré-lançamento:** Validação MD5 antes da execução diferenciando sistemas HuCard sem BIOS, BIOS compatível/HLE integrado e BIOS real obrigatório.
- **Hub de drivers Vulkan e ARM Mali PanVK (Android):** 15 repositórios incluindo **STORM DRIVER**, **Turnip** e **malisx2 ARM Mali PanVK**, importação ZIP e limpeza de cache de shaders.
- **Atualizador Dual-Mirror e catálogo STORM GAMES WORLD de 11 plataformas:** Atualizações via `STORM GAMES WORLD` / `GitHub` e catálogo completo das 11 plataformas NEC.

---

## 日本語

**STORM GRAFX** 初のフラッグシップリリースです。**Android** および **Windows x64** 向けの統合クロスプラットフォーム **NEC** ゲーム機・パソコンエミュレーターです。

### 1.0.0 の主な機能
- **6つのネイティブエンジンによる11機種のNEC統合エミュレーション:** `NEC TurboGrafx-16`、`NEC TurboGrafx-CD`、`NEC SuperGrafx`、`NEC TurboExpress`、`NEC PC-FX`、`NEC PC-6001`、`NEC PC-6601`、`NEC PC-8001`、`NEC PC-8801`、`NEC PC-9801`、`NEC PC-9821` を **Geargrafx**、**Beetle PCE**、**Beetle PC-FX**、**PC6001VX**、**QUASI88**、**Neko Project II kai** でサポート。
- **STORM Compiler スーパーブロックJIT:** `FastDispatch`、NEC PC-FX向けネイティブ x86-64 V810 JIT、`IdleSkip`、自己書き換えコード (`SMC`) 保護を搭載。
- **24種類のNEC 3Dスキンと仮想・物理オーバーレイ:** 全11機種のリアルな3D筐体、2ボタン/6ボタン (`Avenue Pad 6` / `FX-PAD`)、連射スイッチ、機種別の独立プロファイルとシェーダーに対応。
- **インタラクティブNECキーボード・マウス・メディア交換:** 画面上および物理キーボードのパススルー、NECマウス転送、CD・フロッピー・テープのリアルタイム交換に対応。
- **BIOSマネージャーと起動前チェック:** 起動前のMD5検証により、BIOS不要のHuCard機、内蔵互換/HLE BIOS対応機、実機BIOS必須機を明確に判別。
- **ARM Mali PanVK & Vulkan ドライバーハブ (Android):** **STORM DRIVER**、**Turnip**、**malisx2 ARM Mali PanVK** を含む15リポジトリ、ZIPインポート、シェーダーキャッシュ削除に対応。
- **デュアルミラーアップデーターと STORM GAMES WORLD 11プラットフォームカタログ:** `STORM GAMES WORLD` / `GitHub` 自動更新と全11機種の統合カタログに対応。

---

## 简体中文

**STORM GRAFX** 首个旗舰版本发布，面向 **Android** 与 **Windows x64** 的统一跨平台 **NEC** 游戏机与电脑模拟器。

### 1.0.0 核心特性
- **6大原生内核统一模拟 11 款 NEC 设备：** 完整支持 `NEC TurboGrafx-16`、`NEC TurboGrafx-CD`、`NEC SuperGrafx`、`NEC TurboExpress`、`NEC PC-FX`、`NEC PC-6001`、`NEC PC-6601`、`NEC PC-8001`、`NEC PC-8801`、`NEC PC-9801` 与 `NEC PC-9821`，集成 **Geargrafx**、**Beetle PCE**、**Beetle PC-FX**、**PC6001VX**、**QUASI88** 与 **Neko Project II kai**。
- **STORM Compiler 超块 JIT：** 快速分发 (`FastDispatch`)、NEC PC-FX 原生 x86-64 V810 JIT、空循环跳过 (`IdleSkip`) 与自修改代码 (`SMC`) 失效保护。
- **24 款 NEC 3D 机身皮肤与虚拟/物理按键覆盖层：** 覆盖全部 11 个系统，支持 2 键与 6 键手柄 (`Avenue Pad 6` / `FX-PAD`)、连发开关以及按机型独立的布局与着色器配置。
- **交互式 NEC 键盘、鼠标与换盘支持：** 支持虚拟键盘与实体键盘直通、NEC 鼠标转发以及运行中切换光盘、软盘与磁带镜像。
- **BIOS 管理器与启动前检查：** 启动前自动校验 MD5，清晰区分免 BIOS 机型、内置兼容/HLE BIOS 机型与强制需要实机 BIOS 的机型。
- **ARM Mali PanVK 与 Vulkan 驱动中心 (Android)：** 集成 **STORM DRIVER**、**Turnip** 与 **malisx2 ARM Mali PanVK** 等 15 个驱动仓库，支持 ZIP 导入与着色器缓存清理。
- **双镜像更新器与 STORM GAMES WORLD 11 平台目录：** 支持 `STORM GAMES WORLD` / `GitHub` 双镜像更新与全 11 个 NEC 平台游戏目录。

---

## 한국어

**STORM GRAFX** 의 첫 번째 플래그십 릴리스입니다. **Android** 및 **Windows x64** 용 통합 크로스 플랫폼 **NEC** 콘솔 및 컴퓨터 에뮬레이터입니다.

### 1.0.0 주요 기능
- **6개 네이티브 엔진을 통한 11종 NEC 시스템 통합 에뮬레이션:** **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88**, **Neko Project II kai** 기반으로 `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801`, `NEC PC-9821` 지원.
- **STORM Compiler 슈퍼블록 JIT:** `FastDispatch`, NEC PC-FX용 네이티브 x86-64 V810 JIT, `IdleSkip`, 자가 수정 코드(`SMC`) 보호 제공.
- **24종 NEC 3D 스킨 및 가상/물리 오버레이:** 모든 11개 시스템용 3D 하우징, 2버튼 및 6버튼(`Avenue Pad 6` / `FX-PAD`) 레이아웃, 터보 스위치, 기종별 독립 셰이더 및 프로필 지원.
- **대화형 NEC 키보드, 마우스 및 디스크 교체:** 온스크린 및 물리 키보드 패스스루, NEC 마우스 전달, CD/플로피/테이프 실시간 교체 지원.
- **BIOS 관리자 및 실행 전 검사:** 실행 전 MD5 검증을 통해 BIOS 불필요 기종, 내장 호환/HLE BIOS 기종, 필수 실기 BIOS 기종을 명확히 구분.
- **ARM Mali PanVK 및 Vulkan 드라이버 허브 (Android):** **STORM DRIVER**, **Turnip**, **malisx2 ARM Mali PanVK** 등 15개 저장소, ZIP 가져오기 및 셰이더 캐시 초기화 지원.
- **듀얼 미러 업데이터 및 STORM GAMES WORLD 11개 플랫폼 카탈로그:** `STORM GAMES WORLD` / `GitHub` 자동 업데이트 및 11개 NEC 플랫폼 통합 카탈로그 제공.

---

## हिन्दी

**STORM GRAFX** का पहला फ्लैगशिप रिलीज़ - **Android** और **Windows x64** के लिए एकीकृत क्रॉस-प्लेटफ़ॉर्म **NEC** कंसोल और कंप्यूटर एमुलेटर।

### 1.0.0 की मुख्य विशेषताएँ
- **6 नेटिव इंजन के साथ 11 NEC सिस्टम का एकीकृत एमुलेशन:** **Geargrafx**, **Beetle PCE**, **Beetle PC-FX**, **PC6001VX**, **QUASI88**, और **Neko Project II kai** पर आधारित `NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`, `NEC PC-6601`, `NEC PC-8001`, `NEC PC-8801`, `NEC PC-9801`, और `NEC PC-9821` का पूरा समर्थन।
- **STORM Compiler सुपरब्लॉक JIT:** `FastDispatch`, NEC PC-FX के लिए नेटिव x86-64 V810 JIT, `IdleSkip`, और SMC अमान्यता सुरक्षा।
- **24 NEC 3D स्किन और वर्चुअल/फिजिकल ओवरले:** सभी 11 सिस्टम के लिए 3D चेसिस, 2-बटन और 6-बटन (`Avenue Pad 6` / `FX-PAD`) लेआउट, टर्बो स्विच, और प्रत्येक सिस्टम के लिए अलग शेडर व प्रोफ़ाइल।
- **इंटरैक्टिव NEC कीबोर्ड, माउस और मीडिया स्वैप:** ऑन-स्क्रीन और फिजिकल कीबोर्ड पास-थ्रू, NEC माउस सपोर्ट, और चलते समय CD/फ़्लॉपी/टेप बदलने की सुविधा।
- **BIOS मैनेजर और प्री-लॉन्च जाँच:** लॉन्च से पहले MD5 सत्यापन, जो बिना BIOS वाले HuCard सिस्टम, बिल्ट-इन संगत/HLE BIOS सिस्टम और अनिवार्य BIOS सिस्टम को स्पष्ट रूप से अलग करता है।
- **ARM Mali PanVK और Vulkan ड्राइवर हब (Android):** **STORM DRIVER**, **Turnip**, और **malisx2 ARM Mali PanVK** सहित 15 रिपॉजिटरी, ZIP इम्पोर्ट और शेडर कैश साफ़ करने की सुविधा।
- **डुअल-मिरर अपडेटर और STORM GAMES WORLD 11-प्लेटफ़ॉर्म कैटलॉग:** `STORM GAMES WORLD` / `GitHub` ऑटो-अपडेट और सभी 11 NEC प्लेटफ़ॉर्म के लिए एकीकृत कैटलॉग।
