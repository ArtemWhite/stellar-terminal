package com.artemwhite.client.di

import com.artemwhite.client.adapters.driven.catalog.CatalogHttpAdapter
import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.adapters.driven.nasa.NasaClient
import com.artemwhite.client.adapters.driven.satellite.SatelliteHttpAdapter
import com.artemwhite.client.adapters.driven.user.UserHttpAdapter
import com.artemwhite.client.core.application.AppDependencies
import com.artemwhite.client.core.application.port.CatalogGateway
import com.artemwhite.client.core.application.port.FavoritesGateway
import com.artemwhite.client.core.application.port.ImageGateway
import com.artemwhite.client.core.application.port.SatelliteGateway
import com.artemwhite.client.core.application.port.SettingsStorage
import com.artemwhite.client.core.application.port.TokenStorage
import com.artemwhite.client.core.application.settings.MapSettingsController
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.application.usecase.AuthenticateUseCase
import com.artemwhite.client.platform.createHttpEngine
import com.artemwhite.client.platform.nasaApiKey
import com.artemwhite.client.platform.serverHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Ручной composition root (без DI-фреймворка): собирает driven-адаптеры,
 * use case'ы и контроллер настроек, реализуя контракт [AppDependencies].
 * Здесь живёт только платформозависимая конфигурация (host, ключ NASA API,
 * HTTP-движок) — driven-адаптеры получают её параметрами и о platform не знают.
 *
 * Порты backend соответствуют `docker compose up`: catalog :8081 (8080 часто занят),
 * satellite :8085, user :8083. Без Docker (`./gradlew bootRun`) catalog слушает :8080.
 */
class AppContainer(tokenStorage: TokenStorage, settingsStorage: SettingsStorage) : AppDependencies {
    private val host = serverHost

    private val apiClient = ApiClient(createHttpEngine())

    override val session: SessionManager = SessionManager(tokenStorage)

    private val userAdapter = UserHttpAdapter(apiClient, session, "http://$host:8083")

    override val catalogGateway: CatalogGateway = CatalogHttpAdapter(apiClient, "http://$host:8081")
    override val satelliteGateway: SatelliteGateway = SatelliteHttpAdapter(apiClient, "http://$host:8085")
    override val favoritesGateway: FavoritesGateway = userAdapter
    override val imageGateway: ImageGateway = NasaClient(createHttpEngine(), nasaApiKey())

    override val authenticate: AuthenticateUseCase = AuthenticateUseCase(userAdapter, session)

    // Область приложения для фоновых синхронизаций (debounce-push настроек).
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    override val settingsController: MapSettingsController =
        MapSettingsController(session, settingsStorage, userAdapter, appScope)
}
