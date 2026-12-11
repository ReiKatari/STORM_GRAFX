# STORM GRAFX 1.9.0

## Русский (RU)
- **Единые оверлеи, 3D-анимации и 8-осевой аркадный рычаг:** обновлена анимация утапливания крестовины во всех эмуляторах, добавлен анимированный 8-осевой рычаг для аркадных платформ, горячие клавиши скрываются по умолчанию в аккуратную 2-рядную панель с быстрой заменой и переменой местами стика и крестовины.
- **Стабильный Vulkan 1.0 и поворот экрана:** устранен ложный откат Vulkan на OpenGL при повороте в ландшафтный режим и добавлены безопасные фоллбэки Vulkan 1.0 для старых устройств.
- **Ядро, производительность и исправления:** улучшена совместимость Vulkan 1.0 на старых GPU, обновлена анимация утапливания крестовины и скрываемая 2-рядная панель горячих клавиш.

## English (EN)
- **Unified Overlays, 3D Press Animations & 8-Way Arcade Lever:** upgraded inward-depress D-Pad animations across all emulators, added an animated 8-way arcade lever for arcade systems, and unified hotkeys into a hidden-by-default 2-row drawer with 1-tap D-Pad/Stick toggle and position swap.
- **Stable Vulkan 1.0 & Landscape Rotation:** eliminated false Vulkan-to-OpenGL fallbacks during landscape rotation and added safe Vulkan 1.0 fallbacks for older devices.
- **Core, Performance & Fixes:** improved Vulkan 1.0 compatibility on older GPUs, added inward-depress D-Pad animation, and introduced the collapsible 2-row hotkey drawer.

## Español (ES)
- **STORM GRAFX 1.9.0:** Animaciones unificadas de cruceta hundida, palanca arcade de 8 direcciones, panel desplegable de 2 filas para teclas rapidas con intercambio de cruceta y stick, correccion de Vulkan 1.0 en horizontal y mejoras de rendimiento y estabilidad.

## Français (FR)
- **STORM GRAFX 1.9.0:** Animations unifiees de croix directionnelle, levier arcade 8 directions, tiroir de raccourcis sur 2 lignes masque par defaut avec permutation croix/stick, correctif Vulkan 1.0 en mode paysage et optimisations de performances.

## Deutsch (DE)
- **STORM GRAFX 1.9.0:** Einheitliche 3D-Steuerkreuz-Animationen, animierter 8-Wege-Arcade-Hebel, standardmaessig ausgeblendete 2-zeilige Hotkey-Leiste mit D-Pad/Stick-Tausch, Vulkan-1.0-Querformat-Fix sowie Leistungs- und Stabilitaetsverbesserungen.

## Italiano (IT)
- **STORM GRAFX 1.9.0:** Animazioni unificate del D-Pad, leva arcade a 8 direzioni, pannello tasti rapidi su 2 righe nascosto di default con scambio D-Pad/Stick, correzione Vulkan 1.0 in orizzontale e miglioramenti di prestazioni e stabilita.

## Português (PT-BR)
- **STORM GRAFX 1.9.0:** Animacoes unificadas do D-Pad, alavanca arcade de 8 direcoes, painel recolhivel de atalhos em 2 linhas com troca de posicao D-Pad/Stick, correcao do Vulkan 1.0 no modo paisagem e melhorias de desempenho e estabilidade.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.9.0:** Animasi D-Pad terpadu, tuas arkade 8 arah, panel tombol pintas 2 baris tersembunyi secara default dengan penukaran posisi D-Pad/Stick, perbaikan Vulkan 1.0 mode lanskap, serta peningkatan performa dan stabilitas.

## 日本語 (JA)
- **STORM GRAFX 1.9.0:** 全エミュレータ共通の十字キー押し込みアニメーション、8方向アーケードレバー、標準非表示の2段ホットキーパネル(十字キー/スティック切替・位置入替対応)、横画面Vulkan 1.0修正、パフォーマンスと安定性の向上を実施しました。

## 한국어 (KO)
- **STORM GRAFX 1.9.0:** 통합 십자키 눌림 애니메이션, 8방향 아케이드 레버, 기본 숨김 2줄 단축키 패널(십자키/스틱 전환 및 위치 교환 지원), 가로 화면 Vulkan 1.0 수정 및 성능/안정성 개선을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM GRAFX 1.9.0:** 统一十字键下沉按压动画与8方向街机摇杆，新增默认隐藏的双行快捷键抽屉(支持十字键与摇杆切换及位置互换)，修复横屏 Vulkan 1.0 回退问题并全面优化核心性能与稳定性。

## हिन्दी (HI)
- **STORM GRAFX 1.9.0:** एकीकृत D-Pad एनिमेशन, 8-दिशा आर्केड लीवर, डिफॉल्ट रूप से छिपा हुआ 2-पंक्ति हॉटकी पैनल (D-Pad/स्टिक स्विच और स्थान अदला-बदली सहित), लैंडस्केप Vulkan 1.0 सुधार तथा प्रदर्शन और स्थिरता अनुकूलन शामिल हैं।

---

# STORM GRAFX 1.8.0

## Русский (RU)
- **Vulkan 1.0 и поддержка драйвера MaliSX2 0.7.0:** снижено минимальное требование Vulkan с 1.1 до 1.0 для старых устройств и внедрена полная поддержка драйвера `bmdhacks/malisx2` 0.7.0 (включая GPU Mali 5-го поколения и Android 9+).
- **Гибкая настройка управления и оверлеев:** расширены настройки оверлея (иконки, цветовые акценты, стили стиков и кнопок) и исправлено срабатывание анимации левого стика при нажатии на крестовину.
- **Оптимизация и исправления платформы:** добавлена гибкая кастомизация оверлея (иконки, цвета, стили стиков и кнопок), исправлена ложная анимация левого стика при нажатии на крестовину.

## English (EN)
- **Vulkan 1.0 & MaliSX2 0.7.0 Driver Support:** lowered minimum Vulkan requirement from 1.1 to 1.0 for older devices and integrated full `bmdhacks/malisx2` 0.7.0 driver support (including 5th-gen Mali GPUs and Android 9+).
- **Flexible Controls & Overlay Customization:** expanded touch overlay customization (icons, accent colors, stick and button styles) and fixed D-Pad presses triggering left stick animation.
- **Platform Optimizations & Fixes:** added flexible overlay customization (icons, accent colors, stick and button styles) and fixed D-Pad presses triggering left stick animation.

## Español (ES)
- **STORM GRAFX 1.8.0:** Soporte completo de Vulkan 1.0 y controlador `bmdhacks/malisx2` 0.7.0, personalizacion flexible de controles y superposiciones, ademas de mejoras de rendimiento y estabilidad de plataforma.

## Français (FR)
- **STORM GRAFX 1.8.0:** Prise en charge de Vulkan 1.0 et du pilote `bmdhacks/malisx2` 0.7.0, personnalisation avancee des commandes tactiles, ainsi que des optimisations de performances et correctifs de plateforme.

## Deutsch (DE)
- **STORM GRAFX 1.8.0:** Volle Vulkan-1.0-Unterstuetzung und `bmdhacks/malisx2` 0.7.0 Treiberintegration, flexible Overlay- und Steuerungsanpassung sowie Plattform-Optimierungen und Fehlerbehebungen.

## Italiano (IT)
- **STORM GRAFX 1.8.0:** Supporto completo Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizzazione avanzata dei controlli e degli overlay, insieme a miglioramenti di prestazioni e stabilita.

## Português (PT-BR)
- **STORM GRAFX 1.8.0:** Suporte a Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizacao flexivel de controles e overlays, alem de otimizacoes de desempenho e correcoes de plataforma.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.8.0:** Dukungan penuh Vulkan 1.0 dan driver `bmdhacks/malisx2` 0.7.0, kustomisasi kontrol dan overlay yang fleksibel, serta optimasi performa dan perbaikan platform.

## 日本語 (JA)
- **STORM GRAFX 1.8.0:** Vulkan 1.0対応および `bmdhacks/malisx2` 0.7.0 ドライバー統合、柔軟なオーバーレイ・操作カスタマイズ、プラットフォーム最適化と不具合修正を実施しました。

## 한국어 (KO)
- **STORM GRAFX 1.8.0:** Vulkan 1.0 지원 및 `bmdhacks/malisx2` 0.7.0 드라이버 통합, 유연한 오버레이 및 컨트롤 사용자 지정, 플랫폼 성능 최적화와 오류 수정을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM GRAFX 1.8.0:** 完整支持 Vulkan 1.0 与 `bmdhacks/malisx2` 0.7.0 驱动，新增灵活的触控覆盖层与按键定制，并进行平台性能优化与问题修复。

## हिन्दी (HI)
- **STORM GRAFX 1.8.0:** Vulkan 1.0 और `bmdhacks/malisx2` 0.7.0 ड्राइवर समर्थन, लचीला कंट्रोल व ओवरले कस्टमाइजेशन, तथा प्लेटफॉर्म प्रदर्शन अनुकूलन और बग सुधार शामिल किए गए हैं।

---

# STORM GRAFX 1.7.1

## Русский (RU)
- **Обложки и индексы систем NEC:** исправлен подбор бокс-артов Libretro для PC-6001, PC-8001, PC-8801 (`NEC_-_PC-88`) и PC-98 (`NEC_-_PC-98`), добавлены локальные индексы `boxart_index` для Windows и Android, а также финальный откат на обложку STORM GAMES WORLD при региональном конфликте или отсутствии совпадений.
- **Каталог STORM GAMES WORLD и BIOS:** вкладка «Все» закреплена первой и выбранной по умолчанию, а встроенные BIOS-файлы автоматически синхронизируются в рабочий каталог BIOS на Windows и Android.
- **Унификация интерфейса и бейдж RA:** компактный бейдж `RA` вместо длинного названия на карточках и в инспекторе, единые названия разделов «Шейдеры RetroArch» и «Галерея шейдеров», очистка устаревших упоминаний LCD-шейдера.

## English (EN)
- **NEC Cover Art & Bundled Indexes:** fixed Libretro boxart mapping for PC-6001, PC-8001, PC-8801 (`NEC_-_PC-88`), and PC-98 (`NEC_-_PC-98`), bundled offline `boxart_index` lists for Windows and Android, and added STORM GAMES WORLD `coverUrl` fallback so local and catalog cards do not appear coverless.
- **STORM GAMES WORLD & BIOS Sync:** verified "All" filter as first and default tab on open, and ensured embedded BIOS assets auto-sync into the active runtime BIOS directory on Windows and Android.
- **UI Unification & Compact RA Badge:** unified compact `RA` badges across library, hero, inspector, and catalog cards, standardized RetroArch Shaders / Shader Gallery labels, and updated built-in STORM LCD shader descriptions.

## Español (ES)
- **STORM GRAFX 1.7.1:** Correccion de portadas Libretro para PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) y PC-98 (`NEC_-_PC-98`) con indices integrados y respaldo de STORM GAMES WORLD, pestana «Todos» por defecto, sincronizacion automatica de BIOS, insignia compacta `RA` y etiquetas unificadas de shaders.

## Français (FR)
- **STORM GRAFX 1.7.1:** Correction des jaquettes Libretro pour PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) et PC-98 (`NEC_-_PC-98`) avec index integres et repli STORM GAMES WORLD, onglet « Tous » par defaut, synchronisation automatique des BIOS, badge compact `RA` et libelles de shaders unifies.

## Deutsch (DE)
- **STORM GRAFX 1.7.1:** Korrektur der Libretro-Coverzuordnung fuer PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) und PC-98 (`NEC_-_PC-98`) mit gebuendelten Indizes und STORM GAMES WORLD-Fallback, Standardfilter «Alle», automatische BIOS-Synchronisierung, kompaktes `RA`-Abzeichen und einheitliche Shader-Beschriftungen.

## Italiano (IT)
- **STORM GRAFX 1.7.1:** Correzione delle copertine Libretro per PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) e PC-98 (`NEC_-_PC-98`) con indici integrati e fallback STORM GAMES WORLD, filtro «Tutti» predefinito, sincronizzazione automatica BIOS, badge compatto `RA` ed etichette shader unificate.

## Português (PT-BR)
- **STORM GRAFX 1.7.1:** Correcao das capas Libretro para PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) e PC-98 (`NEC_-_PC-98`) com indices integrados e fallback do STORM GAMES WORLD, filtro «Todos» padrao, sincronizacao automatica de BIOS, selo compacto `RA` e rotulos de shaders unificados.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.7.1:** Perbaikan pemuatan sampul Libretro untuk PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) dan PC-98 (`NEC_-_PC-98`) dengan indeks bawaan dan cadangan STORM GAMES WORLD, filter «Semua» sebagai bawaan, sinkronisasi BIOS otomatis, lencana ringkas `RA`, dan label shader terpadu.

## 日本語 (JA)
- **STORM GRAFX 1.7.1:** PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) と PC-98 (`NEC_-_PC-98`) の Libretro ボックスアート対応およびローカルインデックス同梱、STORM GAMES WORLD カバーフォールバック、「すべて」タブのデフォルト表示、BIOS 自動同期、コンパクトな `RA` バッジとシェーダー表記の統一を実施しました。

## 한국어 (KO)
- **STORM GRAFX 1.7.1:** PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) 및 PC-98 (`NEC_-_PC-98`) Libretro 박스아트 매핑과 로컬 인덱스 내장, STORM GAMES WORLD 커버 폴백, «전체» 탭 기본 선택, BIOS 자동 동기화, 간결한 `RA` 배지 및 셰이더 라벨 통일을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM GRAFX 1.7.1:** 修复 PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) 与 PC-98 (`NEC_-_PC-98`) 的 Libretro 封面匹配并内置索引文件，新增 STORM GAMES WORLD 封面回退，默认选中「全部」筛选标签，自动同步内置 BIOS，统一紧凑 `RA` 徽章与着色器标题。

## हिन्दी (HI)
- **STORM GRAFX 1.7.1:** PC-6001/PC-8001/PC-8801 (`NEC_-_PC-88`) और PC-98 (`NEC_-_PC-98`) के लिए Libretro बॉक्सआर्ट और बंडल इंडेक्स सुधार, STORM GAMES WORLD कवर फ़ॉलबैक, डिफ़ॉल्ट «सभी» फ़िल्टर, स्वचालित BIOS सिंक, कॉम्पैक्ट `RA` बैज और एकीकृत शेडर लेबल।

---

# STORM GRAFX 1.7.0

## Русский (RU)
- **Кристально четкое изображение без размытия и сдвига цвета:** по умолчанию включен режим пиксельной резкости, сохранение оригинальной цветопередачи во всех шейдерах/бэкендах и 100% заполнение экрана по высоте в горизонтальной ориентации с сохранением исходных пропорций.
- **Студийные рамки и защита от конфликтов:** добавлены высокодетализированные безелы (альбомный и портретный режимы в стиле Mega Bezel / Duimon) и автоматическая взаимная блокировка конфликтующих опций (3D-скины и рамки, шейдеры и встроенные фильтры, FSR 3.1, соотношение сторон).
- **AMD FSR 3.1 (6 профилей):** добавлен полный 6-уровневый масштабатор AMD FSR 3.1 с режимом «Супер качество (80%)» по умолчанию.
- **STORM GAMES WORLD и платформы:** устранено дублирование карточек обновлений, добавлено мгновенное обновление статуса при установке, обновлении и удалении игр, возвращены полные названия платформ, связанные вкладки фильтров, а также встроенные BIOS-файлы и оптимизации STORM CORE / STORM COMPILER (AVX2/NEON + Lock-Free Triple Buffer).
- **Мультиплеер (4 режима):** полная поддержка локальной игры, локальной сети (LAN), игры через интернет по коду комнаты и режима «Локальный через интернет».

## English (EN)
- **Crisp Zero-Blur Video & Color Fidelity:** pixel-sharp default filtering, color-neutral swapchains/shaders, and full top-to-bottom height scaling in landscape while preserving original aspect ratio.
- **Studio Bezels & Setting Interlocks:** high-resolution landscape and portrait Mega Bezel / Duimon studio bezels plus automatic mutual exclusion for conflicting video/netplay options (including 3D Skin vs Bezel).
- **AMD FSR 3.1 (6 Tiers):** full 6-tier AMD FidelityFX FSR 3.1 pipeline defaulting to Super Quality (80%).
- **STORM GAMES WORLD, Platforms & Core Speed:** canonical update card deduplication, live install/update/delete status sync, full official platform names with linked tabs, embedded BIOS assets, and AVX2/NEON + lock-free Triple Buffer core optimizations.
- **4-Mode Multiplayer:** Local, LAN Discovery/TCP, Internet Room Code Relay, and Local-over-Internet tunneling.

## Español (ES)
- **STORM GRAFX 1.7.0:** Video nitido sin desenfoque ni alteracion de color, altura completa en horizontal con proporcion original, biseles HD en vertical y horizontal, AMD FSR 3.1 (Super Quality 80%), bloqueo automatico de ajustes conflictivos, BIOS integrados, mejoras AVX2/NEON y multijugador Local, LAN, Internet y Local por Internet.

## Français (FR)
- **STORM GRAFX 1.7.0:** Image nette sans flou ni derive de couleur, hauteur 100% en paysage avec ratio original, bordures HD portrait/paysage, AMD FSR 3.1 (Super Quality 80%), verrouillage mutuel des options conflictuelles, BIOS integres, optimisations AVX2/NEON et multijoueur Local, LAN, Internet et Local sur Internet.

## Deutsch (DE)
- **STORM GRAFX 1.7.0:** Gestochen scharfes Bild ohne Unschaerfe oder Farbverschiebung, volle Hoehe im Querformat bei Original-Seitenverhaeltnis, HD-Bezels im Hoch- und Querformat, AMD FSR 3.1 (Super Quality 80%), automatische Konfliktsperre, integrierte BIOS-Dateien, AVX2/NEON-Optimierungen und Mehrspieler (Lokal, LAN, Internet, Lokal ueber Internet).

## Italiano (IT)
- **STORM GRAFX 1.7.0:** Video nitido pixel-perfetto senza alterazioni di colore, schermo a tutta altezza in orizzontale con proporzioni originali, cornici HD verticali e orizzontali, AMD FSR 3.1 (Super Quality 80%), blocco automatico delle impostazioni in conflitto, BIOS integrati, ottimizzazioni AVX2/NEON e multigiocatore Locale, LAN, Internet e Locale via Internet.

## Português (PT-BR)
- **STORM GRAFX 1.7.0:** Imagem nitida sem desfoque ou desvio de cor, altura total na horizontal mantendo proporcao original, molduras HD em retrato e paisagem, AMD FSR 3.1 (Super Quality 80%), bloqueio mutuo de opcoes conflitantes, BIOS embutidos, otimizacoes AVX2/NEON e multiplayer Local, LAN, Internet e Local pela Internet.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.7.0:** Tampilan tajam tanpa blur atau pergeseran warna, tinggi layar penuh di lanskap dengan rasio asli, bezel HD potret & lanskap, AMD FSR 3.1 (Super Quality 80%), penguncian otomatis pengaturan bentrok, BIOS terintegrasi, optimasi AVX2/NEON, serta multipemain Lokal, LAN, Internet, dan Lokal via Internet.

## 日本語 (JA)
- **STORM GRAFX 1.7.0:** 滲み・色ずれゼロの鮮明映像、横向きフルハイト表示 (元アスペクト比維持)、縦横高精細スタジオベゼル、AMD FSR 3.1 (Super Quality 80%)、競合設定の相互ロック、BIOS内蔵、AVX2/NEON最適化、ローカル・LAN・インターネット・インターネット経由ローカルマルチプレイに対応しました。

## 한국어 (KO)
- **STORM GRAFX 1.7.0:** 흐림 및 색상 왜곡 없는 선명한 화질, 원본 비율 유지 가로 전체 높이, 가로/세로 고해상도 베젤, AMD FSR 3.1 (Super Quality 80%), 충돌 설정 상호 잠금, BIOS 내장, AVX2/NEON 최적화, 로컬/LAN/인터넷/인터넷 경유 로컬 멀티플레이를 지원합니다.

## 简体中文 (ZH-Hans)
- **STORM GRAFX 1.7.0:** 清晰无模糊、无偏色画面输出，横屏全高保持原始比例，横竖屏高分辨率边框，AMD FSR 3.1（80% 超级质量），冲突设置自动互斥锁定，内置 BIOS，AVX2/NEON 性能优化，以及本地、局域网、互联网与互联网联机隧道多人模式。

## हिन्दी (HI)
- **STORM GRAFX 1.7.0:** बिना धुंधलापन व रंग बदलाव के स्पष्ट वीडियो, मूल अनुपात में पूर्ण ऊंचाई लैंडस्केप, पोर्ट्रेट/लैंडस्केप HD बेज़ेल, AMD FSR 3.1 (Super Quality 80%), परस्पर विरोधी सेटिंग लॉक, एम्बेडेड BIOS, AVX2/NEON सुधार और लोकल, LAN, इंटरनेट व इंटरनेट-द्वारा-लोकल मल्टीप्लेयर।

---

# STORM GRAFX 1.6.9

## Русский (RU)
- **Масштаб разрешения и геймпад:** обеспечена работа 2x-4x масштабирования даже при режиме Nearest и добавлено плавное скрытие сенсорного оверлея.

## English (EN)
- **Resolution Scaling & Gamepad Fade:** enabled 2x-4x internal resolution scaling in Nearest mode and added smooth gamepad overlay fade.

## Español (ES)
- **STORM GRAFX 1.6.9:** Actualizacion de estabilidad, ocultacion suave de controles con gamepad y escalado de resolucion real.

## Français (FR)
- **STORM GRAFX 1.6.9:** Mise a jour de stabilite, masquage fluide de l'overlay avec manette et mise a l'echelle de resolution.

## Deutsch (DE)
- **STORM GRAFX 1.6.9:** Stabilitaetsupdate mit sanftem Controller-Overlay-Fade und echter Aufloesungsskalierung.

## Italiano (IT)
- **STORM GRAFX 1.6.9:** Aggiornamento stabilita con dissolvenza fluida dell'overlay con gamepad e scaling reale della risoluzione.

## Português (PT)
- **STORM GRAFX 1.6.9:** Atualizacao de estabilidade com ocultacao suave do overlay com controle e escala de resolucao real.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.6.9:** Pembaruan stabilitas dengan transisi sembunyi kontrol halus saat gamepad terhubung dan skala resolusi penuh.

## 日本語 (JA)
- **STORM GRAFX 1.6.9:** 映像描画の安定化、ゲームパッド接続時のオーバーレイ滑らかフェード、解像度スケーリング動作を改善しました。

## 한국어 (KO)
- **STORM GRAFX 1.6.9:** 영상 갱신 안정화, 게임패드 연결 시 오버레이 부드러운 페이드 및 해상도 스케일링 동작을 개선했습니다.

## 简体中文 (ZH)
- **STORM GRAFX 1.6.9:** 修复画面刷新与渲染问题，新增手柄连接平滑淡出并完善全平台分辨率缩放功能。

## हिन्दी (HI)
- **STORM GRAFX 1.6.9:** वीडियो रेंडरिंग स्थिरता, गेमपैड कनेक्ट होने पर स्मूद ओवरले फेड और पूर्ण रिज़ॉल्यूशन स्केलिंग में सुधार।
# STORM GRAFX 1.6.8

## Русский (RU)
- **Обложки и полные названия платформ SGW:** добавлены индексы Libretro Boxarts и полные фильтры включая NEC TurboExpress и NEC PC-6601.
- **Поворот экрана и кнопки:** исправлено пропорциональное отображение Vulkan-вьюпорта при смене ориентации и увеличен шаг 6-кнопочного блока под палец.

## English (EN)
- **SGW Covers & Full Platform Filters:** bundled Libretro boxart indexes and full platform filters including NEC TurboExpress and NEC PC-6601.
- **Rotation & Controls:** fixed cross-orientation Vulkan viewport sizing and enlarged 6-button spacing for comfortable touch play.

## Español (ES)
- **STORM GRAFX 1.6.8:** Actualizacion de rendimiento, portadas de STORM GAMES WORLD, rotacion de pantalla, botones comodos y nombres completos de plataformas.

## Français (FR)
- **STORM GRAFX 1.6.8:** Mise a jour des performances, jaquettes STORM GAMES WORLD, rotation de l'ecran, boutons tactiles agrandis et noms complets des plateformes.

## Deutsch (DE)
- **STORM GRAFX 1.6.8:** Leistungsverbesserungen, STORM GAMES WORLD Cover, stabiler Bildschirm-Drehungs-Viewport, groessere Tasten und vollstaendige Plattformnamen.

## Italiano (IT)
- **STORM GRAFX 1.6.8:** Miglioramenti delle prestazioni, copertine STORM GAMES WORLD, rotazione schermo stabile, tasti piu comodi e nomi completi delle piattaforme.

## Português (PT)
- **STORM GRAFX 1.6.8:** Melhorias de desempenho, capas STORM GAMES WORLD, rotacao de tela estavel, botoes maiores e nomes completos das plataformas.

## Bahasa Indonesia (ID)
- **STORM GRAFX 1.6.8:** Pembaruan performa, sampul STORM GAMES WORLD, rotasi layar stabil, ukuran tombol nyaman, dan nama platform lengkap.

## 日本語 (JA)
- **STORM GRAFX 1.6.8:** パフォーマンス改善、STORM GAMES WORLDカバー表示修正、画面回転時のビューポート安定化、ボタンサイズ最適化、プラットフォーム正式名称統一。

## 한국어 (KO)
- **STORM GRAFX 1.6.8:** 성능 최적화, STORM GAMES WORLD 커버 표시 수정, 화면 회전 뷰포트 안정화, 버튼 크기 개선 및 정식 플랫폼 명칭 적용.

## 简体中文 (ZH)
- **STORM GRAFX 1.6.8:** 性能优化、STORM GAMES WORLD封面加载修复、横竖屏旋转视口同步修复、触控按键尺寸优化以及完整平台名称统一。

## हिन्दी (HI)
- **STORM GRAFX 1.6.8:** प्रदर्शन सुधार, STORM GAMES WORLD कवर लोडिंग, स्क्रीन रोटेशन व्यूपोर्ट फिक्स, बड़े टच बटन और पूर्ण प्लेटफ़ॉर्म नाम।
# STORM GRAFX 1.6.7

## Русский (RU)
- исправлены кнопка II и ввод NEC PC-9821, расширены 3D-скины (>=90), унифицированы оверлеи и скрыта по умолчанию кнопка перевода с новой иконкой.

## English (EN)
- fixed Button II and NEC PC-9821 input, expanded dedicated 3D skins (>=90), unified non-overlapping overlays and Translate button defaults.

## Español (ES)
- Correcciones de plataformas, >=10 skins 3D por sistema, overlays sin solapamiento, perfiles STORM COMPILER unificados y botón de traducción oculto por defecto.

## Français (FR)
- Correctifs par plateforme, >=10 habillages 3D par système, overlays sans chevauchement, profils STORM COMPILER unifiés et bouton Traduire masqué par défaut.

## Deutsch (DE)
- Plattform-Korrekturen, >=10 3D-Skins pro System, überlappungsfreie Overlays, einheitliche STORM COMPILER Profile und standardmäßig ausgeblendete Übersetzen-Taste.

## Italiano (IT)
- Correzioni per piattaforma, >=10 skin 3D per sistema, overlay senza sovrapposizioni, profili STORM COMPILER unificati e tasto Traduci nascosto di default.

## Português (PT)
- Correções de plataforma, >=10 skins 3D por sistema, overlays sem sobreposição, perfis STORM COMPILER unificados e botão Traduzir oculto por padrão.

## Bahasa Indonesia (ID)
- Perbaikan platform, >=10 skin 3D per sistem, overlay tanpa tumpang tindih, profil STORM COMPILER terpadu, dan tombol Terjemahkan tersembunyi bawaan.

## 日本語 (JA)
- 各プラットフォーム修正、システム毎10種以上の3Dスキン、重なりのないオーバーレイ、統一STORM COMPILERプロファイル、翻訳ボタン標準非表示化を実装。

## 한국어 (KO)
- 플랫폼별 수정, 시스템당 10개 이상 3D 스킨, 겹침 없는 오버레이, 통합 STORM COMPILER 프로필 및 번역 버튼 기본 숨김 적용.

## 简体中文 (ZH)
- 各平台修复、每系统至少10款3D外观、无重叠按键布局、统一STORM COMPILER配置及默认隐藏翻译按钮。

## हिन्दी (HI)
- प्लेटफॉर्म सुधार, प्रति सिस्टम >=10 3D स्किन, बिना ओवरलैप ओवरले, एकीकृत STORM COMPILER प्रोफाइल और डिफ़ॉल्ट रूप से छिपा अनुवाद बटन।

---

# STORM GRAFX 1.6.5

## Русский (RU)
- **Производительность и стабильность NEC PC-9801 / PC-9821 / PC-6001 / PC-6601:** отключён дисковый автоснимок перемотки на каждый кадр, исправлены первый и повторный запуски NP2kai, ускорена эмуляция ARM64 и добавлен динамический пропуск кадров при перегрузке.
- **NEC PC-6001 / PC-6601 и PC-8801:** исправлен звук и загрузка кассет PC-6001, активирован режим PC-6601 (`VM66`), устранены искажения графики PC-8801, включено соотношение 4:3 для мониторов NEC PC и кнопка `START`.
- **Плавная ускоренная перемотка звука и мышь NEC:** добавлен алгоритм WSOLA без изменения высоты тона для 1.03x-4.0x, плавное затухание звука при обратной перемотке, точное кадровое время по частоте системы и плавный курсор с нулевой задержкой.

## English (EN)
- **NEC PC-9801 / PC-9821 / PC-6001 / PC-6601 Performance & Stability:** disabled per-frame disk rewind snapshots, fixed NP2kai first-launch and relaunch lifecycle, boosted ARM64 optimization, and added dynamic frame skip on frame overrun.
- **NEC PC-6001 / PC-6601 & PC-8801 Fixes:** fixed PC-6001 temp paths, tape boot deadlock, and audio sample count, enabled PC-6601 (`VM66`) auto-detection, fixed PC-8801 VRAM timing/reload glitches, 4:3 CRT aspect ratio, and `START` button mapping.
- **Smooth WSOLA Fast-Forward Audio & Zero-Lag Pointer:** added pitch-preserving WSOLA audio time-stretching for 1.03x-4.0x, clean rewind mute/fade, target-FPS frame pacing, and sub-pixel crosshair tracking.

## Español (ES)
- **Rendimiento y estabilidad en NEC PC-9801 / PC-9821 / PC-6001 / PC-6601:** desactivadas las capturas en disco por fotograma para rebobinado, corregido el ciclo de inicio de NP2kai, optimización ARM64 y salto dinámico de fotogramas.
- **Correcciones para NEC PC-6001 / PC-6601 y PC-8801:** corregido el audio y arranque de cinta en PC-6001, detección automática de PC-6601 (`VM66`), corrección gráfica de PC-8801, relación 4:3 CRT y botón `START`.
- **Audio WSOLA fluido en avance rápido y puntero sin latencia:** estiramiento temporal WSOLA sin cambio de tono (1.03x-4.0x), silencio limpio al rebobinar y seguimiento subpíxel del cursor.

## Français (FR)
- **Performance et stabilité NEC PC-9801 / PC-9821 / PC-6001 / PC-6601 :** désactivation des instantanés disque par image, correction du cycle de démarrage NP2kai, optimisation ARM64 et saut d'image dynamique.
- **Correctifs NEC PC-6001 / PC-6601 et PC-8801 :** audio et démarrage cassette PC-6001 corrigés, détection PC-6601 (`VM66`), correction VRAM PC-8801, ratio CRT 4:3 et bouton `START`.
- **Audio WSOLA fluide en avance rapide et pointeur sans latence :** étirement temporel WSOLA sans altération de hauteur (1.03x-4.0x), coupure douce au rembobinage et suivi sous-pixel du curseur.

## Deutsch (DE)
- **Leistung & Stabilität für NEC PC-9801 / PC-9821 / PC-6001 / PC-6601:** Disk-Snapshots pro Frame für Rückspulen deaktiviert, NP2kai-Startzyklus korrigiert, ARM64-Optimierung und dynamisches Frame-Skipping ergänzt.
- **NEC PC-6001 / PC-6601 & PC-8801 Verbesserungen:** PC-6001 Audio und Kassettenstart behoben, PC-6601 (`VM66`) erkannt, PC-8801 VRAM-Timing und Reload korrigiert, 4:3-CRT-Seitenverhältnis und `START`-Taste aktiviert.
- **Flüssiges WSOLA-Fast-Forward-Audio & verzögerungsfreier Zeiger:** Tonhöhen-erhaltendes WSOLA für 1.03x-4.0x, saubere Rückspul-Stummschaltung und Subpixel-Cursorverfolgung.

## Italiano (IT)
- **Prestazioni e stabilità NEC PC-9801 / PC-9821 / PC-6001 / PC-6601:** disattivati gli snapshot su disco per fotogramma, corretto il ciclo di avvio NP2kai, ottimizzazione ARM64 e frame skip dinamico.
- **Correzioni NEC PC-6001 / PC-6601 e PC-8801:** audio e avvio cassetta PC-6001 corretti, rilevamento PC-6601 (`VM66`), correzione grafica PC-8801, formato 4:3 CRT e pulsante `START`.
- **Audio WSOLA fluido in avanzamento rapido e puntatore senza ritardi:** time-stretching WSOLA a intonazione invariata (1.03x-4.0x), dissolvenza pulita in riavvolgimento e tracciamento sub-pixel del cursore.

## Português (Brasil) (PT-BR)
- **Desempenho e estabilidade NEC PC-9801 / PC-9821 / PC-6001 / PC-6601:** snapshots em disco por quadro desativados, ciclo de inicialização do NP2kai corrigido, otimização ARM64 e pulo dinâmico de quadros.
- **Correções NEC PC-6001 / PC-6601 e PC-8801:** áudio e boot de fita do PC-6001 corrigidos, detecção PC-6601 (`VM66`), correção de VRAM do PC-8801, proporção 4:3 CRT e botão `START`.
- **Áudio WSOLA suave em avanço rápido e ponteiro sem atraso:** time-stretching WSOLA com preservação de tom (1.03x-4.0x), mudo limpo ao retroceder e rastreamento subpixel do cursor.

## Bahasa Indonesia (ID)
- **Performa & Stabilitas NEC PC-9801 / PC-9821 / PC-6001 / PC-6601:** menonaktifkan snapshot disk per frame, memperbaiki siklus peluncuran NP2kai, optimasi ARM64, dan frame skip dinamis.
- **Perbaikan NEC PC-6001 / PC-6601 & PC-8801:** memperbaiki audio dan boot kaset PC-6001, deteksi otomatis PC-6601 (`VM66`), perbaikan VRAM PC-8801, rasio 4:3 CRT, dan tombol `START`.
- **Audio WSOLA Cepat Halus & Kursor Tanpa Jeda:** menambahkan time-stretching WSOLA tanpa ubah nada untuk 1.03x-4.0x, bisu halus saat mundur, dan pelacakan kursor sub-piksel.

## 日本語 (JA)
- **NEC PC-9801 / PC-9821 / PC-6001 / PC-6601 の性能・安定性向上:** 毎フレームのディスク巻き戻しスナップショットを無効化し、NP2kai の起動・再起動処理、ARM64 最適化、動的フレームスキップを改善しました。
- **NEC PC-6001 / PC-6601・PC-8801 修正:** PC-6001 の音声出力・テープ起動不具合を修正し、PC-6601 (`VM66`) 判定、PC-8801 の VRAM 描画と再読込、4:3 CRT アスペクト比、`START` ボタン表示に対応しました。
- **滑らかな WSOLA 早送り音声と低遅延ポインタ:** 1.03x-4.0x 向けのピッチ維持 WSOLA、巻き戻し時のクリーンなフェード処理、機種別目標 FPS 同期、サブピクセル精度のカーソル追従を実装しました。

## 한국어 (KO)
- **NEC PC-9801 / PC-9821 / PC-6001 / PC-6601 성능 및 안정성 개선:** 프레임별 디스크 되감기 스냅샷을 비활성화하고 NP2kai 초기 실행 및 재실행 안정화, ARM64 최적화, 동적 프레임 스킵을 적용했습니다.
- **NEC PC-6001 / PC-6601 및 PC-8801 수정:** PC-6001 오디오 및 테이프 부팅 오류 수정, PC-6601 (`VM66`) 자동 감지, PC-8801 VRAM 및 재실행 오류 수정, 4:3 CRT 화면비, `START` 버튼 표시를 지원합니다.
- **부드러운 WSOLA 빨리감기 오디오 및 무지연 포인터:** 1.03x-4.0x 피치 유지 WSOLA 타임 스트레칭, 되감기 음소거/페이드, 타겟 FPS 프레임 페이싱, 서브픽셀 커서 추적을 구현했습니다.

## 简体中文 (ZH-Hans)
- **NEC PC-9801 / PC-9821 / PC-6001 / PC-6601 性能与稳定性修复:** 禁用逐帧磁盘回溯快照，修复 NP2kai 首次与重复启动崩溃，强化 ARM64 编译优化并加入超帧动态跳帧。
- **NEC PC-6001 / PC-6601 与 PC-8801 修复:** 修复 PC-6001 临时路径、磁带引导卡死与音频采样计数，支持 PC-6601 (`VM66`) 自动识别，修复 PC-8801 显存时序与重载故障，启用 4:3 CRT 比例与 `START` 按键。
- **平滑 WSOLA 快进音频与零延迟指针:** 为 1.03x-4.0x 快进引入保持音调的 WSOLA 时间拉伸，完善倒带静音淡入淡出、目标帧率同步及亚像素准星跟踪。

## हिन्दी (HI)
- **NEC PC-9801 / PC-9821 / PC-6001 / PC-6601 प्रदर्शन और स्थिरता:** प्रति-फ्रेम डिस्क रिवाइंड स्नैपशॉट बंद किए गए, NP2kai प्रथम-लॉन्च और री-लॉन्च क्रैश ठीक किए गए, ARM64 अनुकूलन और डायनामिक फ्रेम स्किप जोड़ा गया।
- **NEC PC-6001 / PC-6601 और PC-8801 सुधार:** PC-6001 ऑडियो व टेप बूट ठीक किया गया, PC-6601 (`VM66`) ऑटो-डिटेक्शन, PC-8801 VRAM और रीलोड सुधार, 4:3 CRT अनुपात व `START` बटन जोड़ा गया।
- **स्मूथ WSOLA फास्ट-फॉरवर्ड ऑडियो और जीरो-लैग पॉइंटर:** 1.03x-4.0x के लिए पिच-सुरक्षित WSOLA टाइम-स्ट्रेचिंग, रिवाइंड म्यूट/फेड, लक्ष्य FPS सिंक और सब-पिक्सल कर्सर ट्रैकिंग लागू की गई।
---

# STORM GRAFX 1.6.4

## Русский (RU)
- **100% локализация обновлений (12 языков):** окно проверки обновлений, статусы загрузки и примечания к выпуску полностью переведены на все 12 поддерживаемых языков без пропусков и англицизмов.
- **Улучшения платформы и каталога SGW:** исправлена портретная раскладка DISC/D-Pad, автораспознавание 11 систем NEC и динамические счётчики SGW.

## English (EN)
- **100% Update UI & Release Notes Localization (12 Languages):** update checker dialogs, channel/mirror labels, and release notes are fully localized across all 12 supported languages.
- **Platform & SGW Store Enhancements:** portrait DISC vs D-Pad overlap fix, 11-platform NEC auto-discovery, and dynamic SGW counters.

## Español (ES)
- **Localización completa de actualizaciones (12 idiomas):** el cuadro de diálogo de actualizaciones, las fuentes de descarga y las notas de la versión están traducidos a los 12 idiomas compatibles.
- **Estabilidad y catálogo STORM GAMES WORLD:** mejoras en la detección automática de plataformas, actualización de contadores y coherencia visual.

## Français (FR)
- **Localisation complète des mises à jour (12 langues) :** la fenêtre de mise à jour, les sources de téléchargement et les notes de version couvrent désormais les 12 langues prises en charge.
- **Améliorations système et catalogue SGW :** détection automatique des plateformes et synchronisation fiable avec STORM GAMES WORLD.

## Deutsch (DE)
- **100 % Lokalisierung des Update-Dialogs (12 Sprachen):** Update-Prüfung, Download-Quellen und Versionshinweise sind vollständig in alle 12 unterstützten Sprachen übersetzt.
- **Plattform- und SGW-Katalogverbesserungen:** optimierte automatische Plattform-Erkennung und einheitliche UI-Darstellung.

## Italiano (IT)
- **Localizzazione completa degli aggiornamenti (12 lingue):** finestra di aggiornamento, selettori sorgente e note di rilascio tradotti in tutte le 12 lingue supportate.
- **Miglioramenti piattaforma e catalogo SGW:** rilevamento automatico migliorato e contatori sincronizzati con STORM GAMES WORLD.

## Português (Brasil) (PT-BR)
- **Localização total de atualizações (12 idiomas):** diálogo de atualização, canais e notas de lançamento completamente traduzidos nos 12 idiomas suportados.
- **Melhorias de plataforma e catálogo SGW:** detecção automática aprimorada e interface unificada no padrão STORM.

## Bahasa Indonesia (ID)
- **Lokalisasi penuh jendela pembaruan (12 bahasa):** dialog pemeriksaan pembaruan, sumber unduhan, dan catatan rilis diterjemahkan penuh untuk seluruh 12 bahasa.
- **Peningkatan platform & katalog SGW:** deteksi platform otomatis yang lebih akurat serta sinkronisasi katalog STORM GAMES WORLD.

## 日本語 (JA)
- **アップデート画面とリリースノートの12言語完全対応:** アプリ内更新ダイアログ、更新通知、リリースノートを対応する全12言語へ完全に翻訳しました。
- **プラットフォーム検出とSGWストア改善:** 自動プラットフォーム検出とSTORM GAMES WORLD連携の安定性を強化しました。

## 한국어 (KO)
- **업데이트 화면 및 릴리스 노트 12개 언어 100% 현지화:** 앱 내 업데이트 대화상자, 다운로드 소스 및 버전 안내를 지원되는 12개 언어 전체로 번역했습니다.
- **플랫폼 자동 감지 및 SGW 카탈로그 개선:** 자동 인식 정확도와 STORM GAMES WORLD 동기화 일관성을 강화했습니다.

## 简体中文 (ZH-Hans)
- **更新界面与发布说明 12 种语言 100% 本地化:** 应用内更新弹窗、更新源选择及版本说明已完整翻译并覆盖全部 12 种支持语言。
- **平台识别与 SGW 商店改进:** 优化自动平台识别与 STORM GAMES WORLD 目录计数同步。

## हिन्दी (HI)
- **अपडेट विंडो और रिलीज नोट्स का 12 भाषाओं में 100% अनुवाद:** ऐप अपडेट संवाद, स्रोत चयन और संस्करण विवरण सभी 12 समर्थित भाषाओं में पूरी तरह अनूदित किए गए हैं।
- **प्लेटफ़ॉर्म पहचान और SGW सुधार:** ऑटो-डिटेक्शन और STORM GAMES WORLD कैटलॉग सिंक को और बेहतर बनाया गया है।
---

# STORM GRAFX 1.4.0

---

## Русский

Крупное графическое обновление **STORM GRAFX 1.4.0** - художественные рамки (безлы) для всех 11 систем NEC, полноценная интеграция официальных шейдеров RetroArch через `liblibrashader.so` (Android) и движок SkSL (Windows), многопроходный редактор цепочки шейдеров с живыми параметрами и точное выравнивание экрана под вырезы рамок на OpenGL ES 3.

### Что нового в 1.4.0
- **Художественные рамки NEC (32 встроенных варианта + свой PNG/CFG):** добавлены 32 тематические рамки с оформлением боковых панелей, студийных корпусов, японских изданий и ЭЛТ-мониторов для всех 11 систем NEC, импорт пользовательских изображений `.png`/`.webp` и пресетов RetroArch `.cfg`, а также автоматическая подгонка для портретной и альбомной ориентации.
- **Официальные шейдеры RetroArch (`dot.glsl` + 34 пресета + `.glsl`/`.glslp`/`.slang`/`.slangp`):** встроенная поддержка `dot.glsl` и 34 готовых пресетов RetroArch, конвертер GLSL в Slang `#version 450`, многопроходный редактор цепочки шейдеров с настройкой параметров в реальном времени и нативное ускорение через `liblibrashader.so` на Android и SkSL на Windows.
- **Дисплейный шейдер GLES3 и точное выравнивание экрана:** переработан конвейер OpenGL ES 3 для корректного рендеринга шейдеров поверх кадра и точного совмещения области вывода игры с вырезом активной рамки или 3D-корпуса.

---

## English

Major visual and shader update **STORM GRAFX 1.4.0** - artistic NEC bezels across all 11 systems, full official RetroArch shader integration powered by `liblibrashader.so` (Android) and SkSL (Windows), a live multi-pass Shader Chain Editor, and GLES3 display shader alignment with bezel screen cutouts.

### Highlights of 1.4.0
- **Artistic NEC Bezels (32 Variants + Custom PNG/CFG Import):** Added 32 curated bezels across all 11 NEC consoles and computers (Side Art, Hardware Studio, JP Edition, CRT Monitor), custom `.png`/`.webp` and RetroArch `.cfg` bezel import, and automatic portrait/landscape viewport fit.
- **Official RetroArch Shaders (`dot.glsl` + 34 Presets + `.glsl`/`.glslp`/`.slang`/`.slangp`):** Integrated `dot.glsl` and 34 shader presets, automatic GLSL-to-Slang `#version 450` transpilation, a multi-pass Shader Chain Editor with live `#pragma parameter` sliders, and native execution via `liblibrashader.so` on Android and SkSL on Windows.
- **GLES3 Display Shader & Viewport Cutout Alignment:** Upgraded the OpenGL ES 3 display shader pipeline for crisp shader presentation and pixel-accurate viewport alignment inside active bezel or 3D shell cutouts.

---

## Deutsch

Großes Grafik- und Shader-Update **STORM GRAFX 1.4.0** - künstlerische NEC-Rahmen (Bezels) für alle 11 Systeme, vollständige Integration offizieller RetroArch-Shader über `liblibrashader.so` (Android) und SkSL (Windows), ein Multi-Pass-Shader-Ketten-Editor sowie präzise GLES3-Viewport-Ausrichtung auf Rahmenausschnitte.

### Neuerungen in 1.4.0
- **Künstlerische NEC-Rahmen (32 Varianten + PNG/CFG-Import):** 32 kuratierte Rahmen für alle 11 NEC-Systeme (Side Art, Hardware-Studio, JP-Edition, CRT-Monitor), Import eigener `.png`/`.webp`-Bilder sowie RetroArch-`.cfg`-Layouts und automatische Anpassung für Hoch- und Querformat.
- **Offizielle RetroArch-Shader (`dot.glsl` + 34 Presets + `.glsl`/`.glslp`/`.slang`/`.slangp`):** Unterstützung für `dot.glsl` und 34 Presets, automatische GLSL-zu-Slang-Konvertierung (`#version 450`), Multi-Pass-Shader-Ketten-Editor mit Live-Parametern sowie Ausführung über `liblibrashader.so` auf Android und SkSL unter Windows.
- **GLES3-Display-Shader & Ausschnitt-Ausrichtung:** Verbesserte OpenGL-ES-3-Darstellungspipeline für exaktes Einpassen des Spielbildes in den Ausschnitt des gewählten Rahmens oder 3D-Gehäuses.

---

## Español

Gran actualización visual y de shaders **STORM GRAFX 1.4.0** - marcos artísticos NEC para los 11 sistemas, integración completa de shaders oficiales de RetroArch con `liblibrashader.so` (Android) y SkSL (Windows), editor multipaso de cadenas de shaders y alineación precisa del viewport GLES3 con el recorte del marco.

### Novedades en 1.4.0
- **Marcos artísticos NEC (32 variantes + importación PNG/CFG):** 32 marcos diseñados para las 11 consolas y ordenadores NEC (Arte lateral, Estudio de hardware, Edición JP, Monitor CRT), importación personalizada de `.png`/`.webp` y `.cfg` de RetroArch, y ajuste automático vertical/horizontal.
- **Shaders oficiales de RetroArch (`dot.glsl` + 34 preajustes + `.glsl`/`.glslp`/`.slang`/`.slangp`):** Soporte integrado para `dot.glsl` y 34 preajustes, conversión automática de GLSL a Slang `#version 450`, editor multipaso con parámetros en vivo y ejecución mediante `liblibrashader.so` en Android y SkSL en Windows.
- **Shader de pantalla GLES3 y alineación de recorte:** Canalización OpenGL ES 3 mejorada para alinear con precisión el área de juego dentro del recorte del marco o carcasa 3D activa.

---

## Français

Mise à jour graphique majeure **STORM GRAFX 1.4.0** - bordures artistiques NEC pour les 11 systèmes, intégration complète des shaders officiels RetroArch via `liblibrashader.so` (Android) et SkSL (Windows), éditeur multipasse de chaîne de shaders et alignement précis du rendu GLES3 dans la découpe de bordure.

### Nouveautés de 1.4.0
- **Bordures artistiques NEC (32 variantes + import PNG/CFG) :** 32 bordures dédiées aux 11 consoles et ordinateurs NEC (Art latéral, Studio matériel, Édition JP, Moniteur CRT), import d'images `.png`/`.webp` et de fichiers RetroArch `.cfg`, avec adaptation automatique portrait/paysage.
- **Shaders officiels RetroArch (`dot.glsl` + 34 préréglages + `.glsl`/`.glslp`/`.slang`/`.slangp`) :** Prise en charge de `dot.glsl` et de 34 préréglages, conversion GLSL vers Slang `#version 450`, éditeur multipasse avec réglages en direct et exécution native via `liblibrashader.so` sur Android et SkSL sous Windows.
- **Shader d'affichage GLES3 et alignement d'écran :** Pipeline OpenGL ES 3 affiné pour caler exactement la zone de jeu dans l'ouverture de la bordure ou de la coque 3D active.

---

## Italiano

Importante aggiornamento grafico **STORM GRAFX 1.4.0** - cornici artistiche NEC per tutti gli 11 sistemi, integrazione completa degli shader ufficiali RetroArch tramite `liblibrashader.so` (Android) e motore SkSL (Windows), editor multi-passaggio per catene di shader e allineamento preciso del viewport GLES3.

### Novità in 1.4.0
- **Cornici artistiche NEC (32 varianti + importazione PNG/CFG):** 32 cornici dedicate per tutti gli 11 sistemi NEC (Arte laterale, Studio hardware, Edizione JP, Monitor CRT), importazione personalizzata di file `.png`/`.webp` e `.cfg` RetroArch con adattamento automatico verticale/orizzontale.
- **Shader ufficiali RetroArch (`dot.glsl` + 34 preset + `.glsl`/`.glslp`/`.slang`/`.slangp`):** Supporto integrato per `dot.glsl` e 34 preset, conversione automatica da GLSL a Slang `#version 450`, editor multi-passaggio con parametri in tempo reale ed esecuzione tramite `liblibrashader.so` su Android e SkSL su Windows.
- **Shader di visualizzazione GLES3 e allineamento ritaglio:** Pipeline OpenGL ES 3 perfezionata per allineare con precisione la finestra di gioco all'interno del ritaglio della cornice o scocca 3D.

---

## Português

Grande atualização visual e de shaders **STORM GRAFX 1.4.0** - molduras artísticas NEC para todos os 11 sistemas, integração completa dos shaders oficiais do RetroArch via `liblibrashader.so` (Android) e SkSL (Windows), editor multipasse de cadeia de shaders e alinhamento exato de recorte no GLES3.

### Destaques da 1.4.0
- **Molduras artísticas NEC (32 variantes + importação PNG/CFG):** 32 molduras exclusivas para os 11 consoles e computadores NEC (Arte lateral, Estúdio de hardware, Edição JP, Monitor CRT), importação personalizada de `.png`/`.webp` e `.cfg` do RetroArch e ajuste automático retrato/paisagem.
- **Shaders oficiais do RetroArch (`dot.glsl` + 34 predefinições + `.glsl`/`.glslp`/`.slang`/`.slangp`):** Suporte integrado ao `dot.glsl` e a 34 predefinições, transpilação automática GLSL para Slang `#version 450`, editor multipasse com sliders em tempo real e execução via `liblibrashader.so` no Android e SkSL no Windows.
- **Shader de exibição GLES3 e alinhamento do recorte:** Pipeline OpenGL ES 3 aprimorado para encaixar com precisão a área do jogo na janela da moldura ou carcaça 3D ativa.

---

## 日本語

大型ビジュアル＆シェーダーアップデート **STORM GRAFX 1.4.0** - 全11機種のNECシステム向けアートベゼル、`liblibrashader.so` (Android) および SkSL (Windows) による公式RetroArchシェーダー統合、マルチパス対応シェーダーチェーンエディタ、ベゼル開口部に合わせたGLES3表示シェーダーの精密整列を搭載しました。

### 1.4.0 の主な新機能
- **NEC アートベゼル (32種類 + PNG/CFG インポート):** 全11機種のNEC家庭用機・レトロPCに対応した32種類のベゼル (サイドアート、ハードウェアスタジオ、日本版エディション、CRTモニター)、カスタム `.png`/`.webp` および RetroArch `.cfg` の読み込み、縦横画面の自動フィットに対応しました。
- **公式 RetroArch シェーダー (`dot.glsl` + 34プリセット + `.glsl`/`.glslp`/`.slang`/`.slangp`):** `dot.glsl` と34種のプリセットを収録し、GLSL から Slang `#version 450` への自動変換、リアルタイムパラメータ調整付きマルチパスエディタ、Android の `liblibrashader.so` および Windows の SkSL エンジンによる描画を実現しました。
- **GLES3 表示シェーダーと開口部アライメント:** OpenGL ES 3 表示パイプラインを刷新し、ベゼルや3Dシェルの表示枠に合わせてゲーム画面を正確に配置します。

---

## 简体中文

重磅画面与着色器更新 **STORM GRAFX 1.4.0** - 覆盖全部 11 款 NEC 平台的艺术边框、基于 `liblibrashader.so` (Android) 与 SkSL 引擎 (Windows) 的官方 RetroArch 着色器完整支持、实时多通道着色器链编辑器，以及针对边框挖空的 GLES3 视口精确对齐。

### 1.4.0 主要更新
- **NEC 艺术边框 (32 款预设 + 自定义 PNG/CFG 导入)：** 为全部 11 款 NEC 主机与电脑新增 32 款精美边框（经典侧绘、硬件工作室、日版限定、CRT 显示器），支持导入自定义 `.png`/`.webp` 图片及 RetroArch `.cfg` 配置，并自动适配竖屏与横屏比例。
- **官方 RetroArch 着色器 (`dot.glsl` + 34 款预设 + `.glsl`/`.glslp`/`.slang`/`.slangp`)：** 内置 `dot.glsl` 与 34 款精选预设，支持 GLSL 自动转译为 `#version 450` Slang、可实时调参的多通道着色器链编辑器，以及 Android 端 `liblibrashader.so` 与 Windows 端 SkSL 原生渲染。
- **GLES3 显示着色器与视口挖空对齐：** 优化 OpenGL ES 3 显示管线，实现着色器叠加渲染及游戏画面与边框/3D 外壳窗口的像素级精准对齐。

---

## 한국어

대규모 그래픽 및 셰이더 업데이트 **STORM GRAFX 1.4.0** - 11종 모든 NEC 시스템용 아트워크 베젤, `liblibrashader.so` (Android) 및 SkSL (Windows) 기반 공식 RetroArch 셰이더 완전 통합, 멀티패스 셰이더 체인 편집기, 베젤 화면 컷아웃에 맞춘 정밀 GLES3 뷰포트 정렬을 제공합니다.

### 1.4.0 주요 변경 사항
- **NEC 아트워크 베젤 (32종 + 사용자 PNG/CFG 가져오기):** 전체 11종 NEC 콘솔과 컴퓨터용 베젤 32종(사이드 아트, 하드웨어 스튜디오, 일본판 에디션, CRT 모니터), 사용자 정의 `.png`/`.webp` 및 RetroArch `.cfg` 가져오기, 세로/가로 화면 자동 맞춤을 지원합니다.
- **공식 RetroArch 셰이더 (`dot.glsl` + 34개 프리셋 + `.glsl`/`.glslp`/`.slang`/`.slangp`):** `dot.glsl` 및 34개 프리셋 탑재, GLSL에서 Slang `#version 450` 자동 변환, 실시간 파라미터 슬라이더가 포함된 멀티패스 셰이더 체인 편집기, Android `liblibrashader.so` 및 Windows SkSL 엔진 실행을 지원합니다.
- **GLES3 디스플레이 셰이더 및 컷아웃 정렬:** OpenGL ES 3 디스플레이 파이프라인을 개선하여 활성 베젤 또는 3D 셸의 화면 영역에 게임 뷰포트를 정밀하게 맞춥니다.

---

## हिन्दी

बड़ा विज़ुअल और शेडर अपडेट **STORM GRAFX 1.4.0** - सभी 11 NEC सिस्टम के लिए आर्टिस्टिक बेज़ल, `liblibrashader.so` (Android) और SkSL (Windows) के माध्यम से आधिकारिक RetroArch शेडर एकीकरण, मल्टी-पास शेडर चेन एडिटर और बेज़ल कटआउट के अनुरूप सटीक GLES3 व्यूपोर्ट संरेखण।

### 1.4.0 की मुख्य विशेषताएँ
- **आर्टिस्टिक NEC बेज़ल (32 वेरिएंट + कस्टम PNG/CFG इम्पोर्ट):** सभी 11 NEC कंसोल और कंप्यूटर के लिए 32 क्यूरेटेड बेज़ल (साइड आर्ट, हार्डवेयर स्टूडियो, JP संस्करण, CRT मॉनिटर), कस्टम `.png`/`.webp` व RetroArch `.cfg` इम्पोर्ट और स्वचालित पोर्ट्रेट/लैंडस्केप स्क्रीन फिट।
- **आधिकारिक RetroArch शेडर (`dot.glsl` + 34 प्रीसेट + `.glsl`/`.glslp`/`.slang`/`.slangp`):** `dot.glsl` और 34 प्रीसेट, GLSL से Slang `#version 450` ऑटो-कन्वर्टर, लाइव पैरामीटर स्लाइडर के साथ मल्टी-पास शेडर चेन एडिटर तथा Android पर `liblibrashader.so` और Windows पर SkSL रेंडरिंग।
- **GLES3 डिस्प्ले शेडर और व्यूपोर्ट कटआउट संरेखण:** सक्रिय बेज़ल या 3D शेल के कटआउट के भीतर गेम स्क्रीन को सटीकता से फिट करने के लिए OpenGL ES 3 डिस्प्ले पाइपलाइन का उन्नयन।
