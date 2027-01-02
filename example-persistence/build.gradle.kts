plugins {
    java
    `java-library`
    `java-test-fixtures`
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

// Storage the example apps share. No Boot plugin: this module makes no executable jar, apps depend on it as a library.
dependencies {
    api(project(":archetypes"))
    api("org.springframework.boot:spring-boot-starter-data-jpa")
    api("org.springframework.boot:spring-boot-starter-flyway")
    api("org.springframework.boot:spring-boot-starter-webmvc")
    api("org.springframework.boot:spring-boot-starter-jackson")
    runtimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testRuntimeOnly(libs.junit.platform.launcher)

    // Helpers the shop's tests use too: fixtures, field-by-field comparison and reloading through TestEntityManager.
    testFixturesImplementation("org.assertj:assertj-core")
    testFixturesImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
}

// The Boot plugin adds this in the apps; without it Spring MVC can't name @PathVariable and @RequestParam arguments.
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}

tasks.test {
    useJUnitPlatform()
}
