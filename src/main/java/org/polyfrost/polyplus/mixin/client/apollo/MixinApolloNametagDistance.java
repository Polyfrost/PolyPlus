package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 26.2 {
import org.spongepowered.asm.mixin.injection.ModifyVariable;
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
*///?}

/** Apollo `nametag-render-distance` server rule: vanilla nametags show up to the server's distance instead of 64 blocks. */
@Mixin(EntityRenderer.class)
public class MixinApolloNametagDistance {
    //? if >= 26.2 {
    @ModifyVariable(
            method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0
    )
    private double polyplus$apolloNametagDistance(double distance) {
        return ApolloServerRules.nametagDistance(distance);
    }

    // the score below the name has its own, shorter range
    @ModifyVariable(
            method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 1
    )
    private double polyplus$apolloScoreDistance(double distance) {
        return Math.min(distance, ApolloServerRules.nametagDistance(distance));
    }
    //?} elif >= 1.21.4 {
    /*@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "CONSTANT", args = "doubleValue=4096.0"))
    private double polyplus$apolloNametagDistance(double distanceSquared) {
        return ApolloServerRules.nametagDistanceSquared(distanceSquared);
    }
    *///?} else {
    /*@ModifyExpressionValue(method = "renderNameTag", at = @At(value = "CONSTANT", args = "doubleValue=4096.0"))
    private double polyplus$apolloNametagDistance(double distanceSquared) {
        return ApolloServerRules.nametagDistanceSquared(distanceSquared);
    }
    *///?}
}
//?}
