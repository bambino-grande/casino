package ru.pogosian.kazik.games.presentation.Controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import ru.pogosian.kazik.games.business.services.RoundService
import ru.pogosian.kazik.games.presentation.DTO.response.SlotMachineResponse
import ru.pogosian.kazik.games.presentation.mapper.GameMapper

@RestController
@RequestMapping("/api/v1/games/slots")
@Tag(name = "slots", description = "слоты: список автоматов, спин и лобби")
class SlotController(private val roundService: RoundService, private val gameMapper: GameMapper) {
    @GetMapping
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    @Operation(summary = "список автоматов", description = "возвращает автоматы с лимитами ставок, таблицей выплат и теоретическим RTP")
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "автоматы",
            content = [Content(array = ArraySchema(schema = Schema(implementation = SlotMachineResponse::class)))],
        ),
        ApiResponse(responseCode = "401", description = "пользователь не авторизован"),
    )
    fun getMachines(): List<SlotMachineResponse> = roundService.getMachines().map(gameMapper::toDto)
}
