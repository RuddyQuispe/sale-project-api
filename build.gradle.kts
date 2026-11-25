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
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
}

tasks.bootJar {
    archiveFileName = "sale-project-api.jar"
}

// Only the executable jar is needed
tasks.jar {
    enabled = false
}
