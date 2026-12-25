package org.polyfrost.polyplus.mixin.client.apollo;

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.polyfrost.polyplus.client.apollo.ApolloBeamRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloBorderRenderer;
import org.polyfrost.polyplus.client.apollo.ApolloHeightLimitRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.8.9: Apollo borders, beams and height limits are drawn right after the vanilla world border, with the same render state.
@Mixin(GameRenderer.class)
public class MixinApolloLegacyBorders {
    @Inject(method = "render(IFJ)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/LevelRenderer;renderWorldBorder(Lnet/minecraft/world/entity/Entity;F)V", shift = At.Shift.AFTER))
    private void polyplus$apolloBorders(int pass, float tickDelta, long nanoTime, CallbackInfo ci) {
        Entity camera = Minecraft.getInstance().getCameraEntity();
        if (camera == null) return;
        ApolloBorderRenderer.render(camera, tickDelta);
        ApolloBeamRenderer.render(camera, tickDelta);
        ApolloHeightLimitRenderer.render(camera, tickDelta);
    }
}
*///?}
