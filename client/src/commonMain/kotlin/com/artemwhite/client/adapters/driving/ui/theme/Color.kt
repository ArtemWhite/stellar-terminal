package com.artemwhite.client.adapters.driving.ui.theme

import androidx.compose.ui.graphics.Color

// Палитра «SENTRY»: sci-fi HUD / командный пункт NASA в духе Star Wars + Evangelion.
// Тёмный фиолетово-синий фон, оранжевые HUD-рамки, красные тревожные орбиты,
// неоново-зелёные данные. Токены-«CSS-переменные» вынесены сюда, чтобы тему можно
// было править в одном месте. Имена Eva* сохранены для обратной совместимости.

// Фон — почти чёрный с фиолетово-синим оттенком.
val EvaBackground = Color(0xFF05030D)
val EvaBackgroundDark = Color(0xFF0A0618)
val EvaSurface = Color(0xFF0D0A1A)       // полупрозрачно-тёмная подложка панелей
val EvaSurfaceRaised = Color(0xFF151024)

// Акценты.
val EvaPrimary = Color(0xFF39FF88)       // data green — значения, glow, ACTIVE
val EvaPrimaryDim = Color(0xFF1FB265)    // приглушённый зелёный
val EvaSecondary = Color(0xFFFFB020)     // accent orange — рамки, линии, сетка
val EvaAccent = Color(0xFFFF9A1F)        // amber — вторая оранжевая ступень
val EvaDanger = Color(0xFFFF2A3D)        // alert red — астероиды, тревога, заголовки панелей
val EvaCyan = Color(0xFF3DE0D0)          // cyan — спутники и вспомогательные элементы
val EvaViolet = Color(0xFFB388FF)        // violet — навигация «Карта»
val EvaBrown = Color(0xFFB0804A)         // brown — астероиды
val EvaBlue = Color(0xFF4D8BFF)          // blue — луны

// Текст и линии.
val EvaText = Color(0xFFECE9F6)          // почти белый с холодным отливом
val EvaTextDim = Color(0xFF8A7266)       // muted warm brown — подписи полей
val EvaBorder = Color(0xFFFFB020)        // оранжевые контурные рамки HUD

// Поверхности состояний.
val EvaDangerContainer = Color(0xFF2A0F14) // фон панели ошибки/тревоги

// --- Дополнительные роли для отрисовки карты (SENTRY) ---

/** Глубокий цвет под виньетку (почти чёрный по краям). */
val SentryVignette = Color(0xFF000000)

/** Приглушённый оранжевый для каркасных орбит планет. */
val SentryOrbit = Color(0xFFFFB020)

/** Тревожно-красный для траекторий астероидов/комет. */
val SentryTrajectory = Color(0xFFFF2A3D)

/** Тёплое свечение Солнца. */
val SentrySunCore = Color(0xFFFFE1A0)
val SentrySunHalo = Color(0xFFFF9A1F)

/** Цвет фоновой сетки/звёздной пыли. */
val SentryGrid = Color(0xFF241D3A)

/** Мягкий синий для туманностей (без фиолетового). */
val SentryNebula = Color(0xFF5F7FCF)

// --- Ghost in the Shell (ORBITWATCH) — токены-«CSS-переменные» стартового экрана ---

val GitSBgDeep = Color(0xFF04060F)  // --bg-deep: почти чёрная глубина
val GitSBg = Color(0xFF0A0F1F)      // фон-градиент «ночной мегаполис»
val GitSGreen = Color(0xFF39FF9C)   // --phosphor-green
val GitSCyan = Color(0xFF3DE0F0)    // --cyber-cyan
val GitSAmber = Color(0xFFFFB020)   // --amber (совпадает с EvaSecondary)
val GitSRed = Color(0xFFFF2A4A)     // --alert-red
val GitSViolet = Color(0xFF8A6BFF)  // --violet-haze
val GitSTextDim = Color(0xFF6B7A99) // --text-dim

// --- HUD-рамки/стекло (ORBITWATCH) — токены переработки панелей «Ghost in the Shell» ---

/** Янтарная контурная рамка панелей HUD (совпадает с GitSAmber/EvaSecondary). */
val HudFrame = GitSAmber

/** Полупрозрачное «стекло» панелей — rgba(6,10,22,0.72) вместо непрозрачной подложки. */
val HudGlass = Color(0xB8060A16)

/** Красная рамка заголовков панелей HUD. */
val HudHeaderRed = GitSRed

/** Плоский тёмно-синий фон карт и экранов (без градиентов и полос) — #05070F. */
val MapBackground = Color(0xFF05070F)

// --- Типы спутников (ORBITWATCH) — единые цвета карты/фильтров/легенды/карточек ---

val TypeStation = Color(0xFFFF4FD8)  // --type-station: маджента, ромб
val TypeStarlink = Color(0xFF3DE0F0) // --type-starlink: циан
val TypeOneweb = Color(0xFF5B7CFF)   // --type-oneweb: синий
val TypeGnss = Color(0xFF39FF9C)     // --type-gnss: неоново-зелёный
val TypeWeather = Color(0xFFEAFFF4)  // --type-weather: холодный белый
val TypeGeo = Color(0xFFFFB020)      // --type-geo: янтарь
val TypeOtherSat = Color(0xFF8A97A8) // --type-other: стальной серый

// --- 3D-модели объектов (ORBITWATCH) — поверхности процедурных моделей ---

val ModelMetal = Color(0xFF4A5A72)      // нейтральный металл корпуса
val ModelMetalEdge = Color(0xFF9FB3CE)  // светлая кромка металла
val ModelPanel = Color(0xFF0C1F3D)      // тёмно-синяя панель
val ModelPanelGrid = Color(0xFF2E5FA3)  // ячейки/сетка панели
