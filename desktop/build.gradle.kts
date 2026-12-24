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
val desktopVersion = "1.0.$niceCardBuild"

compose.desktop {
    application {
        mainClass = "app.nicecard.tavern.desktop.DesktopAppKt"
        jvmArgs += listOf("-Drolecard.version=$desktopVersion", "-Drolecard.build=$niceCardBuild")
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg)
            modules("jdk.crypto.ec", "jdk.unsupported")
            packageName = desktopPackageName
            packageVersion = desktopVersion
            macOS {
                bundleID = "app.nicecard.tavern"
                // The same mark as the Android launcher and website.
                iconFile.set(project.file("icons/rolecard-tavern.icns"))
            }
        }
    }
}

val localPreviewDirectory = rootProject.layout.projectDirectory.dir(".local/macos-preview")
val localPreviewOutput = layout.buildDirectory.dir("local-preview")
val localPreviewBundle = localPreviewOutput.map { it.dir("RoleCard Preview.app") }
val prepareLocalPreview = tasks.register<Exec>("prepareLocalPreview") {
    val sourceBundle = layout.buildDirectory.dir("compose/binaries/main/app/$desktopPackageName.app")
    val script = rootProject.layout.projectDirectory.file("scripts/prepare-local-macos-preview.sh")
    dependsOn("createDistributable")
    inputs.dir(sourceBundle)
    inputs.file(script)
    inputs.property("previewDirectory", localPreviewDirectory.asFile.path)
    outputs.dir(localPreviewOutput)
    commandLine("/bin/bash", script.asFile.path, sourceBundle.get().asFile.path,
        localPreviewBundle.get().asFile.path, localPreviewDirectory.asFile.path)
}

tasks.register<Exec>("runLocal") {
    group = "application"
    description = "Builds and launches an isolated macOS preview without taking focus."
    dependsOn(prepareLocalPreview)
    commandLine("/usr/bin/open", "-g", "-j", "-n", localPreviewBundle.get().asFile.path)
}
