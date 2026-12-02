plugins {
    id("java-conventions")
    `java-library`
}

val mapstructVersion = "1.6.3"

dependencies {
    // @NamedInterface marks the packages other modules may use (checked by ModularityTests)
    compileOnly(platform("org.springframework.modulith:spring-modulith-bom:2.2.0"))
    compileOnly("org.springframework.modulith:spring-modulith-api")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.mapstruct:mapstruct:$mapstructVersion")
    annotationProcessor("org.mapstruct:mapstruct-processor:$mapstructVersion")
    // Lets MapStruct see the getters/constructors Lombok generates
    annotationProcessor("org.projectlombok:lombok-mapstruct-binding:0.2.0")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    // Integration tests run this module's migrations against a real PostgreSQL
    testImplementation("org.springframework.boot:spring-boot-starter-flyway")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.flywaydb:flyway-database-postgresql")
    testRuntimeOnly("org.postgresql:postgresql")
}
