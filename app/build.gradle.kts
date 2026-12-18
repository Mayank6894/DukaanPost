plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
}

val offlinePreview = providers.gradleProperty("dukaanpostOfflinePreview").orNull == "true"

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.dukaanpost.mkrtxz"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
        buildConfigField("Boolean", "BILLING_TEST_ENABLED", "false")
        buildConfigField("Boolean", "OFFLINE_PREVIEW", "false")
    }

    // Release artifacts must be signed by the owner's upload key outside source control.
    // Debug uses Android Gradle Plugin's standard local debug keystore.
    buildTypes {
        debug {
            if (offlinePreview) {
                applicationIdSuffix = ".preview"
                versionNameSuffix = "-preview"
                buildConfigField("Boolean", "OFFLINE_PREVIEW", "true")
            }
            buildConfigField("Boolean", "BILLING_TEST_ENABLED", (!offlinePreview && providers.gradleProperty("dukaanpostBillingTest").orNull == "true").toString())
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    if (offlinePreview) sourceSets.getByName("debug").manifest.srcFile("src/preview/AndroidManifest.xml")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.coil.compose)
    implementation("androidx.media3:media3-transformer:1.8.0")
    implementation("androidx.media3:media3-effect:1.8.0")
    implementation("androidx.media3:media3-common:1.8.0")

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.ai)
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.android.billingclient:billing:8.3.0")
    implementation(libs.firebase.appcheck.debug)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
}

