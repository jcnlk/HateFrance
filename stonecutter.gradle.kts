plugins {
    id("dev.kikugie.stonecutter")
    alias(libs.plugins.spotless)
}

stonecutter active "26.2"

repositories {
    mavenCentral()
}

val ktlintVersion = libs.versions.ktlint.get()

spotless {
    lineEndings = com.diffplug.spotless.LineEnding.UNIX

    kotlin {
        target("src/**/*.kt")
        toggleOffOn()
        ktlint(ktlintVersion).setEditorConfigPath(rootProject.file(".editorconfig"))
    }

    kotlinGradle {
        target("*.gradle.kts")
        ktlint(ktlintVersion).setEditorConfigPath(rootProject.file(".editorconfig"))
    }

    format("misc") {
        target(
            fileTree("src") { include("**/*.java") },
            fileTree(".githooks") { include("*") },
            file("gradle.properties"),
            fileTree("versions") {
                include("*/gradle.properties")
                exclude("*/build/**")
            },
        )
        trimTrailingWhitespace()
        leadingTabsToSpaces(4)
        endWithNewline()
    }

    format("config") {
        target(
            fileTree(".") {
                include("*.json", "*.yml", "*.yaml")
                exclude("build/**", "versions/**", ".gradle/**")
            },
            fileTree(".github") { include("**/*.yml", "**/*.yaml") },
            fileTree("gradle") { include("*.versions.toml") },
            fileTree("src") { include("**/*.json") },
        )
        trimTrailingWhitespace()
        leadingTabsToSpaces(2)
        endWithNewline()
    }

    format("markdown") {
        target(
            fileTree(".") {
                include("*.md")
                exclude("build/**", "versions/**", ".gradle/**")
            },
        )
        leadingTabsToSpaces(2)
        endWithNewline()
    }
}

abstract class VerifyStonecutterVcsVersion : DefaultTask() {
    @get:Input
    abstract val activeVersion: Property<String>

    @get:Input
    abstract val vcsVersion: Property<String>

    @TaskAction
    fun verify() {
        val active = activeVersion.get()
        val vcs = vcsVersion.get()
        check(active == vcs) {
            "Spotless must run with the Stonecutter VCS version ($vcs) active, " +
                "but $active is active. Run `./gradlew \"Reset active project\"` first."
        }
    }
}

val verifySpotlessVcsVersion = tasks.register<VerifyStonecutterVcsVersion>("verifySpotlessVcsVersion") {
    activeVersion.set(stonecutter.active?.version ?: "")
    vcsVersion.set(stonecutter.vcsVersion.version)
}

tasks.matching { it.name.startsWith("spotless") }.configureEach {
    dependsOn(verifySpotlessVcsVersion)
}

tasks.named<Delete>("clean") {
    group = "build"
    description = "Deletes collected artifacts and every version's build output."
    delete(layout.buildDirectory)
    dependsOn(stonecutter.tasks.names("clean"))
}

tasks.register("buildAll") {
    group = "build"
    description = "Builds every Minecraft version and collects its JAR in build/libs."
    dependsOn(stonecutter.tasks.names("build"))
    dependsOn(stonecutter.tasks.names("collectJar"))
}

tasks.register("buildActive") {
    group = "build"
    description = "Builds only the active Minecraft version."
    dependsOn(stonecutter.tasks.names("build") { metadata.isActive })
}

tasks.register("runActive") {
    group = "fabric"
    description = "Runs the client for the active Minecraft version."
    dependsOn(stonecutter.tasks.names("runClient") { metadata.isActive })
}
