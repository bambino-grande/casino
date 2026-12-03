plugins {
    `java-library`
    `java-test-fixtures`
    alias(libs.plugins.kotlin.spring)
}

dependencies {
    api(platform(libs.spring.boot.bom))
    api(libs.spring.boot.webmvc)
    api(libs.spring.boot.security)
    api(libs.spring.boot.oauth2.resource.server)
    api(libs.spring.boot.actuator)
    api(libs.springdoc.webmvc.ui)
    api(libs.spring.tx)
    api(libs.jackson.kotlin)
    api(libs.kotlin.reflect)
    api(libs.coroutines.core)
    api(libs.coroutines.reactor)
    api(libs.coroutines.slf4j)

    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.kafka)
    compileOnly(libs.grpc.api)

    testFixturesApi(platform(libs.spring.boot.bom))
    testFixturesApi(libs.spring.boot.test)
    testFixturesApi(libs.spring.boot.webmvc.test)
    testFixturesApi(libs.spring.boot.testcontainers)
    testFixturesApi(libs.spring.security.test)
    testFixturesApi(libs.testcontainers.junit)
    testFixturesApi(libs.testcontainers.postgresql)
    testFixturesApi(libs.testcontainers.kafka)
    testFixturesCompileOnly(libs.spring.kafka)

    testImplementation(platform(libs.spring.boot.bom))
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.coroutines.test)
    testRuntimeOnly(libs.junit.launcher)
}
