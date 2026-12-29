plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.vanniktech.maven.publish) apply false
}

// Running `./gradlew publishToMavenLocal` publishes the AAR to ~/.m2/repository.
tasks.register("publishToMavenLocal") {
    group = "publishing"
    description = "Publishes media3-session-compose to Maven Local."
    dependsOn(":app:publishToMavenLocal")
}

// Running `./gradlew publishToMavenCentral` signs, uploads, and validates the artifact on
// Sonatype Central Portal without releasing publicly, leaving it in VALIDATED state so you
// can manually click "Publish" at https://central.sonatype.com/publishing/deployments.
tasks.register("publishToMavenCentral") {
    group = "publishing"
    description = "Signs, uploads, and validates media3-session-compose on Sonatype Central Portal without releasing publicly."
    dependsOn(":app:publishToMavenCentral")
}