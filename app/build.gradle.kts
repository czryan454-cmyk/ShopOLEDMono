plugins {
    id("com.android.application")
}

android {
    namespace = "com.neeraj.shopoled"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.neeraj.shopoled"
        minSdk = 31
        targetSdk = 35
        versionCode = 190
        versionName = "1.9"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    compileOnly("de.robv.android.xposed:api:82")
}
