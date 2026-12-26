package ru.pogosian.kazik.client

import android.content.Context
import android.os.Build
import ru.pogosian.kazik.client.infrastructure.repository.KeyValueStore

private class PreferencesStore(context: Context) : KeyValueStore {
    private val preferences = context.getSharedPreferences("kazik", Context.MODE_PRIVATE)

    override fun get(key: String): String? = preferences.getString(key, null)

    override fun set(key: String, value: String?) {
        preferences.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }
}

private fun serverHost(): String = if (Build.HARDWARE == "ranchu") "10.0.2.2" else "localhost"

fun appContainer(application: Context, host: String): AppContainer =
    AppContainer(PreferencesStore(application), host.ifEmpty { serverHost() }, AndroidSoundPlayer(application))
