plugins {
    java
    `java-library`
    alias(libs.plugins.spring.dependency.management)
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencyManagement {
    imports {
        mavenBom(libs.spring.boot.bom.get().toString())
    }
}

// The kitchen's checklists, runs and alerts, on top of the shared storage. No Boot plugin: apps depend on it as a
// library. It never depends on the shop (example-spring); NoShopDependencyTest checks the compiled classes.
dependencies {
    api(project(":example-persistence"))
    runtimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation(testFixtures(project(":example-persistence")))
    testRuntimeOnly(libs.junit.platform.launcher)
}

// The Boot plugin adds this in the apps; without it Spring MVC can't name @PathVariable and @RequestParam arguments.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}

tasks.test {
    useJUnitPlatform()
}
