package org.polyfrost.polyplus.client.pets

import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.world.entity.player.Player
import org.polyfrost.polyplus.client.gui.preview.PreviewSkin

//? if >= 1.21.10 {
import net.minecraft.world.entity.player.PlayerModelType
import net.minecraft.world.entity.player.PlayerSkin
//?} elif > 1.8.9 {
/*import net.minecraft.client.resources.PlayerSkin
*///?}

internal object PetOwnerSkin {
    //? if > 1.8.9 {
    fun of(player: Player): PreviewSkin? = (player as? AbstractClientPlayer)?.skin?.let(::of)

    fun of(skin: PlayerSkin): PreviewSkin =
        //? if >= 1.21.10 {
        PreviewSkin(skin.body().texturePath(), skin.model() == PlayerModelType.SLIM)
        //?} else {
        /*PreviewSkin(skin.texture(), skin.model() == PlayerSkin.Model.SLIM)
        *///?}
    //?} else {
    /*fun of(player: Player): PreviewSkin? =
        (player as? AbstractClientPlayer)?.let { PreviewSkin(it.skinTextureLocation, it.modelType == "slim") }
    *///?}
}
