package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 26.2 {
import org.spongepowered.asm.mixin.injection.ModifyArg;
//?} else {
/*import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
*///?}

/** Apollo `nametag-render-distance` server rule: vanilla nametags show up to the server's distance instead of 64 blocks. */
@Mixin(EntityRenderer.class)
public class MixinApolloNametagDistance {
    //? if >= 26.2 {
    @ModifyArg(
        method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V"),
        index = 3
    )
    private double polyplus$apolloNametagDistance(double distance) {
        return ApolloServerRules.nametagDistance(distance);
    }
    //?} elif >= 1.21.4 {
    /*@ModifyConstant(method = "extractRenderState", constant = @Constant(doubleValue = 4096.0))
    private double polyplus$apolloNametagDistance(double distanceSquared) {
        return ApolloServerRules.nametagDistanceSquared(distanceSquared);
    }
    *///?} else {
    /*@ModifyConstant(method = "renderNameTag", constant = @Constant(doubleValue = 4096.0))
    private double polyplus$apolloNametagDistance(double distanceSquared) {
        return ApolloServerRules.nametagDistanceSquared(distanceSquared);
    }
    *///?}
}
//?}
