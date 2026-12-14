# syntax=docker/dockerfile:1.7

FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /workspace
COPY pom.xml .
# Resolve dependencies in their own layer so source edits don't re-download the world.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -DskipTests -Dspotless.check.skip=true -Djacoco.skip=true package \
 && java -Djarmode=tools -jar target/observability-platform-*.jar extract --layers --launcher --destination /workspace/extracted

FROM eclipse-temurin:25-jre AS runtime
LABEL org.opencontainers.image.title="observability-platform" \
      org.opencontainers.image.description="Order service with production-grade observability" \
      org.opencontainers.image.licenses="Proprietary"
WORKDIR /app
RUN groupadd --system --gid 10001 spring \
 && useradd --system --uid 10001 --gid spring --no-create-home --shell /usr/sbin/nologin spring
# Least-frequently-changing layers first for maximal registry/cache reuse.
COPY --from=build --chown=spring:spring /workspace/extracted/dependencies/ ./
COPY --from=build --chown=spring:spring /workspace/extracted/spring-boot-loader/ ./
COPY --from=build --chown=spring:spring /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=spring:spring /workspace/extracted/application/ ./
USER 10001:10001
EXPOSE 8080 8081
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
