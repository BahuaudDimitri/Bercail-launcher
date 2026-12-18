import org.gradle.api.tasks.bundling.Zip

plugins {
    id("bercail.android.data")
}

android {
    namespace = "io.github.bahuauddimitri.bercail.data.companion"
}

fun registerKitZip(name: String) = tasks.register<Zip>(name) {
    from(rootProject.file("pc/compagnon"))
    include("*.cs", "construire.bat", "installer.bat", "README.md")
    archiveFileName.set("bercail-compagnon.zip")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

androidComponents {
    onVariants { variant ->
        val kit = registerKitZip("packageCompanionPcKit" + variant.name.replaceFirstChar(Char::uppercase))
        variant.sources.assets?.addGeneratedSourceDirectory(kit, Zip::getDestinationDirectory)
        variant.hostTests.values.forEach { hostTest ->
            val testKit = registerKitZip("packageCompanionPcKit" + hostTest.name.replaceFirstChar(Char::uppercase))
            hostTest.sources.assets?.addGeneratedSourceDirectory(testKit, Zip::getDestinationDirectory)
        }
    }
}

dependencies {
    implementation(project(":core:domain"))

    testImplementation(libs.kotlinx.coroutines.test)
}
