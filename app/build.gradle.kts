import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("app.cash.paparazzi")
}

android {
    namespace = "com.joeygra.pulsetap"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.joeygra.pulsetap"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            val ks = rootProject.file("keystore/pulsetap.jks")
            if (ks.exists()) {
                storeFile = ks
                storePassword = "pulsetap123"
                keyAlias = "pulsetap"
                keyPassword = "pulsetap123"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (rootProject.file("keystore/pulsetap.jks").exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

// Fonts are bundled in the APK. If they are missing (fresh clone), fetch them before preBuild.
val fontDir = file("src/main/assets/fonts")
val fontFiles = mapOf(
    "LuckiestGuy.ttf" to "https://raw.githubusercontent.com/google/fonts/main/apache/luckiestguy/LuckiestGuy-Regular.ttf",
    "Fredoka.ttf" to "https://raw.githubusercontent.com/google/fonts/main/ofl/fredoka/Fredoka%5Bwdth%2Cwght%5D.ttf"
)

tasks.register("fetchFonts") {
    doLast {
        fontDir.mkdirs()
        fontFiles.forEach { (name, url) ->
            val out = File(fontDir, name)
            if (!out.exists() || out.length() < 1000) {
                URI(url).toURL().openStream().use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }
}

tasks.whenTaskAdded {
    if (name == "preBuild") {
        dependsOn("fetchFonts")
    }
}
