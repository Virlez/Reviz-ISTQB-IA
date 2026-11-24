plugins {
    id("com.android.application") version "8.11.1"
}

android {
    namespace = "io.github.virlez.reviz"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.virlez.reviz"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "1.4.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
