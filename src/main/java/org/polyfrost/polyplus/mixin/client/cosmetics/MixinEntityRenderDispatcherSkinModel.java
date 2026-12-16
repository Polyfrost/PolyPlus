package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if >= 1.21.10 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.player.PlayerSkin;
import org.polyfrost.polyplus.client.cosmetics.access.PlayerSkinModelAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public class MixinEntityRenderDispatcherSkinModel {
    @WrapOperation(
        method = "getAvatarRenderer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/ClientAvatarEntity;getSkin()Lnet/minecraft/world/entity/player/PlayerSkin;")
    )
    private PlayerSkin polyplus$skinModelOnly(ClientAvatarEntity entity, Operation<PlayerSkin> original) {
        if (!(entity instanceof PlayerSkinModelAccess access) || !RenderSystem.isOnRenderThread()) {
            return original.call(entity);
        }
        access.polyplus$setSkinModelOnly(true);
        try {
            return original.call(entity);
        } finally {
            access.polyplus$setSkinModelOnly(false);
        }
    }
}
//?}
