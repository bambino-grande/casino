dependencies {
    testImplementation(platform(libs.spring.boot.bom))
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.jackson.kotlin)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.test {
    enabled = false
}

val e2eTest by tasks.registering(Test::class) {
    description = "Full scenario against the running docker compose stack"
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform()
    systemProperty("kazik.gateway", providers.gradleProperty("kazikGateway").getOrElse("http://localhost:8081"))
    systemProperty("kazik.keycloak", providers.gradleProperty("kazikKeycloak").getOrElse("http://localhost:8080"))
    systemProperty("kazik.compose.dir", rootDir.absolutePath)
    outputs.upToDateWhen { false }
}
