val sourceSets = the<SourceSetContainer>()

val integrationTest: SourceSet = sourceSets.create("integrationTest") {
    compileClasspath += sourceSets["main"].output + configurations["testRuntimeClasspath"]
    runtimeClasspath += output + compileClasspath
}

configurations["integrationTestImplementation"].extendsFrom(configurations["testImplementation"])
configurations["integrationTestRuntimeOnly"].extendsFrom(configurations["testRuntimeOnly"])

tasks.register<Test>("integrationTest") {
    description = "Runs integration tests (Testcontainers)."
    group = "verification"
    testClassesDirs = integrationTest.output.classesDirs
    classpath = integrationTest.runtimeClasspath
    shouldRunAfter(tasks.named("test"))
}

apply(plugin = "idea")

configure<org.gradle.plugins.ide.idea.model.IdeaModel> {
    module {
        testSources.from(file("src/integrationTest/kotlin"))
        testResources.from(file("src/integrationTest/resources"))
    }
}
