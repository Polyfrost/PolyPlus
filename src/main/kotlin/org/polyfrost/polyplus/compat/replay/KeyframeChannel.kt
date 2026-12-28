package org.polyfrost.polyplus.compat.replay

import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.polyplus.compat.Mods
import java.util.function.BiConsumer
import java.util.function.BooleanSupplier
import java.util.function.Function
import java.util.function.LongSupplier
import java.util.function.Supplier

object KeyframeChannel {
    private val share get() = FabricLoader.getInstance().objectShare

    val replaying: Boolean get() = Mods.keyframe && (share.get("keyframe:replaying") as? BooleanSupplier)?.asBoolean == true

    // Keyframe shares this entry as a BiConsumer<String, Supplier<String>>
    @Suppress("UNCHECKED_CAST")
    fun register(id: String, sampler: () -> String?) {
        if (!Mods.keyframe) return
        share.whenAvailable("keyframe:register_channel") { _, register ->
            (register as? BiConsumer<String, Supplier<String?>>)?.accept(id, Supplier(sampler))
        }
    }

    fun nanos(): Long? = (share.get("keyframe:nanos") as? LongSupplier)?.asLong

    // Keyframe shares this entry as a Function<String, String>
    @Suppress("UNCHECKED_CAST")
    fun replayed(id: String): String? = (share.get("keyframe:channel") as? Function<String, String?>)?.apply(id)
}
