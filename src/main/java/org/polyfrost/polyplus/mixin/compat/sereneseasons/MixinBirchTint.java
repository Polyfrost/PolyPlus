package org.polyfrost.polyplus.mixin.compat.sereneseasons;

//? if > 1.8.9 {
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.FoliageColor;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
//? if >= 26.1 {
@Mixin(targets = "sereneseasons.init.ModClient$1", remap = false)
//?} else
//@Mixin(targets = "sereneseasons.init.ModClient", remap = false)
public class MixinBirchTint {
    //? if >= 26.1 {
    @Inject(method = "colorInWorld", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private void polyplus$noLobbySeason(CallbackInfoReturnable<Integer> cir) {
    //?} else {
    /*@Inject(method = "lambda$registerBlockColors$0", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private static void polyplus$noLobbySeason(CallbackInfoReturnable<Integer> cir) {
    *///?}
        if (LobbyScene.ownsTerrain() || Minecraft.getInstance().player == null) {
            //? if >= 1.21.11 {
            cir.setReturnValue(FoliageColor.FOLIAGE_BIRCH);
            //?} else
            //cir.setReturnValue(FoliageColor.getBirchColor());
        }
    }
}
//?}
