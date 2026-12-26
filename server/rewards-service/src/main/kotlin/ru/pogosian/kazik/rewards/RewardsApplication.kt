package ru.pogosian.kazik.rewards

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["ru.pogosian.kazik.rewards", "ru.pogosian.kazik.common"])
class RewardsApplication

fun main(args: Array<String>) {
    runApplication<RewardsApplication>(*args)
}
