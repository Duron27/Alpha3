package org.openmw.mods

import android.content.Context
import android.util.Log
import org.alpha3.moddownloader.AndroidModDownloaderHost
import org.openmw.plugins.Plugins

/** A free member's Nexus page opens in a plugin's screen when one offers to, otherwise in a Custom Tab (its nxm:// link comes back through MainActivity). */
class NexusPageHost(context: Context) : AndroidModDownloaderHost(context) {
    override fun openNexusPage(url: String) {
        val handled = try { Plugins.nexusPageOpener?.open(url) == true } catch (e: Throwable) {
            Log.e("NexusPageHost", "Plugin could not open $url", e)
            false
        }
        if (!handled) super.openNexusPage(url)
    }

    override fun closeNexusPages() = Plugins.closeScreens()
}
