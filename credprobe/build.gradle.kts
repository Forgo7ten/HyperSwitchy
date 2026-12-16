plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.test.credprobe"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.test.credprobe"
        minSdk = 34
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
