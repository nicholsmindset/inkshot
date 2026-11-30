// :app — Compose UI, navigation, onboarding, widgets, Quick Settings tile.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.deenhustle.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.deenhustle.app" // final — never change
        minSdk = 26
        targetSdk = 37
        // CI can bump these per upload: DH_VERSION_CODE / DH_VERSION_NAME.
        versionCode = System.getenv("DH_VERSION_CODE")?.toInt() ?: 1
        versionName = System.getenv("DH_VERSION_NAME") ?: "0.9.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing reads ONLY from environment variables (never commit keys) — see docs/RELEASING.md.
    // Without them the release build is produced unsigned (CI, local checks).
    val keystorePath: String? = System.getenv("DH_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("DH_KEYSTORE_PASSWORD") ?: error("DH_KEYSTORE_PASSWORD not set")
                keyAlias = System.getenv("DH_KEY_ALIAS") ?: error("DH_KEY_ALIAS not set")
                keyPassword = System.getenv("DH_KEY_PASSWORD") ?: error("DH_KEY_PASSWORD not set")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true // R8
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // content/ (OEM guides, later Islamic content with sources) ships as app assets.
    sourceSets["main"].assets.directories += rootProject.layout.projectDirectory.dir("content").asFile.path

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Dev-only renders (SkyRenderTest): ./gradlew :app:testDebugUnitTest -PdhRenderDir=/some/dir
        providers.gradleProperty("dhRenderDir").orNull?.let { dir -> unitTests.all { it.systemProperty("dh.render.dir", dir) } }
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
        checkDependencies = true
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data"))
    implementation(project(":alarms"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.work.runtime.ktx)
    implementation(libs.glance.appwidget)
    implementation(libs.zxing.core) // generates the printable Fajr Rise QR, offline
    implementation(libs.billing) // Deen Hustle Plus: Play Store app IPC only

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.datastore.preferences) // PlusRepositoryTest builds a real PlusStore
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}
