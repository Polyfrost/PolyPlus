package org.polyfrost.polyplus.mixin.client.apollo;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.KeyboardHandler;
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >= 26.2 {
import net.minecraft.client.renderer.extract.LevelExtractor;
//?} else {
/*import net.minecraft.client.renderer.LevelRenderer;
*///?}

/** Apollo `disable-chunk-reloading` server rule: F3+A does nothing while the rule is on. */
@Mixin(KeyboardHandler.class)
public class MixinApolloChunkReload {
    //? if >= 26.2 {
    @WrapWithCondition(method = "handleDebugKeys", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;allChanged()V"))
    private boolean polyplus$apolloChunkReload(LevelExtractor level) {
    //?} else {
    /*@WrapWithCondition(method = "handleDebugKeys", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;allChanged()V"))
    private boolean polyplus$apolloChunkReload(LevelRenderer level) {
    *///?}
        return !ApolloServerRules.getDisableChunkReloading();
    }
}
//?}
