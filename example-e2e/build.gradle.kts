// End-to-end scenarios (Phase 9): Cucumber drives the Spring app over HTTP, with H2 behind it built by Flyway.
// This module has no main code. Its coverage report measures the library and the app as the scenarios ran them;
// the library's in-memory managers are left out, since the app never uses them (Phase 9 plan, Decision 1).
plugins {
    java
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
    testImplementation(project(":example-spring"))
    testImplementation(project(":archetypes"))
    testImplementation(platform("org.springframework.boot:spring-boot-dependencies:4.2.0"))
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa")
    testImplementation("org.springframework.boot:spring-boot-starter-jackson")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway")
    testImplementation(platform("io.cucumber:cucumber-bom:8.1.0"))
    testImplementation("io.cucumber:cucumber-java")
    testImplementation("io.cucumber:cucumber-spring")
    testImplementation("io.cucumber:cucumber-junit-platform-engine")
    testImplementation("org.junit.platform:junit-platform-suite")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

// What the scenarios are measured against: every main class of the library and the app, but for the in-memory
// managers. Any other exclusion goes in the Phase 9 plan with its reason.
val measured = listOf(project(":archetypes"), project(":example-spring")).map { measuredProject ->
    measuredProject.layout.buildDirectory.dir("classes/java/main").map { dir ->
        fileTree(dir) { exclude("**/InMemory*") }
    }
}
val measuredSources = files(listOf(":archetypes", ":example-spring").map { project(it).file("src/main/java") })

listOf("jacocoTestReport", "jacocoTestCoverageVerification").forEach { name ->
    tasks.named<JacocoReportBase>(name) {
        dependsOn(":archetypes:classes", ":example-spring:classes")
        classDirectories.setFrom(measured)
        sourceDirectories.setFrom(measuredSources)
    }
}
