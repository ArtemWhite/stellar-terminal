package com.artemwhite.client.data

import com.artemwhite.client.platform.serverHost

/**
 * Адреса трёх микросервисов backend. Порты соответствуют `docker compose up`:
 * catalog выведен на хост-порт 8081 (8080 часто занят), satellite :8085, user :8083.
 *
 * Если поднимаете backend локально через `./gradlew bootRun` (без Docker),
 * catalog слушает :8080 — верните catalogBaseUrl на :8080.
 */
object ApiConfig {
    private val host = serverHost

    val catalogBaseUrl = "http://$host:8081"
    val satelliteBaseUrl = "http://$host:8085"
    val userBaseUrl = "http://$host:8083"
}
