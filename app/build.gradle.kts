plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
}

val offlinePreview = providers.gradleProperty("dukaanpostOfflinePreview").orNull == "true"
val uiTests = providers.gradleProperty("dukaanpostUiTests").orNull == "true"
val adMobDemo = providers.gradleProperty("dukaanpostAdMobDemo").orNull == "true"
val ownerTestKeystore = providers.gradleProperty("dukaanpostTestKeystore").orNull
require(!offlinePreview || !adMobDemo) { "Offline preview must never include an ad SDK." }

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.dukaanpost.mkrtxz"
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 9
        versionName = "1.1"
        buildConfigField("Boolean", "BILLING_TEST_ENABLED", "false")
        buildConfigField("Boolean", "OFFLINE_PREVIEW", "false")
    }

    // Force the exact owner-held debug-only signer in secure APK workflows.
    signingConfigs.getByName("debug").apply {
        if (ownerTestKeystore != null) {
            storeFile = file(ownerTestKeystore)
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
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
    sourceSets.getByName("release").kotlin.srcDir("src/noads/java")
    if (adMobDemo) {
        sourceSets.getByName("debug").kotlin.srcDir("src/adsdemo/java")
        sourceSets.getByName("debug").manifest.srcFile("src/adsdemo/AndroidManifest.xml")
    } else {
        sourceSets.getByName("debug").kotlin.srcDir("src/noads/java")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("debug")) { variant ->
        variant.enableAndroidTest = uiTests
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    if (uiTests) {
        androidTestImplementation(platform(libs.androidx.compose.bom))
        androidTestImplementation("androidx.compose.ui:ui-test-junit4")
        androidTestImplementation("androidx.test:runner:1.6.2")
        androidTestImplementation("androidx.test.ext:junit:1.2.1")
        androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
        debugImplementation("androidx.compose.ui:ui-test-manifest")
    }
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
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
    implementation("com.google.firebase:firebase-config")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.android.billingclient:billing:8.3.0")
    debugImplementation(libs.firebase.appcheck.debug)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    // Demo IDs only, opt-in build. No ad SDK in the normal beta or release.
    if (adMobDemo) {
        add("debugImplementation", "com.google.android.gms:play-services-ads:24.8.0")
        add("debugImplementation", "com.google.android.ump:user-messaging-platform:4.0.0")
    }
}

