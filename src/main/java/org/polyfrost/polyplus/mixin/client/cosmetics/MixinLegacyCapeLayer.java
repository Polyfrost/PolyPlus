package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.render.entity.PlayerRenderer;
import net.minecraft.client.render.entity.layer.CapeLayer;
import net.minecraft.client.render.model.entity.PlayerModel;
import net.minecraft.resources.ResourceLocation;
import org.polyfrost.polyplus.client.cosmetics.render.CapeLayers;
import org.spongepowered.asm.mixin.Final;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(CapeLayer.class)
public abstract class MixinLegacyCapeLayer {
    @Shadow
    @Final
    private PlayerRenderer parent;

    @Unique
    private @Nullable ResourceLocation polyplus$texture;

    @ModifyArg(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFFFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/PlayerRenderer;bindTexture(Lnet/minecraft/resources/ResourceLocation;)V"))
    private ResourceLocation polyplus$captureTexture(ResourceLocation texture) {
        polyplus$texture = texture;
        return texture;
    }

    @WrapOperation(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFFFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/model/entity/PlayerModel;renderCape(F)V"))
    private void polyplus$capeLayers(PlayerModel model, float scale, Operation<Void> original, AbstractClientPlayer player, float unusedLimbSwing, float unusedLimbSwingAmount, float tickDelta) {
        ResourceLocation texture = polyplus$texture;
        polyplus$texture = null;
        CapeLayers.renderLegacy(texture, parent, player, tickDelta, () -> original.call(model, scale));
    }
}
*///?}
