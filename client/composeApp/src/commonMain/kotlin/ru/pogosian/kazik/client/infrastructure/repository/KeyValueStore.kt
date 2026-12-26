package ru.pogosian.kazik.client.infrastructure.repository

interface KeyValueStore {
    fun get(key: String): String?

    fun set(key: String, value: String?)
}
