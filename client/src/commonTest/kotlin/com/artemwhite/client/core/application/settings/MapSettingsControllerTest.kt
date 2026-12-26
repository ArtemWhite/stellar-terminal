package com.artemwhite.client.core.application.settings

import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.port.SettingsGateway
import com.artemwhite.client.core.application.port.SettingsStorage
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.domain.catalog.CatalogSortField
import com.artemwhite.client.core.domain.satellite.DEFAULT_SATELLITE_TYPE_SETTINGS
import com.artemwhite.client.core.domain.satellite.SatelliteTypeSettings
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.settings.BackgroundEffects
import com.artemwhite.client.core.domain.settings.MapSettings
import com.artemwhite.client.testutil.FakeTokenStorage
import com.artemwhite.client.testutil.sampleAuthResponse
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Фейковое хранилище JSON-снимка настроек (без платформенных зависимостей). */
private class FakeSettingsStorage(initial: String? = null) : SettingsStorage {
    var saved: String? = initial
        private set

    override fun save(json: String) {
        saved = json
    }

    override fun load(): String? = saved

    override fun clear() {
        saved = null
    }
}

/** Фейковый шлюз настроек, отдающий фиксированный серверный снимок. */
private class FakeSettingsGateway(private val remote: MapSettings) : SettingsGateway {
    var getCalls: Int = 0
        private set
    var putCalls: Int = 0
        private set

    override suspend fun get(userId: String): ApiResult<MapSettings> {
        getCalls++
        return ApiResult.Success(remote)
    }

    override suspend fun put(userId: String, settings: MapSettings): ApiResult<MapSettings> {
        putCalls++
        return ApiResult.Success(settings)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MapSettingsControllerTest {

    @Test
    fun updatePersistsLocally() = runTest {
        val storage = FakeSettingsStorage()
        val session = SessionManager(FakeTokenStorage())
        val controller = MapSettingsController(
            session, storage, FakeSettingsGateway(MapSettings()), backgroundScope,
        )

        val next = MapSettings(trajectoryCount = 7)
        controller.update(next)

        assertEquals(next, controller.settings.value)
        assertEquals(next.encode(), storage.saved)
    }

    @Test
    fun pullPreservesClientOnlySatelliteTypes() = runTest(UnconfinedTestDispatcher()) {
        // Сервер не хранит satelliteTypes (клиентское поле): на входе pull отдаёт
        // серверный снимок без него, и контроллер обязан сохранить локальное значение.
        // UnconfinedTestDispatcher выполняет coroutine-запуски без очереди, поэтому
        // подписка на session.state и последующий pull отрабатывают синхронно.
        val custom = DEFAULT_SATELLITE_TYPE_SETTINGS +
            (SpaceObjectType.GEO to SatelliteTypeSettings(visible = false, count = 3))
        val storage = FakeSettingsStorage()
        val session = SessionManager(FakeTokenStorage())
        val gateway = FakeSettingsGateway(remote = MapSettings())
        val controller = MapSettingsController(session, storage, gateway, backgroundScope)

        // Локально меняем только клиентское поле (без push: пользователь ещё не вошёл).
        controller.update(MapSettings(satelliteTypes = custom))

        // Вход: pull перезаписывает серверные поля, но сохраняет satelliteTypes.
        session.onLoggedIn(sampleAuthResponse())

        assertEquals(1, gateway.getCalls)
        assertEquals(custom, controller.settings.value.satelliteTypes)
        // Серверные поля перезаписаны серверным снимком (дефолты).
        assertEquals(MapSettings.DEFAULT_OBJECT_PERCENTS, controller.settings.value.objectPercents)
        assertEquals(MapSettings.DEFAULT_TRAJECTORY_COUNT, controller.settings.value.trajectoryCount)
    }

    @Test
    fun pullPreservesClientOnlyOrbitShellBase() = runTest(UnconfinedTestDispatcher()) {
        // Сервер не хранит orbitShellBase (клиентское поле): вход не должен
        // сбрасывать локально выбранную плотность орбит к дефолту.
        val storage = FakeSettingsStorage()
        val session = SessionManager(FakeTokenStorage())
        val gateway = FakeSettingsGateway(remote = MapSettings())
        val controller = MapSettingsController(session, storage, gateway, backgroundScope)

        controller.update(MapSettings(orbitShellBase = 2.4))

        session.onLoggedIn(sampleAuthResponse())

        assertEquals(1, gateway.getCalls)
        assertEquals(2.4, controller.settings.value.orbitShellBase)
        // Серверные поля перезаписаны серверным снимком (дефолты).
        assertEquals(MapSettings.DEFAULT_TRAJECTORY_COUNT, controller.settings.value.trajectoryCount)
    }

    @Test
    fun pullPreservesClientOnlyBackgroundEffects() = runTest(UnconfinedTestDispatcher()) {
        // Сервер не хранит backgroundEffects (клиентское поле): вход не должен
        // сбрасывать локально выбранный уровень фоновых эффектов к дефолту.
        val storage = FakeSettingsStorage()
        val session = SessionManager(FakeTokenStorage())
        val gateway = FakeSettingsGateway(remote = MapSettings())
        val controller = MapSettingsController(session, storage, gateway, backgroundScope)

        controller.update(MapSettings(backgroundEffects = BackgroundEffects.OFF))

        session.onLoggedIn(sampleAuthResponse())

        assertEquals(1, gateway.getCalls)
        assertEquals(BackgroundEffects.OFF, controller.settings.value.backgroundEffects)
        assertEquals(MapSettings.DEFAULT_TRAJECTORY_COUNT, controller.settings.value.trajectoryCount)
    }

    @Test
    fun pullPreservesClientOnlyCatalogSort() = runTest(UnconfinedTestDispatcher()) {
        // Сервер не хранит сортировку каталога (клиентское поле): вход не должен
        // сбрасывать локально выбранную сортировку к дефолту.
        val storage = FakeSettingsStorage()
        val session = SessionManager(FakeTokenStorage())
        val gateway = FakeSettingsGateway(remote = MapSettings())
        val controller = MapSettingsController(session, storage, gateway, backgroundScope)

        controller.update(
            MapSettings(catalogSortField = CatalogSortField.UPDATED, catalogSortAscending = false),
        )

        session.onLoggedIn(sampleAuthResponse())

        assertEquals(1, gateway.getCalls)
        assertEquals(CatalogSortField.UPDATED, controller.settings.value.catalogSortField)
        assertEquals(false, controller.settings.value.catalogSortAscending)
        // Серверные поля перезаписаны серверным снимком (дефолты).
        assertEquals(MapSettings.DEFAULT_TRAJECTORY_COUNT, controller.settings.value.trajectoryCount)
    }
}
