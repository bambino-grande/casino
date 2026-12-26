package ru.pogosian.kazik.client.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.pogosian.kazik.client.business.services.SettingsService
import ru.pogosian.kazik.client.business.settings.Language
import ru.pogosian.kazik.client.business.settings.ThemeMode
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.InfoCard
import ru.pogosian.kazik.client.presentation.components.SYMBOLS
import ru.pogosian.kazik.client.presentation.components.Screen
import ru.pogosian.kazik.client.presentation.components.SecondaryButton
import ru.pogosian.kazik.client.presentation.components.SectionTitle
import ru.pogosian.kazik.client.presentation.spin.PAPER

@Composable
fun SettingsScreen(service: SettingsService, username: String, onLogout: () -> Unit, onBack: () -> Unit) {
    val settings by service.settings.collectAsStateWithLifecycle()
    val confirmLogout = remember { mutableStateOf(false) }
    val pickingAvatar = rememberSaveable { mutableStateOf(false) }

    Screen(title = tr("Настройки", "Settings"), onBack = onBack) {
        SectionTitle(tr("Аккаунт", "Account"))
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Avatar(settings.avatar, 88.dp) { pickingAvatar.value = true }
                Column {
                    Text(tr("Вы вошли как", "Signed in as"), style = MaterialTheme.typography.titleMedium)
                    Text(username, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                }
            }
            SecondaryButton(tr("Картинка профиля", "Profile picture"), { pickingAvatar.value = true })
        }

        SectionTitle(tr("Тема", "Theme"))
        Choice(
            listOf(
                ThemeMode.SYSTEM to tr("Как в системе", "System"),
                ThemeMode.LIGHT to tr("Светлая", "Light"),
                ThemeMode.DARK to tr("Тёмная", "Dark"),
            ),
            settings.theme,
        ) { service.save(settings.copy(theme = it)) }

        SectionTitle(tr("Язык", "Language"))
        Choice(listOf(Language.RU to "Русский", Language.EN to "English"), settings.language) {
            service.save(settings.copy(language = it))
        }

        SectionTitle(tr("Призы", "Prizes"))
        InfoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Показывать без размытия", "Show without blur"), Modifier.weight(1f))
                Switch(settings.revealPrizes, { service.save(settings.copy(revealPrizes = it)) })
            }
        }

        SectionTitle(tr("Звук", "Sound"))
        InfoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Звуки автомата", "Slot sounds"))
                Switch(settings.sound, { service.save(settings.copy(sound = it)) })
            }
        }

        Spacer(Modifier.height(24.dp))
        SecondaryButton(tr("Выйти из аккаунта", "Log out"), { confirmLogout.value = true })
    }

    if (pickingAvatar.value) {
        AvatarDialog(
            chosen = settings.avatar,
            onChoose = {
                service.save(settings.copy(avatar = it))
                pickingAvatar.value = false
            },
            onClose = { pickingAvatar.value = false },
        )
    }

    if (confirmLogout.value) {
        LogoutDialog(onLogout) { confirmLogout.value = false }
    }
}

@Composable
private fun AvatarDialog(chosen: String, onChoose: (String) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(28.dp),
        title = { Text(tr("Картинка профиля", "Profile picture"), fontWeight = FontWeight.Black) },
        text = {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                maxItemsInEachRow = 3,
            ) {
                SYMBOLS.keys.forEach { code -> Avatar(code, 68.dp, selected = code == chosen) { onChoose(code) } }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(tr("Закрыть", "Close")) } },
    )
}

@Composable
private fun <T> Choice(options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, title) ->
            val selected = value == chosen
            FilterChip(
                selected = selected,
                onClick = { onChoose(value) },
                label = { Text(title, fontWeight = if (selected) FontWeight.Black else FontWeight.Medium) },
                border = if (selected) BorderStroke(3.dp, PAPER) else null,
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color.Transparent),
            )
        }
    }
}
