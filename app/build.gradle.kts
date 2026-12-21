import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.teacher.companion"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.teacher.companion.teacher"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }
    // A release key kept OUTSIDE the project: put its details in keystore.properties (never share that file).
    // Without it the build is signed with the normal Android debug key, which is fine for trying it out.
    val ksFile = rootProject.file("keystore.properties")
    val ks = Properties().also { if (ksFile.exists()) ksFile.inputStream().use { i -> it.load(i) } }
    signingConfigs {
        if (ksFile.exists()) create("release") {
            storeFile = file(ks.getProperty("storeFile")); storePassword = ks.getProperty("storePassword")
            keyAlias = ks.getProperty("keyAlias"); keyPassword = ks.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            signingConfig = if (ksFile.exists()) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }
    flavorDimensions += "edition"
    productFlavors {
        create("teacher") {
            dimension = "edition"
            applicationId = "com.teacher.companion.teacher"
            resValue("string", "app_name", "Teaching Companion")
        }
    }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
}
