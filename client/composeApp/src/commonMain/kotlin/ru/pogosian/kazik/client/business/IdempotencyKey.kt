package ru.pogosian.kazik.client.business

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
fun newIdempotencyKey(prefix: String): String = "$prefix-${Uuid.random()}"
