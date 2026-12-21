import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    id("bercail.android.data")
}

abstract class PackageCompanionKitTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun packageKit() {
        val outDir = outputDirectory.get().asFile
        outDir.mkdirs()
        val zipFile = File(outDir, "bercail-compagnon.zip")
        ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
            sourceFiles.files
                .sortedBy { it.name }
                .forEach { file ->
                    val entry = ZipEntry(file.name).apply { time = 0L }
                    zip.putNextEntry(entry)
                    file.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
        }
    }
}

android {
    namespace = "io.github.bahuauddimitri.bercail.data.companion"
}

val kitSources = rootProject.fileTree("pc/compagnon") {
    include("*.cs", "hook.mjs", "construire.bat", "installer.bat", "README.md")
}

fun registerKitZip(name: String) = tasks.register<PackageCompanionKitTask>(name) {
    sourceFiles.from(kitSources)
}

androidComponents {
    onVariants { variant ->
        val suffix = variant.name.replaceFirstChar(Char::uppercase)
        val kit = registerKitZip("packageCompanionPcKit$suffix")
        variant.sources.assets?.addGeneratedSourceDirectory(kit, PackageCompanionKitTask::outputDirectory)
        variant.hostTests.values.forEach { hostTest ->
            val testSuffix = hostTest.name.replaceFirstChar(Char::uppercase)
            val testKit = registerKitZip("packageCompanionPcKit$testSuffix")
            hostTest.sources.assets?.addGeneratedSourceDirectory(
                testKit,
                PackageCompanionKitTask::outputDirectory
            )
        }
    }
}

dependencies {
    implementation(project(":core:domain"))

    testImplementation(libs.kotlinx.coroutines.test)
}
