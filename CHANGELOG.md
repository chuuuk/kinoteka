# Changelog

All notable changes to this project will be documented in this file.

## [1.5.9] - 2027-01-01
- Added: shared library canonical ID reuse in "Додати в Кінотеку" modal without duplicates (preserves "Спільне" badge, removes "Додати до себе" card label, highlights existing lists with primary accent chip border + check icon, locks only exact target or watched-on-watched duplicates).
- Added: collapsible "Про фільм / серіал / аніме / мультфільм / мультсеріал" info block with Settings toggle (default ON), inclusion in reorderable "Порядок блоків" (↑ / ↓), lazy single-request TMDB loading (`append_to_response`), optional OMDb enrichment with localized Ukrainian awards, TTL caching, HTTP 429 backoff, UA→US age rating mapping (`0+`/`6+`/`12+`/`13+`/`16+`/`18+`), clickable people/networks/studios sheet with rounded soft-accent `+` button, transparent gesture bar insets, sticky collapsing header, library/shared badges, and circular initials fallback for cast avatars.
- Added: TMDB API attribution and JustWatch/OMDb mention in "Про застосунок".

## [1.5.8] - 2026-12-29
- Added: shared rating capsule inside the watched-confirmation card (dynamic label + 3 icons without inner capsules, active-state tint, rollback on "Скасувати").
- Changed: digital release notifications ("Серіал" / "Епізод" for non-movies), collection menu/dialog terminology ("Підбірка", "Назва, склад", "Видалити підбірку", "Налаштувати підбірку", "Назва підбірки", "Редагувати наповнення", no badge/icon setting), Firebase buttons renamed to "Firebase проєкт" and "Повний конфіг" (handlers unchanged), smaller settings footer top spacing.
- Fixed: single-line "Вибрано: N" clipping in the multi-select top bar.

## [1.5.7] - 2026-12-29
- Added: strict Series → Season → Episode architecture, unified franchise stack grouping, bulk import history rollback, and extended `ACTION_SEND` sharing support.
