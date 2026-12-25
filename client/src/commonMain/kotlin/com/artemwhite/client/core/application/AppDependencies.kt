package com.artemwhite.client.core.application

import com.artemwhite.client.core.application.port.CatalogGateway
import com.artemwhite.client.core.application.port.FavoritesGateway
import com.artemwhite.client.core.application.port.ImageGateway
import com.artemwhite.client.core.application.port.SatelliteGateway
import com.artemwhite.client.core.application.settings.MapSettingsController
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.application.usecase.AuthenticateUseCase

/** Контракт composition root: всё, что нужно driving-адаптерам (UI). */
interface AppDependencies {
    val session: SessionManager
    val authenticate: AuthenticateUseCase
    val catalogGateway: CatalogGateway
    val satelliteGateway: SatelliteGateway
    val favoritesGateway: FavoritesGateway
    val imageGateway: ImageGateway
    val settingsController: MapSettingsController
}
