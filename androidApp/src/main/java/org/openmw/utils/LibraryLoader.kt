package org.openmw.utils

import org.alpha3.launcher.LauncherState
import android.util.Log
import org.openmw.OPENMW_MAIN_LIB
import org.openmw.OPENMW_UPSTREAM_MAIN_LIB
import org.openmw.UQM_MAIN_LIB
import org.openmw.DETHRACE_MAIN_LIB

object LibraryLoader {
    private const val TAG = "LibraryLoader"

    fun loadLibraries(): Array<String> {
        val base = arrayOf("SDL2", "GLESv3", "c++_shared", "openal")

        val jniLibsArray = when (LauncherState.tempCodeGroup) {
            "OpenMW" -> base + if (LauncherState.useUpstreamEngine) "openmw_upstream" else "openmw"
            "UQM" -> base + "uqm"
            "Dethrace" -> base + "dethrace"
            else -> emptyArray()
        }

        jniLibsArray.forEach {
            try {
                System.loadLibrary(it)
                Log.d(TAG, "Successfully loaded library: $it")
            } catch (e: UnsatisfiedLinkError) {
                Log.e(TAG, "Failed to load library: $it", e)
            }
        }
        return jniLibsArray
    }

    fun getMainSharedObject(): String {
        return when (LauncherState.tempCodeGroup) {
            "OpenMW" -> if (LauncherState.useUpstreamEngine) OPENMW_UPSTREAM_MAIN_LIB else OPENMW_MAIN_LIB
            "UQM" -> UQM_MAIN_LIB
            "Dethrace" -> DETHRACE_MAIN_LIB
            else -> ""
        }
    }
}
