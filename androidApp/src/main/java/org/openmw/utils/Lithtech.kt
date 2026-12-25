package org.openmw.utils

import android.system.Os
import android.util.Log
import org.alpha3.launcher.paths.OpenMWPaths

/**
 * LithTech (cpp/lithtech, private build): No One Lives Forever 1 and 2 on one engine, liblithtech.so.
 * Each game's files go in Alpha3/nolf or Alpha3/nolf2 (the game's folder from a PC install: the .rez files,
 * autoexec.cfg, display.cfg, Profiles, Save); the game's code is in the app (libnolf1_*.so, libnolf2_*.so).
 * The engine writes its output to lithtech.log in the game's folder.
 */
object Lithtech {
    private data class Game(val folder: String, val libPrefix: String, val title: String, val args: List<String>)

    private val games = mapOf(
        "NOLF" to Game(
            "nolf", "nolf1_", "No One Lives Forever",
            listOf(
                "-rez", "nolf.rez", "-rez", "nolf2.rez", "-rez", "nolfu003.rez", "-rez", "nolfcres003.rez",
                "-rez", "nolfgoty.rez", "-rez", "widescreengoty.rez", "+multiplayer", "0",
            ),
        ),
        "NOLF2" to Game("nolf2", "nolf2_", "No One Lives Forever 2", emptyList()),
    )

    val gameNames: List<String> get() = games.keys.toList()

    fun isLithtech(codeGroup: String) = codeGroup in games

    fun gameDir(codeGroup: String): String = "${OpenMWPaths.USER_FILE_STORAGE}/${games.getValue(codeGroup).folder}"

    /** Before the engine library loads: where the game is and which game libraries to open */
    fun setEnvironment(codeGroup: String) {
        val game = games[codeGroup] ?: return
        Os.setenv("LITHTECH_GAME_DIR", gameDir(codeGroup), true)
        Os.setenv("LITHTECH_LIB_PREFIX", game.libPrefix, true)
        Log.i("Lithtech", "${game.title}: ${gameDir(codeGroup)}")
    }

    fun arguments(codeGroup: String): Array<String> {
        val game = games[codeGroup] ?: return emptyArray()
        return (listOf("-windowtitle", game.title) + game.args).toTypedArray()
    }
}
