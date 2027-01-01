package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.apache.logging.log4j.LogManager

object MercurizerCompat {
    private const val PACKAGE = "dev.edonme.mercurizer.client"

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/MercurizerCompat"))

    fun startupScreen(menu: Screen): Screen? {
        if (!Mods.mercurizer || hook.broken) return null
        return hook.attempt("Couldn't run Mercurizer's startup checks from the main menu", null) {
            benchmark(menu) ?: gpuWarning(menu)
        }
    }

    private fun benchmark(menu: Screen): Screen? {
        val due = type("MercurizerBenchmarkController")
            .getMethod("shouldShowBenchmarkScreen", Minecraft::class.java)
            .invoke(null, Minecraft.getInstance()) as Boolean
        if (!due) return null
        return type("MercurizerBenchmarkScreen").getConstructor(Screen::class.java).newInstance(menu) as Screen
    }

    private fun gpuWarning(menu: Screen): Screen? {
        val capabilities = type("MercurizerCapabilities")
        val warning = type("MercurizerIGpuWarningScreen")
        val gpu = capabilities.getMethod("getCached").invoke(null)
        //? if >= 26.2 {
        val probe = type("MercurizerVulkanProbe").getMethod("probe")
        val vulkanGpu = if (gpu == null) probe.invoke(null) else null
        val due = warning.getMethod("shouldShow", capabilities, probe.returnType).invoke(null, gpu, vulkanGpu) as Boolean
        val detected = gpu != null || vulkanGpu != null
        //?} else {
        /*val due = warning.getMethod("shouldShow", capabilities).invoke(null, gpu) as Boolean
        val detected = gpu != null
        *///?}
        if (!due) return null
        return warning.getConstructor(Screen::class.java, Boolean::class.javaPrimitiveType).newInstance(menu, detected) as Screen
    }

    private fun type(name: String): Class<*> = Class.forName("$PACKAGE.$name")
}
//?}
