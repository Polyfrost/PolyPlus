package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.render.GameRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloWorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9: Apollo holograms, team markers, markers and X-ray ores are drawn in the world right after the vanilla world
// border, like Apollo borders.
@Mixin(GameRenderer.class)
public class MixinApolloLegacyWorld {
    @Inject(method = "render(IFJ)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/world/WorldRenderer;renderWorldBorder(Lnet/minecraft/entity/Entity;F)V", shift = At.Shift.AFTER))
    private void polyplus$apolloWorld(int pass, float tickDelta, long nanoTime, CallbackInfo ci) {
        ApolloWorldRenderer.render(tickDelta);
    }
}
*///?}
