package com.artemwhite.client.platform

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.W32APIOptions
import java.awt.Window

/**
 * Тёмный нативный заголовок окна (Windows 10 20H1+ / 11) через DWM API.
 * Только desktop-рантайм: на не-Windows вызовы превращаются в no-op.
 */
object DarkTitleBar {

    // DWM-атрибуты: 20 — включить immersive-тёмный заголовок; 35 — цвет подписи (COLORREF 0x00BBGGRR).
    private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
    private const val DWMWA_CAPTION_COLOR = 35
    // #0B0F1F → COLORREF 0x001F0F0B (R=0x0B, G=0x0F, B=0x1F).
    private const val CAPTION_COLOR = 0x001F0F0B

    private interface Dwmapi : Library {
        fun DwmSetWindowAttribute(
            hwnd: HWND,
            dwAttribute: Int,
            pvAttribute: Pointer,
            cbAttribute: Int,
        ): Int
    }

    // Грузим dwmapi лениво и только на Windows, чтобы desktop-тесты на других ОС не падали.
    private val dwmapi: Dwmapi? by lazy {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return@lazy null
        runCatching {
            Native.load("dwmapi", Dwmapi::class.java, W32APIOptions.DEFAULT_OPTIONS)
        }.getOrNull()
    }

    /** Поле `peer` у [java.awt.Component] — приватное, поэтому доступ через отражение. */
    private val peerField = runCatching {
        java.awt.Component::class.java.getDeclaredField("peer").apply { isAccessible = true }
    }.getOrNull()

    /** Достаёт HWND из AWT-пира окна; 0 — окно ещё не реализовано. */
    fun hwndOf(window: Window): Long = try {
        val peer = peerField?.get(window) ?: return 0L
        val getHWnd = peer.javaClass.methods.firstOrNull { it.name == "getHWnd" && it.parameterCount == 0 }
            ?: return 0L
        getHWnd.isAccessible = true
        getHWnd.invoke(peer) as Long
    } catch (_: Throwable) {
        0L
    }

    /** Включает тёмный заголовок и подкрашивает подпись; ошибки DWM игнорируем (не критично). */
    fun apply(hwnd: Long) {
        if (hwnd == 0L) return
        val api = dwmapi ?: return
        val h = HWND(Pointer.createConstant(hwnd))
        runCatching { api.DwmSetWindowAttribute(h, DWMWA_USE_IMMERSIVE_DARK_MODE, IntByReference(1).pointer, 4) }
        runCatching { api.DwmSetWindowAttribute(h, DWMWA_CAPTION_COLOR, IntByReference(CAPTION_COLOR).pointer, 4) }
    }
}
