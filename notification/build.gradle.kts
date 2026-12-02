plugins {
    id("java-conventions")
    `java-library`
}

dependencies {
    // Sends messages for other modules; knows nothing about their business
    implementation("org.springframework.boot:spring-boot-starter-mail")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
