package ru.pogosian.kazik.rewards.business.prizes

const val ROLL_BOUND = 10_000

enum class Rarity(val prefix: String, val weight: Int) {
    SECRET("secret", 1),
    EPIC("epic", 10),
    RARE("rare", 100),
    COMMON("common", 9_889),
}

fun rarityOfFile(fileName: String): Rarity? = Rarity.entries.firstOrNull { fileName.startsWith("${it.prefix}-") }

fun rarityForRoll(roll: Int): Rarity {
    val upperBounds = Rarity.entries.runningFold(0) { sum, rarity -> sum + rarity.weight }.drop(1)
    return Rarity.entries.zip(upperBounds).firstOrNull { (_, bound) -> roll < bound }?.first ?: Rarity.COMMON
}
