plugins {
    id("com.android.application")
}

android {
    namespace = "com.np2kai.android"
    compileSdk = 36
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.np2kai.android"
        minSdk = 28
        targetSdk = 36
        versionCode = 7
        versionName = "1.1.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17", "-O2", "-fexceptions", "-fno-strict-aliasing")
                cFlags += listOf("-O2", "-fno-strict-aliasing")
            }
        }
    }

    // NP2KAI_RE release signing configuration (read from environment variables only)
    val np2kaiReKeystorePath = System.getenv("NP2KAI_RE_KEYSTORE_PATH")
    val np2kaiReKeystorePassword = System.getenv("NP2KAI_RE_KEYSTORE_PASSWORD")
    val np2kaiReKeyAlias = System.getenv("NP2KAI_RE_KEY_ALIAS")
    val np2kaiReKeyPassword = System.getenv("NP2KAI_RE_KEY_PASSWORD")
    val hasNp2kaiReReleaseSigning =
        !np2kaiReKeystorePath.isNullOrBlank() &&
            !np2kaiReKeystorePassword.isNullOrBlank() &&
            !np2kaiReKeyAlias.isNullOrBlank() &&
            !np2kaiReKeyPassword.isNullOrBlank()

    signingConfigs {
        create("release") {
            if (hasNp2kaiReReleaseSigning) {
                storeFile = file(np2kaiReKeystorePath!!)
                storePassword = np2kaiReKeystorePassword
                keyAlias = np2kaiReKeyAlias
                keyPassword = np2kaiReKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (hasNp2kaiReReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isJniDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.documentfile:documentfile:1.0.0")
}
