package ru.pogosian.kazik.common.infrastructure.grpc

import io.grpc.BindableService
import io.grpc.Server
import io.grpc.ServerBuilder
import org.slf4j.LoggerFactory
import org.springframework.context.SmartLifecycle
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration

class GrpcServerLifecycle(private val port: Int, private val services: List<BindableService>, private val shutdownTimeout: Duration) : SmartLifecycle {
    private val log = LoggerFactory.getLogger(javaClass)
    private val server = AtomicReference<Server?>(null)

    override fun start() {
        val builder = ServerBuilder.forPort(port)
        services.forEach { builder.addService(it) }
        server.set(builder.build().start())
        log.info("[GRPC] server started on port {} with {}", port, services.map { it.bindService().serviceDescriptor.name })
    }

    override fun stop() {
        val running = server.getAndSet(null) ?: return
        log.info("[GRPC] server is stopping, waiting up to {} for active calls", shutdownTimeout)
        running.shutdown()
        if (!running.awaitTermination(shutdownTimeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)) {
            log.warn("[GRPC] active calls did not finish in {}, cancelling them", shutdownTimeout)
            running.shutdownNow()
        }
        log.info("[GRPC] server stopped")
    }

    override fun isRunning(): Boolean = server.get()?.isShutdown == false

    fun port(): Int = server.get()?.port ?: port
}
