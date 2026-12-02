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
    // Stores every event publication with the transaction that publishes it (event_publication table)
    implementation("org.springframework.modulith:spring-modulith-starter-jpa")
    // Runs the migrations shipped by every module (see spring.flyway.locations)
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    // Starts compose.yaml services on bootRun; never packaged in the jar
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")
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
