plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "me.myraclez.betternotes.ink"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        minSdk = 29
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core-model"))
    implementation(libs.androidx.core.ktx)
    api(libs.ink.authoring)
    api(libs.ink.brush)
    api(libs.ink.geometry)
    api(libs.ink.rendering)
    api(libs.ink.strokes)
    implementation(libs.input.motionprediction)
    testImplementation(libs.junit)
}
