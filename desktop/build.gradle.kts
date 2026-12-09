plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    jvmToolchain(21)
    sourceSets.named("main") { kotlin.srcDir(rootProject.file("ui/src/main/kotlin")) }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("org.json:json:20250517")
    implementation("net.java.dev.jna:jna:5.16.0")
    runtimeOnly("com.google.crypto.tink:tink:1.24.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}

val desktopPackageName = "RoleCard Tavern"
val niceCardBuild = providers.gradleProperty("niceCardBuild").get()

compose.desktop {
    application {
        mainClass = "app.nicecard.tavern.desktop.DesktopAppKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg)
            modules("jdk.crypto.ec", "jdk.unsupported")
            packageName = desktopPackageName
            packageVersion = "1.0.$niceCardBuild"
            macOS {
                bundleID = "app.nicecard.tavern"
            }
        }
    }
}

tasks.register<Exec>("runLocal") {
    group = "application"
    description = "Builds and launches an isolated macOS preview without taking focus."
    dependsOn("createDistributable")
    val bundle = layout.buildDirectory.dir("compose/binaries/main/app/$desktopPackageName.app")
    val preview = rootProject.layout.projectDirectory.dir(".local/macos-preview")
    commandLine("/usr/bin/open", "-g", "-j", "-n", bundle.get().asFile.absolutePath,
        "--args", "--local-preview", preview.asFile.absolutePath)
}
