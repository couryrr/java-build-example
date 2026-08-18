# syntax=docker/dockerfile:1.7
FROM eclipse-temurin:26-jdk-jammy AS builder
WORKDIR /build

COPY .mvn/ ./.mvn
COPY pom.xml mvnw ./

# Cache Maven dependencies across builds
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw dependency:resolve -B

COPY src/ ./src

# Build package using BuildKit cache mount
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw package -B

# Single point where the version string is handled
RUN cp target/*.jar application.jar

# Extract Spring Boot layers and separate sqlite-jdbc into /modules
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted && \
    mkdir -p /modules && \
    mv extracted/dependencies/lib/sqlite-jdbc-*.jar /modules/

# Analyze dependencies with jdeps using dynamic find for safety
RUN ALL_JARS=$(find extracted/ /modules/ -name "*.jar" | tr '\n' ' ') && \
    jdeps --ignore-missing-deps -q \
        --recursive \
        --multi-release 26 \
        --print-module-deps \
        --module-path /modules \
        $ALL_JARS > deps.info

# Link minimal custom JRE with CDS archive generation, dedup, and max compression
RUN jlink \
        --add-modules "$(cat deps.info)" \
        --strip-debug \
        --compress=zip-9 \
        --no-header-files \
        --no-man-pages \
        --dedup-legal-notices=error-if-not-same-content \
        --generate-cds-archive \
        --output /jre

FROM scratch AS scratch-report
COPY --from=builder /build/target/surefire-reports surefire-reports/

# Runtime Stage
FROM debian:bookworm-slim

# Install CA certificates and create unprivileged non-root user
RUN apt-get update && \
    apt-get install -y --no-install-recommends ca-certificates && \
    rm -rf /var/lib/apt/lists/* && \
    groupadd -g 10001 appgroup && \
    useradd -u 10001 -g appgroup -s /bin/false -M appuser && \
    mkdir -p /application /data && \
    chown -R appuser:appgroup /application /data

ENV JAVA_HOME=/opt/java
ENV PATH=$JAVA_HOME/bin:$PATH
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"

COPY --from=builder --chown=appuser:appgroup /jre $JAVA_HOME
COPY --from=builder --chown=appuser:appgroup /modules /modules

WORKDIR /application

# Copy Spring Boot layers in order of change frequency
COPY --from=builder --chown=appuser:appgroup /build/extracted/dependencies/ ./
COPY --from=builder --chown=appuser:appgroup /build/extracted/spring-boot-loader/ ./
COPY --from=builder --chown=appuser:appgroup /build/extracted/snapshot-dependencies/ ./
COPY --from=builder --chown=appuser:appgroup /build/extracted/application/ ./

USER 10001:10001
EXPOSE 8080
VOLUME ["/data"]

ENTRYPOINT ["java", \
            "--module-path", "/modules", \
            "--add-modules", "org.xerial.sqlitejdbc", \
            "--add-reads", "org.xerial.sqlitejdbc=ALL-UNNAMED", \
            "--enable-native-access=org.xerial.sqlitejdbc", \
            "-jar", "application.jar"]