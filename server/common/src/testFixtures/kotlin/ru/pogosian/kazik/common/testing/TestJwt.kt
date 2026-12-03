package ru.pogosian.kazik.common.testing

import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import ru.pogosian.kazik.common.business.UserId
import java.util.UUID

fun newUser(): UserId = UserId(UUID.randomUUID())

fun userJwt(userId: UserId): JwtRequestPostProcessor = jwtWithRoles(userId, "USER")

fun adminJwt(userId: UserId): JwtRequestPostProcessor = jwtWithRoles(userId, "ADMIN")

private fun jwtWithRoles(userId: UserId, vararg roles: String): JwtRequestPostProcessor = jwt()
    .jwt { token ->
        token.subject(userId.toString())
            .claim("preferred_username", "user-${userId.toString().take(8)}")
            .claim("realm_access", mapOf("roles" to roles.toList()))
    }
    .authorities(roles.map { SimpleGrantedAuthority("ROLE_$it") })

fun idempotencyKey(): String = "test-" + UUID.randomUUID().toString().take(18)
