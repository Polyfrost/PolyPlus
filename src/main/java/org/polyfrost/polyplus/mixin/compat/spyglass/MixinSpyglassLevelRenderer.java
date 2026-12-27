package org.polyfrost.polyplus.mixin.compat.spyglass;

//? if > 1.8.9 {
import com.bawnorton.mixinsquared.TargetHandler;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.LevelRenderer;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if < 1.21.10
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;*/

@IfModLoaded("spyglass_astronomy")
@Mixin(value = LevelRenderer.class, priority = 1500)
public class MixinSpyglassLevelRenderer {
    @Unique
    private static final String POLYPLUS$MIXIN =
            //? if >= 26.1 {
            "com.nettakrim.spyglass_astronomy.mixin.LevelRendererMixin";
            //?} else
            /*"com.nettakrim.spyglass_astronomy.mixin.WorldRendererMixin";*/

    @TargetHandler(mixin = POLYPLUS$MIXIN, name = "updateStars")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$skipLobbyStarUpdate(CallbackInfo ci) {
        if (LobbyApi.isRendering()) ci.cancel();
    }

    @TargetHandler(mixin = POLYPLUS$MIXIN, name = "renderSky")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void polyplus$skipLobbyStars(CallbackInfo ci) {
        if (LobbyApi.isRendering()) ci.cancel();
    }

    //? if < 1.21.10 {
    /*@TargetHandler(mixin = POLYPLUS$MIXIN, name = "stopStarRender")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$keepLobbyStars(CallbackInfoReturnable<Boolean> cir) {
        if (LobbyApi.isRendering()) cir.setReturnValue(true);
    }
    *///?}
}
//?}
