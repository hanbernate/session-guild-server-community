# syntax=docker/dockerfile:1.7

# ---------------------------------------------------------------------------
# Vue console build stage (web/): produces static assets for classpath:/static/admin
# ---------------------------------------------------------------------------
FROM node:22-alpine AS web-build

WORKDIR /workspace/web
COPY web/package.json web/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY web/ ./
RUN npm run build

# ---------------------------------------------------------------------------
# Build stage
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jdk-jammy AS build

WORKDIR /workspace
ENV GRADLE_USER_HOME=/workspace/.gradle

# Copy only what dependency resolution needs first, so a source change does not
# re-download the Spring Boot and R2DBC graph.
COPY gradlew gradlew
COPY gradle/ gradle/
COPY settings.gradle.kts build.gradle.kts gradle.properties ./
COPY guild-api/build.gradle.kts guild-api/build.gradle.kts
COPY guild-server-community/build.gradle.kts guild-server-community/build.gradle.kts
RUN --mount=type=cache,target=/workspace/.gradle \
    chmod +x gradlew \
    && ./gradlew --no-daemon :guild-server-community:dependencies \
       --configuration runtimeClasspath >/dev/null

COPY . .
# Hand the Vite output to Gradle; -PwebPrebuilt skips npm inside the JDK stage.
COPY --from=web-build /workspace/web/dist /workspace/web/dist
RUN --mount=type=cache,target=/workspace/.gradle \
    ./gradlew --no-daemon :guild-server-community:bootJar -PwebPrebuilt

# ---------------------------------------------------------------------------
# Runtime stage
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine

# The H2 file, blob store and node key live under this single directory. A
# named volume inherits its ownership from the image; a bind mount must be
# chowned to 10001:10001 before first start.
RUN addgroup -S -g 10001 guild \
    && adduser -S -D -H -u 10001 -G guild -s /sbin/nologin guild \
    && mkdir -p /app /var/lib/guild/db /var/lib/guild/blobs /var/lib/guild/tmp \
    && chown -R 10001:10001 /app /var/lib/guild

COPY --from=build --chown=10001:10001 \
    /workspace/guild-server-community/build/libs/guild-server-community.jar \
    /app/guild-server.jar

ENV GUILD_DATA_DIR=/var/lib/guild \
    TZ=Asia/Shanghai \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Djava.io.tmpdir=/tmp"

USER 10001:10001
WORKDIR /app
VOLUME ["/var/lib/guild"]
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -q -O - http://127.0.0.1:8080/actuator/health >/dev/null || exit 1

ENTRYPOINT ["java", "-jar", "/app/guild-server.jar"]
