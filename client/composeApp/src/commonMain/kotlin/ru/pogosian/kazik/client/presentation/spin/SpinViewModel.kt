package ru.pogosian.kazik.client.presentation.spin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.Validation
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.games.PendingSpin
import ru.pogosian.kazik.client.business.games.SlotMachine
import ru.pogosian.kazik.client.business.games.SpinResult
import ru.pogosian.kazik.client.business.newIdempotencyKey
import ru.pogosian.kazik.client.business.parseMoney
import ru.pogosian.kazik.client.business.services.GameService
import ru.pogosian.kazik.client.business.services.WalletService

data class SpinState(
    val machine: SlotMachine?,
    val balance: Money?,
    val nextBalance: Money?,
    val loading: Boolean,
    val loadError: String?,
    val bet: String,
    val betError: String?,
    val spinning: Boolean,
    val reelsMoving: Boolean,
    val result: SpinResult?,
    val error: String?,
    val pending: PendingSpin?,
    val confirmBet: Money?,
    val confirmedBet: Money?,
    val showJackpot: Boolean,
)

class SpinViewModel(private val gameService: GameService, private val walletService: WalletService, private val machineCode: String) : ViewModel() {
    private val mutable = MutableStateFlow(
        SpinState(
            machine = null,
            balance = null,
            nextBalance = null,
            loading = false,
            loadError = null,
            bet = "10",
            betError = null,
            spinning = false,
            reelsMoving = false,
            result = null,
            error = null,
            pending = gameService.pendingSpin(machineCode),
            confirmBet = null,
            confirmedBet = null,
            showJackpot = false,
        ),
    )
    val state: StateFlow<SpinState> = mutable

    fun load() {
        if (mutable.value.loading) return
        mutable.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val lobby = gameService.lobby()
                mutable.update {
                    it.copy(
                        loading = false,
                        machine = lobby.machines.firstOrNull { machine -> machine.code == machineCode },
                        balance = if (it.reelsMoving) it.balance else lobby.balance,
                    )
                }
            } catch (e: ApiException) {
                mutable.update { it.copy(loading = false, loadError = e.userMessage) }
            }
        }
    }

    fun bet(value: String) = mutable.update { it.copy(bet = value, betError = null) }

    fun requestSpin() {
        val current = mutable.value
        val machine = current.machine ?: return
        if (current.reelsMoving || current.pending != null) return
        val error = Validation.amount(current.bet, machine.minBet, machine.maxBet)
        if (error != null) {
            mutable.update { it.copy(betError = error) }
            return
        }
        val bet = parseMoney(current.bet) ?: return
        if (bet == current.confirmedBet) start(bet) else mutable.update { it.copy(confirmBet = bet) }
    }

    fun confirmSpin() {
        val bet = mutable.value.confirmBet ?: return
        mutable.update { it.copy(confirmBet = null, confirmedBet = bet) }
        start(bet)
    }

    fun dismissConfirm() = mutable.update { it.copy(confirmBet = null) }

    fun dismissJackpot() = mutable.update { it.copy(showJackpot = false) }

    private fun start(bet: Money) = send(PendingSpin(machineCode, bet, newIdempotencyKey("spin")))

    fun checkPending() {
        send(mutable.value.pending ?: return)
    }

    fun forgetPending() {
        gameService.forgetPendingSpin(machineCode)
        mutable.update { it.copy(pending = null, error = null) }
    }

    fun reelsStopped() = mutable.update {
        if (it.spinning) it else it.copy(reelsMoving = false, balance = it.nextBalance ?: it.balance, nextBalance = null)
    }

    private fun send(spin: PendingSpin) {
        if (mutable.value.spinning) return
        mutable.update { it.copy(spinning = true, reelsMoving = true, error = null, result = null) }
        viewModelScope.launch {
            try {
                val result = gameService.spin(spin)
                val balance = result.balanceAfter ?: walletService.balanceOrNull()
                mutable.update {
                    it.copy(
                        spinning = false,
                        result = result,
                        nextBalance = balance,
                        pending = if (result.finished) null else spin,
                        showJackpot = result.prizePending,
                    )
                }
            } catch (e: ApiException) {
                mutable.update {
                    it.copy(spinning = false, reelsMoving = false, error = e.userMessage, pending = if (e.outcomeUnknown) spin else null)
                }
            }
        }
    }
}
