package ru.pogosian.kazik.client.infrastructure.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val SESSION = "session"

@Serializable
data class Session(val username: String, val accessToken: String, val refreshToken: String)

class SessionRepository(private val store: KeyValueStore, val host: String) {
    private val state = MutableStateFlow(
        store.get(SESSION)?.let { runCatching { Json.decodeFromString<Session>(it) }.getOrNull() },
    )
    val session: StateFlow<Session?> = state

    fun save(session: Session) {
        store.set(SESSION, Json.encodeToString(session))
        state.value = session
    }

    fun replace(current: Session, updated: Session?): Boolean {
        if (!state.compareAndSet(current, updated)) return false
        store.set(SESSION, updated?.let { Json.encodeToString(it) })
        return true
    }

    fun clear() {
        store.set(SESSION, null)
        state.value = null
    }
}
