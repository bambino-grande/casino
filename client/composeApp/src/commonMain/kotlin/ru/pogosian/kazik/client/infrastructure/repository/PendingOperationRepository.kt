package ru.pogosian.kazik.client.infrastructure.repository

import kotlinx.serialization.json.Json
import ru.pogosian.kazik.client.business.games.PendingSpin
import ru.pogosian.kazik.client.business.payments.PendingDonation
import ru.pogosian.kazik.client.business.payments.PendingTopUp

class PendingOperationRepository(private val store: KeyValueStore, private val session: SessionRepository) {
    fun spin(machineCode: String): PendingSpin? = read("spin.$machineCode")

    fun save(operation: PendingSpin) = write("spin.${operation.machineCode}", Json.encodeToString(operation))

    fun clearSpin(machineCode: String) = write("spin.$machineCode", null)

    val topUp: PendingTopUp? get() = read("topUp")

    fun save(operation: PendingTopUp) = write("topUp", Json.encodeToString(operation))

    fun clearTopUp() = write("topUp", null)

    val donation: PendingDonation? get() = read("donation")

    fun save(operation: PendingDonation) = write("donation", Json.encodeToString(operation))

    fun clearDonation() = write("donation", null)

    private fun key(name: String) = "pending.${session.session.value?.username}.$name"

    private inline fun <reified T> read(name: String): T? = store.get(key(name))?.let { runCatching { Json.decodeFromString<T>(it) }.getOrNull() }

    private fun write(name: String, value: String?) = store.set(key(name), value)
}
