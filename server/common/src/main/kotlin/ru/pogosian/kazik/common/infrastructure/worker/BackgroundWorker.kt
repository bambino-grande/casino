package ru.pogosian.kazik.common.infrastructure.worker

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import org.springframework.context.SmartLifecycle
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration

abstract class BackgroundWorker(
    private val name: String,
    private val interval: Duration,
    private val shutdownTimeout: Duration,
    private val enabled: Boolean,
) : SmartLifecycle {
    private val log = LoggerFactory.getLogger(javaClass)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineName(name))
    private val job = AtomicReference<Job?>(null)

    abstract suspend fun runOnce()

    override fun start() {
        if (!enabled) {
            log.info("[WORKER] {} is disabled", name)
            return
        }
        job.set(
            scope.launch {
                log.info("[WORKER] {} started, interval {}", name, interval)
                while (isActive) {
                    try {
                        runOnce()
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (exception: Exception) {
                        log.error("[WORKER] {} iteration failed", name, exception)
                    }
                    delay(interval)
                }
            },
        )
    }

    override fun stop() {
        val running = job.getAndSet(null) ?: return
        log.info("[WORKER] {} is stopping, waiting for the current iteration", name)
        val stopped = runBlocking { withTimeoutOrNull(shutdownTimeout) { running.cancelAndJoin() } }
        if (stopped == null) log.warn("[WORKER] {} did not stop in {}", name, shutdownTimeout) else log.info("[WORKER] {} stopped", name)
    }

    override fun isRunning(): Boolean = job.get()?.isActive == true

    override fun isAutoStartup(): Boolean = enabled
}
