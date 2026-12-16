package local.rigatoni.tweaks

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

data class Release(val version: String, val apkUrl: String)

/** Checks the GitHub releases page and installs newer APKs from it. */
object Updater {
    const val REPO = "rigatoni534/SystemUI-Tweaks"
    private const val JOB = 534

    fun prefs(context: Context) = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun autoEnabled(context: Context) = prefs(context).getBoolean("auto", true)

    fun schedule(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (!autoEnabled(context)) {
            jobs.cancel(JOB)
        } else if (jobs.getPendingJob(JOB) == null) {
            jobs.schedule(
                JobInfo.Builder(JOB, ComponentName(context, UpdateJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(6 * 60 * 60 * 1000L)
                    .setPersisted(true)
                    .build()
            )
        }
    }

    private fun open(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        connection.setRequestProperty("User-Agent", "RigatoniSystemUITweaks")
        if (connection.responseCode != 200) throw Exception("GitHub said ${connection.responseCode}")
        return connection
    }

    /** The newest release if it is newer than this build, otherwise null. Blocks. */
    fun check(): Release? {
        val json = JSONObject(open("https://api.github.com/repos/$REPO/releases/latest").inputStream.bufferedReader().readText())
        val version = json.getString("tag_name").removePrefix("v")
        if (!newer(version, BuildConfig.VERSION_NAME)) return null
        val assets = json.getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val url = asset.getString("browser_download_url")
            if (asset.getString("name").endsWith(".apk") && url.startsWith("https://github.com/$REPO/")) {
                return Release(version, url)
            }
        }
        throw Exception("Release $version has no APK")
    }

    fun newer(candidate: String, current: String): Boolean {
        val a = candidate.split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    /**
     * Downloads and installs a release. Android checks that it is signed with the same key as this
     * build, and asks the user to confirm unless this app installed the current version itself. Blocks.
     */
    @Synchronized
    fun install(context: Context, release: Release) {
        val file = File(context.cacheDir, "update.apk")
        open(release.apkUrl).inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val result = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            session.commit(result.intentSender)
        }
        file.delete()
    }

    fun notify(context: Context, title: String, text: String, action: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("updates", "Updates", NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(
            1, Notification.Builder(context, "updates")
                .setSmallIcon(R.drawable.ic_monochrome)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(context, 0, action, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                .build()
        )
    }
}

class UpdateJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            try {
                Updater.check()?.let { Updater.install(applicationContext, it) }
            } catch (e: Exception) {
                android.util.Log.w("RigatoniTweaks", "update check failed", e)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (SettingsActivity.visible) context.startActivity(confirm)
            else Updater.notify(context, "Rigatoni update ready", "Tap to install it", confirm)
        } else if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
            val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Error $status"
            android.util.Log.w("RigatoniTweaks", "update failed: $message")
            Updater.notify(context, "Rigatoni update failed", message, Intent(context, SettingsActivity::class.java))
        }
    }
}

/** A new version is installed, but SystemUI is still running the old code until it restarts. */
class ReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Updater.schedule(context)
        context.sendBroadcast(Intent(Config.ACTION).setPackage("com.android.systemui").putExtra("restart", true))
    }
}
