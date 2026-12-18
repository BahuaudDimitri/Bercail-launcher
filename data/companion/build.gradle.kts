import org.gradle.api.tasks.bundling.Zip

plugins {
    id("bercail.android.data")
}

val packageCompanionPcKit = tasks.register<Zip>("packageCompanionPcKit") {
    from(rootProject.file("pc/compagnon"))
    include("*.cs", "construire.bat", "installer.bat", "README.md")
    archiveFileName.set("bercail-compagnon.zip")
    destinationDirectory.set(layout.buildDirectory.dir("generated/companionAssets"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

android {
    namespace = "io.github.bahuauddimitri.bercail.data.companion"
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            packageCompanionPcKit,
            Zip::getDestinationDirectory
        )
    }
}

dependencies {
    implementation(project(":core:domain"))

    testImplementation(libs.kotlinx.coroutines.test)
}
