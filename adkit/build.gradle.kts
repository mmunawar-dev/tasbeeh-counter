plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.adkit"
    compileSdk { version = release(36) { minorApiLevel = 1 } }

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // Next-Gen Google Mobile Ads SDK. `api` because RewardItem and AdValue appear in AdKit's public callbacks.
    api(libs.gma.next.gen)
    implementation(libs.ump)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.shimmer)

    // FirebaseFlagSource (Remote Config) and FirebaseAdAnalytics
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.config)
    implementation(libs.firebase.analytics)

    // Mediation adapters are left to the app on purpose.
}
