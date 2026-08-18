FROM eclipse-temurin:26-jdk-jammy AS builder
WORKDIR /build
COPY .mvn/ ./.mvn
COPY pom.xml mvnw ./
RUN ./mvnw dependency:go-offline -B
COPY src/ ./src
RUN ./mvnw package -B

# Single point where the version string is handled
RUN cp target/*.jar application.jar

RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted && \
    mkdir -p /modules && \
    mv extracted/dependencies/lib/sqlite-jdbc-*.jar /modules/ && \
    jdeps --ignore-missing-deps -q \
        --recursive \
        --multi-release 26 \
        --print-module-deps \
        --module-path /modules \
        --class-path 'extracted/dependencies/lib/*:extracted/snapshot-dependencies/lib/*' \
        extracted/application/application.jar \
        extracted/dependencies/lib/*.jar \
        /modules/*.jar > deps.info && \
    jlink \
        --add-modules "$(cat deps.info)" \
        --strip-debug --compress=zip-6 --no-header-files --no-man-pages \
        --output /jre

FROM scratch AS scratch-report
COPY --from=builder /build/target/surefire-reports surefire-reports/

FROM debian:bookworm-slim
ENV JAVA_HOME=/opt/java
ENV PATH=$JAVA_HOME/bin:$PATH
COPY --from=builder /jre $JAVA_HOME
WORKDIR /application
COPY --from=builder /modules /modules
COPY --from=builder /build/extracted/dependencies/ ./
COPY --from=builder /build/extracted/spring-boot-loader/ ./
COPY --from=builder /build/extracted/snapshot-dependencies/ ./
COPY --from=builder /build/extracted/application/ ./
ENTRYPOINT ["java", \
            "--module-path", "/modules", \
            "--add-modules", "org.xerial.sqlitejdbc", \
            "--add-reads", "org.xerial.sqlitejdbc=ALL-UNNAMED", \
            "--enable-native-access=org.xerial.sqlitejdbc", \
            "-jar", "application.jar"]