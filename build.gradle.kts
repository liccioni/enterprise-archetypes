allprojects {
    group = "dev.archetypes"
    // release-please sets the version (see release-please-config.json); it bumps it from Conventional Commits
    version = rootDir.resolve("version.txt").readText().trim()
}

// Test coverage for every Java module: `./gradlew test` writes an HTML and XML report to
// build/reports/jacoco/test/, and `./gradlew check` (so `build`) fails if a module's coverage drops below its floor.
// Floors sit just under what the suite reaches today, so a change that adds untested code fails the build.
val coverageFloors = mapOf(
    // module to (line, branch) minimums, as fractions
    "archetypes" to (0.99 to 0.99),
    "example-spring" to (0.99 to 0.98),
    "example-persistence" to (0.99 to 0.98),
    "example-kitchen" to (0.99 to 0.98),
    "example-terminal" to (0.95 to 0.60),
    // the Cucumber scenarios alone, measured over the library and the app (Phase 9); raised as sub-phases land
    "example-e2e" to (0.46 to 0.29),
)

subprojects {
    plugins.withType<JavaPlugin> {
        apply(plugin = "jacoco")

        extensions.configure<JacocoPluginExtension> {
            toolVersion = libs.versions.jacoco.get()
        }

        tasks.named<Test>("test") {
            finalizedBy("jacocoTestReport")
        }

        tasks.named<JacocoReport>("jacocoTestReport") {
            dependsOn("test")
            reports {
                xml.required = true
                html.required = true
            }
        }

        val (lineFloor, branchFloor) = coverageFloors.getValue(project.name)
        tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
            dependsOn("test")
            violationRules {
                rule {
                    limit {
                        counter = "LINE"
                        minimum = lineFloor.toBigDecimal()
                    }
                    limit {
                        counter = "BRANCH"
                        minimum = branchFloor.toBigDecimal()
                    }
                }
            }
        }

        tasks.named("check") {
            dependsOn("jacocoTestCoverageVerification")
        }
    }
}
