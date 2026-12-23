package org.polyfrost.polyplus.compat

import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.utils.AnimationActivity
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.lang.reflect.Method

object DynamicFpsCompat {
    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/DynamicFpsCompat"))
    //? if > 1.8.9 {
    private const val MOD_CLASS = "dynamic_fps.impl.DynamicFPSMod"
    //?} else {
    /*private const val MOD_CLASS = "net.lostluma.dynamic_fps.impl.fabric.DynamicFPSMod"
    *///?}

    @Volatile
    private var holding = false

    @Volatile
    private var paused = false

    private val statusChanged: Method? by lazy {
        runCatching { Class.forName(MOD_CLASS).getMethod("onStatusChanged", Boolean::class.javaPrimitiveType) }.getOrNull()
    }

    private val focused: Any? by lazy {
        hook.attempt("Dynamic FPS has no FOCUSED power state; animations may run at a reduced frame rate", null) {
            Class.forName(MOD_CLASS).getMethod("powerState").returnType.enumConstants
                .first { (it as Enum<*>).name == "FOCUSED" }
        }
    }

    @JvmStatic
    fun paused(): Boolean = paused

    fun pause(value: Boolean) {
        if (paused == value) return
        paused = value
        statusChanged?.let { runCatching { it.invoke(null, true) } }
    }

    @JvmStatic
    fun holding(): Boolean = holding && !hook.broken

    @JvmStatic
    fun heldState(): Any? = if (holding()) focused else null

    @JvmStatic
    fun frame() {
        if (hook.broken) return
        holding = hook.attempt("Could not read animation state; Dynamic FPS will no longer be paused during animations", false) {
            AnimationActivity.update() && !ClientPlatform.windowMinimized()
        }
    }
}
