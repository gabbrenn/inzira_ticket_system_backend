## Multi-stage Dockerfile for Spring Boot backend (Render friendly)

# ------------------------ BUILD STAGE ------------------------
# Build stage pinned by digest (maven 3.9.8 with Temurin 17)
# Digest ensures supply‑chain integrity. Update intentionally when upgrading.
# NOTE: Previous digest-pinned image became unavailable causing build failure on Render.
# For stability with security, we switch to tag-based images; consider re-introducing digest pins
# after verifying availability (e.g., via scheduled CI job) or using a trusted registry mirror.
ARG MAVEN_TAG=3.9.8-eclipse-temurin-17
# Runtime tag must also be declared before the first FROM to be usable in later FROM instructions.
# (Docker only allows build args defined prior to the first FROM to be substituted inside any FROM.)
ARG RUNTIME_TAG=17-jre-alpine
FROM maven:${MAVEN_TAG} AS build
WORKDIR /workspace

# Leverage layer caching for dependencies
COPY pom.xml .
RUN mvn -q -DskipTests dependency:go-offline

# Copy source code
COPY src ./src

# Build application (skip tests)
RUN mvn -q -DskipTests package

# Extract layers (Spring Boot layertools) for efficient runtime image caching
RUN mkdir extracted && cd extracted && \
    java -Djarmode=layertools -jar ../target/*.jar extract

# ------------------------ RUNTIME STAGE ----------------------
# Runtime stage pinned by digest (Eclipse Temurin 17 JRE Alpine)
# Consider switching to distroless for further hardening if shell not required.
# Runtime base (removed digest pin due to 404). If you need stricter pinning, add a CI check that
# fetches the digest and substitutes it automatically.
FROM eclipse-temurin:${RUNTIME_TAG} AS runtime
WORKDIR /app

# Optional: install curl for healthcheck
# Install minimal diagnostic tool only (remove if not using HEALTHCHECK)
RUN apk add --no-cache curl

# Create runtime user
# Create non-root user (explicit UID/GID for clarity & reproducibility)
RUN addgroup -g 1001 -S spring && adduser -u 1001 -S spring -G spring

# Copy layered contents
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

# Expose application port
EXPOSE 8080

# Default JVM / Spring env (overridable)
ENV JAVA_OPTS="-Xms256m -Xmx512m" \
    TZ=UTC \
    SPRING_PROFILES_ACTIVE=default

# Persistent uploads (mount volume in Render)
RUN mkdir -p /app/uploads && chown -R spring:spring /app/uploads
VOLUME ["/app/uploads"]

USER spring

# Healthcheck (requires actuator exposure of /actuator/health)
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 CMD curl -fsS http://localhost:8080/actuator/health || exit 1

# Use exec form; pass JAVA_OPTS via shell expansion wrapper for flexibility
ENTRYPOINT ["sh","-c","exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
