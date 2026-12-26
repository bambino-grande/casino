package ru.pogosian.kazik.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.Validation
import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.exceptions.FailureKind
import ru.pogosian.kazik.client.business.games.PendingSpin
import ru.pogosian.kazik.client.business.moneyOf
import ru.pogosian.kazik.client.business.parseMoney
import ru.pogosian.kazik.client.infrastructure.KazikApi
import ru.pogosian.kazik.client.infrastructure.repository.KeyValueStore
import ru.pogosian.kazik.client.infrastructure.repository.PendingOperationRepository
import ru.pogosian.kazik.client.infrastructure.repository.Session
import ru.pogosian.kazik.client.infrastructure.repository.SessionRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class MemoryStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()

    override fun get(key: String) = values[key]

    override fun set(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }
}

private val JSON = headersOf(HttpHeaders.ContentType, "application/json")

class ClientTest {
    private val store = MemoryStore()
    private val session = SessionRepository(store, "localhost").apply { save(Session("player", "old", "refresh")) }

    @Test
    fun `money keeps kopecks`() {
        assertEquals(Money(1050), parseMoney("10,5"))
        assertEquals("10.50", Money(1050).toPlainString())
        assertEquals("50 000", moneyOf(50_000).toString())
        assertNull(parseMoney("1.234"))
        assertNull(parseMoney("abc"))
    }

    @Test
    fun `form rules match the server`() {
        assertNotNull(Validation.amount("99", Validation.TOP_UP_MIN, Validation.TOP_UP_MAX))
        assertNull(Validation.amount("100", Validation.TOP_UP_MIN, Validation.TOP_UP_MAX))
        assertNotNull(Validation.username("ab"))
        assertNotNull(Validation.cardNumber("4000"))
    }

    @Test
    fun `server failure of a mutation is unknown and is not retried`() = runTest {
        val calls = mutableListOf<Unit>()
        val api = KazikApi(
            HttpClient(
                MockEngine {
                    calls.add(Unit)
                    respond("""{"code":"WALLET_UNAVAILABLE"}""", HttpStatusCode.ServiceUnavailable, JSON)
                },
            ),
            session,
        )

        val error = assertFailsWith<ApiException> { api.spin("capy-classic", moneyOf(10), "spin-12345678") }

        assertTrue(error.outcomeUnknown)
        assertEquals(1, calls.size)
    }

    @Test
    fun `every failure of a request is caught as ApiException`() = runTest {
        suspend fun kind(handler: MockRequestHandleScope.() -> HttpResponseData): FailureKind =
            assertFailsWith<ApiException> { KazikApi(HttpClient(MockEngine { handler() }), session).wallet() }.kind

        assertEquals(FailureKind.NETWORK, kind { throw IOException("no route") })
        assertEquals(FailureKind.TIMEOUT, kind { throw HttpRequestTimeoutException("http://localhost", 1) })
        assertEquals(FailureKind.NETWORK, kind { throw IllegalStateException("engine failure") })
        assertEquals(FailureKind.SERVER, kind { respond("<html>", HttpStatusCode.OK, JSON) })
        assertEquals(FailureKind.SERVER, kind { respond("", HttpStatusCode.BadGateway) })
        assertEquals(FailureKind.REJECTED, kind { respond("not json", HttpStatusCode.BadRequest) })
    }

    @Test
    fun `business refusal is definitive`() = runTest {
        val api = KazikApi(
            HttpClient(MockEngine { respond("""{"code":"INSUFFICIENT_FUNDS"}""", HttpStatusCode.UnprocessableEntity, JSON) }),
            session,
        )

        val error = assertFailsWith<ApiException> { api.spin("capy-classic", moneyOf(10), "spin-12345678") }

        assertEquals(FailureKind.REJECTED, error.kind)
        assertEquals(false, error.outcomeUnknown)
    }

    @Test
    fun `expired access token is refreshed once and the request repeated`() = runTest {
        val seen = mutableListOf<String?>()
        val api = KazikApi(
            HttpClient(
                MockEngine { request ->
                    if (request.url.encodedPath.endsWith("/token")) {
                        respond("""{"access_token":"new","refresh_token":"next"}""", HttpStatusCode.OK, JSON)
                    } else {
                        seen += request.headers[HttpHeaders.Authorization]
                        if (seen.size == 1) {
                            respond("", HttpStatusCode.Unauthorized)
                        } else {
                            respond("""{"balance":12.5,"currency":"наеБАЛЛЫ"}""", HttpStatusCode.OK, JSON)
                        }
                    }
                },
            ),
            session,
        )

        assertEquals(Money(1250), api.wallet().balance)
        assertEquals(listOf<String?>("Bearer old", "Bearer new"), seen)
    }

    @Test
    fun `unconfirmed operation belongs to its user`() {
        val pending = PendingOperationRepository(store, session)
        pending.save(PendingSpin("capy-classic", moneyOf(10), "spin-12345678"))

        session.save(Session("other", "a", "b"))
        assertNull(pending.spin("capy-classic"))

        session.save(Session("player", "a", "b"))
        assertEquals("spin-12345678", pending.spin("capy-classic")?.key)
    }

    @Test
    fun `unreadable saved operation is ignored`() {
        store.set("pending.player.spin.capy-classic", "{broken")

        assertNull(PendingOperationRepository(store, session).spin("capy-classic"))
    }

    @Test
    fun `logout during token refresh is not undone`() = runTest {
        val api = KazikApi(
            HttpClient(
                MockEngine { request ->
                    if (request.url.encodedPath.endsWith("/token")) {
                        session.clear()
                        respond("""{"access_token":"new","refresh_token":"next"}""", HttpStatusCode.OK, JSON)
                    } else {
                        respond("", HttpStatusCode.Unauthorized)
                    }
                },
            ),
            session,
        )

        val error = assertFailsWith<ApiException> { api.wallet() }

        assertEquals(FailureKind.SESSION_EXPIRED, error.kind)
        assertNull(session.session.value)
    }
}
