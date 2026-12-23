package org.polyfrost.polyplus.mixin.compat.argentum;

//? if = 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.render.Culler;
import net.minecraft.entity.Entity;
import org.polyfrost.polyplus.client.render.LegacyBlendedDraws;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.rdh.argentum.impl.render.terrain.ArgentumWorldRenderer", remap = false)
public class MixinArgentumWorldRenderer {
    @ModifyExpressionValue(
        method = "renderEntities",
        at = @At(value = "INVOKE", target = "Ldev/rdh/argentum/impl/render/entity/instancing/EntityInstancing;isBatchActive()Z"),
        require = 0
    )
    private boolean polyplus$holdBlendedLayers(boolean batching) {
        if (batching) LegacyBlendedDraws.open();
        return batching;
    }

    @WrapMethod(method = "renderEntities", require = 0)
    private int polyplus$endBlendedLayers(Entity camera, Culler culler, float tickDelta, double cameraX, double cameraY, double cameraZ, Operation<Integer> original) {
        try {
            int rendered = original.call(camera, culler, tickDelta, cameraX, cameraY, cameraZ);
            LegacyBlendedDraws.close();
            return rendered;
        } finally {
            LegacyBlendedDraws.discard();
        }
    }

    // after the player bodies, before the name tags
    @Inject(
        method = "renderEntities",
        at = @At(value = "INVOKE", target = "Ldev/rdh/argentum/impl/render/entity/instancing/EntityInstancing;renderNameTags()V"),
        require = 0
    )
    private void polyplus$drawBlendedLayers(CallbackInfoReturnable<Integer> cir) {
        LegacyBlendedDraws.close();
    }
}
*///?}
