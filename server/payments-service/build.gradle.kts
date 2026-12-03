plugins {
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.spring.boot)
}

apply(from = rootProject.file("gradle/integration-test.gradle.kts"))

dependencies {
    implementation(platform(libs.spring.boot.bom))
    implementation(project(":common"))
    implementation(project(":contracts"))
    implementation(libs.spring.boot.jdbc)
    implementation(libs.spring.boot.liquibase)
    runtimeOnly(libs.postgresql)
    implementation(libs.spring.boot.kafka)
    implementation(libs.spring.boot.restclient)

    testImplementation(platform(libs.spring.boot.bom))
    testImplementation(testFixtures(project(":common")))
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.boot.webmvc.test)
    testImplementation(libs.spring.security.test)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.junit)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.testcontainers.kafka)
    testImplementation(libs.wiremock)
    testRuntimeOnly(libs.junit.launcher)
}

springBoot {
    mainClass.set("ru.pogosian.kazik.payments.PaymentsApplicationKt")
}

tasks.named<Jar>("jar") {
    enabled = false
}
