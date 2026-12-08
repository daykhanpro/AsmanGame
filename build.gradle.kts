plugins {
    id("com.android.application") version "8.9.1"
    id("org.jetbrains.kotlin.android") version "2.1.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
}

android {
    namespace = "tm.yyldyz.game"
    compileSdk = 36
    defaultConfig {
        applicationId = "tm.yyldyz.game"
        minSdk = 29
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"
        ndk { abiFilters += "arm64-v8a" }
    }
    signingConfigs {
        create("fixed") {
            storeFile = file("app.keystore")
            storePassword = "asman123"
            keyAlias = "asman"
            keyPassword = "asman123"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("fixed")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    sourceSets["main"].apply {
        manifest.srcFile("AndroidManifest.xml")
        res.setSrcDirs(listOf("res"))
        java.setSrcDirs(listOf("src"))
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
}
