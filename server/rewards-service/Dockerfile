# syntax=docker/dockerfile:1.7

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY common/build.gradle.kts common/
COPY contracts/build.gradle.kts contracts/
COPY rewards-service/build.gradle.kts rewards-service/
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon -q :rewards-service:dependencies --configuration runtimeClasspath > /dev/null

COPY common/src/main common/src/main
COPY contracts/src contracts/src
COPY rewards-service/src/main rewards-service/src/main
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon :rewards-service:bootJar \
    && cp rewards-service/build/libs/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination /workspace/extracted

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S kazik && adduser -S -G kazik -u 10001 kazik
WORKDIR /app
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./
USER kazik
EXPOSE 8095 9195
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "org.springframework.boot.loader.launch.JarLauncher"]
