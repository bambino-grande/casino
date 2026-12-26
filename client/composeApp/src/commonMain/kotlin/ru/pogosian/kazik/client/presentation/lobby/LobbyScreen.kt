package ru.pogosian.kazik.client.presentation.lobby

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.painterResource
import ru.pogosian.kazik.client.business.games.Lobby
import ru.pogosian.kazik.client.business.games.SlotMachine
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.LoadViewModel
import ru.pogosian.kazik.client.presentation.components.EmptyBlock
import ru.pogosian.kazik.client.presentation.components.ErrorBlock
import ru.pogosian.kazik.client.presentation.components.InfoCard
import ru.pogosian.kazik.client.presentation.components.LoadingBlock
import ru.pogosian.kazik.client.presentation.components.Screen
import ru.pogosian.kazik.client.presentation.components.SecondaryButton
import ru.pogosian.kazik.client.presentation.components.SectionTitle
import ru.pogosian.kazik.client.presentation.components.SymbolRow
import ru.pogosian.kazik.client.presentation.components.machineStyle
import ru.pogosian.kazik.client.presentation.components.mechanicName
import ru.pogosian.kazik.client.presentation.spin.INK
import ru.pogosian.kazik.client.presentation.spin.LIME
import ru.pogosian.kazik.client.presentation.spin.PAPER
import ru.pogosian.kazik.client.presentation.spin.sticker
import ru.pogosian.kazik.client.resources.Res
import ru.pogosian.kazik.client.resources.capy_rich

@Composable
fun LobbyScreen(viewModel: LoadViewModel<Lobby>, profile: @Composable () -> Unit, onMachine: (String) -> Unit, onHistory: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    val lobby = state.data
    Screen(
        title = tr("Игры", "Games"),
        onRefresh = viewModel::load,
        refreshing = state.loading,
        action = profile,
    ) {
        state.error?.let { ErrorBlock(it, onRetry = viewModel::load) }
        if (lobby == null) {
            if (state.loading) LoadingBlock()
        } else {
            Hero(
                balance = lobby.balance?.let { tr("$it наеБ.", "$it NB") } ?: tr("временно недоступен", "temporarily unavailable"),
                jackpot = tr("${lobby.jackpot} наеБ.", "${lobby.jackpot} NB"),
                prizes = lobby.prizes?.total,
            )
            if (lobby.unavailable.isNotEmpty()) {
                ErrorBlock(
                    tr("Часть данных сейчас не загрузилась.", "Some data failed to load."),
                    onRetry = viewModel::load,
                    retryText = tr("Обновить", "Refresh"),
                )
            }
            Spacer(Modifier.height(18.dp))
            SectionTitle(tr("Автоматы", "Slot machines"))
            if (lobby.machines.isEmpty()) EmptyBlock(tr("Автоматов пока нет.", "No machines yet."))
            lobby.machines.forEach { machine ->
                MachineCard(machine) { onMachine(machine.code) }
            }
            SecondaryButton(tr("История моих спинов", "My spin history"), onHistory)
        }
    }
}

@Composable
private fun Hero(balance: String, jackpot: String, prizes: Int?) {
    InfoCard(color = INK) {
        CompositionLocalProvider(LocalContentColor provides PAPER) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Ваш баланс", "Your balance"), fontWeight = FontWeight.Bold)
                    Text(balance, fontSize = 34.sp, fontWeight = FontWeight.Black)
                }
                Image(painterResource(Res.drawable.capy_rich), null, Modifier.size(116.dp).graphicsLayer { rotationZ = 6f })
            }
            Text(
                tr("Джекпот: $jackpot", "Jackpot: $jackpot"),
                color = INK,
                fontWeight = FontWeight.Black,
                modifier = Modifier.background(LIME, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            )
            prizes?.let { Text(tr("Призов в коллекции: $it", "Prizes collected: $it"), fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun MachineCard(machine: SlotMachine, onClick: () -> Unit) {
    val style = machineStyle(machine.code)
    InfoCard(onClick = onClick, color = style.color) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(machine.title.uppercase(), fontSize = 22.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black)
                Text(mechanicName(machine.mechanic), fontWeight = FontWeight.Black)
                SymbolRow(style.symbols, 34.dp)
                Text(tr("Ставка ${machine.minBet}–${machine.maxBet} наеБ.", "Bet ${machine.minBet}–${machine.maxBet} NB"), fontWeight = FontWeight.Bold)
            }
            Image(painterResource(style.picture), null, Modifier.size(104.dp))
        }
        Text(
            tr("Играть →", "Play →"),
            color = INK,
            fontWeight = FontWeight.Black,
            modifier = Modifier.sticker(PAPER, 12.dp, 3.dp).padding(horizontal = 18.dp, vertical = 6.dp),
        )
    }
}
