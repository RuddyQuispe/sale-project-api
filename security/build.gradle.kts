plugins {
    id("java-conventions")
    `java-library`
}

dependencies {
    // Security only: filter chain, JWT encode/decode. Exposed as API so auth can use JwtEncoder.
    api("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    // Compile-time only (HttpSecurity, SecurityFilterChain); runtime servlet stack comes from the business modules
    compileOnly("org.springframework:spring-webmvc")
    compileOnly("jakarta.servlet:jakarta.servlet-api")
    // Bounded, self-expiring map for the rate-limit counters (version managed by Spring Boot)
    implementation("com.github.ben-manes.caffeine:caffeine")

    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("jakarta.servlet:jakarta.servlet-api")
}
