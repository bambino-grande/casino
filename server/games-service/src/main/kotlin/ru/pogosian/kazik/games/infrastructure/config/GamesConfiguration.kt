package ru.pogosian.kazik.games.infrastructure.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.games.business.jackpot.JackpotPolicy
import ru.pogosian.kazik.games.business.slots.FiveReelRules
import ru.pogosian.kazik.games.business.slots.GridRules
import ru.pogosian.kazik.games.business.slots.LineRules
import ru.pogosian.kazik.games.business.slots.Paytable
import ru.pogosian.kazik.games.business.slots.ReelStrip
import ru.pogosian.kazik.games.business.slots.RespinRules
import ru.pogosian.kazik.games.business.slots.SlotMachine
import ru.pogosian.kazik.games.business.slots.SlotMachineCatalog
import ru.pogosian.kazik.games.business.slots.Symbol
import java.time.Duration

@ConfigurationProperties(prefix = "kazik.games")
data class GamesProperties(val jackpotContributionBasisPoints: Int, val recovery: RecoveryProperties, val lobby: LobbyProperties)

data class RecoveryProperties(
    val enabled: Boolean,
    val interval: Duration,
    val stuckAfter: Duration,
    val batchSize: Int,
    val parallelism: Int,
    val shutdownTimeout: Duration,
)

data class LobbyProperties(val timeout: Duration)

@Configuration
@EnableConfigurationProperties(GamesProperties::class)
class GamesConfiguration {
    @Bean
    fun slotMachineCatalog(): SlotMachineCatalog = SlotMachineCatalog(
        listOf(
            SlotMachine(
                code = "capy-classic",
                title = "Капибара Классик",
                paytableVersion = 1,
                minBet = naeBallsOf(1),
                maxBet = naeBallsOf(500),
                strip = ReelStrip(
                    mapOf(
                        Symbol.CHERRY to 7,
                        Symbol.LEMON to 6,
                        Symbol.BELL to 5,
                        Symbol.DIAMOND to 3,
                        Symbol.SEVEN to 2,
                        Symbol.CAPY to 1,
                    ),
                ),
                rules = LineRules(
                    Paytable(
                        threeOfKind = mapOf(
                            Symbol.CHERRY to 6,
                            Symbol.LEMON to 8,
                            Symbol.BELL to 12,
                            Symbol.DIAMOND to 40,
                            Symbol.SEVEN to 100,
                        ),
                        twoCherries = 2,
                        twoCapybaras = 10,
                        fourFactor = 1,
                        fiveFactor = 1,
                    ),
                ),
                bigWinMultiplier = 40,
            ),
            SlotMachine(
                code = "fruit-party",
                title = "Фруктовое Поле",
                paytableVersion = 2,
                minBet = naeBallsOf(1),
                maxBet = naeBallsOf(100),
                strip = ReelStrip(
                    mapOf(
                        Symbol.CHERRY to 7,
                        Symbol.LEMON to 6,
                        Symbol.BELL to 5,
                        Symbol.DIAMOND to 3,
                        Symbol.SEVEN to 2,
                        Symbol.CAPY to 1,
                    ),
                ),
                rules = GridRules(
                    Paytable(
                        threeOfKind = mapOf(
                            Symbol.CHERRY to 2,
                            Symbol.LEMON to 4,
                            Symbol.BELL to 4,
                            Symbol.DIAMOND to 14,
                            Symbol.SEVEN to 30,
                        ),
                        twoCherries = 0,
                        twoCapybaras = 0,
                        fourFactor = 1,
                        fiveFactor = 1,
                    ),
                ),
                bigWinMultiplier = 14,
            ),
            SlotMachine(
                code = "diamond-bath",
                title = "Алмазная Пятёрка",
                paytableVersion = 2,
                minBet = naeBallsOf(10),
                maxBet = naeBallsOf(500),
                strip = ReelStrip(
                    mapOf(
                        Symbol.CHERRY to 6,
                        Symbol.LEMON to 5,
                        Symbol.BELL to 4,
                        Symbol.DIAMOND to 3,
                        Symbol.SEVEN to 2,
                        Symbol.CAPY to 2,
                    ),
                ),
                rules = FiveReelRules(
                    Paytable(
                        threeOfKind = mapOf(
                            Symbol.CHERRY to 6,
                            Symbol.LEMON to 8,
                            Symbol.BELL to 12,
                            Symbol.DIAMOND to 24,
                            Symbol.SEVEN to 40,
                        ),
                        twoCherries = 2,
                        twoCapybaras = 4,
                        fourFactor = 4,
                        fiveFactor = 15,
                    ),
                ),
                bigWinMultiplier = 48,
            ),
            SlotMachine(
                code = "lucky-seven",
                title = "Семёрка с Перекрутом",
                paytableVersion = 2,
                minBet = naeBallsOf(5),
                maxBet = naeBallsOf(1000),
                strip = ReelStrip(
                    mapOf(
                        Symbol.CHERRY to 6,
                        Symbol.LEMON to 5,
                        Symbol.BELL to 4,
                        Symbol.DIAMOND to 3,
                        Symbol.SEVEN to 3,
                        Symbol.CAPY to 1,
                    ),
                ),
                rules = RespinRules(
                    Paytable(
                        threeOfKind = mapOf(
                            Symbol.CHERRY to 3,
                            Symbol.LEMON to 5,
                            Symbol.BELL to 7,
                            Symbol.DIAMOND to 10,
                            Symbol.SEVEN to 20,
                        ),
                        twoCherries = 1,
                        twoCapybaras = 2,
                        fourFactor = 1,
                        fiveFactor = 1,
                    ),
                ),
                bigWinMultiplier = 20,
            ),
        ),
    )

    @Bean
    fun jackpotPolicy(properties: GamesProperties): JackpotPolicy = JackpotPolicy(properties.jackpotContributionBasisPoints)
}
