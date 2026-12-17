plugins {
    id("bercail.android.library")
}

android {
    namespace = "io.github.bahuauddimitri.bercail.feature.companion"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:domain"))
    // The PC is only listened to while the screen saver is started.
    implementation(libs.androidx.lifecycle.runtime.compose)

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
}
