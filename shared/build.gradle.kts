plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

kotlin {
    jvmToolchain(21)
    jvm()

    sourceSets {
        jvmMain.dependencies {
            api("com.squareup.okhttp3:okhttp:4.12.0")
            api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("com.google.re2j:re2j:1.8")
            implementation("org.commonmark:commonmark:0.33.0")
            compileOnly("com.google.crypto.tink:tink:1.24.0")
            compileOnly("org.json:json:20250517")
        }
    }
}
