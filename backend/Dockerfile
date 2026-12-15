FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 trustdesk \
    && useradd --system --uid 10001 --gid trustdesk --home-dir /app trustdesk
WORKDIR /app
COPY --from=build --chown=trustdesk:trustdesk /workspace/target/trustdesk-backend.jar app.jar
USER trustdesk
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
