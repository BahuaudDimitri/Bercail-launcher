import org.gradle.api.tasks.bundling.Zip

plugins {
    id("bercail.android.data")
}

android {
    namespace = "io.github.bahuauddimitri.bercail.data.companion"
}

androidComponents {
    onVariants { variant ->
        val taskName = "packageCompanionPcKit" + variant.name.replaceFirstChar(Char::uppercase)
        val packageKit = tasks.register<Zip>(taskName) {
            from(rootProject.file("pc/compagnon"))
            include("*.cs", "construire.bat", "installer.bat", "README.md")
            archiveFileName.set("bercail-compagnon.zip")
            isPreserveFileTimestamps = false
            isReproducibleFileOrder = true
        }
        variant.sources.assets?.addGeneratedSourceDirectory(packageKit, Zip::getDestinationDirectory)
    }
}

dependencies {
    implementation(project(":core:domain"))

    testImplementation(libs.kotlinx.coroutines.test)
}
