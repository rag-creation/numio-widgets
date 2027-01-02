plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.rr.numio.widgets"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.rr.numio.widgets"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "1.2.0"
    }

    signingConfigs {
        // Only for test builds. This key is public on purpose: it lets each test APK install
        // over the last one. Real releases are signed by hand with the private Numio key.
        getByName("debug") {
            storeFile = file("test-only.keystore")
            storePassword = "android"
            keyAlias = "test"
            keyPassword = "android"
        }
    }

    buildTypes {
        // Test builds install as a separate "Widgets Test" app
        debug {
            // A made-up language with longer words, to see if every text can be translated and still fits
            isPseudoLocalesEnabled = true
            applicationIdSuffix = ".test"
            // Shown on the About page, to tell test builds apart. Set by GitHub, empty anywhere else.
            System.getenv("GITHUB_RUN_NUMBER")?.let { versionNameSuffix = " test $it" }
            resValue("string", "app_name", "Widgets Test")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            resValue("string", "app_name", "Widgets by Numio")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // Lets the phone offer the languages of this app in its settings
    androidResources { generateLocaleConfig = true }
    buildFeatures {
        compose = true
        resValues = true
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Tests only: Google's mirror of Maven Central, which refuses GitHub's build machines less often
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.id", "google-mirror")
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
        }
    }
    // A language may be done in parts. What isn't translated yet shows in English.
    lint { disable += "MissingTranslation" }
    // Required for F-Droid: don't embed Google-signed dependency metadata
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)

    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
