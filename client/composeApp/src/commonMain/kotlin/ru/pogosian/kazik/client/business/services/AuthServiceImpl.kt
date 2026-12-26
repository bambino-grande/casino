package ru.pogosian.kazik.client.business.services

import kotlinx.coroutines.flow.StateFlow
import ru.pogosian.kazik.client.infrastructure.KazikApi
import ru.pogosian.kazik.client.infrastructure.repository.Session
import ru.pogosian.kazik.client.infrastructure.repository.SessionRepository

class AuthServiceImpl(private val api: KazikApi, private val sessions: SessionRepository) : AuthService {
    override val session: StateFlow<Session?> get() = sessions.session

    override suspend fun register(username: String, email: String, password: String) = api.register(username, email, password)

    override suspend fun login(username: String, password: String) = api.login(username, password)

    override fun logout() = api.logout()
}
