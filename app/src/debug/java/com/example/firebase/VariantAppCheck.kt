package com.example.firebase

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

internal fun installDukaanAppCheckProvider(appCheck: FirebaseAppCheck) {
    // A fresh, device-local secret is created by the SDK. Never embed a shared secret.
    appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
}
