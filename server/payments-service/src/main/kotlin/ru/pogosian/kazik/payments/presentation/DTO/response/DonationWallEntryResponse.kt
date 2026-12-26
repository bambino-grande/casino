package ru.pogosian.kazik.payments.presentation.DTO.response

import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class DonationWallEntryResponse(
    val paymentId: UUID,
    val donorName: String,
    val message: String?,
    val amount: BigDecimal,
    val donatedAt: Instant,
    @field:Schema(description = "подтверждён ли перевод. всегда false: переводы по СБП сервер не проверяет")
    val transferConfirmed: Boolean,
)
