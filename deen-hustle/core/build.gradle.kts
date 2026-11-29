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
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.adhan)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // Tests read the real bundled MUIS assets (owned by :data) so a bad asset fails CI.
    val muisAssets = rootProject.layout.projectDirectory.dir("data/src/main/assets/muis")
    inputs.dir(muisAssets).withPropertyName("muisAssets").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("muis.assets.dir", muisAssets.asFile.absolutePath)
}
