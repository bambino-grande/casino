package ru.pogosian.kazik.rewards

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.rewards.business.exceptions.InvalidPrizeException
import ru.pogosian.kazik.rewards.business.prizes.Prize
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
}
