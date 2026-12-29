package org.openmw.utils

import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.alpha3.launcher.update.AppRelease
import org.alpha3.launcher.update.AppUpdater
import org.alpha3.launcher.update.AppUpdates
import org.alpha3.launcher.update.UpdateException
import org.openmw.BuildConfig
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Updates the launcher from its GitLab releases. Android itself refuses an APK signed with another key or older than the
 * installed one.
 */
class AndroidAppUpdater(private val app: Application) : AppUpdater {
    private val dir = File(app.cacheDir, "updates")

    override val installedVersionCode: Long =
        PackageInfoCompat.getLongVersionCode(app.packageManager.getPackageInfo(app.packageName, 0))

    init {
        // The APK this version was installed from, and older ones
        dir.listFiles()?.forEach { file ->
            val code = file.name.removePrefix("alpha3-").substringBefore('.').toLongOrNull()
            if (code == null || code <= installedVersionCode) file.delete()
        }
    }

    // For testing: adb shell setprop debug.alpha3.update_url <address of a release's json>. Off (empty) by default
    private val testUrl = runCatching {
        ProcessBuilder("getprop", "debug.alpha3.update_url").start().inputStream.bufferedReader().use { it.readText().trim() }
    }.getOrDefault("")

    override val releaseUrl get() = testUrl.ifEmpty { super.releaseUrl }
    override val checksByItself get() = !BuildConfig.DEBUG || testUrl.isNotEmpty()

    override fun askToInstall(): Boolean {
        if (app.packageManager.canRequestPackageInstalls()) return true
        app.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${app.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return false
    }

    override suspend fun install(release: AppRelease, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val apk = File(dir, "alpha3-${release.versionCode}.apk")
        // A finished download is kept: Android may close the app when the user allows it to install apps
        if (!isRelease(apk, release)) {
            dir.deleteRecursively()
            dir.mkdirs()
            download(release.apkUrl, apk, onProgress)
            if (!isRelease(apk, release)) {
                apk.delete()
                throw UpdateException("The downloaded file is not Alpha3 ${release.tag}. Try again later")
            }
        }
        openInstaller(apk)
    }

    private fun isRelease(apk: File, release: AppRelease): Boolean {
        if (!apk.isFile) return false
        val info = app.packageManager.getPackageArchiveInfo(apk.path, 0) ?: return false
        return info.packageName == app.packageName && PackageInfoCompat.getLongVersionCode(info) == release.versionCode
    }

    private suspend fun download(url: String, apk: File, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
        val part = File(apk.path + ".part")
        client.newCall(Request.Builder().url(url).header("User-Agent", "Alpha3").build()).execute().use { response ->
            if (!response.isSuccessful) throw UpdateException("The download failed (HTTP ${response.code}). Try again later")
            val body = response.body ?: throw UpdateException("The download failed. Try again later")
            val size = body.contentLength()
            // The installer makes its own copy, then the app itself is unpacked from that
            if (size > 0 && dir.usableSpace < size * 3)
                throw UpdateException("Not enough free space: the update needs ${size * 3 / 1_000_000} MB")
            var done = 0L
            var shown = -1L
            body.byteStream().use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (size > 0 && done * 100 / size != shown) {
                            shown = done * 100 / size
                            onProgress(done.toFloat() / size)
                        }
                    }
                }
            }
            if (size > 0 && done != size) throw UpdateException("The download was cut off. Try again")
        }
        if (!part.renameTo(apk)) throw UpdateException("The update could not be saved")
    }

    private fun openInstaller(apk: File) {
        val installer = app.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            setSize(apk.length())
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("alpha3.apk", 0, apk.length()).use { output ->
                    apk.inputStream().use { it.copyTo(output, 256 * 1024) }
                    session.fsync(output)
                }
                // Mutable: the system adds its answer to the intent
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                session.commit(
                    PendingIntent.getBroadcast(app, id, Intent(app, UpdateInstallReceiver::class.java), flags).intentSender
                )
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw UpdateException("Android's installer did not take the update: ${e.message}")
        }
    }
}

/** The system installer's answers: first that the user has to confirm, then how it went (on success the app is replaced). */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let {
                    context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> AppUpdates.installerAnswered(null)
            PackageInstaller.STATUS_FAILURE_CONFLICT -> AppUpdates.installerAnswered(
                "This app was signed with another key, so it cannot be updated. Back up your saves, uninstall it and install the new one")
            PackageInstaller.STATUS_FAILURE_STORAGE -> AppUpdates.installerAnswered("Not enough free space to install the update")
            else -> AppUpdates.installerAnswered(
                "The update was not installed: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "unknown error"}")
        }
    }
}
