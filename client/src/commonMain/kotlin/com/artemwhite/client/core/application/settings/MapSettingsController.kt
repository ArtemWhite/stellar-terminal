package com.artemwhite.client.core.application.settings

import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.port.SettingsGateway
import com.artemwhite.client.core.application.port.SettingsStorage
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.domain.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Единый источник правды для настроек отображения карты.
 *
 * Живёт в composition root, поэтому переживает навигацию «карта ↔ главное меню».
 * Загружает локальный снимок; при входе тянет удалённый снимок пользователя и дальше
 * держит их в синхроне (debounce-пуши). При выходе — только локально (гостевой снимок).
 */
class MapSettingsController(
    private val session: SessionManager,
    private val storage: SettingsStorage,
    private val gateway: SettingsGateway,
    private val scope: CoroutineScope,
) {
    private val _settings = MutableStateFlow(decodeSettings(storage.load()) ?: MapSettings())
    val settings: StateFlow<MapSettings> = _settings.asStateFlow()

    private var pushJob: Job? = null
    private var pullJob: Job? = null

    init {
        scope.launch {
            session.state.collect { state ->
                val user = state.user
                if (user != null) {
                    pull(user.id)
                } else {
                    pushJob?.cancel()
                }
            }
        }
    }

    /** Применяет новый снимок: обновляет состояние, персистит локально и (если
     *  залогинены) откладывает push на сервер. */
    fun update(next: MapSettings) {
        if (next == _settings.value) return
        _settings.value = next
        storage.save(next.encode())
        schedulePush()
    }

    private fun schedulePush() {
        val user = session.currentUser ?: return
        pushJob?.cancel()
        pushJob = scope.launch {
            delay(500)
            gateway.put(user.id, _settings.value)
        }
    }

    private fun pull(userId: String) {
        pullJob?.cancel()
        pullJob = scope.launch {
            when (val result = gateway.get(userId)) {
                is ApiResult.Success -> {
                    // Сервер не хранит клиентские настройки типов спутников (satelliteTypes),
                    // плотность орбит, фоновые эффекты и сортировку каталога, поэтому при
                    // перезаписи серверным снимком сохраняем текущий локальный снимок этих
                    // полей, иначе вход сбрасывает локальные настройки карты и каталога.
                    val loaded = result.data.copy(
                        satelliteTypes = _settings.value.satelliteTypes,
                        orbitShellBase = _settings.value.orbitShellBase,
                        backgroundEffects = _settings.value.backgroundEffects,
                        catalogSortField = _settings.value.catalogSortField,
                        catalogSortAscending = _settings.value.catalogSortAscending,
                    )
                    _settings.value = loaded
                    storage.save(loaded.encode())
                }
                is ApiResult.Failure -> Unit // нет сети — остаёмся на локальном снимке
            }
        }
    }
}
