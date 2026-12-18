package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.internal.StorageHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Owner-only test enrollment. Debug source set only; no code/secret in release APK. */
@Composable
internal fun OwnerAppCheckPanel() {
    if (BuildConfig.OFFLINE_PREVIEW) return
    val context = LocalContext.current
    val user = FirebaseAuth.getInstance().currentUser
    if (user?.isEmailVerified != true || !user.email.equals(context.getString(R.string.support_email), ignoreCase = true)) return
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var busy by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf("Check whether AI access is activated on this test phone.") }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Owner test device", style = MaterialTheme.typography.titleMedium)
            Text(outcome)
            Button(enabled = !busy, onClick = {
                scope.launch {
                    busy = true
                    try {
                        FirebaseAppCheck.getInstance().getAppCheckToken(true).await()
                        outcome = "App Check is verified. You can now test AI campaigns."
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        outcome = "This installation needs approval. Copy its private activation token and register it in Firebase Console > App Check > Apps > Manage debug tokens, then retry."
                    } finally { busy = false }
                }
            }) { Text("Check AI connection") }
            OutlinedButton(enabled = !busy, onClick = {
                // StorageHelper is the pinned debug SDK's app-private token store. Read only
                // after an explicit owner action, never log, upload or persist it ourselves.
                val secret = runCatching {
                    StorageHelper(context.applicationContext, FirebaseApp.getInstance().persistenceKey).retrieveDebugSecret()
                }.getOrNull()
                if (secret.isNullOrBlank()) {
                    outcome = "Token not available yet. Tap Check AI connection first."
                } else {
                    val clip = ClipData.newPlainText("DukaanPost private test token", secret)
                    clip.description.extras = PersistableBundle().apply {
                        putBoolean("android.content.extra.IS_SENSITIVE", true)
                    }
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                    outcome = "Private token copied. Paste only in your Firebase Console, never in a chat or public file. Revoke it after testing."
                }
            }) { Text("Copy private activation token") }
            OutlinedButton(onClick = {
                uriHandler.openUri("https://console.firebase.google.com/project/dukaanpost-f9f5f/appcheck/apps")
            }) { Text("Open Firebase activation settings") }
        }
    }
}
