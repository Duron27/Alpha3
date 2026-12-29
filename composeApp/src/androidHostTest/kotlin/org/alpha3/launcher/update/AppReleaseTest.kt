package org.alpha3.launcher.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the updater reads from GitLab's answer. */
class AppReleaseTest {
    private val links = """[
        {"name":"server","url":"https://gitlab.com/a/b/-/jobs/2/artifacts/file/server.zip"},
        {"name":"apk","url":"https://gitlab.com/a/b/-/jobs/1/artifacts/file/openmw-android-alpha3-3.2.apk"}]"""

    private fun json(description: String, links: String = this.links) =
        """{"tag_name":"3.2","description":"$description","assets":{"count":2,"links":$links}}"""

    @Test
    fun readsVersionCodeAndApk() {
        val release = parseRelease(json("Text\\n\\n## What is new\\n\\n- **Faster** [thing](https://x.y)\\n\\n<!-- versionCode: 260 -->\\n"))!!
        assertEquals("3.2", release.tag)
        assertEquals(260L, release.versionCode)
        assertEquals("https://gitlab.com/a/b/-/jobs/1/artifacts/raw/openmw-android-alpha3-3.2.apk", release.apkUrl)
        assertEquals("\u2022 Faster thing", release.notes)
    }

    @Test
    fun noUpdateWithoutVersionCodeOrApk() {
        assertNull(parseRelease(json("Release 3.1")))
        assertNull(parseRelease(json("<!-- versionCode: 260 -->", "[]")))
        assertNull(parseRelease(json("<!-- versionCode: 260 -->", """[{"url":"http://plain.example/a.apk"}]""")))
        assertNull(parseRelease("Rate limit exceeded"))
        assertNull(parseRelease(""))
    }

    @Test
    fun theLastMarkCounts() {
        // the tag's message comes before CI's own line
        assertEquals(260L, parseRelease(json("<!-- versionCode: 9999 -->\\n<!-- versionCode: 260 -->"))!!.versionCode)
    }
}
