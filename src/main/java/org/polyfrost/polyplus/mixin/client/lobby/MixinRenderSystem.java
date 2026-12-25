package org.polyfrost.polyplus.mixin.client.lobby;

//? if < 1.21.4 && > 1.8.9 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import org.polyfrost.polyplus.client.lobby.LobbyPipelines;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public class MixinRenderSystem {
    @ModifyReturnValue(method = "getRendertypeSolidShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$solid(@Nullable ShaderInstance original) {
        return LobbyPipelines.solid(original);
    }

    @ModifyReturnValue(method = "getRendertypeCutoutMippedShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$cutoutMipped(@Nullable ShaderInstance original) {
        return LobbyPipelines.cutoutMipped(original);
    }

    @ModifyReturnValue(method = "getRendertypeCutoutShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$cutout(@Nullable ShaderInstance original) {
        return LobbyPipelines.cutout(original);
    }

    @ModifyReturnValue(method = "getRendertypeTranslucentShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$translucent(@Nullable ShaderInstance original) {
        return LobbyPipelines.translucent(original);
    }

    @ModifyReturnValue(method = "getRendertypeTripwireShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$tripwire(@Nullable ShaderInstance original) {
        return LobbyPipelines.tripwire(original);
    }

    @ModifyReturnValue(method = "getRendertypeEntityCutoutNoCullShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$entity(@Nullable ShaderInstance original) {
        return LobbyPipelines.entity(original);
    }

    @ModifyReturnValue(method = "getRendertypeEntitySolidShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$hologramSolid(@Nullable ShaderInstance original) {
        return LobbyPipelines.hologram(original);
    }

    @ModifyReturnValue(method = "getRendertypeEntityCutoutShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$hologramCutout(@Nullable ShaderInstance original) {
        return LobbyPipelines.hologram(original);
    }

    @ModifyReturnValue(method = "getRendertypeEntityTranslucentShader", at = @At("RETURN"))
    private static @Nullable ShaderInstance polyplus$hologramTranslucent(@Nullable ShaderInstance original) {
        return LobbyPipelines.hologram(original);
    }
}
*///?}
