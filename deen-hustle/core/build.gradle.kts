import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// :core — pure Kotlin, no Android imports (KMP-ready).
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    api(libs.kotlinx.datetime)
    api(libs.kotlinx.serialization.json)
    implementation(libs.adhan)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Tests read the real bundled MUIS assets (owned by :data) so a bad asset fails CI.
val muisAssets = rootProject.layout.projectDirectory.dir("data/src/main/assets/muis")

tasks.withType<Test>().configureEach {
    inputs.dir(muisAssets).withPropertyName("muisAssets").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.layout.projectDirectory.dir("content")).withPropertyName("content").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("muis.assets.dir", muisAssets.asFile.absolutePath)
    systemProperty("content.dir", rootProject.layout.projectDirectory.dir("content").asFile.absolutePath)
}

tasks.test {
    // MuisParityTest is a tracked report, not a gate (owner decision, see CLAUDE.md #1).
    useJUnitPlatform { excludeTags("parity-report") }
}

// Exact raw-model parity with MUIS. Fails until the model matches 365/365; never loosen it.
tasks.register<Test>("muisParityReport") {
    description = "Exact MUIS parity of the raw calculator (report: build/reports/muis-parity.md)."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("parity-report") }
    outputs.upToDateWhen { false }
}
