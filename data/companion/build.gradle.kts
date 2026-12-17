plugins {
    id("bercail.android.data")
}

android {
    namespace = "io.github.bahuauddimitri.bercail.data.companion"
}

dependencies {
    implementation(project(":core:domain"))

    testImplementation(libs.kotlinx.coroutines.test)
}
