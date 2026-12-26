package ru.pogosian.kazik.client.presentation.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.pogosian.kazik.client.business.tr

@Composable
fun ProfileMenu(username: String, avatar: String, onSettings: () -> Unit, onLogout: () -> Unit) {
    val open = remember { mutableStateOf(false) }
    val confirmLogout = rememberSaveable { mutableStateOf(false) }
    val items = listOf(
        tr("Настройки", "Settings") to onSettings,
        tr("Выйти", "Log out") to { confirmLogout.value = true },
    )
    Box(Modifier.padding(end = 12.dp)) {
        Avatar(avatar, 48.dp) { open.value = true }
        DropdownMenu(expanded = open.value, onDismissRequest = { open.value = false }, shape = RoundedCornerShape(24.dp)) {
            Text(username, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            HorizontalDivider()
            items.forEach { (title, action) ->
                DropdownMenuItem(text = { Text(title) }, onClick = {
                    open.value = false
                    action()
                })
            }
        }
    }

    if (confirmLogout.value) {
        LogoutDialog(onLogout) { confirmLogout.value = false }
    }
}
