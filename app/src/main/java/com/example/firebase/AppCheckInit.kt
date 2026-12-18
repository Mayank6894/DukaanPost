package com.example.firebase

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck

private const val TAG = "AppCheckInit"

fun configureAppCheck(context: Context) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context)
        val appCheck = FirebaseAppCheck.getInstance()
        installDukaanAppCheckProvider(appCheck)
    } catch (e: Exception) {
        Log.e(TAG, "App Check initialization failed: ${e.javaClass.simpleName}")
    }
}
