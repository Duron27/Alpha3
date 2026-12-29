package org.alpha3.launcher.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The newest release. By the project's number, which stays the same if the project is moved or renamed. */
const val LATEST_RELEASE_URL = "https://gitlab.com/api/v4/projects/82368516/releases/permalink/latest"

/** A published release of the launcher, as far as updating needs it. */
data class AppRelease(val tag: String, val versionCode: Long, val apkUrl: String, val notes: String)

// Written by the releaseJob in .gitlab-ci.yml; not shown on the release's page
private val versionCodeMark = Regex("""<!--\s*versionCode:\s*(\d{1,10})\s*-->""")

/**
 * The release in GitLab's answer [json]; null if it does not say its version code or has no APK (3.1 and older), or is not
 * a release at all. Tags and commit hashes do not tell which of two builds is newer; the version code does, and it is also
 * what Android goes by.
 */
fun parseRelease(json: String): AppRelease? = runCatching {
    val release = Json.parseToJsonElement(json).jsonObject
    val tag = release.text("tag_name") ?: return null
    val description = release.text("description").orEmpty()
    val code = versionCodeMark.findAll(description).lastOrNull()?.groupValues?.get(1)?.toLong() ?: return null
    val links = (release["assets"] as? JsonObject)?.get("links") as? JsonArray ?: return null
    val url = links.firstNotNullOfOrNull { link ->
        (link as? JsonObject)?.text("url")?.takeIf {
            // this device itself: a test's server, through adb reverse
            (it.startsWith("https://") || it.startsWith("http://127.0.0.1:")) && it.endsWith(".apk")
        }
    } ?: return null
    // The release links to the job artifact's page (/file/); /raw/ is the file itself
    AppRelease(tag, code, url.replace("/artifacts/file/", "/artifacts/raw/"), readableNotes(description))
}.getOrNull()

private fun JsonObject.text(key: String): String? = (this[key])?.jsonPrimitive?.contentOrNull

/** What is new, as plain text: that section of the release's text if there is one, or else all of it. */
internal fun readableNotes(markdown: String): String {
    val heading = Regex("""(?im)^#+\s*what(?: is|'s) new.*$""").find(markdown)
    return (if (heading != null) markdown.substring(heading.range.last + 1) else markdown)
        .replace(Regex("""<!--[\s\S]*?-->"""), "")
        .replace(Regex("""\[([^\]]*)]\([^)]*\)"""), "$1")
        .replace(Regex("""(?m)^#+\s*"""), "")
        .replace(Regex("""(?m)^[-*]\s+"""), "\u2022 ")
        .replace("**", "").replace("`", "")
        .trim()
}
