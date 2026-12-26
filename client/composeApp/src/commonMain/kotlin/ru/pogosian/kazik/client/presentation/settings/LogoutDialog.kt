package ru.pogosian.kazik.client.presentation.settings

import androidx.compose.runtime.Composable
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.ConfirmDialog

@Composable
fun LogoutDialog(onLogout: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = tr("Выйти из аккаунта?", "Log out?"),
        text = tr("Чтобы продолжить играть, придётся снова ввести пароль.", "You will need your password to play again."),
        confirmText = tr("Выйти", "Log out"),
        onConfirm = onLogout,
        onDismiss = onDismiss,
    )
}
