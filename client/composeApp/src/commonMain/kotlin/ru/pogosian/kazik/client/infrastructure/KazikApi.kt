package ru.pogosian.kazik.client.infrastructure

import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.PAGE_SIZE
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.exceptions.FailureKind
import ru.pogosian.kazik.client.business.games.Lobby
import ru.pogosian.kazik.client.business.games.Round
import ru.pogosian.kazik.client.business.games.SpinResult
import ru.pogosian.kazik.client.business.payments.Card
import ru.pogosian.kazik.client.business.payments.Payment
import ru.pogosian.kazik.client.business.payments.PendingDonation
import ru.pogosian.kazik.client.business.payments.WallEntry
import ru.pogosian.kazik.client.business.rewards.Prize
import ru.pogosian.kazik.client.business.wallet.Wallet
import ru.pogosian.kazik.client.infrastructure.DTO.request.DonationRequest
import ru.pogosian.kazik.client.infrastructure.DTO.request.RegisterRequest
import ru.pogosian.kazik.client.infrastructure.DTO.request.SpinRequest
import ru.pogosian.kazik.client.infrastructure.DTO.request.TopUpRequest
import ru.pogosian.kazik.client.infrastructure.DTO.response.ErrorResponse
import ru.pogosian.kazik.client.infrastructure.DTO.response.TokenResponse
import ru.pogosian.kazik.client.infrastructure.repository.Session
import ru.pogosian.kazik.client.infrastructure.repository.SessionRepository

private const val IDEMPOTENCY_HEADER = "Idempotency-Key"

private const val REQUEST_TIMEOUT_MS = 20_000L
private const val CONNECT_TIMEOUT_MS = 5_000L

class KazikApi(httpClient: HttpClient, private val session: SessionRepository) {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
    private val refreshLock = Mutex()
    private val client = httpClient.config {
        expectSuccess = false
        install(HttpTimeout) {
            requestTimeoutMillis = REQUEST_TIMEOUT_MS
            connectTimeoutMillis = CONNECT_TIMEOUT_MS
        }
    }

    private val apiUrl get() = "http://${session.host}:8081"
    private val tokenUrl get() = "http://${session.host}:8080/realms/kazik/protocol/openid-connect/token"

    suspend fun login(username: String, password: String) {
        val name = username.trim().lowercase()
        val tokens = requestTokens("grant_type" to "password", "username" to name, "password" to password)
        session.save(Session(name, tokens.accessToken, tokens.refreshToken))
    }

    suspend fun register(username: String, email: String, password: String) {
        val body = json.encodeToString(RegisterRequest(username.trim(), email.trim(), password))
        execute {
            client.post("$apiUrl/api/v1/auth/register") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
    }

    suspend fun lobby(): Lobby = get("/api/v1/games/lobby")

    suspend fun rounds(page: Int): List<Round> = get("/api/v1/games/rounds?page=$page&size=$PAGE_SIZE")

    suspend fun wallet(): Wallet = get("/api/v1/wallet")

    suspend fun payments(page: Int): List<Payment> = get("/api/v1/payments?page=$page&size=$PAGE_SIZE")

    suspend fun prizes(page: Int): List<Prize> = get("/api/v1/rewards/prizes?page=$page&size=$PAGE_SIZE")

    suspend fun prizeImage(path: String): ByteArray = authorized { token ->
        client.get("$apiUrl$path") { bearerAuth(token) }
    }.readRawBytes()

    suspend fun donationWall(page: Int): List<WallEntry> {
        val response = execute { client.get("$apiUrl/api/v1/donations?page=$page&size=$PAGE_SIZE") }
        return decode(response.bodyAsText())
    }

    suspend fun spin(machineCode: String, bet: Money, key: String): SpinResult =
        post("/api/v1/games/slots/$machineCode/spins", key, json.encodeToString(SpinRequest(bet)))

    suspend fun topUp(amount: Money, card: Card, key: String): Payment = post("/api/v1/payments/top-ups", key, json.encodeToString(TopUpRequest(amount, card)))

    suspend fun donate(donation: PendingDonation): Payment = post(
        "/api/v1/donations",
        donation.key,
        json.encodeToString(
            DonationRequest(
                amount = donation.amount,
                donorName = donation.donorName.trim().ifEmpty { null },
                message = donation.message.trim().ifEmpty { null },
                showOnWall = donation.showOnWall,
            ),
        ),
    )

    fun logout() = session.clear()

    private suspend inline fun <reified T> get(path: String): T = decode(authorized { token -> client.get("$apiUrl$path") { bearerAuth(token) } }.bodyAsText())

    private suspend inline fun <reified T> post(path: String, key: String, body: String): T {
        val response = authorized { token ->
            client.post {
                url("$apiUrl$path")
                bearerAuth(token)
                header(IDEMPOTENCY_HEADER, key)
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        return decode(response.bodyAsText())
    }

    private inline fun <reified T> decode(text: String): T = try {
        json.decodeFromString<T>(text)
    } catch (e: IllegalArgumentException) {
        throw ApiException(FailureKind.SERVER, e)
    }

    private suspend fun authorized(request: suspend (token: String) -> HttpResponse): HttpResponse {
        val token = session.session.value?.accessToken ?: throw ApiException(FailureKind.SESSION_EXPIRED, null)
        return try {
            execute { request(token) }
        } catch (e: ApiException) {
            if (e.status != 401) throw e
            val fresh = refresh(token)
            execute { request(fresh) }
        }
    }

    private suspend fun refresh(expired: String): String = refreshLock.withLock {
        val current = session.session.value ?: throw ApiException(FailureKind.SESSION_EXPIRED, null)
        if (current.accessToken != expired) return@withLock current.accessToken
        val tokens = try {
            requestTokens("grant_type" to "refresh_token", "refresh_token" to current.refreshToken)
        } catch (e: ApiException) {
            if (e.kind != FailureKind.REJECTED) throw e
            session.replace(current, null)
            throw ApiException(FailureKind.SESSION_EXPIRED, e)
        }
        val updated = current.copy(accessToken = tokens.accessToken, refreshToken = tokens.refreshToken)
        if (!session.replace(current, updated)) throw ApiException(FailureKind.SESSION_EXPIRED, null)
        tokens.accessToken
    }

    private suspend fun requestTokens(vararg fields: Pair<String, String>): TokenResponse {
        val response = try {
            execute {
                client.submitForm(
                    url = tokenUrl,
                    formParameters = parameters {
                        append("client_id", "kazik-swagger")
                        fields.forEach { (name, value) -> append(name, value) }
                    },
                )
            }
        } catch (e: ApiException) {
            if (e.kind == FailureKind.REJECTED) throw ApiException(FailureKind.REJECTED, "INVALID_CREDENTIALS", e.status, e)
            throw e
        }
        return decode(response.bodyAsText())
    }

    private fun isTimeout(e: IOException): Boolean = e is HttpRequestTimeoutException || e is ConnectTimeoutException || e is SocketTimeoutException

    private suspend fun execute(request: suspend () -> HttpResponse): HttpResponse {
        val response = try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw ApiException(if (isTimeout(e)) FailureKind.TIMEOUT else FailureKind.NETWORK, e)
        } catch (e: Exception) {
            throw ApiException(FailureKind.NETWORK, e)
        }
        if (response.status.isSuccess()) return response
        val error = runCatching { json.decodeFromString<ErrorResponse>(response.bodyAsText()) }.getOrNull()
        val status = response.status.value
        val kind = if (status >= 500 || status == 408 || status == 429) FailureKind.SERVER else FailureKind.REJECTED
        throw ApiException(kind, error?.code, status, null)
    }
}
