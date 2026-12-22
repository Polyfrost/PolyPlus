package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 1.21.4 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import org.polyfrost.polyplus.client.apollo.ApolloNametags;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/** Apollo entity module's flip, and on 1.21.1 the Apollo nametag visibility. */
@Mixin(LivingEntityRenderer.class)
public class MixinApolloLivingEntityRenderer {
    //? if >= 1.21.4 {
    @ModifyExpressionValue(
        method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isEntityUpsideDown(Lnet/minecraft/world/entity/LivingEntity;)Z")
    )
    private boolean polyplus$apolloFlip(boolean original, @Local(argsOnly = true) LivingEntity entity) {
        return original || ApolloEntityEffects.isFlipped(entity.getId(), entity.getUUID());
    }
    //?} else {
    /*@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"), cancellable = true)
    private void polyplus$apolloNametag(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        double distanceSq = Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(entity);
        cir.setReturnValue(ApolloNametags.showsName(entity, cir.getReturnValueZ(), distanceSq));
    }

    @ModifyExpressionValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At(value = "CONSTANT", args = "floatValue=64.0"))
    private float polyplus$apolloNametagDistance(float distance) {
        return (float) ApolloServerRules.nametagDistance(distance);
    }

    @Inject(method = "isEntityUpsideDown", at = @At("RETURN"), cancellable = true)
    private static void polyplus$apolloFlip(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && ApolloEntityEffects.isFlipped(entity.getId(), entity.getUUID())) cir.setReturnValue(true);
    }
    *///?}
}
//?}
