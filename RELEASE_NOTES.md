# STORM GRAFX 1.10.21

## Русский

- **Единая каноническая круглая панель горячих кнопок (Android и Windows)**: во всех 18 эмуляторах (включая полную переработку портретной панели `STORM 3DS`, исправление удержания Rewind/FF в `STORM DS`, выравнивание `STORM SATURN`/`WINDOS`/`WII U`/`N64`/`NES`) внедрена единая темная 48dp-панель с 8 круглыми кнопками, цветными иконками `var(--ico-*)`, живым бейджем скорости, рабочей кнопкой «Прохождение» и без наложений.
- **Полный спектр скоростей `0.5X, 1X, 2X, 3X, 4X, 5X, 6X, MAX` и плавная перемотка без глитчей**: точное замедление `0.5X` и честный разгон до `MAX` без потолка `8X`, WSOLA-аудио без заикания на `0.5X` и без отключения звука выше `4X`, применение расширения Oboe-буфера при xrun, WASAPI `GetMixFormat` на Windows, сжатые XOR/Zlib-буферы перемотки и устранение всех гонок Vulkan/потоков.
- **Точная геометрия экранов, 3D-скинов и безелей всех платформ**: у Nintendo Virtual Boy (`STORM 3DS`, Android и Windows) полностью удален ложный второй экран (один экран `384:224`, 5 новых одноэкранных portrait WebP скинов и удобная раскладка контролов); исправлены одноэкранный режим DS/Pokewalker, Wii U TV+GamePad (`16:9`), Wii `16:9`, Dreamcast VMU `3:2`, удалены следы GBCA/Pokemon Mini из ATARI/JAGUAR/NEOGEO/3DO с нативными разрешениями.
- **STORM HYPER VELVET 2.0.0, единая навигация и 100% рабочие настройки**: круглая кнопка «Назад» внизу по центру во всех экранах и диалогах Android (с фокусом TV), скрытые системные панели во всех диалогах и Activity, полная привязка автосохранений и 20+ настроек, `LaunchAppDeElevated` + elevated `WM_DROPFILES` Drag-and-Drop (Закон 71), 1-в-1 чекбоксы/списки/скроллбары/таблицы (Закон 72), ресайз-сайдбар (Закон 75) и Win11 Snap.

- **Особенности платформы STORM GRAFX (`1.10.21`)**: подключена настройка угла FPS-счетчика (`fpsCounterPosition`), переработаны `16:10` вырезы PC-8001/PC-8801/PC-9801/PC-9821 в 3D-скинах и безелях, очищена альфа `atomic_smoke_3d.webp`, добавлен адаптивный `drc_span`, фоновый teardown рендера и полный перевод 11 Android-локалей.

## English

- **Unified Canonical Circular Hotkey Dock (Android & Windows)**: standardized the sleek dark 48dp 8-button circular hotkey bar across all 18 emulators (replacing the boxy portrait grid in `STORM 3DS`, fixing immediate hold-to-Rewind/FF in `STORM DS`, aligning `SATURN`/`WINDOS`/`WII U`/`N64`/`NES`), with multi-color `var(--ico-*)` icons, live speed badge, wired Walkthrough button, and zero HUD overlap.
- **Full Speed Spectrum (`0.5X, 1X, 2X, 3X, 4X, 5X, 6X, MAX`), Smooth Rewind & Glitch-Free Audio**: true `0.5X` slow-motion and unthrottled `MAX`, WSOLA audio stretching without `0.5X` stutter or `>4X` hard mute, active Oboe xrun buffer expansion, WASAPI `GetMixFormat` negotiation, compressed XOR/Zlib rewind rings, and zero lifecycle/Vulkan hangs.
- **Accurate Multi-Platform 3D-Skins, Bezels & Screen Counts**: fixed Nintendo Virtual Boy (`STORM 3DS`, Android & Windows) to authentic single-screen `384:224` with 5 regenerated single-cutout portrait WebP skins and balanced controls; fixed DS single-screen/Pokewalker `3:2`, Wii U TV+GamePad `16:9`, Wii `16:9`, Dreamcast VMU `3:2`, and replaced leaked GBCA skins/resolutions in ATARI/JAGUAR/NEOGEO/3DO with native hardware profiles.
- **STORM HYPER VELVET 2.0.0, Unified Navigation & 100% Wired Settings**: bottom-center circular Back button across all Android screens/dialogs, immersive hidden system bars across all dialogs/Activities, 20+ wired settings & auto-saves, `LaunchAppDeElevated` + elevated `WM_DROPFILES` DnD (Law 71), 1-to-1 controls/scrollbars/tables (Law 72), resizable sidebar (Law 75), and Win11 Snap.

- **STORM GRAFX (`1.10.21`) Platform Highlights**: wired `fpsCounterPosition` badge corner selection, regenerated true `16:10` cutouts for PC-8001/8801/9801/9821 3D-skins and bezels, cleaned `atomic_smoke_3d.webp` alpha masks, added adaptive audio `drc_span`, off-UI-thread teardown, and full 11-locale Android translation.

## Español

- **Barra de accesos circulares unificada (Android y Windows)**: barra canónica de 8 botones circulares en los 18 emuladores (rediseño en `STORM 3DS`, Rewind/FF inmediato en `STORM DS`, botón Guía funcional).
- **Velocidades completas `0.5X..6X, MAX`, rebobinado y audio sin fallos**: WSOLA sin cortes en `0.5X` ni silencio por encima de `4X`, recuperación Oboe xrun, WASAPI `GetMixFormat` y sin bloqueos.
- **Skins 3D y biseles por plataforma**: pantalla única `384:224` real en Virtual Boy (`STORM 3DS`), DS/Wii U/GCW/DREAM y resoluciones nativas en ATARI/JAGUAR/NEOGEO/3DO.
- **STORM HYPER VELVET 2.0.0 y navegación unificada**: botón circular Atrás abajo al centro, barras del sistema ocultas, ajustes 100% funcionales, `LaunchAppDeElevated` + DnD (Ley 71) y barra lateral redimensionable (Ley 75).

## Français

- **Barre de raccourcis circulaires unifiée (Android et Windows)** : barre canonique à 8 boutons ronds sur les 18 émulateurs (refonte `STORM 3DS`, maintien Rewind/FF immédiat `STORM DS`, bouton Soluce actif).
- **Vitesses `0.5X..6X, MAX`, rembobinage et audio fluide** : WSOLA sans saccades en `0.5X` ni coupure au-delà de `4X`, extension tampon Oboe xrun, WASAPI `GetMixFormat` et zéro blocage.
- **Skins 3D et bordures multi-plateformes** : écran unique `384:224` sur Virtual Boy (`STORM 3DS`), modes DS/Wii U/Wii/VMU et résolutions natives sur ATARI/JAGUAR/NEOGEO/3DO.
- **STORM HYPER VELVET 2.0.0 et réglages complets** : bouton Retour rond centré en bas, barres système masquées, `LaunchAppDeElevated` + glisser-déposer (Loi 71), contrôles 1-à-1 (Loi 72) et barre latérale redimensionnable (Loi 75).

## Deutsch

- **Einheitliche runde Schnellzugriffsleiste (Android und Windows)**: kanonische 8-Button-Leiste in allen 18 Emulatoren (Neugestaltung in `STORM 3DS`, sofortiges Halten für Rewind/FF in `STORM DS`, funktionierender Guide-Button).
- **Geschwindigkeiten `0.5X..6X, MAX`, Rückspulen und fehlerfreies Audio**: WSOLA ohne Stottern bei `0.5X` und ohne Stummschaltung über `4X`, Oboe-xrun-Puffer, WASAPI `GetMixFormat`, keine Hänger.
- **Plattformgenaue 3D-Skins und Bezels**: echter Einzelbildschirm `384:224` für Virtual Boy (`STORM 3DS`), korrekte Seitenverhältnisse für DS/Wii U/Wii/VMU/ATARI/JAGUAR/NEOGEO/3DO.
- **STORM HYPER VELVET 2.0.0 & 100% verdrahtete Einstellungen**: runder Zurück-Button unten mittig, versteckte Systemleisten, `LaunchAppDeElevated` + DnD (Gesetz 71), 1:1-Steuerelemente (Gesetz 72) und skalierbare Sidebar (Gesetz 75).

## Italiano

- **Barra rapida circolare unificata (Android e Windows)**: barra canonica a 8 pulsanti circolari in tutti i 18 emulatori (rinnovata in `STORM 3DS`, Rewind/FF immediato in `STORM DS`, pulsante Guida collegato).
- **Velocità `0.5X..6X, MAX`, rewind fluido e audio senza glitch**: WSOLA pulito a `0.5X` e oltre `4X`, espansione buffer Oboe xrun, WASAPI `GetMixFormat` e zero blocchi.
- **Skin 3D e bezel accurati per piattaforma**: schermo singolo `384:224` reale per Virtual Boy (`STORM 3DS`), DS/Wii U/Wii/VMU e profili nativi per ATARI/JAGUAR/NEOGEO/3DO.
- **STORM HYPER VELVET 2.0.0 e impostazioni complete**: pulsante Indietro rotondo in basso al centro, barre di sistema nascoste, `LaunchAppDeElevated` + DnD (Legge 71), controlli 1:1 (Legge 72) e barra laterale ridimensionabile (Legge 75).

## Português (Brasil)

- **Barra de atalhos circular unificada (Android e Windows)**: barra canônica de 8 botões circulares nos 18 emuladores (redesenho no `STORM 3DS`, Rewind/FF imediato no `STORM DS`, botão Guia funcional).
- **Velocidades `0.5X..6X, MAX`, retrocesso e áudio sem falhas**: WSOLA suave em `0.5X` e acima de `4X`, expansão de buffer Oboe xrun, WASAPI `GetMixFormat` e zero travamentos.
- **Skins 3D e molduras fiéis por plataforma**: tela única `384:224` autêntica no Virtual Boy (`STORM 3DS`), proporções corretas em DS/Wii U/Wii/VMU e perfis nativos em ATARI/JAGUAR/NEOGEO/3DO.
- **STORM HYPER VELVET 2.0.0 e ajustes 100% funcionais**: botão Voltar circular centralizado embaixo, barras do sistema ocultas, `LaunchAppDeElevated` + DnD (Lei 71), controles 1:1 (Lei 72) e barra lateral redimensionável (Lei 75).

## Bahasa Indonesia

- **Bilah Tombol Cepat Melingkar Terpadu (Android & Windows)**: bilah 8 tombol melingkar kanonis di semua 18 emulator (perombakan `STORM 3DS`, tahan Rewind/FF langsung di `STORM DS`, tombol Panduan aktif).
- **Kecepatan Lengkap `0.5X..6X, MAX`, Rewind & Audio Mulus**: WSOLA tanpa patah di `0.5X` dan tidak bisu di atas `4X`, ekspansi buffer Oboe xrun, WASAPI `GetMixFormat`, bebas macet.
- **Skin 3D & Bezel Akurat Multi-Platform**: layar tunggal `384:224` asli pada Virtual Boy (`STORM 3DS`), rasio tepat DS/Wii U/Wii/VMU, serta profil asli ATARI/JAGUAR/NEOGEO/3DO.
- **STORM HYPER VELVET 2.0.0 & Pengaturan Aktif 100%**: tombol Kembali bundar di tengah bawah, bilah sistem tersembunyi, `LaunchAppDeElevated` + DnD (Hukum 71), kontrol 1:1 (Hukum 72), dan sidebar dapat diubah ukurannya (Hukum 75).

## 日本語

- **統一された円形ホットキーバー (Android / Windows)**: 全18エミュレーターで標準8ボタン円形ドックを統一（`STORM 3DS` の角型バーを刷新、`STORM DS` の巻き戻し/早送り長押し修正、攻略ガイドボタン接続）。
- **`0.5X..6X, MAX` 全速度対応・巻き戻し・高音質オーディオ**: `0.5X` の音切れや `4X` 超の無音化を解消した WSOLA 処理、Oboe xrun バッファ拡張、WASAPI `GetMixFormat` 対応、フリーズ解消。
- **全プラットフォームの正確な3Dスキンとベゼル**: Virtual Boy (`STORM 3DS`) の不要な第2画面を完全削除（`384:224` 単画面と専用スキン5種）、DS/Wii U/Wii/VMU および ATARI/JAGUAR/NEOGEO/3DO のネイティブ比率を修正。
- **STORM HYPER VELVET 2.0.0 と完全動作設定**: 下部中央の円形戻るボタン、全ダイアログ/画面でのシステムバー非表示、`LaunchAppDeElevated` + DnD (Law 71)、1対1 UI部品 (Law 72)、リサイズ可能サイドバー (Law 75)。

## 한국어

- **통합 원형 단축키 바 (Android 및 Windows)**: 18개 모든 에뮬레이터에 표준 8버튼 원형 독 통일 (`STORM 3DS` 사각형 바 전면 교체, `STORM DS` 되감기/빨리감기 즉시 홀드 수정, 공략 버튼 연결).
- **`0.5X..6X, MAX` 전체 배속, 되감기 및 끊김 없는 오디오**: `0.5X` 끊김 및 `4X` 초과 음소거를 제거한 WSOLA 오디오, Oboe xrun 버퍼 확장, WASAPI `GetMixFormat`, 멈춤 현상 제거.
- **정확한 멀티플랫폼 3D 스킨 및 베젤**: Virtual Boy (`STORM 3DS`)의 가짜 2번째 화면 완전 제거 (`384:224` 단일 화면), DS/Wii U/Wii/VMU 및 ATARI/JAGUAR/NEOGEO/3DO 네이티브 비율 수정.
- **STORM HYPER VELVET 2.0.0 및 100% 작동 설정**: 하단 중앙 원형 뒤로가기 버튼, 전체 시스템 바 숨김, `LaunchAppDeElevated` + DnD (Law 71), 1:1 컨트롤/스크롤바/표 (Law 72), 크기 조절 사이드바 (Law 75).

## 简体中文

- **统一圆形快捷键栏 (Android 与 Windows)**：全部 18 款模拟器统一为标准 8 键圆形快捷栏（重构 `STORM 3DS` 方形快捷栏、修复 `STORM DS` 长按倒带/加速、修复攻略按钮并消除遮挡）。
- **完整倍速 `0.5X..6X, MAX`、流畅倒带与无杂音音频**：WSOLA 拉伸消除 `0.5X` 卡顿与 `>4X` 静音、激活 Oboe xrun 缓冲扩展、WASAPI `GetMixFormat` 协商、压缩倒带环并消除卡死。
- **多平台精确 3D 皮肤与边框**：彻底移除 Virtual Boy (`STORM 3DS`) 虚假第二屏（`384:224` 单屏与 5 套新竖屏皮肤），修正 DS/Wii U/Wii/VMU 及 ATARI/JAGUAR/NEOGEO/3DO 原生分辨率与边框。
- **STORM HYPER VELVET 2.0.0 与全功能设置**：全界面底部居中圆形返回键、全弹窗/页面隐藏系统栏、`LaunchAppDeElevated` + 拖放 (Law 71)、1:1 控件/滚动条/表格 (Law 72)、可调侧边栏 (Law 75)。

## हिन्दी

- **एकीकृत गोल हॉटकी बार (Android और Windows)**: सभी 18 एमुलेटर में मानक 8-बटन गोल डॉक बार (`STORM 3DS` का चौकोर बार बदला गया, `STORM DS` Rewind/FF होल्ड ठीक, वॉकथ्रू बटन सक्रिय)।
- **पूर्ण गति `0.5X..6X, MAX`, रिवाइंड और साफ ऑडियो**: `0.5X` स्टटर और `>4X` म्यूट हटाकर WSOLA ऑडियो, Oboe xrun बफ़र विस्तार, WASAPI `GetMixFormat` और बिना हैंग प्रदर्शन।
- **सटीक मल्टी-प्लेटफॉर्म 3D-स्किन और बेज़ल**: Virtual Boy (`STORM 3DS`) से नकली दूसरी स्क्रीन हटाई गई (`384:224` सिंगल स्क्रीन), DS/Wii U/Wii/VMU और ATARI/JAGUAR/NEOGEO/3DO नेटिव अनुपात ठीक।
- **STORM HYPER VELVET 2.0.0 और 100% कार्यशील सेटिंग्स**: नीचे बीच में गोल बैक बटन, छिपे सिस्टम बार, `LaunchAppDeElevated` + DnD (Law 71), 1:1 कंट्रोल/स्क्रॉलबार/टेबल (Law 72), रिसाइज़ेबल साइडबार (Law 75)।

---

# STORM GRAFX 1.10.20

## Русский

- **Встроенное прохождение прямо во время игры (Windows и Android)**: плавающее полупрозрачное окно поверх геймплея без паузы (клавиша `F1`, кнопка в топбаре и хоткей-баре, контекстное меню на ПК; плавающая кнопка на Android) с автозагрузкой полных гайдов, уровней, боссов, секретов, читов (с применением в один клик и защитой RetroAchievements Hardcore), модов, руководств и карт из STORM GAMES WORLD.
- **Гарантированное полное закрытие по `[X]` (E333)**: убрано перекрытие угла ресайза `.rg-ne` над кнопкой закрытия, добавлена одноразовая миграция `close_to_tray=false` и сторожевой таймер завершения 1500 мс (ноль зависаний и зомби-процессов; проверено нативном `WM_CLOSE`).
- **Установщик Windows стандарта STORM CONNECT**: `RunNetsh`, предварительная очистка правил брандмауэра, `LegacyUninstallSubKey`, защита от ZipSlip, блокировка кнопки отмены на этапе записи, 4 `supportedOS`, 12 встроенных шрифтов TTF и `longPathAware`.
- **Единый интерфейс STORM LIMITS (Законы 1-69)**: каноническая 3-блочная вкладка «О программе» (Law 66), кнопка меню слева и 3-зонный статусбар 30px (Law 60), 9 чипов тем, 13 акцентов, 11 шрифтов (`Century Gothic` по умолчанию + 34 встроенных WOFF2), живой предпросмотр, автоопределение языка ОС (`auto`) и оптимизации рендера.

## English

- **In-Game Walkthrough Overlay (Windows & Android)**: draggable translucent floating window right over live gameplay without pausing (`F1`, topbar/hotkey bar, library menu on desktop; draggable HUD pill on Android). Auto-loads full guides, levels (lazy `+12` chapters), bosses, secrets, cheats (1-click apply with RetroAchievements Hardcore protection), mods, manuals, and stage maps from STORM GAMES WORLD.
- **Guaranteed Complete Exit on `[X]` (E333)**: fixed `.rg-ne` corner grip blocking close clicks, added one-time migration resetting legacy `close_to_tray=true -> false`, and bounded 1500ms shutdown watchdog (zero hangs or zombie processes; native `WM_CLOSE` verified).
- **STORM CONNECT Installer Standard**: `RunNetsh`, firewall pre-cleanup, `LegacyUninstallSubKey`, ZipSlip guard, cancel lock during writes, 4 `supportedOS` GUIDs, 12 embedded TTF fonts, and `longPathAware`.
- **Unified STORM LIMITS UI (Laws 1-69)**: canonical 3-block About tab (Law 66), left burger button and 30px 3-zone footer statusbar (Law 60), 9 theme chips, 13 accent dots, 11 fonts (`Century Gothic` default + 34 embedded WOFF2), live appearance preview, OS-default language (`auto`), and viewport performance optimizations.

## Español

- **Guía integrada durante la partida (Windows y Android)**: ventana flotante translúcida sin pausar el juego con niveles, jefes, secretos, trucos (aplicación en un clic con protección RA Hardcore), mods y mapas desde STORM GAMES WORLD.
- **Cierre completo garantizado con `[X]` (E333)**: corregido el área `.rg-ne`, migración `close_to_tray=false` y watchdog de cierre de 1500 ms sin procesos colgados.
- **Instalador STORM CONNECT y UI STORM LIMITS**: `RunNetsh`, protección ZipSlip, 12 TTF integrados, pestaña Acerca de canónica (Law 66), barra de estado de 30px, 9 temas, 13 acentos, 11 fuentes (`Century Gothic`).

## Français

- **Soluce intégrée en jeu (Windows et Android)** : fenêtre flottante translucide sans mise en pause avec niveaux, boss, secrets, codes (activation en un clic, protection RA Hardcore), mods et cartes depuis STORM GAMES WORLD.
- **Fermeture complète garantie via `[X]` (E333)** : correction de la zone `.rg-ne`, migration `close_to_tray=false` et watchdog de sortie 1500 ms sans processus zombie.
- **Installateur STORM CONNECT et UI STORM LIMITS** : `RunNetsh`, protection ZipSlip, 12 TTF intégrés, onglet À propos canonique (Law 66), barre d'état 30px, 9 thèmes, 13 accents, 11 polices (`Century Gothic`).

## Deutsch

- **Integrierte Komplettlösung im Spiel (Windows und Android)**: verschiebbares halbtransparentes Fenster ohne Pause mit Levels, Bossen, Geheimnissen, Cheats (1-Klick-Anwendung, RA-Hardcore-Schutz), Mods und Karten.
- **Garantiertes vollständiges Beenden über `[X]` (E333)**: `.rg-ne`-Konflikt behoben, Migration `close_to_tray=false` und 1500-ms-Watchdog ohne Zombie-Prozesse.
- **STORM CONNECT Installer und STORM LIMITS UI**: `RunNetsh`, ZipSlip-Schutz, 12 eingebettete TTFs, kanonischer Über-Tab (Law 66), 30px Statusleiste, 9 Themen, 13 Akzente, 11 Schriften (`Century Gothic`).

## Italiano

- **Soluzione integrata durante il gioco (Windows e Android)**: finestra mobile traslucida senza pausa con livelli, boss, segreti, trucchi (attivazione rapida con protezione RA Hardcore), mod e mappe da STORM GAMES WORLD.
- **Chiusura completa garantita con `[X]` (E333)**: corretto `.rg-ne`, migrazione `close_to_tray=false` e watchdog di uscita da 1500 ms.
- **Installer STORM CONNECT e UI STORM LIMITS**: `RunNetsh`, protezione ZipSlip, 12 TTF integrati, scheda Info canonica (Law 66), barra di stato 30px, 9 temi, 13 accenti, 11 font (`Century Gothic`).

## Português (Brasil)

- **Detonado integrado durante o jogo (Windows e Android)**: janela flutuante translúcida sem pausar o jogo com fases, chefes, segredos, códigos (aplicação em 1 clique com proteção RA Hardcore), mods e mapas.
- **Fechamento completo garantido no `[X]` (E333)**: corrigida área `.rg-ne`, migração `close_to_tray=false` e watchdog de saída de 1500 ms.
- **Instalador STORM CONNECT e UI STORM LIMITS**: `RunNetsh`, proteção ZipSlip, 12 TTF embutidos, aba Sobre canônica (Law 66), barra de status 30px, 9 temas, 13 destaques, 11 fontes (`Century Gothic`).

## Bahasa Indonesia

- **Panduan (Walkthrough) Langsung di Dalam Game (Windows & Android)**: jendela melayang transparan tanpa menjeda permainan lengkap dengan level, bos, rahasia, cheat (terapkan 1 klik, proteksi RA Hardcore), mod, dan peta.
- **Penutupan Penuh Dijamin saat Klik `[X]` (E333)**: perbaikan sudut `.rg-ne`, migrasi `close_to_tray=false`, dan watchdog keluar 1500 ms.
- **Installer STORM CONNECT & UI STORM LIMITS**: `RunNetsh`, proteksi ZipSlip, 12 TTF tertanam, tab Tentang kanonis (Law 66), statusbar 30px, 9 tema, 13 aksen, 11 font (`Century Gothic`).

## 日本語

- **ゲーム内攻略ガイドオーバーレイ (Windows / Android)**: ゲームを一時停止せず表示できる半透明フローティングウィンドウ。ステージ、ボス、秘密、チート(ワンクリック適用・RA Hardcore保護)、MOD、マニュアル、マップを STORM GAMES WORLD から自動取得。
- **`[X]` での完全終了を保証 (E333)**: `.rg-ne` 重なり修正、`close_to_tray=false` 移行、1500ms ウォッチドッグ実装。
- **STORM CONNECT インストーラー & STORM LIMITS UI**: `RunNetsh`、ZipSlip 対策、12 TTF 内蔵、標準「概要」タブ、30px ステータスバー、9 テーマ、13 アクセント、11 フォント (`Century Gothic`)。

## 한국어

- **게임 내 공략 오버레이 (Windows 및 Android)**: 게임을 멈추지 않고 표시하는 반투명 플로팅 창으로 스테이지, 보스, 비밀, 치트(원클릭 적용, RA Hardcore 보호), 모드, 매뉴얼 및 지도를 STORM GAMES WORLD에서 자동 로드.
- **`[X]` 클릭 시 완전 종료 보장 (E333)**: `.rg-ne` 겹침 수정, `close_to_tray=false` 마이그레이션, 1500ms 워치독.
- **STORM CONNECT 설치 프로그램 및 STORM LIMITS UI**: `RunNetsh`, ZipSlip 방어, 12 TTF 내장, 표준 정보 탭(Law 66), 30px 상태 표시줄, 9 테마, 13 강조색, 11 폰트(`Century Gothic`).

## 简体中文

- **游戏内完整攻略悬浮窗 (Windows 与 Android)**：无需暂停即可在画面上方查看关卡、Boss、秘密、金手指（一键启用并受 RA Hardcore 保护）、模组、手册与地图，自动从 STORM GAMES WORLD 加载。
- **点击 `[X]` 保证彻底退出 (E333)**：修复 `.rg-ne` 遮挡关闭按钮、一次性迁移 `close_to_tray=false` 与 1500ms 退出看门狗。
- **STORM CONNECT 安装程序与 STORM LIMITS 界面**：`RunNetsh`、ZipSlip 防护、内置 12 款 TTF、标准关于页(Law 66)、30px 状态栏、9 套主题、13 种强调色、11 款字体（默认 `Century Gothic`）。

## हिन्दी

- **गेम के दौरान लाइव वॉकथ्रू ओवरले (Windows और Android)**: बिना पॉज़ किए पारदर्शी फ़्लोटिंग विंडो में लेवल, बॉस, सीक्रेट्स, चीट्स (1-क्लिक लागू, RA Hardcore सुरक्षा), मॉड्स, मैनुअल और मैप STORM GAMES WORLD से ऑटो-लोड।
- **`[X]` पर पूर्ण निकास सुनिश्चित (E333)**: `.rg-ne` ओवरलैप ठीक, `close_to_tray=false` माइग्रेशन और 1500ms वॉचडॉग।
- **STORM CONNECT इंस्टॉलर और STORM LIMITS UI**: `RunNetsh`, ZipSlip सुरक्षा, 12 एम्बेडेड TTF, मानक About टैब (Law 66), 30px स्टेटसबार, 9 थीम, 13 एक्सेंट, 11 फ़ॉन्ट (`Century Gothic`)।

---

# STORM GRAFX 1.10.19

> *Обновление STORM GRAFX 1.10.19: исправлена работа malisx2 и сохранение выбранного Vulkan-драйвера без сброса, обновлено Windows-приложение Rust Aurora Fluid, исправлены шейдеры 3D/Neural и ускорена пересборка.*

## Русский

- **Vulkan Driver Center и malisx2**: добавлены `libvulkan_malisx2.so` / `vulkan.malisx2.so` во всех 18 эмуляторах, снята блокировка на неопознанных/SELinux Mali GPU, выровнен порядок загрузки ICD (`Direct ICD` для Mali, `libadrenotools` для Adreno) с `unsetenv` переменных PanVK при переключении, отображается реальное имя системного/кастомного драйвера (`VkPhysicalDeviceDriverProperties`), а `VulkanDriverSafeProbe` больше не сбрасывает ручной выбор драйвера при одиночной выгрузке или чтении телеметрии.
- **Windows Rust + WebView2 (Aurora Fluid)**: подключены регулировка громкости и mute, персистентный дробный ресемплер аудио, `close_to_tray`, `spawn_blocking` для записи видео, `setStep` для гида, защита шва 2-экранного `neural_depth.js`, `rerun-if-changed` для всех JS-файлов, очищен `app.manifest` и `Program.cs` от чужих строк.
- **Шейдеры и улучшения ядер**: исправлена матрица Dubois в `storm-3d-anaglyph.slang`, симметричный параллакс в `storm-3d-parallax.slang`, добавлен clamp UV в neural-шейдерах; RT-безопасный Oboe, плавный flush `AudioDsp`, ADPF для Android 12/13 с черным списком TV-приставок и ускорение сборки через `sccache`, `codegen-units = 4` и единый `gradle.properties`.
- **Платформенные правки (GRAFX)**: Подключены драйверные свойства GPU, FSR 3.1 в каталоге и единый порядок загрузки Vulkan ICD.
- **Установщик Windows (единый стандарт STORM LIMITS)**: одноколоночная верстка без черного фона (`ResolveOpaqueBackColor`), кастомные контролы `StormTextBox`, `StormRadioButton`, `StormProgressBar` и 2x2 `StormComboBox` с live-предпросмотром, шрифт `Century Gothic` + 12 встроенных TTF, 16 алфавитных языков с автоопределением языка ОС и RTL (`ar`/`ur`), `/S` и `--auto`, единая ветка `HKCU` и очистка устаревших записей `HKLM`.

## English

- **Vulkan Driver Center & malisx2**: Added `libvulkan_malisx2.so` / `vulkan.malisx2.so` across all 18 emulators, unblocked unrecognized/SELinux Mali GPUs, standardized ICD load order (`Direct ICD` for Mali, `libadrenotools` for Adreno) with PanVK env cleanup, displayed real driver names via `VkPhysicalDeviceDriverProperties`, and updated `VulkanDriverSafeProbe` so telemetry reads or a single app kill never wipe manual driver selection.
- **Windows Rust + WebView2 (Aurora Fluid)**: Wired live volume/mute, persistent fractional audio resampling, `close_to_tray`, `spawn_blocking` video saving, `STORM_GUIDE.setStep`, dual-screen seam clamp in `neural_depth.js`, full UI `rerun-if-changed`, and per-app `app.manifest` / `Program.cs` cleanup.
- **Shaders & Core Upgrades**: Fixed Dubois Red-Cyan matrix in `storm-3d-anaglyph.slang`, symmetric sway in `storm-3d-parallax.slang`, neighbor UV clamping in neural shaders, RT-safe Oboe, click-free `AudioDsp` flush, Android 12/13 ADPF with TV-box blacklist, and faster rebuilds via `sccache`, `codegen-units = 4`, and unified `gradle.properties`.
- **Platform-specific (GRAFX)**: Added GPU driver properties, FSR 3.1 catalog entry, and unified Vulkan ICD loader order.
- **Windows Installer (canonical STORM LIMITS standard)**: 1-column layout with zero black background (`ResolveOpaqueBackColor`), custom `StormTextBox`, `StormRadioButton`, `StormProgressBar`, and 2x2 `StormComboBox` with live hover preview, `Century Gothic` default + 12 embedded TTF fonts, 16 alphabetical endonyms with OS-default detection and RTL (`ar`/`ur`), `/S` and `--auto`, unified `HKCU` registry keys, and cleanup of legacy `HKLM` entries.

---

# STORM GRAFX 1.10.17

## Русский (RU)
- Унификация фильтров и локализации (12 языков): оставлен фильтр «Все игры», заменены все старые подписи на «Все платформы» и «Все моды» (Android XML и Windows C#), сохранены канонические формы «безели / безелей / безелям / безелями / безелях» (0 остатков).
- Оверлеи, горячие клавиши и политика турбо: выровнены кластеры 2x2 с зазором не менее 12 dp над плечевыми кнопками, унифицирован жирный шрифт SpaceGrotesk, ненативные турбо-кнопки отключены с миграцией layoutVersion (сохранены только в NES, GBCA и GRAFX). Исправлен мелкий шрифт кнопок оверлея, увеличены и выровнены подписи, сохранены родные переключатели T-I/T-II и усилена дедупликация образов дисков.
- Форматы, дедупликация оптических дисков и производительность: проверена поддержка форматов и парсинг .cue/.gdi/.ccd/.mds/.m3u без дубликатов треков, изолировано обновление FPS на уровне листа, проверены 3D-скины и безели на полной скорости.

## English (EN)
- Unified filters and 12-locale i18n: kept "All Games", replaced legacy labels with "All Platforms" and "All Mods" across Android XML and Windows C#, and enforced canonical Russian bezel plurals.
- Overlays, hotkeys, and turbo policy: aligned 2x2 landscape hotkey clusters with >=12 dp clearance above shoulder controls, unified bold SpaceGrotesk fonts, and removed non-native turbo buttons with layoutVersion migration (kept only on NES, GBCA, and GRAFX). Fixed tiny overlay button fonts with bold SpaceGrotesk sizing, aligned all clusters, kept native T-I/T-II turbo switches, and expanded disc dedup.
- Formats, optical disc dedup, and performance: verified platform format sets and .cue/.gdi/.ccd/.mds/.m3u manifest dedup with zero duplicate tracks, leaf-isolated FPS updates, and full-speed 3D skin and bezel rendering.

## Español (ES)
- Filtros unificados («Todos los juegos», «Todas las plataformas», «Todos los mods») en 12 idiomas, accesos rápidos 2x2 alineados, política de turbo depurada, deduplicación de discos ópticos y rendimiento completo.

## Français (FR)
- Filtres unifiés (« Tous les jeux », « Toutes les plateformes », « Tous les mods ») en 12 langues, raccourcis 2x2 alignés, politique turbo nettoyée, déduplication des disques optiques et fluidité maximale.

## Deutsch (DE)
- Einheitliche Filter («Alle Spiele», «Alle Plattformen», «Alle Mods») in 12 Sprachen, saubere 2x2-Hotkey-Cluster, bereinigte Turbo-Standardwerte, optische Datenträger-Deduplizierung und volle Geschwindigkeit.

## Italiano (IT)
- Filtri unificati («Tutti i giochi», «Tutte le piattaforme», «Tutte le mod») in 12 lingue, cluster 2x2 di tasti rapidi allineati, policy turbo pulita, deduplicazione dei dischi ottici e piena velocità.

## Português (PT-BR)
- Filtros unificados («Todos os jogos», «Todas as plataformas», «Todos os mods») em 12 idiomas, clusters 2x2 de atalhos alinhados, política de turbo ajustada, deduplicação de discos ópticos e desempenho total.

## Bahasa Indonesia (ID)
- Filter terpadu («Semua Game», «Semua Platform», «Semua Mod») dalam 12 bahasa, kluster hotkey 2x2 sejajar, kebijakan turbo bersih, deduplikasi cakram optik, dan performa kecepatan penuh.

## 日本語 (JA)
- 12言語のフィルター表記を統一し、2x2ホットキー配置とフォントを整え、非ネイティブのターボ既定値を削除、光学ディスクの重複排除とフルスピード性能を検証しました。

## 한국어 (KO)
- 12개 언어 필터 라벨을 통일하고 2x2 단축키 클러스터와 굵은 글꼴을 정렬했으며, 비기본 터보 버튼 정리, 광학 디스크 중복 제거 및 풀스피드 성능을 검증했습니다.

## 简体中文 (ZH-Hans)
- 统一12种语言筛选标签，对齐2x2快捷键分组与粗体字体，移除非原生连发默认按钮，完善光盘清单去重并验证全速性能。

## हिन्दी (HI)
- 12 भाषाओं में फिल्टर लेबल एकसमान किए गए, 2x2 हॉटकी क्लस्टर और बोल्ड फ़ॉन्ट संरेखित किए गए, गैर-नेटिव टर्बो बटन हटाए गए, ऑप्टिकल डिस्क डिडुप्लिकेशन और फुल-स्पीड प्रदर्शन सत्यापित किया गया।

---

# STORM GRAFX 1.10.16

## Русский (RU)
- Объемные 3D-кнопки и анимированная крестовина оверлея по эталону `STORM NES` (кроме горячих клавиш), восстановлены турбо-кнопки по умолчанию с одноразовой миграцией настроек и убрана обрезка боковых вспомогательных переключателей.
- Унификация UI/UX, подсказок и синхронизации настроек: переведены всплывающие подсказки на единый диалог `StormModalDialog` и `StormTooltipHelper`, согласованы отступы системных панелей, громкость 0-200%, цветовые токены и сохранение параметров на Android и Windows.
- Локализация (12 языков) и терминология: закрыты все пропуски строк в Android XML и Windows C#, проверены плейсхолдеры и полностью заменены некорректные формы множественного числа на канонические «безели / безелей / безелям / безелями / безелях» (0 остатков).
- Аппаратные функции, оверлеи и панель горячих клавиш: проверены платформенные функции, убраны лишние элементы чужих платформ, унифицированы размеры, отклик и индикация активных переключателей панели горячих клавиш.
- 3D-скины и безели (Portrait / Landscape): перегенерированы и выровнены текстуры с альфа-вырезами без отверстий и зазоров (синхронизированы манифесты и `touchRegions` для Android и Windows), внедрена кэшируемая загрузка и 9-slice масштабирование.

## English (EN)
- Upgraded gameplay overlay controls to volumetric 3D buttons and spring-tilting D-pad matching `STORM NES` (hotkeys untouched), restored Turbo buttons by default with a one-time layout migration where supported, and fixed clipped wing toggle strips.
- UI/UX, tooltips, and settings sync unification: upgraded Android hint triggers to `StormModalDialog` and Windows tooltips to `StormTooltipHelper`, unified safe system bar insets, 0-200% volume range, theme tokens, and setting synchronization.
- Full 12-locale i18n and terminology cleanup: closed missing keys across Android XML and Windows C#, verified format placeholders, and enforced canonical Russian bezel plural forms (`безели`) with zero legacy occurrences.
- Platform hardware, overlays, and hotkeys bar: audited platform-specific features, removed foreign-console controls, and unified hotkeys bar layout, hit feedback, and active toggle indicators.
- 3D skins and bezels (Portrait / Landscape): regenerated alpha-clean textures and synchronized cutout manifests and `touchRegions` across Android and Windows with cached decoding and 9-slice scaling.

## Español (ES)
- Unificación de UI/UX, sugerencias (`StormModalDialog` / `StormTooltipHelper`), márgenes seguros del sistema, tokens visuales y sincronización de ajustes en Android y Windows.
- Localización completa en 12 idiomas: claves faltantes completadas en Android XML y Windows C#, marcadores de posición verificados y terminología unificada.
- Funciones de plataforma, superposiciones táctiles y barra de accesos rápidos unificadas; pieles 3D y biseles (vertical y horizontal) regenerados con recortes alfa precisos y `touchRegions` sincronizados.

## Français (FR)
- Unification UI/UX, info-bulles (`StormModalDialog` / `StormTooltipHelper`), marges système, jetons visuels et synchronisation des réglages sur Android et Windows.
- Localisation complète en 12 langues : clés manquantes complétées dans Android XML et Windows C#, variables de format vérifiées et terminologie harmonisée.
- Fonctions matérielles, superpositions tactiles et barre de raccourcis unifiées ; habillages 3D et bordures (portrait / paysage) régénérés avec découpes alpha précises et `touchRegions` synchronisées.

## Deutsch (DE)
- Vereinheitlichung von UI/UX, Hinweisen (`StormModalDialog` / `StormTooltipHelper`), Systemleisten-Abständen, Design-Tokens und Einstellungssynchronisation auf Android und Windows.
- Vollständige Lokalisierung in 12 Sprachen: fehlende Schlüssel in Android XML und Windows C# ergänzt, Platzhalter geprüft und Terminologie vereinheitlicht.
- Plattformfunktionen, Touch-Overlays und Hotkey-Leiste vereinheitlicht; 3D-Skins und Rahmen (Hoch-/Querformat) mit sauberen Alpha-Ausschnitten und synchronisierten `touchRegions` aktualisiert.

## Italiano (IT)
- Unificazione UI/UX, suggerimenti (`StormModalDialog` / `StormTooltipHelper`), margini di sistema, token visivi e sincronizzazione delle impostazioni su Android e Windows.
- Localizzazione completa in 12 lingue: chiavi mancanti completate in Android XML e Windows C#, segnaposto verificati e terminologia unificata.
- Funzioni hardware, overlay touch e barra dei tasti rapidi unificate; skin 3D e cornici (verticale / orizzontale) rigenerate con ritagli alfa precisi e `touchRegions` sincronizzate.

## Português (PT-BR)
- Unificação de UI/UX, dicas (`StormModalDialog` / `StormTooltipHelper`), áreas seguras do sistema, tokens visuais e sincronização de ajustes no Android e Windows.
- Localização completa em 12 idiomas: chaves ausentes preenchidas no Android XML e Windows C#, placeholders validados e terminologia padronizada.
- Recursos de plataforma, sobreposições e barra de atalhos unificados; skins 3D e molduras (retrato / paisagem) regeneradas com recortes alfa precisos e `touchRegions` sincronizados.

## Bahasa Indonesia (ID)
- Penyatuan UI/UX, petunjuk (`StormModalDialog` / `StormTooltipHelper`), batas aman sistem, token visual, dan sinkronisasi pengaturan di Android dan Windows.
- Lokalisasi lengkap 12 bahasa: kunci yang hilang di Android XML dan Windows C# telah dilengkapi, placeholder diverifikasi, dan terminologi diseragamkan.
- Fitur platform, overlay sentuh, dan bilah pintasan diseragamkan; skin 3D dan bezel (potret / lanskap) diperbarui dengan potongan alfa presisi dan `touchRegions` tersinkronisasi.

## 日本語 (JA)
- UI/UX、ヒント (`StormModalDialog` / `StormTooltipHelper`)、システムバー余白、デザイントークン、設定同期を Android と Windows で統一しました。
- 12 言語ローカライズ完了: Android XML と Windows C# の不足キーを補完し、プレースホルダーと用語を検証しました。
- プラットフォーム機能、タッチオーバーレイ、ホットキーバーを統一し、縦・横両対応の 3D スキンとベゼルのアルファ切り抜きおよび `touchRegions` を同期しました。

## 한국어 (KO)
- Android 및 Windows 전반의 UI/UX, 툴팁(`StormModalDialog` / `StormTooltipHelper`), 시스템 여백, 디자인 토큰 및 설정 동기화를 통일했습니다.
- 12개 언어 현지화 완료: Android XML 및 Windows C# 누락 키를 보완하고 서식 지정자와 용어를 검증했습니다.
- 플랫폼 기능, 터치 오버레이 및 단축키 바를 통일했으며 세로/가로 3D 스킨과 베젤의 알파 컷아웃 및 `touchRegions`를 동기화했습니다.

## 简体中文 (ZH-Hans)
- 统一了 Android 与 Windows 的 UI/UX、提示框（`StormModalDialog` / `StormTooltipHelper`）、系统安全边距、设计令牌及设置同步。
- 完成 12 种语言本地化：补齐 Android XML 与 Windows C# 缺失键值，校验占位符并统一术语。
- 统一平台功能、触控覆盖层与快捷键栏，并重新生成和同步竖屏/横屏 3D 皮肤与边框的透明镂空及 `touchRegions`。

## हिन्दी (HI)
- Android और Windows पर UI/UX, टूलटिप्स (`StormModalDialog` / `StormTooltipHelper`), सिस्टम सेफ इनसेट, डिज़ाइन टोकन और सेटिंग सिंक को एकरूप किया गया।
- 12 भाषाओं का पूर्ण स्थानीयकरण: Android XML और Windows C# में छूटी हुई कुंजियां जोड़ी गईं, प्लेसहोल्डर और शब्दावली सत्यापित की गईं।
- प्लेटफॉर्म फीचर्स, टच ओवरले और हॉटकी बार को एकसमान बनाया गया तथा पोर्ट्रेट/लैंडस्केप 3D स्किन और बेज़ेल कटआउट व `touchRegions` को सिंक किया गया।
