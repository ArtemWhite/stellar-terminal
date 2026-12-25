package com.artemwhite.client.adapters.driving.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.artemwhite.client.core.application.SubmitState
import com.artemwhite.client.core.application.AppDependencies
import com.artemwhite.client.adapters.driving.ui.auth.AuthViewModel
import com.artemwhite.client.adapters.driving.ui.common.MIN_NICKNAME_LENGTH
import com.artemwhite.client.adapters.driving.ui.common.MIN_PASSWORD_LENGTH
import com.artemwhite.client.adapters.driving.ui.common.isValidEmail
import com.artemwhite.client.adapters.driving.ui.components.GlowText
import com.artemwhite.client.adapters.driving.ui.components.HudButton
import com.artemwhite.client.adapters.driving.ui.theme.EvaBackgroundDark
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger

@Composable
fun RegisterScreen(
    container: AppDependencies,
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    onOpenLogin: () -> Unit,
) {
    val viewModel: AuthViewModel = viewModel { AuthViewModel(container.authenticate) }
    val submitState by viewModel.submitState.collectAsState()

    var nickname by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    // Проверка ввода прямо в форме; ошибки показываются рядом с полем.
    val nicknameError =
        if (nickname.isNotBlank() && nickname.trim().length < MIN_NICKNAME_LENGTH)
            "Никнейм должен быть не короче $MIN_NICKNAME_LENGTH символов"
        else null
    val emailError = if (email.isNotBlank() && !isValidEmail(email)) "Введите корректный email" else null
    val passwordError =
        if (password.isNotBlank() && password.length < MIN_PASSWORD_LENGTH)
            "Пароль должен быть не короче $MIN_PASSWORD_LENGTH символов"
        else null

    LaunchedEffect(submitState) {
        if (submitState is SubmitState.Done) onSuccess()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(EvaBackgroundDark).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudButton("← Назад", onBack)
        }
        GlowText("РЕГИСТРАЦИЯ", style = MaterialTheme.typography.headlineMedium)

        OutlinedTextField(
            value = nickname,
            onValueChange = { nickname = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Никнейм") },
            singleLine = true,
            shape = RectangleShape,
            isError = nicknameError != null,
            supportingText = { nicknameError?.let { Text(it) } },
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Email") },
            singleLine = true,
            shape = RectangleShape,
            isError = emailError != null,
            supportingText = { emailError?.let { Text(it) } },
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Пароль") },
            singleLine = true,
            shape = RectangleShape,
            visualTransformation = PasswordVisualTransformation(),
            isError = passwordError != null,
            supportingText = { passwordError?.let { Text(it) } },
        )

        when (val s = submitState) {
            is SubmitState.Failed -> Text(s.message, color = EvaDanger, style = MaterialTheme.typography.bodyMedium)
            else -> {}
        }

        HudButton(
            text = "Создать аккаунт",
            onClick = { viewModel.register(nickname.trim(), email.trim(), password) },
            enabled = submitState !is SubmitState.Submitting &&
                nickname.isNotBlank() && nicknameError == null &&
                email.isNotBlank() && emailError == null &&
                password.isNotBlank() && passwordError == null,
        )

        Text(
            text = "Уже есть аккаунт? Войти",
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .padding(top = 8.dp)
                .clickable(onClick = onOpenLogin),
        )
    }
}
