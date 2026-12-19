package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Camera;
//? if < 26.1
//import net.minecraft.client.renderer.GameRenderer;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseStage;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >= 26.1 {
@Mixin(value = Camera.class, priority = 2000)
//?} else {
/*@Mixin(value = GameRenderer.class, priority = 2000)
*///?}
public class MixinCamera {
    //? if >= 26.1 {
    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    //?} else {
    /*@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    *///?}
    //? if >= 1.21.4 {
    private float polyplus$lobbyFov(float original) {
        return PauseStage.fov(LobbyScene.cameraFov(original));
    }
    //?} else {
    /*private double polyplus$lobbyFov(double original) {
        return PauseStage.fov(LobbyScene.cameraFov((float) original));
    }
    *///?}

    //? if >= 26.1 {
    @WrapMethod(method = "calculateFov")
    private float polyplus$inline$holdLobbyFov(float partialTicks, Operation<Float> original) {
        return LobbyScene.terrainActive() ? PauseStage.fov(LobbyScene.cameraFov(0f)) : original.call(partialTicks);
    }
    //?} elif >= 1.21.4 {
    /*@WrapMethod(method = "getFov")
    private float polyplus$inline$holdLobbyFov(Camera camera, float partialTicks, boolean useFovSetting, Operation<Float> original) {
        return LobbyScene.terrainActive() ? PauseStage.fov(LobbyScene.cameraFov(0f)) : original.call(camera, partialTicks, useFovSetting);
    }
    *///?} else {
    /*@WrapMethod(method = "getFov")
    private double polyplus$inline$holdLobbyFov(Camera camera, float partialTicks, boolean useFovSetting, Operation<Double> original) {
        return LobbyScene.terrainActive() ? (double) PauseStage.fov(LobbyScene.cameraFov(0f)) : original.call(camera, partialTicks, useFovSetting);
    }
    *///?}

    //? if >= 26.4 {
    @ModifyExpressionValue(method = "createCullFrustum", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
    //?} elif >= 26.1 {
    /*@ModifyExpressionValue(method = "createProjectionMatrixForCulling", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
    *///?} elif >= 1.21.10 {
    /*@ModifyExpressionValue(method = "getProjectionMatrixForCulling", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
    *///?} else {
    /*@ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(DD)D"))
    *///?}
    //? if >= 1.21.4 {
    private float polyplus$lobbyCullingFov(float original) {
        return LobbyScene.cullingFov(original);
    }
    //?} else {
    /*private double polyplus$lobbyCullingFov(double original) {
        return LobbyScene.cullingFov((float) original);
    }
    *///?}
}
//?}
