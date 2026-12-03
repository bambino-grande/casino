package ru.pogosian.kazik.games

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["ru.pogosian.kazik.games", "ru.pogosian.kazik.common"])
class GamesApplication

fun main(args: Array<String>) {
    runApplication<GamesApplication>(*args)
}
