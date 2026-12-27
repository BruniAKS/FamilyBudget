plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    id("com.google.gms.google-services") apply false
    id("app.cash.paparazzi")
}

import java.util.Properties

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val signingDir = file(providers.gradleProperty("familyBudgetSigningDir").orElse("signing").get())
val signingPropertiesFile = signingDir.resolve("signing.properties")
val isReleaseBuildRequested = gradle.startParameter.taskNames.any {
    it.contains("Release", ignoreCase = true) || it.contains("verifyReleaseCert", ignoreCase = true)
}
val signingProperties = Properties().apply {
    if (signingPropertiesFile.isFile) {
        signingPropertiesFile.inputStream().use { load(it) }
    } else if (isReleaseBuildRequested) {
        error("Missing $signingPropertiesFile. Release requires the original signing key.")
    }
}

fun signingProperty(name: String): String =
    signingProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: error("signing.properties is missing $name")

android {
    namespace = "ru.familybudget.app"
    compileSdk = 35

    signingConfigs {
        if (signingPropertiesFile.isFile) {
            create("release") {
                storeFile = signingDir.resolve(signingProperty("storeFile"))
                storePassword = signingProperty("storePassword")
                keyAlias = signingProperty("keyAlias")
                keyPassword = signingProperty("keyPassword")
            }
        }
    }

    defaultConfig {
        applicationId = "ru.familybudget.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 26
        versionName = "1.2.14"
        buildConfigField(
            "boolean",
            "FIREBASE_ENABLED",
            file("google-services.json").exists().toString(),
        )
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/LICENSE.md",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/NOTICE.md",
            )
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("com.google.dagger:hilt-android:2.52")
    ksp("com.google.dagger:hilt-compiler:2.52")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    implementation("androidx.hilt:hilt-work:1.2.0")
    ksp("androidx.hilt:hilt-compiler:1.2.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("org.xerial:sqlite-jdbc:3.47.2.0")
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

val expectedReleaseCertFile = signingDir.resolve("cert-sha256.txt")
val releaseSdkDirectory = android.sdkDirectory
val releaseApk = layout.buildDirectory.file("outputs/apk/release/app-release.apk")

tasks.register("verifyReleaseCert") {
    group = "verification"
    description = "Fails if the release APK certificate is not the permanent familybudget key."
    mustRunAfter("assembleRelease")
    doLast {
        val apk = releaseApk.get().asFile
        if (!apk.isFile) throw GradleException("Release APK not found: $apk")
        val apksigner = releaseSdkDirectory.resolve("build-tools").listFiles()
            ?.filter { it.isDirectory }
            ?.sortedBy { it.name }
            ?.lastOrNull()
            ?.resolve("lib/apksigner.jar")
            ?: throw GradleException("apksigner not found under $releaseSdkDirectory/build-tools")
        val process = ProcessBuilder(File(System.getProperty("java.home"), "bin/java").absolutePath, "-jar", apksigner.absolutePath, "verify", "--print-certs", apk.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        val code = process.waitFor()
        if (code != 0) throw GradleException("apksigner verify failed ($code):\n$output")
        val actual = Regex("certificate SHA-256 digest:\\s*([0-9a-fA-F]+)")
            .find(output)
            ?.groupValues
            ?.get(1)
            ?.lowercase()
            ?: throw GradleException("No SHA-256 digest in apksigner output:\n$output")
        if (!expectedReleaseCertFile.isFile) throw GradleException("Missing $expectedReleaseCertFile")
        val expectedReleaseCertSha256 = expectedReleaseCertFile.readText().trim().lowercase().replace(":", "")
        if (actual != expectedReleaseCertSha256) {
            throw GradleException(
                "Release APK certificate SHA-256 is $actual, expected $expectedReleaseCertSha256. " +
                    "Release builds must use the original signing key.",
            )
        }
        logger.lifecycle("Release certificate SHA-256 matches $actual")
    }
}

tasks.configureEach {
    if (name == "assembleRelease") {
        finalizedBy("verifyReleaseCert")
    }
}
