package ru.pogosian.kazik.client.presentation.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.Validation
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.newIdempotencyKey
import ru.pogosian.kazik.client.business.parseMoney
import ru.pogosian.kazik.client.business.payments.Card
import ru.pogosian.kazik.client.business.payments.PendingTopUp
import ru.pogosian.kazik.client.business.services.PaymentService
import ru.pogosian.kazik.client.business.services.WalletService
import ru.pogosian.kazik.client.business.tr

private const val BALANCE_CHECKS = 8
private const val BALANCE_CHECK_DELAY_MS = 1_000L

data class TopUpForm(val amount: String, val number: String, val month: String, val year: String, val cvv: String)

data class TopUpErrors(val amount: String?, val number: String?, val month: String?, val year: String?, val cvv: String?) {
    val any get() = listOf(amount, number, month, year, cvv).any { it != null }
}

data class TopUpState(
    val form: TopUpForm,
    val errors: TopUpErrors,
    val busy: Boolean,
    val error: String?,
    val pending: PendingTopUp?,
    val confirm: Boolean,
    val paid: Money?,
    val balance: Money?,
    val crediting: Boolean,
)

private val NO_ERRORS = TopUpErrors(amount = null, number = null, month = null, year = null, cvv = null)

private fun initialState(pending: PendingTopUp?) = TopUpState(
    form = TopUpForm(amount = pending?.amount?.toPlainString().orEmpty(), number = "", month = "", year = "", cvv = ""),
    errors = NO_ERRORS,
    busy = false,
    error = null,
    pending = pending,
    confirm = false,
    paid = null,
    balance = null,
    crediting = false,
)

class TopUpViewModel(private val paymentService: PaymentService, private val walletService: WalletService) : ViewModel() {
    private val mutable = MutableStateFlow(initialState(paymentService.pendingTopUp))
    val state: StateFlow<TopUpState> = mutable

    fun edit(change: (TopUpForm) -> TopUpForm) = mutable.update { it.copy(form = change(it.form), errors = NO_ERRORS) }

    fun submit() {
        val current = mutable.value
        if (current.busy) return
        val form = current.form
        val errors = TopUpErrors(
            amount = Validation.amount(form.amount, Validation.TOP_UP_MIN, Validation.TOP_UP_MAX),
            number = Validation.cardNumber(form.number),
            month = Validation.expiryMonth(form.month),
            year = Validation.expiryYear(form.year),
            cvv = Validation.cvv(form.cvv),
        )
        mutable.update { it.copy(errors = errors, error = null) }
        if (errors.any) return
        if (current.pending != null) pay() else mutable.update { it.copy(confirm = true) }
    }

    fun dismissConfirm() = mutable.update { it.copy(confirm = false) }

    fun abandonPending() {
        paymentService.forgetPendingTopUp()
        mutable.update { it.copy(pending = null, error = null) }
    }

    fun pay() {
        val current = mutable.value
        if (current.busy) return
        val form = current.form
        val pending = current.pending ?: PendingTopUp(parseMoney(form.amount) ?: return, newIdempotencyKey("topup"))
        val card = Card(form.number, form.month.toInt(), form.year.toInt(), form.cvv)
        mutable.update { it.copy(busy = true, confirm = false, error = null) }
        viewModelScope.launch {
            val before = walletService.balanceOrNull()
            try {
                val payment = paymentService.topUp(pending, card)
                when (payment.status) {
                    "SUCCEEDED" -> {
                        mutable.value = initialState(null).copy(paid = payment.amount, balance = before, crediting = true)
                        awaitCredit(before, BALANCE_CHECKS)
                    }

                    "CREATED" -> mutable.update {
                        it.copy(busy = false, pending = pending, error = tr("Банк ещё обрабатывает платёж.", "The bank is still processing the payment."))
                    }

                    else -> {
                        mutable.update {
                            it.copy(busy = false, pending = null, error = tr("Платёж не прошёл. Деньги не списаны.", "Payment failed. You were not charged."))
                        }
                    }
                }
            } catch (e: ApiException) {
                mutable.update {
                    it.copy(busy = false, error = e.userMessage, pending = if (e.outcomeUnknown) pending else null)
                }
            }
        }
    }

    private suspend fun awaitCredit(before: Money?, checksLeft: Int) {
        if (checksLeft == 0) {
            mutable.update { it.copy(crediting = false) }
            return
        }
        delay(BALANCE_CHECK_DELAY_MS)
        val now = walletService.balanceOrNull()
        val credited = before != null && now != null && now != before
        mutable.update { it.copy(balance = now ?: it.balance, crediting = !credited) }
        if (!credited) awaitCredit(before ?: now, checksLeft - 1)
    }
}
