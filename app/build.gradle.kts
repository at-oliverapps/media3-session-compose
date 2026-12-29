import com.vanniktech.maven.publish.AndroidSingleVariantLibrary
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SourcesJar

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.vanniktech.maven.publish)
}

group = "io.oliverapps"
version = libs.versions.media3.get()

android {
    namespace = "io.oliverapps.media3.session.compose"

    compileSdk {
        version = release(36)
    }

    defaultConfig {
        minSdk = 23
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

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

mavenPublishing {

    coordinates(
        groupId = "io.oliverapps",
        artifactId = "media3-session-compose",
        version = libs.versions.media3.get()
    )

    pom {
        name.set("Media3 Session Compose")
        description.set("Seamlessly connect your Media3 Session Service to your Jetpack Compose UI.")
        inceptionYear.set("2026")
        url.set("https://github.com/at-oliverapps/media3-session-compose")

        organization {
            name.set("@oliverapps")
            url.set("https://oliverapps.io")
        }

        licenses {
            license {
                name.set("The Apache Software License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("repo")
            }
        }

        developers {
            developer {
                id.set("oliverlauritsen")
                name.set("Oliver Lauritsen")
                email.set("sonatype@oliverapps.io")
                url.set("https://oliverapps.io")
                organization.set("@oliverapps")
                organizationUrl.set("https://oliverapps.io")
            }
        }

        scm {
            connection.set("scm:git:https://github.com/at-oliverapps/media3-session-compose.git")
            developerConnection.set("scm:git:ssh://git@github.com/at-oliverapps/media3-session-compose.git")
            url.set("https://github.com/at-oliverapps/media3-session-compose")
        }

        issueManagement {
            system.set("GitHub Issues")
            url.set("https://github.com/at-oliverapps/media3-session-compose/issues")
        }

        ciManagement {
            system.set("GitHub Actions")
            url.set("https://github.com/at-oliverapps/media3-session-compose/actions")
        }
    }

    configure(
        AndroidSingleVariantLibrary(
            variant = "release",
            sourcesJar = SourcesJar.Sources(),
            javadocJar = JavadocJar.Empty()
        )
    )

    // Uploads and validates without auto-releasing; click "Publish" manually in Sonatype Central Portal.
    publishToMavenCentral(automaticRelease = false)

    if (
        providers.gradleProperty("signingInMemoryKey").isPresent ||
        providers.gradleProperty("signing.keyId").isPresent ||
        providers.gradleProperty("signing.gnupg.keyName").isPresent
    ) {
        signAllPublications()
    }
}

tasks.withType<org.gradle.api.publish.maven.tasks.PublishToMavenRepository>().configureEach {
    notCompatibleWithConfigurationCache("com.vanniktech.maven.publish SonatypeRepositoryBuildService injects BuildFeatures")
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
}
