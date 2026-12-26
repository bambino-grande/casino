package ru.pogosian.kazik.client.presentation.donations

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.painterResource
import ru.pogosian.kazik.client.business.parseMoney
import ru.pogosian.kazik.client.business.payments.WallEntry
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.PageViewModel
import ru.pogosian.kazik.client.presentation.components.ConfirmDialog
import ru.pogosian.kazik.client.presentation.components.ErrorBlock
import ru.pogosian.kazik.client.presentation.components.FormField
import ru.pogosian.kazik.client.presentation.components.InfoCard
import ru.pogosian.kazik.client.presentation.components.LabeledRow
import ru.pogosian.kazik.client.presentation.components.PrimaryButton
import ru.pogosian.kazik.client.presentation.components.Screen
import ru.pogosian.kazik.client.presentation.components.SecondaryButton
import ru.pogosian.kazik.client.presentation.components.SlowHint
import ru.pogosian.kazik.client.presentation.formatDate
import ru.pogosian.kazik.client.presentation.pageItems
import ru.pogosian.kazik.client.resources.Res
import ru.pogosian.kazik.client.resources.capy_love

@Composable
fun DonationWallScreen(viewModel: PageViewModel<WallEntry>, onDonate: () -> Unit, profile: @Composable () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }

    Screen(title = tr("Донаты", "Donate"), action = profile, onRefresh = viewModel::refresh, refreshing = state.loading) {
        Image(painterResource(Res.drawable.capy_love), null, Modifier.size(160.dp).align(Alignment.CenterHorizontally))
        PrimaryButton(tr("Поддержать автора", "Support the author"), onDonate)
        Text(
            tr("Суммы указаны самими донатерами, переводы не проверяются.", "Amounts are reported by donors; transfers are not verified."),
            style = MaterialTheme.typography.bodySmall,
        )
        pageItems(state, tr("На стене пока пусто. Будьте первым.", "The wall is empty. Be the first."), viewModel::refresh, viewModel::loadMore) { entry ->
            InfoCard {
                LabeledRow(entry.donorName, "${entry.amount} ₽")
                entry.message?.let { Text(it) }
                Text(formatDate(entry.donatedAt), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun DonateScreen(viewModel: DonationViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val confirmAbandon = rememberSaveable { mutableStateOf(false) }

    Screen(title = tr("Донат автору", "Donation to the author"), onBack = onBack) {
        val created = state.created
        if (created != null) {
            InfoCard {
                Text(tr("Донат на ${created.amount} ₽ записан", "Donation of ${created.amount} ₽ recorded"), style = MaterialTheme.typography.titleMedium)
                Text(
                    tr("Теперь переведите деньги по СБП. Сервер перевод не проверяет.", "Now send the money via SBP. The server does not verify the transfer."),
                )
                created.sbpTransfer?.let { transfer ->
                    SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LabeledRow(tr("Телефон", "Phone"), transfer.phone)
                            LabeledRow(tr("Банк", "Bank"), transfer.bank)
                            LabeledRow(tr("Получатель", "Recipient"), transfer.recipient)
                            LabeledRow(tr("Комментарий", "Comment"), transfer.comment)
                        }
                    }
                    Text(
                        tr("Чтобы скопировать реквизит, удерживайте его пальцем.", "Press and hold a detail to copy it."),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            PrimaryButton(tr("Вернуться к стене", "Back to the wall"), onBack)
            SecondaryButton(tr("Сделать ещё один донат", "Donate again"), viewModel::another)
            return@Screen
        }

        val pending = state.pending
        val editable = !state.busy && pending == null
        if (pending != null && !state.busy) {
            ErrorBlock(
                tr(
                    "Неизвестно, записался ли донат на ${pending.amount} ₽. Проверка повторит тот же запрос без дубля.",
                    "The ${pending.amount} ₽ donation may or may not be recorded. Checking repeats the same request without a duplicate.",
                ),
            )
        }
        FormField(
            state.amount,
            viewModel::amount,
            tr("Сумма, ₽ (от 50 до 100 000)", "Amount, ₽ (50 to 100,000)"),
            state.amountError,
            keyboard = KeyboardType.Decimal,
            enabled = editable,
        )
        FormField(
            state.donorName,
            viewModel::donorName,
            tr("Подпись на стене (пусто — аноним)", "Name on the wall (empty = anonymous)"),
            state.nameError,
            enabled = editable,
        )
        FormField(
            state.message,
            viewModel::message,
            tr("Сообщение автору", "Message to the author"),
            state.messageError,
            enabled = editable,
            singleLine = false,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(state.showOnWall, viewModel::showOnWall, enabled = editable)
            Text(tr("Показать на стене донатеров", "Show on the donor wall"))
        }
        state.error?.let { ErrorBlock(it) }
        PrimaryButton(
            text = if (pending == null) tr("Задонатить", "Donate") else tr("Проверить донат", "Check donation"),
            onClick = viewModel::submit,
            busy = state.busy,
            busyText = tr("Отправляем донат…", "Sending donation…"),
        )
        SlowHint(state.busy)
        if (pending != null) SecondaryButton(tr("Заполнить новый", "Start a new one"), { confirmAbandon.value = true }, enabled = !state.busy)
    }

    if (state.confirm) {
        ConfirmDialog(
            title = tr("Записать донат на ${parseMoney(state.amount)} ₽?", "Record a ${parseMoney(state.amount)} ₽ donation?"),
            text =
            tr("Удалить донат после этого нельзя", "A donation cannot be removed afterwards") +
                if (state.showOnWall) tr(", он появится на общей стене.", "; it will appear on the public wall.") else ".",
            confirmText = tr("Записать", "Record"),
            onConfirm = viewModel::send,
            onDismiss = viewModel::dismissConfirm,
        )
    }
    if (confirmAbandon.value) {
        ConfirmDialog(
            title = tr("Заполнить новый донат?", "Start a new donation?"),
            text = tr(
                "Прошлый мог записаться. Проверьте стену донатеров, чтобы не отправить его дважды.",
                "The previous one may be recorded. Check the donor wall so you don't send it twice.",
            ),
            confirmText = tr("Заполнить новый", "Start a new one"),
            onConfirm = {
                confirmAbandon.value = false
                viewModel.abandonPending()
            },
            onDismiss = { confirmAbandon.value = false },
        )
    }
}
