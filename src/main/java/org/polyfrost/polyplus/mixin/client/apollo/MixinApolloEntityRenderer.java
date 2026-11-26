package org.polyfrost.polyplus.mixin.client.apollo;

//? if >= 1.21.4 {
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloRenderStateAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tags each render state with its entity, so Apollo effects can be applied per entity later in the frame. */
@Mixin(EntityRenderer.class)
public class MixinApolloEntityRenderer {
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void polyplus$tagApolloEntity(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        ((ApolloRenderStateAccess) state).polyplus$setApolloEntity(entity.getId(), entity.getUUID());
    }
}
//?}
