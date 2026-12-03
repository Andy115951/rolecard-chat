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
            compileOnly("org.json:json:20250517")
        }
    }
}
