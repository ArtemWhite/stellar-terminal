package com.artemwhite.client.adapters.driving.ui.common

/** Минимальная проверка адреса электронной почты (raw-строка без экранирования). */
private val emailRegex = Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

fun isValidEmail(email: String): Boolean = emailRegex.matches(email.trim())

/** Минимальная длина пароля. */
const val MIN_PASSWORD_LENGTH = 6

/** Минимальная длина никнейма. */
const val MIN_NICKNAME_LENGTH = 3
