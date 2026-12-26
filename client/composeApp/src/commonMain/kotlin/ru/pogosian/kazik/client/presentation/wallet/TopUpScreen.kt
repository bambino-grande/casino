package ru.pogosian.kazik.client.presentation.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.pogosian.kazik.client.business.Validation
import ru.pogosian.kazik.client.business.parseMoney
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.ConfirmDialog
import ru.pogosian.kazik.client.presentation.components.ErrorBlock
import ru.pogosian.kazik.client.presentation.components.PaymentTheme
import ru.pogosian.kazik.client.presentation.components.Screen
import ru.pogosian.kazik.client.presentation.components.SecondaryButton
import ru.pogosian.kazik.client.presentation.components.SlowHint

@Composable
fun TopUpScreen(viewModel: TopUpViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val confirmAbandon = rememberSaveable { mutableStateOf(false) }

    val cardStep = rememberSaveable { mutableStateOf(false) }
    val amountError = rememberSaveable { mutableStateOf<String?>(null) }
    val onCard = cardStep.value || state.pending != null

    PaymentTheme {
        Screen(plain = true, title = tr("Пополнение", "Top-up"), onBack = {
            if (cardStep.value && state.pending == null && !state.busy &&
                state.paid == null
            ) {
                cardStep.value = false
            } else {
                onBack()
            }
        }) {
            val paid = state.paid
            if (paid != null) {
                PaymentSuccess(paid, state.balance, state.crediting)
                BigButton(tr("Готово", "Done"), onBack)
                return@Screen
            }

            val pending = state.pending
            val form = state.form
            val editable = !state.busy
            if (pending != null && !state.busy) {
                ErrorBlock(
                    tr(
                        "Оплата на ${pending.amount} ₽ не подтверждена. Введите ту же карту и нажмите «Проверить оплату»: ",
                        "The ${pending.amount} ₽ payment is not confirmed. Enter the same card and tap “Check payment”: ",
                    ) +
                        tr("второго списания не будет.", "you won't be charged twice."),
                )
            }
            Recipient()
            if (!onCard) {
                AmountInput(form.amount, { value ->
                    amountError.value = null
                    viewModel.edit { it.copy(amount = value) }
                }, amountError.value)
                BigButton(tr("Дальше", "Next"), {
                    amountError.value = Validation.amount(form.amount, Validation.TOP_UP_MIN, Validation.TOP_UP_MAX)
                    if (amountError.value == null) cardStep.value = true
                })
                return@Screen
            }
            Text(
                tr("К оплате: ${parseMoney(form.amount) ?: form.amount} ₽", "To pay: ${parseMoney(form.amount) ?: form.amount} ₽"),
                style = MaterialTheme.typography.headlineMedium,
            )
            BankCard {
                CardField(
                    form.number,
                    { value -> viewModel.edit { it.copy(number = value.filter(Char::isDigit).take(16)) } },
                    tr("Номер карты Z-банка", "Z-Bank card number"),
                    state.errors.number,
                    enabled = editable,
                    transformation = CardNumberSpacing,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardField(
                        form.month,
                        { value -> viewModel.edit { it.copy(month = value.filter(Char::isDigit).take(2)) } },
                        tr("Месяц", "Month"),
                        state.errors.month,
                        Modifier.weight(1f),
                        editable,
                    )
                    CardField(
                        form.year,
                        { value -> viewModel.edit { it.copy(year = value.filter(Char::isDigit).take(4)) } },
                        tr("Год", "Year"),
                        state.errors.year,
                        Modifier.weight(1.3f),
                        editable,
                    )
                    CardField(
                        form.cvv,
                        { value -> viewModel.edit { it.copy(cvv = value.filter(Char::isDigit).take(3)) } },
                        "CVV",
                        state.errors.cvv,
                        Modifier.weight(1f),
                        editable,
                        PasswordVisualTransformation(),
                    )
                }
            }
            state.error?.let { ErrorBlock(it) }
            val amount = parseMoney(form.amount)
            BigButton(
                text = when {
                    pending != null -> tr("Проверить оплату", "Check payment")
                    amount != null -> tr("Оплатить $amount ₽", "Pay $amount ₽")
                    else -> tr("Оплатить", "Pay")
                },
                onClick = viewModel::submit,
                busy = state.busy,
            )
            SlowHint(state.busy)
            if (pending != null) SecondaryButton(tr("Начать новую оплату", "Start a new payment"), { confirmAbandon.value = true }, enabled = !state.busy)
            Text(
                tr(
                    "1 ₽ = 1 наеБАЛЛ. Вывести баллы обратно в рубли нельзя. Данные карты не сохраняются.",
                    "1 ₽ = 1 naeBALL. Points can't be cashed out. Card details are not stored.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.confirm) {
            ConfirmSheet(
                amount = parseMoney(state.form.amount),
                cardTail = state.form.number.takeLast(4),
                onConfirm = viewModel::pay,
                onDismiss = viewModel::dismissConfirm,
            )
        }
        if (confirmAbandon.value) {
            ConfirmDialog(
                title = tr("Начать новую оплату?", "Start a new payment?"),
                text = tr(
                    "Прошлая могла пройти. Сначала проверьте «Мои платежи», иначе деньги могут списаться дважды.",
                    "The previous one may have gone through. Check “My payments” first, or you could pay twice.",
                ),
                confirmText = tr("Начать новую", "Start new"),
                onConfirm = {
                    confirmAbandon.value = false
                    viewModel.abandonPending()
                },
                onDismiss = { confirmAbandon.value = false },
            )
        }
    }
}
