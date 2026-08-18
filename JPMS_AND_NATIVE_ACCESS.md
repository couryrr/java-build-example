# JPMS, Native Access, and Spring Boot: Architecture & Decisions

## 1. Background & Problem Statement

Modern Java versions (Java 22+ through 26 via [JEP 454](https://openjdk.org/jeps/454) and [JEP 472](https://openjdk.org/jeps/472)) enforce **Integrity by Default**. Under this model, calling restricted methods such as `System.load()` or `System.loadLibrary()` (which invoke native C/C++ machine code via JNI or the Foreign Function & Memory API) requires explicit permission from the JVM launcher.

In this project, using `org.xerial:sqlite-jdbc` triggered the following JVM warning:

```text
WARNING: A restricted method in java.lang.System has been called
WARNING: java.lang.System::load has been called by org.sqlite.SQLiteJDBCLoader in an unnamed module
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled
```

The standard workaround suggested by the warning—passing `--enable-native-access=ALL-UNNAMED`—grants native access to **everything on the classpath**. This introduces a supply-chain risk: any current or future third-party dependency pulled in via Maven receives unrestricted access to execute native machine code without JVM intervention.

---

## 2. The Initial Attempt: Introducing JPMS (`module-info.java`)

To avoid granting native access globally to `ALL-UNNAMED`, an initial attempt was made to modularize the application using JPMS (`module-info.java`) and target native access to specific modules.

### The Friction with Spring Boot
When domain classes were moved from the root package (`github.couryrr.build_example`) into domain packages (`domains.admin`, `domains.blog`, `domains.project`), the application failed at startup:

```text
Caused by: java.lang.IllegalAccessException: class org.springframework.beans.BeanUtils (in module spring.beans) 
cannot access class github.couryrr.build_example.domains.admin.AdminService (in module build_example) 
because module build_example does not export github.couryrr.build_example.domains.admin to module spring.beans
```

### Why this occurred:
1. **JPMS encapsulation is non-hierarchical:** Opening or exporting `github.couryrr.build_example` does not grant access to subpackages like `github.couryrr.build_example.domains.admin`.
2. **Spring requires deep reflection:** Spring Boot dependency injection, bean instantiation, Jackson serialization, and template engines (Mustache) rely on reflective access at runtime. Every new domain package requires explicit `opens <pkg> to spring.core, spring.beans, ...` directives or `open module`.
3. **It didn't solve the SQLite native access issue:** Even with application-level `module-info.java`, `sqlite-jdbc` remained packaged inside `BOOT-INF/lib` on the classpath, meaning SQLite was still running in the `ALL-UNNAMED` module.

---

## 3. Core Insights: JPMS vs. Spring Boot & `jlink`

### A. Does `module-info.java` help create a smaller JRE?
**No.** `jdeps --print-module-deps` performs bytecode analysis directly on `.class` files and regular JARs across the classpath. It identifies which JDK platform modules (`java.base`, `java.sql`, `java.net.http`, etc.) are needed regardless of whether the application has a `module-info.java`. `jlink` builds the exact same minimal JRE either way.

### B. In a single JAR, JPMS provides no domain-to-domain encapsulation
Within a single JPMS module, any package can access `public` classes of another package at compile time and runtime. JPMS boundaries exist only between separate modules, not between packages inside the same module.

For domain encapsulation in Spring Boot, better ecosystem tools include:
- **Package-private visibility:** Keeping service implementations non-public.
- **Spring Modulith:** Verification of domain boundaries via unit tests.
- **ArchUnit:** Static architecture assertion tests in plain Java.

---

## 4. The Final Solution: Hybrid Module-Path Architecture

`sqlite-jdbc` includes a multi-release module descriptor defining the named JPMS module **`org.xerial.sqlitejdbc`**. 

By splitting the runtime configuration so that `sqlite-jdbc` runs on the **`--module-path`** while the Spring Boot application and its other dependencies remain on the **classpath**, native access can be granted strictly to SQLite alone.

### Architectural Diagram

```text
┌────────────────────────────────────────────────────────────────────────┐
│                              JVM Runtime                               │
├────────────────────────────────────────────────────────────────────────┤
│  Named Module Path (/modules)                                          │
│  └── org.xerial.sqlitejdbc.jar ──► [ --enable-native-access=GRANTED ]  │
│                                ──► [ --add-reads=ALL-UNNAMED        ]  │
├────────────────────────────────────────────────────────────────────────┤
│  Classpath / Spring Boot Layer (ALL-UNNAMED)                           │
│  ├── application.jar                                                   │
│  ├── spring-boot-*.jar                                                 │
│  ├── tomcat-embed-*.jar         ──► [ Native Access: DENIED/BLOCKED ]  │
│  └── other third-party libs                                            │
└────────────────────────────────────────────────────────────────────────┘
```

### Key Benefits:
1. **Narrow security boundary:** Native access is explicitly granted *only* to `org.xerial.sqlitejdbc`. If any other classpath dependency attempts to call native code, the JVM will flag or deny it.
2. **Zero `module-info.java` overhead:** Application domain packages do not need `opens` / `exports` boilerplate.
3. **Minimal Docker image:** `jdeps` + `jlink` continue to build a custom, stripped-down JRE (~50MB compressed).

---

## 5. Implementation Reference

### Dockerfile
```dockerfile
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
```

### Key JVM Flags Explained:
- `--module-path /modules`: Directs the JVM to load SQLite as a named module.
- `--add-modules org.xerial.sqlitejdbc`: Resolves the SQLite module into the root module graph.
- `--add-reads org.xerial.sqlitejdbc=ALL-UNNAMED`: Allows SQLite's SLF4J logger adapter to see the SLF4J classes residing in the unnamed module on the classpath.
- `--enable-native-access=org.xerial.sqlitejdbc`: Authorizes only SQLite to load native binaries via JNI/FFM.
