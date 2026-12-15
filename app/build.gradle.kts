plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "rocks.midas.gloed"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "rocks.midas.gloed"
        minSdk = 26
        manifestPlaceholders["allowLan"] = "false"
        targetSdk = 36
        versionCode = 10
        versionName = "0.1.0"
    }

    buildTypes {
        create("beta") {
            initWith(getByName("release"))
            manifestPlaceholders["allowLan"] = "true"
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-beta.9"
            matchingFallbacks += "release"
        }
        debug {
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-dev"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.compose.foundation:foundation:1.13.0")
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.ui:ui-tooling-preview:1.13.0")
    debugImplementation("androidx.compose.ui:ui-tooling:1.13.0")
    testImplementation("org.json:json:20240303")
    testImplementation("junit:junit:4.13.2")
}
