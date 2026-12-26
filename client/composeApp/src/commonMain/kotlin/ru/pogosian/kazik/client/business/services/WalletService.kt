package ru.pogosian.kazik.client.business.services

import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.wallet.Wallet

interface WalletService {
    suspend fun wallet(): Wallet

    suspend fun balanceOrNull(): Money?
}
