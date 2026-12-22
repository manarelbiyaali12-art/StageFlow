# ---------- build stage: compile with Maven on JDK 25 ----------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- runtime stage: small JRE image, non-root user ----------
FROM eclipse-temurin:25-jre
WORKDIR /app
# No extra package (no curl): smaller image, fewer CVEs. The HEALTHCHECK uses bash's built-in /dev/tcp.
RUN groupadd --system --gid 10001 stageflow && useradd --system --uid 10001 --gid stageflow stageflow \
    && mkdir -p /data/uploads && chown -R stageflow:stageflow /data
COPY --from=build /app/target/stageflow-backend-*.jar app.jar
USER stageflow
ENV STORAGE_ROOT=/data/uploads
# 8080 = public API (reached through Nginx only). 9091 = Actuator (health, Prometheus): internal network only,
# never published to the host. The public port answers 401/403 on /actuator/**.
EXPOSE 8080 9091
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/9091 && printf 'GET /actuator/health/readiness HTTP/1.0\\r\\nHost: localhost\\r\\n\\r\\n' >&3 && grep -q '\"status\":\"UP\"' <&3"]
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
