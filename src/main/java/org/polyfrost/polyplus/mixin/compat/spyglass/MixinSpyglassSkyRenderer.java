package org.polyfrost.polyplus.mixin.compat.spyglass;

//? if >= 1.21.10 {
import com.bawnorton.mixinsquared.TargetHandler;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import net.minecraft.client.renderer.SkyRenderer;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if >= 26.1
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@IfModLoaded("spyglass_astronomy")
@Mixin(value = SkyRenderer.class, priority = 1500)
public class MixinSpyglassSkyRenderer {
    @Unique
    private static final String POLYPLUS$MIXIN =
            //? if >= 26.1 {
            "com.nettakrim.spyglass_astronomy.mixin.SkyRendererMixin";
            //?} else
            /*"com.nettakrim.spyglass_astronomy.mixin.SkyRenderingMixin";*/

    @TargetHandler(mixin = POLYPLUS$MIXIN, name = "stopStarRender")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$keepLobbyStars(CallbackInfoReturnable<Boolean> cir) {
        if (LobbyApi.isRendering()) cir.setReturnValue(true);
    }

    //? if >= 26.1 {
    @TargetHandler(mixin = POLYPLUS$MIXIN, name = "renderCustomStars")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$skipLobbyStars(CallbackInfo ci) {
        if (LobbyApi.isRendering()) ci.cancel();
    }
    //?}
}
//?}
