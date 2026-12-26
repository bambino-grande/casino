package ru.pogosian.kazik.client

import io.ktor.client.HttpClient
import ru.pogosian.kazik.client.business.services.AuthService
import ru.pogosian.kazik.client.business.services.AuthServiceImpl
import ru.pogosian.kazik.client.business.services.GameService
import ru.pogosian.kazik.client.business.services.GameServiceImpl
import ru.pogosian.kazik.client.business.services.PaymentService
import ru.pogosian.kazik.client.business.services.PaymentServiceImpl
import ru.pogosian.kazik.client.business.services.PrizeService
import ru.pogosian.kazik.client.business.services.PrizeServiceImpl
import ru.pogosian.kazik.client.business.services.SettingsService
import ru.pogosian.kazik.client.business.services.SettingsServiceImpl
import ru.pogosian.kazik.client.business.services.WalletService
import ru.pogosian.kazik.client.business.services.WalletServiceImpl
import ru.pogosian.kazik.client.infrastructure.KazikApi
import ru.pogosian.kazik.client.infrastructure.repository.KeyValueStore
import ru.pogosian.kazik.client.infrastructure.repository.PendingOperationRepository
import ru.pogosian.kazik.client.infrastructure.repository.SessionRepository
import ru.pogosian.kazik.client.infrastructure.repository.SettingsRepository
import ru.pogosian.kazik.client.presentation.sound.SoundPlayer
import ru.pogosian.kazik.client.presentation.sound.SwitchableSoundPlayer

class AppContainer(store: KeyValueStore, host: String, player: SoundPlayer) {
    private val sessions = SessionRepository(store, host)
    private val pending = PendingOperationRepository(store, sessions)
    private val api = KazikApi(HttpClient(), sessions)

    val settingsService: SettingsService = SettingsServiceImpl(SettingsRepository(store))
    val sounds: SoundPlayer = SwitchableSoundPlayer(player, settingsService)
    val authService: AuthService = AuthServiceImpl(api, sessions)
    val gameService: GameService = GameServiceImpl(api, pending)
    val walletService: WalletService = WalletServiceImpl(api)
    val paymentService: PaymentService = PaymentServiceImpl(api, pending)
    val prizeService: PrizeService = PrizeServiceImpl(api)
}
