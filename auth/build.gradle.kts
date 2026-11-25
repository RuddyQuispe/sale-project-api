plugins {
    id("java-conventions")
    `java-library`
}

dependencies {
    // Issues JWTs using the JwtEncoder exposed by security
    implementation(project(":security"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
}
