# ==============================================================================
# SOJ Backend Multi-Stage Dockerfile (Java 25 + Spring Boot 4.1)
# ==============================================================================

FROM maven:3.9-eclipse-temurin-25 AS builder
WORKDIR /build

# 缓存 Maven 依赖层
COPY pom.xml .
RUN mvn -B -q dependency:go-offline || true

COPY src ./src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:25-jre-alpine AS runtime
WORKDIR /app

RUN apk add --no-cache curl tzdata

ENV TZ=Asia/Shanghai \
    SERVER_PORT=8081 \
    SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-Xms256m -Xmx512m -XX:+UseZGC"

COPY --from=builder /build/target/soj-backend-*.jar /app/app.jar

EXPOSE 8081

HEALTHCHECK --interval=15s --timeout=5s --start-period=45s --retries=5 \
    CMD curl -sf "http://127.0.0.1:${SERVER_PORT}/api/health" > /dev/null || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
