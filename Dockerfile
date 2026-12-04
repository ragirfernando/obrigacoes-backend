# ---- Build ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY checkstyle.xml ./
COPY src src
RUN ./mvnw -B -q package -DskipTests -Dcheckstyle.skip=true -Djacoco.skip=true

# ---- Runtime ----
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app && useradd --system --gid app --create-home app \
    && mkdir -p /app/uploads && chown -R app:app /app

COPY --from=build --chown=app:app /workspace/target/*.jar app.jar

USER app
ENV UPLOAD_DIR=/app/uploads \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"
VOLUME /app/uploads
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=5 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1

# sh -c para expandir JAVA_OPTS; exec faz o java virar o PID 1 e receber o SIGTERM (desligamento limpo).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
