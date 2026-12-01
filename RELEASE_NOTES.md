# STORM GRAFX 1.0.1

---

## Русский

Сервисный и интерфейсный релиз **STORM GRAFX 1.0.1** - полное выравнивание интерфейса Android и Windows x64 с эталоном **STORM DS**, исправление загрузки образов `.chd` и полный вывод названий систем и регионов.

### Что нового в 1.0.1
- **Загрузка и проверка `.chd` и дисковых образов NEC:** исправлена проверка сигнатуры CHD (`MComprHD`), расширена потоковая загрузка крупных образов до 4 ГБ без переполнения памяти, добавлен разбор локализованного размера каталога (`370,22 МБ`) и передача подсказки платформы при установке с **STORM GAMES WORLD**.
- **Полные названия всех 11 систем NEC и регионов (без сокращений):** в каталоге **STORM GAMES WORLD**, библиотеке, карточках, настройках, оверлеях и скинах теперь всегда выводятся полные названия (`NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`..`NEC PC-9821`) и полные переведённые названия регионов на всех 11 языках.
- **Полный паритет дизайна 1:1 с STORM DS (Android и Windows x64):** разделены ряды фильтров статуса и региона в каталоге, исправлена подсветка вкладок платформ, приведены к единому стилю карточки настроек, диалоги выбора (`StormDsDialogScaffold`), экраны RetroAchievements (`Softcore` и `Hardcore 2x`), меню паузы и редактор раскладок.
- **28 исправлений JNI и реальный IPS/UPS/BPS-патчинг:** устранены все расхождения сигнатур между Kotlin (`NativeCore`) и нативным C++-ядром, реализовано реальное наложение патчей переводов через `storm_grafx_apply_patch_buffer`.

---

## English

Service and UI parity update **STORM GRAFX 1.0.1** - full 1:1 **STORM DS** UI alignment across Android and Windows x64, `.chd` download validation fixes, and full platform and region names everywhere.

### Highlights of 1.0.1
- **NEC `.chd` & Large Disc Image Download Fix:** Fixed CHD (`MComprHD`) magic verification, added streaming downloads up to 4 GiB without memory spikes, fixed localized catalog size parsing (e.g. `370,22 МБ`), and preserved platform hints during **STORM GAMES WORLD** installation.
- **Full Platform & Localized Region Names Everywhere:** Removed abbreviated platform badges (`TG16`, `TGCD`, `SGFX`, `TE`) in favor of full names (`NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`..`NEC PC-9821`) and full localized region names across all 11 languages.
- **1:1 STORM DS UI Parity (Android & Windows x64):** Split status and region filter rows in the STORM GAMES WORLD catalog, fixed platform tab highlight state, unified settings cards, modal dialogs (`StormDsDialogScaffold`), RetroAchievements screens (`Softcore` and `Hardcore 2x`), pause menu, and layout editor.
- **28 JNI Signature Fixes & Real Soft-Patching:** Resolved all Kotlin-to-native JNI mismatches and wired real `.ips`/`.ups`/`.bps` soft-patching through `storm_grafx_apply_patch_buffer`.

---

## Deutsch

Wartungs- und UI-Update **STORM GRAFX 1.0.1** - vollständige 1:1-Angleichung an **STORM DS** auf Android und Windows x64, korrigierte `.chd`-Prüfung und ungekürzte Plattform- und Regionsnamen.

### Neuerungen in 1.0.1
- **Korrektur für `.chd`-Downloads und große CD-Images:** Gültigkeitsprüfung über den `MComprHD`-Header behoben, Streaming-Downloads bis 4 GiB abgesichert und lokalisierte Größenangaben im **STORM GAMES WORLD**-Katalog korrekt verarbeitet.
- **Vollständige NEC-Plattform- und Regionsnamen:** Statt Abkürzungen (`TG16`, `TGCD`, `SGFX`, `TE`) erscheinen überall die vollständigen Namen (`NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`..`NEC PC-9821`) sowie vollständige Regionen in allen 11 Sprachen.
- **1:1-STORM-DS-Designparität (Android & Windows x64):** Getrennte Filterzeilen für Status und Region im Katalog, korrigierte Tab-Markierung, einheitliche Einstellungs-Karten, Dialoge und RetroAchievements-Ansichten (`Softcore` und `Hardcore 2x`).
- **28 JNI-Korrekturen & IPS/UPS/BPS-Softpatching:** Alle Kotlin/C++-JNI-Signaturen abgeglichen und natives Soft-Patching über `storm_grafx_apply_patch_buffer` aktiviert.

---

## Español

Actualización **STORM GRAFX 1.0.1** - paridad visual completa 1:1 con **STORM DS** en Android y Windows x64, corrección de descargas `.chd` y nombres completos de plataformas y regiones.

### Novedades en 1.0.1
- **Corrección de descargas `.chd` e imágenes de disco:** Validación correcta de cabecera CHD (`MComprHD`), descargas por flujo de hasta 4 GiB sin desbordamientos de memoria y análisis correcto de tamaños localizados en **STORM GAMES WORLD**.
- **Nombres completos de las 11 plataformas NEC y regiones:** Se eliminan siglas (`TG16`, `TGCD`, `SGFX`, `TE`) para mostrar siempre los nombres completos (`NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`..`NEC PC-9821`) y regiones traducidas en los 11 idiomas.
- **Paridad de diseño 1:1 con STORM DS (Android y Windows x64):** Filas separadas de filtro por estado y región en el catálogo, corrección del resaltado de pestañas y unificación de ajustes, diálogos y pantallas de RetroAchievements (`Softcore` y `Hardcore 2x`).
- **28 correcciones JNI y parcheo IPS/UPS/BPS:** Alineadas todas las firmas entre Kotlin y C++ junto con parcheo real mediante `storm_grafx_apply_patch_buffer`.

---

## Français

Mise à jour **STORM GRAFX 1.0.1** - alignement complet 1:1 avec **STORM DS** sur Android et Windows x64, correction du téléchargement `.chd` et affichage complet des plateformes et régions.

### Nouveautés de 1.0.1
- **Correction des téléchargements `.chd` et images CD :** Vérification fiable de l'en-tête CHD (`MComprHD`), téléchargement en flux jusqu'à 4 Gio et lecture correcte des tailles localisées dans **STORM GAMES WORLD**.
- **Noms complets des 11 plateformes NEC et régions :** Fin des abréviations (`TG16`, `TGCD`, `SGFX`, `TE`) au profit des noms complets (`NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`..`NEC PC-9821`) et des régions traduites dans les 11 langues.
- **Parité d'interface 1:1 avec STORM DS (Android et Windows x64) :** Séparation des filtres d'état et de région dans le catalogue, correction de la surbrillance d'onglet et harmonisation des paramètres, fenêtres et écrans RetroAchievements (`Softcore` et `Hardcore 2x`).
- **28 corrections JNI et patchs IPS/UPS/BPS :** Toutes les signatures Kotlin/C++ alignées avec application réelle des patchs via `storm_grafx_apply_patch_buffer`.

---

## Italiano

Aggiornamento **STORM GRAFX 1.0.1** - parità grafica completa 1:1 con **STORM DS** su Android e Windows x64, correzione dei download `.chd` e nomi completi per piattaforme e regioni.

### Novità della 1.0.1
- **Correzione download e verifica `.chd`:** Riconoscimento diretto dell'header CHD (`MComprHD`), streaming sicuro fino a 4 GiB senza errori di memoria e lettura corretta delle dimensioni localizzate su **STORM GAMES WORLD**.
- **Nomi completi per tutte le 11 piattaforme NEC e regioni:** Nomi estesi (`NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`..`NEC PC-9821`) e regioni complete localizzate in tutte le 11 lingue.
- **Parità UI 1:1 con STORM DS (Android e Windows x64):** Filtri stato e regione separati nel catalogo, correzione evidenziazione schede, impostazioni uniformi, modali e schermate RetroAchievements (`Softcore` e `Hardcore 2x`).
- **28 correzioni JNI e soft-patch IPS/UPS/BPS:** Allineate tutte le firme Kotlin/C++ e attivato il patching nativo tramite `storm_grafx_apply_patch_buffer`.

---

## Português

Atualização **STORM GRAFX 1.0.1** - alinhamento visual 1:1 com o **STORM DS** no Android e Windows x64, correção na validação de downloads `.chd` e nomes completos de plataformas e regiões.

### Destaques da 1.0.1
- **Correção de download e verificação `.chd`:** Validação correta de assinatura CHD (`MComprHD`), downloads em streaming até 4 GiB sem estouro de memória e leitura correta dos tamanhos no catálogo **STORM GAMES WORLD**.
- **Nomes completos das 11 plataformas NEC e regiões:** Substituição de siglas (`TG16`, `TGCD`, `SGFX`, `TE`) pelos nomes completos (`NEC TurboGrafx-16`, `NEC TurboGrafx-CD`, `NEC SuperGrafx`, `NEC TurboExpress`, `NEC PC-FX`, `NEC PC-6001`..`NEC PC-9821`) e regiões completas nos 11 idiomas.
- **Paridade 1:1 com STORM DS (Android e Windows x64):** Linhas separadas para filtro de status e região no catálogo, correção do destaque da aba selecionada e padronização de configurações, diálogos e telas de RetroAchievements (`Softcore` e `Hardcore 2x`).
- **28 correções de JNI e soft-patch IPS/UPS/BPS:** Todas as assinaturas Kotlin/C++ corrigidas e aplicação real de patches via `storm_grafx_apply_patch_buffer`.

---

## 日本語

**STORM GRAFX 1.0.1** アップデート - Android と Windows x64 全体での **STORM DS** 1:1 UI 完全統一、`.chd` ダウンロード検証の修正、機種名・リージョン名のフル表示対応を行いました。

### 1.0.1 の変更点
- **`.chd` および大型ディスクイメージのダウンロード修正:** CHD (`MComprHD`) ヘッダー検証を修正し、最大 4 GiB のストリーミングダウンロードと **STORM GAMES WORLD** のサイズ表記解析に対応しました。
- **全 11 種類の NEC 機種名とリージョン名のフル表示:** 略称 (`TG16` / `TGCD` / `SGFX` / `TE`) を廃止し、`NEC TurboGrafx-16` 〜 `NEC PC-9821` の正式名称と 11 言語の完全なリージョン名を表示します。
- **STORM DS との 1:1 UI 統一 (Android / Windows x64):** カタログのステータス行とリージョン行の分離、タブ強調表示の修正、設定画面・ダイアログ・RetroAchievements (`Softcore` / `Hardcore 2x`) のデザインを統一しました。
- **28 箇所の JNI 修正と IPS/UPS/BPS パッチ適用:** Kotlin と C++ コアの JNI 不整合をすべて解消し、`storm_grafx_apply_patch_buffer` による実パッチ処理を実装しました。

---

## 简体中文

**STORM GRAFX 1.0.1** 更新 - 在 Android 与 Windows x64 端实现与 **STORM DS** 的 1:1 界面对齐，修复 `.chd` 下载校验，并在全界面显示完整的 NEC 平台与区域名称。

### 1.0.1 更新内容
- **修复 `.chd` 与大镜像下载校验:** 修复 CHD (`MComprHD`) 文件头识别，支持最高 4 GiB 流式下载而无内存溢出，并正确解析 **STORM GAMES WORLD** 目录中的本地化文件大小。
- **完整显示全部 11 款 NEC 平台与区域名称:** 取消 `TG16`、`TGCD`、`SGFX`、`TE` 等缩写，统一显示完整名称 (`NEC TurboGrafx-16` 至 `NEC PC-9821`) 及 11 种语言的完整区域名称。
- **1:1 对齐 STORM DS 界面 (Android 与 Windows x64):** 拆分目录状态与区域筛选栏，修复平台标签高亮异常，统一设置卡片、弹窗及 RetroAchievements (`Softcore` 与 `Hardcore 2x`) 视图。
- **28 处 JNI 修复与 IPS/UPS/BPS 补丁:** 修复全部 Kotlin 与 C++ 原生核心的 JNI 签名不匹配，并接通 `storm_grafx_apply_patch_buffer` 实时补丁功能。

---

## 한국어

**STORM GRAFX 1.0.1** 업데이트 - Android 및 Windows x64 전반의 **STORM DS** 1:1 UI 통일, `.chd` 다운로드 검증 수정, 전체 NEC 플랫폼 및 지역 이름 완전 표기를 적용했습니다.

### 1.0.1 주요 변경 사항
- **`.chd` 및 대용량 디스크 이미지 다운로드 수정:** CHD (`MComprHD`) 매직 헤더 검증을 수정하고 최대 4 GiB 스트리밍 다운로드와 **STORM GAMES WORLD** 카탈로그 용량 파싱을 지원합니다.
- **11종 NEC 플랫폼 및 지역 이름 전체 표기:** 약어(`TG16`, `TGCD`, `SGFX`, `TE`)를 제거하고 `NEC TurboGrafx-16` ~ `NEC PC-9821` 전체 이름과 11개 언어의 완전한 지역명을 표시합니다.
- **STORM DS와 1:1 UI 통일 (Android 및 Windows x64):** 카탈로그 상태/지역 필터 줄 분리, 탭 강조 오류 수정, 설정 화면·대화 상자·RetroAchievements (`Softcore` 및 `Hardcore 2x`) UI를 통일했습니다.
- **28개 JNI 시그니처 수정 및 IPS/UPS/BPS 패치:** Kotlin과 C++ 네이티브 코어 간 모든 JNI 불일치를 수정하고 `storm_grafx_apply_patch_buffer` 패치 적용을 구현했습니다.

---

## हिन्दी

**STORM GRAFX 1.0.1** अपडेट - Android और Windows x64 पर **STORM DS** के साथ 1:1 UI समानता, `.chd` डाउनलोड सत्यापन सुधार और सभी प्लेटफ़ॉर्म व क्षेत्रों के पूरे नाम जोड़े गए हैं।

### 1.0.1 की मुख्य बातें
- **`.chd` और डिस्क इमेज डाउनलोड सुधार:** CHD (`MComprHD`) हेडर सत्यापन ठीक किया गया, 4 GiB तक सुरक्षित स्ट्रीमिंग डाउनलोड और **STORM GAMES WORLD** में आकार पार्सिंग जोड़ी गई।
- **सभी 11 NEC प्लेटफ़ॉर्म और क्षेत्रों के पूरे नाम:** `TG16`, `TGCD`, `SGFX`, `TE` जैसे संक्षिप्त नाम हटाकर `NEC TurboGrafx-16` से `NEC PC-9821` तक पूरे नाम और 11 भाषाओं में पूरे क्षेत्र के नाम दिखाए गए हैं।
- **STORM DS के समान 1:1 UI (Android और Windows x64):** कैटलॉग में स्थिति और क्षेत्र फ़िल्टर पंक्तियाँ अलग की गईं, टैब हाइलाइट बग ठीक किया गया और सेटिंग्स, डायलॉग व RetroAchievements (`Softcore` और `Hardcore 2x`) एकरूप किए गए।
- **28 JNI सुधार और IPS/UPS/BPS पैचिंग:** Kotlin और C++ नेटिव कोर के सभी JNI बेमेल ठीक किए गए और `storm_grafx_apply_patch_buffer` से वास्तविक पैचिंग जोड़ी गई।
