package ru.pogosian.kazik.rewards

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import ru.pogosian.kazik.rewards.business.exceptions.NoPrizeImagesException
import ru.pogosian.kazik.rewards.business.exceptions.PrizeImageMissingException
import ru.pogosian.kazik.rewards.infrastructure.config.RewardsProperties
import ru.pogosian.kazik.rewards.infrastructure.images.VolumePrizeImages
import java.nio.file.Files
import java.nio.file.Path

class VolumePrizeImagesTest {
    @TempDir
    lateinit var directory: Path

    private fun images() = VolumePrizeImages(RewardsProperties(directory.toString()))

    @Test
    fun emptyDirectoryHasNothingToGive() {
        assertThrows<NoPrizeImagesException> { images().pick() }
    }

    @Test
    fun missingOrForeignFileIsNotServed() {
        assertThrows<PrizeImageMissingException> { images().read("gone.png") }
        assertThrows<PrizeImageMissingException> { images().read("../secret.png") }
    }

    @Test
    fun pictureFromTheDirectoryIsPicked() {
        Files.write(directory.resolve("sample.svg"), byteArrayOf(1))

        assertEquals("sample.svg", images().pick().fileName)
        assertEquals("image/svg+xml", images().read("sample.svg").contentType)
    }
}
