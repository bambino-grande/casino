package ru.pogosian.kazik.games.presentation.Controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import ru.pogosian.kazik.common.business.IDEMPOTENCY_KEY_HEADER
import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.common.security.CurrentUserProvider
import ru.pogosian.kazik.games.business.services.SpinService
import ru.pogosian.kazik.games.presentation.DTO.request.SpinRequest
import ru.pogosian.kazik.games.presentation.DTO.response.SpinResponse
import ru.pogosian.kazik.games.presentation.mapper.GameMapper

@RestController
@RequestMapping("/api/v1/games/slots")
@Tag(name = "slots", description = "слоты: список автоматов, спин и лобби")
class SpinController(private val spinService: SpinService, private val currentUserProvider: CurrentUserProvider, private val gameMapper: GameMapper) {
    @PostMapping("/{machineCode}/spins")
    @Operation(
        summary = "крутануть барабаны",
        description = "списывает ставку в wallet-service, крутит барабаны и зачисляет выигрыш. повтор с тем же Idempotency-Key " +
            "возвращает тот же раунд и не списывает ставку второй раз. джекпот — три CAPY на линии " +
            "(на пяти барабанах четыре подряд слева) и анимация CAPYBARA_RAIN, картинку-приз rewards-service " +
            "выдаёт асинхронно. при 503 раунд не потерян: повторите запрос с тем же ключом или подождите — сервис доведёт его сам",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "результат раунда", content = [Content(schema = Schema(implementation = SpinResponse::class))]),
        ApiResponse(responseCode = "400", description = "некорректная ставка или Idempotency-Key"),
        ApiResponse(responseCode = "401", description = "пользователь не авторизован"),
        ApiResponse(responseCode = "403", description = "недостаточно прав"),
        ApiResponse(responseCode = "404", description = "автомат не найден"),
        ApiResponse(responseCode = "409", description = "ключ уже использован с другой ставкой или раунд ещё выполняется"),
        ApiResponse(responseCode = "422", description = "не хватает наеБАЛЛОВ"),
        ApiResponse(responseCode = "503", description = "кошелёк временно недоступен, раунд будет завершён автоматически"),
    )
    suspend fun spin(
        @PathVariable machineCode: String,
        @Parameter(description = "уникальный ключ попытки, 8..64 символа", example = "spin-0001-a1b2")
        @RequestHeader(IDEMPOTENCY_KEY_HEADER) idempotencyKey: String,
        @RequestBody request: SpinRequest,
    ): SpinResponse {
        val user = currentUserProvider.current()
        val bet = naeBallsOf(request.bet)
        val key = IdempotencyKey(idempotencyKey)
        return withContext(MDCContext()) { gameMapper.toDto(spinService.spin(user.id, machineCode, bet, key)) }
    }
}
