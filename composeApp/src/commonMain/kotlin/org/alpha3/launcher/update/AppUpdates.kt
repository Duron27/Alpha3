package org.alpha3.launcher.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.alpha3.launcher.mods.downloader.ModHttp
import org.alpha3.launcher.utils.GameFilesPreferences
import org.alpha3.launcher.utils.GameFilesPreferences.getPreference
import org.alpha3.launcher.utils.GameFilesPreferences.setPreference
import org.alpha3.launcher.utils.Platform
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** What the platform does for an update: download the APK and hand it to the system's installer. */
interface AppUpdater {
    val installedVersionCode: Long
    /** False for builds a release cannot replace (debug builds: another signing key). */
    val checksByItself: Boolean
    /** Where to ask for the newest release. */
    val releaseUrl: String get() = LATEST_RELEASE_URL
    /** True if the user already lets this app install apps; if not, opens the system's page for that. */
    fun askToInstall(): Boolean
    /** Downloads [release] (or uses the finished download) and opens the installer. Throws [UpdateException]. */
    suspend fun install(release: AppRelease, onProgress: (Float) -> Unit)
}

/** An update that failed, with a message for the user. */
class UpdateException(message: String) : Exception(message)

/** Looks for a newer release and installs it. The banner (UpdateBanner) and the settings show its state. */
@OptIn(ExperimentalTime::class)
object AppUpdates {
    private const val DAY = 24 * 60 * 60 * 1000L
    private const val LATER = 7 * DAY

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val updater get() = Platform.features.appUpdater
    private var job: Job? = null

    /** The newer release to offer, if there is one. */
    var available by mutableStateOf<AppRelease?>(null)
        private set
    /** 0 to 1 while the update downloads. */
    var progress by mutableStateOf<Float?>(null)
        private set
    /** How the last check or update went, for the user. */
    var message by mutableStateOf<String?>(null)
        private set
    var checking by mutableStateOf(false)
        private set

    private fun now() = Clock.System.now().toEpochMilliseconds()

    /** When the launcher opens: asks GitLab at most once a day, and says nothing if that fails. */
    suspend fun checkOnStart() {
        val updater = updater ?: return
        if (!updater.checksByItself || available != null) return
        if (!getPreference(GameFilesPreferences.UPDATE_CHECK_KEY, true).first()) return
        val since = now() - getPreference(GameFilesPreferences.UPDATE_LAST_CHECK_KEY, 0L).first()
        // The answer is kept, so the banner is there on every start and not only once a day
        val answer = if (since in 0 until DAY) getPreference(GameFilesPreferences.UPDATE_ANSWER_KEY, "").first()
            else runCatching { ask(updater) }.getOrElse { if (it is CancellationException) throw it; return }
        val release = newer(answer, updater) ?: return
        val putOff = getPreference(GameFilesPreferences.UPDATE_LATER_CODE_KEY, 0L).first() == release.versionCode &&
            now() - getPreference(GameFilesPreferences.UPDATE_LATER_TIME_KEY, 0L).first() in 0 until LATER
        if (!putOff) available = release
    }

    /** The settings' "Check now". */
    fun checkNow() {
        val updater = updater ?: return
        if (checking || progress != null) return
        checking = true
        message = null
        scope.launch {
            try {
                val release = newer(ask(updater), updater)
                available = release
                message = if (release == null) "You have the newest version" else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Could not reach GitLab. Try again later"
            } finally {
                checking = false
            }
        }
    }

    private suspend fun ask(updater: AppUpdater): String {
        val answer = ModHttp.getText(updater.releaseUrl, userAgent = "Alpha3")
        setPreference(GameFilesPreferences.UPDATE_ANSWER_KEY, answer)
        setPreference(GameFilesPreferences.UPDATE_LAST_CHECK_KEY, now())
        return answer
    }

    private fun newer(answer: String, updater: AppUpdater) =
        parseRelease(answer)?.takeIf { it.versionCode > updater.installedVersionCode }

    fun update() {
        val updater = updater ?: return
        val release = available ?: return
        if (progress != null) return
        if (!updater.askToInstall()) {
            message = "Allow Alpha3 to install apps, then come back and press Update again"
            return
        }
        message = null
        progress = 0f
        job = scope.launch {
            try {
                updater.install(release) { progress = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateException) {
                message = e.message
            } catch (e: Exception) {
                message = "The download failed. Check the connection and try again"
            } finally {
                progress = null
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    /** Hides this release for a week; a newer one shows up at once. */
    fun later() {
        val release = available ?: return
        available = null
        message = null
        scope.launch {
            setPreference(GameFilesPreferences.UPDATE_LATER_CODE_KEY, release.versionCode)
            setPreference(GameFilesPreferences.UPDATE_LATER_TIME_KEY, now())
        }
    }

    /** From the platform: what the system's installer answered, null for nothing to say. */
    fun installerAnswered(text: String?) {
        message = text
    }
}
