import com.github.gradle.node.npm.task.NpmTask

// The back office (Phase 14): a React + Mantine app built with Vite. Gradle downloads a pinned Node, so
// `./gradlew build` needs no Node installed; it lints, tests and builds the app, and example-spring serves dist/.
plugins {
    base
    alias(libs.plugins.node)
}

node {
    download = true
    version = "26.15.1"
    npmInstallCommand = "ci"
}

// What every npm task reads, so each is up to date when none of it has changed.
val sources = files("src", "index.html", "package.json", "package-lock.json", "tsconfig.json", "vite.config.ts",
    "eslint.config.js", ".prettierrc", ".prettierignore")

val npmBuild = tasks.register<NpmTask>("npm_run_build") {
    description = "Type-checks the app and builds it into dist/."
    dependsOn(tasks.npmInstall)
    args = listOf("run", "build")
    inputs.files(sources).withPropertyName("sources").withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir("dist").withPropertyName("dist")
}

// Lint and tests leave nothing behind, so each writes a stamp file to have an output Gradle can check.
fun registerChecked(name: String, script: String, what: String) = tasks.register<NpmTask>(name) {
    description = what
    dependsOn(tasks.npmInstall)
    args = listOf("run", script)
    inputs.files(sources).withPropertyName("sources").withPathSensitivity(PathSensitivity.RELATIVE)
    val stamp = layout.buildDirectory.file("$name.stamp")
    outputs.file(stamp).withPropertyName("stamp")
    doLast { stamp.get().asFile.writeText("ok\n") }
}

val npmLint = registerChecked("npm_run_lint", "lint", "Runs ESLint and checks Prettier formatting.")
val npmTest = registerChecked("npm_run_test", "test", "Runs the Vitest suite.")

tasks.check {
    dependsOn(npmLint, npmTest)
}

tasks.assemble {
    dependsOn(npmBuild)
}

tasks.clean {
    delete("dist")
}

// What example-spring takes into its static resources: the built app.
configurations.consumable("webDist")
artifacts.add("webDist", file("dist")) {
    builtBy(npmBuild)
}
