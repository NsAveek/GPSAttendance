# The GPS Attendance API. Build from the repository root:
#   docker build -f server/Dockerfile -t gps-attendance-api .
# GPS_SERVER_ONLY=true makes Gradle skip the Android and iOS modules, which need their SDKs.

FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
ENV GPS_SERVER_ONLY=true
COPY gradlew gradle.properties settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
COPY core/api ./core/api
COPY server ./server
RUN chmod +x gradlew && ./gradlew --no-daemon \
    -Dorg.gradle.jvmargs=-Xmx1g \
    -Pkotlin.compiler.execution.strategy=in-process \
    :server:installDist

FROM eclipse-temurin:17-jre
RUN useradd --system --uid 10001 --home-dir /app app
WORKDIR /app
COPY --from=build /src/server/build/install/server ./
USER app
# Render's free instance has 512 MB: keep the heap well inside it
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
CMD ["./bin/server"]
