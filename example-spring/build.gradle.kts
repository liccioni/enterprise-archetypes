plugins {
    java
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    // Builds the app's container image without a Dockerfile: `jibDockerBuild` into the local Docker daemon,
    // `jibBuildTar` to a tarball, `jib` straight to a registry (pass -Djib.to.image=<registry>/<name>).
    alias(libs.plugins.jib)
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

// The back office (example-web's dist/), served from static/.
val web = configurations.create("web") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    implementation(project(":archetypes"))
    // Parties, roles and saved rule sets: their storage, migrations (db/shared) and the runner for every module's.
    implementation(project(":example-persistence"))
    // The kitchen (Phase 19b): its storage, migrations (db/kitchen) and API, beside the shop and never depending on it.
    implementation(project(":example-kitchen"))
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    // Jackson 3 (tools.jackson.*) for the hand-written JSON columns; Boot 4 no longer pulls it in with JPA.
    implementation("org.springframework.boot:spring-boot-starter-jackson")
    // Flyway builds the shop's schema from src/main/resources/db/shop (ShopPersistence), after the shared one.
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    // Boot 4 names the servlet web stack "webmvc"; it brings embedded Tomcat and Jackson 3 message conversion.
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    // Boot 4 moved the H2 console's auto-configuration into its own module; it stays off unless the dev profile is on.
    implementation("org.springframework.boot:spring-boot-h2console")
    runtimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    // Boot 4 ships each test slice in its own module; this one has @DataJpaTest.
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    // ...and this one has MockMvc (@AutoConfigureMockMvc, MockMvcTester).
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation(testFixtures(project(":example-persistence")))
    testRuntimeOnly(libs.junit.platform.launcher)

    web(project(path = ":example-web", configuration = "webDist"))
}

tasks.processResources {
    from(web) {
        into("static")
    }
}

tasks.test {
    useJUnitPlatform()
    // DemoPageTest reads the clients' API paths from example-web; rerun it when a client changes.
    inputs.dir(layout.projectDirectory.dir("../example-web/src/api"))
    inputs.dir(layout.projectDirectory.dir("../example-web/src/kitchen"))
    inputs.dir(layout.projectDirectory.dir("../example-web/src/roles"))
}

// Boot's executable jar is the artifact to run. The plain jar (classifier "plain") stays enabled because
// example-e2e depends on this project, and a project dependency is resolved to it.

// bootRun tells the widget sale and seeds the kitchen demo on startup; tests and other runs leave the runners off.
tasks.bootRun {
    systemProperty("archetypes.widget-sale.enabled", "true")
    systemProperty("archetypes.kitchen-demo.enabled", "true")
}

// The container image: the JRE the app is built for, the app in layers (dependencies apart from classes, so a code
// change pushes only a small layer), run as an unprivileged user. The widget sale is recorded on start, as under
// bootRun, and the kitchen demo seeded, so a fresh container opens with something to show; its H2 database is in
// memory and starts empty.
jib {
    from {
        image = "eclipse-temurin:25-jre"
        platforms {
            platform { architecture = "amd64"; os = "linux" }
            platform { architecture = "arm64"; os = "linux" }
        }
    }
    to {
        image = "archetypes-example"
        tags = setOf(project.version.toString())
    }
    container {
        ports = listOf("8080")
        user = "1000:1000"
        jvmFlags = listOf(
            "-XX:MaxRAMPercentage=75",
            "-Darchetypes.widget-sale.enabled=true",
            "-Darchetypes.kitchen-demo.enabled=true",
        )
        creationTime = "USE_CURRENT_TIMESTAMP"
    }
}

// What /api/about reports: Boot writes META-INF/build-info.properties with the project's version and the commit,
// which GitHub Actions gives as GITHUB_SHA ("local" elsewhere). No build time, so an unchanged build stays
// up to date; the page shows when the running instance started instead.
springBoot {
    buildInfo {
        excludes = setOf("time")
        properties {
            additional.put("commit", providers.environmentVariable("GITHUB_SHA").map { it.take(12) }.orElse("local"))
        }
    }
}
