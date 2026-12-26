package ru.pogosian.kazik.identity

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistrar
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import ru.pogosian.kazik.common.testing.newUser
import ru.pogosian.kazik.common.testing.userJwt
import java.util.UUID

private const val USERS_PATH = "/admin/realms/kazik/users"
private const val TOKEN_PATH = "/realms/kazik/protocol/openid-connect/token"

@TestConfiguration(proxyBeanMethods = false)
class KeycloakStubConfiguration {
    @Bean(destroyMethod = "stop")
    fun keycloak(): WireMockServer = WireMockServer(wireMockConfig().dynamicPort()).apply { start() }

    @Bean
    fun keycloakUrl(keycloak: WireMockServer): DynamicPropertyRegistrar =
        DynamicPropertyRegistrar { it.add("kazik.identity.keycloak.base-url") { keycloak.baseUrl() } }

    @Bean
    fun jwtDecoder(): JwtDecoder = JwtDecoder { throw BadJwtException("tests authenticate with mock JWTs") }
}

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(KeycloakStubConfiguration::class)
class IdentityIntegrationTest(private val mockMvc: MockMvc, private val keycloak: WireMockServer) {
    @BeforeEach
    fun stubToken() {
        keycloak.resetAll()
        keycloak.stubFor(
            post(urlEqualTo(TOKEN_PATH)).willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody("""{"access_token": "service-token", "expires_in": 300}"""),
            ),
        )
    }

    private fun register(username: String = "capy_" + UUID.randomUUID().toString().take(8), password: String = "S3cret-capy!") =
        mockMvc.post("/api/v1/auth/register") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"username": "$username", "email": "$username@example.com", "password": "$password"}"""
        }

    @Test
    fun registrationCreatesUserInKeycloak() {
        val id = UUID.randomUUID()
        keycloak.stubFor(post(urlEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(201).withHeader("Location", "${keycloak.baseUrl()}$USERS_PATH/$id")))

        register().andExpect {
            status { isCreated() }
            jsonPath("$.userId") { value(id.toString()) }
        }
    }

    @Test
    fun takenUsernameIsConflict() {
        keycloak.stubFor(
            post(urlEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(409).withBody("""{"errorMessage": "User exists with same username"}""")),
        )

        register().andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("USERNAME_TAKEN") }
        }
    }

    @Test
    fun keycloakErrorIs503() {
        keycloak.stubFor(post(urlEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(500)))

        register().andExpect {
            status { isServiceUnavailable() }
            jsonPath("$.code") { value("IDENTITY_PROVIDER_UNAVAILABLE") }
        }
    }

    @Test
    fun slowKeycloakTimesOutWith503() {
        keycloak.stubFor(post(urlEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(201).withFixedDelay(2_000)))

        register().andExpect { status { isServiceUnavailable() } }
    }

    @Test
    fun meReturnsTokenOwner() {
        val user = newUser()
        mockMvc.get("/api/v1/auth/me") { with(userJwt(user)) }.andExpect {
            status { isOk() }
            jsonPath("$.userId") { value(user.toString()) }
            jsonPath("$.roles[0]") { value("USER") }
        }
        mockMvc.get("/api/v1/auth/me").andExpect { status { isUnauthorized() } }
    }

    @Test
    fun aggregatedSwaggerListsAllServices() {
        mockMvc.get("/v3/api-docs/swagger-config").andExpect {
            status { isOk() }
            jsonPath("$.urls.length()") { value(5) }
        }
    }

    @Test
    fun takenEmailIsConflict() {
        keycloak.stubFor(
            post(urlEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(409).withBody("""{"errorMessage": "User exists with same email"}""")),
        )

        register().andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("EMAIL_TAKEN") }
        }
    }

    @Test
    fun passwordRejectedByKeycloakIsWeak() {
        keycloak.stubFor(
            post(urlEqualTo(USERS_PATH)).willReturn(aResponse().withStatus(400).withBody("""{"errorMessage": "Password policy not met"}""")),
        )

        register().andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("WEAK_PASSWORD") }
        }
    }

    @Test
    fun invalidRegistrationIsRejectedBeforeKeycloak() {
        register(username = "x").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_REGISTRATION") }
        }
        register(password = "short").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_REGISTRATION") }
        }
        keycloak.verify(0, postRequestedFor(urlEqualTo(USERS_PATH)))
    }
}
