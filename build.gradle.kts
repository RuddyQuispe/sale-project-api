// Root project = launcher: holds the main class, application.yaml and builds the single executable jar.
plugins {
    id("java-conventions")
    id("org.springframework.boot")
}

dependencies {
    // Business modules assembled into one executable jar
    implementation(project(":auth"))
    implementation(project(":inventory"))
    implementation(project(":order"))

    implementation("org.springframework.boot:spring-boot-starter-actuator")
    // Traces every HTTP request and exports it with OTLP (Jaeger in development)
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
    // Adds a span for every SQL query, inside the trace of its HTTP request
    implementation("net.ttddyy.observation:datasource-micrometer-spring-boot:2.3.1")
    // Runs the migrations shipped by every module (see spring.flyway.locations)
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    developmentOnly("org.springframework.boot:spring-boot-devtools")

    testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
}

// Local runs use application-dev.yaml; the packaged jar has no profile and needs real secrets
tasks.bootRun {
    systemProperty("spring.profiles.active", System.getenv("SPRING_PROFILES_ACTIVE") ?: "dev")
}

tasks.bootJar {
    archiveFileName = "sale-project-api.jar"
}

// Only the executable jar is needed
tasks.jar {
    enabled = false
}
