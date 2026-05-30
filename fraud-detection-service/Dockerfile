# --- Build stage ---
FROM eclipse-temurin:17-jdk AS builder
WORKDIR /workspace

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew

COPY src ./src
RUN ./gradlew --no-daemon clean bootJar -x test

# --- Run stage ---
FROM eclipse-temurin:17-jre
WORKDIR /app

RUN useradd -ms /bin/sh app
USER app

COPY --from=builder /workspace/build/libs/*.jar /app/fraud-detection.jar

EXPOSE 8080
ENV JAVA_OPTS=""

HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=10 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar /app/fraud-detection.jar"]
