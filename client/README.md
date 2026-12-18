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
просмотр каталога и карточек объектов доступен без входа; вход нужен только
для избранного.

## Подключение к backend

Адрес хоста задаётся expect/actual в `platform/Platform.*.kt`:

- Desktop — `localhost`;
- Android-эмулятор — `10.0.2.2` (хост-машина из эмулятора).

Порты зафиксированы в `data/ApiConfig.kt`. Если backend поднят через
`docker compose`, каталог доступен на **8081** (Apache часто занимает 8080):
при необходимости поменяйте `catalogBaseUrl` на `:8081`.

## Структура

```
src/
├── commonMain/kotlin/com/artemwhite/client/
│   ├── core/        — UiState, NetworkError (маппинг ошибок)
│   ├── data/        — ApiConfig, модели, ApiClient (Ktor), репозитории, NasaClient
│   ├── di/          — AppContainer (ручной DI)
│   ├── platform/    — expect/actual (host, HTTP-движок, TokenStorage)
│   └── ui/          — тема, компоненты, экраны, навигация, ViewModel
├── androidMain/     — MainActivity, OkHttp-движок, SharedPreferences-токен
└── desktopMain/     — main, CIO-движок, файловый токен
```

## Архитектура

- **MVVM + UDF**: `ViewModel` держит `StateFlow<UiState<T>>`
  (`Loading` / `Success` / `Error` / `Empty`), экран рендерит по состоянию.
- **Репозитории** поверх единого `ApiClient` (Ktor + kotlinx.serialization),
  ошибки приводятся к человекочитаемым сообщениям через RFC 7807 ProblemDetail.
- **Ручной DI** (`AppContainer`) вместо DI-фреймворка — меньше зависимостей.
- **Изображения NASA** — Coil 3 + Ktor-движок; сбой тихо деградирует
  (радар орбитальной позиции остаётся основным визуальным отображением).
