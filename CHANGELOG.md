# Changelog

All notable changes to this project will be documented in this file.

## [1.5.8] - 2026-12-29
- Added: shared rating capsule inside the watched-confirmation card (dynamic label + 3 icons without inner capsules, active-state tint, rollback on "Скасувати").
- Changed: digital release notifications ("Серіал" / "Епізод" for non-movies), collection menu/dialog terminology ("Підбірка", "Назва, склад", "Видалити підбірку", "Налаштувати підбірку", "Назва підбірки", "Редагувати наповнення", no badge/icon setting), Firebase buttons renamed to "Firebase проєкт" and "Повний конфіг" (handlers unchanged), smaller settings footer top spacing.
- Fixed: single-line "Вибрано: N" clipping in the multi-select top bar.

## [1.5.7] - 2026-12-29
- Added: strict Series → Season → Episode architecture, unified franchise stack grouping, bulk import history rollback, and extended `ACTION_SEND` sharing support.
