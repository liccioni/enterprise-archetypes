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
    testImplementation(project(":example-persistence"))
    testImplementation(project(":example-kitchen"))
    testImplementation(project(":archetypes"))
    testImplementation(platform(libs.spring.boot.bom))
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa")
    testImplementation("org.springframework.boot:spring-boot-starter-jackson")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway")
    testImplementation(platform(libs.cucumber.bom))
    testImplementation(libs.cucumber.java)
    testImplementation(libs.cucumber.spring)
    testImplementation(libs.cucumber.junit.platform.engine)
    testImplementation(libs.junit.platform.suite)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

// What the scenarios are measured against: every main class of the library and the app, but for the in-memory
// managers. Any other exclusion goes in the Phase 9 plan with its reason.
val measured = listOf(project(":archetypes"), project(":example-persistence"), project(":example-kitchen"), project(":example-spring")).map { measuredProject ->
    measuredProject.layout.buildDirectory.dir("classes/java/main").map { dir ->
        fileTree(dir) { exclude("**/InMemory*") }
    }
}
val measuredSources = files(listOf(":archetypes", ":example-persistence", ":example-kitchen", ":example-spring").map { project(it).file("src/main/java") })

listOf("jacocoTestReport", "jacocoTestCoverageVerification").forEach { name ->
    tasks.named<JacocoReportBase>(name) {
        dependsOn(":archetypes:classes", ":example-persistence:classes", ":example-kitchen:classes", ":example-spring:classes")
        classDirectories.setFrom(measured)
        sourceDirectories.setFrom(measuredSources)
    }
}
