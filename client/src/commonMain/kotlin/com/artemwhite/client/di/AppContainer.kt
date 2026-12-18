package com.artemwhite.client.di

import com.artemwhite.client.data.ApiClient
import com.artemwhite.client.data.AuthRepository
import com.artemwhite.client.data.CatalogRepository
import com.artemwhite.client.data.FavoritesRepository
import com.artemwhite.client.data.NasaClient
import com.artemwhite.client.data.SatelliteRepository
import com.artemwhite.client.data.SessionManager
import com.artemwhite.client.platform.TokenStorage
import com.artemwhite.client.platform.createHttpEngine

/**
 * Ручной граф зависимостей (без DI-фреймворка): один [ApiClient], одна сессия
 * и репозитории. Создаётся один раз на платформенной точке входа и передаётся
 * в [com.artemwhite.client.ui.App].
 */
class AppContainer(tokenStorage: TokenStorage) {
    private val apiClient = ApiClient(createHttpEngine())

    val session: SessionManager = SessionManager(tokenStorage)

    val catalogRepository = CatalogRepository(apiClient)
    val satelliteRepository = SatelliteRepository(apiClient)
    val authRepository = AuthRepository(apiClient, session)
    val favoritesRepository = FavoritesRepository(apiClient, session)
    val nasaClient = NasaClient(createHttpEngine())
}
