package ru.pogosian.kazik.client.presentation.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.painterResource
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.ErrorBlock
import ru.pogosian.kazik.client.presentation.components.FormField
import ru.pogosian.kazik.client.presentation.components.PrimaryButton
import ru.pogosian.kazik.client.presentation.components.Screen
import ru.pogosian.kazik.client.presentation.components.SlowHint
import ru.pogosian.kazik.client.resources.Res
import ru.pogosian.kazik.client.resources.capy_leaf

@Composable
fun LoginScreen(viewModel: LoginViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Screen(title = if (state.registration) tr("Регистрация", "Sign up") else tr("Вход в Kazik", "Log in to Kazik")) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Image(painterResource(Res.drawable.capy_leaf), null, Modifier.size(180.dp)) }
            Text(
                tr(
                    "Слоты на наеБАЛЛЫ: пополняйте кошелёк, крутите барабаны и собирайте картинки-призы за джекпот.",
                    "Slots for naeBALLS: top up your wallet, spin the reels and collect prize pictures for jackpots.",
                ),
            )
            state.notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            FormField(state.username, viewModel::username, tr("Имя пользователя", "Username"), state.usernameError, enabled = !state.busy)
            if (state.registration) {
                FormField(state.email, viewModel::email, "Email", state.emailError, keyboard = KeyboardType.Email, enabled = !state.busy)
            }
            FormField(
                state.password,
                viewModel::password,
                tr("Пароль", "Password"),
                state.passwordError,
                keyboard = KeyboardType.Password,
                enabled = !state.busy,
            )
            state.error?.let { ErrorBlock(it) }
            PrimaryButton(
                text = if (state.registration) tr("Создать аккаунт", "Create account") else tr("Войти", "Log in"),
                onClick = viewModel::submit,
                busy = state.busy,
                busyText = if (state.registration) tr("Создаём аккаунт…", "Creating account…") else tr("Входим…", "Logging in…"),
            )
            SlowHint(state.busy)
            TextButton(onClick = viewModel::toggleMode, enabled = !state.busy) {
                Text(
                    if (state.registration) {
                        tr(
                            "Уже есть аккаунт? Войти",
                            "Have an account? Log in",
                        )
                    } else {
                        tr("Нет аккаунта? Зарегистрироваться", "No account? Sign up")
                    },
                )
            }
        }
    }
}
