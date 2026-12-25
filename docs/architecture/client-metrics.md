# Метрики клиента ORBITWATCH после переработки

Считано по `client/src/commonMain/kotlin/com/artemwhite/client` (файлы `.kt`,
строки без учёта `build/`, `expect`-объявления `platform` — один файл).
Платформенные `actual`-реализации (Android/Desktop) и тесты в таблицу не входят.

## По слоям

| Слой | Файлов | Строк | Средняя длина | Комментарий |
|------|-------:|------:|--------------:|-------------|
| `core.domain` | 5 | 1127 | 225 | `spacemap` (математика отображения) ~864 строки — доминирует |
| `core.application` | 14 | 384 | 27 | порты + use case + состояние сессии |
| `adapters.driven` | 9 | 617 | 69 | DTO + мапперы (ACL) + HTTP |
| `adapters.driving` | 25 | 4797 | 192 | Compose UI; `components` — ~2954 строки |
| `platform` | 1 | 14 | 14 | `expect`-объявления |
| `di` | 1 | 55 | 55 | composition root |
| **Итого** | **55** | **6994** | 127 | |

## `adapters.driven` по под-пакетам

| Пакет | Файлов | Строк |
|-------|-------:|------:|
| `catalog` | 2 | 140 |
| `satellite` | 2 | 61 |
| `user` | 2 | 147 |
| `nasa` | 1 | 118 |
| `http` | 2 | 151 |

## `adapters.driving.ui` по под-пакетам

| Пакет | Файлов | Строк |
|-------|-------:|------:|
| `components` | 7 | 2954 |
| `screens` | 6 | 985 |
| `theme` | 3 | 188 |
| `catalog` | 1 | 152 |
| `common` | 2 | 127 |
| `root` (`App.kt`) | 1 | 109 |
| `detail` | 1 | 90 |
| `map` | 1 | 68 |
| `favorites` | 1 | 64 |
| `auth` | 1 | 39 |
| `navigation` | 1 | 21 |

## Наблюдения

- Ядро домена (`core.domain` + `core.application`) — **≈22 %** кода
  (1511 из 6994 строк): чистый домен + контракты отделены от инфраструктуры.
- **ACL тонкий**: весь driven-слой — 617 строк, из которых ~448 — DTO и
  мапперы, остальное — вызовы `ApiClient`.
- **UI остался толстым** (4797 строк, из них 2954 — `components`), но он теперь
  зависит только от портов (`AppDependencies`), а не от конкретных адаптеров.
- Тесты покрывают `commonTest` (контракты, DTO-маппинг, сессия, use case) и
  `desktopTest` (ViewModel, ArchUnit); Android и Desktop компилируются.
