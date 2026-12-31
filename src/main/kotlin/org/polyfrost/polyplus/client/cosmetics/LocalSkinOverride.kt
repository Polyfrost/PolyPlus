package org.polyfrost.polyplus.client.cosmetics

import net.minecraft.resources.Identifier
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.polyplus.client.gui.preview.PreviewSkin
import java.util.UUID

//? if >= 1.21.10 {
import net.minecraft.core.ClientAsset
import net.minecraft.world.entity.player.PlayerModelType
import net.minecraft.world.entity.player.PlayerSkin
//?} elif > 1.8.9 {
/*import net.minecraft.client.resources.PlayerSkin
*///?}

object LocalSkinOverride {
    private class Checked(val shown: Identifier, val skin: PreviewSkin, val stale: Boolean)

    private var checked: Checked? = null

    @JvmStatic
    fun forPlayer(playerId: UUID): PreviewSkin? = MojangSkinService.localPreviewSkin(playerId)

    /** The skin to show in place of [shown], or null when it's already right or another mod hides the player's skin */
    @JvmStatic
    fun replacementFor(playerId: UUID, shown: Identifier): PreviewSkin? {
        val skin = forPlayer(playerId) ?: return null
        val check = checked?.takeIf { it.skin === skin && it.shown == shown }
            ?: Checked(shown, skin, MojangSkinService.isStaleLocalSkin(playerId, shown.toString())).also { checked = it }
        return skin.takeIf { check.stale && !Platform.player().overridesSkin(playerId) }
    }

    //? if > 1.8.9 {
    private class Entry(val shown: PlayerSkin, val skin: PreviewSkin, val result: PlayerSkin)

    private var last: Entry? = null

    @JvmStatic
    fun replaceStale(playerId: UUID, shown: PlayerSkin): PlayerSkin {
        //? if >= 1.21.10 {
        val skin = replacementFor(playerId, shown.body().texturePath()) ?: return shown
        //?} else {
        /*val skin = replacementFor(playerId, shown.texture()) ?: return shown
        *///?}
        last?.let { if (it.shown === shown && it.skin == skin) return it.result }
        return withSkin(shown, skin).also { last = Entry(shown, skin, it) }
    }
    //?}

    //? if >= 1.21.10 {
    @JvmStatic
    fun apply(playerId: UUID, original: PlayerSkin): PlayerSkin = forPlayer(playerId)?.let { withSkin(original, it) } ?: original

    fun withSkin(original: PlayerSkin, skin: PreviewSkin): PlayerSkin = PlayerSkin(
        ClientAsset.ResourceTexture(skin.texture),
        original.cape(),
        original.elytra(),
        if (skin.slim) PlayerModelType.SLIM else PlayerModelType.WIDE,
        original.secure(),
    )
    //?} elif > 1.8.9 {
    /*@JvmStatic
    fun apply(playerId: UUID, original: PlayerSkin): PlayerSkin = forPlayer(playerId)?.let { withSkin(original, it) } ?: original

    fun withSkin(original: PlayerSkin, skin: PreviewSkin): PlayerSkin = PlayerSkin(
        skin.texture,
        null,
        original.capeTexture(),
        original.elytraTexture(),
        if (skin.slim) PlayerSkin.Model.SLIM else PlayerSkin.Model.WIDE,
        original.secure(),
    )
    *///?}
}
