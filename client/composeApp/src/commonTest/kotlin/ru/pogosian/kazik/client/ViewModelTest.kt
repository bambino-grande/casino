package ru.pogosian.kazik.client

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.exceptions.FailureKind
import ru.pogosian.kazik.client.business.games.Lobby
import ru.pogosian.kazik.client.business.games.PendingSpin
import ru.pogosian.kazik.client.business.games.Round
import ru.pogosian.kazik.client.business.games.SlotMachine
import ru.pogosian.kazik.client.business.games.SpinResult
import ru.pogosian.kazik.client.business.moneyOf
import ru.pogosian.kazik.client.business.payments.Card
import ru.pogosian.kazik.client.business.payments.Payment
import ru.pogosian.kazik.client.business.payments.PendingDonation
import ru.pogosian.kazik.client.business.payments.PendingTopUp
import ru.pogosian.kazik.client.business.payments.WallEntry
import ru.pogosian.kazik.client.business.services.AuthService
import ru.pogosian.kazik.client.business.services.GameService
import ru.pogosian.kazik.client.business.services.PaymentService
import ru.pogosian.kazik.client.business.services.WalletService
import ru.pogosian.kazik.client.business.wallet.Wallet
import ru.pogosian.kazik.client.infrastructure.repository.Session
import ru.pogosian.kazik.client.presentation.PageViewModel
import ru.pogosian.kazik.client.presentation.auth.LoginViewModel
import ru.pogosian.kazik.client.presentation.donations.DonationViewModel
import ru.pogosian.kazik.client.presentation.spin.SpinViewModel
import ru.pogosian.kazik.client.presentation.wallet.TopUpViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MACHINE = "capy-classic"

private val TIMEOUT = ApiException(FailureKind.TIMEOUT, null)

private fun rejected(code: String) = ApiException(FailureKind.REJECTED, code, 422, null)

private class FakeAuth(private val registerError: ApiException?, private val loginError: ApiException?) : AuthService {
    val calls = mutableListOf<String>()
    override val session: StateFlow<Session?> = MutableStateFlow(null)

    override suspend fun register(username: String, email: String, password: String) {
        calls += "register"
        registerError?.let { throw it }
    }

    override suspend fun login(username: String, password: String) {
        calls += "login"
        loginError?.let { throw it }
    }

    override fun logout() = Unit
}

private class FakeGames(private val saved: PendingSpin?, private val answer: suspend (PendingSpin) -> SpinResult) : GameService {
    val spins = mutableListOf<PendingSpin>()

    override fun pendingSpin(machineCode: String): PendingSpin? = saved?.takeIf { it.machineCode == machineCode }

    override suspend fun lobby(): Lobby {
        val machine = SlotMachine(MACHINE, "Капибара Классик", moneyOf(1), moneyOf(500), emptyMap(), 2, 10, "LINE", 1, 1)
        return Lobby(listOf(machine), moneyOf(1000), moneyOf(100), null, emptyList())
    }

    override suspend fun rounds(page: Int): List<Round> = emptyList()

    override suspend fun spin(spin: PendingSpin): SpinResult {
        spins += spin
        return answer(spin)
    }

    override fun forgetPendingSpin(machineCode: String) = Unit
}

private class FakeWallet(private val balances: List<Money?>) : WalletService {
    private val left = balances.toMutableList()

    override suspend fun wallet(): Wallet = Wallet(moneyOf(100), "наеБАЛЛЫ")

    override suspend fun balanceOrNull(): Money? = if (left.size > 1) left.removeAt(0) else left.first()
}

private class FakePayments(private val status: String, private val error: ApiException?) : PaymentService {
    val topUps = mutableListOf<PendingTopUp>()
    val donations = mutableListOf<PendingDonation>()
    override val pendingTopUp: PendingTopUp? = null
    override val pendingDonation: PendingDonation? = null

    private fun payment(amount: Money) = Payment("id", "WALLET_TOP_UP", "Z_BANK", amount, status, null, null, "2026-12-25T10:00:00Z")

    override suspend fun payments(page: Int): List<Payment> = emptyList()

    override suspend fun topUp(topUp: PendingTopUp, card: Card): Payment {
        topUps += topUp
        error?.let { throw it }
        return payment(topUp.amount)
    }

    override suspend fun donate(donation: PendingDonation): Payment {
        donations += donation
        error?.let { throw it }
        return payment(donation.amount)
    }

    override suspend fun donationWall(page: Int): List<WallEntry> = emptyList()

    override fun forgetPendingTopUp() = Unit

    override fun forgetPendingDonation() = Unit
}

private fun won(spin: PendingSpin) = SpinResult(
    roundId = "round",
    reels = listOf("BELL", "BELL", "BELL"),
    bet = spin.bet,
    win = moneyOf(120),
    jackpotWin = Money(0),
    balanceAfter = moneyOf(210),
    animation = "COINS",
    replayed = false,
    status = "COMPLETED",
    prizePending = false,
    winningCells = listOf(0, 1, 2),
)

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    @BeforeTest
    fun replaceMain() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun restoreMain() = Dispatchers.resetMain()

    private fun registration(auth: FakeAuth) = LoginViewModel(auth).apply {
        toggleMode()
        username("player_1")
        email("player@example.com")
        password("long-enough")
        submit()
    }

    @Test
    fun `failed login after registration does not offer to register again`() = runTest {
        val auth = FakeAuth(registerError = null, loginError = TIMEOUT)
        val login = registration(auth)
        advanceUntilIdle()

        assertEquals(listOf("register", "login"), auth.calls)
        assertFalse(login.state.value.registration)
        assertNotNull(login.state.value.notice)
        assertFalse(login.state.value.busy)
    }

    @Test
    fun `rejected registration keeps the form and does not log in`() = runTest {
        val auth = FakeAuth(registerError = rejected("USERNAME_TAKEN"), loginError = null)
        val login = registration(auth)
        advanceUntilIdle()

        assertEquals(listOf("register"), auth.calls)
        assertTrue(login.state.value.registration)
        assertEquals("player_1", login.state.value.username)
        assertNotNull(login.state.value.error)
    }

    @Test
    fun `invalid form is not sent`() = runTest {
        val auth = FakeAuth(null, null)
        val login = LoginViewModel(auth).apply { submit() }
        advanceUntilIdle()

        assertTrue(auth.calls.isEmpty())
        assertNotNull(login.state.value.usernameError)
    }

    @Test
    fun `double tap places one bet and balance waits for the reels`() = runTest {
        val answer = CompletableDeferred<Unit>()
        val games = FakeGames(null) {
            answer.await()
            won(it)
        }
        val spin = SpinViewModel(games, FakeWallet(listOf(null)), MACHINE).apply { load() }
        advanceUntilIdle()
        spin.requestSpin()
        spin.confirmSpin()
        spin.requestSpin()
        spin.confirmSpin()
        advanceUntilIdle()
        answer.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, games.spins.size)
        assertEquals(moneyOf(100), spin.state.value.balance)
        spin.requestSpin()
        advanceUntilIdle()
        assertEquals(1, games.spins.size)

        spin.reelsStopped()
        assertEquals(moneyOf(210), spin.state.value.balance)
        assertFalse(spin.state.value.reelsMoving)
    }

    @Test
    fun `unknown spin is checked with the same key`() = runTest {
        val games = FakeGames(null) { throw TIMEOUT }
        val spin = SpinViewModel(games, FakeWallet(listOf(null)), MACHINE).apply { load() }
        advanceUntilIdle()
        spin.requestSpin()
        spin.confirmSpin()
        advanceUntilIdle()
        assertFalse(spin.state.value.reelsMoving)
        spin.requestSpin()
        spin.checkPending()
        advanceUntilIdle()

        assertEquals(2, games.spins.size)
        assertEquals(1, games.spins.map { it.key }.distinct().size)
        assertNotNull(spin.state.value.pending)
    }

    @Test
    fun `unconfirmed spin of one machine does not block another`() {
        val games = FakeGames(PendingSpin(MACHINE, moneyOf(10), "spin-12345678")) { won(it) }

        assertNotNull(SpinViewModel(games, FakeWallet(listOf(null)), MACHINE).state.value.pending)
        assertNull(SpinViewModel(games, FakeWallet(listOf(null)), "lucky-seven").state.value.pending)
    }

    private fun topUp(payments: FakePayments, balances: List<Money?>) = TopUpViewModel(payments, FakeWallet(balances)).apply {
        edit { it.copy(amount = "500", number = "4000000000000002", month = "10", year = "2029", cvv = "007") }
        submit()
        pay()
    }

    @Test
    fun `top up waits until the points arrive`() = runTest {
        val payments = FakePayments("SUCCEEDED", null)
        val topUp = topUp(payments, listOf(moneyOf(100), moneyOf(100), moneyOf(600)))
        advanceUntilIdle()

        assertEquals(moneyOf(500), topUp.state.value.paid)
        assertEquals(moneyOf(600), topUp.state.value.balance)
        assertFalse(topUp.state.value.crediting)
    }

    @Test
    fun `first balance read after the payment is not taken for the credit`() = runTest {
        val topUp = topUp(FakePayments("SUCCEEDED", null), listOf(null, moneyOf(100), moneyOf(100), moneyOf(600)))
        advanceUntilIdle()

        assertEquals(moneyOf(600), topUp.state.value.balance)
    }

    @Test
    fun `unknown top up is repeated with the same key and a declined one with a new key`() = runTest {
        val lost = FakePayments("SUCCEEDED", TIMEOUT)
        topUp(lost, listOf(null)).apply {
            advanceUntilIdle()
            submit()
            advanceUntilIdle()
        }
        assertEquals(2, lost.topUps.size)
        assertEquals(1, lost.topUps.distinct().size)

        val declined = FakePayments("FAILED", rejected("CARD_INSUFFICIENT_FUNDS"))
        topUp(declined, listOf(null)).apply {
            advanceUntilIdle()
            submit()
            pay()
            advanceUntilIdle()
        }
        assertEquals(2, declined.topUps.map { it.key }.distinct().size)
    }

    @Test
    fun `donation form survives an error`() = runTest {
        val payments = FakePayments("SUCCEEDED", TIMEOUT)
        val donation = DonationViewModel(payments).apply {
            amount("300")
            message("на корм")
            submit()
            send()
        }
        advanceUntilIdle()

        assertEquals("на корм", donation.state.value.message)
        assertEquals(payments.donations.single(), donation.state.value.pending)
    }

    @Test
    fun `list keeps loaded pages when the next one fails`() = runTest {
        val pages = PageViewModel { page -> if (page == 0) List(20) { it } else throw TIMEOUT }
        pages.refresh()
        advanceUntilIdle()
        pages.loadMore()
        advanceUntilIdle()

        assertEquals(20, pages.state.value.items?.size)
        assertTrue(pages.state.value.hasMore)
        assertNotNull(pages.state.value.error)
    }
}
