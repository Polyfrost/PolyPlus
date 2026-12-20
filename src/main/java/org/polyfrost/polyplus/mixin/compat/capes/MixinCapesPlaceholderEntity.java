package org.polyfrost.polyplus.mixin.compat.capes;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.authlib.GameProfile;
import org.objectweb.asm.Opcodes;
import org.polyfrost.polyplus.compat.CapesCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 1.21.10 {
import net.minecraft.world.entity.player.PlayerSkin;
//?} else {
/*import net.minecraft.client.resources.PlayerSkin;
*///?}

@Pseudo
@Mixin(targets = "me.cael.capes.render.PlaceholderEntity", remap = false)
public abstract class MixinCapesPlaceholderEntity {
    @ModifyExpressionValue(
            method = {"getGameProfile", "getCapeTexture", "getElytraTexture"},
            at = @At(value = "FIELD", target = "Lme/cael/capes/render/PlaceholderEntity;gameProfile:Lcom/mojang/authlib/GameProfile;", opcode = Opcodes.GETSTATIC),
            remap = false,
            require = 0,
            expect = 0
    )
    private GameProfile polyplus$currentProfile(GameProfile original) {
        return CapesCompat.previewProfile(original);
    }

    @ModifyExpressionValue(
            //? if >= 1.21.10 {
            method = {"getSkinTextures", "getCapeTexture"},
            //?} else {
            /*method = {"getSkin", "getSkinTexture", "getCapeTexture"},
            *///?}
            at = @At(value = "FIELD", target = "Lme/cael/capes/render/PlaceholderEntity;skin", opcode = Opcodes.GETSTATIC),
            remap = false,
            require = 0,
            expect = 0
    )
    private PlayerSkin polyplus$currentSkin(PlayerSkin original) {
        return CapesCompat.previewSkin(original);
    }

    @ModifyExpressionValue(
            method = "getSlim",
            at = @At(value = "FIELD", target = "Lme/cael/capes/render/PlaceholderEntity;slim:Z", opcode = Opcodes.GETSTATIC),
            remap = false,
            require = 0,
            expect = 0
    )
    private boolean polyplus$currentSlim(boolean original) {
        return CapesCompat.previewSlim(original);
    }

    @ModifyExpressionValue(
            method = "getCapeTexture",
            at = @At(value = "FIELD", target = "Lme/cael/capes/render/PlaceholderEntity;capeLoaded:Z", opcode = Opcodes.GETSTATIC),
            remap = false,
            require = 0,
            expect = 0
    )
    private boolean polyplus$reloadCapeForAccount(boolean original) {
        return CapesCompat.previewCapeLoaded(original);
    }
}
//?}
