package org.polyfrost.polyplus.mixin.client.cosmetics;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerRenderer;
import net.minecraft.client.render.entity.layer.CapeLayer;
import net.minecraft.client.render.model.entity.PlayerModel;
import net.minecraft.resources.Identifier;
import org.polyfrost.polyplus.client.cosmetics.render.CapeLayers;
import org.spongepowered.asm.mixin.Final;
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
    private Identifier polyplus$texture;

    @ModifyArg(method = "render(Lnet/minecraft/client/entity/living/player/ClientPlayerEntity;FFFFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/PlayerRenderer;bindTexture(Lnet/minecraft/resource/Identifier;)V"))
    private Identifier polyplus$captureTexture(Identifier texture) {
        polyplus$texture = texture;
        return texture;
    }

    @WrapOperation(method = "render(Lnet/minecraft/client/entity/living/player/ClientPlayerEntity;FFFFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/model/entity/PlayerModel;renderCape(F)V"))
    private void polyplus$capeLayers(PlayerModel model, float scale, Operation<Void> original, @Local(argsOnly = true) ClientPlayerEntity player, @Local(argsOnly = true, ordinal = 2) float tickDelta) {
        Identifier texture = polyplus$texture;
        polyplus$texture = null;
        CapeLayers.renderLegacy(texture, parent, player, tickDelta, () -> original.call(model, scale));
    }
}
*///?}
