package org.polyfrost.polyplus.mixin.compat.renderscale;

//? if > 1.8.9 {
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
//? if < 1.21.4
/*import net.minecraft.client.Minecraft;*/
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// older versions also scale vanilla's outline target on 1.21.1, which shrinks the viewport of a native lobby
//? if < 1.21.4
/*@IfModLoaded(value = "renderscale", minVersion = "1.4.0-alpha.6")*/
@Pseudo
@Mixin(targets = {"dev.zelo.renderscale.RenderScale", "dev.zelo.renderscale.CommonClass"}, remap = false)
public abstract class MixinRenderScaleLobby {
    @Unique
    private boolean polyplus$lobbyNative;
    @Unique
    private boolean polyplus$targetReady;
    @Unique
    private boolean polyplus$skippedScale;

    @IfModLoaded(value = "renderscale", minVersion = "1.4.0-alpha.6")
    @Shadow
    public abstract void resizeRenderTarget();

    @Inject(method = "getRenderScaleFactor", at = @At("HEAD"), cancellable = true, require = 0)
    private void polyplus$nativeLobby(CallbackInfoReturnable<Double> cir) {
        if (LobbyScene.showing()) cir.setReturnValue(1.0);
    }

    @Inject(method = "setShouldScale", at = @At("HEAD"), cancellable = true, require = 0)
    private void polyplus$keepLobbyTarget(boolean shouldScale, CallbackInfo ci) {
        if (shouldScale) {
            polyplus$skippedScale = polyplus$targetReady && LobbyScene.showing();
            polyplus$targetReady = true;
            if (polyplus$skippedScale) ci.cancel();
        } else if (polyplus$skippedScale) {
            polyplus$skippedScale = false;
            ci.cancel();
        }
    }

    @IfModLoaded(value = "renderscale", minVersion = "1.4.0-alpha.6")
    @Inject(method = "updateDynamicScale", at = @At("RETURN"), require = 0)
    private void polyplus$resizeForLobby(CallbackInfo ci) {
        boolean lobby = LobbyScene.showing();
        if (lobby == polyplus$lobbyNative) return;
        polyplus$lobbyNative = lobby;
        resizeRenderTarget();
        // resizing leaves framebuffer 0 bound
        //? if < 1.21.4
        /*Minecraft.getInstance().getMainRenderTarget().bindWrite(true);*/
    }
}
//?}
