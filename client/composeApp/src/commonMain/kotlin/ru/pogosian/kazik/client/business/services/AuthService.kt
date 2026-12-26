package ru.pogosian.kazik.client.business.services

import kotlinx.coroutines.flow.StateFlow
import ru.pogosian.kazik.client.infrastructure.repository.Session

interface AuthService {
    val session: StateFlow<Session?>

    suspend fun register(username: String, email: String, password: String)

    suspend fun login(username: String, password: String)

    fun logout()
}
