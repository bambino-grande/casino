package ru.pogosian.kazik.identity.business.providers

import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.identity.business.accounts.NewAccount

interface IdentityProvider {
    fun register(account: NewAccount): UserId
}
