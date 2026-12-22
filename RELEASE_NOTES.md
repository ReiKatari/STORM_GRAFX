# STORM GRAFX 1.10.14 - Release Notes

## English (en)
- Block 26 unification and polish (E323-E329): unified STORM GAMES WORLD to the exact 3-dropdown STORM DREAM layout (removed inline Translations/Updates options, moved 3 StormIconDropdown calls and StormBottomBackBar into StormGamesWorldScreen.kt), replaced storage permission dialog with dark `StormModalDialog`, replaced `.readBytes()` in `RomRepository.kt` with bounded 8 MB stream reads, and renamed `.part` payload before inspection in `RomFileReplacementManager.kt`. Clean Windows native core ABI rebuild for E319 Stereo Panorama DSP (`kDelayBufferSize` 64 -> 512).
- Preserves all 1.10.13 Block 25 fixes (E318-E322): bounded Update Dialog, upgraded dual-tap Haas Stereo Panorama DSP, first-launch dark storage permission prompt for `/storage/emulated/0/STORM GRAFX/`, and Controls-only FF/Rewind speed settings.

## Русский (ru)
- Унификация и полировка блока 26 (E323-E329): каталог STORM GAMES WORLD приведен к единому 3-списковому макету STORM DREAM (убраны пункты «Переводы» и «Обновления», 3 `StormIconDropdown` и `StormBottomBackBar` вынесены прямо в `StormGamesWorldScreen.kt`), диалог доступа к памяти переведен на темный `StormModalDialog`, вызовы `.readBytes()` в `RomRepository.kt` заменены на потоковое чтение до 8 МБ, а `.part` переименовывается до проверки в `RomFileReplacementManager.kt`. Чистая пересборка ABI нативного ядра Windows для E319 (`kDelayBufferSize` 64 -> 512).
- Сохранены все исправления 1.10.13 блока 25 (E318-E322): корректная разметка окна обновлений, усиленная двухступенчатая стереопанорама Хааса, темный запрос доступа к `/storage/emulated/0/STORM GRAFX/` и перенос скоростей ускорения и перемотки в «Управление и геймпады».

## Español (es)
- Bloque 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. Incluye todas las correcciones de 1.10.13 (E318-E322).

## Français (fr)
- Bloc 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. Inclut tous les correctifs de 1.10.13 (E318-E322).

## Deutsch (de)
- Block 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. Inklusive aller Korrekturen aus 1.10.13 (E318-E322).

## Italiano (it)
- Blocco 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. Incluse tutte le correzioni di 1.10.13 (E318-E322).

## Português (pt-BR)
- Bloco 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. Inclui todas as correções de 1.10.13 (E318-E322).

## Bahasa Indonesia (id)
- Blok 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. Termasuk seluruh perbaikan 1.10.13 (E318-E322).

## 日本語 (ja)
- ブロック 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. 1.10.13 の全修正 (E318-E322) を収録。

## 한국어 (ko)
- 블록 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. 1.10.13 전체 수정 사항 (E318-E322) 포함.

## 简体中文 (zh-Hans)
- 模块 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. 包含 1.10.13 的全部修复 (E318-E322)。

## हिन्दी (hi)
- ब्लॉक 26 (E323-E329): SGW 3 dropdowns (DREAM parity), StormModalDialog storage prompt, bounded streaming ROM I/O, .part rename, clean E319 ABI rebuild. 1.10.13 के सभी सुधारों (E318-E322) सहित।
