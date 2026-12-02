plugins {
    id("java-conventions")
    `java-library`
}

dependencies {
    // @NamedInterface marks the packages other modules may use (checked by ModularityTests)
    compileOnly(platform("org.springframework.modulith:spring-modulith-bom:2.2.0"))
    compileOnly("org.springframework.modulith:spring-modulith-api")
    // Sends messages for other modules; knows nothing about their business
    implementation("org.springframework.boot:spring-boot-starter-mail")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
