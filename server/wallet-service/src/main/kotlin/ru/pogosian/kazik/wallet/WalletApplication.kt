package ru.pogosian.kazik.wallet

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication(scanBasePackages = ["ru.pogosian.kazik.wallet", "ru.pogosian.kazik.common"])
class WalletApplication

fun main(args: Array<String>) {
    runApplication<WalletApplication>(*args)
}
