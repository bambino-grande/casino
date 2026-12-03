package ru.pogosian.kazik.games.presentation.Controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import ru.pogosian.kazik.common.security.CurrentUserProvider
import ru.pogosian.kazik.games.business.services.LobbyService
import ru.pogosian.kazik.games.presentation.DTO.response.LobbyResponse
import ru.pogosian.kazik.games.presentation.mapper.GameMapper

@RestController
@RequestMapping("/api/v1/games")
@Tag(name = "slots", description = "слоты: список автоматов, спин и лобби")
class LobbyController(private val lobbyService: LobbyService, private val currentUserProvider: CurrentUserProvider, private val gameMapper: GameMapper) {
    @GetMapping("/lobby")
    @Operation(
        summary = "лобби",
        description = "всё для главного экрана одним запросом: автоматы, джекпот, баланс (wallet-service) и призы (rewards-service). " +
            "соседние сервисы опрашиваются параллельно; если какой-то недоступен, его поле null, а имя в unavailable",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "лобби", content = [Content(schema = Schema(implementation = LobbyResponse::class))]),
        ApiResponse(responseCode = "401", description = "пользователь не авторизован"),
    )
    suspend fun getLobby(): LobbyResponse {
        val user = currentUserProvider.current()
        return withContext(MDCContext()) { gameMapper.toDto(lobbyService.getLobby(user.id)) }
    }
}
