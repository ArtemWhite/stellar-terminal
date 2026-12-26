package com.artemwhite.client

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.artemwhite.client.di.AppContainer
import com.artemwhite.client.platform.DarkTitleBar
import com.artemwhite.client.platform.FileSettingsStorage
import com.artemwhite.client.platform.FileTokenStorage
import com.artemwhite.client.adapters.driving.ui.App
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant
import javax.imageio.ImageIO
import kotlinx.coroutines.delay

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

/** Грузит вайрфрейм-Землю из ресурсов для заголовка/таскбара. Сбой — не критичен. */
private fun loadWindowIcon(): BitmapPainter? = try {
    val stream = AppContainer::class.java.getResourceAsStream("/icon/icon_256.png") ?: return null
    stream.use { input ->
        val image = ImageIO.read(input) ?: return null
        BitmapPainter(image.toComposeImageBitmap())
    }
} catch (_: Exception) {
    null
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
        val container = remember { AppContainer(FileTokenStorage(), FileSettingsStorage()) }
        Window(
            onCloseRequest = ::exitApplication,
            title = "OrbitWatch — Stellar Terminal",
            icon = loadWindowIcon(),
        ) {
            // Тёмный нативный заголовок окна (Windows). Окно реализуется не сразу — ждём появления HWND.
            val win = window
            LaunchedEffect(win) {
                var hwnd = 0L
                var attempts = 0
                while (hwnd == 0L && attempts < 60) {
                    hwnd = DarkTitleBar.hwndOf(win)
                    if (hwnd == 0L) delay(50)
                    attempts++
                }
                DarkTitleBar.apply(hwnd)
            }
            App(container)
        }
    }
}
