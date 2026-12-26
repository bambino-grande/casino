package ru.pogosian.kazik.client.presentation.history

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.pogosian.kazik.client.business.games.Round
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.PageViewModel
import ru.pogosian.kazik.client.presentation.components.InfoCard
import ru.pogosian.kazik.client.presentation.components.LabeledRow
import ru.pogosian.kazik.client.presentation.components.Screen
import ru.pogosian.kazik.client.presentation.components.SymbolRow
import ru.pogosian.kazik.client.presentation.formatDate
import ru.pogosian.kazik.client.presentation.pageItems

private val STATUS
    get() = mapOf(
        "PENDING" to tr("выполняется", "in progress"),
        "BET_PLACED" to tr("выполняется", "in progress"),
        "COMPLETED" to tr("завершён", "completed"),
        "REJECTED" to tr("отклонён", "rejected"),
    )

@Composable
fun HistoryScreen(viewModel: PageViewModel<Round>, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }

    Screen(title = tr("История спинов", "Spin history"), onBack = onBack, onRefresh = viewModel::refresh, refreshing = state.loading) {
        pageItems(state, tr("Вы ещё не крутили барабаны.", "You haven't spun the reels yet."), viewModel::refresh, viewModel::loadMore) { round ->
            val rejected = round.status == "REJECTED"
            InfoCard {
                when {
                    rejected -> Text(tr("Не хватило наеБАЛЛОВ", "Not enough naeBALLS"))

                    round.reels.isEmpty() -> Text("— — —")

                    round.reels.size == 9 -> round.reels.chunked(3).forEach { SymbolRow(it, 28.dp) }

                    round.reels.size == 6 -> {
                        SymbolRow(round.reels.takeLast(3))
                        Text(tr("с перекрутом", "with a respin"), style = MaterialTheme.typography.bodySmall)
                    }

                    else -> SymbolRow(round.reels)
                }
                LabeledRow(tr("Ставка", "Bet"), tr("${round.bet} наеБ.", "${round.bet} NB"))
                LabeledRow(tr("Выигрыш", "Win"), if (rejected) "—" else tr("${round.win} наеБ.", "${round.win} NB"))
                LabeledRow(formatDate(round.createdAt), STATUS[round.status] ?: round.status)
            }
        }
    }
}
