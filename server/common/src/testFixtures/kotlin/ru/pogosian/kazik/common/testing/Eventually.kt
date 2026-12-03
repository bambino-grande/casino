package ru.pogosian.kazik.common.testing

import java.time.Duration

fun <T> eventually(timeout: Duration = Duration.ofSeconds(30), check: () -> T): T {
    val deadline = System.nanoTime() + timeout.toNanos()
    while (true) {
        try {
            return check()
        } catch (error: AssertionError) {
            if (System.nanoTime() > deadline) throw error
        } catch (exception: RuntimeException) {
            if (System.nanoTime() > deadline) throw exception
        }
        Thread.sleep(200)
    }
}
