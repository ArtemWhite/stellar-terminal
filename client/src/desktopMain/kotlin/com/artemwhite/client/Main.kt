package com.artemwhite.client

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.artemwhite.client.di.AppContainer
import com.artemwhite.client.platform.FileTokenStorage
import com.artemwhite.client.ui.App
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant

/** Пишет любые непойманные исключения в лог рядом с домашней папкой — для диагностики. */
private fun installCrashLog() {
    val log = File(System.getProperty("user.home"), "orbitwatch-crash.log")
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        try {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val entry = "\n===== ${Instant.now()} (thread=${thread.name}) =====\n$sw\n"
            log.appendText(entry)
            System.err.println(entry)
        } catch (_: Throwable) {
            // Сбой самого логгера не должен маскировать исходную ошибку.
        }
    }
}

fun main() {
    installCrashLog()

    // Регистрируем сетевой загрузчик Ktor для изображений NASA (Coil 3).
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory()) }
            .build()
    }

    application {
        val container = remember { AppContainer(FileTokenStorage()) }
        Window(
            onCloseRequest = ::exitApplication,
            title = "OrbitWatch — Stellar Terminal",
        ) {
            App(container)
        }
    }
}
