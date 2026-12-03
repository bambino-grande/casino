# syntax=docker/dockerfile:1.7

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY common/build.gradle.kts common/
COPY contracts/build.gradle.kts contracts/
COPY wallet-service/build.gradle.kts wallet-service/
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon -q :wallet-service:dependencies --configuration runtimeClasspath > /dev/null

COPY common/src/main common/src/main
COPY contracts/src contracts/src
COPY wallet-service/src/main wallet-service/src/main
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon :wallet-service:bootJar \
    && cp wallet-service/build/libs/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination /workspace/extracted

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S kazik && adduser -S -G kazik -u 10001 kazik
WORKDIR /app
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
USER kazik
EXPOSE 8092 9192
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "org.springframework.boot.loader.launch.JarLauncher"]
