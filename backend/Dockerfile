# Multi-stage build for cross-platform support (ARM64 & AMD64)
# Stage 1: Build
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /app

# Copy Maven settings with Aliyun mirror for faster downloads
COPY settings.xml /root/.m2/settings.xml

# Copy pom.xml and resolve dependencies
COPY pom.xml .
RUN mvn dependency:resolve -B || true

# Copy source code and build
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Runtime
FROM --platform=$TARGETPLATFORM eclipse-temurin:17-jre

LABEL maintainer="NIO Chat Server"
LABEL description="High-performance chat server based on Java NIO"

WORKDIR /app

# Copy built artifacts from builder stage
COPY --from=builder /app/target/*.jar ./app.jar
COPY --from=builder /app/target/lib ./lib

# Environment variables
ENV SERVER_PORT=8888
ENV DB_HOST=mysql
ENV DB_PORT=3306
ENV DB_USER=root
ENV DB_PASSWORD=123456

# Expose chat server port
EXPOSE 8888

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=30s --retries=3 \
    CMD nc -z localhost 8888 || exit 1

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
