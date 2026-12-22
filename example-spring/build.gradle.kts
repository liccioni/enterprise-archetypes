plugins {
    java
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":archetypes"))
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    // Jackson 3 (tools.jackson.*) for the hand-written JSON columns; Boot 4 no longer pulls it in with JPA.
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    // Flyway builds the schema from src/main/resources/db/migration; Boot 4 ships its auto-configuration in this starter.
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    // Boot 4 ships each test slice in its own module; this one has @DataJpaTest.
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

// Boot's executable jar is the artifact; the plain jar would only duplicate it.
tasks.named<Jar>("jar") {
    enabled = false
}

// bootRun tells the widget sale on startup; tests and other runs leave the runner off.
tasks.bootRun {
    systemProperty("archetypes.widget-sale.enabled", "true")
}
