plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    id("maven-publish")
}

android {
    namespace = "io.oliverapps.library.media3.session.compose"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 21
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }

    // 2. ENABLE JETPACK COMPOSE FOR THE LIBRARY
    buildFeatures {
        compose = true
    }

    // Tells Gradle how to compile your Java/Kotlin targets smoothly
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
}

// Wrap the block using standard Android library publication setup
afterEvaluate {
    publishing {
        publications {
            register<MavenPublication>("release") {
                // This tells Gradle to safely fetch the component after evaluation completes
                from(components["release"])

                groupId = "com.github.at-oliverapps"
                artifactId = "media3-session-compose"
                version = "1.0.0"
            }
        }
    }
}