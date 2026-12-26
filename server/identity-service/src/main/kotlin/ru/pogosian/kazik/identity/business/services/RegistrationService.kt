package ru.pogosian.kazik.identity.business.services

import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.identity.business.accounts.NewAccount

interface RegistrationService {
    fun register(account: NewAccount): UserId
}
