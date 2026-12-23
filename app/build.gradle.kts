import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
}

fun semverToVersionCode(version: String): Int {
    val parts = version.trim().removePrefix("v").split(Regex("[.\\-+_]"))
    val major = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
    return major * 10000 + minor * 100 + patch
}

val requestedVersionName = (
    providers.gradleProperty("versionName").orNull
        ?: System.getenv("VERSION_NAME")
        ?: "1.0.0"
).trim().removePrefix("v").ifBlank { "1.0.0" }

val resolvedVersionCode = (
    providers.gradleProperty("versionCode").orNull
        ?: System.getenv("VERSION_CODE")
)?.toIntOrNull() ?: semverToVersionCode(requestedVersionName).coerceAtLeast(1)

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}

fun signingValue(propertyName: String, envName: String): String? =
    keystoreProperties.getProperty(propertyName) ?: System.getenv(envName)

android {
    namespace = "com.zoo.adtools"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.zoo.adtools"
        minSdk = 26
        targetSdk = 35
        versionCode = resolvedVersionCode
        versionName = requestedVersionName
        resValue("string", "module_version_name", requestedVersionName)
    }

    signingConfigs {
        val storeFilePath = signingValue("storeFile", "KEYSTORE_PATH")
        if (!storeFilePath.isNullOrBlank()) {
            create("release") {
                storeFile = file(storeFilePath)
                storePassword = signingValue("storePassword", "KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = false
        resValues = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/*.kotlin_module"
            )
        }
    }
}

dependencies {
    compileOnly("io.github.libxposed:api:101.0.1")
    implementation("io.github.libxposed:service:101.0.0")
}
