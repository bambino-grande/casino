package ru.pogosian.kazik.e2e

import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.UUID

val gateway: String = System.getProperty("kazik.gateway", "http://localhost:8081")
val keycloak: String = System.getProperty("kazik.keycloak", "http://localhost:8080")

private val http: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
private val mapper = jacksonObjectMapper()

class Response(val status: Int, val body: String) {
    val json: JsonNode by lazy { mapper.readTree(body.ifBlank { "{}" }) }

    override fun toString(): String = "HTTP $status $body"
}

class KazikClient(private val token: String?) {
    fun get(path: String): Response = send(HttpRequest.newBuilder(URI.create(gateway + path)).GET(), emptyMap())

    fun post(path: String, body: String, headers: Map<String, String> = emptyMap()): Response = send(
        HttpRequest.newBuilder(URI.create(gateway + path)).POST(HttpRequest.BodyPublishers.ofString(body)).header("Content-Type", "application/json"),
        headers,
    )

    private fun send(builder: HttpRequest.Builder, headers: Map<String, String>): Response {
        builder.timeout(Duration.ofSeconds(20))
        token?.let { builder.header("Authorization", "Bearer $it") }
        headers.forEach { (name, value) -> builder.header(name, value) }
        val response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString())
        return Response(response.statusCode(), response.body())
    }

    companion object {
        val anonymous = KazikClient(null)

        fun newPlayer(): KazikClient {
            val username = "e2e_" + UUID.randomUUID().toString().take(12)
            val password = "E2e-" + UUID.randomUUID()
            val registered = anonymous.post(
                "/api/v1/auth/register",
                """{"username": "$username", "email": "$username@example.com", "password": "$password"}""",
            )
            check(registered.status == 201) { "registration failed: $registered" }
            return KazikClient(token(username, password))
        }

        private fun token(username: String, password: String): String {
            val form = mapOf("grant_type" to "password", "client_id" to "kazik-swagger", "username" to username, "password" to password)
                .entries.joinToString("&") { (key, value) -> key + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8) }
            val request = HttpRequest.newBuilder(URI.create("$keycloak/realms/kazik/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build()
            val response = http.send(request, HttpResponse.BodyHandlers.ofString())
            check(response.statusCode() == 200) { "token request failed: HTTP ${response.statusCode()} ${response.body()}" }
            return mapper.readTree(response.body())["access_token"].asString()
        }
    }
}

fun idempotencyKey(): String = "e2e-" + UUID.randomUUID().toString().take(20)

fun <T> eventually(timeout: Duration = Duration.ofSeconds(30), check: () -> T): T {
    val deadline = System.nanoTime() + timeout.toNanos()
    while (true) {
        try {
            return check()
        } catch (error: AssertionError) {
            if (System.nanoTime() > deadline) throw error
        }
        Thread.sleep(300)
    }
}
