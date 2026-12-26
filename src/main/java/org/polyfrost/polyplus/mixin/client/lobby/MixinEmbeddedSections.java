package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >= 26.2 {
import net.minecraft.client.renderer.extract.LevelExtractor;
//?} else {
/*import net.minecraft.client.renderer.LevelRenderer;
*///?}

//? if >= 26.2 {
@Mixin(LevelExtractor.class)
//?} else {
/*@Mixin(LevelRenderer.class)
*///?}
public class MixinEmbeddedSections {
    // the renderer still belongs to the player's world here, or has no sections at all while none is loaded
    // vanilla does everything through setSectionDirty, but Sodium replaces all three
    @Inject(method = {"setSectionDirty(IIIZ)V", "setBlockDirty(Lnet/minecraft/core/BlockPos;Z)V", "setBlocksDirty(IIIIII)V"}, at = @At("HEAD"), cancellable = true)
    private void polyplus$ignoreUnboundScene(CallbackInfo ci) {
        if (LobbyScene.buildingEmbedded()) ci.cancel();
    }
}
//?}
