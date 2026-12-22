package org.polyfrost.polyplus.client.nameplate.render

//? if = 1.8.9 {
/*import dev.rdh.argentum.api.render.entity.NameTagBatching
import net.fabricmc.loader.api.FabricLoader

object LegacyNameTagBatching {
    private val available = FabricLoader.getInstance().isModLoaded("argentum") &&
        runCatching {
            Class.forName("dev.rdh.argentum.api.render.entity.NameTagBatching", false, LegacyNameTagBatching::class.java.classLoader)
                .getMethod("drawDirect", Runnable::class.java)
        }.isSuccess

    @JvmStatic
    fun batch(tags: List<Runnable>) {
        if (available) NameTagBatching.batch(tags) else tags.forEach(Runnable::run)
    }

    @JvmStatic
    fun drawDirect(draw: Runnable) {
        if (available) NameTagBatching.drawDirect(draw) else draw.run()
    }
}
*///?}
