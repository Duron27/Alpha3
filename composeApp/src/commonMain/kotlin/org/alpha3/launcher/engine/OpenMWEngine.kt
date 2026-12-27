package org.alpha3.launcher.engine

import org.alpha3.gamecontrols.engine.Engine

/** What Alpha3's own screens ask of the running OpenMW, next to the input the shared controls send ([Engine]). */
interface OpenMWCalls {
    /**
     * Asks the running game for the benchmark (support/src/benchmark.cpp): it starts a few seconds later and takes
     * about two minutes. False where there is none.
     */
    fun startBenchmark(): Boolean = false

    /**
     * Asks the running game for the inspector's report (support/src/inspector.cpp): a frame is captured over the next
     * few frames. False where there is none.
     */
    fun requestInspector(): Boolean = false

    /** The inspector's report as JSON once it is made (handed over once); null until then. */
    fun inspectorReport(): String? = null

    /** The platform's own accounting of the process's memory, as label and value lines. */
    fun platformMemory(): List<Pair<String, String>> = emptyList()

    /**
     * Where the game's HUD elements are (support/src/hudlayout.cpp), for the overlay's edit mode: one line an element,
     * "name visible left top width height scale scales placed", in fractions of the screen. Null without a game.
     */
    fun hudLayout(): String? = null

    /** Puts a HUD element at [left], [top] (fractions of the screen) and [scale]; [keep] writes the layout file. */
    fun hudSet(name: String, left: Float, top: Float, scale: Float, keep: Boolean) {}

    /** Every HUD element back where the game puts it. */
    fun hudReset() {}

    /**
     * The ReShade effects (support/src/vulkan/reshade.cpp, Vulkan renderer only): the shader files, the preset's
     * techniques and their values, as JSON. Null where there are none (another renderer, iOS).
     */
    fun effectsReport(): String? = null

    /** A change to the effects' preset, words separated by tabs (reshade.cpp, Effects::command). */
    fun effectsCommand(command: String) {}
}

/** The calls of the installed [Engine.bridge], or nothing where it has none. */
object OpenMWEngine : OpenMWCalls {
    private val own: OpenMWCalls? get() = Engine.bridge as? OpenMWCalls

    override fun startBenchmark(): Boolean = own?.startBenchmark() ?: super.startBenchmark()
    override fun requestInspector(): Boolean = own?.requestInspector() ?: super.requestInspector()
    override fun inspectorReport(): String? = own?.inspectorReport() ?: super.inspectorReport()
    override fun platformMemory(): List<Pair<String, String>> = own?.platformMemory() ?: super.platformMemory()
    override fun hudLayout(): String? = own?.hudLayout() ?: super.hudLayout()
    override fun hudSet(name: String, left: Float, top: Float, scale: Float, keep: Boolean) { own?.hudSet(name, left, top, scale, keep) }
    override fun hudReset() { own?.hudReset() }
    override fun effectsReport(): String? = own?.effectsReport() ?: super.effectsReport()
    override fun effectsCommand(command: String) { own?.effectsCommand(command) }
}
