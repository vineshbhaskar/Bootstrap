plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

// Single source of truth for the BEATX patient app's applicationId.
// Change this here — it flows into both Kotlin (BuildConfig.BEATX_PACKAGE)
// and the manifest's <queries> tag.
val beatxPackage = "com.xelements.ai.beatxpatient"

android {
    namespace = "com.beatx.bootstrap"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.beatx.bootstrap"
        minSdk = 26
        // 32 = Android 12L — keeps BluetoothAdapter.enable()/disable() working.
        // Android 13+ only blocks those calls for apps targeting SDK 33+.
        // compileSdk stays at 35, so all modern APIs are still available.
        targetSdk = 32
        versionCode = 1
        versionName = "0.1.0"

        manifestPlaceholders["beatxPackage"] = beatxPackage
        buildConfigField("String", "BEATX_PACKAGE", "\"$beatxPackage\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.google.android.material:material:1.12.0")

    // Firebase — uses BoM so all versions stay in sync automatically
    implementation(platform("com.google.firebase:firebase-bom:33.1.0"))
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-auth-ktx")
}
