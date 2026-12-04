plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "app.nicecard.tavern"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.nicecard.tavern"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        versionName = "0.1.11-dev"
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    jvmToolchain(21)
    sourceSets.named("main") { kotlin.srcDir(rootProject.file("ui/src/main/kotlin")) }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.room:room-runtime:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
