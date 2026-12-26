package ru.pogosian.kazik.client.business.services

import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.wallet.Wallet
import ru.pogosian.kazik.client.infrastructure.KazikApi

class WalletServiceImpl(private val api: KazikApi) : WalletService {
    override suspend fun wallet(): Wallet = api.wallet()

    override suspend fun balanceOrNull(): Money? = try {
        api.wallet().balance
    } catch (e: ApiException) {
        null
    }
}
