package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import com.mojang.authlib.GameProfile
import net.minecraft.client.Minecraft
import org.polyfrost.polyplus.client.cosmetics.LocalAccountSkin
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.UUID
//? if >= 1.21.10 {
import net.minecraft.world.entity.player.PlayerSkin
//?} else {
/*import net.minecraft.client.resources.PlayerSkin
*///?}

object CapesCompat {
    private var previewOwner: UUID? = null
    private var reloadedFor: UUID? = null

    @JvmStatic
    fun previewProfile(original: GameProfile): GameProfile {
        if (previewOwner == null) previewOwner = original.id
        return if (isStale()) Minecraft.getInstance().gameProfile else original
    }

    @JvmStatic
    fun previewSkin(original: PlayerSkin): PlayerSkin = if (isStale()) LocalAccountSkin.skin() else original

    @JvmStatic
    fun previewSlim(original: Boolean): Boolean = if (isStale()) LocalAccountSkin.slim() else original

    @JvmStatic
    fun previewCapeLoaded(original: Boolean): Boolean {
        if (!original || !isStale()) return original
        val id = ClientPlatform.localPlayerUuid()
        if (reloadedFor == id) return true
        reloadedFor = id
        return false
    }

    private fun isStale(): Boolean {
        val owner = previewOwner ?: return false
        return owner != ClientPlatform.localPlayerUuid()
    }
}
//?}
