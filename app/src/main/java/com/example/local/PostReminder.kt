package com.example.local

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.example.MainActivity
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

/** Approximate device reminder only; never posts to a social network. */
class PostReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val uid = inputData.getString("owner") ?: return Result.success()
        if (!com.example.BuildConfig.OFFLINE_PREVIEW && FirebaseAuth.getInstance().currentUser?.uid != uid) return Result.success()
        val id = inputData.getString("plan") ?: return Result.success()
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        manager.createNotificationChannel(NotificationChannel("campaign_reminders", "Campaign reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val destination = PendingIntent.getActivity(applicationContext, id.hashCode(), Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify(id.hashCode(), NotificationCompat.Builder(applicationContext, "campaign_reminders")
            .setSmallIcon(R.drawable.ic_dukaan_mark).setContentTitle("DukaanPost campaign reminder")
            .setContentText("Open your campaign calendar to review and share your post.")
            .setContentIntent(destination).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build())
        return Result.success()
    }
}
object PostReminder {
    private fun tag(uid: String) = "campaign_reminders_$uid"
    fun schedule(context: Context, uid: String, plan: LocalPlan) {
        val delay = (plan.time-System.currentTimeMillis()).coerceAtLeast(0)
        val work = OneTimeWorkRequestBuilder<PostReminderWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("owner" to uid, "plan" to plan.id)).addTag(tag(uid)).build()
        WorkManager.getInstance(context).enqueueUniqueWork("campaign_${plan.id}", ExistingWorkPolicy.REPLACE, work)
    }
    fun cancel(context: Context, id: String) { WorkManager.getInstance(context).cancelUniqueWork("campaign_$id") }
    fun cancelAll(context: Context, uid: String) { WorkManager.getInstance(context).cancelAllWorkByTag(tag(uid)) }
}
