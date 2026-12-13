plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "id.sidogiri.labsoma.analisasoal"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.sidogiri.labsoma.analisasoal"
        minSdk = 24
        targetSdk = 35
        // Nomor versi otomatis dari nomor build GitHub Actions
        val buildNo = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = buildNo
        versionName = "1.0.$buildNo"
    }

    // Kunci tanda tangan tetap, supaya APK versi baru bisa dipasang menimpa versi lama di HP.
    // Bisa diganti lewat GitHub Secrets: KEYSTORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD.
    signingConfigs {
        create("labsoma") {
            storeFile = file("analisasoal.keystore")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "labsoma123"
            keyAlias = System.getenv("KEY_ALIAS") ?: "analisasoal"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "labsoma123"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("labsoma")
        }
        release {
            signingConfig = signingConfigs.getByName("labsoma")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.core:core-splashscreen:1.0.1")
}
