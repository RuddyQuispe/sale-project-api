plugins {
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
}

// Single source of truth for plugin versions (Spring Boot drives every library version via its BOM)
dependencies {
    implementation("org.springframework.boot:spring-boot-gradle-plugin:4.2.0")
    implementation("io.spring.gradle:dependency-management-plugin:1.1.7")
}
