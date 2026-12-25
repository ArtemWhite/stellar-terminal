# Архитектура клиента ORBITWATCH — гексагональная переработка

Клиентское приложение (Kotlin Multiplatform + Compose Multiplatform, таргеты
`androidTarget` и `jvm("desktop")`) переведено на гексагональную архитектуру
(ports & adapters) в том же стиле, что и три backend-микросервиса
(`catalog-service`, `satellite-service`, `user-service`).

## Слои и их роли

| Слой | Пакет | Роль |
|------|-------|------|
| **domain** | `core.domain` | Чистые модели предметной области (`SpaceObject`, `Position`, `MapSettings`, `Favorite`, `User`, …) и математика отображения (`spacemap`). Ничего не знает о сети, DTO и фреймворках. |
| **application** | `core.application` | Use case'ы (`AuthenticateUseCase`), исходящие порты (`port.*`), состояние сессии, контракт настроек, типы-результаты (`ApiResult`, `UiState`, `SubmitState`). Зависит только от `domain`. |
| **driving-адаптеры** | `adapters.driving.ui` | Compose UI + `ViewModel`. Получают зависимости через порты/`AppDependencies`, не импортируют конкретные репозитории. |
| **driven-адаптеры** | `adapters.driven.*` | Реализации исходящих портов: `catalog`, `satellite`, `user`, `nasa`, общий HTTP (`http.ApiClient`). Внутри — DTO + мапперы (anti-corruption layer, ACL). |
| **composition root** | `di.AppContainer` | Ручная сборка графа (без DI-фреймворка): связывает driven-адаптеры, use case'ы и контроллер настроек, реализует `AppDependencies`. |
| **platform** | `platform` | `expect/actual`: хост backend, HTTP-движок (CIO/OkHttp), ключ NASA API, платформенные хранилища токена и настроек. |

## Граф зависимостей

Направление стрелок — «зависит от». Внешнее кольцо (driving, driven, platform,
composition root) может зависеть от внутренних слоёв; `core.domain` — лист графа.

```mermaid
graph TD
    DI["di / AppContainer<br/><i>composition root</i>"]
    DRV["adapters.driving.ui<br/>Compose UI + ViewModels"]
    C["adapters.driven.catalog"]
    S["adapters.driven.satellite"]
    U["adapters.driven.user"]
    N["adapters.driven.nasa"]
    H["adapters.driven.http<br/>ApiClient"]
    APP["core.application<br/>ports + use cases"]
    DOM["core.domain<br/>чистые модели"]
    PF["platform<br/>expect/actual"]

    DI --> C
    DI --> S
    DI --> U
    DI --> N
    DI --> H
    DI --> PF
    DI --> APP

    DRV --> APP
    DRV --> DOM

    C --> H
    S --> H
    U --> H
    N --> H

    C --> APP
    S --> APP
    U --> APP
    N --> APP

    H --> APP
    APP --> DOM
    PF --> APP
```

Пояснения:

- **`di`** — единственное место, где живёт платформозависимая конфигурация
  (хост `serverHost`, ключ NASA `nasaApiKey`, движок `createHttpEngine()`).
  Driven-адаптеры получают её параметрами конструктора и о `platform` не знают.
- **`adapters.driven.http`** — общий транспорт (`ApiClient`) поверх Ktor: единая
  точка, где обрабатываются статусы, `ProblemDetail` (RFC 9457), ошибки сети и
  `Authorization: Bearer`.
- **`core.application.port`** — исходящие порты (`CatalogGateway`,
  `SatelliteGateway`, `FavoritesGateway`, `ImageGateway`, `AuthGateway`,
  `SettingsGateway`, `TokenStorage`, `SettingsStorage`), которые реализуют
  driven-адаптеры и потребляет UI.
- **`core.domain`** больше не `@Serializable` на data-классах: проводной
  (JSON) формат вынесен в DTO внутри `adapters.driven.*`, домен чистый.
  Сериализуемыми остаются только перечисления (сериализуются по имени).

## Порты backend и адреса

| Порт | Сервис | Базовый URL (desktop, `docker compose up`) |
|------|--------|--------------------------------------------|
| `CatalogGateway` | catalog-service | `http://localhost:8081/api/v1/objects` |
| `SatelliteGateway` | satellite-service | `http://localhost:8085/api/v1` |
| `FavoritesGateway` / `AuthGateway` / `SettingsGateway` | user-service | `http://localhost:8083/api/v1` |
| `ImageGateway` | NASA Image & Video Library | `https://images-api.nasa.gov` |

## Правила слоёв (ArchUnit)

Защита фиксируется тестом
`src/desktopTest/.../architecture/ArchitectureRulesTest.kt` на байткоде
`com.artemwhite.client` (пакеты `core`, `adapters`, `platform`, `di`):

1. **Отсутствие циклов** между пакетами верхнего уровня:
   `slices().matching("com.artemwhite.client.(*)..").should().beFreeOfCycles()`.
2. **`core` не зависит от внешних слоёв** (`adapters`, `platform`, `di`).
3. **`core.domain` не зависит от `core.application`**.
4. **`adapters.driving` не зависит** от `adapters.driven`, `platform`, `di`.
5. **`adapters.driven` не зависит** от `adapters.driving`, `platform`, `di`.
6. **`platform` зависит только от `core`** (порты хранилищ), не от
   `adapters` и `di`.

Зависимость (уже подключена в `client/build.gradle.kts`):

```kotlin
testImplementation("com.tngtech.archunit:archunit-junit5:1.3.0")
```

> Полный список правил и их формулировки — в исходнике теста. Инструментальный
> обзор ArchUnit — в [`../dependency-cycles-archunit.md`](../dependency-cycles-archunit.md).
