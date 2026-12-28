FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
RUN groupadd --system --gid 10001 saathi \
    && useradd --system --uid 10001 --gid saathi --home-dir /app --shell /usr/sbin/nologin saathi \
    && install -d --owner=saathi --group=saathi /data/private-evidence
COPY --from=build --chown=saathi:saathi /workspace/target/domestic-worker-portal-0.1.0-SNAPSHOT.jar /app/portal.jar
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=360s --retries=12 \
    CMD curl --fail --silent --show-error http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/portal.jar"]
