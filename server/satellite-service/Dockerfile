# ---- build stage ----
FROM eclipse-temurin:17-jdk AS build

# Docker Desktop (особенно на Windows) иногда рвёт TLS-handshake к Maven Central
# (IPv6/MTU). Форсируем IPv4 для всех JVM в стадии сборки, чтобы Gradle-демон
# стабильно скачивал зависимости.
ENV JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true -Dhttps.protocols=TLSv1.2"

# The monorepo root is the build context so shared/ is compiled from source via
# includeBuild (settings.gradle.kts) instead of resolving from GitHub Packages.
# Copy build scripts first, then resolve dependencies — this layer is cached and
# only re-runs when a Gradle file changes.
COPY shared/settings.gradle.kts shared/build.gradle.kts /build/shared/
COPY shared/gradle /build/shared/gradle
COPY server/satellite-service/settings.gradle.kts server/satellite-service/build.gradle.kts /build/server/satellite-service/
COPY server/satellite-service/gradle /build/server/satellite-service/gradle
COPY server/satellite-service/gradlew server/satellite-service/gradlew.bat /build/server/satellite-service/

WORKDIR /build/server/satellite-service
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

# Sources last, so code changes do not invalidate the dependency layer above.
COPY shared/src /build/shared/src
COPY server/satellite-service/src /build/server/satellite-service/src
RUN ./gradlew bootJar --no-daemon

# ---- run stage ----
FROM eclipse-temurin:17-jre-alpine
WORKDIR /opt/app
COPY --from=build /build/server/satellite-service/build/libs/*.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "/opt/app/app.jar"]
