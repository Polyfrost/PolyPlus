package org.polyfrost.polyplus.mixin.client.social;

//? if >= 26.3 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.polyfrost.polyplus.client.social.OfflineVisuals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//?}

//? if >= 26.3 {
@Mixin(LivingEntityRenderer.class)
//?}
public class MixinOfflineTint {
    //? if >= 26.3 {
    // Vanilla draws see-through with a set opacty so now it can fade in and out with this! horay!!!
    @ModifyExpressionValue(method = "submit", at = @At(value = "CONSTANT", args = "intValue=654311423"))
    private int polyplus$fadeOfflineBody(int tint, @Local(argsOnly = true) LivingEntityRenderState state) {
        return (state instanceof AvatarRenderState avatar && OfflineVisuals.isLocalPlayerId(avatar.id) && OfflineVisuals.isTranslucent()) ? OfflineVisuals.translucentTint() : tint;
    }
    //?}
}
