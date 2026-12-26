package ru.pogosian.kazik.client.presentation.donations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.pogosian.kazik.client.business.Validation
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.newIdempotencyKey
import ru.pogosian.kazik.client.business.parseMoney
import ru.pogosian.kazik.client.business.payments.Payment
import ru.pogosian.kazik.client.business.payments.PendingDonation
import ru.pogosian.kazik.client.business.services.PaymentService

data class DonationState(
    val amount: String,
    val donorName: String,
    val message: String,
    val showOnWall: Boolean,
    val amountError: String?,
    val nameError: String?,
    val messageError: String?,
    val busy: Boolean,
    val error: String?,
    val pending: PendingDonation?,
    val confirm: Boolean,
    val created: Payment?,
)

private fun formOf(pending: PendingDonation?) = DonationState(
    amount = pending?.amount?.toPlainString().orEmpty(),
    donorName = pending?.donorName.orEmpty(),
    message = pending?.message.orEmpty(),
    showOnWall = pending?.showOnWall ?: true,
    amountError = null,
    nameError = null,
    messageError = null,
    busy = false,
    error = null,
    pending = pending,
    confirm = false,
    created = null,
)

class DonationViewModel(private val paymentService: PaymentService) : ViewModel() {
    private val mutable = MutableStateFlow(formOf(paymentService.pendingDonation))
    val state: StateFlow<DonationState> = mutable

    fun amount(value: String) = mutable.update { it.copy(amount = value, amountError = null) }

    fun donorName(value: String) = mutable.update { it.copy(donorName = value, nameError = null) }

    fun message(value: String) = mutable.update { it.copy(message = value, messageError = null) }

    fun showOnWall(value: Boolean) = mutable.update { it.copy(showOnWall = value) }

    fun submit() {
        val current = mutable.value
        if (current.busy) return
        val checked = current.copy(
            amountError = Validation.amount(current.amount, Validation.DONATION_MIN, Validation.DONATION_MAX),
            nameError = Validation.maxLength(current.donorName.trim(), Validation.DONOR_NAME_MAX),
            messageError = Validation.maxLength(current.message.trim(), Validation.MESSAGE_MAX),
            error = null,
        )
        mutable.value = checked
        if (listOf(checked.amountError, checked.nameError, checked.messageError).any { it != null }) return
        if (current.pending != null) send() else mutable.update { it.copy(confirm = true) }
    }

    fun dismissConfirm() = mutable.update { it.copy(confirm = false) }

    fun abandonPending() {
        paymentService.forgetPendingDonation()
        mutable.update { it.copy(pending = null, error = null) }
    }

    fun send() {
        val current = mutable.value
        if (current.busy) return
        val donation = current.pending ?: PendingDonation(
            amount = parseMoney(current.amount) ?: return,
            donorName = current.donorName,
            message = current.message,
            showOnWall = current.showOnWall,
            key = newIdempotencyKey("donate"),
        )
        mutable.update { it.copy(busy = true, confirm = false, error = null) }
        viewModelScope.launch {
            try {
                val payment = paymentService.donate(donation)
                mutable.value = formOf(null).copy(created = payment)
            } catch (e: ApiException) {
                mutable.update {
                    it.copy(busy = false, error = e.userMessage, pending = if (e.outcomeUnknown) donation else null)
                }
            }
        }
    }

    fun another() {
        mutable.value = formOf(null)
    }
}
