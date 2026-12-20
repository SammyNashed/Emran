package io.github.sammynashed.emran.data.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.sammynashed.emran.BuildConfig
import io.github.sammynashed.emran.MainActivity
import io.github.sammynashed.emran.R
import java.util.concurrent.TimeUnit

/**
 * Tells the user, with one quiet notification, that a newer Emran is out. Only the self-updating
 * (site/Telegram) build does this; F-Droid updates itself. Twice a day it reads the same small
 * latest.json the "Check for updates" button reads, and nothing else is sent. One notice per
 * version, and the user can switch it off in Settings > Updates ([enabled]).
 * Tapping it opens Emran; the update itself is still the user's tap on "Update now".
 */
object UpdateWatch {
    private const val PREFS = "emran_update"
    private const val KEY_ON = "watch_on"
    private const val KEY_TOLD = "told_version_code"
    private const val CHANNEL = "emran_update_v1"
    private const val WORK = "emran_update_watch"

    fun enabled(context: Context): Boolean =
        BuildConfig.SELF_UPDATE && context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, true)

    fun setEnabled(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply()
        schedule(context)
    }

    /** Idempotent: KEEP leaves an already scheduled job alone, so calling it on every start is cheap. */
    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)
        if (!enabled(context)) { wm.cancelUniqueWork(WORK); return }
        val req = PeriodicWorkRequestBuilder<Worker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val c = applicationContext
            if (!enabled(c)) return Result.success()
            val ar = c.getSharedPreferences("emran_settings", Context.MODE_PRIVATE).getString("current_language", "en") == "ar"
            val r = UpdateChecker.check(c, ar)
            android.util.Log.d("UpdateWatch", "check -> $r")
            val found = r as? UpdateChecker.Result.Available ?: return Result.success()
            // Compare by name-independent version code stored the last time we told; tell once per version.
            val prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val key = found.versionName.hashCode()
            if (prefs.getInt(KEY_TOLD, 0) == key) return Result.success()
            val posted = notify(c, found, ar)
            android.util.Log.d("UpdateWatch", "notice for ${found.versionName} posted=$posted")
            if (posted) prefs.edit().putInt(KEY_TOLD, key).apply()
            return Result.success()
        }
    }

    private fun notify(context: Context, found: UpdateChecker.Result.Available, ar: Boolean): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, if (ar) "تحديثات عِمران" else "Emran updates", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            context, 7410, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val mb = found.plan?.size?.let { "%.1f".format(it / 1048576.0) }
        val title = if (ar) "إصدار جديد من عِمران: ${found.versionName}" else "Emran ${found.versionName} is out"
        val text = if (ar) "افتح الإعدادات ← التحديثات" + (mb?.let { " (تنزيل نحو $it ميغا)" } ?: "")
                   else "Settings > Updates" + (mb?.let { " (about $it MB to download)" } ?: "")
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_emran)
            .setColor(io.github.sammynashed.emran.service.NOTIF_ACCENT)
            .setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true)
            .build()
        return runCatching { NotificationManagerCompat.from(context).notify(7410, n) }.isSuccess
    }
}
