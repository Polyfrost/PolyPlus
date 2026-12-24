package org.polyfrost.polyplus.mixin.client.cosmetics;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.authlib.GameProfile;
import org.polyfrost.polyplus.client.cosmetics.LocalSkinOverride;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

//? if > 1.8.9 {
import java.util.UUID;
import net.minecraft.client.multiplayer.PlayerInfo;
//?} else {
/*import net.minecraft.client.network.PlayerInfo;
import net.minecraft.resources.Identifier;
import org.polyfrost.polyplus.client.gui.preview.PreviewSkin;
*///?}

//? if >= 1.21.10 {
import net.minecraft.world.entity.player.PlayerSkin;
//?} elif > 1.8.9 {
/*import net.minecraft.client.resources.PlayerSkin;
*///?}

// Runs after StreamHider, which puts back the skin the game was launched with
@Mixin(value = PlayerInfo.class, priority = 1500)
public abstract class MixinPlayerInfo {
    @Shadow
    @Final
    private GameProfile profile;

    //? if > 1.8.9 {
    @ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
    private PlayerSkin polyplus$replaceStaleSkin(PlayerSkin original) {
        //~ if >= 1.21.10 'getId' -> 'id'
        UUID player = this.profile.id();
        return LocalSkinOverride.replaceStale(player, original);
    }
    //?} else {
    /*@Shadow
    public abstract Identifier getSkinTexture();

    @ModifyReturnValue(method = "getSkinTexture", at = @At("RETURN"))
    private Identifier polyplus$replaceStaleSkin(Identifier original) {
        PreviewSkin skin = LocalSkinOverride.replacementFor(this.profile.getId(), original.toString());
        return skin != null ? skin.getTexture() : original;
    }

    @ModifyReturnValue(method = "getModelType", at = @At("RETURN"))
    private String polyplus$replaceStaleModel(String original) {
        PreviewSkin skin = LocalSkinOverride.forPlayer(this.profile.getId());
        if (skin == null || !skin.getTexture().equals(this.getSkinTexture())) return original;
        return skin.getSlim() ? "slim" : "default";
    }
    *///?}
}
