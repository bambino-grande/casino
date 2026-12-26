package ru.pogosian.kazik.rewards

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.rewards.business.exceptions.InvalidPrizeException
import ru.pogosian.kazik.rewards.business.prizes.Prize
import ru.pogosian.kazik.rewards.business.prizes.ROLL_BOUND
import ru.pogosian.kazik.rewards.business.prizes.Rarity
import ru.pogosian.kazik.rewards.business.prizes.rarityForRoll
import java.time.Instant
import java.util.UUID

class PrizeTest {
    private fun prize(file: String) = Prize(UUID.randomUUID(), UserId(UUID.randomUUID()), UUID.randomUUID(), file, Instant.now())

    @Test
    fun plainFileNameIsAccepted() {
        prize("capybara-1.png")
    }

    @Test
    fun pathsAreRejected() {
        assertThrows<InvalidPrizeException> { prize("../etc/passwd") }
        assertThrows<InvalidPrizeException> { prize("") }
    }

    @Test
    fun rollsGiveEveryRarityItsOwnChance() {
        val counts = (0 until ROLL_BOUND).groupingBy(::rarityForRoll).eachCount()

        assertEquals(mapOf(Rarity.SECRET to 1, Rarity.EPIC to 10, Rarity.RARE to 100, Rarity.COMMON to 9_889), counts)
    }

    @Test
    fun rarityComesFromTheFileName() {
        assertEquals(Rarity.SECRET, prize("secret-1.jpg").rarity)
        assertEquals(Rarity.RARE, prize("rare-2.jpg").rarity)
        assertEquals(Rarity.COMMON, prize("capybara-1.png").rarity)
    }
}
