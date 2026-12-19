FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY backend/pom.xml .
COPY backend/src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache curl \
    && addgroup -S -g 10001 trustdesk \
    && adduser -S -D -H -u 10001 -G trustdesk trustdesk
WORKDIR /app
COPY --from=build --chown=trustdesk:trustdesk /workspace/target/trustdesk-backend.jar app.jar
COPY --chown=trustdesk:trustdesk data ./data
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=70.0 -Xmx360m"
ENV APP_DATA_DIR=/app/data
USER trustdesk
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
