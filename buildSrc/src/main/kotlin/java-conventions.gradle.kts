// Shared configuration applied by the root launcher and every business module.
import io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    id("io.spring.dependency-management")
}

group = "edu.bo.uyunidev"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

// Import the Spring Boot BOM so modules declare dependencies without versions
the<DependencyManagementExtension>().apply {
    imports {
        mavenBom(SpringBootPlugin.BOM_COORDINATES)
        // Version in gradle.properties; Spring Modulith 2.2 is the line that pairs with Spring Boot 4.2
        mavenBom("org.springframework.modulith:spring-modulith-bom:${property("springModulithVersion")}")
    }
}

dependencies {
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")
    testCompileOnly("org.projectlombok:lombok")
    testAnnotationProcessor("org.projectlombok:lombok")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

// Keeps method parameter names in the bytecode, as the Spring Boot plugin does for the root project:
// Spring MVC needs them to bind @PathVariable/@RequestParam without repeating the name
tasks.withType<JavaCompile> {
    options.compilerArgs.add("-parameters")
}
