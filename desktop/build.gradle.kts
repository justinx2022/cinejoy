plugins {
    id("java")
    id("application")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    // Desktop playback engine (wraps native libVLC from an installed VLC Media Player)
    implementation("uk.co.caprica:vlcj:4.8.2")
    implementation("org.slf4j:slf4j-nop:1.7.36")
    // Same JSON shape as the Android app's SourceRepository (org.json)
    implementation("org.json:json:20240303")
}

base {
    archivesName = "cinejoy-desktop"
}

application {
    mainClass = "dev.justin.cinejoy.desktop.Main"
    applicationName = "CineJoy"
}

tasks.jar {
    manifest {
        attributes["Main-Class"] = "dev.justin.cinejoy.desktop.Main"
    }
}

// Packages a self-contained Windows app image: build/dist/CineJoy/CineJoy.exe
// with a bundled Java runtime (no WiX needed; use --type msi later for an installer).
val distDir = layout.buildDirectory.dir("dist")
tasks.register<Exec>("packageExe") {
    dependsOn(tasks.installDist)
    outputs.dir(distDir)
    doFirst {
        delete(distDir)
    }
    commandLine(
        "jpackage",
        "--type", "app-image",
        "--name", "CineJoy",
        "--app-version", "1.0.0",
        "--vendor", "CineJoy",
        "--input", layout.buildDirectory.dir("install/CineJoy/lib").get().asFile.absolutePath,
        "--main-jar", "cinejoy-desktop.jar",
        "--dest", distDir.get().asFile.absolutePath,
    )
}

// Zips the app image for distribution: build/distrib/CineJoy-windows-x64.zip
tasks.register<Zip>("zipExe") {
    dependsOn("packageExe")
    from(distDir)
    include("CineJoy/**")
    archiveFileName = "CineJoy-windows-x64.zip"
    destinationDirectory = layout.buildDirectory.dir("distrib")
}
