package ru.pogosian.kazik.client.infrastructure.DTO.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(val code: String?, val message: String?)

@Serializable
data class TokenResponse(@SerialName("access_token") val accessToken: String, @SerialName("refresh_token") val refreshToken: String)
