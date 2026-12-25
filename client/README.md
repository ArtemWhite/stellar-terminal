# OrbitWatch Client

Клиентское приложение для backend **OrbitWatch** (см. корневой `README.md`):
Kotlin Multiplatform + Compose Multiplatform, два таргета — **Android** и
**Desktop (JVM)**. Оформлен в стиле ретро-терминала / Евангелиона (фосфорно-
зелёная палитра, моноширинный шрифт, CRT-сканлайны, HUD-рамки).

## Возможности

- **Каталог объектов** — список с поиском по названию и фильтрами по категории
  (спутник/звезда/планета/туманность/галактика) и статусу.
- **Карточка объекта** — описание, источник, орбитальная позиция (радар),
  ближайшие пролёты, изображение NASA (если найдено).
- **Карта космоса** — интерактивная карта объектов и орбит: локальная карта
  Земли, фокус на конкретном объекте, настраиваемые типы траекторий.
- **Аутентификация** — регистрация и вход (opaque-токен, персистится).
- **Избранное** — добавление, просмотр и удаление объектов.

## Требования

- JDK 17+ (для Desktop) и/или Android SDK 35 (для Android).
- Запущенный backend: `docker compose up --build` из корня репозитория
  (catalog на хосте — `:8081`, satellite — `:8085`, user — `:8083`).

## Сборка и запуск

```bash
# Desktop (JVM)
./gradlew :run

# Desktop — исполняемый JAR
./gradlew :desktopJar

# Android — сборка APK (нужен Android SDK)
./gradlew :assembleDebug

# Android — установка на подключённый эмулятор/устройство
./gradlew :installDebug
```

## Тестовый аккаунт

Специальный тестовый аккаунт не нужен: аккаунт создаётся прямо в приложении
(«Войти» → «Зарегистрироваться»), после регистрации происходит вход. Гостевой
просмотр каталога, карты и карточек объектов доступен без входа; вход нужен
только для избранного.

## Подключение к backend

Адрес хоста задаётся expect/actual в `platform/Platform.*.kt`:

- Desktop — `localhost`;
- Android-эмулятор — `10.0.2.2` (хост-машина из эмулятора).

Порты и base URL собираются в `di/AppContainer.kt` (composition root): каталог —
`http://{host}:8081`, спутники — `http://{host}:8085`, пользователи —
`http://{host}:8083`. Если backend поднят через `docker compose`, каталог
доступен на **8081** (Apache часто занимает 8080); при необходимости поменяйте
порт в `AppContainer`.

## Структура

```
src/
├── commonMain/kotlin/com/artemwhite/client/
│   ├── core/
│   │   ├── domain/          — чистые модели (model, satellite, settings, spacemap)
│   │   └── application/     — ApiResult/UiState, порты (port/), use case,
│   │                          сессия (SessionManager), настройки (MapSettingsController)
│   ├── adapters/
│   │   ├── driven/          — ACL: DTO + мапперы, ApiClient, HTTP-адаптеры, NasaClient
│   │   └── driving/ui/      — Compose: тема, компоненты, экраны, навигация, ViewModel
│   ├── di/                  — AppContainer (composition root, ручной DI)
│   └── platform/            — expect/actual (host, HTTP-движок, ключ NASA, хранилища)
├── androidMain/             — MainActivity, OkHttp-движок, SharedPreferences-хранилища
└── desktopMain/             — main, CIO-движок, файловые хранилища
```

## Архитектура

Гексагональная (ports & adapters): чистый домен в `core/domain`, исходящие
порты в `core/application/port`, driven-адаптеры (HTTP, NASA) с
anti-corruption layer (DTO + мапперы), driving-адаптеры (Compose UI),
composition root в `di`.

- **MVVM + UDF**: `ViewModel` держит `StateFlow<UiState<T>>`
  (`Loading` / `Success` / `Error` / `Empty`), экран рендерит по состоянию;
  операции-записи идут через `SubmitState` (защита от double-submit).
- **Порты, а не репозитории**: `CatalogGateway`, `SatelliteGateway`,
  `AuthGateway`, `FavoritesGateway`, `SettingsGateway`, `ImageGateway`,
  `TokenStorage`/`SettingsStorage`. Поверх них — единый `ApiClient` (Ktor +
  kotlinx.serialization), ошибки приводятся к человекочитаемым сообщениям
  через RFC 7807 ProblemDetail.
- **Ручной DI** (`AppContainer`) вместо DI-фреймворка — меньше зависимостей.
- **Карта космоса** — математика проекций в `core/domain/spacemap`,
  `MapSettingsController` синхронизирует снимок настроек с backend.
- **Изображения NASA** — Coil 3 + Ktor-движок; сбой тихо деградирует.
